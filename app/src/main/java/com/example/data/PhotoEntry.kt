package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.CropAspect
import com.example.model.EditAdjustments
import com.example.model.UpscaleFactor

@Entity(tableName = "photos")
data class PhotoEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val rawFilePath: String,
    val thumbnailPath: String,
    val createdAt: Long = System.currentTimeMillis(),
    val framingScore: Int = 80,
    val lightScore: Int = 80,
    val presetId: String = "pro_auto",
    val cropAspectName: String = CropAspect.ORIGINAL.name,
    val exposure: Float = 0f,
    val contrast: Float = 0f,
    val highlights: Float = 0f,
    val shadows: Float = 0f,
    val warmth: Float = 0f,
    val tint: Float = 0f,
    val vibrance: Float = 0f,
    val sharpness: Float = 0f,
    val clarity: Float = 0f,
    val denoise: Float = 0f,
    val vignette: Float = 0f,
    val monochrome: Boolean = false,
    val upscaleFactorName: String = UpscaleFactor.NATIVE.name,
) {
    fun toAdjustments(): EditAdjustments = EditAdjustments(
        exposure = exposure,
        contrast = contrast,
        highlights = highlights,
        shadows = shadows,
        warmth = warmth,
        tint = tint,
        vibrance = vibrance,
        sharpness = sharpness,
        clarity = clarity,
        denoise = denoise,
        vignette = vignette,
        monochrome = monochrome,
    )

    fun toCropAspect(): CropAspect =
        CropAspect.entries.firstOrNull { it.name == cropAspectName } ?: CropAspect.ORIGINAL

    fun toUpscaleFactor(): UpscaleFactor = UpscaleFactor.fromName(upscaleFactorName)
}
