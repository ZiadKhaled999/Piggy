@file:OptIn(ExperimentalMaterial3Api::class)

package com.oryno.piggy_ledger.ui.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.ai.UiBlock
import com.oryno.piggy_ledger.analytics.piggyReplayMask
import com.oryno.piggy_ledger.data.AccountType
import com.oryno.piggy_ledger.ui.BrandLogo
import com.oryno.piggy_ledger.ui.goals.buildHexBorderProgressPath
import com.oryno.piggy_ledger.ui.goals.buildRoundedHexagonPath
import com.oryno.piggy_ledger.ui.goals.formatAmountShort
import com.oryno.piggy_ledger.ui.goals.resolveGoalHivePalette
import com.oryno.piggy_ledger.ui.loans.ProfileAvatarCircle
import kotlin.math.roundToInt

private val ChatCardBg = Color(0xFFFFFFFF)
private val ChatCardBorder = Color(0xFFE6E2DC)
private val ChatSubCardBg = Color(0xFFFAF9F6)
private val ChatInkPrimary = Color(0xFF1F1E1C)
private val ChatInkSecondary = Color(0xFF6B6862)
private val LoanCoral = Color(0xFFF44356)
private val LoanInk = Color(0xFF111827)
private val SettledEmerald = Color(0xFF059E63)
private val HiveProgressPink = Color(0xFFF13B5D)
private val HiveBaseTrack = Color(0x14141414)
private val HiveCompletedEmerald = Color(0xFF05A66B)

/**
 * Loans & Payoffs Contacts Card in AI Chat.
 * Tapping any person opens a rich ModalBottomSheet with all details and loan logs.
 */
