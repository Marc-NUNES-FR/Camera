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
            val barcode = decode(image)
            if (barcode != null) {
                onBarcodeDetected(barcode)
            }
        } catch (e: Exception) {
            // decoding failures are expected on most frames
        } finally {
            image.close()
        }
    }

    private fun decode(image: ImageProxy): ScannedBarcode? {
        val plane = image.planes.firstOrNull() ?: return null
        val buffer = plane.buffer
        val bytes = ByteArray(buffer.remaining())
        buffer.get(bytes)
        var source: LuminanceSource = PlanarYUVLuminanceSource(
            bytes,
            plane.rowStride,
            image.height,
            0,
            0,
            image.width,
            image.height,
            false,
        )

        val counterClockwiseRotations =
            (FULL_ROTATION_DEGREES - image.imageInfo.rotationDegrees) / QUARTER_ROTATION_DEGREES
        repeat(counterClockwiseRotations) {
            source = source.rotateCounterClockwise()
        }

        val result = try {
            reader.decodeWithState(BinaryBitmap(HybridBinarizer(source)))
        } catch (e: ReaderException) {
            null
        } finally {
            reader.reset()
        } ?: return null

        return ScannedBarcode(result.text, result.barcodeFormat)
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
