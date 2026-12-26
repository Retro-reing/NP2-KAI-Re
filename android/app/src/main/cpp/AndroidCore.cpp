#include "AndroidCore.h"

#include <android/log.h>
#include <algorithm>
#include <chrono>
#include <cstdio>
#include <cstring>
#include <dirent.h>
#include <strings.h>
#include <sys/resource.h>
#include <sys/stat.h>
#include <unistd.h>
#include <vector>

extern "C" {
#include <compiler.h>
#include <common/strres.h>
#include <dosio.h>
#include <np2.h>
#include <pccore.h>
#include <cpucore.h>
#include <statsave.h>
#include <io/iocore.h>
#include <io/dmac.h>
#include <nevent.h>
#include <vram/scrndraw.h>
#include <vram/maketext.h>
#include <sound/sound.h>
#include <sound/s98.h>
#include <sound/fmboard.h>
#include <sound/opna.h>
#include <sound/pcm86.h>
#include <sound/cs4231.h>
#include <sound/beep.h>
#include <cbus/mpu98ii.h>
#if defined(SUPPORT_SMPU98)
#include <cbus/smpu98.h>
#endif
#include <fdd/diskdrv.h>
#include <fdd/sxsi.h>
#include <diskimage/fddfile.h>
#include <font/font.h>
#include "fontmng.h"
#include <keystat.h>
#include <cbus/ideio.h>
#include <commng.h>
#include <sysmng.h>
#include <taskmng.h>
#include <inputmng.h>
#include <mousemng.h>
#include <scrnmng.h>
#include <soundmng.h>
#include <joymng.h>
#include <io/gdc.h>
#if defined(CPUCORE_IA32)
#include <ia32/paging.h>
#endif
#if defined(SUPPORT_WAB)
#include <wab/wab.h>
#endif
#if defined(SUPPORT_CL_GD5430)
#include <wab/cirrus_vga_extern.h>
#endif

extern int sxsi_unittbl[];
int np2_android_pull_audio(int16_t* dst, int maxFrames);
void android_opna_timer_set_scale(int scale);
} // extern "C"

extern "C" void android_draw_submit_frame(const void* data, int w, int h, int bpp)
{
	AndroidCore::Instance().SubmitFrame(data, w, h, bpp);
}

extern "C" uint8_t android_joy_get_stat(void)
{
	return AndroidCore::Instance().GetJoyStat();
}

extern "C" void android_on_fdd_access(UINT8 drv)
{
	AndroidCore::Instance().OnFddAccess(drv);
}

extern "C" void android_on_hdd_access(UINT8 drv)
{
	AndroidCore::Instance().OnHddAccess(drv);
}

