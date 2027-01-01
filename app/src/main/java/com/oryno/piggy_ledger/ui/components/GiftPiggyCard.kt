package com.oryno.piggy_ledger.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.BlurMaskFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.zIndex
import com.oryno.piggy_ledger.R

private const val BASE_WIDTH = 690f
private const val BASE_HEIGHT = 200f
private const val PAD_X = 12f
private const val PAD_Y = 12f
private const val CARD_W = BASE_WIDTH - PAD_X * 2f // 666
private const val CARD_H = BASE_HEIGHT - PAD_Y * 2f // 176
private const val CARD_RADIUS = 24f
private const val PIGGY_SHARE_URL = "https://play.google.com/store/apps/details?id=com.oryno.piggy_ledger"

private enum class GiftCardState { CLOSED, FALLING, OPENED }

private data class GiftCardStrings(
    val lidPrefix: String,
    val lidBrand: String,
    val lidSuffix: String,
    val lidLine2: String,
    val freeCaption: String,
    val revealTitle: String,
    val revealSubtitle: String,
    val buttonLabel: String,
    val shareSubject: String,
    val shareText: String
)

/**
 * Interactive Gift Piggy card cloned from the reference design:
 * - Closed state: Crisp light-theme gift box lid with pink double-stroke wireframe ribbon & bow,
 *   localized copy, and centered free-gifting caption.
 * - Tap trigger: Lid drops straight down with zero rotation under gravitational acceleration.
 * - Revealed interior: Minimalist card with localized title/subtitle and ticket-shaped "Gift"
 *   button that opens the native Android share sheet directly (no clipboard copy or "Shared" state).
 * - Full RTL mirroring for Arabic and other RTL locales.
 */
