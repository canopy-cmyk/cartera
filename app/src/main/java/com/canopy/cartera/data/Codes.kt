package com.canopy.cartera.data

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.nio.charset.Charset

/** Genera el mapa de bits del código del pase con ZXing (100 % local). */
object Codes {
    fun isSquare(c: Code) = c.format == "PKBarcodeFormatQR" || c.format == "PKBarcodeFormatAztec"

    fun bitmap(c: Code): Bitmap? {
        val (fmt, w, h) = when (c.format) {
            "PKBarcodeFormatQR" -> Triple(BarcodeFormat.QR_CODE, 640, 640)
            "PKBarcodeFormatAztec" -> Triple(BarcodeFormat.AZTEC, 640, 640)
            "PKBarcodeFormatPDF417" -> Triple(BarcodeFormat.PDF_417, 800, 260)
            "PKBarcodeFormatCode128" -> Triple(BarcodeFormat.CODE_128, 800, 220)
            else -> return null
        }
        val declared = runCatching { Charset.forName(c.encoding).name() }.getOrDefault("UTF-8")
        for (cs in listOf(declared, "UTF-8")) {
            val hints = HashMap<EncodeHintType, Any>()
            hints[EncodeHintType.MARGIN] = 0
            hints[EncodeHintType.CHARACTER_SET] = cs
            if (fmt == BarcodeFormat.QR_CODE) hints[EncodeHintType.ERROR_CORRECTION] = ErrorCorrectionLevel.M
            val bmp = runCatching {
                val m = MultiFormatWriter().encode(c.message, fmt, w, h, hints)
                val px = IntArray(m.width * m.height) { if (m.get(it % m.width, it / m.width)) Color.BLACK else Color.WHITE }
                Bitmap.createBitmap(px, m.width, m.height, Bitmap.Config.ARGB_8888)
            }.getOrNull()
            if (bmp != null) return bmp
        }
        return null
    }
}
