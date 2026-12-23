
package com.oryno.piggy_ledger.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag

import android.content.Intent

import android.net.Uri

import android.widget.Toast

import androidx.activity.compose.rememberLauncherForActivityResult

import androidx.activity.result.contract.ActivityResultContracts

import androidx.appcompat.app.AppCompatDelegate

import com.oryno.piggy_ledger.BuildConfig
import androidx.compose.foundation.Image

import androidx.compose.foundation.background

import androidx.compose.foundation.border

import androidx.compose.foundation.clickable

import androidx.compose.foundation.rememberScrollState

import androidx.compose.foundation.verticalScroll

import androidx.compose.foundation.horizontalScroll

import androidx.compose.foundation.layout.*

import androidx.compose.foundation.shape.CircleShape

import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.material.icons.Icons

import androidx.compose.material.icons.automirrored.filled.ArrowBack

import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight

import androidx.compose.material.icons.filled.OpenInNew

import androidx.compose.material.icons.filled.Star

import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Star

import androidx.compose.material.icons.filled.Security

import androidx.compose.material.icons.filled.Inbox

import androidx.compose.material.icons.filled.TableChart

import androidx.compose.material.icons.filled.Article

import androidx.compose.material.icons.filled.Backup

import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.DeleteOutline

import androidx.compose.foundation.lazy.LazyColumn

import androidx.compose.foundation.lazy.LazyRow

import androidx.compose.material3.*

import androidx.compose.runtime.*

import kotlinx.coroutines.launch

import kotlinx.coroutines.delay

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import androidx.compose.ui.Alignment

import androidx.compose.ui.Modifier

import androidx.compose.ui.draw.clip

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape

import androidx.compose.ui.layout.ContentScale

import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext

import androidx.compose.ui.res.painterResource

import androidx.compose.ui.res.stringResource

import androidx.compose.ui.text.font.FontWeight

import androidx.compose.ui.unit.dp

import androidx.compose.ui.unit.sp

import androidx.compose.ui.text.input.PasswordVisualTransformation

import androidx.compose.ui.text.input.KeyboardType

import androidx.compose.foundation.text.KeyboardOptions

import androidx.core.os.LocaleListCompat

import androidx.compose.ui.graphics.Brush

import androidx.compose.ui.graphics.Path

import androidx.compose.ui.graphics.StrokeCap

import androidx.compose.ui.graphics.StrokeJoin

import androidx.compose.ui.graphics.drawscope.Stroke

import androidx.compose.ui.draw.shadow

import androidx.compose.ui.geometry.Offset

import androidx.compose.foundation.Canvas

import androidx.compose.material.icons.filled.Verified

import androidx.compose.material.icons.filled.AutoAwesome

import androidx.compose.material.icons.filled.Settings

import androidx.compose.material.icons.filled.Check

import androidx.compose.material.icons.filled.Close

import androidx.compose.material.icons.filled.Stars

import androidx.compose.material.icons.filled.CheckCircle

import androidx.compose.material.icons.filled.Analytics

import androidx.compose.material.icons.filled.Lock

import androidx.compose.foundation.gestures.detectDragGestures

import androidx.compose.ui.input.pointer.pointerInput

import androidx.compose.ui.layout.onSizeChanged

import androidx.compose.ui.unit.IntOffset

import kotlin.math.roundToInt

import androidx.compose.animation.core.spring

import androidx.compose.animation.core.Spring

import androidx.compose.animation.core.Animatable

import androidx.compose.material.icons.automirrored.filled.ArrowForward

import androidx.compose.material.icons.filled.Visibility

import androidx.compose.material.icons.filled.VisibilityOff

import androidx.compose.material.icons.filled.Info

import androidx.compose.material.icons.filled.StarBorder

import androidx.compose.material.icons.filled.Add

import androidx.compose.material.icons.filled.Search

import androidx.compose.material.icons.filled.Tag

import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.activity.compose.BackHandler
import android.os.Build

import androidx.compose.foundation.lazy.items

import androidx.compose.ui.draw.rotate

import com.oryno.piggy_ledger.R

import com.oryno.piggy_ledger.ui.theme.NavyDark

import com.oryno.piggy_ledger.ui.theme.PinkPrimary

import com.oryno.piggy_ledger.ui.theme.TextLight

import com.oryno.piggy_ledger.ui.theme.AccentBlue
import com.oryno.piggy_ledger.analytics.PiggyAnalytics
import com.oryno.piggy_ledger.analytics.piggyAutocaptureIgnore
import com.oryno.piggy_ledger.analytics.piggyReplayMask

@Composable
fun SettingsScreen(
    viewModel: PiggyLedgerViewModel,
    initialMode: SettingsMode = SettingsMode.MAIN,
    onNavigateToPendingTransactions: () -> Unit,
    onBackClick: (() -> Unit)? = null,
    onSignOutClick: (() -> Unit)? = null
) {
    var modeStack by remember(initialMode) { mutableStateOf(listOf(initialMode)) }
    val settingsMode = modeStack.lastOrNull() ?: SettingsMode.MAIN
    val context = LocalContext.current

    LaunchedEffect(settingsMode) {
        val modeKey = settingsMode.name.lowercase()
        PiggyAnalytics.trackScreen("settings_$modeKey")
        PiggyAnalytics.trackEvent("settings_mode_viewed", mapOf("mode" to modeKey))
    }

    val navigateBack: () -> Unit = {
        if (modeStack.size > 1) {
            modeStack = modeStack.dropLast(1)
        } else {
            onBackClick?.invoke()
        }
    }

    val navigateTo: (SettingsMode) -> Unit = { newMode ->
        modeStack = modeStack + newMode
    }

    BackHandler(enabled = true) {
        navigateBack()
    }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let {
            viewModel.exportData { jsonString ->
                try {
                    context.contentResolver.openOutputStream(it)?.use { stream ->
                        stream.write(jsonString.toByteArray())
                    }
                    com.oryno.piggy_ledger.ui.ToastUtil.show(context, context.getString(R.string.export_success), Toast.LENGTH_SHORT)
                } catch (e: Exception) {
                    com.oryno.piggy_ledger.ui.ToastUtil.show(context, context.getString(R.string.export_failed, e.message ?: ""), Toast.LENGTH_LONG)
                }
            }
        }
    }

    val responsive = rememberResponsiveSpec()
    val usesShellPadding = settingsMode != SettingsMode.PRO &&
        settingsMode != SettingsMode.PROFILE &&
        settingsMode != SettingsMode.BACKUP &&
        settingsMode != SettingsMode.FEEDBACK &&
        settingsMode != SettingsMode.RATING &&
        settingsMode != SettingsMode.BIOMETRIC_LOCK &&
        settingsMode != SettingsMode.LOCK_TIMEOUT &&
        settingsMode != SettingsMode.SCREEN_PROTECTION &&
        settingsMode != SettingsMode.APP_LOGOS

    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (usesShellPadding) {
                    Modifier
                        .statusBarsPadding()
                        .padding(horizontal = if (responsive.width <= 360.dp) 16.dp else responsive.horizontalPadding)
                } else {
                    Modifier
                }
            )
    ) {
        if (usesShellPadding) {
            Spacer(modifier = Modifier.height(if (responsive.isCompactHeight) 8.dp else 12.dp))
        }
        
        when (settingsMode) {
            SettingsMode.MAIN -> {
                val syncRejections by viewModel.syncRejections.collectAsStateWithLifecycle()
                android.util.Log.d("SettingsScreen", "Showing SettingsMainContent")
                Text(
                    stringResource(R.string.settings),
                    fontSize = responsiveTextSize(32f, stringResource(R.string.settings), minSp = 24f),
                    fontWeight = FontWeight.Bold,
                    color = NavyDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                
                Spacer(modifier = Modifier.height(24.dp))
                
                SettingsMainContent(
                    syncRejections = syncRejections,
                    onModeChange = { targetMode ->
                        navigateTo(targetMode)
                    },
                    onNavigateToPendingTransactions = onNavigateToPendingTransactions,
                    onSignOutClick = onSignOutClick
                )
            }
            else -> {
                android.util.Log.d("SettingsScreen", "Showing DetailSettingsView with mode: $settingsMode")
                DetailSettingsView(
                    mode = settingsMode,
                    viewModel = viewModel,
                    onBack = navigateBack,
                    onNavigate = navigateTo,
                    createDocumentLauncher = createDocumentLauncher
                )
            }
        }
    }
}