namespace {

bool FileExistsCaseInsensitive(const std::string& dir, const char* targetName, std::string* outFullPath = nullptr)
{
	if (dir.empty() || !targetName)
		return false;

	DIR* d = opendir(dir.c_str());
	if (!d)
		return false;

	bool found = false;
	struct dirent* ent;
	while ((ent = readdir(d)) != nullptr)
	{
		if (strcasecmp(ent->d_name, targetName) == 0)
		{
			if (outFullPath)
			{
				*outFullPath = dir;
				if (outFullPath->back() != '/')
					outFullPath->push_back('/');
				outFullPath->append(ent->d_name);
			}
			found = true;
			break;
		}
	}
	closedir(d);
	return found;
}

bool RestoreSavedMemoryRange(const char* path, uint32_t offset, uint32_t length)
{
	if (!path || !path[0])
		return false;

	FILE* fp = std::fopen(path, "rb");
	if (!fp)
		return false;

	// Skip NP2FHDR (16-byte name + 28-byte vername + 4-byte ver = 48 bytes).
	if (std::fseek(fp, 48, SEEK_SET) != 0)
	{
		std::fclose(fp);
		return false;
	}

	struct {
		char index[10];
		uint16_t ver;
		uint32_t size;
	} __attribute__((packed)) ent;

	static_assert(sizeof(ent) == 16, "NP2FENT must be 16 bytes");

	bool restored = false;
	while (std::fread(&ent, 1, sizeof(ent), fp) == sizeof(ent))
	{
		if (std::memcmp(ent.index, "TERMINATE", 9) == 0)
			break;

		long secDataPos = std::ftell(fp);
		if (secDataPos < 0)
			break;

		if (std::memcmp(ent.index, "MEMORY", 6) == 0 && ent.index[6] == '\0')
		{
			if (ent.size >= offset + length)
			{
				if (std::fseek(fp, secDataPos + static_cast<long>(offset), SEEK_SET) == 0)
				{
					size_t nread = std::fread(mem + offset, 1, length, fp);
					restored = (nread == length);
				}
			}
			break;
		}

		long paddedSize = static_cast<long>((ent.size + 15u) & ~15u);
		if (std::fseek(fp, secDataPos + paddedSize, SEEK_SET) != 0)
			break;
	}

	std::fclose(fp);
	return restored;
}

uint32_t ReadLeU32(const uint8_t* p)
{
	return static_cast<uint32_t>(p[0]) |
		(static_cast<uint32_t>(p[1]) << 8) |
		(static_cast<uint32_t>(p[2]) << 16) |
		(static_cast<uint32_t>(p[3]) << 24);
}

#if defined(CPUCORE_IA32) && defined(USE_FPU)
struct LegacyFpuStatS {
	UINT8       top;
	UINT8       pc;
	UINT8       rc;
	UINT8       dmy[1];
	FP_REG      reg[FPU_REG_NUM + 1];
	FP_TAG      tag[FPU_REG_NUM + 1];
	FP_RND      round;
	FP_INT_REG  reserved_fpu1[FPU_REG_NUM + 1];
	UINT8       reserved_fpu2[FPU_REG_NUM + 1];
#ifdef USE_SSE
	XMM_REG     xmm_reg[XMM_REG_NUM + 1];
#endif
#ifdef USE_MMX
	UINT8       mmxenable;
#endif
};

struct LegacyI386Stat {
	CPU_REGS        cpu_regs;
	CPU_SYSREGS     cpu_sysregs;
	CPU_STAT        cpu_stat;
	CPU_INST        cpu_inst;
	CPU_INST        cpu_inst_default;
	FPU_REGS_S      fpu_regs;
	LegacyFpuStatS  fpu_stat;
	UINT8           cpu_type;
	UINT8           itfbank;
	UINT16          ram_d0;
	SINT32          remainclock;
	SINT32          baseclock;
	UINT32          clock;
#if defined(USE_TSC)
	UINT64          cpu_tsc;
#endif
};
static_assert(sizeof(LegacyI386Stat) > sizeof(I386STAT), "LegacyI386Stat must be larger than current I386STAT");
#endif

// Automatically migrates legacy .np2 snapshots containing:
//  1) CPU286 with SUPPORT_FPU_DOSBOX2_COMPATIBLE padding in FPU_STAT_S
//  2) FMBOARD with legacy FMGen data (without linking any FMGen code)
// Returns true and sets outTempPath when a migrated temporary file was created.
bool TryCreateCompatibleSnapshot(const char* srcPath, std::string& outTempPath)
{
	outTempPath.clear();
	if (!srcPath || !srcPath[0])
		return false;

	FILE* fp = std::fopen(srcPath, "rb");
	if (!fp)
		return false;

	uint8_t header[48];
	if (std::fread(header, 1, sizeof(header), fp) != sizeof(header))
	{
		std::fclose(fp);
		return false;
	}

	struct Ent {
		char index[10];
		uint16_t ver;
		uint32_t size;
	} __attribute__((packed));
	static_assert(sizeof(Ent) == 16, "NP2FENT must be 16 bytes");

	struct RawSection {
		Ent ent;
		std::vector<uint8_t> data;
	};

	std::vector<RawSection> sections;
	int cpuSectionIdx = -1;
	int fmSectionIdx = -1;
	bool sawTerminate = false;

	Ent ent;
	while (std::fread(&ent, 1, sizeof(ent), fp) == sizeof(ent))
	{
		if (std::memcmp(ent.index, "TERMINATE", 9) == 0)
		{
			RawSection term;
			term.ent = ent;
			sections.push_back(std::move(term));
			sawTerminate = true;
			break;
		}
		if (ent.size > 64u * 1024u * 1024u)
		{
			std::fclose(fp);
			return false;
		}
		uint32_t padded = (ent.size + 15u) & ~15u;
		RawSection sec;
		sec.ent = ent;
		sec.data.resize(ent.size);
		if (ent.size > 0 && std::fread(sec.data.data(), 1, ent.size, fp) != ent.size)
		{
			std::fclose(fp);
			return false;
		}
		uint32_t padLen = padded - ent.size;
		if (padLen > 0)
		{
			uint8_t padBuf[16];
			if (std::fread(padBuf, 1, padLen, fp) != padLen)
			{
				std::fclose(fp);
				return false;
			}
		}
		if (std::memcmp(sec.ent.index, "CPU286", 6) == 0 && sec.ent.index[6] == '\0')
		{
			cpuSectionIdx = static_cast<int>(sections.size());
		}
		else if (std::memcmp(sec.ent.index, "FMBOARD", 7) == 0 && sec.ent.index[7] == '\0')
		{
			fmSectionIdx = static_cast<int>(sections.size());
		}
		sections.push_back(std::move(sec));
	}
	std::fclose(fp);

	if (!sawTerminate)
		return false;

	bool migratedCpu = false;
	size_t cpuOldSize = 0;
#if defined(CPUCORE_IA32) && defined(USE_FPU)
	if (cpuSectionIdx >= 0)
	{
		auto& cpuSec = sections[static_cast<size_t>(cpuSectionIdx)];
		if (cpuSec.data.size() == sizeof(LegacyI386Stat))
		{
			cpuOldSize = cpuSec.data.size();
			LegacyI386Stat oldCpu;
			std::memcpy(&oldCpu, cpuSec.data.data(), sizeof(oldCpu));

			I386STAT newCpu{};
			newCpu.cpu_regs = oldCpu.cpu_regs;
			newCpu.cpu_sysregs = oldCpu.cpu_sysregs;
			newCpu.cpu_stat = oldCpu.cpu_stat;
			newCpu.cpu_inst = oldCpu.cpu_inst;
			newCpu.cpu_inst_default = oldCpu.cpu_inst_default;
			newCpu.fpu_regs = oldCpu.fpu_regs;
			newCpu.fpu_stat.top = oldCpu.fpu_stat.top;
			newCpu.fpu_stat.pc = oldCpu.fpu_stat.pc;
			newCpu.fpu_stat.rc = oldCpu.fpu_stat.rc;
			std::memcpy(newCpu.fpu_stat.dmy, oldCpu.fpu_stat.dmy, sizeof(newCpu.fpu_stat.dmy));
			std::memcpy(newCpu.fpu_stat.reg, oldCpu.fpu_stat.reg, sizeof(newCpu.fpu_stat.reg));
			std::memcpy(newCpu.fpu_stat.tag, oldCpu.fpu_stat.tag, sizeof(newCpu.fpu_stat.tag));
			newCpu.fpu_stat.round = oldCpu.fpu_stat.round;
#ifdef USE_SSE
			std::memcpy(newCpu.fpu_stat.xmm_reg, oldCpu.fpu_stat.xmm_reg, sizeof(newCpu.fpu_stat.xmm_reg));
#endif
#ifdef USE_MMX
			newCpu.fpu_stat.mmxenable = oldCpu.fpu_stat.mmxenable;
#endif
			newCpu.cpu_type = oldCpu.cpu_type;
			newCpu.itfbank = oldCpu.itfbank;
			newCpu.ram_d0 = oldCpu.ram_d0;
			newCpu.remainclock = oldCpu.remainclock;
			newCpu.baseclock = oldCpu.baseclock;
			newCpu.clock = oldCpu.clock;
#if defined(USE_TSC)
			newCpu.cpu_tsc = oldCpu.cpu_tsc;
#endif
			cpuSec.data.resize(sizeof(I386STAT));
			std::memcpy(cpuSec.data.data(), &newCpu, sizeof(I386STAT));
			cpuSec.ent.size = static_cast<uint32_t>(sizeof(I386STAT));
			migratedCpu = true;
		}
	}
#endif

	bool migratedFm = false;
	size_t fmExtra = 0;
	unsigned fmSoundId = 0;
	if (fmSectionIdx >= 0)
	{
		const auto& payload = sections[static_cast<size_t>(fmSectionIdx)].data;
		const size_t sidSize = sizeof(SOUNDID);
		if (payload.size() >= sidSize * 2 + sizeof(g_opna[0].s))
		{
			SOUNDID firstId = static_cast<SOUNDID>(ReadLeU32(payload.data()));
			if (firstId == SOUNDID_INVALID)
			{
				SOUNDID nSoundID = static_cast<SOUNDID>(ReadLeU32(payload.data() + sidSize));
				fmSoundId = static_cast<unsigned>(nSoundID);

				bool singleOpnaSupported = false;
				bool hasPcm86 = false;
				bool hasCs4231 = false;
				bool hasOpl3 = false;
				bool hasSb16 = false;

				switch (nSoundID)
				{
					case SOUNDID_PC_9801_26K:
					case SOUNDID_LITTLEORCHESTRAL:
					case SOUNDID_SPEAKBOARD:
						singleOpnaSupported = true;
						break;
					case SOUNDID_PC_9801_86:
					case SOUNDID_PC_9801_86_ADPCM:
						singleOpnaSupported = true;
						hasPcm86 = true;
						break;
					case SOUNDID_PC_9801_86_WSS:
					case SOUNDID_WAVESTAR:
						singleOpnaSupported = true;
						hasPcm86 = true;
						hasCs4231 = true;
						break;
					case SOUNDID_MATE_X_PCM:
						singleOpnaSupported = true;
						hasCs4231 = true;
						break;
					case SOUNDID_PC_9801_118:
						singleOpnaSupported = true;
						hasOpl3 = true;
						hasCs4231 = true;
						break;
#if defined(SUPPORT_SOUND_SB16)
					case SOUNDID_PC_9801_86_SB16:
						singleOpnaSupported = true;
						hasPcm86 = true;
						hasOpl3 = true;
						hasSb16 = true;
						break;
					case SOUNDID_PC_9801_86_WSS_SB16:
						singleOpnaSupported = true;
						hasPcm86 = true;
						hasCs4231 = true;
						hasOpl3 = true;
						hasSb16 = true;
						break;
#endif
					default:
						break;
				}

				if (singleOpnaSupported)
				{
					const size_t afterS = sidSize * 2 + sizeof(g_opna[0].s);
					decltype(g_opna[0].s) opnaS;
					std::memcpy(&opnaS, payload.data() + sidSize * 2, sizeof(opnaS));
					const size_t adpcmLen = (opnaS.cCaps & OPNA_HAS_ADPCM) ? sizeof(g_opna[0].adpcm) : 0;

					size_t extra = 0;
					bool matched = false;

					if (!hasOpl3)
					{
						size_t cleanSize = afterS + adpcmLen;
						if (hasPcm86) cleanSize += 4 + sizeof(g_pcm86);
						if (hasCs4231) cleanSize += 4 + sizeof(cs4231);
#if defined(SUPPORT_SOUND_SB16)
						if (hasSb16) cleanSize += 4 + sizeof(g_sb16);
#endif
						if (payload.size() > cleanSize)
						{
							size_t candExtra = payload.size() - cleanSize;
							uint8_t enableFlag = payload[afterS];
							if ((enableFlag == 0 && candExtra == 1) || (enableFlag == 1 && candExtra > 1))
							{
								size_t cur = afterS + candExtra + adpcmLen;
								bool lengthsOk = true;
								if (hasPcm86)
								{
									if (cur + 4 > payload.size() || ReadLeU32(payload.data() + cur) != sizeof(g_pcm86))
										lengthsOk = false;
									cur += 4 + sizeof(g_pcm86);
								}
								if (lengthsOk && hasCs4231)
								{
									if (cur + 4 > payload.size() || ReadLeU32(payload.data() + cur) != sizeof(cs4231))
										lengthsOk = false;
									cur += 4 + sizeof(cs4231);
								}
#if defined(SUPPORT_SOUND_SB16)
								if (lengthsOk && hasSb16)
								{
									if (cur + 4 > payload.size() || ReadLeU32(payload.data() + cur) != sizeof(g_sb16))
										lengthsOk = false;
									cur += 4 + sizeof(g_sb16);
								}
#endif
								if (lengthsOk && cur == payload.size())
								{
									extra = candExtra;
									matched = true;
								}
							}
						}
					}
					else if (hasCs4231 && !hasPcm86 && !hasSb16)
					{
						if (!(afterS + adpcmLen + 4 <= payload.size() &&
							ReadLeU32(payload.data() + afterS + adpcmLen) == sizeof(cs4231)))
						{
							uint8_t enableFlag = payload[afterS];
							if (enableFlag == 0)
							{
								if (afterS + 1 + adpcmLen + 4 + sizeof(cs4231) < payload.size() &&
									ReadLeU32(payload.data() + afterS + 1 + adpcmLen) == sizeof(cs4231))
								{
									extra = 1;
									matched = true;
								}
							}
							else if (enableFlag == 1 && payload.size() > afterS + adpcmLen + 4 + sizeof(cs4231) + 64)
							{
								size_t maxExtra = payload.size() - afterS - adpcmLen - 4 - sizeof(cs4231);
								for (size_t cand = 64; cand < maxExtra; ++cand)
								{
									size_t pos = afterS + cand + adpcmLen;
									if (pos + 4 + sizeof(cs4231) < payload.size() &&
										ReadLeU32(payload.data() + pos) == sizeof(cs4231))
									{
										extra = cand;
										matched = true;
										break;
									}
								}
							}
						}
					}

					if (matched && extra > 0)
					{
						std::vector<uint8_t> migratedPayload;
						migratedPayload.reserve(payload.size() - extra);
						migratedPayload.insert(migratedPayload.end(), payload.begin(), payload.begin() + static_cast<ptrdiff_t>(afterS));
						migratedPayload.insert(migratedPayload.end(), payload.begin() + static_cast<ptrdiff_t>(afterS + extra), payload.end());

						auto& fmSec = sections[static_cast<size_t>(fmSectionIdx)];
						fmSec.data = std::move(migratedPayload);
						fmSec.ent.size = static_cast<uint32_t>(fmSec.data.size());
						fmExtra = extra;
						migratedFm = true;
					}
				}
			}
		}
	}

	if (!migratedCpu && !migratedFm)
		return false;

	std::string tmpPath = std::string(srcPath) + ".compat_tmp";
	FILE* outFp = std::fopen(tmpPath.c_str(), "wb");
	if (!outFp)
		return false;

	bool ok = (std::fwrite(header, 1, sizeof(header), outFp) == sizeof(header));
	static const uint8_t kZeros[16] = {};
	for (const auto& sec : sections)
	{
		if (!ok) break;
		ok = (std::fwrite(&sec.ent, 1, sizeof(sec.ent), outFp) == sizeof(sec.ent));
		if (ok && !sec.data.empty())
		{
			ok = (std::fwrite(sec.data.data(), 1, sec.data.size(), outFp) == sec.data.size());
		}
		if (ok)
		{
			uint32_t padLen = (0u - sec.ent.size) & 15u;
			if (padLen > 0)
			{
				ok = (std::fwrite(kZeros, 1, padLen, outFp) == padLen);
			}
		}
	}
	std::fclose(outFp);

	if (!ok)
	{
		std::remove(tmpPath.c_str());
		return false;
	}

	outTempPath = std::move(tmpPath);
	__android_log_print(
		ANDROID_LOG_INFO,
		"NP2Core",
		"Migrated legacy snapshot (cpu=%d %zu->%zu, fm=%d -%zu bytes, soundID=0x%x)",
		migratedCpu ? 1 : 0,
		cpuOldSize,
		static_cast<size_t>(sizeof(I386STAT)),
		migratedFm ? 1 : 0,
		fmExtra,
		fmSoundId);
	return true;
}

// Status flag bits matching NP2Native.kt
constexpr uint32_t STATUS_FD1_ACTIVE   = 1u << 0;
constexpr uint32_t STATUS_FD2_ACTIVE   = 1u << 1;
constexpr uint32_t STATUS_HDD_ACTIVE   = 1u << 2;
constexpr uint32_t STATUS_FD1_HD       = 1u << 3;
constexpr uint32_t STATUS_FD2_HD       = 1u << 4;
constexpr uint32_t STATUS_HDD_MOUNTED  = 1u << 5;
constexpr uint32_t STATUS_FD1_MOUNTED  = 1u << 6;
constexpr uint32_t STATUS_FD2_MOUNTED  = 1u << 7;
constexpr uint32_t STATUS_CAPS_LED     = 1u << 8;
constexpr uint32_t STATUS_KANA_LED     = 1u << 9;
constexpr uint32_t STATUS_PAUSED       = 1u << 10;
constexpr uint32_t STATUS_FAST_FORWARD = 1u << 11;
constexpr uint32_t STATUS_SKIP_MODE    = 1u << 12;

// ROM status bits matching NP2Native.kt
constexpr uint32_t ROM_BIOS  = 1u << 0;
constexpr uint32_t ROM_FONT  = 1u << 1;
constexpr uint32_t ROM_ITF   = 1u << 2;
constexpr uint32_t ROM_SOUND = 1u << 3;
constexpr uint32_t ROM_RHYTHM = 1u << 4;

struct UiVmLock
{
	std::atomic<int>& waiters;
	std::unique_lock<std::recursive_mutex> lock;

