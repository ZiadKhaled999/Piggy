package com.oryno.piggy_ledger.ui.analytics

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.core.graphics.ColorUtils
import com.oryno.piggy_ledger.R
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.max
import kotlin.math.pow

object SpendingVelocityShareHelper {

    fun createVelocityCardBitmap(
        context: Context,
        data: SpendingVelocityMatrixData,
        currencySymbol: String,
        isPrivacyMode: Boolean
    ): Bitmap {
        val width = 1080
        val height = 1350
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Matte dark charcoal background matching uploaded screenshot
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#161618")
            style = Paint.Style.FILL
        }
        val bgRect = RectF(0f, 0f, width.toFloat(), height.toFloat())
        canvas.drawRoundRect(bgRect, 56f, 56f, bgPaint)

        // Subtle watermark top right
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#52525B")
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("Piggy Ledger", width - 64f, 76f, brandPaint)

        // Headline Amount (Total spent in selected Week / Month / Year)
        val headlineAmountStr = if (isPrivacyMode) {
            "••••"
        } else if (data.headlineAmount >= 100.0 || data.headlineAmount == 0.0 || data.headlineAmount % 1.0 == 0.0) {
            String.format(Locale.getDefault(), "%,.0f", data.headlineAmount)
        } else {
            String.format(Locale.getDefault(), "%,.2f", data.headlineAmount)
        }

        val lenFactor = when {
            headlineAmountStr.length >= 9 -> 0.74f
            headlineAmountStr.length >= 7 -> 0.86f
            else -> 1f
        }
        val amountY = 235f
        val symPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D4D4D8")
            textSize = 72f * lenFactor
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FAFAFA")
            textSize = 118f * lenFactor
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val symW = symPaint.measureText(currencySymbol)
        val numW = numPaint.measureText(headlineAmountStr)
        val totalW = symW + 6f + numW
        val startX = (width - totalW) / 2f

        canvas.drawText(currencySymbol, startX, amountY - 24f * lenFactor, symPaint)
        canvas.drawText(headlineAmountStr, startX + symW + 6f, amountY, numPaint)

        val subtitleText = if (data.isCurrentOngoingPeriod) {
            when (data.periodMode) {
                InsightsPeriodMode.WEEKLY -> context.getString(R.string.velocity_spent_this_week)
                InsightsPeriodMode.MONTHLY -> context.getString(R.string.velocity_spent_this_month)
                InsightsPeriodMode.YEARLY -> context.getString(R.string.velocity_spent_this_year)
            }
        } else {
            data.periodRangeLabel
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9CA3AF")
            textSize = 42f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(subtitleText, width / 2f, amountY + 62f, subPaint)

        // Pixel-Matrix Grid Area
        val gridLeft = 40f
        val gridRight = width - 40f
        val gridTop = 415f
        val gridBottom = 1215f
        val cols = data.columnsCount.coerceAtLeast(1)
        val rows = data.rowsCount.coerceAtLeast(1)

        val availW = gridRight - gridLeft
        val availH = gridBottom - gridTop
        val gap = (availW / cols.toFloat() * 0.15f).coerceIn(4f, 7f)
        val cellSize = minOf(
            (availW - gap * (cols - 1)) / cols.toFloat(),
            (availH - gap * (rows - 1)) / rows.toFloat()
        )
        val actualGridW = cols * cellSize + (cols - 1) * gap
        val offsetX = (width - actualGridW) / 2f
        val originBottom = gridBottom

        val bottomRustFade = Color.parseColor("#220E08")
        val lowerRust = Color.parseColor("#6B230B")
        val midOrange = Color.parseColor("#C84511")
        val topBright = Color.parseColor("#FF6B2C")
        val peakHighlight = Color.parseColor("#FF451C")
        val benchBottomFade = Color.parseColor("#19191B")
        val benchTopShade = Color.parseColor("#323237")

        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val cellRadius = max(2.5f, cellSize * 0.08f)

        val hasBenchmark = data.benchmarkFullTotal > 0.0
        val benchRowsList = IntArray(cols) { col ->
            computeLitRows(data.benchmarkCumulativeSeries.getOrElse(col) { 0.0 }, data.maxScaleValue, rows)
        }
        val activeRowsList = IntArray(cols) { col ->
            if (col <= data.activeCutoffIndex) {
                computeLitRows(data.activeCumulativeSeries.getOrElse(col) { 0.0 }, data.maxScaleValue, rows)
            } else 0
        }

        // Draw ONLY unlit benchmark silhouette cells (empty areas remain 100% invisible)
        if (hasBenchmark) {
            for (col in 0 until cols) {
                val cellX = offsetX + col * (cellSize + gap)
                val benchR = benchRowsList[col]
                val activeR = activeRowsList[col]
                if (benchR <= activeR) continue

                for (r in activeR until benchR) {
                    val cellBottom = originBottom - r * (cellSize + gap)
                    val cellTop = cellBottom - cellSize
                    val t = if (rows <= 1) 1f else r.toFloat() / (rows - 1).toFloat()
                    cellPaint.color = ColorUtils.blendARGB(benchBottomFade, benchTopShade, t.pow(0.85f))
                    canvas.drawRoundRect(
                        RectF(cellX, cellTop, cellX + cellSize, cellBottom),
                        cellRadius,
                        cellRadius,
                        cellPaint
                    )
                }
            }

            // Subtle stepped benchmark contour line
            val contourPath = Path()
            for (col in 0 until cols) {
                val cellX = offsetX + col * (cellSize + gap)
                val benchY = originBottom - benchRowsList[col] * (cellSize + gap)
                if (col == 0) {
                    contourPath.moveTo(cellX, benchY)
                } else {
                    contourPath.lineTo(cellX, benchY)
                }
                contourPath.lineTo(cellX + cellSize + gap, benchY)
            }
            val contourPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(165, 62, 62, 68)
                style = Paint.Style.STROKE
                strokeWidth = 2.2f
            }
            canvas.drawPath(contourPath, contourPaint)
        }

