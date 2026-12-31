package dev.ujhhgtg.via.ui.screens.home

import android.util.Log
import java.io.IOException
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable
import android.os.Build
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.sp
import kotlin.math.ceil
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toDrawable
import androidx.core.graphics.get
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.browser.UrlResolver
import dev.ujhhgtg.via.common.GeneratedDocumentState
import dev.ujhhgtg.via.common.ImagePickerContract
import dev.ujhhgtg.via.common.applicationIoScope
import dev.ujhhgtg.via.data.BrowserDatabase
import dev.ujhhgtg.via.data.BrowserPreferences
import dev.ujhhgtg.via.data.Favorite
import dev.ujhhgtg.via.data.FavoritesRepository
import dev.ujhhgtg.via.data.settings.HomeLogoStyle
import dev.ujhhgtg.via.engine.Engines
import dev.ujhhgtg.via.engine.PagePreview
import dev.ujhhgtg.via.home.HomeBackground
import dev.ujhhgtg.via.home.HomeCustomizationControls
import dev.ujhhgtg.via.home.HomeCustomizationMedia
import dev.ujhhgtg.via.home.HomeDesign
import dev.ujhhgtg.via.home.HomeFavoriteIcons
import dev.ujhhgtg.via.ui.HomeDocument
import dev.ujhhgtg.via.ui.components.LocalViaToast
import dev.ujhhgtg.via.ui.components.ViaAlertDialog
import dev.ujhhgtg.via.ui.components.ViaFormDialog
import dev.ujhhgtg.via.ui.components.ViaInputDialog
import dev.ujhhgtg.via.ui.components.ViaInputFieldSpec
import dev.ujhhgtg.via.ui.components.ViaSettingsWallpaper
import dev.ujhhgtg.via.ui.components.ViaSkinIcon
import dev.ujhhgtg.via.ui.components.ViaSlider
import dev.ujhhgtg.via.ui.components.ViaSystemBarIcons
import dev.ujhhgtg.via.ui.components.ViaTextButton
import dev.ujhhgtg.via.ui.components.ViaTextField
import dev.ujhhgtg.via.ui.components.ViaToolbar
import dev.ujhhgtg.via.ui.components.ViaToolbarIconAction
import dev.ujhhgtg.via.ui.navigation.LocalNavResultStore
import dev.ujhhgtg.via.ui.navigation.LocalNavigator
import dev.ujhhgtg.via.ui.navigation.LocalViaBrowserBridge
import dev.ujhhgtg.via.ui.navigation.NavResultKey
import dev.ujhhgtg.via.ui.navigation.TextEditorTarget
import dev.ujhhgtg.via.ui.navigation.ViaRoute
import androidx.compose.ui.graphics.toArgb
import dev.ujhhgtg.via.ui.theme.LocalViaThemeState
import dev.ujhhgtg.via.ui.theme.ViaDimensions
import dev.ujhhgtg.via.ui.theme.ViaTheme
import dev.ujhhgtg.via.ui.theme.viaColors
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private sealed interface HomeControlItem {
    val icon: Int
    val title: String
    val subtitle: String?

    data class Range(
        override val icon: Int,
        override val title: String,
        val value: Int,
        val min: Int,
        val max: Int,
        val format: String,
        val adaptive: Int = -1,
        val adaptiveLabel: String? = null,
        val onCommit: (Int) -> Unit,
    ) : HomeControlItem {
        override val subtitle: String?
            get() = if (value == adaptive) adaptiveLabel else String.format(Locale.getDefault(), format, value)
    }

    data class Toggle(
        override val icon: Int,
        override val title: String,
        val checked: Boolean,
        val onLabel: String,
        val offLabel: String,
        val onToggle: (Boolean) -> Unit,
    ) : HomeControlItem {
        override val subtitle: String get() = if (checked) onLabel else offLabel
    }

    data class Action(
        override val icon: Int,
        override val title: String,
        override val subtitle: String? = null,
        val onClick: () -> Unit,
    ) : HomeControlItem
}

