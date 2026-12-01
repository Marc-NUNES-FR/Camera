package org.fossify.camera.helpers

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import org.fossify.camera.models.ScannedBarcode

class ScanModeAnalyzer(
    private val ocrEngine: OcrEngine,
    private val isBarcodeEnabled: () -> Boolean,
    private val isOcrEnabled: () -> Boolean,
    private val onBarcodeDetected: (ScannedBarcode) -> Unit,
    private val onOcrDetected: (String) -> Unit,
) : ImageAnalysis.Analyzer {

    private val barcodeReader = BarcodeAnalyzer({})
    private var lastOcrAt = 0L

    override fun analyze(image: ImageProxy) {
        try {
            if (isBarcodeEnabled()) {
                val barcode = barcodeReader.decodeFrame(image)
                if (barcode != null) {
                    onBarcodeDetected(barcode)
                }
            }
            if (isOcrEnabled()) {
                maybeRunOcr(image)
            }
        } catch (ignored: Exception) {
        } finally {
            image.close()
        }
    }

    private fun maybeRunOcr(image: ImageProxy) {
        val now = System.currentTimeMillis()
        if (now - lastOcrAt < OCR_MIN_INTERVAL_MS) {
            return
        }
        lastOcrAt = now
        val text = ocrEngine.recognize(image)
        if (text != null) {
            onOcrDetected(text)
        }
    }

    private companion object {
        const val OCR_MIN_INTERVAL_MS = 2000L
    }
}
