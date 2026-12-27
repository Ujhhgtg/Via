package dev.ujhhgtg.via.browser.script

import android.util.Log
import androidx.activity.ComponentActivity
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.common.launchIo
import dev.ujhhgtg.via.ui.ViaToast
import dev.ujhhgtg.via.ui.dialog.ViaDialog

/** z8.t2 and sa.d1: shared confirmation/install flow, with their distinct existing-script lookups. */
class ScriptInstaller(
    private val activity: ComponentActivity,
    private val onOpenScriptDetails: (scriptId: String) -> Unit = {},
) {
    /** c8.s6.q -> z8.t2.p/i: a website installation matches script ID OR download URL. */
    /** [onDownload] saves the script file instead, from the dialog's Download button. */
    fun fromBrowserUrl(url: String, onDownload: (() -> Unit)? = null, onSaved: (UserScript) -> Unit = {}) {
        if (url.isEmpty()) return
        fromUrl(url, 0, true, onSaved, onDownload)
    }

    /** sa.d1.j4/E3: settings matches an explicit row ID, otherwise the script ID alone. */
    fun fromSettingsUrl(url: String, existingId: Int = 0, onSaved: (UserScript) -> Unit = {}) =
        fromUrl(url, existingId, false, onSaved)

    private fun fromUrl(
        url: String,
        existingId: Int,
        matchDownloadUrl: Boolean,
        onSaved: (UserScript) -> Unit,
        onDownload: (() -> Unit)? = null,
    ) {
        ViaToast.show(activity, R.string.toast_parsing_script)
        val context = activity.applicationContext
        execute({
            ScriptStore(context).use { store ->
                val parsed = ScriptManager(store).fetchSource(url)?.let { UserScript.parse(it, url) }
                val existing = when {
                    existingId > 0 -> store.find(existingId)
                    parsed == null -> null
                    matchDownloadUrl -> store.findByIdentity(parsed.scriptId, parsed.downloadUrl)
                    else -> store.findByScriptId(parsed.scriptId)
                }
                Candidate(parsed, existing)
            }
        }, { confirm(it.script, it.existing, onSaved, fromBrowser = matchDownloadUrl, onDownload = onDownload) })
    }

    /** z8.t2.n/q and sa.d1.q4: only the version changes which confirmation is shown. */
    fun confirm(
        parsed: UserScript?,
        existing: UserScript?,
        onSaved: (UserScript) -> Unit = {},
        fromBrowser: Boolean = false,
        onDownload: (() -> Unit)? = null,
    ) {
        if (parsed == null) {
            ViaToast.show(activity, if (fromBrowser) R.string.script_invalid else R.string.toast_install_script_failed_parse_error)
            return
        }
        val version = parsed.version ?: existing?.version ?: "0.1"
        val sameVersion = version == existing?.version
        val title = when {
            existing == null -> R.string.title_install_script
            sameVersion -> R.string.title_reinstall_script
            else -> R.string.title_update_script
        }
        val message = when {
            existing == null -> activity.getString(R.string.message_install_script, parsed.name, version)
            sameVersion -> activity.getString(R.string.message_reinstall_script, parsed.name, version)
            else -> activity.getString(R.string.message_update_script, parsed.name, existing.version ?: "0.1", version)
        }
        val dialog = ViaDialog(activity).title(title).message(message)
            .positive(android.R.string.ok) { _, _ -> save(parsed, existing, onSaved) }
            .negative(android.R.string.cancel)
        if (fromBrowser && onDownload != null) dialog.neutral(R.string.action_download_file) { onDownload() }
        dialog.show()
    }

    private fun save(parsed: UserScript, existing: UserScript?, onSaved: (UserScript) -> Unit) {
        val context = activity.applicationContext
        execute({
            ScriptStore(context).use { store ->
                val value = parsed.copy(
                    id = existing?.id ?: 0,
                    enabled = existing?.enabled ?: parsed.enabled,
                    userOverrides = existing?.userOverrides,
                )
                val id = if (existing == null) store.insert(value) else store.save(value)
                Saved(store.find(id))
            }
        }, { result ->
            val saved = result.script
            if (saved == null) installFailed(parsed.name)
            else {
                ViaToast.show(activity, activity.getString(R.string.toast_install_script_successfully, parsed.name))
                onSaved(saved)
                ensureDependencies(saved)
            }
        }, { error ->
            Log.e("ViaScripts", "Cannot install userscript", error)
            installFailed(parsed.name)
        })
    }

    private fun ensureDependencies(script: UserScript) {
        if (script.scriptId.isEmpty()) return
        val context = activity.applicationContext
        execute({ ScriptResources(context).ensure(script) }, { complete ->
            if (!complete) ViaToast.show(
                activity,
                activity.getString(R.string.toast_install_script_failed_dependency_error, script.name),
                actionText = activity.getString(R.string.view_downloads),
                action = { onOpenScriptDetails(script.scriptId) },
            )
        })
    }

    private fun installFailed(name: String) = ViaToast.show(
        activity,
        activity.getString(R.string.toast_install_script_failed_unknown, name),
    )

    private fun <T : Any> execute(
        task: suspend () -> T,
        completed: (T) -> Unit,
        failed: (Throwable) -> Unit = { Log.e("ViaScripts", "Userscript operation failed", it) },
    ) {
        activity.launchIo(task, completed, failed)
    }

    private data class Candidate(val script: UserScript?, val existing: UserScript?)
    private data class Saved(val script: UserScript?)
}
