package dev.ujhhgtg.via.tools

import android.graphics.Bitmap
import androidx.camera.core.ImageProxy
import kotlin.math.max
import kotlin.math.roundToInt

object QrBitmaps {
    private const val MAX_DECODE_DIMENSION = 1600
    private const val MAX_FULL_RES_PIXELS = 16_000_000L

    fun generate(content: String): Bitmap {
        val matrix = QrCodec.encode(content)
        val pixels = IntArray(matrix.width * matrix.height)
        for (y in 0 until matrix.height) {
            val rowOffset = y * matrix.width
            for (x in 0 until matrix.width) {
                pixels[rowOffset + x] = if (matrix[x, y]) 0xff000000.toInt() else -1
            }
        }
        return Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
    }

    fun decode(bitmap: Bitmap): String? {
        if (bitmap.width <= 0 || bitmap.height <= 0) return null
        val ownedCopy = if (bitmap.config == Bitmap.Config.HARDWARE) {
            bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: return null
        } else {
            null
        }
        val source = ownedCopy ?: bitmap
        try {
            val reader = QrCodec.createScannerReader()
            val maxSide = max(source.width, source.height)
            if (maxSide > MAX_DECODE_DIMENSION) {
                val scale = MAX_DECODE_DIMENSION.toFloat() / maxSide.toFloat()
                val scaledWidth = (source.width * scale).roundToInt().coerceAtLeast(1)
                val scaledHeight = (source.height * scale).roundToInt().coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(source, scaledWidth, scaledHeight, true)
                val scaledResult = try {
                    decodeSoftwareBitmap(scaled, reader)
                } finally {
                    if (scaled !== source) scaled.recycle()
                }
                if (scaledResult != null) return scaledResult
                if (source.width.toLong() * source.height.toLong() > MAX_FULL_RES_PIXELS) {
                    return null
                }
            }
            return decodeSoftwareBitmap(source, reader)
        } finally {
            ownedCopy?.recycle()
        }
    }

    private fun decodeSoftwareBitmap(
        bitmap: Bitmap,
        reader: com.google.zxing.MultiFormatReader,
    ): String? {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        return QrCodec.decodeImage(bitmap.width, bitmap.height, pixels, reader)
    }
}

/**
 * Single-threaded CameraX YUV frame decoder that reuses scratch buffers and a [com.google.zxing.MultiFormatReader]
 * across frames to avoid per-frame allocations.
 */
class QrFrameDecoder {
    private val reader = QrCodec.createScannerReader()
    private var yBuffer = ByteArray(0)
    private var rotatedBuffer = ByteArray(0)
    private var frameCount = 0

    fun decode(imageProxy: ImageProxy): String? {
        val plane = imageProxy.planes.firstOrNull() ?: return null
        val width = imageProxy.width
        val height = imageProxy.height
        val size = width * height
        if (size <= 0) return null

        if (yBuffer.size < size) yBuffer = ByteArray(size)
        if (rotatedBuffer.size < size) rotatedBuffer = ByteArray(size)

        val buffer = plane.buffer
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride
        buffer.rewind()

        if (pixelStride == 1 && rowStride == width && buffer.remaining() >= size) {
            buffer.get(yBuffer, 0, size)
        } else {
            val limit = buffer.limit()
            for (row in 0 until height) {
                val rowStart = row * rowStride
                val dstStart = row * width
                if (pixelStride == 1) {
                    if (rowStart + width > limit) return null
                    buffer.position(rowStart)
                    buffer.get(yBuffer, dstStart, width)
                } else {
                    for (col in 0 until width) {
                        val srcIndex = rowStart + col * pixelStride
                        if (srcIndex >= limit) return null
                        yBuffer[dstStart + col] = buffer.get(srcIndex)
                    }
                }
            }
        }

        // Most camera frames are decoded upright; on every 4th frame also check unrotated orientation
        // so vertical 1D barcodes in portrait mode still decode without doubling per-frame CPU cost.
        val rotation = imageProxy.imageInfo.rotationDegrees
        val effectiveRotation = if (rotation != 0 && (++frameCount and 3) == 0) 0 else rotation
        return QrCodec.decodeYuv(
            yData = yBuffer,
            width = width,
            height = height,
            rotationDegrees = effectiveRotation,
            reader = reader,
            rotatedScratch = rotatedBuffer,
        )
    }
}