@Composable
fun SettingsMainContent(
    syncRejections: List<com.oryno.piggy_ledger.data.SyncRejectionEntity> = emptyList(),
    onModeChange: (SettingsMode) -> Unit,
    onNavigateToPendingTransactions: () -> Unit,
    onSignOutClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (syncRejections.isNotEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sync_rejections_banner"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF2F2)),
                border = BorderStroke(1.dp, Color(0xFFFCA5A5))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = stringResource(R.string.sync_rejected_title, syncRejections.size),
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = Color(0xFF991B1B)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.sync_rejected_subtitle),
                        fontSize = 12.sp,
                        color = Color(0xFF7F1D1D)
                    )
                    syncRejections.take(3).forEach { rej ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "• ${rej.tableName}: ${rej.reason}",
                            fontSize = 11.5.sp,
                            color = Color(0xFF991B1B),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        SettingsItem(
            title = stringResource(R.string.pending_transactions),
            iconRes = R.drawable.img_pending_empty,
            onClick = {
                PiggyAnalytics.trackEvent("settings_item_clicked", mapOf("item" to "pending_transactions"))
                onNavigateToPendingTransactions()
            }
        )

        SettingsItem(
            title = stringResource(R.string.account_identifiers),
            iconRes = R.drawable.ic_nav_accounts,
            onClick = {
                android.util.Log.d("SettingsMainContent", "Account Identifiers clicked")
                PiggyAnalytics.trackEvent("settings_item_clicked", mapOf("item" to "account_identifiers"))
                onModeChange(SettingsMode.ACCOUNT_IDENTIFIERS)
            }
        )

        SettingsItem(
            title = stringResource(R.string.notification_parser_title),
            iconRes = R.drawable.img_settings_security,
            onClick = {
                PiggyAnalytics.trackEvent("settings_item_clicked", mapOf("item" to "notification_parser"))
                onModeChange(SettingsMode.NOTIFICATION_PARSING)
            }
        )

        SettingsItem(
            title = stringResource(R.string.language),
            iconRes = R.drawable.img_settings_language,
            onClick = {
                PiggyAnalytics.trackEvent("settings_item_clicked", mapOf("item" to "language"))
                onModeChange(SettingsMode.LANGUAGE)
            }
        )
        
        SettingsItem(
            title = stringResource(R.string.give_feedback),
            iconRes = R.drawable.img_settings_feedback,
            onClick = {
                PiggyAnalytics.trackEvent("settings_item_clicked", mapOf("item" to "feedback"))
                onModeChange(SettingsMode.FEEDBACK)
            }
        )
        
        SettingsItem(
            title = stringResource(R.string.rate_app),
            iconRes = R.drawable.img_settings_rate,
            onClick = {
                PiggyAnalytics.trackEvent("settings_item_clicked", mapOf("item" to "rate_app"))
                onModeChange(SettingsMode.RATING)
            }
        )
        
        SettingsItem(
            title = stringResource(R.string.backup_data),
            iconRes = R.drawable.img_settings_backup,
            onClick = {
                PiggyAnalytics.trackEvent("settings_item_clicked", mapOf("item" to "backup"))
                onModeChange(SettingsMode.BACKUP)
            }
        )

        SettingsItem(
            title = stringResource(R.string.security),
            iconRes = R.drawable.img_settings_security,
            onClick = {
                PiggyAnalytics.trackEvent("settings_item_clicked", mapOf("item" to "security"))
                onModeChange(SettingsMode.SECURITY)
            }
        )
        
        SettingsItem(
            title = stringResource(R.string.piggy_ledger_pro),
            iconRes = R.drawable.piggy_pro,
            iconVector = null,
            onClick = {
                PiggyAnalytics.trackEvent("settings_item_clicked", mapOf("item" to "pro"))
                onModeChange(SettingsMode.PRO)
            }
        )

        onSignOutClick?.let { onSignOut ->
            SettingsItem(
                title = stringResource(R.string.auth_sign_out),
                iconRes = null,
                iconVector = Icons.Default.Logout,
                onClick = {
                    PiggyAnalytics.trackEvent("settings_item_clicked", mapOf("item" to "sign_out"))
                    onSignOut()
                }
            )
        }
        
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
fun SettingsItem(
    title: String,
    iconRes: Int?,
    iconVector: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PinkPrimary.copy(alpha = 0.03f)),
        border = androidx.compose.foundation.BorderStroke(1.5.dp, PinkPrimary.copy(alpha = 0.2f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (iconRes != null || iconVector != null) 12.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (iconRes != null) {
                Image(
                    painter = painterResource(id = iconRes),
                    contentDescription = null,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop
                )
                Spacer(modifier = Modifier.width(16.dp))
            } else if (iconVector != null) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(PinkPrimary.copy(alpha = 0.1f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = iconVector,
                        contentDescription = null,
                        tint = PinkPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
            }
            Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = NavyDark, modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = TextLight)
        }
    }
}

