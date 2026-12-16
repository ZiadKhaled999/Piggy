package com.oryno.piggy_ledger.ui.photoeditor

import androidx.annotation.StringRes
import androidx.compose.ui.geometry.Offset
import com.oryno.piggy_ledger.R
import kotlin.math.max

/**
 * All 11 aspect ratio presets matching the modern photo editor design,
 * hosted inside a bottom sheet menu.
 */
enum class CropAspectPreset(
    @param:StringRes val labelRes: Int,
    val widthRatio: Float,
    val heightRatio: Float
) {
    FREEFORM(R.string.ratio_freeform, -1f, -1f),
    ORIGINAL(R.string.ratio_original, 0f, 0f),
    SQUARE(R.string.ratio_square, 1f, 1f),
    RATIO_5_4(R.string.ratio_5_4, 5f, 4f),
    RATIO_4_3(R.string.ratio_4_3, 4f, 3f),
    RATIO_3_2(R.string.ratio_3_2, 3f, 2f),
    RATIO_16_9(R.string.ratio_16_9, 16f, 9f),
    RATIO_4_5(R.string.ratio_4_5, 4f, 5f),
    RATIO_3_4(R.string.ratio_3_4, 3f, 4f),
    RATIO_2_3(R.string.ratio_2_3, 2f, 3f),
    RATIO_9_16(R.string.ratio_9_16, 9f, 16f);

    fun resolveRatio(originalAspectRatio: Float): Float? = when (this) {
        FREEFORM -> null
        ORIGINAL -> originalAspectRatio.takeIf { it > 0.05f } ?: 1f
        else -> widthRatio / heightRatio
    }
}

enum class EditorTool(@param:StringRes val labelRes: Int) {
    CROP(R.string.photo_tool_crop),
    STRAIGHTEN(R.string.photo_tool_straighten),
    ROTATE(R.string.photo_tool_rotate),
    PERSPECTIVE(R.string.photo_tool_perspective),
    MIRROR(R.string.photo_tool_mirror)
}

enum class EditorSubMode {
    MAIN_CROP,
    STRAIGHTEN_FRAMING,
    PERSPECTIVE_QUAD
}

data class CropBoxRect(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 0f,
    val bottom: Float = 0f
) {
    val width: Float get() = max(12f, right - left)
    val height: Float get() = max(12f, bottom - top)
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f
}

/**
 * Normalized [0f..1f] quad corners in working bitmap space:
 * topLeft, topRight, bottomRight, bottomLeft.
 */
data class PerspectiveQuad(
    val topLeft: Offset = Offset(0f, 0f),
    val topRight: Offset = Offset(1f, 0f),
    val bottomRight: Offset = Offset(1f, 1f),
    val bottomLeft: Offset = Offset(0f, 1f)
) {
    val isIdentity: Boolean
        get() = topLeft == Offset(0f, 0f) &&
            topRight == Offset(1f, 0f) &&
            bottomRight == Offset(1f, 1f) &&
            bottomLeft == Offset(0f, 1f)

    fun cornerAt(index: Int): Offset = when (index) {
        0 -> topLeft
        1 -> topRight
        2 -> bottomRight
        else -> bottomLeft
    }

    fun withCorner(index: Int, value: Offset): PerspectiveQuad = when (index) {
        0 -> copy(topLeft = value)
        1 -> copy(topRight = value)
        2 -> copy(bottomRight = value)
        else -> copy(bottomLeft = value)
    }

    companion object {
        val Identity = PerspectiveQuad()
    }
}

data class PhotoEditorSnapshot(
    val quarterTurns: Int,
    val straightenDegrees: Float,
    val isMirrored: Boolean,
    val userScale: Float,
    val userPan: Offset,
    val aspectPreset: CropAspectPreset,
    val showCircleGuide: Boolean,
    val cropBox: CropBoxRect,
    val committedPerspectiveQuad: PerspectiveQuad
)
