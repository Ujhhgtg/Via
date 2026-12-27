package dev.ujhhgtg.via.ui.screens.tools

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Environment
import android.os.SystemClock
import android.provider.OpenableColumns
import android.provider.Settings
import android.util.Size as AndroidSize
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceOrientedMeteringPointFactory
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.viewfinder.compose.MutableCoordinateTransformer
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.common.ImagePickerContract
import dev.ujhhgtg.via.downloads.DownloadFiles
import dev.ujhhgtg.via.home.HomeFavoriteIcons
import dev.ujhhgtg.via.tools.AddToHomeScreen
import dev.ujhhgtg.via.tools.PdfViewer
import dev.ujhhgtg.via.tools.QrBitmaps
import dev.ujhhgtg.via.tools.QrFrameDecoder
import dev.ujhhgtg.via.tools.ScannerImageContract
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import dev.ujhhgtg.via.translation.TextTranslationClient
import dev.ujhhgtg.via.translation.TranslationLanguage
import dev.ujhhgtg.via.translation.TranslationResult
import dev.ujhhgtg.via.ui.components.LocalViaToast
import dev.ujhhgtg.via.ui.components.ViaAlertDialog
import dev.ujhhgtg.via.ui.components.ViaBrowserOverlay
import dev.ujhhgtg.via.ui.components.ViaDialogSurface
import dev.ujhhgtg.via.ui.components.ViaFormDialog
import dev.ujhhgtg.via.ui.components.ViaIconButton
import dev.ujhhgtg.via.ui.components.ViaLoadingBar
import dev.ujhhgtg.via.ui.components.ViaSkinIcon
import dev.ujhhgtg.via.ui.components.ViaSystemBarIcons
import dev.ujhhgtg.via.ui.components.ViaText
import dev.ujhhgtg.via.ui.components.ViaTextField
import dev.ujhhgtg.via.ui.components.ViaToolbar
import dev.ujhhgtg.via.ui.components.findActivity
import dev.ujhhgtg.via.ui.theme.ViaDimensions
import dev.ujhhgtg.via.ui.theme.ViaTheme
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// --- PDF Viewer Screen ---

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun PdfViewerScreen(
    uriString: String,
    initialTitle: String,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val toast = LocalViaToast.current
    val isDark = ViaTheme.isDark
    ViaSystemBarIcons(lightStatus = !isDark)

    val uri = remember(uriString) { uriString.toUri() }
    val displayTitle = remember(uri, initialTitle) {
        initialTitle.takeIf(String::isNotEmpty)
            ?: (if (uri.scheme == "content") {
                runCatching {
                    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                        if (it.moveToFirst()) it.getString(0) else null
                    }
                }.getOrNull()
            } else null)
            ?: uri.lastPathSegment
            ?: resources.getString(R.string.action_preview)
    }

    var pageLabel by remember { mutableStateOf("") }
    var counterVisible by remember { mutableStateOf(false) }
    val viewer = remember(context, uri) { PdfViewer(context) }
    val scope = rememberCoroutineScope()
    var hideJob by remember { mutableStateOf<Job?>(null) }

    val counterAlpha by animateFloatAsState(
        targetValue = if (counterVisible && pageLabel.isNotEmpty()) 1f else 0f,
        animationSpec = tween(220),
        label = "pdfCounterAlpha",
    )

    DisposableEffect(viewer) {
        viewer.onPageChanged = { page, count -> pageLabel = "${page + 1} / $count" }
        viewer.onInteraction = { active ->
            hideJob?.cancel()
            counterVisible = true
            if (!active) {
                hideJob = scope.launch {
                    delay(2000L)
                    counterVisible = false
                }
            }
        }
        viewer.onError = { toast.show(resources.getString(R.string.toast_operation_failed)) }
        viewer.open(uri)
        onDispose {
            hideJob?.cancel()
            viewer.close()
        }
    }
    LaunchedEffect(viewer, viewer.flinging) { viewer.animateScroll() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ViaTheme.colors.background),
    ) {
        ViaToolbar(title = displayTitle, onBack = onBack)
        Box(modifier = Modifier.fillMaxWidth().weight(1f)
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.displayCutout)
                .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))) {
            Canvas(
                modifier = Modifier.fillMaxSize().clipToBounds().background(Color(0xFF666666))
                    .onSizeChanged(viewer::resize)
                    .pointerInteropFilter(onTouchEvent = viewer::onTouchEvent),
            ) {
                drawIntoCanvas { canvas ->
                    viewer.draw(canvas.nativeCanvas)
                    viewer.drawScrollbar(canvas.nativeCanvas, counterAlpha)
                }
                if (isDark) drawRect(Color(0x80000000))
            }
            if (pageLabel.isNotEmpty()) {
                BasicText(
                    text = pageLabel,
                    style = ViaTheme.typography.rowSummary.copy(color = Color(0xFFDDDDDD)),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 12.dp, top = 12.dp)
                        .alpha(counterAlpha)
                        .background(Color(0xAA222222))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}

// --- QR Scanner Screen (CameraX Compose + zxing-core) ---

@Composable
fun QrScannerScreen(
    onScanned: (String) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val view = LocalView.current
    val toast = LocalViaToast.current
    val scope = rememberCoroutineScope()
    val config = LocalConfiguration.current
    val density = LocalDensity.current
    val lifecycleOwner = LocalLifecycleOwner.current

    ViaSystemBarIcons(lightStatus = false, lightNavigation = false)

    val hasCamera = remember { context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) }
    val hasFlash = remember { context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH) }
    var hasPermission by remember {
        mutableStateOf(context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var torchOn by remember { mutableStateOf(false) }
    var surfaceRequest by remember { mutableStateOf<SurfaceRequest?>(null) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    val deliveredRef = remember { AtomicBoolean(false) }
    val focusRequester = remember { FocusRequester() }

    fun setTorch(enabled: Boolean) {
        val camera = boundCamera
        if (camera?.cameraInfo?.hasFlashUnit() == true) {
            torchOn = enabled
            camera.cameraControl.enableTorch(enabled)
        } else if (!enabled) {
            torchOn = false
        }
    }

    fun deliver(value: String) {
        if (value.isEmpty() || !deliveredRef.compareAndSet(false, true)) return
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        onScanned(value)
        onBack()
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            hasPermission = true
        } else {
            toast.show(
                text = resources.getString(R.string.check_permission),
                actionText = resources.getString(android.R.string.ok),
                action = {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                        .setData("package:${context.packageName}".toUri())
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    runCatching { context.startActivity(intent) }
                },
            )
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(ScannerImageContract()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val decoded = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use(BitmapFactory::decodeStream)?.let { bmp ->
                        try { QrBitmaps.decode(bmp) } finally { bmp.recycle() }
                    }
                }.getOrNull()
            }
            if (decoded.isNullOrEmpty()) toast.show(resources.getString(R.string.qr_code_not_detected))
            else deliver(decoded)
        }
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    DisposableEffect(lifecycleOwner, hasCamera, hasPermission) {
        if (!hasCamera || !hasPermission) {
            surfaceRequest = null
            boundCamera = null
            return@DisposableEffect onDispose { }
        }
        var disposed = false
        var providerRef: ProcessCameraProvider? = null
        val analysisExecutor = Executors.newSingleThreadExecutor()
        val mainExecutor = ContextCompat.getMainExecutor(context)
        val decoder = QrFrameDecoder()
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener(
            {
                if (disposed) return@addListener
                runCatching {
                    val provider = future.get()
                    providerRef = provider
                    val preview = Preview.Builder().build().apply {
                        setSurfaceProvider { request ->
                            if (!disposed) surfaceRequest = request else request.willNotProvideSurface()
                        }
                    }
                    val resolutionSelector = ResolutionSelector.Builder()
                        .setResolutionStrategy(
                            ResolutionStrategy(
                                AndroidSize(1280, 720),
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                            ),
                        )
                        .build()
                    val analysis = ImageAnalysis.Builder()
                        .setResolutionSelector(resolutionSelector)
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                    analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                        try {
                            if (!deliveredRef.get()) {
                                val text = decoder.decode(imageProxy)
                                if (!text.isNullOrEmpty()) {
                                    mainExecutor.execute { deliver(text) }
                                }
                            }
                        } catch (_: Throwable) {
                        } finally {
                            imageProxy.close()
                        }
                    }
                    provider.unbindAll()
                    val camera = provider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis,
                    )
                    boundCamera = camera
                    if (torchOn && camera.cameraInfo.hasFlashUnit()) {
                        camera.cameraControl.enableTorch(true)
                    }
                }
            },
            mainExecutor,
        )
        onDispose {
            disposed = true
            boundCamera = null
            surfaceRequest = null
            runCatching { providerRef?.unbindAll() }
            analysisExecutor.shutdown()
        }
    }

    val landscape = config.screenWidthDp > config.screenHeightDp
    val frameSidePx = remember(config.screenWidthDp, config.screenHeightDp, density) {
        val minPx = with(density) { min(config.screenWidthDp, config.screenHeightDp).dp.toPx() }
        val maxPx = with(density) { 320.dp.toPx() }
        min((minPx * if (landscape) 0.6f else 0.75f).toInt(), maxPx.toInt())
    }
    val coordinateTransformer = remember { MutableCoordinateTransformer() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    when (event.key) {
                        Key.VolumeUp -> { setTorch(true); true }
                        Key.VolumeDown -> { setTorch(false); true }
                        Key.Camera, Key.Focus -> true
                        else -> false
                    }
                } else false
            },
    ) {
        surfaceRequest?.let { req ->
            CameraXViewfinder(
                surfaceRequest = req,
                coordinateTransformer = coordinateTransformer,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(boundCamera, req) {
                        detectTapGestures { offset ->
                            val camera = boundCamera ?: return@detectTapGestures
                            val sensorPoint = with(coordinateTransformer) { offset.transform() }
                            val factory = SurfaceOrientedMeteringPointFactory(
                                req.resolution.width.toFloat(),
                                req.resolution.height.toFloat(),
                            )
                            val action = FocusMeteringAction.Builder(
                                factory.createPoint(sensorPoint.x, sensorPoint.y),
                            ).build()
                            camera.cameraControl.startFocusAndMetering(action)
                        }
                    }
                    .pointerInput(boundCamera) {
                        detectTransformGestures { _, _, zoom, _ ->
                            if (zoom == 1f) return@detectTransformGestures
                            val camera = boundCamera ?: return@detectTransformGestures
                            val zoomState = camera.cameraInfo.zoomState.value ?: return@detectTransformGestures
                            val target = (zoomState.zoomRatio * zoom)
                                .coerceIn(zoomState.minZoomRatio, zoomState.maxZoomRatio)
                            camera.cameraControl.setZoomRatio(target)
                        }
                    },
            )
        }

        if (hasCamera && hasPermission) {
            QrViewfinderOverlay(
                frameSidePx = frameSidePx.toFloat(),
                modifier = Modifier.fillMaxSize(),
            )
        }

        ViaToolbar(
            title = stringResource(R.string.scan_qr_code),
            onBack = onBack,
            contentColor = Color.White,
            showDivider = false,
            modifier = Modifier.align(Alignment.TopCenter),
        )

        if (!hasCamera || !hasPermission) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(enabled = hasCamera) { permissionLauncher.launch(Manifest.permission.CAMERA) }
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = stringResource(if (!hasCamera) R.string.no_camera else R.string.grant_camera_permission_hint),
                    style = ViaTheme.typography.toolbarTitle.copy(
                        color = Color(0xB2FFFFFF),
                        fontWeight = FontWeight.Normal,
                        textAlign = TextAlign.Center,
                    ),
                )
            }
        }

        val controlSpacing = with(density) { (frameSidePx.toDp() / 2 - 24.dp).coerceAtLeast(0.dp) }
        val controlInsets = if (landscape) {
            WindowInsets.navigationBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal)
        } else {
            WindowInsets.navigationBars.union(WindowInsets.displayCutout)
                .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
        }
        val controlPlacement = Modifier
            .align(if (landscape) Alignment.CenterEnd else Alignment.BottomCenter)
            .windowInsetsPadding(controlInsets)
            .padding(end = if (landscape) 32.dp else 0.dp, bottom = if (landscape) 0.dp else 32.dp)
        val torchEnabled = hasCamera && hasPermission && hasFlash && (boundCamera?.cameraInfo?.hasFlashUnit() ?: true)

        if (landscape) {
            Column(
                modifier = controlPlacement,
                verticalArrangement = Arrangement.spacedBy(controlSpacing),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                QrScannerControl(
                    icon = R.drawable.qr_torch,
                    description = stringResource(R.string.switch_flash),
                    enabled = torchEnabled,
                    selected = torchOn,
                    onClick = { setTorch(!torchOn) },
                )
                QrScannerControl(
                    icon = R.drawable.image,
                    description = stringResource(R.string.scan_qr_code_from_image),
                    onClick = { runCatching { galleryLauncher.launch(Unit) } },
                )
            }
        } else {
            Row(
                modifier = controlPlacement,
                horizontalArrangement = Arrangement.spacedBy(controlSpacing),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                QrScannerControl(
                    icon = R.drawable.qr_torch,
                    description = stringResource(R.string.switch_flash),
                    enabled = torchEnabled,
                    selected = torchOn,
                    onClick = { setTorch(!torchOn) },
                )
                QrScannerControl(
                    icon = R.drawable.image,
                    description = stringResource(R.string.scan_qr_code_from_image),
                    onClick = { runCatching { galleryLauncher.launch(Unit) } },
                )
            }
        }
    }
}

