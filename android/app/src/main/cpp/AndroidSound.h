#pragma once

#include <aaudio/AAudio.h>
#include <atomic>
#include <cstdint>
#include <mutex>
#include <vector>

class AndroidSound
{
public:
	AndroidSound();
	~AndroidSound();

	bool Init(uint32_t rate = 44100);
	void Cleanup();

	void Mute(bool mute);
	void StartStream();
	void StopStream();
	void EnsureActive();
	void ReopenStream();
	void ClearBuffer();

	void PushSamples(const int16_t* interleavedStereo, int numFrames);
	int GetBufferedFrames() const;
	uint32_t GetSampleRate() const { return sampleRate; }

private:
	bool OpenStream();
	void CloseStream();

	static aaudio_data_callback_result_t DataCallback(
		AAudioStream* stream, void* userData, void* audioData, int32_t numFrames);
	static void ErrorCallback(
		AAudioStream* stream, void* userData, aaudio_result_t error);

	static constexpr int kRingCapacityFrames = 16384;

	std::mutex streamMutex;
	mutable std::mutex ringMutex;
	AAudioStream* stream;
	uint32_t sampleRate;
	std::atomic<bool> muted;
	std::atomic<bool> initialized;
	std::atomic<bool> needRestart;

	std::vector<int16_t> ringBuffer;
	int readPos;
	int writePos;
	int bufferedFrames;
};
