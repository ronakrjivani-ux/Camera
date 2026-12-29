package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.model.FrameAnalysis
import com.example.model.GridOverlay
import com.example.model.HistogramData
import com.example.ui.theme.Alabaster
import com.example.ui.theme.ApertureAmber
import com.example.ui.theme.EmeraldLock
import com.example.ui.theme.Hairline
import com.example.ui.theme.HighlightCoral
import com.example.ui.theme.HistogramBlue
import com.example.ui.theme.HistogramGreen
import com.example.ui.theme.HistogramRed
import com.example.ui.theme.Obsidian
import kotlin.math.abs

/**
 * Renders the optical composition overlay (Rule of Thirds / Golden Ratio / Crosshair)
 * plus the live best-frame subject reticle and guidance line toward the optimal power point.
 */
@Composable
fun FramingGuideCanvas(
    gridOverlay: GridOverlay,
    analysis: FrameAnalysis,
    isLevel: Boolean,
    rollDegrees: Float,
    showBestFrameGuides: Boolean,
    modifier: Modifier = Modifier,
) {
    val animSubjectX by animateFloatAsState(
        targetValue = analysis.subjectX,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 220f),
        label = "subjectX",
    )
    val animSubjectY by animateFloatAsState(
        targetValue = analysis.subjectY,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 220f),
        label = "subjectY",
    )
    val animTargetX by animateFloatAsState(
        targetValue = analysis.targetPowerX,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 260f),
        label = "targetX",
    )
    val animTargetY by animateFloatAsState(
        targetValue = analysis.targetPowerY,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 260f),
        label = "targetY",
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val lineColor = Alabaster.copy(alpha = 0.24f)
        val strokeW = 1.dp.toPx()

        when (gridOverlay) {
            GridOverlay.THIRDS -> {
                for (i in 1..2) {
                    val x = w * (i / 3f)
                    val y = h * (i / 3f)
                    drawLine(lineColor, Offset(x, 0f), Offset(x, h), strokeW)
                    drawLine(lineColor, Offset(0f, y), Offset(w, y), strokeW)
                }
                // Subtle intersection ticks
                val pts = listOf(1f / 3f, 2f / 3f)
                for (px in pts) {
                    for (py in pts) {
                        val isTarget = abs(px - analysis.targetPowerX) < 0.05f &&
                            abs(py - analysis.targetPowerY) < 0.05f
                        drawCircle(
                            color = when {
                                isTarget && analysis.isOptimalLock -> EmeraldLock.copy(alpha = 0.9f)
                                isTarget -> ApertureAmber.copy(alpha = 0.65f)
                                else -> Alabaster.copy(alpha = 0.35f)
                            },
                            radius = if (isTarget) 4.dp.toPx() else 2.dp.toPx(),
                            center = Offset(w * px, h * py),
                        )
                    }
                }
            }

            GridOverlay.GOLDEN -> {
                val phi = 0.382f
                val phiInv = 0.618f
                drawLine(lineColor, Offset(w * phi, 0f), Offset(w * phi, h), strokeW)
                drawLine(lineColor, Offset(w * phiInv, 0f), Offset(w * phiInv, h), strokeW)
                drawLine(lineColor, Offset(0f, h * phi), Offset(w, h * phi), strokeW)
                drawLine(lineColor, Offset(0f, h * phiInv), Offset(w, h * phiInv), strokeW)
            }

            GridOverlay.CROSSHAIR -> {
                val cx = w * 0.5f
                val cy = h * 0.5f
                val arm = 28.dp.toPx()
                drawLine(lineColor, Offset(cx - arm, cy), Offset(cx + arm, cy), strokeW * 1.2f)
                drawLine(lineColor, Offset(cx, cy - arm), Offset(cx, cy + arm), strokeW * 1.2f)
                drawCircle(lineColor, radius = 14.dp.toPx(), center = Offset(cx, cy), style = Stroke(strokeW))
            }

            GridOverlay.OFF -> Unit
        }

        // Precision center artificial horizon level indicator
        val center = Offset(w * 0.5f, h * 0.5f)
        val horizonColor = if (isLevel) EmeraldLock else Alabaster.copy(alpha = 0.52f)
        val halfSpan = 56.dp.toPx()
        val gap = 16.dp.toPx()

        // Fixed outer reference ticks
        drawLine(
            color = Alabaster.copy(alpha = 0.4f),
            start = Offset(center.x - halfSpan - 12.dp.toPx(), center.y),
            end = Offset(center.x - halfSpan - 3.dp.toPx(), center.y),
            strokeWidth = 1.5.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Alabaster.copy(alpha = 0.4f),
            start = Offset(center.x + halfSpan + 3.dp.toPx(), center.y),
            end = Offset(center.x + halfSpan + 12.dp.toPx(), center.y),
            strokeWidth = 1.5.dp.toPx(),
            cap = StrokeCap.Round,
        )

        // Rotating horizon line
        rotate(degrees = -rollDegrees.coerceIn(-35f, 35f), pivot = center) {
            drawLine(
                color = horizonColor,
                start = Offset(center.x - halfSpan, center.y),
                end = Offset(center.x - gap, center.y),
                strokeWidth = if (isLevel) 2.2.dp.toPx() else 1.4.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = horizonColor,
                start = Offset(center.x + gap, center.y),
                end = Offset(center.x + halfSpan, center.y),
                strokeWidth = if (isLevel) 2.2.dp.toPx() else 1.4.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawCircle(
                color = horizonColor,
                radius = 2.5.dp.toPx(),
                center = center,
            )
        }

        // Best-frame live subject reticle + vector guide line to optimal thirds power point
        if (showBestFrameGuides) {
            val subjectPt = Offset(animSubjectX * w, animSubjectY * h)
            val targetPt = Offset(animTargetX * w, animTargetY * h)
            val accent = if (analysis.isOptimalLock) EmeraldLock else ApertureAmber

            // Connecting dashed guide when subject isn't yet locked onto optimal power point
            val distPx = (subjectPt - targetPt).getDistance()
            if (distPx > 14.dp.toPx() && !analysis.isOptimalLock) {
                drawLine(
                    color = accent.copy(alpha = 0.65f),
                    start = subjectPt,
                    end = targetPt,
                    strokeWidth = 1.25.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                )
            }

            // Target optimal power-point ring
            drawCircle(
                color = accent.copy(alpha = if (analysis.isOptimalLock) 0.9f else 0.55f),
                radius = if (analysis.isOptimalLock) 20.dp.toPx() else 13.dp.toPx(),
                center = targetPt,
                style = Stroke(width = if (analysis.isOptimalLock) 2.dp.toPx() else 1.2.dp.toPx()),
            )

            // Corner-bracket subject tracker
            val box = 16.dp.toPx()
            val corner = 6.dp.toPx()
            val bracketStroke = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
            val path = Path().apply {
                // Top-left
                moveTo(subjectPt.x - box, subjectPt.y - box + corner)
                lineTo(subjectPt.x - box, subjectPt.y - box)
                lineTo(subjectPt.x - box + corner, subjectPt.y - box)
                // Top-right
                moveTo(subjectPt.x + box - corner, subjectPt.y - box)
                lineTo(subjectPt.x + box, subjectPt.y - box)
                lineTo(subjectPt.x + box, subjectPt.y - box + corner)
                // Bottom-left
                moveTo(subjectPt.x - box, subjectPt.y + box - corner)
                lineTo(subjectPt.x - box, subjectPt.y + box)
                lineTo(subjectPt.x - box + corner, subjectPt.y + box)
                // Bottom-right
                moveTo(subjectPt.x + box - corner, subjectPt.y + box)
                lineTo(subjectPt.x + box, subjectPt.y + box)
                lineTo(subjectPt.x + box, subjectPt.y + box - corner)
            }
            drawPath(path, color = accent, style = bracketStroke)
        }

        // Subtle emerald lock vignette frame border when composition + level + lighting hit Optimal
        if (analysis.isOptimalLock) {
            val inset = 12.dp.toPx()
            val cLen = 20.dp.toPx()
            val cornerStroke = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
            val framePath = Path().apply {
                moveTo(inset, inset + cLen); lineTo(inset, inset); lineTo(inset + cLen, inset)
                moveTo(w - inset - cLen, inset); lineTo(w - inset, inset); lineTo(w - inset, inset + cLen)
                moveTo(inset, h - inset - cLen); lineTo(inset, h - inset); lineTo(inset + cLen, h - inset)
                moveTo(w - inset - cLen, h - inset); lineTo(w - inset, h - inset); lineTo(w - inset, h - inset - cLen)
            }
            drawPath(framePath, color = EmeraldLock.copy(alpha = 0.85f), style = cornerStroke)
        }
    }
}

