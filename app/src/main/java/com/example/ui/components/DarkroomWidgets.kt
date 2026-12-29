package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CompareMode
import com.example.ui.theme.Alabaster
import com.example.ui.theme.ApertureAmber
import com.example.ui.theme.EmeraldLock
import com.example.ui.theme.Hairline
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.Obsidian
import kotlin.math.roundToInt

/**
 * Interactive Before / After comparison viewport supporting:
 *  - Draggable split curtain with RAW / PRO badges
 *  - Side-by-side comparison mode
 *  - Press-and-hold anywhere to temporarily inspect original RAW
 */
@Composable
fun BeforeAfterViewport(
    rawBitmap: Bitmap,
    enhancedBitmap: Bitmap,
    compareMode: CompareMode,
    splitFraction: Float,
    onSplitChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rawImage = remember(rawBitmap) { rawBitmap.asImageBitmap() }
    val enhancedImage = remember(enhancedBitmap) { enhancedBitmap.asImageBitmap() }
    var holdingRaw by remember { mutableStateOf(false) }

    when (compareMode) {
        CompareMode.SIDE_BY_SIDE -> {
            Row(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Obsidian)
                        .border(1.dp, Hairline, RoundedCornerShape(14.dp)),
                ) {
                    Image(
                        bitmap = rawImage,
                        contentDescription = stringResource(R.string.darkroom_raw),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                    CornerLabelPill(
                        text = stringResource(R.string.darkroom_raw),
                        accentColor = MutedSilver,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Obsidian)
                        .border(1.dp, ApertureAmber.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
                ) {
                    Image(
                        bitmap = enhancedImage,
                        contentDescription = stringResource(R.string.darkroom_enhanced),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                    CornerLabelPill(
                        text = stringResource(R.string.darkroom_enhanced),
                        accentColor = ApertureAmber,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp),
                    )
                }
            }
        }

        CompareMode.SPLIT -> {
            var boxSize by remember { mutableStateOf(IntSize.Zero) }
            val activeSplit = if (holdingRaw) 1f else splitFraction

            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Obsidian)
                    .border(1.dp, Hairline, RoundedCornerShape(16.dp))
                    .onSizeChanged { boxSize = it }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                holdingRaw = true
                                tryAwaitRelease()
                                holdingRaw = false
                            },
                        )
                    }
                    .pointerInput(boxSize.width) {
                        if (boxSize.width <= 0) return@pointerInput
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            val next = (change.position.x / boxSize.width.toFloat()).coerceIn(0.05f, 0.95f)
                            onSplitChange(next)
                        }
                    },
            ) {
                // Base layer: Enhanced photo rendered full-width
                Image(
                    bitmap = enhancedImage,
                    contentDescription = stringResource(R.string.darkroom_enhanced),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )

                // Left clipped layer: Original RAW photo
                if (activeSplit > 0.01f) {
                    Canvas(modifier = Modifier.fillMaxSize().clipToBounds()) {
                        val splitX = size.width * activeSplit
                        clipRect(left = 0f, top = 0f, right = splitX, bottom = size.height) {
                            // Fit center calculation matching ContentScale.Fit
                            val srcW = rawImage.width.toFloat()
                            val srcH = rawImage.height.toFloat()
                            val scale = minOf(size.width / srcW, size.height / srcH)
                            val dstW = (srcW * scale).roundToInt()
                            val dstH = (srcH * scale).roundToInt()
                            val dstX = ((size.width - dstW) * 0.5f).roundToInt()
                            val dstY = ((size.height - dstH) * 0.5f).roundToInt()
                            drawImage(
                                image = rawImage,
                                dstOffset = IntOffset(dstX, dstY),
                                dstSize = IntSize(dstW, dstH),
                            )
                        }
                        // Crisp vertical split divider
                        if (!holdingRaw) {
                            drawLine(
                                color = Alabaster.copy(alpha = 0.9f),
                                start = Offset(splitX, 0f),
                                end = Offset(splitX, size.height),
                                strokeWidth = 1.6.dp.toPx(),
                            )
                        }
                    }
                }

                // Draggable circular handle centered on split line
                if (!holdingRaw && boxSize.width > 0 && boxSize.height > 0) {
                    val density = androidx.compose.ui.platform.LocalDensity.current
                    val halfHandlePx = with(density) { 17.dp.toPx() }
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .offset {
                                IntOffset(
                                    x = (boxSize.width * activeSplit - halfHandlePx).roundToInt()
                                        .coerceIn(0, (boxSize.width - (halfHandlePx * 2).roundToInt()).coerceAtLeast(0)),
                                    y = 0,
                                )
                            }
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Obsidian.copy(alpha = 0.86f))
                            .border(1.5.dp, Alabaster, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Code,
                            contentDescription = null,
                            tint = ApertureAmber,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                CornerLabelPill(
                    text = if (holdingRaw) stringResource(R.string.darkroom_raw) else stringResource(R.string.darkroom_raw),
                    accentColor = MutedSilver,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                )
                if (!holdingRaw) {
                    CornerLabelPill(
                        text = stringResource(R.string.darkroom_enhanced),
                        accentColor = ApertureAmber,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun CornerLabelPill(
    text: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Obsidian.copy(alpha = 0.72f))
            .border(1.dp, Hairline.copy(alpha = 0.8f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(accentColor),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = Alabaster,
        )
    }
}

/**
 * Clean precision slider for Darkroom tonal & color adjustments.
 * Displays crisp monospace value readout and double-tap reset support on the label.
 */
@Composable
fun PrecisionAdjustmentSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    displayValue: String,
    onValueChange: (Float) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "",
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = { onReset() })
                },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = displayValue,
                style = MaterialTheme.typography.labelMedium,
                color = if (kotlin.math.abs(value) > 0.01f) ApertureAmber else MutedSilver,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = Alabaster,
                activeTrackColor = ApertureAmber,
                inactiveTrackColor = Hairline,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier),
        )
    }
}

/**
 * Accessible compact pill toggle chip ensuring >= 48dp touch target without bloating visuals.
 */
@Composable
fun DarkroomPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = ApertureAmber,
    testTag: String = "",
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (selected) activeColor.copy(alpha = 0.18f) else Obsidian.copy(alpha = 0.65f),
            )
            .border(
                width = 1.dp,
                color = if (selected) activeColor.copy(alpha = 0.85f) else Hairline,
                shape = RoundedCornerShape(10.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) activeColor else Alabaster.copy(alpha = 0.85f),
        )
    }
}

@Composable
fun MetricPill(
    label: String,
    score: Int,
    locked: Boolean,
    modifier: Modifier = Modifier,
) {
    val tint = when {
        locked || score >= 82 -> EmeraldLock
        score >= 62 -> ApertureAmber
        else -> Alabaster.copy(alpha = 0.8f)
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Obsidian.copy(alpha = 0.65f))
            .border(1.dp, tint.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
            .padding(horizontal = 7.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MutedSilver,
        )
        Text(
            text = "$score",
            style = MaterialTheme.typography.labelMedium,
            color = tint,
        )
    }
}
