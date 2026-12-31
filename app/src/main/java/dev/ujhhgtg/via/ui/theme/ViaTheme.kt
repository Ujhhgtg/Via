package dev.ujhhgtg.via.ui.theme

import android.annotation.SuppressLint
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Typeface
import android.os.Build
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material.ripple.createRippleModifierNode
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ujhhgtg.via.data.BrowserPreferences
import dev.ujhhgtg.via.ui.ViaActivity

val dynamicColorSupported: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

@Immutable
data class ViaColors(
    val background: Color,
    val surface: Color,
    val dialog: Color,
    val overlay: Color,
    val accent: Color,
    val accentPressed: Color,
    val accentText: Color,
    val subtle: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val disabledText: Color,
    val overlayText: Color,
    val controlStroke: Color,
    val ripple: Color,
    val highlight: Color,
    val warning: Color,
    val popupScrim: Color,
    val toastBackground: Color,
    val toastAction: Color,
    val dialogButton: Color,
    val pillBackground: Color,
    val progressStart: Color,
    val progressEnd: Color,
)

val LightViaColors = ViaColors(
    background = Color(0xFFFFFFFF),
    surface = Color(0xEBFFFFFF),
    dialog = Color(0xFFFFFFFF),
    overlay = Color(0x30EEEEEE),
    accent = Color(0xFF6F8DE1),
    accentPressed = Color(0xFF5B73B5),
    accentText = Color(0xFFFFFFFF),
    subtle = Color(0xFF232323),
    primaryText = Color(0xDE000000),
    secondaryText = Color(0x8A000000),
    disabledText = Color(0x61000000),
    overlayText = Color(0xFFFFFFFF),
    controlStroke = Color(0x30808080),
    ripple = Color(0x30808080),
    highlight = Color(0x30808080),
    warning = Color(0xFFD64146),
    popupScrim = Color(0x70808080),
    toastBackground = Color(0xCC1E1E1E),
    toastAction = Color(0xFF6F8DE1),
    dialogButton = Color(0xFF6F8DE1),
    pillBackground = Color(0x10000000),
    progressStart = Color(0xFF59C2E5),
    progressEnd = Color(0xFFA687E0),
)

val DarkViaColors = ViaColors(
    background = Color(0xFF000000),
    surface = Color(0xCC000000),
    dialog = Color(0xFF1C1B1D),
    overlay = Color(0x30111111),
    accent = Color(0xFF617AC1),
    accentPressed = Color(0xFF48598B),
    accentText = Color(0xFFFFFFFF),
    subtle = Color(0xFF9F9F9F),
    primaryText = Color(0xBEFFFFFF),
    secondaryText = Color(0x99FFFFFF),
    disabledText = Color(0x60FFFFFF),
    overlayText = Color(0xDEFFFFFF),
    controlStroke = Color(0x30808080),
    ripple = Color(0x30808080),
    highlight = Color(0x30808080),
    warning = Color(0xFFD64146),
    popupScrim = Color(0x70808080),
    toastBackground = Color(0xCC1E1E1E),
    toastAction = Color(0xFF617AC1),
    dialogButton = Color(0xFF6F8DE1),
    pillBackground = Color(0x22FFFFFF),
    progressStart = Color(0xFF59C2E5),
    progressEnd = Color(0xFFA687E0),
)