	UiVmLock(std::recursive_mutex& m, std::atomic<int>& w)
		: waiters(w), lock(m, std::defer_lock)
	{
		waiters.fetch_add(1, std::memory_order_acq_rel);
		lock.lock();
		waiters.fetch_sub(1, std::memory_order_acq_rel);
	}
};

} // namespace

AndroidCore& AndroidCore::Instance()
{
	static AndroidCore instance;
	return instance;
}

AndroidCore::AndroidCore()
	: initialized(false), shouldTerminate(false), paused(false),
	  speedMode(SPEED_NORMAL), actualSpeedX100(100), vmClockEpoch(0),
	  vmMutexWaiters(0), cachedRomStatusMask(0),
	  joyStat(0xff), fdd1AccessUntilUs(0), fdd2AccessUntilUs(0), hddAccessUntilUs(0),
	  cachedVmStatusFlags(0),
	  pendingMouseDx(0), pendingMouseDy(0),
	  pendingMouseEnableDirty(false), pendingMouseEnabled(false),
	  pendingMouseBtnDirty(false), pendingMouseBtnMask(0),
	  mouseEnabled(false), mouseBtnMask(0)
{
	memset(touchKeys, 0, sizeof(touchKeys));
	memset(hwKeys, 0, sizeof(hwKeys));
}

AndroidCore::~AndroidCore()
{
	Cleanup();
}

uint64_t AndroidCore::NowUs()
{
	auto now = std::chrono::steady_clock::now().time_since_epoch();
	return static_cast<uint64_t>(std::chrono::duration_cast<std::chrono::microseconds>(now).count());
}

void AndroidCore::ConfigureFontPathLocked()
{
	std::string found;
	if (FileExistsCaseInsensitive(romDirectory, "font.bmp", &found) ||
	    FileExistsCaseInsensitive(romDirectory, "FONT.ROM", &found) ||
	    FileExistsCaseInsensitive(romDirectory, "font.rom", &found))
	{
		milstr_ncpy(np2cfg.fontfile, found.c_str(), sizeof(np2cfg.fontfile));
	}
	else
	{
		np2cfg.fontfile[0] = '\0';
	}
}

namespace {

inline bool IsGaijiOffset(uint32_t off)
{
	return off < 0x80000u && ((off & 0x7FFu) >= 0x560u && (off & 0x7FFu) < 0x580u);
}

} // namespace

void AndroidCore::CaptureBaseFontRomLocked()
{
	baseFontRom.assign(fontrom, fontrom + FONTMEMORYSIZE);
}

void AndroidCore::ApplyUdFontOverlayLocked()
{
	if (baseFontRom.size() != FONTMEMORYSIZE)
		return;

	constexpr uint32_t kFontSize = FONTMEMORYSIZE; // 0x84000
	constexpr uint32_t kMaskSize = kFontSize / 8u / 8u; // 0x2100

	auto restoreBase = [&]() {
		for (uint32_t chunk = 0; chunk < kFontSize / 8u; ++chunk)
		{
			const uint32_t base = chunk * 8u;
			if (!IsGaijiOffset(base))
			{
				std::memcpy(fontrom + base, baseFontRom.data() + base, 8);
			}
		}
	};

	auto triggerRedraw = [&]() {
		tramflag.renewal = 1;
		cgwindow.writable |= 0x80;
		gdcs.textdisp |= GDCSCRN_ALLDRAW2;
		gdcs.grphdisp |= GDCSCRN_ALLDRAW2;
		scrndraw_redraw();
	};

	if (!udFontEnabled || udFontBinPath.empty())
	{
		restoreBase();
		triggerRedraw();
		__android_log_print(ANDROID_LOG_INFO, "NP2Core", "PC-98 UD Font: OFF (restored base font)");
		return;
	}

	if (loadedUdFontBinPath != udFontBinPath ||
	    udFontData.size() != kFontSize ||
	    udFontMask.size() != kMaskSize)
	{
		FILE* fp = std::fopen(udFontBinPath.c_str(), "rb");
		if (!fp)
		{
			__android_log_print(ANDROID_LOG_WARN, "NP2Core", "PC-98 UD Font: failed to open '%s'", udFontBinPath.c_str());
			restoreBase();
			triggerRedraw();
			return;
		}
		std::vector<uint8_t> data(kFontSize);
		std::vector<uint8_t> mask(kMaskSize);
		const size_t nData = std::fread(data.data(), 1, kFontSize, fp);
		const size_t nMask = std::fread(mask.data(), 1, kMaskSize, fp);
		std::fclose(fp);
		if (nData != kFontSize || nMask != kMaskSize)
		{
			__android_log_print(ANDROID_LOG_WARN, "NP2Core",
				"PC-98 UD Font: short read (%zu + %zu != %u)", nData, nMask, kFontSize + kMaskSize);
			restoreBase();
			triggerRedraw();
			return;
		}
		udFontData.swap(data);
		udFontMask.swap(mask);
		loadedUdFontBinPath = udFontBinPath;
	}

	for (uint32_t chunk = 0; chunk < kFontSize / 8u; ++chunk)
	{
		const uint32_t base = chunk * 8u;
		if (IsGaijiOffset(base))
			continue;
		const bool masked = (udFontMask[chunk >> 3] & (1u << (chunk & 7u))) != 0;
		const uint8_t* src = masked ? (udFontData.data() + base) : (baseFontRom.data() + base);
		std::memcpy(fontrom + base, src, 8);
	}

	// Fallback for HLE-only users (base Ku 8 keisen all zeros): use UD Ku 8 box-drawing lines if base is empty.
	for (uint32_t l = 0x21u; l <= 0x40u; ++l)
	{
		const uint32_t offL = (l << 12) + ((0x28u - 0x20u) << 4);
		const uint32_t offR = offL + 0x800u;
		bool baseEmpty = true;
		for (uint32_t y = 0; y < 16u; ++y)
		{
			if (baseFontRom[offL + y] != 0 || baseFontRom[offR + y] != 0)
			{
				baseEmpty = false;
				break;
			}
		}
		if (!baseEmpty)
			continue;
		bool udHasInk = false;
		for (uint32_t y = 0; y < 16u; ++y)
		{
			if (udFontData[offL + y] != 0 || udFontData[offR + y] != 0)
			{
				udHasInk = true;
				break;
			}
		}
		if (udHasInk)
		{
			std::memcpy(fontrom + offL, udFontData.data() + offL, 16);
			std::memcpy(fontrom + offR, udFontData.data() + offR, 16);
		}
	}

	triggerRedraw();
	__android_log_print(ANDROID_LOG_INFO, "NP2Core", "PC-98 UD Font: ON (applied masked overlay)");
}

