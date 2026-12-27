package dev.ujhhgtg.via.video

import dev.ujhhgtg.via.engine.EnginePage

/** Pure Compose/controller interface for fullscreen video playback controls. */
interface FullscreenVideoActions {
    val duration: Float
    val playbackRate: Float
    fun playbackState(callback: (Int) -> Unit)
    fun seekBy(seconds: Int)
    fun setPlaybackRate(rate: Float)
    fun holdPlaybackRate(rate: Float) = Unit
}

/** c8.pb.a: immutable metadata plus page-side video operations. */
class VideoBridge(
    private val webView: EnginePage,
    override val duration: Float,
    override val playbackRate: Float,
) : FullscreenVideoActions {
    override fun playbackState(callback: (Int) -> Unit) {
        webView.evaluate(VideoScripts.playbackState()) { raw -> callback(parseInt(raw)) }
    }

    override fun seekBy(seconds: Int) {
        evaluate(VideoScripts.seekBy(seconds))
    }

    override fun setPlaybackRate(rate: Float) {
        evaluate(VideoScripts.setPlaybackRate(rate))
    }

    override fun holdPlaybackRate(rate: Float) {
        evaluate(VideoScripts.holdPlaybackRate(rate))
    }

    private fun evaluate(script: String) {
        if (script.isEmpty()) return
        try {
            webView.evaluate(script, null)
        } catch (_: Exception) {
        }
    }

    private fun parseInt(raw: String): Int {
        var value = raw
        if (value.length > 1 && value.first() == value.last() && value.first() == '"') {
            value = value.substring(1, value.length - 1)
        }
        return try {
            value.toInt()
        } catch (_: Exception) {
            0
        }
    }
}
