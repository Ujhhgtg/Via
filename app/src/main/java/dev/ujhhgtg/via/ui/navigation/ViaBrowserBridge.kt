package dev.ujhhgtg.via.ui.navigation

import androidx.compose.runtime.staticCompositionLocalOf
import dev.ujhhgtg.via.search.SearchTab

/**
 * Clean bridge from any Compose route (Settings, Records, Downloads, Extensions, Scripts, etc.)
 * back to the root Browser controller without Activity/Fragment casting.
 */
interface ViaBrowserBridge {
    fun reloadPreferences()
    fun openUrl(url: String, mode: Int = 0)
    fun openUrlInBackground(url: String, background: Boolean) = openUrl(url, if (background) 2 else 0)
    fun openClosedTab(id: String, mode: Int = 0)
    fun copyUrl(url: String, decoded: Boolean = false)
    fun onHomeCustomizationChanged()
    fun onFavoritesChanged()
    fun onFiltersChanged()
    fun onSiteSettingsChanged(domain: String?, changedMask: Int)
    fun requestLiveSiteTextZoom(domain: String)
    fun openTabsForSearch(): List<SearchTab> = emptyList()
}

object NoOpViaBrowserBridge : ViaBrowserBridge {
    override fun reloadPreferences() = Unit
    override fun openUrl(url: String, mode: Int) = Unit
    override fun openClosedTab(id: String, mode: Int) = Unit
    override fun copyUrl(url: String, decoded: Boolean) = Unit
    override fun onHomeCustomizationChanged() = Unit
    override fun onFavoritesChanged() = Unit
    override fun onFiltersChanged() = Unit
    override fun onSiteSettingsChanged(domain: String?, changedMask: Int) = Unit
    override fun requestLiveSiteTextZoom(domain: String) = Unit
}

val LocalViaBrowserBridge = staticCompositionLocalOf<ViaBrowserBridge> { NoOpViaBrowserBridge }