void AndroidCore::SetUdFontConfig(bool enabled, const char* path)
{
	UiVmLock lock(vmMutex, vmMutexWaiters);
	udFontEnabled = enabled;
	udFontBinPath = path ? path : "";
	if (initialized.load(std::memory_order_acquire))
	{
		ApplyUdFontOverlayLocked();
	}
}

void AndroidCore::RefreshRomStatusLocked(const std::string& dir)
{
	std::lock_guard<std::mutex> rl(romStatusMutex);
	uint32_t mask = 0;
	if (!dir.empty())
	{
		if (FileExistsCaseInsensitive(dir, "bios.rom"))
			mask |= ROM_BIOS;
		if (FileExistsCaseInsensitive(dir, "font.bmp") ||
		    FileExistsCaseInsensitive(dir, "FONT.ROM") ||
		    FileExistsCaseInsensitive(dir, "font.rom"))
			mask |= ROM_FONT;
		if (FileExistsCaseInsensitive(dir, "itf.rom"))
			mask |= ROM_ITF;
		if (FileExistsCaseInsensitive(dir, "sound.rom") ||
		    FileExistsCaseInsensitive(dir, "sound86.rom") ||
		    FileExistsCaseInsensitive(dir, "sound26.rom") ||
		    FileExistsCaseInsensitive(dir, "sound118.rom"))
			mask |= ROM_SOUND;
		if (FileExistsCaseInsensitive(dir, "2608_bd.wav"))
			mask |= ROM_RHYTHM;
	}
	cachedRomStatusMask.store(mask, std::memory_order_release);
}

void AndroidCore::SetRomDir(const char* romDir)
{
	std::string dirCopy;
	{
		UiVmLock lock(vmMutex, vmMutexWaiters);
		romDirectory = romDir ? romDir : "";
		dirCopy = romDirectory;
		if (!romDirectory.empty())
		{
			std::string bios = romDirectory;
			if (bios.back() != '/')
				bios.push_back('/');
			milstr_ncpy(np2cfg.biospath, bios.c_str(), sizeof(np2cfg.biospath));
			file_setcd(np2cfg.biospath);
			ConfigureFontPathLocked();
		}
	}
	RefreshRomStatusLocked(dirCopy);
}

void AndroidCore::ReloadRomsAndReset()
{
	std::string dirCopy;
	{
		UiVmLock lock(vmMutex, vmMutexWaiters);
		dirCopy = romDirectory;
		if (!romDirectory.empty())
		{
			std::string bios = romDirectory;
			if (bios.back() != '/')
				bios.push_back('/');
			milstr_ncpy(np2cfg.biospath, bios.c_str(), sizeof(np2cfg.biospath));
			file_setcd(np2cfg.biospath);
			ConfigureFontPathLocked();
		}
		if (initialized.load(std::memory_order_acquire))
		{
			soundDev.ClearBuffer();
			android_opna_timer_set_scale(1);
			font_load(np2cfg.fontfile, TRUE, np2cfg.fontface);
			loadedFontFile = np2cfg.fontfile;
			CaptureBaseFontRomLocked();
			pccore_cfgupdate();
			pccore_reset();
			ApplyUdFontOverlayLocked();
			vmClockEpoch.fetch_add(1, std::memory_order_acq_rel);
		}
	}
	RefreshRomStatusLocked(dirCopy);
}

bool AndroidCore::Init(const char* romDir)
{
	std::lock_guard<std::recursive_mutex> lock(vmMutex);
	if (initialized.load(std::memory_order_acquire))
		return true;

	romDirectory = romDir ? romDir : "";

	dosio_init();

	std::string bios = romDirectory;
	if (!bios.empty() && bios.back() != '/')
		bios.push_back('/');
	milstr_ncpy(np2cfg.biospath, bios.c_str(), sizeof(np2cfg.biospath));
	file_setcd(np2cfg.biospath);
	ConfigureFontPathLocked();

	// Default PC-9821 high-compatibility config (256-color PEGC + 86/PCM sound)
	milstr_ncpy(np2cfg.model, str_VX, sizeof(np2cfg.model));
	np2cfg.baseclock = PCBASECLOCK25;
	np2cfg.multiple = 27; // ~66MHz
	np2cfg.grcg = 3; // EGC enabled
	np2cfg.color16 = 1;
	np2cfg.dipsw[0] = 0x3e;
	np2cfg.dipsw[1] = 0xe3;
	np2cfg.dipsw[2] = 0x7b;
	np2cfg.EXTMEM = 13;
	np2cfg.SOUND_SW = SOUNDID_PC_9801_86_WSS;
	np2cfg.samplingrate = 44100;
	np2cfg.delayms = 0;
	np2cfg.vol_master = 90;
	np2cfg.vol_fm = 64;
	np2cfg.vol_ssg = 50;
	np2cfg.vol_adpcm = 64;
	np2cfg.vol_pcm = 64;
	np2cfg.vol_rhythm = 50;
	np2cfg.fddequip = 3; // FDD1 & FDD2 enabled
	np2cfg.uPD72020 = 1;
	np2cfg.DISPSYNC = 1;
	np2cfg.RASTER = 1;
	np2cfg.usebios = 1;
#if defined(BIOS_IO_EMULATION)
	np2cfg.biosioemu = 0;
#endif
#if defined(SUPPORT_PEGC)
	np2cfg.usepegcplane = 1;
#endif
#if defined(SUPPORT_IDEIO)
	np2cfg.idetype[0] = SXSIDEV_HDD;
	np2cfg.idetype[1] = SXSIDEV_HDD;
	np2cfg.idetype[2] = SXSIDEV_CDROM;
	np2cfg.idetype[3] = SXSIDEV_NC;
#endif
#if defined(SUPPORT_FAST_MEMORYCHECK)
	np2cfg.memcheckspeed = 8;
#endif

	draw32bit = 1;

	fontmng_init();
	inputmng_init();
	keystat_initialize();
	mousemng_initialize();

	scrnmng_initialize();
	if (scrnmng_create(0) != SUCCESS)
	{
		__android_log_print(ANDROID_LOG_ERROR, "NP2Core", "scrnmng_create failed");
		return false;
	}

	soundmng_initialize();
	commng_initialize();
	sysmng_initialize();
	taskmng_initialize();

	pccore_init();
	loadedFontFile = np2cfg.fontfile;
	S98_init();
#if defined(SUPPORT_WAB)
	np2wab_init();
#endif
#if defined(SUPPORT_CL_GD5430)
	pc98_cirrus_vga_init();
#endif

	scrndraw_redraw();
	pccore_reset();
	CaptureBaseFontRomLocked();
	ApplyUdFontOverlayLocked();

	if (!soundDev.Init(44100))
	{
		__android_log_print(ANDROID_LOG_WARN, "NP2Core", "AndroidSound::Init failed, continuing silent");
	}

	shouldTerminate.store(false, std::memory_order_release);
	paused.store(false, std::memory_order_release);
	initialized.store(true, std::memory_order_release);
	RefreshRomStatusLocked(romDirectory);

	emuThread = std::thread(&AndroidCore::EmulationThreadMain, this);
	return true;
}

void AndroidCore::Cleanup()
{
	shouldTerminate.store(true, std::memory_order_release);
	if (emuThread.joinable())
		emuThread.join();

	std::lock_guard<std::recursive_mutex> lock(vmMutex);
	if (initialized.exchange(false, std::memory_order_acq_rel))
	{
		soundDev.Cleanup();
#if defined(SUPPORT_CL_GD5430)
		pc98_cirrus_vga_shutdown();
#endif
#if defined(SUPPORT_WAB)
		np2wab_shutdown();
#endif
		pccore_term();
		S98_trash();
		soundmng_deinitialize();
		sysmng_deinitialize();
		scrnmng_destroy();
	}
}

void AndroidCore::Reset()
{
	UiVmLock lock(vmMutex, vmMutexWaiters);
	if (!initialized.load(std::memory_order_acquire))
		return;
	{
		std::lock_guard<std::mutex> il(inputMutex);
		pendingKeyEvents.clear();
		pendingMouseDx = 0;
		pendingMouseDy = 0;
	}
	soundDev.ClearBuffer();
	android_opna_timer_set_scale(1);
	ConfigureFontPathLocked();
	if (loadedFontFile != np2cfg.fontfile)
	{
		font_load(np2cfg.fontfile, TRUE, np2cfg.fontface);
		loadedFontFile = np2cfg.fontfile;
		CaptureBaseFontRomLocked();
	}
	pccore_cfgupdate();
	pccore_reset();
	ApplyUdFontOverlayLocked();
	vmClockEpoch.fetch_add(1, std::memory_order_acq_rel);
}

