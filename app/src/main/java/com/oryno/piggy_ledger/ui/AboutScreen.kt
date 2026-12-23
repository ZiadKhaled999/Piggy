package com.oryno.piggy_ledger.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.install.model.UpdateAvailability
import com.oryno.piggy_ledger.BuildConfig
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.analytics.PiggyAnalytics
import com.oryno.piggy_ledger.ui.theme.PinkPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

private data class AboutWebTarget(
    val title: String,
    val url: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    viewModel: PiggyLedgerViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val savedIconKey by viewModel.selectedAppIcon.collectAsStateWithLifecycle()
    val logoDrawable = remember(savedIconKey) {
        AppIconHelper.AVAILABLE_ICONS.firstOrNull { it.key == savedIconKey }?.drawableRes
            ?: R.drawable.img_app_logo
    }

    var webTarget by remember { mutableStateOf<AboutWebTarget?>(null) }
    var showOpenSourceLicenses by remember { mutableStateOf(false) }
    var isCheckingUpdates by remember { mutableStateOf(false) }
    var updateAvailableDetected by remember { mutableStateOf(false) }
    var showUpToDateSheet by remember { mutableStateOf(false) }

    val privacyTitle = stringResource(R.string.privacy_policy)
    val termsTitle = stringResource(R.string.terms_of_service)
    val changelogTitle = stringResource(R.string.about_changelog)
    val icons8Title = stringResource(R.string.about_icons8_credit)
    val websiteTitle = stringResource(R.string.about_website_title)

    BackHandler {
        when {
            webTarget != null -> webTarget = null
            showOpenSourceLicenses -> showOpenSourceLicenses = false
            else -> onBack()
        }
    }

    if (webTarget != null) {
        DarkPinkWebViewScreen(
            title = webTarget!!.title,
            url = webTarget!!.url,
            onBack = { webTarget = null }
        )
        return
    }

    if (showOpenSourceLicenses) {
        LaunchedEffect(Unit) {
            PiggyAnalytics.trackScreen("open_source_licenses")
        }
        OpenSourceLicensesScreen(
            onBack = { showOpenSourceLicenses = false },
            onOpenUrl = { name, url ->
                PiggyAnalytics.trackEvent("open_source_license_opened", mapOf("library" to name))
                webTarget = AboutWebTarget(title = name, url = url)
            }
        )
        return
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .testTag("about_screen")
    ) {
        val screenWidth = maxWidth
        val screenHeight = maxHeight
        val responsive = remember(screenWidth, screenHeight) {
            ResponsiveSpec(width = screenWidth, height = screenHeight)
        }
        val isTinyWidth = responsive.isTinyWidth
        val isCompactWidth = responsive.isCompactWidth
        val isCompactHeight = responsive.isCompactHeight
        val isVeryCompactHeight = responsive.isVeryCompactHeight

        PinkLightStromalBackground(modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = responsive.horizontalPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(
                modifier = Modifier.height(
                    when {
                        isVeryCompactHeight -> 52.dp
                        isCompactHeight -> 58.dp
                        else -> 68.dp
                    }
                )
            )

                // 1. Centered App Icon Hero
                val logoSize = when {
                    isVeryCompactHeight -> 64.dp
                    isCompactHeight || isTinyWidth -> 74.dp
                    isCompactWidth -> 82.dp
                    else -> 94.dp
                }
                val logoRadius = if (logoSize <= 74.dp) 20.dp else 24.dp
                Box(
                    modifier = Modifier
                        .size(logoSize)
                        .shadow(12.dp, RoundedCornerShape(logoRadius), spotColor = Color(0xFFF43F5E).copy(alpha = 0.3f))
                        .clip(RoundedCornerShape(logoRadius))
                        .background(Color.White)
                        .border(2.dp, Color(0xFFFBCFE8), RoundedCornerShape(logoRadius))
                        .testTag("about_app_logo"),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = logoDrawable),
                        contentDescription = stringResource(R.string.app_name),
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape((logoRadius.value - 2f).dp)),
                        contentScale = ContentScale.Crop
                    )
                }

                Spacer(modifier = Modifier.height(if (isCompactHeight) 10.dp else 16.dp))

                // 2. App Name
                val appNameText = stringResource(R.string.app_name)
                Text(
                    text = appNameText,
                    color = Color(0xFF0F172A),
                    fontSize = responsiveTextSize(27f, appNameText, minSp = 20f, maxSp = 27f),
                    lineHeight = responsive.sp(32f, min = 24f, max = 33f),
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.4).sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(4.dp))

                // 3. Version Line
                Text(
                    text = stringResource(R.string.about_version_format, BuildConfig.VERSION_NAME),
                    color = Color(0xFF64748B),
                    fontSize = responsive.sp(14.5f, min = 12f, max = 14.5f),
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (updateAvailableDetected) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.about_update_available),
                        color = Color(0xFFBE185D),
                        fontSize = responsive.sp(14f, min = 12f, max = 14f),
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(if (isVeryCompactHeight) 10.dp else if (isCompactHeight) 14.dp else 18.dp))

                // 4. "Check Updates" Pill CTA Button
                Button(
                    onClick = {
                        if (isCheckingUpdates) return@Button
                        isCheckingUpdates = true
                        PiggyAnalytics.trackEvent("about_check_updates_clicked")
                        checkPlayStoreUpdateStatus(
                            context = context,
                            scope = scope,
                            onUpdateAvailable = {
                                isCheckingUpdates = false
                                updateAvailableDetected = true
                                PiggyAnalytics.trackEvent(
                                    "about_update_status",
                                    mapOf("status" to "update_available")
                                )
                                openPlayStoreAppPage(context)
                            },
                            onUpToDate = {
                                isCheckingUpdates = false
                                updateAvailableDetected = false
                                PiggyAnalytics.trackEvent(
                                    "about_update_status",
                                    mapOf("status" to "up_to_date")
                                )
                                showUpToDateSheet = true
                            }
                        )
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PinkPrimary,
                        contentColor = Color.White
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 3.dp),
                    contentPadding = PaddingValues(
                        horizontal = if (isTinyWidth) 20.dp else 28.dp,
                        vertical = if (isCompactHeight) 10.dp else 12.dp
                    ),
                    modifier = Modifier
                        .widthIn(min = if (isTinyWidth) 150.dp else 172.dp, max = 320.dp)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("about_check_updates_button")
                ) {
                    if (isCheckingUpdates) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.about_checking_updates),
                            fontSize = responsive.sp(14.5f, min = 12.5f, max = 14.5f),
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.about_check_updates),
                            fontSize = responsive.sp(15.5f, min = 13f, max = 15.5f),
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(
                    modifier = Modifier.height(
                        when {
                            isVeryCompactHeight -> 16.dp
                            isCompactHeight -> 20.dp
                            else -> 28.dp
                        }
                    )
                )

                val cardRadius = if (isTinyWidth) 18.dp else 22.dp
                val dividerPad = if (isTinyWidth) 14.dp else 18.dp

                // 5. Card 1: Attribution & Official Site (matches upper card in reference hierarchy)
                Surface(
                    shape = RoundedCornerShape(cardRadius),
                    color = Color.White.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, Color(0xFFFBCFE8).copy(alpha = 0.7f)),
                    shadowElevation = 1.dp,
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        AboutMenuRow(
                            icon = Icons.Outlined.Palette,
                            title = icons8Title,
                            subtitle = stringResource(R.string.about_icons8_subtitle),
                            isTiny = isTinyWidth,
                            isCompact = isCompactWidth,
                            responsive = responsive,
                            testTag = "about_icons8_row",
                            onClick = {
                                PiggyAnalytics.trackEvent("about_menu_clicked", mapOf("item" to "icons8"))
                                webTarget = AboutWebTarget(
                                    title = icons8Title,
                                    url = "https://icons8.com"
                                )
                            }
                        )
                        HorizontalDivider(
                            color = Color(0xFFF1F5F9),
                            modifier = Modifier.padding(horizontal = dividerPad)
                        )
                        AboutMenuRow(
                            icon = Icons.Outlined.Language,
                            title = websiteTitle,
                            subtitle = "piggyapp.top",
                            isTiny = isTinyWidth,
                            isCompact = isCompactWidth,
                            responsive = responsive,
                            testTag = "about_website_row",
                            onClick = {
                                PiggyAnalytics.trackEvent("about_menu_clicked", mapOf("item" to "website"))
                                webTarget = AboutWebTarget(
                                    title = websiteTitle,
                                    url = "https://piggyapp.top"
                                )
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(if (isCompactHeight) 10.dp else 14.dp))

                // 6. Card 2: Privacy Policy, Terms of Service, Open Source Licenses (exact 3-row hierarchy)
                Surface(
                    shape = RoundedCornerShape(cardRadius),
                    color = Color.White.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, Color(0xFFFBCFE8).copy(alpha = 0.7f)),
                    shadowElevation = 1.dp,
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        AboutMenuRow(
                            icon = Icons.Outlined.VerifiedUser,
                            title = privacyTitle,
                            subtitle = null,
                            isTiny = isTinyWidth,
                            isCompact = isCompactWidth,
                            responsive = responsive,
                            testTag = "about_privacy_policy_row",
                            onClick = {
                                PiggyAnalytics.trackEvent("about_menu_clicked", mapOf("item" to "privacy_policy"))
                                webTarget = AboutWebTarget(
                                    title = privacyTitle,
                                    url = "https://piggyapp.top/privacy"
                                )
                            }
                        )
                        HorizontalDivider(
                            color = Color(0xFFF1F5F9),
                            modifier = Modifier.padding(horizontal = dividerPad)
                        )
                        AboutMenuRow(
                            icon = Icons.Outlined.Description,
                            title = termsTitle,
                            subtitle = null,
                            isTiny = isTinyWidth,
                            isCompact = isCompactWidth,
                            responsive = responsive,
                            testTag = "about_terms_row",
                            onClick = {
                                PiggyAnalytics.trackEvent("about_menu_clicked", mapOf("item" to "terms_of_service"))
                                webTarget = AboutWebTarget(
                                    title = termsTitle,
                                    url = "https://piggyapp.top/terms"
                                )
                            }
                        )
                        HorizontalDivider(
                            color = Color(0xFFF1F5F9),
                            modifier = Modifier.padding(horizontal = dividerPad)
                        )
                        AboutMenuRow(
                            icon = Icons.Outlined.History,
                            title = changelogTitle,
                            subtitle = null,
                            isTiny = isTinyWidth,
                            isCompact = isCompactWidth,
                            responsive = responsive,
                            testTag = "about_changelog_row",
                            onClick = {
                                PiggyAnalytics.trackEvent("about_menu_clicked", mapOf("item" to "changelog"))
                                webTarget = AboutWebTarget(
                                    title = changelogTitle,
                                    url = "https://piggyapp.top/changelog"
                                )
                            }
                        )
                        HorizontalDivider(
                            color = Color(0xFFF1F5F9),
                            modifier = Modifier.padding(horizontal = dividerPad)
                        )
                        AboutMenuRow(
                            icon = Icons.Outlined.Code,
                            title = stringResource(R.string.open_source_licenses),
                            subtitle = null,
                            isTiny = isTinyWidth,
                            isCompact = isCompactWidth,
                            responsive = responsive,
                            testTag = "about_open_source_licenses_row",
                            onClick = {
                                PiggyAnalytics.trackEvent("about_menu_clicked", mapOf("item" to "open_source_licenses"))
                                showOpenSourceLicenses = true
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(if (isCompactHeight) 16.dp else 24.dp))

                // 7. Bottom Footer Attribution
                Text(
                    text = "${stringResource(R.string.about_copyright)} • $icons8Title",
                    color = Color(0xFF94A3B8),
                    fontSize = responsive.sp(12f, min = 10.5f, max = 12f),
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                modifier = Modifier.padding(
                    start = 8.dp,
                    end = 8.dp,
                    bottom = if (isCompactHeight) 14.dp else 20.dp
                )
            )
        }

        Surface(
            onClick = onBack,
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.80f),
            border = BorderStroke(1.dp, Color(0xFFF3D5E5)),
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(
                    start = if (isTinyWidth) 12.dp else 16.dp,
                    top = if (isVeryCompactHeight) 6.dp else 10.dp
                )
                .size(48.dp)
                .testTag("about_back_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back_icon),
                    tint = Color(0xFF0F172A),
                    modifier = Modifier.size(if (isTinyWidth) 20.dp else 22.dp)
                )
            }
        }
    }

    // Up-to-date Bottom Sheet (styled identically to PiggyProMembershipScreen's activePerkPreview sheet)
    if (showUpToDateSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val dismissSheet: () -> Unit = {
            scope.launch {
                try {
                    sheetState.hide()
                } catch (_: Exception) {}
                showUpToDateSheet = false
            }
        }

        val responsive = rememberResponsiveSpec()

        ModalBottomSheet(
            onDismissRequest = { showUpToDateSheet = false },
            sheetState = sheetState,
            containerColor = Color.Transparent,
            scrimColor = Color.Black.copy(alpha = 0.56f),
            dragHandle = null,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight()
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .background(Color.White)
                    .testTag("about_up_to_date_bottom_sheet")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(
                            horizontal = if (responsive.isCompactWidth) 18.dp else 24.dp,
                            vertical = if (responsive.isCompactHeight) 14.dp else 20.dp
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = dismissSheet,
                            shape = CircleShape,
                            color = Color(0xFFF1F5F9),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(36.dp)
                                .testTag("about_up_to_date_close_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(R.string.close),
                                    tint = Color(0xFF0F172A),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (responsive.isCompactHeight) 96.dp else 130.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_update_checkmark),
                            contentDescription = stringResource(R.string.about_up_to_date_badge),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(if (responsive.isCompactHeight) 92.dp else 124.dp)
                                .scale(1.1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(if (responsive.isCompactHeight) 12.dp else 18.dp))

                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFFFF1F2)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = null,
                                tint = Color(0xFFF43F5E),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.about_up_to_date_badge),
                                color = Color(0xFFBE185D),
                                fontSize = responsive.sp(12f, min = 11f, max = 12.5f),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = stringResource(R.string.about_up_to_date_headline),
                        color = Color(0xFF0F1115),
                        fontSize = responsive.sp(22f, min = 15f, max = 22f),
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                        lineHeight = responsive.sp(28f, min = 19f, max = 28f),
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )

                    Spacer(modifier = Modifier.height(if (responsive.isCompactHeight) 10.dp else 16.dp))
                }
            }
        }
    }
}

