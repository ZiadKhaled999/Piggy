package com.oryno.piggy_ledger.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.oryno.piggy_ledger.R
import kotlinx.coroutines.launch

data class OpenSourceLibrary(
    val name: String,
    val author: String,
    val version: String,
    val licenseType: String,
    val url: String,
    val licenseText: String
)

private const val APACHE_2_TEXT = """Apache License
Version 2.0, January 2004
http://www.apache.org/licenses/

TERMS AND CONDITIONS FOR USE, REPRODUCTION, AND DISTRIBUTION

1. Definitions.
"License" shall mean the terms and conditions for use, reproduction, and distribution as defined by Sections 1 through 9 of this document.

2. Grant of Copyright License.
Subject to the terms and conditions of this License, each Contributor hereby grants to You a perpetual, worldwide, non-exclusive, no-charge, royalty-free, irrevocable copyright license to reproduce, prepare Derivative Works of, publicly display, publicly perform, sublicense, and distribute the Work and such Derivative Works in Source or Object form.

3. Grant of Patent License.
Subject to the terms and conditions of this License, each Contributor hereby grants to You a perpetual, worldwide, non-exclusive, no-charge, royalty-free, irrevocable patent license to make, have made, use, offer to sell, sell, import, and otherwise transfer the Work.

4. Redistribution.
You may reproduce and distribute copies of the Work or Derivative Works thereof in any medium, with or without modifications, and in Source or Object form, provided that You meet the conditions of the Apache License 2.0.

7. Disclaimer of Warranty.
Unless required by applicable law or agreed to in writing, Licensor provides the Work on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied."""

private const val MIT_LICENSE_TEMPLATE = """MIT License

Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated documentation files (the "Software"), to deal in the Software without restriction, including without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE."""

private const val EPL_1_TEXT = """Eclipse Public License - v 1.0

THE ACCOMPANYING PROGRAM IS PROVIDED UNDER THE TERMS OF THIS ECLIPSE PUBLIC LICENSE ("AGREEMENT"). ANY USE, REPRODUCTION OR DISTRIBUTION OF THE PROGRAM CONSTITUTES RECIPIENT'S ACCEPTANCE OF THIS AGREEMENT.

Each Contributor grants Recipient a non-exclusive, worldwide, royalty-free copyright license to reproduce, prepare derivative works of, publicly display, publicly perform, distribute and sublicense the Contribution of such Contributor, if any, and such derivative works, in source code and object code form."""

private const val ICONS8_LICENSE_TEXT = """Icons8 Free & Attribution License

Icons and select visual UI assets used across Piggy Ledger are provided by Icons8 (https://icons8.com).

Usage Terms:
- Icons are licensed under the Icons8 Universal Multimedia Licensing Agreement.
- Attribution is provided directly inside Piggy Ledger's About & Open Source Licenses screens.
- Redistributing raw icon packs as standalone icon libraries is prohibited."""