@Composable
private fun QrViewfinderOverlay(
    frameSidePx: Float,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "qr_scan_line")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "qr_scan_offset",
    )

    Canvas(modifier = modifier) {
        val side = frameSidePx.coerceAtMost(minOf(size.width, size.height))
        val left = (size.width - side) / 2f
        val top = (size.height - side) / 2f
        val right = left + side
        val bottom = top + side

        val mask = Color(0x60000000)
        drawRect(mask, Offset.Zero, Size(size.width, top))
        drawRect(mask, Offset(0f, top), Size(left, side))
        drawRect(mask, Offset(right, top), Size(size.width - right, side))
        drawRect(mask, Offset(0f, bottom), Size(size.width, size.height - bottom))

        drawRect(
            color = Color.White,
            topLeft = Offset(left, top),
            size = Size(side, side),
            style = Stroke(width = 1.dp.toPx()),
        )

        val cornerLen = side * 0.06f
        val cornerStroke = 2.dp.toPx()
        // Top-left
        drawRect(Color.White, Offset(left, top), Size(cornerLen, cornerStroke))
        drawRect(Color.White, Offset(left, top), Size(cornerStroke, cornerLen))
        // Top-right
        drawRect(Color.White, Offset(right - cornerLen, top), Size(cornerLen, cornerStroke))
        drawRect(Color.White, Offset(right - cornerStroke, top), Size(cornerStroke, cornerLen))
        // Bottom-left
        drawRect(Color.White, Offset(left, bottom - cornerStroke), Size(cornerLen, cornerStroke))
        drawRect(Color.White, Offset(left, bottom - cornerLen), Size(cornerStroke, cornerLen))
        // Bottom-right
        drawRect(Color.White, Offset(right - cornerLen, bottom - cornerStroke), Size(cornerLen, cornerStroke))
        drawRect(Color.White, Offset(right - cornerStroke, bottom - cornerLen), Size(cornerStroke, cornerLen))

        val lineHeight = 3.dp.toPx()
        val lineY = top + (side - lineHeight) * progress
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, Color.White, Color.Transparent),
                startX = left,
                endX = right,
            ),
            topLeft = Offset(left, lineY),
            size = Size(side, lineHeight),
        )
    }
}

