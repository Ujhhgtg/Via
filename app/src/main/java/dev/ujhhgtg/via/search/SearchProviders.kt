package dev.ujhhgtg.via.search

import android.content.Context
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.data.BrowserDatabase
import dev.ujhhgtg.via.data.BrowserPreferences
import dev.ujhhgtg.via.data.SettingsData
import dev.ujhhgtg.via.data.SettingsDataRepository
import dev.ujhhgtg.via.data.settings.BuiltinSearchProvider
import dev.ujhhgtg.via.data.settings.SearchProviderId
import dev.ujhhgtg.via.data.settings.WebFlags
import java.util.Locale

data class SearchProvider(val id: SearchProviderId, val name: String, val template: String)

/** Built-in & custom search provider directory and shortcut lookup. */
class SearchProviders(private val context: Context, private val preferences: BrowserPreferences, database: BrowserDatabase) {
    private val custom = SettingsDataRepository(database)

    fun list(): List<SearchProvider> {
        val builtins = BuiltinSearchProviders.ids().map { provider ->
            val id = SearchProviderId.Builtin(provider)
            SearchProvider(id, name(id), template(id))
        }
        val customEntries = custom.list(SettingsData.SEARCH_ENGINE).map {
            SearchProvider(SearchProviderId.Custom(it.id), it.title.orEmpty(), it.content.orEmpty())
        }
        return builtins + customEntries
    }

    fun name(id: SearchProviderId): String = when (id) {
        is SearchProviderId.Builtin -> context.getString(
            when (id.provider) {
                BuiltinSearchProvider.GOOGLE -> R.string.google_url
                BuiltinSearchProvider.BAIDU -> R.string.baidu_url
                BuiltinSearchProvider.BING -> R.string.bing_url
                BuiltinSearchProvider.YANDEX -> R.string.yandex_url
                BuiltinSearchProvider.YAHOO -> R.string.yahoo_url
                BuiltinSearchProvider.STARTPAGE -> R.string.startpage_url
                BuiltinSearchProvider.DUCKDUCKGO -> R.string.duckduckgo_url
            },
        )
        is SearchProviderId.Custom -> custom.find(id.dbId)?.title.orEmpty()
        SearchProviderId.InlineCustom -> context.getString(R.string.search)
    }

    fun template(id: SearchProviderId): String = BuiltinSearchProviders.resolveTemplate(
        id = id,
        desktop = preferences.webFlags and WebFlags.DESKTOP_MODE != 0L,
        custom = if (id is SearchProviderId.Custom) custom.find(id.dbId)?.content ?: preferences.searchUrl else preferences.searchUrl,
    )

    fun selectDefault(id: SearchProviderId) {
        if (id !is SearchProviderId.Builtin) preferences.searchUrl = template(id)
        preferences.searchProvider = id
    }

    fun shortcuts(): Map<SearchProviderId, String> = BuiltinSearchProviders.shortcuts().apply {
        putAll(preferences.searchShortcuts)
    }

    fun shortcut(text: String): Pair<SearchProviderId, String>? {
        val whitespace = text.indexOfFirst(Char::isWhitespace)
        if (whitespace <= 0) return null
        val prefix = text.substring(0, whitespace).trim().lowercase(Locale.ROOT)
        val id = shortcuts().entries.firstOrNull { it.value.isNotEmpty() && it.value == prefix }?.key ?: return null
        if (name(id).isEmpty()) return null
        return id to text.substring(whitespace).trim()
    }

    fun suggestionProvider(selected: SearchProviderId = preferences.searchProvider): RemoteSuggestionProvider = when (selected) {
        SearchProviderId.Builtin(BuiltinSearchProvider.GOOGLE) -> RemoteSuggestionProvider.GOOGLE
        SearchProviderId.Builtin(BuiltinSearchProvider.BAIDU) -> RemoteSuggestionProvider.BAIDU
        SearchProviderId.Builtin(BuiltinSearchProvider.BING) -> RemoteSuggestionProvider.BING
        else -> if (selected == preferences.searchProvider) {
            if (!Locale.getDefault().country.equals("CN", true) &&
                !context.resources.configuration.locales[0].toLanguageTag().equals("zh-CN", true)
            ) RemoteSuggestionProvider.GOOGLE else RemoteSuggestionProvider.BAIDU
        } else suggestionProvider(preferences.searchProvider)
    }
}
