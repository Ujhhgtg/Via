package dev.ujhhgtg.via.ui.screens.downloads

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.webkit.URLUtil
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.browser.UrlClipboard
import dev.ujhhgtg.via.browser.UrlParser
import dev.ujhhgtg.via.common.LocalNetworkAccess
import dev.ujhhgtg.via.common.httpClient
import dev.ujhhgtg.via.data.BrowserPreferences
import dev.ujhhgtg.via.downloads.DownloadCoordinator
import dev.ujhhgtg.via.downloads.DownloadDataUrl
import dev.ujhhgtg.via.downloads.DownloadFiles
import dev.ujhhgtg.via.downloads.DownloadMimeTypes
import dev.ujhhgtg.via.downloads.DownloadPackageArchive
import dev.ujhhgtg.via.downloads.DownloadPresentation
import dev.ujhhgtg.via.downloads.DownloadPreviews
import dev.ujhhgtg.via.downloads.DownloadRecord
import dev.ujhhgtg.via.downloads.DownloadRequest
import dev.ujhhgtg.via.downloads.DownloadService
import dev.ujhhgtg.via.downloads.DownloadStreamRegistry
import dev.ujhhgtg.via.downloads.DownloadOpenWith
import dev.ujhhgtg.via.ui.components.findActivity
import dev.ujhhgtg.via.downloads.SplitPackageInstallerActivity
import dev.ujhhgtg.via.engine.Engines
import dev.ujhhgtg.via.tools.QrBitmaps
import dev.ujhhgtg.via.ui.components.LocalViaToast
import dev.ujhhgtg.via.ui.components.ViaAlertDialog
import dev.ujhhgtg.via.ui.components.ViaCheckbox
import dev.ujhhgtg.via.ui.components.ViaDialogItem
import dev.ujhhgtg.via.ui.components.ViaFastScrollBar
import dev.ujhhgtg.via.ui.components.ViaFormDialog
import dev.ujhhgtg.via.ui.components.ViaIconButton
import dev.ujhhgtg.via.ui.components.ViaInputDialog
import dev.ujhhgtg.via.ui.components.ViaInputFieldSpec
import dev.ujhhgtg.via.ui.components.popupAnchor
import dev.ujhhgtg.via.ui.components.ViaSettingsEmptyState
import dev.ujhhgtg.via.ui.components.ViaSettingsScaffold
import dev.ujhhgtg.via.ui.components.ViaSkinIcon
import dev.ujhhgtg.via.ui.components.ViaText
import dev.ujhhgtg.via.ui.components.ViaTextButton
import dev.ujhhgtg.via.ui.components.ViaTextField
import dev.ujhhgtg.via.ui.navigation.LocalNavigator
import dev.ujhhgtg.via.ui.navigation.LocalViaBrowserBridge
import dev.ujhhgtg.via.ui.navigation.ViaRoute
import dev.ujhhgtg.via.ui.screens.records.RecordsBottomAction
import dev.ujhhgtg.via.ui.screens.records.ViaDateSectionHeader
import dev.ujhhgtg.via.ui.screens.records.ViaRecordsActionBar
import dev.ujhhgtg.via.ui.screens.records.ViaRecordsSearchPill
import dev.ujhhgtg.via.ui.screens.records.formatDateHeader
import dev.ujhhgtg.via.ui.theme.ViaDimensions
import dev.ujhhgtg.via.ui.theme.ViaTheme
import io.ktor.client.request.head
import io.ktor.client.request.header
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds

private fun downloadIconRes(record: DownloadRecord): Int = when {
    record.isAndroidPackage -> R.drawable.robot
    record.mimeType?.startsWith("audio/") == true -> R.drawable.music_note
    record.mimeType?.startsWith("video/") == true -> R.drawable.play_boxed
    record.mimeType?.startsWith("image/") == true -> R.drawable.image_frame
    record.mimeType?.startsWith("text/") == true || record.mimeType?.contains("document") == true || record.mimeType == "application/pdf" -> R.drawable.document
    record.mimeType?.contains("zip") == true || record.mimeType?.contains("compress") == true -> R.drawable.mouse
    else -> R.drawable.page
}

