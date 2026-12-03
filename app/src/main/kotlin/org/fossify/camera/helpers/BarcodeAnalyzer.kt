package org.fossify.camera.helpers

import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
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
import java.util.concurrent.TimeUnit

class BarcodeAnalyzer(
    private val onBarcodeDetected: (ScannedBarcode) -> Unit,
) : ImageAnalysis.Analyzer {

    private val scanner: BarcodeScanner? by lazy {
        runCatching {
            BarcodeScanning.getClient(
                BarcodeScannerOptions.Builder()
                    .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
                    .build()
            )
        }.getOrNull()
    }

    @Volatile
    private var mlKitConsecutiveFailures = 0

    @Volatile
    private var mlKitDisabled = false

    @Volatile
    private var useMlKitNext = false

    private val reader = MultiFormatReader().apply {
        setHints(
            mapOf(
                DecodeHintType.POSSIBLE_FORMATS to SUPPORTED_FORMATS,
                DecodeHintType.TRY_HARDER to true,
            )
        )
    }

    override fun analyze(image: ImageProxy) {
        val mlKitScanner = if (mlKitDisabled) null else scanner
        if (mlKitScanner != null && useMlKitNext) {
            analyzeWithMlKit(image, mlKitScanner)
            return
        }

        analyzeWithZxing(image)
    }

    @OptIn(ExperimentalGetImage::class)
    private fun analyzeWithMlKit(image: ImageProxy, mlKitScanner: BarcodeScanner) {
        val mediaImage = image.image
        if (mediaImage == null) {
            useMlKitNext = false
            image.close()
            return
        }

        val inputImage = InputImage.fromMediaImage(mediaImage, image.imageInfo.rotationDegrees)
        val result = try {
            Tasks.await(mlKitScanner.process(inputImage), MLKIT_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS)
        } catch (ignored: Exception) {
            null
        }

        if (result == null) {
            mlKitConsecutiveFailures++
            if (mlKitConsecutiveFailures >= MLKIT_MAX_CONSECUTIVE_FAILURES) {
                mlKitDisabled = true
            }
        } else {
            mlKitConsecutiveFailures = 0
            result.firstNotNullOfOrNull { it.toScannedBarcode() }?.let(onBarcodeDetected)
        }

        useMlKitNext = false
        image.close()
    }

    private fun analyzeWithZxing(image: ImageProxy) {
        try {
            val barcode = decodeWithZxing(image)
            if (barcode != null) {
                useMlKitNext = false
                onBarcodeDetected(barcode)
            } else {
                useMlKitNext = true
            }
        } catch (ignored: Exception) {
            useMlKitNext = true
        } finally {
            image.close()
        }
    }

    private fun Barcode.toScannedBarcode(): ScannedBarcode? {
        val text = rawValue ?: return null
        val format = when (format) {
            Barcode.FORMAT_QR_CODE -> BarcodeFormat.QR_CODE
            Barcode.FORMAT_AZTEC -> BarcodeFormat.AZTEC
            Barcode.FORMAT_DATA_MATRIX -> BarcodeFormat.DATA_MATRIX
            Barcode.FORMAT_PDF417 -> BarcodeFormat.PDF_417
            Barcode.FORMAT_EAN_13 -> BarcodeFormat.EAN_13
            Barcode.FORMAT_EAN_8 -> BarcodeFormat.EAN_8
            Barcode.FORMAT_UPC_A -> BarcodeFormat.UPC_A
            Barcode.FORMAT_UPC_E -> BarcodeFormat.UPC_E
            Barcode.FORMAT_CODE_128 -> BarcodeFormat.CODE_128
            Barcode.FORMAT_CODE_93 -> BarcodeFormat.CODE_93
            Barcode.FORMAT_CODE_39 -> BarcodeFormat.CODE_39
            Barcode.FORMAT_CODABAR -> BarcodeFormat.CODABAR
            Barcode.FORMAT_ITF -> BarcodeFormat.ITF
            else -> return null
        }
        return ScannedBarcode(text, format)
    }

    private fun decodeWithZxing(image: ImageProxy): ScannedBarcode? {
        val plane = image.planes.firstOrNull() ?: return null
        val luminance = buildLuminanceSource(plane, image.width, image.height) ?: return null
        val upright = rotateToUpright(luminance, image.imageInfo.rotationDegrees)

        for (source in listOf(upright) + buildCroppedSources(upright)) {
            val result = decodeWithVariants(source) ?: continue

            return ScannedBarcode(result.text, result.barcodeFormat)
        }
        return null
    }

    private fun decodeWithVariants(source: LuminanceSource): Result? {
        return decode(source) { BinaryBitmap(HybridBinarizer(it)) }
            ?: decode(source) { BinaryBitmap(GlobalHistogramBinarizer(it)) }
            ?: decode(source.invert()) { BinaryBitmap(HybridBinarizer(it)) }
            ?: decode(ContrastStretchLuminanceSource(source)) { BinaryBitmap(HybridBinarizer(it)) }
            ?: decode(ContrastStretchLuminanceSource(source)) {
                BinaryBitmap(GlobalHistogramBinarizer(it))
            }
    }

    private fun buildCroppedSources(source: LuminanceSource): List<LuminanceSource> {
        val results = mutableListOf<LuminanceSource>()
        for (fraction in CROP_FRACTIONS) {
            val cropWidth = (source.width * fraction).toInt()
            val cropHeight = (source.height * fraction).toInt()
            if (cropWidth < MIN_CROP_SIZE || cropHeight < MIN_CROP_SIZE) {
                continue
            }
            val left = (source.width - cropWidth) / 2
            val top = (source.height - cropHeight) / 2
            results.add(source.crop(left, top, cropWidth, cropHeight))
        }
        return results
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
            val data = ByteArray(buffer.remaining())
            buffer.get(data)
            buffer.rewind()
            val cleanData = removeRowPadding(data, plane.rowStride, width, height)
            return PlanarYUVLuminanceSource(cleanData, width, height, 0, 0, width, height, false)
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

    private fun removeRowPadding(
        data: ByteArray,
        rowStride: Int,
        width: Int,
        height: Int,
    ): ByteArray {
        if (rowStride == width) {
            return data
        }

        val cleanData = ByteArray(width * height)
        for (row in 0 until height) {
            System.arraycopy(data, row * rowStride, cleanData, row * width, width)
        }
        return cleanData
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

    private class ContrastStretchLuminanceSource(
        delegate: LuminanceSource,
    ) : LuminanceSource(delegate.width, delegate.height) {

        private val stretchedLuminances = stretch(delegate.matrix)

        override fun getRow(y: Int, row: ByteArray?): ByteArray {
            val target = if (row == null || row.size < width) ByteArray(width) else row
            System.arraycopy(stretchedLuminances, y * width, target, 0, width)
            return target
        }

        override fun getMatrix(): ByteArray = stretchedLuminances.copyOf()

        override fun isCropSupported(): Boolean = false

        override fun isRotateSupported(): Boolean = false

        private fun stretch(matrix: ByteArray): ByteArray {
            var min = MAX_LUMINANCE
            var max = 0
            for (byte in matrix) {
                val value = byte.toInt() and BYTE_MASK
                if (value < min) min = value
                if (value > max) max = value
            }

            val range = max - min
            if (range >= MAX_LUMINANCE) {
                return matrix
            }
            if (range <= MIN_STRETCH_RANGE) {
                return ByteArray(matrix.size) { NEUTRAL_LUMINANCE.toByte() }
            }

            return ByteArray(matrix.size) { index ->
                val value = matrix[index].toInt() and BYTE_MASK
                (((value - min) * MAX_LUMINANCE) / range).toByte()
            }
        }
    }

    companion object {
        private const val FULL_ROTATION_DEGREES = 360
        private const val QUARTER_ROTATION_DEGREES = 90
        private const val MIN_CROP_SIZE = 200
        private const val MAX_LUMINANCE = 255
        private const val NEUTRAL_LUMINANCE = 128
        private const val BYTE_MASK = 0xFF
        private const val MIN_STRETCH_RANGE = 1
        private const val MLKIT_TIMEOUT_MILLIS = 800L
        private const val MLKIT_MAX_CONSECUTIVE_FAILURES = 5

        private val CROP_FRACTIONS = listOf(0.5f, 0.25f)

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
