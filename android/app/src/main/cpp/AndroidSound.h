#pragma once

#include <aaudio/AAudio.h>
#include <atomic>
#include <cstdint>
#include <mutex>
#include <vector>

// Lock-free SPSC AAudio output with Dynamic Rate Control (DRC),
// 4-point Hermite interpolation, DC blocker, Warm Analog LPF,
// Real Mono Speaker voicing, and clickless fades.
class AndroidSound
{
public:
	AndroidSound();
	~AndroidSound();

	bool Init(uint32_t rate = 44100);
	void Cleanup();

	void Mute(bool mute);
	void SetDspConfig(bool enableWarmLpf, bool enableMono);
	void SetFastForwardDrc(bool enabled);
	void StartStream();
	void StopStream();
	void EnsureActive();
	void ReopenStream();
	void ClearBuffer();

	// Producer thread (emulation thread) - lock-free
	void PushSamples(const int16_t* interleavedStereo, int numFrames);
	int GetBufferedFrames() const;
	int GetTargetFrames() const { return targetFrames.load(std::memory_order_relaxed); }
	uint32_t GetSampleRate() const { return sampleRate; }

private:
	bool OpenStream();
	void CloseStream();
	void UpdateFilterCoeffs(int32_t fs);

	static aaudio_data_callback_result_t DataCallback(
		AAudioStream* stream, void* userData, void* audioData, int32_t numFrames);
	static void ErrorCallback(
		AAudioStream* stream, void* userData, aaudio_result_t error);

	static constexpr uint32_t kRingCapacityFrames = 16384; // power of 2
	static constexpr uint32_t kRingMask = kRingCapacityFrames - 1;
	static constexpr int kDefaultTargetFrames = 3528;      // ~80ms @ 44.1kHz
	static constexpr int kFadeSamples = 128;               // ~2.9ms @ 44.1kHz

	std::mutex streamMutex;
	AAudioStream* stream;
	uint32_t sampleRate;
	int32_t actualSampleRate;
	std::atomic<int> targetFrames{ kDefaultTargetFrames };

	std::atomic<bool> muted{ false };
	std::atomic<bool> warmLpfEnabled{ true };
	std::atomic<bool> monoEnabled{ false };
	std::atomic<bool> ffDrcEnabled{ false };
	std::atomic<bool> initialized{ false };
	std::atomic<bool> needRestart{ false };
	std::atomic<bool> flushRequested{ false };

	// Strict SPSC lock-free ring buffer indices (cache-line separated)
	std::vector<int16_t> ringBuffer;
	alignas(64) std::atomic<uint32_t> writeIdx{ 0 };
	alignas(64) std::atomic<uint32_t> readIdx{ 0 };

	// Consumer-only DRC & DSP state (accessed exclusively in DataCallback)
	double fracPos = 0.0;
	double baseRatio = 1.0;
	float smoothedErr = 0.0f;
	float dcPrevInL = 0.0f;
	float dcPrevInR = 0.0f;
	float dcPrevOutL = 0.0f;
	float dcPrevOutR = 0.0f;
	// Warm Analog LPF: Low-Mid Body Shelf (~360 Hz, +4.8 dB) + 4-Pole (24 dB/oct) Analog LPF (~3.6 kHz)
	float shelfAlpha = 0.046f;
	float shelfStateL = 0.0f;
	float shelfStateR = 0.0f;
	float lpf1B0 = 1.0f, lpf1B1 = 0.0f, lpf1B2 = 0.0f, lpf1A1 = 0.0f, lpf1A2 = 0.0f;
	float lpf2B0 = 1.0f, lpf2B1 = 0.0f, lpf2B2 = 0.0f, lpf2A1 = 0.0f, lpf2A2 = 0.0f;
	float lpf1Z1L = 0.0f, lpf1Z2L = 0.0f, lpf1Z1R = 0.0f, lpf1Z2R = 0.0f;
	float lpf2Z1L = 0.0f, lpf2Z2L = 0.0f, lpf2Z1R = 0.0f, lpf2Z2R = 0.0f;
	// Authentic Internal Chassis Mono Speaker Voicing (~280 Hz cabinet HPF + ~950 Hz box presence + ~2.9 kHz cone LPF)
	float monoHpfAlpha = 0.036f;
	float monoHpfLpState = 0.0f;
	float monoBpB0 = 0.0f, monoBpB1 = 0.0f, monoBpB2 = 0.0f, monoBpA1 = 0.0f, monoBpA2 = 0.0f;
	float monoBpZ1 = 0.0f, monoBpZ2 = 0.0f;
	float monoConeB0 = 1.0f, monoConeB1 = 0.0f, monoConeB2 = 0.0f, monoConeA1 = 0.0f, monoConeA2 = 0.0f;
	float monoConeZ1 = 0.0f, monoConeZ2 = 0.0f;
	float lastOutL = 0.0f;
	float lastOutR = 0.0f;
	int fadeInPos = 0;
	bool wasUnderrun = false;
};