@Composable
fun HomeCustomizationScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val navigator = LocalNavigator.current
    val bridge = LocalViaBrowserBridge.current
    val resultStore = LocalNavResultStore.current
    val toast = LocalViaToast.current
    val themeState = LocalViaThemeState.current
    val scope = rememberCoroutineScope()

    val preferences = remember(context) {
        BrowserPreferences(context).also {
            GeneratedDocumentState.initialize(it)
            GeneratedDocumentState.mark(GeneratedDocumentState.HOME_CONTENT or GeneratedDocumentState.HOME_STYLE)
        }
    }
    val database = remember(context) { BrowserDatabase.shared(context) }
    val document = remember(context, preferences) { HomeDocument(context, preferences) }
    val selfPaintedBg = remember { !Engines.backend.capabilities.translucentPages }
    val isDark = ViaTheme.isDark

    ViaSystemBarIcons(lightStatus = false, lightNavigation = !isDark)

    val panel = remember { MutableTransitionState(false) }
    var selectedPane by remember { mutableIntStateOf(-1) }
    var showingPalette by remember { mutableStateOf(false) }
    var showHomePrompt by remember { mutableStateOf(preferences.home != "about:home") }
    val settings by preferences.flow.collectAsState()
    var preview by remember { mutableStateOf<PagePreview?>(null) }
    var backgroundLayer by remember { mutableStateOf<Drawable?>(null) }

    var pickedImageKind by remember { mutableStateOf("bg") }
    var showLogoChooser by remember { mutableStateOf(false) }
    var showLogoTextDialog by remember { mutableStateOf(false) }
    var showClearIconsDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }

    fun updatePreviewBackground() {
        val view = preview?.view ?: return
        val layer = backgroundLayer ?: return
        val nightAlpha = if (isDark && !preferences.disableHomeBackgroundDimming) {
            if (HomeDesign.isLight(preferences.urlBarColor)) 128 else 64
        } else 0
        val alpha = maxOf(nightAlpha, HomeDesign.backgroundDimAlpha(preferences.backgroundInfo))
        view.background = LayerDrawable(arrayOf(layer, AndroidColor.argb(alpha, 0, 0, 0).toDrawable()))
    }

    fun refreshPreview(backgroundChanged: Boolean = false) {
        if (!backgroundChanged) updatePreviewBackground()
        bridge.onHomeCustomizationChanged()
        scope.launch {
            val (uri, bg) = withContext(Dispatchers.IO) {
                try {
                    val uri = document.write(FavoritesRepository(database).list(), isDark, false)
                    val background = if (backgroundChanged && !selfPaintedBg) {
                        HomeBackground.createWindowImage(context, preferences.backgroundHome)
                            ?: (preferences.urlBarColor.takeIf { it != -1 } ?: context.viaColors(isDark).background.toArgb()).toDrawable()
                    } else null
                    uri to background
                } catch (error: IOException) {
                    Log.w("ViaCustomization", "Unable to update homepage preview", error)
                    null
                }
            } ?: return@launch
            if (bg != null) {
                backgroundLayer = bg
                updatePreviewBackground()
            }
            preview?.load(uri)
            ViaSettingsWallpaper.invalidate()
            themeState?.notifyBackgroundChanged()
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { preview?.setActive(true) }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { preview?.setActive(false) }
    DisposableEffect(Unit) {
        onDispose { GeneratedDocumentState.mark(GeneratedDocumentState.HOME_CONTENT) }
    }

    resultStore.Collect(NavResultKey.TextEdited(TextEditorTarget.HOME_LOGO_HTML)) { value ->
        preferences.logoChoice = HomeLogoStyle.HTML
        preferences.homeTag = value.ifEmpty { "<br>" }
        GeneratedDocumentState.mark(GeneratedDocumentState.HOME_CONTENT)
        refreshPreview()
        scope.launch(Dispatchers.IO) { runCatching { HomeCustomizationMedia.writeLogoCache(context, "KEY_LOGO_HTML", value) } }
    }
    resultStore.Collect(NavResultKey.TextEdited(TextEditorTarget.HOME_CUSTOM_CSS)) { value ->
        preferences.cssTheme = value
        GeneratedDocumentState.mark(GeneratedDocumentState.HOME_STYLE)
        refreshPreview()
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val uri = HomeCustomizationMedia.selectedImage(res.resultCode, res.data) ?: return@rememberLauncherForActivityResult
        val isLogo = pickedImageKind == "logo"
        scope.launch {
            val path = withContext(Dispatchers.IO) {
                runCatching { HomeCustomizationMedia.importImage(context, uri, if (isLogo) "logo" else "bg") }.getOrNull()
            } ?: return@launch
            if (isLogo) {
                preferences.logoChoice = HomeLogoStyle.PICTURE
                preferences.homeTag = "<img class=\"smaller\" src=\"file://$path\" />"
                preferences.logoInfo = HomeDesign.bits(
                    HomeDesign.bits(
                        HomeDesign.bits(preferences.logoInfo, HomeDesign.SHIFT_WIDTH, HomeDesign.WIDTH_7, 80),
                        HomeDesign.SHIFT_HEIGHT, HomeDesign.WIDTH_7, 80,
                    ),
                    HomeDesign.SHIFT_RADIUS, HomeDesign.WIDTH_7, 100,
                )
                GeneratedDocumentState.mark(GeneratedDocumentState.HOME_CONTENT or GeneratedDocumentState.HOME_STYLE)
                refreshPreview()
            } else {
                val bmp = withContext(Dispatchers.IO) {
                    BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = 8 })
                }
                val valid = bmp != null && bmp.width > 0 && bmp.height > 0
                if (valid) {
                    val color = bmp[0, 0].takeIf { it != 0 } ?: AndroidColor.BLACK
                    preferences.urlBarColor = if (color < 0) color else -1
                    preferences.backgroundHome = path
                    preferences.backgroundInfo = preferences.backgroundInfo and HomeDesign.BG_LIGHT_OVERRIDE.inv()
                } else {
                    preferences.urlBarColor = -1
                    preferences.backgroundHome = null
                    preferences.backgroundInfo = preferences.backgroundInfo and HomeDesign.BG_DIM_AND_OVERRIDE_MASK.inv()
                }
                bmp?.recycle()
                GeneratedDocumentState.mark(GeneratedDocumentState.HOME_CONTENT or GeneratedDocumentState.HOME_STYLE)
                showingPalette = false
                withContext(Dispatchers.IO) {
                    HomeBackground.clearCache(context)
                    if (valid) HomeBackground.process(context, File(path))
                }
                refreshPreview(backgroundChanged = true)
            }
        }
    }

    fun pickImage(kind: String) {
        pickedImageKind = kind
        runCatching { imagePicker.launch(HomeCustomizationMedia.pickerIntent(context)) }
    }

    fun backgroundSelection(): Int {
        if (!settings.backgroundHome.isNullOrEmpty()) return 1
        val color = settings.urlBarColor.takeIf { it != -1 } ?: 0
        return HomeCustomizationControls.PALETTE.indexOfFirst { it.color == color }
    }

    fun rangeItem(
        icon: Int,
        titleRes: Int,
        value: Int,
        min: Int,
        max: Int,
        format: String,
        adaptive: Boolean = false,
        save: (Int) -> Unit,
    ) = HomeControlItem.Range(
        icon = icon,
        title = resources.getString(titleRes),
        value = if (adaptive && value == 0) min else value,
        min = min,
        max = max,
        format = format,
        adaptive = if (adaptive) min else -1,
        adaptiveLabel = if (adaptive) resources.getString(R.string.adaptive) else null,
        onCommit = {
            save(if (adaptive && it == min) 0 else it)
            GeneratedDocumentState.mark(GeneratedDocumentState.HOME_STYLE)
            refreshPreview()
        },
    )

    fun toggleItem(
        icon: Int,
        titleRes: Int,
        checked: Boolean,
        onRes: Int,
        offRes: Int,
        save: (Boolean) -> Unit,
    ) = HomeControlItem.Toggle(
        icon = icon,
        title = resources.getString(titleRes),
        checked = checked,
        onLabel = resources.getString(onRes),
        offLabel = resources.getString(offRes),
        onToggle = {
            save(it)
            GeneratedDocumentState.mark(GeneratedDocumentState.HOME_STYLE)
            refreshPreview()
        },
    )

    val controls: List<HomeControlItem> = remember(selectedPane, settings) {
        when (selectedPane) {
            0 -> {
                val mode = settings.logoChoice
                val bits = settings.logoInfo
                val logoLabelRes = when (mode) {
                    HomeLogoStyle.DEFAULT -> R.string.default_set
                    HomeLogoStyle.PICTURE -> R.string.picture
                    HomeLogoStyle.TEXT -> R.string.text
                    HomeLogoStyle.HTML -> R.string.html_code
                    HomeLogoStyle.NONE -> R.string.none
                }
                buildList {
                    add(HomeControlItem.Action(R.drawable.custom_logo, resources.getString(R.string.skin_logo), resources.getString(logoLabelRes)) { showLogoChooser = true })
                    if (mode == HomeLogoStyle.DEFAULT || mode == HomeLogoStyle.PICTURE) {
                        add(rangeItem(R.drawable.arrows_horizontal, R.string.width, bits and HomeDesign.FIELD_7_MASK, 10, 127, "%dpx", true) {
                            preferences.logoInfo = HomeDesign.bits(preferences.logoInfo, HomeDesign.SHIFT_WIDTH, HomeDesign.WIDTH_7, it)
                        })
                        add(rangeItem(R.drawable.custom_height, R.string.height, bits shr HomeDesign.SHIFT_HEIGHT and HomeDesign.FIELD_7_MASK, 10, 127, "%dpx", true) {
                            preferences.logoInfo = HomeDesign.bits(preferences.logoInfo, HomeDesign.SHIFT_HEIGHT, HomeDesign.WIDTH_7, it)
                        })
                        add(rangeItem(R.drawable.custom_opacity, R.string.corner_radius, bits shr HomeDesign.SHIFT_RADIUS and HomeDesign.FIELD_7_MASK, 0, 100, "%d%%") {
                            preferences.logoInfo = HomeDesign.bits(preferences.logoInfo, HomeDesign.SHIFT_RADIUS, HomeDesign.WIDTH_7, it)
                        })
                    } else if (mode == HomeLogoStyle.TEXT) {
                        add(rangeItem(R.drawable.custom_size, R.string.size, bits shr HomeDesign.SHIFT_EXTRA and HomeDesign.LOGO_FONT_SIZE_MASK, 10, 63, "%dpx") {
                            preferences.logoInfo = HomeDesign.bits(preferences.logoInfo, HomeDesign.SHIFT_EXTRA, HomeDesign.LOGO_FONT_SIZE_WIDTH, it)
                        })
                        val styleLabel = listOfNotNull(
                            resources.getString(R.string.bold).takeIf { bits and HomeDesign.LOGO_BOLD != 0 },
                            resources.getString(R.string.italics).takeIf { bits and HomeDesign.LOGO_ITALIC != 0 },
                        ).joinToString(" ").ifEmpty { null }
                        add(HomeControlItem.Action(R.drawable.custom_font_style, resources.getString(R.string.font_style), styleLabel) {
                            val cur = preferences.logoInfo
                            val next = ((if (cur and HomeDesign.LOGO_BOLD != 0) 1 else 0) + (if (cur and HomeDesign.LOGO_ITALIC != 0) 2 else 0) + 1) % 4
                            preferences.logoInfo = HomeDesign.bit(HomeDesign.bit(cur, HomeDesign.LOGO_BOLD, next and 1 != 0), HomeDesign.LOGO_ITALIC, next and 2 != 0)
                            GeneratedDocumentState.mark(GeneratedDocumentState.HOME_STYLE)
                            refreshPreview()
                        })
                    }
                }
            }
            1 -> {
                val bits = preferences.searchInfo
                listOf(
                    toggleItem(R.drawable.custom_favorite_color, R.string.search_part, preferences.customInfo and HomeDesign.CUSTOM_HIDE_SEARCH != 0, R.string.search_part_hide, R.string.search_part_show) {
                        preferences.customInfo = HomeDesign.bit(preferences.customInfo, HomeDesign.CUSTOM_HIDE_SEARCH, it)
                    },
                    rangeItem(R.drawable.custom_opacity, R.string.corner_radius, bits and HomeDesign.FIELD_7_MASK, 0, 100, "%d%%") {
                        preferences.searchInfo = HomeDesign.bits(preferences.searchInfo, HomeDesign.SHIFT_WIDTH, HomeDesign.WIDTH_7, it)
                    },
                    rangeItem(R.drawable.custom_theme_fill, R.string.opacity, bits shr HomeDesign.SHIFT_HEIGHT and HomeDesign.FIELD_7_MASK, 0, 100, "%d%%") {
                        preferences.searchInfo = HomeDesign.bits(preferences.searchInfo, HomeDesign.SHIFT_HEIGHT, HomeDesign.WIDTH_7, it)
                    },
                    rangeItem(R.drawable.custom_search_line, R.string.stroke_width, bits shr HomeDesign.SHIFT_EXTRA and HomeDesign.SEARCH_STROKE_WIDTH_MASK, 0, 7, "%dpx") {
                        preferences.searchInfo = HomeDesign.bits(preferences.searchInfo, HomeDesign.SHIFT_EXTRA, HomeDesign.SEARCH_STROKE_WIDTH_BITS, it)
                    },
                    rangeItem(R.drawable.custom_search_rectangle, R.string.stroke_opacity, bits shr HomeDesign.SHIFT_RADIUS and HomeDesign.FIELD_7_MASK, 0, 100, "%d%%") {
                        preferences.searchInfo = HomeDesign.bits(preferences.searchInfo, HomeDesign.SHIFT_RADIUS, HomeDesign.WIDTH_7, it)
                    },
                    toggleItem(R.drawable.custom_favorite, R.string.search_bar_style, bits and HomeDesign.SEARCH_LINE != 0, R.string.search_bar_style_line, R.string.search_bar_style_rectangle) {
                        preferences.searchInfo = HomeDesign.bit(preferences.searchInfo, HomeDesign.SEARCH_LINE, it)
                    },
                    toggleItem(R.drawable.custom_favorite, R.string.search_bar_effect, preferences.customInfo and HomeDesign.CUSTOM_BLUR != 0, R.string.search_bar_effect_blur, R.string.search_bar_effect_transparent) {
                        preferences.customInfo = HomeDesign.bit(preferences.customInfo, HomeDesign.CUSTOM_BLUR, it)
                    },
                )
            }
            2 -> {
                val hasImg = !preferences.backgroundHome.isNullOrEmpty()
                val label = if (hasImg) R.string.background_image else if (preferences.urlBarColor == -1) R.string.default_set else R.string.background_color
                buildList {
                    add(HomeControlItem.Action(R.drawable.custom_background_choice, resources.getString(R.string.skin_bg), resources.getString(label)) {
                        showingPalette = true
                    })
                    if (hasImg) {
                        val info = preferences.backgroundInfo
                        val light = HomeDesign.isLightBackground(info, preferences.urlBarColor)
                        add(toggleItem(R.drawable.pencil_tilted, R.string.theme_color, light, R.string.theme_color_dark, R.string.theme_color_light) {
                            preferences.backgroundInfo = HomeDesign.bit(preferences.backgroundInfo or HomeDesign.BG_LIGHT_OVERRIDE, HomeDesign.BG_LIGHT_VALUE, it)
                        })
                        add(rangeItem(R.drawable.custom_background_opacity, R.string.opacity, info and HomeDesign.BG_DIM_MASK, 0, 80, "%d%%") {
                            preferences.backgroundInfo = HomeDesign.bits(preferences.backgroundInfo, HomeDesign.SHIFT_WIDTH, HomeDesign.WIDTH_7, it)
                        })
                        add(HomeControlItem.Toggle(R.drawable.image_frame, resources.getString(R.string.apply_to_settings), preferences.showSettingsBackground, resources.getString(R.string.on), resources.getString(R.string.off)) {
                            preferences.showSettingsBackground = it
                            ViaSettingsWallpaper.invalidate()
                            themeState?.notifyBackgroundChanged()
                        })
                    }
                }
            }
            3 -> {
                val bits = preferences.favoritesInfo
                listOf(
                    rangeItem(R.drawable.arrows_horizontal, R.string.width, bits and HomeDesign.FIELD_7_MASK, 24, 80, "%dpx", true) {
                        preferences.favoritesInfo = HomeDesign.bits(preferences.favoritesInfo, HomeDesign.SHIFT_WIDTH, HomeDesign.WIDTH_7, it)
                    },
                    rangeItem(R.drawable.custom_height, R.string.height, bits shr HomeDesign.SHIFT_HEIGHT and HomeDesign.FIELD_7_MASK, 24, 80, "%dpx", true) {
                        preferences.favoritesInfo = HomeDesign.bits(preferences.favoritesInfo, HomeDesign.SHIFT_HEIGHT, HomeDesign.WIDTH_7, it)
                    },
                    rangeItem(R.drawable.custom_opacity, R.string.corner_radius, bits shr HomeDesign.SHIFT_RADIUS and HomeDesign.FIELD_7_MASK, 0, 100, "%d%%") {
                        preferences.favoritesInfo = HomeDesign.bits(preferences.favoritesInfo, HomeDesign.SHIFT_RADIUS, HomeDesign.WIDTH_7, it)
                    },
                    toggleItem(R.drawable.custom_background, R.string.favorites_icon_style, bits and HomeDesign.FAVORITE_ICON_DISABLED != 0, R.string.favorites_icon_style_text, R.string.favorites_icon_style_icon_first) {
                        preferences.favoritesInfo = HomeDesign.bit(preferences.favoritesInfo, HomeDesign.FAVORITE_ICON_DISABLED, it)
                        GeneratedDocumentState.mark(GeneratedDocumentState.HOME_CONTENT)
                    },
                    toggleItem(R.drawable.custom_theme, R.string.favorites_icon_color, bits and HomeDesign.FAVORITE_COLOR_DISABLED != 0, R.string.favorites_icon_color_transparent, R.string.favorites_icon_color_colorful) {
                        preferences.favoritesInfo = HomeDesign.bit(preferences.favoritesInfo, HomeDesign.FAVORITE_COLOR_DISABLED, it)
                        GeneratedDocumentState.mark(GeneratedDocumentState.HOME_CONTENT)
                    },
                )
            }
            4 -> buildList {
                if (Build.VERSION.SDK_INT >= 31) {
                    add(HomeControlItem.Toggle(R.drawable.custom_blur, resources.getString(R.string.blur_effect), preferences.blurEffect, resources.getString(R.string.on), resources.getString(R.string.off)) {
                        preferences.blurEffect = it
                    })
                }
                add(HomeControlItem.Action(R.drawable.plus, resources.getString(R.string.custom_css_special)) {
                    navigator.push(
                        ViaRoute.TextEditor(
                            title = resources.getString(R.string.custom_css_special),
                            initialText = preferences.cssTheme.orEmpty(),
                            target = TextEditorTarget.HOME_CUSTOM_CSS,
                            hint = resources.getString(R.string.custom_css_special),
                            monospace = true,
                        ),
                    )
                })
                add(HomeControlItem.Action(R.drawable.trash_tapered, resources.getString(R.string.favorites_clear_icons)) { showClearIconsDialog = true })
                add(HomeControlItem.Action(R.drawable.custom_theme, resources.getString(R.string.skins)) { navigator.push(ViaRoute.SkinSettings) })
                add(HomeControlItem.Action(R.drawable.reload, resources.getString(R.string.customization_reset)) { showResetDialog = true })
            }
            else -> emptyList()
        }
    }

    val selectedColorIndex = if (showingPalette) backgroundSelection() else -1
    val paneLabels = listOf(
        R.string.skin_logo,
        R.string.skin_search_bar,
        R.string.skin_bg,
        R.string.action_favorites,
        R.string.settings_advanced,
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF222222)),
    ) {
        ViaToolbar(
            title = stringResource(R.string.settings_skin),
            onBack = onBack,
            contentColor = Color.White,
            dividerColor = Color(0x10FFFFFF),
            modifier = Modifier.background(Color(0xFF222222)),
        )

        val topCorners = RoundedCornerShape(topStart = ViaDimensions.CornerRadius, topEnd = ViaDimensions.CornerRadius)
        // Keep the CSS viewport fixed while the controls slide over the preview.
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val bottom = WindowInsets.navigationBars.union(WindowInsets.displayCutout).asPaddingValues().calculateBottomPadding()
            AndroidView(
                factory = { ctx ->
                    val page = Engines.backend.createPreview(ctx)
                    preview = page
                    refreshPreview(backgroundChanged = true)
                    page.view.apply {
                        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                        setOnTouchListener { _, _ -> true }
                        isClickable = false
                        isFocusable = false
                        isHorizontalScrollBarEnabled = false
                        isVerticalScrollBarEnabled = false
                    }
                },
                onRelease = {
                    preview?.destroy()
                    preview = null
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = bottom / 2)
                    .requiredHeight(maxHeight + bottom)
                    .scale(0.95f)
                    .clip(RoundedCornerShape(ViaDimensions.CornerRadius)),
            )
            androidx.compose.animation.AnimatedVisibility(
                visible = showHomePrompt,
                exit = fadeOut(tween(240)) + slideOutVertically(tween(240)) { -100 },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF333333))
                        .height(48.dp).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(
                        text = stringResource(R.string.set_it_as_homepage),
                        style = ViaTheme.typography.rowSummary.copy(color = Color(0xB2FFFFFF)),
                        modifier = Modifier.weight(1f),
                    )
                    ViaTextButton(
                        text = stringResource(android.R.string.ok),
                        onClick = {
                            showHomePrompt = false
                            preferences.home = "about:home"
                            GeneratedDocumentState.mark(GeneratedDocumentState.PAGE_SETTINGS)
                            bridge.onHomeCustomizationChanged()
                        },
                    )
                }
            }

            Box(Modifier.fillMaxWidth().height(136.dp).align(Alignment.BottomCenter).clipToBounds()) {
                androidx.compose.animation.AnimatedVisibility(
                    visibleState = panel,
                    enter = slideInVertically(tween(200, easing = LinearEasing)) { it },
                    exit = slideOutVertically(tween(200, easing = LinearEasing)) { it },
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().height(136.dp).clip(topCorners)
                            .background(ViaTheme.colors.surface).padding(bottom = 12.dp),
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        if (showingPalette) {
                            BackgroundPalette(selectedColorIndex) { index ->
                                if (index == 1) {
                                    pickImage("background")
                                } else if (index != backgroundSelection()) {
                                    val color = HomeCustomizationControls.PALETTE[index].color
                                    HomeBackground.clearCache(context)
                                    preferences.backgroundHome = ""
                                    preferences.urlBarColor = if (color == 0) -1 else color
                                    preferences.backgroundInfo = preferences.backgroundInfo and HomeDesign.BG_DIM_AND_OVERRIDE_MASK.inv()
                                    GeneratedDocumentState.mark(GeneratedDocumentState.HOME_CONTENT or GeneratedDocumentState.HOME_STYLE)
                                    refreshPreview(backgroundChanged = true)
                                }
                            }
                        } else {
                            key(selectedPane) { CustomizationControls(controls) }
                        }
                    }
                }
            }
        }

        val tabsShape = if (panel.currentState) RoundedCornerShape(0.dp) else topCorners
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(tabsShape)
                .background(ViaTheme.colors.surface)
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                .height(48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            paneLabels.forEachIndexed { idx, labelRes ->
                val active = panel.targetState && selectedPane == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable {
                            panel.targetState = !active
                            if (!active) {
                                selectedPane = idx
                                showingPalette = idx == 2 && preferences.backgroundHome.isNullOrEmpty()
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(
                        text = stringResource(labelRes),
                        modifier = Modifier.padding(2.dp),
                        style = ViaTheme.typography.rowTitle.copy(
                            fontSize = 14.sp,
                            color = if (active) ViaTheme.colors.accent else ViaTheme.colors.primaryText,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }

    if (showLogoChooser) {
        val logoStyles = HomeLogoStyle.entries
        ViaAlertDialog(
            onDismissRequest = { showLogoChooser = false },
            title = stringResource(R.string.skin_logo),
            singleChoiceItems = listOf(
                stringResource(R.string.default_set),
                stringResource(R.string.picture),
                stringResource(R.string.text),
                stringResource(R.string.html_code),
                stringResource(R.string.none),
            ),
            selectedSingleChoice = logoStyles.indexOf(preferences.logoChoice).coerceAtLeast(0),
            onSingleChoiceSelect = { idx ->
                when (logoStyles.getOrNull(idx) ?: return@ViaAlertDialog) {
                    HomeLogoStyle.DEFAULT -> {
                        preferences.logoChoice = HomeLogoStyle.DEFAULT
                        preferences.homeTag = null
                        preferences.logoInfo = HomeDesign.bits(
                            HomeDesign.bits(
                                HomeDesign.bits(preferences.logoInfo, HomeDesign.SHIFT_WIDTH, HomeDesign.WIDTH_7, 0),
                                HomeDesign.SHIFT_HEIGHT, HomeDesign.WIDTH_7, 72,
                            ),
                            HomeDesign.SHIFT_RADIUS, HomeDesign.WIDTH_7, 0,
                        )
                        GeneratedDocumentState.mark(GeneratedDocumentState.HOME_CONTENT or GeneratedDocumentState.HOME_STYLE)
                        refreshPreview()
                    }
                    HomeLogoStyle.PICTURE -> pickImage("logo")
                    HomeLogoStyle.TEXT -> showLogoTextDialog = true
                    HomeLogoStyle.HTML -> {
                        val initial = preferences.homeTag?.takeIf { preferences.logoChoice == HomeLogoStyle.HTML && it.isNotEmpty() }
                            ?: HomeCustomizationMedia.readLogoCache(context, "KEY_LOGO_HTML")
                        navigator.push(
                            ViaRoute.TextEditor(
                                title = resources.getString(R.string.html_code),
                                initialText = initial,
                                target = TextEditorTarget.HOME_LOGO_HTML,
                                hint = resources.getString(R.string.html_code),
                                monospace = true,
                            ),
                        )
                    }
                    HomeLogoStyle.NONE -> {
                        preferences.logoChoice = HomeLogoStyle.NONE
                        preferences.homeTag = "<br>"
                        GeneratedDocumentState.mark(GeneratedDocumentState.HOME_CONTENT)
                        refreshPreview()
                    }
                }
            },
        )
    }

    if (showLogoTextDialog) {
        val initial = preferences.homeTag?.takeIf { preferences.logoChoice == HomeLogoStyle.TEXT && it.isNotEmpty() }
            ?: HomeCustomizationMedia.readLogoCache(context, "KEY_LOGO_TEXT")
        ViaInputDialog(
            onDismissRequest = { showLogoTextDialog = false },
            title = stringResource(R.string.text),
            fields = listOf(ViaInputFieldSpec(initial, "", 4)),
            positiveText = stringResource(android.R.string.ok),
            negativeText = stringResource(android.R.string.cancel),
            onConfirm = { vals ->
                val v = vals.firstOrNull().orEmpty()
                preferences.logoChoice = HomeLogoStyle.TEXT
                preferences.homeTag = v
                GeneratedDocumentState.mark(GeneratedDocumentState.HOME_CONTENT)
                refreshPreview()
                scope.launch(Dispatchers.IO) { runCatching { HomeCustomizationMedia.writeLogoCache(context, "KEY_LOGO_TEXT", v) } }
            },
        )
    }

    if (showClearIconsDialog) {
        ViaAlertDialog(
            onDismissRequest = { showClearIconsDialog = false },
            title = stringResource(R.string.clear_website_icon_cache),
            message = stringResource(R.string.clear_website_icon_cache_message),
            positiveText = stringResource(android.R.string.ok),
            negativeText = stringResource(android.R.string.cancel),
            onPositiveClick = { _, _ ->
                if (File(context.filesDir, "icon").deleteRecursively()) {
                    toast.show(resources.getString(R.string.data_cleared))
                    refreshPreview()
                }
            },
        )
    }

    if (showResetDialog) {
        ViaAlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = stringResource(R.string.reset_to_default_settings),
            message = stringResource(R.string.dialog_sure),
            positiveText = stringResource(android.R.string.ok),
            negativeText = stringResource(android.R.string.cancel),
            onPositiveClick = { _, _ ->
                preferences.homeTag = null
                preferences.logoChoice = HomeLogoStyle.DEFAULT
                preferences.logoInfo = HomeDesign.DEFAULT_LOGO_BITS
                preferences.favoritesInfo = HomeDesign.DEFAULT_FAVORITE_BITS
                preferences.searchInfo = HomeDesign.DEFAULT_SEARCH_BITS
                preferences.backgroundHome = null
                preferences.urlBarColor = -1
                preferences.customInfo = 0
                preferences.backgroundInfo = 0
                preferences.cssTheme = null
                GeneratedDocumentState.mark(GeneratedDocumentState.HOME_CONTENT or GeneratedDocumentState.HOME_STYLE)
                panel.targetState = false
                refreshPreview(backgroundChanged = true)
            },
        )
    }
}

@Composable
private fun CustomizationControls(controls: List<HomeControlItem>) {
    var selected by remember { mutableIntStateOf(-1) }
    val range = controls.getOrNull(selected) as? HomeControlItem.Range
    var value by remember(range) { mutableIntStateOf(range?.value ?: 0) }
    if (range != null) {
        ViaSlider(
            value = value.toFloat(),
            onValueChange = { value = it.roundToInt() },
            valueRange = range.min.toFloat()..range.max.toFloat(),
            onValueChangeFinished = { range.onCommit(value) },
            modifier = Modifier.fillMaxWidth().height(33.dp).padding(start = 40.dp, end = 40.dp, top = 9.dp, bottom = 12.dp),
        )
    }
    LazyRow(Modifier.fillMaxWidth().height(84.dp)) {
        itemsIndexed(controls) { index, control ->
            val active = index == selected
            val style = ViaTheme.typography.menuLabel.copy(
                fontSize = 11.sp,
                color = if (active) ViaTheme.colors.accent else ViaTheme.colors.primaryText,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                textAlign = TextAlign.Center,
            )
            Column(
                modifier = Modifier.fillParentMaxWidth(0.2f).height(84.dp)
                    .clip(RoundedCornerShape(ViaDimensions.CornerRadius))
                    .clickable {
                        selected = -1
                        when (control) {
                            is HomeControlItem.Range -> if (!active) selected = index
                            is HomeControlItem.Toggle -> control.onToggle(!control.checked)
                            is HomeControlItem.Action -> control.onClick()
                        }
                    }
                    .padding(top = 12.dp, start = 4.dp, end = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ViaSkinIcon(
                    control.icon, null,
                    tint = if (active) ViaTheme.colors.accent else ViaTheme.colors.subtle,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.height(2.dp))
                BasicText(control.title, style = style, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val subtitle = if (active && range != null) range.copy(value = value).subtitle else control.subtitle
                if (subtitle != null) {
                    Spacer(Modifier.height(2.dp))
                    BasicText(subtitle, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun BackgroundPalette(selected: Int, onSelect: (Int) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().height(84.dp)) {
        val count = ceil(maxWidth / 56.dp).toInt().coerceAtLeast(1)
        val scroll = rememberLazyListState(maxOf(0, selected - count / 2))
        LazyRow(state = scroll) {
            itemsIndexed(HomeCustomizationControls.PALETTE) { index, entry ->
                Box(Modifier.fillParentMaxWidth(1f / count).height(84.dp), contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier.size(48.dp).clip(CircleShape)
                            .then(if (index == selected) Modifier.background(ViaTheme.colors.highlight) else Modifier)
                            .clickable { onSelect(index) },
                        contentAlignment = Alignment.Center,
                    ) {
                        val label = when (index) {
                            0 -> stringResource(R.string.default_set)
                            1 -> stringResource(R.string.picture)
                            else -> entry.title
                        }
                        val circle = Modifier.size(36.dp).semantics { contentDescription = label }
                        if (entry.color == 0) {
                            Box(circle.border(1.dp, ViaTheme.colors.subtle, CircleShape), contentAlignment = Alignment.Center) {
                                if (index == 1) ViaSkinIcon(R.drawable.image, null, tint = ViaTheme.colors.subtle, modifier = Modifier.size(16.dp))
                            }
                        } else {
                            Box(circle.background(Color(entry.color), CircleShape))
                        }
                    }
                }
            }
        }
    }
}

// --- Favorite Editor Dialog ---

@Composable
fun FavoriteEditorDialog(
    initialUrl: String = "",
    initialTitle: String = "",
    favoriteId: Int = -1,
    onDismiss: () -> Unit,
    onSaved: (Int) -> Unit = {},
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val toast = LocalViaToast.current
    val scope = rememberCoroutineScope()
    val preferences = remember(context) {
        BrowserPreferences(context).also(GeneratedDocumentState::initialize)
    }
    val database = remember(context) { BrowserDatabase.shared(context) }
    val repository = remember(database) { FavoritesRepository(database) }

    var favorite by remember { mutableStateOf(Favorite(url = initialUrl, title = initialTitle)) }
    var title by remember { mutableStateOf(initialTitle) }
    var url by remember { mutableStateOf(initialUrl) }
    var pickedIcon by remember { mutableStateOf<String?>(null) }
    var iconBitmap by remember { mutableStateOf<Bitmap?>(null) }
    val iconDisabled = preferences.favoritesInfo and HomeDesign.FAVORITE_ICON_DISABLED != 0
    val density = LocalDensity.current

    LaunchedEffect(favoriteId, initialUrl) {
        if (favoriteId >= 0 || initialUrl.isNotEmpty()) {
            val found = withContext(Dispatchers.IO) {
                if (favoriteId >= 0) repository.list().firstOrNull { it.id == favoriteId }
                else repository.findByUrl(initialUrl)
            }
            val loaded = found ?: Favorite(url = initialUrl, title = initialTitle)
            favorite = loaded
            title = loaded.title.orEmpty()
            url = loaded.url
        }
    }

    LaunchedEffect(favorite.url, pickedIcon, iconDisabled) {
        if (iconDisabled) return@LaunchedEffect
        val sizePx = with(density) { 42.dp.roundToPx() }
        val radiusPx = ((preferences.favoritesInfo shr HomeDesign.SHIFT_RADIUS and HomeDesign.FIELD_7_MASK) / 100f * sizePx / 2f).toInt()
        iconBitmap = withContext(Dispatchers.IO) {
            val p = pickedIcon
            if (p == null) HomeFavoriteIcons.load(context, favorite.url, sizePx, radiusPx)
            else p.takeIf(String::isNotEmpty)?.let { HomeFavoriteIcons.loadFile(it, sizePx, sizePx, radiusPx) }
        }
    }

    val picker = rememberLauncherForActivityResult(ImagePickerContract()) { uri ->
        if (uri?.authority == null) return@rememberLauncherForActivityResult
        scope.launch {
            val copied = withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(HomeFavoriteIcons.directory(context), "cache.png")
                    file.parentFile?.mkdirs()
                    if (file.exists()) file.delete()
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        file.outputStream().use { out -> input.copyTo(out, 8192) }
                    } ?: return@runCatching null
                    file.path
                }.getOrNull()
            }
            if (copied != null) {
                GeneratedDocumentState.mark(GeneratedDocumentState.HOME_CONTENT)
                pickedIcon = copied
            }
        }
    }

    val headingRes = when {
        favoriteId < 0 && initialUrl.isEmpty() -> R.string.add_favorite
        favorite.id <= 0 -> R.string.action_add_to_homepage
        else -> R.string.action_edit
    }

    ViaFormDialog(
        onDismissRequest = onDismiss,
        title = stringResource(headingRes),
        blurMode = 2,
        headerTrailing = if (!iconDisabled) {
            {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(ViaTheme.colors.controlStroke)
                        .combinedClickable(
                            onClick = {
                                if (iconBitmap == null) runCatching { picker.launch(null) }
                            },
                            onLongClick = { pickedIcon = "" },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    val bmp = iconBitmap
                    if (bmp != null) {
                        Image(bitmap = bmp.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize())
                    } else {
                        ViaSkinIcon(R.drawable.plus, null, tint = ViaTheme.colors.subtle, modifier = Modifier.size(18.dp))
                    }
                }
                if (iconBitmap != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    ViaSkinIcon(
                        resId = R.drawable.close,
                        contentDescription = null,
                        tint = ViaTheme.colors.subtle,
                        modifier = Modifier
                            .size(20.dp)
                            .clickable { pickedIcon = "" },
                    )
                }
            }
        } else null,
        negativeText = stringResource(android.R.string.cancel),
        onNegativeClick = onDismiss,
        positiveText = stringResource(android.R.string.ok),
        onPositiveClick = {
            val name = title
            val address = url.trim()
            if (name.isEmpty()) {
                toast.show(resources.getString(R.string.is_required, resources.getString(R.string.hint_title)))
                return@ViaFormDialog
            }
            if (address.isEmpty()) {
                toast.show(resources.getString(R.string.is_required, resources.getString(R.string.hint_url)))
                return@ViaFormDialog
            }
            val updated = favorite.copy(
                title = name,
                url = UrlResolver.normalizeInput(address, preferences.effectiveSearchUrl()) ?: address,
            )
            val iconPath = pickedIcon
            scope.launch {
                val id = withContext(Dispatchers.IO) {
                    val savedId = repository.save(updated)
                    if (savedId > 0 && iconPath != null) {
                        if (iconPath.isEmpty()) HomeFavoriteIcons.remove(context, updated.url)
                        else HomeFavoriteIcons.adoptCache(context, iconPath, updated.url)
                    }
                    savedId
                }
                if (id < 0) toast.show(resources.getString(R.string.toast_operation_failed))
                else {
                    GeneratedDocumentState.mark(GeneratedDocumentState.HOME_CONTENT)
                    onSaved(if (id > 0) id else favorite.id)
                    onDismiss()
                }
            }
        },
    ) {
        ViaTextField(
            value = title,
            onValueChange = { title = it },
            hint = stringResource(R.string.hint_title),
            singleLine = true,
            modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp),
        )
        ViaTextField(
            value = url,
            onValueChange = { url = it },
            hint = stringResource(R.string.hint_url),
            singleLine = true,
            modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp),
        )
    }
}

// --- Favorite Sort Bottom Sheet Screen ---

@Composable
fun FavoriteSortScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val bridge = LocalViaBrowserBridge.current
    val toast = LocalViaToast.current
    val scope = rememberCoroutineScope()
    val config = LocalConfiguration.current
    val density = LocalDensity.current

    val preferences = remember(context) {
        BrowserPreferences(context).also(GeneratedDocumentState::initialize)
    }
    val design = remember(preferences) { HomeDesign(favoriteBits = preferences.favoritesInfo) }
    val repository = remember(context) { FavoritesRepository(BrowserDatabase.shared(context)) }
    val favorites = remember { mutableStateListOf<Favorite>() }
    val pagerState = rememberPagerState(initialPage = 0) { 2 }

    var editingTarget by remember { mutableStateOf<Favorite?>(null) }
    var editTitle by remember { mutableStateOf("") }
    var editUrl by remember { mutableStateOf("") }
    var pickedIcon by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) { repository.list() }
        favorites.clear()
        favorites.addAll(loaded)
    }

    DisposableEffect(Unit) {
        onDispose { bridge.onFavoritesChanged() }
    }

    val picker = rememberLauncherForActivityResult(ImagePickerContract()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val copied = withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(HomeFavoriteIcons.directory(context), "cache.png")
                    file.parentFile?.mkdirs()
                    context.contentResolver.openInputStream(uri)?.use { input -> file.outputStream().use(input::copyTo) }
                    file.path
                }.getOrNull()
            }
            if (copied != null) pickedIcon = copied
        }
    }

    val sheetHeight = (config.screenHeightDp * 3 / 5).dp.coerceIn(240.dp, 480.dp)
    val columns = remember(config.screenWidthDp, design.favoriteWidth) {
        val cell = design.favoriteWidth + 18
        (config.screenWidthDp / cell).coerceIn(3, 6)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ViaTheme.colors.popupScrim.copy(alpha = 0.25f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onBack),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(sheetHeight)
                .clip(RoundedCornerShape(topStart = ViaDimensions.CornerRadius, topEnd = ViaDimensions.CornerRadius))
                .background(ViaTheme.colors.surface)
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {}),
        ) {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = false,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                if (page == 0) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Box(modifier = Modifier.fillMaxWidth().height(48.dp)) {
                            BasicText(
                                text = stringResource(R.string.action_manage_favorites),
                                style = ViaTheme.typography.toolbarTitle.copy(color = ViaTheme.colors.primaryText, fontWeight = FontWeight.Bold),
                                modifier = Modifier.align(Alignment.Center),
                            )
                            ViaTextButton(
                                text = stringResource(R.string.done),
                                onClick = onBack,
                                modifier = Modifier.align(Alignment.CenterEnd),
                            )
                        }
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(columns),
                            modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 12.dp),
                        ) {
                            itemsIndexed(favorites, key = { _, f -> f.id }) { index, item ->
                                var dragX by remember { mutableFloatStateOf(0f) }
                                val tileW = design.favoriteWidth.dp
                                val tileH = design.favoriteHeight.dp
                                val radiusFraction = (preferences.favoritesInfo shr HomeDesign.SHIFT_RADIUS and HomeDesign.FIELD_7_MASK) / 100f / 2f
                                val cornerDp = (minOf(design.favoriteWidth, design.favoriteHeight) * radiusFraction).dp
                                val bmp = remember(item.url, design.favoriteIconDisabled) {
                                    if (design.favoriteIconDisabled) null
                                    else {
                                        val w = with(density) { tileW.roundToPx() }
                                        val h = with(density) { tileH.roundToPx() }
                                        val r = with(density) { cornerDp.roundToPx() }
                                        HomeFavoriteIcons.load(context, item.url, w, h, r)
                                    }
                                }
                                Column(
                                    modifier = Modifier
                                        .padding(vertical = 8.dp)
                                        .clickable {
                                            editingTarget = item
                                            editTitle = item.title.orEmpty()
                                            editUrl = item.url
                                            pickedIcon = null
                                            scope.launch { pagerState.animateScrollToPage(1) }
                                        }
                                        .pointerInput(item.id) {
                                            detectHorizontalDragGestures(
                                                onDragEnd = {
                                                    dragX = 0f
                                                    val ids = favorites.map { it.id }
                                                    GeneratedDocumentState.mark(GeneratedDocumentState.HOME_CONTENT)
                                                    scope.launch(Dispatchers.IO) { repository.reorder(ids) }
                                                },
                                                onDragCancel = { dragX = 0f },
                                                onHorizontalDrag = { change, delta ->
                                                    change.consume()
                                                    dragX += delta
                                                    val cur = favorites.indexOfFirst { it.id == item.id }
                                                    if (dragX > 64f && cur in 0 until favorites.lastIndex) {
                                                        favorites.add(cur + 1, favorites.removeAt(cur))
                                                        dragX = 0f
                                                    } else if (dragX < -64f && cur > 0) {
                                                        favorites.add(cur - 1, favorites.removeAt(cur))
                                                        dragX = 0f
                                                    }
                                                },
                                            )
                                        },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Box {
                                        Box(
                                            modifier = Modifier
                                                .size(tileW, tileH)
                                                .clip(RoundedCornerShape(cornerDp))
                                                .then(
                                                    if (bmp == null && !design.favoriteColorDisabled) {
                                                        Modifier.background(Color(HomeDesign.favoriteColorInt(item.url)))
                                                    } else Modifier,
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (bmp != null) {
                                                Image(bitmap = bmp.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize())
                                            } else {
                                                val name = item.title.orEmpty()
                                                val letter = if (name.isNotEmpty()) String(Character.toChars(name.codePointAt(0))) else ""
                                                BasicText(
                                                    text = letter,
                                                    style = ViaTheme.typography.toolbarTitle.copy(
                                                        color = if (design.favoriteColorDisabled) ViaTheme.colors.primaryText else Color.White,
                                                    ),
                                                )
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xAA000000))
                                                .clickable {
                                                    val removed = favorites.removeAt(index)
                                                    GeneratedDocumentState.mark(GeneratedDocumentState.HOME_CONTENT)
                                                    applicationIoScope.launch { repository.deleteById(removed.id) }
                                                    toast.show(
                                                        text = resources.getString(R.string.home_favorite_deleted),
                                                        actionText = resources.getString(R.string.undo),
                                                        action = {
                                                            applicationIoScope.launch {
                                                                val id = repository.restore(removed)
                                                                if (id > 0) {
                                                                    GeneratedDocumentState.mark(GeneratedDocumentState.HOME_CONTENT)
                                                                    withContext(Dispatchers.Main) {
                                                                        if (favorites.none { it.id == id }) {
                                                                            favorites.add(index.coerceAtMost(favorites.size), removed.copy(id = id))
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        },
                                                    )
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            ViaSkinIcon(R.drawable.close, null, tint = Color.White, modifier = Modifier.size(12.dp))
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    BasicText(
                                        text = item.title.orEmpty(),
                                        style = ViaTheme.typography.menuLabel.copy(color = ViaTheme.colors.primaryText, textAlign = TextAlign.Center),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.width(tileW + 8.dp),
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ViaToolbarIconAction(
                                iconRes = R.drawable.chevron_left,
                                contentDescription = stringResource(R.string.navigation_up),
                                onClick = { scope.launch { pagerState.animateScrollToPage(0) } },
                                modifier = Modifier.height(44.dp),
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            ViaTextButton(
                                text = stringResource(R.string.done),
                                onClick = {
                                    val target = editingTarget ?: return@ViaTextButton
                                    val name = editTitle
                                    val u = editUrl.trim()
                                    if (name.isEmpty()) {
                                        toast.show(resources.getString(R.string.is_required, resources.getString(R.string.hint_title)))
                                        return@ViaTextButton
                                    }
                                    if (u.isEmpty()) {
                                        toast.show(resources.getString(R.string.is_required, resources.getString(R.string.hint_url)))
                                        return@ViaTextButton
                                    }
                                    val updated = target.copy(title = name, url = UrlResolver.normalizeInput(u, preferences.searchUrl) ?: u)
                                    val iconPath = pickedIcon
                                    scope.launch {
                                        val id = withContext(Dispatchers.IO) {
                                            val savedId = repository.save(updated)
                                            if (savedId > 0 && iconPath != null) {
                                                if (iconPath.isEmpty()) HomeFavoriteIcons.remove(context, updated.url)
                                                else HomeFavoriteIcons.adoptCache(context, iconPath, updated.url)
                                            }
                                            savedId
                                        }
                                        if (id > 0) {
                                            GeneratedDocumentState.mark(GeneratedDocumentState.HOME_CONTENT)
                                            val pos = favorites.indexOfFirst { it.id == target.id }
                                            if (pos >= 0) favorites[pos] = updated.copy(id = id)
                                            pagerState.animateScrollToPage(0)
                                        } else {
                                            toast.show(resources.getString(R.string.toast_operation_failed))
                                        }
                                    }
                                },
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        ViaTextField(value = editTitle, onValueChange = { editTitle = it }, hint = stringResource(R.string.hint_title), singleLine = true, modifier = Modifier.padding(bottom = 12.dp))
                        ViaTextField(value = editUrl, onValueChange = { editUrl = it }, hint = stringResource(R.string.hint_url), singleLine = true, modifier = Modifier.padding(bottom = 12.dp))
                        if (!design.favoriteIconDisabled) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ViaTextButton(text = stringResource(R.string.picture), onClick = { runCatching { picker.launch(null) } })
                                ViaTextButton(text = stringResource(R.string.action_reset), onClick = { pickedIcon = "" })
                            }
                        }
                    }
                }
            }
        }
    }
}
