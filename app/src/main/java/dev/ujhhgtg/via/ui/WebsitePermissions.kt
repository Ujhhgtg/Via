package dev.ujhhgtg.via.ui

import android.Manifest
import dev.ujhhgtg.via.engine.MediaPermissionRequest.Resource
import dev.ujhhgtg.via.data.BrowserPreferences
import dev.ujhhgtg.via.data.SiteConfiguration
import dev.ujhhgtg.via.data.SiteConfigurationRepository
import dev.ujhhgtg.via.data.settings.SiteFlags
import dev.ujhhgtg.via.data.settings.SitePermissionMode
import dev.ujhhgtg.via.data.settings.WebFlags
import dev.ujhhgtg.via.browser.DocumentPolicy
import java.util.Locale

/** Permission modes and packed SiteConf bits from e8.y0 and ba.b. */
class WebsitePermissions(private val preferences: BrowserPreferences, private val sites: SiteConfigurationRepository) {
    companion object {
        internal fun androidPermission(resource: Resource): String? = when (resource) {
            Resource.AUDIO_CAPTURE -> Manifest.permission.RECORD_AUDIO
            Resource.VIDEO_CAPTURE -> Manifest.permission.CAMERA
            Resource.PROTECTED_MEDIA -> null
        }

        internal fun grantedResources(
            selected: Collection<Resource>,
            hasPermission: (String) -> Boolean,
        ): Set<Resource> = selected.filterTo(mutableSetOf()) { resource ->
            androidPermission(resource)?.let(hasPermission) ?: true
        }
    }

    enum class Kind(val globalBit: Long, val decisionBit: Int, val askBit: Int) {
        LOCATION(WebFlags.LOCATION_ASK, SiteFlags.LOCATION_DECISION, SiteFlags.LOCATION_ASK),
        CAMERA(WebFlags.CAMERA_ASK, SiteFlags.CAMERA_DECISION, SiteFlags.CAMERA_ASK),
        MICROPHONE(WebFlags.MICROPHONE_ASK, SiteFlags.MICROPHONE_DECISION, SiteFlags.MICROPHONE_ASK),
    }
    fun domain(origin: String): String = dev.ujhhgtg.via.browser.UrlResolver.siteKey(origin).orEmpty()
    fun mode(origin: String, kind: Kind): SitePermissionMode {
        val site = sites.get(domain(origin))?.takeIf { it.isEnabled }
        if (site != null) {
            if (site.enabledFlags and kind.askBit != 0 && site.flags and kind.askBit != 0) return SitePermissionMode.ASK
            if (site.enabledFlags and kind.decisionBit != 0) {
                return if (site.flags and kind.decisionBit != 0) SitePermissionMode.BLOCK else SitePermissionMode.ALLOW
            }
        }
        return if (preferences.webFlags and kind.globalBit != 0L) SitePermissionMode.ASK else SitePermissionMode.BLOCK
    }
    /** c8.ua.P0 / w9.p.f: web-opened external apps use the source page's policy. */
    fun openAppMode(url: String): SitePermissionMode {
        val site = sites.get(DocumentPolicy.authority(url))?.takeIf { it.isEnabled }
        return site?.openAppMode?.takeIf { it != SitePermissionMode.DEFAULT } ?: when {
            preferences.webFlags and WebFlags.OPEN_APP_ASK != 0L -> SitePermissionMode.ASK
            preferences.webFlags and WebFlags.OPEN_APP_BLOCK != 0L -> SitePermissionMode.BLOCK
            else -> SitePermissionMode.ALLOW
        }
    }

    /** c8.ua.c1: popups and normal page navigation share this effective source-page value. */
    fun redirectionAllowed(url: String): Boolean {
        val site = sites.get(DocumentPolicy.authority(url))?.takeIf { it.isEnabled }
        return site?.allowRedirection(preferences.webFlags) ?: (preferences.webFlags and WebFlags.ASK_PAGE_REDIRECTION == 0L)
    }

    fun remember(origin: String, kind: Kind, allow: Boolean) {
        var domain = domain(origin)
        if (kind == Kind.LOCATION) domain = domain.trim().lowercase(Locale.ROOT) // e8.y0.S -> kb.c.a
        if (domain.isEmpty()) return
        val site = sites.get(domain) ?: SiteConfiguration(domain, null)
        // e8.y0.L/S clones ba.a, preserving decoded legacy UA/text-size fields,
        // then enables the site and writes the two-bit permission decision.
        sites.put(site.withEnabled(true).withPermission(kind.decisionBit, kind.askBit, if (allow) SitePermissionMode.ALLOW else SitePermissionMode.BLOCK))
    }
}
