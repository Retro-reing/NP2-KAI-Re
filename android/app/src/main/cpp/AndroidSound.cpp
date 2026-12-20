#include "AndroidSound.h"
#include <android/log.h>
#include <algorithm>
#include <cstring>

AndroidSound::AndroidSound()
	: stream(nullptr), sampleRate(44100),
	  muted(false), initialized(false), needRestart(false),
	  readPos(0), writePos(0), bufferedFrames(0)
{
	ringBuffer.assign(static_cast<size_t>(kRingCapacityFrames) * 2, 0);
}

AndroidSound::~AndroidSound()
{
	Cleanup();
}

bool AndroidSound::Init(uint32_t rate)
{
	sampleRate = rate;
	ClearBuffer();
	initialized.store(true, std::memory_order_release);
	return OpenStream();
}

void AndroidSound::Cleanup()
{
	initialized.store(false, std::memory_order_release);
	CloseStream();
	ClearBuffer();
}

void AndroidSound::ClearBuffer()
{
	std::lock_guard<std::mutex> lock(ringMutex);
	readPos = 0;
	writePos = 0;
	bufferedFrames = 0;
}

void AndroidSound::Mute(bool mute)
{
	muted.store(mute, std::memory_order_release);
}

void AndroidSound::PushSamples(const int16_t* interleavedStereo, int numFrames)
{
	if (!interleavedStereo || numFrames <= 0)
		return;

	std::lock_guard<std::mutex> lock(ringMutex);
	if (numFrames >= kRingCapacityFrames)
	{
		interleavedStereo += (numFrames - kRingCapacityFrames + 1) * 2;
		numFrames = kRingCapacityFrames - 1;
	}

	int freeFrames = kRingCapacityFrames - bufferedFrames;
	if (numFrames > freeFrames)
	{
		int drop = numFrames - freeFrames;
		readPos = (readPos + drop) % kRingCapacityFrames;
		bufferedFrames -= drop;
	}

	int firstPart = std::min(numFrames, kRingCapacityFrames - writePos);
	memcpy(&ringBuffer[static_cast<size_t>(writePos) * 2],
	       interleavedStereo,
	       static_cast<size_t>(firstPart) * 2 * sizeof(int16_t));

	int secondPart = numFrames - firstPart;
	if (secondPart > 0)
	{
		memcpy(&ringBuffer[0],
		       interleavedStereo + firstPart * 2,
		       static_cast<size_t>(secondPart) * 2 * sizeof(int16_t));
	}

	writePos = (writePos + numFrames) % kRingCapacityFrames;
	bufferedFrames += numFrames;
}

int AndroidSound::GetBufferedFrames() const
{
	std::lock_guard<std::mutex> lock(ringMutex);
	return bufferedFrames;
}

void AndroidSound::StartStream()
{
	std::lock_guard<std::mutex> lock(streamMutex);
	if (!initialized.load(std::memory_order_acquire))
		return;
	if (!stream || needRestart.exchange(false, std::memory_order_acq_rel))
	{
		CloseStream();
		OpenStream();
		return;
	}
	AAudioStream_requestStart(stream);
}

void AndroidSound::StopStream()
{
	std::lock_guard<std::mutex> lock(streamMutex);
	if (stream)
		AAudioStream_requestPause(stream);
}

void AndroidSound::EnsureActive()
{
	std::lock_guard<std::mutex> lock(streamMutex);
	if (!initialized.load(std::memory_order_acquire))
		return;
	if (muted.load(std::memory_order_acquire))
		return;

	if (!stream || needRestart.exchange(false, std::memory_order_acq_rel))
	{
		CloseStream();
		OpenStream();
		return;
	}

	aaudio_stream_state_t state = AAudioStream_getState(stream);
	if (state == AAUDIO_STREAM_STATE_DISCONNECTED ||
		state == AAUDIO_STREAM_STATE_CLOSED ||
		state == AAUDIO_STREAM_STATE_UNINITIALIZED)
	{
		CloseStream();
		OpenStream();
	}
	else if (state == AAUDIO_STREAM_STATE_PAUSED ||
	         state == AAUDIO_STREAM_STATE_PAUSING ||
	         state == AAUDIO_STREAM_STATE_STOPPED ||
	         state == AAUDIO_STREAM_STATE_STOPPING ||
	         state == AAUDIO_STREAM_STATE_OPEN)
	{
		AAudioStream_requestStart(stream);
	}
}

void AndroidSound::ReopenStream()
{
	std::lock_guard<std::mutex> lock(streamMutex);
	if (!initialized.load(std::memory_order_acquire))
		return;
	needRestart.store(false, std::memory_order_release);
	CloseStream();
	if (!muted.load(std::memory_order_acquire))
	{
		OpenStream();
	}
}

