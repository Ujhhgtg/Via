package dev.ujhhgtg.via.ui.screens.settings

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Typeface
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.Shell
import dev.ujhhgtg.via.common.GeneratedDocumentState
import dev.ujhhgtg.via.common.StagedFileTrash
import dev.ujhhgtg.via.common.applicationIoScope
import dev.ujhhgtg.via.data.BrowserPreferences
import dev.ujhhgtg.via.data.settings.FullScreenMode
import dev.ujhhgtg.via.data.settings.ToolbarLayoutMode
import dev.ujhhgtg.via.data.settings.UrlBoxMode
import dev.ujhhgtg.via.engine.Engines
import dev.ujhhgtg.via.fonts.FontEntry
import dev.ujhhgtg.via.fonts.FontRepository
import dev.ujhhgtg.via.reader.ReaderColorPalette
import dev.ujhhgtg.via.settings.TextZoomRepository
import dev.ujhhgtg.via.skins.SkinEntry
import dev.ujhhgtg.via.skins.SkinRepository
import dev.ujhhgtg.via.ui.behavior.BehaviorPreferences
import dev.ujhhgtg.via.ui.components.LocalViaToast
import dev.ujhhgtg.via.ui.components.ViaAlertDialog
import dev.ujhhgtg.via.ui.components.ViaDialogItem
import dev.ujhhgtg.via.ui.components.popupAnchor
import dev.ujhhgtg.via.ui.components.ViaInputDialog
import dev.ujhhgtg.via.ui.components.ViaInputFieldSpec
import dev.ujhhgtg.via.ui.components.ViaSettingsChoiceRow
import dev.ujhhgtg.via.ui.components.ViaSettingsHeading
import dev.ujhhgtg.via.ui.components.ViaSettingsRow
import dev.ujhhgtg.via.ui.components.ViaSettingsScaffold
import dev.ujhhgtg.via.ui.components.ViaSettingsToggleRow
import dev.ujhhgtg.via.ui.components.ViaSkinIcon
import dev.ujhhgtg.via.ui.components.ViaSlider
import dev.ujhhgtg.via.ui.components.ViaToolbarIconAction
import dev.ujhhgtg.via.ui.navigation.LocalNavResultStore
import dev.ujhhgtg.via.ui.navigation.LocalNavigator
import dev.ujhhgtg.via.ui.navigation.NavResultKey
import dev.ujhhgtg.via.ui.navigation.TextEditorTarget
import dev.ujhhgtg.via.ui.navigation.ViaRoute
import dev.ujhhgtg.via.ui.theme.LocalViaThemeState
import dev.ujhhgtg.via.ui.theme.ViaDimensions
import dev.ujhhgtg.via.ui.theme.ViaTheme
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.system.exitProcess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// --- Toolbar Settings + Preview ---

