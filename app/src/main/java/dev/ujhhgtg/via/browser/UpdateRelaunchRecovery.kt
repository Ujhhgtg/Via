package dev.ujhhgtg.via.browser

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import dev.ujhhgtg.via.data.BrowserPreferences

/**
 * Detects when the previous main browser process was terminated due to an app or dependency
 * (e.g. WebView) update while in or just leaving the foreground—such as Android 17's seamless
 * app updates—and forces restoring non-incognito open tabs once on relaunch regardless of the
 * user's "restore tabs" preference.
 */
internal object UpdateRelaunchRecovery {
    private const val KEY_LAST_HANDLED_EXIT = "last_handled_update_exit_ts"
    private const val KEY_LAST_FOREGROUND_PAUSED = "last_foreground_paused_ts"

    /** Max gap between termination and relaunch when the process was still foreground/visible. */
    internal const val MAX_VISIBLE_RELAUNCH_AGE_MS = 5 * 60 * 1000L

    /** Max gap when the "Updating..." overlay demoted the process before killing it. */
    internal const val MAX_OVERLAY_RELAUNCH_AGE_MS = 2 * 60 * 1000L

    /** Max time between onPause and process kill to still treat the app as foreground-updated. */
    internal const val MAX_PAUSE_TO_KILL_MS = 60 * 1000L

    data class ExitRecord(
        val reason: Int,
        val importance: Int,
        val timestamp: Long,
    )

    fun recordForegroundPaused(preferences: BrowserPreferences, finishing: Boolean, now: Long = System.currentTimeMillis()) {
        preferences.putLong(KEY_LAST_FOREGROUND_PAUSED, if (finishing) 0L else now)
    }

    /**
     * Checks the latest main-process exit record and consumes its timestamp so each update
     * termination triggers automatic tab restoration at most once.
     */
    fun consumeShouldRestore(
        context: Context,
        preferences: BrowserPreferences,
        isIncognito: Boolean,
        now: Long = System.currentTimeMillis(),
    ): Boolean {
        val latest = latestMainProcessExit(context) ?: return false
        val lastHandled = preferences.getLong(KEY_LAST_HANDLED_EXIT, 0L)
        if (latest.timestamp <= lastHandled) return false
        preferences.putLong(KEY_LAST_HANDLED_EXIT, latest.timestamp)
        val lastForegroundPaused = preferences.getLong(KEY_LAST_FOREGROUND_PAUSED, 0L)
        return shouldAutoRestore(
            exit = latest,
            lastHandledTimestamp = lastHandled,
            lastForegroundPausedAt = lastForegroundPaused,
            isIncognito = isIncognito,
            now = now,
        )
    }

    internal fun shouldAutoRestore(
        exit: ExitRecord?,
        lastHandledTimestamp: Long,
        lastForegroundPausedAt: Long,
        isIncognito: Boolean,
        now: Long,
    ): Boolean {
        if (exit == null || isIncognito) return false
        if (exit.timestamp <= lastHandledTimestamp) return false
        val isUpdateExit = exit.reason == ApplicationExitInfo.REASON_PACKAGE_UPDATED ||
            exit.reason == ApplicationExitInfo.REASON_DEPENDENCY_DIED
        if (!isUpdateExit) return false
        val relaunchAge = now - exit.timestamp
        if (relaunchAge < 0L) return false
        val wasForegroundOrVisible = exit.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE
        if (wasForegroundOrVisible) return relaunchAge <= MAX_VISIBLE_RELAUNCH_AGE_MS
        if (lastForegroundPausedAt <= 0L) return false
        val pauseToKill = exit.timestamp - lastForegroundPausedAt
        return pauseToKill in 0L..MAX_PAUSE_TO_KILL_MS && relaunchAge <= MAX_OVERLAY_RELAUNCH_AGE_MS
    }

    private fun latestMainProcessExit(context: Context): ExitRecord? {
        if (Build.VERSION.SDK_INT < 30) return null
        val manager = context.getSystemService(ActivityManager::class.java) ?: return null
        val processName = context.packageName
        return runCatching {
            manager.getHistoricalProcessExitReasons(processName, 0, 8)
                .firstOrNull { it.processName == processName }
                ?.let { ExitRecord(it.reason, it.importance, it.timestamp) }
        }.getOrNull()
    }
}