@Composable
fun GiftPiggyCard(
    modifier: Modifier = Modifier,
    onShareTriggered: () -> Unit = {}
) {
    val context = LocalContext.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val strings = GiftCardStrings(
        lidPrefix = stringResource(R.string.gift_piggy_lid_prefix),
        lidBrand = stringResource(R.string.gift_piggy_lid_brand),
        lidSuffix = stringResource(R.string.gift_piggy_lid_suffix),
        lidLine2 = stringResource(R.string.gift_piggy_lid_line2),
        freeCaption = stringResource(R.string.gift_piggy_free),
        revealTitle = stringResource(R.string.gift_piggy_reveal_title),
        revealSubtitle = stringResource(R.string.gift_piggy_reveal_subtitle),
        buttonLabel = stringResource(R.string.gift_piggy_button),
        shareSubject = stringResource(R.string.app_name),
        shareText = stringResource(R.string.gift_piggy_share_text, PIGGY_SHARE_URL)
    )

    var cardState by remember { mutableStateOf(GiftCardState.CLOSED) }
    var lidY by remember { mutableFloatStateOf(0f) }
    var lidVy by remember { mutableFloatStateOf(0f) }
    var lidOpacity by remember { mutableFloatStateOf(1f) }
    var giftButtonPress by remember { mutableFloatStateOf(0f) }
    var frameTick by remember { mutableFloatStateOf(0f) }

    val regularTypeface = remember { Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL) }
    val mediumTypeface = remember { Typeface.create("sans-serif-medium", Typeface.NORMAL) }
    val semiBoldTypeface = remember {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            Typeface.create(Typeface.SANS_SERIF, 600, false)
        } else {
            Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
    }
    val boldTypeface = remember { Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }

    val needsLoop = cardState == GiftCardState.FALLING || giftButtonPress > 0f
    LaunchedEffect(needsLoop) {
        if (!needsLoop) return@LaunchedEffect
        var lastNanos = 0L
        while (cardState == GiftCardState.FALLING || giftButtonPress > 0f) {
            withFrameNanos { now ->
                if (lastNanos == 0L) {
                    lastNanos = now
                    return@withFrameNanos
                }
                val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNanos = now

                if (giftButtonPress > 0f) {
                    giftButtonPress = (giftButtonPress - dt * 6f).coerceAtLeast(0f)
                }
                if (cardState == GiftCardState.FALLING) {
                    val gravity = 1650f
                    lidVy += gravity * dt
                    lidY += lidVy * dt

                    val fadeStart = 520f
                    if (lidY > fadeStart) {
                        lidOpacity = (lidOpacity - dt * 2.2f).coerceAtLeast(0f)
                    }
                    if (lidOpacity <= 0.01f || lidY > 1150f) {
                        lidOpacity = 0f
                        cardState = GiftCardState.OPENED
                    }
                }
                frameTick += dt
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(BASE_WIDTH / BASE_HEIGHT)
            .zIndex(if (cardState == GiftCardState.FALLING) 10f else 1f)
            .graphicsLayer { clip = false }
            .testTag("about_gift_piggy_card")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { clip = false }
                .pointerInput(isRtl, strings.shareSubject, strings.shareText) {
                    detectTapGestures { offset ->
                        val scale = size.width.toFloat() / BASE_WIDTH
                        if (scale <= 0f) return@detectTapGestures
                        val bx = offset.x / scale
                        val by = offset.y / scale

                        when (cardState) {
                            GiftCardState.CLOSED -> {
                                if (bx in PAD_X..(BASE_WIDTH - PAD_X) && by in PAD_Y..(BASE_HEIGHT - PAD_Y)) {
                                    lidY = 0f
                                    lidVy = 260f
                                    lidOpacity = 1f
                                    cardState = GiftCardState.FALLING
                                }
                            }
                            GiftCardState.FALLING, GiftCardState.OPENED -> {
                                val btnW = 196f
                                val btnH = 72f
                                val btnX = if (isRtl) PAD_X + 32f else PAD_X + CARD_W - btnW - 32f
                                val btnY = PAD_Y + CARD_H * 0.5f - btnH / 2f
                                if (bx in btnX..(btnX + btnW) && by in btnY..(btnY + btnH)) {
                                    giftButtonPress = 1f
                                    openPiggyShareSheet(context, strings.shareSubject, strings.shareText)
                                    onShareTriggered()
                                }
                            }
                        }
                    }
                }
        ) {
            @Suppress("UNUSED_VARIABLE")
            val tick = frameTick

            val scale = size.width / BASE_WIDTH
            drawIntoCanvas { canvas ->
                val nc = canvas.nativeCanvas
                nc.save()
                nc.scale(scale, scale)

                if (cardState != GiftCardState.CLOSED) {
                    drawMinimalistInteriorCard(
                        nc = nc,
                        cardX = PAD_X,
                        cardY = PAD_Y,
                        cardW = CARD_W,
                        cardH = CARD_H,
                        cardRadius = CARD_RADIUS,
                        isRtl = isRtl,
                        strings = strings,
                        pressAmount = giftButtonPress,
                        regularTypeface = regularTypeface,
                        semiBoldTypeface = semiBoldTypeface
                    )
                }

                if (lidOpacity > 0.005f) {
                    nc.save()
                    nc.translate(0f, lidY)

                    val alphaInt = (lidOpacity * 255f).toInt().coerceIn(0, 255)
                    val layerRect = RectF(PAD_X - 60f, PAD_Y - 20f, PAD_X + CARD_W + 60f, PAD_Y + CARD_H + 80f)
                    val saveLayer = if (alphaInt < 255) {
                        nc.saveLayerAlpha(layerRect, alphaInt)
                    } else {
                        -1
                    }

                    val cardRect = RectF(PAD_X, PAD_Y, PAD_X + CARD_W, PAD_Y + CARD_H)
                    val lidPath = buildRoundedRectPath(PAD_X, PAD_Y, CARD_W, CARD_H, CARD_RADIUS)

                    if (cardState != GiftCardState.CLOSED) {
                        val dropDist = (lidY * 0.22f + 12f).coerceAtMost(48f)
                        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = android.graphics.Color.argb(41, 15, 23, 42)
                            style = Paint.Style.FILL
                            maskFilter = BlurMaskFilter(dropDist * 0.9f, BlurMaskFilter.Blur.NORMAL)
                        }
                        nc.save()
                        nc.translate(0f, dropDist * 0.65f)
                        nc.drawPath(lidPath, shadowPaint)
                        nc.restore()
                    }

                    nc.save()
                    nc.clipPath(lidPath)

                    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(
                            PAD_X, PAD_Y, PAD_X + CARD_W, PAD_Y + CARD_H,
                            intArrayOf(
                                android.graphics.Color.parseColor("#FFFFFF"),
                                android.graphics.Color.parseColor("#FFF8FA"),
                                android.graphics.Color.parseColor("#FDF2F8")
                            ),
                            floatArrayOf(0f, 0.65f, 1f),
                            Shader.TileMode.CLAMP
                        )
                    }
                    nc.drawRect(cardRect, bgPaint)

                    val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(
                            0f, PAD_Y, 0f, PAD_Y + 28f,
                            android.graphics.Color.argb(217, 255, 255, 255),
                            android.graphics.Color.argb(0, 255, 255, 255),
                            Shader.TileMode.CLAMP
                        )
                    }
                    nc.drawRect(PAD_X, PAD_Y, PAD_X + CARD_W, PAD_Y + 28f, sheenPaint)

                    drawLidCardText(
                        nc = nc,
                        cardX = PAD_X,
                        cardY = PAD_Y,
                        cardW = CARD_W,
                        cardH = CARD_H,
                        isRtl = isRtl,
                        strings = strings,
                        regularTypeface = regularTypeface,
                        mediumTypeface = mediumTypeface,
                        boldTypeface = boldTypeface
                    )
                    drawPinkGiftRibbonAndBow(
                        nc = nc,
                        cardX = PAD_X,
                        cardY = PAD_Y,
                        cardW = CARD_W,
                        cardH = CARD_H,
                        isRtl = isRtl
                    )

                    nc.restore()

                    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.parseColor("#E2E8F0")
                        style = Paint.Style.STROKE
                        strokeWidth = 1f
                    }
                    nc.drawPath(lidPath, borderPaint)

                    if (saveLayer != -1) {
                        nc.restoreToCount(saveLayer)
                    }
                    nc.restore()
                }

                nc.restore()
            }
        }
    }
}

