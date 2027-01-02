package com.oryno.piggy_ledger.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.data.NotificationItem
import com.oryno.piggy_ledger.data.NotificationRemoteManager
import com.oryno.piggy_ledger.ui.theme.NavyDark
import com.oryno.piggy_ledger.ui.theme.PinkPrimary
import com.oryno.piggy_ledger.ui.theme.TextLight

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    onBack: () -> Unit,
    isPremium: Boolean,
    openNotificationId: String? = null,
    onConsumeOpenNotificationId: () -> Unit = {},
    onNavigateDeepLink: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    var notifications by remember { mutableStateOf<List<NotificationItem>>(emptyList()) }
    var readIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var dismissedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var isSyncing by remember { mutableStateOf(false) }

    var selectedNotification by remember { mutableStateOf<NotificationItem?>(null) }
    var showBottomSheet by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var showFilterSheet by remember { mutableStateOf(false) }
    var filterType by remember { mutableStateOf("All") } // "All", "Unread", "Read"

    val updateTick by NotificationRemoteManager.notificationUpdates.collectAsState()
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        isSyncing = true
        try {
            com.oryno.piggy_ledger.service.FcmTokenManager.syncTokenWithBackendIfSignedIn(context)
            NotificationRemoteManager.syncHistoryFromServer(context)
        } finally {
            isSyncing = false
        }
    }

    LaunchedEffect(openNotificationId, isPremium, updateTick, isSyncing) {
        val loaded = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            NotificationRemoteManager.getSavedNotifications(context)
        }
        notifications = loaded
        readIds = NotificationRemoteManager.getReadIds(context)
        dismissedIds = NotificationRemoteManager.getDismissedIds(context)

        NotificationRemoteManager.markInboxSeen(context, loaded.map { it.id })

        if (openNotificationId != null) {
            val toOpen = loaded.find { it.id == openNotificationId }
            if (toOpen != null) {
                if (!readIds.contains(toOpen.id)) {
                    NotificationRemoteManager.markAsRead(context, toOpen.id)
                    readIds = readIds + toOpen.id
                }
                selectedNotification = toOpen
                showBottomSheet = true
                onConsumeOpenNotificationId()
            } else if (!isSyncing) {
                onConsumeOpenNotificationId()
            }
        }
    }

    val filteredNotifications = remember(notifications, readIds, dismissedIds, filterType) {
        val notDismissed = notifications.filter { !dismissedIds.contains(it.id) }
        when (filterType) {
            "Unread" -> notDismissed.filter { !readIds.contains(it.id) }
            "Read" -> notDismissed.filter { readIds.contains(it.id) }
            else -> notDismissed
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 24.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .background(Color.White, CircleShape)
                    .border(1.dp, Color(0xFFE2E8F0), CircleShape)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = NavyDark, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(16.dp))
            val announcementsTitle = stringResource(R.string.announcements_title)
            Text(
                text = announcementsTitle,
                fontSize = responsiveTitleSize(24f, announcementsTitle),
                fontWeight = FontWeight.ExtraBold,
                color = NavyDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            
            IconButton(
                onClick = {
                    if (!isSyncing) {
                        coroutineScope.launch {
                            isSyncing = true
                            try {
                                com.oryno.piggy_ledger.service.FcmTokenManager.syncTokenWithBackendIfSignedIn(
                                    context = context,
                                    force = true
                                )
                                NotificationRemoteManager.syncHistoryFromServer(context)
                            } finally {
                                isSyncing = false
                            }
                        }
                    }
                },
                modifier = Modifier
                    .size(48.dp)
                    .background(Color.White, CircleShape)
                    .border(1.dp, Color(0xFFE2E8F0), CircleShape)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = NavyDark, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = { showFilterSheet = true },
                modifier = Modifier
                    .size(48.dp)
                    .background(Color.White, CircleShape)
                    .border(1.dp, Color(0xFFE2E8F0), CircleShape)
            ) {
                Icon(Icons.Default.FilterList, contentDescription = "Filter", tint = NavyDark, modifier = Modifier.size(20.dp))
            }
        }
        if (isSyncing && notifications.isEmpty()) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                color = PinkPrimary,
                trackColor = Color(0xFFFFF0F5)
            )
        }
        
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val filterLabel = when (filterType) {
                "All" -> stringResource(R.string.filter_all)
                "Unread" -> stringResource(R.string.filter_unread)
                "Read" -> stringResource(R.string.filter_read)
                else -> filterType
            }
            Text(stringResource(R.string.showing_filter, filterLabel), fontSize = 14.sp, color = TextLight, fontWeight = FontWeight.Medium)
            
            TextButton(
                onClick = {
                    val allIds = notifications.map { it.id }
                    NotificationRemoteManager.markAllAsRead(context, allIds)
                    readIds = readIds + allIds
                }
            ) {
                Text(stringResource(R.string.mark_all_read), color = PinkPrimary, fontWeight = FontWeight.Bold)
            }
        }

        if (filteredNotifications.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                com.oryno.piggy_ledger.ui.components.MinimalEmptyState(
                    icon = com.oryno.piggy_ledger.ui.components.MinimalEmptyIcons.Notifications,
                    title = stringResource(R.string.empty_notifications_title),
                    subtitle = stringResource(R.string.empty_notifications_subtitle),
                    accentColor = PinkPrimary
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filteredNotifications) { item ->
                    val isRead = readIds.contains(item.id)
                    NotificationCard(
                        item = item, 
                        isRead = isRead,
                        onClick = {
                            if (!isRead) {
                                NotificationRemoteManager.markAsRead(context, item.id)
                                readIds = readIds + item.id
                            }
                            com.oryno.piggy_ledger.analytics.NotificationAnalytics.emitTapped(
                                context = context,
                                notifId = item.id,
                                source = com.oryno.piggy_ledger.analytics.NotificationAnalytics.SOURCE_FCM,
                                type = item.type.ifBlank { "announcement" },
                                sentAt = item.createdAt,
                                openSurface = com.oryno.piggy_ledger.analytics.NotificationAnalytics.OPEN_SURFACE_INBOX
                            )
                            selectedNotification = item
                            showBottomSheet = true
                        }
                    )
                }
            }
        }
    }

    if (showBottomSheet && selectedNotification != null) {
        ModalBottomSheet(
            onDismissRequest = { showBottomSheet = false },
            sheetState = sheetState,
            containerColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
                    .padding(bottom = 24.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(Color(0xFFFFF0F5), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Notifications, contentDescription = null, tint = PinkPrimary, modifier = Modifier.size(24.dp))
                }
                Spacer(modifier = Modifier.height(16.dp))
                val notificationTitle = selectedNotification!!.title
                Text(
                    text = notificationTitle,
                    fontSize = responsiveTitleSize(22f, notificationTitle),
                    fontWeight = FontWeight.Black,
                    color = NavyDark
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(selectedNotification!!.body, fontSize = 15.sp, color = NavyDark, lineHeight = 24.sp)
                Spacer(modifier = Modifier.height(32.dp))
                val deepLink = selectedNotification?.deepLink?.trim()?.takeIf { it.isNotBlank() }
                if (deepLink != null && onNavigateDeepLink != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showBottomSheet = false },
                            modifier = Modifier.weight(1f).height(56.dp),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                        ) {
                            Text(stringResource(R.string.got_it_btn), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = NavyDark)
                        }
                        Button(
                            onClick = {
                                showBottomSheet = false
                                onNavigateDeepLink(deepLink)
                            },
                            modifier = Modifier.weight(1f).height(56.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary)
                        ) {
                            Text(stringResource(R.string.open_action_btn), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Button(
                        onClick = { showBottomSheet = false },
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary)
                    ) {
                        Text(stringResource(R.string.got_it_btn), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
    
    if (showFilterSheet) {
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            containerColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
                    .padding(bottom = 24.dp)
            ) {
                val filterTitle = stringResource(R.string.filter_announcements_title)
                Text(
                    text = filterTitle,
                    fontSize = responsiveTitleSize(22f, filterTitle),
                    fontWeight = FontWeight.Black,
                    color = NavyDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(24.dp))
                
                listOf("All", "Unread", "Read").forEach { option ->
                    val optionText = when (option) {
                        "All" -> stringResource(R.string.filter_all)
                        "Unread" -> stringResource(R.string.filter_unread)
                        "Read" -> stringResource(R.string.filter_read)
                        else -> option
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { 
                                filterType = option 
                                showFilterSheet = false
                            }
                            .padding(vertical = 16.dp, horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(optionText, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = NavyDark)
                        if (filterType == option) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = PinkPrimary)
                        }
                    }
                    if (option != "Read") {
                        HorizontalDivider(color = Color(0xFFF1F5F9))
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationCard(item: NotificationItem, isRead: Boolean, onClick: () -> Unit) {
    val animatedBgColor by animateColorAsState(
        targetValue = if (isRead) Color.White else Color(0xFFFFF0F5),
        animationSpec = tween(durationMillis = 400),
        label = "notificationBgFade"
    )
    val animatedBorderColor by animateColorAsState(
        targetValue = if (isRead) Color(0xFFF1F5F9) else PinkPrimary.copy(alpha = 0.2f),
        animationSpec = tween(durationMillis = 400),
        label = "notificationBorderFade"
    )
    val animatedIconBg by animateColorAsState(
        targetValue = if (isRead) Color(0xFFF8FAFC) else Color.White,
        animationSpec = tween(durationMillis = 400),
        label = "notificationIconBgFade"
    )
    val animatedIconTint by animateColorAsState(
        targetValue = if (isRead) Color(0xFF94A3B8) else PinkPrimary,
        animationSpec = tween(durationMillis = 400),
        label = "notificationIconTintFade"
    )
    val animatedTextColor by animateColorAsState(
        targetValue = if (isRead) TextLight else NavyDark.copy(alpha = 0.8f),
        animationSpec = tween(durationMillis = 400),
        label = "notificationTextColorFade"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = animatedBgColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, animatedBorderColor)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(animatedIconBg, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Notifications,
                    contentDescription = null,
                    tint = animatedIconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(item.title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = NavyDark)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = item.body,
                    fontSize = 14.sp,
                    color = animatedTextColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 20.sp
                )
            }
        }
    }
}
