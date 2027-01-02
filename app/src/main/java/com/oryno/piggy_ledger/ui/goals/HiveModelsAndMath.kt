package com.oryno.piggy_ledger.ui.goals

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import com.oryno.piggy_ledger.data.Goal
import com.oryno.piggy_ledger.data.Transaction
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

data class HiveGradientStop(
    val stop: Float,
    val color: Color
)

data class HiveNode(
    val goalId: String,
    val title: String,
    val savedAmount: Double,
    val targetCap: Double?,
    val isOpenSavings: Boolean,
    val currencyCode: String,
    val subtitle: String,
    val maskedSubtitle: String,
    val targetProgressRatio: Float,
    val completed: Boolean,
    val isTargetCompleted: Boolean = false,
    val radiusScale: Float,
    val gradient: List<HiveGradientStop>,
    val subColor: Color
)

data class HiveColumn(
    val colIndex: Int,
    val staggerDown: Boolean,
    val hexes: List<HiveNode>
)

data class HivePhysicsState(
    var visualProgress: Float = 0f,
    var prevEdgeVis: Float = 1f,
    var wobbleAmp: Float = 0f,
    var wobblePhase: Float = 0f
)

data class RenderedHexHitbox(
    val node: HiveNode,
    val centerX: Float,
    val centerY: Float,
    val radius: Float
)

data class HiveLayoutMetrics(
    val effectiveW: Float,
    val baseRadius: Float,
    val colSpacing: Float,
    val rowSpacing: Float,
    val baseAnchorX: Float,
    val topAnchorY: Float
)

private data class HivePaletteSeed(
    val gradient: List<HiveGradientStop>,
    val subColor: Color
)

private val CuratedPalettes = listOf(
    // Warm Amber Gold (Desert Journey hero)
    HivePaletteSeed(
        gradient = listOf(
            HiveGradientStop(0f, Color(0xFFFFD778)),
            HiveGradientStop(1f, Color(0xFFFFB13B))
        ),
        subColor = Color(0xFF7D663E)
    ),
    // Soft Coral Peach (New Laptop)
    HivePaletteSeed(
        gradient = listOf(
            HiveGradientStop(0f, Color(0xFFFFCEB8)),
            HiveGradientStop(1f, Color(0xFFFFB699))
        ),
        subColor = Color(0xFF8A6758)
    ),
    // Aqua Mint Lime (Book Collection)
    HivePaletteSeed(
        gradient = listOf(
            HiveGradientStop(0f, Color(0xFFA3E4F8)),
            HiveGradientStop(0.5f, Color(0xFFA6EAB6)),
            HiveGradientStop(1f, Color(0xFFC9F08A))
        ),
        subColor = Color(0xFF567862)
    ),
    // Warm Cream Amber
    HivePaletteSeed(
        gradient = listOf(
            HiveGradientStop(0f, Color(0xFFFFD675)),
            HiveGradientStop(1f, Color(0xFFF3E5CE))
        ),
        subColor = Color(0xFF8B795E)
    ),
    // Blush Rose
    HivePaletteSeed(
        gradient = listOf(
            HiveGradientStop(0f, Color(0xFFFAD0DE)),
            HiveGradientStop(1f, Color(0xFFF39EB8))
        ),
        subColor = Color(0xFF7B485A)
    ),
    // Seafoam Teal
    HivePaletteSeed(
        gradient = listOf(
            HiveGradientStop(0f, Color(0xFFA9EFE0)),
            HiveGradientStop(1f, Color(0xFF7EDBCB))
        ),
        subColor = Color(0xFF3C6E63)
    )
)

private val NeutralEmptyPalette = HivePaletteSeed(
    gradient = listOf(
        HiveGradientStop(0f, Color(0xFFEAE9E6)),
        HiveGradientStop(1f, Color(0xFFE3E2DF))
    ),
    subColor = Color(0xFF7E7D7A)
)