@Composable
fun LoanContactsCard(block: UiBlock.LoanContactsBlock) {
    if (block.contacts.isEmpty()) return

    var activeFilter by remember(block) {
        mutableStateOf(block.initialFilter.ifBlank { "ALL" })
    }
    var selectedContact by remember(block) {
        mutableStateOf<UiBlock.LoanContactsBlock.LoanContactItem?>(null)
    }

    val hasIOwe = remember(block.contacts) { block.contacts.any { it.direction == "I_OWE" } }
    val hasOwesMe = remember(block.contacts) { block.contacts.any { it.direction == "OWED_TO_ME" } }
    val showFilterChips = block.contacts.size > 1 && (hasIOwe && hasOwesMe)

    val visibleContacts = remember(block.contacts, activeFilter) {
        when (activeFilter) {
            "I_OWE" -> block.contacts.filter { it.direction == "I_OWE" }
            "OWED_TO_ME" -> block.contacts.filter { it.direction == "OWED_TO_ME" }
            else -> block.contacts
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ChatCardBg,
        border = BorderStroke(1.dp, ChatCardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .testTag("ai_loan_contacts_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = block.title.ifBlank { stringResource(R.string.ai_loans_people_title) },
                    color = ChatInkPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    color = Color(0xFFF6F4F0),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, ChatCardBorder)
                ) {
                    Text(
                        text = "${visibleContacts.size}",
                        color = ChatInkSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }

            if (showFilterChips) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val filters = listOf(
                        "ALL" to stringResource(R.string.ai_loans_filter_all),
                        "I_OWE" to stringResource(R.string.ai_loans_filter_i_owe),
                        "OWED_TO_ME" to stringResource(R.string.ai_loans_filter_owed_to_me)
                    )
                    filters.forEach { (key, label) ->
                        val isSelected = activeFilter == key
                        val chipBg = when {
                            !isSelected -> Color(0xFFF6F4F0)
                            key == "OWED_TO_ME" -> LoanCoral
                            else -> LoanInk
                        }
                        Surface(
                            onClick = { activeFilter = key },
                            shape = RoundedCornerShape(999.dp),
                            color = chipBg,
                            border = if (isSelected) null else BorderStroke(1.dp, ChatCardBorder),
                            modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = label,
                                    color = if (isSelected) Color.White else ChatInkSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (visibleContacts.isEmpty()) {
                Text(
                    text = stringResource(R.string.ai_loans_none_in_filter),
                    color = ChatInkSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    visibleContacts.forEachIndexed { idx, contact ->
                        val isOwedToMe = contact.direction == "OWED_TO_ME"
                        val silhouetteColor = if (isOwedToMe) LoanCoral else LoanInk

                        val badgeText = when {
                            contact.allPaid -> stringResource(R.string.ai_loans_settled)
                            isOwedToMe -> stringResource(R.string.ai_loans_filter_owed_to_me)
                            else -> stringResource(R.string.ai_loans_filter_i_owe)
                        }
                        val badgeColor = when {
                            contact.allPaid -> SettledEmerald
                            isOwedToMe -> LoanCoral
                            else -> LoanInk
                        }
                        val badgeBg = badgeColor.copy(alpha = 0.1f)
                        val countLabel = if (contact.logsCount == 1) {
                            stringResource(R.string.ai_loans_one_record)
                        } else {
                            stringResource(R.string.ai_loans_records_count, contact.logsCount)
                        }

                        Surface(
                            onClick = { selectedContact = contact },
                            shape = RoundedCornerShape(14.dp),
                            color = ChatSubCardBg,
                            border = BorderStroke(1.dp, ChatCardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("ai_loan_contact_row_$idx")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.testTag("ai_loan_avatar_$idx")) {
                                    ProfileAvatarCircle(
                                        tintColor = silhouetteColor,
                                        isAllPaid = contact.allPaid,
                                        size = 50.dp,
                                        silhouetteSize = 36.dp
                                    )
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = contact.name.ifBlank { stringResource(R.string.detail_label_person) },
                                        color = LoanInk.copy(alpha = if (contact.allPaid) 0.65f else 1f),
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        textDecoration = if (contact.allPaid) TextDecoration.LineThrough else null,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.piggyReplayMask(contact.name.isNotBlank())
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            color = badgeBg,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = badgeText,
                                                color = badgeColor,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        Text(
                                            text = countLabel,
                                            color = ChatInkSecondary,
                                            fontSize = 11.5.sp,
                                            maxLines = 1
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = if (contact.allPaid) {
                                            stringResource(R.string.ai_loans_settled)
                                        } else {
                                            contact.remainingAmount
                                        },
                                        color = badgeColor,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        modifier = Modifier.piggyReplayMask(!contact.allPaid)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = stringResource(R.string.ai_loans_person_avatar_desc, contact.name),
                                        tint = ChatInkSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedContact?.let { contact ->
        LoanContactDetailSheet(
            contact = contact,
            onDismiss = { selectedContact = null }
        )
    }
}

@Composable
private fun LoanContactDetailSheet(
    contact: UiBlock.LoanContactsBlock.LoanContactItem,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isOwedToMe = contact.direction == "OWED_TO_ME"
    val accentColor = when {
        contact.allPaid -> SettledEmerald
        isOwedToMe -> LoanCoral
        else -> LoanInk
    }
    val dirLabel = when {
        contact.allPaid -> stringResource(R.string.ai_loans_settled)
        isOwedToMe -> stringResource(R.string.ai_loans_filter_owed_to_me)
        else -> stringResource(R.string.ai_loans_filter_i_owe)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("ai_loan_detail_sheet")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    ProfileAvatarCircle(
                        tintColor = if (isOwedToMe) LoanCoral else LoanInk,
                        isAllPaid = contact.allPaid,
                        size = 58.dp,
                        silhouetteSize = 42.dp
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(
                            text = contact.name.ifBlank { stringResource(R.string.detail_label_person) },
                            color = LoanInk,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.piggyReplayMask(contact.name.isNotBlank())
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Surface(
                            color = accentColor.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = dirLabel,
                                color = accentColor,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.close),
                        tint = ChatInkSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    label = stringResource(R.string.ai_goals_remaining_label),
                    value = if (contact.allPaid) stringResource(R.string.ai_loans_settled) else contact.remainingAmount,
                    valueColor = accentColor,
                    maskValue = !contact.allPaid,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = if (contact.logsCount == 1) stringResource(R.string.ai_loans_one_record) else stringResource(R.string.ai_loans_records_count, contact.logsCount),
                    value = contact.principalAmount,
                    valueColor = LoanInk,
                    maskValue = true,
                    modifier = Modifier.weight(1f)
                )
            }

            if (contact.entries.isNotEmpty()) {
                Spacer(modifier = Modifier.height(18.dp))
                HorizontalDivider(color = ChatCardBorder)
                Spacer(modifier = Modifier.height(14.dp))

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    contact.entries.forEach { entry ->
                        val entryColor = when {
                            entry.isPaidOff -> SettledEmerald
                            entry.isOwedToMe -> LoanCoral
                            else -> LoanInk
                        }
                        val entryDirLabel = when {
                            entry.isPaidOff -> stringResource(R.string.ai_loans_settled)
                            entry.isOwedToMe -> stringResource(R.string.ai_loans_filter_owed_to_me)
                            else -> stringResource(R.string.ai_loans_filter_i_owe)
                        }

                        Surface(
                            color = ChatSubCardBg,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, ChatCardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = entryDirLabel,
                                        color = entryColor,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (entry.isPaidOff) stringResource(R.string.ai_loans_settled) else entry.remaining,
                                        color = entryColor,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.piggyReplayMask(!entry.isPaidOff)
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.ai_loans_principal_paid, entry.principal, entry.paid),
                                    color = ChatInkSecondary,
                                    fontSize = 12.sp,
                                    modifier = Modifier.piggyReplayMask()
                                )
                                if (entry.dateLabel.isNotBlank() || entry.note.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(3.dp))
                                    val metaLine = listOf(entry.dateLabel, entry.note)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" · ")
                                    Text(
                                        text = metaLine,
                                        color = ChatInkPrimary.copy(alpha = 0.78f),
                                        fontSize = 12.sp,
                                        modifier = Modifier.piggyReplayMask(entry.note.isNotBlank())
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Exact Hexagon Hive renderer matching HabitHiveCanvas visuals (gradient fills,
 * rounded hexagon corners, pink outer progress arc, and completed emerald check).
 */
@Composable
fun HexagonHiveGlyph(
    item: UiBlock.GoalHivesBlock.GoalHiveItem,
    size: Dp,
    showDetailsInside: Boolean = false
) {
    val (gradientStops, subColor) = remember(item.goalId, item.savedAmount, item.isCompleted, item.paletteIndex) {
        resolveGoalHivePalette(
            title = item.title,
            savedAmount = item.savedAmount,
            isTargetCompleted = item.isCompleted,
            index = item.paletteIndex
        )
    }

    val pctText = "${(item.progressRatio * 100f).roundToInt()}%"

    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val cx = w * 0.5f
            val cy = h * 0.5f
            val r = minOf(w, h) * 0.44f
            val cornerR = r * 0.25f

            val hexPath = buildRoundedHexagonPath(cx, cy, r, cornerR)
            val brushStops = gradientStops.map { it.stop to it.color }.toTypedArray()

            clipPath(hexPath) {
                drawRect(
                    brush = Brush.linearGradient(
                        colorStops = brushStops,
                        start = Offset(cx - r * 0.85f, cy - r * 0.85f),
                        end = Offset(cx + r * 0.85f, cy + r * 0.85f)
                    )
                )
            }

            // Subtle base border track
            drawPath(
                path = hexPath,
                color = HiveBaseTrack,
                style = Stroke(width = if (showDetailsInside) 2.5.dp.toPx() else 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // Active progress border arc matching HabitHiveCanvas
            if (item.progressRatio > 0.002f) {
                val progressPath = buildHexBorderProgressPath(
                    cx = cx,
                    cy = cy,
                    radius = r,
                    cornerRadius = cornerR,
                    progressRatio = item.progressRatio
                )
                if (progressPath != null) {
                    drawPath(
                        path = progressPath,
                        color = if (item.isCompleted) HiveCompletedEmerald else HiveProgressPink,
                        style = Stroke(
                            width = if (showDetailsInside) 3.4.dp.toPx() else 2.5.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }
            }
        }

        if (item.isCompleted) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(if (showDetailsInside) 40.dp else 26.dp)
                        .background(HiveCompletedEmerald, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = stringResource(R.string.ai_goals_completed_badge),
                        tint = Color.White,
                        modifier = Modifier.size(if (showDetailsInside) 22.dp else 15.dp)
                    )
                }
                if (showDetailsInside) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.ai_goals_completed_badge),
                        color = HiveCompletedEmerald,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 6.dp)
            ) {
                Text(
                    text = if (showDetailsInside) formatAmountShort(item.savedAmount) else pctText,
                    color = LoanInk,
                    fontSize = if (showDetailsInside) 20.sp else 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    modifier = Modifier.piggyReplayMask(showDetailsInside)
                )
                if (showDetailsInside) {
                    Text(
                        text = item.currencyCode,
                        color = subColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/**
 * Goals Hives Card: renders every goal hive using the exact MyGoals hexagon design
 * with its brief displayed beside it. Tapping any hive opens a detail ModalBottomSheet.
 */
@Composable
fun GoalHivesCard(block: UiBlock.GoalHivesBlock) {
    if (block.goals.isEmpty()) return

    var selectedGoal by remember(block) {
        mutableStateOf<UiBlock.GoalHivesBlock.GoalHiveItem?>(null)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ChatCardBg,
        border = BorderStroke(1.dp, ChatCardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .testTag("ai_goal_hives_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = block.title.ifBlank { stringResource(R.string.ai_goals_hives_title) },
                    color = ChatInkPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    color = Color(0xFFF6F4F0),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, ChatCardBorder)
                ) {
                    Text(
                        text = "${block.goals.size}",
                        color = ChatInkSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                block.goals.forEachIndexed { idx, item ->
                    val pct = (item.progressRatio * 100f).roundToInt()
                    Surface(
                        onClick = { selectedGoal = item },
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFFF9F8F5),
                        border = BorderStroke(1.dp, ChatCardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("ai_goal_hive_row_$idx")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HexagonHiveGlyph(
                                item = item,
                                size = 68.dp,
                                showDetailsInside = false
                            )

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = item.title,
                                        color = ChatInkPrimary,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Surface(
                                        color = if (item.isCompleted) {
                                            HiveCompletedEmerald.copy(alpha = 0.12f)
                                        } else {
                                            HiveProgressPink.copy(alpha = 0.10f)
                                        },
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = when {
                                                item.isCompleted -> stringResource(R.string.ai_goals_completed_badge)
                                                item.isOpenSavings -> stringResource(R.string.open_savings)
                                                else -> "$pct%"
                                            },
                                            color = if (item.isCompleted) HiveCompletedEmerald else HiveProgressPink,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                Text(
                                    text = item.brief,
                                    color = ChatInkSecondary,
                                    fontSize = 12.5.sp,
                                    lineHeight = 17.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.piggyReplayMask()
                                )
                            }

                            Spacer(modifier = Modifier.width(6.dp))

                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = item.title,
                                tint = ChatInkSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    selectedGoal?.let { goal ->
        GoalHiveDetailSheet(
            item = goal,
            onDismiss = { selectedGoal = null }
        )
    }
}

@Composable
private fun GoalHiveDetailSheet(
    item: UiBlock.GoalHivesBlock.GoalHiveItem,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFFF6F5F1),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("ai_goal_detail_sheet"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = item.title,
                    color = LoanInk,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(end = 44.dp)
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.close),
                        tint = ChatInkSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            HexagonHiveGlyph(
                item = item,
                size = 136.dp,
                showDetailsInside = true
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = item.brief,
                color = ChatInkSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier.piggyReplayMask()
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    label = stringResource(R.string.ai_goals_saved_label),
                    value = "${formatAmountShort(item.savedAmount)} ${item.currencyCode}",
                    valueColor = LoanInk,
                    maskValue = true,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = stringResource(R.string.ai_goals_target_label),
                    value = if (item.isOpenSavings) stringResource(R.string.open_savings) else "${formatAmountShort(item.targetAmount)} ${item.currencyCode}",
                    valueColor = LoanInk,
                    maskValue = !item.isOpenSavings,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    label = stringResource(R.string.ai_goals_remaining_label),
                    value = item.remainingText,
                    valueColor = if (item.isCompleted) HiveCompletedEmerald else HiveProgressPink,
                    maskValue = true,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = stringResource(R.string.ai_goals_deposits_label),
                    value = "${item.depositsCount}",
                    valueColor = LoanInk,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = stringResource(R.string.ai_goals_recent_deposits),
                color = ChatInkPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            if (item.contributions.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, ChatCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.ai_goals_no_deposits),
                        color = ChatInkSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item.contributions.forEach { dep ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, ChatCardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = dep.note.ifBlank { dep.dateLabel },
                                        color = ChatInkPrimary,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.piggyReplayMask(dep.note.isNotBlank())
                                    )
                                    if (dep.note.isNotBlank() && dep.dateLabel.isNotBlank()) {
                                        Text(
                                            text = dep.dateLabel,
                                            color = ChatInkSecondary,
                                            fontSize = 11.5.sp
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "+${dep.amount}",
                                    color = HiveCompletedEmerald,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.piggyReplayMask()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Most-Used Accounts Leaderboard reusing BrandLogo from Accounts & Insights.
 * Tapping any account row opens a ModalBottomSheet with full breakdown details.
 */
@Composable
fun AccountLeaderboardCard(block: UiBlock.AccountLeaderboardBlock) {
    if (block.accounts.isEmpty()) return

    var selectedAccount by remember(block) {
        mutableStateOf<UiBlock.AccountLeaderboardBlock.AccountRankItem?>(null)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ChatCardBg,
        border = BorderStroke(1.dp, ChatCardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .testTag("ai_accounts_leaderboard_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = block.title.ifBlank { stringResource(R.string.ai_accounts_leaderboard_title) },
                color = ChatInkPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            if (block.subtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = block.subtitle,
                    color = ChatInkSecondary,
                    fontSize = 11.5.sp
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                block.accounts.forEachIndexed { idx, acc ->
                    val accColor = parseSafeColor(acc.iconColorHex, LoanInk)
                    val accType = runCatching { AccountType.valueOf(acc.accountType) }
                        .getOrDefault(AccountType.CASH)
                    val rankTint = when (acc.rank) {
                        1 -> Color(0xFFF59E0B)
                        2 -> Color(0xFF64748B)
                        3 -> Color(0xFFB45309)
                        else -> ChatInkSecondary
                    }

                    Surface(
                        onClick = { selectedAccount = acc },
                        shape = RoundedCornerShape(14.dp),
                        color = ChatSubCardBg,
                        border = BorderStroke(1.dp, ChatCardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("ai_account_rank_row_$idx")
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = rankTint.copy(alpha = 0.14f),
                                    shape = CircleShape,
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "#${acc.rank}",
                                            color = rankTint,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                ) {
                                    BrandLogo(
                                        provider = acc.provider ?: acc.name,
                                        accountType = accType,
                                        iconColorHex = acc.iconColorHex,
                                        logoUrl = acc.logoUrl,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }

                                Spacer(modifier = Modifier.width(10.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = acc.name,
                                        color = ChatInkPrimary,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.piggyReplayMask()
                                    )
                                    Text(
                                        text = stringResource(
                                            R.string.ai_accounts_tx_share,
                                            acc.txCount,
                                            acc.usageSharePct.roundToInt()
                                        ),
                                        color = ChatInkSecondary,
                                        fontSize = 11.5.sp,
                                        maxLines = 1
                                    )
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = acc.currentBalanceFormatted,
                                        color = ChatInkPrimary,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        modifier = Modifier.piggyReplayMask()
                                    )
                                    Text(
                                        text = acc.totalSpentFormatted,
                                        color = ChatInkSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        modifier = Modifier.piggyReplayMask()
                                    )
                                }

                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = acc.name,
                                    tint = ChatInkSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { (acc.usageSharePct / 100f).coerceIn(0.03f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = accColor,
                                trackColor = Color(0xFFECECF0)
                            )
                        }
                    }
                }
            }
        }
    }

    selectedAccount?.let { acc ->
        AccountRankDetailSheet(
            item = acc,
            onDismiss = { selectedAccount = null }
        )
    }
}

@Composable
private fun AccountRankDetailSheet(
    item: UiBlock.AccountLeaderboardBlock.AccountRankItem,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val accType = runCatching { AccountType.valueOf(item.accountType) }
        .getOrDefault(AccountType.CASH)
    val accColor = parseSafeColor(item.iconColorHex, LoanInk)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("ai_account_detail_sheet")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                    ) {
                        BrandLogo(
                            provider = item.provider ?: item.name,
                            accountType = accType,
                            iconColorHex = item.iconColorHex,
                            logoUrl = item.logoUrl,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = item.name,
                            color = LoanInk,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.piggyReplayMask()
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(
                                R.string.ai_accounts_tx_share,
                                item.txCount,
                                item.usageSharePct.roundToInt()
                            ),
                            color = accColor,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.close),
                        tint = ChatInkSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    label = stringResource(R.string.ai_accounts_current_balance),
                    value = item.currentBalanceFormatted,
                    valueColor = LoanInk,
                    maskValue = true,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = stringResource(R.string.ai_accounts_total_spent),
                    value = item.totalSpentFormatted,
                    valueColor = LoanCoral,
                    maskValue = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    label = stringResource(R.string.ai_accounts_total_inflow),
                    value = item.totalIncomeFormatted,
                    valueColor = SettledEmerald,
                    maskValue = true,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = stringResource(R.string.ai_accounts_avg_tx),
                    value = item.avgTxFormatted,
                    valueColor = LoanInk,
                    maskValue = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    label = stringResource(R.string.ai_accounts_top_category),
                    value = item.topCategory.ifBlank { "—" },
                    valueColor = LoanInk,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = stringResource(R.string.ai_accounts_last_used),
                    value = item.lastActivityDate.ifBlank { "—" },
                    valueColor = ChatInkSecondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
internal fun MetricTile(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
    maskValue: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, ChatCardBorder),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = label,
                color = ChatInkSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                color = valueColor,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.piggyReplayMask(maskValue)
            )
        }
    }
}

internal fun parseSafeColor(hex: String?, fallback: Color): Color {
    if (hex.isNullOrBlank()) return fallback
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        fallback
    }
}