private fun openPiggyShareSheet(context: Context, subject: String, shareText: String) {
    try {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        val chooser = Intent.createChooser(shareIntent, subject).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    } catch (_: Exception) {
    }
}

private fun drawMinimalistInteriorCard(
    nc: android.graphics.Canvas,
    cardX: Float,
    cardY: Float,
    cardW: Float,
    cardH: Float,
    cardRadius: Float,
    isRtl: Boolean,
    strings: GiftCardStrings,
    pressAmount: Float,
    regularTypeface: Typeface,
    semiBoldTypeface: Typeface
) {
    val cardPath = buildRoundedRectPath(cardX, cardY, cardW, cardH, cardRadius)
    nc.save()
    nc.clipPath(cardPath)

    val whiteFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.FILL
    }
    nc.drawRect(cardX, cardY, cardX + cardW, cardY + cardH, whiteFill)

    val centerY = cardY + cardH * 0.5f
    val btnW = 196f
    val btnH = 72f
    val btnX = if (isRtl) cardX + 32f else cardX + cardW - btnW - 32f
    val btnY = centerY - btnH / 2f

    val textX = if (isRtl) cardX + cardW - 36f else cardX + 36f
    val textAlign = if (isRtl) Paint.Align.RIGHT else Paint.Align.LEFT

    val maxTextWidth = cardW - btnW - 92f
    val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#0F172A")
        textSize = 23f
        typeface = semiBoldTypeface
        this.textAlign = textAlign
    }
    fitTextSize(headingPaint, strings.revealTitle, maxTextWidth, 16f)
    val headingBaseline = centerY - 13f - (headingPaint.descent() + headingPaint.ascent()) / 2f
    nc.drawText(strings.revealTitle, textX, headingBaseline, headingPaint)

    val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#64748B")
        textSize = 14f
        typeface = regularTypeface
        this.textAlign = textAlign
    }
    fitTextSize(subtitlePaint, strings.revealSubtitle, maxTextWidth, 11.5f)
    val subtitleBaseline = centerY + 18f - (subtitlePaint.descent() + subtitlePaint.ascent()) / 2f
    nc.drawText(strings.revealSubtitle, textX, subtitleBaseline, subtitlePaint)

    val scaleFactor = 1f - pressAmount * 0.04f
    nc.save()
    nc.translate(btnX + btnW / 2f, btnY + btnH / 2f)
    nc.scale(scaleFactor, scaleFactor)
    nc.translate(-(btnX + btnW / 2f), -(btnY + btnH / 2f))

    val ticketPath = buildTicketButtonPath(btnX, btnY, btnW, btnH, 11f, 8.5f)
    val btnFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#F8FAFC")
        style = Paint.Style.FILL
    }
    nc.drawPath(ticketPath, btnFill)

    val stubX = if (isRtl) btnX + btnW - 64f else btnX + 64f
    val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#CBD5E1")
        style = Paint.Style.STROKE
        strokeWidth = 1.35f
        pathEffect = android.graphics.DashPathEffect(floatArrayOf(3.5f, 3.5f), 0f)
    }
    nc.drawLine(stubX, btnY + 13f, stubX, btnY + btnH - 13f, dashPaint)

    val btnBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#E2E8F0")
        style = Paint.Style.STROKE
        strokeWidth = 1.35f
    }
    nc.drawPath(ticketPath, btnBorder)

    val contentColor = android.graphics.Color.parseColor("#0F172A")
    val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = contentColor
        style = Paint.Style.STROKE
        strokeWidth = 2.1f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = contentColor
        textSize = 18.5f
        typeface = semiBoldTypeface
        this.textAlign = Paint.Align.CENTER
    }
    fitTextSize(labelPaint, strings.buttonLabel, 112f, 14f)

    val iconX = if (isRtl) btnX + btnW - 32f else btnX + 32f
    val iconY = btnY + btnH / 2f
    val labelX = if (isRtl) btnX + (stubX - btnX) / 2f else stubX + (btnX + btnW - stubX) / 2f
    val labelBaseline = iconY + 0.5f - (labelPaint.descent() + labelPaint.ascent()) / 2f

    val sharePath = Path().apply {
        moveTo(iconX, iconY - 9.5f)
        lineTo(iconX, iconY + 5.5f)
        moveTo(iconX - 5.2f, iconY - 4.2f)
        lineTo(iconX, iconY - 9.5f)
        lineTo(iconX + 5.2f, iconY - 4.2f)
        moveTo(iconX - 8f, iconY + 2.5f)
        lineTo(iconX - 8f, iconY + 9.5f)
        lineTo(iconX + 8f, iconY + 9.5f)
        lineTo(iconX + 8f, iconY + 2.5f)
    }
    nc.drawPath(sharePath, iconPaint)
    nc.drawText(strings.buttonLabel, labelX, labelBaseline, labelPaint)

    nc.restore()
    nc.restore()

    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#E2E8F0")
        style = Paint.Style.STROKE
        strokeWidth = 1f
    }
    nc.drawPath(cardPath, borderPaint)
}

