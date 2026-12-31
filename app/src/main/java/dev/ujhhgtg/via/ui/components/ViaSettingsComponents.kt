package dev.ujhhgtg.via.ui.components

import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.data.BrowserPreferences
import dev.ujhhgtg.via.home.HomeBackground
import dev.ujhhgtg.via.home.HomeDesign
import dev.ujhhgtg.via.ui.theme.LocalViaThemeState
import dev.ujhhgtg.via.ui.theme.ViaDimensions
import dev.ujhhgtg.via.ui.theme.ViaTheme

/**
 * Shared wallpaper snapshot cache for Compose settings screens, preserving
 * [BrowserBackgrounds.wrapSettings] visual behavior without Android View snapshots.
 */
object ViaSettingsWallpaper {
    private var cachedKey: String? = null
    private var cachedBitmap: Bitmap? = null

    fun resolve(context: android.content.Context): Bitmap? {
        val prefs = BrowserPreferences(context)
        if (!prefs.showSettingsBackground) return null
        val path = prefs.backgroundHome
        val file = HomeBackground.imageFile(context, path) ?: return null
        val key = "${file.path}:${file.lastModified()}:${file.length()}"
        if (key == cachedKey && cachedBitmap?.isRecycled == false) return cachedBitmap
        val bitmap = HomeBackground.createWindowImage(context, path)?.let { img ->
            val bounds = android.graphics.Rect(0, 0, img.intrinsicWidth.coerceAtLeast(1), img.intrinsicHeight.coerceAtLeast(1))
            val out = Bitmap.createBitmap(bounds.width(), bounds.height(), Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(out)
            img.bounds = bounds
            img.draw(canvas)
            out
        }
        cachedKey = key
        cachedBitmap = bitmap
        return bitmap
    }

    fun invalidate() {
        cachedKey = null
        cachedBitmap = null
    }
}

/**
 * Full-bleed settings background: either the sharp homepage wallpaper with Via's light/dark scrim
 * (when `showSettingsBackground` is enabled) or solid [ViaTheme.colors.background].
 */
@Composable
fun ViaSettingsBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val context = LocalContext.current
    val isDark = ViaTheme.isDark
    val bgVersion = LocalViaThemeState.current?.backgroundVersion ?: 0
    val preferences = remember(context) { BrowserPreferences(context) }
    val settings by preferences.flow.collectAsState()
    val showSettingsBackground = settings.labFlags and dev.ujhhgtg.via.data.settings.LabFlags.SHOW_SETTINGS_BACKGROUND != 0
    val wallpaper = remember(context, bgVersion, showSettingsBackground, settings.backgroundHome) {
        ViaSettingsWallpaper.resolve(context)
    }

    Box(modifier = modifier.background(ViaTheme.colors.background)) {
        if (wallpaper != null) {
            Image(
                bitmap = wallpaper.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            val nightDim = if (isDark && !settings.disableHomeBackgroundDimming) {
                if (HomeDesign.isLight(settings.urlBarColor)) 128 else 64
            } else 0
            val userDim = HomeDesign.backgroundDimAlpha(settings.backgroundInfo)
            val filterAlpha = maxOf(nightDim, userDim) / 255f
            if (filterAlpha > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = filterAlpha)),
                )
            }
            val light = HomeDesign.isLightBackground(settings.backgroundInfo, settings.urlBarColor)
            if (!isDark && !light) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ViaTheme.colors.background.copy(alpha = 0.6f)),
                )
            }
        }
        content()
    }
}

/**
 * Exact Compose port of [dev.ujhhgtg.via.settings.SettingsToolbar]:
 * 54dp bar, 48dp chevron-left back button with 18dp rounded ripple, 16sp bold single-line title,
 * optional trailing icon/text actions, and 2px `#30808080` bottom divider.
 */