@Composable
private fun AboutMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    isTiny: Boolean,
    isCompact: Boolean,
    responsive: ResponsiveSpec,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(
                horizontal = when {
                    isTiny -> 12.dp
                    isCompact -> 15.dp
                    else -> 20.dp
                },
                vertical = when {
                    isTiny -> 11.dp
                    isCompact -> 13.dp
                    else -> 16.dp
                }
            )
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(
                    when {
                        isTiny -> 34.dp
                        isCompact -> 36.dp
                        else -> 40.dp
                    }
                )
                .clip(RoundedCornerShape(if (isTiny) 10.dp else 12.dp))
                .background(Color(0xFFFFEEF4)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color(0xFFBE185D),
                modifier = Modifier.size(
                    when {
                        isTiny -> 17.dp
                        isCompact -> 18.dp
                        else -> 20.dp
                    }
                )
            )
        }

        Spacer(modifier = Modifier.width(if (isTiny) 10.dp else 14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color(0xFF0F172A),
                fontSize = responsive.sp(16f, min = 13.5f, max = 16f),
                lineHeight = responsive.sp(21f, min = 17.5f, max = 21.5f),
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = Color(0xFF64748B),
                    fontSize = responsive.sp(12.5f, min = 11f, max = 12.5f),
                    lineHeight = responsive.sp(17f, min = 15f, max = 17.5f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(if (isTiny) 6.dp else 8.dp))

        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = Color(0xFF94A3B8),
            modifier = Modifier.size(if (isTiny) 18.dp else 20.dp)
        )
    }
}