private val APP_OPEN_SOURCE_LIBRARIES = listOf(
    OpenSourceLibrary(
        name = "Jetpack Compose (UI, Material 3, Foundation, Navigation)",
        author = "Google / Android Open Source Project",
        version = "BOM 2024.09.00",
        licenseType = "Apache-2.0",
        url = "https://developer.android.com/jetpack/compose",
        licenseText = "Copyright (C) The Android Open Source Project\n\n$APACHE_2_TEXT"
    ),
    OpenSourceLibrary(
        name = "Kotlin, Coroutines & Kotlinx Serialization",
        author = "JetBrains s.r.o.",
        version = "2.1.10 / 1.10.2 / 1.8.0",
        licenseType = "Apache-2.0",
        url = "https://kotlinlang.org",
        licenseText = "Copyright 2010-2026 JetBrains s.r.o. and Kotlin Programming Language contributors.\n\n$APACHE_2_TEXT"
    ),
    OpenSourceLibrary(
        name = "AndroidX Room, DataStore, WorkManager & Biometric",
        author = "Google / Android Open Source Project",
        version = "Room 2.7.0 / Work 2.10.0 / DataStore 1.1.7",
        licenseType = "Apache-2.0",
        url = "https://developer.android.com/jetpack/androidx",
        licenseText = "Copyright (C) The Android Open Source Project\n\n$APACHE_2_TEXT"
    ),
    OpenSourceLibrary(
        name = "AndroidX Credentials & Google Identity",
        author = "Google / Android Open Source Project",
        version = "1.5.0-rc01 / 1.1.1",
        licenseType = "Apache-2.0",
        url = "https://developer.android.com/identity/sign-in/credential-manager",
        licenseText = "Copyright (C) The Android Open Source Project\n\n$APACHE_2_TEXT"
    ),
    OpenSourceLibrary(
        name = "Ktor Client",
        author = "JetBrains s.r.o.",
        version = "3.0.0",
        licenseType = "Apache-2.0",
        url = "https://ktor.io",
        licenseText = "Copyright 2014-2026 JetBrains s.r.o.\n\n$APACHE_2_TEXT"
    ),
    OpenSourceLibrary(
        name = "OkHttp & Logging Interceptor",
        author = "Square, Inc.",
        version = "4.10.0",
        licenseType = "Apache-2.0",
        url = "https://square.github.io/okhttp/",
        licenseText = "Copyright 2019 Square, Inc.\n\n$APACHE_2_TEXT"
    ),
    OpenSourceLibrary(
        name = "Coil Compose (Image Loading)",
        author = "Coil Contributors",
        version = "2.7.0",
        licenseType = "Apache-2.0",
        url = "https://coil-kt.github.io/coil/",
        licenseText = "Copyright 2024 Coil Contributors\n\n$APACHE_2_TEXT"
    ),
    OpenSourceLibrary(
        name = "Vico Charts (Compose & M3)",
        author = "Patryk Goworowski & Patrick Michalik",
        version = "1.15.0",
        licenseType = "Apache-2.0",
        url = "https://github.com/patrykandpatrick/vico",
        licenseText = "Copyright 2024 Patryk Goworowski & Patrick Michalik\n\n$APACHE_2_TEXT"
    ),
    OpenSourceLibrary(
        name = "Lottie Compose",
        author = "Airbnb, Inc.",
        version = "6.6.2",
        licenseType = "Apache-2.0",
        url = "https://airbnb.io/lottie/",
        licenseText = "Copyright 2018 Airbnb, Inc.\n\n$APACHE_2_TEXT"
    ),
    OpenSourceLibrary(
        name = "Multiplatform Markdown Renderer M3",
        author = "Mike Penz",
        version = "0.27.0",
        licenseType = "Apache-2.0",
        url = "https://github.com/mikepenz/multiplatform-markdown-renderer",
        licenseText = "Copyright 2024 Mike Penz\n\n$APACHE_2_TEXT"
    ),
    OpenSourceLibrary(
        name = "PostHog Android SDK",
        author = "PostHog, Inc.",
        version = "3.x",
        licenseType = "MIT",
        url = "https://github.com/PostHog/posthog-android",
        licenseText = "Copyright (c) PostHog, Inc.\n\n$MIT_LICENSE_TEMPLATE"
    ),
    OpenSourceLibrary(
        name = "RevenueCat Purchases Android",
        author = "RevenueCat, Inc.",
        version = "10.14.1",
        licenseType = "MIT",
        url = "https://github.com/RevenueCat/purchases-android",
        licenseText = "Copyright (c) RevenueCat, Inc.\n\n$MIT_LICENSE_TEMPLATE"
    ),
    OpenSourceLibrary(
        name = "Clerk Android SDK",
        author = "Clerk, Inc.",
        version = "1.0.10",
        licenseType = "MIT",
        url = "https://clerk.com",
        licenseText = "Copyright (c) Clerk, Inc.\n\n$MIT_LICENSE_TEMPLATE"
    ),
    OpenSourceLibrary(
        name = "Firebase Android SDK (Analytics & Crashlytics)",
        author = "Google LLC",
        version = "BOM 34.15.0",
        licenseType = "Apache-2.0",
        url = "https://firebase.google.com",
        licenseText = "Copyright 2026 Google LLC\n\n$APACHE_2_TEXT"
    ),
    OpenSourceLibrary(
        name = "Robolectric, Roborazzi & JUnit",
        author = "Robolectric / Takahiro Menju / JUnit",
        version = "4.16.1 / 1.59.0 / 4.13.2",
        licenseType = "MIT / Apache-2.0 / EPL-1.0",
        url = "https://robolectric.org",
        licenseText = "Robolectric & Roborazzi: MIT / Apache-2.0\n\n$MIT_LICENSE_TEMPLATE\n\nJUnit 4:\n$EPL_1_TEXT"
    ),
    OpenSourceLibrary(
        name = "Icons8 (App Icons & Visual Assets)",
        author = "Icons8 LLC",
        version = "icons8.com",
        licenseType = "Icons8 License",
        url = "https://icons8.com",
        licenseText = ICONS8_LICENSE_TEXT
    )
)

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun DarkPinkWebViewScreen(
    title: String,
    url: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var progress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var currentUrl by remember { mutableStateOf(url) }

    BackHandler {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            onBack()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                webViewRef?.stopLoading()
                webViewRef?.destroy()
            } catch (_: Exception) {}
        }
    }

    val darkPinkTop = Color(0xFF4A0724)
    val darkPinkHeader = Color(0xFF6B0B35)
    val darkPinkAccent = Color(0xFFEC4899)
    val darkPinkBorder = Color(0xFF9D174D)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(darkPinkTop)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("dark_pink_webview_screen")
    ) {
        // Sleek Dark Pink Header Toolbar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(darkPinkTop, darkPinkHeader)
                    )
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        val wv = webViewRef
                        if (wv != null && wv.canGoBack()) wv.goBack() else onBack()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .testTag("webview_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.back_icon),
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = Color(0xFFF9A8D4),
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = currentUrl.removePrefix("https://").removePrefix("http://"),
                            color = Color(0xFFFBCFE8),
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = { webViewRef?.reload() },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = stringResource(R.string.about_reload_page),
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(
                    onClick = {
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl)))
                        } catch (_: Exception) {}
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = stringResource(R.string.about_open_in_browser),
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (isLoading && progress in 1..99) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = darkPinkAccent,
                    trackColor = darkPinkBorder.copy(alpha = 0.4f)
                )
            } else if (isLoading) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = darkPinkAccent,
                    trackColor = darkPinkBorder.copy(alpha = 0.4f)
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(darkPinkBorder.copy(alpha = 0.55f))
                )
            }
        }

        // Framed WebView Surface
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 4.dp),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = Color(0xFF1F0612),
            border = BorderStroke(1.dp, darkPinkBorder.copy(alpha = 0.4f))
        ) {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)),
                factory = { ctx ->
                    WebView(ctx).apply {
                        setBackgroundColor(android.graphics.Color.parseColor("#1F0612"))
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.loadWithOverviewMode = true
                        settings.useWideViewPort = true
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val nextUrl = request?.url?.toString() ?: return false
                                return if (nextUrl.startsWith("http://") || nextUrl.startsWith("https://")) {
                                    currentUrl = nextUrl
                                    false
                                } else {
                                    try {
                                        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(nextUrl)))
                                    } catch (_: Exception) {}
                                    true
                                }
                            }

                            override fun onPageStarted(view: WebView?, pageUrl: String?, favicon: Bitmap?) {
                                isLoading = true
                                if (!pageUrl.isNullOrBlank()) currentUrl = pageUrl
                            }

                            override fun onPageFinished(view: WebView?, pageUrl: String?) {
                                isLoading = false
                                if (!pageUrl.isNullOrBlank()) currentUrl = pageUrl
                            }
                        }

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                progress = newProgress
                                if (newProgress >= 100) isLoading = false
                            }
                        }

                        loadUrl(url)
                        webViewRef = this
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpenSourceLicensesScreen(
    onBack: () -> Unit,
    onOpenUrl: (String, String) -> Unit
) {
    BackHandler { onBack() }

    var selectedLibrary by remember { mutableStateOf<OpenSourceLibrary?>(null) }

    val responsive = rememberResponsiveSpec()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .testTag("open_source_licenses_screen")
    ) {
        PinkLightStromalBackground(modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = if (responsive.isTinyWidth) 12.dp else 16.dp,
                        vertical = if (responsive.isVeryCompactHeight) 6.dp else 10.dp
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, Color(0xFFFBCFE8)),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("licenses_back_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back_icon),
                            tint = Color(0xFF0F172A),
                            modifier = Modifier.size(if (responsive.isTinyWidth) 20.dp else 22.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(if (responsive.isTinyWidth) 10.dp else 12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.open_source_licenses),
                        color = Color(0xFF0F172A),
                        fontSize = responsive.sp(20f, min = 16.5f, max = 20f),
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.about_licenses_subtitle),
                        color = Color(0xFF475569),
                        fontSize = responsive.sp(12.5f, min = 11f, max = 12.5f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    horizontal = responsive.horizontalPadding,
                    vertical = if (responsive.isCompactHeight) 8.dp else 12.dp
                ),
                verticalArrangement = Arrangement.spacedBy(if (responsive.isTinyWidth) 8.dp else 10.dp)
            ) {
                items(APP_OPEN_SOURCE_LIBRARIES, key = { it.name }) { lib ->
                    Surface(
                        onClick = { selectedLibrary = lib },
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White.copy(alpha = 0.94f),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("license_item_${lib.name}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = if (responsive.isTinyWidth) 12.dp else 16.dp,
                                    vertical = if (responsive.isTinyWidth) 12.dp else 14.dp
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = lib.name,
                                    color = Color(0xFF0F172A),
                                    fontSize = responsive.sp(14.5f, min = 13f, max = 14.5f),
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "${lib.author} • ${lib.version}",
                                    color = Color(0xFF64748B),
                                    fontSize = responsive.sp(12f, min = 11f, max = 12f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFFFFEEF4),
                                    border = BorderStroke(1.dp, Color(0xFFFBCFE8))
                                ) {
                                    Text(
                                        text = lib.licenseType,
                                        color = Color(0xFFBE185D),
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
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
                }
            }
        }
    }

    selectedLibrary?.let { lib ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val scope = rememberCoroutineScope()
        val dismissSheet: () -> Unit = {
            scope.launch {
                try {
                    sheetState.hide()
                } catch (_: Exception) {}
                selectedLibrary = null
            }
        }

        ModalBottomSheet(
            onDismissRequest = { selectedLibrary = null },
            sheetState = sheetState,
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            dragHandle = null
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(
                        horizontal = if (responsive.isCompactWidth) 18.dp else 24.dp,
                        vertical = if (responsive.isCompactHeight) 14.dp else 20.dp
                    )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = lib.name,
                            color = Color(0xFF0F172A),
                            fontSize = responsive.sp(18f, min = 15.5f, max = 18f),
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "${lib.author} (${lib.licenseType})",
                            color = Color(0xFFBE185D),
                            fontSize = responsive.sp(12.5f, min = 11f, max = 12.5f),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Surface(
                        onClick = dismissSheet,
                        shape = CircleShape,
                        color = Color(0xFFF1F5F9),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(36.dp)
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

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFF8FAFC),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(
                            min = 140.dp,
                            max = when {
                                responsive.isVeryCompactHeight -> 180.dp
                                responsive.isCompactHeight -> 230.dp
                                else -> 320.dp
                            }
                        )
                ) {
                    Text(
                        text = lib.licenseText,
                        color = Color(0xFF334155),
                        fontSize = 11.5.sp,
                        lineHeight = 17.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    onClick = {
                        val targetName = lib.name
                        val targetUrl = lib.url
                        selectedLibrary = null
                        onOpenUrl(targetName, targetUrl)
                    },
                    shape = CircleShape,
                    color = Color(0xFFBE185D),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = lib.url.removePrefix("https://"),
                            color = Color.White,
                            fontSize = responsive.sp(13.5f, min = 12f, max = 13.5f),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
