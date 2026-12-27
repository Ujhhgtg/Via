package dev.ujhhgtg.via.common

import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class StagedDeletion(val entries: List<Entry>) {
    data class Entry(
        val original: File,
        val trashed: File,
        val lastModified: Long,
    )

    val isEmpty: Boolean get() = entries.isEmpty()
    val size: Int get() = entries.size
}

/**
 * Atomic, zero-copy file/directory trash staging in a hidden sibling `.trash` directory so
 * deletions can be undone cleanly during a Toast window and permanently removed on timeout,
 * replacement, Activity destroy, or next-session orphan cleanup.
 */
object StagedFileTrash {
    const val TRASH_DIR_NAME = ".trash"

    private val activeTrashed = ConcurrentHashMap.newKeySet<String>()

    fun stageDelete(targets: List<File>): StagedDeletion {
        val staged = mutableListOf<StagedDeletion.Entry>()
        targets.forEach { target ->
            if (!target.exists() || target.name == TRASH_DIR_NAME) return@forEach
            val parent = target.parentFile ?: return@forEach
            val trashDir = File(parent, TRASH_DIR_NAME).apply { mkdirs() }
            val trashed = File(trashDir, "${UUID.randomUUID()}_${target.name}")
            val lastModified = target.lastModified()
            if (target.renameTo(trashed)) {
                activeTrashed.add(trashed.absolutePath)
                staged += StagedDeletion.Entry(target, trashed, lastModified)
            }
        }
        return StagedDeletion(staged)
    }

    fun stageDelete(target: File): StagedDeletion = stageDelete(listOf(target))

    fun restore(deletion: StagedDeletion): List<File> {
        val restored = mutableListOf<File>()
        deletion.entries.forEach { entry ->
            if (!activeTrashed.remove(entry.trashed.absolutePath)) return@forEach
            val parent = entry.original.parentFile ?: return@forEach
            parent.mkdirs()
            val destination = if (!entry.original.exists()) entry.original else uniqueTarget(parent, entry.original)
            if (entry.trashed.renameTo(destination)) {
                if (entry.lastModified > 0L) destination.setLastModified(entry.lastModified)
                restored += destination
            }
            cleanupEmptyTrashDir(entry.trashed.parentFile)
        }
        return restored
    }

    fun commitDelete(deletion: StagedDeletion) {
        deletion.entries.forEach { entry ->
            if (activeTrashed.remove(entry.trashed.absolutePath)) {
                entry.trashed.deleteRecursively()
                cleanupEmptyTrashDir(entry.trashed.parentFile)
            }
        }
    }

    fun pruneOrphanedTrash(dirs: List<File>) {
        dirs.forEach { dir ->
            val trashDir = File(dir, TRASH_DIR_NAME)
            if (!trashDir.isDirectory) return@forEach
            trashDir.listFiles().orEmpty().forEach { child ->
                if (child.absolutePath !in activeTrashed) {
                    child.deleteRecursively()
                }
            }
            cleanupEmptyTrashDir(trashDir)
        }
    }

    private fun uniqueTarget(parent: File, original: File): File {
        val isDir = original.isDirectory || !original.name.contains('.')
        val stem = if (isDir) original.name else original.nameWithoutExtension
        val ext = if (isDir) "" else ".${original.extension}"
        var suffix = 1
        var candidate = File(parent, "$stem ($suffix)$ext")
        while (candidate.exists()) {
            suffix++
            candidate = File(parent, "$stem ($suffix)$ext")
        }
        return candidate
    }

    private fun cleanupEmptyTrashDir(trashDir: File?) {
        if (trashDir != null && trashDir.isDirectory && trashDir.list().isNullOrEmpty()) {
            trashDir.delete()
        }
    }
}
