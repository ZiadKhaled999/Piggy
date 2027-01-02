package com.oryno.piggy_ledger.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.data.AchievementBadgeState
import com.oryno.piggy_ledger.data.AchievementCategory
import com.oryno.piggy_ledger.ui.components.AchievementBadgeMedallion
import com.oryno.piggy_ledger.ui.components.palette

internal data class AchievementsResponsiveMetrics(
    val columns: Int,
    val horizontalPad: Dp,
    val gridSpacing: Dp,
    val cardPadH: Dp,
    val cardPadV: Dp,
    val medallionSize: Dp,
    val summaryTitleSp: Float,
    val summarySubSp: Float,
    val badgeTitleSp: Float,
    val badgeDescSp: Float,
    val chipFontSp: Float,
    val metaFontSp: Float,
    val cardCornerRadius: Dp
)

internal fun computeAchievementsMetrics(
    availableWidthDp: Float,
    fontScale: Float = 1f
): AchievementsResponsiveMetrics {
    val safeFontScale = fontScale.coerceIn(0.85f, 1.6f)
    val fontDamp = if (safeFontScale > 1.1f) (1.1f / safeFontScale).coerceAtLeast(0.76f) else 1f
    val isUltraCompact = availableWidthDp < 335f
    val isCompact = availableWidthDp < 375f
    val isTablet = availableWidthDp >= 600f

    return when {
        isTablet -> AchievementsResponsiveMetrics(
            columns = 3,
            horizontalPad = 20.dp,
            gridSpacing = 14.dp,
            cardPadH = 14.dp,
            cardPadV = 16.dp,
            medallionSize = 74.dp,
            summaryTitleSp = 17f * fontDamp,
            summarySubSp = 13f * fontDamp,
            badgeTitleSp = 13.5f * fontDamp,
            badgeDescSp = 11.5f * fontDamp,
            chipFontSp = 12.5f * fontDamp,
            metaFontSp = 11f * fontDamp,
            cardCornerRadius = 20.dp
        )
        isUltraCompact -> AchievementsResponsiveMetrics(
            columns = 2,
            horizontalPad = 8.dp,
            gridSpacing = 8.dp,
            cardPadH = 8.dp,
            cardPadV = 11.dp,
            medallionSize = 54.dp,
            summaryTitleSp = 13.5f * fontDamp,
            summarySubSp = 11f * fontDamp,
            badgeTitleSp = 11.5f * fontDamp,
            badgeDescSp = 10f * fontDamp,
            chipFontSp = 11f * fontDamp,
            metaFontSp = 9.5f * fontDamp,
            cardCornerRadius = 16.dp
        )
        isCompact -> AchievementsResponsiveMetrics(
            columns = 2,
            horizontalPad = 10.dp,
            gridSpacing = 10.dp,
            cardPadH = 10.dp,
            cardPadV = 12.dp,
            medallionSize = 60.dp,
            summaryTitleSp = 14.5f * fontDamp,
            summarySubSp = 11.5f * fontDamp,
            badgeTitleSp = 12.5f * fontDamp,
            badgeDescSp = 10.5f * fontDamp,
            chipFontSp = 11.5f * fontDamp,
            metaFontSp = 10f * fontDamp,
            cardCornerRadius = 18.dp
        )
        else -> AchievementsResponsiveMetrics(
            columns = 2,
            horizontalPad = 14.dp,
            gridSpacing = 12.dp,
            cardPadH = 12.dp,
            cardPadV = 14.dp,
            medallionSize = 68.dp,
            summaryTitleSp = 15.5f * fontDamp,
            summarySubSp = 12.5f * fontDamp,
            badgeTitleSp = 13f * fontDamp,
            badgeDescSp = 11f * fontDamp,
            chipFontSp = 12f * fontDamp,
            metaFontSp = 10.5f * fontDamp,
            cardCornerRadius = 20.dp
        )
    }
}

/**
 * Calm, minimalist Achievements & Badges tab inside StreakAchievementsScreen.
 * Adapts font sizes, medallion dimensions, and spacing fluidly down to 320dp and large OS font scales.
 */