private fun checkPlayStoreUpdateStatus(
    context: Context,
    scope: kotlinx.coroutines.CoroutineScope,
    onUpdateAvailable: () -> Unit,
    onUpToDate: () -> Unit
) {
    try {
        val manager = AppUpdateManagerFactory.create(context)
        manager.appUpdateInfo
            .addOnSuccessListener { info ->
                if (info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE) {
                    onUpdateAvailable()
                } else {
                    onUpToDate()
                }
            }
            .addOnFailureListener {
                // Fallback when running sideloaded/debug builds without Play Store ownership:
                // check Play Store listing version over HTTPS.
                scope.launch {
                    val isNewerOnPlay = checkPlayStoreWebVersionIsNewer(
                        packageName = context.packageName,
                        currentVersionName = BuildConfig.VERSION_NAME
                    )
                    if (isNewerOnPlay) {
                        onUpdateAvailable()
                    } else {
                        onUpToDate()
                    }
                }
            }
    } catch (_: Exception) {
        scope.launch {
            val isNewerOnPlay = checkPlayStoreWebVersionIsNewer(
                packageName = context.packageName,
                currentVersionName = BuildConfig.VERSION_NAME
            )
            if (isNewerOnPlay) {
                onUpdateAvailable()
            } else {
                onUpToDate()
            }
        }
    }
}

