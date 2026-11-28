package com.example.waveview

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.animation.LinearInterpolator
import androidx.appcompat.widget.AppCompatImageView
import kotlin.math.PI
import kotlin.math.sin

/**
 * WaveView — an optimized custom ImageView that renders the prayer status diamond
 * at a compact core size (~9sdp) and emits organic, soft circular water-spreading
 * ripples (no sharp stroke borders) with a gentle breathing bounce directly into
 * the surrounding card area.
 */
class WaveView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : AppCompatImageView(context, attrs, defStyleAttr) {

    // Paint for the translucent water ripple waves (FILL only — no sharp stroke lines)
    private val waveFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    // Default vibrant gold matching @color/pro_badge_gold
    private var waveColor: Int = Color.parseColor("#FFB703")
    private var isAnimating: Boolean = false
    private var animator: ValueAnimator? = null

    private val waveCount = 3              // 3 staggered circular water ripples
    private val waveDuration = 2200L        // Calm, fluid 2.2s water dispersion cycle
    private var waveProgress = 0f          // 0.0f to 1.0f
    private var bounceScale = 1.0f         // Breathing zoom (1.0f to ~1.12f)

    // The center diamond icon scale relative to the 36sdp canvas (0.26 * 36sdp ≈ 9.4sdp)
    private val baseIconScale = 0.26f

    init {
        setWillNotDraw(false)
    }

    fun setWaveColor(color: Int) {
        waveColor = color
        invalidate()
    }

    fun startWaveAnimation() {
        if (isAnimating) return
        isAnimating = true

        animator?.cancel()
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = waveDuration
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.RESTART
            interpolator = LinearInterpolator()
            addUpdateListener { va ->
                waveProgress = va.animatedValue as Float
                // Gentle breathing bounce: oscillates smoothly between 1.0f and 1.12f
                val sinValue = sin(waveProgress * 2.0 * PI).toFloat()
                bounceScale = 1.0f + (sinValue * 0.08f).coerceAtLeast(0f)
                invalidate()
            }
            start()
        }
        invalidate()
    }

    fun stopWaveAnimation() {
        if (!isAnimating) return
        isAnimating = false
        animator?.cancel()
        animator = null
        waveProgress = 0f
        bounceScale = 1.0f
        invalidate()
    }

    // Aliases for pulse naming
    fun startPulse() = startWaveAnimation()
    fun stopPulse() = stopWaveAnimation()

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val cx = w / 2f
        val cy = h / 2f
        val minDim = minOf(w, h)

        if (isAnimating) {
            // Water wave radii:
            // innerRadius begins right at the diamond tip boundary (~0.18 of minDim)
            val innerRadius = minDim * 0.18f
            // maxRadius expands smoothly into the surrounding card (~0.48 of minDim)
            val maxRadius = minDim * 0.48f
            val radiusRange = maxRadius - innerRadius

            // 1. Draw organic circular water-spreading waves (soft translucent discs, NO sharp strokes)
            for (i in 0 until waveCount) {
                val ringProgress = (waveProgress + (i.toFloat() / waveCount)) % 1.0f

                // Ease-out dispersion curve (water moves outward quickly, then gently disperses)
                val easeProgress = 1.0f - (1.0f - ringProgress) * (1.0f - ringProgress)
                val currentRadius = innerRadius + (easeProgress * radiusRange)

                // Soft alpha decay: starts at a gentle translucent opacity and dissolves to 0
                val alpha = ((1.0f - ringProgress) * 80f).toInt().coerceIn(0, 255)

                waveFillPaint.color = waveColor
                waveFillPaint.alpha = alpha

                // Pure circular water ripple
                canvas.drawCircle(cx, cy, currentRadius, waveFillPaint)
            }

            // 2. Draw the center diamond icon with gentle breathing bounce
            canvas.save()
            val totalScale = baseIconScale * bounceScale
            canvas.scale(totalScale, totalScale, cx, cy)
            super.onDraw(canvas)
            canvas.restore()
        } else {
            // Inactive state: crisp, unscaled, static center diamond at baseIconScale
            canvas.save()
            canvas.scale(baseIconScale, baseIconScale, cx, cy)
            super.onDraw(canvas)
            canvas.restore()
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        stopWaveAnimation()
    }
}