/**
 * Animated tap-to-focus bracket ring shown transiently when user taps the viewfinder.
 */
@Composable
fun FocusRingIndicator(
    position: Offset,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val r = 34.dp.toPx()
        drawCircle(
            color = ApertureAmber,
            radius = r,
            center = position,
            style = Stroke(width = 1.8.dp.toPx()),
        )
        drawLine(ApertureAmber, Offset(position.x - r, position.y), Offset(position.x - r + 7.dp.toPx(), position.y), 1.8.dp.toPx())
        drawLine(ApertureAmber, Offset(position.x + r - 7.dp.toPx(), position.y), Offset(position.x + r, position.y), 1.8.dp.toPx())
        drawLine(ApertureAmber, Offset(position.x, position.y - r), Offset(position.x, position.y - r + 7.dp.toPx()), 1.8.dp.toPx())
        drawLine(ApertureAmber, Offset(position.x, position.y + r - 7.dp.toPx()), Offset(position.x, position.y + r), 1.8.dp.toPx())
    }
}

/**
 * Compact live luminance histogram for the camera viewfinder.
 */
@Composable
fun LiveHistogramBadge(
    bins: FloatArray,
    highlightClipPct: Float,
    modifier: Modifier = Modifier,
) {
    val hasClip = highlightClipPct > 9f
    Box(
        modifier = modifier
            .width(86.dp)
            .height(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Obsidian.copy(alpha = 0.68f))
            .border(1.dp, if (hasClip) HighlightCoral.copy(alpha = 0.6f) else Hairline.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
            .padding(horizontal = 6.dp, vertical = 5.dp)
            .semantics { contentDescription = "Live exposure histogram" },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (bins.isEmpty()) return@Canvas
            val w = size.width
            val h = size.height
            val step = w / (bins.size - 1).coerceAtLeast(1)

            val fillPath = Path().apply {
                moveTo(0f, h)
                for (i in bins.indices) {
                    val x = i * step
                    val y = h - (bins[i].coerceIn(0f, 1f) * h * 0.92f)
                    lineTo(x, y)
                }
                lineTo(w, h)
                close()
            }
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(Alabaster.copy(alpha = 0.55f), Alabaster.copy(alpha = 0.08f)),
                ),
            )
            // Highlight warning indicator bar on right edge
            if (hasClip) {
                drawLine(
                    color = HighlightCoral,
                    start = Offset(w, 0f),
                    end = Offset(w, h),
                    strokeWidth = 2.dp.toPx(),
                )
            }
        }
    }
}