private fun drawLidCardText(
    nc: android.graphics.Canvas,
    cardX: Float,
    cardY: Float,
    cardW: Float,
    cardH: Float,
    isRtl: Boolean,
    strings: GiftCardStrings,
    regularTypeface: Typeface,
    mediumTypeface: Typeface,
    boldTypeface: Typeface
) {
    val textX = if (isRtl) cardX + cardW - 36f else cardX + 36f
    val centerY = cardY + cardH * 0.45f
    val lineSpacing = 29f
    var fontSize = 23f
    val maxLineWidth = cardW * 0.62f

    val align = if (isRtl) Paint.Align.RIGHT else Paint.Align.LEFT
    val regPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#475569")
        textSize = fontSize
        typeface = regularTypeface
        textAlign = align
    }
    val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#0F172A")
        textSize = fontSize
        typeface = boldTypeface
        textAlign = align
    }

    val prefix = strings.lidPrefix.trim()
    val brand = strings.lidBrand.trim()
    val suffix = strings.lidSuffix.trim()
    val baseEdgeGap = regPaint.measureText(" ") + fontSize * 0.15f

    val totalLine1W = regPaint.measureText(prefix) +
        baseEdgeGap +
        boldPaint.measureText(brand) +
        baseEdgeGap +
        regPaint.measureText(suffix)
    if (totalLine1W > maxLineWidth && totalLine1W > 0f) {
        fontSize = (fontSize * (maxLineWidth / totalLine1W)).coerceAtLeast(16.5f)
        regPaint.textSize = fontSize
        boldPaint.textSize = fontSize
    }

    val edgeGap = regPaint.measureText(" ") + fontSize * 0.15f
    val line1Y = centerY - lineSpacing * 0.5f - (regPaint.descent() + regPaint.ascent()) / 2f
    var cursorX = textX

    if (isRtl) {
        nc.drawText(prefix, cursorX, line1Y, regPaint)
        cursorX -= regPaint.measureText(prefix) + edgeGap

        nc.drawText(brand, cursorX, line1Y, boldPaint)
        cursorX -= boldPaint.measureText(brand) + edgeGap

        nc.drawText(suffix, cursorX, line1Y, regPaint)
    } else {
        nc.drawText(prefix, cursorX, line1Y, regPaint)
        cursorX += regPaint.measureText(prefix) + edgeGap

        nc.drawText(brand, cursorX, line1Y, boldPaint)
        cursorX += boldPaint.measureText(brand) + edgeGap

        nc.drawText(suffix, cursorX, line1Y, regPaint)
    }

    val line2Y = centerY + lineSpacing * 0.5f - (regPaint.descent() + regPaint.ascent()) / 2f
    nc.drawText(strings.lidLine2.trim(), textX, line2Y, regPaint)

    val captionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#94A3B8")
        textSize = 18f
        typeface = mediumTypeface
        textAlign = Paint.Align.CENTER
    }
    val captionBaseline = (cardY + cardH - 12f) - captionPaint.descent()
    nc.drawText(strings.freeCaption, cardX + cardW / 2f, captionBaseline, captionPaint)
}