void AndroidCore::ApplyLiveClockAndAudioScaleLocked(uint32_t targetMultiple, int audioSpeedDiv)
{
	if (targetMultiple < 1)
		targetMultiple = 1;

	if (pccore.multiple != targetMultiple)
	{
		UINT32 oldMult = pccore.multiple;
		pccore.multiple = targetMultiple;
		pccore.maxmultiple = targetMultiple;
		pccore.realclock = pccore.baseclock * pccore.multiple;
		pcm86_changeclock(oldMult);
		nevent_changeclock(oldMult, pccore.multiple);
		sound_changeclock();
		beep_changeclock();
		mpu98ii_changeclock();
#if defined(SUPPORT_SMPU98)
		smpu98_changeclock();
#endif
		keyboard_changeclock();
		mouseif_changeclock();
		gdc_updateclock();
	}

	sound_sync();
	sound_changeclock();
	if (audioSpeedDiv > 1)
	{
		UINT32 div = static_cast<UINT32>(audioSpeedDiv);
		if (soundcfg.hzbase >= div && (soundcfg.hzbase % div) == 0)
			soundcfg.hzbase /= div;
		else
			soundcfg.clockbase *= div;
		if (soundcfg.hzbase == 0)
			soundcfg.hzbase = 1;
		UINT32 minClk = (2 * soundcfg.clockbase) / soundcfg.hzbase;
		soundcfg.minclock = (minClk > 0) ? minClk : 1;
		android_opna_timer_set_scale(audioSpeedDiv);
	}
	else
	{
		android_opna_timer_set_scale(1);
	}
}

void AndroidCore::SetPaused(bool p)
{
	paused.store(p, std::memory_order_release);
	soundDev.Mute(p);
	if (p)
	{
		actualSpeedX100.store(0, std::memory_order_release);
		soundDev.StopStream();
	}
	else
	{
		soundDev.StartStream();
	}
}

void AndroidCore::SetSpeedMode(int mode)
{
	int clamped = SPEED_NORMAL;
	if (mode == SPEED_FF_2X_BGM || mode == SPEED_SKIP_MAX)
		clamped = mode;
	speedMode.store(clamped, std::memory_order_release);
}

void AndroidCore::SetFastForward(bool ff)
{
	SetSpeedMode(ff ? SPEED_FF_2X_BGM : SPEED_NORMAL);
}

void AndroidCore::EnsureAudioActive()
{
	if (initialized.load(std::memory_order_acquire) && !paused.load(std::memory_order_acquire))
	{
		soundDev.EnsureActive();
	}
}

void AndroidCore::ReopenAudio()
{
	if (initialized.load(std::memory_order_acquire) && !paused.load(std::memory_order_acquire))
	{
		soundDev.ReopenStream();
	}
}

void AndroidCore::SubmitFrame(const void* data, int w, int h, int bpp)
{
	drawDev.SubmitFrame(data, w, h, bpp);
}

void AndroidCore::OnFddAccess(uint8_t drv)
{
	uint64_t until = NowUs() + 180000ULL;
	if (drv == 0)
		fdd1AccessUntilUs.store(until, std::memory_order_release);
	else if (drv == 1)
		fdd2AccessUntilUs.store(until, std::memory_order_release);
}

void AndroidCore::OnHddAccess(uint8_t drv)
{
	(void)drv;
	hddAccessUntilUs.store(NowUs() + 180000ULL, std::memory_order_release);
}

void AndroidCore::EmulationThreadMain()
{
	setpriority(PRIO_PROCESS, 0, -4);
	constexpr int64_t kFramePeriodUs = 17730; // ~56.4 Hz PC-98 frame period
	int16_t audioScratch[1024 * 2];
	uint64_t nextFrameDeadline = NowUs() + kFramePeriodUs;

	int appliedMode = SPEED_NORMAL;
	uint32_t appliedEpoch = vmClockEpoch.load(std::memory_order_acquire);
	uint32_t ffMultiple = 12;
	int64_t avgFfExecUs = 10000;
	int ffAdaptCounter = 0;
	int ffFastStreak = 0;
	int ffDrawCounter = 0;

	uint64_t speedWindowStartUs = NowUs();
	uint32_t speedWindowFrames = 0;
	auto recordEmulatedFrames = [&](uint32_t count) {
		speedWindowFrames += count;
		uint64_t now = NowUs();
		uint64_t elapsedUs = now - speedWindowStartUs;
		if (elapsedUs >= 400000ULL)
		{
			uint64_t x100 = (static_cast<uint64_t>(speedWindowFrames) * static_cast<uint64_t>(kFramePeriodUs) * 100ULL) / elapsedUs;
			actualSpeedX100.store(static_cast<int>(x100), std::memory_order_release);
			speedWindowStartUs = now;
			speedWindowFrames = 0;
		}
	};

	while (!shouldTerminate.load(std::memory_order_acquire))
	{
		if (paused.load(std::memory_order_acquire))
		{
			std::this_thread::sleep_for(std::chrono::milliseconds(16));
			nextFrameDeadline = NowUs() + kFramePeriodUs;
			speedWindowStartUs = NowUs();
			speedWindowFrames = 0;
			continue;
		}

		if (vmMutexWaiters.load(std::memory_order_acquire) > 0)
		{
			std::this_thread::sleep_for(std::chrono::milliseconds(1));
		}

		int mode = speedMode.load(std::memory_order_acquire);
		uint32_t epoch = vmClockEpoch.load(std::memory_order_acquire);
		if (mode != appliedMode || epoch != appliedEpoch)
		{
			soundDev.SetFastForwardDrc(mode == SPEED_FF_2X_BGM);
			{
				std::lock_guard<std::recursive_mutex> lock(vmMutex);
				if (appliedMode == SPEED_SKIP_MAX && mode != SPEED_SKIP_MAX)
				{
					np2_android_pull_audio(audioScratch, 1024);
					soundDev.ClearBuffer();
				}
				if (mode == SPEED_NORMAL)
				{
					ApplyLiveClockAndAudioScaleLocked(np2cfg.multiple, 1);
				}
				else if (mode == SPEED_FF_2X_BGM)
				{
					ffMultiple = std::min<uint32_t>(np2cfg.multiple, 12u);
					avgFfExecUs = 10000;
					ffAdaptCounter = 0;
					ffFastStreak = 0;
					ffDrawCounter = 0;
					ApplyLiveClockAndAudioScaleLocked(ffMultiple, 2);
				}
				else if (mode == SPEED_SKIP_MAX)
				{
					soundDev.ClearBuffer();
					uint32_t skipMultiple = std::min<uint32_t>(np2cfg.multiple, 8u);
					ApplyLiveClockAndAudioScaleLocked(skipMultiple, 1);
				}
			}
			appliedMode = mode;
			appliedEpoch = epoch;
			nextFrameDeadline = NowUs() + kFramePeriodUs;
			speedWindowStartUs = NowUs();
			speedWindowFrames = 0;
		}

		if (mode == SPEED_SKIP_MAX)
		{
			uint32_t executed = 0;
			for (int i = 0; i < 4; ++i)
			{
				if (shouldTerminate.load(std::memory_order_acquire) ||
				    paused.load(std::memory_order_acquire) ||
				    speedMode.load(std::memory_order_acquire) != SPEED_SKIP_MAX ||
				    vmMutexWaiters.load(std::memory_order_acquire) > 0)
				{
					break;
				}
				std::lock_guard<std::recursive_mutex> lock(vmMutex);
				FlushPendingInputsLocked();
				joymng_sync();
				pccore_exec(i == 3 ? TRUE : FALSE);
				if (i == 3)
				{
					// Drain sndstream without pushing to soundDev so SKIP stays silent and doesn't stall stream buffers.
					np2_android_pull_audio(audioScratch, 1024);
				}
				++executed;
			}
			if (executed > 0)
			{
				recordEmulatedFrames(executed);
			}
			std::this_thread::sleep_for(std::chrono::milliseconds(1));
			nextFrameDeadline = NowUs() + kFramePeriodUs;
			continue;
		}

		int pulledFrames = 0;
		if (mode == SPEED_FF_2X_BGM)
		{
			const bool drawThisIter = ((ffDrawCounter++ & 1) == 0);
			uint64_t t0 = NowUs();
			{
				std::lock_guard<std::recursive_mutex> lock(vmMutex);
				FlushPendingInputsLocked();
				joymng_sync();
				pccore_exec(FALSE);
				joymng_sync();
				pccore_exec(drawThisIter ? TRUE : FALSE);
				pulledFrames = np2_android_pull_audio(audioScratch, 1024);
			}
			uint64_t execUs = NowUs() - t0;
			if (pulledFrames > 0)
			{
				soundDev.PushSamples(audioScratch, pulledFrames);
			}
			recordEmulatedFrames(2);

			avgFfExecUs = (avgFfExecUs * 7 + static_cast<int64_t>(execUs)) / 8;
			if (++ffAdaptCounter >= 5)
			{
				ffAdaptCounter = 0;
				const uint32_t minFfMult = std::min<uint32_t>(np2cfg.multiple, 4u);
				const uint32_t maxFfMult = std::min<uint32_t>(np2cfg.multiple, 16u);
				uint32_t nextMult = ffMultiple;
				if (avgFfExecUs > 13500 && ffMultiple > minFfMult)
				{
					nextMult = std::max<uint32_t>(minFfMult, (ffMultiple > 2u) ? (ffMultiple - 2u) : minFfMult);
					ffFastStreak = 0;
				}
				else if (avgFfExecUs < 6500 && ffMultiple < maxFfMult)
				{
					if (++ffFastStreak >= 30)
					{
						nextMult = std::min<uint32_t>(maxFfMult, ffMultiple + 1u);
						ffFastStreak = 0;
					}
				}
				else
				{
					ffFastStreak = 0;
				}
				if (nextMult != ffMultiple)
				{
					std::lock_guard<std::recursive_mutex> lock(vmMutex);
					ffMultiple = nextMult;
					ApplyLiveClockAndAudioScaleLocked(ffMultiple, 2);
				}
			}
		}
		else
		{
			uint64_t execStartUs = NowUs();
			{
				std::lock_guard<std::recursive_mutex> lock(vmMutex);
				FlushPendingInputsLocked();
				joymng_sync();
				pccore_exec(TRUE);
				pulledFrames = np2_android_pull_audio(audioScratch, 1024);
			}
			uint64_t execUs = NowUs() - execStartUs;
			if (execUs > 500000ULL)
			{
#if defined(CPUCORE_IA32)
				__android_log_print(
					ANDROID_LOG_WARN,
					"NP2Core",
					"Slow frame execUs=%llu CS=%04x EIP=%08x PM=%d VM86=%d HLT=%d base=%d rem=%d ready=%u",
					static_cast<unsigned long long>(execUs),
					static_cast<unsigned>(CPU_CS),
					static_cast<unsigned>(CPU_EIP),
					CPU_STAT_PM ? 1 : 0,
					CPU_STAT_VM86 ? 1 : 0,
					CPU_STAT_HLT ? 1 : 0,
					static_cast<int>(CPU_BASECLOCK),
					static_cast<int>(CPU_REMCLOCK),
					static_cast<unsigned>(g_nevent.readyevents));
#else
				__android_log_print(
					ANDROID_LOG_WARN,
					"NP2Core",
					"Slow frame execUs=%llu base=%d rem=%d ready=%u",
					static_cast<unsigned long long>(execUs),
					static_cast<int>(CPU_BASECLOCK),
					static_cast<int>(CPU_REMCLOCK),
					static_cast<unsigned>(g_nevent.readyevents));
#endif
			}
			if (pulledFrames > 0)
			{
				soundDev.PushSamples(audioScratch, pulledFrames);
			}
			recordEmulatedFrames(1);
		}

		// Audio-driven + deadline catch-up pacing anchored to AndroidSound target queue
		const int buffered = soundDev.GetBufferedFrames();
		const int tgt = soundDev.GetTargetFrames();
		if (buffered < tgt - 782)
		{
			// Buffer dipped by >= 1 frame (e.g. after heavy disk/HDI I/O): catch up immediately without sleeping
			nextFrameDeadline = NowUs() + kFramePeriodUs;
		}
		else
		{
			int64_t adjustUs = 0;
			if (buffered > tgt + 1564)
				adjustUs = +2000;
			else if (buffered < tgt - 256)
				adjustUs = -1500;

			uint64_t now = NowUs();
			int64_t sleepUs = static_cast<int64_t>(nextFrameDeadline) - static_cast<int64_t>(now) + adjustUs;
			if (sleepUs > 500 && sleepUs < 50000)
			{
				std::this_thread::sleep_for(std::chrono::microseconds(sleepUs));
			}
			else if (sleepUs < -40000)
			{
				nextFrameDeadline = NowUs();
			}
			nextFrameDeadline += kFramePeriodUs;
		}
	}
}

