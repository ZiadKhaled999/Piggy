package com.oryno.piggy_ledger.ui

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.clerk.api.Clerk
import com.oryno.piggy_ledger.BuildConfig
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.data.ApiClient
import com.oryno.piggy_ledger.data.ApiSyncResult
import com.oryno.piggy_ledger.data.InvitedUserDto
import com.oryno.piggy_ledger.service.ClerkSyncAuthProvider
import com.oryno.piggy_ledger.service.InstallReferrerManager
import java.util.Locale
import kotlin.math.abs

private const val DEFAULT_PLAY_STORE_URL = "https://play.google.com/store/apps/details?id=com.oryno.piggy_ledger"

sealed interface InvitedUsersUiState {
    data object Loading : InvitedUsersUiState
    data class Success(
        val users: List<InvitedUserDto>,
        val totalCount: Int = users.size,
        val referralCode: String? = null
    ) : InvitedUsersUiState
    data object Offline : InvitedUsersUiState
    data object SignedOut : InvitedUsersUiState
    data class Error(val message: String? = null) : InvitedUsersUiState
}

internal data class InvitedUsersResponsiveMetrics(
    val horizontalPad: Dp,
    val cardCornerRadius: Dp,
    val avatarSize: Dp,
    val rowPadH: Dp,
    val rowPadV: Dp,
    val headerTitleSp: Float,
    val summarySp: Float,
    val nameSp: Float,
    val statusSp: Float,
    val emptyTitleSp: Float,
    val emptySubtitleSp: Float,
    val emptyEmblemSize: Dp,
    val showStatusPill: Boolean
)

internal fun computeInvitedUsersMetrics(
    availableWidthDp: Float,
    fontScale: Float = 1f
): InvitedUsersResponsiveMetrics {
    val safeFontScale = fontScale.coerceIn(0.85f, 1.6f)
    val fontDamp = if (safeFontScale > 1.1f) (1.1f / safeFontScale).coerceAtLeast(0.76f) else 1f
    val isUltraCompact = availableWidthDp < 340f
    val isCompact = availableWidthDp < 380f

    return when {
        isUltraCompact -> InvitedUsersResponsiveMetrics(
            horizontalPad = 12.dp,
            cardCornerRadius = 18.dp,
            avatarSize = 40.dp,
            rowPadH = 12.dp,
            rowPadV = 11.dp,
            headerTitleSp = 17f * fontDamp,
            summarySp = 12f * fontDamp,
            nameSp = 13.5f * fontDamp,
            statusSp = 10f * fontDamp,
            emptyTitleSp = 18f * fontDamp,
            emptySubtitleSp = 13f * fontDamp,
            emptyEmblemSize = 68.dp,
            showStatusPill = safeFontScale <= 1.25f
        )
        isCompact -> InvitedUsersResponsiveMetrics(
            horizontalPad = 16.dp,
            cardCornerRadius = 20.dp,
            avatarSize = 44.dp,
            rowPadH = 14.dp,
            rowPadV = 12.dp,
            headerTitleSp = 18.5f * fontDamp,
            summarySp = 12.5f * fontDamp,
            nameSp = 14.5f * fontDamp,
            statusSp = 10.5f * fontDamp,
            emptyTitleSp = 20f * fontDamp,
            emptySubtitleSp = 13.5f * fontDamp,
            emptyEmblemSize = 76.dp,
            showStatusPill = true
        )
        else -> InvitedUsersResponsiveMetrics(
            horizontalPad = 20.dp,
            cardCornerRadius = 22.dp,
            avatarSize = 48.dp,
            rowPadH = 16.dp,
            rowPadV = 14.dp,
            headerTitleSp = 19.5f * fontDamp,
            summarySp = 13f * fontDamp,
            nameSp = 15.5f * fontDamp,
            statusSp = 11f * fontDamp,
            emptyTitleSp = 21f * fontDamp,
            emptySubtitleSp = 14f * fontDamp,
            emptyEmblemSize = 84.dp,
            showStatusPill = true
        )
    }
}

internal fun computeInitials(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        parts.isEmpty() -> "P"
        parts.size == 1 -> parts[0].take(2).uppercase(Locale.ROOT)
        else -> (parts[0].take(1) + parts.last().take(1)).uppercase(Locale.ROOT)
    }
}

