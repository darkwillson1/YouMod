package com.example.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.data.local.DownloadStatus
import com.example.data.preferences.AppBackgroundPreset
import com.example.data.preferences.ModSettings
import com.example.media.YouTubeModScripts
import com.example.ui.components.BrandLogoBadge
import com.example.ui.viewmodel.StreamixUiState

class ModdedWebView(context: Context) : WebView(context) {
    var keepPlayingInBackground: Boolean = true

    override fun onWindowVisibilityChanged(visibility: Int) {
        if (keepPlayingInBackground && visibility != View.VISIBLE) {
            super.onWindowVisibilityChanged(View.VISIBLE)
        } else {
            super.onWindowVisibilityChanged(visibility)
        }
    }
}

private class StreamixJsBridge(
    private val onLocationChanged: (url: String, title: String) -> Unit,
    private val onAdSkipped: () -> Unit,
    private val onPromosHidden: (Int) -> Unit,
    private val onSponsorSkipped: (String) -> Unit,
    private val onCycleSpeed: () -> Unit,
    private val onOpenQuickMods: () -> Unit,
    private val onRequestDownloadCurrentVideo: () -> Unit,
    private val onVideoDownloadInfoExtracted: (json: String) -> Unit,
    private val onYouTubeAccountSync: (isSignedIn: Boolean, name: String, handle: String, avatarUrl: String, channelsJson: String) -> Unit,
    private val onYouTubeAccountSyncResult: (isSignedIn: Boolean, name: String, handle: String, avatarUrl: String, channelsJson: String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun onUrlChanged(url: String, title: String) {
        mainHandler.post { onLocationChanged(url, title) }
    }

    @JavascriptInterface
    fun onAdSkipped() {
        mainHandler.post { onAdSkipped.invoke() }
    }

    @JavascriptInterface
    fun onPromosHidden(count: Int) {
        mainHandler.post { onPromosHidden.invoke(count) }
    }

    @JavascriptInterface
    fun onSponsorSkipped(category: String) {
        mainHandler.post { onSponsorSkipped.invoke(category) }
    }

    @JavascriptInterface
    fun onCycleSpeed() {
        mainHandler.post { onCycleSpeed.invoke() }
    }

    @JavascriptInterface
    fun onOpenQuickMods() {
        mainHandler.post { onOpenQuickMods.invoke() }
    }

    @JavascriptInterface
    fun onRequestDownloadCurrentVideo() {
        mainHandler.post { onRequestDownloadCurrentVideo.invoke() }
    }

    @JavascriptInterface
    fun onVideoDownloadInfoExtracted(json: String) {
        mainHandler.post { onVideoDownloadInfoExtracted.invoke(json) }
    }

    @JavascriptInterface
    fun onYouTubeAccountSync(
        isSignedIn: Boolean,
        name: String,
        handle: String,
        avatarUrl: String,
        channelsJson: String
    ) {
        mainHandler.post {
            onYouTubeAccountSync.invoke(isSignedIn, name, handle, avatarUrl, channelsJson)
        }
    }

    @JavascriptInterface
    fun onYouTubeAccountSyncResult(
        isSignedIn: Boolean,
        name: String,
        handle: String,
        avatarUrl: String,
        channelsJson: String
    ) {
        mainHandler.post {
            onYouTubeAccountSyncResult.invoke(isSignedIn, name, handle, avatarUrl, channelsJson)
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun rememberYouTubeModWebView(
    onLocationChanged: (url: String, title: String, videoId: String?) -> Unit,
    onAdSkipped: () -> Unit,
    onPromosHidden: (Int) -> Unit,
    onSponsorSkipped: (String) -> Unit,
    onCycleSpeed: () -> Unit,
    onOpenQuickMods: () -> Unit,
    onRequestDownloadCurrentVideo: () -> Unit,
    onVideoDownloadInfoExtracted: (json: String) -> Unit,
    onYouTubeAccountSync: (isSignedIn: Boolean, name: String, handle: String, avatarUrl: String, channelsJson: String) -> Unit,
    onYouTubeAccountSyncResult: (isSignedIn: Boolean, name: String, handle: String, avatarUrl: String, channelsJson: String) -> Unit,
    onProgressChanged: (Int) -> Unit,
    onEnterFullscreen: (View, WebChromeClient.CustomViewCallback) -> Unit,
    onExitFullscreen: () -> Unit
): ModdedWebView {
    val context = LocalContext.current
    val latestCycleSpeed by rememberUpdatedState(onCycleSpeed)
    val latestOpenQuickMods by rememberUpdatedState(onOpenQuickMods)
    val latestRequestDownload by rememberUpdatedState(onRequestDownloadCurrentVideo)
    val latestDownloadInfoExtracted by rememberUpdatedState(onVideoDownloadInfoExtracted)
    val latestAccountSync by rememberUpdatedState(onYouTubeAccountSync)
    val latestAccountSyncResult by rememberUpdatedState(onYouTubeAccountSyncResult)

    return remember {
        ModdedWebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            // Transparent WebView allows AppBackgroundLayer (gradients & gallery wallpapers) to fuse right behind YouMod!
            setBackgroundColor(android.graphics.Color.TRANSPARENT)

            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)
            cookieManager.setAcceptThirdPartyCookies(this, true)

            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                mediaPlaybackRequiresUserGesture = false
                useWideViewPort = true
                loadWithOverviewMode = true
                builtInZoomControls = false
                displayZoomControls = false
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                val defaultUa = userAgentString
                if (defaultUa.contains("; wv")) {
                    userAgentString = defaultUa.replace("; wv", "")
                }
            }

            addJavascriptInterface(
                StreamixJsBridge(
                    onLocationChanged = { url, title ->
                        onLocationChanged(url, title, YouTubeModScripts.extractVideoId(url))
                    },
                    onAdSkipped = onAdSkipped,
                    onPromosHidden = onPromosHidden,
                    onSponsorSkipped = onSponsorSkipped,
                    onCycleSpeed = { latestCycleSpeed() },
                    onOpenQuickMods = { latestOpenQuickMods() },
                    onRequestDownloadCurrentVideo = { latestRequestDownload() },
                    onVideoDownloadInfoExtracted = { json -> latestDownloadInfoExtracted(json) },
                    onYouTubeAccountSync = { signedIn, name, handle, avatarUrl, channelsJson ->
                        latestAccountSync(signedIn, name, handle, avatarUrl, channelsJson)
                    },
                    onYouTubeAccountSyncResult = { signedIn, name, handle, avatarUrl, channelsJson ->
                        latestAccountSyncResult(signedIn, name, handle, avatarUrl, channelsJson)
                    }
                ),
                "StreamixBridge"
            )

            webViewClient = object : WebViewClient() {
                private var sawGoogleLoginPage = false
                private var didInitialAccountSync = false

                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val scheme = request?.url?.scheme?.lowercase().orEmpty()
                    return scheme != "http" && scheme != "https"
                }

                override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                    super.doUpdateVisitedHistory(view, url, isReload)
                    if (url != null) {
                        onLocationChanged(url, view?.title.orEmpty(), YouTubeModScripts.extractVideoId(url))
                    }
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    super.onPageStarted(view, url, favicon)
                    if (url != null) {
                        if (url.contains("accounts.google.")) {
                            sawGoogleLoginPage = true
                        }
                        onLocationChanged(url, view?.title.orEmpty(), YouTubeModScripts.extractVideoId(url))
                    }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    CookieManager.getInstance().flush()
                    if (url != null) {
                        onLocationChanged(url, view?.title.orEmpty(), YouTubeModScripts.extractVideoId(url))
                        val isYouTubeHost = url.contains("youtube.com")
                        if (sawGoogleLoginPage && isYouTubeHost) {
                            sawGoogleLoginPage = false
                            didInitialAccountSync = true
                            view?.postDelayed({
                                view.evaluateJavascript(YouTubeModScripts.buildActiveAccountSyncScript(), null)
                            }, 650L)
                        } else if (!didInitialAccountSync && isYouTubeHost) {
                            didInitialAccountSync = true
                            view?.postDelayed({
                                view.evaluateJavascript(YouTubeModScripts.buildActiveAccountSyncScript(), null)
                            }, 950L)
                        }
                    }
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    onProgressChanged(newProgress)
                }

                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                    if (view != null && callback != null) {
                        onEnterFullscreen(view, callback)
                    }
                }

                override fun onHideCustomView() {
                    onExitFullscreen()
                }
            }

            loadUrl("https://m.youtube.com")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun YouTubeModScreen(
    webView: ModdedWebView,
    loadingProgress: Int,
    fullscreenView: View?,
    onExitFullscreen: () -> Unit,
    uiState: StreamixUiState,
    quickModsOpen: Boolean,
    onQuickModsOpenChange: (Boolean) -> Unit,
    onUpdateModSettings: ((ModSettings) -> ModSettings) -> Unit,
    onCycleSpeed: () -> Unit,
    onSelectBackgroundPreset: (AppBackgroundPreset) -> Unit,
    onImportCustomBackground: (Uri) -> Unit,
    onImportCustomBackgroundVideo: (Uri) -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenLogoDesigner: () -> Unit,
    onSelectSearchIconColor: (Long?) -> Unit,
    onSyncYouTubeNow: () -> Unit,
    onDownloadCurrentVideo: () -> Unit,
    onOpenDownloadedVideo: (String) -> Unit,
    onGoHome: () -> Unit,
    homeResetSignal: Int,
    onOpenOfflineVault: () -> Unit,
    onDisableOfflineMode: () -> Unit,
    onOpenFullModsStudio: () -> Unit,
    onConsumeModToast: () -> Unit,
    onConsumePendingOpenUrl: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val activity = context as? Activity

    val modSettings = uiState.preferences.modSettings
    val modAccent = Color(modSettings.modAccentHex)
    val customSearchIconColor = uiState.preferences.searchIconColorHex?.let { Color(it) }
    val telemetry = uiState.modTelemetry

    var isSearchOpen by rememberSaveable { mutableStateOf(false) }
    var searchText by rememberSaveable { mutableStateOf("") }
    val searchFocusRequester = remember { FocusRequester() }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onImportCustomBackground(uri)
        }
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onImportCustomBackgroundVideo(uri)
        }
    }

    LaunchedEffect(isSearchOpen) {
        if (isSearchOpen) {
            searchFocusRequester.requestFocus()
        }
    }

    LaunchedEffect(homeResetSignal) {
        if (homeResetSignal > 0) {
            isSearchOpen = false
        }
    }

    LaunchedEffect(modSettings.backgroundPlayEnabled) {
        webView.keepPlayingInBackground = modSettings.backgroundPlayEnabled
    }

    LaunchedEffect(
        modSettings,
        uiState.preferences.backgroundPreset,
        telemetry.currentYouTubeUrl,
        telemetry.currentIntel,
        loadingProgress
    ) {
        if (loadingProgress >= 35) {
            val dislikeLabel = telemetry.currentIntel?.dislikeStats?.let {
                YouTubeModScripts.formatCompactLong(it.dislikes)
            }
            val segments = telemetry.currentIntel?.sponsorSegments.orEmpty()
            val script = YouTubeModScripts.buildModPatchScript(
                settings = modSettings,
                sponsorSegments = segments,
                dislikeLabel = dislikeLabel,
                backgroundPreset = uiState.preferences.backgroundPreset
            )
            webView.evaluateJavascript(script, null)
        }
    }

    LaunchedEffect(telemetry.pendingOpenUrl) {
        val url = telemetry.pendingOpenUrl
        if (!url.isNullOrBlank()) {
            webView.loadUrl(url)
            onConsumePendingOpenUrl()
        }
    }

    DisposableEffect(fullscreenView) {
        val window = activity?.window
        if (window != null && fullscreenView != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (window != null && fullscreenView != null) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                val controller = WindowCompat.getInsetsController(window, view)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    BackHandler(enabled = fullscreenView != null || isSearchOpen || webView.canGoBack()) {
        when {
            fullscreenView != null -> onExitFullscreen()
            isSearchOpen -> isSearchOpen = false
            webView.canGoBack() -> webView.goBack()
        }
    }

    fun submitYouTubeSearch() {
        val q = searchText.trim()
        if (q.isNotEmpty()) {
            val encoded = Uri.encode(q)
            webView.loadUrl("https://m.youtube.com/results?search_query=$encoded")
        }
        isSearchOpen = false
    }

    if (quickModsOpen) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val selectablePresets = AppBackgroundPreset.entries.filter {
            it != AppBackgroundPreset.CUSTOM_IMAGE && it != AppBackgroundPreset.CUSTOM_VIDEO
        }
        ModalBottomSheet(
            onDismissRequest = { onQuickModsOpenChange(false) },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "YouMod en Vivo",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Fusión directa de mods, navegación y fondo",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            onQuickModsOpenChange(false)
                            onOpenFullModsStudio()
                        }
                    ) {
                        Text("Estudio")
                    }
                }

                // Fused YouTube Destination Shortcuts (since native m.youtube header/footer are replaced)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (telemetry.currentYouTubeVideoId != null) {
                        item {
                            AssistChip(
                                onClick = {
                                    onQuickModsOpenChange(false)
                                    onDownloadCurrentVideo()
                                },
                                label = { Text("Descargar Offline") },
                                leadingIcon = {
                                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            )
                        }
                    }
                    item {
                        AssistChip(
                            onClick = {
                                onQuickModsOpenChange(false)
                                onSyncYouTubeNow()
                            },
                            label = { Text("Sincronizar YT") },
                            leadingIcon = {
                                Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        )
                    }
                    item {
                        AssistChip(
                            onClick = {
                                onQuickModsOpenChange(false)
                                onOpenProfile()
                            },
                            label = { Text("Mi Perfil") },
                            leadingIcon = {
                                Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        )
                    }
                    item {
                        AssistChip(
                            onClick = {
                                onQuickModsOpenChange(false)
                                onOpenLogoDesigner()
                            },
                            label = { Text("Dibujar Logo") },
                            leadingIcon = {
                                Icon(Icons.Filled.Brush, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        )
                    }
                    item {
                        AssistChip(
                            onClick = {
                                onQuickModsOpenChange(false)
                                onGoHome()
                            },
                            label = { Text("Inicio") },
                            leadingIcon = {
                                Icon(Icons.Filled.Home, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        )
                    }
                    item {
                        AssistChip(
                            onClick = {
                                webView.loadUrl("https://m.youtube.com/feed/subscriptions")
                                onQuickModsOpenChange(false)
                            },
                            label = { Text("Suscripciones") },
                            leadingIcon = {
                                Icon(Icons.Filled.Subscriptions, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        )
                    }
                    item {
                        AssistChip(
                            onClick = {
                                webView.loadUrl("https://m.youtube.com/feed/library")
                                onQuickModsOpenChange(false)
                            },
                            label = { Text("Tu Biblioteca") },
                            leadingIcon = {
                                Icon(Icons.Filled.VideoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        )
                    }
                    item {
                        AssistChip(
                            onClick = {
                                webView.reload()
                                onQuickModsOpenChange(false)
                            },
                            label = { Text("Recargar") },
                            leadingIcon = {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Fondo fusionado",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Image,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Foto")
                        }
                        OutlinedButton(
                            onClick = {
                                videoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Movie,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Video")
                        }
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(selectablePresets, key = { it.name }) { preset ->
                        val selected = uiState.preferences.backgroundPreset == preset
                        Box(
                            modifier = Modifier
                                .size(width = 48.dp, height = 34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color(preset.startHex), Color(preset.endHex))
                                    )
                                )
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) modAccent else MaterialTheme.colorScheme.outline,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { onSelectBackgroundPreset(preset) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = preset.label,
                                    tint = if (preset.isLight) Color.Black else Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                QuickModSwitchRow(
                    title = "Bloquear y saltar anuncios",
                    checked = modSettings.adBlockEnabled,
                    onCheckedChange = { v -> onUpdateModSettings { it.copy(adBlockEnabled = v) } }
                )
                QuickModSwitchRow(
                    title = "SponsorBlock automático",
                    checked = modSettings.sponsorBlockEnabled,
                    onCheckedChange = { v -> onUpdateModSettings { it.copy(sponsorBlockEnabled = v) } }
                )
                QuickModSwitchRow(
                    title = "Return YouTube Dislike",
                    checked = modSettings.returnDislikeEnabled,
                    onCheckedChange = { v -> onUpdateModSettings { it.copy(returnDislikeEnabled = v) } }
                )
                QuickModSwitchRow(
                    title = "Ocultar Shorts",
                    checked = modSettings.hideShortsEnabled,
                    onCheckedChange = { v -> onUpdateModSettings { it.copy(hideShortsEnabled = v) } }
                )
                QuickModSwitchRow(
                    title = "Fusionar fondo con la página",
                    checked = modSettings.oledThemeEnabled,
                    onCheckedChange = { v -> onUpdateModSettings { it.copy(oledThemeEnabled = v) } }
                )

                Text(
                    text = "Velocidad forzada (${modSettings.forcedSpeed}x)",
                    style = MaterialTheme.typography.titleSmall
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(1.0f, 1.25f, 1.5f, 2.0f, 2.5f, 3.0f).forEach { speed ->
                        FilterChip(
                            selected = modSettings.forcedSpeed == speed,
                            onClick = { onUpdateModSettings { it.copy(forcedSpeed = speed) } },
                            label = { Text("${speed}x") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = modAccent,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Color de lupita",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = customSearchIconColor ?: MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                }
                val quickSearchSwatches = listOf(
                    0xFFFFFFFFL,
                    0xFFFF2E4CL,
                    0xFF00E5FFL,
                    0xFFFFC400L,
                    0xFFA855F7L,
                    0xFF00E676L,
                    0xFFFF6D00L,
                    0xFFEC4899L,
                    0xFF14141BL
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        FilterChip(
                            selected = uiState.preferences.searchIconColorHex == null,
                            onClick = { onSelectSearchIconColor(null) },
                            label = { Text("Auto") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = modAccent,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                    items(quickSearchSwatches) { hex ->
                        val selected = uiState.preferences.searchIconColorHex == hex
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) modAccent else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape
                                )
                                .clickable { onSelectSearchIconColor(hex) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (fullscreenView != null) {
        AndroidView(
            factory = { ctx ->
                FrameLayout(ctx).apply {
                    (fullscreenView.parent as? ViewGroup)?.removeView(fullscreenView)
                    addView(
                        fullscreenView,
                        FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.MATCH_PARENT
                        )
                    )
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        )
        return
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Unified Fused YouMod Top Header (replaces YouTube's native mobile topbar seamlessly)
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
            tonalElevation = 0.dp
        ) {
            Column {
                AnimatedContent(targetState = isSearchOpen, label = "youmod_header_search") { searching ->
                    if (searching) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            IconButton(
                                onClick = { isSearchOpen = false },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Cerrar búsqueda"
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    BasicTextField(
                                        value = searchText,
                                        onValueChange = { searchText = it },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        cursorBrush = SolidColor(modAccent),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                        keyboardActions = KeyboardActions(onSearch = { submitYouTubeSearch() }),
                                        modifier = Modifier
                                            .weight(1f)
                                            .focusRequester(searchFocusRequester)
                                            .testTag("youmod_search_input"),
                                        decorationBox = { innerTextField ->
                                            if (searchText.isEmpty()) {
                                                Text(
                                                    text = "Buscar en YouMod...",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            innerTextField()
                                        }
                                    )
                                    if (searchText.isNotEmpty()) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Limpiar búsqueda",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clickable { searchText = "" }
                                        )
                                    }
                                }
                            }
                            IconButton(
                                onClick = { submitYouTubeSearch() },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("youmod_search_submit_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = "Buscar",
                                    tint = customSearchIconColor ?: modAccent
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (webView.canGoBack()) {
                                IconButton(
                                    onClick = { webView.goBack() },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Atrás"
                                    )
                                }
                            }

                            // YouMod fused custom brand emblem
                            BrandLogoBadge(
                                customLogoPath = uiState.preferences.customLogoPath,
                                brandName = uiState.preferences.customBrandName,
                                accentColor = modAccent,
                                brandNameColor = uiState.preferences.customBrandNameColorHex?.let { Color(it) },
                                iconSize = 26.dp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onGoHome() }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            )

                            Spacer(modifier = Modifier.weight(1f))

                            IconButton(
                                onClick = { isSearchOpen = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("youmod_search_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = "Buscar en YouMod",
                                    tint = customSearchIconColor ?: MaterialTheme.colorScheme.onSurface
                                )
                            }

                            if (telemetry.currentYouTubeVideoId != null) {
                                val ytEntityId = "yt_${telemetry.currentYouTubeVideoId}"
                                val existingDownload = uiState.allVideos.firstOrNull { it.video.id == ytEntityId }
                                val dlStatus = existingDownload?.downloadStatus ?: DownloadStatus.NOT_DOWNLOADED
                                IconButton(
                                    onClick = {
                                        if (dlStatus == DownloadStatus.COMPLETED) {
                                            onOpenDownloadedVideo(ytEntityId)
                                        } else {
                                            onDownloadCurrentVideo()
                                        }
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("yt_mod_download_button")
                                ) {
                                    when {
                                        telemetry.isResolvingDownload ||
                                            dlStatus == DownloadStatus.QUEUED ||
                                            dlStatus == DownloadStatus.DOWNLOADING -> {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                                color = modAccent
                                            )
                                        }
                                        dlStatus == DownloadStatus.COMPLETED -> {
                                            Icon(
                                                imageVector = Icons.Filled.CloudDone,
                                                contentDescription = "Ver video descargado offline",
                                                tint = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                        else -> {
                                            Icon(
                                                imageVector = Icons.Filled.Download,
                                                contentDescription = "Descargar para ver sin internet",
                                                tint = modAccent
                                            )
                                        }
                                    }
                                }

                                val isBookmarked = uiState.modBookmarks.any {
                                    it.videoId == telemetry.currentYouTubeVideoId
                                }
                                IconButton(
                                    onClick = onToggleBookmark,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("yt_mod_bookmark_button")
                                ) {
                                    Icon(
                                        imageVector = if (isBookmarked) {
                                            Icons.Filled.Bookmark
                                        } else {
                                            Icons.Outlined.BookmarkBorder
                                        },
                                        contentDescription = "Guardar marcador",
                                        tint = if (isBookmarked) modAccent else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            } else {
                                IconButton(
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("youmod_pick_wallpaper_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Wallpaper,
                                        contentDescription = "Cambiar fondo",
                                        tint = modAccent
                                    )
                                }
                            }

                            Surface(
                                onClick = { onQuickModsOpenChange(true) },
                                color = modAccent.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .padding(end = 2.dp)
                                    .testTag("yt_mod_quick_pill")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Tune,
                                        contentDescription = null,
                                        tint = modAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "${uiState.activeModsCount}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = modAccent,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            IconButton(
                                onClick = onOpenProfile,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("youmod_profile_button")
                            ) {
                                val synced = uiState.preferences.syncedYouTube
                                val effectiveProfileName = if (
                                    uiState.preferences.profileName == "Usuario YouMod" &&
                                    synced.accountName.isNotBlank()
                                ) {
                                    synced.accountName
                                } else {
                                    uiState.preferences.profileName
                                }
                                UserProfileAvatar(
                                    displayName = effectiveProfileName,
                                    localAvatarPath = uiState.preferences.profileAvatarPath,
                                    ytAvatarUrl = synced.avatarUrl.ifBlank { null },
                                    accentColor = modAccent,
                                    size = 30.dp
                                )
                            }
                        }
                    }
                }

                val activeVideoId = telemetry.currentYouTubeVideoId
                AnimatedVisibility(visible = activeVideoId != null) {
                    val intel = telemetry.currentIntel
                    val dislikes = intel?.dislikeStats
                    val segments = intel?.sponsorSegments.orEmpty()

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.56f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                if (modSettings.returnDislikeEnabled && dislikes != null) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.ThumbUp,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = YouTubeModScripts.formatCompactLong(dislikes.likes),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(
                                            imageVector = Icons.Filled.ThumbDown,
                                            contentDescription = null,
                                            tint = modAccent,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = YouTubeModScripts.formatCompactLong(dislikes.dislikes),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = modAccent
                                        )
                                    }
                                }

                                if (modSettings.sponsorBlockEnabled) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Shield,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = if (segments.isEmpty()) {
                                                "SponsorBlock"
                                            } else {
                                                "${segments.size} segmentos"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.8f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.clickable { onCycleSpeed() }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Speed,
                                        contentDescription = null,
                                        tint = modAccent,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "${modSettings.forcedSpeed}x",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = telemetry.lastModToast != null) {
                    Surface(
                        color = modAccent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onConsumeModToast() }
                    ) {
                        Text(
                            text = telemetry.lastModToast.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 5.dp, horizontal = 12.dp)
                        )
                    }
                }

                if (loadingProgress in 1..99) {
                    LinearProgressIndicator(
                        progress = { loadingProgress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = modAccent
                    )
                }
            }
        }

        if (uiState.isOfflineEffective) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(28.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(56.dp)
                    )
                    Text(
                        text = "Modo Offline Activo",
                        style = MaterialTheme.typography.headlineSmall,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "YouMod en vivo requiere conexión. Abre tu Bóveda Offline para reproducir tus videos descargados sin internet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = onOpenOfflineVault) {
                            Text("Ir a Bóveda Offline")
                        }
                        if (uiState.preferences.offlineModeEnabled) {
                            OutlinedButton(onClick = onDisableOfflineMode) {
                                Text("Volver Online")
                            }
                        }
                    }
                }
            }
        } else {
            AndroidView(
                factory = {
                    (webView.parent as? ViewGroup)?.removeView(webView)
                    webView
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun QuickModSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