bool AndroidCore::MountFdd(int drive, const char* path, bool readOnly)
{
	if (drive < 0 || drive > 1 || !path || !path[0])
		return false;
	UiVmLock lock(vmMutex, vmMutexWaiters);
	if (!initialized.load(std::memory_order_acquire))
		return false;
	fdd_eject(static_cast<REG8>(drive));
	memset(&fddfile[drive].inf, 0, sizeof(fddfile[drive].inf));
	milstr_ncpy(np2cfg.fddfile[drive], path, sizeof(np2cfg.fddfile[drive]));
	diskdrv_readyfdd(static_cast<REG8>(drive), path, readOnly ? 1 : 0);
	bool ready = fdd_diskready(static_cast<REG8>(drive)) ? true : false;
	if (!ready)
	{
		np2cfg.fddfile[drive][0] = '\0';
	}
	return ready;
}

bool AndroidCore::UnmountFdd(int drive)
{
	if (drive < 0 || drive > 1)
		return false;
	UiVmLock lock(vmMutex, vmMutexWaiters);
	if (!initialized.load(std::memory_order_acquire))
		return false;
	diskdrv_setfdd(static_cast<REG8>(drive), nullptr, 0);
	return true;
}

bool AndroidCore::MountHdd(int slot, const char* path)
{
	if (slot < 0 || slot > 1 || !path || !path[0])
		return false;
	UiVmLock lock(vmMutex, vmMutexWaiters);
	if (!initialized.load(std::memory_order_acquire))
		return false;
#if defined(SUPPORT_IDEIO)
	np2cfg.idetype[slot] = SXSIDEV_HDD;
#endif
	diskdrv_setsxsi(static_cast<REG8>(slot), path);
	sxsi_setdevtype(static_cast<REG8>(slot), SXSIDEV_HDD);
	BRESULT res = sxsi_devopen(static_cast<REG8>(slot), path);
	return res == SUCCESS;
}

bool AndroidCore::UnmountHdd(int slot)
{
	if (slot < 0 || slot > 1)
		return false;
	UiVmLock lock(vmMutex, vmMutexWaiters);
	if (!initialized.load(std::memory_order_acquire))
		return false;
	diskdrv_setsxsi(static_cast<REG8>(slot), "");
	sxsi_devclose(static_cast<REG8>(slot));
	return true;
}

bool AndroidCore::MountCd(const char* path)
{
	if (!path || !path[0])
		return false;
	UiVmLock lock(vmMutex, vmMutexWaiters);
	if (!initialized.load(std::memory_order_acquire))
		return false;
#if defined(SUPPORT_IDEIO)
	np2cfg.idetype[2] = SXSIDEV_CDROM;
	milstr_ncpy(np2cfg.idecd[2], path, sizeof(np2cfg.idecd[2]));
	sxsi_setdevtype(2, SXSIDEV_CDROM);
	SXSIDEV sxsi = sxsi_getptr(2);
	if (sxsi)
	{
		if (sxsi->flag & SXSIFLAG_FILEOPENED)
		{
			ideio_notify(sxsi->drv, 0);
			(*sxsi->close)(sxsi);
		}
		if (sxsi->flag & SXSIFLAG_READY)
		{
			(*sxsi->destroy)(sxsi);
		}
		sxsi->flag = 0;
		if (sxsicd_open(sxsi, path) == SUCCESS)
		{
			file_cpyname(sxsi->fname, path, NELEMENTS(sxsi->fname));
			sxsi->flag = SXSIFLAG_READY | SXSIFLAG_FILEOPENED;
			ideio_mediachange(2);
			return true;
		}
	}
#endif
	return false;
}

bool AndroidCore::UnmountCd()
{
	UiVmLock lock(vmMutex, vmMutexWaiters);
	if (!initialized.load(std::memory_order_acquire))
		return false;
#if defined(SUPPORT_IDEIO)
	np2cfg.idecd[2][0] = '\0';
	sxsi_devopen(2, "");
#endif
	return true;
}

std::string AndroidCore::GetFddPath(int drive)
{
	if (drive < 0 || drive > 1)
		return {};
	UiVmLock lock(vmMutex, vmMutexWaiters);
	if (!initialized.load(std::memory_order_acquire))
		return {};
	if (!fdd_diskready(static_cast<REG8>(drive)))
		return {};
	const OEMCHAR* p = fdd_diskname(static_cast<REG8>(drive));
	return p ? std::string(p) : std::string();
}

std::string AndroidCore::GetHddPath(int slot)
{
	if (slot < 0 || slot > 1)
		return {};
	UiVmLock lock(vmMutex, vmMutexWaiters);
	if (!initialized.load(std::memory_order_acquire))
		return {};
	SXSIDEV sxsi = sxsi_getptr(static_cast<REG8>(slot));
	if (!sxsi || !(sxsi->flag & SXSIFLAG_READY))
		return {};
	const OEMCHAR* p = sxsi_getfilename(static_cast<REG8>(slot));
	return p ? std::string(p) : std::string();
}

bool AndroidCore::SaveSnapshot(const char* path)
{
	if (!path || !path[0])
		return false;
	UiVmLock lock(vmMutex, vmMutexWaiters);
	if (!initialized.load(std::memory_order_acquire))
		return false;
	FlushPendingInputsLocked();
	if (pccore.multiple != np2cfg.multiple || speedMode.load(std::memory_order_acquire) != SPEED_NORMAL)
	{
		ApplyLiveClockAndAudioScaleLocked(np2cfg.multiple, 1);
	}
	int ret = statsave_save_d(path);
	vmClockEpoch.fetch_add(1, std::memory_order_acq_rel);
	__android_log_print(ANDROID_LOG_INFO, "NP2Core", "SaveSnapshot(%s) -> ret=%d", path, ret);
	return ret != STATFLAG_FAILURE;
}