@Immutable
data class ViaTypography(
    val fontFamily: FontFamily,
    val toolbarTitle: TextStyle,
    val rowTitle: TextStyle,
    val rowSummary: TextStyle,
    val sectionHeading: TextStyle,
    val dialogTitle: TextStyle,
    val dialogBody: TextStyle,
    val dialogSecondary: TextStyle,
    val dialogButton: TextStyle,
    val menuLabel: TextStyle,
    val emptyState: TextStyle,
) {
    companion object {
        fun from(fontFamily: FontFamily): ViaTypography = ViaTypography(
            fontFamily = fontFamily,
            toolbarTitle = TextStyle(
                platformStyle = PlatformTextStyle(includeFontPadding = true),
                fontFamily = fontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
            ),
            rowTitle = TextStyle(
                platformStyle = PlatformTextStyle(includeFontPadding = true),
                fontFamily = fontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp,
            ),
            rowSummary = TextStyle(
                platformStyle = PlatformTextStyle(includeFontPadding = true),
                fontFamily = fontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 12.sp,
            ),
            sectionHeading = TextStyle(
                fontFamily = fontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
            ),
            dialogTitle = TextStyle(
                platformStyle = PlatformTextStyle(includeFontPadding = true),
                fontFamily = fontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
            ),
            dialogBody = TextStyle(
                platformStyle = PlatformTextStyle(includeFontPadding = true),
                fontFamily = fontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp,
            ),
            dialogSecondary = TextStyle(
                platformStyle = PlatformTextStyle(includeFontPadding = true),
                fontFamily = fontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 12.sp,
            ),
            dialogButton = TextStyle(
                platformStyle = PlatformTextStyle(includeFontPadding = true),
                fontFamily = fontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp,
            ),
            menuLabel = TextStyle(
                fontFamily = fontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 11.sp,
            ),
            emptyState = TextStyle(
                fontFamily = fontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 22.sp,
            ),
        )
    }
}

object ViaDimensions {
    val CornerRadius = 18.dp
    val ToolbarHeight = 54.dp
    val ToolbarActionWidth = 48.dp
    val ToolbarActionPadding = 13.dp
    val RowHorizontalPadding = 16.dp
    val RowVerticalPadding = 20.dp
    val ChoiceIndicatorSize = 16.dp
    val ControlStrokeWidth = 1.dp
}

val LocalViaColors = staticCompositionLocalOf { LightViaColors }
val LocalViaTypography = staticCompositionLocalOf { ViaTypography.from(FontFamily.Default) }
val LocalViaDarkTheme = staticCompositionLocalOf { false }
val LocalViaContentColor = staticCompositionLocalOf { Color(0xDE000000) }
val LocalViaThemeState = staticCompositionLocalOf<ViaThemeState?> { null }

object ViaTheme {
    val colors: ViaColors
        @Composable get() = LocalViaColors.current

    val typography: ViaTypography
        @Composable get() = LocalViaTypography.current

    val isDark: Boolean
        @Composable get() = LocalViaDarkTheme.current
}

/** Reactive holder for Via's theme, font, skin, and settings wallpaper snapshot version. */
@Stable
class ViaThemeState(context: Context, initialDark: Boolean? = null) {
    private val appContext = context.applicationContext
    var isDark by mutableStateOf(initialDark ?: BrowserPreferences(appContext).isNightMode)
    var dynamicColor by mutableStateOf(BrowserPreferences(appContext).dynamicColor)
    var fontFamily by mutableStateOf(loadFontFamily(appContext))
    var skinVersion by mutableIntStateOf(0)
    var backgroundVersion by mutableIntStateOf(0)
    var themeVersion by mutableIntStateOf(0)
    var disablePredictiveBack by mutableStateOf(BrowserPreferences(appContext).disablePredictiveBack)

    fun refresh(context: Context = appContext, forcedDark: Boolean? = null) {
        val prefs = BrowserPreferences(context)
        isDark = forcedDark ?: prefs.isNightMode
        dynamicColor = prefs.dynamicColor
        fontFamily = loadFontFamily(context)
        disablePredictiveBack = prefs.disablePredictiveBack
        backgroundVersion++
        themeVersion++
    }

    fun notifySkinChanged() {
        skinVersion++
    }

    fun notifyBackgroundChanged() {
        backgroundVersion++
    }

    companion object {
        fun loadFontFamily(context: Context): FontFamily {
            val typeface = BrowserPreferences(context).selectedTypeface()
            return if (typeface === Typeface.DEFAULT) FontFamily.Default else FontFamily(typeface)
        }
    }
}

private data class ViaRipple(val color: Color, val bounded: Boolean) : IndicationNodeFactory {
    private val alpha = RippleAlpha(
        draggedAlpha = 0.16f,
        focusedAlpha = 0.10f,
        hoveredAlpha = 0.08f,
        pressedAlpha = color.alpha,
    )