@Composable
fun ViaToolbar(
    title: String?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    contentColor: Color? = null,
    dividerColor: Color = ViaTheme.colors.controlStroke,
    showDivider: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val iconColor = contentColor ?: ViaTheme.colors.subtle
    val titleColor = contentColor ?: ViaTheme.colors.primaryText
    val horizontalSafe = WindowInsets.navigationBars.union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Horizontal)
    val topSafe = WindowInsets.statusBars.union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Top)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                if (showDivider) {
                    val dividerHeight = 2f
                    drawRect(
                        color = dividerColor,
                        topLeft = Offset(0f, size.height - dividerHeight),
                        size = Size(size.width, dividerHeight),
                    )
                }
            }
            .windowInsetsPadding(topSafe)
            .windowInsetsPadding(horizontalSafe)
            .height(ViaDimensions.ToolbarHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ViaToolbarIconAction(
            iconRes = R.drawable.chevron_left,
            contentDescription = stringResource(R.string.navigation_up),
            tint = iconColor,
            onClick = onBack,
        )
        if (title != null) {
            ViaText(
                text = title,
                style = ViaTheme.typography.toolbarTitle,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        } else {
            Spacer(modifier = Modifier.weight(1f))
        }
        actions()
    }
}

@Composable
fun ViaToolbarIconAction(
    @DrawableRes iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = ViaTheme.colors.subtle,
    enabled: Boolean = true,
) {
    ViaIconButton(
        iconRes = iconRes,
        contentDescription = contentDescription,
        onClick = onClick,
        modifier = modifier
            .padding(1.dp)
            .width(ViaDimensions.ToolbarActionWidth)
            .fillMaxHeight(),
        size = null,
        iconSize = 22.dp,
        tint = tint,
        enabled = enabled,
    )
}

@Composable
fun ViaToolbarTextAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = ViaTheme.colors.primaryText,
    enabled: Boolean = true,
) {
    Box(
        modifier = modifier
            .padding(1.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(ViaDimensions.CornerRadius))
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = ViaDimensions.ToolbarActionPadding)
            .alpha(if (enabled) 1f else 0.5f),
        contentAlignment = Alignment.Center,
    ) {
        ViaText(
            text = text.uppercase(),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Standard full-screen settings page scaffold: applies themed system bar icons,
 * Via settings wallpaper background, [ViaToolbar], and bottom/IME inset awareness.
 */
@Composable
fun ViaSettingsScaffold(
    title: String?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    toolbarActions: @Composable RowScope.() -> Unit = {},
    applySystemBars: Boolean = true,
    content: @Composable BoxScope.(PaddingValues) -> Unit,
) {
    if (applySystemBars) {
        ViaSystemBarIcons(lightStatus = !ViaTheme.isDark)
    }
    val bottomInsets = WindowInsets.navigationBars.union(WindowInsets.ime)
        .only(WindowInsetsSides.Bottom)
        .asPaddingValues()
    val horizontalInsets = WindowInsets.navigationBars.union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Horizontal)

    ViaSettingsBackground(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            ViaToolbar(
                title = title,
                onBack = onBack,
                actions = toolbarActions,
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .windowInsetsPadding(horizontalInsets),
            ) {
                content(bottomInsets)
            }
        }
    }
}

/**
 * Exact Compose port of Via's circular choice indicator (`via_choice_light` / `via_choice_dark`):
 * 16dp circle, unchecked = 2dp `#30808080` stroke, checked = solid `viaAccent` fill.
 */
@Composable
fun ViaCheckbox(
    checked: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentColor: Color = ViaTheme.colors.accent,
    strokeColor: Color = ViaTheme.colors.controlStroke,
) {
    Canvas(
        modifier = modifier
            .size(ViaDimensions.ChoiceIndicatorSize)
            .alpha(if (enabled) 1f else 0.5f),
    ) {
        if (checked) {
            drawCircle(color = accentColor)
        } else {
            val strokePx = 2.dp.toPx()
            drawCircle(
                color = strokeColor,
                radius = (size.minDimension - strokePx) / 2f,
                style = Stroke(width = strokePx),
            )
        }
    }
}

/**
 * Clickable checkbox row mirroring `settingsCheckBox(...)`.
 */