private fun drawPinkGiftRibbonAndBow(
    nc: android.graphics.Canvas,
    cardX: Float,
    cardY: Float,
    cardW: Float,
    cardH: Float,
    isRtl: Boolean
) {
    val knotX = cardX + cardW * (if (isRtl) 0.178f else 0.822f)
    val knotY = cardY + cardH * 0.43f

    val ribbonHalfGap = 3.2f
    val horizLeft = if (isRtl) cardX else cardX + cardW * 0.705f
    val horizRight = if (isRtl) cardX + cardW * 0.295f else cardX + cardW
    val vertTop = cardY
    val vertBottom = cardY + cardH

    val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(46, 236, 72, 153)
        style = Paint.Style.STROKE
        strokeWidth = 3.2f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        maskFilter = BlurMaskFilter(4.5f, BlurMaskFilter.Blur.NORMAL)
    }
    val ribbonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#EC4899")
        style = Paint.Style.STROKE
        strokeWidth = 1.75f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    val ribbonPath = Path().apply {
        moveTo(knotX - ribbonHalfGap, vertTop)
        lineTo(knotX - ribbonHalfGap, knotY - ribbonHalfGap)
        moveTo(knotX + ribbonHalfGap, vertTop)
        lineTo(knotX + ribbonHalfGap, knotY - ribbonHalfGap)

        moveTo(knotX - ribbonHalfGap, knotY + ribbonHalfGap)
        lineTo(knotX - ribbonHalfGap, vertBottom)
        moveTo(knotX + ribbonHalfGap, knotY + ribbonHalfGap)
        lineTo(knotX + ribbonHalfGap, vertBottom)

        moveTo(horizLeft, knotY - ribbonHalfGap)
        lineTo(knotX - ribbonHalfGap, knotY - ribbonHalfGap)
        moveTo(horizLeft, knotY + ribbonHalfGap)
        lineTo(knotX - ribbonHalfGap, knotY + ribbonHalfGap)

        moveTo(knotX + ribbonHalfGap, knotY - ribbonHalfGap)
        lineTo(horizRight, knotY - ribbonHalfGap)
        moveTo(knotX + ribbonHalfGap, knotY + ribbonHalfGap)
        lineTo(horizRight, knotY + ribbonHalfGap)

        moveTo(knotX - 2f, knotY - 2f)
        cubicTo(knotX - 22f, knotY - 38f, knotX - 46f, knotY - 14f, knotX - 3f, knotY - 1f)
        moveTo(knotX - 4f, knotY - 4f)
        cubicTo(knotX - 19f, knotY - 30f, knotX - 37f, knotY - 13f, knotX - 5f, knotY - 3f)

        moveTo(knotX + 2f, knotY - 2f)
        cubicTo(knotX + 22f, knotY - 38f, knotX + 46f, knotY - 14f, knotX + 3f, knotY - 1f)
        moveTo(knotX + 4f, knotY - 4f)
        cubicTo(knotX + 19f, knotY - 30f, knotX + 37f, knotY - 13f, knotX + 5f, knotY - 3f)

        moveTo(knotX - 2f, knotY + 2f)
        quadTo(knotX - 14f, knotY + 18f, knotX - 24f, knotY + 30f)
        moveTo(knotX - 5f, knotY + 4f)
        quadTo(knotX - 16f, knotY + 19f, knotX - 27f, knotY + 27f)

        moveTo(knotX + 2f, knotY + 2f)
        quadTo(knotX + 14f, knotY + 18f, knotX + 24f, knotY + 30f)
        moveTo(knotX + 5f, knotY + 4f)
        quadTo(knotX + 16f, knotY + 19f, knotX + 27f, knotY + 27f)
    }

    nc.drawPath(ribbonPath, glowPaint)
    nc.drawPath(ribbonPath, ribbonPaint)
}

