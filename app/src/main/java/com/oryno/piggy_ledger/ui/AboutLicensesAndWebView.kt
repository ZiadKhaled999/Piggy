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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.oryno.piggy_ledger.R

data class OpenSourceLicense(
    val name: String,
    val url: String
)

private val APP_LICENSES = listOf(
    OpenSourceLicense(
        name = "Apache License 2.0",
        url = "https://www.apache.org/licenses/LICENSE-2.0"
    ),
    OpenSourceLicense(
        name = "MIT License",
        url = "https://opensource.org/license/mit"
    ),
    OpenSourceLicense(
        name = "Eclipse Public License 1.0",
        url = "https://www.eclipse.org/legal/epl-v10.html"
    ),
    OpenSourceLicense(
        name = "Icons8 License",
        url = "https://icons8.com/license"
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
        androidx.compose.runtime.DisposableEffect(Unit) {
            onDispose {
                webViewRef?.stopLoading()
                webViewRef?.destroy()
                webViewRef = null
            }
        }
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
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.loadWithOverviewMode = true
                        settings.useWideViewPort = true
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val parsedUri = request?.url ?: return true
                                val scheme = parsedUri.scheme?.lowercase(java.util.Locale.ROOT)
                                return when (scheme) {
                                    "https" -> {
                                        currentUrl = parsedUri.toString()
                                        false
                                    }
                                    "mailto" -> {
                                        try {
                                            ctx.startActivity(Intent(Intent.ACTION_SENDTO, parsedUri))
                                        } catch (_: Exception) {}
                                        true
                                    }
                                    else -> true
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

                        val safeInitialUrl = Uri.parse(url)
                        if (safeInitialUrl.scheme?.lowercase(java.util.Locale.ROOT) == "https") {
                            loadUrl(url)
                        }
                        webViewRef = this
                    }
                }
            )
        }
    }
}

@Composable
fun OpenSourceLicensesScreen(
    onBack: () -> Unit,
    onOpenUrl: (String, String) -> Unit
) {
    BackHandler { onBack() }

    val responsive = rememberResponsiveSpec()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .testTag("open_source_licenses_screen")
    ) {
        PinkLightStromalBackground(modifier = Modifier.fillMaxSize())

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(
                start = responsive.horizontalPadding,
                end = responsive.horizontalPadding,
                top = if (responsive.isVeryCompactHeight) 56.dp else 66.dp,
                bottom = if (responsive.isCompactHeight) 16.dp else 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(if (responsive.isTinyWidth) 8.dp else 10.dp)
        ) {
            item(key = "licenses_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.open_source_licenses),
                        color = Color(0xFF0F172A),
                        fontSize = responsive.sp(22f, min = 18f, max = 22f),
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.about_licenses_subtitle),
                        color = Color(0xFF64748B),
                        fontSize = responsive.sp(13f, min = 11.5f, max = 13f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            items(APP_LICENSES, key = { it.name }) { license ->
                Surface(
                    onClick = { onOpenUrl(license.name, license.url) },
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, Color(0xFFFBCFE8).copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .testTag("license_item_${license.name}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = if (responsive.isTinyWidth) 14.dp else 16.dp,
                                vertical = if (responsive.isTinyWidth) 14.dp else 16.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = license.name,
                            color = Color(0xFF0F172A),
                            fontSize = responsive.sp(15f, min = 13.5f, max = 15.5f),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = license.url,
                            tint = Color(0xFFBE185D),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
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
                    start = if (responsive.isTinyWidth) 12.dp else 16.dp,
                    top = if (responsive.isVeryCompactHeight) 6.dp else 10.dp
                )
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
    }
}
