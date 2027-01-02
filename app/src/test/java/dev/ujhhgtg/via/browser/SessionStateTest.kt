package dev.ujhhgtg.via.browser

import dev.ujhhgtg.via.data.SessionTab
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionStateTest {
    @Test fun untaggedStateBelongsToWebView() {
        assertTrue(SessionState.writtenBy(null, "webview"))
        assertFalse(SessionState.writtenBy(null, "gecko"))
        assertFalse(SessionState.writtenBy(null, "chromium"))
    }

    @Test fun taggedStateOnlyMatchesItsBackend() {
        assertTrue(SessionState.writtenBy("gecko", "gecko"))
        assertTrue(SessionState.writtenBy("chromium", "chromium"))
        assertFalse(SessionState.writtenBy("gecko", "webview"))
        assertFalse(SessionState.writtenBy("webview", "gecko"))
        assertFalse(SessionState.writtenBy("chromium", "gecko"))
        assertFalse(SessionState.writtenBy("chromium", "webview"))
    }

    @Test fun writeBytesAtomicCreatesAndReplacesWithoutLeavingTempFile() {
        val dir = Files.createTempDirectory("via-session-atomic").toFile()
        try {
            val target = File(dir, "tab-1")
            val first = "initial-state".toByteArray()
            assertTrue(SessionState.writeBytesAtomic(first, target))
            assertArrayEquals(first, target.readBytes())
            assertFalse(File(dir, "tab-1.tmp").exists())

            val updated = "updated-state-payload".toByteArray()
            assertTrue(SessionState.writeBytesAtomic(updated, target))
            assertArrayEquals(updated, target.readBytes())
            assertFalse(File(dir, "tab-1.tmp").exists())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun cleanSnapshotEntryReusesExistingFilePathAndUpdatesMetadata() {
        val dir = Files.createTempDirectory("via-session-clean").toFile()
        try {
            val existingFile = File(dir, "tab-clean")
            val originalBytes = "persisted-engine-state".toByteArray()
            existingFile.writeBytes(originalBytes)

            val savedRow = PendingSessionSnapshot.SavedRow(
                SessionTab("tab-clean", "https://example.com", "Old Title", existingFile.path, flags = 2, lastVisitedAt = 100L),
            )
            val updatedMeta = SessionTab("tab-clean", "https://example.com", "New Title", existingFile.path, flags = 6, lastVisitedAt = 200L)
            val snapshot = PendingSessionSnapshot(
                directory = dir,
                entries = listOf(PendingSessionSnapshot.Entry(updatedMeta, state = null, saved = savedRow)),
            )

            val written = snapshot.writeFiles().single()
            assertEquals(existingFile.path, written.filePath)
            assertEquals("New Title", written.title)
            assertEquals(6, written.flags)
            assertEquals(200L, written.lastVisitedAt)
            assertEquals(written, savedRow.value)
            assertArrayEquals(originalBytes, existingFile.readBytes())
        } finally {
            dir.deleteRecursively()
        }
    }
}
