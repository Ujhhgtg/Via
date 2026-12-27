package dev.ujhhgtg.via.ui.components

import android.content.res.Configuration
import android.graphics.drawable.Drawable
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.drawable.toBitmap
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.ui.theme.ViaDimensions
import dev.ujhhgtg.via.ui.theme.ViaTheme
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

internal fun LayoutCoordinates.popupAnchor(): IntOffset {
    val bounds = boundsInWindow().roundToIntRect()
    return IntOffset(bounds.right, bounds.center.y)
}

/**
 * Pure Compose Via dialog surface matching `via_dialog.xml` + `ViaDialog`:
 * 18dp rounded corners, 1dp `#30808080` border, Via dialog background, Via sizing policy,
 * optional cross-window blur, and optional custom content.
 */
@Composable
fun ViaDialogSurface(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    cancelable: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    blurMode: Int = 1,
    inputMode: Boolean = false,
    maxWidthDp: Dp? = null,
    anchoredAt: IntOffset? = null,
    showAboveIme: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val resources = LocalResources.current
    val hostView = LocalView.current

    val metrics = resources.displayMetrics
    val hostW = hostView.width.takeIf { it > 0 } ?: metrics.widthPixels
    val hostH = hostView.height.takeIf { it > 0 } ?: metrics.heightPixels
    val shortSidePx = min(hostW, hostH)

    val computedWidthPx = if (anchoredAt != null) {
        val pixels = shortSidePx / 7 * if (inputMode) 5 else 4
        min(pixels, with(density) { 240.dp.roundToPx() })
    } else {
        val units = if (inputMode) 8 else 6
        var width = (shortSidePx - with(density) { 72.dp.roundToPx() }).coerceAtLeast(with(density) { 200.dp.roundToPx() })
        val size = configuration.screenLayout and Configuration.SCREENLAYOUT_SIZE_MASK
        val tablet = (size == Configuration.SCREENLAYOUT_SIZE_LARGE || size == Configuration.SCREENLAYOUT_SIZE_XLARGE) &&
            hypot(metrics.widthPixels / metrics.xdpi, metrics.heightPixels / metrics.ydpi) >= 7f
        val capPx = with(density) { (units * 60).dp.roundToPx() }
        if ((tablet || hostW > hostH) && width > capPx) {
            width = with(density) { ((units - 1) * 60).dp.roundToPx() }
        }
        width
    }
    val targetWidthPx = maxWidthDp?.let { min(computedWidthPx, with(density) { it.roundToPx() }) } ?: computedWidthPx

    ViaWindow(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            dismissOnBackPress = cancelable,
            dismissOnClickOutside = cancelable && dismissOnClickOutside,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = true,
        ),
        blurMode = if (anchoredAt != null && blurMode == 1) 2 else blurMode,
        anchor = anchoredAt,
        windowWidthPx = targetWidthPx,
        showAboveIme = showAboveIme,
    ) {
        val shape = RoundedCornerShape(ViaDimensions.CornerRadius)
        Column(
            modifier = modifier
                .fillMaxWidth()
                .clip(shape),
            content = content,
        )
    }
}

/**
 * Shared dialog header matching `Via.Dialog.Title`: 16sp bold (14sp bold when [compact]),
 * standard `start=16dp, end=16dp, top=8dp, bottom=14dp` padding, optional leading/trailing slots.
 */
@Composable
fun ViaDialogHeader(
    title: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    centered: Boolean = false,
    maxLines: Int = 2,
    contentPadding: PaddingValues = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 14.dp),
    leading: (@Composable RowScope.() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (centered) Arrangement.Center else Arrangement.Start,
    ) {
        leading?.invoke(this)
        ViaText(
            text = title,
            style = if (compact) ViaTheme.typography.rowTitle else ViaTheme.typography.dialogTitle,
            color = ViaTheme.colors.primaryText,
            fontWeight = FontWeight.Bold,
            textAlign = if (centered) TextAlign.Center else TextAlign.Start,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = if (!centered) Modifier.weight(1f) else Modifier,
        )
        trailing?.invoke(this)
    }
}

