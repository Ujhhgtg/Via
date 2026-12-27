package dev.ujhhgtg.via.ui

import android.net.Uri
import dev.ujhhgtg.via.search.SearchProvider
import java.net.URLDecoder

/**
 * Pure query extraction and URL builder for Via's search engine quick-switch strip.
 * UI rendering lives in Compose `ViaBrowserSearchStrip`.
 */
object SearchStrip {
    private val HOST_FAMILIES = listOf(".baidu.com", ".bing.com", "/www.google.com", ".sogou.com")

    fun extractQuery(url: String, template: String): String? {
        if (url.isEmpty() || template.isEmpty()) return null
        val templateHostSlash = template.indexOf('/', 8)
        val urlHostSlash = url.indexOf('/', 8)
        val hostEnd: Int
        if (templateHostSlash > 0) {
            if (urlHostSlash < 0) return null
            if (url.startsWith(template.substring(0, templateHostSlash - 1))) {
                hostEnd = urlHostSlash
            } else {
                val inFamily = HOST_FAMILIES.any { template.lastIndexOf(it, templateHostSlash) > 0 && url.lastIndexOf(it, urlHostSlash) > 0 }
                if (!inFamily) return null
                hostEnd = urlHostSlash
            }
            if (url.lastIndexOf(".baidu.com", hostEnd) > 0 && template.indexOf("/s?", templateHostSlash) > 0 && url.indexOf("/s?", hostEnd) < 0) return null
        }
        var placeholder = template.indexOf("%s")
        if (placeholder < 0) placeholder = template.indexOf("%S")
        if (placeholder < 0) placeholder = template.indexOf("%@")
        if (placeholder < 0) placeholder = template.length
        val queryStart = template.indexOf('?')
        if (placeholder == 0 && template.length == 2) return url
        return if (queryStart !in 0..placeholder) {
            val head = template.substring(0, placeholder)
            if (!url.startsWith(head)) return null
            if (placeholder != template.length && placeholder != template.length - 2) {
                val tail = template.substring(placeholder + 2)
                val valueEnd = url.indexOf(tail, head.length)
                if (valueEnd < 0) return null
                decode(url.substring(head.length, valueEnd))
            } else {
                var valueEnd = url.indexOf('?', head.length)
                if (valueEnd < 0) valueEnd = url.indexOf('#', head.length)
                if (valueEnd < 0) valueEnd = url.length
                decode(url.substring(head.length, valueEnd))
            }
        } else {
            var ampersand = template.lastIndexOf('&', placeholder)
            ampersand = if (ampersand > queryStart) ampersand else queryStart
            val needle = template.substring(ampersand + 1, placeholder)
            if (needle.isEmpty() || needle.length + 1 >= url.length) return null
            var value = findParameterValue(url, needle)
            if (value == null && template.indexOf(".baidu.com") > 0) value = findParameterValue(url, "wd=")
            if (value == null) return null
            if (placeholder != template.length && placeholder != template.length - 2) {
                val tail = template.substring(placeholder + 2)
                val valueEnd = value.indexOf(tail)
                if (valueEnd < 0) return null
                decode(value.substring(0, valueEnd))
            } else {
                decode(value)
            }
        }
    }

    private fun findParameterValue(url: String, needle: String): String? {
        var from = 0
        while (from + needle.length <= url.length) {
            val at = url.indexOf(needle, from)
            if (at < 0) return null
            if (at > 0 && (url[at - 1] == '&' || url[at - 1] == '?')) {
                var end = url.indexOf('&', at + needle.length)
                val hash = url.indexOf('#', at + needle.length)
                if (hash in 0..end || end < 0) end = if (hash >= 0) hash else url.length
                return url.substring(at + needle.length, end)
            }
            from = at + needle.length
        }
        return null
    }

    private fun decode(value: String): String? = try {
        URLDecoder.decode(value, "UTF-8").trim().takeIf { it.isNotEmpty() }
    } catch (_: Exception) {
        value.trim().takeIf { it.isNotEmpty() }
    }

    fun buildSearchUrl(provider: SearchProvider, query: String, encode: (String) -> String = { Uri.encode(it) }): String {
        val template = provider.template
        val placeholder = intArrayOf(template.indexOf("%@"), template.indexOf("%s"), template.indexOf("%S")).filter { it >= 0 }.minOrNull()
            ?: return template + encode(query.trim())
        return template.substring(0, placeholder) + encode(query.trim()) + template.substring(placeholder + 2)
    }
}