private val CompletedHivePalette = HivePaletteSeed(
    gradient = listOf(
        HiveGradientStop(0f, Color(0xFFC6ECFA)),
        HiveGradientStop(0.5f, Color(0xFFD3F3DA)),
        HiveGradientStop(1f, Color(0xFFE3F5BC))
    ),
    subColor = Color(0xFF059E63)
)

fun formatAmountShort(amount: Double): String {
    val formatter = NumberFormat.getNumberInstance(Locale.US).apply {
        maximumFractionDigits = 0
        isGroupingUsed = true
    }
    return formatter.format(amount)
}

fun generateAutoHivePalette(goal: Goal, savedAmount: Double, index: Int): Pair<List<HiveGradientStop>, Color> {
    if (savedAmount <= 0.0 && index > 1) {
        return NeutralEmptyPalette.gradient to NeutralEmptyPalette.subColor
    }
    if (index < CuratedPalettes.size) {
        val curated = CuratedPalettes[index]
        return curated.gradient to curated.subColor
    }
    var hash = index
    for (ch in goal.name) {
        hash = hash * 31 + ch.code
    }
    val positiveHash = hash and 0x7FFFFFFF
    val palette = CuratedPalettes[positiveHash % CuratedPalettes.size]
    return palette.gradient to palette.subColor
}

fun resolveGoalHivePalette(
    title: String,
    savedAmount: Double,
    isTargetCompleted: Boolean,
    index: Int
): Pair<List<HiveGradientStop>, Color> {
    if (isTargetCompleted) {
        return CompletedHivePalette.gradient to CompletedHivePalette.subColor
    }
    if (savedAmount <= 0.0 && index > 1) {
        return NeutralEmptyPalette.gradient to NeutralEmptyPalette.subColor
    }
    if (index < CuratedPalettes.size) {
        val curated = CuratedPalettes[index]
        return curated.gradient to curated.subColor
    }
    var hash = index
    for (ch in title) {
        hash = hash * 31 + ch.code
    }
    val positiveHash = hash and 0x7FFFFFFF
    val palette = CuratedPalettes[positiveHash % CuratedPalettes.size]
    return palette.gradient to palette.subColor
}

/**
 * Maps user goals into balanced staggered honeycomb columns:
 * Visible center starts at colIndex 0 and colIndex 1, then expands outward (+2, -1, +3, -2...)
 * and adds 3rd+ rows vertically if needed.
 */
