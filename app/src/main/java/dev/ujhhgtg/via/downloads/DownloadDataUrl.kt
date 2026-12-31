package dev.ujhhgtg.via.downloads

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import java.util.Base64
import java.util.Locale

/** l5.a: incremental RFC 2397 data URL decoder, MIME sniffing and sampled content-length estimate. */
internal object DownloadDataUrl {
    private data class Header(val mediaType: String?, val base64: Boolean, val dataStart: Int)

    private fun parseHeader(url: String): Header? {
        if (!url.startsWith("data:", ignoreCase = true)) return null
        val comma = url.indexOf(',')
        if (comma < 0) return null
        val meta = url.substring(5, comma).trim()
        val parts = meta.split(';').map(String::trim).filter(String::isNotEmpty)
        val base64 = parts.lastOrNull()?.equals("base64", ignoreCase = true) == true
        val mediaType = parts.firstOrNull()
            ?.takeUnless { it.equals("base64", ignoreCase = true) || '=' in it }
            ?.lowercase(Locale.ROOT)
        return Header(mediaType, base64, comma + 1)
    }

    private fun decodePercentBytes(url: String, start: Int, end: Int, output: OutputStream) {
        val chunk = ByteArrayOutputStream(minOf(end - start, 4096).coerceAtLeast(16))
        var i = start
        while (i < end) {
            val ch = url[i]
            if (ch == '%' && i + 2 < end) {
                val hi = Character.digit(url[i + 1], 16)
                val lo = Character.digit(url[i + 2], 16)
                if (hi >= 0 && lo >= 0) {
                    chunk.write((hi shl 4) or lo)
                    i += 3
                } else {
                    chunk.write(ch.code)
                    i++
                }
            } else {
                chunk.write(ch.toString().toByteArray(Charsets.UTF_8))
                i++
            }
            if (chunk.size() >= 4096) {
                output.write(chunk.toByteArray())
                chunk.reset()
            }
        }
        if (chunk.size() > 0) output.write(chunk.toByteArray())
    }

    private fun decodeBase64(url: String, start: Int, end: Int, output: OutputStream): Boolean {
        val decoder = Base64.getDecoder()
        val chars = StringBuilder(4096)
        var i = start
        while (i < end) {
            val ch = if (url[i] == '%' && i + 2 < end) {
                val hi = Character.digit(url[i + 1], 16)
                val lo = Character.digit(url[i + 2], 16)
                if (hi >= 0 && lo >= 0) {
                    i += 3
                    ((hi shl 4) or lo).toChar()
                } else {
                    url[i++]
                }
            } else {
                url[i++]
            }
            if (ch == ' ' || ch == '\t' || ch == '\r' || ch == '\n') continue
            chars.append(ch)
            if (chars.length >= 4096) {
                val aligned = chars.length and 3.inv()
                val decoded = try { decoder.decode(chars.substring(0, aligned)) }
                    catch (_: IllegalArgumentException) { return false }
                output.write(decoded)
                chars.delete(0, aligned)
            }
        }
        if (chars.isNotEmpty()) {
            val decoded = try { decoder.decode(chars.toString()) }
                catch (_: IllegalArgumentException) { return false }
            output.write(decoded)
        }
        return true
    }

    fun write(url: String, output: OutputStream): Boolean {
        val header = parseHeader(url) ?: return false
        var start = header.dataStart
        var end = url.length
        while (start < end && url[start] == ' ') start++
        while (end > start && url[end - 1] == ' ') end--
        return try {
            if (header.base64) decodeBase64(url, start, end, output)
            else { decodePercentBytes(url, start, end, output); true }
        } catch (_: IOException) {
            false
        }
    }

    fun estimatedSize(url: String): Long {
        val header = parseHeader(url) ?: return 0
        val start = header.dataStart
        val total = url.length - start
        if (total <= 0) return 0
        var sampleEnd = minOf(start + 256, url.length)
        if (!header.base64) {
            if (sampleEnd >= 1 && url[sampleEnd - 1] == '%') sampleEnd--
            else if (sampleEnd >= 2 && url[sampleEnd - 2] == '%') sampleEnd -= 2
        } else {
            val aligned = ((sampleEnd - start) and 3.inv())
            if (aligned > 0) sampleEnd = start + aligned
        }
        val consumed = sampleEnd - start
        if (consumed <= 0) return 0
        val sample = ByteArrayOutputStream(256)
        val ok = if (header.base64) decodeBase64(url, start, sampleEnd, sample)
        else { decodePercentBytes(url, start, sampleEnd, sample); true }
        if (!ok) return 0
        return (sample.size().toDouble() * (total.toDouble() / consumed)).toLong()
    }

    fun mime(url: String): String? {
        val header = parseHeader(url) ?: return null
        val declared = header.mediaType
        if (!declared.isNullOrEmpty() && declared != "application/octet-stream") return declared
        val start = header.dataStart
        val sampleEnd = minOf(start + 144, url.length)
        val sample = url.substring(start, sampleEnd).trim()
        val out = ByteArrayOutputStream(128)
        val bytes = if (header.base64) {
            val trimmed = sample.filterNot { it.isWhitespace() }
            val aligned = trimmed.length and 3.inv()
            val candidate = if (aligned > 0) trimmed.substring(0, aligned) else trimmed
            runCatching { Base64.getDecoder().decode(candidate) }.getOrDefault(byteArrayOf())
        } else {
            decodePercentBytes(url, start, sampleEnd, out)
            out.toByteArray()
        }
        // l5.c.d checks exactly the first four bytes (zero-padded for a short sample).
        if (bytes.isNotEmpty()) {
            val magic = bytes.copyOf(4).joinToString("") { "%02X".format(it.toInt() and 255) }
            listOf("FFD8FF" to "image/jpeg", "89504E47" to "image/png", "47494638" to "image/gif",
                "49492A00" to "image/tiff", "424D" to "image/bmp", "504B0304" to "application/zip",
                "52617221" to "application/x-rar-compressed").firstOrNull { magic.contains(it.first) }?.let { return it.second }
        }
        return if (sample.contains("<svg ", ignoreCase = true) || sample.contains("%3Csvg", ignoreCase = true)) "image/svg+xml" else null
    }
}
