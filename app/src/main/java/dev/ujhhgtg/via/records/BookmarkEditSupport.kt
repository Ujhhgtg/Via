package dev.ujhhgtg.via.records

import android.content.Context
import android.os.SystemClock
import com.github.promeg.pinyinhelper.Pinyin
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.browser.UrlResolver
import dev.ujhhgtg.via.common.GeneratedDocumentState
import dev.ujhhgtg.via.search.UrlInputText
import dev.ujhhgtg.via.data.BookmarkFolder
import dev.ujhhgtg.via.data.BookmarkItem
import dev.ujhhgtg.via.data.BookmarkRepository
import dev.ujhhgtg.via.data.BrowserDatabase
import dev.ujhhgtg.via.data.BrowserPreferences
import dev.ujhhgtg.via.data.Favorite
import dev.ujhhgtg.via.data.FavoritesRepository
import dev.ujhhgtg.via.data.settings.BookmarkOrder
import dev.ujhhgtg.via.ui.ViaToast
import java.util.Locale
import java.util.UUID

internal data class BookmarkFolderRow(val folder: BookmarkFolder, val depth: Int, val selected: Boolean)

/** a8.d: order siblings first, then insert their descendants after each parent. */
internal fun bookmarkFolderTree(folders: List<BookmarkFolder>, selected: String, order: BookmarkOrder): List<BookmarkFolderRow> {
    val remaining = folders.sortedWith { first, second -> when (order) {
        BookmarkOrder.NEWEST_FIRST -> second.ordering.compareTo(first.ordering)
        BookmarkOrder.ALPHABETICAL -> compareBookmarkTitles(first.title, second.title)
        BookmarkOrder.OLDEST_FIRST -> first.ordering.compareTo(second.ordering)
    } }.toMutableList()
    val rows = arrayListOf(BookmarkFolderRow(BookmarkFolder("", null), 0, selected.isEmpty()))
    var index = 0
    while (index < rows.size) {
        val parent = rows[index]
        for (position in remaining.lastIndex downTo 0) {
            val folder = remaining[position]
            if (folder.parentFolderId == parent.folder.id) {
                rows.add(index + 1, BookmarkFolderRow(folder, parent.depth + 1, folder.id == selected))
                remaining.removeAt(position)
            }
        }
        index++
    }
    return rows
}

private fun compareBookmarkTitles(first: String?, second: String?): Int {
    if (first == null) return if (second == null) 0 else 1
    if (second == null) return -1
    for (index in 0 until minOf(first.length, second.length)) {
        val value = Pinyin.toPinyin(first[index]).uppercase(Locale.ROOT)
            .compareTo(Pinyin.toPinyin(second[index]).uppercase(Locale.ROOT))
        if (value != 0) return value
    }
    return first.length - second.length
}

/** The dialog's editbookmarkcache has a 180-second lifetime and is not a persistent preference. */
internal object BookmarkDialogFolderCache {
    private var id = ""
    private var until = 0L
    fun get() = id.takeIf { until != 0L && SystemClock.elapsedRealtime() / 1000L <= until }
    fun set(value: String) { id = value; until = SystemClock.elapsedRealtime() / 1000L + 180L }
}

internal fun saveEditedBookmark(context: Context, database: BrowserDatabase, item: BookmarkItem?, folder: String, rawUrl: String, title: String, addHome: Boolean): BookmarkItem? {
    val url = UrlResolver.normalizeInput(rawUrl, BrowserPreferences(context).effectiveSearchUrl()) ?: rawUrl
    if (addHome) {
        FavoritesRepository(database).save(Favorite(url = url, title = title))
        GeneratedDocumentState.mark(GeneratedDocumentState.HOME_CONTENT)
    }
    val repo = BookmarkRepository(database)
    val now = System.currentTimeMillis() / 1000L
    val changed: BookmarkItem
    if (item == null) {
        changed = repo.createItemReplacingUrl(url, normalizeBookmarkTitle(title), folder, now) ?: return null
    } else {
        changed = item.copy(url = url, title = normalizeBookmarkTitle(title), folderId = folder, lastUpdatedAt = now)
        if (!repo.save(changed)) return null
    }
    GeneratedDocumentState.mark(GeneratedDocumentState.BOOKMARKS)
    return changed
}

/** Orders new folders globally, unlike bookmark items' per-folder order. */
internal fun nextBookmarkFolderOrder(database: BrowserDatabase): Int = BookmarkRepository(database).nextGlobalFolderOrder()

internal fun normalizeBookmarkTitle(value: String) = buildString {
    value.forEach { if (Character.isWhitespace(it)) { if (it != '\r') append(' ') } else append(if (it == '\u00a0') ' ' else it) }
}

/** Remove a web scheme and a sole trailing root slash from a safely formatted display URL, capped at 256 chars. */
internal fun recordDisplayUrl(url: String): String {
    val display = UrlInputText.display(url)
    if (!display.startsWith("http://", true) && !display.startsWith("https://", true)) return display.take(256)
    val start = display.indexOf("://") + 3
    val end = if (display.indexOf('/', start) == display.lastIndex) display.lastIndex else display.length
    return display.substring(start, end).take(256)
}