/**
 * Full RGB + Luminance histogram panel for the Darkroom editor.
 */
@Composable
fun RgbHistogramPanel(
    histogram: HistogramData,
    summaryText: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = summaryText,
                style = MaterialTheme.typography.labelSmall,
                color = ApertureAmber,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.size(5.dp).clip(RoundedCornerShape(3.dp)).background(HistogramRed))
                Box(Modifier.size(5.dp).clip(RoundedCornerShape(3.dp)).background(HistogramGreen))
                Box(Modifier.size(5.dp).clip(RoundedCornerShape(3.dp)).background(HistogramBlue))
            }
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp),
        ) {
            val w = size.width
            val h = size.height
            // Subtle quarter grid lines
            for (q in 1..3) {
                val x = w * (q / 4f)
                drawLine(Hairline, Offset(x, 0f), Offset(x, h), 0.75.dp.toPx())
            }
            drawHistChannel(histogram.red, HistogramRed.copy(alpha = 0.65f), w, h)
            drawHistChannel(histogram.green, HistogramGreen.copy(alpha = 0.65f), w, h)
            drawHistChannel(histogram.blue, HistogramBlue.copy(alpha = 0.65f), w, h)
            drawHistChannel(histogram.luma, Alabaster.copy(alpha = 0.85f), w, h, filled = true)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawHistChannel(
    bins: FloatArray,
    color: Color,
    w: Float,
    h: Float,
    filled: Boolean = false,
) {
    if (bins.size < 2) return
    val step = w / (bins.size - 1)
    val linePath = Path().apply {
        moveTo(0f, h - bins[0].coerceIn(0f, 1f) * h * 0.92f)
        for (i in 1 until bins.size) {
            val x = i * step
            val y = h - bins[i].coerceIn(0f, 1f) * h * 0.92f
            lineTo(x, y)
        }
    }
    if (filled) {
        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(fillPath, color = color.copy(alpha = 0.14f))
    }
    drawPath(linePath, color = color, style = Stroke(width = 1.2.dp.toPx()))
}
