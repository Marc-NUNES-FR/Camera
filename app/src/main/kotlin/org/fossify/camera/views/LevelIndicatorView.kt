package org.fossify.camera.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import kotlin.math.abs

class LevelIndicatorView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    companion object {
        private const val LEVEL_TOLERANCE_DEGREES = 3f
        private const val PITCH_RANGE_DEGREES = 90f
        private const val GRID_DIVISIONS = 3
        private const val GRID_LINE_WIDTH = 1f
        private const val HORIZON_LINE_WIDTH = 2f
        private const val CROSSHAIR_LINE_WIDTH = 1.5f
        private const val CROSSHAIR_LENGTH = 8f
        private const val GRID_ALPHA = 64
        private const val HORIZON_OVERSCAN_RATIO = 0.1f
        private const val HORIZON_ALPHA_TILTED = 230
        private const val HORIZON_ALPHA_LEVEL = 255
        private const val WHITE_COLOR = Color.WHITE
        private val LEVEL_COLOR = Color.rgb(128, 230, 224)
        private val TILTED_COLOR = Color.rgb(240, 205, 80)
    }

    private var pitchDegrees = 0f
    private var rollDegrees = 0f

    private val density = resources.displayMetrics.density

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = WHITE_COLOR
        alpha = GRID_ALPHA
        strokeWidth = density * GRID_LINE_WIDTH
    }

    private val horizonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = density * HORIZON_LINE_WIDTH
        strokeCap = Paint.Cap.ROUND
    }

    private val crosshairPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = WHITE_COLOR
        alpha = HORIZON_ALPHA_TILTED
        strokeWidth = density * CROSSHAIR_LINE_WIDTH
        strokeCap = Paint.Cap.ROUND
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        drawGrid(canvas)

        val cx = width / 2f
        val cy = height / 2f

        val isLevel = isLevel()
        val currentColor = if (isLevel) LEVEL_COLOR else TILTED_COLOR
        horizonPaint.color = currentColor
        horizonPaint.alpha = if (isLevel) HORIZON_ALPHA_LEVEL else HORIZON_ALPHA_TILTED

        drawCrosshair(canvas, cx, cy, currentColor)

        canvas.save()
        canvas.rotate(rollDegrees, cx, cy)
        val overscan = width * HORIZON_OVERSCAN_RATIO
        canvas.drawLine(-overscan, cy, width + overscan, cy, horizonPaint)
        canvas.restore()
    }

    private fun drawGrid(canvas: Canvas) {
        val verticalStep = width / GRID_DIVISIONS.toFloat()
        val horizontalStep = height / GRID_DIVISIONS.toFloat()
        for (index in 1 until GRID_DIVISIONS) {
            val x = verticalStep * index
            val y = horizontalStep * index
            canvas.drawLine(x, 0f, x, height.toFloat(), gridPaint)
            canvas.drawLine(0f, y, width.toFloat(), y, gridPaint)
        }
    }

    private fun drawCrosshair(canvas: Canvas, cx: Float, cy: Float, color: Int) {
        crosshairPaint.color = color
        val halfLength = CROSSHAIR_LENGTH * density
        canvas.drawLine(cx - halfLength, cy, cx + halfLength, cy, crosshairPaint)
        canvas.drawLine(cx, cy - halfLength, cx, cy + halfLength, crosshairPaint)
    }

    private fun isLevel(): Boolean {
        val isRollLevel = abs(rollDegrees) <= LEVEL_TOLERANCE_DEGREES
        val isPitchFlat = abs(pitchDegrees) <= LEVEL_TOLERANCE_DEGREES
        val isPitchUpright = abs(abs(pitchDegrees) - PITCH_RANGE_DEGREES) <= LEVEL_TOLERANCE_DEGREES
        return isRollLevel && (isPitchFlat || isPitchUpright)
    }

    fun onOrientationChanged(pitch: Float, roll: Float) {
        pitchDegrees = pitch
        rollDegrees = roll
        invalidate()
    }
}