    override fun create(interactionSource: InteractionSource) = createRippleModifierNode(
        interactionSource = interactionSource,
        bounded = bounded,
        radius = Dp.Unspecified,
        color = ColorProducer { color },
        rippleAlpha = { alpha },
    )
}

@Composable
fun viaRipple(bounded: Boolean = true, color: Color = ViaTheme.colors.ripple): IndicationNodeFactory =
    ViaRipple(color, bounded)

private fun staticViaColors(darkTheme: Boolean): ViaColors = if (darkTheme) DarkViaColors else LightViaColors

@SuppressLint("NewApi")
private fun resolveDynamicColorScheme(context: Context, darkTheme: Boolean, dynamicColor: Boolean): ColorScheme? {
    if (!dynamicColor || !dynamicColorSupported) return null
    return if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
}

private fun viaColorsFromScheme(scheme: ColorScheme, darkTheme: Boolean): ViaColors = ViaColors(
    background = scheme.background,
    surface = scheme.surfaceContainer.copy(alpha = if (darkTheme) 0.80f else 0.92f),
    dialog = scheme.surfaceContainerHigh,
    overlay = scheme.surfaceContainerHighest.copy(alpha = 0.25f),
    accent = scheme.primary,
    accentPressed = lerp(scheme.primary, scheme.scrim, if (darkTheme) 0.22f else 0.16f),
    accentText = scheme.onPrimary,
    subtle = scheme.onSurfaceVariant,
    primaryText = scheme.onSurface,
    secondaryText = scheme.onSurfaceVariant,
    disabledText = scheme.onSurface.copy(alpha = 0.38f),
    overlayText = if (darkTheme) scheme.onSurface else scheme.inverseOnSurface,
    controlStroke = scheme.outlineVariant,
    ripple = scheme.onSurface.copy(alpha = 0.14f),
    highlight = scheme.secondaryContainer.copy(alpha = 0.65f),
    warning = scheme.error,
    popupScrim = scheme.scrim.copy(alpha = 0.32f),
    toastBackground = (if (darkTheme) scheme.surfaceContainerHighest else scheme.inverseSurface).copy(alpha = 0.85f),
    toastAction = if (darkTheme) scheme.primary else scheme.inversePrimary,
    dialogButton = scheme.primary,
    pillBackground = scheme.onSurface.copy(alpha = if (darkTheme) 0.12f else 0.08f),
    progressStart = scheme.primary,
    progressEnd = scheme.tertiary,
)

fun Context.viaColors(darkTheme: Boolean): ViaColors {
    val dynamic = BrowserPreferences(this).dynamicColor
    return resolveDynamicColorScheme(this, darkTheme, dynamic)
        ?.let { viaColorsFromScheme(it, darkTheme) }
        ?: staticViaColors(darkTheme)
}

fun Context.viaColors(): ViaColors {
    val isDark = generateSequence(this) { (it as? ContextWrapper)?.baseContext }
        .filterIsInstance<ViaActivity>()
        .firstOrNull()
        ?.displayedNight
        ?: BrowserPreferences(this).isNightMode
    return viaColors(isDark)
}

@Composable
fun ViaTheme(
    darkTheme: Boolean,
    fontFamily: FontFamily = FontFamily.Default,
    dynamicColor: Boolean = false,
    themeVersion: Int = 0,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = remember(context, darkTheme, dynamicColor, themeVersion) {
        resolveDynamicColorScheme(context, darkTheme, dynamicColor)
    }
    val colors = remember(colorScheme, darkTheme) {
        colorScheme?.let { viaColorsFromScheme(it, darkTheme) } ?: staticViaColors(darkTheme)
    }
    val typography = remember(fontFamily) { ViaTypography.from(fontFamily) }
    val provideLocals: @Composable () -> Unit = {
        CompositionLocalProvider(
            LocalViaColors provides colors,
            LocalViaTypography provides typography,
            LocalViaDarkTheme provides darkTheme,
            LocalViaContentColor provides colors.primaryText,
            LocalIndication provides viaRipple(color = colors.ripple),
        ) { content() }
    }
    if (colorScheme != null) {
        MaterialTheme(colorScheme = colorScheme) { provideLocals() }
    } else {
        provideLocals()
    }
}