/**
 * Shared dialog bottom action row matching `via_dialog.xml`:
 * optional start-aligned actions / neutral button, flexible spacer, negative & positive [ViaTextButton]s.
 */
@Composable
fun ViaDialogButtonRow(
    modifier: Modifier = Modifier,
    positiveText: String? = null,
    onPositiveClick: (() -> Unit)? = null,
    positiveColor: Color = ViaTheme.colors.dialogButton,
    negativeText: String? = null,
    onNegativeClick: (() -> Unit)? = null,
    negativeColor: Color = ViaTheme.colors.dialogButton,
    neutralText: String? = null,
    onNeutralClick: (() -> Unit)? = null,
    onNeutralLongClick: (() -> Unit)? = null,
    neutralColor: Color = ViaTheme.colors.dialogButton,
    startActions: (@Composable RowScope.() -> Unit)? = null,
) {
    if (positiveText == null && negativeText == null && neutralText == null && startActions == null) return
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        startActions?.invoke(this)
        if (neutralText != null) {
            ViaTextButton(
                text = neutralText,
                color = neutralColor,
                onClick = { onNeutralClick?.invoke() },
                onLongClick = onNeutralLongClick,
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        if (negativeText != null) {
            ViaTextButton(
                text = negativeText,
                color = negativeColor,
                onClick = { onNegativeClick?.invoke() },
            )
        }
        if (positiveText != null) {
            ViaTextButton(
                text = positiveText,
                color = positiveColor,
                onClick = { onPositiveClick?.invoke() },
            )
        }
    }
}

/**
 * Shared custom-content form dialog providing Via's standard top 12dp spacer, [ViaDialogHeader],
 * body slot, and [ViaDialogButtonRow], defaulting to `inputMode = true` for proper wide-screen sizing.
 */
@Composable
fun ViaFormDialog(
    onDismissRequest: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
    cancelable: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    blurMode: Int = 1,
    inputMode: Boolean = true,
    maxWidthDp: Dp? = null,
    headerPadding: PaddingValues = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 14.dp),
    headerLeading: (@Composable RowScope.() -> Unit)? = null,
    headerTrailing: (@Composable RowScope.() -> Unit)? = null,
    positiveText: String? = null,
    onPositiveClick: (() -> Unit)? = null,
    negativeText: String? = null,
    onNegativeClick: (() -> Unit)? = onDismissRequest,
    neutralText: String? = null,
    onNeutralClick: (() -> Unit)? = null,
    neutralColor: Color = ViaTheme.colors.dialogButton,
    startActions: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    ViaDialogSurface(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        cancelable = cancelable,
        dismissOnClickOutside = dismissOnClickOutside,
        blurMode = blurMode,
        inputMode = inputMode,
        maxWidthDp = maxWidthDp,
    ) {
        Spacer(Modifier.height(12.dp))
        ViaDialogHeader(
            title = title,
            maxLines = maxLines,
            contentPadding = headerPadding,
            leading = headerLeading,
            trailing = headerTrailing,
        )
        content()
        ViaDialogButtonRow(
            positiveText = positiveText,
            onPositiveClick = onPositiveClick,
            negativeText = negativeText,
            onNegativeClick = onNegativeClick,
            neutralText = neutralText,
            onNeutralClick = onNeutralClick,
            neutralColor = neutralColor,
            startActions = startActions,
        )
    }
}

data class ViaDialogItem(
    val id: Int,
    val text: String,
    val trailingAction: IconAction? = null,
    val onLongClick: (() -> Unit)? = null,
) {
    data class IconAction(
        @DrawableRes val iconRes: Int,
        val contentDescription: String,
        val onClick: () -> Unit,
        val onLongClick: (() -> Unit)? = null,
    )
}

/**
 * Full-featured Via Alert / Choice / Input / Progress dialog matching [dev.ujhhgtg.via.ui.dialog.ViaDialog].
 */
