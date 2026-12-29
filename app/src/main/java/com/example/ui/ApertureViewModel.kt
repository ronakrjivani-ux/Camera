package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ApertureDatabase
import com.example.data.PhotoEntry
import com.example.data.PhotoRepository
import com.example.engine.LevelState
import com.example.engine.PhotoEnhancer
import com.example.model.AppDestination
import com.example.model.CaptureQuality
import com.example.model.CompareMode
import com.example.model.CropAspect
import com.example.model.DarkroomTab
import com.example.model.EditAdjustments
import com.example.model.FlashSetting
import com.example.model.FrameAnalysis
import com.example.model.GridOverlay
import com.example.model.HistogramData
import com.example.model.PhotoPreset
import com.example.model.UpscaleFactor
import com.example.model.WhiteBalancePreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class CameraUiState(
    val isFrontCamera: Boolean = false,
    val flashSetting: FlashSetting = FlashSetting.AUTO,
    val screenFillLight: Boolean = false,
    val gridOverlay: GridOverlay = GridOverlay.THIRDS,
    val whiteBalance: WhiteBalancePreset = WhiteBalancePreset.AUTO,
    val autoLightEnabled: Boolean = true,
    val autoEnhanceOnCapture: Boolean = true,
    val captureQuality: CaptureQuality = CaptureQuality.BALANCED,
    val showHistogram: Boolean = true,
    val showProDeck: Boolean = false,
    val manualEvBias: Float = 0f,     // -2.0 .. +2.0 EV user trim
    val zoomRatio: Float = 1f,
    val minZoomRatio: Float = 1f,
    val maxZoomRatio: Float = 4f,
    val isCapturing: Boolean = false,
    val cameraError: String? = null,
    val levelState: LevelState = LevelState(),
    val frameAnalysis: FrameAnalysis = FrameAnalysis(),
)

data class DarkroomUiState(
    val activeEntry: PhotoEntry? = null,
    val rawBitmap: Bitmap? = null,
    val enhancedBitmap: Bitmap? = null,
    val croppedRawBitmap: Bitmap? = null,
    val presetThumbnails: Map<String, Bitmap> = emptyMap(),
    val autoBaselineAdjustments: EditAdjustments = EditAdjustments(),
    val adjustments: EditAdjustments = EditAdjustments(),
    val selectedPreset: PhotoPreset = PhotoPreset.PRO_AUTO,
    val cropAspect: CropAspect = CropAspect.ORIGINAL,
    val upscaleFactor: UpscaleFactor = UpscaleFactor.NATIVE,
    val sourceDimensions: Pair<Int, Int>? = null,
    val outputDimensions: Pair<Int, Int>? = null,
    val activeTab: DarkroomTab = DarkroomTab.LOOKS,
    val compareMode: CompareMode = CompareMode.SPLIT,
    val splitFraction: Float = 0.52f,
    val histogram: HistogramData = HistogramData(),
    val isProcessing: Boolean = false,
    val isSaving: Boolean = false,
    val isSharing: Boolean = false,
    val isModified: Boolean = false,
)

sealed class UiEvent {
    data class Toast(val message: String) : UiEvent()
    data class ShareImage(val uri: Uri) : UiEvent()
}

class ApertureViewModel(application: Application) : AndroidViewModel(application) {

    private val database = ApertureDatabase.getInstance(application)
    val repository = PhotoRepository(application, database.photoDao())

    private val _destination = MutableStateFlow(AppDestination.CAMERA)
    val destination: StateFlow<AppDestination> = _destination.asStateFlow()

    private val _cameraState = MutableStateFlow(CameraUiState())
    val cameraState: StateFlow<CameraUiState> = _cameraState.asStateFlow()

    private val _darkroomState = MutableStateFlow(DarkroomUiState())
    val darkroomState: StateFlow<DarkroomUiState> = _darkroomState.asStateFlow()

