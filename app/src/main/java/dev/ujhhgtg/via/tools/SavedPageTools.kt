package dev.ujhhgtg.via.tools

import android.app.Activity
import android.content.Context
import dev.ujhhgtg.via.common.StagedDeletion
import dev.ujhhgtg.via.common.StagedFileTrash
import dev.ujhhgtg.via.engine.EnginePage
import dev.ujhhgtg.via.ui.ViaToast
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.data.BrowserPreferences
import dev.ujhhgtg.via.data.settings.AppFlags
import dev.ujhhgtg.via.ui.dialog.ViaDialog
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

typealias SavedPageDeletion = StagedDeletion

/** c8.ua.P1/X, c8.s6.k0/C4, z8.c1.n/L and z8.v1: MHTML or A4 PDF to app offline storage. */
object SavedPageTools {
    private val _changes = MutableStateFlow(0L)
    val changes: StateFlow<Long> = _changes.asStateFlow()

    fun notifyChanged() {
        _changes.update { it + 1L }
    }

    fun show(activity: Activity, view: EnginePage, title: String = view.title.orEmpty(), onViewSavedPages: (() -> Unit)? = null) {
        if (view.url.orEmpty().startsWith("file://", true)) { ViaToast.makeText(activity, R.string.cannot_work, ViaToast.LENGTH_SHORT).show(); return }
        val preferences = BrowserPreferences(activity)
        // Without MHT support the page can only be saved as PDF, so the choice is not offered.
        val archive = dev.ujhhgtg.via.engine.Engines.backend.capabilities.mhtArchive
        val initial = title.ifEmpty { UUID.randomUUID().toString().uppercase(Locale.ROOT) }
        ViaDialog(activity).title(R.string.action_save_web_page)
            .input(initial, activity.getString(R.string.hint_title), 1)
            .apply { if (archive) check(R.string.save_as_pdf, preferences.appFlags and AppFlags.SAVE_AS_PDF != 0) }
            .positive(android.R.string.ok) { _, result ->
                val name = result.edit?.firstOrNull()?.takeIf(String::isNotEmpty) ?: return@positive
                val pdf = !archive || result.checked
                if (archive) {
                    preferences.appFlags = if (pdf) preferences.appFlags or AppFlags.SAVE_AS_PDF
                    else preferences.appFlags and AppFlags.SAVE_AS_PDF.inv()
                }
                val target = uniqueFile(directory(activity), sanitize(name), if (pdf) ".pdf" else ".mht")
                // ua.X returns true as soon as the EnginePage write is initiated. Z3's
                // View action opens Y9 (saved pages); it does not wait for a write callback.
                if (pdf) PdfExporter.write(view, target) { notifyChanged() }
                else view.saveArchive(target.absolutePath) { notifyChanged() }
                ViaToast.show(activity, activity.getString(R.string.saved_page_successfully), ViaToast.LENGTH_SHORT,
                    activity.getString(R.string.view_downloads), action = onViewSavedPages)
            }.negative(android.R.string.cancel).show()
    }

    fun directory(context: Context): File = File(context.getExternalFilesDir(null) ?: context.filesDir, "offline").apply { mkdirs() }

    fun list(context: Context): List<File> {
        // Include the earlier restoration's internal directory, so its already saved pages remain usable.
        val dirs = listOf(directory(context), File(context.filesDir, "offline")).distinctBy { it.absolutePath }
        pruneOrphanedTrash(dirs)
        return dirs.flatMap { it.listFiles().orEmpty().asList() }.filter { it.isFile }.sortedByDescending { it.lastModified() }
    }

    /** Move files into a hidden sibling `.trash` directory so deletion is instant and reversible. */
    fun stageDelete(files: List<File>): SavedPageDeletion {
        val deletion = StagedFileTrash.stageDelete(files.filter(File::isFile))
        if (!deletion.isEmpty) notifyChanged()
        return deletion
    }

    fun restore(deletion: SavedPageDeletion): Int {
        val restored = StagedFileTrash.restore(deletion).size
        if (restored > 0) notifyChanged()
        return restored
    }

    fun commitDelete(deletion: SavedPageDeletion) = StagedFileTrash.commitDelete(deletion)

    internal fun pruneOrphanedTrash(dirs: List<File>) = StagedFileTrash.pruneOrphanedTrash(dirs)

    fun sanitize(source: String): String {
        var name = source.trim().replace(Regex("[/\\\\:*?\"<>|]"), "-").take(200)
        if (name.toByteArray(Charsets.UTF_8).size > 200) {
            var low = 0; var high = name.length
            while (low < high) {
                val middle = (low + high + 1) / 2
                if (name.substring(0, middle).toByteArray(Charsets.UTF_8).size <= 200) low = middle else high = middle - 1
            }
            name = name.substring(0, low)
        }
        return name
    }

    fun uniqueFile(directory: File, title: String, extension: String): File {
        directory.mkdirs()
        var file = File(directory, title + extension)
        var suffix = 0
        while (file.exists()) { suffix++; file = File(directory, "$title ($suffix)$extension") }
        return file
    }

}
