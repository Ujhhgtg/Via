package dev.ujhhgtg.via.engine

object GeneratedPages {
    private val documents = setOf(
        "homepage.html", "homepage2.html", "bookmarks.html", "folder.html", "history.html", "catalog.html",
        "log.html", "res.html", "save.html", "about.html", "blank.html", "images.html",
    )

    fun isDocument(url: String, filesPath: String): Boolean {
        val prefix = "file://$filesPath/"
        return url.startsWith(prefix) && url.substring(prefix.length).substringBefore('?').substringBefore('#') in documents
    }
}
