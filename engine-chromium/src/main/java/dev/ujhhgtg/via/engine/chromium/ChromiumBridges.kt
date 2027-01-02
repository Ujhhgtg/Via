package dev.ujhhgtg.via.engine.chromium

import android.webkit.JavascriptInterface
import dev.ujhhgtg.via.engine.PageBridge
import dev.ujhhgtg.via.engine.ScriptChannel

/** Exposes Via's synchronous JS bridges to Chromium's GinJavaBridge (`JavascriptInjector`). */
internal object ChromiumBridges {
    private class Via(private val bridge: PageBridge) {
        @JavascriptInterface fun cmd(command: Int): Int = bridge.cmd(command)
        @JavascriptInterface fun download(token: String?, url: String?, data: String?) = bridge.download(token, url, data)
        @JavascriptInterface fun postMessage(token: String?, json: String?) = bridge.postMessage(token, json)
        @JavascriptInterface fun record(url: String?, selector: String?) = bridge.record(url, selector)
        @JavascriptInterface fun addon(id: String?) = bridge.addon(id)
        @JavascriptInterface fun getInstalledAddonID(): String = bridge.getInstalledAddonID()
        @JavascriptInterface fun toast(text: String?) = bridge.toast(text)
    }

    private class Gm(private val bridge: ScriptChannel) {
        @JavascriptInterface fun call(message: String?, secret: String?): String? = bridge.call(message, secret)
    }

    fun buildInterfaces(via: PageBridge, scripts: ScriptChannel?): Map<String, Any> = buildMap {
        val page = Via(via)
        put("via", page)
        put("via_page", page)
        if (scripts != null) {
            put("via_gm", Gm(scripts))
        }
    }
}