@Composable
private fun QrScannerControl(
    icon: Int,
    description: String,
    enabled: Boolean = true,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(if (selected) Color.White else Color(0x33FFFFFF))
            .alpha(if (enabled) 1f else 0.5f)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        ViaSkinIcon(
            resId = icon,
            contentDescription = description,
            tint = if (selected) Color(0xFF222222) else Color.White,
            modifier = Modifier.size(24.dp),
        )
    }
}

// --- QR Code Dialog ---

@Composable
fun ViaQrCodeDialog(
    content: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val toast = LocalViaToast.current
    val scope = rememberCoroutineScope()
    val config = LocalConfiguration.current
    var bitmap by remember(content) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(content) {
        bitmap = withContext(Dispatchers.IO) { runCatching { QrBitmaps.generate(content) }.getOrNull() }
    }

    val sizeDp = min(min(config.screenWidthDp, config.screenHeightDp) * 0.72f, 420f).dp

    ViaDialogSurface(onDismissRequest = onDismiss, maxWidthDp = sizeDp) {
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            val bmp = bitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = stringResource(R.string.qr_code),
                    modifier = Modifier
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                        .size(sizeDp - 24.dp),
                )
            } else {
                Spacer(modifier = Modifier.size(sizeDp - 24.dp))
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        val value = bitmap ?: return@clickable
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                runCatching {
                                    val name = "qrcode-${SimpleDateFormat("yyyyMMdd-HHmmss", Locale.getDefault()).format(Date())}.png"
                                    val dest = DownloadFiles.create(context, Environment.DIRECTORY_DOWNLOADS, name, "image/png")
                                    val uri = requireNotNull(dest.uri)
                                    requireNotNull(context.contentResolver.openOutputStream(uri)).use { out ->
                                        check(value.compress(Bitmap.CompressFormat.PNG, 100, out))
                                        runCatching {
                                            val values = ContentValues().apply { put("width", value.width); put("height", value.height) }
                                            context.contentResolver.openFileDescriptor(uri, "r")?.use { fd ->
                                                if (fd.statSize >= 0) values.put("_size", fd.statSize)
                                            }
                                            context.contentResolver.update(uri, values, null, null)
                                        }
                                    }
                                    true
                                }.getOrDefault(false)
                            }
                            toast.show(resources.getString(if (ok) R.string.save_qr_code_successfully else R.string.toast_operation_failed))
                            if (ok) onDismiss()
                        }
                    }
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = stringResource(R.string.action_save),
                    style = ViaTheme.typography.rowTitle.copy(color = ViaTheme.colors.accent, fontWeight = FontWeight.Bold),
                )
            }
        }
    }
}