@Composable
fun InvitedUsersScreen(
    onBack: () -> Unit,
    initialState: InvitedUsersUiState? = null,
    onShareClick: ((String?) -> Unit)? = null
) {
    val context = LocalContext.current
    val fontScale = LocalDensity.current.fontScale
    var uiState by remember(initialState) {
        mutableStateOf<InvitedUsersUiState>(initialState ?: InvitedUsersUiState.Loading)
    }
    var refreshTick by remember { mutableIntStateOf(0) }

    val appName = stringResource(R.string.app_name)
    val shareLinkHandler: (String?) -> Unit = { referralCode ->
        if (onShareClick != null) {
            onShareClick(referralCode)
        } else {
            InstallReferrerManager.recordGiftShare(context)
            val url = referralCode
                ?.let { runCatching { InstallReferrerManager.buildShareLink(it) }.getOrNull() }
                ?: DEFAULT_PLAY_STORE_URL
            val shareText = context.getString(R.string.gift_piggy_share_text, url)
            try {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, appName)
                    putExtra(Intent.EXTRA_TEXT, shareText)
                }
                context.startActivity(
                    Intent.createChooser(intent, appName).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            } catch (_: Exception) {
            }
        }
    }

    LaunchedEffect(refreshTick, initialState) {
        if (initialState != null) return@LaunchedEffect
        uiState = InvitedUsersUiState.Loading

        if (!isDeviceOnline(context)) {
            uiState = InvitedUsersUiState.Offline
            return@LaunchedEffect
        }

        val apiUrl = BuildConfig.NEON_API_URL
        if (apiUrl.isBlank() || apiUrl.contains("placeholder", ignoreCase = true)) {
            uiState = InvitedUsersUiState.Error()
            return@LaunchedEffect
        }

        val userId = (ClerkSyncAuthProvider.currentUserId() ?: Clerk.user?.id)?.trim().orEmpty()
        if (userId.isEmpty()) {
            uiState = InvitedUsersUiState.SignedOut
            return@LaunchedEffect
        }

        val authHeader = ClerkSyncAuthProvider.fetchAuthHeader(forceRefresh = false)
        if (authHeader.isNullOrBlank()) {
            uiState = InvitedUsersUiState.SignedOut
            return@LaunchedEffect
        }

        uiState = when (val result = ApiClient.fetchInvitedUsers(authHeader)) {
            is ApiSyncResult.Success -> {
                val count = maxOf(result.data.total_count, result.data.invited_users.size)
                val activeCount = result.data.invited_users.count {
                    it.status.equals("qualified", ignoreCase = true) ||
                        it.status.equals("rewarded", ignoreCase = true)
                }
                InstallReferrerManager.saveInvitedStats(context, userId, count, activeCount)
                result.data.referral_code?.let { code ->
                    InstallReferrerManager.saveOwnReferralCode(context, userId, code)
                }
                InvitedUsersUiState.Success(
                    users = result.data.invited_users,
                    totalCount = count,
                    referralCode = result.data.referral_code
                )
            }
            is ApiSyncResult.HttpError -> {
                if (result.code == 401 || result.code == 403) {
                    InvitedUsersUiState.SignedOut
                } else {
                    InvitedUsersUiState.Error(result.message)
                }
            }
            is ApiSyncResult.NetworkError -> {
                if (!isDeviceOnline(context)) InvitedUsersUiState.Offline else InvitedUsersUiState.Error(result.message)
            }
            is ApiSyncResult.ParseError -> InvitedUsersUiState.Error(result.message)
        }
    }

    BackHandler(onBack = onBack)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFFAFAFC))
            .testTag("invited_users_screen")
    ) {
        val metrics = remember(maxWidth, fontScale) {
            computeInvitedUsersMetrics(maxWidth.value, fontScale)
        }

        // Ultra-subtle ambient blush glow at the very top edge
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFFFF1F2).copy(alpha = 0.65f),
                            Color(0xFFFAFAFC).copy(alpha = 0f)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Minimalist Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .padding(horizontal = (metrics.horizontalPad - 4.dp).coerceAtLeast(8.dp), vertical = 6.dp)
                    .height(48.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("invited_users_back_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(Color.White, CircleShape)
                            .border(0.75.dp, Color(0xFFE8ECF2), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back_icon),
                            tint = Color(0xFF0F172A),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.invited_users_title),
                    color = Color(0xFF0F172A),
                    fontSize = metrics.headerTitleSp.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp)
                )

                val showRefresh = uiState !is InvitedUsersUiState.SignedOut && initialState == null
                if (showRefresh) {
                    IconButton(
                        onClick = { refreshTick++ },
                        enabled = uiState !is InvitedUsersUiState.Loading,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("invited_users_refresh_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(Color.White, CircleShape)
                                .border(0.75.dp, Color(0xFFE8ECF2), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.invited_users_refresh_desc),
                                tint = if (uiState is InvitedUsersUiState.Loading) {
                                    Color(0xFFCBD5E1)
                                } else {
                                    Color(0xFF0F172A)
                                },
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.size(48.dp))
                }
            }

            // Content
            when (val state = uiState) {
                is InvitedUsersUiState.Loading -> {
                    InvitedUsersSkeletonList(
                        metrics = metrics,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 560.dp)
                            .padding(horizontal = metrics.horizontalPad, vertical = 14.dp)
                    )
                }

                is InvitedUsersUiState.Success -> {
                    if (state.users.isEmpty()) {
                        MinimalistStatePane(
                            icon = Icons.Outlined.GroupAdd,
                            iconTint = Color(0xFFE11D48),
                            emblemColor = Color(0xFFFFF1F2),
                            emblemBorderColor = Color(0xFFFECDD3).copy(alpha = 0.7f),
                            title = stringResource(R.string.invited_users_empty_title),
                            subtitle = stringResource(R.string.invited_users_empty_subtitle),
                            actionLabel = stringResource(R.string.invited_users_invite_cta),
                            actionIcon = Icons.Rounded.Share,
                            metrics = metrics,
                            testTag = "invited_users_empty_state",
                            actionTestTag = "invited_users_invite_button",
                            onAction = { shareLinkHandler(state.referralCode) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .widthIn(max = 440.dp)
                                .padding(horizontal = metrics.horizontalPad)
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .widthIn(max = 560.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = metrics.horizontalPad, vertical = 12.dp)
                                .testTag("invited_users_list")
                        ) {
                            // Quiet count summary + live pill
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (state.totalCount == 1) {
                                        stringResource(R.string.invited_users_subtitle_one)
                                    } else {
                                        stringResource(R.string.invited_users_subtitle_many, state.totalCount)
                                    },
                                    color = Color(0xFF64748B),
                                    fontSize = metrics.summarySp.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )

                                Spacer(modifier = Modifier.width(8.dp))

                                Row(
                                    modifier = Modifier
                                        .background(Color(0xFFF0FDF4), RoundedCornerShape(100.dp))
                                        .border(0.75.dp, Color(0xFFBBF7D0), RoundedCornerShape(100.dp))
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .background(Color(0xFF16A34A), CircleShape)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = stringResource(R.string.invited_users_online_badge),
                                        color = Color(0xFF15803D),
                                        fontSize = (metrics.statusSp).sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            // Clean grouped white card
                            Surface(
                                shape = RoundedCornerShape(metrics.cardCornerRadius),
                                color = Color.White,
                                border = BorderStroke(0.75.dp, Color(0xFFE8ECF2)),
                                shadowElevation = 0.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    state.users.forEachIndexed { index, friend ->
                                        InvitedUserRow(
                                            user = friend,
                                            metrics = metrics
                                        )
                                        if (index < state.users.lastIndex) {
                                            HorizontalDivider(
                                                thickness = 0.75.dp,
                                                color = Color(0xFFF1F5F9),
                                                modifier = Modifier.padding(
                                                    start = metrics.rowPadH + metrics.avatarSize + 12.dp,
                                                    end = metrics.rowPadH
                                                )
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            // Subtle bottom invite CTA
                            Button(
                                onClick = { shareLinkHandler(state.referralCode) },
                                shape = RoundedCornerShape(100.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF0F172A),
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("invited_users_share_more_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.invited_users_invite_cta),
                                    fontSize = metrics.nameSp.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.height(20.dp))
                        }
                    }
                }

                is InvitedUsersUiState.Offline -> {
                    MinimalistStatePane(
                        icon = Icons.Outlined.CloudOff,
                        iconTint = Color(0xFF475569),
                        emblemColor = Color(0xFFF1F5F9),
                        emblemBorderColor = Color(0xFFE2E8F0),
                        title = stringResource(R.string.invited_users_offline_title),
                        subtitle = stringResource(R.string.invited_users_offline_subtitle),
                        actionLabel = stringResource(R.string.invited_users_retry),
                        actionIcon = Icons.Rounded.Refresh,
                        metrics = metrics,
                        testTag = "invited_users_offline_state",
                        actionTestTag = "invited_users_retry_button",
                        onAction = { refreshTick++ },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .widthIn(max = 440.dp)
                            .padding(horizontal = metrics.horizontalPad)
                    )
                }

                is InvitedUsersUiState.SignedOut -> {
                    MinimalistStatePane(
                        icon = Icons.Outlined.PersonOutline,
                        iconTint = Color(0xFF475569),
                        emblemColor = Color(0xFFF1F5F9),
                        emblemBorderColor = Color(0xFFE2E8F0),
                        title = stringResource(R.string.invited_users_signed_out_title),
                        subtitle = stringResource(R.string.invited_users_signed_out_subtitle),
                        actionLabel = null,
                        actionIcon = null,
                        metrics = metrics,
                        testTag = "invited_users_signed_out_state",
                        actionTestTag = null,
                        onAction = null,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .widthIn(max = 440.dp)
                            .padding(horizontal = metrics.horizontalPad)
                    )
                }

                is InvitedUsersUiState.Error -> {
                    MinimalistStatePane(
                        icon = Icons.Outlined.ErrorOutline,
                        iconTint = Color(0xFFE11D48),
                        emblemColor = Color(0xFFFFF1F2),
                        emblemBorderColor = Color(0xFFFECDD3).copy(alpha = 0.7f),
                        title = stringResource(R.string.invited_users_error_title),
                        subtitle = stringResource(R.string.invited_users_error_subtitle),
                        actionLabel = stringResource(R.string.invited_users_retry),
                        actionIcon = Icons.Rounded.Refresh,
                        metrics = metrics,
                        testTag = "invited_users_error_state",
                        actionTestTag = "invited_users_retry_button",
                        onAction = { refreshTick++ },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .widthIn(max = 440.dp)
                            .padding(horizontal = metrics.horizontalPad)
                    )
                }
            }
        }
    }
}

@Composable
private fun InvitedUserRow(
    user: InvitedUserDto,
    metrics: InvitedUsersResponsiveMetrics
) {
    val fallbackName = stringResource(R.string.invited_users_fallback_name)
    val displayName = user.name.trim().ifBlank { fallbackName }
    val statusNormalized = user.status.trim().lowercase(Locale.ROOT)
    val (statusLabel, statusBg, statusFg) = when (statusNormalized) {
        "rewarded" -> Triple(
            stringResource(R.string.invited_users_status_rewarded),
            Color(0xFFECFDF5),
            Color(0xFF047857)
        )
        "qualified" -> Triple(
            stringResource(R.string.invited_users_status_qualified),
            Color(0xFFFFF1F2),
            Color(0xFFBE123C)
        )
        else -> Triple(
            stringResource(R.string.invited_users_status_pending),
            Color(0xFFF8FAFC),
            Color(0xFF64748B)
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = metrics.rowPadH, vertical = metrics.rowPadV)
            .testTag("invited_user_row_${user.id.ifBlank { displayName }}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        InvitedUserAvatar(
            name = displayName,
            avatarUrl = user.avatar_url,
            seed = user.id.ifBlank { displayName },
            size = metrics.avatarSize
        )

        Spacer(modifier = Modifier.width(12.dp))

        Text(
            text = displayName,
            color = Color(0xFF0F172A),
            fontSize = metrics.nameSp.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        if (metrics.showStatusPill) {
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .background(statusBg, RoundedCornerShape(100.dp))
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(
                    text = statusLabel,
                    color = statusFg,
                    fontSize = metrics.statusSp.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun InvitedUserAvatar(
    name: String,
    avatarUrl: String?,
    seed: String,
    size: Dp
) {
    val palettePairs = remember {
        listOf(
            Color(0xFFFFF1F2) to Color(0xFFE11D48),
            Color(0xFFF0F9FF) to Color(0xFF0284C7),
            Color(0xFFF5F3FF) to Color(0xFF7C3AED),
            Color(0xFFECFDF5) to Color(0xFF059669),
            Color(0xFFFFFBEB) to Color(0xFFD97706),
            Color(0xFFF1F5F9) to Color(0xFF334155)
        )
    }
    val (bg, fg) = remember(seed) {
        palettePairs[abs(seed.hashCode()) % palettePairs.size]
    }
    val initials = remember(name) { computeInitials(name) }

    val cleanUrl = avatarUrl?.trim().takeIf { !it.isNullOrBlank() && (it.startsWith("https://") || it.startsWith("http://")) }

    if (cleanUrl == null) {
        InitialsAvatarCircle(
            initials = initials,
            bg = bg,
            fg = fg,
            size = size
        )
    } else {
        SubcomposeAsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(cleanUrl)
                .crossfade(true)
                .build(),
            contentDescription = name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .border(0.75.dp, Color(0xFFE8ECF2), CircleShape),
            loading = {
                InitialsAvatarCircle(initials = initials, bg = bg, fg = fg, size = size)
            },
            error = {
                InitialsAvatarCircle(initials = initials, bg = bg, fg = fg, size = size)
            }
        )
    }
}

@Composable
private fun InitialsAvatarCircle(
    initials: String,
    bg: Color,
    fg: Color,
    size: Dp
) {
    Box(
        modifier = Modifier
            .size(size)
            .background(bg, CircleShape)
            .border(0.75.dp, fg.copy(alpha = 0.14f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials,
            color = fg,
            fontSize = (size.value * 0.34f).sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun MinimalistStatePane(
    icon: ImageVector,
    iconTint: Color,
    emblemColor: Color,
    emblemBorderColor: Color,
    title: String,
    subtitle: String,
    actionLabel: String?,
    actionIcon: ImageVector?,
    metrics: InvitedUsersResponsiveMetrics,
    testTag: String,
    actionTestTag: String?,
    onAction: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(vertical = 32.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(metrics.emptyEmblemSize)
                .background(emblemColor, CircleShape)
                .border(1.dp, emblemBorderColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(metrics.emptyEmblemSize * 0.42f)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = title,
            color = Color(0xFF0F172A),
            fontSize = metrics.emptyTitleSp.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = subtitle,
            color = Color(0xFF64748B),
            fontSize = metrics.emptySubtitleSp.sp,
            fontWeight = FontWeight.Normal,
            lineHeight = (metrics.emptySubtitleSp * 1.45f).sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        )

        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(26.dp))
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(100.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF0F172A),
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 28.dp, vertical = 14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .then(if (actionTestTag != null) Modifier.testTag(actionTestTag) else Modifier)
            ) {
                if (actionIcon != null) {
                    Icon(
                        imageVector = actionIcon,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = actionLabel,
                    fontSize = metrics.nameSp.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun InvitedUsersSkeletonList(
    metrics: InvitedUsersResponsiveMetrics,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "InvitedSkeletonPulse")
    val pulseAlpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "PulseAlpha"
    )

    Surface(
        shape = RoundedCornerShape(metrics.cardCornerRadius),
        color = Color.White,
        border = BorderStroke(0.75.dp, Color(0xFFE8ECF2)),
        shadowElevation = 0.dp,
        modifier = modifier.testTag("invited_users_loading")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            repeat(4) { index ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = metrics.rowPadH, vertical = metrics.rowPadV)
                        .alpha(pulseAlpha),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(metrics.avatarSize)
                            .background(Color(0xFFF1F5F9), CircleShape)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(14.dp)
                            .padding(end = if (index % 2 == 0) 56.dp else 92.dp)
                            .background(Color(0xFFF1F5F9), RoundedCornerShape(100.dp))
                    )
                    if (metrics.showStatusPill) {
                        Box(
                            modifier = Modifier
                                .width(52.dp)
                                .height(22.dp)
                                .background(Color(0xFFF1F5F9), RoundedCornerShape(100.dp))
                        )
                    }
                }
                if (index < 3) {
                    HorizontalDivider(
                        thickness = 0.75.dp,
                        color = Color(0xFFF1F5F9),
                        modifier = Modifier.padding(
                            start = metrics.rowPadH + metrics.avatarSize + 12.dp,
                            end = metrics.rowPadH
                        )
                    )
                }
            }
        }
    }
}

private fun isDeviceOnline(context: Context): Boolean {
    return try {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    } catch (_: Throwable) {
        false
    }
}