@Composable
fun ViaAlertDialog(
    onDismissRequest: () -> Unit,
    title: String? = null,
    titleIcon: Drawable? = null,
    message: String? = null,
    annotatedMessage: AnnotatedString? = null,
    centered: Boolean = false,
    cancelable: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    blurMode: Int = 1,
    inputMode: Boolean = false,
    maxWidthDp: Dp? = null,
    anchoredAt: IntOffset? = null,
    items: List<ViaDialogItem>? = null,
    accentItems: Boolean = false,
    onItemClick: ((Int) -> Unit)? = null,
    onItemLongClick: ((Int) -> Boolean)? = null,
    singleChoiceItems: List<String>? = null,
    selectedSingleChoice: Int = -1,
    highlightOnlyChoice: Boolean = false,
    onSingleChoiceSelect: ((Int) -> Unit)? = null,
    multiChoiceItems: List<String>? = null,
    initialMultiChoice: Set<Int> = emptySet(),
    checkLabel: String? = null,
    initialChecked: Boolean? = null,
    requireCheck: Boolean = false,
    positiveText: String? = null,
    onPositiveClick: ((selected: IntArray, checked: Boolean) -> Unit)? = null,
    negativeText: String? = null,
    onNegativeClick: (() -> Unit)? = null,
    neutralText: String? = null,
    onNeutralClick: (() -> Unit)? = null,
    onNeutralLongClick: (() -> Unit)? = null,
    onActionDismiss: () -> Unit = onDismissRequest,
    onNegativeResult: ((Boolean) -> Unit)? = null,
    showAboveIme: Boolean = false,
    customContent: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val configuration = LocalConfiguration.current
    val maxListHeight = (configuration.screenHeightDp * 4 / 7).dp
    val compact = anchoredAt != null && (!items.isNullOrEmpty() || !singleChoiceItems.isNullOrEmpty())

    var checked by remember(initialChecked) { mutableStateOf(initialChecked == true) }
    var currentSingle by remember(selectedSingleChoice) { mutableIntStateOf(selectedSingleChoice) }
    val currentMulti = remember(initialMultiChoice) {
        mutableStateListOf<Int>().apply { addAll(initialMultiChoice) }
    }
    val shakeOffset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    fun collectSelected(): IntArray = when {
        multiChoiceItems != null -> currentMulti.sorted().toIntArray()
        singleChoiceItems != null && !highlightOnlyChoice && currentSingle >= 0 -> intArrayOf(currentSingle)
        else -> IntArray(0)
    }

    ViaDialogSurface(
        onDismissRequest = onDismissRequest,
        cancelable = cancelable,
        dismissOnClickOutside = dismissOnClickOutside,
        blurMode = blurMode,
        inputMode = inputMode,
        maxWidthDp = maxWidthDp,
        anchoredAt = anchoredAt,
        showAboveIme = showAboveIme,
    ) {
        Spacer(Modifier.height(12.dp))
        if (title != null) {
            ViaDialogHeader(
                title = title,
                compact = compact,
                centered = centered,
                leading = titleIcon?.let { icon ->
                    {
                        val iconPx = with(density) { 24.dp.roundToPx() }
                        val bmp = remember(icon) { icon.toBitmap(iconPx, iconPx).asImageBitmap() }
                        Image(
                            bitmap = bmp,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                },
            )
        }

        if (message != null || annotatedMessage != null) {
            val hasList = !items.isNullOrEmpty() || !singleChoiceItems.isNullOrEmpty() || !multiChoiceItems.isNullOrEmpty()
            val msgMaxHeight = if (hasList) maxListHeight / 3 else maxListHeight
            val minMsgHeight = if (!hasList && customContent == null) 76.dp else 0.dp
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = minMsgHeight, max = msgMaxHeight)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                val baseStyle = if (compact) ViaTheme.typography.rowSummary else ViaTheme.typography.dialogBody
                SelectionContainer {
                    ViaText(
                        text = annotatedMessage ?: AnnotatedString(message.orEmpty()),
                        style = baseStyle,
                        color = ViaTheme.colors.primaryText,
                        textAlign = if (centered) TextAlign.Center else TextAlign.Start,
                        lineHeight = with(density) { (baseStyle.fontSize.toDp() * 1.17f + 4.dp).toSp() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        if (!items.isNullOrEmpty()) {
            val useAccent = accentItems || !message.isNullOrEmpty() || annotatedMessage != null
            val listMax = if (message != null || annotatedMessage != null) maxListHeight * 2 / 3 else maxListHeight
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = listMax),
            ) {
                itemsIndexed(items) { index, item ->
                    val action = item.trailingAction
                    val rowLongClick: (() -> Unit)? = item.onLongClick?.let { handler ->
                        {
                            onActionDismiss()
                            handler()
                        }
                    } ?: onItemLongClick?.let { handler ->
                        { if (handler(index)) onActionDismiss() }
                    }
                    val label = Modifier.viaClickable(
                        onLongClick = rowLongClick,
                        onClick = {
                            onActionDismiss()
                            onItemClick?.invoke(index)
                        },
                    ).padding(horizontal = 16.dp, vertical = 12.dp)
                    Row(
                        modifier = if (action == null) Modifier.fillMaxWidth()
                        else Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    ) {
                        ViaText(
                            text = item.text,
                            style = ViaTheme.typography.dialogBody,
                            color = if (useAccent) ViaTheme.colors.accent else ViaTheme.colors.primaryText,
                            textAlign = if (centered) TextAlign.Center else TextAlign.Start,
                            modifier = Modifier.weight(1f).then(label),
                        )
                        if (action != null) {
                            ViaIconButton(
                                iconRes = action.iconRes,
                                contentDescription = action.contentDescription,
                                onClick = {
                                    onActionDismiss()
                                    action.onClick()
                                },
                                onLongClick = action.onLongClick?.let { longClick ->
                                    {
                                        onActionDismiss()
                                        longClick()
                                    }
                                },
                                modifier = Modifier.width(48.dp).fillMaxHeight(),
                                size = null,
                                shape = RectangleShape,
                            )
                        }
                    }
                }
            }
        }

        if (!singleChoiceItems.isNullOrEmpty()) {
            val listState = rememberLazyListState(
                initialFirstVisibleItemIndex = selectedSingleChoice.coerceIn(0, (singleChoiceItems.size - 1).coerceAtLeast(0)),
            )
            val listMax = if (message != null || annotatedMessage != null) maxListHeight * 2 / 3 else maxListHeight
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = listMax),
            ) {
                itemsIndexed(singleChoiceItems) { index, label ->
                    val selected = index == currentSingle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (highlightOnlyChoice && selected) Modifier.background(ViaTheme.colors.highlight)
                                else Modifier,
                            )
                            .viaClickable(
                                onLongClick = onItemLongClick?.let { handler ->
                                    { if (handler(index)) onActionDismiss() }
                                },
                                onClick = {
                                    currentSingle = index
                                    if (onSingleChoiceSelect != null) {
                                        onActionDismiss()
                                        onSingleChoiceSelect(index)
                                    }
                                },
                            )
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!highlightOnlyChoice) {
                            ViaCheckbox(checked = selected)
                            Spacer(modifier = Modifier.width(12.dp))
                        }
                        val multiline = !highlightOnlyChoice && '\n' in label
                        ViaText(
                            text = label,
                            style = ViaTheme.typography.dialogBody,
                            color = ViaTheme.colors.primaryText,
                            textAlign = if (highlightOnlyChoice) TextAlign.Center else TextAlign.Start,
                            maxLines = if (multiline || highlightOnlyChoice) Int.MAX_VALUE else 1,
                            overflow = if (multiline || highlightOnlyChoice) TextOverflow.Clip else TextOverflow.MiddleEllipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        if (!multiChoiceItems.isNullOrEmpty()) {
            val listMax = if (message != null || annotatedMessage != null) maxListHeight * 2 / 3 else maxListHeight
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = listMax),
            ) {
                itemsIndexed(multiChoiceItems) { index, label ->
                    val selected = index in currentMulti
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (selected) currentMulti.remove(index) else currentMulti.add(index)
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ViaCheckbox(checked = selected)
                        Spacer(modifier = Modifier.width(12.dp))
                        val multiline = '\n' in label
                        ViaText(
                            text = label,
                            style = ViaTheme.typography.dialogBody,
                            color = ViaTheme.colors.primaryText,
                            maxLines = if (multiline) Int.MAX_VALUE else 1,
                            overflow = if (multiline) TextOverflow.Clip else TextOverflow.MiddleEllipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        customContent?.invoke(this)

        if (checkLabel != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (initialChecked != null) Modifier.clickable { checked = !checked } else Modifier,
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .offset { IntOffset(shakeOffset.value.roundToInt(), 0) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (initialChecked != null) {
                    ViaCheckbox(checked = checked)
                    Spacer(modifier = Modifier.width(8.dp))
                }
                ViaText(
                    text = checkLabel,
                    style = ViaTheme.typography.dialogSecondary,
                    color = ViaTheme.colors.secondaryText,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        ViaDialogButtonRow(
            neutralText = neutralText,
            onNeutralClick = {
                onActionDismiss()
                onNeutralClick?.invoke()
            },
            onNeutralLongClick = onNeutralLongClick?.let { longClick ->
                {
                    onActionDismiss()
                    longClick()
                }
            },
            negativeText = negativeText,
            onNegativeClick = {
                onActionDismiss()
                onNegativeClick?.invoke()
                onNegativeResult?.invoke(checked)
            },
            positiveText = positiveText,
            onPositiveClick = {
                if (requireCheck && !checked) {
                    scope.launch {
                        val px = with(density) { 24.dp.toPx() }
                        val easing = CubicBezierEasing(0.2f, 0.2f, 0.8f, 0.8f)
                        repeat(3) {
                            shakeOffset.animateTo(px, tween(90, easing = easing))
                            shakeOffset.animateTo(0f, tween(90, easing = easing))
                        }
                    }
                } else {
                    onActionDismiss()
                    onPositiveClick?.invoke(collectSelected(), checked)
                }
            },
        )
    }
}

/**
 * Input dialog with one or more Via underlined text fields, matching `ViaDialog.input(...)`.
 */
data class ViaInputFieldSpec(
    val initialText: String = "",
    val hint: String? = null,
    val lines: Int = 1,
    val isPassword: Boolean = false,
)

/**
 * Shared column of underlined [ViaTextField]s used by both [ViaInputDialog]
 * and the imperative [dev.ujhhgtg.via.ui.dialog.ViaDialog] builder.
 */
@Composable
fun ViaDialogInputFields(
    fields: List<ViaInputFieldSpec>,
    values: MutableList<String>,
    modifier: Modifier = Modifier,
    bottomSpacing: Dp = 12.dp,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        fields.forEachIndexed { index, spec ->
            ViaTextField(
                value = values.getOrElse(index) { "" },
                onValueChange = { if (index < values.size) values[index] = it },
                hint = spec.hint,
                singleLine = spec.lines <= 1,
                minLines = spec.lines.coerceAtLeast(1),
                maxLines = if (spec.lines <= 1) 1 else spec.lines.coerceAtLeast(1),
                isPassword = spec.isPassword,
                modifier = Modifier.padding(bottom = bottomSpacing),
            )
        }
    }
}

@Composable
fun ViaInputDialog(
    onDismissRequest: () -> Unit,
    fields: List<ViaInputFieldSpec>,
    title: String? = null,
    message: String? = null,
    positiveText: String,
    onConfirm: (List<String>) -> Unit,
    negativeText: String? = null,
    onNegativeClick: (() -> Unit)? = null,
    neutralText: String? = null,
    onNeutralClick: (() -> Unit)? = null,
    checkLabel: String? = null,
    initialChecked: Boolean? = null,
    onConfirmWithCheck: ((List<String>, Boolean) -> Unit)? = null,
    dismissOnClickOutside: Boolean = true,
    blurMode: Int = 1,
    onActionDismiss: () -> Unit = onDismissRequest,
) {
    val values = remember(fields) {
        mutableStateListOf<String>().apply { fields.forEach { add(it.initialText) } }
    }
    ViaAlertDialog(
        onDismissRequest = onDismissRequest,
        title = title,
        message = message,
        dismissOnClickOutside = dismissOnClickOutside,
        blurMode = blurMode,
        inputMode = true,
        checkLabel = checkLabel,
        initialChecked = initialChecked,
        positiveText = positiveText,
        onPositiveClick = { _, checked ->
            val snapshot = values.toList()
            onConfirm(snapshot)
            onConfirmWithCheck?.invoke(snapshot, checked)
        },
        negativeText = negativeText,
        onNegativeClick = onNegativeClick,
        neutralText = neutralText,
        onNeutralClick = onNeutralClick,
        onActionDismiss = onActionDismiss,
        customContent = {
            ViaDialogInputFields(fields = fields, values = values)
        },
    )
}

/**
 * Shared confirmation dialog for leaving an editor with unsaved changes.
 */
@Composable
fun ViaUnsavedChangesDialog(
    onDismissRequest: () -> Unit,
    onSaveAndExit: () -> Unit,
    onDiscardAndExit: () -> Unit,
) {
    ViaAlertDialog(
        onDismissRequest = onDismissRequest,
        title = stringResource(R.string.message),
        message = stringResource(R.string.modified_content_has_not_been_saved_message),
        positiveText = stringResource(R.string.save_and_exit),
        negativeText = stringResource(R.string.exit),
        onPositiveClick = { _, _ -> onSaveAndExit() },
        onNegativeClick = onDiscardAndExit,
    )
}

/**
 * Progress dialog matching `ViaDialog.progress(...)` + `via_dialog.xml`:
 * 12dp top/bottom dialog spacers + horizontal row (padding 16dp horiz / 4dp vert)
 * with Via's 48dp sweep-gradient spinner and 16dp-spaced 14sp body text.
 */
@Composable
fun ViaProgressDialog(
    text: String,
    onDismissRequest: () -> Unit = {},
    cancelable: Boolean = false,
    dismissOnClickOutside: Boolean = cancelable,
    blurMode: Int = 1,
) {
    ViaDialogSurface(
        onDismissRequest = onDismissRequest,
        cancelable = cancelable,
        dismissOnClickOutside = dismissOnClickOutside,
        blurMode = blurMode,
    ) {
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ViaProgressSpinner()
            Spacer(modifier = Modifier.width(16.dp))
            ViaText(
                text = text,
                style = ViaTheme.typography.dialogBody,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(12.dp))
    }
}

/**
 * Declarative dialog host allowing imperative callbacks (e.g. from browser/installer logic)
 * to push Compose dialogs cleanly onto the active Compose tree.
 */
class ViaDialogHostState {
    private var nextId = 1L

    data class DialogEntry(val id: Long, val content: @Composable (dismiss: () -> Unit) -> Unit)

    fun show(content: @Composable (dismiss: () -> Unit) -> Unit): () -> Unit {
        val id = nextId++
        val entry = DialogEntry(id, content)
        currentEntries.add(entry)
        return { currentEntries.removeAll { it.id == id } }
    }

    fun dismiss(id: Long) {
        currentEntries.removeAll { it.id == id }
    }

    fun dismissAll() {
        currentEntries.clear()
    }

    val currentEntries: List<DialogEntry>
        field = mutableStateListOf<DialogEntry>()
}

@Composable
fun ViaDialogHost(state: ViaDialogHostState) {
    state.currentEntries.forEach { entry ->
        androidx.compose.runtime.key(entry.id) {
            entry.content { state.dismiss(entry.id) }
        }
    }
}
