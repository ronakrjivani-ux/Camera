package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerticalSplit
import androidx.compose.material.icons.rounded.ViewColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CompareMode
import com.example.model.CropAspect
import com.example.model.DarkroomTab
import com.example.model.PhotoPreset
import com.example.model.UpscaleFactor
import com.example.ui.DarkroomUiState
import com.example.ui.components.BeforeAfterViewport
import com.example.ui.components.DarkroomPillChip
import com.example.ui.components.PrecisionAdjustmentSlider
import com.example.ui.components.RgbHistogramPanel
import com.example.ui.theme.Alabaster
import com.example.ui.theme.ApertureAmber
import com.example.ui.theme.Charcoal
import com.example.ui.theme.EmeraldLock
import com.example.ui.theme.Hairline
import com.example.ui.theme.HairlineSubtle
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.Obsidian
import kotlin.math.roundToInt

@Composable
fun DarkroomScreen(
    state: DarkroomUiState,
    onBack: () -> Unit,
    onSplitChange: (Float) -> Unit,
    onCompareModeChange: (CompareMode) -> Unit,
    onTabChange: (DarkroomTab) -> Unit,
    onSelectPreset: (PhotoPreset) -> Unit,
    onReAuto: () -> Unit,
    onResetRaw: () -> Unit,
    onUpdateExposure: (Float) -> Unit,
    onUpdateContrast: (Float) -> Unit,
    onUpdateHighlights: (Float) -> Unit,
    onUpdateShadows: (Float) -> Unit,
    onUpdateWarmth: (Float) -> Unit,
    onUpdateTint: (Float) -> Unit,
    onUpdateVibrance: (Float) -> Unit,
    onUpdateSharpness: (Float) -> Unit,
    onUpdateClarity: (Float) -> Unit,
    onUpdateDenoise: (Float) -> Unit,
    onUpdateVignette: (Float) -> Unit,
    onSelectUpscale: (UpscaleFactor) -> Unit,
    onApplyHdBoost: () -> Unit,
    onSelectCrop: (CropAspect) -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onImportPhoto: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onBack() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Obsidian)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        // Top Action Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("darkroom_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = Alabaster,
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.darkroom_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = Alabaster,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(
                        if (state.compareMode == CompareMode.SPLIT) R.string.darkroom_before_after
                        else R.string.darkroom_side_by_side,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSilver,
                    maxLines = 1,
                )
            }

            IconButton(
                onClick = {
                    val next = if (state.compareMode == CompareMode.SPLIT) {
                        CompareMode.SIDE_BY_SIDE
                    } else {
                        CompareMode.SPLIT
                    }
                    onCompareModeChange(next)
                },
                enabled = state.enhancedBitmap != null,
                modifier = Modifier.testTag("darkroom_compare_toggle"),
            ) {
                Icon(
                    imageVector = if (state.compareMode == CompareMode.SPLIT) {
                        Icons.Rounded.ViewColumn
                    } else {
                        Icons.Rounded.VerticalSplit
                    },
                    contentDescription = stringResource(R.string.darkroom_split_mode),
                    tint = Alabaster,
                )
            }

            IconButton(
                onClick = onShare,
                enabled = state.activeEntry != null && !state.isSharing,
                modifier = Modifier.testTag("darkroom_share_button"),
            ) {
                if (state.isSharing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = ApertureAmber,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = stringResource(R.string.darkroom_share),
                        tint = Alabaster,
                    )
                }
            }

            Button(
                onClick = onSave,
                enabled = state.activeEntry != null && !state.isSaving,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ApertureAmber,
                    contentColor = Obsidian,
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .height(40.dp)
                    .padding(end = 6.dp)
                    .testTag("darkroom_save_button"),
            ) {
                if (state.isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Obsidian,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.darkroom_save),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }

        // Preview Area
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            when {
                state.isProcessing -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(
                            color = ApertureAmber,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(34.dp),
                        )
                        Text(
                            text = stringResource(R.string.darkroom_enhancing),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedSilver,
                        )
                    }
                }

                state.croppedRawBitmap != null && state.enhancedBitmap != null -> {
                    BeforeAfterViewport(
                        rawBitmap = state.croppedRawBitmap,
                        enhancedBitmap = state.enhancedBitmap,
                        compareMode = state.compareMode,
                        splitFraction = state.splitFraction,
                        onSplitChange = onSplitChange,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = 6.dp),
                    )
                }

                else -> {
                    Column(
                        modifier = Modifier.padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.darkroom_empty_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = Alabaster,
                        )
                        Text(
                            text = stringResource(R.string.darkroom_empty_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedSilver,
                        )
                        Button(
                            onClick = onImportPhoto,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ApertureAmber,
                                contentColor = Obsidian,
                            ),
                        ) {
                            Text(stringResource(R.string.library_import_photo))
                        }
                    }
                }
            }
        }

        // Bottom Studio Control Dock
        if (state.enhancedBitmap != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                    .background(Charcoal)
                    .border(
                        width = 1.dp,
                        color = HairlineSubtle,
                        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                    )
                    .padding(top = 12.dp, bottom = 8.dp),
            ) {
                // Live RGB Histogram + Auto-calibrated Delta Readout
                RgbHistogramPanel(
                    histogram = state.histogram,
                    summaryText = state.adjustments.summaryBadge(),
                    modifier = Modifier.padding(horizontal = 14.dp),
                )

                Spacer(Modifier.height(8.dp))

                // Tab bar + Quick Re-Auto & Reset buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        item {
                            StudioTabButton(
                                icon = Icons.Rounded.AutoAwesome,
                                label = stringResource(R.string.darkroom_tab_looks),
                                selected = state.activeTab == DarkroomTab.LOOKS,
                                onClick = { onTabChange(DarkroomTab.LOOKS) },
                                testTag = "darkroom_tab_looks",
                            )
                        }
                        item {
                            StudioTabButton(
                                icon = Icons.Rounded.HighQuality,
                                label = stringResource(R.string.darkroom_tab_quality),
                                selected = state.activeTab == DarkroomTab.QUALITY,
                                onClick = { onTabChange(DarkroomTab.QUALITY) },
                                testTag = "darkroom_tab_quality",
                            )
                        }
                        item {
                            StudioTabButton(
                                icon = Icons.Rounded.Tune,
                                label = stringResource(R.string.darkroom_tab_adjust),
                                selected = state.activeTab == DarkroomTab.ADJUST,
                                onClick = { onTabChange(DarkroomTab.ADJUST) },
                                testTag = "darkroom_tab_adjust",
                            )
                        }
                        item {
                            StudioTabButton(
                                icon = Icons.Rounded.Crop,
                                label = stringResource(R.string.darkroom_tab_crop),
                                selected = state.activeTab == DarkroomTab.CROP,
                                onClick = { onTabChange(DarkroomTab.CROP) },
                                testTag = "darkroom_tab_crop",
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = onReAuto,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("darkroom_re_auto_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.darkroom_re_auto),
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldLock,
                            )
                        }
                        IconButton(
                            onClick = onResetRaw,
                            modifier = Modifier.testTag("darkroom_reset_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = stringResource(R.string.darkroom_reset_raw),
                                tint = MutedSilver,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                // Active Tab Body
                AnimatedContent(
                    targetState = state.activeTab,
                    label = "darkroomTabContent",
                ) { tab ->
                    when (tab) {
                        DarkroomTab.LOOKS -> {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                items(PhotoPreset.entries, key = { it.id }) { preset ->
                                    PresetCard(
                                        preset = preset,
                                        thumbnail = state.presetThumbnails[preset.id],
                                        selected = state.selectedPreset == preset,
                                        onClick = { onSelectPreset(preset) },
                                    )
                                }
                            }
                        }

                        DarkroomTab.QUALITY -> {
                            val adj = state.adjustments
                            val srcDims = state.sourceDimensions
                            val outDims = state.outputDimensions
                            val resText = when {
                                srcDims != null && outDims != null && state.upscaleFactor != UpscaleFactor.NATIVE ->
                                    "${srcDims.first}×${srcDims.second} → ${outDims.first}×${outDims.second}"
                                outDims != null -> "${outDims.first}×${outDims.second}"
                                else -> "Native"
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(198.dp)
                                    .verticalScroll(rememberScrollState())
                                    .padding(vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                // Resolution upgrade header + one-tap HD Boost button
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column {
                                        Text(
                                            text = stringResource(R.string.quality_resolution_label),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MutedSilver,
                                        )
                                        Text(
                                            text = resText,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (state.upscaleFactor != UpscaleFactor.NATIVE) EmeraldLock else Alabaster,
                                        )
                                    }
                                    Button(
                                        onClick = onApplyHdBoost,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = EmeraldLock,
                                            contentColor = Obsidian,
                                        ),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .padding(vertical = 4.dp)
                                            .testTag("quality_hd_boost_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.HighQuality,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = stringResource(R.string.quality_hd_boost),
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    }
                                }

                                // Upscale factor pills
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    UpscaleFactor.entries.forEach { factor ->
                                        DarkroomPillChip(
                                            label = stringResource(factor.labelRes),
                                            selected = state.upscaleFactor == factor,
                                            onClick = { onSelectUpscale(factor) },
                                            activeColor = EmeraldLock,
                                            modifier = Modifier.weight(1f),
                                            testTag = "upscale_${factor.name.lowercase()}",
                                        )
                                    }
                                }

                                PrecisionAdjustmentSlider(
                                    label = stringResource(R.string.adj_clarity),
                                    value = adj.clarity,
                                    valueRange = 0f..1.0f,
                                    displayValue = "+%d".format((adj.clarity * 100).roundToInt()),
                                    onValueChange = onUpdateClarity,
                                    onReset = { onUpdateClarity(0f) },
                                    testTag = "slider_clarity",
                                )
                                PrecisionAdjustmentSlider(
                                    label = stringResource(R.string.adj_denoise),
                                    value = adj.denoise,
                                    valueRange = 0f..1.0f,
                                    displayValue = "+%d".format((adj.denoise * 100).roundToInt()),
                                    onValueChange = onUpdateDenoise,
                                    onReset = { onUpdateDenoise(0f) },
                                    testTag = "slider_denoise",
                                )
                                PrecisionAdjustmentSlider(
                                    label = stringResource(R.string.adj_sharpness),
                                    value = adj.sharpness,
                                    valueRange = 0f..1.0f,
                                    displayValue = "+%d".format((adj.sharpness * 100).roundToInt()),
                                    onValueChange = onUpdateSharpness,
                                    onReset = { onUpdateSharpness(0f) },
                                    testTag = "slider_quality_detail",
                                )
                            }
                        }

                        DarkroomTab.ADJUST -> {
                            val adj = state.adjustments
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(178.dp)
                                    .verticalScroll(rememberScrollState())
                                    .padding(vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                PrecisionAdjustmentSlider(
                                    label = stringResource(R.string.adj_exposure),
                                    value = adj.exposure,
                                    valueRange = -2.0f..2.0f,
                                    displayValue = "%+.2f EV".format(adj.exposure),
                                    onValueChange = onUpdateExposure,
                                    onReset = { onUpdateExposure(0f) },
                                    testTag = "slider_exposure",
                                )
                                PrecisionAdjustmentSlider(
                                    label = stringResource(R.string.adj_contrast),
                                    value = adj.contrast,
                                    valueRange = -1.0f..1.0f,
                                    displayValue = "%+d".format((adj.contrast * 100).roundToInt()),
                                    onValueChange = onUpdateContrast,
                                    onReset = { onUpdateContrast(0f) },
                                    testTag = "slider_contrast",
                                )
                                PrecisionAdjustmentSlider(
                                    label = stringResource(R.string.adj_highlights),
                                    value = adj.highlights,
                                    valueRange = -1.0f..1.0f,
                                    displayValue = "%+d".format((adj.highlights * 100).roundToInt()),
                                    onValueChange = onUpdateHighlights,
                                    onReset = { onUpdateHighlights(0f) },
                                    testTag = "slider_highlights",
                                )
                                PrecisionAdjustmentSlider(
                                    label = stringResource(R.string.adj_shadows),
                                    value = adj.shadows,
                                    valueRange = -1.0f..1.0f,
                                    displayValue = "%+d".format((adj.shadows * 100).roundToInt()),
                                    onValueChange = onUpdateShadows,
                                    onReset = { onUpdateShadows(0f) },
                                    testTag = "slider_shadows",
                                )
                                PrecisionAdjustmentSlider(
                                    label = stringResource(R.string.adj_warmth),
                                    value = adj.warmth,
                                    valueRange = -1.0f..1.0f,
                                    displayValue = "%+dK".format((adj.warmth * 900).roundToInt()),
                                    onValueChange = onUpdateWarmth,
                                    onReset = { onUpdateWarmth(0f) },
                                    testTag = "slider_warmth",
                                )
                                PrecisionAdjustmentSlider(
                                    label = stringResource(R.string.adj_tint),
                                    value = adj.tint,
                                    valueRange = -1.0f..1.0f,
                                    displayValue = "%+d".format((adj.tint * 100).roundToInt()),
                                    onValueChange = onUpdateTint,
                                    onReset = { onUpdateTint(0f) },
                                    testTag = "slider_tint",
                                )
                                PrecisionAdjustmentSlider(
                                    label = stringResource(R.string.adj_vibrance),
                                    value = adj.vibrance,
                                    valueRange = -1.0f..1.0f,
                                    displayValue = "%+d".format((adj.vibrance * 100).roundToInt()),
                                    onValueChange = onUpdateVibrance,
                                    onReset = { onUpdateVibrance(0f) },
                                    testTag = "slider_vibrance",
                                )
                                PrecisionAdjustmentSlider(
                                    label = stringResource(R.string.adj_sharpness),
                                    value = adj.sharpness,
                                    valueRange = 0f..1.0f,
                                    displayValue = "+%d".format((adj.sharpness * 100).roundToInt()),
                                    onValueChange = onUpdateSharpness,
                                    onReset = { onUpdateSharpness(0f) },
                                    testTag = "slider_sharpness",
                                )
                                PrecisionAdjustmentSlider(
                                    label = stringResource(R.string.adj_vignette),
                                    value = adj.vignette,
                                    valueRange = 0f..1.0f,
                                    displayValue = "+%d".format((adj.vignette * 100).roundToInt()),
                                    onValueChange = onUpdateVignette,
                                    onReset = { onUpdateVignette(0f) },
                                    testTag = "slider_vignette",
                                )
                            }
                        }

                        DarkroomTab.CROP -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 18.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CropAspect.entries.forEach { aspect ->
                                    DarkroomPillChip(
                                        label = stringResource(aspect.labelRes),
                                        selected = state.cropAspect == aspect,
                                        onClick = { onSelectCrop(aspect) },
                                        modifier = Modifier.weight(1f),
                                        testTag = "crop_${aspect.name.lowercase()}",
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioTabButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) ApertureAmber.copy(alpha = 0.16f) else Obsidian.copy(alpha = 0.0f))
            .border(
                1.dp,
                if (selected) ApertureAmber.copy(alpha = 0.65f) else HairlineSubtle,
                RoundedCornerShape(10.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) ApertureAmber else MutedSilver,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) ApertureAmber else Alabaster.copy(alpha = 0.8f),
        )
    }
}

@Composable
private fun PresetCard(
    preset: PhotoPreset,
    thumbnail: Bitmap?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val thumbImage = remember(thumbnail) { thumbnail?.asImageBitmap() }

    Column(
        modifier = Modifier
            .width(74.dp)
            .clickable(onClick = onClick)
            .testTag("preset_${preset.id}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Obsidian)
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) ApertureAmber else Hairline,
                    shape = RoundedCornerShape(12.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (thumbImage != null) {
                Image(
                    bitmap = thumbImage,
                    contentDescription = stringResource(preset.labelRes),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Text(
            text = stringResource(preset.labelRes),
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) ApertureAmber else Alabaster.copy(alpha = 0.8f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