bool AndroidSound::OpenStream()
{
	AAudioStreamBuilder* builder = nullptr;
	aaudio_result_t res = AAudio_createStreamBuilder(&builder);
	if (res != AAUDIO_OK || !builder)
	{
		__android_log_print(ANDROID_LOG_ERROR, "NP2Sound", "AAudio_createStreamBuilder failed: %d", res);
		return false;
	}

	AAudioStreamBuilder_setDirection(builder, AAUDIO_DIRECTION_OUTPUT);
	AAudioStreamBuilder_setSharingMode(builder, AAUDIO_SHARING_MODE_SHARED);
	AAudioStreamBuilder_setPerformanceMode(builder, AAUDIO_PERFORMANCE_MODE_LOW_LATENCY);
	AAudioStreamBuilder_setUsage(builder, AAUDIO_USAGE_MEDIA);
	AAudioStreamBuilder_setContentType(builder, AAUDIO_CONTENT_TYPE_MUSIC);
	AAudioStreamBuilder_setSampleRate(builder, static_cast<int32_t>(sampleRate));
	AAudioStreamBuilder_setChannelCount(builder, 2);
	AAudioStreamBuilder_setFormat(builder, AAUDIO_FORMAT_PCM_I16);
	AAudioStreamBuilder_setDataCallback(builder, DataCallback, this);
	AAudioStreamBuilder_setErrorCallback(builder, ErrorCallback, this);

	AAudioStream* newStream = nullptr;
	res = AAudioStreamBuilder_openStream(builder, &newStream);
	AAudioStreamBuilder_delete(builder);

	if (res != AAUDIO_OK || !newStream)
	{
		__android_log_print(ANDROID_LOG_ERROR, "NP2Sound", "AAudioStreamBuilder_openStream failed: %d", res);
		return false;
	}

	int32_t framesPerBurst = AAudioStream_getFramesPerBurst(newStream);
	if (framesPerBurst > 0)
		AAudioStream_setBufferSizeInFrames(newStream, framesPerBurst * 3);

	stream = newStream;
	res = AAudioStream_requestStart(stream);
	if (res != AAUDIO_OK)
	{
		__android_log_print(ANDROID_LOG_ERROR, "NP2Sound", "AAudioStream_requestStart failed: %d", res);
		return false;
	}
	return true;
}

void AndroidSound::CloseStream()
{
	if (stream)
	{
		AAudioStream_requestStop(stream);
		AAudioStream_close(stream);
		stream = nullptr;
	}
}

aaudio_data_callback_result_t AndroidSound::DataCallback(
	AAudioStream*, void* userData, void* audioData, int32_t numFrames)
{
	auto* self = static_cast<AndroidSound*>(userData);
	auto* out = static_cast<int16_t*>(audioData);

	if (!self || self->muted.load(std::memory_order_acquire) || !self->initialized.load(std::memory_order_acquire))
	{
		memset(out, 0, static_cast<size_t>(numFrames) * 2 * sizeof(int16_t));
		return AAUDIO_CALLBACK_RESULT_CONTINUE;
	}

	std::lock_guard<std::mutex> lock(self->ringMutex);
	int toCopy = std::min(static_cast<int>(numFrames), self->bufferedFrames);
	if (toCopy > 0)
	{
		int firstPart = std::min(toCopy, kRingCapacityFrames - self->readPos);
		memcpy(out,
		       &self->ringBuffer[static_cast<size_t>(self->readPos) * 2],
		       static_cast<size_t>(firstPart) * 2 * sizeof(int16_t));
		int secondPart = toCopy - firstPart;
		if (secondPart > 0)
		{
			memcpy(out + firstPart * 2,
			       &self->ringBuffer[0],
			       static_cast<size_t>(secondPart) * 2 * sizeof(int16_t));
		}
		self->readPos = (self->readPos + toCopy) % kRingCapacityFrames;
		self->bufferedFrames -= toCopy;
	}
	if (toCopy < numFrames)
	{
		memset(out + toCopy * 2, 0, static_cast<size_t>(numFrames - toCopy) * 2 * sizeof(int16_t));
	}
	return AAUDIO_CALLBACK_RESULT_CONTINUE;
}

void AndroidSound::ErrorCallback(AAudioStream*, void* userData, aaudio_result_t error)
{
	auto* self = static_cast<AndroidSound*>(userData);
	__android_log_print(ANDROID_LOG_WARN, "NP2Sound", "AAudio error callback: %d", error);
	if (self)
		self->needRestart.store(true, std::memory_order_release);
}
