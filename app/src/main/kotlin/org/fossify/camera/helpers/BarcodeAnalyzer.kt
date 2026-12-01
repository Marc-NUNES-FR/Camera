package org.fossify.camera.helpers

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.Result
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import org.fossify.camera.models.ScannedBarcode

class BarcodeAnalyzer(
    private val onBarcodeDetected: (ScannedBarcode) -> Unit,
) : ImageAnalysis.Analyzer {

    private val reader = MultiFormatReader().apply {
        setHints(
            mapOf(
                DecodeHintType.POSSIBLE_FORMATS to SUPPORTED_FORMATS,
                DecodeHintType.TRY_HARDER to true,
            )
        )
    }

    override fun analyze(image: ImageProxy) {
        try {
            val barcode = decodeFrame(image)
            if (barcode != null) {
                onBarcodeDetected(barcode)
            }
        } catch (ignored: Exception) {
        } finally {
            image.close()
        }
    }

    fun decodeFrame(image: ImageProxy): ScannedBarcode? {
        val plane = image.planes.firstOrNull() ?: return null
        val luminance = buildLuminanceSource(plane, image.width, image.height) ?: return null
        val upright = rotateToUpright(luminance, image.imageInfo.rotationDegrees)

        val result = decode(upright) { BinaryBitmap(HybridBinarizer(it)) }
            ?: decode(upright) { BinaryBitmap(GlobalHistogramBinarizer(it)) }
            ?: return null

        return ScannedBarcode(result.text, result.barcodeFormat)
    }

    private fun buildLuminanceSource(
        plane: ImageProxy.PlaneProxy,
        width: Int,
        height: Int,
    ): LuminanceSource? {
        val buffer = plane.buffer
        if (buffer.remaining() <= 0) {
            return null
        }

        val pixelStride = plane.pixelStride
        if (pixelStride == 1) {
            val bytes = ByteArray(buffer.remaining())
            buffer.get(bytes)
            return PlanarYUVLuminanceSource(
                bytes,
                plane.rowStride,
                height,
                0,
                0,
                width,
                height,
                false,
            )
        }

        val bytes = ByteArray(width * height)
        for (row in 0 until height) {
            val rowStart = row * plane.rowStride
            for (column in 0 until width) {
                val bufferIndex = rowStart + column * pixelStride
                if (bufferIndex >= buffer.limit()) {
                    return null
                }
                bytes[row * width + column] = buffer.get(bufferIndex)
            }
        }
        return PlanarYUVLuminanceSource(bytes, width, height, 0, 0, width, height, false)
    }

    private fun rotateToUpright(
        source: LuminanceSource,
        rotationDegrees: Int,
    ): LuminanceSource {
        var result = source
        val counterClockwiseRotations =
            (FULL_ROTATION_DEGREES - rotationDegrees) % FULL_ROTATION_DEGREES /
                    QUARTER_ROTATION_DEGREES
        repeat(counterClockwiseRotations) {
            result = result.rotateCounterClockwise()
        }
        return result
    }

    private fun decode(
        source: LuminanceSource,
        binarizer: (LuminanceSource) -> BinaryBitmap,
    ): Result? {
        return try {
            reader.decode(binarizer(source))
        } catch (ignored: ReaderException) {
            null
        } finally {
            reader.reset()
        }
    }

    companion object {
        private const val FULL_ROTATION_DEGREES = 360
        private const val QUARTER_ROTATION_DEGREES = 90

        private val SUPPORTED_FORMATS = listOf(
            BarcodeFormat.QR_CODE,
            BarcodeFormat.AZTEC,
            BarcodeFormat.DATA_MATRIX,
            BarcodeFormat.PDF_417,
            BarcodeFormat.EAN_13,
            BarcodeFormat.EAN_8,
            BarcodeFormat.UPC_A,
            BarcodeFormat.UPC_E,
            BarcodeFormat.CODE_128,
            BarcodeFormat.CODE_93,
            BarcodeFormat.CODE_39,
            BarcodeFormat.CODABAR,
            BarcodeFormat.ITF,
        )
    }
}
