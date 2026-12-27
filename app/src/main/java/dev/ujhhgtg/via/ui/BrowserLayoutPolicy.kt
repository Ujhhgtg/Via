package dev.ujhhgtg.via.ui

import dev.ujhhgtg.via.data.settings.FullScreenMode
import dev.ujhhgtg.via.data.settings.ToolbarLayoutMode

/** The layout arithmetic from c8.s6.Ka/ub, without Android view dependencies. */
object BrowserLayoutPolicy {
    data class Geometry(val mode: ToolbarLayoutMode, val tabBar: Boolean, val topHeight: Int, val bottomHeight: Int)

    fun resolve(
        storedMode: ToolbarLayoutMode?,
        tabBar: Boolean,
        landscape: Boolean,
        preferTop: Boolean,
        customTab: Boolean,
        addressHeight: Int,
        navigationHeight: Int,
        tabHeight: Int,
    ): Geometry {
        var mode = storedMode ?: if (preferTop) ToolbarLayoutMode.SIMPLE_TOP else ToolbarLayoutMode.TRADITIONAL
        var tabs = tabBar
        if (customTab) { mode = ToolbarLayoutMode.CUSTOM_TAB; tabs = false }
        if (mode == ToolbarLayoutMode.TRADITIONAL || mode == ToolbarLayoutMode.TWO_ROW_BOTTOM) {
            if (landscape) {
                mode = if (mode == ToolbarLayoutMode.TWO_ROW_BOTTOM) ToolbarLayoutMode.SIMPLE_BOTTOM else ToolbarLayoutMode.SIMPLE_TOP
            }
            tabs = false
        }
        val strip = if (tabs) tabHeight else 0
        val top = if (mode == ToolbarLayoutMode.SIMPLE_BOTTOM || mode == ToolbarLayoutMode.TWO_ROW_BOTTOM) 0 else addressHeight + strip
        val bottom = when (mode) {
            ToolbarLayoutMode.TWO_ROW_BOTTOM -> navigationHeight + addressHeight + strip
            ToolbarLayoutMode.SIMPLE_TOP, ToolbarLayoutMode.CUSTOM_TAB -> 0
            ToolbarLayoutMode.TRADITIONAL -> navigationHeight
            ToolbarLayoutMode.SIMPLE_BOTTOM -> navigationHeight + strip
        }
        return Geometry(mode, tabs, top, bottom)
    }

    fun overlayViewport(
        customTab: Boolean,
        appFullscreen: Boolean,
        fullscreenPreference: Boolean,
        hideMode: FullScreenMode,
    ): Boolean = !customTab && (appFullscreen || fullscreenPreference || hideMode != FullScreenMode.OFF)
}
