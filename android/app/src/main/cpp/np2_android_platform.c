#include <compiler.h>
#include <stdarg.h>
#include <stdlib.h>
#include <string.h>
#include <android/log.h>

#include "np2.h"
#include "kbdmng.h"
#include "scrnmng.h"
#include "soundmng.h"
#include "joymng.h"
#include "mousemng.h"
#include "sysmng.h"
#include "commng.h"
#include "pccore.h"
#include "common/parts.h"
#include "generic/cmver.h"
#include "sound/sound.h"
#include "sound/vermouth/vermouth.h"
#include "embed/menubase/menubase.h"
#if defined(SUPPORT_WAB)
#include "wab/wab.h"
#endif

#include "libretro.h"
#include "libretro_params.h"
#include "libretro_exports.h"

/* ---- External C++ hooks implemented in AndroidCore.cpp / AndroidDraw.cpp ---- */
void android_draw_submit_frame(const void* data, int w, int h, int bpp);
uint8_t android_joy_get_stat(void);

/* ---- Global NP2kai / Libretro symbols ---- */
NP2OSCFG np2oscfg = {
	0,			/* NOWAIT */
	0,			/* DRAW_SKIP */
	KEY_KEY106,		/* KEYBOARD */
	{ 273, 274, 276, 275, 120, 122, 32, 306, 8, 303, 27, 13 }, /* lrjoybtn */
	0,			/* resume */
	0,			/* jastsnd */
	0,			/* I286SAVE */
	1,			/* xrollkey */
	SNDDRV_SDL,		/* snddrv */
	{ "", "" },		/* MIDIDEV */
#if defined(SUPPORT_SMPU98)
	{ "", "" },		/* MIDIDEVA */
	{ "", "" },		/* MIDIDEVB */
#endif
	0,			/* MIDIWAIT */
	{ FALSE, COMPORT_NONE, 0, 0x3e, 19200, "", "", "", "" }, /* mpu: direct=FALSE! */
#if defined(SUPPORT_SMPU98)
	{ FALSE, COMPORT_NONE, 0, 0x3e, 19200, "", "", "", "" }, /* smpuA */
	{ FALSE, COMPORT_NONE, 0, 0x3e, 19200, "", "", "", "" }, /* smpuB */
#endif
	0,			/* readonly */
};

BOOL s98logging = FALSE;
int s98log_count = 0;

char hddfolder[MAX_PATH] = "";
char fddfolder[MAX_PATH] = "";
char bmpfilefolder[MAX_PATH] = "";
UINT bmpfilenumber = 0;
char modulefile[MAX_PATH] = "";
char draw32bit = 1;
UINT8 scrnmode = 0;
UINT8 changescreeninit = 0;
int mmxflag = 0;
int lr_init = 1;

char lr_game_base_dir[MAX_PATH] = "";
int lr_uselasthddmount = 0;
unsigned int np2_main_disk_images_count = 0;
OEMCHAR np2_main_disk_images_paths[50][MAX_PATH] = {{0}};

uint16_t FrameBuffer[4] = {0};
retro_audio_sample_batch_t audio_batch_cb = NULL;
retro_input_state_t input_cb = NULL;

static void android_retro_log(enum retro_log_level level, const char* fmt, ...)
{
	int prio = ANDROID_LOG_INFO;
	if (level == RETRO_LOG_DEBUG) prio = ANDROID_LOG_DEBUG;
	else if (level == RETRO_LOG_WARN) prio = ANDROID_LOG_WARN;
	else if (level == RETRO_LOG_ERROR) prio = ANDROID_LOG_ERROR;

	va_list ap;
	va_start(ap, fmt);
	__android_log_vprint(prio, "NP2Core", fmt, ap);
	va_end(ap);
}

static bool android_retro_environ(unsigned cmd, void* data)
{
	(void)cmd;
	(void)data;
	return false;
}

retro_log_printf_t log_cb = android_retro_log;
retro_environment_t environ_cb = android_retro_environ;

#if defined(VERMOUTH_LIB)
MIDIMOD vermouth_module = NULL;
#endif

int havemmx(void) { return 0; }
int flagsave(const OEMCHAR* ext) { (void)ext; return 0; }
void flagdelete(const OEMCHAR* ext) { (void)ext; }
int flagload(const OEMCHAR* ext, const OEMCHAR* title, BOOL force) { (void)ext; (void)title; (void)force; return 0; }
void changescreen(UINT8 newmode) { scrnmode = newmode; }

/* ---- sysmng ---- */
UINT sys_updates = 0;
SYSMNGMISCINFO sys_miscinfo = {0};

