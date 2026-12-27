package dev.ujhhgtg.via.video

import dev.ujhhgtg.via.engine.EnginePage

/** Pure metadata/controller loader for fullscreen video overlays. */
object FullscreenVideoController {
    data class Metadata(
        val isVideo: Boolean,
        val duration: Float,
        val rate: Float,
        val width: Int,
        val height: Int,
        val actions: FullscreenVideoActions?,
    )

    fun load(webView: EnginePage, onLoaded: (Metadata) -> Unit) {
        webView.evaluate(VideoScripts.metadata()) { raw ->
            val parsed = parseMetadata(raw)
            if (parsed == null) {
                onLoaded(Metadata(isVideo = false, duration = 0f, rate = 1f, width = 16, height = 9, actions = null))
                return@evaluate
            }
            val actions = if (parsed.duration > 0f) VideoBridge(webView, parsed.duration, parsed.rate) else null
            onLoaded(parsed.copy(isVideo = true, actions = actions))
        }
    }

    /** Mirrors pb.a's partial-default parser, including Infinity's -1 duration. */
    fun parseMetadata(raw: String): Metadata? {
        var value = raw
        if (value.length > 1 && value.first() == value.last() && value.first() == '"') {
            value = value.substring(1, value.length - 1)
        }
        val parts = value.split(",").dropLastWhile { it.isEmpty() }
        if (parts.size <= 2) return null

        var duration = 0f
        var rate = 1f
        var width = 16
        var height = 9
        try {
            if (parts[0].equals("Infinity", ignoreCase = true)) {
                duration = -1f
            } else {
                duration = parts[0].toFloat()
                rate = parts[1].toFloat()
            }
            width = parts[2].toInt()
            height = parts[3].toInt()
        } catch (_: Exception) {
        }
        return Metadata(isVideo = true, duration = duration, rate = rate, width = width, height = height, actions = null)
    }
}
