package com.example.engine

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.example.model.FrameAnalysis
import com.example.model.GuidanceCue
import com.example.model.LightCondition
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Real-time CameraX luminance & gradient-saliency analyzer.
 * Computes:
 *  - 32-bin live luminance histogram & shadow/highlight clipping
 *  - Salient subject centroid via Sobel-like edge energy
 *  - Nearest rule-of-thirds / golden-ratio power point and framing score
 *  - Optimal EV exposure compensation delta for smart lighting balance
 */
class FrameAndLightAnalyzer(
    private val isFrontCamera: () -> Boolean,
    private val currentRollDegrees: () -> Float,
    private val onAnalysis: (FrameAnalysis) -> Unit,
) : ImageAnalysis.Analyzer {

    private var lastProcessedMs = 0L
    private var smoothSubjectX = 0.5f
    private var smoothSubjectY = 0.5f
    private var smoothEvDelta = 0f

    override fun analyze(image: ImageProxy) {
        val now = System.currentTimeMillis()
        if (now - lastProcessedMs < 110L) {
            image.close()
            return
        }
        lastProcessedMs = now

        try {
            val plane = image.planes.firstOrNull()
            if (plane == null) {
                image.close()
                return
            }

            val buffer = plane.buffer
            val rowStride = plane.rowStride
            val pixelStride = plane.pixelStride
            val width = image.width
            val height = image.height
            val rotation = image.imageInfo.rotationDegrees
            val front = isFrontCamera()

            // Sample into a compact 48x36 luminance grid for ultra-fast, zero-GC processing
            val gridW = 48
            val gridH = 36
            val lumaGrid = FloatArray(gridW * gridH)
            val histogram = FloatArray(32)
            var sumLuma = 0f
            var shadowClip = 0
            var highlightClip = 0
            val totalSamples = gridW * gridH

            for (gy in 0 until gridH) {
                val srcY = (gy * height) / gridH
                val rowOffset = srcY * rowStride
                for (gx in 0 until gridW) {
                    val srcX = (gx * width) / gridW
                    val idx = rowOffset + srcX * pixelStride
                    if (idx < buffer.limit()) {
                        val raw = buffer.get(idx).toInt() and 0xFF
                        val norm = raw / 255f
                        lumaGrid[gy * gridW + gx] = norm
                        sumLuma += norm
                        val bin = (raw shr 3).coerceIn(0, 31)
                        histogram[bin] += 1f
                        if (raw <= 14) shadowClip++
                        if (raw >= 242) highlightClip++
                    }
                }
            }

            // Normalize histogram so peak = 1.0f for clean UI curve rendering
            val maxBin = histogram.maxOrNull()?.coerceAtLeast(1f) ?: 1f
            for (i in histogram.indices) {
                histogram[i] = histogram[i] / maxBin
            }

            val meanLuma = sumLuma / totalSamples.toFloat()
            val shadowPct = (shadowClip * 100f) / totalSamples
            val highlightPct = (highlightClip * 100f) / totalSamples

            // Compute edge-contrast gradient saliency centroid in upright preview coordinates
            var weightedX = 0f
            var weightedY = 0f
            var totalEnergy = 0f

            for (gy in 1 until gridH - 1) {
                for (gx in 1 until gridW - 1) {
                    val center = lumaGrid[gy * gridW + gx]
                    val dx = abs(lumaGrid[gy * gridW + gx + 1] - lumaGrid[gy * gridW + gx - 1])
                    val dy = abs(lumaGrid[(gy + 1) * gridW + gx] - lumaGrid[(gy - 1) * gridW + gx])
                    val grad = dx + dy
                    // Mild emphasis on well-exposed textured regions
                    val exposureWeight = if (center in 0.12f..0.92f) 1.0f else 0.35f
                    val energy = grad * grad * exposureWeight
                    if (energy > 0.008f) {
                        val u = gx.toFloat() / (gridW - 1)
                        val v = gy.toFloat() / (gridH - 1)
                        val (uprightX, uprightY) = mapToUpright(u, v, rotation, front)
                        weightedX += uprightX * energy
                        weightedY += uprightY * energy
                        totalEnergy += energy
                    }
                }
            }

            val rawSubjectX = if (totalEnergy > 0.25f) (weightedX / totalEnergy).coerceIn(0.12f, 0.88f) else 0.5f
            val rawSubjectY = if (totalEnergy > 0.25f) (weightedY / totalEnergy).coerceIn(0.12f, 0.88f) else 0.5f

            // Temporal smoothing so reticle glides gracefully instead of jittering
            smoothSubjectX += (rawSubjectX - smoothSubjectX) * 0.28f
            smoothSubjectY += (rawSubjectY - smoothSubjectY) * 0.28f

            // Pick nearest rule-of-thirds power intersection
            val thirdsX = if (smoothSubjectX < 0.5f) 0.333f else 0.667f
            val thirdsY = if (smoothSubjectY < 0.5f) 0.333f else 0.667f
            val distToPower = hypot(smoothSubjectX - thirdsX, smoothSubjectY - thirdsY)

            // Evaluate lighting condition & recommended EV compensation delta
            val targetLuma = 0.47f
            var evDelta = (targetLuma - meanLuma) * 3.1f
            // Guard against blowing bright skies/highlights
            if (highlightPct > 8f) {
                evDelta = evDelta.coerceAtMost(-0.45f)
            }
            evDelta = evDelta.coerceIn(-1.6f, 1.6f)
            smoothEvDelta += (evDelta - smoothEvDelta) * 0.25f

            val lightCondition = when {
                highlightPct > 10f -> LightCondition.HARSH_HIGHLIGHTS
                meanLuma < 0.28f -> LightCondition.LOW_LIGHT
                shadowPct > 18f && highlightPct > 5f -> LightCondition.HIGH_CONTRAST
                else -> LightCondition.OPTIMAL
            }

            val lightPenalty =
                (abs(meanLuma - targetLuma) * 115f) +
                    (highlightPct * 1.4f) +
                    (shadowPct * 0.7f)
            val lightScore = (100f - lightPenalty).roundToInt().coerceIn(28, 100)

            val roll = currentRollDegrees()
            val rollPenalty = abs(roll).coerceAtMost(20f) * 1.8f
            val compPenalty = (distToPower * 135f).coerceAtMost(55f)
            val framingScore = (100f - compPenalty - rollPenalty * 0.45f).roundToInt().coerceIn(30, 100)

            val isLevel = abs(roll) <= 1.8f
            val isWellPlaced = distToPower <= 0.105f
            val isWellLit = lightCondition == LightCondition.OPTIMAL && lightScore >= 72
            val isOptimalLock = isLevel && isWellPlaced && isWellLit

            val cue = when {
                isOptimalLock -> GuidanceCue.OPTIMAL
                abs(roll) > 2.6f && roll > 0f -> GuidanceCue.TILT_LEFT
                abs(roll) > 2.6f && roll < 0f -> GuidanceCue.TILT_RIGHT
                lightCondition == LightCondition.LOW_LIGHT -> GuidanceCue.LOW_LIGHT
                lightCondition == LightCondition.HARSH_HIGHLIGHTS -> GuidanceCue.HARSH_HIGHLIGHTS
                (thirdsX - smoothSubjectX) > 0.085f -> GuidanceCue.MOVE_SUBJECT_RIGHT
                (smoothSubjectX - thirdsX) > 0.085f -> GuidanceCue.MOVE_SUBJECT_LEFT
                (thirdsY - smoothSubjectY) > 0.095f -> GuidanceCue.TILT_DOWN
                (smoothSubjectY - thirdsY) > 0.095f -> GuidanceCue.TILT_UP
                else -> GuidanceCue.LEVEL_GOOD
            }

            onAnalysis(
                FrameAnalysis(
                    meanLuminance = meanLuma,
                    shadowClipPct = shadowPct,
                    highlightClipPct = highlightPct,
                    lumaHistogram = histogram,
                    subjectX = smoothSubjectX,
                    subjectY = smoothSubjectY,
                    targetPowerX = thirdsX,
                    targetPowerY = thirdsY,
                    framingScore = framingScore,
                    lightScore = lightScore,
                    recommendedEvDelta = smoothEvDelta,
                    lightCondition = lightCondition,
                    guidanceCue = cue,
                    isOptimalLock = isOptimalLock,
                )
            )
        } finally {
            image.close()
        }
    }

    private fun mapToUpright(
        u: Float,
        v: Float,
        rotationDegrees: Int,
        mirrorX: Boolean,
    ): Pair<Float, Float> {
        val (rx, ry) = when (((rotationDegrees % 360) + 360) % 360) {
            90 -> (1f - v) to u
            180 -> (1f - u) to (1f - v)
            270 -> v to (1f - u)
            else -> u to v
        }
        return if (mirrorX) (1f - rx) to ry else rx to ry
    }
}
