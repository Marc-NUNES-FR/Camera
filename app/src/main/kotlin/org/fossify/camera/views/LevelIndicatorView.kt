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
        private const val GRID_DIVISIONS = 3
        private const val GRID_LINE_WIDTH = 1f
        private const val BAR_LINE_WIDTH = 2f
        private const val CROSSHAIR_LINE_WIDTH = 1.5f
        private const val CROSSHAIR_HALF_LENGTH = 10f
        private const val BAR_LENGTH_RATIO = 0.23f
        private const val BAR_REST_OFFSET_RATIO = 0.07f
        private const val GRID_ALPHA = 64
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

    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = density * BAR_LINE_WIDTH
    }

    private val crosshairPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = WHITE_COLOR
        strokeWidth = density * CROSSHAIR_LINE_WIDTH
        strokeCap = Paint.Cap.ROUND
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        drawGrid(canvas)

        val cx = width / 2f
        val cy = height / 2f

        val isLevel = isLevel()
        drawLevelBar(canvas, cx, cy, isLevel)
        drawCrosshair(canvas, cx, cy, isLevel)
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

    private fun drawLevelBar(canvas: Canvas, cx: Float, cy: Float, isLevel: Boolean) {
        barPaint.color = if (isLevel) LEVEL_COLOR else TILTED_COLOR

        val barY = cy - BAR_REST_OFFSET_RATIO * height
        val barHalfLength = BAR_LENGTH_RATIO * width / 2f

        canvas.save()
        val cellHalfWidth = width / GRID_DIVISIONS / 2f
        val cellHalfHeight = height / GRID_DIVISIONS / 2f
        canvas.clipRect(cx - cellHalfWidth, cy - cellHalfHeight, cx + cellHalfWidth, cy + cellHalfHeight)
        canvas.rotate(rollDegrees, cx, barY)
        canvas.drawLine(cx - barHalfLength, barY, cx + barHalfLength, barY, barPaint)
        canvas.restore()
    }

    private fun drawCrosshair(canvas: Canvas, cx: Float, cy: Float, isLevel: Boolean) {
        crosshairPaint.color = if (isLevel) LEVEL_COLOR else WHITE_COLOR
        val halfLength = CROSSHAIR_HALF_LENGTH * density
        canvas.drawLine(cx - halfLength, cy, cx + halfLength, cy, crosshairPaint)
        canvas.drawLine(cx, cy - halfLength, cx, cy + halfLength, crosshairPaint)
    }

    private fun pitchErrorDegrees(): Float {
        val flatError = abs(pitchDegrees)
        val uprightError = abs(abs(pitchDegrees) - PITCH_RANGE_DEGREES)
        return min(flatError, uprightError)
    }

    private fun isLevel(): Boolean {
        return abs(rollDegrees) <= LEVEL_TOLERANCE_DEGREES && pitchErrorDegrees() <= LEVEL_TOLERANCE_DEGREES
    }

    fun onOrientationChanged(pitch: Float, roll: Float) {
        pitchDegrees = pitch
        rollDegrees = roll
        invalidate()
    }
}
