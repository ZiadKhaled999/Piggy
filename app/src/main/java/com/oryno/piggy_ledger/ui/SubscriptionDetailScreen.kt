package com.oryno.piggy_ledger.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.analytics.piggyAutocaptureIgnore
import com.oryno.piggy_ledger.analytics.piggyReplayMask
import com.oryno.piggy_ledger.data.Account
import com.oryno.piggy_ledger.data.SubscriptionEntity
import com.oryno.piggy_ledger.ui.subscription.SubResponsiveSpec
import com.oryno.piggy_ledger.ui.theme.NavyDark
import com.oryno.piggy_ledger.ui.theme.PinkPrimary
import com.oryno.piggy_ledger.ui.theme.SlateBorder
import com.oryno.piggy_ledger.ui.theme.SlateMutedBg
import com.oryno.piggy_ledger.ui.theme.SlatePageBg
import com.oryno.piggy_ledger.ui.theme.TextLight
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionDetailScreen(
    subscription: SubscriptionEntity,
    accounts: List<Account>,
    onBack: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onArchive: () -> Unit,
    onReactivate: () -> Unit = onResume,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggleAutoRenew: () -> Unit,
    onUpdateReminder: (enabled: Boolean, leadDays: Int, dailyRepeat: Boolean) -> Unit,
    onUpdateAccount: (String) -> Unit,
    onPayNow: () -> Unit,
    isPrivacyMode: Boolean = false,
    onTogglePrivacy: () -> Unit = {}
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val linkedAccount = remember(accounts, subscription.accountId) {
        accounts.find { it.id == subscription.accountId }
    }

    var showAccountPickerSheet by remember { mutableStateOf(false) }

    // Reminder state initialized from subscription entity
    var isReminderEnabled by remember(subscription) { mutableStateOf(subscription.reminderEnabled) }
    var selectedLeadDays by remember(subscription) { mutableIntStateOf(subscription.reminderLeadDays) }
    var isDailyRepeat by remember(subscription) { mutableStateOf(subscription.reminderDailyRepeat) }

    var showDeleteSheet by remember { mutableStateOf(false) }
    val clipboardManager = LocalClipboardManager.current

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (!isGranted) {
            Toast.makeText(context, context.getString(R.string.allow_notif_hint), Toast.LENGTH_SHORT).show()
        }
    }

    val formatter = remember { SimpleDateFormat("d MMM, yyyy", Locale.getDefault()) }
    val now = System.currentTimeMillis()
    val diffDays = com.oryno.piggy_ledger.service.DeadlineAndReminderUtils.calendarDaysBetween(now, subscription.nextRenewalDate)

    val isPaused = subscription.status.equals("PAUSED", ignoreCase = true) || !subscription.isActive
    val isArchived = subscription.status.equals("ARCHIVED", ignoreCase = true)

    val cycleLabel = when (subscription.billingCycle.uppercase()) {
        "YEARLY" -> stringResource(R.string.sub_cycle_yearly_label)
        "WEEKLY" -> stringResource(R.string.sub_cycle_weekly_label)
        "QUARTERLY" -> stringResource(R.string.sub_cycle_quarterly_label)
        else -> stringResource(R.string.sub_cycle_monthly_label)
    }

    val categoryLabel = when (subscription.category.lowercase().replace("cat_", "")) {
        "entertainment" -> stringResource(R.string.cat_entertainment)
        "shopping" -> stringResource(R.string.cat_shopping)
        "work", "business" -> stringResource(R.string.cat_business)
        "education" -> stringResource(R.string.cat_education)
        "health" -> stringResource(R.string.cat_health)
        "music" -> stringResource(R.string.cat_music)
        else -> stringResource(R.string.cat_subscriptions)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val spec = remember(maxWidth) { SubResponsiveSpec(maxWidth) }

        Scaffold(
            containerColor = SlatePageBg,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.sub_manage_title),
                            fontWeight = FontWeight.Bold,
                            color = NavyDark,
                            fontSize = spec.sp(18f, min = 14.5f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.back_btn),
                                tint = NavyDark
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = onTogglePrivacy,
                            modifier = Modifier.testTag("sub_detail_privacy_toggle_button")
                        ) {
                            Icon(
                                painter = painterResource(
                                    id = if (isPrivacyMode) R.drawable.ic_eye_closed else R.drawable.ic_eye_open
                                ),
                                contentDescription = "Toggle Privacy Mode",
                                tint = NavyDark,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
                )
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .background(SlatePageBg),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = spec.maxContentWidth)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(
                        horizontal = spec.screenHorizontalPadding,
                        vertical = spec.sectionSpacing
                    ),
                    verticalArrangement = Arrangement.spacedBy(spec.dp(20f, min = 14f))
                ) {
                    // Summary Card
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(spec.dp(24f, min = 18f)),
                            color = Color.White,
                            border = BorderStroke(1.dp, SlateBorder),
                            shadowElevation = 2.dp
                        ) {
                            Column(modifier = Modifier.padding(spec.cardPadding)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Logo
                                    val logoContainerSize = spec.dp(56f, min = 42f)
                                    val innerLogoSize = spec.dp(42f, min = 30f)
                                    Box(
                                        modifier = Modifier
                                            .size(logoContainerSize)
                                            .clip(RoundedCornerShape(spec.dp(16f, min = 12f)))
                                            .background(SlateMutedBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (!subscription.logoUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = ImageRequest.Builder(context)
                                                    .data(subscription.logoUrl)
                                                    .crossfade(true)
                                                    .build(),
                                                contentDescription = subscription.name,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .size(innerLogoSize)
                                                    .clip(RoundedCornerShape(spec.dp(12f, min = 9f)))
                                            )
                                        } else {
                                            Text(
                                                text = subscription.name.take(1).uppercase(),
                                                fontWeight = FontWeight.Black,
                                                color = PinkPrimary,
                                                fontSize = spec.sp(24f, min = 18f)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(spec.dp(16f, min = 10f)))

                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = spec.dp(8f, min = 6f))
                                    ) {
                                        Text(
                                            text = subscription.name,
                                            fontSize = spec.sp(18f, min = 14f),
                                            lineHeight = spec.sp(22f, min = 18f),
                                            fontWeight = FontWeight.Bold,
                                            color = NavyDark,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.piggyReplayMask()
                                        )
                                        Text(
                                            text = "$categoryLabel • ${linkedAccount?.name ?: stringResource(R.string.sub_no_wallet_linked)}",
                                            fontSize = spec.sp(13f, min = 10.5f),
                                            color = TextLight,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.piggyReplayMask(linkedAccount != null)
                                        )
                                    }

                                    // Circular Countdown
                                    Box(
                                        modifier = Modifier.size(spec.dp(50f, min = 40f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(
                                            progress = {
                                                val totalDays = when (subscription.billingCycle.uppercase()) {
                                                    "YEARLY" -> 365
                                                    "WEEKLY" -> 7
                                                    "QUARTERLY" -> 90
                                                    else -> 30
                                                }
                                                (diffDays.coerceAtLeast(0).toFloat() / totalDays).coerceIn(0f, 1f)
                                            },
                                            modifier = Modifier.fillMaxSize(),
                                            color = if (diffDays <= 3) Color.Red else PinkPrimary,
                                            strokeWidth = spec.dp(4f, min = 3f),
                                            trackColor = Color(0xFFF1F5F9)
                                        )
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = diffDays.coerceAtLeast(0).toString(),
                                                fontSize = spec.sp(14f, min = 11f),
                                                lineHeight = spec.sp(15f, min = 12f),
                                                fontWeight = FontWeight.Bold,
                                                color = NavyDark
                                            )
                                            Text(
                                                text = "days",
                                                fontSize = spec.sp(8f, min = 6.5f),
                                                lineHeight = spec.sp(10f, min = 8f),
                                                color = TextLight
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(spec.dp(24f, min = 16f)))

                                // Three columns metrics
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(spec.dp(6f, min = 4f))
                                ) {
                                    SummaryMetric(
                                        icon = Icons.Default.Wallet,
                                        label = stringResource(R.string.sub_total_spent),
                                        value = if (isPrivacyMode) "•••• ${subscription.currency}" else "${formatSubAmount(subscription.totalSpent)} ${subscription.currency}",
                                        subValue = stringResource(R.string.sub_over_n_payments, subscription.totalPaidCount),
                                        spec = spec,
                                        maskValue = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    SummaryMetric(
                                        icon = Icons.Default.CalendarMonth,
                                        label = cycleLabel,
                                        value = if (isPrivacyMode) "•••• ${subscription.currency}" else "${formatSubAmount(subscription.amount)} ${subscription.currency}",
                                        spec = spec,
                                        maskValue = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    SummaryMetric(
                                        icon = Icons.Default.CheckCircle,
                                        label = stringResource(R.string.sub_status),
                                        value = if (isPaused) stringResource(R.string.sub_tab_paused) else if (isArchived) stringResource(R.string.sub_tab_archived) else stringResource(R.string.sub_tab_active),
                                        spec = spec,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    // Timeline
                    item {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = stringResource(R.string.sub_timeline),
                                    fontSize = spec.sp(16f, min = 13.5f),
                                    fontWeight = FontWeight.Bold,
                                    color = NavyDark
                                )
                                Icon(
                                    Icons.Default.ArrowDownward,
                                    null,
                                    modifier = Modifier
                                        .size(spec.dp(16f, min = 14f))
                                        .padding(start = 4.dp),
                                    tint = TextLight
                                )
                            }

                            Spacer(modifier = Modifier.height(spec.dp(16f, min = 10f)))

                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(spec.dp(24f, min = 18f)),
                                color = Color.White,
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                            ) {
                                Column(modifier = Modifier.padding(spec.cardPadding)) {
                                    // Timeline Items - Capped at one future renewal
                                    val trialStarted = subscription.createdAt
                                    val subStarted = if (subscription.hasFreeTrial) subscription.trialEndsAt else subscription.createdAt

                                    // 4. One Future Renewal only
                                    val calendar = Calendar.getInstance()
                                    calendar.timeInMillis = subStarted

                                    val cycleField = when (subscription.billingCycle.uppercase()) {
                                        "YEARLY" -> Calendar.YEAR
                                        "WEEKLY" -> Calendar.WEEK_OF_YEAR
                                        "QUARTERLY" -> Calendar.MONTH
                                        else -> Calendar.MONTH
                                    }
                                    val cycleAmount = if (subscription.billingCycle.uppercase() == "QUARTERLY") 3 else 1

                                    // Add only ONE renewal
                                    if (subscription.billingCycle.uppercase() == "QUARTERLY") {
                                        calendar.add(Calendar.MONTH, 3)
                                    } else {
                                        calendar.add(cycleField, cycleAmount)
                                    }
                                    val renewalDate = calendar.timeInMillis
                                    val isPast = now >= renewalDate

                                    val isApproachingRenewal = now >= (renewalDate - TimeUnit.DAYS.toMillis(30)) && now < renewalDate && !isPast
                                    val isDuringTrial = subscription.hasFreeTrial && now >= trialStarted && now < subStarted
                                    val isDuringSub = if (subscription.hasFreeTrial) (now >= subStarted && now < renewalDate && !isApproachingRenewal) else (now >= trialStarted && now < renewalDate && !isApproachingRenewal)

                                    // 1. Trial Started / Created
                                    TimelineItem(
                                        date = formatter.format(Date(trialStarted)),
                                        title = if (subscription.hasFreeTrial) stringResource(R.string.sub_timeline_trial_started) else stringResource(R.string.sub_timeline_sub_started),
                                        amount = when {
                                            isPrivacyMode -> "•••• ${subscription.currency}"
                                            subscription.hasFreeTrial -> "0 ${subscription.currency}"
                                            else -> "${formatSubAmount(subscription.amount)} ${subscription.currency}"
                                        },
                                        isCompleted = true,
                                        isFirst = true,
                                        showTodayMarker = if (subscription.hasFreeTrial) isDuringTrial else isDuringSub,
                                        spec = spec
                                    )

                                    // 2. Trial Ended (if applicable)
                                    if (subscription.hasFreeTrial) {
                                        TimelineItem(
                                            date = formatter.format(Date(subStarted)),
                                            title = stringResource(R.string.sub_timeline_trial_ended),
                                            amount = if (isPrivacyMode) "•••• ${subscription.currency}" else "0 ${subscription.currency}",
                                            isCompleted = now >= subStarted,
                                            showTodayMarker = false,
                                            spec = spec
                                        )
                                        // 3. Actual Subscription Started
                                        TimelineItem(
                                            date = formatter.format(Date(subStarted)),
                                            title = stringResource(R.string.sub_timeline_sub_started),
                                            amount = if (isPrivacyMode) "•••• ${subscription.currency}" else "${formatSubAmount(subscription.amount)} ${subscription.currency}",
                                            isCompleted = now >= subStarted,
                                            showTodayMarker = isDuringSub,
                                            spec = spec
                                        )
                                    }

                                    TimelineItem(
                                        date = formatter.format(Date(renewalDate)),
                                        title = stringResource(R.string.sub_timeline_renewal),
                                        amount = if (isPrivacyMode) "•••• ${subscription.currency}" else "${formatSubAmount(subscription.amount)} ${subscription.currency}",
                                        isCompleted = isPast,
                                        isLast = true,
                                        showTodayMarker = isApproachingRenewal,
                                        spec = spec
                                    )
                                }
                            }
                        }
                    }

                    // Reminders
                    item {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = stringResource(R.string.sub_reminders_section),
                                fontSize = spec.sp(16f, min = 13.5f),
                                fontWeight = FontWeight.Bold,
                                color = NavyDark,
                                modifier = Modifier.padding(bottom = spec.dp(12f, min = 8f))
                            )
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(spec.dp(24f, min = 18f)),
                                color = Color.White,
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                            ) {
                                Column(modifier = Modifier.padding(spec.cardPadding)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = stringResource(R.string.sub_renewal_reminder),
                                            fontSize = spec.sp(15f, min = 12.5f),
                                            fontWeight = FontWeight.SemiBold,
                                            color = NavyDark,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(end = spec.dp(10f, min = 8f))
                                        )
                                        Switch(
                                            checked = isReminderEnabled,
                                            onCheckedChange = { enabled ->
                                                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                                ) {
                                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                }
                                                isReminderEnabled = enabled
                                                onUpdateReminder(enabled, selectedLeadDays, isDailyRepeat)
                                                Toast.makeText(context, context.getString(R.string.sub_reminder_saved), Toast.LENGTH_SHORT).show()
                                            },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = Color.White,
                                                checkedTrackColor = PinkPrimary
                                            )
                                        )
                                    }

                                    if (isReminderEnabled) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(vertical = spec.dp(12f, min = 8f)),
                                            color = Color(0xFFF1F5F9)
                                        )

                                        Text(
                                            text = stringResource(R.string.sub_remind_lead_title),
                                            fontSize = spec.sp(13f, min = 11f),
                                            fontWeight = FontWeight.Medium,
                                            color = TextLight,
                                            modifier = Modifier.padding(bottom = spec.dp(8f, min = 6f))
                                        )

                                        val leadOptions = listOf(
                                            0 to stringResource(R.string.sub_due_today),
                                            1 to stringResource(R.string.sub_remind_1_day),
                                            2 to stringResource(R.string.sub_remind_2_days),
                                            3 to stringResource(R.string.sub_remind_3_days),
                                            7 to stringResource(R.string.sub_remind_1_week)
                                        )
                                        androidx.compose.foundation.lazy.LazyRow(
                                            horizontalArrangement = Arrangement.spacedBy(spec.dp(8f, min = 6f))
                                        ) {
                                            items(leadOptions.size) { index ->
                                                val (daysVal, label) = leadOptions[index]
                                                val isSelected = selectedLeadDays == daysVal
                                                Surface(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(50))
                                                        .clickable {
                                                            selectedLeadDays = daysVal
                                                            onUpdateReminder(isReminderEnabled, daysVal, isDailyRepeat)
                                                            Toast.makeText(context, context.getString(R.string.sub_reminder_saved), Toast.LENGTH_SHORT).show()
                                                        },
                                                    shape = RoundedCornerShape(50),
                                                    color = if (isSelected) PinkPrimary else Color(0xFFF1F5F9)
                                                ) {
                                                    Text(
                                                        text = label,
                                                        fontSize = spec.sp(12f, min = 10f),
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = if (isSelected) Color.White else NavyDark,
                                                        maxLines = 1,
                                                        modifier = Modifier.padding(
                                                            horizontal = spec.dp(14f, min = 10f),
                                                            vertical = spec.dp(8f, min = 6f)
                                                        )
                                                    )
                                                }
                                            }
                                        }

                                        HorizontalDivider(
                                            modifier = Modifier.padding(vertical = spec.dp(12f, min = 8f)),
                                            color = Color(0xFFF1F5F9)
                                        )

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(end = spec.dp(12f, min = 8f))
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.sub_daily_alerts),
                                                    fontSize = spec.sp(14f, min = 12f),
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = NavyDark
                                                )
                                                Text(
                                                    text = stringResource(R.string.sub_daily_alerts_desc),
                                                    fontSize = spec.sp(12f, min = 10f),
                                                    lineHeight = spec.sp(16f, min = 14f),
                                                    color = TextLight
                                                )
                                            }
                                            Switch(
                                                checked = isDailyRepeat,
                                                onCheckedChange = { daily ->
                                                    isDailyRepeat = daily
                                                    onUpdateReminder(isReminderEnabled, selectedLeadDays, daily)
                                                    Toast.makeText(context, context.getString(R.string.sub_reminder_saved), Toast.LENGTH_SHORT).show()
                                                },
                                                colors = SwitchDefaults.colors(
                                                    checkedThumbColor = Color.White,
                                                    checkedTrackColor = PinkPrimary
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Actions
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(spec.dp(12f, min = 8f))) {
                            // Pay Now button removed as per request

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(spec.dp(12f, min = 8f))
                            ) {
                                val buttonShape = RoundedCornerShape(spec.dp(16f, min = 12f))
                                val buttonPadding = PaddingValues(
                                    horizontal = spec.dp(12f, min = 6f),
                                    vertical = 8.dp
                                )
                                val iconSize = spec.dp(20f, min = 15f)
                                val iconGap = spec.dp(8f, min = 4f)
                                val btnFontSize = spec.sp(14f, min = 11f)

                                if (isPaused) {
                                    Button(
                                        onClick = onResume,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp, max = 56.dp),
                                        shape = buttonShape,
                                        contentPadding = buttonPadding,
                                        colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary)
                                    ) {
                                        Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(iconSize))
                                        Spacer(modifier = Modifier.width(iconGap))
                                        Text(
                                            text = stringResource(R.string.sub_resume),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = btnFontSize,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                } else if (!isArchived) {
                                    Button(
                                        onClick = onPause,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp, max = 56.dp),
                                        shape = buttonShape,
                                        contentPadding = buttonPadding,
                                        colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary)
                                    ) {
                                        Icon(Icons.Default.Pause, null, modifier = Modifier.size(iconSize))
                                        Spacer(modifier = Modifier.width(iconGap))
                                        Text(
                                            text = stringResource(R.string.sub_pause),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = btnFontSize,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                if (!isArchived) {
                                    Button(
                                        onClick = onArchive,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp, max = 56.dp),
                                        shape = buttonShape,
                                        contentPadding = buttonPadding,
                                        colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary)
                                    ) {
                                        Icon(Icons.Default.Archive, null, modifier = Modifier.size(iconSize))
                                        Spacer(modifier = Modifier.width(iconGap))
                                        Text(
                                            text = stringResource(R.string.sub_archive),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = btnFontSize,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                } else {
                                    Button(
                                        onClick = onReactivate,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp, max = 56.dp),
                                        shape = buttonShape,
                                        contentPadding = buttonPadding,
                                        colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary)
                                    ) {
                                        Icon(Icons.Default.Unarchive, null, modifier = Modifier.size(iconSize))
                                        Spacer(modifier = Modifier.width(iconGap))
                                        Text(
                                            text = stringResource(R.string.sub_reactivate),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = btnFontSize,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showDeleteSheet) {
            DeleteConfirmationBottomSheet(
                subName = subscription.name,
                spec = spec,
                onDismiss = { showDeleteSheet = false },
                onConfirm = {
                    onDelete()
                    showDeleteSheet = false
                },
                onCopyName = {
                    clipboardManager?.setText(AnnotatedString(subscription.name))
                    Toast.makeText(context, context.getString(R.string.copied), Toast.LENGTH_SHORT).show()
                }
            )
        }

        // Modal Bottom Sheet to change linked wallet
        if (showAccountPickerSheet) {
            ModalBottomSheet(
                onDismissRequest = { showAccountPickerSheet = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = Color.White
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = spec.maxSheetWidth)
                            .fillMaxWidth()
                            .padding(spec.dp(24f, min = 16f))
                            .padding(bottom = spec.dp(32f, min = 20f)),
                        verticalArrangement = Arrangement.spacedBy(spec.dp(14f, min = 10f))
                    ) {
                        Text(
                            text = stringResource(R.string.sub_choose_wallet),
                            fontSize = spec.sp(17f, min = 14.5f),
                            fontWeight = FontWeight.Bold,
                            color = NavyDark
                        )
                        accounts.forEach { acc ->
                            val isSelected = acc.id == subscription.accountId
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(spec.dp(14f, min = 12f)))
                                    .clickable {
                                        onUpdateAccount(acc.id)
                                        showAccountPickerSheet = false
                                    },
                                shape = RoundedCornerShape(spec.dp(14f, min = 12f)),
                                color = if (isSelected) PinkPrimary.copy(alpha = 0.08f) else Color(0xFFF8FAFC),
                                border = BorderStroke(1.dp, if (isSelected) PinkPrimary else Color(0xFFE2E8F0))
                            ) {
                                Row(
                                    modifier = Modifier.padding(spec.dp(14f, min = 10f)),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AccountBalanceWallet,
                                        contentDescription = null,
                                        tint = if (isSelected) PinkPrimary else NavyDark,
                                        modifier = Modifier.size(spec.dp(20f, min = 18f))
                                    )
                                    Spacer(modifier = Modifier.width(spec.dp(12f, min = 8f)))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = acc.name,
                                            fontSize = spec.sp(14f, min = 12f),
                                            fontWeight = FontWeight.Bold,
                                            color = NavyDark,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.piggyReplayMask()
                                        )
                                        Text(
                                            text = stringResource(
                                                R.string.sub_wallet_balance,
                                                if (isPrivacyMode) "•••• ${acc.currency}" else "${formatSubAmount(acc.current_balance)} ${acc.currency}"
                                            ),
                                            fontSize = spec.sp(12f, min = 10f),
                                            color = TextLight,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.piggyReplayMask()
                                        )
                                    }
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = PinkPrimary,
                                            modifier = Modifier.size(spec.dp(20f, min = 18f))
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
}

@Composable
private fun SummaryMetric(
    icon: ImageVector,
    label: String,
    value: String,
    spec: SubResponsiveSpec,
    subValue: String? = null,
    maskValue: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(spec.dp(40f, min = 30f))
                .clip(CircleShape)
                .background(Color(0xFFF1F5F9)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = NavyDark,
                modifier = Modifier.size(spec.dp(20f, min = 15f))
            )
        }
        Spacer(modifier = Modifier.height(spec.dp(8f, min = 5f)))
        Text(
            text = label,
            fontSize = spec.sp(12f, min = 9.5f),
            color = TextLight,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            fontSize = spec.sp(14f, min = 10.5f),
            lineHeight = spec.sp(18f, min = 14f),
            fontWeight = FontWeight.Bold,
            color = NavyDark,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.piggyReplayMask(maskValue)
        )
        if (subValue != null) {
            Text(
                text = subValue,
                fontSize = spec.sp(11f, min = 9f),
                color = TextLight,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TimelineItem(
    date: String,
    title: String,
    amount: String,
    isCompleted: Boolean,
    spec: SubResponsiveSpec,
    isFirst: Boolean = false,
    isLast: Boolean = false,
    showTodayMarker: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        verticalAlignment = Alignment.Top
    ) {
        // Date
        Text(
            text = date.split(",").first(),
            fontSize = spec.sp(14f, min = 10.5f),
            lineHeight = spec.sp(18f, min = 14f),
            fontWeight = FontWeight.Medium,
            color = if (isCompleted) NavyDark else TextLight,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .width(spec.dp(60f, min = 44f))
                .padding(top = 2.dp)
        )

        // Vertical Line and Node
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .width(spec.dp(32f, min = 20f)),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!isFirst) {
                VerticalDivider(
                    modifier = Modifier.weight(1f),
                    color = if (isCompleted) PinkPrimary else Color(0xFFE2E8F0),
                    thickness = 2.dp
                )
            } else {
                Spacer(modifier = Modifier.height(8.dp))
            }

            Box(
                modifier = Modifier
                    .size(spec.dp(12f, min = 9f))
                    .clip(CircleShape)
                    .background(if (isCompleted) PinkPrimary else Color.White)
                    .border(2.dp, if (isCompleted) PinkPrimary else Color(0xFFE2E8F0), CircleShape)
            )

            if (showTodayMarker) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Today",
                    fontSize = spec.sp(10f, min = 8f),
                    color = PinkPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                VerticalDivider(
                    modifier = Modifier.height(16.dp),
                    color = PinkPrimary,
                    thickness = 2.dp
                )
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(PinkPrimary)
                )
                Canvas(modifier = Modifier.weight(1f).width(2.dp)) {
                    drawLine(
                        color = Color(0xFFE2E8F0),
                        start = Offset(size.width / 2, 0f),
                        end = Offset(size.width / 2, size.height),
                        strokeWidth = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                    )
                }
            } else if (!isLast) {
                VerticalDivider(
                    modifier = Modifier.weight(1f),
                    color = if (isCompleted) PinkPrimary else Color(0xFFE2E8F0),
                    thickness = 2.dp
                )
            } else {
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        // Content
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = spec.dp(24f, min = 16f)),
            horizontalArrangement = Arrangement.spacedBy(spec.dp(8f, min = 6f)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                fontSize = spec.sp(15f, min = 11.5f),
                lineHeight = spec.sp(19f, min = 15f),
                fontWeight = FontWeight.SemiBold,
                color = if (isCompleted) NavyDark else TextLight,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = amount,
                fontSize = spec.sp(15f, min = 11.5f),
                fontWeight = FontWeight.Bold,
                color = if (isCompleted) NavyDark else TextLight,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.piggyReplayMask()
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeleteConfirmationBottomSheet(
    subName: String,
    spec: SubResponsiveSpec,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    onCopyName: () -> Unit
) {
    var confirmText by remember { mutableStateOf("") }
    val isConfirmed = confirmText.trim().equals(subName.trim(), ignoreCase = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = spec.maxSheetWidth)
                    .fillMaxWidth()
                    .padding(spec.dp(24f, min = 16f))
                    .padding(bottom = spec.dp(32f, min = 20f)),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spec.dp(16f, min = 12f))
            ) {
                Surface(
                    modifier = Modifier.size(spec.dp(64f, min = 50f)),
                    shape = CircleShape,
                    color = Color(0xFFFEF2F2)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.DeleteForever,
                            contentDescription = null,
                            tint = Color.Red,
                            modifier = Modifier.size(spec.dp(32f, min = 24f))
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.sub_confirm_delete_title),
                    fontSize = spec.sp(20f, min = 16.5f),
                    fontWeight = FontWeight.Bold,
                    color = NavyDark,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = stringResource(R.string.sub_confirm_delete_msg),
                    fontSize = spec.sp(14f, min = 12f),
                    color = TextLight,
                    textAlign = TextAlign.Center,
                    lineHeight = spec.sp(20f, min = 16f)
                )

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(spec.dp(16f, min = 12f)),
                    color = Color(0xFFF1F5F9),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                ) {
                    Row(
                        modifier = Modifier.padding(spec.dp(16f, min = 10f)),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = subName,
                            modifier = Modifier
                                .weight(1f)
                                .piggyReplayMask(),
                            fontSize = spec.sp(16f, min = 13f),
                            fontWeight = FontWeight.Bold,
                            color = NavyDark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        TextButton(onClick = onCopyName) {
                            Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(spec.dp(16f, min = 14f)))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.sub_copy_name),
                                fontSize = spec.sp(12f, min = 10.5f),
                                maxLines = 1
                            )
                        }
                    }
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.sub_confirm_delete_hint),
                        fontSize = spec.sp(13f, min = 11f),
                        fontWeight = FontWeight.Bold,
                        color = TextLight,
                        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                    )
                    OutlinedTextField(
                        value = confirmText,
                        onValueChange = { confirmText = it },
                        placeholder = {
                            Text(
                                text = subName,
                                color = TextLight.copy(alpha = 0.5f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.piggyReplayMask()
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .piggyReplayMask()
                            .piggyAutocaptureIgnore(),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = if (isConfirmed) Color(0xFF10B981) else Color.Red,
                            unfocusedBorderColor = Color(0xFFE2E8F0)
                        )
                    )
                }

                Button(
                    onClick = onConfirm,
                    enabled = isConfirmed,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp, max = 56.dp),
                    shape = RoundedCornerShape(spec.dp(16f, min = 12f)),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Red,
                        disabledContainerColor = Color.Red.copy(alpha = 0.3f)
                    )
                ) {
                    Text(
                        text = stringResource(R.string.delete),
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontSize = spec.sp(14f, min = 12f)
                    )
                }
            }
        }
    }
}
