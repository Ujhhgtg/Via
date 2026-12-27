package dev.ujhhgtg.via.search

import dev.ujhhgtg.via.browser.UrlResolver
import dev.ujhhgtg.via.data.BookmarkRepository
import dev.ujhhgtg.via.data.BrowserDatabase
import dev.ujhhgtg.via.data.FavoritesRepository
import dev.ujhhgtg.via.data.HistoryRepository
import dev.ujhhgtg.via.data.settings.SearchSuggestionSource

data class SearchTab(val id: Long, val url: String, val title: String)
data class SearchSuggestion(val title: String, val url: String? = null, val type: Int, val tabId: Long? = null) {
    val input: String get() = url?.takeIf(String::isNotEmpty) ?: title
    companion object { const val FAVORITE = 1; const val BOOKMARK = 2; const val TAB = 4; const val HISTORY = 8; const val REMOTE = 16; const val QUERY_HISTORY = 32; const val CALCULATION = 64 }
}

/** ka/g + la/a,b: local ordering, category limits, URL dedup and process-only recent searches. */
class SuggestionRepository(database: BrowserDatabase) {
    private val bookmarks = BookmarkRepository(database)
    private val history = HistoryRepository(database)
    private val favorites = FavoritesRepository(database)

    fun local(text: String, sources: Set<SearchSuggestionSource>, tabs: List<SearchTab>): List<SearchSuggestion> {
        val query = text.trim()
        if (query.isEmpty()) {
            return if (SearchSuggestionSource.SEARCH_HISTORY in sources) {
                recent.take(5).map { SearchSuggestion(it, type = SearchSuggestion.QUERY_HISTORY) }
            } else emptyList()
        }
        if (query.length >= 10000) return emptyList()
        SearchCalculator.evaluate(query)?.let { return listOf(SearchSuggestion(it, type = SearchSuggestion.CALCULATION)) }
        val extracted = UrlResolver.extractUrls(query).mapNotNull { url ->
            url.substringAfter("://").substringBefore('/').takeIf(String::isNotEmpty)?.let { SearchSuggestion(it, url, 0) }
        }
        val anyLocal = SearchSuggestionSource.FAVORITES in sources ||
            SearchSuggestionSource.BOOKMARKS in sources ||
            SearchSuggestionSource.OPEN_TABS in sources ||
            SearchSuggestionSource.HISTORY in sources
        if (query.length >= 500 || !anyLocal) return extracted
        val rows = buildList {
            if (SearchSuggestionSource.OPEN_TABS in sources) {
                tabs.filter {
                    (it.url.startsWith("http://", true) || it.url.startsWith("https://", true)) &&
                        (it.title.contains(query) || query.length > 4 && it.url.contains(query))
                }.take(5).forEach { add(SearchSuggestion(it.title, it.url, SearchSuggestion.TAB, it.id)) }
            }
            if (SearchSuggestionSource.FAVORITES in sources) {
                favorites.search(query, 5).forEach { add(SearchSuggestion(it.title.orEmpty(), it.url, SearchSuggestion.FAVORITE)) }
            }
            if (SearchSuggestionSource.BOOKMARKS in sources) {
                bookmarks.search(query, limit = 5).forEach { add(SearchSuggestion(it.title.orEmpty(), it.url, SearchSuggestion.BOOKMARK)) }
            }
            if (SearchSuggestionSource.HISTORY in sources) {
                history.search(query, 5).forEach { add(SearchSuggestion(it.title.orEmpty(), it.url, SearchSuggestion.HISTORY)) }
            }
        }
        val seen = mutableSetOf<String>()
        return extracted + rows.filter { it.url.isNullOrEmpty() || seen.add(it.url) }
    }

    fun recordQuery(query: String) { query.trim().takeIf(String::isNotEmpty)?.let { recent.remove(it); recent.add(0, it) } }
    fun clearQueries() = recent.clear()
    companion object { private val recent = mutableListOf<String>() }
}
