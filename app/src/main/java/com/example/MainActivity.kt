package com.example

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.AppDestination
import com.example.ui.ApertureViewModel
import com.example.ui.UiEvent
import com.example.ui.screens.CameraScreen
import com.example.ui.screens.DarkroomScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.PermissionScreen
import com.example.ui.theme.ApertureTheme
import com.example.ui.theme.Obsidian

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ApertureTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Obsidian,
                ) {
                    ApertureApp()
                }
            }
        }
    }
}

@Composable
private fun ApertureApp(
    viewModel: ApertureViewModel = viewModel(),
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current

    val destination by viewModel.destination.collectAsStateWithLifecycle()
    val cameraState by viewModel.cameraState.collectAsStateWithLifecycle()
    val darkroomState by viewModel.darkroomState.collectAsStateWithLifecycle()
    val libraryPhotos by viewModel.libraryPhotos.collectAsStateWithLifecycle()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var permissionRequestedOnce by remember { mutableStateOf(false) }
    var permanentlyDenied by remember { mutableStateOf(false) }

    // Re-check permission whenever returning from Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                    PackageManager.PERMISSION_GRANTED
                hasCameraPermission = granted
                if (granted) permanentlyDenied = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
        permissionRequestedOnce = true
        if (!granted && activity != null) {
            permanentlyDenied = !ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.CAMERA,
            )
        } else {
            permanentlyDenied = false
        }
    }

    // Zero-permission Android Photo Picker (Play Policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.importPhotoFromPicker(uri)
        }
    }

    val launchImportPicker: () -> Unit = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
        )
    }

    val openAppSettings: () -> Unit = {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null),
        )
        context.startActivity(intent)
    }

    // Collect one-shot UI events (toasts & share sheet)
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.Toast -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
                }
                is UiEvent.ShareImage -> {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "image/jpeg"
                        putExtra(Intent.EXTRA_STREAM, event.uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Share enhanced photo"))
                }
            }
        }
    }

    AnimatedContent(
        targetState = destination,
        transitionSpec = {
            fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(180))
        },
        label = "screenTransition",
    ) { dest ->
        when (dest) {
            AppDestination.CAMERA -> {
                if (hasCameraPermission) {
                    CameraScreen(
                        state = cameraState,
                        latestPhoto = libraryPhotos.firstOrNull(),
                        createRawFile = { viewModel.repository.createNewRawFile() },
                        onLevelChanged = viewModel::updateLevelState,
                        onAnalysisUpdated = viewModel::updateFrameAnalysis,
                        onZoomBoundsReady = viewModel::updateZoomBounds,
                        onZoomChange = viewModel::setZoomRatio,
                        onSwitchCamera = viewModel::switchCamera,
                        onCycleFlash = viewModel::cycleFlash,
                        onToggleScreenFillLight = viewModel::toggleScreenFillLight,
                        onCycleGrid = viewModel::cycleGrid,
                        onSelectGrid = viewModel::setGrid,
                        onSelectWhiteBalance = viewModel::setWhiteBalance,
                        onToggleAutoLight = viewModel::toggleAutoLight,
                        onToggleAutoEnhance = viewModel::toggleAutoEnhanceOnCapture,
                        onToggleCaptureQuality = viewModel::toggleCaptureQuality,
                        onToggleHistogram = viewModel::toggleHistogram,
                        onToggleProDeck = viewModel::toggleProDeck,
                        onSetManualEvBias = viewModel::setManualEvBias,
                        onCaptureStarted = { viewModel.setCapturing(true) },
                        onPhotoCaptured = viewModel::onPhotoCaptured,
                        onCaptureFailed = viewModel::onCaptureFailed,
                        onCameraError = viewModel::setCameraError,
                        onOpenLibrary = { viewModel.navigateTo(AppDestination.LIBRARY) },
                        onImportPhoto = launchImportPicker,
                    )
                } else {
                    PermissionScreen(
                        permanentlyDenied = permanentlyDenied && permissionRequestedOnce,
                        onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                        onOpenSettings = openAppSettings,
                        onImportPhoto = launchImportPicker,
                    )
                }
            }

            AppDestination.DARKROOM -> {
                DarkroomScreen(
                    state = darkroomState,
                    onBack = viewModel::navigateBack,
                    onSplitChange = viewModel::setSplitFraction,
                    onCompareModeChange = viewModel::setCompareMode,
                    onTabChange = viewModel::setDarkroomTab,
                    onSelectPreset = viewModel::selectPreset,
                    onReAuto = viewModel::applyReAuto,
                    onResetRaw = viewModel::resetToRaw,
                    onUpdateExposure = { v -> viewModel.updateAdjustments { it.copy(exposure = v) } },
                    onUpdateContrast = { v -> viewModel.updateAdjustments { it.copy(contrast = v) } },
                    onUpdateHighlights = { v -> viewModel.updateAdjustments { it.copy(highlights = v) } },
                    onUpdateShadows = { v -> viewModel.updateAdjustments { it.copy(shadows = v) } },
                    onUpdateWarmth = { v -> viewModel.updateAdjustments { it.copy(warmth = v) } },
                    onUpdateTint = { v -> viewModel.updateAdjustments { it.copy(tint = v) } },
                    onUpdateVibrance = { v -> viewModel.updateAdjustments { it.copy(vibrance = v) } },
                    onUpdateSharpness = { v -> viewModel.updateAdjustments { it.copy(sharpness = v) } },
                    onUpdateClarity = { v -> viewModel.updateAdjustments { it.copy(clarity = v) } },
                    onUpdateDenoise = { v -> viewModel.updateAdjustments { it.copy(denoise = v) } },
                    onUpdateVignette = { v -> viewModel.updateAdjustments { it.copy(vignette = v) } },
                    onSelectUpscale = viewModel::setUpscaleFactor,
                    onApplyHdBoost = viewModel::applyHdQualityBoost,
                    onSelectCrop = viewModel::setCropAspect,
                    onSave = viewModel::saveEnhancedToGallery,
                    onShare = viewModel::shareEnhancedPhoto,
                    onImportPhoto = launchImportPicker,
                )
            }

            AppDestination.LIBRARY -> {
                LibraryScreen(
                    photos = libraryPhotos,
                    onBack = viewModel::navigateBack,
                    onOpenPhoto = viewModel::openEntryInDarkroom,
                    onDeletePhoto = viewModel::deleteEntry,
                    onImportPhoto = launchImportPicker,
                )
            }
        }
    }
}

private tailrec fun Context.findActivity(): ComponentActivity? = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
