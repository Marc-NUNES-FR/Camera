package org.fossify.camera.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import kotlin.math.abs
import kotlin.math.min

class LevelIndicatorView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    companion object {
        private const val LEVEL_TOLERANCE_DEGREES = 3f
        private const val PITCH_RANGE_DEGREES = 90f
        private const val MAX_PITCH_OFFSET_RATIO = 0.8f
        private const val RADIUS_RATIO = 4f
        private const val CENTER_DOT_RATIO = 0.18f
        private const val TICK_WIDTH_RATIO = 0.25f
        private const val STROKE_WIDTH_MEDIUM = 2f
        private const val STROKE_WIDTH_THICK = 3f
        private const val TRANSLUCENT_ALPHA = 128
        private const val OPAQUE_ALPHA = 255
        private const val DEFAULT_COLOR = Color.WHITE
        private val LEVEL_COLOR = Color.rgb(76, 217, 100)
    }

    private var pitchDegrees = 0f
    private var rollDegrees = 0f

    private val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = DEFAULT_COLOR
        alpha = TRANSLUCENT_ALPHA
        strokeWidth = resources.displayMetrics.density * STROKE_WIDTH_MEDIUM
    }

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = DEFAULT_COLOR
        strokeWidth = resources.displayMetrics.density * STROKE_WIDTH_THICK
        strokeCap = Paint.Cap.ROUND
    }

    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = DEFAULT_COLOR
        strokeWidth = resources.displayMetrics.density * STROKE_WIDTH_MEDIUM
        strokeCap = Paint.Cap.ROUND
    }

    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = DEFAULT_COLOR
    }

    private val levelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = LEVEL_COLOR
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val radius = min(width, height) / RADIUS_RATIO

        val isLevel = abs(pitchDegrees) <= LEVEL_TOLERANCE_DEGREES &&
                abs(rollDegrees) <= LEVEL_TOLERANCE_DEGREES
        val currentColor = if (isLevel) LEVEL_COLOR else DEFAULT_COLOR

        outlinePaint.color = currentColor
        linePaint.color = currentColor
        tickPaint.color = currentColor
        dotPaint.color = currentColor
        outlinePaint.alpha = if (isLevel) OPAQUE_ALPHA else TRANSLUCENT_ALPHA

        canvas.drawCircle(cx, cy, radius, outlinePaint)

        canvas.save()
        canvas.rotate(rollDegrees, cx, cy)
        canvas.drawLine(cx - radius, cy, cx + radius, cy, linePaint)
        canvas.restore()

        val clampedPitch = pitchDegrees.coerceIn(-PITCH_RANGE_DEGREES, PITCH_RANGE_DEGREES)
        val pitchOffset = clampedPitch / PITCH_RANGE_DEGREES * radius * MAX_PITCH_OFFSET_RATIO
        val tickY = cy - pitchOffset
        val tickHalfWidth = radius * TICK_WIDTH_RATIO
        canvas.drawLine(cx - tickHalfWidth, tickY, cx + tickHalfWidth, tickY, tickPaint)

        if (isLevel) {
            canvas.drawCircle(cx, cy, radius * CENTER_DOT_RATIO, levelPaint)
        }
    }

    fun onOrientationChanged(pitch: Float, roll: Float) {
        pitchDegrees = pitch
        rollDegrees = roll
        invalidate()
    }
}