private suspend fun checkPlayStoreWebVersionIsNewer(
    packageName: String,
    currentVersionName: String
): Boolean = withContext(Dispatchers.IO) {
    try {
        val client = OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .build()
        val req = Request.Builder()
            .url("https://play.google.com/store/apps/details?id=$packageName&hl=en")
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120.0 Mobile Safari/537.36")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@withContext false
            val body = resp.body?.string() ?: return@withContext false
            // Extract version string patterns matching X.Y.Z or X.Y.Z.W from Play Store metadata
            val match = Regex("""\[\[\["(\d+\.\d+(?:\.\d+)+)"\]\]""").find(body)
            val storeVersion = match?.groupValues?.getOrNull(1) ?: return@withContext false
            compareSemanticVersions(storeVersion, currentVersionName) > 0
        }
    } catch (_: Exception) {
        false
    }
}

private fun compareSemanticVersions(remote: String, local: String): Int {
    val rParts = remote.split(".").mapNotNull { it.filter(Char::isDigit).toIntOrNull() }
    val lParts = local.split(".").mapNotNull { it.filter(Char::isDigit).toIntOrNull() }
    val count = maxOf(rParts.size, lParts.size)
    for (i in 0 until count) {
        val r = rParts.getOrElse(i) { 0 }
        val l = lParts.getOrElse(i) { 0 }
        if (r != l) return r.compareTo(l)
    }
    return 0
}

private fun openPlayStoreAppPage(context: Context) {
    val pkg = context.packageName
    try {
        val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")).apply {
            setPackage("com.android.vending")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(marketIntent)
    } catch (_: ActivityNotFoundException) {
        try {
            val webIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/apps/details?id=$pkg")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(webIntent)
        } catch (_: Exception) {
            ToastUtil.show(context, context.getString(R.string.could_not_open_playstore), Toast.LENGTH_SHORT)
        }
    } catch (_: Exception) {
        try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        } catch (_: Exception) {
            ToastUtil.show(context, context.getString(R.string.could_not_open_playstore), Toast.LENGTH_SHORT)
        }
    }
}