@Composable
fun DetailSettingsView(
    mode: SettingsMode,
    viewModel: PiggyLedgerViewModel,
    onBack: () -> Unit,
    onNavigate: (SettingsMode) -> Unit = {},
    createDocumentLauncher: androidx.activity.result.ActivityResultLauncher<String>
) {
    android.util.Log.d("DetailSettingsView", "Entering DetailSettingsView with mode: $mode")
    val context = LocalContext.current
    val isPremium by viewModel.isPremium.collectAsState()

    if (mode == SettingsMode.PRO) {
        PiggyLedgerProView(
            viewModel = viewModel,
            onNavigateToAppLogos = { onNavigate(SettingsMode.APP_LOGOS) },
            onNavigateToBackup = { onNavigate(SettingsMode.BACKUP) },
            onClose = onBack
        )
        return
    }
    
    if (mode == SettingsMode.PROFILE) {
        Box(modifier = Modifier.fillMaxSize()) {
            ProfileSettingsView(viewModel = viewModel)
            
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 16.dp, end = 24.dp, top = 12.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("profile_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.back_icon),
                        tint = NavyDark
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                val profileTitle = stringResource(R.string.profile_title)
                Text(
                    text = profileTitle,
                    fontSize = responsiveTitleSize(20f, profileTitle),
                    fontWeight = FontWeight.Bold,
                    color = NavyDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        return
    }

    if (mode == SettingsMode.BACKUP) {
        BackupSettingsView(
            viewModel = viewModel,
            isPremium = isPremium,
            createJsonLauncher = createDocumentLauncher,
            onBack = onBack,
            onUpgradeClick = {
                viewModel.openPaywall(
                    startFeatureId = com.oryno.piggy_ledger.ui.paywall.PaywallFeatureIds.DATA_EXPORT,
                    reason = com.oryno.piggy_ledger.ui.paywall.PaywallReason.GATED_TAP
                )
            }
        )
        return
    }

    if (mode == SettingsMode.FEEDBACK) {
        FeedbackSettingsView(
            viewModel = viewModel,
            onBack = onBack
        )
        return
    }

    if (mode == SettingsMode.NOTIFICATION_PARSING) {
        NotificationParserSettingsView(viewModel = viewModel, onBack = onBack)
        return
    }

    if (mode == SettingsMode.RATING) {
        RateAppView(
            onBack = onBack,
            onNavigateToFeedback = { onNavigate(SettingsMode.FEEDBACK) }
        )
        return
    }

    if (mode == SettingsMode.BIOMETRIC_LOCK) {
        BiometricLockSetupScreen(
            viewModel = viewModel,
            onBack = onBack
        )
        return
    }

    if (mode == SettingsMode.LOCK_TIMEOUT) {
        LockTimeoutSetupScreen(
            viewModel = viewModel,
            onBack = onBack
        )
        return
    }

    if (mode == SettingsMode.SCREEN_PROTECTION) {
        ScreenProtectionSetupScreen(
            viewModel = viewModel,
            onBack = onBack
        )
        return
    }

    if (mode == SettingsMode.APP_LOGOS) {
        AppLogosScreen(
            viewModel = viewModel,
            onBack = onBack
        )
        return
    }
    
    var showManageCustomKeywordsSheet by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back_icon),
                    tint = NavyDark
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            val detailHeaderTitle = when (mode) {
                SettingsMode.LANGUAGE -> stringResource(R.string.language)
                SettingsMode.CURRENCY -> stringResource(R.string.currency)
                SettingsMode.FEEDBACK -> stringResource(R.string.community_feedback)
                SettingsMode.RATING -> stringResource(R.string.rate_app_title)
                SettingsMode.BACKUP -> stringResource(R.string.backup_data_title)
                SettingsMode.SECURITY -> stringResource(R.string.security)
                SettingsMode.PRO -> stringResource(R.string.piggy_ledger_pro)
                SettingsMode.ACCOUNT_IDENTIFIERS -> stringResource(R.string.account_identifiers)
                SettingsMode.PROFILE -> stringResource(R.string.profile_title)
                else -> ""
            }
            Text(
                text = detailHeaderTitle,
                fontSize = responsiveTitleSize(20f, detailHeaderTitle),
                fontWeight = FontWeight.Bold,
                color = NavyDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (mode == SettingsMode.ACCOUNT_IDENTIFIERS) {
                IconButton(onClick = {
                    PiggyAnalytics.trackEvent("manage_custom_keywords_opened")
                    showManageCustomKeywordsSheet = true
                }) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = stringResource(R.string.manage_custom_keywords),
                        tint = NavyDark
                    )
                }
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))

        when (mode) {

            SettingsMode.CURRENCY -> {
                CurrencySettingsView(viewModel = viewModel, onBack = onBack)
            }
            SettingsMode.LANGUAGE -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(110.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_settings_language),
                            contentDescription = stringResource(R.string.language_illustration),
                            modifier = Modifier
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(16.dp)),
                            contentScale = ContentScale.Fit
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(12.dp))

                    val savedLang by viewModel.appLanguage.collectAsStateWithLifecycle()
                    val currentLocale = AppCompatDelegate.getApplicationLocales().toLanguageTags()
                    val effectiveLocale = if (!savedLang.isNullOrBlank()) savedLang!! else currentLocale
                    val languageContext = LocalContext.current

                    val isEnglishSelected = effectiveLocale.startsWith("en")
                    val isArabicSelected = (effectiveLocale.startsWith("ar") && !effectiveLocale.contains("EG")) ||
                        (effectiveLocale.isEmpty() && java.util.Locale.getDefault().language == "ar")
                    val isEgyptianSelected = effectiveLocale.contains("ar-EG")

                    fun switchLanguageAndRestart(lang: String, alreadySelected: Boolean) {
                        if (alreadySelected) return
                        PiggyAnalytics.trackEvent("language_changed", mapOf("language" to lang, "source" to "settings"))
                        viewModel.setAppLanguage(lang) {
                            restartAppProcess(languageContext)
                        }
                    }

                    PiggyInfoNoteBanner(
                        text = stringResource(R.string.language_restart_note),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp)
                            .testTag("language_restart_note_banner")
                    )

                    SettingsLanguageOption(
                        title = stringResource(id = R.string.english),
                        subtitle = stringResource(id = R.string.united_states),
                        flagResId = R.drawable.ic_flag_us,
                        isSelected = isEnglishSelected,
                        onClick = { switchLanguageAndRestart("en", isEnglishSelected) }
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    SettingsLanguageOption(
                        title = stringResource(id = R.string.arabic),
                        subtitle = stringResource(id = R.string.saudi_arabia),
                        flagResId = R.drawable.ic_flag_sa,
                        isSelected = isArabicSelected,
                        onClick = { switchLanguageAndRestart("ar", isArabicSelected) }
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    SettingsLanguageOption(
                        title = stringResource(id = R.string.egyptian),
                        subtitle = stringResource(id = R.string.egypt),
                        flagResId = R.drawable.ic_flag_eg,
                        isSelected = isEgyptianSelected,
                        onClick = { switchLanguageAndRestart("ar-EG", isEgyptianSelected) }
                    )
                }
            }
            SettingsMode.SECURITY -> {
                SecuritySettingsView(
                    viewModel = viewModel,
                    onNavigate = onNavigate
                )
            }
            SettingsMode.ACCOUNT_IDENTIFIERS -> {
                android.util.Log.d("DetailSettingsView", "Calling AccountIdentifiersView")
                AccountIdentifiersView(
                    viewModel = viewModel,
                    onOpenManageKeywords = { showManageCustomKeywordsSheet = true }
                )
            }
            else -> {}
        }

        if (showManageCustomKeywordsSheet) {
            ManageCustomKeywordsBottomSheet(
                viewModel = viewModel,
                onDismiss = { showManageCustomKeywordsSheet = false }
            )
        }
    }
}