@Composable
fun AchievementsTabContent(
    badges: List<AchievementBadgeState>,
    onBadgeClick: (AchievementBadgeState) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf<AchievementCategory?>(null) }
    val density = LocalDensity.current

    val unlockedCount = remember(badges) { badges.count { it.isUnlocked } }
    val totalCount = badges.size
    val overallFraction = remember(unlockedCount, totalCount) {
        if (totalCount == 0) 0f else unlockedCount.toFloat() / totalCount.toFloat()
    }

    val closestMomentumBadge = remember(badges) {
        badges
            .filter {
                !it.isUnlocked &&
                    !it.definition.isSurprise &&
                    it.targetValue > 1 &&
                    it.currentValue > 0 &&
                    it.progressFraction >= 0.4f
            }
            .maxByOrNull { it.progressFraction }
    }

    val filteredBadges = remember(badges, selectedCategory) {
        val list = if (selectedCategory == null) badges else badges.filter { it.definition.category == selectedCategory }
        list.sortedWith(
            compareByDescending<AchievementBadgeState> { it.isUnlocked }
                .thenBy { it.definition.isSurprise && !it.isUnlocked }
                .thenByDescending { if (it.definition.isSurprise && !it.isUnlocked) -1f else it.progressFraction }
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val metrics = remember(maxWidth, density.fontScale) {
            computeAchievementsMetrics(maxWidth.value, density.fontScale)
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(metrics.columns),
            modifier = Modifier
                .fillMaxSize()
                .testTag("achievements_grid"),
            contentPadding = PaddingValues(
                start = metrics.horizontalPad,
                end = metrics.horizontalPad,
                top = 4.dp,
                bottom = 24.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(metrics.gridSpacing),
            verticalArrangement = Arrangement.spacedBy(metrics.gridSpacing)
        ) {
            // Minimalist Quiet Summary Strip
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(metrics.cardCornerRadius))
                        .background(Color.White)
                        .padding(horizontal = metrics.cardPadH + 4.dp, vertical = metrics.cardPadV)
                        .testTag("achievements_summary_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.ach_summary_title),
                                color = Color(0xFF0F172A),
                                fontSize = metrics.summaryTitleSp.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.ach_summary_subtitle, unlockedCount, totalCount),
                                color = Color(0xFF64748B),
                                fontSize = metrics.summarySubSp.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Text(
                            text = "${(overallFraction * 100).toInt()}%",
                            color = Color(0xFF0F172A),
                            fontSize = (metrics.summaryTitleSp + 2f).sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.4).sp
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(100.dp))
                            .background(Color(0xFFF1F5F9))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(overallFraction.coerceAtLeast(if (unlockedCount > 0) 0.04f else 0f))
                                .height(5.dp)
                                .clip(RoundedCornerShape(100.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(Color(0xFFFF7A3A), Color(0xFFE11D48))
                                    )
                                )
                        )
                    }

                    if (closestMomentumBadge != null) {
                        val remaining = (closestMomentumBadge.targetValue - closestMomentumBadge.currentValue).coerceAtLeast(1)
                        val nudgeTitle = stringResource(closestMomentumBadge.definition.titleRes)
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            onClick = { onBadgeClick(closestMomentumBadge) },
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFFFF8F5),
                            border = BorderStroke(0.75.dp, Color(0xFFFEE2D5)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("achievements_momentum_nudge")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 11.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = Color(0xFFEA580C),
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(7.dp))
                                Text(
                                    text = stringResource(
                                        R.string.ach_momentum_remaining,
                                        remaining,
                                        nudgeTitle
                                    ),
                                    color = Color(0xFF9A3412),
                                    fontSize = metrics.badgeDescSp.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Quiet Category Chips
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CategoryFilterChip(
                        label = stringResource(R.string.ach_cat_all),
                        selected = selectedCategory == null,
                        fontSp = metrics.chipFontSp,
                        onClick = { selectedCategory = null },
                        testTag = "ach_filter_all"
                    )
                    AchievementCategory.entries.forEach { cat ->
                        CategoryFilterChip(
                            label = stringResource(cat.labelRes),
                            selected = selectedCategory == cat,
                            fontSp = metrics.chipFontSp,
                            onClick = { selectedCategory = cat },
                            testTag = "ach_filter_${cat.name.lowercase()}"
                        )
                    }
                }
            }

            // Precision Badge Cards
            items(
                items = filteredBadges,
                key = { it.definition.id }
            ) { badge ->
                AchievementBadgeCard(
                    badge = badge,
                    metrics = metrics,
                    onClick = { onBadgeClick(badge) }
                )
            }
        }
    }
}

