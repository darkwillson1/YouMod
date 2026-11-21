package com.example

import android.net.Uri
import android.os.Bundle
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.local.DownloadStatus
import com.example.data.local.VideoWithDownload
import com.example.data.preferences.AppBackgroundPreset
import com.example.media.YouTubeModScripts
import com.example.ui.components.AppBackgroundLayer
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.OfflineStatusBanner
import com.example.ui.navigation.LogoDesignerRoute
import com.example.ui.navigation.ModsRoute
import com.example.ui.navigation.OfflineRoute
import com.example.ui.navigation.ProfileRoute
import com.example.ui.navigation.WatchRoute
import com.example.ui.navigation.YouTubeModRoute
import com.example.ui.screens.LogoDesignerScreen
import com.example.ui.screens.ModsStudioScreen
import com.example.ui.screens.OfflineVaultScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.WatchScreen
import com.example.ui.screens.YouTubeModScreen
import com.example.ui.screens.rememberYouTubeModWebView
import com.example.ui.theme.StreamixTheme
import com.example.ui.viewmodel.StreamixUiState
import com.example.ui.viewmodel.StreamixViewModel
import kotlinx.coroutines.launch

private enum class NavActionType {
    YOUTUBE_HOME,
    YOUTUBE_SUBSCRIPTIONS,
    MODS_STUDIO,
    OFFLINE
}

private data class TopLevelNavItem(
    val action: NavActionType,
    val route: Any,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as StreamixApplication

        setContent {
            val viewModel: StreamixViewModel = viewModel(
                factory = StreamixViewModel.factory(app.container.repository)
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val bgPreset = uiState.preferences.backgroundPreset
            val modAccent = Color(uiState.preferences.modSettings.modAccentHex)
            val hasWallpaperOrGradient = bgPreset != AppBackgroundPreset.OBSIDIAN

            StreamixTheme(
                darkTheme = !bgPreset.isLight,
                accentColor = modAccent,
                translucentSurfaces = hasWallpaperOrGradient
            ) {
                StreamixAppShell(
                    viewModel = viewModel,
                    uiState = uiState
                )
            }
        }
    }
}