@Composable
fun ToolbarSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val preferences = remember(context) { BrowserPreferences(context) }
    val behavior = remember(preferences) { BehaviorPreferences(preferences) }

    var toolbarMode by remember { mutableStateOf(behavior.toolbarMode) }
    var fullScreenMode by remember { mutableStateOf(preferences.fullScreenMode) }
    var tabBarEnabled by remember { mutableStateOf(behavior.tabBarEnabled) }
    var urlBoxMode by remember { mutableStateOf(preferences.urlBoxMode) }
    var colorToolbars by remember { mutableStateOf(behavior.colorToolbars) }

    var dialog by remember { mutableStateOf<String?>(null) }

    val toolbarChoices = ToolbarLayoutMode.USER_CHOICES
    val modes = toolbarChoices.map { mode ->
        stringResource(
            when (mode) {
                ToolbarLayoutMode.TRADITIONAL -> R.string.ui_traditional
                ToolbarLayoutMode.SIMPLE_TOP -> R.string.ui_simple_top
                ToolbarLayoutMode.SIMPLE_BOTTOM -> R.string.ui_simple_bottom
                ToolbarLayoutMode.TWO_ROW_BOTTOM, ToolbarLayoutMode.CUSTOM_TAB -> R.string.two_row_toolbar
            },
        )
    }
    val fullScreenChoices = FullScreenMode.entries
    val fullscreenLabels = fullScreenChoices.map { mode ->
        stringResource(
            when (mode) {
                FullScreenMode.OFF -> R.string.fullscreen_0
                FullScreenMode.HIDE_TOOLBAR -> R.string.fullscreen_1
                FullScreenMode.HIDE_ALL -> R.string.fullscreen_2
            },
        )
    }
    val urlBoxChoices = UrlBoxMode.entries
    val urlLabels = urlBoxChoices.map { mode ->
        stringResource(
            when (mode) {
                UrlBoxMode.TITLE -> R.string.hint_title
                UrlBoxMode.URL -> R.string.hint_url
                UrlBoxMode.DOMAIN -> R.string.url_box_domain
            },
        )
    }

    ViaSettingsScaffold(title = stringResource(R.string.toolbars_settings), onBack = onBack) { bottomPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = bottomPadding) {
            item {
                ViaToolbarPreviewCard(
                    mode = toolbarMode,
                    showTabs = tabBarEnabled,
                    titleMode = urlBoxMode,
                )
            }
            item {
                ViaSettingsRow(
                    title = stringResource(R.string.ui_mode),
                    summary = modes[toolbarChoices.indexOf(toolbarMode).coerceAtLeast(0)],
                    onClick = { dialog = "mode" },
                )
            }
            item {
                ViaSettingsRow(
                    title = stringResource(R.string.fullscreen),
                    summary = fullscreenLabels[fullScreenChoices.indexOf(fullScreenMode).coerceAtLeast(0)],
                    onClick = { dialog = "fullscreen" },
                )
            }
            item {
                ViaSettingsToggleRow(
                    title = stringResource(R.string.enable_tab_bar),
                    checked = tabBarEnabled && toolbarMode.supportsTabBar,
                    onClick = {
                        val enable = !tabBarEnabled
                        if (enable && !toolbarMode.supportsTabBar) {
                            dialog = "tabbar_mode"
                        } else {
                            tabBarEnabled = enable
                            behavior.tabBarEnabled = enable
                        }
                    },
                )
            }
            item {
                ViaSettingsRow(
                    title = stringResource(R.string.url_box),
                    summary = urlLabels[urlBoxChoices.indexOf(urlBoxMode).coerceAtLeast(0)],
                    onClick = { dialog = "urlbox" },
                )
            }
            item {
                ViaSettingsToggleRow(
                    title = stringResource(R.string.color_mode),
                    summary = stringResource(R.string.color_mode_hint),
                    checked = colorToolbars,
                    onClick = {
                        colorToolbars = !colorToolbars
                        behavior.colorToolbars = colorToolbars
                    },
                )
            }
        }
    }

    when (dialog) {
        "mode" -> ViaAlertDialog(
            onDismissRequest = { dialog = null },
            title = stringResource(R.string.ui_mode),
            singleChoiceItems = modes,
            selectedSingleChoice = toolbarChoices.indexOf(toolbarMode).coerceAtLeast(0),
            onSingleChoiceSelect = { idx ->
                val chosen = toolbarChoices.getOrNull(idx) ?: return@ViaAlertDialog
                toolbarMode = chosen
                behavior.toolbarMode = chosen
            },
        )
        "tabbar_mode" -> ViaAlertDialog(
            onDismissRequest = { dialog = null },
            title = stringResource(R.string.ui_mode),
            message = stringResource(R.string.toast_enable_tab_bar),
            singleChoiceItems = listOf(stringResource(R.string.ui_simple_top), stringResource(R.string.ui_simple_bottom)),
            selectedSingleChoice = -1,
            onSingleChoiceSelect = { idx ->
                val chosen = if (idx == 0) ToolbarLayoutMode.SIMPLE_TOP else ToolbarLayoutMode.SIMPLE_BOTTOM
                toolbarMode = chosen
                tabBarEnabled = true
                behavior.toolbarMode = chosen
                behavior.tabBarEnabled = true
            },
        )
        "urlbox" -> ViaAlertDialog(
            onDismissRequest = { dialog = null },
            title = stringResource(R.string.url_box),
            singleChoiceItems = urlLabels,
            selectedSingleChoice = urlBoxChoices.indexOf(urlBoxMode).coerceAtLeast(0),
            onSingleChoiceSelect = { idx ->
                val chosen = urlBoxChoices.getOrNull(idx) ?: return@ViaAlertDialog
                urlBoxMode = chosen
                preferences.urlBoxMode = chosen
            },
        )
        "fullscreen" -> ViaAlertDialog(
            onDismissRequest = { dialog = null },
            title = stringResource(R.string.fullscreen),
            customContent = {
                val icons = mapOf(
                    FullScreenMode.OFF to R.drawable.toolbar_fullscreen_normal,
                    FullScreenMode.HIDE_TOOLBAR to R.drawable.toolbar_fullscreen_status,
                    FullScreenMode.HIDE_ALL to R.drawable.toolbar_fullscreen_all,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    fullScreenChoices.forEachIndexed { index, mode ->
                        val active = mode == fullScreenMode
                        val color = if (active) ViaTheme.colors.accent else ViaTheme.colors.primaryText
                        val iconTint = if (active) ViaTheme.colors.accent else ViaTheme.colors.subtle
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(4.dp)
                                .clip(RoundedCornerShape(ViaDimensions.CornerRadius))
                                .clickable {
                                    fullScreenMode = mode
                                    preferences.fullScreenMode = mode
                                    dialog = null
                                }
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            ToolbarFullscreenPreviewIcon(
                                resId = icons.getValue(mode),
                                tint = iconTint,
                                modifier = Modifier.size(width = 50.dp, height = 90.dp),
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            BasicText(
                                text = fullscreenLabels[index],
                                style = ViaTheme.typography.menuLabel.copy(
                                    color = color,
                                    fontFamily = FontFamily.Default,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun ToolbarFullscreenPreviewIcon(
    resId: Int,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val drawable = remember(context, resId) {
        ContextCompat.getDrawable(context, resId)?.mutate()
    } ?: return
    Canvas(modifier = modifier) {
        val width = size.width.roundToInt()
        val height = size.height.roundToInt()
        if (width <= 0 || height <= 0) return@Canvas
        drawable.setBounds(0, 0, width, height)
        drawable.colorFilter = PorterDuffColorFilter(tint.toArgb(), PorterDuff.Mode.SRC_ATOP)
        drawIntoCanvas { canvas -> drawable.draw(canvas.nativeCanvas) }
    }
}

@Composable
private fun ViaToolbarPreviewCard(
    mode: ToolbarLayoutMode,
    showTabs: Boolean,
    titleMode: UrlBoxMode,
) {
    val radius = ViaDimensions.CornerRadius
    val topPageRadius = if (mode == ToolbarLayoutMode.SIMPLE_BOTTOM || mode == ToolbarLayoutMode.TWO_ROW_BOTTOM) radius else 0.dp
    val bottomPageRadius = if (mode == ToolbarLayoutMode.SIMPLE_TOP) radius else 0.dp
    val pageShape = RoundedCornerShape(
        topStart = topPageRadius,
        topEnd = topPageRadius,
        bottomStart = bottomPageRadius,
        bottomEnd = bottomPageRadius,
    )
    val surfaceShape = RoundedCornerShape(radius)
    val addressText = when (titleMode) {
        UrlBoxMode.TITLE -> stringResource(R.string.action_webpage)
        UrlBoxMode.URL -> "https://example.com/"
        UrlBoxMode.DOMAIN -> "example.com"
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(300.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .scale(0.8f)
                .clip(surfaceShape)
                .border(2.dp, ViaTheme.colors.controlStroke, surfaceShape),
        ) {
            when (mode) {
                ToolbarLayoutMode.TRADITIONAL -> {
                    PreviewAddressRow(addressText, mode = ToolbarLayoutMode.TRADITIONAL)
                    Box(modifier = Modifier.fillMaxWidth().weight(1f).background(Color(0x18808080), pageShape))
                    PreviewNavRow(embeddedAddress = null, mode = ToolbarLayoutMode.TRADITIONAL)
                }
                ToolbarLayoutMode.SIMPLE_TOP -> {
                    PreviewNavRow(embeddedAddress = addressText, mode = ToolbarLayoutMode.SIMPLE_TOP)
                    if (showTabs) PreviewTabStripRow()
                    Box(modifier = Modifier.fillMaxWidth().weight(1f).background(Color(0x18808080), pageShape))
                }
                ToolbarLayoutMode.SIMPLE_BOTTOM -> {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f).background(Color(0x18808080), pageShape))
                    if (showTabs) PreviewTabStripRow()
                    PreviewNavRow(embeddedAddress = addressText, mode = ToolbarLayoutMode.SIMPLE_BOTTOM)
                }
                ToolbarLayoutMode.TWO_ROW_BOTTOM, ToolbarLayoutMode.CUSTOM_TAB -> {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f).background(Color(0x18808080), pageShape))
                    PreviewAddressRow(addressText, mode = ToolbarLayoutMode.TWO_ROW_BOTTOM)
                    PreviewNavRow(embeddedAddress = null, mode = ToolbarLayoutMode.TWO_ROW_BOTTOM)
                }
            }
        }
    }
}

@Composable
private fun PreviewAddressRow(text: String, mode: ToolbarLayoutMode) {
    val pillBg = ViaTheme.colors.pillBackground
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val contentHorizPad = when (mode) {
        ToolbarLayoutMode.TRADITIONAL -> 12.dp
        ToolbarLayoutMode.TWO_ROW_BOTTOM -> 16.dp
        else -> 0.dp
    }
    val pillModifier = if (mode != ToolbarLayoutMode.TRADITIONAL) {
        val pillHorizInset = if (mode == ToolbarLayoutMode.TWO_ROW_BOTTOM) 16.dp else 4.dp
        val pillVertInset = 4.dp
        Modifier.drawBehind {
            val h = pillHorizInset.toPx()
            val v = pillVertInset.toPx()
            val r = ViaDimensions.CornerRadius.toPx()
            drawRoundRect(
                color = pillBg,
                topLeft = Offset(h, v),
                size = Size((size.width - h * 2f).coerceAtLeast(0f), (size.height - v * 2f).coerceAtLeast(0f)),
                cornerRadius = CornerRadius(r, r),
            )
        }
    } else Modifier

    var overflows by remember(text) { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .then(pillModifier)
            .padding(horizontal = contentHorizPad),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            ViaSkinIcon(R.drawable.search, null, tint = ViaTheme.colors.subtle, modifier = Modifier.size(22.dp))
        }
        BasicText(
            text = text,
            style = ViaTheme.typography.rowTitle.copy(color = ViaTheme.colors.primaryText, fontSize = 16.sp),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            onTextLayout = { overflows = it.hasVisualOverflow },
            modifier = Modifier
                .weight(1f)
                .then(
                    if (overflows) {
                        Modifier
                            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                            .drawWithContent {
                                drawContent()
                                val fadePx = 24.dp.toPx().coerceAtMost(size.width)
                                if (fadePx > 0f) {
                                    val brush = if (rtl) {
                                        Brush.horizontalGradient(
                                            colors = listOf(Color.Transparent, Color.Black),
                                            startX = 0f,
                                            endX = fadePx,
                                        )
                                    } else {
                                        Brush.horizontalGradient(
                                            colors = listOf(Color.Black, Color.Transparent),
                                            startX = size.width - fadePx,
                                            endX = size.width,
                                        )
                                    }
                                    drawRect(
                                        brush = brush,
                                        topLeft = Offset(if (rtl) 0f else size.width - fadePx, 0f),
                                        size = Size(fadePx, size.height),
                                        blendMode = BlendMode.DstIn,
                                    )
                                }
                            }
                    } else Modifier,
                ),
        )
        Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            ViaSkinIcon(R.drawable.reload, null, tint = ViaTheme.colors.subtle, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun PreviewNavRow(embeddedAddress: String?, mode: ToolbarLayoutMode) {
    val density = LocalDensity.current
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
    ) {
        val widthDp = maxWidth.value.roundToInt()
        val unit = if (widthDp < 420) widthDp / 7 else if (widthDp > 900) 72 else 60
        val units = if (unit <= 0) 6 else widthDp / unit
        val showArrows = embeddedAddress == null || units > 8
        val addressWeight = (units - 3 - if (showArrows) 2 else 0).coerceAtLeast(3).toFloat()

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (embeddedAddress != null) {
                Box(
                    modifier = Modifier
                        .weight(addressWeight)
                        .fillMaxHeight()
                        .padding(start = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    PreviewAddressRow(embeddedAddress, mode = mode)
                }
            }
            if (showArrows) {
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    ViaSkinIcon(R.drawable.chevron_left, null, tint = ViaTheme.colors.subtle, modifier = Modifier.size(22.dp))
                }
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    ViaSkinIcon(R.drawable.chevron_right, null, tint = ViaTheme.colors.subtle, modifier = Modifier.size(22.dp))
                }
            }
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                ViaSkinIcon(R.drawable.house, null, tint = ViaTheme.colors.subtle, modifier = Modifier.size(22.dp))
            }
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                ViaSkinIcon(R.drawable.tab_square, null, tint = ViaTheme.colors.subtle, modifier = Modifier.size(22.dp))
                BasicText(
                    text = "1",
                    style = ViaTheme.typography.menuLabel.copy(
                        fontSize = with(density) { 11.dp.toSp() },
                        fontFamily = FontFamily.Default,
                        color = ViaTheme.colors.subtle,
                        fontWeight = FontWeight.Bold,
                    ),
                    modifier = Modifier.padding(bottom = 1.dp),
                )
            }
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                ViaSkinIcon(R.drawable.menu, null, tint = ViaTheme.colors.subtle, modifier = Modifier.size(22.dp))
            }
        }
    }
}