        // Draw lit orange gradient cells + peak glow
        var peakCellCenter: Pair<Float, Float>? = null
        for (col in 0..data.activeCutoffIndex.coerceIn(0, cols - 1)) {
            val cellX = offsetX + col * (cellSize + gap)
            val litR = activeRowsList[col]
            for (r in 0 until litR) {
                val cellBottom = originBottom - r * (cellSize + gap)
                val cellTop = cellBottom - cellSize
                val t = if (rows <= 1) 1f else r.toFloat() / (rows - 1).toFloat()
                val gradColor = when {
                    t < 0.28f -> ColorUtils.blendARGB(bottomRustFade, lowerRust, t / 0.28f)
                    t < 0.68f -> ColorUtils.blendARGB(lowerRust, midOrange, (t - 0.28f) / 0.40f)
                    else -> ColorUtils.blendARGB(midOrange, topBright, (t - 0.68f) / 0.32f)
                }

                val isPeakTopCell = col == data.activeCutoffIndex && r == litR - 1
                if (isPeakTopCell) {
                    val cx = cellX + cellSize / 2f
                    val cy = cellTop + cellSize / 2f
                    peakCellCenter = cx to cy
                    val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(
                            cx, cy, cellSize * 2.2f,
                            intArrayOf(Color.parseColor("#A6FF4500"), Color.parseColor("#00FF4500")),
                            floatArrayOf(0f, 1f),
                            Shader.TileMode.CLAMP
                        )
                    }
                    canvas.drawCircle(cx, cy, cellSize * 2.2f, glowPaint)
                    cellPaint.color = peakHighlight
                } else {
                    cellPaint.color = gradColor
                }
                canvas.drawRoundRect(
                    RectF(cellX, cellTop, cellX + cellSize, cellBottom),
                    cellRadius,
                    cellRadius,
                    cellPaint
                )
            }
        }

        // Benchmark & Active Labels ("Apr: $9,567" / "May: $9,256")
        if (hasBenchmark) {
            val benchTotalStr = if (isPrivacyMode) "••••" else "$currencySymbol${String.format(Locale.getDefault(), "%,.0f", data.benchmarkFullTotal)}"
            val benchLabel = "${data.benchmarkLabelPrefix}: $benchTotalStr"
            val maxBenchCol = benchRowsList.indices.maxByOrNull { benchRowsList[it] } ?: (cols - 1)
            val benchPeakY = originBottom - benchRowsList[maxBenchCol] * (cellSize + gap) - 22f
            val benchLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#71717A")
                textSize = 31f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText(
                benchLabel,
                gridRight,
                max(gridTop - 24f, benchPeakY),
                benchLabelPaint
            )
        }

        val activeTotalStr = if (isPrivacyMode) "••••" else "$currencySymbol${String.format(Locale.getDefault(), "%,.0f", data.activeTotalSoFar)}"
        val activeLabel = "${data.activeLabelPrefix}: $activeTotalStr"
        val activeLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D4D4D8")
            textSize = 32f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val activeTextW = activeLabelPaint.measureText(activeLabel)
        val rawPeakX = peakCellCenter?.first ?: (offsetX + data.activeCutoffIndex * (cellSize + gap) + cellSize / 2f)
        val clampedPeakX = rawPeakX.coerceIn(offsetX + activeTextW / 2f, offsetX + actualGridW - activeTextW / 2f)
        val rawPeakY = (peakCellCenter?.second ?: originBottom) - cellSize - 24f
        canvas.drawText(
            activeLabel,
            clampedPeakX,
            max(gridTop - 6f, rawPeakY),
            activeLabelPaint
        )

        // Bottom pacing caption ("You're spending less...")
        val footerText = when {
            data.benchmarkFullTotal <= 0.0 -> context.getString(R.string.velocity_spending_neutral)
            data.activeTotalSoFar <= data.benchmarkTotalAtCutoff -> context.getString(R.string.velocity_spending_less)
            else -> context.getString(R.string.velocity_spending_more)
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#A1A1AA")
            textSize = 36f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(footerText, width / 2f, height - 56f, footerPaint)

        return bitmap
    }

    fun saveImageToGallery(context: Context, bitmap: Bitmap): Boolean {
        val filename = "Piggy_Spending_${System.currentTimeMillis()}.png"
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
                    put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/PiggyLedger")
                }
                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                    }
                    true
                } else false
            } else {
                val imagesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
                val piggyDir = File(imagesDir, "PiggyLedger").apply { mkdirs() }
                val file = File(piggyDir, filename)
                FileOutputStream(file).use { stream ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                }
                true
            }
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun shareNativeImage(context: Context, bitmap: Bitmap) {
        try {
            val file = File(context.cacheDir, "shared_spending_velocity.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooserTitle = context.getString(R.string.velocity_share_modal_title)
            context.startActivity(Intent.createChooser(shareIntent, chooserTitle))
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun shareToMessages(context: Context, bitmap: Bitmap) {
        try {
            val file = File(context.cacheDir, "shared_spending_velocity.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val smsIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra("sms_body", context.getString(R.string.velocity_share_sms_body))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooserTitle = context.getString(R.string.streak_share_messages)
            context.startActivity(Intent.createChooser(smsIntent, chooserTitle))
        } catch (e: Exception) {
            shareNativeImage(context, bitmap)
        }
    }
}
