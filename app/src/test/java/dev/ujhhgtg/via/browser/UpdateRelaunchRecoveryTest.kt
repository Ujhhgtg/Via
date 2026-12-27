package dev.ujhhgtg.via.browser

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import dev.ujhhgtg.via.browser.UpdateRelaunchRecovery.ExitRecord
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateRelaunchRecoveryTest {
    private val foreground = ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
    private val visible = ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE
    private val cached = ActivityManager.RunningAppProcessInfo.IMPORTANCE_CACHED

    @Test fun restoresAfterForegroundPackageUpdate() {
        val exit = ExitRecord(ApplicationExitInfo.REASON_PACKAGE_UPDATED, foreground, timestamp = 10_000L)
        assertTrue(
            UpdateRelaunchRecovery.shouldAutoRestore(
                exit = exit,
                lastHandledTimestamp = 0L,
                lastForegroundPausedAt = 9_500L,
                isIncognito = false,
                now = 15_000L,
            ),
        )
    }

    @Test fun restoresAfterDependencyUpdateSuchAsWebView() {
        val exit = ExitRecord(ApplicationExitInfo.REASON_DEPENDENCY_DIED, visible, timestamp = 10_000L)
        assertTrue(
            UpdateRelaunchRecovery.shouldAutoRestore(
                exit = exit,
                lastHandledTimestamp = 0L,
                lastForegroundPausedAt = 9_000L,
                isIncognito = false,
                now = 20_000L,
            ),
        )
    }

    @Test fun restoresWhenUpdatingOverlayDemotedProcessToCached() {
        val exit = ExitRecord(ApplicationExitInfo.REASON_PACKAGE_UPDATED, cached, timestamp = 20_000L)
        assertTrue(
            UpdateRelaunchRecovery.shouldAutoRestore(
                exit = exit,
                lastHandledTimestamp = 0L,
                lastForegroundPausedAt = 15_000L,
                isIncognito = false,
                now = 35_000L,
            ),
        )
    }

    @Test fun doesNotRestoreInIncognitoMode() {
        val exit = ExitRecord(ApplicationExitInfo.REASON_PACKAGE_UPDATED, foreground, timestamp = 10_000L)
        assertFalse(
            UpdateRelaunchRecovery.shouldAutoRestore(
                exit = exit,
                lastHandledTimestamp = 0L,
                lastForegroundPausedAt = 9_500L,
                isIncognito = true,
                now = 12_000L,
            ),
        )
    }

    @Test fun doesNotRestoreSameExitTimestampTwice() {
        val exit = ExitRecord(ApplicationExitInfo.REASON_PACKAGE_UPDATED, foreground, timestamp = 10_000L)
        assertFalse(
            UpdateRelaunchRecovery.shouldAutoRestore(
                exit = exit,
                lastHandledTimestamp = 10_000L,
                lastForegroundPausedAt = 9_500L,
                isIncognito = false,
                now = 12_000L,
            ),
        )
    }

    @Test fun doesNotRestoreAfterStaleBackgroundUpdate() {
        val exit = ExitRecord(ApplicationExitInfo.REASON_PACKAGE_UPDATED, cached, timestamp = 1_000_000L)
        assertFalse(
            UpdateRelaunchRecovery.shouldAutoRestore(
                exit = exit,
                lastHandledTimestamp = 0L,
                lastForegroundPausedAt = 500_000L,
                isIncognito = false,
                now = 1_010_000L,
            ),
        )
        assertFalse(
            UpdateRelaunchRecovery.shouldAutoRestore(
                exit = exit,
                lastHandledTimestamp = 0L,
                lastForegroundPausedAt = 995_000L,
                isIncognito = false,
                now = 1_500_000L,
            ),
        )
    }

    @Test fun doesNotRestoreForNonUpdateExitReasons() {
        val exit = ExitRecord(ApplicationExitInfo.REASON_LOW_MEMORY, foreground, timestamp = 10_000L)
        assertFalse(
            UpdateRelaunchRecovery.shouldAutoRestore(
                exit = exit,
                lastHandledTimestamp = 0L,
                lastForegroundPausedAt = 9_500L,
                isIncognito = false,
                now = 12_000L,
            ),
        )
    }

    @Test fun doesNotRestoreWhenUserExplicitlyExitedBeforeCachedUpdate() {
        val exit = ExitRecord(ApplicationExitInfo.REASON_PACKAGE_UPDATED, cached, timestamp = 20_000L)
        assertFalse(
            UpdateRelaunchRecovery.shouldAutoRestore(
                exit = exit,
                lastHandledTimestamp = 0L,
                lastForegroundPausedAt = 0L,
                isIncognito = false,
                now = 25_000L,
            ),
        )
    }

    @Test fun doesNotAutoRestoreWhenRestorePromptWasPending() {
        val fgExit = ExitRecord(ApplicationExitInfo.REASON_PACKAGE_UPDATED, foreground, timestamp = 20_000L)
        assertFalse(
            UpdateRelaunchRecovery.shouldAutoRestore(
                exit = fgExit,
                lastHandledTimestamp = 0L,
                lastForegroundPausedAt = 19_500L,
                isIncognito = false,
                restorePromptPending = true,
                now = 25_000L,
            ),
        )
        val cachedExit = ExitRecord(ApplicationExitInfo.REASON_PACKAGE_UPDATED, cached, timestamp = 20_000L)
        assertFalse(
            UpdateRelaunchRecovery.shouldAutoRestore(
                exit = cachedExit,
                lastHandledTimestamp = 0L,
                lastForegroundPausedAt = 15_000L,
                isIncognito = false,
                restorePromptPending = true,
                now = 25_000L,
            ),
        )
    }
}