bool AndroidCore::LoadSnapshot(const char* path)
{
	if (!path || !path[0])
		return false;
	UiVmLock lock(vmMutex, vmMutexWaiters);
	if (!initialized.load(std::memory_order_acquire))
		return false;
	std::string migratedTempPath;
	bool migrated = TryCreateCompatibleSnapshot(path, migratedTempPath);
	const char* loadPath = migrated ? migratedTempPath.c_str() : path;
	int ret = statsave_load_d(loadPath);
	__android_log_print(ANDROID_LOG_INFO, "NP2Core", "LoadSnapshot(%s, migrated=%d) -> ret=%d", path, migrated ? 1 : 0, ret);
	if (ret != STATFLAG_FAILURE)
	{
		// 1. Undo soundrom_load(0xcc000, ...) clobber inside flagload_fm (runs after MEMORY).
		RestoreSavedMemoryRange(loadPath, 0xc4000, 0x14000);
		if (migrated)
		{
			std::remove(migratedTempPath.c_str());
		}

		// 2. Fix flagload_fm overwriting 86 OPNA extend flag with cs4231.extfunc (0) on 86+WSS etc.
		switch (g_nSoundID)
		{
			case SOUNDID_PC_9801_86:
			case SOUNDID_PC_9801_86_WSS:
			case SOUNDID_PC_9801_86_26K:
			case SOUNDID_PC_9801_86_ADPCM:
			case SOUNDID_PC_9801_86_118:
			case SOUNDID_WAVESTAR:
				fmboard_extenable(static_cast<REG8>(g_pcm86.soundflags & 1));
				break;
			default:
				break;
		}

		// Ensure CS4231 DMA attachment matches loaded state if CS4231 is active.
		if (cs4231.enable && cs4231.dmach != 0xff)
		{
			dmac_attach(DMADEV_CS4231, cs4231.dmach);
			cs4231_update();
		}

		// Re-apply balanced mixer levels (SSG/Rhythm noise headroom) after loading snapshot.
		fmboard_updatevolume();

		// 3. Restore OPNA timer userData pointers and re-arm dropped OPNA / PCM86 timer events.
		g_nevent.item[NEVENT_FMTIMERA].userData = reinterpret_cast<INTPTR>(&g_opna[0]);
		g_nevent.item[NEVENT_FMTIMERB].userData = reinterpret_cast<INTPTR>(&g_opna[0]);
		g_nevent.item[NEVENT_FMTIMER2A].userData = reinterpret_cast<INTPTR>(&g_opna[1]);
		g_nevent.item[NEVENT_FMTIMER2B].userData = reinterpret_cast<INTPTR>(&g_opna[1]);
		if (g_opna[0].s.cCaps & OPNA_HAS_TIMER)
		{
			REG8 t = g_opna[0].s.reg[0x27];
			if (((t & 0x01) && !nevent_iswork(NEVENT_FMTIMERA)) ||
			    ((t & 0x02) && !nevent_iswork(NEVENT_FMTIMERB)))
			{
				opna_settimer(&g_opna[0], static_cast<REG8>(t & 0x0f));
			}
		}
		if ((g_pcm86.fifo & 0x80) && (g_pcm86.fifo & 0x20) && !nevent_iswork(NEVENT_86PCM))
		{
			pcm86_setnextintr();
		}

		// 4. Clear stuck IDE BSY flag if NEVENT_SASIIO was dropped and rebuild sxsi_unittbl with CD-ROM ordering.
#if defined(SUPPORT_IDEIO)
		if (!nevent_iswork(NEVENT_SASIIO))
		{
			for (int d = 0; d < 2; ++d)
			{
				for (int u = 0; u < 2; ++u)
				{
					if (ideio.dev[d].drv[u].status & IDESTAT_BSY)
					{
						ideio.dev[d].drv[u].status &= ~IDESTAT_BSY;
						ideio.dev[d].drv[u].status |= (IDESTAT_DRDY | IDESTAT_DSC);
					}
				}
			}
		}
		if (pccore.hddif & PCHDD_IDE)
		{
			int idx = 0;
			int ncidx = 0;
			for (int i = 0; i < 4; ++i)
			{
				if (sxsi_getdevtype(static_cast<REG8>(i)) == SXSIDEV_HDD)
				{
					sxsi_unittbl[idx++] = i;
				}
				else if (sxsi_getdevtype(static_cast<REG8>(i)) != SXSIDEV_CDROM)
				{
					ncidx = i;
				}
			}
			for (int i = 0; i < 4; ++i)
			{
				if (sxsi_getdevtype(static_cast<REG8>(i)) == SXSIDEV_CDROM)
				{
					sxsi_unittbl[idx++] = i;
				}
			}
			for (; idx < 4; ++idx)
			{
				sxsi_unittbl[idx] = ncidx;
			}
		}
#endif

		// 5. Flush IA32 TLB & prefetch queue and verify nevent clock consistency.
#if defined(CPUCORE_IA32)
		tlb_flush_all();
#endif
		CPU_CLEARPREFETCH();
		if (g_nevent.readyevents > 0)
		{
			SINT32 firstClk = g_nevent.item[g_nevent.level[0]].clock;
			if (CPU_BASECLOCK != firstClk || CPU_REMCLOCK <= 0 || CPU_REMCLOCK > CPU_BASECLOCK)
			{
				nevent_get1stevent();
			}
		}

		for (int slot = 0; slot < 2; ++slot)
		{
			SXSIDEV sxsi = sxsi_getptr(static_cast<REG8>(slot));
			if (sxsi && (sxsi->flag & SXSIFLAG_READY))
			{
				const OEMCHAR* hddPath = sxsi_getfilename(static_cast<REG8>(slot));
				if (hddPath)
				{
					milstr_ncpy(np2cfg.sasihdd[slot], hddPath, sizeof(np2cfg.sasihdd[slot]));
				}
			}
			else
			{
				np2cfg.sasihdd[slot][0] = '\0';
			}
		}
		soundDev.ClearBuffer();
		scrndraw_redraw();
		android_opna_timer_set_scale(1);
		vmClockEpoch.fetch_add(1, std::memory_order_acq_rel);
		return true;
	}
	if (migrated)
	{
		std::remove(migratedTempPath.c_str());
	}
	// Recover cleanly instead of leaving a half-loaded VM frozen on failure.
	__android_log_print(ANDROID_LOG_WARN, "NP2Core", "LoadSnapshot failed; resetting VM to recover cleanly");
	soundDev.ClearBuffer();
	pccore_reset();
	fmboard_updatevolume();
	vmClockEpoch.fetch_add(1, std::memory_order_acq_rel);
	return false;
}

void AndroidCore::SetMachineConfig(
	int cpuMultiple,
	int soundBoardId,
	int modelId,
	bool pegcEnabled,
	bool gdc5MHz,
	int extMemMb)
{
	UiVmLock lock(vmMutex, vmMutexWaiters);

	const char* targetModel = str_VX;
	if (modelId == 1)
		targetModel = str_VM;
	else if (modelId == 2)
		targetModel = str_EPSON;

	bool needReset = false;
	if (milstr_cmp(np2cfg.model, targetModel) != 0)
	{
		milstr_ncpy(np2cfg.model, targetModel, sizeof(np2cfg.model));
		needReset = true;
	}

	if (modelId == 0)
	{
		np2cfg.grcg = 3;
		np2cfg.color16 = 1;
		np2cfg.dipsw[0] = 0x3e;
		np2cfg.dipsw[1] = 0xe3;
		np2cfg.dipsw[2] = 0x7b;
	}

	UINT clampedMult = static_cast<UINT>(std::clamp(cpuMultiple, 1, 256));
	if (np2cfg.multiple != clampedMult)
	{
		np2cfg.multiple = clampedMult;
		needReset = true;
	}

	UINT8 targetSound = static_cast<UINT8>(soundBoardId);
	if (np2cfg.SOUND_SW != targetSound)
	{
		np2cfg.SOUND_SW = targetSound;
		needReset = true;
	}

	UINT16 clampedExt = static_cast<UINT16>(std::clamp(extMemMb, 0, 256));
	if (np2cfg.EXTMEM != clampedExt)
	{
		np2cfg.EXTMEM = clampedExt;
		needReset = true;
	}

#if defined(SUPPORT_PEGC)
	UINT8 targetPegc = pegcEnabled ? 1 : 0;
	if (np2cfg.usepegcplane != targetPegc)
	{
		np2cfg.usepegcplane = targetPegc;
		needReset = true;
	}
#else
	(void)pegcEnabled;
#endif

	UINT8 targetGdc = gdc5MHz ? 1 : 0;
	if (np2cfg.uPD72020 != targetGdc)
	{
		np2cfg.uPD72020 = targetGdc;
		needReset = true;
		if (initialized.load(std::memory_order_acquire))
		{
			gdc_restorekacmode();
			gdcs.grphdisp |= GDCSCRN_ALLDRAW2;
		}
	}

	if (initialized.load(std::memory_order_acquire))
	{
		android_opna_timer_set_scale(1);
		pccore_cfgupdate();
		if (needReset)
		{
			soundDev.ClearBuffer();
			pccore_reset();
		}
		vmClockEpoch.fetch_add(1, std::memory_order_acq_rel);
	}
}

