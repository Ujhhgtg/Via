package dev.ujhhgtg.via.data.settings

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStoreFactory
import java.io.ByteArrayInputStream
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.io.path.createTempDirectory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class AppSettingsStoreTest {

    @Test
    fun delayedAsyncUpdateDoesNotOverwriteNewerBlockingUpdate() {
        val dir = createTempDirectory("via-settings-race").toFile()
        val executor = Executors.newSingleThreadExecutor()
        val storeScope = CoroutineScope(SupervisorJob() + executor.asCoroutineDispatcher())
        val dataStoreScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val file = File(dir, AppSettingsStore.FILE_NAME)
            val dataStore = DataStoreFactory.create(
                serializer = AppSettingsSerializer(),
                corruptionHandler = AppSettingsStore.createCorruptionHandler { file },
                scope = dataStoreScope,
                produceFile = { file },
            )
            val store = AppSettingsStore(dataStore, storeScope)

            // Hold the store's async persistence dispatcher so update(A) stays queued
            // while updateBlocking(B) completes synchronously on the caller thread.
            val blockerStarted = CountDownLatch(1)
            val releaseBlocker = CountDownLatch(1)
            storeScope.launch {
                blockerStarted.countDown()
                assertTrue(releaseBlocker.await(5, TimeUnit.SECONDS))
            }
            assertTrue(blockerStarted.await(5, TimeUnit.SECONDS))

            store.update { it.copy(home = "https://stale-a.example", textSize = 111) }
            val blockingResult = store.updateBlocking { it.copy(home = "https://fresh-b.example", textSize = 122) }

            assertEquals("https://fresh-b.example", blockingResult.home)
            assertEquals(122, blockingResult.textSize)

            // Now let the queued async persistence run and verify disk is NOT reverted to A.
            releaseBlocker.countDown()
            val drained = CountDownLatch(1)
            storeScope.launch { drained.countDown() }
            assertTrue(drained.await(5, TimeUnit.SECONDS))

            val persisted = runBlocking { dataStore.data.first() }
            assertEquals("https://fresh-b.example", persisted.home)
            assertEquals(122, persisted.textSize)
            assertEquals(store.current, persisted)
        } finally {
            storeScope.cancel()
            dataStoreScope.cancel()
            executor.shutdownNow()
            dir.deleteRecursively()
        }
    }

    @Test
    fun concurrentUpdatesPersistFinalInMemoryState() {
        val dir = createTempDirectory("via-settings-concurrent").toFile()
        val storeExecutor = Executors.newSingleThreadExecutor()
        val scope = CoroutineScope(SupervisorJob() + storeExecutor.asCoroutineDispatcher())
        val workers = Executors.newFixedThreadPool(4)
        try {
            val file = File(dir, AppSettingsStore.FILE_NAME)
            val dataStore = DataStoreFactory.create(
                serializer = AppSettingsSerializer(),
                corruptionHandler = AppSettingsStore.createCorruptionHandler { file },
                scope = scope,
                produceFile = { file },
            )
            val store = AppSettingsStore(dataStore, scope)

            val done = CountDownLatch(4)
            repeat(4) {
                workers.execute {
                    try {
                        repeat(50) {
                            store.update { cur -> cur.copy(adBlockedTimes = cur.adBlockedTimes + 1) }
                        }
                    } finally {
                        done.countDown()
                    }
                }
            }
            assertTrue(done.await(10, TimeUnit.SECONDS))
            assertEquals(200, store.current.adBlockedTimes)

            // Wait for conflated writer loop to flush.
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
            var persisted = runBlocking { dataStore.data.first() }
            while (persisted != store.current && System.nanoTime() < deadline) {
                Thread.sleep(10)
                persisted = runBlocking { dataStore.data.first() }
            }
            assertEquals(200, persisted.adBlockedTimes)
            assertEquals(store.current, persisted)
        } finally {
            workers.shutdownNow()
            scope.cancel()
            storeExecutor.shutdownNow()
            dir.deleteRecursively()
        }
    }

    @Test
    fun corruptionHandlerBacksUpCorruptedFileBeforeResetting() {
        val dir = createTempDirectory("via-settings-corrupt").toFile()
        val executor = Executors.newSingleThreadExecutor()
        val scope = CoroutineScope(SupervisorJob() + executor.asCoroutineDispatcher())
        try {
            val file = File(dir, AppSettingsStore.FILE_NAME)
            val corruptedRaw = "{truncated-json"
            file.writeText(corruptedRaw)

            val dataStore = DataStoreFactory.create(
                serializer = AppSettingsSerializer(),
                corruptionHandler = AppSettingsStore.createCorruptionHandler { file },
                scope = scope,
                produceFile = { file },
            )
            val store = AppSettingsStore(dataStore, scope)

            assertEquals(AppSettings(), store.current)
            val backup = File(dir, "${AppSettingsStore.FILE_NAME}${AppSettingsStore.CORRUPT_BACKUP_SUFFIX}")
            assertTrue("Expected corrupted backup file at $backup", backup.isFile)
            assertEquals(corruptedRaw, backup.readText())
        } finally {
            scope.cancel()
            executor.shutdownNow()
            dir.deleteRecursively()
        }
    }

    @Test
    fun serializerRecoversValidFieldsWhenSingleKeyHasInvalidType() = runBlocking {
        val json = """{"schemaVersion":3,"home":"https://keep.me","textSize":"not_a_number","adBlockedTimes":7}"""
            .toByteArray(Charsets.UTF_8)
        var migrated = false
        val decoded = AppSettingsSerializer(onMigrated = { migrated = true })
            .readFrom(ByteArrayInputStream(json))

        assertTrue(migrated)
        assertEquals("https://keep.me", decoded.home)
        assertEquals(7, decoded.adBlockedTimes)
        assertEquals(AppSettings().textSize, decoded.textSize)
    }

    @Test
    fun serializerThrowsCorruptionExceptionOnNonObjectRoot() = runBlocking {
        try {
            AppSettingsSerializer.readFrom(ByteArrayInputStream("[]".toByteArray(Charsets.UTF_8)))
            fail("Expected CorruptionException for non-object JSON root")
        } catch (_: CorruptionException) {
            // Expected
        }
    }
}
