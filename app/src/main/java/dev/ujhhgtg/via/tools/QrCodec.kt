package dev.ujhhgtg.via.tools

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.MultiFormatWriter
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.BitMatrix
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/** QR code generation and barcode/QR decoding backed by pure-Java zxing-core. */
object QrCodec {
    val SUPPORTED_SCAN_FORMATS: List<BarcodeFormat> = listOf(
        BarcodeFormat.QR_CODE,
        BarcodeFormat.CODE_39,
        BarcodeFormat.CODE_128,
        BarcodeFormat.EAN_13,
        BarcodeFormat.EAN_8,
        BarcodeFormat.UPC_A,
        BarcodeFormat.UPC_E,
        BarcodeFormat.DATA_MATRIX,
        BarcodeFormat.AZTEC,
        BarcodeFormat.PDF_417,
    )

    private val decodeHints: Map<DecodeHintType, Any> = mapOf(
        DecodeHintType.POSSIBLE_FORMATS to SUPPORTED_SCAN_FORMATS,
        DecodeHintType.CHARACTER_SET to "utf-8",
        DecodeHintType.TRY_HARDER to true,
        DecodeHintType.ALSO_INVERTED to true,
    )

    fun sideLength(content: String): Int {
        var side = 512
        while (side < content.length) side *= 2
        return side
    }

    fun encode(content: String, side: Int = sideLength(content)): BitMatrix = MultiFormatWriter().encode(
        content,
        BarcodeFormat.QR_CODE,
        side,
        side,
        mapOf(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.H,
            EncodeHintType.MARGIN to 1,
        ),
    )

    fun createScannerReader(): MultiFormatReader = MultiFormatReader().apply {
        setHints(decodeHints)
    }

    fun decodeImage(
        width: Int,
        height: Int,
        pixels: IntArray,
        reader: MultiFormatReader = createScannerReader(),
    ): String? {
        if (width <= 0 || height <= 0 || pixels.size < width * height) return null
        return decodeLuminance(RGBLuminanceSource(width, height, pixels), reader)
    }

    /**
     * Decodes a tightly-packed 8-bit luminance (`Y`) plane of dimensions [width] x [height].
     * When [rotationDegrees] is 90 or 270, the luminance buffer is rotated upright so 1D barcodes
     * held horizontally in portrait orientation decode on the first pass.
     */
    fun decodeYuv(
        yData: ByteArray,
        width: Int,
        height: Int,
        rotationDegrees: Int = 0,
        reader: MultiFormatReader = createScannerReader(),
        rotatedScratch: ByteArray? = null,
    ): String? {
        val size = width * height
        if (width <= 0 || height <= 0 || yData.size < size) return null
        val normalizedRotation = ((rotationDegrees % 360) + 360) % 360
        val sourceData: ByteArray
        val sourceWidth: Int
        val sourceHeight: Int
        when (normalizedRotation) {
            90 -> {
                sourceData = if (rotatedScratch != null && rotatedScratch.size >= size) rotatedScratch else ByteArray(size)
                rotateY90Clockwise(yData, sourceData, width, height)
                sourceWidth = height
                sourceHeight = width
            }
            270 -> {
                sourceData = if (rotatedScratch != null && rotatedScratch.size >= size) rotatedScratch else ByteArray(size)
                rotateY270Clockwise(yData, sourceData, width, height)
                sourceWidth = height
                sourceHeight = width
            }
            else -> {
                sourceData = yData
                sourceWidth = width
                sourceHeight = height
            }
        }
        val source = PlanarYUVLuminanceSource(
            sourceData,
            sourceWidth,
            sourceHeight,
            0,
            0,
            sourceWidth,
            sourceHeight,
            false,
        )
        return decodeLuminance(source, reader)
    }

    fun decodeLuminance(
        source: LuminanceSource,
        reader: MultiFormatReader = createScannerReader(),
    ): String? {
        return tryDecode(reader, BinaryBitmap(HybridBinarizer(source)))
            ?: tryDecode(reader, BinaryBitmap(GlobalHistogramBinarizer(source)))
    }

    private fun tryDecode(reader: MultiFormatReader, bitmap: BinaryBitmap): String? =
        try {
            reader.decodeWithState(bitmap).text?.takeIf(String::isNotEmpty)
        } catch (_: ReaderException) {
            null
        } finally {
            reader.reset()
        }

    private fun rotateY90Clockwise(src: ByteArray, dst: ByteArray, width: Int, height: Int) {
        for (y in 0 until height) {
            val srcRow = y * width
            val dstCol = height - 1 - y
            for (x in 0 until width) {
                dst[x * height + dstCol] = src[srcRow + x]
            }
        }
    }

    private fun rotateY270Clockwise(src: ByteArray, dst: ByteArray, width: Int, height: Int) {
        for (y in 0 until height) {
            val srcRow = y * width
            for (x in 0 until width) {
                dst[(width - 1 - x) * height + y] = src[srcRow + x]
            }
        }
    }
}
