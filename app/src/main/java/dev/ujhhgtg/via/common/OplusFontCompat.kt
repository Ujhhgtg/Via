package dev.ujhhgtg.via.common

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.os.Process
import android.system.Os
import android.util.Log
import dev.ujhhgtg.selfhook.SelfHook
import java.lang.reflect.Method
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.launch
import org.lsposed.hiddenapibypass.HiddenApiBypass

/**
 * ColorOS/OPlus monospace workaround.
 *
 * The ROM forces every *system* typeface — including the generic `monospace` family that
 * `androidx.compose.ui.text.font.FontFamily.Monospace` resolves to — through its OPlus Sans
 * variable font when applied to a [Paint]:
 * ```
 * Paint.setTypeface -> PaintExtImpl.injectedByOemOS -> PaintExtImpl.replaceTypeface
 *   -> PaintExtImpl.flipTypeface(Typeface) -> OplusFontManager.flipTypeface
 *   -> OplusFontUtils.flipTypeface(ITypefaceExt, Paint)
 *        -> shouldReplaceToOSans ? replaceTypefaceWithVariation : flipTypeface
 * ```
 *
 * Skipping `OplusFontUtils.replaceTypefaceWithVariation` for monospace families keeps monospace
 * intact while leaving other typefaces and theme-font paths untouched.
 *
 * Installation runs on a background IO thread so cold startup is unaffected, and [SelfHook.init] is
 * only invoked after both the OPlus class and target method are confirmed present.
 */
object OplusFontCompat {
    private const val TAG = "OplusFontCompat"
    private const val TARGET_CLASS = "com.oplus.util.OplusFontUtils"
    private const val TARGET_EXEMPTION = "Lcom/oplus/util/OplusFontUtils;"
    private const val TARGET_METHOD = "replaceTypefaceWithVariation"

    private val started = AtomicBoolean(false)

    fun installAsync() {
        if (!Process.is64Bit()) return
        if (!started.compareAndSet(false, true)) return
        applicationIoScope.launch {
            runCatching { install() }
                .onFailure { Log.w(TAG, "Failed to install OPlus monospace typeface fix", it) }
        }
    }

    private fun install() {
        if (!isArm64Process()) return

        val fontUtils =
            runCatching {
                    Class.forName(TARGET_CLASS, false, Context::class.java.classLoader)
                }
                .getOrNull() ?: return

        val method = findTargetMethod(fontUtils) ?: return

        if (!SelfHook.init()) {
            Log.w(TAG, "SelfHook initialization failed; skipping OPlus monospace fix")
            return
        }

        SelfHook.hook(method).intercept { chain ->
            val typeface = chain.getArg(0) as? Typeface
            if (typeface != null && typeface.isMonospaceFamily()) {
                typeface
            } else {
                chain.proceed()
            }
        }
        Log.i(TAG, "installed OPlus monospace typeface fix")
    }

    private fun findTargetMethod(fontUtils: Class<*>): Method? {
        runCatching { HiddenApiBypass.addHiddenApiExemptions(TARGET_EXEMPTION) }
        return runCatching {
                fontUtils.getDeclaredMethod(
                    TARGET_METHOD,
                    Typeface::class.java,
                    Paint::class.java,
                )
            }
            .getOrNull()
            ?: runCatching {
                    HiddenApiBypass.getDeclaredMethod(
                        fontUtils,
                        TARGET_METHOD,
                        Typeface::class.java,
                        Paint::class.java,
                    )
                }
                .getOrNull()
    }

    private fun isArm64Process(): Boolean =
        Process.is64Bit() && runCatching { Os.uname().machine == "aarch64" }.getOrDefault(false)

    private fun Typeface.isMonospaceFamily(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            systemFontFamilyName?.contains("monospace", ignoreCase = true) == true
        } else {
            this == Typeface.MONOSPACE
        }
}