// --- Add To Home Screen Dialog ---

@Composable
fun AddToHomeScreenDialog(
    initialUrl: String,
    initialTitle: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val toast = LocalViaToast.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var title by remember { mutableStateOf(initialTitle) }
    var url by remember { mutableStateOf(initialUrl) }
    var chosenBitmap by remember { mutableStateOf<Bitmap?>(null) }
    val sizePx = with(density) { 108.dp.roundToPx() }
    val previewBitmap = chosenBitmap ?: remember(url, title) {
        HomeFavoriteIcons.loadOrTile(context, url.ifEmpty { "http://viayoo.com/" }, title, sizePx, 0)
    }

    val picker = rememberLauncherForActivityResult(ImagePickerContract()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val folder = File(context.externalCacheDir ?: context.cacheDir, "icons")
                    folder.mkdirs()
                    val file = File(folder, "cache.png")
                    if (file.exists()) file.delete()
                    context.contentResolver.openInputStream(uri)?.use { input -> file.outputStream().use(input::copyTo) }
                    if (HomeFavoriteIcons.normalizeStoredFile(file)) BitmapFactory.decodeFile(file.path) else null
                }.getOrNull()
            }
            if (loaded != null) chosenBitmap = loaded
        }
    }

    ViaFormDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.add_shortcut),
        headerTrailing = {
            Image(
                bitmap = previewBitmap.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { runCatching { picker.launch(null) } },
            )
        },
        negativeText = stringResource(android.R.string.cancel),
        onNegativeClick = onDismiss,
        positiveText = stringResource(android.R.string.ok),
        onPositiveClick = {
            val addr = url.trim()
            if (addr.isEmpty()) {
                toast.show(resources.getString(R.string.is_required, resources.getString(R.string.hint_url)))
                return@ViaFormDialog
            }
            if (title.isEmpty()) {
                toast.show(resources.getString(R.string.is_required, resources.getString(R.string.hint_title)))
                return@ViaFormDialog
            }
            val activity = context.findActivity() ?: return@ViaFormDialog
            scope.launch {
                val bmp = withContext(Dispatchers.IO) {
                    chosenBitmap ?: HomeFavoriteIcons.loadOrTile(context.applicationContext, addr, title, sizePx, 0)
                }
                onDismiss()
                AddToHomeScreen.request(activity, addr, title, bmp)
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

// --- Ad Marker Overlay ---

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AdMarkerOverlay(
    visible: Boolean,
    selectionText: String?,
    onExpand: () -> Unit,
    onShrink: () -> Unit,
    onConfirm: () -> Unit,
    onCopySelection: () -> Unit,
    onClose: () -> Unit,
) {
    var atBottom by remember { mutableStateOf(true) }
    val rotation by animateFloatAsState(targetValue = if (atBottom) 0f else 180f, animationSpec = tween(240), label = "adMarkerFlip")

    ViaBrowserOverlay(
        visible = visible,
        onDismiss = onClose,
        alignment = if (atBottom) Alignment.BottomCenter else Alignment.TopCenter,
        fromBottom = atBottom,
        scrimEnabled = false,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
            BasicText(
                text = selectionText?.takeIf(String::isNotEmpty) ?: stringResource(R.string.mark_as_ad_guide),
                style = ViaTheme.typography.rowSummary.copy(color = ViaTheme.colors.secondaryText, textAlign = TextAlign.Center),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(onClick = {}, onLongClick = onCopySelection)
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth().height(48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable { atBottom = !atBottom },
                    contentAlignment = Alignment.Center,
                ) {
                    ViaSkinIcon(
                        resId = R.drawable.ad_marker_move,
                        contentDescription = stringResource(R.string.mark_as_ad_move_view),
                        tint = ViaTheme.colors.subtle,
                        modifier = Modifier.rotate(rotation).size(22.dp),
                    )
                }
                MarkerTextButton(stringResource(R.string.mark_as_ad_expand), Modifier.weight(1f), onExpand)
                MarkerTextButton(stringResource(R.string.mark_as_ad_shrink), Modifier.weight(1f), onShrink)
                MarkerTextButton(stringResource(R.string.action_mark), Modifier.weight(1f), onConfirm)
                MarkerTextButton(stringResource(android.R.string.cancel), Modifier.weight(1f), onClose)
            }
        }
    }
}

@Composable
private fun MarkerTextButton(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .height(48.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        ViaText(
            text = text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// --- Text Translation Overlay ---

private data class TranslationOverlayCache(val query: String, val from: String, val to: String, val expires: Long)
private var translationOverlayCache: TranslationOverlayCache? = null

@Composable
fun TextTranslationOverlay(
    visible: Boolean,
    initialText: String?,
    fromBottom: Boolean,
    allCornersRounded: Boolean,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val toast = LocalViaToast.current
    val scope = rememberCoroutineScope()
    val locale = LocalConfiguration.current.locales[0]
    val client = remember(locale) { TextTranslationClient(locale) }

    fun defaultTargetLang(loc: Locale): String {
        var lang = when (loc.language) {
            "in" -> "id"; "iw" -> "he"; "ji" -> "yi"; "jw" -> "jv"; "tl" -> "fil"
            else -> loc.language
        }
        if (lang == "no" && loc.country == "NO" && loc.variant == "NY") lang = "nn"
        if (lang == "zh" && loc.country == "TW") lang = "zh_HANT"
        return lang
    }

    var sourceLang by remember {
        mutableStateOf(client.sourceLanguage("auto").apply { name = resources.getString(R.string.detect_language) })
    }
    var targetLang by remember { mutableStateOf(client.targetLanguage(defaultTargetLang(locale))) }
    val sourceState = rememberTextFieldState()
    var lastProgrammaticSource by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<TranslationResult?>(null) }
    var resultMode by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    var choosingSource by remember { mutableStateOf<Boolean?>(null) }

    fun setSourceProgrammatically(text: String) {
        lastProgrammaticSource = text
        if (text.isEmpty()) sourceState.clearText() else sourceState.setTextAndPlaceCursorAtEnd(text)
    }

    LaunchedEffect(sourceState) {
        snapshotFlow { sourceState.text.toString() }.collect { current ->
            if (current != lastProgrammaticSource) {
                lastProgrammaticSource = current
                resultMode = false
            }
        }
    }

    fun runTranslate(query: String) {
        job?.cancel()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            loading = false
            result = null
            resultMode = false
            return
        }
        loading = true
        val fromCode = sourceLang.code
        val toCode = targetLang.code
        job = scope.launch {
            val res = withContext(Dispatchers.IO) { runCatching { client.translate(trimmed, fromCode, toCode) }.getOrNull() }
            loading = false
            result = res
            resultMode = res != null
        }
    }

    LaunchedEffect(visible, initialText) {
        if (visible) {
            val saved = translationOverlayCache
            if (saved != null && saved.expires >= SystemClock.elapsedRealtime() / 1000L && saved.from.isNotEmpty() && saved.to.isNotEmpty()) {
                sourceLang = client.sourceLanguage(saved.from)
                targetLang = client.targetLanguage(saved.to)
                if (initialText.isNullOrEmpty()) setSourceProgrammatically(saved.query)
            }
            if (!initialText.isNullOrEmpty()) {
                setSourceProgrammatically(initialText)
                runTranslate(initialText)
            }
        } else {
            job?.cancel()
            translationOverlayCache = TranslationOverlayCache(sourceState.text.toString(), sourceLang.code, targetLang.code, SystemClock.elapsedRealtime() / 1000L + 180L)
        }
    }

    ViaBrowserOverlay(
        visible = visible,
        onDismiss = onDismiss,
        alignment = if (fromBottom) Alignment.BottomCenter else Alignment.TopCenter,
        fromBottom = fromBottom,
        allCornersRounded = allCornersRounded,
        scrimEnabled = false,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (loading) {
                ViaLoadingBar(fraction = 0.5f, height = 2.dp)
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(
                    text = sourceLang.name,
                    style = ViaTheme.typography.rowTitle.copy(color = ViaTheme.colors.primaryText),
                    modifier = Modifier
                        .clip(RoundedCornerShape(ViaDimensions.CornerRadius))
                        .clickable { choosingSource = true }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
                ViaSkinIcon(
                    resId = R.drawable.arrows_horizontal,
                    contentDescription = null,
                    tint = ViaTheme.colors.subtle,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(ViaDimensions.CornerRadius))
                        .clickable {
                            var actual = sourceLang
                            if (actual.code == "auto") result?.let { actual = client.sourceLanguage(it.from) }
                            if (actual.code != "auto" && actual.code != targetLang.code) {
                                sourceLang = targetLang
                                targetLang = actual
                                val old = sourceState.text.toString()
                                setSourceProgrammatically(result?.target.orEmpty())
                                result = result?.copy(target = old)
                            }
                        }
                        .padding(6.dp),
                )
                BasicText(
                    text = targetLang.name,
                    style = ViaTheme.typography.rowTitle.copy(color = ViaTheme.colors.primaryText),
                    modifier = Modifier
                        .clip(RoundedCornerShape(ViaDimensions.CornerRadius))
                        .clickable { choosingSource = false }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
                Spacer(modifier = Modifier.weight(1f))
                ViaIconButton(
                    iconRes = if (sourceState.text.isNotEmpty()) R.drawable.close else R.drawable.power,
                    contentDescription = stringResource(if (sourceState.text.isNotEmpty()) R.string.desc_clear_text else R.string.exit),
                    size = 36.dp,
                    iconSize = 20.dp,
                    onClick = {
                        if (sourceState.text.isNotEmpty()) {
                            setSourceProgrammatically("")
                            resultMode = false
                        } else onDismiss()
                    },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                BasicTextField(
                    state = sourceState,
                    lineLimits = if (resultMode) {
                        TextFieldLineLimits.SingleLine
                    } else {
                        TextFieldLineLimits.MultiLine(
                            minHeightInLines = if (result != null) 4 else 6,
                            maxHeightInLines = 6,
                        )
                    },
                    textStyle = ViaTheme.typography.rowTitle.copy(color = ViaTheme.colors.primaryText),
                    cursorBrush = SolidColor(ViaTheme.colors.accent),
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(ViaTheme.colors.accent)
                        .clickable { runTranslate(sourceState.text.toString()) },
                    contentAlignment = Alignment.Center,
                ) {
                    ViaSkinIcon(
                        resId = R.drawable.translation_start,
                        contentDescription = stringResource(R.string.action_translate),
                        tint = ViaTheme.colors.accentText,
                        iconKey = "ic_translate",
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            result?.let { res ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { resultMode = true }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    BasicText(
                        text = res.target,
                        style = ViaTheme.typography.rowTitle.copy(color = ViaTheme.colors.accent),
                        maxLines = if (resultMode) 5 else 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    ViaSkinIcon(
                        resId = R.drawable.copy,
                        contentDescription = stringResource(R.string.action_copy),
                        tint = ViaTheme.colors.subtle,
                        modifier = Modifier
                            .size(24.dp)
                            .clickable {
                                (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                                    .setPrimaryClip(ClipData.newPlainText("", res.target))
                                toast.show(resources.getString(R.string.toast_copy_text_successful))
                            },
                    )
                }
            }
        }
    }

    choosingSource?.let { isSource ->
        val langs: List<TranslationLanguage> = if (isSource) client.sourceLanguages else client.targetLanguages
        val current = if (isSource) sourceLang else targetLang
        ViaAlertDialog(
            onDismissRequest = { choosingSource = null },
            title = stringResource(if (isSource) R.string.title_source_language else R.string.title_target_language),
            singleChoiceItems = langs.map { it.name },
            selectedSingleChoice = langs.indexOfFirst { it.code == current.code }.coerceAtLeast(0),
            onSingleChoiceSelect = { idx ->
                val sel = langs[idx]
                if (isSource) sourceLang = sel else targetLang = sel
            },
        )
    }
}
