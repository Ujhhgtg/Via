package dev.ujhhgtg.via.tools

import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import org.junit.Assert.assertEquals
import org.junit.Test

class QrCodecTest {
    @Test
    fun roundTripsStandardAndInvertedQrImages() {
        val payload = "https://example.com/via?q=扫码测试"
        val matrix = QrCodec.encode(payload)
        val width = matrix.width
        val height = matrix.height

        val normalPixels = IntArray(width * height) { idx ->
            if (matrix[idx % width, idx / width]) 0xff000000.toInt() else 0xffffffff.toInt()
        }
        assertEquals(payload, QrCodec.decodeImage(width, height, normalPixels))

        val invertedPixels = IntArray(width * height) { idx ->
            if (matrix[idx % width, idx / width]) 0xffffffff.toInt() else 0xff000000.toInt()
        }
        assertEquals(payload, QrCodec.decodeImage(width, height, invertedPixels))
    }

    @Test
    fun decodesRotatedCode128FromYuvPlane() {
        val payload = "VIA-12345678"
        val matrix = MultiFormatWriter().encode(payload, BarcodeFormat.CODE_128, 360, 120)
        val uprightW = matrix.width
        val uprightH = matrix.height

        // rotate90CW maps src(x, y) [sensorW x sensorH] to dst(sensorH - 1 - y, x) [uprightW x uprightH].
        // Place each upright pixel (dstX, dstY) at src(x = dstY, y = sensorH - 1 - dstX).
        val sensorW = uprightH
        val sensorH = uprightW
        val y90 = ByteArray(sensorW * sensorH)
        for (dstY in 0 until uprightH) {
            for (dstX in 0 until uprightW) {
                val dark = matrix[dstX, dstY]
                val srcX = dstY
                val srcY = sensorH - 1 - dstX
                y90[srcY * sensorW + srcX] = if (dark) 0x10.toByte() else 0xF0.toByte()
            }
        }
        assertEquals(
            payload,
            QrCodec.decodeYuv(
                yData = y90,
                width = sensorW,
                height = sensorH,
                rotationDegrees = 90,
                rotatedScratch = ByteArray(sensorW * sensorH),
            ),
        )

        // Also test 270° clockwise rotation:
        // rotate270CW maps src(x, y) [W x H] to dst(y, W - 1 - x) [H x W].
        // So set src(x = W - 1 - dstY, y = dstX) where W = uprightH, H = uprightW.
        val y270 = ByteArray(sensorW * sensorH)
        for (dstY in 0 until uprightH) {
            for (dstX in 0 until uprightW) {
                val dark = matrix[dstX, dstY]
                val srcX = sensorW - 1 - dstY
                val srcY = dstX
                y270[srcY * sensorW + srcX] = if (dark) 0x10.toByte() else 0xF0.toByte()
            }
        }
        assertEquals(
            payload,
            QrCodec.decodeYuv(
                yData = y270,
                width = sensorW,
                height = sensorH,
                rotationDegrees = 270,
                rotatedScratch = ByteArray(sensorW * sensorH),
            ),
        )
    }
}