@Composable
private fun CategoryFilterChip(
    label: String,
    selected: Boolean,
    fontSp: Float,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(100.dp),
        color = if (selected) Color(0xFF0F172A) else Color.White,
        border = if (selected) null else BorderStroke(0.75.dp, Color(0xFFE5EAF0)),
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (selected) Color.White else Color(0xFF475569),
                fontSize = fontSp.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun AchievementBadgeCard(
    badge: AchievementBadgeState,
    metrics: AchievementsResponsiveMetrics,
    onClick: () -> Unit
) {
    val palette = badge.definition.tone.palette()
    val unlocked = badge.isUnlocked
    val isMysteryLocked = badge.definition.isSurprise && !unlocked

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(metrics.cardCornerRadius),
        color = if (isMysteryLocked) Color(0xFFFCFAFF) else Color.White,
        border = BorderStroke(
            width = if (unlocked) 1.dp else 0.75.dp,
            color = when {
                unlocked -> palette.rim.copy(alpha = 0.85f)
                isMysteryLocked -> Color(0xFFE9E2FF)
                else -> Color(0xFFE8ECF2)
            }
        ),
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("achievement_card_${badge.definition.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = metrics.cardPadH, vertical = metrics.cardPadV),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AchievementBadgeMedallion(
                badge = badge,
                size = metrics.medallionSize
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = if (isMysteryLocked) {
                    stringResource(R.string.ach_mystery_title)
                } else {
                    stringResource(badge.definition.titleRes)
                },
                color = when {
                    unlocked -> Color(0xFF0F172A)
                    isMysteryLocked -> Color(0xFF4C1D95)
                    else -> Color(0xFF334155)
                },
                fontSize = metrics.badgeTitleSp.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = if (isMysteryLocked) {
                    stringResource(R.string.ach_mystery_desc)
                } else {
                    stringResource(badge.definition.descriptionRes)
                },
                color = if (isMysteryLocked) Color(0xFF7C3AED).copy(alpha = 0.75f) else Color(0xFF64748B),
                fontSize = metrics.badgeDescSp.sp,
                lineHeight = (metrics.badgeDescSp * 1.32f).sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.defaultMinSize(minHeight = (metrics.badgeDescSp * 2.65f).dp)
            )

            Spacer(modifier = Modifier.height(10.dp))

            if (unlocked) {
                Row(
                    modifier = Modifier
                        .background(palette.softBg, RoundedCornerShape(100.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(13.dp)
                            .background(palette.bottom, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(9.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.ach_badge_earned),
                        color = palette.ink,
                        fontSize = metrics.metaFontSp.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            } else if (isMysteryLocked) {
                Row(
                    modifier = Modifier
                        .background(Color(0xFFF3EFFE), RoundedCornerShape(100.dp))
                        .padding(horizontal = 9.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = Color(0xFF7C3AED),
                        modifier = Modifier.size(11.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.ach_mystery_pill),
                        color = Color(0xFF6D28D9),
                        fontSize = metrics.metaFontSp.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(100.dp))
                            .background(Color(0xFFF1F5F9))
                    ) {
                        if (badge.progressFraction > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(badge.progressFraction)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(palette.top)
                            )
                        }
                    }
                    Text(
                        text = "${badge.currentValue}/${badge.targetValue}",
                        color = Color(0xFF94A3B8),
                        fontSize = metrics.metaFontSp.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
