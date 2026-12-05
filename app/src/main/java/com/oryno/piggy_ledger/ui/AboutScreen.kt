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
        OpenSourceLicensesScreen(
            onBack = { showOpenSourceLicenses = false },
            onOpenUrl = { name, url ->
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
        val isCompactWidth = screenWidth < 360.dp
        val isCompactHeight = screenHeight < 650.dp

        PinkLightStromalBackground(modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top bar with circular Back button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, Color(0xFFFBCFE8)),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("about_back_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back_icon),
                            tint = Color(0xFF0F172A),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = if (isCompactWidth) 18.dp else 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(if (isCompactHeight) 8.dp else 18.dp))

                // 1. Centered App Icon Hero
                val logoSize = when {
                    isCompactHeight -> 78.dp
                    isCompactWidth -> 84.dp
                    else -> 94.dp
                }
                Box(
                    modifier = Modifier
                        .size(logoSize)
                        .shadow(12.dp, RoundedCornerShape(24.dp), spotColor = Color(0xFFF43F5E).copy(alpha = 0.3f))
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.White)
                        .border(2.dp, Color(0xFFFBCFE8), RoundedCornerShape(24.dp))
                        .testTag("about_app_logo"),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = logoDrawable),
                        contentDescription = stringResource(R.string.app_name),
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(22.dp)),
                        contentScale = ContentScale.Crop
                    )
                }

                Spacer(modifier = Modifier.height(if (isCompactHeight) 12.dp else 16.dp))

                // 2. App Name
                Text(
                    text = stringResource(R.string.app_name),
                    color = Color(0xFF0F172A),
                    fontSize = if (isCompactWidth) 23.sp else 27.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.4).sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                // 3. Version Line
                Text(
                    text = stringResource(R.string.about_version_format, BuildConfig.VERSION_NAME),
                    color = Color(0xFF64748B),
                    fontSize = if (isCompactWidth) 13.5.sp else 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )

                if (updateAvailableDetected) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.about_update_available),
                        color = Color(0xFFBE185D),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(if (isCompactHeight) 14.dp else 18.dp))

                // 4. "Check Updates" Pill CTA Button
                Button(
                    onClick = {
                        if (isCheckingUpdates) return@Button
                        isCheckingUpdates = true
                        checkPlayStoreUpdateStatus(
                            context = context,
                            scope = scope,
                            onUpdateAvailable = {
                                isCheckingUpdates = false
                                updateAvailableDetected = true
                                openPlayStoreAppPage(context)
                            },
                            onUpToDate = {
                                isCheckingUpdates = false
                                updateAvailableDetected = false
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
                    contentPadding = PaddingValues(horizontal = 28.dp, vertical = 12.dp),
                    modifier = Modifier
                        .height(48.dp)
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
                            fontSize = if (isCompactWidth) 13.sp else 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.about_check_updates),
                            fontSize = if (isCompactWidth) 14.sp else 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(if (isCompactHeight) 22.dp else 30.dp))

                // 5. Card 1: Attribution & Official Site (matches upper card in reference hierarchy)
                Surface(
                    shape = RoundedCornerShape(22.dp),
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
                            isCompact = isCompactWidth,
                            testTag = "about_icons8_row",
                            onClick = {
                                webTarget = AboutWebTarget(
                                    title = icons8Title,
                                    url = "https://icons8.com"
                                )
                            }
                        )
                        HorizontalDivider(
                            color = Color(0xFFF1F5F9),
                            modifier = Modifier.padding(horizontal = 18.dp)
                        )
                        AboutMenuRow(
                            icon = Icons.Outlined.Language,
                            title = websiteTitle,
                            subtitle = "piggyapp.top",
                            isCompact = isCompactWidth,
                            testTag = "about_website_row",
                            onClick = {
                                webTarget = AboutWebTarget(
                                    title = websiteTitle,
                                    url = "https://piggyapp.top"
                                )
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 6. Card 2: Privacy Policy, Terms of Service, Open Source Licenses (exact 3-row hierarchy)
                Surface(
                    shape = RoundedCornerShape(22.dp),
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
                            isCompact = isCompactWidth,
                            testTag = "about_privacy_policy_row",
                            onClick = {
                                webTarget = AboutWebTarget(
                                    title = privacyTitle,
                                    url = "https://piggyapp.top/privacy"
                                )
                            }
                        )
                        HorizontalDivider(
                            color = Color(0xFFF1F5F9),
                            modifier = Modifier.padding(horizontal = 18.dp)
                        )
                        AboutMenuRow(
                            icon = Icons.Outlined.Description,
                            title = termsTitle,
                            subtitle = null,
                            isCompact = isCompactWidth,
                            testTag = "about_terms_row",
                            onClick = {
                                webTarget = AboutWebTarget(
                                    title = termsTitle,
                                    url = "https://piggyapp.top/terms"
                                )
                            }
                        )
                        HorizontalDivider(
                            color = Color(0xFFF1F5F9),
                            modifier = Modifier.padding(horizontal = 18.dp)
                        )
                        AboutMenuRow(
                            icon = Icons.Outlined.Code,
                            title = stringResource(R.string.open_source_licenses),
                            subtitle = null,
                            isCompact = isCompactWidth,
                            testTag = "about_open_source_licenses_row",
                            onClick = { showOpenSourceLicenses = true }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // 7. Bottom Footer Attribution
                Text(
                    text = "${stringResource(R.string.about_copyright)} • $icons8Title",
                    color = Color(0xFF94A3B8),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(bottom = 20.dp)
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
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 20.dp),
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
                            .height(130.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_update_checkmark),
                            contentDescription = stringResource(R.string.about_up_to_date_badge),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(124.dp)
                                .scale(1.1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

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
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = stringResource(R.string.about_up_to_date_headline),
                        color = Color(0xFF0F1115),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                        lineHeight = 28.sp,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = stringResource(R.string.about_up_to_date_desc, BuildConfig.VERSION_NAME),
                        color = Color(0xFF475569),
                        fontSize = 14.5.sp,
                        lineHeight = 21.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )

                    Spacer(modifier = Modifier.height(16.dp))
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
    isCompact: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = if (isCompact) 16.dp else 20.dp, vertical = if (isCompact) 14.dp else 16.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(if (isCompact) 36.dp else 40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFFFFEEF4)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color(0xFFBE185D),
                modifier = Modifier.size(if (isCompact) 18.dp else 20.dp)
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color(0xFF0F172A),
                fontSize = if (isCompact) 14.5.sp else 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = Color(0xFF64748B),
                    fontSize = if (isCompact) 11.5.sp else 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = Color(0xFF94A3B8),
            modifier = Modifier.size(20.dp)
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
