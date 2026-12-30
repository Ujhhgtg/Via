package dev.ujhhgtg.via.settings

import android.content.Context
import dev.ujhhgtg.via.browser.UrlPunycode
import dev.ujhhgtg.via.data.BrowserDatabase
import dev.ujhhgtg.via.data.BrowserPreferences
import dev.ujhhgtg.via.data.SiteConfiguration
import dev.ujhhgtg.via.data.SiteConfigurationRepository
import dev.ujhhgtg.via.data.settings.WebFlags
import dev.ujhhgtg.via.common.GeneratedDocumentState
import java.util.Locale

/** jb.l5 and c8.ua.Q1: page exceptions and the browser popup share the original conf records. */
class TextZoomRepository(context: Context) {
    private val preferences = BrowserPreferences(context)
    private val sites = SiteConfigurationRepository(BrowserDatabase.shared(context))
    init { GeneratedDocumentState.initialize(preferences) }

    var global: Int
        get() = preferences.textSize
        set(value) {
            if (value > 0) {
                preferences.textSize = value
                GeneratedDocumentState.mark(GeneratedDocumentState.PAGE_SETTINGS) // jb.l5.s
            }
        }

    var forceZoom: Boolean
        get() = preferences.webFlags and WebFlags.FORCE_ZOOM != 0L
        set(value) {
            preferences.webFlags = if (value) preferences.webFlags or WebFlags.FORCE_ZOOM else preferences.webFlags and WebFlags.FORCE_ZOOM.inv()
        }

    fun exceptions(): Map<String, Int> = sites.all().mapNotNull { stored ->
        sites.get(stored.domain)?.takeIf { it.isEnabled && it.textZoomOverride > 0 }?.let { stored.domain to it.textZoomOverride }
    }.toMap()

    /** Encodes domain/IP/URL exception input consistently with SiteConf authority keys. */
    fun encodeExceptionInput(input: String): String = dev.ujhhgtg.via.browser.UrlResolver.normalizeSiteKey(input)

    fun saveException(domain: String, percent: Int) {
        val key = normalize(domain)
        if (key.isEmpty()) return
        val existing = sites.get(key) ?: SiteConfiguration(key, null)
        sites.put(existing.withEnabled(true).withTextZoom(percent))
        GeneratedDocumentState.mark(GeneratedDocumentState.PAGE_SETTINGS) // jb.l5.l
    }

    fun deleteException(domain: String) {
        val key = normalize(domain)
        if (key.isEmpty()) return
        val existing = sites.get(key) ?: return
        val changed = existing.withTextZoom(0)
        if (changed.isEmpty) sites.remove(key) else sites.put(changed)
        GeneratedDocumentState.mark(GeneratedDocumentState.PAGE_SETTINGS) // jb.l5.r
    }

    fun overrideForUrl(url: String): Int = dev.ujhhgtg.via.browser.DocumentPolicy.authority(url).takeIf(String::isNotEmpty)?.let { sites.get(it) }
        ?.takeIf { it.isEnabled }?.textZoomOverride ?: 0

    /** c8.ua.Q1 removes a popup-created override when its value equals the global setting. */
    fun saveForUrl(url: String, percent: Int) {
        val key = dev.ujhhgtg.via.browser.DocumentPolicy.authority(url).takeIf(String::isNotEmpty) ?: return
        val existing = sites.get(key) ?: SiteConfiguration(key, null)
        val changed = existing.withEnabled(true).withTextZoom(if (percent == global) 0 else percent)
        if (changed.isEmpty) sites.remove(key) else sites.put(changed)
    }

    companion object {
        private fun normalize(value: String) = value.trim().lowercase(Locale.ROOT)

        /** k8.p: compare labels from the domain suffix, retaining the original case order. */
        internal val domainOrder = Comparator<String> { first, second ->
            var length = first.length
            var otherLength = second.length
            var firstStart = length
            var otherStart = otherLength
            var result = 0
            while (length > 0 && otherLength > 0) {
                val dot = first.lastIndexOf('.', length)
                val otherDot = second.lastIndexOf('.', otherLength)
                firstStart = dot + 1
                otherStart = otherDot + 1
                val count = length - firstStart
                for (index in 0 until minOf(count, otherLength - otherStart)) {
                    result = first[firstStart + index] - second[otherStart + index]
                    if (result != 0) break
                }
                if (result != 0) break
                result = count - otherLength + otherStart
                if (result != 0) break
                length = dot - 1
                otherLength = otherDot - 1
            }
            if (result == 0) firstStart - otherStart else result
        }
    }
}
