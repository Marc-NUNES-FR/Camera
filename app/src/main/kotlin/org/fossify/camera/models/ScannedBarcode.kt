package org.fossify.camera.models

import com.google.zxing.BarcodeFormat

data class ScannedBarcode(
    val text: String,
    val format: BarcodeFormat,
)
