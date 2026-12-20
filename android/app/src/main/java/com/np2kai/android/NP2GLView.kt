package com.np2kai.android

import android.content.Context
import android.opengl.GLSurfaceView
import android.util.AttributeSet
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class NP2GLView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : GLSurfaceView(context, attrs) {

    init {
        setEGLContextClientVersion(3)
        preserveEGLContextOnPause = true
        setRenderer(object : Renderer {
            override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
                NP2Native.nativeGlSurfaceCreated()
            }

            override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
                NP2Native.nativeGlSurfaceChanged(width, height)
            }

            override fun onDrawFrame(gl: GL10?) {
                NP2Native.nativeGlDrawFrame()
            }
        })
        renderMode = RENDERMODE_CONTINUOUSLY
    }
}
