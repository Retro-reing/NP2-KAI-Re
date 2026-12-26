#include <jni.h>
#include <string>
#include "AndroidCore.h"
#include "GLRenderer.h"

namespace {

GLRenderer g_renderer;

std::string JStringToStd(JNIEnv* env, jstring jstr)
{
	if (!jstr) return {};
	const char* chars = env->GetStringUTFChars(jstr, nullptr);
	if (!chars) return {};
	std::string res(chars);
	env->ReleaseStringUTFChars(jstr, chars);
	return res;
}

} // namespace

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_np2kai_android_NP2Native_nativeInit(JNIEnv* env, jclass, jstring romDir)
{
	std::string dir = JStringToStd(env, romDir);
	return AndroidCore::Instance().Init(dir.c_str()) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_np2kai_android_NP2Native_nativeSetRomDir(JNIEnv* env, jclass, jstring romDir)
{
	std::string dir = JStringToStd(env, romDir);
	AndroidCore::Instance().SetRomDir(dir.c_str());
}

JNIEXPORT void JNICALL
Java_com_np2kai_android_NP2Native_nativeSetUdFontConfig(JNIEnv* env, jclass, jboolean enabled, jstring path)
{
	std::string p = JStringToStd(env, path);
	AndroidCore::Instance().SetUdFontConfig(enabled == JNI_TRUE, p.c_str());
}

JNIEXPORT void JNICALL
Java_com_np2kai_android_NP2Native_nativeSetAudioConfig(JNIEnv*, jclass, jboolean warmLpf, jboolean monoOutput)
{
	AndroidCore::Instance().SetAudioConfig(warmLpf == JNI_TRUE, monoOutput == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_com_np2kai_android_NP2Native_nativeReloadRomsAndReset(JNIEnv*, jclass)
{
	AndroidCore::Instance().ReloadRomsAndReset();
}

JNIEXPORT void JNICALL
Java_com_np2kai_android_NP2Native_nativeShutdown(JNIEnv*, jclass)
{
	AndroidCore::Instance().Cleanup();
}

JNIEXPORT void JNICALL
Java_com_np2kai_android_NP2Native_nativeReset(JNIEnv*, jclass)
{
	AndroidCore::Instance().Reset();
}

JNIEXPORT void JNICALL
Java_com_np2kai_android_NP2Native_nativeSetPaused(JNIEnv*, jclass, jboolean paused)
{
	AndroidCore::Instance().SetPaused(paused == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_com_np2kai_android_NP2Native_nativeSetFastForward(JNIEnv*, jclass, jboolean ff)
{
	AndroidCore::Instance().SetFastForward(ff == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_com_np2kai_android_NP2Native_nativeSetSpeedMode(JNIEnv*, jclass, jint mode)
{
	AndroidCore::Instance().SetSpeedMode(mode);
}

JNIEXPORT jint JNICALL
Java_com_np2kai_android_NP2Native_nativeGetActualSpeedX100(JNIEnv*, jclass)
{
	return AndroidCore::Instance().GetActualSpeedX100();
}

JNIEXPORT jboolean JNICALL
Java_com_np2kai_android_NP2Native_nativeMountFdd(JNIEnv* env, jclass, jint drive, jstring path, jboolean readOnly)
{
	std::string p = JStringToStd(env, path);
	return AndroidCore::Instance().MountFdd(drive, p.c_str(), readOnly == JNI_TRUE) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_np2kai_android_NP2Native_nativeUnmountFdd(JNIEnv*, jclass, jint drive)
{
	return AndroidCore::Instance().UnmountFdd(drive) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_np2kai_android_NP2Native_nativeMountHdd(JNIEnv* env, jclass, jint slot, jstring path)
{
	std::string p = JStringToStd(env, path);
	return AndroidCore::Instance().MountHdd(slot, p.c_str()) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_np2kai_android_NP2Native_nativeUnmountHdd(JNIEnv*, jclass, jint slot)
{
	return AndroidCore::Instance().UnmountHdd(slot) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_np2kai_android_NP2Native_nativeMountCd(JNIEnv* env, jclass, jstring path)
{
	std::string p = JStringToStd(env, path);
	return AndroidCore::Instance().MountCd(p.c_str()) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_np2kai_android_NP2Native_nativeUnmountCd(JNIEnv*, jclass)
{
	return AndroidCore::Instance().UnmountCd() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_com_np2kai_android_NP2Native_nativeGetFddPath(JNIEnv* env, jclass, jint drive)
{
	std::string p = AndroidCore::Instance().GetFddPath(drive);
	return env->NewStringUTF(p.c_str());
}

JNIEXPORT jstring JNICALL
Java_com_np2kai_android_NP2Native_nativeGetHddPath(JNIEnv* env, jclass, jint slot)
{
	std::string p = AndroidCore::Instance().GetHddPath(slot);
	return env->NewStringUTF(p.c_str());
}

JNIEXPORT jboolean JNICALL
Java_com_np2kai_android_NP2Native_nativeSaveSnapshot(JNIEnv* env, jclass, jstring path)
{
	std::string p = JStringToStd(env, path);
	return AndroidCore::Instance().SaveSnapshot(p.c_str()) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_np2kai_android_NP2Native_nativeLoadSnapshot(JNIEnv* env, jclass, jstring path)
{
	std::string p = JStringToStd(env, path);
	return AndroidCore::Instance().LoadSnapshot(p.c_str()) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_np2kai_android_NP2Native_nativeSetMachineConfig(
	JNIEnv*, jclass,
	jint cpuMultiple,
	jint soundBoardId,
	jint modelId,
	jboolean pegcEnabled,
	jboolean gdc5MHz,
	jint extMemMb)
{
	AndroidCore::Instance().SetMachineConfig(
		cpuMultiple,
		soundBoardId,
		modelId,
		pegcEnabled == JNI_TRUE,
		gdc5MHz == JNI_TRUE,
		extMemMb);
}

JNIEXPORT void JNICALL
Java_com_np2kai_android_NP2Native_nativeSetKey(JNIEnv*, jclass, jint source, jint scancode, jboolean pressed)
{
	AndroidCore::Instance().SetKey(source, scancode, pressed == JNI_TRUE);
}

JNIEXPORT jboolean JNICALL
Java_com_np2kai_android_NP2Native_nativeToggleLockKey(JNIEnv*, jclass, jint scancode)
{
	return AndroidCore::Instance().ToggleLockKey(scancode) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_np2kai_android_NP2Native_nativeClearKeys(JNIEnv*, jclass, jint source)
{
	AndroidCore::Instance().ClearKeys(source);
}

JNIEXPORT void JNICALL
Java_com_np2kai_android_NP2Native_nativeSetPadState(JNIEnv*, jclass, jint direction, jint button)
{
	AndroidCore::Instance().SetPadState(direction, button);
}

JNIEXPORT void JNICALL
Java_com_np2kai_android_NP2Native_nativeSetMouseEnabled(JNIEnv*, jclass, jboolean enabled)
{
	AndroidCore::Instance().SetMouseEnabled(enabled == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_com_np2kai_android_NP2Native_nativeAddMouseDelta(JNIEnv*, jclass, jint dx, jint dy)
{
	AndroidCore::Instance().AddMouseDelta(dx, dy);
}

JNIEXPORT void JNICALL
Java_com_np2kai_android_NP2Native_nativeSetMouseButtons(JNIEnv*, jclass, jint btnMask)
{
	AndroidCore::Instance().SetMouseButtons(btnMask);
}

JNIEXPORT void JNICALL
Java_com_np2kai_android_NP2Native_nativeEnsureAudioActive(JNIEnv*, jclass)
{
	AndroidCore::Instance().EnsureAudioActive();
}

JNIEXPORT void JNICALL
Java_com_np2kai_android_NP2Native_nativeReopenAudio(JNIEnv*, jclass)
{
	AndroidCore::Instance().ReopenAudio();
}

JNIEXPORT jint JNICALL
Java_com_np2kai_android_NP2Native_nativeGetStatusFlags(JNIEnv*, jclass)
{
	return static_cast<jint>(AndroidCore::Instance().GetStatusFlags());
}

JNIEXPORT jint JNICALL
Java_com_np2kai_android_NP2Native_nativeGetRomStatus(JNIEnv*, jclass)
{
	return static_cast<jint>(AndroidCore::Instance().GetRomStatus());
}

JNIEXPORT void JNICALL
Java_com_np2kai_android_NP2Native_nativeGlSurfaceCreated(JNIEnv*, jclass)
{
	g_renderer.OnSurfaceCreated();
}

JNIEXPORT void JNICALL
Java_com_np2kai_android_NP2Native_nativeGlSurfaceChanged(JNIEnv*, jclass, jint width, jint height)
{
	g_renderer.OnSurfaceChanged(width, height);
}

JNIEXPORT void JNICALL
Java_com_np2kai_android_NP2Native_nativeGlDrawFrame(JNIEnv*, jclass)
{
	g_renderer.OnDrawFrame(AndroidCore::Instance().GetDraw());
}

JNIEXPORT void JNICALL
Java_com_np2kai_android_NP2Native_nativeSetShaderParams(
	JNIEnv*, jclass,
	jint filterId,
	jint aspectMode,
	jfloat scanlineStrength,
	jfloat vignetteStrength,
	jfloat aberrationPx,
	jfloat curvatureAmount,
	jfloat sharpness,
	jfloat maskStrength,
	jboolean smoothstepEnabled,
	jfloat scanlineNativeHeight)
{
	ShaderParams p;
	p.filterId = filterId;
	p.aspectMode = aspectMode;
	p.scanlineStrength = scanlineStrength;
	p.vignetteStrength = vignetteStrength;
	p.aberrationPx = aberrationPx;
	p.curvatureAmount = curvatureAmount;
	p.sharpness = sharpness;
	p.maskStrength = maskStrength;
	p.smoothstepEnabled = (smoothstepEnabled == JNI_TRUE);
	p.scanlineNativeHeight = scanlineNativeHeight;
	g_renderer.SetParams(p);
}

} // extern "C"
