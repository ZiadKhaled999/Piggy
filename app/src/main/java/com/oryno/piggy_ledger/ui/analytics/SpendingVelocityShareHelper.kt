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
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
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
        val gridLeft = 24f
        val gridRight = width - 24f
        val gridTop = 410f
        val gridBottom = 1218f
        val cols = data.columnsCount.coerceAtLeast(1)

        val availW = gridRight - gridLeft
        val availH = gridBottom - gridTop
        val gap = (availW / cols.toFloat() * 0.13f).coerceIn(4f, 6.5f)
        val cellByW = (availW - gap * (cols - 1)) / cols.toFloat()
        val rowsByH = ((availH + gap) / (cellByW + gap)).toInt().coerceIn(18, 28)
        val rows = minOf(max(data.rowsCount, 22), rowsByH).coerceAtLeast(16)
        val cellSize = minOf(
            cellByW,
            (availH - gap * (rows - 1)) / rows.toFloat()
        )
        val actualGridW = cols * cellSize + (cols - 1) * gap
        val offsetX = (width - actualGridW) / 2f
        val originBottom = gridBottom

        val bgMatte = Color.parseColor("#161618")
        val emberBase = Color.parseColor("#6E240B")
        val lowerOrange = Color.parseColor("#A63A11")
        val midOrange = Color.parseColor("#D94F15")
        val topBright = Color.parseColor("#FF6626")
        val peakHighlight = Color.parseColor("#FF451C")
        val benchBase = Color.parseColor("#2A2A2E")
        val benchTop = Color.parseColor("#37373C")

        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val cellRadius = max(2.8f, cellSize * 0.10f)

        val hasBenchmark = data.benchmarkMode != VelocityBenchmarkMode.NONE && data.benchmarkFullTotal > 0.0
        val benchRowsList = IntArray(cols) { col ->
            if (hasBenchmark) {
                computeLitRows(data.benchmarkCumulativeSeries.getOrElse(col) { 0.0 }, data.maxScaleValue, rows)
            } else {
                0
            }
        }
        val activeRowsList = IntArray(cols) { col ->
            if (col <= data.activeCutoffIndex) {
                computeLitRows(data.activeCumulativeSeries.getOrElse(col) { 0.0 }, data.maxScaleValue, rows)
            } else 0
        }

        // Draw visible charcoal-gray empty boxes above active bars & across remaining period columns
        for (col in 0 until cols) {
            val cellX = offsetX + col * (cellSize + gap)
            val benchR = benchRowsList[col]
            val activeR = activeRowsList[col]
            if (benchR <= activeR) continue

            for (r in activeR until benchR) {
                val cellBottom = originBottom - r * (cellSize + gap)
                val cellTop = cellBottom - cellSize
                val t = if (rows <= 1) 1f else r.toFloat() / (rows - 1).toFloat()
                val bottomFadeAlpha = when (r) {
                    0 -> 0.38f
                    1 -> 0.72f
                    else -> 1f
                }
                val grayShade = ColorUtils.blendARGB(benchBase, benchTop, t.pow(0.75f))
                cellPaint.color = ColorUtils.blendARGB(bgMatte, grayShade, bottomFadeAlpha)
                canvas.drawRoundRect(
                    RectF(cellX, cellTop, cellX + cellSize, cellBottom),
                    cellRadius,
                    cellRadius,
                    cellPaint
                )
            }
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
                val rawOrange = when {
                    t < 0.30f -> ColorUtils.blendARGB(emberBase, lowerOrange, t / 0.30f)
                    t < 0.68f -> ColorUtils.blendARGB(lowerOrange, midOrange, (t - 0.30f) / 0.38f)
                    else -> ColorUtils.blendARGB(midOrange, topBright, (t - 0.68f) / 0.32f)
                }
                val bottomFadeAlpha = when (r) {
                    0 -> 0.35f
                    1 -> 0.68f
                    else -> 1f
                }
                val gradColor = ColorUtils.blendARGB(bgMatte, rawOrange, bottomFadeAlpha)

                val isPeakTopCell = col == data.activeCutoffIndex && r == litR - 1
                if (isPeakTopCell) {
                    val cx = cellX + cellSize / 2f
                    val cy = cellTop + cellSize / 2f
                    peakCellCenter = cx to cy
                    val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(
                            cx, cy, cellSize * 2.4f,
                            intArrayOf(Color.parseColor("#B8FF4500"), Color.parseColor("#00FF4500")),
                            floatArrayOf(0f, 1f),
                            Shader.TileMode.CLAMP
                        )
                    }
                    canvas.drawCircle(cx, cy, cellSize * 2.4f, glowPaint)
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
        var benchLabelLeft = Float.MAX_VALUE
        var benchLabelY = 0f
        if (hasBenchmark) {
            val benchTotalStr = if (isPrivacyMode) "••••" else "$currencySymbol${String.format(Locale.getDefault(), "%,.0f", data.benchmarkFullTotal)}"
            val benchLabel = "${data.benchmarkLabelPrefix}: $benchTotalStr"
            val maxBenchCol = benchRowsList.indices.maxByOrNull { benchRowsList[it] } ?: (cols - 1)
            val benchPeakY = originBottom - benchRowsList[maxBenchCol] * (cellSize + gap) - 20f
            val benchLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#7A7A82")
                textSize = 31f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                textAlign = Paint.Align.RIGHT
            }
            benchLabelY = max(gridTop - 24f, benchPeakY)
            benchLabelLeft = gridRight - benchLabelPaint.measureText(benchLabel)
            canvas.drawText(
                benchLabel,
                gridRight,
                benchLabelY,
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
        var clampedPeakX = rawPeakX.coerceIn(offsetX + activeTextW / 2f, offsetX + actualGridW - activeTextW / 2f)
        val rawPeakY = (peakCellCenter?.second ?: originBottom) - cellSize - 24f
        val activeDrawY = max(gridTop - 6f, rawPeakY)
        if (hasBenchmark && clampedPeakX + activeTextW / 2f > benchLabelLeft - 18f && kotlin.math.abs(activeDrawY - benchLabelY) < 42f) {
            clampedPeakX = max(offsetX + activeTextW / 2f, benchLabelLeft - 24f - activeTextW / 2f)
        }
        canvas.drawText(
            activeLabel,
            clampedPeakX,
            activeDrawY,
            activeLabelPaint
        )

        // Bottom pacing caption ("You're spending less...") or daily quote
        val isNeutralQuote = data.benchmarkMode == VelocityBenchmarkMode.NONE || data.benchmarkFullTotal <= 0.0
        val footerText = when {
            isNeutralQuote -> context.getString(dailyVelocityQuoteResId())
            data.activeTotalSoFar <= data.benchmarkTotalAtCutoff -> context.getString(R.string.velocity_spending_less)
            else -> context.getString(R.string.velocity_spending_more)
        }
        if (isNeutralQuote) {
            val quoteTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#A1A1AA")
                textSize = 27f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }
            val maxTextW = (width - 112).coerceAtLeast(100)
            val layout = StaticLayout.Builder
                .obtain(footerText, 0, footerText.length, quoteTextPaint, maxTextW)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setMaxLines(2)
                .build()
            canvas.save()
            val textTop = height - 42f - layout.height
            canvas.translate(56f, textTop)
            layout.draw(canvas)
            canvas.restore()
        } else {
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#A1A1AA")
                textSize = 36f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(footerText, width / 2f, height - 56f, footerPaint)
        }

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
            val sharedDir = File(context.cacheDir, "shared").apply { mkdirs() }
            val file = File(sharedDir, "shared_spending_velocity.png")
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
            val sharedDir = File(context.cacheDir, "shared").apply { mkdirs() }
            val file = File(sharedDir, "shared_spending_velocity.png")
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