fun distributeGoalsIntoHoneycomb(
    goals: List<Goal>,
    allTransactions: List<Transaction>,
    appCurrency: String,
    openSavingsLabel: String,
    completedDoneLabel: String = "100% DONE"
): List<HiveColumn> {
    if (goals.isEmpty()) return emptyList()

    val savedByGoal = allTransactions
        .groupBy { it.goalId }
        .mapValues { entry -> entry.value.sumOf { it.amount } }

    // Order column slots so primary screen (col 0 & col 1) fills first cleanly
    val slotOrder = listOf(0, 0, 1, 1, 2, 2, -1, -1, 3, 3, -2, -2)
    val buckets = linkedMapOf<Int, MutableList<HiveNode>>()

    data class PreparedGoal(
        val goal: Goal,
        val saved: Double,
        val isOpen: Boolean,
        val pct: Int,
        val progressRatio: Float,
        val isTargetCompleted: Boolean
    )

    val prepared = goals.map { goal ->
        val saved = savedByGoal[goal.id] ?: 0.0
        val isOpen = goal.targetAmount <= 0.0
        val pct = if (!isOpen && goal.targetAmount > 0.0) {
            ((saved / goal.targetAmount) * 100.0).toInt().coerceIn(0, 999)
        } else {
            100
        }
        val progressRatio = if (!isOpen && goal.targetAmount > 0.0) {
            (saved / goal.targetAmount).toFloat().coerceIn(0f, 1f)
        } else {
            if (saved > 0.0) 1f else 0f
        }
        val isTargetCompleted = !isOpen && goal.targetAmount > 0.0 && saved >= goal.targetAmount
        PreparedGoal(
            goal = goal,
            saved = saved,
            isOpen = isOpen,
            pct = pct,
            progressRatio = progressRatio,
            isTargetCompleted = isTargetCompleted
        )
    }

    val (completedGoals, uncompletedGoals) = prepared.partition { it.isTargetCompleted }

    fun buildHiveNode(item: PreparedGoal, paletteIndex: Int): HiveNode {
        val goal = item.goal
        val targetCap = if (item.isOpen) null else goal.targetAmount
        val completed = item.isTargetCompleted || (item.isOpen && item.saved > 0.0)
        val (gradient, subColor) = if (item.isTargetCompleted) {
            CompletedHivePalette.gradient to CompletedHivePalette.subColor
        } else {
            generateAutoHivePalette(goal, item.saved, paletteIndex)
        }
        val radiusScale = when {
            !item.isTargetCompleted && paletteIndex == 0 -> 1.05f
            item.saved <= 0.0 && paletteIndex > 1 -> 0.88f
            paletteIndex % 2 == 1 -> 0.98f
            else -> 0.96f
        }
        val subtitle = when {
            item.isTargetCompleted -> completedDoneLabel
            item.isOpen -> openSavingsLabel
            else -> "${item.pct}% • $appCurrency ${formatAmountShort(goal.targetAmount)}"
        }
        val maskedSubtitle = when {
            item.isTargetCompleted -> completedDoneLabel
            item.isOpen -> openSavingsLabel
            else -> "••% • $appCurrency ••••"
        }
        return HiveNode(
            goalId = goal.id,
            title = goal.name,
            savedAmount = item.saved,
            targetCap = targetCap,
            isOpenSavings = item.isOpen,
            currencyCode = appCurrency,
            subtitle = subtitle,
            maskedSubtitle = maskedSubtitle,
            targetProgressRatio = item.progressRatio,
            completed = completed,
            isTargetCompleted = item.isTargetCompleted,
            radiusScale = radiusScale,
            gradient = gradient,
            subColor = subColor
        )
    }

    // 1. Place uncompleted goals first so they dominate the primary visible area (col 0, col 1, ...)
    uncompletedGoals.forEachIndexed { index, item ->
        val colIdx = if (index < slotOrder.size) {
            slotOrder[index]
        } else {
            val cycle = listOf(0, 1, 2, -1, 3, -2)
            cycle[(index - slotOrder.size) % cycle.size]
        }
        buckets.getOrPut(colIdx) { mutableListOf() }.add(buildHiveNode(item, index))
    }

    // 2. Gather all completed goals next to each other in one contiguous cluster on the right
    val completedStartCol = (buckets.keys.maxOrNull() ?: -1) + 1
    completedGoals.forEachIndexed { cIdx, item ->
        val colIdx = completedStartCol + (cIdx / 2)
        buckets.getOrPut(colIdx) { mutableListOf() }.add(buildHiveNode(item, cIdx))
    }

    return buckets.entries
        .sortedBy { it.key }
        .map { (colIdx, list) ->
            val staggerDown = (colIdx and 1) != 0
            HiveColumn(
                colIndex = colIdx,
                staggerDown = staggerDown,
                hexes = list
            )
        }
}

