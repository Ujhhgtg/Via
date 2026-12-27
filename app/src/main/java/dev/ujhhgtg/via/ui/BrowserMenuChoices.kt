package dev.ujhhgtg.via.ui

import android.app.Activity
import androidx.core.net.toUri
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.browser.UserAgentPolicy
import dev.ujhhgtg.via.data.BrowserDatabase
import dev.ujhhgtg.via.data.BrowserPreferences
import dev.ujhhgtg.via.data.SettingsData
import dev.ujhhgtg.via.data.SettingsDataRepository
import dev.ujhhgtg.via.data.settings.BuiltinUserAgent
import dev.ujhhgtg.via.data.settings.UserAgentId
import dev.ujhhgtg.via.data.settings.WebFlags
import dev.ujhhgtg.via.settings.ExternalDownloadManagers
import dev.ujhhgtg.via.ui.dialog.ViaDialog

/** c8.s6.Pa/O3 and D9/y4 quick choosers; these are distinct from the settings fragments. */
object BrowserMenuChoices {
    private data class UserAgentChoice(val id: UserAgentId, val title: String, val content: String?)

    /** C9(17)/s5: allow, block, or Wi-Fi-only; update policy without reloading the document. */
    fun images(activity: Activity, changed: () -> Unit) {
        val preferences = BrowserPreferences(activity)
        val selected = if (preferences.webFlags and WebFlags.IMAGES_WIFI_ONLY != 0L) 2 else if (preferences.imagesEnabled()) 0 else 1
        val choices = arrayOf(activity.getString(R.string.image_on), activity.getString(R.string.image_off), activity.getString(R.string.image_auto))
        ViaDialog(activity).title(R.string.images).singleChoice(choices, selected) { index ->
            if (index != selected) {
                preferences.webFlags = (preferences.webFlags and WebFlags.IMAGES_MASK.inv()) or
                    (if (index == 1) 0L else WebFlags.IMAGES) or
                    (if (index == 2) WebFlags.IMAGES_WIFI_ONLY else 0L)
                changed()
                ViaToast.makeText(activity, choices[index], ViaToast.LENGTH_SHORT).show()
            }
        }.show()
    }

    fun userAgent(activity: Activity, pageUrl: String?, changed: (reload: Boolean) -> Unit) {
        val preferences = BrowserPreferences(activity)
        val desktop = preferences.webFlags and WebFlags.DESKTOP_MODE != 0L
        val builtins = BuiltinUserAgent.entries
            .filter { !desktop || it in BuiltinUserAgent.DESKTOP_PRESETS }
            .map { preset ->
                UserAgentChoice(
                    id = UserAgentId.Builtin(preset),
                    title = activity.getString(UserAgentPolicy.labelRes(preset)),
                    content = UserAgentPolicy.presetValue(preset),
                )
            }
        val customs = SettingsDataRepository(BrowserDatabase.shared(activity)).list(SettingsData.USER_AGENT).map {
            UserAgentChoice(UserAgentId.Custom(it.id), it.title.orEmpty(), it.content)
        }
        val choices = builtins + customs
        val selected = if (desktop) preferences.duaChoice else preferences.userAgentChoice
        val index = choices.indexOfFirst { it.id == selected }.coerceAtLeast(0)
        ViaDialog(activity).title(if (desktop) R.string.user_agent_in_desktop_mode else R.string.agent)
            .singleChoice(choices.map { it.title }.toTypedArray(), index) { which ->
                val entry = choices[which]
                if (entry.id != selected) {
                    val custom = entry.id !is UserAgentId.Builtin
                    if (desktop) {
                        preferences.duaChoice = entry.id
                        if (custom) preferences.duaString = entry.content
                    } else {
                        preferences.userAgentChoice = entry.id
                        if (custom) preferences.userAgent = entry.content.orEmpty()
                    }
                    val domain = pageUrl?.toUri()?.host
                    val reload = !domain.isNullOrEmpty() && domain.lowercase() !in setOf("pan.baidu.com", "yun.baidu.com", "eyun.baidu.com")
                    changed(reload)
                    ViaToast.makeText(activity, activity.getString(R.string.key_is_set_as_value, activity.getString(R.string.agent), entry.title), ViaToast.LENGTH_SHORT).show()
                }
            }.show()
    }

    fun downloadManager(activity: Activity) {
        val preferences = BrowserPreferences(activity)
        val choices = ExternalDownloadManagers.choices(activity)
        val selected = choices.indexOfFirst { it.id == preferences.downloadManager }.coerceAtLeast(0)
        ViaDialog(activity).title(R.string.addon_download).singleChoice(choices.map { it.label }.toTypedArray(), selected) { index ->
            val choice = choices[index]
            preferences.downloadManager = choice.id
            ViaToast.makeText(activity, activity.getString(R.string.key_is_set_as_value, activity.getString(R.string.addon_download), choice.label), ViaToast.LENGTH_SHORT).show()
        }.show()
    }

    /** z8.f1.f excludes this browser from the resolved BROWSABLE intent choices. */
    fun external(activity: Activity, url: String?) {
        dev.ujhhgtg.via.tools.ExternalPageOpener.open(activity, url,
            internalDocument = url != null && dev.ujhhgtg.via.browser.ResourceDocument.isInternalPage(activity, url))
    }
}
