package com.example.ui.screens

import android.annotation.SuppressLint
import android.hardware.camera2.CaptureRequest
import android.util.Size
import android.view.HapticFeedbackConstants
import android.view.Surface
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.FlashAuto
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.R
import com.example.data.PhotoEntry
import com.example.engine.FrameAndLightAnalyzer
import com.example.engine.HorizonLevelMonitor
import com.example.model.CaptureQuality
import com.example.model.FlashSetting
import com.example.model.GridOverlay
import com.example.model.WhiteBalancePreset
import com.example.ui.CameraUiState
import com.example.ui.components.DarkroomPillChip
import com.example.ui.components.FocusRingIndicator
import com.example.ui.components.FramingGuideCanvas
import com.example.ui.components.LiveHistogramBadge
import com.example.ui.components.MetricPill
import com.example.ui.components.PrecisionAdjustmentSlider
import com.example.ui.theme.Alabaster
import com.example.ui.theme.ApertureAmber
import com.example.ui.theme.Charcoal
import com.example.ui.theme.EmeraldLock
import com.example.ui.theme.Hairline
import com.example.ui.theme.HighlightCoral
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.Obsidian
import com.example.ui.theme.WarmFillLight
import kotlinx.coroutines.delay
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalCamera2Interop::class)
@SuppressLint("RestrictedApi")
@Composable
fun CameraScreen(
    state: CameraUiState,
    latestPhoto: PhotoEntry?,
    createRawFile: () -> File,
    onLevelChanged: (com.example.engine.LevelState) -> Unit,
    onAnalysisUpdated: (com.example.model.FrameAnalysis) -> Unit,
    onZoomBoundsReady: (Float, Float) -> Unit,
    onZoomChange: (Float) -> Unit,
    onSwitchCamera: () -> Unit,
    onCycleFlash: () -> Unit,
    onToggleScreenFillLight: () -> Unit,
    onCycleGrid: () -> Unit,
    onSelectGrid: (GridOverlay) -> Unit,
    onSelectWhiteBalance: (WhiteBalancePreset) -> Unit,
    onToggleAutoLight: () -> Unit,
    onToggleAutoEnhance: () -> Unit,
    onToggleCaptureQuality: () -> Unit,
    onToggleHistogram: () -> Unit,
    onToggleProDeck: () -> Unit,
    onSetManualEvBias: (Float) -> Unit,
    onCaptureStarted: () -> Unit,
    onPhotoCaptured: (File) -> Unit,
    onCaptureFailed: (String) -> Unit,
    onCameraError: (String?) -> Unit,
    onOpenLibrary: () -> Unit,
    onImportPhoto: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val view = LocalView.current

    val currentFront by rememberUpdatedState(state.isFrontCamera)
    val currentRoll by rememberUpdatedState(state.levelState.rollDegrees)

    var camera by remember { mutableStateOf<Camera?>(null) }
    var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var imageAnalysis by remember { mutableStateOf<ImageAnalysis?>(null) }
    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var focusRingPos by remember { mutableStateOf<Offset?>(null) }
    var shutterFlash by remember { mutableStateOf(false) }
    var bindRetryToken by remember { mutableStateOf(0) }
    var isDisposed by remember { mutableStateOf(false) }
    var lastAppliedEvIndex by remember { mutableStateOf<Int?>(null) }
    var lastEvUpdateMs by remember { mutableStateOf(0L) }

    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }
    val analyzerExecutor = remember { Executors.newSingleThreadExecutor() }
    val frameAnalyzer = remember {
        FrameAndLightAnalyzer(
            isFrontCamera = { currentFront },
            currentRollDegrees = { currentRoll },
            onAnalysis = { analysis ->
                if (!isDisposed) {
                    mainExecutor.execute {
                        if (!isDisposed) {
                            onAnalysisUpdated(analysis)
                        }
                    }
                }
            },
        )
    }

    // Horizon level accelerometer sensor
    DisposableEffect(context) {
        val monitor = HorizonLevelMonitor(context) { level ->
            if (!isDisposed) onLevelChanged(level)
        }
        monitor.start()
        onDispose {
            monitor.stop()
        }
    }

    // Cleanly release CameraX and analyzer executor whenever leaving the Camera screen
    DisposableEffect(Unit) {
        isDisposed = false
        onDispose {
            isDisposed = true
            runCatching { imageAnalysis?.clearAnalyzer() }
            runCatching { cameraProvider?.unbindAll() }
            analyzerExecutor.shutdownNow()
        }
    }

    // Hide transient focus ring after 1.3s
    LaunchedEffect(focusRingPos) {
        if (focusRingPos != null) {
            delay(1300L)
            focusRingPos = null
        }
    }

    // Hide shutter flash pulse quickly
    LaunchedEffect(shutterFlash) {
        if (shutterFlash) {
            delay(120L)
            shutterFlash = false
        }
    }

    // Observe camera state errors and live zoom bounds whenever boundCamera updates
    DisposableEffect(camera, lifecycleOwner) {
        val cam = camera ?: return@DisposableEffect onDispose {}
        val zoomObserver = androidx.lifecycle.Observer<androidx.camera.core.ZoomState> { zs ->
            if (zs != null && !isDisposed) {
                onZoomBoundsReady(zs.minZoomRatio, zs.maxZoomRatio)
            }
        }
        val stateObserver = androidx.lifecycle.Observer<CameraState> { cs ->
            if (isDisposed) return@Observer
            val err = cs.error
            if (err != null) {
                val message = when (err.code) {
                    CameraState.ERROR_CAMERA_IN_USE,
                    CameraState.ERROR_MAX_CAMERAS_IN_USE -> "Camera is currently in use by another app."
                    CameraState.ERROR_CAMERA_DISABLED -> "Camera is disabled by device policy."
                    CameraState.ERROR_CAMERA_FATAL_ERROR -> "Camera encountered a hardware error. Tap Retry."
                    CameraState.ERROR_STREAM_CONFIG -> "Unable to configure camera stream. Tap Retry."
                    else -> context.getString(R.string.camera_error_generic)
                }
                onCameraError(message)
            }
        }
        cam.cameraInfo.zoomState.observe(lifecycleOwner, zoomObserver)
        cam.cameraInfo.cameraState.observe(lifecycleOwner, stateObserver)
        onDispose {
            cam.cameraInfo.zoomState.removeObserver(zoomObserver)
            cam.cameraInfo.cameraState.removeObserver(stateObserver)
        }
    }

    // Bind CameraX whenever lens facing, capture quality, or retry changes (white balance applies dynamically without rebind!)
    LaunchedEffect(state.isFrontCamera, state.captureQuality, bindRetryToken, previewView, lifecycleOwner) {
        val pView = previewView ?: return@LaunchedEffect
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener(
            {
                if (isDisposed) return@addListener
                runCatching {
                    val provider = providerFuture.get()
                    cameraProvider = provider

                    val selector = when {
                        state.isFrontCamera && provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) ->
                            CameraSelector.DEFAULT_FRONT_CAMERA
                        !state.isFrontCamera && provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) ->
                            CameraSelector.DEFAULT_BACK_CAMERA
                        provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) ->
                            CameraSelector.DEFAULT_BACK_CAMERA
                        provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) ->
                            CameraSelector.DEFAULT_FRONT_CAMERA
                        else -> provider.availableCameraInfos.firstOrNull()?.cameraSelector
                    } ?: error("No camera available on this device.")

                    val rotation = view.display?.rotation ?: Surface.ROTATION_0
                    val preview = Preview.Builder()
                        .setTargetRotation(rotation)
                        .build()
                        .also { it.surfaceProvider = pView.surfaceProvider }

                    val captureMode = if (state.captureQuality == CaptureQuality.ULTRA) {
                        ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY
                    } else {
                        ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
                    }
                    val capture = ImageCapture.Builder()
                        .setCaptureMode(captureMode)
                        .setJpegQuality(state.captureQuality.jpegQuality)
                        .setTargetRotation(rotation)
                        .build()

                    val analysisSelector = ResolutionSelector.Builder()
                        .setResolutionStrategy(
                            ResolutionStrategy(
                                Size(640, 480),
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                            ),
                        )
                        .build()

                    val analysis = if (!analyzerExecutor.isShutdown) {
                        ImageAnalysis.Builder()
                            .setResolutionSelector(analysisSelector)
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .setTargetRotation(rotation)
                            .build()
                            .also { it.setAnalyzer(analyzerExecutor, frameAnalyzer) }
                    } else {
                        null
                    }

                    // Resilient 3-tier stream binding for maximum compatibility across physical devices & emulators
                    var boundCapture: ImageCapture? = null
                    var boundAnalysis: ImageAnalysis? = null
                    val boundCamera = runCatching {
                        provider.unbindAll()
                        if (analysis != null) {
                            provider.bindToLifecycle(lifecycleOwner, selector, preview, capture, analysis).also {
                                boundCapture = capture
                                boundAnalysis = analysis
                            }
                        } else {
                            provider.bindToLifecycle(lifecycleOwner, selector, preview, capture).also {
                                boundCapture = capture
                            }
                        }
                    }.recoverCatching {
                        provider.unbindAll()
                        analysis?.clearAnalyzer()
                        boundAnalysis = null
                        provider.bindToLifecycle(lifecycleOwner, selector, preview, capture).also {
                            boundCapture = capture
                        }
                    }.recoverCatching {
                        provider.unbindAll()
                        boundCapture = null
                        boundAnalysis = null
                        provider.bindToLifecycle(lifecycleOwner, selector, preview)
                    }.getOrThrow()

                    // Ensure preview uses active surfaceProvider reliably after bind
                    preview.surfaceProvider = pView.surfaceProvider
                    camera = boundCamera
                    imageCapture = boundCapture
                    imageAnalysis = boundAnalysis
                    lastAppliedEvIndex = null
                    onCameraError(null)
                }.onFailure { err ->
                    if (!isDisposed) {
                        onCameraError(err.localizedMessage ?: context.getString(R.string.camera_error_generic))
                    }
                }
            },
            mainExecutor,
        )
    }

    // Apply white balance dynamically via Camera2CameraControl without rebinding the camera stream
    LaunchedEffect(camera, state.whiteBalance) {
        val cam = camera ?: return@LaunchedEffect
        val awbMode = when (state.whiteBalance) {
            WhiteBalancePreset.AUTO -> CaptureRequest.CONTROL_AWB_MODE_AUTO
            WhiteBalancePreset.DAYLIGHT -> CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT
            WhiteBalancePreset.CLOUDY -> CaptureRequest.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT
            WhiteBalancePreset.TUNGSTEN -> CaptureRequest.CONTROL_AWB_MODE_INCANDESCENT
            WhiteBalancePreset.GOLDEN -> CaptureRequest.CONTROL_AWB_MODE_SHADE
        }
        runCatching {
            val options = CaptureRequestOptions.Builder()
                .setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, awbMode)
                .build()
            Camera2CameraControl.from(cam.cameraControl).setCaptureRequestOptions(options)
        }
    }

    // Apply live zoom ratio safely
    LaunchedEffect(camera, state.zoomRatio) {
        val cam = camera ?: return@LaunchedEffect
        runCatching { cam.cameraControl.setZoomRatio(state.zoomRatio) }
    }

    // Apply flash & torch mode safely
    LaunchedEffect(camera, imageCapture, state.flashSetting, state.isFrontCamera) {
        val cam = camera ?: return@LaunchedEffect
        val cap = imageCapture ?: return@LaunchedEffect
        runCatching {
            when (state.flashSetting) {
                FlashSetting.OFF -> {
                    cap.flashMode = ImageCapture.FLASH_MODE_OFF
                    if (cam.cameraInfo.hasFlashUnit()) cam.cameraControl.enableTorch(false)
                }
                FlashSetting.AUTO -> {
                    cap.flashMode = ImageCapture.FLASH_MODE_AUTO
                    if (cam.cameraInfo.hasFlashUnit()) cam.cameraControl.enableTorch(false)
                }
                FlashSetting.ON -> {
                    cap.flashMode = ImageCapture.FLASH_MODE_ON
                    if (cam.cameraInfo.hasFlashUnit()) cam.cameraControl.enableTorch(false)
                }
                FlashSetting.TORCH -> {
                    cap.flashMode = ImageCapture.FLASH_MODE_OFF
                    if (cam.cameraInfo.hasFlashUnit() && !state.isFrontCamera) {
                        cam.cameraControl.enableTorch(true)
                    }
                }
            }
        }
    }

    // Apply combined real-time Auto-Light EV balancing + user manual EV bias (quantized & throttled so AE never stalls)
    val targetEvStops = if (state.autoLightEnabled) {
        (state.frameAnalysis.recommendedEvDelta * 0.65f + state.manualEvBias).coerceIn(-2.0f, 2.0f)
    } else {
        state.manualEvBias
    }

    LaunchedEffect(camera, targetEvStops, state.autoLightEnabled, state.manualEvBias) {
        val cam = camera ?: return@LaunchedEffect
        val expState = cam.cameraInfo.exposureState
        if (!expState.isExposureCompensationSupported) return@LaunchedEffect
        val step = expState.exposureCompensationStep.toFloat()
        if (step <= 0f) return@LaunchedEffect
        val range = expState.exposureCompensationRange
        val index = (targetEvStops / step).roundToInt().coerceIn(range.lower, range.upper)
        val now = System.currentTimeMillis()
        if (index != lastAppliedEvIndex && (now - lastEvUpdateMs >= 650L || lastAppliedEvIndex == null)) {
            lastAppliedEvIndex = index
            lastEvUpdateMs = now
            runCatching { cam.cameraControl.setExposureCompensationIndex(index) }
        }
    }

    val flashAlpha by animateFloatAsState(
        targetValue = if (shutterFlash) 0.72f else 0f,
        animationSpec = tween(durationMillis = 120),
        label = "shutterFlash",
    )

    val triggerCapture: () -> Unit = {
        val cap = imageCapture
        if (cap == null) {
            onCaptureFailed(context.getString(R.string.capture_error))
        } else if (!state.isCapturing) {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            shutterFlash = true
            onCaptureStarted()
            runCatching {
                cap.targetRotation = view.display?.rotation ?: Surface.ROTATION_0
            }
            val outFile = createRawFile()
            val outputOptions = ImageCapture.OutputFileOptions.Builder(outFile).build()
            cap.takePicture(
                outputOptions,
                mainExecutor,
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                        onPhotoCaptured(outFile)
                    }

                    override fun onError(exception: ImageCaptureException) {
                        onCaptureFailed(
                            exception.localizedMessage ?: context.getString(R.string.capture_error),
                        )
                    }
                },
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Obsidian),
    ) {
        // Full-bleed live CameraX preview
        AndroidView(
            factory = { ctx ->
                PreviewView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    previewView = this
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(camera) {
                    detectTransformGestures { _, _, zoom, _ ->
                        if (abs(zoom - 1f) > 0.01f) {
                            onZoomChange(state.zoomRatio * zoom)
                        }
                    }
                }
                .pointerInput(camera, previewView) {
                    detectTapGestures { offset ->
                        focusRingPos = offset
                        val pView = previewView ?: return@detectTapGestures
                        val cam = camera ?: return@detectTapGestures
                        runCatching {
                            val factory = pView.meteringPointFactory
                            val point = factory.createPoint(offset.x, offset.y)
                            val action = FocusMeteringAction.Builder(
                                point,
                                FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE,
                            ).setAutoCancelDuration(3, TimeUnit.SECONDS).build()
                            cam.cameraControl.startFocusAndMetering(action)
                        }
                    }
                },
        )

        // Subtle warm/cool white-balance optical preview tint overlay (helps judge lighting live)
        val wbOverlayTint = when (state.whiteBalance) {
            WhiteBalancePreset.AUTO -> Color.Transparent
            WhiteBalancePreset.DAYLIGHT -> Color(0x0BFFF6E5)
            WhiteBalancePreset.CLOUDY -> Color(0x0E93C5FD)
            WhiteBalancePreset.TUNGSTEN -> Color(0x16F5A623)
            WhiteBalancePreset.GOLDEN -> Color(0x16FBBF24)
        }
        if (wbOverlayTint != Color.Transparent) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(wbOverlayTint),
            )
        }

        // Soft warm screen fill-light ring glow when enabled (ideal for low-light selfies / macro)
        if (state.screenFillLight) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(
                        width = 24.dp,
                        brush = Brush.radialGradient(
                            colors = listOf(WarmFillLight.copy(alpha = 0.72f), WarmFillLight.copy(alpha = 0.96f)),
                        ),
                        shape = RoundedCornerShape(0.dp),
                    ),
            )
        }

        // Top & bottom subtle dark scrims so HUD badges always stay crisp
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(listOf(Obsidian.copy(alpha = 0.78f), Color.Transparent)),
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(listOf(Color.Transparent, Obsidian.copy(alpha = 0.88f))),
                ),
        )

        // Live Best-Frame Grid, Horizon Level & Subject Reticle Overlay
        FramingGuideCanvas(
            gridOverlay = state.gridOverlay,
            analysis = state.frameAnalysis,
            isLevel = state.levelState.isLevel,
            rollDegrees = state.levelState.rollDegrees,
            showBestFrameGuides = state.cameraError == null,
            modifier = Modifier.fillMaxSize(),
        )

        // Tap-to-Focus Bracket Ring
        focusRingPos?.let { pos ->
            FocusRingIndicator(position = pos)
        }

        // Shutter Flash Feedback
        if (flashAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(flashAlpha)
                    .background(Alabaster),
            )
        }

        // Camera Error Fallback (if device has no camera or failed to initialize)
        state.cameraError?.let { errMsg ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Obsidian.copy(alpha = 0.88f))
                    .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = errMsg,
                        style = MaterialTheme.typography.bodyLarge,
                        color = Alabaster,
                        textAlign = TextAlign.Center,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { bindRetryToken++ },
                            colors = ButtonDefaults.buttonColors(containerColor = ApertureAmber, contentColor = Obsidian),
                        ) {
                            Text(stringResource(R.string.camera_retry))
                        }
                        Button(
                            onClick = onImportPhoto,
                            colors = ButtonDefaults.buttonColors(containerColor = Charcoal, contentColor = Alabaster),
                        ) {
                            Text(stringResource(R.string.library_import_photo))
                        }
                    }
                }
            }
        }

        // --- TOP HUD BAR ---
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // Live Flash / Fill / Histogram / Grid controls
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    IconButton(
                        onClick = onCycleFlash,
                        modifier = Modifier.testTag("camera_flash_button"),
                    ) {
                        val (flashIcon, tint) = when (state.flashSetting) {
                            FlashSetting.OFF -> Icons.Rounded.FlashOff to MutedSilver
                            FlashSetting.AUTO -> Icons.Rounded.FlashAuto to Alabaster
                            FlashSetting.ON -> Icons.Rounded.FlashOn to ApertureAmber
                            FlashSetting.TORCH -> Icons.Rounded.FlashlightOn to ApertureAmber
                        }
                        Icon(
                            imageVector = flashIcon,
                            contentDescription = stringResource(R.string.cd_toggle_flash),
                            tint = tint,
                            modifier = Modifier.size(21.dp),
                        )
                    }

                    IconButton(
                        onClick = onToggleScreenFillLight,
                        modifier = Modifier.testTag("camera_fill_light_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LightMode,
                            contentDescription = stringResource(R.string.cd_toggle_fill_light),
                            tint = if (state.screenFillLight) WarmFillLight else MutedSilver,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    IconButton(
                        onClick = onCycleGrid,
                        modifier = Modifier.testTag("camera_grid_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GridOn,
                            contentDescription = stringResource(R.string.cd_cycle_grid),
                            tint = if (state.gridOverlay != GridOverlay.OFF) ApertureAmber else MutedSilver,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    IconButton(
                        onClick = onToggleHistogram,
                        modifier = Modifier.testTag("camera_histogram_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.BarChart,
                            contentDescription = stringResource(R.string.cd_toggle_histogram),
                            tint = if (state.showHistogram) Alabaster else MutedSilver,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }

                // Live Framing / Lighting Telemetry Pills
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MetricPill(
                        label = "FRM",
                        score = state.frameAnalysis.framingScore,
                        locked = state.frameAnalysis.isOptimalLock,
                    )
                    MetricPill(
                        label = "LGT",
                        score = state.frameAnalysis.lightScore,
                        locked = state.frameAnalysis.lightScore >= 82,
                    )
                }
            }

            // Second compact row: Auto-Light / Auto-Enhance / Capture Quality chips + Live Histogram
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    item {
                        CompactToggleChip(
                            icon = Icons.Rounded.WbSunny,
                            label = stringResource(R.string.label_auto_light),
                            active = state.autoLightEnabled,
                            activeColor = ApertureAmber,
                            onClick = onToggleAutoLight,
                            testTag = "camera_auto_light_chip",
                        )
                    }
                    item {
                        CompactToggleChip(
                            icon = Icons.Rounded.AutoAwesome,
                            label = stringResource(
                                if (state.autoEnhanceOnCapture) R.string.label_auto_enhance
                                else R.string.label_raw_only,
                            ),
                            active = state.autoEnhanceOnCapture,
                            activeColor = EmeraldLock,
                            onClick = onToggleAutoEnhance,
                            testTag = "camera_auto_enhance_chip",
                        )
                    }
                    item {
                        CompactToggleChip(
                            icon = Icons.Rounded.CenterFocusStrong,
                            label = stringResource(state.captureQuality.labelRes),
                            active = state.captureQuality == CaptureQuality.ULTRA,
                            activeColor = ApertureAmber,
                            onClick = onToggleCaptureQuality,
                            testTag = "camera_capture_quality_chip",
                        )
                    }
                }

                if (state.showHistogram) {
                    LiveHistogramBadge(
                        bins = state.frameAnalysis.lumaHistogram,
                        highlightClipPct = state.frameAnalysis.highlightClipPct,
                    )
                }
            }
        }

        // --- BOTTOM DECK: Guidance Pill, Zoom Row, Pro Deck, Shutter Bar ---
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Live Framing / Lighting Guidance Pill
            val cue = state.frameAnalysis.guidanceCue
            val isLocked = state.frameAnalysis.isOptimalLock
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        if (isLocked) EmeraldLock.copy(alpha = 0.22f) else Obsidian.copy(alpha = 0.72f),
                    )
                    .border(
                        1.dp,
                        if (isLocked) EmeraldLock.copy(alpha = 0.85f) else Hairline,
                        RoundedCornerShape(20.dp),
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CenterFocusStrong,
                    contentDescription = null,
                    tint = if (isLocked) EmeraldLock else ApertureAmber,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = if (state.isCapturing) {
                        stringResource(R.string.guidance_capturing)
                    } else {
                        stringResource(cue.textRes)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isLocked) EmeraldLock else Alabaster,
                )
                val evDisplay = "%+.1f".format(targetEvStops)
                Text(
                    text = "EV $evDisplay",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSilver,
                )
            }

            Spacer(Modifier.height(10.dp))

            // Quick Zoom Selector + PRO Deck Toggle
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val zoomOptions = remember(state.minZoomRatio, state.maxZoomRatio) {
                    buildList {
                        if (state.minZoomRatio <= 0.75f) add(state.minZoomRatio)
                        add(1f)
                        if (state.maxZoomRatio >= 2f) add(2f)
                        if (state.maxZoomRatio >= 3f) add(3f)
                    }
                }
                zoomOptions.forEach { z ->
                    val selected = abs(state.zoomRatio - z) < 0.2f
                    val label = if (abs(z - z.roundToInt()) < 0.08f) "${z.roundToInt()}×" else "%.1f×".format(z)
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(if (selected) ApertureAmber.copy(alpha = 0.22f) else Obsidian.copy(alpha = 0.62f))
                            .border(1.dp, if (selected) ApertureAmber else Hairline, CircleShape)
                            .clickable { onZoomChange(z) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) ApertureAmber else Alabaster,
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("camera_pro_deck_toggle")
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (state.showProDeck) ApertureAmber else Obsidian.copy(alpha = 0.68f))
                        .border(1.dp, if (state.showProDeck) ApertureAmber else Hairline, RoundedCornerShape(14.dp))
                        .clickable(onClick = onToggleProDeck)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = stringResource(R.string.cd_toggle_controls),
                            tint = if (state.showProDeck) Obsidian else Alabaster,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = stringResource(R.string.label_controls),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.showProDeck) Obsidian else Alabaster,
                        )
                    }
                }
            }

            // Expandable Pro Control Deck (EV bias, White Balance, Grid)
            AnimatedVisibility(
                visible = state.showProDeck,
                enter = slideInVertically { it / 2 } + fadeIn(),
                exit = slideOutVertically { it / 2 } + fadeOut(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Charcoal.copy(alpha = 0.94f))
                        .border(1.dp, Hairline, RoundedCornerShape(18.dp))
                        .padding(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PrecisionAdjustmentSlider(
                        label = stringResource(R.string.label_ev_control),
                        value = state.manualEvBias,
                        valueRange = -2.0f..2.0f,
                        displayValue = "%+.2f EV".format(state.manualEvBias),
                        onValueChange = onSetManualEvBias,
                        onReset = { onSetManualEvBias(0f) },
                        testTag = "camera_ev_slider",
                    )

                    Text(
                        text = stringResource(R.string.label_wb_control),
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSilver,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(WhiteBalancePreset.entries) { wb ->
                            DarkroomPillChip(
                                label = "${stringResource(wb.labelRes)} ${wb.kelvinLabel}",
                                selected = state.whiteBalance == wb,
                                onClick = { onSelectWhiteBalance(wb) },
                                testTag = "camera_wb_${wb.name.lowercase()}",
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.label_grid_control),
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSilver,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        GridOverlay.entries.forEach { grid ->
                            DarkroomPillChip(
                                label = stringResource(grid.labelRes),
                                selected = state.gridOverlay == grid,
                                onClick = { onSelectGrid(grid) },
                                modifier = Modifier.weight(1f),
                                testTag = "camera_grid_${grid.name.lowercase()}",
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Primary Shutter Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // Library thumbnail shortcut
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Charcoal.copy(alpha = 0.85f))
                        .border(1.dp, Hairline, RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenLibrary)
                        .testTag("camera_library_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    if (latestPhoto != null) {
                        val thumb = remember(latestPhoto.thumbnailPath, latestPhoto.rawFilePath) {
                            val f = File(latestPhoto.thumbnailPath)
                            if (f.exists()) f else File(latestPhoto.rawFilePath)
                        }
                        AsyncImage(
                            model = thumb,
                            contentDescription = stringResource(R.string.cd_open_library),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.PhotoLibrary,
                            contentDescription = stringResource(R.string.cd_open_library),
                            tint = Alabaster,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                // Import existing photo button
                IconButton(
                    onClick = onImportPhoto,
                    modifier = Modifier.testTag("camera_import_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = stringResource(R.string.cd_import_photo),
                        tint = ApertureAmber,
                        modifier = Modifier.size(24.dp),
                    )
                }

                // Tactile Dual-Ring Rangefinder Shutter Button
                val ringScale by animateFloatAsState(
                    targetValue = if (state.isCapturing) 0.88f else 1f,
                    label = "shutterScale",
                )
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .scale(ringScale)
                        .clip(CircleShape)
                        .border(
                            width = 3.dp,
                            color = if (isLocked) EmeraldLock else Alabaster,
                            shape = CircleShape,
                        )
                        .clickable(enabled = !state.isCapturing && state.cameraError == null, onClick = triggerCapture)
                        .padding(6.dp)
                        .testTag("camera_shutter_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(if (isLocked) EmeraldLock else Alabaster),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (state.isCapturing) {
                            CircularProgressIndicator(
                                color = Obsidian,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                }

                // Placeholder spacer to keep shutter optically centered alongside right controls
                Spacer(Modifier.size(48.dp))

                // Switch Front / Rear Camera
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Charcoal.copy(alpha = 0.85f))
                        .border(1.dp, Hairline, CircleShape)
                        .clickable(onClick = onSwitchCamera)
                        .testTag("camera_switch_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Cameraswitch,
                        contentDescription = stringResource(R.string.cd_switch_camera),
                        tint = Alabaster,
                        modifier = Modifier.size(23.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactToggleChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) activeColor.copy(alpha = 0.18f) else Obsidian.copy(alpha = 0.65f))
            .border(
                1.dp,
                if (active) activeColor.copy(alpha = 0.75f) else Hairline,
                RoundedCornerShape(10.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) activeColor else MutedSilver,
            modifier = Modifier.size(13.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) activeColor else Alabaster.copy(alpha = 0.8f),
        )
    }
}
