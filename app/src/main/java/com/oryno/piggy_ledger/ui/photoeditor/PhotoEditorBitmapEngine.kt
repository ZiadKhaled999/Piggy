package com.oryno.piggy_ledger.ui.photoeditor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

object PhotoEditorBitmapEngine {

    private const val TAG = "PhotoEditorEngine"
    private const val MAX_DECODE_DIMENSION = 2048
    private const val MAX_EXPORT_DIMENSION = 1200

    /**
     * Memory-safe bitmap loader supporting all Android image extensions (JPEG, PNG, WebP,
     * HEIC/HEIF, AVIF, GIF, BMP, etc.) and single-read URI streams with EXIF orientation normalization.
     */
    fun loadOrientedBitmap(
        context: Context,
        uri: Uri,
        maxDimension: Int = MAX_DECODE_DIMENSION
    ): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            decodeWithImageDecoder(
                sourceFactory = {
                    if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
                        ImageDecoder.createSource(File(uri.path!!))
                    } else {
                        ImageDecoder.createSource(context.contentResolver, uri)
                    }
                },
                maxDimension = maxDimension
            )?.let { return ensureSoftwareArgb8888(it) }
        }

        // Fallback: copy stream ONCE into a temporary file (or read file:// directly)
        // so transient Photo Picker / cloud / third-party URIs are never opened multiple times.
        var tempFile: File? = null
        return try {
            val targetFile = if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
                File(uri.path!!).takeIf { it.exists() && it.length() > 0L }
            } else {
                val buffered = File(context.cacheDir, "photo_decode_tmp_${System.nanoTime()}")
                tempFile = buffered
                val copied = context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(buffered).use { output ->
                        input.copyTo(output)
                    }
                }
                if (copied != null && buffered.exists() && buffered.length() > 0L) buffered else null
            } ?: return null

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                decodeWithImageDecoder(
                    sourceFactory = { ImageDecoder.createSource(targetFile) },
                    maxDimension = maxDimension
                )?.let { return ensureSoftwareArgb8888(it) }
            }

            decodeFileWithBitmapFactoryAndExif(targetFile, maxDimension)
                ?.let { ensureSoftwareArgb8888(it) }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load oriented bitmap for uri=$uri", e)
            null
        } finally {
            tempFile?.delete()
        }
    }

    private fun decodeWithImageDecoder(
        sourceFactory: () -> ImageDecoder.Source,
        maxDimension: Int
    ): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        return try {
            val source = sourceFactory()
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = false
                val srcW = info.size.width
                val srcH = info.size.height
                val rawMax = max(srcW, srcH)
                if (rawMax > maxDimension && srcW > 0 && srcH > 0) {
                    val scale = maxDimension.toFloat() / rawMax.toFloat()
                    val targetW = (srcW * scale).roundToInt().coerceAtLeast(1)
                    val targetH = (srcH * scale).roundToInt().coerceAtLeast(1)
                    decoder.setTargetSize(targetW, targetH)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "ImageDecoder failed, falling back to BitmapFactory: ${e.message}")
            null
        }
    }

    private fun decodeFileWithBitmapFactoryAndExif(
        file: File,
        maxDimension: Int
    ): Bitmap? {
        val path = file.absolutePath
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, boundsOpts)

        var sampleSize = 1
        val rawMax = max(boundsOpts.outWidth, boundsOpts.outHeight)
        if (rawMax > maxDimension) {
            while (rawMax / (sampleSize * 2) >= maxDimension) {
                sampleSize *= 2
            }
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(path, decodeOpts) ?: return null

        var orientation = ExifInterface.ORIENTATION_NORMAL
        try {
            val exif = ExifInterface(path)
            orientation = exif.getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to read EXIF orientation", e)
        }

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
        }

        if (matrix.isIdentity) return decoded

        val oriented = Bitmap.createBitmap(
            decoded,
            0,
            0,
            decoded.width,
            decoded.height,
            matrix,
            true
        )
        if (oriented != decoded) {
            decoded.recycle()
        }
        return oriented
    }

    private fun ensureSoftwareArgb8888(bitmap: Bitmap): Bitmap {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bitmap.config == Bitmap.Config.HARDWARE) {
            val copy = bitmap.copy(Bitmap.Config.ARGB_8888, false)
            if (copy != null) {
                bitmap.recycle()
                return copy
            }
        }
        return bitmap
    }

    /**
     * Computes base scale so the bitmap (rotated by [quarterTurns]) fits cleanly
     * inside the canvas stage minus [stagePaddingPx].
     */
    fun computeBaseFitScale(
        bitmapWidth: Int,
        bitmapHeight: Int,
        quarterTurns: Int,
        canvasSize: Size,
        stagePaddingPx: Float
    ): Float {
        if (bitmapWidth <= 0 || bitmapHeight <= 0 || canvasSize.width <= 0f || canvasSize.height <= 0f) {
            return 1f
        }
        val rotW = if (quarterTurns % 2 == 0) bitmapWidth.toFloat() else bitmapHeight.toFloat()
        val rotH = if (quarterTurns % 2 == 0) bitmapHeight.toFloat() else bitmapWidth.toFloat()
        val availW = (canvasSize.width - stagePaddingPx * 2f).coerceAtLeast(32f)
        val availH = (canvasSize.height - stagePaddingPx * 2f).coerceAtLeast(32f)
        return min(availW / rotW, availH / rotH)
    }

    /**
     * Minimum zoom multiplier needed so tilting by [straightenDegrees] keeps
     * the image covering a crop box of [cropWidth] x [cropHeight] without blank wedges.
     */
    fun computeStraightenCoverScale(
        bitmapWidth: Int,
        bitmapHeight: Int,
        quarterTurns: Int,
        baseFitScale: Float,
        straightenDegrees: Float,
        cropWidth: Float,
        cropHeight: Float
    ): Float {
        if (abs(straightenDegrees) < 0.05f) return 1f
        val baseW = (if (quarterTurns % 2 == 0) bitmapWidth else bitmapHeight) * baseFitScale
        val baseH = (if (quarterTurns % 2 == 0) bitmapHeight else bitmapWidth) * baseFitScale
        if (baseW <= 1f || baseH <= 1f) return 1f

        val rad = abs(straightenDegrees) * (PI / 180.0)
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        val boxW = cropWidth.coerceAtMost(baseW)
        val boxH = cropHeight.coerceAtMost(baseH)

        val needW = boxW * cosA + boxH * sinA
        val needH = boxW * sinA + boxH * cosA
        return max(1f, max(needW / baseW, needH / baseH)).coerceAtMost(2.5f)
    }

    /**
     * Single source-of-truth transform matrix shared by both the live Compose Canvas
     * preview and final high-resolution bitmap export.
     */
    fun buildDisplayMatrix(
        bitmapWidth: Int,
        bitmapHeight: Int,
        baseFitScale: Float,
        quarterTurns: Int,
        isMirrored: Boolean,
        straightenDegrees: Float,
        effectiveScale: Float,
        userPan: Offset,
        canvasCenter: Offset
    ): Matrix {
        return Matrix().apply {
            postTranslate(-bitmapWidth / 2f, -bitmapHeight / 2f)
            postScale(baseFitScale, baseFitScale)
            postRotate(quarterTurns * 90f)
            if (isMirrored) {
                postScale(-1f, 1f)
            }
            postRotate(straightenDegrees)
            postScale(effectiveScale, effectiveScale)
            postTranslate(canvasCenter.x + userPan.x, canvasCenter.y + userPan.y)
        }
    }

    /**
     * Clamps pan offsets gently so the image never drifts outside the viewport center.
     */
    fun clampPan(
        pan: Offset,
        bitmapWidth: Int,
        bitmapHeight: Int,
        quarterTurns: Int,
        baseFitScale: Float,
        effectiveScale: Float,
        cropBox: CropBoxRect,
        canvasSize: Size
    ): Offset {
        if (canvasSize.width <= 0f || canvasSize.height <= 0f) return pan
        val baseW = (if (quarterTurns % 2 == 0) bitmapWidth else bitmapHeight) * baseFitScale * effectiveScale
        val baseH = (if (quarterTurns % 2 == 0) bitmapHeight else bitmapWidth) * baseFitScale * effectiveScale
        val maxPanX = max(baseW * 0.45f, cropBox.width * 0.5f)
        val maxPanY = max(baseH * 0.45f, cropBox.height * 0.5f)
        return Offset(
            x = pan.x.coerceIn(-maxPanX, maxPanX),
            y = pan.y.coerceIn(-maxPanY, maxPanY)
        )
    }

    /**
     * Rectifies a 4-corner perspective quad [quad] (normalized 0..1 coordinates)
     * into a clean rectangular bitmap using [Matrix.setPolyToPoly].
     */
    fun warpPerspectiveBitmap(source: Bitmap, quad: PerspectiveQuad): Bitmap {
        if (quad.isIdentity) return source

        val w = source.width.toFloat()
        val h = source.height.toFloat()

        val tl = Offset(quad.topLeft.x * w, quad.topLeft.y * h)
        val tr = Offset(quad.topRight.x * w, quad.topRight.y * h)
        val br = Offset(quad.bottomRight.x * w, quad.bottomRight.y * h)
        val bl = Offset(quad.bottomLeft.x * w, quad.bottomLeft.y * h)

        val topLen = hypot((tr.x - tl.x).toDouble(), (tr.y - tl.y).toDouble()).toFloat()
        val bottomLen = hypot((br.x - bl.x).toDouble(), (br.y - bl.y).toDouble()).toFloat()
        val leftLen = hypot((bl.x - tl.x).toDouble(), (bl.y - tl.y).toDouble()).toFloat()
        val rightLen = hypot((br.x - tr.x).toDouble(), (br.y - tr.y).toDouble()).toFloat()

        var outW = ((topLen + bottomLen) * 0.5f).roundToInt().coerceAtLeast(64)
        var outH = ((leftLen + rightLen) * 0.5f).roundToInt().coerceAtLeast(64)

        val maxSide = max(outW, outH)
        if (maxSide > MAX_DECODE_DIMENSION) {
            val shrink = MAX_DECODE_DIMENSION.toFloat() / maxSide
            outW = (outW * shrink).roundToInt().coerceAtLeast(64)
            outH = (outH * shrink).roundToInt().coerceAtLeast(64)
        }

        val srcPts = floatArrayOf(tl.x, tl.y, tr.x, tr.y, br.x, br.y, bl.x, bl.y)
        val dstPts = floatArrayOf(0f, 0f, outW.toFloat(), 0f, outW.toFloat(), outH.toFloat(), 0f, outH.toFloat())

        val polyMatrix = Matrix()
        val ok = polyMatrix.setPolyToPoly(srcPts, 0, dstPts, 0, 4)
        if (!ok) return source

        val output = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(android.graphics.Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(source, polyMatrix, paint)
        return output
    }

    /**
     * Computes the exact fitted crop box for an aspect ratio preset inside [canvasSize].
     */
    fun computeCropBoxForPreset(
        preset: CropAspectPreset,
        bitmapWidth: Int,
        bitmapHeight: Int,
        quarterTurns: Int,
        canvasSize: Size,
        stagePaddingPx: Float
    ): CropBoxRect {
        if (canvasSize.width <= 0f || canvasSize.height <= 0f) return CropBoxRect()

        val baseFitScale = computeBaseFitScale(
            bitmapWidth = bitmapWidth,
            bitmapHeight = bitmapHeight,
            quarterTurns = quarterTurns,
            canvasSize = canvasSize,
            stagePaddingPx = stagePaddingPx
        )
        val rotW = (if (quarterTurns % 2 == 0) bitmapWidth else bitmapHeight) * baseFitScale
        val rotH = (if (quarterTurns % 2 == 0) bitmapHeight else bitmapWidth) * baseFitScale

        val availW = (canvasSize.width - stagePaddingPx * 2f).coerceAtLeast(64f)
        val availH = (canvasSize.height - stagePaddingPx * 2f).coerceAtLeast(64f)

        val origRatio = (rotW / rotH.coerceAtLeast(1f)).coerceIn(0.25f, 4f)
        val targetRatio = preset.resolveRatio(origRatio)

        val (boxW, boxH) = when {
            preset == CropAspectPreset.FREEFORM -> Pair(rotW.coerceAtMost(availW), rotH.coerceAtMost(availH))
            preset == CropAspectPreset.ORIGINAL -> Pair(rotW.coerceAtMost(availW), rotH.coerceAtMost(availH))
            targetRatio != null -> {
                val maxFitW = min(availW, rotW * 1.0f).coerceAtLeast(min(availW, availH) * 0.72f)
                val maxFitH = min(availH, rotH * 1.0f).coerceAtLeast(min(availW, availH) * 0.72f)
                if (maxFitW / maxFitH > targetRatio) {
                    val h = maxFitH
                    val w = h * targetRatio
                    if (w <= availW) Pair(w, h) else Pair(availW, availW / targetRatio)
                } else {
                    val w = maxFitW
                    val h = w / targetRatio
                    if (h <= availH) Pair(w, h) else Pair(availH * targetRatio, availH)
                }
            }
            else -> Pair(availW * 0.8f, availH * 0.8f)
        }

        val left = (canvasSize.width - boxW) / 2f
        val top = (canvasSize.height - boxH) / 2f
        return CropBoxRect(left = left, top = top, right = left + boxW, bottom = top + boxH)
    }

    /**
     * Renders the exact visible crop region at high resolution using [buildDisplayMatrix]
     * and writes a compressed JPEG file to cache.
     */
    fun cropAndSavePrecise(
        context: Context,
        workingBitmap: Bitmap,
        quarterTurns: Int,
        isMirrored: Boolean,
        straightenDegrees: Float,
        userScale: Float,
        userPan: Offset,
        cropBox: CropBoxRect,
        canvasSize: Size,
        stagePaddingPx: Float
    ): Uri? {
        if (canvasSize.width <= 0f || canvasSize.height <= 0f || cropBox.width <= 1f || cropBox.height <= 1f) {
            return null
        }

        val baseFitScale = computeBaseFitScale(
            bitmapWidth = workingBitmap.width,
            bitmapHeight = workingBitmap.height,
            quarterTurns = quarterTurns,
            canvasSize = canvasSize,
            stagePaddingPx = stagePaddingPx
        )
        val straightenCover = computeStraightenCoverScale(
            bitmapWidth = workingBitmap.width,
            bitmapHeight = workingBitmap.height,
            quarterTurns = quarterTurns,
            baseFitScale = baseFitScale,
            straightenDegrees = straightenDegrees,
            cropWidth = cropBox.width,
            cropHeight = cropBox.height
        )
        val effectiveScale = max(userScale, straightenCover)

        val cropRatio = cropBox.width / cropBox.height
        val (outW, outH) = if (cropRatio >= 1f) {
            val w = MAX_EXPORT_DIMENSION
            val h = (MAX_EXPORT_DIMENSION / cropRatio).roundToInt().coerceAtLeast(100)
            Pair(w, h)
        } else {
            val h = MAX_EXPORT_DIMENSION
            val w = (MAX_EXPORT_DIMENSION * cropRatio).roundToInt().coerceAtLeast(100)
            Pair(w, h)
        }

        val outputBitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outputBitmap)
        canvas.drawColor(android.graphics.Color.WHITE)

        val matrix = buildDisplayMatrix(
            bitmapWidth = workingBitmap.width,
            bitmapHeight = workingBitmap.height,
            baseFitScale = baseFitScale,
            quarterTurns = quarterTurns,
            isMirrored = isMirrored,
            straightenDegrees = straightenDegrees,
            effectiveScale = effectiveScale,
            userPan = userPan,
            canvasCenter = Offset(canvasSize.width / 2f, canvasSize.height / 2f)
        )
        matrix.postTranslate(-cropBox.left, -cropBox.top)
        matrix.postScale(outW.toFloat() / cropBox.width, outH.toFloat() / cropBox.height)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(workingBitmap, matrix, paint)

        val outFile = File(context.cacheDir, "cropped_photo_${System.currentTimeMillis()}.jpg")
        FileOutputStream(outFile).use { out ->
            outputBitmap.compress(Bitmap.CompressFormat.JPEG, 94, out)
        }
        outputBitmap.recycle()

        return Uri.fromFile(outFile)
    }
}