/** Drag along the checkbox edge, or long press anywhere in a row to start a range. */
private fun Modifier.downloadSelection(
    state: LazyListState,
    records: List<DownloadRecord>,
    selected: MutableSet<Long>,
    direction: LayoutDirection,
): Modifier = pointerInput(state, records, direction) {
    val indices = records.withIndex().associate { it.value.id to it.index }
    val edge = 56.dp.toPx()
    val side = 48.dp.toPx()
    fun indexAt(y: Float): Int? {
        val item = state.layoutInfo.visibleItemsInfo.firstOrNull { y >= it.offset && y < it.offset + it.size }
        return (item?.key as? Long)?.let(indices::get)
    }
    coroutineScope {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val fromEdge = if (direction == LayoutDirection.Rtl) down.position.x < side else down.position.x > size.width - side
            val start = if (fromEdge) {
                // Claim the checkbox gesture before LazyColumn starts its own drag.
                var change = down
                while (kotlin.math.abs(change.position.y - down.position.y) < viewConfiguration.touchSlop) {
                    change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                        ?: return@awaitEachGesture
                    if (!change.pressed || change.isConsumed) return@awaitEachGesture
                }
                change.consume()
                change
            } else {
                awaitLongPressOrCancellation(down.id)
            } ?: return@awaitEachGesture
            val first = indexAt(start.position.y) ?: return@awaitEachGesture
            val original = selected.toSet()
            val check = records[first].id !in original
            var last = first
            fun selectThrough(index: Int) {
                val range = minOf(first, index)..maxOf(first, index)
                for (position in minOf(last, index)..maxOf(last, index)) {
                    val id = records[position].id
                    val checked = if (position in range) check else id in original
                    if (checked) selected.add(id) else selected.remove(id)
                }
                last = index
            }
            selectThrough(first)
            var y = start.position.y
            val height = size.height.toFloat()
            val scroll = this@coroutineScope.launch {
                while (true) {
                    delay(25.milliseconds)
                    val delta = (y - height + edge).coerceAtLeast(0f) - (edge - y).coerceAtLeast(0f)
                    if (delta != 0f) {
                        state.scrollBy(delta.coerceIn(-edge, edge) / 2f)
                        indexAt(y.coerceIn(0f, height - 1f))?.let(::selectThrough)
                    }
                }
            }
            try {
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                    change.consume()
                    if (!change.pressed) break
                    y = change.position.y
                    indexAt(y)?.let(::selectThrough)
                }
            } finally {
                scroll.cancel()
            }
        }
    }
}