@Composable
private fun PreviewTabStripRow() {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp),
    ) {
        val widthDp = maxWidth.value.roundToInt()
        val unit = if (widthDp < 420) widthDp / 7 else if (widthDp > 900) 72 else 60
        val units = if (unit <= 0) 6 else widthDp / unit
        val firstWeight = maxOf(3, (units - 1) / 2 - 1).toFloat()
        val sharedWeight = maxOf(units - firstWeight - 1f, 1f)

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(sharedWeight)
                    .fillMaxHeight(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.width(48.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    ViaSkinIcon(R.drawable.globe, null, tint = ViaTheme.colors.subtle, modifier = Modifier.size(22.dp))
                }
                BasicText(
                    text = stringResource(R.string.action_webpage),
                    style = ViaTheme.typography.rowTitle.copy(color = ViaTheme.colors.primaryText),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box(modifier = Modifier.width(48.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    ViaSkinIcon(R.drawable.close, null, tint = ViaTheme.colors.subtle, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(modifier = Modifier.weight(sharedWeight))
            Box(modifier = Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                ViaSkinIcon(R.drawable.plus, null, tint = ViaTheme.colors.subtle, modifier = Modifier.size(22.dp))
            }
        }
    }
}

// --- Night Mode Settings ---

@Composable
fun NightModeSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val preferences = remember(context) {
        BrowserPreferences(context).also(GeneratedDocumentState::initialize)
    }
    var forceDark by remember { mutableStateOf(preferences.forceDarkPages) }
    var disableDimming by remember { mutableStateOf(preferences.disableHomeBackgroundDimming) }
    var showFilterDialog by remember { mutableStateOf(false) }
    val supportsAlgorithmic = remember { Engines.backend.capabilities.algorithmicDarkening }

    ViaSettingsScaffold(title = stringResource(R.string.action_night), onBack = onBack) { bottomPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = bottomPadding) {
            item {
                ViaSettingsRow(
                    title = stringResource(R.string.night_filter_for_web_contents),
                    onClick = { showFilterDialog = true },
                )
            }
            if (supportsAlgorithmic) {
                item {
                    ViaSettingsToggleRow(
                        title = stringResource(R.string.force_dark_mode_for_web_contents),
                        summary = stringResource(R.string.force_dark_mode_for_web_contents_description),
                        checked = forceDark,
                        onClick = {
                            forceDark = !forceDark
                            preferences.forceDarkPages = forceDark
                            GeneratedDocumentState.mark(GeneratedDocumentState.PAGE_SETTINGS)
                        },
                    )
                }
            }
            item {
                ViaSettingsToggleRow(
                    title = stringResource(R.string.disable_home_background_dimming),
                    summary = stringResource(R.string.disable_home_background_dimming_description),
                    checked = disableDimming,
                    onClick = {
                        disableDimming = !disableDimming
                        preferences.disableHomeBackgroundDimming = disableDimming
                        GeneratedDocumentState.mark(GeneratedDocumentState.HOME_STYLE or GeneratedDocumentState.PAGE_SETTINGS)
                    },
                )
            }
        }
    }

    if (showFilterDialog) {
        var filterAlpha by remember { mutableFloatStateOf(preferences.nightFilter.toFloat()) }
        val previewRes = if (LocalConfiguration.current.locales[0].country.equals("CN", true)) {
            R.string.night_filter_preview_china
        } else {
            R.string.night_filter_preview
        }
        val previewSize = 14.sp

        ViaAlertDialog(
            onDismissRequest = { showFilterDialog = false },
            customContent = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp, vertical = 16.dp)
                            .clip(RoundedCornerShape(ViaDimensions.CornerRadius))
                            .background(Color.Black.copy(alpha = (filterAlpha / 255f).coerceIn(0f, 1f)))
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = stringResource(previewRes),
                            style = ViaTheme.typography.rowTitle.copy(
                                fontSize = previewSize,
                                color = ViaTheme.colors.primaryText,
                                textAlign = TextAlign.Center,
                            ),
                        )
                    }
                    ViaSlider(
                        value = filterAlpha,
                        onValueChange = { filterAlpha = it },
                        valueRange = 0f..154f,
                        onValueChangeFinished = {
                            preferences.nightFilter = filterAlpha.roundToInt()
                            GeneratedDocumentState.mark(GeneratedDocumentState.PAGE_SETTINGS)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            },
        )
    }
}