@Composable
fun SecuritySettingsView(
    viewModel: PiggyLedgerViewModel,
    onNavigate: (SettingsMode) -> Unit
) {
    val isBiometricEnabled by viewModel.isBiometricLockEnabled.collectAsStateWithLifecycle()
    val isScreenshotProtected by viewModel.isScreenshotProtectionEnabled.collectAsStateWithLifecycle()
    val lockTimeout by viewModel.lockTimeoutSeconds.collectAsStateWithLifecycle()

    SecuritySettingsContent(
        isBiometricEnabled = isBiometricEnabled,
        isScreenshotProtected = isScreenshotProtected,
        lockTimeoutSeconds = lockTimeout,
        onNavigateToTimeout = {
            PiggyAnalytics.trackSecurityEvent("open_timeout")
            onNavigate(SettingsMode.LOCK_TIMEOUT)
        },
        onNavigateToBiometric = {
            PiggyAnalytics.trackSecurityEvent("open_biometric")
            onNavigate(SettingsMode.BIOMETRIC_LOCK)
        },
        onNavigateToScreenProtection = {
            PiggyAnalytics.trackSecurityEvent("open_screen_protection")
            onNavigate(SettingsMode.SCREEN_PROTECTION)
        }
    )
}

@Composable
fun SecuritySettingsContent(
    isBiometricEnabled: Boolean,
    isScreenshotProtected: Boolean,
    lockTimeoutSeconds: Long,
    onNavigateToTimeout: () -> Unit,
    onNavigateToBiometric: () -> Unit,
    onNavigateToScreenProtection: () -> Unit,
    modifier: Modifier = Modifier
) {
    val responsive = rememberResponsiveSpec()
    val heroHeight = responsive.dp(156f, min = 116f, max = 180f)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(if (responsive.isCompactHeight) 12.dp else 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Hero Image
        Card(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_settings_security),
                contentDescription = null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(heroHeight),
                contentScale = ContentScale.Crop
            )
        }

        Spacer(modifier = Modifier.height(if (responsive.isCompactHeight) 2.dp else 6.dp))

        // Lock Timeout Card -> Opens dedicated timeout page
        SecurityClickItem(
            title = stringResource(R.string.lock_timeout),
            description = stringResource(R.string.lock_timeout_desc),
            value = formatTimeout(lockTimeoutSeconds),
            icon = Icons.Outlined.Schedule,
            onClick = onNavigateToTimeout,
            modifier = Modifier
                .widthIn(max = 600.dp)
                .testTag("security_lock_timeout_card")
        )

        // Biometric Lock Card -> Opens dedicated biometric setup page
        SecurityClickItem(
            title = stringResource(R.string.biometric_lock),
            description = stringResource(R.string.biometric_lock_desc),
            value = stringResource(
                if (isBiometricEnabled) R.string.security_status_enabled else R.string.security_status_disabled
            ),
            icon = Icons.Default.Fingerprint,
            onClick = onNavigateToBiometric,
            modifier = Modifier
                .widthIn(max = 600.dp)
                .testTag("security_biometric_lock_card")
        )

        // Screen Protection Card -> Opens dedicated screen protection page
        SecurityClickItem(
            title = stringResource(R.string.screenshot_protection),
            description = stringResource(R.string.screenshot_protection_desc),
            value = stringResource(
                if (isScreenshotProtected) R.string.security_status_enabled else R.string.security_status_disabled
            ),
            icon = Icons.Outlined.VisibilityOff,
            onClick = onNavigateToScreenProtection,
            modifier = Modifier
                .widthIn(max = 600.dp)
                .testTag("security_screen_protection_card")
        )
    }
}

@Composable
fun SecurityClickItem(
    title: String,
    description: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val responsive = rememberResponsiveSpec()
    val isNarrow = responsive.width <= 360.dp
    val cardHorizontalPad = if (isNarrow) 14.dp else 16.dp
    val cardVerticalPad = if (isNarrow) 13.dp else 15.dp
    val iconContainerSize = if (responsive.isTinyWidth) 40.dp else 44.dp
    val iconGap = if (isNarrow) 12.dp else 14.dp

    Card(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFAFBFC)),
        border = BorderStroke(1.dp, Color(0xFFEAEFF5))
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = cardHorizontalPad, vertical = cardVerticalPad)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(iconContainerSize)
                    .background(Color(0xFFF2F4F7), RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color(0xFF0F172A),
                    modifier = Modifier.size(if (responsive.isTinyWidth) 19.dp else 21.dp)
                )
            }
            Spacer(modifier = Modifier.width(iconGap))
            Column(modifier = Modifier.weight(1f)) {
                SecurityTitleBadgeRow(
                    modifier = Modifier.fillMaxWidth(),
                    title = {
                        Text(
                            text = title,
                            fontSize = responsive.sp(15.5f, min = 13.5f, max = 16.5f),
                            lineHeight = responsive.sp(20f, min = 18f, max = 22f),
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    badge = {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFFFFF1F2),
                            border = BorderStroke(1.dp, Color(0xFFFDA4AF).copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = value,
                                fontSize = responsive.sp(12.5f, min = 11f, max = 13.5f),
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFE11D48),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }
                )
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = description,
                    fontSize = responsive.sp(13f, min = 11.5f, max = 14f),
                    lineHeight = responsive.sp(18f, min = 16f, max = 20f),
                    color = Color(0xFF64748B),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = Color(0xFF94A3B8),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SecurityTitleBadgeRow(
    modifier: Modifier = Modifier,
    title: @Composable () -> Unit,
    badge: @Composable () -> Unit
) {
    androidx.compose.ui.layout.Layout(
        content = {
            title()
            badge()
        },
        modifier = modifier
    ) { measurables, constraints ->
        val looseConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val hGap = 8.dp.roundToPx()
        val vGap = 6.dp.roundToPx()

        val titlePlaceable = measurables[0].measure(looseConstraints)
        val badgePlaceable = measurables[1].measure(looseConstraints)

        val fitsOnOneLine = titlePlaceable.width + hGap + badgePlaceable.width <= constraints.maxWidth
        val layoutWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else maxOf(
            constraints.minWidth,
            titlePlaceable.width + hGap + badgePlaceable.width
        )

        if (fitsOnOneLine) {
            val rowHeight = maxOf(titlePlaceable.height, badgePlaceable.height)
            layout(layoutWidth, rowHeight) {
                titlePlaceable.placeRelative(
                    x = 0,
                    y = (rowHeight - titlePlaceable.height) / 2
                )
                badgePlaceable.placeRelative(
                    x = (layoutWidth - badgePlaceable.width).coerceAtLeast(0),
                    y = (rowHeight - badgePlaceable.height) / 2
                )
            }
        } else {
            val totalHeight = titlePlaceable.height + vGap + badgePlaceable.height
            layout(layoutWidth, totalHeight) {
                titlePlaceable.placeRelative(x = 0, y = 0)
                badgePlaceable.placeRelative(x = 0, y = titlePlaceable.height + vGap)
            }
        }
    }
}

@Composable
fun formatTimeout(seconds: Long): String {
    if (seconds == 0L) return stringResource(R.string.timeout_immediately)
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val remSeconds = seconds % 60
    return when {
        hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
        hours > 0 -> if (hours == 1L) stringResource(R.string.hour_1) else "$hours h"
        minutes == 1L && remSeconds == 0L -> stringResource(R.string.minutes_1)
        minutes == 2L && remSeconds == 0L -> stringResource(R.string.minutes_2)
        minutes == 3L && remSeconds == 0L -> stringResource(R.string.minutes_3)
        minutes == 5L && remSeconds == 0L -> stringResource(R.string.minutes_5)
        minutes == 10L && remSeconds == 0L -> stringResource(R.string.minutes_10)
        minutes == 15L && remSeconds == 0L -> stringResource(R.string.minutes_15)
        minutes == 30L && remSeconds == 0L -> stringResource(R.string.minutes_30)
        minutes > 0 -> "$minutes min"
        else -> "$seconds s"
    }
}

@Composable
fun SettingsLanguageOption(
    title: String,
    subtitle: String,
    flagResId: Int,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) PinkPrimary.copy(alpha = 0.08f) else androidx.compose.ui.graphics.Color(0xFFF8FAFC)
        ),
        border = androidx.compose.foundation.BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) PinkPrimary else androidx.compose.ui.graphics.Color(0xFFE2E8F0)
        )
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(id = flagResId),
                contentDescription = null,
                modifier = Modifier
                    .size(32.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape),
                contentScale = ContentScale.Crop
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = NavyDark
                )
                Text(
                    text = subtitle,
                    fontSize = 13.sp,
                    color = TextLight
                )
            }
            if (isSelected) {
                androidx.compose.material3.RadioButton(
                    selected = true,
                    onClick = null,
                    colors = RadioButtonDefaults.colors(selectedColor = PinkPrimary)
                )
            }
        }
    }
}