void AndroidCore::FlushPendingInputsLocked()
{
	std::vector<PendingKeyEvent> keys;
	int dx = 0;
	int dy = 0;
	bool enableDirty = false;
	bool enableVal = false;
	bool btnDirty = false;
	int btnVal = 0;

	{
		std::lock_guard<std::mutex> il(inputMutex);
		if (!pendingKeyEvents.empty())
		{
			keys.swap(pendingKeyEvents);
		}
		dx = pendingMouseDx;
		dy = pendingMouseDy;
		pendingMouseDx = 0;
		pendingMouseDy = 0;
		if (pendingMouseEnableDirty)
		{
			enableDirty = true;
			enableVal = pendingMouseEnabled;
			pendingMouseEnableDirty = false;
		}
		if (pendingMouseBtnDirty)
		{
			btnDirty = true;
			btnVal = pendingMouseBtnMask;
			pendingMouseBtnDirty = false;
		}
	}

	for (const auto& ev : keys)
	{
		if (ev.isToggle)
		{
			if (ev.scancode == 0x71)
				keystat_keydown(0x81);
			else if (ev.scancode == 0x72)
				keystat_keydown(0x82);
		}
		else if (ev.pressed)
		{
			keystat_keydown(static_cast<REG8>(ev.scancode));
		}
		else
		{
			keystat_keyup(static_cast<REG8>(ev.scancode));
		}
	}

	if (enableDirty)
	{
		mouseEnabled = enableVal;
		if (enableVal)
			mousemng_enable(MOUSEPROC_SYSTEM);
		else
			mousemng_disable(MOUSEPROC_SYSTEM);
	}

	if (dx != 0 || dy != 0)
	{
		mousemng_onmove(dx, dy);
	}

	if (btnDirty)
	{
		int prev = mouseBtnMask;
		mouseBtnMask = btnVal;
		if ((btnVal & 1) != (prev & 1))
			mousemng_buttonevent((btnVal & 1) ? MOUSEMNG_LEFTDOWN : MOUSEMNG_LEFTUP);
		if ((btnVal & 2) != (prev & 2))
			mousemng_buttonevent((btnVal & 2) ? MOUSEMNG_RIGHTDOWN : MOUSEMNG_RIGHTUP);
	}
}

void AndroidCore::SetAudioConfig(bool warmLpf, bool monoOutput)
{
	soundDev.SetDspConfig(warmLpf, monoOutput);
}

void AndroidCore::SetKey(int source, int scancode, bool pressed)
{
	if (source < 0 || source > 1 || scancode < 0 || scancode >= 128)
		return;

	bool prevCombined = false;
	bool nextCombined = false;
	{
		std::lock_guard<std::mutex> kl(keyMutex);
		prevCombined = touchKeys[scancode] || hwKeys[scancode];
		if (source == 0)
			touchKeys[scancode] = pressed;
		else
			hwKeys[scancode] = pressed;
		nextCombined = touchKeys[scancode] || hwKeys[scancode];
	}

	if (prevCombined == nextCombined)
		return;

	if (!initialized.load(std::memory_order_acquire))
		return;
	std::lock_guard<std::mutex> il(inputMutex);
	pendingKeyEvents.push_back({static_cast<uint8_t>(scancode), nextCombined, false});
}

bool AndroidCore::ToggleLockKey(int scancode)
{
	if (!initialized.load(std::memory_order_acquire))
		return false;

	uint32_t bit = 0;
	if (scancode == 0x71)
		bit = STATUS_CAPS_LED;
	else if (scancode == 0x72)
		bit = STATUS_KANA_LED;
	else
		return false;

	{
		std::lock_guard<std::mutex> il(inputMutex);
		pendingKeyEvents.push_back({static_cast<uint8_t>(scancode), true, true});
	}
	uint32_t prev = cachedVmStatusFlags.fetch_xor(bit, std::memory_order_acq_rel);
	return ((prev ^ bit) & bit) != 0;
}

void AndroidCore::ClearKeys(int source)
{
	if (source < 0 || source > 1)
		return;

	uint8_t toRelease[128];
	int count = 0;
	{
		std::lock_guard<std::mutex> kl(keyMutex);
		for (int i = 0; i < 128; ++i)
		{
			bool prev = touchKeys[i] || hwKeys[i];
			if (source == 0)
				touchKeys[i] = false;
			else
				hwKeys[i] = false;
			bool next = touchKeys[i] || hwKeys[i];
			if (prev && !next)
				toRelease[count++] = static_cast<uint8_t>(i);
		}
	}

	if (count == 0)
		return;

	if (!initialized.load(std::memory_order_acquire))
		return;
	std::lock_guard<std::mutex> il(inputMutex);
	for (int i = 0; i < count; ++i)
	{
		pendingKeyEvents.push_back({toRelease[i], false, false});
	}
}

void AndroidCore::SetPadState(int direction, int button)
{
	// PC-98 active-low joypad byte:
	// bit0=Up, bit1=Down, bit2=Left, bit3=Right, bit4=Btn4(X), bit5=Btn2(Y), bit6=Btn1(A), bit7=Btn3(B)
	uint8_t stat = 0xff;
	if (direction & 1) stat &= ~0x01; // Up
	if (direction & 2) stat &= ~0x02; // Down
	if (direction & 4) stat &= ~0x04; // Left
	if (direction & 8) stat &= ~0x08; // Right

	if (button & 1) stat &= ~0x40; // A -> Btn1
	if (button & 2) stat &= ~0x80; // B -> Btn3
	if (button & 4) stat &= ~0x10; // X -> Btn4
	if (button & 8) stat &= ~0x20; // Y -> Btn2

	joyStat.store(stat, std::memory_order_release);
}

void AndroidCore::SetMouseEnabled(bool enabled)
{
	std::lock_guard<std::mutex> il(inputMutex);
	pendingMouseEnabled = enabled;
	pendingMouseEnableDirty = true;
}

void AndroidCore::AddMouseDelta(int dx, int dy)
{
	if (!initialized.load(std::memory_order_acquire))
		return;
	std::lock_guard<std::mutex> il(inputMutex);
	pendingMouseDx += dx;
	pendingMouseDy += dy;
}

void AndroidCore::SetMouseButtons(int btnMask)
{
	std::lock_guard<std::mutex> il(inputMutex);
	pendingMouseBtnMask = btnMask;
	pendingMouseBtnDirty = true;
}

uint32_t AndroidCore::GetStatusFlags()
{
	uint32_t flags = 0;
	uint64_t now = NowUs();

	if (now < fdd1AccessUntilUs.load(std::memory_order_acquire))
		flags |= STATUS_FD1_ACTIVE;
	if (now < fdd2AccessUntilUs.load(std::memory_order_acquire))
		flags |= STATUS_FD2_ACTIVE;
	if (now < hddAccessUntilUs.load(std::memory_order_acquire))
		flags |= STATUS_HDD_ACTIVE;

	if (paused.load(std::memory_order_acquire))
		flags |= STATUS_PAUSED;
	int curMode = speedMode.load(std::memory_order_acquire);
	if (curMode == SPEED_FF_2X_BGM)
		flags |= STATUS_FAST_FORWARD;
	else if (curMode == SPEED_SKIP_MAX)
		flags |= STATUS_SKIP_MODE;

	if (initialized.load(std::memory_order_acquire))
	{
		std::unique_lock<std::recursive_mutex> lock(vmMutex, std::try_to_lock);
		if (lock.owns_lock())
		{
			uint32_t vmFlags = 0;
			auto isFddHd = [](int drv) -> bool {
				const _FDDFILE& f = fddfile[drv];
				if (f.type == DISKTYPE_D88)
					return f.inf.d88.fdtype_major == DISKTYPE_2HD;
				if (f.type != DISKTYPE_NOTREADY)
					return f.inf.xdf.disktype == DISKTYPE_2HD;
				return false;
			};

			if (fdd_diskready(0))
			{
				vmFlags |= STATUS_FD1_MOUNTED;
				if (isFddHd(0))
					vmFlags |= STATUS_FD1_HD;
			}
			if (fdd_diskready(1))
			{
				vmFlags |= STATUS_FD2_MOUNTED;
				if (isFddHd(1))
					vmFlags |= STATUS_FD2_HD;
			}
			SXSIDEV s0 = sxsi_getptr(0);
			SXSIDEV s1 = sxsi_getptr(1);
			if ((s0 && (s0->flag & SXSIFLAG_READY)) || (s1 && (s1->flag & SXSIFLAG_READY)))
				vmFlags |= STATUS_HDD_MOUNTED;

			if (keyctrl.capsref != NKEYREF_NC)
				vmFlags |= STATUS_CAPS_LED;
			if (keyctrl.kanaref != NKEYREF_NC)
				vmFlags |= STATUS_KANA_LED;

			cachedVmStatusFlags.store(vmFlags, std::memory_order_release);
			flags |= vmFlags;
		}
		else
		{
			flags |= cachedVmStatusFlags.load(std::memory_order_acquire);
		}
	}
	return flags;
}

uint32_t AndroidCore::GetRomStatus()
{
	return cachedRomStatusMask.load(std::memory_order_acquire);
}