// --- Reader Settings + Shared Palette & Text Size Sample ---

@Composable
fun ViaReaderColorPalette(
    selectedColor: Int,
    onColorSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = ViaTheme.isDark
    val accent = ViaTheme.colors.accent
    val stroke = ViaTheme.colors.controlStroke

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ReaderColorPalette.colors.forEach { rawColor ->
            val displayColor = remember(rawColor, isDark) {
                if (rawColor == 0) Color.Transparent
                else if (isDark) {
                    val r = ((rawColor shr 16 and 255) * 0.3f).toInt()
                    val g = ((rawColor shr 8 and 255) * 0.3f).toInt()
                    val b = ((rawColor and 255) * 0.3f).toInt()
                    Color(r, g, b)
                } else Color(rawColor)
            }
            val selected = rawColor == selectedColor
            val shape = RoundedCornerShape(ViaDimensions.CornerRadius)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp)
                    .height(42.dp)
                    .clip(shape)
                    .background(displayColor, shape)
                    .border(2.dp, if (selected) accent else stroke, shape)
                    .clickable { onColorSelected(rawColor) },
            )
        }
    }
}

@Composable
fun ViaTextSizeSample(
    title: String,
    format: String,
    sample: String,
    value: Int,
    minimum: Int,
    maximum: Int,
    step: Int,
    baseline: Int,
    onValueCommitted: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var current by remember(value) { mutableIntStateOf(value) }
    val stepCount = ((maximum - minimum) / step - 1).coerceAtLeast(0)
    val sampleSp = if (baseline > 0) (14f * current / baseline).sp else current.sp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 20.dp),
    ) {
        BasicText(
            text = title,
            style = ViaTheme.typography.rowTitle.copy(color = ViaTheme.colors.primaryText),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                text = String.format(Locale.ROOT, format, current),
                style = ViaTheme.typography.rowTitle.copy(
                    color = ViaTheme.colors.secondaryText,
                    textAlign = TextAlign.Center,
                ),
                modifier = Modifier.widthIn(min = 40.dp),
            )
            ViaSlider(
                value = current.toFloat(),
                onValueChange = { raw ->
                    val snapped = minimum + ((raw - minimum) / step).roundToInt() * step
                    current = snapped.coerceIn(minimum, maximum)
                },
                valueRange = minimum.toFloat()..maximum.toFloat(),
                steps = stepCount,
                onValueChangeFinished = { onValueCommitted(current) },
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 36.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(ViaTheme.colors.controlStroke)
                .padding(16.dp),
        ) {
            BasicText(
                text = sample,
                style = ViaTheme.typography.rowTitle.copy(
                    fontSize = sampleSp,
                    color = ViaTheme.colors.primaryText,
                ),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun ReaderSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val resultStore = LocalNavResultStore.current
    val preferences = remember(context) {
        BrowserPreferences(context).also(GeneratedDocumentState::initialize)
    }

    var confirmation by remember { mutableStateOf(preferences.readerConfirmation) }
    var themeColor by remember { mutableIntStateOf(preferences.readerThemeColor) }
    var textSize by remember { mutableIntStateOf(preferences.readerTextSize) }

    resultStore.Collect(NavResultKey.TextEdited(TextEditorTarget.READER_SETTINGS_CSS)) { css ->
        preferences.readerCustomCss = css
        GeneratedDocumentState.mark(GeneratedDocumentState.BLANK_AND_PAGE_STATE)
    }

    val sampleText = stringResource(
        if (LocalConfiguration.current.locales[0].country == "CN") R.string.night_filter_preview_china
        else R.string.night_filter_preview,
    )
    val cssTitle = stringResource(R.string.custom_reader_css)

    ViaSettingsScaffold(title = stringResource(R.string.reader_mode), onBack = onBack) { bottomPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = bottomPadding) {
            item {
                ViaSettingsToggleRow(
                    title = stringResource(R.string.require_confirmation_to_enable_reader_mode),
                    summary = stringResource(
                        if (confirmation) R.string.require_confirmation_to_enable_reader_mode_description_enabled
                        else R.string.require_confirmation_to_enable_reader_mode_description_disabled,
                    ),
                    checked = confirmation,
                    onClick = {
                        confirmation = !confirmation
                        preferences.readerConfirmation = confirmation
                    },
                )
            }
            item { ViaSettingsHeading(stringResource(R.string.appearance)) }
            item {
                ViaReaderColorPalette(
                    selectedColor = themeColor,
                    onColorSelected = {
                        themeColor = it
                        preferences.readerThemeColor = it
                        GeneratedDocumentState.mark(GeneratedDocumentState.BLANK_AND_PAGE_STATE)
                    },
                )
            }
            item {
                ViaTextSizeSample(
                    title = stringResource(R.string.size),
                    format = "%dpx",
                    sample = sampleText,
                    value = textSize,
                    minimum = 10,
                    maximum = 30,
                    step = 1,
                    baseline = 17,
                    onValueCommitted = {
                        textSize = it
                        preferences.readerTextSize = it
                        GeneratedDocumentState.mark(GeneratedDocumentState.BLANK_AND_PAGE_STATE)
                    },
                )
            }
            item {
                ViaSettingsRow(
                    title = cssTitle,
                    onClick = {
                        navigator.push(
                            ViaRoute.TextEditor(
                                title = cssTitle,
                                initialText = preferences.readerCustomCss.orEmpty(),
                                target = TextEditorTarget.READER_SETTINGS_CSS,
                                hint = cssTitle,
                                monospace = true,
                            ),
                        )
                    },
                )
            }
        }
    }
}

// --- Web Text Size Settings ---

@Composable
fun WebTextSizeSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repository = remember(context) { TextZoomRepository(context) }
    var globalZoom by remember { mutableIntStateOf(repository.global) }
    var forceZoom by remember { mutableStateOf(repository.forceZoom) }
    var exceptions by remember { mutableStateOf(repository.exceptions()) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingException by remember { mutableStateOf<Triple<String, Int, Boolean>?>(null) }

    val sampleText = stringResource(
        if (LocalConfiguration.current.locales[0].country == "CN") R.string.night_filter_preview_china
        else R.string.night_filter_preview,
    )
    val supportsPerPage = remember { Engines.backend.capabilities.perPageTextZoom }

    ViaSettingsScaffold(title = stringResource(R.string.size), onBack = onBack) { bottomPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = bottomPadding) {
            item {
                ViaTextSizeSample(
                    title = stringResource(R.string.size),
                    format = "%d%%",
                    sample = sampleText,
                    value = globalZoom,
                    minimum = 50,
                    maximum = 200,
                    step = 5,
                    baseline = 100,
                    onValueCommitted = {
                        globalZoom = it
                        repository.global = it
                    },
                )
            }
            item {
                ViaSettingsToggleRow(
                    title = stringResource(R.string.force_enable_zoom),
                    checked = forceZoom,
                    onClick = {
                        forceZoom = !forceZoom
                        repository.forceZoom = forceZoom
                    },
                )
            }
            if (supportsPerPage) {
                item {
                    ViaAddExceptionRow(
                        title = stringResource(R.string.add_site_exception),
                        onClick = { showAddDialog = true },
                    )
                }
                if (exceptions.isNotEmpty()) {
                    item { ViaSettingsHeading(stringResource(R.string.exception)) }
                    val sorted = exceptions.keys.sortedWith(TextZoomRepository.domainOrder)
                    items(sorted, key = { it }) { domain ->
                        val pct = exceptions.getValue(domain)
                        ViaSettingsRow(
                            title = domain,
                            summary = String.format(Locale.ROOT, "%d%%", pct),
                            onClick = { editingException = Triple(domain, pct, true) },
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        ViaInputDialog(
            onDismissRequest = { showAddDialog = false },
            title = stringResource(R.string.add_site_exception),
            message = stringResource(R.string.text_size_site_exception_add),
            fields = listOf(ViaInputFieldSpec(initialText = "", hint = "www.example.com", lines = 1)),
            positiveText = stringResource(android.R.string.ok),
            negativeText = stringResource(android.R.string.cancel),
            onConfirm = { values ->
                val raw = values.firstOrNull().orEmpty()
                if (raw.isNotEmpty()) {
                    editingException = Triple(repository.encodeExceptionInput(raw), repository.global, false)
                }
            },
        )
    }

    editingException?.let { (domain, initialPct, existing) ->
        var pct by remember(domain, initialPct) { mutableIntStateOf(initialPct.coerceIn(50, 200)) }
        ViaAlertDialog(
            onDismissRequest = { editingException = null },
            title = domain,
            positiveText = stringResource(android.R.string.ok),
            negativeText = stringResource(android.R.string.cancel),
            neutralText = if (existing) stringResource(R.string.action_delete) else null,
            onPositiveClick = { _, _ ->
                repository.saveException(domain, pct)
                exceptions = repository.exceptions()
            },
            onNeutralClick = {
                repository.deleteException(domain)
                exceptions = repository.exceptions()
            },
            customContent = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 76.dp)
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = sampleText,
                            style = ViaTheme.typography.rowTitle.copy(
                                fontSize = (14f * pct / 100f).sp,
                                color = ViaTheme.colors.primaryText,
                                textAlign = TextAlign.Center,
                            ),
                        )
                    }
                    BasicText(
                        text = "$pct%",
                        style = ViaTheme.typography.rowSummary.copy(color = ViaTheme.colors.secondaryText),
                    )
                    ViaSlider(
                        value = pct.toFloat(),
                        onValueChange = { raw ->
                            pct = (50 + ((raw - 50) / 5f).roundToInt() * 5).coerceIn(50, 200)
                        },
                        valueRange = 50f..200f,
                        steps = 29,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
        )
    }
}

@Composable
fun ViaAddExceptionRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ViaSkinIcon(
            resId = R.drawable.plus,
            contentDescription = null,
            tint = ViaTheme.colors.primaryText,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(18.dp))
        BasicText(
            text = title,
            style = ViaTheme.typography.rowTitle.copy(color = ViaTheme.colors.primaryText),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// --- Font Settings ---

@Composable
fun FontSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val toast = LocalViaToast.current
    val themeState = LocalViaThemeState.current
    val scope = rememberCoroutineScope()
    val preferences = remember(context) { BrowserPreferences(context) }
    val repository = remember(preferences) { FontRepository(preferences.fontDirectory) }

    val fonts = remember { mutableStateListOf<FontEntry>() }
    var selected by remember { mutableStateOf(preferences.uiFont) }
    val invalidFonts = remember { mutableStateListOf<String>() }
    val previews = remember { mutableMapOf<String, FontFamily>() }
    var actionTarget by remember { mutableStateOf<FontEntry?>(null) }
    var renameTarget by remember { mutableStateOf<FontEntry?>(null) }

    fun reload() {
        scope.launch {
            val loaded = withContext(Dispatchers.IO) { repository.list() }
            selected = preferences.uiFont
            fonts.clear()
            fonts.addAll(loaded)
        }
    }

    LaunchedEffect(Unit) { reload() }

    fun previewFamily(font: FontEntry): FontFamily {
        if (font.name.isEmpty() || font.path in invalidFonts) return FontFamily.Default
        previews[font.path]?.let { return it }
        val tf = runCatching { Typeface.createFromFile(font.path) }.getOrNull()
        if (tf == null) {
            if (font.path !in invalidFonts) invalidFonts.add(font.path)
            return FontFamily.Default
        }
        return FontFamily(tf).also { previews[font.path] = it }
    }

    fun selectFont(font: FontEntry) {
        if (font.name == selected || (font.name.isNotEmpty() && font.path in invalidFonts)) return
        selected = font.name
        preferences.uiFont = selected
        themeState?.refresh(context)
    }

    val openDocContract = remember {
        object : ActivityResultContracts.OpenDocument() {
            override fun createIntent(context: Context, input: Array<String>): Intent =
                super.createIntent(context, input).putExtra(
                    DocumentsContract.EXTRA_INITIAL_URI,
                    "content://com.android.externalstorage.documents/document/primary:Download".toUri(),
                )
        }
    }
    val importer = rememberLauncherForActivityResult(openDocContract) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val appCtx = context.applicationContext
        scope.launch {
            val result = withContext(Dispatchers.IO) { repository.importFont(appCtx.contentResolver, uri) }
            val font = result.font
            if (font == null) {
                toast.show(resources.getString(R.string.unable_to_add_font, result.error))
            } else {
                invalidFonts.remove(font.path)
                previews.remove(font.path)
                reload()
            }
        }
    }

    var actionAnchor by remember { mutableStateOf(IntOffset.Zero) }

    ViaSettingsScaffold(
        title = stringResource(R.string.font),
        onBack = onBack,
        toolbarActions = {
            ViaToolbarIconAction(
                iconRes = R.drawable.plus,
                contentDescription = stringResource(R.string.action_new),
                onClick = {
                    try {
                        importer.launch(arrayOf("font/ttf", "font/otf", "font/woff", "font/woff2"))
                    } catch (_: ActivityNotFoundException) {
                        toast.show(resources.getString(R.string.toast_operation_failed))
                    }
                },
            )
        },
    ) { bottomPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = bottomPadding) {
            items(fonts, key = { it.path.ifEmpty { "__default__" } }) { font ->
                val family = previewFamily(font)
                val invalid = font.name.isNotEmpty() && font.path in invalidFonts
                var rowAnchor by remember { mutableStateOf(IntOffset.Zero) }
                ViaSettingsChoiceRow(
                    title = font.name.ifEmpty { stringResource(R.string.default_set) },
                    checked = font.name == selected,
                    titleFontFamily = family,
                    titleAlpha = if (invalid) 0.5f else 1f,
                    onClick = { selectFont(font) },
                    onLongClick = if (font.name.isNotEmpty()) {
                        {
                            actionAnchor = rowAnchor
                            actionTarget = font
                        }
                    } else null,
                    modifier = Modifier.onGloballyPositioned { rowAnchor = it.popupAnchor() },
                )
            }
        }
    }

    actionTarget?.let { font ->
        val invalid = font.name.isNotEmpty() && font.path in invalidFonts
        val opts = buildList {
            if (!invalid) add(ViaDialogItem(1, stringResource(R.string.action_edit)))
            add(ViaDialogItem(2, stringResource(R.string.action_delete)))
        }
        ViaAlertDialog(
            onDismissRequest = { actionTarget = null },
            anchoredAt = actionAnchor,
            items = opts,
            onItemClick = { idx ->
                if (opts[idx].id == 1) renameTarget = font
                else {
                    val wasSelected = font.name == selected
                    val oldIndex = fonts.indexOf(font)
                    val staged = repository.stageDelete(font.name)
                    if (!staged.isEmpty) {
                        fonts.remove(font)
                        if (wasSelected && fonts.isNotEmpty()) selectFont(fonts[0])
                        toast.show(
                            text = resources.getString(R.string.font_deleted),
                            actionText = resources.getString(R.string.undo),
                            onCancel = { applicationIoScope.launch { StagedFileTrash.commitDelete(staged) } },
                            action = {
                                applicationIoScope.launch {
                                    val restoredFile = StagedFileTrash.restore(staged).firstOrNull() ?: return@launch
                                    val restoredEntry = FontEntry(restoredFile.absolutePath)
                                    withContext(Dispatchers.Main) {
                                        if (fonts.none { it.name == restoredEntry.name }) {
                                            fonts.add(oldIndex.coerceIn(1, fonts.size), restoredEntry)
                                        }
                                        if (wasSelected) {
                                            selected = restoredEntry.name
                                            preferences.uiFont = restoredEntry.name
                                            themeState?.refresh(context)
                                        }
                                    }
                                }
                            },
                        )
                    }
                }
            },
        )
    }

    renameTarget?.let { font ->
        val dot = font.name.lastIndexOf('.')
        val stem = if (dot > 0) font.name.substring(0, dot) else font.name
        val suffix = if (dot > 0) font.name.substring(dot + 1) else ""
        ViaInputDialog(
            onDismissRequest = { renameTarget = null },
            title = stringResource(R.string.rename),
            fields = listOf(ViaInputFieldSpec(initialText = stem, hint = stem, lines = 1)),
            positiveText = stringResource(android.R.string.ok),
            negativeText = stringResource(android.R.string.cancel),
            onConfirm = { values ->
                val name = values.firstOrNull().orEmpty()
                if (name.isNotEmpty() && !name.equals(stem, ignoreCase = true)) {
                    val replacement = repository.rename(font.name, name + if (suffix.isEmpty()) "" else ".$suffix")
                    if (replacement != null) {
                        val idx = fonts.indexOf(font)
                        if (idx >= 0) fonts[idx] = replacement
                        if (selected == font.name) selectFont(replacement)
                    }
                }
            },
        )
    }
}

// --- Skin Settings ---

@Composable
fun SkinSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val toast = LocalViaToast.current
    val scope = rememberCoroutineScope()
    val preferences = remember(context) { BrowserPreferences(context) }
    val repository = remember(context) { SkinRepository(context) }

    val defaultTitle = stringResource(R.string.default_set)
    val skins = remember {
        mutableStateListOf<SkinEntry>().apply {
            add(SkinEntry("", defaultTitle))
            addAll(repository.list())
        }
    }
    var selected by remember { mutableStateOf(preferences.skin) }
    var showRestartDialog by remember { mutableStateOf(false) }
    var screenActive by remember { mutableStateOf(true) }
    DisposableEffect(Unit) { onDispose { screenActive = false } }

    fun selectSkin(name: String) {
        selected = name
        preferences.skin = name
        showRestartDialog = true
    }

    fun deleteSkin(skin: SkinEntry) {
        val wasSelected = selected == skin.name
        val oldIndex = skins.indexOf(skin)
        val staged = repository.stageDelete(skin.name)
        if (staged.isEmpty) return
        skins.remove(skin)
        if (wasSelected) {
            selected = ""
            preferences.skin = ""
        }
        toast.show(
            text = resources.getString(R.string.skin_deleted),
            actionText = resources.getString(R.string.undo),
            onCancel = {
                applicationIoScope.launch { StagedFileTrash.commitDelete(staged) }
                if (wasSelected && screenActive) showRestartDialog = true
            },
            action = {
                applicationIoScope.launch {
                    val restoredDir = StagedFileTrash.restore(staged).firstOrNull() ?: return@launch
                    val restoredEntry = SkinEntry(restoredDir.name, restoredDir.name, restoredDir.lastModified())
                    withContext(Dispatchers.Main) {
                        if (skins.none { it.name == restoredEntry.name }) {
                            skins.add(oldIndex.coerceIn(1, skins.size), restoredEntry)
                        }
                        if (wasSelected) {
                            selected = restoredEntry.name
                            preferences.skin = restoredEntry.name
                        }
                    }
                }
            },
        )
    }

    val openDocContract = remember {
        object : ActivityResultContracts.OpenDocument() {
            override fun createIntent(context: Context, input: Array<String>): Intent =
                super.createIntent(context, input).putExtra(
                    DocumentsContract.EXTRA_INITIAL_URI,
                    "content://com.android.externalstorage.documents/document/primary:Download".toUri(),
                )
        }
    }
    val importer = rememberLauncherForActivityResult(openDocContract) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val skin = withContext(Dispatchers.IO) { runCatching { repository.importSkin(uri) }.getOrNull() }
            if (skin == null) {
                toast.show(resources.getString(R.string.load_skin_failed))
            } else {
                val idx = skins.indexOfFirst { it.name == skin.name }
                if (idx > 0) skins[idx] = skin else skins.add(1, skin)
            }
        }
    }

    ViaSettingsScaffold(
        title = stringResource(R.string.skins),
        onBack = onBack,
        toolbarActions = {
            ViaToolbarIconAction(
                iconRes = R.drawable.plus,
                contentDescription = stringResource(R.string.load_skin),
                onClick = {
                    try {
                        importer.launch(arrayOf("application/zip"))
                    } catch (_: ActivityNotFoundException) {
                        toast.show(resources.getString(R.string.toast_operation_failed))
                    }
                },
            )
        },
    ) { bottomPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = bottomPadding) {
            items(skins, key = { it.name }) { skin ->
                ViaSettingsChoiceRow(
                    title = skin.title,
                    checked = skin.name == selected,
                    onClick = { if (skin.name != selected) selectSkin(skin.name) },
                    onLongClick = if (skin.name.isNotEmpty()) { { deleteSkin(skin) } } else null,
                )
            }
        }
    }

    if (showRestartDialog) {
        ViaAlertDialog(
            onDismissRequest = { showRestartDialog = false },
            title = stringResource(R.string.skin_changed),
            message = stringResource(R.string.restart_to_take_effect),
            positiveText = stringResource(R.string.crash_restart),
            negativeText = stringResource(android.R.string.cancel),
            onPositiveClick = { _, _ ->
                context.startActivity(
                    Intent.makeRestartActivityTask(ComponentName(context, Shell::class.java))
                        .setPackage(context.packageName),
                )
                exitProcess(0)
            },
        )
    }
}
