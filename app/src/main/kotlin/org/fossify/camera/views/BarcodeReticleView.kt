package org.fossify.camera.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View

class BarcodeReticleView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    companion object {
        private const val RETICLE_SIZE_RATIO = 0.6f
        private const val CORNER_LENGTH_RATIO = 0.22f
        private const val RETICLE_ALPHA = 200
        private const val STROKE_WIDTH = 3f
        private const val DEFAULT_COLOR = Color.WHITE
    }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = DEFAULT_COLOR
        alpha = RETICLE_ALPHA
        strokeWidth = resources.displayMetrics.density * STROKE_WIDTH
        strokeCap = Paint.Cap.ROUND
    }

    private val cornerRect = RectF()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val halfSize = minOf(width, height) * RETICLE_SIZE_RATIO / 2f
        val left = cx - halfSize
        val top = cy - halfSize
        val right = cx + halfSize
        val bottom = cy + halfSize
        val cornerLength = halfSize * 2 * CORNER_LENGTH_RATIO

        drawCorner(canvas, left, top, cornerLength, 0f, 0f)
        drawCorner(canvas, right, top, cornerLength, 180f, 0f)
        drawCorner(canvas, left, bottom, cornerLength, 0f, 180f)
        drawCorner(canvas, right, bottom, cornerLength, 180f, 180f)
    }

    private fun drawCorner(
        canvas: Canvas,
        cornerX: Float,
        cornerY: Float,
        cornerLength: Float,
        horizontalSign: Float,
        verticalSign: Float,
    ) {
        canvas.drawLine(
            cornerX,
            cornerY,
            cornerX + horizontalSign * cornerLength,
            cornerY,
            paint,
        )
        canvas.drawLine(
            cornerX,
            cornerY,
            cornerX,
            cornerY + verticalSign * cornerLength,
            paint,
        )
    }
}