private fun fitTextSize(paint: Paint, text: String, maxWidth: Float, minSize: Float) {
    val measured = paint.measureText(text)
    if (measured > maxWidth && measured > 0f) {
        paint.textSize = (paint.textSize * (maxWidth / measured)).coerceAtLeast(minSize)
    }
}

private fun buildRoundedRectPath(x: Float, y: Float, width: Float, height: Float, radius: Float): Path {
    return Path().apply {
        addRoundRect(RectF(x, y, x + width, y + height), radius, radius, Path.Direction.CW)
    }
}

private fun buildTicketButtonPath(
    x: Float,
    y: Float,
    width: Float,
    height: Float,
    radius: Float,
    notchDepth: Float
): Path {
    val midY = y + height / 2f
    val notchHalfH = minOf(9f, height * 0.16f)

    return Path().apply {
        moveTo(x + radius, y)
        lineTo(x + width - radius, y)
        quadTo(x + width, y, x + width, y + radius)

        lineTo(x + width, midY - notchHalfH)
        lineTo(x + width - notchDepth, midY)
        lineTo(x + width, midY + notchHalfH)

        lineTo(x + width, y + height - radius)
        quadTo(x + width, y + height, x + width - radius, y + height)
        lineTo(x + radius, y + height)
        quadTo(x, y + height, x, y + height - radius)

        lineTo(x, midY + notchHalfH)
        lineTo(x + notchDepth, midY)
        lineTo(x, midY - notchHalfH)

        lineTo(x, y + radius)
        quadTo(x, y, x + radius, y)
        close()
    }
}
