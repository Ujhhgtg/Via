package dev.ujhhgtg.via.tools

import dev.ujhhgtg.via.common.StagedFileTrash
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedPageToolsTest {
    @Test
    fun stageDeleteAndRestorePreservesContentAndTimestamp() {
        val dir = Files.createTempDirectory("via-offline-test").toFile()
        try {
            val file = File(dir, "article.mht").apply {
                writeText("saved html payload")
                setLastModified(1_700_000_000_000L)
            }
            val originalModified = file.lastModified()
            val beforeVersion = SavedPageTools.changes.value

            val deletion = SavedPageTools.stageDelete(listOf(file))
            assertEquals(1, deletion.size)
            assertFalse(file.exists())
            assertTrue(deletion.entries.single().trashed.isFile)
            assertTrue(SavedPageTools.changes.value > beforeVersion)

            // Active staged files must not be deleted by orphan pruning.
            SavedPageTools.pruneOrphanedTrash(listOf(dir))
            assertTrue(deletion.entries.single().trashed.isFile)

            val restored = SavedPageTools.restore(deletion)
            assertEquals(1, restored)
            assertTrue(file.isFile)
            assertEquals("saved html payload", file.readText())
            assertEquals(originalModified, file.lastModified())
            assertFalse(File(dir, ".trash").exists())

            // Restoring a second time is a no-op.
            assertEquals(0, SavedPageTools.restore(deletion))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun commitDeleteRemovesStagedFileAndBlocksLaterRestore() {
        val dir = Files.createTempDirectory("via-offline-commit").toFile()
        try {
            val file = File(dir, "doc.pdf").apply { writeText("pdf bytes") }
            val deletion = SavedPageTools.stageDelete(listOf(file))
            assertEquals(1, deletion.size)

            SavedPageTools.commitDelete(deletion)
            assertFalse(file.exists())
            assertFalse(deletion.entries.single().trashed.exists())
            assertFalse(File(dir, ".trash").exists())

            assertEquals(0, SavedPageTools.restore(deletion))
            assertFalse(file.exists())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun pruneOrphanedTrashDeletesStaleFilesFromPreviousSession() {
        val dir = Files.createTempDirectory("via-offline-orphan").toFile()
        try {
            val trashDir = File(dir, ".trash").apply { mkdirs() }
            val orphan = File(trashDir, "stale_page.mht").apply { writeText("stale") }

            SavedPageTools.pruneOrphanedTrash(listOf(dir))
            assertFalse(orphan.exists())
            assertFalse(trashDir.exists())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun restoreAvoidsOverwritingNewFileWithSameName() {
        val dir = Files.createTempDirectory("via-offline-collision").toFile()
        try {
            val original = File(dir, "page.mht").apply { writeText("old content") }
            val deletion = SavedPageTools.stageDelete(listOf(original))
            // A new page is saved with the same filename before Undo is tapped.
            original.writeText("new content")

            assertEquals(1, SavedPageTools.restore(deletion))
            assertEquals("new content", original.readText())
            val renamed = File(dir, "page (1).mht")
            assertTrue(renamed.isFile)
            assertEquals("old content", renamed.readText())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun stagedFileTrashSupportsDirectoryTreesForSkins() {
        val skinsRoot = Files.createTempDirectory("via-skins-test").toFile()
        try {
            val skinDir = File(skinsRoot, "nord").apply { mkdirs() }
            val nested = File(skinDir, "icons/home.png").apply {
                parentFile?.mkdirs()
                writeText("icon-data")
            }

            val staged = StagedFileTrash.stageDelete(skinDir)
            assertEquals(1, staged.size)
            assertFalse(skinDir.exists())
            assertTrue(File(skinsRoot, StagedFileTrash.TRASH_DIR_NAME).isDirectory)

            // Active staged directory survives orphan pruning.
            StagedFileTrash.pruneOrphanedTrash(listOf(skinsRoot))
            assertTrue(staged.entries.single().trashed.isDirectory)

            val restored = StagedFileTrash.restore(staged)
            assertEquals(listOf(skinDir), restored)
            assertTrue(nested.isFile)
            assertEquals("icon-data", nested.readText())
            assertFalse(File(skinsRoot, StagedFileTrash.TRASH_DIR_NAME).exists())

            // Staging again and committing removes the whole directory tree.
            val stagedAgain = StagedFileTrash.stageDelete(skinDir)
            StagedFileTrash.commitDelete(stagedAgain)
            assertFalse(skinDir.exists())
            assertFalse(stagedAgain.entries.single().trashed.exists())
            assertFalse(File(skinsRoot, StagedFileTrash.TRASH_DIR_NAME).exists())
        } finally {
            skinsRoot.deleteRecursively()
        }
    }
}
