package com.example.data

import android.content.Context
import android.net.Uri
import com.example.engine.PhotoEnhancer
import com.example.model.CropAspect
import com.example.model.EditAdjustments
import com.example.model.PhotoPreset
import com.example.model.UpscaleFactor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Coordinates device-local RAW photo files, enhanced preview thumbnails,
 * MediaStore exports, and Room non-destructive metadata records.
 */
class PhotoRepository(
    private val context: Context,
    private val photoDao: PhotoDao,
) {
    private val photosDir: File
        get() = File(context.filesDir, "photos").apply { mkdirs() }

    val allPhotos: Flow<List<PhotoEntry>> = photoDao.observeAllPhotos()

    fun createNewRawFile(): File =
        File(photosDir, "raw_${System.currentTimeMillis()}.jpg")

    suspend fun copyImportedUriToRaw(uri: Uri): File? = withContext(Dispatchers.IO) {
        runCatching {
            val dest = createNewRawFile()
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext null
            dest
        }.getOrNull()
    }

    suspend fun saveNewCapturedEntry(
        rawFile: File,
        framingScore: Int,
        lightScore: Int,
        preset: PhotoPreset,
        adjustments: EditAdjustments,
        cropAspect: CropAspect,
        upscaleFactor: UpscaleFactor = UpscaleFactor.NATIVE,
    ): PhotoEntry = withContext(Dispatchers.IO) {
        val preview = PhotoEnhancer.decodeOrientedBitmap(rawFile, 720)
        val thumbFile = File(photosDir, "thumb_${System.currentTimeMillis()}.jpg")
        if (preview != null) {
            val enhanced = PhotoEnhancer.applyEnhancements(preview, adjustments, cropAspect)
            PhotoEnhancer.saveJpeg(enhanced, thumbFile, quality = 88)
            if (enhanced != preview) enhanced.recycle()
            preview.recycle()
        }

        val draft = PhotoEntry(
            rawFilePath = rawFile.absolutePath,
            thumbnailPath = thumbFile.absolutePath,
            createdAt = System.currentTimeMillis(),
            framingScore = framingScore,
            lightScore = lightScore,
            presetId = preset.id,
            cropAspectName = cropAspect.name,
            exposure = adjustments.exposure,
            contrast = adjustments.contrast,
            highlights = adjustments.highlights,
            shadows = adjustments.shadows,
            warmth = adjustments.warmth,
            tint = adjustments.tint,
            vibrance = adjustments.vibrance,
            sharpness = adjustments.sharpness,
            clarity = adjustments.clarity,
            denoise = adjustments.denoise,
            vignette = adjustments.vignette,
            monochrome = adjustments.monochrome,
            upscaleFactorName = upscaleFactor.name,
        )
        val id = photoDao.insertPhoto(draft)
        draft.copy(id = id)
    }

    suspend fun updateEntryEdits(
        entry: PhotoEntry,
        preset: PhotoPreset,
        adjustments: EditAdjustments,
        cropAspect: CropAspect,
        upscaleFactor: UpscaleFactor,
    ): PhotoEntry = withContext(Dispatchers.IO) {
        val rawFile = File(entry.rawFilePath)
        val thumbFile = File(entry.thumbnailPath)
        val preview = PhotoEnhancer.decodeOrientedBitmap(rawFile, 720)
        if (preview != null) {
            val enhanced = PhotoEnhancer.applyEnhancements(preview, adjustments, cropAspect)
            PhotoEnhancer.saveJpeg(enhanced, thumbFile, quality = 88)
            if (enhanced != preview) enhanced.recycle()
            preview.recycle()
        }

        val updated = entry.copy(
            presetId = preset.id,
            cropAspectName = cropAspect.name,
            exposure = adjustments.exposure,
            contrast = adjustments.contrast,
            highlights = adjustments.highlights,
            shadows = adjustments.shadows,
            warmth = adjustments.warmth,
            tint = adjustments.tint,
            vibrance = adjustments.vibrance,
            sharpness = adjustments.sharpness,
            clarity = adjustments.clarity,
            denoise = adjustments.denoise,
            vignette = adjustments.vignette,
            monochrome = adjustments.monochrome,
            upscaleFactorName = upscaleFactor.name,
        )
        photoDao.updatePhoto(updated)
        updated
    }

    suspend fun deleteEntry(entry: PhotoEntry) = withContext(Dispatchers.IO) {
        photoDao.deleteById(entry.id)
        runCatching { File(entry.rawFilePath).delete() }
        runCatching { File(entry.thumbnailPath).delete() }
    }
}
