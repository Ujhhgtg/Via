package dev.ujhhgtg.via.search

import dev.ujhhgtg.via.data.settings.BuiltinSearchProvider
import dev.ujhhgtg.via.data.settings.SearchProviderId
import java.util.Locale

/** Built-in search engine URL templates, locale ordering, and default shortcuts. */
object BuiltinSearchProviders {
    val DEFAULT: SearchProviderId = SearchProviderId.DEFAULT

    fun template(provider: BuiltinSearchProvider, desktop: Boolean): String = when (provider) {
        BuiltinSearchProvider.GOOGLE -> "https://www.google.com/search?q="
        BuiltinSearchProvider.BAIDU -> if (desktop) "https://www.baidu.com/s?ie=utf-8&word=" else "https://m.baidu.com/s?word="
        BuiltinSearchProvider.BING -> "https://www.bing.com/search?q="
        BuiltinSearchProvider.YANDEX -> if (desktop) "https://yandex.com/search/?text=" else "https://yandex.com/search/touch/?text="
        BuiltinSearchProvider.YAHOO -> "https://search.yahoo.com/search?p="
        BuiltinSearchProvider.STARTPAGE -> "https://startpage.com/do/search?query="
        BuiltinSearchProvider.DUCKDUCKGO -> "https://duckduckgo.com/?q="
    }

    /** Retains a custom template; an empty unknown/custom provider falls back to [DEFAULT]. */
    fun resolveTemplate(id: SearchProviderId, desktop: Boolean, custom: String?): String = when (id) {
        is SearchProviderId.Builtin -> template(id.provider, desktop)
        is SearchProviderId.Custom, SearchProviderId.InlineCustom ->
            custom?.takeIf(String::isNotEmpty) ?: template(BuiltinSearchProvider.BAIDU, desktop)
    }

    /** Uses the process locale, not the selected UI language or the provider's default ID. */
    fun ids(locale: Locale = Locale.getDefault()): List<BuiltinSearchProvider> = buildList {
        val china = locale.country.equals("CN", true)
        if (china) add(BuiltinSearchProvider.BAIDU)
        add(BuiltinSearchProvider.GOOGLE)
        if (locale.language.equals("ru", true)) add(BuiltinSearchProvider.YANDEX)
        if (!china) add(BuiltinSearchProvider.BAIDU)
        add(BuiltinSearchProvider.BING)
        if (!china) addAll(listOf(BuiltinSearchProvider.YAHOO, BuiltinSearchProvider.STARTPAGE))
        add(BuiltinSearchProvider.DUCKDUCKGO)
    }

    /** Default search engine shortcuts; user-defined searchShortcuts are overlaid by [SearchProviders]. */
    fun shortcuts(): LinkedHashMap<SearchProviderId, String> = linkedMapOf(
        SearchProviderId.Builtin(BuiltinSearchProvider.GOOGLE) to "gg",
        SearchProviderId.Builtin(BuiltinSearchProvider.BING) to "bn",
        SearchProviderId.Builtin(BuiltinSearchProvider.BAIDU) to "bd",
        SearchProviderId.Builtin(BuiltinSearchProvider.DUCKDUCKGO) to "dd",
        SearchProviderId.Builtin(BuiltinSearchProvider.STARTPAGE) to "sp",
        SearchProviderId.Builtin(BuiltinSearchProvider.YAHOO) to "yh",
        SearchProviderId.Builtin(BuiltinSearchProvider.YANDEX) to "yd",
    )
}