@Composable
fun ViaCheckBoxRow(
    label: String,
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onCheckedChange != null) {
                    Modifier.clickable(
                        enabled = enabled,
                        role = Role.Checkbox,
                        onClick = { onCheckedChange(!checked) },
                    )
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .alpha(if (enabled) 1f else 0.5f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ViaCheckbox(checked = checked, enabled = enabled)
        Spacer(modifier = Modifier.width(12.dp))
        ViaText(
            text = label,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ViaRowLabels(
    title: String,
    summary: String? = null,
    wrapTitle: Boolean = false,
    titleFontFamily: FontFamily? = null,
    titleAlpha: Float = 1f,
    summaryFontFamily: FontFamily? = null,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        ViaText(
            text = title,
            style = ViaTheme.typography.rowTitle,
            color = ViaTheme.colors.primaryText,
            fontFamily = titleFontFamily ?: ViaTheme.typography.fontFamily,
            maxLines = if (wrapTitle) Int.MAX_VALUE else 1,
            overflow = if (wrapTitle) TextOverflow.Clip else TextOverflow.Ellipsis,
            modifier = if (titleAlpha < 1f) Modifier.alpha(titleAlpha) else Modifier,
        )
        if (!summary.isNullOrEmpty()) {
            ViaText(
                text = summary,
                style = ViaTheme.typography.rowSummary,
                color = ViaTheme.colors.secondaryText,
                fontFamily = summaryFontFamily,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Exact Compose port of `SettingsRowView`:
 * 16dp horizontal / 20dp vertical padding, 14sp primary title, optional 12sp secondary summary (max 3 lines),
 * flat ripple, optional highlight (`0x30808080`), 0.5 alpha when disabled.
 */
@Composable
fun ViaSettingsRow(
    title: String,
    summary: String? = null,
    disabled: Boolean = false,
    highlighted: Boolean = false,
    wrapTitle: Boolean = false,
    titleFontFamily: FontFamily? = null,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val clickModifier = when {
        onClick == null && onLongClick == null -> Modifier
        highlighted -> Modifier.combinedClickable(
            enabled = !disabled,
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = { onClick?.invoke() },
            onLongClick = onLongClick,
        )
        else -> Modifier.combinedClickable(
            enabled = !disabled,
            onClick = { onClick?.invoke() },
            onLongClick = onLongClick,
        )
    }

    ViaRowLabels(
        title = title,
        summary = summary,
        wrapTitle = wrapTitle,
        titleFontFamily = titleFontFamily,
        modifier = modifier
            .fillMaxWidth()
            .then(if (highlighted) Modifier.background(ViaTheme.colors.highlight) else Modifier)
            .then(clickModifier)
            .padding(
                horizontal = ViaDimensions.RowHorizontalPadding,
                vertical = ViaDimensions.RowVerticalPadding,
            )
            .alpha(if (disabled) 0.5f else 1f),
    )
}

/**
 * Exact Compose port of `SettingsToggleView` (trailing checkbox).
 */
@Composable
fun ViaSettingsToggleRow(
    title: String,
    checked: Boolean,
    summary: String? = null,
    disabled: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                enabled = !disabled,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(
                horizontal = ViaDimensions.RowHorizontalPadding,
                vertical = ViaDimensions.RowVerticalPadding,
            )
            .alpha(if (disabled) 0.5f else 1f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ViaRowLabels(
            title = title,
            summary = summary,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(12.dp))
        ViaCheckbox(checked = checked, enabled = !disabled)
    }
}

/**
 * Settings/list row where tapping the body performs a primary action (or opens details)
 * while the trailing checkbox toggles independently.
 */
@Composable
fun ViaSplitToggleRow(
    title: String,
    checked: Boolean,
    onRowClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    rowEnabled: Boolean = true,
    checkboxEnabled: Boolean = true,
    verticalPadding: Dp = ViaDimensions.RowVerticalPadding,
    onRowLongClick: ((IntOffset) -> Unit)? = null,
) {
    var anchor = remember { IntOffset.Zero }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onRowLongClick != null) Modifier.onGloballyPositioned { anchor = it.popupAnchor() }
                else Modifier,
            )
            .alpha(if (rowEnabled) 1f else 0.5f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ViaRowLabels(
            title = title,
            summary = summary,
            modifier = Modifier
                .weight(1f)
                .combinedClickable(
                    enabled = rowEnabled,
                    onClick = onRowClick,
                    onLongClick = onRowLongClick?.let { cb -> { cb(anchor) } },
                )
                .padding(start = ViaDimensions.RowHorizontalPadding, top = verticalPadding, bottom = verticalPadding, end = 8.dp),
        )
        Box(
            modifier = Modifier
                .clickable(
                    enabled = checkboxEnabled,
                    role = Role.Checkbox,
                    onClick = { onToggle(!checked) },
                )
                .padding(horizontal = ViaDimensions.RowHorizontalPadding, vertical = verticalPadding),
            contentAlignment = Alignment.Center,
        ) {
            ViaCheckbox(checked = checked, enabled = checkboxEnabled)
        }
    }
}

/**
 * Exact Compose port of `SettingsToggleView(leading = true)` (`SettingsChoiceRow`):
 * leading circular indicator + 18dp gap + title/summary.
 */
@Composable
fun ViaSettingsChoiceRow(
    title: String,
    checked: Boolean,
    summary: String? = null,
    disabled: Boolean = false,
    titleFontFamily: FontFamily? = null,
    titleAlpha: Float = 1f,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                enabled = !disabled,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(
                horizontal = ViaDimensions.RowHorizontalPadding,
                vertical = ViaDimensions.RowVerticalPadding,
            )
            .alpha(if (disabled) 0.5f else 1f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ViaCheckbox(checked = checked, enabled = !disabled)
        Spacer(modifier = Modifier.width(18.dp))
        ViaRowLabels(
            title = title,
            summary = summary,
            titleFontFamily = titleFontFamily,
            titleAlpha = titleAlpha,
            summaryFontFamily = FontFamily.Default,
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * Exact Compose port of `SettingsHeadingRow`: accent bold 12sp section header.
 */
@Composable
fun ViaSettingsHeading(
    title: String,
    modifier: Modifier = Modifier,
) {
    ViaText(
        text = title,
        style = ViaTheme.typography.sectionHeading,
        color = ViaTheme.colors.accent,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 4.dp),
    )
}

/**
 * Exact Compose port of Via's empty state overlay: centered `¯\_(ツ)_/¯` at 22sp.
 */
@Composable
fun ViaSettingsEmptyState(
    modifier: Modifier = Modifier,
    text: String = "¯\\_(ツ)_/¯",
    contentDescription: String = stringResource(R.string.empty_hint),
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(vertical = 20.dp)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        ViaText(
            text = text,
            style = ViaTheme.typography.emptyState,
            color = ViaTheme.colors.secondaryText,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Standard Via hairline divider (`#30808080`).
 */
@Composable
fun ViaDivider(
    modifier: Modifier = Modifier,
    thickness: Dp = 1.dp,
    color: Color = ViaTheme.colors.controlStroke,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(thickness)
            .background(color),
    )
}

/**
 * Exact Compose port of `Via.Dialog.Button`: accent 14sp text, 16dp padding, minWidth 56dp, 18dp rounded ripple.
 */
@Composable
fun ViaTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = ViaTheme.colors.dialogButton,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .widthIn(min = 56.dp)
            .clip(RoundedCornerShape(ViaDimensions.CornerRadius))
            .viaClickable(
                enabled = enabled,
                role = Role.Button,
                onLongClick = onLongClick,
                onClick = onClick,
            )
            .padding(16.dp)
            .alpha(if (enabled) 1f else 0.5f),
        contentAlignment = Alignment.Center,
    ) {
        ViaText(
            text = text,
            style = ViaTheme.typography.dialogButton,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
