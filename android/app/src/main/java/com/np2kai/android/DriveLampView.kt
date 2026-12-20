package com.np2kai.android

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View

/**
 * Displays compact rectangular FDD1, FDD2, and HDD access lamps (no text labels).
 * - Unmounted & inactive: dark slate
 * - 2D/2DD mounted: dark red idle, bright red when active
 * - 2HD mounted: dark green idle, bright yellow-green when active
 * - HDD mounted: dark amber idle, bright amber when active
 */
class DriveLampView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var fd1Active = false
    private var fd2Active = false
    private var hddActive = false
    private var fd1Mounted = false
    private var fd2Mounted = false
    private var hddMounted = false
    private var fd1Hd = false
    private var fd2Hd = false

    private val bezelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#181C24")
        style = Paint.Style.FILL
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#3B4252")
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
    }
    private val ledPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val lampW = dp(18f)
    private val lampH = dp(10f)
    private val gap = dp(5f)
    private val pad = dp(2f)

    private fun dp(v: Float): Float = v * resources.displayMetrics.density

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = (lampW * 3f + gap * 2f + pad * 2f).toInt()
        val h = (lampH + pad * 2f).toInt()
        setMeasuredDimension(
            resolveSize(w, widthMeasureSpec),
            resolveSize(h, heightMeasureSpec)
        )
    }

    fun updateFromStatusFlags(flags: Int) {
        val a1 = (flags and NP2Native.STATUS_FD1_ACTIVE) != 0
        val a2 = (flags and NP2Native.STATUS_FD2_ACTIVE) != 0
        val ah = (flags and NP2Native.STATUS_HDD_ACTIVE) != 0
        val h1 = (flags and NP2Native.STATUS_FD1_HD) != 0
        val h2 = (flags and NP2Native.STATUS_FD2_HD) != 0
        val m1 = (flags and NP2Native.STATUS_FD1_MOUNTED) != 0
        val m2 = (flags and NP2Native.STATUS_FD2_MOUNTED) != 0
        val mh = (flags and NP2Native.STATUS_HDD_MOUNTED) != 0

        if (a1 != fd1Active || a2 != fd2Active || ah != hddActive ||
            h1 != fd1Hd || h2 != fd2Hd ||
            m1 != fd1Mounted || m2 != fd2Mounted || mh != hddMounted
        ) {
            fd1Active = a1
            fd2Active = a2
            hddActive = ah
            fd1Hd = h1
            fd2Hd = h2
            fd1Mounted = m1
            fd2Mounted = m2
            hddMounted = mh
            invalidate()
        }
    }

    private fun drawLamp(canvas: Canvas, left: Float, top: Float, mounted: Boolean, colorMode: Int, active: Boolean) {
        // colorMode: 0=2D red, 1=2HD green, 2=HDD amber
        val outer = RectF(left, top, left + lampW, top + lampH)
        val corner = dp(2.5f)
        canvas.drawRoundRect(outer, corner, corner, bezelPaint)
        canvas.drawRoundRect(outer, corner, corner, borderPaint)

        val inset = dp(1.5f)
        val inner = RectF(left + inset, top + inset, left + lampW - inset, top + lampH - inset)

        val color = when {
            active && colorMode == 2 -> Color.parseColor("#FBBF24")
            active && colorMode == 1 -> Color.parseColor("#A3FF2E")
            active -> Color.parseColor("#FF2424")
            mounted && colorMode == 2 -> Color.parseColor("#6B4C12")
            mounted && colorMode == 1 -> Color.parseColor("#2A5E18")
            mounted -> Color.parseColor("#5C1818")
            else -> Color.parseColor("#282E3A")
        }

        if (active) {
            glowPaint.color = when (colorMode) {
                2 -> Color.argb(95, 251, 191, 36)
                1 -> Color.argb(95, 163, 255, 46)
                else -> Color.argb(95, 255, 36, 36)
            }
            val glowRect = RectF(left - inset, top - inset, left + lampW + inset, top + lampH + inset)
            canvas.drawRoundRect(glowRect, corner + inset, corner + inset, glowPaint)
        }

        ledPaint.color = color
        canvas.drawRoundRect(inner, dp(1.5f), dp(1.5f), ledPaint)
    }

    override fun onDraw(canvas: Canvas) {
        val top = (height - lampH) * 0.5f
        val startX = (width - (lampW * 3f + gap * 2f)) * 0.5f
        drawLamp(canvas, startX, top, fd1Mounted, if (fd1Hd) 1 else 0, fd1Active)
        drawLamp(canvas, startX + lampW + gap, top, fd2Mounted, if (fd2Hd) 1 else 0, fd2Active)
        drawLamp(canvas, startX + (lampW + gap) * 2f, top, hddMounted, 2, hddActive)
    }
}
