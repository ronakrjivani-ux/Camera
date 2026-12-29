package com.example.model

import androidx.annotation.StringRes
import com.example.R

enum class AppDestination {
    CAMERA,
    DARKROOM,
    LIBRARY,
}

enum class FlashSetting(@StringRes val labelRes: Int) {
    OFF(R.string.label_flash_off),
    AUTO(R.string.label_flash_auto),
    ON(R.string.label_flash_on),
    TORCH(R.string.label_flash_torch),
}

enum class GridOverlay(@StringRes val labelRes: Int) {
    THIRDS(R.string.label_grid_thirds),
    GOLDEN(R.string.label_grid_golden),
    CROSSHAIR(R.string.label_grid_cross),
    OFF(R.string.label_grid_off),
}

enum class WhiteBalancePreset(
    @StringRes val labelRes: Int,
    val kelvinLabel: String,
) {
    AUTO(R.string.label_wb_auto, "AWB"),
    DAYLIGHT(R.string.label_wb_daylight, "5600K"),
    CLOUDY(R.string.label_wb_cloudy, "6500K"),
    TUNGSTEN(R.string.label_wb_tungsten, "3200K"),
    GOLDEN(R.string.label_wb_golden, "4400K"),
}

enum class CropAspect(
    @StringRes val labelRes: Int,
    val ratio: Float?, // width / height, null = original
) {
    ORIGINAL(R.string.crop_original, null),
    PORTRAIT_4_5(R.string.crop_4_5, 4f / 5f),
    SQUARE_1_1(R.string.crop_1_1, 1f),
    WIDE_16_9(R.string.crop_16_9, 16f / 9f),
    CLASSIC_3_2(R.string.crop_3_2, 3f / 2f),
}

enum class DarkroomTab(@StringRes val labelRes: Int) {
    LOOKS(R.string.darkroom_tab_looks),
    QUALITY(R.string.darkroom_tab_quality),
    ADJUST(R.string.darkroom_tab_adjust),
    CROP(R.string.darkroom_tab_crop),
}

enum class CaptureQuality(
    @StringRes val labelRes: Int,
    val jpegQuality: Int,
) {
    BALANCED(R.string.label_quality_std, 92),
    ULTRA(R.string.label_quality_ultra, 98),
}

enum class UpscaleFactor(
    @StringRes val labelRes: Int,
    val scale: Float,
) {
    NATIVE(R.string.upscale_1x, 1.0f),
    HD_1_5(R.string.upscale_1_5x, 1.5f),
    ULTRA_2X(R.string.upscale_2x, 2.0f),
    ;

    companion object {
        fun fromName(name: String): UpscaleFactor =
            entries.firstOrNull { it.name == name } ?: NATIVE
    }
}

enum class CompareMode {
    SPLIT,
    SIDE_BY_SIDE,
}

enum class PhotoPreset(
    val id: String,
    @StringRes val labelRes: Int,
) {
    PRO_AUTO("pro_auto", R.string.preset_pro_auto),
    NATURAL("natural", R.string.preset_natural),
    EDITORIAL("editorial", R.string.preset_editorial),
    GOLDEN("golden", R.string.preset_golden),
    CINEMATIC("cinematic", R.string.preset_cinematic),
    MONOCHROME("monochrome", R.string.preset_monochrome),
    CRISP_STUDIO("crisp_studio", R.string.preset_crisp),
    ;

    companion object {
        fun fromId(id: String): PhotoPreset =
            entries.firstOrNull { it.id == id } ?: PRO_AUTO
    }
}

/**
 * Normalized non-destructive darkroom adjustments.
 * All sliders operate in intuitive photographer ranges.
 */
