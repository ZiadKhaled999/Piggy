package com.oryno.piggy_ledger.ui

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.data.AccountType
import com.oryno.piggy_ledger.ui.theme.NavyDark
import com.oryno.piggy_ledger.ui.theme.PinkPrimary
import com.oryno.piggy_ledger.ui.theme.TextDark
import com.oryno.piggy_ledger.ui.theme.TextLight

enum class AccountTrackingChannel {
    SMS,
    NOTIFICATION,
    NONE
}

@Composable
fun SlideMessageChannel(
    accountType: AccountType,
    provider: String,
    logoUrl: String?,
    selectedChannel: AccountTrackingChannel,
    onChannelSelected: (AccountTrackingChannel) -> Unit,
    linkedPackage: String?,
    linkedAppLabel: String?,
    onOpenAppPicker: () -> Unit,
    onNext: () -> Unit
) {
    val displayProvider = provider.ifBlank {
        when (accountType) {
            AccountType.BANK -> "Bank"
            AccountType.CARD -> "Credit Card"
            AccountType.WALLET -> "Wallet"
            else -> "Provider"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 12.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.tracking_channel_tag),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF94A3B8),
            letterSpacing = 1.2.sp
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = stringResource(R.string.tracking_channel_title),
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = NavyDark,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = stringResource(R.string.tracking_channel_subtitle, displayProvider),
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = TextLight,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        )

        Spacer(modifier = Modifier.height(24.dp))

        // OPTION 1: SMS MESSAGES
        val isSmsSelected = selectedChannel == AccountTrackingChannel.SMS
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .clickable { onChannelSelected(AccountTrackingChannel.SMS) }
                .testTag("tracking_channel_sms_card"),
            shape = RoundedCornerShape(20.dp),
            color = Color.White,
            border = BorderStroke(
                width = if (isSmsSelected) 2.dp else 1.dp,
                color = if (isSmsSelected) PinkPrimary else Color(0xFFE2E8F0)
            ),
            shadowElevation = if (isSmsSelected) 2.dp else 0.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(if (isSmsSelected) PinkPrimary.copy(alpha = 0.12f) else Color(0xFFF1F5F9)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Sms,
                        contentDescription = null,
                        tint = if (isSmsSelected) PinkPrimary else NavyDark,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.channel_sms_title),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = NavyDark
                        )
                        RadioButton(
                            selected = isSmsSelected,
                            onClick = { onChannelSelected(AccountTrackingChannel.SMS) },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = PinkPrimary,
                                unselectedColor = Color(0xFFCBD5E1)
                            )
                        )
                    }

                    Text(
                        text = stringResource(R.string.channel_sms_desc),
                        fontSize = 12.5.sp,
                        color = TextLight,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(top = 2.dp, bottom = 8.dp)
                    )

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFFF0FDF4)
                    ) {
                        Text(
                            text = stringResource(R.string.channel_sms_badge),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF16A34A),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // OPTION 2: APP PUSH NOTIFICATIONS
        val isNotifSelected = selectedChannel == AccountTrackingChannel.NOTIFICATION
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .clickable { onChannelSelected(AccountTrackingChannel.NOTIFICATION) }
                .testTag("tracking_channel_notif_card"),
            shape = RoundedCornerShape(20.dp),
            color = Color.White,
            border = BorderStroke(
                width = if (isNotifSelected) 2.dp else 1.dp,
                color = if (isNotifSelected) PinkPrimary else Color(0xFFE2E8F0)
            ),
            shadowElevation = if (isNotifSelected) 2.dp else 0.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(if (isNotifSelected) PinkPrimary.copy(alpha = 0.12f) else Color(0xFFF1F5F9)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = if (isNotifSelected) PinkPrimary else NavyDark,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.channel_notification_title),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = NavyDark
                            )
                            RadioButton(
                                selected = isNotifSelected,
                                onClick = { onChannelSelected(AccountTrackingChannel.NOTIFICATION) },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = PinkPrimary,
                                    unselectedColor = Color(0xFFCBD5E1)
                                )
                            )
                        }

                        Text(
                            text = stringResource(R.string.channel_notification_desc),
                            fontSize = 12.5.sp,
                            color = TextLight,
                            lineHeight = 17.sp,
                            modifier = Modifier.padding(top = 2.dp, bottom = 8.dp)
                        )

                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFFEFF6FF)
                        ) {
                            Text(
                                text = stringResource(R.string.channel_notification_badge),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF2563EB),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                // If Notification is selected, show linked app or app selection button
                if (isNotifSelected) {
                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = Color(0xFFF1F5F9))
                    Spacer(modifier = Modifier.height(14.dp))

                    if (!linkedPackage.isNullOrBlank()) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onOpenAppPicker() }
                                .testTag("tracking_channel_linked_app_card"),
                            color = Color(0xFFF8FAFC),
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppPackageIcon(
                                    packageName = linkedPackage,
                                    contentDescription = linkedAppLabel,
                                    modifier = Modifier.size(36.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.channel_notification_linked_app),
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextLight
                                    )
                                    Text(
                                        text = linkedAppLabel ?: linkedPackage,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = NavyDark
                                    )
                                }
                                TextButton(
                                    onClick = onOpenAppPicker,
                                    colors = ButtonDefaults.textButtonColors(contentColor = PinkPrimary)
                                ) {
                                    Text(
                                        text = stringResource(R.string.channel_notification_change_app),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = onOpenAppPicker,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("tracking_channel_select_app_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, PinkPrimary.copy(alpha = 0.5f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = PinkPrimary)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Apps,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.channel_notification_select_app),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        // CONTINUE BUTTON
        Button(
            onClick = onNext,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("tracking_channel_continue_button"),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary)
        ) {
            Text(
                text = stringResource(R.string.channel_continue_btn),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = Color.White
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationAccessPromptBottomSheet(
    providerName: String,
    onAccessGranted: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Observe lifecycle resume to auto-detect when user grants access in Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (isListenerAccessGranted(context)) {
                    onAccessGranted()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = Color.White,
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = Color(0xFFE2E8F0))
        },
        modifier = Modifier.testTag("notification_access_sheet")
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth()
        ) {
            val isCompactWidth = maxWidth < 360.dp
            val isCompactHeight = maxHeight < 640.dp

            val mascotSize = if (isCompactHeight) 56.dp else if (isCompactWidth) 64.dp else 72.dp
            val titleSize = if (isCompactWidth) 17.sp else 19.sp
            val subtitleSize = if (isCompactWidth) 12.sp else 13.sp
            val buttonHeight = if (isCompactHeight) 44.dp else 50.dp

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (isCompactWidth) 16.dp else 24.dp)
                    .padding(bottom = if (isCompactHeight) 16.dp else 24.dp)
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_piggy_hello),
                        contentDescription = "Piggy Mascot",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(mascotSize)
                            .clip(CircleShape)
                            .align(Alignment.Center)
                    )

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFF1F5F9))
                            .align(Alignment.TopEnd)
                            .testTag("notification_access_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = TextDark,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = stringResource(R.string.notification_access_sheet_title),
                    fontSize = titleSize,
                    fontWeight = FontWeight.Bold,
                    color = NavyDark,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = stringResource(R.string.notification_access_sheet_desc, providerName),
                    fontSize = subtitleSize,
                    lineHeight = 18.sp,
                    color = TextLight,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )

                Spacer(modifier = Modifier.height(18.dp))

                // Steps Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFF8FAFC),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(PinkPrimary.copy(alpha = 0.1f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "1",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PinkPrimary
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.notification_access_step1),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = NavyDark
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(PinkPrimary.copy(alpha = 0.1f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "2",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PinkPrimary
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.notification_access_step2),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = NavyDark
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Button(
                    onClick = { openNotificationAccessSettings(context) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(buttonHeight)
                        .testTag("notification_access_open_settings_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary)
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.notification_access_open_settings),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                TextButton(
                    onClick = {
                        if (isListenerAccessGranted(context)) {
                            onAccessGranted()
                        } else {
                            onDismiss()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .testTag("notification_access_dismiss_button")
                ) {
                    Text(
                        text = stringResource(R.string.notification_access_already_done),
                        color = TextLight,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp
                    )
                }
            }
        }
    }
}