    val libraryPhotos: StateFlow<List<PhotoEntry>> = repository.allPhotos
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList(),
        )

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private var renderJob: Job? = null
    private var persistEditsJob: Job? = null

    fun navigateTo(dest: AppDestination) {
        _destination.value = dest
    }

    fun navigateBack() {
        _destination.value = when (_destination.value) {
            AppDestination.DARKROOM -> AppDestination.CAMERA
            AppDestination.LIBRARY -> AppDestination.CAMERA
            AppDestination.CAMERA -> AppDestination.CAMERA
        }
    }

    // --- Camera State Controls ---

    fun updateLevelState(level: LevelState) {
        _cameraState.update { it.copy(levelState = level) }
    }

    fun updateFrameAnalysis(analysis: FrameAnalysis) {
        _cameraState.update { it.copy(frameAnalysis = analysis) }
    }

    fun updateZoomBounds(minZoom: Float, maxZoom: Float) {
        _cameraState.update {
            it.copy(
                minZoomRatio = minZoom.coerceAtLeast(0.5f),
                maxZoomRatio = maxZoom.coerceAtLeast(1f),
                zoomRatio = it.zoomRatio.coerceIn(minZoom.coerceAtLeast(0.5f), maxZoom.coerceAtLeast(1f)),
            )
        }
    }

    fun setZoomRatio(ratio: Float) {
        _cameraState.update {
            it.copy(zoomRatio = ratio.coerceIn(it.minZoomRatio, it.maxZoomRatio))
        }
    }

    fun switchCamera() {
        _cameraState.update {
            val nextFront = !it.isFrontCamera
            it.copy(
                isFrontCamera = nextFront,
                screenFillLight = if (!nextFront) false else it.screenFillLight,
                zoomRatio = 1f,
            )
        }
    }

    fun cycleFlash() {
        _cameraState.update {
            val values = FlashSetting.entries
            val next = values[(values.indexOf(it.flashSetting) + 1) % values.size]
            it.copy(flashSetting = next)
        }
    }

    fun toggleScreenFillLight() {
        _cameraState.update { it.copy(screenFillLight = !it.screenFillLight) }
    }

    fun cycleGrid() {
        _cameraState.update {
            val values = GridOverlay.entries
            val next = values[(values.indexOf(it.gridOverlay) + 1) % values.size]
            it.copy(gridOverlay = next)
        }
    }

    fun setGrid(grid: GridOverlay) {
        _cameraState.update { it.copy(gridOverlay = grid) }
    }

    fun setWhiteBalance(wb: WhiteBalancePreset) {
        _cameraState.update { it.copy(whiteBalance = wb) }
    }

    fun toggleAutoLight() {
        _cameraState.update { it.copy(autoLightEnabled = !it.autoLightEnabled) }
    }

    fun toggleAutoEnhanceOnCapture() {
        _cameraState.update { it.copy(autoEnhanceOnCapture = !it.autoEnhanceOnCapture) }
    }

    fun toggleCaptureQuality() {
        _cameraState.update {
            val next = if (it.captureQuality == CaptureQuality.BALANCED) {
                CaptureQuality.ULTRA
            } else {
                CaptureQuality.BALANCED
            }
            it.copy(captureQuality = next)
        }
    }

    fun toggleHistogram() {
        _cameraState.update { it.copy(showHistogram = !it.showHistogram) }
    }

    fun toggleProDeck() {
        _cameraState.update { it.copy(showProDeck = !it.showProDeck) }
    }

    fun setManualEvBias(ev: Float) {
        _cameraState.update { it.copy(manualEvBias = ev.coerceIn(-2.0f, 2.0f)) }
    }

    fun setCapturing(capturing: Boolean) {
        _cameraState.update { it.copy(isCapturing = capturing) }
    }

    fun setCameraError(message: String?) {
        _cameraState.update { it.copy(cameraError = message) }
    }

    // --- Capture & Import Workflows ---

    fun onPhotoCaptured(rawFile: File) {
        val cam = _cameraState.value
        _cameraState.update { it.copy(isCapturing = false) }
        _destination.value = AppDestination.DARKROOM
        loadAndAutoEnhanceNewFile(
            rawFile = rawFile,
            applyAuto = cam.autoEnhanceOnCapture,
            framingScore = cam.frameAnalysis.framingScore,
            lightScore = cam.frameAnalysis.lightScore,
        )
    }

    fun onCaptureFailed(message: String) {
        _cameraState.update { it.copy(isCapturing = false) }
        _events.tryEmit(UiEvent.Toast(message))
    }

    fun importPhotoFromPicker(uri: Uri) {
        _destination.value = AppDestination.DARKROOM
        _darkroomState.update { it.copy(isProcessing = true) }
        viewModelScope.launch {
            val copied = repository.copyImportedUriToRaw(uri)
            if (copied == null) {
                _darkroomState.update { it.copy(isProcessing = false) }
                _events.emit(UiEvent.Toast("Unable to load selected photo."))
                return@launch
            }
            loadAndAutoEnhanceNewFile(
                rawFile = copied,
                applyAuto = true,
                framingScore = 82,
                lightScore = 76,
            )
        }
    }

    private fun loadAndAutoEnhanceNewFile(
        rawFile: File,
        applyAuto: Boolean,
        framingScore: Int,
        lightScore: Int,
    ) {
        renderJob?.cancel()
        _darkroomState.update {
            it.copy(
                isProcessing = true,
                activeEntry = null,
                splitFraction = 0.52f,
                activeTab = DarkroomTab.LOOKS,
            )
        }

        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                val srcDims = PhotoEnhancer.readImageDimensions(rawFile)
                val raw = PhotoEnhancer.decodeOrientedBitmap(rawFile, 1280) ?: return@withContext null
                val autoAdjust = PhotoEnhancer.analyzeAutoAdjustments(raw)
                val activePreset = if (applyAuto) PhotoPreset.PRO_AUTO else PhotoPreset.NATURAL
                val initialAdjust = if (applyAuto) autoAdjust else EditAdjustments()
                val enhanced = PhotoEnhancer.applyEnhancements(raw, initialAdjust, CropAspect.ORIGINAL)
                val hist = PhotoEnhancer.computeHistogram(enhanced)
                val thumbs = buildPresetThumbnails(raw, autoAdjust)
                val dims = srcDims ?: (raw.width to raw.height)
                LoadedDarkroomBundle(
                    raw = raw,
                    enhanced = enhanced,
                    croppedRaw = raw,
                    autoBaseline = autoAdjust,
                    adjustments = initialAdjust,
                    preset = activePreset,
                    histogram = hist,
                    thumbnails = thumbs,
                    sourceDims = dims,
                    upscale = UpscaleFactor.NATIVE,
                )
            }

            if (result == null) {
                _darkroomState.update { it.copy(isProcessing = false) }
                _events.emit(UiEvent.Toast("Could not decode photo."))
                return@launch
            }

            val savedEntry = repository.saveNewCapturedEntry(
                rawFile = rawFile,
                framingScore = framingScore,
                lightScore = lightScore,
                preset = result.preset,
                adjustments = result.adjustments,
                cropAspect = CropAspect.ORIGINAL,
                upscaleFactor = UpscaleFactor.NATIVE,
            )

            _darkroomState.update {
                it.copy(
                    activeEntry = savedEntry,
                    rawBitmap = result.raw,
                    enhancedBitmap = result.enhanced,
                    croppedRawBitmap = result.croppedRaw,
                    presetThumbnails = result.thumbnails,
                    autoBaselineAdjustments = result.autoBaseline,
                    adjustments = result.adjustments,
                    selectedPreset = result.preset,
                    cropAspect = CropAspect.ORIGINAL,
                    upscaleFactor = UpscaleFactor.NATIVE,
                    sourceDimensions = result.sourceDims,
                    outputDimensions = PhotoEnhancer.computeTargetDimensions(
                        result.sourceDims.first,
                        result.sourceDims.second,
                        CropAspect.ORIGINAL,
                        UpscaleFactor.NATIVE.scale,
                    ),
                    histogram = result.histogram,
                    isProcessing = false,
                    isModified = false,
                )
            }
        }
    }

    fun openEntryInDarkroom(entry: PhotoEntry) {
        renderJob?.cancel()
        _destination.value = AppDestination.DARKROOM
        _darkroomState.update {
            it.copy(
                activeEntry = entry,
                isProcessing = true,
                splitFraction = 0.52f,
            )
        }

        viewModelScope.launch {
            val file = File(entry.rawFilePath)
            val loaded = withContext(Dispatchers.Default) {
                val srcDims = PhotoEnhancer.readImageDimensions(file)
                val raw = PhotoEnhancer.decodeOrientedBitmap(file, 1280) ?: return@withContext null
                val autoBase = PhotoEnhancer.analyzeAutoAdjustments(raw)
                val adjustments = entry.toAdjustments()
                val crop = entry.toCropAspect()
                val upscale = entry.toUpscaleFactor()
                val croppedRaw = PhotoEnhancer.cropBitmapToAspect(raw, crop)
                val enhanced = PhotoEnhancer.applyEnhancements(raw, adjustments, crop)
                val hist = PhotoEnhancer.computeHistogram(enhanced)
                val thumbs = buildPresetThumbnails(raw, autoBase)
                LoadedDarkroomBundle(
                    raw = raw,
                    enhanced = enhanced,
                    croppedRaw = croppedRaw,
                    autoBaseline = autoBase,
                    adjustments = adjustments,
                    preset = PhotoPreset.fromId(entry.presetId),
                    histogram = hist,
                    thumbnails = thumbs,
                    crop = crop,
                    sourceDims = srcDims ?: (raw.width to raw.height),
                    upscale = upscale,
                )
            }

            if (loaded == null) {
                _darkroomState.update { it.copy(isProcessing = false) }
                _events.emit(UiEvent.Toast("Photo file is no longer available."))
                return@launch
            }

            _darkroomState.update {
                it.copy(
                    rawBitmap = loaded.raw,
                    croppedRawBitmap = loaded.croppedRaw,
                    enhancedBitmap = loaded.enhanced,
                    presetThumbnails = loaded.thumbnails,
                    autoBaselineAdjustments = loaded.autoBaseline,
                    adjustments = loaded.adjustments,
                    selectedPreset = loaded.preset,
                    cropAspect = loaded.crop,
                    upscaleFactor = loaded.upscale,
                    sourceDimensions = loaded.sourceDims,
                    outputDimensions = PhotoEnhancer.computeTargetDimensions(
                        loaded.sourceDims.first,
                        loaded.sourceDims.second,
                        loaded.crop,
                        loaded.upscale.scale,
                    ),
                    histogram = loaded.histogram,
                    isProcessing = false,
                    isModified = false,
                )
            }
        }
    }

    // --- Darkroom Interactive Edits ---

    fun setDarkroomTab(tab: DarkroomTab) {
        _darkroomState.update { it.copy(activeTab = tab) }
    }

    fun setCompareMode(mode: CompareMode) {
        _darkroomState.update { it.copy(compareMode = mode) }
    }

    fun setSplitFraction(fraction: Float) {
        _darkroomState.update { it.copy(splitFraction = fraction.coerceIn(0.06f, 0.94f)) }
    }

    fun selectPreset(preset: PhotoPreset) {
        val state = _darkroomState.value
        val nextAdjust = PhotoEnhancer.adjustmentsForPreset(preset, state.autoBaselineAdjustments)
        _darkroomState.update {
            it.copy(selectedPreset = preset, adjustments = nextAdjust, isModified = true)
        }
        scheduleRender(debounceMs = 0L)
        schedulePersistEdits()
    }

    fun applyReAuto() {
        val state = _darkroomState.value
        _darkroomState.update {
            it.copy(
                selectedPreset = PhotoPreset.PRO_AUTO,
                adjustments = state.autoBaselineAdjustments,
                isModified = true,
            )
        }
        scheduleRender(debounceMs = 0L)
        schedulePersistEdits()
        _events.tryEmit(UiEvent.Toast("Re-calibrated from histogram"))
    }

    fun resetToRaw() {
        _darkroomState.update { state ->
            val outDims = state.sourceDimensions?.let {
                PhotoEnhancer.computeTargetDimensions(it.first, it.second, CropAspect.ORIGINAL, UpscaleFactor.NATIVE.scale)
            }
            state.copy(
                selectedPreset = PhotoPreset.NATURAL,
                adjustments = EditAdjustments(),
                cropAspect = CropAspect.ORIGINAL,
                upscaleFactor = UpscaleFactor.NATIVE,
                outputDimensions = outDims,
                isModified = true,
            )
        }
        scheduleRender(debounceMs = 0L)
        schedulePersistEdits()
    }

    fun updateAdjustments(transform: (EditAdjustments) -> EditAdjustments) {
        _darkroomState.update {
            it.copy(adjustments = transform(it.adjustments), isModified = true)
        }
        scheduleRender(debounceMs = 35L)
        schedulePersistEdits()
    }

    fun setCropAspect(aspect: CropAspect) {
        _darkroomState.update { state ->
            val outDims = state.sourceDimensions?.let {
                PhotoEnhancer.computeTargetDimensions(it.first, it.second, aspect, state.upscaleFactor.scale)
            }
            state.copy(cropAspect = aspect, outputDimensions = outDims, isModified = true)
        }
        scheduleRender(debounceMs = 0L)
        schedulePersistEdits()
    }

    fun setUpscaleFactor(factor: UpscaleFactor) {
        _darkroomState.update { state ->
            val outDims = state.sourceDimensions?.let {
                PhotoEnhancer.computeTargetDimensions(it.first, it.second, state.cropAspect, factor.scale)
            }
            state.copy(upscaleFactor = factor, outputDimensions = outDims, isModified = true)
        }
        schedulePersistEdits()
    }

    fun applyHdQualityBoost() {
        _darkroomState.update { state ->
            val boosted = PhotoEnhancer.qualityBoostAdjustments(state.adjustments)
            val srcMax = maxOf(state.sourceDimensions?.first ?: 0, state.sourceDimensions?.second ?: 0)
            val bestUpscale = if (srcMax in 1..2100) UpscaleFactor.ULTRA_2X else UpscaleFactor.HD_1_5
            val outDims = state.sourceDimensions?.let {
                PhotoEnhancer.computeTargetDimensions(it.first, it.second, state.cropAspect, bestUpscale.scale)
            }
            state.copy(
                adjustments = boosted,
                upscaleFactor = bestUpscale,
                outputDimensions = outDims,
                isModified = true,
            )
        }
        scheduleRender(debounceMs = 0L)
        schedulePersistEdits()
        _events.tryEmit(UiEvent.Toast("HD Quality Boost applied"))
    }

    private fun scheduleRender(debounceMs: Long) {
        renderJob?.cancel()
        renderJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            val snapshot = _darkroomState.value
            val raw = snapshot.rawBitmap ?: return@launch
            val adj = snapshot.adjustments
            val crop = snapshot.cropAspect

            val rendered = withContext(Dispatchers.Default) {
                val croppedRaw = PhotoEnhancer.cropBitmapToAspect(raw, crop)
                val enhanced = PhotoEnhancer.applyEnhancements(raw, adj, crop)
                val hist = PhotoEnhancer.computeHistogram(enhanced)
                Triple(croppedRaw, enhanced, hist)
            }

            _darkroomState.update {
                it.copy(
                    croppedRawBitmap = rendered.first,
                    enhancedBitmap = rendered.second,
                    histogram = rendered.third,
                )
            }
        }
    }

    private fun schedulePersistEdits() {
        persistEditsJob?.cancel()
        persistEditsJob = viewModelScope.launch {
            delay(450L)
            val snapshot = _darkroomState.value
            val entry = snapshot.activeEntry ?: return@launch
            val updated = repository.updateEntryEdits(
                entry = entry,
                preset = snapshot.selectedPreset,
                adjustments = snapshot.adjustments,
                cropAspect = snapshot.cropAspect,
                upscaleFactor = snapshot.upscaleFactor,
            )
            _darkroomState.update {
                if (it.activeEntry?.id == updated.id) it.copy(activeEntry = updated) else it
            }
        }
    }

    fun saveEnhancedToGallery() {
        val snapshot = _darkroomState.value
        val entry = snapshot.activeEntry ?: return
        if (snapshot.isSaving) return
        _darkroomState.update { it.copy(isSaving = true) }

        viewModelScope.launch {
            val savedInfo = withContext(Dispatchers.IO) {
                val fullRaw = PhotoEnhancer.decodeOrientedBitmap(File(entry.rawFilePath), 3200)
                    ?: return@withContext null
                val fullEnhanced = PhotoEnhancer.applyEnhancements(
                    fullRaw,
                    snapshot.adjustments,
                    snapshot.cropAspect,
                )
                val finalOutput = PhotoEnhancer.upscaleHighQuality(
                    fullEnhanced,
                    snapshot.upscaleFactor.scale,
                    maxOutputDim = 4096,
                )
                val uri = PhotoEnhancer.saveEnhancedToMediaStore(getApplication(), finalOutput)
                val dimsText = "${finalOutput.width}×${finalOutput.height}"
                if (finalOutput != fullEnhanced && finalOutput != fullRaw) finalOutput.recycle()
                if (fullEnhanced != fullRaw) fullEnhanced.recycle()
                fullRaw.recycle()
                uri?.let { it to dimsText }
            }
            _darkroomState.update { it.copy(isSaving = false, isModified = false) }
            if (savedInfo != null) {
                _events.emit(UiEvent.Toast("Saved ${savedInfo.second} to Pictures/Aperture"))
            } else {
                _events.emit(UiEvent.Toast("Could not save photo to gallery."))
            }
        }
    }

    fun shareEnhancedPhoto() {
        val snapshot = _darkroomState.value
        val entry = snapshot.activeEntry ?: return
        if (snapshot.isSharing) return
        _darkroomState.update { it.copy(isSharing = true) }

        viewModelScope.launch {
            val shareUri = withContext(Dispatchers.IO) {
                val fullRaw = PhotoEnhancer.decodeOrientedBitmap(File(entry.rawFilePath), 2400)
                    ?: return@withContext null
                val fullEnhanced = PhotoEnhancer.applyEnhancements(
                    fullRaw,
                    snapshot.adjustments,
                    snapshot.cropAspect,
                )
                val finalOutput = PhotoEnhancer.upscaleHighQuality(
                    fullEnhanced,
                    snapshot.upscaleFactor.scale,
                    maxOutputDim = 3200,
                )
                val uri = PhotoEnhancer.createShareUri(getApplication(), finalOutput)
                if (finalOutput != fullEnhanced && finalOutput != fullRaw) finalOutput.recycle()
                if (fullEnhanced != fullRaw) fullEnhanced.recycle()
                fullRaw.recycle()
                uri
            }
            _darkroomState.update { it.copy(isSharing = false) }
            if (shareUri != null) {
                _events.emit(UiEvent.ShareImage(shareUri))
            } else {
                _events.emit(UiEvent.Toast("Could not prepare photo for sharing."))
            }
        }
    }

    fun deleteEntry(entry: PhotoEntry) {
        viewModelScope.launch {
            repository.deleteEntry(entry)
            if (_darkroomState.value.activeEntry?.id == entry.id) {
                _darkroomState.update { DarkroomUiState() }
            }
            _events.emit(UiEvent.Toast("Frame deleted"))
        }
    }

    private fun buildPresetThumbnails(raw: Bitmap, autoBase: EditAdjustments): Map<String, Bitmap> {
        val map = LinkedHashMap<String, Bitmap>(PhotoPreset.entries.size)
        for (preset in PhotoPreset.entries) {
            val adj = PhotoEnhancer.adjustmentsForPreset(preset, autoBase)
            map[preset.id] = PhotoEnhancer.renderPresetThumbnail(raw, adj)
        }
        return map
    }

    private data class LoadedDarkroomBundle(
        val raw: Bitmap,
        val enhanced: Bitmap,
        val croppedRaw: Bitmap,
        val autoBaseline: EditAdjustments,
        val adjustments: EditAdjustments,
        val preset: PhotoPreset,
        val histogram: HistogramData,
        val thumbnails: Map<String, Bitmap>,
        val crop: CropAspect = CropAspect.ORIGINAL,
        val sourceDims: Pair<Int, Int>,
        val upscale: UpscaleFactor = UpscaleFactor.NATIVE,
    )
}
