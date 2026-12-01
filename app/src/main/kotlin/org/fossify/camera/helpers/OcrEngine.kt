package org.fossify.camera.helpers

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.camera.core.ImageProxy
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File
import java.io.FileOutputStream

class OcrEngine(private val context: Context) {

    private val tessBaseApi by lazy { TessBaseAPI() }
    private var isInitialized = false

    @Synchronized
    fun recognize(image: ImageProxy): String? {
        return try {
            ensureInitialized()
            val bitmap = buildUprightBitmap(image) ?: return null
            try {
                tessBaseApi.setImage(bitmap)
                val text = tessBaseApi.getUTF8Text()?.trim()
                if (text != null && text.length >= MIN_TEXT_LENGTH) text else null
            } finally {
                bitmap.recycle()
            }
        } catch (ignored: Exception) {
            null
        }
    }

    fun release() {
        if (isInitialized) {
            isInitialized = false
            tessBaseApi.recycle()
        }
    }

    private fun ensureInitialized() {
        if (isInitialized) {
            return
        }
        ensureTessData()
        isInitialized = tessBaseApi.init(getTessDataParentPath(), TRAINED_LANGUAGES)
    }

    private fun ensureTessData() {
        val tessDataDir = File(getTessDataParentPath(), TESSDATA_DIR_NAME)
        if (!tessDataDir.exists() && !tessDataDir.mkdirs()) {
            return
        }

        for (language in SUPPORTED_LANGUAGES) {
            val target = File(tessDataDir, "$language.traineddata")
            if (target.exists() && target.length() > 0) {
                continue
            }
            context.assets.open("$TESSDATA_ASSETS_DIR/$language.traineddata").use { input ->
                FileOutputStream(target).use { output ->
                    input.copyTo(output)
                }
            }
        }
    }

    private fun getTessDataParentPath(): String {
        return File(context.filesDir, TESSERACT_DIR_NAME).absolutePath
    }

    private fun buildUprightBitmap(image: ImageProxy): Bitmap? {
        val plane = image.planes.firstOrNull() ?: return null
        val buffer = plane.buffer.duplicate()
        if (buffer.remaining() <= 0) {
            return null
        }

        val width = image.width
        val height = image.height
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride
        val pixels = IntArray(width * height)
        for (row in 0 until height) {
            val rowStart = row * rowStride
            for (column in 0 until width) {
                val bufferIndex = rowStart + column * pixelStride
                if (bufferIndex >= buffer.limit()) {
                    return null
                }
                val luminance = buffer.get(bufferIndex).toInt() and BYTE_MASK
                pixels[row * width + column] =
                    ALPHA_MASK or (luminance shl RED_SHIFT) or (luminance shl GREEN_SHIFT) or luminance
            }
        }

        val source = Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
        val rotationDegrees = image.imageInfo.rotationDegrees
        if (rotationDegrees == 0) {
            return source
        }

        val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
        val rotated = Bitmap.createBitmap(source, 0, 0, width, height, matrix, true)
        if (rotated != source) {
            source.recycle()
        }
        return rotated
    }

    private companion object {
        const val TESSERACT_DIR_NAME = "tesseract"
        const val TESSDATA_DIR_NAME = "tessdata"
        const val TESSDATA_ASSETS_DIR = "$TESSERACT_DIR_NAME/$TESSDATA_DIR_NAME"
        const val TRAINED_LANGUAGES = "fra+eng"
        const val MIN_TEXT_LENGTH = 10
        const val BYTE_MASK = 0xFF
        const val ALPHA_MASK = 0xFF000000.toInt()
        const val RED_SHIFT = 16
        const val GREEN_SHIFT = 8

        val SUPPORTED_LANGUAGES = listOf("fra", "eng")
    }
}
