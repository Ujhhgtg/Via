package dev.ujhhgtg.via.sync

import android.content.Context
import android.util.Log
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.common.LocalNetworkAccess
import dev.ujhhgtg.via.common.applicationIoScope
import dev.ujhhgtg.via.data.BrowserDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Shared WebDAV sync runtime coordinating foreground/background sync and conflict resolution. */
object WebDavSyncRuntime {
    private val lock = Mutex()
    private var synchronizer: WebDavSync? = null

    fun onBrowserResumed(context: Context) {
        val configuration = SyncConfigurationStore(context).read() ?: return
        if (!configuration.autoSync || !configuration.isConfigured) return
        run(context, WebDavSync.Operation.SYNC, forced = false) { result ->
            result.onSuccess { outcome ->
                outcome.failures.forEach { Log.d("ViaSync", it.description) }
            }.onFailure { Log.d("ViaSync", "Cannot sync data", it) }
        }
    }

    fun lastSynced(context: Context): Long = instance(context).lastSynced()

    fun run(
        context: Context,
        operation: WebDavSync.Operation,
        forced: Boolean = true,
        completed: (Result<WebDavSync.Outcome>) -> Unit,
    ) {
        val configuration = SyncConfigurationStore(context).read()
        if (configuration == null || !configuration.isConfigured || configuration.sections == 0) {
            runPermitted(context, operation, forced, completed)
            return
        }
        LocalNetworkAccess.check(context, configuration.baseUrl, resolveHost = forced, allowPrompt = forced) { allowed ->
            if (allowed) runPermitted(context, operation, forced, completed)
            else completed(
                Result.success(
                    WebDavSync.Outcome(
                        failures = listOf(
                            WebDavSync.Failure("", 0, context.getString(R.string.title_permission_denied), operation),
                        ),
                    ),
                ),
            )
        }
    }

    fun resolveBookmarkConflict(
        context: Context,
        resolution: WebDavSync.Operation,
        conflict: BookmarkSyncConflict,
        completed: (Result<WebDavSync.Outcome>) -> Unit,
    ) {
        val current = instance(context)
        applicationIoScope.launch {
            val result = lock.withLock { runCatching { current.resolveBookmarkConflict(resolution, conflict) } }
            withContext(Dispatchers.Main) { completed(result) }
        }
    }

    private fun runPermitted(
        context: Context,
        operation: WebDavSync.Operation,
        forced: Boolean,
        completed: (Result<WebDavSync.Outcome>) -> Unit,
    ) {
        val current = instance(context)
        applicationIoScope.launch {
            val result = lock.withLock { runCatching { current.run(operation, forced) } }
            withContext(Dispatchers.Main) { completed(result) }
        }
    }

    private fun instance(context: Context): WebDavSync = synchronizer ?: WebDavSync(
        context.applicationContext,
        BrowserDatabase.shared(context),
    ).also { synchronizer = it }
}
