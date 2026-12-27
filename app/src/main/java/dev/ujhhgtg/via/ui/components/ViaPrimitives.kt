package dev.ujhhgtg.via.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import dev.ujhhgtg.via.skins.SkinIconKeys
import dev.ujhhgtg.via.ui.theme.LocalViaContentColor
import dev.ujhhgtg.via.ui.theme.ViaDimensions
import dev.ujhhgtg.via.ui.theme.ViaTheme
import dev.ujhhgtg.via.ui.theme.viaRipple

/**
 * Shared text primitive built on Foundation [BasicText] with Via's theme typography
 * and [LocalViaContentColor] defaults. Call sites only pass overrides when deviating.
 */
@Composable
fun ViaText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = ViaTheme.typography.rowTitle,
    color: Color = LocalViaContentColor.current,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
) {
    val resolvedStyle = style.merge(
        TextStyle(
            color = color,
            fontSize = fontSize,
            fontWeight = fontWeight,
            fontFamily = fontFamily,
            lineHeight = lineHeight,
            textAlign = textAlign ?: TextAlign.Unspecified,
        ),
    )
    BasicText(
        text = text,
        modifier = modifier,
        style = resolvedStyle,
        onTextLayout = onTextLayout,
        overflow = overflow,
        softWrap = softWrap,
        maxLines = maxLines,
    )
}

/**
 * [AnnotatedString] overload of [ViaText].
 */
@Composable
fun ViaText(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    style: TextStyle = ViaTheme.typography.rowTitle,
    color: Color = LocalViaContentColor.current,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
) {
    val resolvedStyle = style.merge(
        TextStyle(
            color = color,
            fontSize = fontSize,
            fontWeight = fontWeight,
            fontFamily = fontFamily,
            lineHeight = lineHeight,
            textAlign = textAlign ?: TextAlign.Unspecified,
        ),
    )
    BasicText(
        text = text,
        modifier = modifier,
        style = resolvedStyle,
        onTextLayout = onTextLayout,
        overflow = overflow,
        softWrap = softWrap,
        maxLines = maxLines,
    )
}

/**
 * Registers [combinedClickable] only when [onLongClick] is non-null, falling back to plain
 * [clickable] so elements without a long-press action never advertise or trigger long-press.
 */
internal fun Modifier.viaClickable(
    enabled: Boolean = true,
    role: Role? = null,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier = if (onLongClick != null) {
    combinedClickable(
        enabled = enabled,
        role = role,
        onClick = onClick,
        onLongClick = onLongClick,
    )
} else {
    clickable(
        enabled = enabled,
        role = role,
        onClick = onClick,
    )
}

/**
 * Standard Via icon button with 18dp rounded ripple, skin-aware icon rendering,
 * optional long-click, and unified disabled alpha.
 */
@Composable
fun ViaIconButton(
    @DrawableRes iconRes: Int,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    size: Dp? = 48.dp,
    iconSize: Dp = 22.dp,
    tint: Color? = ViaTheme.colors.subtle,
    iconKey: String? = SkinIconKeys.forDrawable(iconRes),
    shape: Shape = RoundedCornerShape(ViaDimensions.CornerRadius),
    enabled: Boolean = true,
) {
    val sizedModifier = if (size != null) modifier.size(size) else modifier
    Box(
        modifier = sizedModifier
            .clip(shape)
            .viaClickable(
                enabled = enabled,
                role = Role.Button,
                onLongClick = onLongClick,
                onClick = onClick,
            )
            .alpha(if (enabled) 1f else 0.5f),
        contentAlignment = Alignment.Center,
    ) {
        ViaSkinIcon(
            resId = iconRes,
            contentDescription = contentDescription,
            tint = tint,
            iconKey = iconKey,
            modifier = Modifier.size(iconSize),
        )
    }
}

/**
 * Via's filled accent CTA button (`colors.accent` fill, `colors.accentPressed` ripple,
 * `colors.accentText` label, 18dp corner radius). Keeps Material3 ripple encapsulated.
 */
@Composable
fun ViaPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    fontSize: TextUnit = TextUnit.Unspecified,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
) {
    val colors = ViaTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(ViaDimensions.CornerRadius))
            .background(colors.accent)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Spacer(Modifier.matchParentSize().indication(interactionSource, viaRipple(color = colors.accentPressed)))
        ViaText(
            text = text,
            modifier = Modifier.padding(contentPadding).alpha(if (enabled) 1f else 0.5f),
            color = colors.accentText,
            fontSize = fontSize,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Shared horizontal gradient loading strip (`#59C2E5` -> `#A687E0`).
 */
@Composable
fun ViaLoadingBar(
    modifier: Modifier = Modifier,
    fraction: Float = 1f,
    height: Dp = 3.dp,
) {
    val start = ViaTheme.colors.progressStart
    val end = ViaTheme.colors.progressEnd
    val brush = remember(start, end) { Brush.horizontalGradient(listOf(start, end)) }
    Box(
        modifier = modifier
            .fillMaxWidth(fraction)
            .height(height)
            .background(brush),
    )
}
