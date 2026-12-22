package com.oryno.piggy_ledger.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.analytics.piggyReplayMask
import com.oryno.piggy_ledger.ui.goals.HabitHiveCanvas
import com.oryno.piggy_ledger.ui.goals.distributeGoalsIntoHoneycomb

private val HiveWarmAlabaster = Color.White
private val HiveHintInk = Color(0xFF6B768A)
private val HiveDarkInk = Color(0xFF161B26)
private val HiveHairline = Color(0xFFE4E0D8)
private val HivePinkStart = Color(0xFFF13B5D)
private val HivePinkEnd = Color(0xFFF85776)

@Composable
fun MyGoalsScreen(
    viewModel: PiggyLedgerViewModel,
    onNavigateToGoal: (String) -> Unit,
    onNavigateToCreateGoal: () -> Unit,
    onBack: () -> Unit
) {
    val goals by viewModel.goals.collectAsState()
    val allTransactions by viewModel.allTransactions.collectAsState()
    val isPrivacyMode by viewModel.isPrivacyModeEnabled.collectAsState()
    val appCurrency by viewModel.appCurrency.collectAsState()
    val context = LocalContext.current
    val density = LocalDensity.current

    val plusJakartaFamily = remember {
        FontFamily(Font(R.font.plus_jakarta_sans))
    }

    val openSavingsLabel = stringResource(R.string.open_savings)
    val completedDoneLabel = stringResource(R.string.hive_completed_done)
    val holdToOpenToast = stringResource(R.string.hive_hold_to_open_toast)

    val columns = remember(goals, allTransactions, appCurrency, openSavingsLabel, completedDoneLabel) {
        distributeGoalsIntoHoneycomb(
            goals = goals,
            allTransactions = allTransactions,
            appCurrency = appCurrency,
            openSavingsLabel = openSavingsLabel,
            completedDoneLabel = completedDoneLabel
        )
    }

    var rootHeightPx by remember { mutableFloatStateOf(0f) }
    var topClearancePx by remember { mutableFloatStateOf(with(density) { 80.dp.toPx() }) }
    var bottomClearancePx by remember { mutableFloatStateOf(with(density) { 158.dp.toPx() }) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(HiveWarmAlabaster)
            .onSizeChanged { size ->
                rootHeightPx = size.height.toFloat()
            }
    ) {
        if (goals.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 28.dp, vertical = 96.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_no_goals),
                        contentDescription = null,
                        modifier = Modifier.sizeIn(maxWidth = 220.dp, maxHeight = 220.dp),
                        contentScale = ContentScale.Fit
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    val noGoalsTitle = stringResource(R.string.no_goals_yet)
                    Text(
                        text = noGoalsTitle,
                        fontFamily = plusJakartaFamily,
                        fontSize = responsiveTitleSize(21f, noGoalsTitle),
                        fontWeight = FontWeight.ExtraBold,
                        color = HiveDarkInk,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.start_first_goal),
                        fontFamily = plusJakartaFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = HiveHintInk,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            HabitHiveCanvas(
                columns = columns,
                isPrivacyMode = isPrivacyMode,
                holdToOpenToastText = holdToOpenToast,
                topClearancePx = topClearancePx,
                bottomClearancePx = bottomClearancePx,
                onOpenGoal = onNavigateToGoal,
                modifier = Modifier
                    .fillMaxSize()
                    .piggyReplayMask()
                    .testTag("habit_hive_canvas")
            )
        }

        // Top Bar: Back, "Press & hold any hive to open" hint, Privacy Eye Toggle
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .onGloballyPositioned { coords ->
                    topClearancePx = coords.positionInParent().y + coords.size.height
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                modifier = Modifier
                    .size(44.dp)
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable(onClick = onBack)
                    .testTag("goals_back_button"),
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, HiveHairline)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.back_icon),
                        tint = HiveDarkInk,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Text(
                text = if (goals.isEmpty()) stringResource(R.string.my_goals) else stringResource(R.string.hive_press_hold_hint),
                fontFamily = plusJakartaFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = HiveHintInk.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 10.dp)
            )

            Surface(
                modifier = Modifier
                    .size(44.dp)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { viewModel.togglePrivacyMode(context) }
                    .testTag("goals_privacy_toggle_button"),
                shape = RoundedCornerShape(14.dp),
                color = Color.White.copy(alpha = 0.9f),
                border = BorderStroke(1.dp, HiveHairline)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = if (isPrivacyMode) painterResource(id = R.drawable.ic_eye_closed) else painterResource(id = R.drawable.ic_eye_open),
                        contentDescription = stringResource(R.string.toggle_privacy_desc),
                        tint = HiveDarkInk,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Bottom Vibrant Pink "Add goal" Bar positioned cleanly above FloatingNavBar
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 92.dp, start = 20.dp, end = 20.dp)
                .onGloballyPositioned { coords ->
                    if (rootHeightPx > 0f) {
                        bottomClearancePx = (rootHeightPx - coords.positionInParent().y)
                            .coerceAtLeast(with(density) { 148.dp.toPx() })
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 410.dp)
                    .fillMaxWidth()
                    .height(54.dp)
                    .shadow(
                        elevation = 10.dp,
                        shape = RoundedCornerShape(28.dp),
                        spotColor = HivePinkStart.copy(alpha = 0.45f)
                    )
                    .clip(RoundedCornerShape(28.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(HivePinkStart, HivePinkEnd)
                        )
                    )
                    .clickable(onClick = onNavigateToCreateGoal)
                    .testTag("add_goal_button"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.hive_add_goal),
                        fontFamily = plusJakartaFamily,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
