package org.wifibridge.app

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import org.wifibridge.model.WifiQrPayload

/**
 * Generates Wi-Fi joining QR images completely offline in app memory.
 * Never writes the password, the encoded payload or bitmap to files/logs.
 */
object WifiQrBitmap {
    fun create(ssid: String, passphrase: String, pixels: Int = 512): Bitmap {
        require(pixels in 128..1024)
        val payload = WifiQrPayload.encode(ssid, passphrase)
        val matrix = QRCodeWriter().encode(
            payload,
            BarcodeFormat.QR_CODE,
            pixels,
            pixels,
            mapOf(
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.MARGIN to 2,
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M
            )
        )
        val colors = IntArray(pixels * pixels)
        for (y in 0 until pixels) {
            for (x in 0 until pixels) {
                colors[y * pixels + x] = if (matrix[x, y]) Color.BLACK else Color.WHITE
            }
        }
        return Bitmap.createBitmap(colors, pixels, pixels, Bitmap.Config.ARGB_8888)
    }
}