void sysmng_initialize(void) {}
void sysmng_deinitialize(void) {}
void sysmng_update(UINT update) { (void)update; }
void sysmng_cpureset(void) {}
void sysmng_updatecaption(UINT8 flag) { (void)flag; }

/* ---- joymng ---- */
void joymng_sync(void) {}
UINT8 joymng_getstat(void)
{
	return android_joy_get_stat();
}

/* ---- scrnmng ---- */
SCRNMNG scrnmng;
static SCRNSURF scrnsurf;

static int clamp_dim(int val, int lo, int hi)
{
	if (val < lo) return lo;
	if (val > hi) return hi;
	return val;
}

void scrnmng_initialize(void)
{
	memset(&scrnmng, 0, sizeof(scrnmng));
	memset(&scrnsurf, 0, sizeof(scrnsurf));
	scrnmng.width = 640;
	scrnmng.height = 400;
}

void scrnmng_getsize(int* pw, int* ph)
{
	if (pw) *pw = scrnmng.width;
	if (ph) *ph = scrnmng.height;
}

BRESULT scrnmng_create(UINT8 mode)
{
	(void)mode;
	scrnmng.bpp = draw32bit ? 32 : 16;
	size_t bytes = (size_t)scrnmng.width * (size_t)scrnmng.height * (size_t)(scrnmng.bpp / 8);

	free(scrnmng.pc98surf);
	free(scrnmng.dispsurf);
	scrnmng.pc98surf = calloc(1, bytes);
	scrnmng.dispsurf = calloc(1, bytes);
	if (!scrnmng.pc98surf || !scrnmng.dispsurf)
	{
		free(scrnmng.pc98surf);
		free(scrnmng.dispsurf);
		scrnmng.pc98surf = NULL;
		scrnmng.dispsurf = NULL;
		return FAILURE;
	}

	scrnsurf.width = scrnmng.width;
	scrnsurf.height = scrnmng.height;
	scrnsurf.bpp = scrnmng.bpp;
	scrnsurf.xalign = scrnmng.bpp / 8;
	scrnsurf.yalign = scrnmng.width * scrnsurf.xalign;
	scrnsurf.extend = 0;
	scrnsurf.ptr = (UINT8*)scrnmng.pc98surf;

	scrnmng.enable = TRUE;
	return SUCCESS;
}

void scrnmng_destroy(void)
{
	if (menuvram)
		menubase_close();
	scrnmng.enable = FALSE;
	free(scrnmng.pc98surf);
	scrnmng.pc98surf = NULL;
	free(scrnmng.dispsurf);
	scrnmng.dispsurf = NULL;
}

RGB16 scrnmng_makepal16(RGB32 pal32)
{
	RGB16 ret;
	ret = (pal32.p.r & 0xf8) << 8;
	ret += (pal32.p.g & 0xfc) << 3;
	ret += pal32.p.b >> 3;
	return ret;
}

static void scrnmng_resize(int width, int height)
{
	width = clamp_dim(width, 160, 1640);
	height = clamp_dim(height, 100, 1024);
	if (width == scrnmng.width && height == scrnmng.height && scrnmng.pc98surf && scrnmng.dispsurf)
		return;

	if (menuvram)
		menubase_close();

	size_t bytes = (size_t)width * (size_t)height * (size_t)(scrnmng.bpp / 8);
	void* newPc = calloc(1, bytes);
	void* newDisp = calloc(1, bytes);
	if (!newPc || !newDisp)
	{
		free(newPc);
		free(newDisp);
		return;
	}

	free(scrnmng.pc98surf);
	free(scrnmng.dispsurf);
	scrnmng.pc98surf = newPc;
	scrnmng.dispsurf = newDisp;
	scrnmng.width = width;
	scrnmng.height = height;

	scrnsurf.width = width;
	scrnsurf.height = height;
	scrnsurf.xalign = scrnmng.bpp / 8;
	scrnsurf.yalign = width * scrnsurf.xalign;
	scrnsurf.ptr = (UINT8*)scrnmng.pc98surf;
	menubase.width = width;
	menubase.height = height;
}

void scrnmng_setwidth(int posx, int width)
{
	(void)posx;
	scrnmng_resize(width, scrnmng.height);
}

void scrnmng_setheight(int posy, int height)
{
	(void)posy;
	scrnmng_resize(scrnmng.width, height);
}

