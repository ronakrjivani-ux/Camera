package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.model.CropAspect
import com.example.model.EditAdjustments
import com.example.model.HistogramData
import com.example.model.PhotoPreset
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Pure-Kotlin on-device darkroom photo processing engine.
 * Performs histogram analysis, auto white balance, dynamic range recovery,
 * filmic S-curve contrast, vibrance, luminance-thresholded unsharp masking,
 * optical vignette, aspect cropping, and MediaStore JPEG export.
 */
object PhotoEnhancer {

    fun decodeOrientedBitmap(file: File, maxDimension: Int): Bitmap? {
        if (!file.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        val largest = max(bounds.outWidth, bounds.outHeight)
        while (largest / (sampleSize * 2) >= maxDimension) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOptions) ?: return null
        val orientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val rotated = rotateByExif(decoded, orientation)
        return scaleDownIfNeeded(rotated, maxDimension)
    }

    private fun rotateByExif(source: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return source
        }
        val result = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        if (result != source) source.recycle()
        return result
    }

    private fun scaleDownIfNeeded(source: Bitmap, maxDimension: Int): Bitmap {
        val largest = max(source.width, source.height)
        if (largest <= maxDimension) return source
        val scale = maxDimension.toFloat() / largest.toFloat()
        val w = (source.width * scale).roundToInt().coerceAtLeast(1)
        val h = (source.height * scale).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(source, w, h, true)
        if (scaled != source) source.recycle()
        return scaled
    }

    /**
     * Analyzes the raw photo's actual RGB + luminance distribution to compute
     * professional photographer-grade auto enhancements tailored to the shot.
     */
    fun analyzeAutoAdjustments(source: Bitmap): EditAdjustments {
        val sample = scaleCopy(source, 200)
        val w = sample.width
        val h = sample.height
        val pixels = IntArray(w * h)
        sample.getPixels(pixels, 0, w, 0, 0, w, h)
        if (sample != source) sample.recycle()

        val lumaHist = IntArray(256)
        var sumR = 0.0
        var sumG = 0.0
        var sumB = 0.0
        var wbCount = 0
        var sumLuma = 0.0
        var satSum = 0.0

        for (p in pixels) {
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            val luma = (0.299f * r + 0.587f * g + 0.114f * b).roundToInt().coerceIn(0, 255)
            lumaHist[luma]++
            sumLuma += luma / 255.0

            val mx = max(r, max(g, b))
            val mn = min(r, min(g, b))
            val sat = if (mx > 0) (mx - mn).toDouble() / mx.toDouble() else 0.0
            satSum += sat

            // Luminance-weighted gray-world pixels ignore clipped whites & muddy blacks
            if (luma in 36..226 && sat < 0.72) {
                sumR += r
                sumG += g
                sumB += b
                wbCount++
            }
        }

        val total = pixels.size.toDouble().coerceAtLeast(1.0)
        val meanLuma = (sumLuma / total).toFloat()
        val meanSat = (satSum / total).toFloat()

        // Find 2% and 98% dynamic range percentiles
        val lowTarget = (total * 0.02).toInt()
        val highTarget = (total * 0.98).toInt()
        var acc = 0
        var pLow = 0
        var pHigh = 255
        for (i in 0..255) {
            acc += lumaHist[i]
            if (acc >= lowTarget) {
                pLow = i
                break
            }
        }
        acc = 0
        for (i in 0..255) {
            acc += lumaHist[i]
            if (acc >= highTarget) {
                pHigh = i
                break
            }
        }

        // Exposure correction toward natural rich midtone (~0.48)
        val exposure = ((0.48f - meanLuma) * 1.95f).coerceIn(-0.85f, 0.95f)

        // Dynamic range contrast boost if image looks flat
        val span = (pHigh - pLow) / 255f
        val contrast = when {
            span < 0.62f -> 0.34f
            span < 0.78f -> 0.24f
            span > 0.94f -> 0.10f
            else -> 0.18f
        }

        // Lift dark shadows when lower tail is dense
        val shadows = ((0.22f - (pLow / 255f)) * 1.35f + if (meanLuma < 0.42f) 0.16f else 0.04f)
            .coerceIn(0.0f, 0.52f)

        // Gently recover bright highlights to retain sky/skin texture
        val highTailPct = lumaHist.slice(236..255).sum() / total.toFloat()
        val highlights = (-(highTailPct * 2.4f + if (pHigh > 244) 0.16f else 0.06f))
            .coerceIn(-0.55f, 0.0f)

        // Modified gray-world auto white balance (conservative 45% strength keeps mood natural)
        var warmth = 0f
        var tint = 0f
        if (wbCount > total * 0.12) {
            val avgR = (sumR / wbCount).toFloat()
            val avgG = (sumG / wbCount).toFloat()
            val avgB = (sumB / wbCount).toFloat()
            val avgAll = (avgR + avgG + avgB) / 3f
            if (avgAll > 1f) {
                // Positive warmth adds R / reduces B when image is too cool/blue
                val rbBias = (avgB - avgR) / avgAll
                warmth = (rbBias * 0.52f).coerceIn(-0.34f, 0.36f)
                // Positive tint adds magenta when image has greenish fluorescent cast
                val gBias = (avgG - (avgR + avgB) * 0.5f) / avgAll
                tint = (gBias * 0.38f).coerceIn(-0.22f, 0.22f)
            }
        }

        // Vibrance fills out muted RAW colors without oversaturating vivid subjects
        val vibrance = ((0.36f - meanSat) * 0.85f + 0.14f).coerceIn(0.06f, 0.38f)

        // Crisp optical micro-detail + subtle editorial edge vignette
        val sharpness = 0.34f
        val vignette = 0.14f

        return EditAdjustments(
            exposure = round2(exposure),
            contrast = round2(contrast),
            highlights = round2(highlights),
            shadows = round2(shadows),
            warmth = round2(warmth),
            tint = round2(tint),
            vibrance = round2(vibrance),
            sharpness = round2(sharpness),
            vignette = round2(vignette),
            monochrome = false,
        )
    }

    fun adjustmentsForPreset(
        preset: PhotoPreset,
        autoBase: EditAdjustments,
    ): EditAdjustments = when (preset) {
        PhotoPreset.PRO_AUTO -> autoBase
        PhotoPreset.NATURAL -> EditAdjustments(
            exposure = round2(autoBase.exposure * 0.55f),
            contrast = 0.10f,
            highlights = round2(autoBase.highlights * 0.6f),
            shadows = round2(autoBase.shadows * 0.55f),
            warmth = round2(autoBase.warmth * 0.5f),
            tint = round2(autoBase.tint * 0.4f),
            vibrance = 0.12f,
            sharpness = 0.18f,
            vignette = 0f,
        )
        PhotoPreset.EDITORIAL -> autoBase.copy(
            contrast = (autoBase.contrast + 0.16f).coerceIn(-1f, 1f),
            highlights = (autoBase.highlights - 0.18f).coerceIn(-1f, 1f),
            shadows = (autoBase.shadows + 0.10f).coerceIn(-1f, 1f),
            warmth = (autoBase.warmth + 0.06f).coerceIn(-1f, 1f),
            vibrance = (autoBase.vibrance - 0.08f).coerceIn(-1f, 1f),
            sharpness = 0.46f,
            vignette = 0.28f,
        )
        PhotoPreset.GOLDEN -> autoBase.copy(
            exposure = (autoBase.exposure + 0.08f).coerceIn(-2f, 2f),
            contrast = (autoBase.contrast + 0.06f).coerceIn(-1f, 1f),
            shadows = (autoBase.shadows + 0.14f).coerceIn(-1f, 1f),
            warmth = (autoBase.warmth + 0.34f).coerceIn(-1f, 1f),
            tint = (autoBase.tint + 0.08f).coerceIn(-1f, 1f),
            vibrance = (autoBase.vibrance + 0.16f).coerceIn(-1f, 1f),
            sharpness = 0.30f,
            vignette = 0.20f,
        )
        PhotoPreset.CINEMATIC -> autoBase.copy(
            contrast = (autoBase.contrast + 0.24f).coerceIn(-1f, 1f),
            highlights = (autoBase.highlights - 0.24f).coerceIn(-1f, 1f),
            shadows = (autoBase.shadows - 0.08f).coerceIn(-1f, 1f),
            warmth = (autoBase.warmth - 0.14f).coerceIn(-1f, 1f),
            tint = (autoBase.tint - 0.04f).coerceIn(-1f, 1f),
            vibrance = 0.06f,
            sharpness = 0.38f,
            vignette = 0.40f,
        )
        PhotoPreset.MONOCHROME -> autoBase.copy(
            contrast = (autoBase.contrast + 0.34f).coerceIn(-1f, 1f),
            highlights = (autoBase.highlights - 0.20f).coerceIn(-1f, 1f),
            shadows = (autoBase.shadows + 0.14f).coerceIn(-1f, 1f),
            vibrance = 0f,
            sharpness = 0.50f,
            vignette = 0.34f,
            monochrome = true,
        )
        PhotoPreset.CRISP_STUDIO -> autoBase.copy(
            exposure = (autoBase.exposure + 0.16f).coerceIn(-2f, 2f),
            contrast = (autoBase.contrast + 0.14f).coerceIn(-1f, 1f),
            highlights = (autoBase.highlights - 0.14f).coerceIn(-1f, 1f),
            shadows = (autoBase.shadows + 0.22f).coerceIn(-1f, 1f),
            warmth = 0f,
            tint = 0f,
            vibrance = (autoBase.vibrance + 0.12f).coerceIn(-1f, 1f),
            sharpness = 0.56f,
            vignette = 0.06f,
        )
    }

    /**
     * Applies full darkroom processing pipeline cleanly and quickly.
     */
    fun applyEnhancements(
        source: Bitmap,
        adjustments: EditAdjustments,
        cropAspect: CropAspect = CropAspect.ORIGINAL,
    ): Bitmap {
        val cropped = cropBitmapToAspect(source, cropAspect)
        if (adjustments.isNeutral()) {
            return if (cropped == source) {
                source.copy(Bitmap.Config.ARGB_8888, false)
            } else {
                cropped
            }
        }

        val w = cropped.width
        val h = cropped.height
        val pixels = IntArray(w * h)
        cropped.getPixels(pixels, 0, w, 0, 0, w, h)
        if (cropped != source) cropped.recycle()

        // Precompute 256-entry tonal LUT: exposure + shadow/highlight curves + filmic S-curve contrast
        val expMult = 2.0.pow(adjustments.exposure.toDouble()).toFloat()
        val toneLut = FloatArray(256)
        val cAmt = adjustments.contrast * 0.65f
        val shAmt = adjustments.shadows * 0.48f
        val hlAmt = adjustments.highlights * 0.48f

        for (i in 0..255) {
            var v = (i / 255f) * expMult
            v = v.coerceIn(0f, 1f)

            // Smooth highlight roll-off & shadow lift
            val shadowMask = (1f - v) * (1f - v)
            val highlightMask = v * v
            v += shAmt * shadowMask * v.coerceAtLeast(0.08f) * 1.15f
            v += hlAmt * highlightMask * (1f - (1f - v) * 0.6f)
            v = v.coerceIn(0f, 1f)

            // Filmic S-curve contrast
            if (abs(cAmt) > 0.001f) {
                val smooth = v * v * (3f - 2f * v)
                v = (v + (smooth - v) * cAmt * 1.4f).coerceIn(0f, 1f)
            }
            toneLut[i] = v
        }

        // White balance channel gains
        val rGain = (1f + adjustments.warmth * 0.22f + adjustments.tint * 0.12f).coerceIn(0.65f, 1.40f)
        val gGain = (1f - adjustments.tint * 0.14f).coerceIn(0.75f, 1.30f)
        val bGain = (1f - adjustments.warmth * 0.22f + adjustments.tint * 0.12f).coerceIn(0.65f, 1.40f)
        val vib = adjustments.vibrance
        val vig = adjustments.vignette
        val mono = adjustments.monochrome

        val halfW = w * 0.5f
        val halfH = h * 0.5f
        val invHalfW = 1f / halfW.coerceAtLeast(1f)
        val invHalfH = 1f / halfH.coerceAtLeast(1f)

        for (y in 0 until h) {
            val ny = (y - halfH) * invHalfH
            val ny2 = ny * ny
            val row = y * w
            for (x in 0 until w) {
                val p = pixels[row + x]
                val a = p and 0xFF000000.toInt()
                var r = toneLut[(p shr 16) and 0xFF] * rGain
                var g = toneLut[(p shr 8) and 0xFF] * gGain
                var b = toneLut[p and 0xFF] * bGain

                if (mono) {
                    // Classic panchromatic B&W mix (crisp skies & luminous skin)
                    val bw = (0.34f * r + 0.54f * g + 0.12f * b).coerceIn(0f, 1f)
                    r = bw; g = bw; b = bw
                } else if (abs(vib) > 0.005f) {
                    val lum = 0.299f * r + 0.587f * g + 0.114f * b
                    val mx = max(r, max(g, b))
                    val mn = min(r, min(g, b))
                    val sat = (mx - mn).coerceIn(0f, 1f)
                    // Boost muted colors strongly while gently shielding already vivid / skin tones
                    val skinShield = if (r > g && g > b && (r - b) > 0.10f) 0.58f else 1.0f
                    val scale = 1f + vib * (1f - sat * 0.85f) * skinShield
                    r = lum + (r - lum) * scale
                    g = lum + (g - lum) * scale
                    b = lum + (b - lum) * scale
                }

                if (vig > 0.005f) {
                    val nx = (x - halfW) * invHalfW
                    val dist2 = (nx * nx + ny2) * 0.5f // 0 at center, ~1 at corners
                    val falloff = (1f - vig * 0.62f * (dist2 * dist2)).coerceIn(0.32f, 1f)
                    r *= falloff
                    g *= falloff
                    b *= falloff
                }

                val ri = (r * 255f).roundToInt().coerceIn(0, 255)
                val gi = (g * 255f).roundToInt().coerceIn(0, 255)
                val bi = (b * 255f).roundToInt().coerceIn(0, 255)
                pixels[row + x] = a or (ri shl 16) or (gi shl 8) or bi
            }
        }

        // Luminance-thresholded unsharp mask for crisp pro lens micro-detail without noise halo
        if (adjustments.sharpness > 0.02f) {
            applyUnsharpMask(pixels, w, h, adjustments.sharpness * 0.85f)
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        return out
    }

    private fun applyUnsharpMask(pixels: IntArray, w: Int, h: Int, strength: Float) {
        if (w < 3 || h < 3) return
        val copy = pixels.copyOf()
        val threshold = 4 // suppress sharpening on flat noisy sensor regions
        for (y in 1 until h - 1) {
            val row = y * w
            val rowUp = row - w
            val rowDown = row + w
            for (x in 1 until w - 1) {
                val c = copy[row + x]
                val t = copy[rowUp + x]
                val b = copy[rowDown + x]
                val l = copy[row + x - 1]
                val r = copy[row + x + 1]

                val cr = (c shr 16) and 0xFF
                val cg = (c shr 8) and 0xFF
                val cb = c and 0xFF

                val avgR = (((t shr 16) and 0xFF) + ((b shr 16) and 0xFF) + ((l shr 16) and 0xFF) + ((r shr 16) and 0xFF)) shr 2
                val avgG = (((t shr 8) and 0xFF) + ((b shr 8) and 0xFF) + ((l shr 8) and 0xFF) + ((r shr 8) and 0xFF)) shr 2
                val avgB = ((t and 0xFF) + (b and 0xFF) + (l and 0xFF) + (r and 0xFF)) shr 2

                val diffLuma = abs((cr - avgR) + (cg - avgG) + (cb - avgB)) / 3
                if (diffLuma > threshold) {
                    val nr = (cr + (cr - avgR) * strength).roundToInt().coerceIn(0, 255)
                    val ng = (cg + (cg - avgG) * strength).roundToInt().coerceIn(0, 255)
                    val nb = (cb + (cb - avgB) * strength).roundToInt().coerceIn(0, 255)
                    pixels[row + x] = (c and 0xFF000000.toInt()) or (nr shl 16) or (ng shl 8) or nb
                }
            }
        }
    }

    fun cropBitmapToAspect(source: Bitmap, aspect: CropAspect): Bitmap {
        val ratio = aspect.ratio ?: return source
        val srcW = source.width
        val srcH = source.height
        val srcRatio = srcW.toFloat() / srcH.toFloat()

        val (cropW, cropH) = if (srcRatio > ratio) {
            (srcH * ratio).roundToInt().coerceIn(1, srcW) to srcH
        } else {
            srcW to (srcW / ratio).roundToInt().coerceIn(1, srcH)
        }
        val left = (srcW - cropW) / 2
        val top = (srcH - cropH) / 2
        return Bitmap.createBitmap(source, left, top, cropW, cropH)
    }

    fun computeHistogram(bitmap: Bitmap): HistogramData {
        val sample = scaleCopy(bitmap, 160)
        val w = sample.width
        val h = sample.height
        val pixels = IntArray(w * h)
        sample.getPixels(pixels, 0, w, 0, 0, w, h)
        if (sample != bitmap) sample.recycle()

        val rBins = FloatArray(32)
        val gBins = FloatArray(32)
        val bBins = FloatArray(32)
        val lBins = FloatArray(32)

        for (p in pixels) {
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            val l = (0.299f * r + 0.587f * g + 0.114f * b).roundToInt().coerceIn(0, 255)
            rBins[r shr 3] += 1f
            gBins[g shr 3] += 1f
            bBins[b shr 3] += 1f
            lBins[l shr 3] += 1f
        }

        val maxVal = max(
            max(rBins.maxOrNull() ?: 1f, gBins.maxOrNull() ?: 1f),
            max(bBins.maxOrNull() ?: 1f, lBins.maxOrNull() ?: 1f),
        ).coerceAtLeast(1f)

        for (i in 0..31) {
            rBins[i] /= maxVal
            gBins[i] /= maxVal
            bBins[i] /= maxVal
            lBins[i] /= maxVal
        }
        return HistogramData(rBins, gBins, bBins, lBins)
    }

    fun saveEnhancedToMediaStore(
        context: Context,
        bitmap: Bitmap,
        displayName: String = "APERTURE_${System.currentTimeMillis()}.jpg",
    ): Uri? {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Aperture")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        return runCatching {
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        }.onFailure {
            resolver.delete(uri, null, null)
        }.getOrNull()
    }

    fun createShareUri(context: Context, bitmap: Bitmap): Uri? {
        val shareDir = File(context.cacheDir, "share").apply { mkdirs() }
        // Clean stale share files so cache stays tidy
        shareDir.listFiles()?.forEach { if (System.currentTimeMillis() - it.lastModified() > 3_600_000L) it.delete() }
        val file = File(shareDir, "aperture_enhanced_${System.currentTimeMillis()}.jpg")
        return runCatching {
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 94, out)
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }.getOrNull()
    }

    fun saveJpeg(bitmap: Bitmap, destFile: File, quality: Int = 92) {
        destFile.parentFile?.mkdirs()
        FileOutputStream(destFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        }
    }

    private fun scaleCopy(source: Bitmap, maxDim: Int): Bitmap {
        val largest = max(source.width, source.height)
        if (largest <= maxDim) return source
        val scale = maxDim.toFloat() / largest.toFloat()
        return Bitmap.createScaledBitmap(
            source,
            (source.width * scale).roundToInt().coerceAtLeast(1),
            (source.height * scale).roundToInt().coerceAtLeast(1),
            true,
        )
    }

    private fun round2(v: Float): Float = (v * 100f).roundToInt() / 100f

    // Helper for small preview thumbnails inside Preset strip
    fun renderPresetThumbnail(source: Bitmap, adjustments: EditAdjustments): Bitmap {
        val tiny = scaleCopy(source, 160)
        val out = applyEnhancements(tiny, adjustments, CropAspect.SQUARE_1_1)
        if (tiny != source && tiny != out) tiny.recycle()
        return out
    }
}