@Composable
fun DownloadsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val navigator = LocalNavigator.current
    val bridge = LocalViaBrowserBridge.current
    val toast = LocalViaToast.current
    val scope = rememberCoroutineScope()
    val coordinator = remember(context) { DownloadCoordinator.get(context) }

    var query by remember { mutableStateOf("") }
    var filter by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf(false) }
    val selectedIds = remember { mutableStateSetOf<Long>() }
    var menuAnchor by remember { mutableStateOf(IntOffset.Zero) }
    val previewVersions = remember { mutableStateMapOf<Long, Int>() }
    val previews = remember(context) {
        DownloadPreviews(context) { id -> previewVersions[id] = (previewVersions[id] ?: 0) + 1 }
    }
    DisposableEffect(previews) {
        previews.enabled = true
        onDispose { previews.close() }
    }
    var allRecords by remember(coordinator) { mutableStateOf(coordinator.list()) }

    var pendingDestination by remember { mutableStateOf<DownloadRecord?>(null) }
    var reselectPrompt by remember { mutableStateOf<DownloadRecord?>(null) }
    var showNewDownloadDialog by remember { mutableStateOf(false) }
    var actionTarget by remember { mutableStateOf<DownloadRecord?>(null) }
    var actionQrText by remember { mutableStateOf<String?>(null) }
    var qrDialog by remember { mutableStateOf<Pair<String, String>?>(null) }
    var renameTarget by remember { mutableStateOf<DownloadRecord?>(null) }
    var redownloadTarget by remember { mutableStateOf<DownloadRecord?>(null) }
    var deleteTargets by remember { mutableStateOf<Pair<List<DownloadRecord>, Boolean>?>(null) }

    DisposableEffect(coordinator) {
        val listener: (DownloadRecord) -> Unit = { allRecords = coordinator.list() }
        coordinator.addListener(listener)
        allRecords = coordinator.list()
        onDispose { coordinator.removeListener(listener) }
    }

    fun resumePermitted(record: DownloadRecord, redownload: Boolean, prompt: Boolean) {
        val prepared = DownloadFiles.prepare(context, record, BrowserPreferences(context).downloadDirectory)
        when (prepared.status) {
            2 -> { toast.show(resources.getString(R.string.download_failed)); return }
            3 -> { if (prompt) reselectPrompt = record; return }
        }
        if (record.id == 0L) {
            val ready = prepared.record
            runCatching {
                coordinator.enqueue(
                    DownloadRequest(
                        ready.url.orEmpty(),
                        fileName = ready.name,
                        mimeType = ready.mimeType,
                        path = ready.path,
                        fileUri = ready.fileUri,
                        directory = ready.path,
                    ),
                )
            }.onFailure { toast.show(resources.getString(R.string.download_failed)) }
        } else {
            if (prepared.status == 1) coordinator.saveDestination(prepared.record)
            DownloadService.start(
                context,
                if (redownload) DownloadService.ACTION_REDOWNLOAD else DownloadService.ACTION_RESUME,
                record.id,
            )
        }
    }

    fun resumeRecord(record: DownloadRecord, redownload: Boolean = false, prompt: Boolean = true) {
        LocalNetworkAccess.check(context, record.url.orEmpty()) { allowed ->
            if (allowed) resumePermitted(record, redownload, prompt)
            else toast.show(resources.getString(R.string.title_permission_denied))
        }
    }

    val directoryPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            BrowserPreferences(context).downloadDirectory = uri.toString()
            pendingDestination?.let { resumeRecord(it, prompt = false) }
            pendingDestination = null
        }
    }

    fun openRecord(record: DownloadRecord, choose: Boolean = false) {
        if (!DownloadFiles.exists(context, record)) {
            toast.show(resources.getString(R.string.file_does_not_exist))
            return
        }
        val uri = DownloadFiles.uri(context, record) ?: return
        scope.launch {
            val kind = withContext(Dispatchers.IO) {
                runCatching { DownloadPackageArchive.kind(context.applicationContext, uri) }
                    .getOrDefault(DownloadPackageArchive.Kind.OTHER)
            }
            if (choose) {
                val activity = context.findActivity() ?: return@launch
                DownloadOpenWith.show(activity, record, kind == DownloadPackageArchive.Kind.APK) {
                    navigator.push(ViaRoute.PdfViewer(uri.toString(), record.name))
                }
                return@launch
            }
            if (kind == DownloadPackageArchive.Kind.BUNDLE) {
                context.startActivity(SplitPackageInstallerActivity.intent(context, uri))
                return@launch
            }
            @Suppress("DEPRECATION")
            val intent = if (kind == DownloadPackageArchive.Kind.APK) {
                Intent(Intent.ACTION_INSTALL_PACKAGE)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } else {
                DownloadFiles.openIntent(context, record) ?: return@launch
            }
            if (runCatching { context.startActivity(intent) }.isSuccess) return@launch
            if (runCatching { context.startActivity(Intent.createChooser(intent, record.name)) }.isSuccess) return@launch
            if (record.mimeType == "application/pdf") navigator.push(ViaRoute.PdfViewer(uri.toString(), record.name))
            else toast.show(resources.getString(R.string.open_file_failed))
        }
    }

    fun shareRecord(record: DownloadRecord) {
        val uri = DownloadFiles.uri(context, record)
        val fileIntent = uri?.takeIf { DownloadFiles.exists(context, record) }?.let {
            Intent(Intent.ACTION_SEND).setType(record.mimeType ?: "*/*").putExtra(Intent.EXTRA_STREAM, it)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).apply { clipData = ClipData.newRawUri(record.name, it) }
        }
        val intent = fileIntent ?: record.url?.takeIf(String::isNotEmpty)?.let {
            Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, it)
        } ?: return
        runCatching { context.startActivity(Intent.createChooser(intent, null)) }
    }

    val records = remember(allRecords, query, filter) {
        val term = query.trim()
        allRecords.filter {
            (filter == 0 || DownloadPresentation.category(it) == filter) &&
                (term.isEmpty() || it.name.contains(term, ignoreCase = true))
        }
    }

    val sections = remember(records) {
        val zone = ZoneId.systemDefault()
        records.groupBy { Instant.ofEpochSecond(it.createdAt).atZone(zone).toLocalDate() }
    }

    LaunchedEffect(records) {
        selectedIds.retainAll(records.map { it.id }.toSet())
        if (editing && records.isEmpty()) editing = false
    }

    val filterCategories = remember {
        listOf(
            0 to R.string.download_filter_all,
            6 to R.string.download_filter_documents,
            5 to R.string.download_filter_archives,
            3 to R.string.download_filter_apk,
            7 to R.string.download_filter_images,
            2 to R.string.download_filter_video,
            1 to R.string.download_filter_audio,
            8 to R.string.download_filter_others,
        )
    }

    fun finishEdit() {
        editing = false
        selectedIds.clear()
    }

    BackHandler(enabled = editing) { finishEdit() }

    val listState = rememberLazyListState()

    ViaSettingsScaffold(
        title = stringResource(R.string.action_downloads),
        onBack = { if (editing) finishEdit() else onBack() },
    ) { bottomPadding ->
        Column(modifier = Modifier.fillMaxSize()) {
            ViaRecordsSearchPill(
                listState = listState,
                bottomMargin = 4.dp,
                query = query,
                hint = stringResource(R.string.search_hint),
                onQueryChange = {
                    query = it
                    selectedIds.clear()
                },
            )

            if (records.isNotEmpty() || filter != 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    filterCategories.forEach { (catId, labelRes) ->
                        val active = filter == catId
                        val shape = RoundedCornerShape(ViaDimensions.CornerRadius)
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                                .widthIn(min = 48.dp)
                                .height(28.dp)
                                .clip(shape)
                                .border(1.dp, if (active) ViaTheme.colors.accent else ViaTheme.colors.controlStroke, shape)
                                .clickable {
                                    if (filter != catId) {
                                        filter = catId
                                        selectedIds.clear()
                                    }
                                }
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            BasicText(
                                text = stringResource(labelRes),
                                style = ViaTheme.typography.rowSummary.copy(
                                    fontSize = 11.sp,
                                    color = if (active) ViaTheme.colors.accent else ViaTheme.colors.primaryText,
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                if (records.isEmpty()) {
                    ViaSettingsEmptyState()
                } else {
                    val selection = if (editing) {
                        Modifier.downloadSelection(listState, records, selectedIds, LocalLayoutDirection.current)
                    } else Modifier
                    LazyColumn(state = listState, modifier = Modifier.fillMaxSize().then(selection)) {
                        sections.forEach { (day, rows) ->
                            stickyHeader(key = "date:$day", contentType = "date") {
                                ViaDateSectionHeader(formatDateHeader(rows.first().createdAt * 1000L))
                            }
                            items(rows, key = { it.id }) { record ->
                                val isSelected = record.id in selectedIds
                                var anchor by remember { mutableStateOf(IntOffset.Zero) }
                                val description = if (isSelected) R.string.accessibility_selected else R.string.accessibility_not_selected
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onGloballyPositioned { anchor = it.popupAnchor() }
                                        .semantics { if (editing) stateDescription = resources.getString(description) }
                                        .combinedClickable(
                                            onClick = {
                                                if (editing) {
                                                    if (isSelected) selectedIds.remove(record.id) else selectedIds.add(record.id)
                                                } else if (record.isComplete) {
                                                    openRecord(record)
                                                }
                                            },
                                            onLongClick = if (editing) null else {
                                                {
                                                    actionQrText = null
                                                    menuAnchor = anchor
                                                    actionTarget = record
                                                    if (record.isComplete && record.totalSize <= 204800 && record.mimeType?.startsWith("image/") == true) {
                                                        val appCtx = context.applicationContext
                                                        scope.launch {
                                                            val decoded = withContext(Dispatchers.IO) {
                                                                val bmp = record.fileUri?.let { u ->
                                                                    appCtx.contentResolver.openInputStream(u)?.use(BitmapFactory::decodeStream)
                                                                }
                                                                if (bmp == null) "" else try {
                                                                    QrBitmaps.decode(bmp).orEmpty()
                                                                } finally {
                                                                    if (!bmp.isRecycled) bmp.recycle()
                                                                }
                                                            }
                                                            if (actionTarget?.id == record.id && decoded.isNotEmpty()) {
                                                                actionQrText = decoded
                                                            }
                                                        }
                                                    }
                                                }
                                            },
                                        )
                                        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    val previewVersion = previewVersions[record.id]
                                    val preview = remember(record, previewVersion) { previews.icon(record) }
                                    if (preview != null) {
                                        val bitmap = remember(preview) { preview.toBitmap().asImageBitmap() }
                                        Image(bitmap, null, Modifier.size(24.dp))
                                    } else {
                                        ViaSkinIcon(
                                            resId = downloadIconRes(record),
                                            contentDescription = null,
                                            tint = ViaTheme.colors.primaryText,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                                        BasicText(
                                            text = record.name.ifEmpty { record.url.orEmpty() },
                                            style = ViaTheme.typography.rowTitle.copy(color = ViaTheme.colors.primaryText),
                                            maxLines = 1,
                                            overflow = TextOverflow.MiddleEllipsis,
                                        )
                                        if (record.isActive) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            val frac = if (record.totalSize > 0) {
                                                (record.downloadedSize.toFloat() / record.totalSize).coerceIn(0f, 1f)
                                            } else 1f
                                            val trackColor = ViaTheme.colors.controlStroke
                                            val progressStartColor = ViaTheme.colors.accentPressed
                                            val progressEndColor = ViaTheme.colors.accent
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(2.dp)
                                                    .drawBehind {
                                                        val radius = CornerRadius(2.dp.toPx())
                                                        drawRoundRect(color = trackColor, cornerRadius = radius)
                                                        val fillWidth = size.width * frac
                                                        if (fillWidth > 0f) {
                                                            val rtl = layoutDirection == LayoutDirection.Rtl
                                                            val clipLeft = if (rtl) size.width - fillWidth else 0f
                                                            val clipRight = if (rtl) size.width else fillWidth
                                                            clipRect(left = clipLeft, right = clipRight) {
                                                                drawRoundRect(
                                                                    brush = Brush.horizontalGradient(
                                                                        listOf(progressStartColor, progressEndColor),
                                                                    ),
                                                                    cornerRadius = radius,
                                                                )
                                                            }
                                                        }
                                                    },
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                        } else {
                                            Spacer(modifier = Modifier.height(4.dp))
                                        }
                                        BasicText(
                                            text = DownloadPresentation.detail(context, record, coordinator.speed(record.id)),
                                            style = ViaTheme.typography.rowSummary.copy(fontSize = 11.sp, color = ViaTheme.colors.secondaryText),
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (editing) {
                                        Spacer(Modifier.width(20.dp))
                                        ViaCheckbox(checked = isSelected)
                                    } else if (!record.isComplete) {
                                        Spacer(Modifier.width(8.dp))
                                        ViaIconButton(
                                            iconRes = if (record.isActive) R.drawable.pause_circle else R.drawable.download_circle,
                                            contentDescription = stringResource(if (record.isActive) R.string.download_action_pause else R.string.download_action_resume),
                                            size = 48.dp,
                                            iconSize = 24.dp,
                                            onClick = {
                                                if (record.isActive) DownloadService.start(context, DownloadService.ACTION_PAUSE, record.id)
                                                else resumeRecord(record)
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    ViaFastScrollBar(listState = listState)
                }
            }

            if (editing) {
                val allSel = records.isNotEmpty() && selectedIds.size == records.size
                ViaRecordsActionBar(
                    left = listOf(
                        RecordsBottomAction(stringResource(if (allSel) R.string.cancel_all else R.string.select_all)) {
                            if (allSel) selectedIds.clear() else {
                                selectedIds.clear()
                                selectedIds.addAll(records.map { it.id })
                            }
                        },
                        RecordsBottomAction(
                            if (selectedIds.isEmpty()) stringResource(R.string.action_delete) else stringResource(R.string.delete_hint, selectedIds.size),
                            enabled = selectedIds.isNotEmpty(),
                            danger = true,
                        ) { deleteTargets = records.filter { it.id in selectedIds } to true },
                    ),
                    right = listOf(RecordsBottomAction(stringResource(R.string.done)) { finishEdit() }),
                    bottomPadding = bottomPadding,
                )
            } else {
                ViaRecordsActionBar(
                    left = listOf(RecordsBottomAction(stringResource(R.string.action_new)) { showNewDownloadDialog = true }),
                    right = listOf(RecordsBottomAction(stringResource(R.string.action_edit), enabled = records.isNotEmpty()) { editing = true }),
                    bottomPadding = bottomPadding,
                )
            }
        }
    }

    if (showNewDownloadDialog) {
        ViaInputDialog(
            onDismissRequest = { showNewDownloadDialog = false },
            title = stringResource(R.string.action_new),
            fields = listOf(
                ViaInputFieldSpec("https://", stringResource(R.string.hint_url), 1),
                ViaInputFieldSpec("", stringResource(R.string.file_name), 1),
            ),
            positiveText = stringResource(R.string.action_download_file),
            negativeText = stringResource(android.R.string.cancel),
            onConfirm = { vals ->
                val url = vals.getOrNull(0)?.trim().orEmpty()
                if (!URLUtil.isNetworkUrl(url) || !UrlParser(url).isValid) {
                    toast.show(resources.getString(R.string.cannot_work))
                    return@ViaInputDialog
                }
                val fileName = vals.getOrNull(1)?.trim().orEmpty().ifEmpty { DownloadFiles.name(url, null, null) }
                val mime = DownloadMimeTypes.mime(fileName.substringAfterLast('.', ""), "application/octet-stream")
                resumeRecord(
                    DownloadRecord(
                        name = fileName,
                        url = url,
                        mimeType = mime,
                        path = BrowserPreferences(context).downloadDirectory,
                        chunks = 8,
                        flags = 1,
                    ),
                )
            },
        )
    }

    reselectPrompt?.let { record ->
        val dir = BrowserPreferences(context).downloadDirectory
        if (!dir.startsWith("content://")) {
            reselectPrompt = null
        } else {
            ViaAlertDialog(
                onDismissRequest = { reselectPrompt = null },
                title = stringResource(R.string.title_permission_denied),
                message = stringResource(R.string.message_reselect_download_location),
                positiveText = stringResource(android.R.string.ok),
                negativeText = stringResource(android.R.string.cancel),
                onPositiveClick = { _, _ ->
                    pendingDestination = record
                    runCatching { directoryPicker.launch(dir.toUri()) }
                },
            )
        }
    }

    actionTarget?.let { record ->
        val actions = buildList {
            if (record.isComplete) {
                add(ViaDialogItem(1, stringResource(R.string.open_with)))
                add(ViaDialogItem(2, stringResource(R.string.rename)))
            }
            if (!record.isActive && !record.url.isNullOrEmpty()) {
                add(ViaDialogItem(3, stringResource(R.string.action_re_download)))
            }
            val recordUrl = record.url.orEmpty()
            if (recordUrl.isNotEmpty()) {
                add(
                    ViaDialogItem(
                        id = 4,
                        text = stringResource(R.string.action_copy_download_link),
                        onLongClick = UrlClipboard.decodedCopyAction(context, recordUrl, toast = toast, label = null),
                    ),
                )
            }
            if (!actionQrText.isNullOrEmpty()) {
                add(ViaDialogItem(5, stringResource(R.string.scan_qr_code)))
            }
            add(ViaDialogItem(6, stringResource(R.string.action_share)))
            add(ViaDialogItem(7, stringResource(R.string.action_delete)))
        }
        ViaAlertDialog(
            onDismissRequest = { actionTarget = null },
            anchoredAt = menuAnchor,
            items = actions,
            onItemClick = { pos ->
                when (actions[pos].id) {
                    1 -> openRecord(record, choose = true)
                    2 -> renameTarget = record
                    3 -> redownloadTarget = record
                    4 -> UrlClipboard.copy(context, record.url.orEmpty(), decoded = false, toast = toast, label = null)
                    5 -> actionQrText?.let { qrDialog = record.name to it }
                    6 -> shareRecord(record)
                    7 -> deleteTargets = listOf(record) to false
                }
            },
        )
    }

    qrDialog?.let { (name, decoded) ->
        val isUrl = URLUtil.isNetworkUrl(decoded)
        ViaAlertDialog(
            onDismissRequest = { qrDialog = null },
            title = name,
            message = decoded,
            positiveText = stringResource(android.R.string.ok),
            neutralText = stringResource(if (isUrl) R.string.open else R.string.action_copy_text),
            onNeutralClick = {
                if (isUrl) bridge.openUrl(decoded, 0)
                else {
                    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                        .setPrimaryClip(ClipData.newPlainText(null, decoded))
                    toast.show(resources.getString(R.string.toast_copy_text_successful))
                }
            },
        )
    }

    renameTarget?.let { record ->
        ViaInputDialog(
            onDismissRequest = { renameTarget = null },
            title = stringResource(R.string.rename),
            fields = listOf(ViaInputFieldSpec(record.name, record.name, 1)),
            positiveText = stringResource(android.R.string.ok),
            negativeText = stringResource(android.R.string.cancel),
            onConfirm = { vals ->
                val name = vals.firstOrNull()?.trim().orEmpty()
                if (name.isNotEmpty() && !record.name.equals(name, true)) {
                    runCatching { coordinator.rename(record.id, name) }
                        .onFailure { toast.show(resources.getString(R.string.download_failed)) }
                    allRecords = coordinator.list()
                }
            },
        )
    }

    redownloadTarget?.let { record ->
        ViaAlertDialog(
            onDismissRequest = { redownloadTarget = null },
            title = stringResource(R.string.action_re_download),
            message = stringResource(R.string.message_re_download, record.name),
            positiveText = stringResource(android.R.string.ok),
            negativeText = stringResource(android.R.string.cancel),
            onPositiveClick = { _, _ ->
                var retry = record
                if (DownloadFiles.exists(context, record) && !DownloadFiles.remove(context, record)) {
                    val cur = BrowserPreferences(context).downloadDirectory
                    if (cur == record.path) return@ViaAlertDialog
                    retry = record.copy(path = cur, fileUri = null)
                }
                resumeRecord(retry, redownload = true, prompt = true)
            },
        )
    }

    deleteTargets?.let { (targets, multiple) ->
        ViaAlertDialog(
            onDismissRequest = { deleteTargets = null },
            title = stringResource(R.string.action_delete),
            message = if (multiple) stringResource(R.string.message_delete_selected_download_tasks, targets.size)
            else stringResource(if (targets[0].isComplete) R.string.message_delete_downloaded_task else R.string.message_delete_downloading_task),
            checkLabel = if (multiple || targets[0].isComplete) stringResource(R.string.message_delete_downloaded_file) else null,
            initialChecked = if (multiple || targets[0].isComplete) false else null,
            positiveText = stringResource(android.R.string.ok),
            negativeText = stringResource(android.R.string.cancel),
            onPositiveClick = { _, deleteFile ->
                targets.forEach { rec ->
                    if (coordinator.delete(rec.id, deleteFile || !rec.isComplete)) {
                        scope.launch {
                            delay(500L.milliseconds)
                            DownloadService.cancelTaskNotification(context, rec.id)
                        }
                    }
                }
                if (multiple) finishEdit()
                allRecords = coordinator.list()
            },
        )
    }
}

// --- Pure Compose Download Confirmation Dialog ---

@Composable
fun DownloadConfirmationDialog(
    initialRequest: DownloadRequest,
    initialLength: Long,
    onDismiss: () -> Unit,
    onConfirm: (DownloadRequest) -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val toast = LocalViaToast.current
    val isDataUrl = initialRequest.url.startsWith("data:")
    val overwritable = initialRequest.fileName == null

    var request by remember(initialRequest) {
        var r = initialRequest
        if (isDataUrl) {
            val mime = if (r.mimeType.isNullOrEmpty() || r.mimeType.contains("/*") || r.mimeType == "application/octet-stream") {
                DownloadDataUrl.mime(r.url)
            } else r.mimeType
            val ext = DownloadMimeTypes.extension(mime)
            var name = r.fileName
            if (name.isNullOrEmpty()) name = UUID.randomUUID().toString().replace("-", "") + (ext?.let { ".$it" } ?: "")
            else if (name.indexOf('.', maxOf(0, name.length - 7)) < 0 && ext != null) name += ".$ext"
            r = r.copy(mimeType = mime, fileName = name)
        }
        if (r.fileName == null) {
            val name = DownloadFiles.name(r.url, r.contentDisposition, r.mimeType)
            r = r.copy(fileName = name, mimeType = if (name.endsWith(".apk")) "application/vnd.android.package-archive" else r.mimeType)
        }
        mutableStateOf(r)
    }

    var fileName by remember(request.fileName) { mutableStateOf(request.fileName.orEmpty()) }
    var length by remember(initialLength) {
        mutableLongStateOf(if (isDataUrl && initialLength <= 0) DownloadDataUrl.estimatedSize(initialRequest.url) else initialLength)
    }
    var showLinkActions by remember { mutableStateOf(!isDataUrl || length <= 1_019_904) }
    var submitted by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            if (!submitted) request.streamId?.let(DownloadStreamRegistry::close)
        }
    }

    LaunchedEffect(initialRequest.url) {
        if (URLUtil.isNetworkUrl(request.url) && length <= 0 && request.streamId == null) {
            val allowed = kotlinx.coroutines.suspendCancellableCoroutine { cont ->
                LocalNetworkAccess.check(context, request.url) { permitted ->
                    if (cont.isActive) cont.resumeWith(Result.success(permitted))
                }
            }
            if (!allowed) return@LaunchedEffect
            val meta = withContext(Dispatchers.IO) {
                val cookie = Engines.backend.cookies.get(request.url)
                try {
                    val resp = httpClient.head(request.url) {
                        cookie?.let { header("Cookie", it) }
                        header("Referer", request.url)
                        request.userAgent?.let { header("User-Agent", it) }
                    }
                    resp.takeIf { it.status.value == 200 }?.headers?.let {
                        Triple(it["Content-Length"]?.toLongOrNull() ?: -1L, it["Content-Type"]?.substringBefore(';'), it["Content-Disposition"])
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
            }
            if (meta != null) {
                length = meta.first
                var next = request.copy(
                    mimeType = meta.second ?: request.mimeType,
                    contentDisposition = meta.third ?: request.contentDisposition,
                )
                if (overwritable) {
                    val name = DownloadFiles.name(next.url, next.contentDisposition, next.mimeType)
                    next = next.copy(fileName = name, mimeType = if (name.endsWith(".apk")) "application/vnd.android.package-archive" else next.mimeType)
                    fileName = name
                }
                request = next
                showLinkActions = length <= 64_198_568
            }
        }
    }

    ViaFormDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.dialog_download),
        maxLines = 1,
        dismissOnClickOutside = false,
        startActions = if (showLinkActions) {
            {
                ViaTextButton(
                    text = stringResource(android.R.string.copy),
                    onClick = {
                        UrlClipboard.copy(context, request.url, decoded = false, toast = toast, label = null)
                        onDismiss()
                    },
                    onLongClick = UrlClipboard.decodedCopyAction(context, request.url, toast = toast, label = null, afterCopy = onDismiss),
                )
                ViaTextButton(
                    text = stringResource(R.string.action_share),
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent.createChooser(
                                    Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, request.url),
                                    resources.getString(R.string.action_share),
                                ),
                            )
                        }
                        onDismiss()
                    },
                )
            }
        } else null,
        negativeText = stringResource(android.R.string.cancel),
        onNegativeClick = onDismiss,
        positiveText = stringResource(android.R.string.ok),
        onPositiveClick = {
            val trimmed = fileName.trim()
            val dot = trimmed.lastIndexOf('.')
            val mime = if (dot >= 0) DownloadMimeTypes.mime(trimmed.substring(dot + 1), "application/octet-stream") else request.mimeType
            val confirmed = request.copy(fileName = trimmed, mimeType = mime, contentLength = length)
            LocalNetworkAccess.check(context, confirmed.url) { allowed ->
                if (!allowed) {
                    toast.show(resources.getString(R.string.title_permission_denied))
                } else {
                    submitted = true
                    onConfirm(confirmed)
                    onDismiss()
                }
            }
        },
    ) {
        ViaTextField(
            value = fileName,
            onValueChange = { fileName = it },
            hint = stringResource(R.string.file_name),
            singleLine = true,
            modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp),
        )
        ViaText(
            text = stringResource(R.string.file_size, DownloadPresentation.size(length)),
            style = ViaTheme.typography.dialogSecondary,
            color = ViaTheme.colors.secondaryText,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
        )
    }
}