const SCRNSURF* scrnmng_surflock(void)
{
	if (!scrnmng.enable || !scrnmng.pc98surf)
		return NULL;
	scrnsurf.width = scrnmng.width;
	scrnsurf.height = scrnmng.height;
	scrnsurf.bpp = scrnmng.bpp;
	scrnsurf.xalign = scrnmng.bpp / 8;
	scrnsurf.yalign = scrnsurf.width * scrnsurf.xalign;
	scrnsurf.extend = 0;
	scrnsurf.ptr = (UINT8*)scrnmng.pc98surf;
	return &scrnsurf;
}

void scrnmng_surfunlock(const SCRNSURF* surf)
{
	(void)surf;
	if (scrnmng.pc98surf && scrnmng.dispsurf)
	{
		size_t bytes = (size_t)scrnmng.width * (size_t)scrnmng.height * (size_t)(scrnmng.bpp / 8);
		memcpy(scrnmng.dispsurf, scrnmng.pc98surf, bytes);
	}
	scrnmng_update();
}

BRESULT scrnmng_entermenu(SCRNMENU* smenu)
{
	if (!smenu) return FAILURE;
	smenu->width = scrnmng.width;
	smenu->height = scrnmng.height;
	smenu->bpp = scrnmng.bpp;
	return SUCCESS;
}

void scrnmng_leavemenu(void) {}
void scrnmng_updatecursor(void) {}
void scrnmng_menudraw(const RECT_T* rct) { (void)rct; }
void scrnmng_updatefsres(void) {}
void scrnmng_blthdc(void) {}

void scrnmng_update(void)
{
	if (!scrnmng.enable || !scrnmng.dispsurf)
		return;
	android_draw_submit_frame(scrnmng.dispsurf, scrnmng.width, scrnmng.height, scrnmng.bpp);
}

void scrnmng_bltwab(void)
{
#if defined(SUPPORT_WAB)
	if (scrnmng.pc98surf && scrnmng.dispsurf && np2wabwnd.pBuffer)
	{
		size_t bytes = (size_t)scrnmng.width * (size_t)scrnmng.height * (size_t)(scrnmng.bpp / 8);
		memcpy(scrnmng.pc98surf, np2wabwnd.pBuffer, bytes);
		memcpy(scrnmng.dispsurf, scrnmng.pc98surf, bytes);
		scrnmng_update();
	}
#endif
}

/* ---- soundmng ---- */
static BOOL sound_opened = FALSE;
static BOOL sound_reverse = FALSE;

UINT8 snddrv_drv2num(const char* cfgstr)
{
	if (cfgstr && strcasecmp(cfgstr, "SDL") == 0)
		return SNDDRV_SDL;
	return SNDDRV_NODRV;
}

const char* snddrv_num2drv(UINT8 num)
{
	if (num == SNDDRV_SDL)
		return "SDL";
	return "nosound";
}

BRESULT soundmng_initialize(void)
{
	return SUCCESS;
}

void soundmng_deinitialize(void)
{
	soundmng_destroy();
}

UINT soundmng_create(UINT rate, UINT bufmsec)
{
	(void)bufmsec;
	if (sound_opened)
		return SNDSZ;
	sound_opened = TRUE;
#if defined(VERMOUTH_LIB)
	cmvermouth_load(rate);
#endif
	return SNDSZ;
}

void soundmng_destroy(void)
{
	sound_opened = FALSE;
}

void soundmng_reset(void) {}
void soundmng_play(void) {}
void soundmng_stop(void) {}
void soundmng_sync(void) {}

void soundmng_setreverse(BOOL reverse)
{
	sound_reverse = reverse;
}

BRESULT soundmng_pcmplay(UINT num, BOOL loop) { (void)num; (void)loop; return SUCCESS; }
void soundmng_pcmstop(UINT num) { (void)num; }
void soundmng_pcmvolume(UINT num, int volume) { (void)num; (void)volume; }

int np2_android_pull_audio(int16_t* dst, int maxFrames)
{
	if (!dst || maxFrames <= 0)
		return 0;

	int frames = SNDSZ;
	if (frames > maxFrames)
		frames = maxFrames;

	if (!sound_opened)
	{
		memset(dst, 0, (size_t)frames * 2 * sizeof(int16_t));
		return frames;
	}

	UINT byteLen = (UINT)(frames * 2 * sizeof(SINT16));
	const SINT32* src = sound_pcmlock();
	if (src)
	{
		if (!sound_reverse)
			satuation_s16((SINT16*)dst, src, byteLen);
		else
			satuation_s16x((SINT16*)dst, src, byteLen);
		sound_pcmunlock(src);
	}
	else
	{
		memset(dst, 0, byteLen);
	}
	return frames;
}