@Composable
fun PiggyLedgerProView(
    viewModel: PiggyLedgerViewModel,
    onNavigateToAppLogos: () -> Unit = {},
    onNavigateToBackup: () -> Unit = {},
    onClose: (() -> Unit)? = null
) {
    val isPremiumState by viewModel.isPremium.collectAsStateWithLifecycle()
    var isPro by remember { mutableStateOf<Boolean?>(null) }
    var customerInfo by remember { mutableStateOf<com.revenuecat.purchases.CustomerInfo?>(null) }

    LaunchedEffect(isPremiumState) {
        if (isPremiumState) {
            isPro = true
        }
    }

    LaunchedEffect(Unit) {
        try {
            if (com.revenuecat.purchases.Purchases.isConfigured) {
                val sessionEpoch = com.oryno.piggy_ledger.data.UserPreferences.authSessionEpoch.get()
                com.revenuecat.purchases.Purchases.sharedInstance.getCustomerInfo(
                    object : com.revenuecat.purchases.interfaces.ReceiveCustomerInfoCallback {
                        override fun onReceived(info: com.revenuecat.purchases.CustomerInfo) {
                            if (com.oryno.piggy_ledger.data.UserPreferences.isWriteBlockedForSession(sessionEpoch)) return
                            customerInfo = info
                            val active = info.entitlements.all.values.any { it.isActive } ||
                                info.entitlements["Piggy Ledger Pro"]?.isActive == true ||
                                info.entitlements["pro"]?.isActive == true ||
                                info.entitlements["premium"]?.isActive == true
                            isPro = active || isPremiumState
                            if (active && !isPremiumState) {
                                viewModel.setPremiumStatus(true)
                            }
                        }
                        override fun onError(error: com.revenuecat.purchases.PurchasesError) {
                            isPro = isPremiumState
                        }
                    }
                )
            } else {
                isPro = isPremiumState
            }
        } catch (e: Exception) {
            isPro = isPremiumState
        }
    }

    if (isPro == null) {
        Box(modifier = Modifier.fillMaxSize().height(200.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(modifier = Modifier.size(40.dp), color = PinkPrimary)
        }
    } else if (isPro == true) {
        PiggyProMembershipScreen(
            viewModel = viewModel,
            customerInfo = customerInfo,
            onNavigateToAppLogos = onNavigateToAppLogos,
            onNavigateToBackup = onNavigateToBackup,
            onCustomerInfoUpdated = { customerInfo = it },
            onClose = onClose
        )
    } else {
        com.oryno.piggy_ledger.ui.paywall.RevenueCatRemotePaywall(
            viewModel = viewModel,
            onPurchaseSuccess = { info ->
                customerInfo = info
                isPro = true
            },
            onRestoreSuccess = { info ->
                customerInfo = info
                isPro = true
            },
            onClose = onClose
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountIdentifiersView(
    viewModel: PiggyLedgerViewModel,
    onOpenManageKeywords: (() -> Unit)? = null
) {
    android.util.Log.d("AccountIdentifiersView", "Entering AccountIdentifiersView")
    val context = LocalContext.current
    val customIdentifiers by viewModel.customIdentifiers.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var showBottomSheet by remember { mutableStateOf(false) }
    var internalShowManageSheet by remember { mutableStateOf(false) }
    var targetProviderForSheet by remember { mutableStateOf("Vodafone Cash") }

    val handleOpenManage = {
        if (onOpenManageKeywords != null) {
            onOpenManageKeywords()
        } else {
            internalShowManageSheet = true
        }
    }

    val providersList = remember {
        listOf(
            // 4 E-Wallets
            ProviderIdentifierInfo("Vodafone Cash", "E-Wallet", listOf("VF-Cash")),
            ProviderIdentifierInfo("Orange Cash", "E-Wallet", listOf("OrangeCash")),
            ProviderIdentifierInfo("e& Cash", "E-Wallet", listOf("e&Cash")),
            ProviderIdentifierInfo("WE Pay", "E-Wallet", listOf("WEPay")),

            // National Switch
            ProviderIdentifierInfo("InstaPay / Instant Switch", "Switch & Apps", listOf("InstaPay", "SmartWallet", "Telda", "Nexta")),

            // 40 Egyptian Banks
            ProviderIdentifierInfo("National Bank of Egypt (NBE)", "Bank", listOf("NBE", "NationalBankOfEgypt", "NBEg", "الأهلي")),
            ProviderIdentifierInfo("Banque Misr", "Bank", listOf("BanqueMisr", "BM", "مصر")),
            ProviderIdentifierInfo("Commercial International Bank (CIB)", "Bank", listOf("CIB", "CIBEgypt", "التجاري الدولي")),
            ProviderIdentifierInfo("Banque du Caire", "Bank", listOf("BanqueDuCaire", "BDC", "القاهرة")),
            ProviderIdentifierInfo("QNB Alahli", "Bank", listOf("QNB", "QNBAlahli")),
            ProviderIdentifierInfo("Bank of Alexandria (AlexBank)", "Bank", listOf("AlexBank")),
            ProviderIdentifierInfo("HSBC Egypt", "Bank", listOf("HSBC", "HSBCEgypt")),
            ProviderIdentifierInfo("Faisal Islamic Bank of Egypt", "Bank", listOf("Faisal", "FaisalBank")),
            ProviderIdentifierInfo("Arab African International Bank (AAIB)", "Bank", listOf("AAIB")),
            ProviderIdentifierInfo("Abu Dhabi Islamic Bank (ADIB)", "Bank", listOf("ADIB", "ADIBEgypt")),
            ProviderIdentifierInfo("Crédit Agricole Egypt", "Bank", listOf("CreditAgricole", "CAE")),
            ProviderIdentifierInfo("Emirates NBD Egypt", "Bank", listOf("EmiratesNBD", "ENBD")),
            ProviderIdentifierInfo("Housing & Development Bank (HDB)", "Bank", listOf("HDB", "HousingDevelopmentBank")),
            ProviderIdentifierInfo("EG Bank (Egyptian Gulf Bank)", "Bank", listOf("EGBank", "EGB")),
            ProviderIdentifierInfo("SAIB Bank", "Bank", listOf("SAIB", "SAIBBank")),
            ProviderIdentifierInfo("Al Baraka Bank Egypt", "Bank", listOf("AlBaraka", "ABG")),
            ProviderIdentifierInfo("Attijariwafa Bank Egypt", "Bank", listOf("Attijariwafa", "AWB")),
            ProviderIdentifierInfo("Arab Bank Egypt", "Bank", listOf("ArabBank")),
            ProviderIdentifierInfo("Abu Dhabi Commercial Bank (ADCB)", "Bank", listOf("ADCB", "ADCBEgypt")),
            ProviderIdentifierInfo("Export Development Bank of Egypt (EBank)", "Bank", listOf("EBank", "EDBE")),
            ProviderIdentifierInfo("The United Bank", "Bank", listOf("UnitedBank", "UB")),
            ProviderIdentifierInfo("Suez Canal Bank", "Bank", listOf("SuezCanal", "SCB")),
            ProviderIdentifierInfo("Mashreq Bank Egypt", "Bank", listOf("Mashreq", "MashreqBank")),
            ProviderIdentifierInfo("Citibank Egypt", "Bank", listOf("Citibank", "Citi")),
            ProviderIdentifierInfo("First Abu Dhabi Bank (FAB / Audi)", "Bank", listOf("FAB", "FABEgypt", "BankAudi")),
            ProviderIdentifierInfo("Al Ahli Bank of Kuwait (ABK)", "Bank", listOf("ABK", "ABKEgypt")),
            ProviderIdentifierInfo("National Bank of Kuwait (NBK)", "Bank", listOf("NBK", "NBKEgypt")),
            ProviderIdentifierInfo("Bank ABC Egypt", "Bank", listOf("BankABC", "ABCBank")),
            ProviderIdentifierInfo("aiBank (Arab Investment Bank)", "Bank", listOf("aiBank", "AIBank")),
            ProviderIdentifierInfo("MIDBANK", "Bank", listOf("MIDBANK", "MDB")),
            ProviderIdentifierInfo("Egyptian Agricultural Bank", "Bank", listOf("AgriculturalBank", "PBDAC")),
            ProviderIdentifierInfo("Industrial Development Bank (IDB)", "Bank", listOf("IDB", "IDBEgypt")),
            ProviderIdentifierInfo("Arab International Bank (AIB)", "Bank", listOf("AIB", "ArabIntBank")),
            ProviderIdentifierInfo("Blom Bank Egypt", "Bank", listOf("BlomBank", "Blom")),
            ProviderIdentifierInfo("Standard Chartered Bank Egypt", "Bank", listOf("StandardChartered", "StanChart")),
            ProviderIdentifierInfo("Nasser Social Bank", "Bank", listOf("NasserBank")),
            ProviderIdentifierInfo("Egyptian Real Estate Bank", "Bank", listOf("REEB", "RealEstateBank")),
            ProviderIdentifierInfo("Piraeus Bank Egypt", "Bank", listOf("Piraeus", "PiraeusBank")),
            ProviderIdentifierInfo("Central Bank of Egypt (CBE)", "Bank", listOf("CBE"))
        )
    }

    val filteredProviders = remember(searchQuery, selectedCategory, customIdentifiers) {
        val result = providersList.filter { provider ->
            val matchesCategory = when (selectedCategory) {
                "E-Wallets" -> provider.category == "E-Wallet"
                "Banks" -> provider.category == "Bank"
                "Switch & Apps" -> provider.category == "Switch & Apps"
                else -> true
            }
            val userKw = customIdentifiers[provider.name] ?: emptyList()
            val allKw = provider.defaultKeywords + userKw
            val matchesSearch = searchQuery.isBlank() ||
                    provider.name.contains(searchQuery, ignoreCase = true) ||
                    allKw.any { it.contains(searchQuery, ignoreCase = true) }
            matchesCategory && matchesSearch
        }
        android.util.Log.d("AccountIdentifiersView", "Filtered providers size: ${result.size}")
        result
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.search_provider_placeholder), fontSize = 13.sp) },
            leadingIcon = { Icon(Icons.Default.Search, null, tint = TextLight) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = PinkPrimary,
                unfocusedBorderColor = Color(0xFFE2E8F0),
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White
            )
        )

        // Category Filter Chips
        val categoryOptions = listOf(
            "All" to stringResource(R.string.category_all),
            "E-Wallets" to stringResource(R.string.category_e_wallets),
            "Banks" to stringResource(R.string.category_banks),
            "Switch & Apps" to stringResource(R.string.category_switch_apps)
        )

        LazyRow(
            modifier = Modifier
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 4.dp)
        ) {
            items(categoryOptions) { option ->
                val (catKey, catLabel) = option
                val isSelected = selectedCategory == catKey
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        selectedCategory = catKey
                        PiggyAnalytics.trackEvent("identifier_category_filtered", mapOf("category" to catKey))
                    },
                    label = { Text(catLabel, fontSize = 12.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PinkPrimary,
                        selectedLabelColor = Color.White,
                        containerColor = Color(0xFFF1F5F9),
                        labelColor = NavyDark
                    ),
                    border = null
                )
            }
        }

        // Providers List
        android.util.Log.d("AccountIdentifiersView", "Starting LazyColumn with ${filteredProviders.size} providers")
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            items(filteredProviders) { provider ->
                android.util.Log.d("AccountIdentifiersView", "Rendering provider: ${provider.name}")
                val userKeywords = customIdentifiers[provider.name] ?: emptyList()
                val accountType = if (provider.category == "E-Wallet") com.oryno.piggy_ledger.data.AccountType.WALLET else com.oryno.piggy_ledger.data.AccountType.BANK

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            PiggyAnalytics.trackEvent("identifier_provider_opened", mapOf("provider" to provider.name))
                            targetProviderForSheet = provider.name
                            showBottomSheet = true
                        },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            BrandLogo(
                                provider = provider.name,
                                accountType = accountType,
                                iconColorHex = null,
                                modifier = Modifier.size(36.dp)
                            )

                            Spacer(modifier = Modifier.width(10.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = provider.name,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = NavyDark
                                )
                                Text(
                                    text = when(provider.category) {
                                        "E-Wallet" -> stringResource(R.string.category_e_wallets)
                                        "Bank" -> stringResource(R.string.category_banks)
                                        else -> provider.category
                                    },
                                    fontSize = 11.sp,
                                    color = TextLight
                                )
                            }

                            IconButton(
                                onClick = {
                                    PiggyAnalytics.trackEvent("identifier_provider_opened", mapOf("provider" to provider.name))
                                    targetProviderForSheet = provider.name
                                    showBottomSheet = true
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Add keyword", tint = PinkPrimary)
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Default Built-in Keywords
                        Text(stringResource(R.string.default_identifiers), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = TextLight)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            provider.defaultKeywords.forEach { kw ->
                                Box(
                                    modifier = Modifier
                                        .background(Color(0xFFF1F5F9), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(kw, fontSize = 11.sp, color = NavyDark, fontWeight = FontWeight.Medium)
                                }
                            }
                        }

                        // User Added Custom Keywords
                        if (userKeywords.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(stringResource(R.string.your_custom_keywords), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PinkPrimary)
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                userKeywords.forEach { kw ->
                                    Row(
                                        modifier = Modifier
                                            .background(PinkPrimary.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                                            .border(1.dp, PinkPrimary.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                            .padding(start = 8.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            kw,
                                            fontSize = 11.sp,
                                            color = PinkPrimary,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.piggyReplayMask()
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = stringResource(R.string.delete_keyword),
                                            tint = PinkPrimary,
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clickable {
                                                    PiggyAnalytics.trackEvent("identifier_keyword_deleted", mapOf("provider" to provider.name))
                                                    viewModel.deleteCustomIdentifierKeyword(provider.name, kw) {
                                                        com.oryno.piggy_ledger.ui.ToastUtil.show(
                                                            context,
                                                            context.getString(R.string.keyword_deleted),
                                                            Toast.LENGTH_SHORT
                                                        )
                                                    }
                                                }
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

    if (internalShowManageSheet) {
        ManageCustomKeywordsBottomSheet(
            viewModel = viewModel,
            onDismiss = { internalShowManageSheet = false }
        )
    }

    if (showBottomSheet) {
        val targetProviderInfo = providersList.find { it.name == targetProviderForSheet }
        val category = targetProviderInfo?.category ?: "Bank"
        val accountType = if (category == "E-Wallet") com.oryno.piggy_ledger.data.AccountType.WALLET else com.oryno.piggy_ledger.data.AccountType.BANK

        val toastMessage = stringResource(R.string.toast_saved_keywords, targetProviderForSheet)

        AddIdentifierBottomSheet(
            providerName = targetProviderForSheet,
            accountType = accountType,
            existingKeywords = customIdentifiers[targetProviderForSheet] ?: emptyList(),
            onDeleteKeyword = { kw ->
                PiggyAnalytics.trackEvent("identifier_keyword_deleted", mapOf("provider" to targetProviderForSheet))
                viewModel.deleteCustomIdentifierKeyword(targetProviderForSheet, kw) {
                    com.oryno.piggy_ledger.ui.ToastUtil.show(
                        context,
                        context.getString(R.string.keyword_deleted),
                        Toast.LENGTH_SHORT
                    )
                }
            },
            onDismiss = { showBottomSheet = false },
            onSave = { newKeywords ->
                PiggyAnalytics.trackEvent(
                    "identifier_keywords_added",
                    mapOf("provider" to targetProviderForSheet, "count" to newKeywords.size)
                )
                viewModel.addCustomIdentifierKeywords(targetProviderForSheet, newKeywords) {
                    com.oryno.piggy_ledger.ui.ToastUtil.show(context, toastMessage, Toast.LENGTH_SHORT)
                    showBottomSheet = false
                }
            }
        )
    }
}

data class ProviderIdentifierInfo(
    val name: String,
    val category: String,
    val defaultKeywords: List<String>
)

@Composable
fun SimpleFlowRow(
    modifier: Modifier = Modifier,
    horizontalSpacing: androidx.compose.ui.unit.Dp = 6.dp,
    verticalSpacing: androidx.compose.ui.unit.Dp = 6.dp,
    content: @Composable () -> Unit
) {
    androidx.compose.ui.layout.Layout(
        content = content,
        modifier = modifier
    ) { measurables, constraints ->
        val hSpacingPx = horizontalSpacing.roundToPx()
        val vSpacingPx = verticalSpacing.roundToPx()
        val placeables = measurables.map { it.measure(constraints) }

        var currentLineWidth = 0
        var currentLineHeight = 0
        var totalHeight = 0
        var maxWidth = 0

        val lines = mutableListOf<List<androidx.compose.ui.layout.Placeable>>()
        var currentLine = mutableListOf<androidx.compose.ui.layout.Placeable>()

        for (placeable in placeables) {
            if (currentLineWidth + placeable.width > constraints.maxWidth && currentLine.isNotEmpty()) {
                lines.add(currentLine)
                totalHeight += currentLineHeight + vSpacingPx
                maxWidth = maxOf(maxWidth, currentLineWidth - hSpacingPx)
                currentLine = mutableListOf()
                currentLineWidth = 0
                currentLineHeight = 0
            }
            currentLine.add(placeable)
            currentLineWidth += placeable.width + hSpacingPx
            currentLineHeight = maxOf(currentLineHeight, placeable.height)
        }
        if (currentLine.isNotEmpty()) {
            lines.add(currentLine)
            totalHeight += currentLineHeight
            maxWidth = maxOf(maxWidth, currentLineWidth - hSpacingPx)
        }

        layout(maxOf(maxWidth, constraints.minWidth), maxOf(totalHeight, constraints.minHeight)) {
            var yOffset = 0
            for (line in lines) {
                var xOffset = 0
                var lineHeight = 0
                for (placeable in line) {
                    placeable.placeRelative(x = xOffset, y = yOffset)
                    xOffset += placeable.width + hSpacingPx
                    lineHeight = maxOf(lineHeight, placeable.height)
                }
                yOffset += lineHeight + vSpacingPx
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddIdentifierBottomSheet(
    providerName: String,
    accountType: com.oryno.piggy_ledger.data.AccountType,
    existingKeywords: List<String> = emptyList(),
    onDeleteKeyword: ((String) -> Unit)? = null,
    onDismiss: () -> Unit,
    onSave: (keywords: List<String>) -> Unit
) {
    var inputKeywords by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                BrandLogo(
                    provider = providerName,
                    accountType = accountType,
                    iconColorHex = null,
                    modifier = Modifier.size(44.dp)
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        providerName,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyDark
                    )
                    Text(
                        stringResource(R.string.add_custom_sms_identifiers),
                        fontSize = 12.sp,
                        color = TextLight
                    )
                }
            }

            // Existing Custom Keywords for this provider
            if (existingKeywords.isNotEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.your_custom_keywords),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = PinkPrimary
                    )
                    SimpleFlowRow(
                        horizontalSpacing = 6.dp,
                        verticalSpacing = 6.dp
                    ) {
                        existingKeywords.forEach { kw ->
                            Row(
                                modifier = Modifier
                                    .background(PinkPrimary.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                                    .border(1.dp, PinkPrimary.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                    .padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = kw,
                                    fontSize = 12.sp,
                                    color = PinkPrimary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.piggyReplayMask()
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(R.string.delete_keyword),
                                    tint = PinkPrimary,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable { onDeleteKeyword?.invoke(kw) }
                                )
                            }
                        }
                    }
                }
            }

            Text(
                stringResource(R.string.enter_custom_keywords_desc, providerName),
                fontSize = 13.sp,
                color = TextLight,
                lineHeight = 18.sp
            )

            // Keyword Text Input
            OutlinedTextField(
                value = inputKeywords,
                onValueChange = { inputKeywords = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .piggyReplayMask()
                    .piggyAutocaptureIgnore(),
                placeholder = { Text(stringResource(R.string.keywords_placeholder, providerName), fontSize = 13.sp) },
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PinkPrimary,
                    unfocusedBorderColor = Color(0xFFE2E8F0)
                )
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(stringResource(R.string.cancel))
                }

                Button(
                    onClick = {
                        val parsed = inputKeywords.split(",", "،", "\n", ";", "؛")
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                        if (parsed.isNotEmpty()) {
                            onSave(parsed)
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = inputKeywords.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(stringResource(R.string.save_btn), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageCustomKeywordsBottomSheet(
    viewModel: PiggyLedgerViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val customIdentifiers by viewModel.customIdentifiers.collectAsStateWithLifecycle()
    val providersWithKeywords = remember(customIdentifiers) {
        customIdentifiers.filter { it.value.isNotEmpty() }.toList()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(),
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(PinkPrimary.copy(alpha = 0.12f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = null,
                        tint = PinkPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.manage_custom_keywords),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyDark
                    )
                    Text(
                        text = stringResource(R.string.manage_custom_keywords_subtitle),
                        fontSize = 12.sp,
                        color = TextLight
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.back_icon),
                        tint = TextLight
                    )
                }
            }

            if (providersWithKeywords.isEmpty()) {
                // Empty state
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .background(Color(0xFFF1F5F9), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Inbox,
                                contentDescription = null,
                                tint = TextLight,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Text(
                            text = stringResource(R.string.no_custom_keywords_title),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = NavyDark
                        )
                        Text(
                            text = stringResource(R.string.no_custom_keywords_desc),
                            fontSize = 12.sp,
                            color = TextLight,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 24.dp)
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    providersWithKeywords.forEach { (providerName, keywords) ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    BrandLogo(
                                        provider = providerName,
                                        accountType = com.oryno.piggy_ledger.data.AccountType.BANK,
                                        iconColorHex = null,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = providerName,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = NavyDark
                                        )
                                        Text(
                                            text = stringResource(R.string.custom_keywords_count, keywords.size),
                                            fontSize = 11.sp,
                                            color = TextLight
                                        )
                                    }

                                    TextButton(
                                        onClick = {
                                            PiggyAnalytics.trackEvent(
                                                "identifier_provider_keywords_cleared",
                                                mapOf("provider" to providerName)
                                            )
                                            viewModel.clearCustomIdentifierKeywordsForProvider(providerName) {
                                                val msg = try {
                                                    context.getString(R.string.keyword_deleted)
                                                } catch (e: Exception) {
                                                    "Keywords cleared"
                                                }
                                                com.oryno.piggy_ledger.ui.ToastUtil.show(
                                                    context,
                                                    msg,
                                                    Toast.LENGTH_SHORT
                                                )
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_chat_delete),
                                            contentDescription = null,
                                            tint = Color(0xFFEF4444),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = stringResource(R.string.clear_all),
                                            fontSize = 12.sp,
                                            color = Color(0xFFEF4444),
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }

                                SimpleFlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalSpacing = 6.dp,
                                    verticalSpacing = 6.dp
                                ) {
                                    keywords.forEach { kw ->
                                        Row(
                                            modifier = Modifier
                                                .background(PinkPrimary.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                                                .border(1.dp, PinkPrimary.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                                                .padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = kw,
                                                fontSize = 11.sp,
                                                color = PinkPrimary,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.piggyReplayMask()
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = stringResource(R.string.delete_keyword),
                                                tint = PinkPrimary,
                                                modifier = Modifier
                                                    .size(14.dp)
                                                    .clickable {
                                                        PiggyAnalytics.trackEvent("identifier_keyword_deleted", mapOf("provider" to providerName))
                                                        viewModel.deleteCustomIdentifierKeyword(providerName, kw) {
                                                            val msg = try {
                                                                context.getString(R.string.keyword_deleted)
                                                            } catch (e: Exception) {
                                                                "Keyword deleted"
                                                            }
                                                            com.oryno.piggy_ledger.ui.ToastUtil.show(
                                                                context,
                                                                msg,
                                                                Toast.LENGTH_SHORT
                                                            )
                                                        }
                                                    }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.done),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
        }
    }
}


fun android.content.Context.findActivity(): android.app.Activity? {
    var context = this
    while (context is android.content.ContextWrapper) {
        if (context is android.app.Activity) return context
        context = context.baseContext
    }
    return null
}

@Composable
internal fun PiggyInfoNoteBanner(
    text: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFFF1F5F9),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = Color(0xFF475569),
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(18.dp)
            )
            Text(
                text = text,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Medium,
                color = Color(0xFF334155),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

private fun restartAppProcess(context: android.content.Context) {
    val activity = context.findActivity()
    val launchIntent = context.packageManager?.getLaunchIntentForPackage(context.packageName)
    if (activity != null && launchIntent != null) {
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        activity.startActivity(launchIntent)
        activity.finishAffinity()
        Runtime.getRuntime().exit(0)
    }
}
