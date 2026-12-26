#pragma once

#include <atomic>
#include <cstdint>
#include <mutex>
#include <string>
#include <thread>
#include <vector>

#include "AndroidDraw.h"
#include "AndroidSound.h"

class AndroidCore
{
public:
	static constexpr int SPEED_NORMAL    = 0;
	static constexpr int SPEED_FF_2X_BGM = 1;
	static constexpr int SPEED_SKIP_MAX  = 2;

	static AndroidCore& Instance();

	bool Init(const char* romDir);
	void SetRomDir(const char* romDir);
	void SetUdFontConfig(bool enabled, const char* path);
	void ReloadRomsAndReset();
	void Cleanup();
	void Reset();

	void SetPaused(bool p);
	void SetSpeedMode(int mode);
	int GetSpeedMode() const { return speedMode.load(std::memory_order_acquire); }
	int GetActualSpeedX100() const { return actualSpeedX100.load(std::memory_order_acquire); }
	void SetFastForward(bool ff);
	bool IsInitialized() const { return initialized.load(std::memory_order_acquire); }
	bool IsPaused() const { return paused.load(std::memory_order_acquire); }
	bool IsFastForward() const { return speedMode.load(std::memory_order_acquire) != SPEED_NORMAL; }

	bool MountFdd(int drive, const char* path, bool readOnly);
	bool UnmountFdd(int drive);
	bool MountHdd(int slot, const char* path);
	bool UnmountHdd(int slot);
	bool MountCd(const char* path);
	bool UnmountCd();
	std::string GetFddPath(int drive);
	std::string GetHddPath(int slot);

	bool SaveSnapshot(const char* path);
	bool LoadSnapshot(const char* path);

	void SetMachineConfig(
		int cpuMultiple,
		int soundBoardId,
		int modelId,
		bool pegcEnabled,
		bool gdc5MHz,
		int extMemMb);

	void SetAudioConfig(bool warmLpf, bool monoOutput);

	void SetKey(int source, int scancode, bool pressed);
	bool ToggleLockKey(int scancode);
	void ClearKeys(int source);

	void SetPadState(int direction, int button);
	void SetMouseEnabled(bool enabled);
	void AddMouseDelta(int dx, int dy);
	void SetMouseButtons(int btnMask);

	void EnsureAudioActive();
	void ReopenAudio();

	uint32_t GetStatusFlags();
	uint32_t GetRomStatus();

	void OnFddAccess(uint8_t drv);
	void OnHddAccess(uint8_t drv);
	void SubmitFrame(const void* data, int w, int h, int bpp);
	uint8_t GetJoyStat() const { return joyStat.load(std::memory_order_acquire); }

	AndroidDraw* GetDraw() { return &drawDev; }

private:
	AndroidCore();
	~AndroidCore();
	AndroidCore(const AndroidCore&) = delete;
	AndroidCore& operator=(const AndroidCore&) = delete;

	void EmulationThreadMain();
	void FlushPendingInputsLocked();
	void ConfigureFontPathLocked();
	void CaptureBaseFontRomLocked();
	void ApplyUdFontOverlayLocked();
	void RefreshRomStatusLocked(const std::string& dir);
	void ApplyLiveClockAndAudioScaleLocked(uint32_t targetMultiple, int audioSpeedDiv);
	static uint64_t NowUs();

	std::recursive_mutex vmMutex;
	std::mutex romStatusMutex;
	std::thread emuThread;

	std::atomic<bool> initialized;
	std::atomic<bool> shouldTerminate;
	std::atomic<bool> paused;
	std::atomic<int> speedMode;
	std::atomic<int> actualSpeedX100;
	std::atomic<uint32_t> vmClockEpoch;
	std::atomic<int> vmMutexWaiters;
	std::atomic<uint32_t> cachedRomStatusMask;

	std::atomic<uint8_t> joyStat;
	std::atomic<uint64_t> fdd1AccessUntilUs;
	std::atomic<uint64_t> fdd2AccessUntilUs;
	std::atomic<uint64_t> hddAccessUntilUs;
	std::atomic<uint32_t> cachedVmStatusFlags;

	struct PendingKeyEvent
	{
		uint8_t scancode;
		bool pressed;
		bool isToggle;
	};

	std::mutex keyMutex;
	bool touchKeys[128];
	bool hwKeys[128];

	std::mutex inputMutex;
	std::vector<PendingKeyEvent> pendingKeyEvents;
	int pendingMouseDx;
	int pendingMouseDy;
	bool pendingMouseEnableDirty;
	bool pendingMouseEnabled;
	bool pendingMouseBtnDirty;
	int pendingMouseBtnMask;

	std::string romDirectory;
	std::string loadedFontFile;
	bool udFontEnabled = false;
	std::string udFontBinPath;
	std::string loadedUdFontBinPath;
	std::vector<uint8_t> baseFontRom;
	std::vector<uint8_t> udFontData;
	std::vector<uint8_t> udFontMask;
	bool mouseEnabled;
	int mouseBtnMask;

	AndroidDraw drawDev;
	AndroidSound soundDev;
};