data class EditAdjustments(
    val exposure: Float = 0f,      // -2.0 .. +2.0 EV stops
    val contrast: Float = 0f,      // -1.0 .. +1.0
    val highlights: Float = 0f,    // -1.0 .. +1.0 (negative recovers blown highlights)
    val shadows: Float = 0f,       // -1.0 .. +1.0 (positive lifts dark shadows)
    val warmth: Float = 0f,        // -1.0 (cool) .. +1.0 (warm)
    val tint: Float = 0f,          // -1.0 (green) .. +1.0 (magenta)
    val vibrance: Float = 0f,      // -1.0 .. +1.0
    val sharpness: Float = 0f,     // 0.0 .. +1.0 (fine pixel edge detail)
    val clarity: Float = 0f,       // 0.0 .. +1.0 (local mid-tone micro-contrast)
    val denoise: Float = 0f,       // 0.0 .. +1.0 (edge-preserving ISO noise reduction)
    val vignette: Float = 0f,      // 0.0 .. +1.0
    val monochrome: Boolean = false,
) {
    fun isNeutral(): Boolean =
        !monochrome &&
            kotlin.math.abs(exposure) < 0.01f &&
            kotlin.math.abs(contrast) < 0.01f &&
            kotlin.math.abs(highlights) < 0.01f &&
            kotlin.math.abs(shadows) < 0.01f &&
            kotlin.math.abs(warmth) < 0.01f &&
            kotlin.math.abs(tint) < 0.01f &&
            kotlin.math.abs(vibrance) < 0.01f &&
            sharpness < 0.01f &&
            clarity < 0.01f &&
            denoise < 0.01f &&
            vignette < 0.01f

    fun summaryBadge(): String {
        val parts = mutableListOf<String>()
        if (kotlin.math.abs(exposure) >= 0.05f) {
            parts.add("EV %+.1f".format(exposure))
        }
        if (kotlin.math.abs(warmth) >= 0.04f) {
            val k = (warmth * 900).toInt()
            parts.add("WB %+dK".format(k))
        }
        if (clarity >= 0.05f) {
            parts.add("CLR +%d".format((clarity * 100).toInt()))
        }
        if (denoise >= 0.05f) {
            parts.add("NR +%d".format((denoise * 100).toInt()))
        }
        if (sharpness >= 0.05f) {
            parts.add("DET +%d".format((sharpness * 100).toInt()))
        }
        if (kotlin.math.abs(shadows) >= 0.05f) {
            parts.add("SH %+d".format((shadows * 100).toInt()))
        }
        return if (parts.isEmpty()) "RAW • BALANCED" else parts.take(4).joinToString("  •  ")
    }
}

enum class LightCondition {
    OPTIMAL,
    LOW_LIGHT,
    HARSH_HIGHLIGHTS,
    HIGH_CONTRAST,
}

enum class GuidanceCue(@StringRes val textRes: Int) {
    OPTIMAL(R.string.guidance_optimal),
    LEVEL_GOOD(R.string.guidance_level_good),
    TILT_LEFT(R.string.guidance_tilt_left),
    TILT_RIGHT(R.string.guidance_tilt_right),
    MOVE_SUBJECT_RIGHT(R.string.guidance_move_left),
    MOVE_SUBJECT_LEFT(R.string.guidance_move_right),
    TILT_UP(R.string.guidance_move_up),
    TILT_DOWN(R.string.guidance_move_down),
    LOW_LIGHT(R.string.guidance_low_light),
    HARSH_HIGHLIGHTS(R.string.guidance_harsh_highlights),
}

data class FrameAnalysis(
    val meanLuminance: Float = 0.5f,          // 0..1
    val shadowClipPct: Float = 0f,            // 0..100
    val highlightClipPct: Float = 0f,         // 0..100
    val lumaHistogram: FloatArray = FloatArray(32),
    val subjectX: Float = 0.5f,               // 0..1 normalized preview coords
    val subjectY: Float = 0.5f,               // 0..1
    val targetPowerX: Float = 0.333f,         // best rule-of-thirds intersection X
    val targetPowerY: Float = 0.333f,         // best rule-of-thirds intersection Y
    val framingScore: Int = 72,               // 0..100
    val lightScore: Int = 78,                 // 0..100
    val recommendedEvDelta: Float = 0f,       // recommended EV stop adjustment
    val lightCondition: LightCondition = LightCondition.OPTIMAL,
    val guidanceCue: GuidanceCue = GuidanceCue.LEVEL_GOOD,
    val isOptimalLock: Boolean = false,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is FrameAnalysis) return false
        return meanLuminance == other.meanLuminance &&
            shadowClipPct == other.shadowClipPct &&
            highlightClipPct == other.highlightClipPct &&
            lumaHistogram.contentEquals(other.lumaHistogram) &&
            subjectX == other.subjectX &&
            subjectY == other.subjectY &&
            targetPowerX == other.targetPowerX &&
            targetPowerY == other.targetPowerY &&
            framingScore == other.framingScore &&
            lightScore == other.lightScore &&
            recommendedEvDelta == other.recommendedEvDelta &&
            lightCondition == other.lightCondition &&
            guidanceCue == other.guidanceCue &&
            isOptimalLock == other.isOptimalLock
    }

    override fun hashCode(): Int {
        var result = meanLuminance.hashCode()
        result = 31 * result + lumaHistogram.contentHashCode()
        result = 31 * result + framingScore
        result = 31 * result + lightScore
        result = 31 * result + guidanceCue.hashCode()
        result = 31 * result + isOptimalLock.hashCode()
        return result
    }
}

data class HistogramData(
    val red: FloatArray = FloatArray(32),
    val green: FloatArray = FloatArray(32),
    val blue: FloatArray = FloatArray(32),
    val luma: FloatArray = FloatArray(32),
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is HistogramData) return false
        return red.contentEquals(other.red) &&
            green.contentEquals(other.green) &&
            blue.contentEquals(other.blue) &&
            luma.contentEquals(other.luma)
    }

    override fun hashCode(): Int {
        var result = red.contentHashCode()
        result = 31 * result + green.contentHashCode()
        result = 31 * result + blue.contentHashCode()
        result = 31 * result + luma.contentHashCode()
        return result
    }
}