fun buildRoundedHexagonPath(
    cx: Float,
    cy: Float,
    radius: Float,
    cornerRadius: Float
): Path {
    val vertices = Array(6) { i ->
        val angle = (PI / 3.0) * i
        Offset(
            x = cx + (radius * cos(angle)).toFloat(),
            y = cy + (radius * sin(angle)).toFloat()
        )
    }

    val path = Path()
    for (i in 0 until 6) {
        val prev = vertices[(i + 5) % 6]
        val curr = vertices[i]
        val next = vertices[(i + 1) % 6]

        val v1x = prev.x - curr.x
        val v1y = prev.y - curr.y
        val len1 = hypot(v1x, v1y).coerceAtLeast(0.001f)

        val v2x = next.x - curr.x
        val v2y = next.y - curr.y
        val len2 = hypot(v2x, v2y).coerceAtLeast(0.001f)

        val cr = min(cornerRadius, min(len1 * 0.35f, len2 * 0.35f))

        val p1x = curr.x + (v1x / len1) * cr
        val p1y = curr.y + (v1y / len1) * cr

        val p2x = curr.x + (v2x / len2) * cr
        val p2y = curr.y + (v2y / len2) * cr

        if (i == 0) {
            path.moveTo(p1x, p1y)
        } else {
            path.lineTo(p1x, p1y)
        }
        path.quadraticTo(curr.x, curr.y, p2x, p2y)
    }
    path.close()
    return path
}

fun buildHexBorderProgressPath(
    cx: Float,
    cy: Float,
    radius: Float,
    cornerRadius: Float,
    progressRatio: Float
): Path? {
    val ratio = progressRatio.coerceIn(0f, 1f)
    if (ratio <= 0.002f) return null

    val vertices = Array(6) { i ->
        val angle = (PI / 3.0) * i
        Offset(
            x = cx + (radius * cos(angle)).toFloat(),
            y = cy + (radius * sin(angle)).toFloat()
        )
    }

    val sampled = ArrayList<Offset>(66)
    val stepsPerCorner = 10
    for (i in 0 until 6) {
        val prev = vertices[(i + 5) % 6]
        val curr = vertices[i]
        val next = vertices[(i + 1) % 6]

        val v1x = prev.x - curr.x
        val v1y = prev.y - curr.y
        val len1 = hypot(v1x, v1y).coerceAtLeast(0.001f)

        val v2x = next.x - curr.x
        val v2y = next.y - curr.y
        val len2 = hypot(v2x, v2y).coerceAtLeast(0.001f)

        val cr = min(cornerRadius, min(len1 * 0.35f, len2 * 0.35f))
        val p1x = curr.x + (v1x / len1) * cr
        val p1y = curr.y + (v1y / len1) * cr
        val p2x = curr.x + (v2x / len2) * cr
        val p2y = curr.y + (v2y / len2) * cr

        for (s in 0..stepsPerCorner) {
            val t = s.toFloat() / stepsPerCorner
            val omt = 1f - t
            sampled.add(
                Offset(
                    x = omt * omt * p1x + 2f * omt * t * curr.x + t * t * p2x,
                    y = omt * omt * p1y + 2f * omt * t * curr.y + t * t * p2y
                )
            )
        }
    }

    var totalLen = 0f
    for (i in 1..sampled.size) {
        val a = sampled[i - 1]
        val b = sampled[i % sampled.size]
        totalLen += hypot(b.x - a.x, b.y - a.y)
    }

    val startIdx = (sampled.size * 0.75f).toInt()
    val targetLen = totalLen * ratio

    val path = Path()
    var walked = 0f
    val firstPt = sampled[startIdx % sampled.size]
    path.moveTo(firstPt.x, firstPt.y)

    for (k in 1..sampled.size) {
        val ptA = sampled[(startIdx + k - 1) % sampled.size]
        val ptB = sampled[(startIdx + k) % sampled.size]
        val seg = hypot(ptB.x - ptA.x, ptB.y - ptA.y)

        if (walked + seg >= targetLen) {
            val rem = (targetLen - walked).coerceAtLeast(0f)
            val frac = if (seg > 0f) rem / seg else 0f
            path.lineTo(
                ptA.x + (ptB.x - ptA.x) * frac,
                ptA.y + (ptB.y - ptA.y) * frac
            )
            break
        }
        path.lineTo(ptB.x, ptB.y)
        walked += seg
    }

    return path
}
