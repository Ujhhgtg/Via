package dev.ujhhgtg.via.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActionScope
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.ui.theme.ViaTheme

/**
 * Via's underlined text input (`via_dialog_input`: 1dp bottom `#30808080` stroke),
 * built on Foundation [BasicTextField] without MaterialTheme styling.
 */
@Composable
fun ViaTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    hint: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    isPassword: Boolean = false,
    showClearButton: Boolean = false,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    showUnderline: Boolean = true,
    textStyle: TextStyle = ViaTheme.typography.rowTitle.copy(color = ViaTheme.colors.primaryText),
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    horizontalPadding: Dp = 0.dp,
) {
    var passwordVisible by remember { mutableStateOf(false) }
    val strokeColor = ViaTheme.colors.controlStroke
    val accent = ViaTheme.colors.accent
    val state = rememberTextFieldState(initialText = value)
    val latestValue by rememberUpdatedState(value)
    val latestOnValueChange by rememberUpdatedState(onValueChange)

    LaunchedEffect(value) {
        if (state.text.toString() != value) state.setTextAndPlaceCursorAtEnd(value)
    }
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { current ->
            if (current != latestValue) latestOnValueChange(current)
        }
    }

    val actionHandler = remember(keyboardActions, keyboardOptions.imeAction) {
        val action: (KeyboardActionScope.() -> Unit)? = when (keyboardOptions.imeAction) {
            ImeAction.Done -> keyboardActions.onDone
            ImeAction.Go -> keyboardActions.onGo
            ImeAction.Next -> keyboardActions.onNext
            ImeAction.Previous -> keyboardActions.onPrevious
            ImeAction.Search -> keyboardActions.onSearch
            ImeAction.Send -> keyboardActions.onSend
            else -> keyboardActions.onDone ?: keyboardActions.onGo ?: keyboardActions.onSearch
        }
        action?.let { cb ->
            KeyboardActionHandler { performDefaultAction ->
                val scope = object : KeyboardActionScope {
                    override fun defaultKeyboardAction(imeAction: ImeAction) = performDefaultAction()
                }
                scope.cb()
            }
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (showUnderline) {
                    Modifier.drawBehind {
                        val stroke = 1.dp.toPx()
                        drawLine(
                            color = strokeColor,
                            start = Offset(0f, size.height - stroke / 2f),
                            end = Offset(size.width, size.height - stroke / 2f),
                            strokeWidth = stroke,
                        )
                    }
                } else Modifier,
            )
            .padding(horizontal = horizontalPadding, vertical = 8.dp),
        verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
    ) {
        Box(modifier = Modifier.weight(1f)) {
            if (state.text.isEmpty() && !hint.isNullOrEmpty()) {
                ViaText(
                    text = hint,
                    style = textStyle,
                    color = ViaTheme.colors.secondaryText,
                    maxLines = if (singleLine) 1 else maxLines,
                )
            }
            if (isPassword) {
                BasicSecureTextField(
                    state = state,
                    enabled = enabled,
                    readOnly = readOnly,
                    textStyle = textStyle,
                    cursorBrush = SolidColor(accent),
                    textObfuscationMode = if (passwordVisible) TextObfuscationMode.Visible else TextObfuscationMode.Hidden,
                    keyboardOptions = keyboardOptions,
                    onKeyboardAction = actionHandler,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                BasicTextField(
                    state = state,
                    enabled = enabled,
                    readOnly = readOnly,
                    lineLimits = if (singleLine) {
                        TextFieldLineLimits.SingleLine
                    } else {
                        TextFieldLineLimits.MultiLine(minHeightInLines = minLines, maxHeightInLines = maxLines)
                    },
                    textStyle = textStyle,
                    cursorBrush = SolidColor(accent),
                    keyboardOptions = keyboardOptions,
                    onKeyboardAction = actionHandler,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        if (isPassword) {
            ViaIconButton(
                iconRes = if (passwordVisible) R.drawable.password_eye_off else R.drawable.password_eye_on,
                contentDescription = null,
                size = 30.dp,
                iconSize = 18.dp,
                onClick = { passwordVisible = !passwordVisible },
            )
        } else if (showClearButton && state.text.isNotEmpty() && enabled && !readOnly) {
            ViaIconButton(
                iconRes = R.drawable.close,
                contentDescription = null,
                size = 30.dp,
                iconSize = 18.dp,
                onClick = {
                    state.clearText()
                    onValueChange("")
                },
            )
        }
    }
}

/**
 * Shared scrollable full-screen plain/code text editor backed by [TextFieldState].
 */
@Composable
fun ViaDocumentEditor(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    hint: String = "",
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 16.dp),
    bottomPadding: PaddingValues = PaddingValues(0.dp),
    enabled: Boolean = true,
    disabledAlpha: Float = 0.25f,
    monospace: Boolean = true,
    fontSize: TextUnit = TextUnit.Unspecified,
) {
    val style = ViaTheme.typography.rowTitle.merge(
        TextStyle(
            color = ViaTheme.colors.primaryText,
            fontSize = fontSize,
            fontFamily = if (monospace) FontFamily.Monospace else ViaTheme.typography.fontFamily,
        ),
    )
    Box(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottomPadding)
            .padding(contentPadding)
            .alpha(if (enabled) 1f else disabledAlpha),
    ) {
        if (state.text.isEmpty() && hint.isNotEmpty()) {
            ViaText(
                text = hint,
                style = style,
                color = ViaTheme.colors.secondaryText,
            )
        }
        BasicTextField(
            state = state,
            enabled = enabled,
            textStyle = style,
            cursorBrush = SolidColor(ViaTheme.colors.accent),
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/**
 * Keep Material's input and accessibility handling with the original ReaderControls dimensions.
 */
@Composable
fun ViaSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val slider = remember(valueRange, steps) { SliderState(value, steps, valueRange) }
    slider.value = value
    Slider(
        state = slider,
        onValueChange = onValueChange,
        modifier = modifier.wrapContentHeight(),
        enabled = enabled,
        onValueChangeFinished = onValueChangeFinished,
        interactionSource = remember { MutableInteractionSource() },
        thumb = {
            // Center the 12dp thumb within Material's minimum 16dp slider height.
            Box(Modifier.height(16.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(12.dp).background(ViaTheme.colors.accent, CircleShape))
            }
        },
        track = { state ->
            val accent = ViaTheme.colors.accent
            val trackColor = ViaTheme.colors.controlStroke
            // Material measures the track between thumb centers. Via draws it to both outer edges.
            Box(Modifier.fillMaxWidth().height(3.dp).drawBehind {
                val radius = CornerRadius(size.height / 2)
                val inset = 6.dp.toPx()
                val width = size.width + 2 * inset
                drawRoundRect(trackColor, Offset(-inset, 0f), Size(width, size.height), radius)
                val fraction = (state.value - valueRange.start) / (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.001f)
                val fill = width * fraction.coerceIn(0f, 1f)
                val start = if (layoutDirection == LayoutDirection.Rtl) width - fill else 0f
                drawRoundRect(accent, Offset(start - inset, 0f), Size(fill, size.height), radius)
            })
        },
    )
}

/**
 * Exact Compose port of Via's `via_dialog_progress` / `via_spinner` ring indicator:
 * 48dp default box, 16dp inner radius, 2dp thickness, 360° transparent-to-accent sweep gradient,
 * rotating continuously at 720° / 3500ms (1750ms per revolution).
 */
@Composable
fun ViaProgressSpinner(
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    innerRadius: Dp = 16.dp,
    strokeWidth: Dp = 2.dp,
    color: Color = ViaTheme.colors.accent,
) {
    val transition = rememberInfiniteTransition(label = "viaSpinner")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1750, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "viaSpinnerRotation",
    )
    Box(
        modifier = modifier
            .size(size)
            .drawWithCache {
                val strokePx = strokeWidth.toPx()
                val maxRadius = ((this.size.minDimension - strokePx) / 2f).coerceAtLeast(0f)
                val radius = (innerRadius.toPx() + strokePx / 2f).coerceAtMost(maxRadius)
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                val brush = Brush.sweepGradient(
                    colorStops = arrayOf(
                        0f to Color.Transparent,
                        1f to color,
                    ),
                    center = center,
                )
                val stroke = Stroke(width = strokePx)
                onDrawBehind {
                    rotate(degrees = rotation, pivot = center) {
                        drawCircle(
                            brush = brush,
                            radius = radius,
                            center = center,
                            style = stroke,
                        )
                    }
                }
            },
    )
}