@Composable
private fun StreamixAppShell(
    viewModel: StreamixViewModel,
    uiState: StreamixUiState
) {
    val context = LocalContext.current
    val playerSnapshot by viewModel.playerSnapshot.collectAsStateWithLifecycle()
    val activeComments by viewModel.activeVideoComments.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val isOnWatchScreen = currentDestination?.hasRoute<WatchRoute>() == true
    val isOnYouTubeModScreen = currentDestination?.hasRoute<YouTubeModRoute>() == true

    var webLoadingProgress by remember { mutableIntStateOf(0) }
    var webFullscreenView by remember { mutableStateOf<View?>(null) }
    var webFullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    var quickModsOpen by remember { mutableStateOf(false) }
    var homeResetSignal by remember { mutableIntStateOf(0) }
    var pendingDownloadTargetId by remember { mutableStateOf<String?>(null) }
    var pendingDownloadTitle by remember { mutableStateOf("") }
    lateinit var modWebView: com.example.ui.screens.ModdedWebView

    fun requestDownloadCurrentYouTubeVideo() {
        if (uiState.isOfflineEffective) {
            viewModel.failDownloadResolve("Conéctate a internet para descargar videos.")
            return
        }
        val activeId = uiState.modTelemetry.currentYouTubeVideoId
            ?: YouTubeModScripts.extractVideoId(modWebView.url)
        if (activeId.isNullOrBlank()) {
            viewModel.failDownloadResolve("Abre un video de YouTube para descargarlo")
            return
        }
        pendingDownloadTargetId = activeId
        pendingDownloadTitle = uiState.modTelemetry.currentYouTubeTitle
        viewModel.beginDownloadResolve()
        modWebView.evaluateJavascript(YouTubeModScripts.buildExtractCurrentVideoScript(), null)
    }

    modWebView = rememberYouTubeModWebView(
        onLocationChanged = viewModel::onYouTubeLocationChanged,
        onAdSkipped = viewModel::recordAdSkipped,
        onPromosHidden = viewModel::recordPromosHidden,
        onSponsorSkipped = viewModel::recordSponsorSkipped,
        onCycleSpeed = viewModel::cycleForcedSpeed,
        onOpenQuickMods = { quickModsOpen = true },
        onRequestDownloadCurrentVideo = ::requestDownloadCurrentYouTubeVideo,
        onVideoDownloadInfoExtracted = { extractedJson ->
            val targetId = pendingDownloadTargetId
                ?: uiState.modTelemetry.currentYouTubeVideoId
                ?: YouTubeModScripts.extractVideoId(modWebView.url)
            if (!targetId.isNullOrBlank()) {
                val cookies = CookieManager.getInstance().getCookie("https://m.youtube.com").orEmpty()
                val ua = modWebView.settings.userAgentString
                viewModel.downloadYouTubeVideo(
                    youtubeId = targetId,
                    fallbackTitle = pendingDownloadTitle.ifBlank { uiState.modTelemetry.currentYouTubeTitle },
                    liveInfoJson = extractedJson,
                    cookies = cookies,
                    userAgent = ua
                )
            } else {
                viewModel.failDownloadResolve()
            }
            pendingDownloadTargetId = null
        },
        onYouTubeAccountSync = { signedIn, name, handle, avatarUrl, channelsJson ->
            viewModel.onYouTubeAccountSync(
                isSignedIn = signedIn,
                name = name,
                handle = handle,
                avatarUrl = avatarUrl,
                channelsJson = channelsJson,
                isManualResult = false
            )
        },
        onYouTubeAccountSyncResult = { signedIn, name, handle, avatarUrl, channelsJson ->
            viewModel.onYouTubeAccountSync(
                isSignedIn = signedIn,
                name = name,
                handle = handle,
                avatarUrl = avatarUrl,
                channelsJson = channelsJson,
                isManualResult = true
            )
        },
        onProgressChanged = { webLoadingProgress = it },
        onEnterFullscreen = { view, callback ->
            webFullscreenView = view
            webFullscreenCallback = callback
        },
        onExitFullscreen = {
            webFullscreenView = null
            webFullscreenCallback = null
        }
    )

    fun exitWebFullscreen() {
        webFullscreenCallback?.onCustomViewHidden()
        webFullscreenView = null
        webFullscreenCallback = null
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun syncYouTubeAccountNow() {
        if (uiState.isOfflineEffective) {
            scope.launch {
                snackbarHostState.showSnackbar("Conéctate a internet para sincronizar tu cuenta de YouTube.")
            }
            return
        }
        viewModel.beginYouTubeSync()
        modWebView.evaluateJavascript(YouTubeModScripts.buildActiveAccountSyncScript(), null)
    }

    fun signOutYouTubeNow() {
        CookieManager.getInstance().removeAllCookies {
            CookieManager.getInstance().flush()
        }
        modWebView.loadUrl("https://m.youtube.com")
        viewModel.signOutYouTubeAccount()
    }

    LaunchedEffect(uiState.modTelemetry.lastModToast, isOnYouTubeModScreen) {
        val msg = uiState.modTelemetry.lastModToast
        if (!isOnYouTubeModScreen && !msg.isNullOrBlank()) {
            viewModel.consumeModToast()
            snackbarHostState.showSnackbar(msg)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                CookieManager.getInstance().flush()
                viewModel.pausePlayer()
                if (!uiState.preferences.modSettings.backgroundPlayEnabled) {
                    modWebView.onPause()
                }
            } else if (event == Lifecycle.Event.ON_RESUME) {
                modWebView.onResume()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val modAccentColor = Color(uiState.preferences.modSettings.modAccentHex)
    val isOnSubscriptionsFeed = isOnYouTubeModScreen &&
        uiState.modTelemetry.currentYouTubeUrl.contains("/feed/subscriptions")

    val topLevelItems = remember {
        listOf(
            TopLevelNavItem(
                action = NavActionType.YOUTUBE_HOME,
                route = YouTubeModRoute,
                labelRes = R.string.nav_youtube_mod,
                selectedIcon = Icons.Filled.Home,
                unselectedIcon = Icons.Outlined.Home,
                testTag = "nav_youtube_mod"
            ),
            TopLevelNavItem(
                action = NavActionType.YOUTUBE_SUBSCRIPTIONS,
                route = YouTubeModRoute,
                labelRes = R.string.nav_subscriptions,
                selectedIcon = Icons.Filled.Subscriptions,
                unselectedIcon = Icons.Outlined.Subscriptions,
                testTag = "nav_subscriptions"
            ),
            TopLevelNavItem(
                action = NavActionType.MODS_STUDIO,
                route = ModsRoute,
                labelRes = R.string.nav_mods,
                selectedIcon = Icons.Filled.Tune,
                unselectedIcon = Icons.Outlined.Tune,
                testTag = "nav_mods"
            ),
            TopLevelNavItem(
                action = NavActionType.OFFLINE,
                route = OfflineRoute,
                labelRes = R.string.nav_offline,
                selectedIcon = Icons.Filled.CloudDone,
                unselectedIcon = Icons.Outlined.CloudDone,
                testTag = "nav_offline"
            )
        )
    }

    fun navigateTopLevel(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun isYouTubeHomeUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val host = uri.host?.lowercase().orEmpty()
        if (!host.contains("youtube.com")) return false
        val path = uri.path.orEmpty()
        val hasSubRouteQuery = !uri.getQueryParameter("v").isNullOrBlank() ||
            !uri.getQueryParameter("search_query").isNullOrBlank() ||
            !uri.getQueryParameter("list").isNullOrBlank()
        return (path.isEmpty() || path == "/") && !hasSubRouteQuery
    }

    fun goToYouTubeHome() {
        if (webFullscreenView != null) {
            exitWebFullscreen()
        }
        quickModsOpen = false
        homeResetSignal++

        val wasOnYouTubeScreen = isOnYouTubeModScreen
        if (!wasOnYouTubeScreen) {
            val popped = navController.popBackStack<YouTubeModRoute>(inclusive = false)
            if (!popped) {
                navigateTopLevel(YouTubeModRoute)
            }
        }

        if (!uiState.isOfflineEffective) {
            modWebView.onResume()
            val webUrl = modWebView.url.orEmpty()
            val telemetryUrl = uiState.modTelemetry.currentYouTubeUrl
            val alreadyAtHome = isYouTubeHomeUrl(telemetryUrl) &&
                (webUrl.isBlank() || isYouTubeHomeUrl(webUrl))

            if (!alreadyAtHome) {
                modWebView.stopLoading()
                modWebView.loadUrl("https://m.youtube.com")
            } else if (wasOnYouTubeScreen) {
                modWebView.evaluateJavascript(
                    """
                    (function() {
                        var topPos = window.scrollY || document.documentElement.scrollTop || 0;
                        if (topPos > 40) {
                            window.scrollTo({ top: 0, behavior: 'smooth' });
                        } else {
                            window.location.href = 'https://m.youtube.com';
                        }
                    })();
                    """.trimIndent(),
                    null
                )
            }
        }
    }

    fun handleTopLevelAction(item: TopLevelNavItem) {
        when (item.action) {
            NavActionType.YOUTUBE_HOME -> goToYouTubeHome()
            NavActionType.YOUTUBE_SUBSCRIPTIONS -> {
                if (!isOnYouTubeModScreen) {
                    navigateTopLevel(YouTubeModRoute)
                }
                if (!uiState.isOfflineEffective &&
                    !uiState.modTelemetry.currentYouTubeUrl.contains("/feed/subscriptions")
                ) {
                    modWebView.onResume()
                    modWebView.stopLoading()
                    modWebView.loadUrl("https://m.youtube.com/feed/subscriptions")
                }
            }
            else -> navigateTopLevel(item.route)
        }
    }

    fun isNavItemSelected(item: TopLevelNavItem): Boolean = when (item.action) {
        NavActionType.YOUTUBE_HOME -> isOnYouTubeModScreen && !isOnSubscriptionsFeed
        NavActionType.YOUTUBE_SUBSCRIPTIONS -> isOnSubscriptionsFeed
        NavActionType.MODS_STUDIO -> currentDestination?.hasRoute<ModsRoute>() == true
        NavActionType.OFFLINE -> currentDestination?.hasRoute<OfflineRoute>() == true
    }

    fun openVideo(videoId: String) {
        viewModel.openAndPlayVideo(videoId)
        if (!isOnWatchScreen) {
            navController.navigate(WatchRoute(videoId))
        }
    }

    fun handleDownloadAction(item: VideoWithDownload) {
        when (item.downloadStatus) {
            DownloadStatus.NOT_DOWNLOADED, DownloadStatus.FAILED -> {
                if (!uiState.isNetworkConnected) {
                    scope.launch {
                        snackbarHostState.showSnackbar("Sin conexión a internet para descargar.")
                    }
                    return
                }
                viewModel.startDownload(item.video.id)
                scope.launch {
                    snackbarHostState.showSnackbar("Descargando \"${item.video.title}\" para ver offline")
                }
            }
            DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> {
                viewModel.pauseDownload(item.video.id)
            }
            DownloadStatus.PAUSED -> {
                viewModel.resumeDownload(item.video.id)
            }
            DownloadStatus.COMPLETED -> {
                navigateTopLevel(OfflineRoute)
            }
        }
    }

    val offlineBadgeCount = uiState.activeDownloads.size.takeIf { it > 0 }
        ?: uiState.downloadedVideos.size

    val hideChromeForFullscreen = isOnWatchScreen || (isOnYouTubeModScreen && webFullscreenView != null)

    AppBackgroundLayer(
        preset = uiState.preferences.backgroundPreset,
        customImagePath = uiState.preferences.customBackgroundImagePath,
        customVideoPath = uiState.preferences.customBackgroundVideoPath,
        dimAlpha = uiState.preferences.backgroundDimAlpha
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp && !hideChromeForFullscreen

            Row(modifier = Modifier.fillMaxSize()) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.80f)
                    ) {
                        topLevelItems.forEach { item ->
                            val selected = isNavItemSelected(item)
                            val badge = when (item.action) {
                                NavActionType.MODS_STUDIO -> uiState.activeModsCount
                                NavActionType.OFFLINE -> offlineBadgeCount
                                else -> 0
                            }
                            NavigationRailItem(
                                selected = selected,
                                onClick = { handleTopLevelAction(item) },
                                icon = {
                                    NavIconWithBadge(
                                        icon = if (selected) item.selectedIcon else item.unselectedIcon,
                                        label = stringResource(item.labelRes),
                                        badgeCount = badge
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(item.labelRes),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                Scaffold(
                    modifier = Modifier.weight(1f),
                    containerColor = Color.Transparent,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    contentWindowInsets = if (hideChromeForFullscreen) {
                        WindowInsets(0, 0, 0, 0)
                    } else {
                        WindowInsets.safeDrawing
                    },
                    bottomBar = {
                        if (!hideChromeForFullscreen) {
                            Column {
                                val activeVideo = uiState.activeVideo
                                if (activeVideo != null) {
                                    MiniPlayerBar(
                                        video = activeVideo,
                                        snapshot = playerSnapshot,
                                        onExpand = { navController.navigate(WatchRoute(activeVideo.video.id)) },
                                        onTogglePlayPause = viewModel::togglePlayPause,
                                        onClose = viewModel::closeMiniPlayer
                                    )
                                }
                                if (!useNavRail) {
                                    NavigationBar(
                                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.80f)
                                    ) {
                                        topLevelItems.forEach { item ->
                                            val selected = isNavItemSelected(item)
                                            val badge = when (item.action) {
                                                NavActionType.MODS_STUDIO -> uiState.activeModsCount
                                                NavActionType.OFFLINE -> offlineBadgeCount
                                                else -> 0
                                            }
                                            NavigationBarItem(
                                                selected = selected,
                                                onClick = { handleTopLevelAction(item) },
                                                icon = {
                                                    NavIconWithBadge(
                                                        icon = if (selected) item.selectedIcon else item.unselectedIcon,
                                                        label = stringResource(item.labelRes),
                                                        badgeCount = badge
                                                    )
                                                },
                                                label = {
                                                    Text(
                                                        text = stringResource(item.labelRes),
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                },
                                                colors = NavigationBarItemDefaults.colors(
                                                    selectedIconColor = modAccentColor,
                                                    selectedTextColor = modAccentColor,
                                                    indicatorColor = modAccentColor.copy(alpha = 0.16f)
                                                ),
                                                modifier = Modifier.testTag(item.testTag)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (!hideChromeForFullscreen && !isOnYouTubeModScreen) {
                            OfflineStatusBanner(
                                visible = uiState.isOfflineEffective,
                                isSimulatedOffline = uiState.preferences.offlineModeEnabled,
                                onActionClick = {
                                    if (uiState.preferences.offlineModeEnabled) {
                                        viewModel.setOfflineModeEnabled(false)
                                    } else {
                                        navigateTopLevel(OfflineRoute)
                                    }
                                }
                            )
                        }

                        NavHost(
                            navController = navController,
                            startDestination = YouTubeModRoute,
                            modifier = Modifier.weight(1f)
                        ) {
                            composable<YouTubeModRoute> {
                                YouTubeModScreen(
                                    webView = modWebView,
                                    loadingProgress = webLoadingProgress,
                                    fullscreenView = webFullscreenView,
                                    onExitFullscreen = ::exitWebFullscreen,
                                    uiState = uiState,
                                    quickModsOpen = quickModsOpen,
                                    onQuickModsOpenChange = { quickModsOpen = it },
                                    onUpdateModSettings = viewModel::updateModSettings,
                                    onCycleSpeed = viewModel::cycleForcedSpeed,
                                    onSelectBackgroundPreset = viewModel::setBackgroundPreset,
                                    onImportCustomBackground = { uri ->
                                        viewModel.importCustomBackgroundImage(context, uri)
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Fondo personalizado fusionado en YouMod")
                                        }
                                    },
                                    onImportCustomBackgroundVideo = { uri ->
                                        viewModel.importCustomBackgroundVideo(context, uri)
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Video sin sonido aplicado como fondo")
                                        }
                                    },
                                    onToggleBookmark = viewModel::toggleBookmarkCurrentYouTubeVideo,
                                    onOpenProfile = { navController.navigate(ProfileRoute) },
                                    onOpenLogoDesigner = { navController.navigate(LogoDesignerRoute) },
                                    onSelectSearchIconColor = viewModel::setSearchIconColor,
                                    onSyncYouTubeNow = ::syncYouTubeAccountNow,
                                    onDownloadCurrentVideo = {
                                        if (uiState.isOfflineEffective) {
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Conéctate a internet para descargar videos.")
                                            }
                                        } else {
                                            requestDownloadCurrentYouTubeVideo()
                                        }
                                    },
                                    onOpenDownloadedVideo = ::openVideo,
                                    onGoHome = ::goToYouTubeHome,
                                    homeResetSignal = homeResetSignal,
                                    onOpenOfflineVault = { navigateTopLevel(OfflineRoute) },
                                    onDisableOfflineMode = { viewModel.setOfflineModeEnabled(false) },
                                    onOpenFullModsStudio = { navigateTopLevel(ModsRoute) },
                                    onConsumeModToast = viewModel::consumeModToast,
                                    onConsumePendingOpenUrl = viewModel::consumePendingOpenUrl,
                                    modifier = if (useNavRail && webFullscreenView == null) {
                                        Modifier.statusBarsPadding()
                                    } else {
                                        Modifier
                                    }
                                )
                            }

                            composable<ModsRoute> {
                                ModsStudioScreen(
                                    uiState = uiState,
                                    onUpdateModSettings = viewModel::updateModSettings,
                                    onSelectBackgroundPreset = viewModel::setBackgroundPreset,
                                    onImportCustomBackground = { uri ->
                                        viewModel.importCustomBackgroundImage(context, uri)
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Fondo personalizado aplicado")
                                        }
                                    },
                                    onClearCustomBackground = viewModel::clearCustomBackgroundImage,
                                    onImportCustomBackgroundVideo = { uri ->
                                        viewModel.importCustomBackgroundVideo(context, uri)
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Video sin sonido aplicado como fondo")
                                        }
                                    },
                                    onClearCustomBackgroundVideo = viewModel::clearCustomBackgroundVideo,
                                    onBackgroundDimChanged = viewModel::setBackgroundDimAlpha,
                                    onOpenLogoDesigner = { navController.navigate(LogoDesignerRoute) },
                                    onSelectBrandNameColor = viewModel::setCustomBrandNameColor,
                                    onSelectSearchIconColor = viewModel::setSearchIconColor,
                                    onClearCustomLogo = {
                                        viewModel.clearCustomLogo()
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Logo original restablecido")
                                        }
                                    },
                                    onApplyAndOpenYouTube = { navigateTopLevel(YouTubeModRoute) },
                                    modifier = if (useNavRail) Modifier.statusBarsPadding() else Modifier
                                )
                            }

                            composable<OfflineRoute> {
                                OfflineVaultScreen(
                                    uiState = uiState,
                                    onToggleOfflineMode = viewModel::setOfflineModeEnabled,
                                    onWatchVideo = ::openVideo,
                                    onPauseDownload = viewModel::pauseDownload,
                                    onResumeDownload = viewModel::resumeDownload,
                                    onRemoveDownload = { id ->
                                        viewModel.removeDownload(id)
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Eliminado de la Bóveda Offline")
                                        }
                                    },
                                    onClearAllDownloads = {
                                        viewModel.clearAllDownloads()
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Bóveda Offline vaciada")
                                        }
                                    },
                                    onQuickDownloadStarter = {
                                        val starter = uiState.allVideos.firstOrNull {
                                            it.video.id == "for_bigger_blazes"
                                        } ?: uiState.allVideos.firstOrNull()
                                        if (starter != null) {
                                            handleDownloadAction(starter)
                                        }
                                    },
                                    onDownloadByUrl = { rawUrl ->
                                        val cookies = CookieManager.getInstance().getCookie("https://m.youtube.com").orEmpty()
                                        val ua = modWebView.settings.userAgentString
                                        viewModel.downloadFromUserUrl(
                                            rawUrl = rawUrl,
                                            cookies = cookies,
                                            userAgent = ua
                                        )
                                    },
                                    onImportLocalVideo = { uri ->
                                        viewModel.importLocalVideoToVault(context, uri)
                                    },
                                    onDownloadBookmark = { ytId, title, _ ->
                                        val cookies = CookieManager.getInstance().getCookie("https://m.youtube.com").orEmpty()
                                        val ua = modWebView.settings.userAgentString
                                        viewModel.downloadYouTubeVideo(
                                            youtubeId = ytId,
                                            fallbackTitle = title,
                                            liveInfoJson = "",
                                            cookies = cookies,
                                            userAgent = ua
                                        )
                                    },
                                    onOpenModBookmark = { url ->
                                        viewModel.requestOpenYouTubeUrl(url)
                                        navigateTopLevel(YouTubeModRoute)
                                    },
                                    onDeleteModBookmark = viewModel::deleteModBookmark,
                                    modifier = if (useNavRail) Modifier.statusBarsPadding() else Modifier
                                )
                            }

                            composable<WatchRoute> { backStackEntry ->
                                val route = backStackEntry.toRoute<WatchRoute>()
                                val videoItem = uiState.activeVideo
                                    ?: uiState.allVideos.firstOrNull { it.video.id == route.videoId }
                                WatchScreen(
                                    videoItem = videoItem,
                                    uiState = uiState,
                                    player = viewModel.getExoPlayer(),
                                    playerSnapshot = playerSnapshot,
                                    comments = activeComments,
                                    onBack = { navController.popBackStack() },
                                    onToggleFullscreen = viewModel::setFullscreen,
                                    onTogglePlayPause = viewModel::togglePlayPause,
                                    onSeekTo = viewModel::seekTo,
                                    onSeekBy = viewModel::seekBy,
                                    onSpeedSelected = viewModel::setPlaybackSpeed,
                                    onRetry = viewModel::retryActiveVideo,
                                    onToggleLike = viewModel::toggleLike,
                                    onToggleWatchLater = viewModel::toggleWatchLater,
                                    onToggleSubscribe = viewModel::toggleSubscribe,
                                    onDownloadAction = ::handleDownloadAction,
                                    onRemoveDownload = { id ->
                                        viewModel.removeDownload(id)
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Eliminado de la Bóveda Offline")
                                        }
                                    },
                                    onPostComment = viewModel::postComment,
                                    onSelectUpNext = { nextId ->
                                        viewModel.openAndPlayVideo(nextId)
                                    },
                                    onToggleAutoplay = viewModel::setAutoplayNext
                                )
                            }

                            composable<ProfileRoute> {
                                ProfileScreen(
                                    uiState = uiState,
                                    onBack = { navController.popBackStack() },
                                    onSaveProfile = { name, handle, bio ->
                                        viewModel.updateUserProfile(name, handle, bio)
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Perfil actualizado")
                                        }
                                    },
                                    onPickAvatar = { uri ->
                                        viewModel.importProfileAvatar(context, uri)
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Avatar actualizado")
                                        }
                                    },
                                    onClearAvatar = {
                                        viewModel.clearProfileAvatar()
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Avatar restablecido")
                                        }
                                    },
                                    onOpenYouTubeUrl = { url ->
                                        viewModel.requestOpenYouTubeUrl(url)
                                        navigateTopLevel(YouTubeModRoute)
                                    },
                                    onSyncYouTubeNow = ::syncYouTubeAccountNow,
                                    onApplyYouTubeToProfile = viewModel::applySyncedYouTubeToProfile,
                                    onSignOutYouTube = ::signOutYouTubeNow,
                                    onOpenOfflineVault = { navigateTopLevel(OfflineRoute) },
                                    onOpenModsStudio = { navigateTopLevel(ModsRoute) },
                                    onOpenLogoDesigner = { navController.navigate(LogoDesignerRoute) },
                                    modifier = if (useNavRail) Modifier.statusBarsPadding() else Modifier
                                )
                            }

                            composable<LogoDesignerRoute> {
                                LogoDesignerScreen(
                                    uiState = uiState,
                                    onBack = { navController.popBackStack() },
                                    onSaveDrawnLogo = { pngBytes, brandName, brandNameColorHex ->
                                        viewModel.saveCustomDrawnLogo(context, pngBytes, brandName, brandNameColorHex)
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Logo personalizado aplicado")
                                        }
                                    },
                                    onImportLogoImage = { uri, brandName, brandNameColorHex ->
                                        viewModel.importCustomLogoImage(context, uri, brandName, brandNameColorHex)
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Logo importado y aplicado")
                                        }
                                    },
                                    onResetLogo = {
                                        viewModel.clearCustomLogo()
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Logo original restablecido")
                                        }
                                    },
                                    modifier = if (useNavRail) Modifier.statusBarsPadding() else Modifier
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NavIconWithBadge(
    icon: ImageVector,
    label: String,
    badgeCount: Int
) {
    if (badgeCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                ) {
                    Text(badgeCount.toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = label)
    }
}
