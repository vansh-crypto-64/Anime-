package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.util.UnstableApi
import com.example.ui.AniMorphViewModel
import com.example.ui.screens.ExportStatusOverlay
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.AniMorphTheme
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.MidnightCanvas
import com.example.ui.theme.SakuraPink
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private enum class AppTab(val label: String) {
    STUDIO("Studio"),
    LIBRARY("Library"),
}

class MainActivity : ComponentActivity() {
    @OptIn(UnstableApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AniMorphTheme {
                AniMorphRootScreen()
            }
        }
    }
}

@UnstableApi
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AniMorphRootScreen(
    viewModel: AniMorphViewModel = viewModel(),
) {
    val context = LocalContext.current
    val selectedVideo by viewModel.selectedVideo.collectAsStateWithLifecycle()
    val filterConfig by viewModel.filterConfig.collectAsStateWithLifecycle()
    val sampleOriginal by viewModel.sampleFrameOriginal.collectAsStateWithLifecycle()
    val sampleAnime by viewModel.sampleFrameAnime.collectAsStateWithLifecycle()
    val isInspecting by viewModel.isInspectingVideo.collectAsStateWithLifecycle()
    val exportState by viewModel.exportState.collectAsStateWithLifecycle()
    val libraryVideos by viewModel.libraryVideos.collectAsStateWithLifecycle()
    val activePlayerItem by viewModel.activePlayerItem.collectAsStateWithLifecycle()
    val pendingLegacySaveItem by viewModel.pendingLegacySaveItem.collectAsStateWithLifecycle()
    val uiMessage by viewModel.uiMessage.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(AppTab.STUDIO) }
    val snackbarHostState = remember { SnackbarHostState() }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        uri?.let { viewModel.onVideoPicked(it) }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        uri?.let { viewModel.onVideoPicked(it) }
    }

    val legacyCreateDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("video/mp4"),
    ) { uri ->
        viewModel.onLegacyDocumentPicked(uri)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        // Always start conversion regardless of whether user grants notification banner
        viewModel.startConversion()
    }

    LaunchedEffect(pendingLegacySaveItem) {
        pendingLegacySaveItem?.let { item ->
            legacyCreateDocLauncher.launch("${item.title}.mp4")
        }
    }

    LaunchedEffect(uiMessage) {
        uiMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeMessage()
        }
    }

    val launchConversion = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.startConversion()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightCanvas),
    ) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MidnightCanvas,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "AniMorph",
                                style = MaterialTheme.typography.headlineMedium,
                                color = TextPrimary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "STUDIO",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyberCyan,
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MidnightCanvas,
                        titleContentColor = TextPrimary,
                    ),
                )
            },
            bottomBar = {
                if (!useNavigationRail && activePlayerItem == null) {
                    NavigationBar(
                        containerColor = StudioSurface,
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    TabIcon(
                                        tab = tab,
                                        selected = selected,
                                        libraryCount = libraryVideos.size,
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = SakuraPink,
                                    selectedTextColor = TextPrimary,
                                    indicatorColor = SakuraPink.copy(alpha = 0.20f),
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextSecondary,
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavigationRail && activePlayerItem == null) {
                    NavigationRail(
                        containerColor = StudioSurface,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    TabIcon(
                                        tab = tab,
                                        selected = selected,
                                        libraryCount = libraryVideos.size,
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = SakuraPink,
                                    selectedTextColor = TextPrimary,
                                    indicatorColor = SakuraPink.copy(alpha = 0.20f),
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextSecondary,
                                ),
                                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}"),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (currentTab) {
                        AppTab.STUDIO -> {
                            StudioScreen(
                                selectedVideo = selectedVideo,
                                filterConfig = filterConfig,
                                sampleFrameOriginal = sampleOriginal,
                                sampleFrameAnime = sampleAnime,
                                isInspecting = isInspecting,
                                onPickFromGallery = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                },
                                onPickFromFiles = {
                                    openDocumentLauncher.launch(arrayOf("video/*"))
                                },
                                onSelectPreset = viewModel::selectPreset,
                                onIntensityChange = viewModel::updateAnimeIntensity,
                                onInkChange = viewModel::updateInkStrength,
                                onSmoothChange = viewModel::updateCelSmoothness,
                                onVibranceChange = viewModel::updateColorVibrance,
                                onResolutionSelect = viewModel::selectResolution,
                                onKeepAudioChange = viewModel::setKeepAudio,
                                onTogglePreviewAnime = {
                                    viewModel.setPreviewAnimeEnabled(!filterConfig.previewAnimeEnabled)
                                },
                                onStartConversion = launchConversion,
                            )
                        }
                        AppTab.LIBRARY -> {
                            LibraryScreen(
                                videos = libraryVideos,
                                activePlayerItem = activePlayerItem,
                                onPlayVideo = viewModel::openVideoPlayer,
                                onClosePlayer = viewModel::closeVideoPlayer,
                                onSaveToGallery = viewModel::saveToGallery,
                                onShareVideo = { item ->
                                    viewModel.createShareIntent(item)?.let { shareIntent ->
                                        context.startActivity(
                                            Intent.createChooser(shareIntent, "Share Anime Video")
                                        )
                                    }
                                },
                                onDeleteVideo = viewModel::deleteConvertedVideo,
                                onGoToStudio = { currentTab = AppTab.STUDIO },
                            )
                        }
                    }
                }
            }
        }

        ExportStatusOverlay(
            exportState = exportState,
            onCancel = viewModel::cancelConversion,
            onDismiss = viewModel::dismissExportOverlay,
            onPlayResult = { item ->
                viewModel.dismissExportOverlay()
                currentTab = AppTab.LIBRARY
                viewModel.openVideoPlayer(item)
            },
            onSaveToGallery = viewModel::saveToGallery,
            onShareResult = { item ->
                viewModel.createShareIntent(item)?.let { shareIntent ->
                    context.startActivity(
                        Intent.createChooser(shareIntent, "Share Anime Video")
                    )
                }
            },
            onOpenLibrary = { currentTab = AppTab.LIBRARY },
        )
    }
}

@Composable
private fun TabIcon(
    tab: AppTab,
    selected: Boolean,
    libraryCount: Int,
) {
    when (tab) {
        AppTab.STUDIO -> Icon(
            imageVector = if (selected) Icons.Filled.AutoAwesome else Icons.Outlined.AutoAwesome,
            contentDescription = tab.label,
        )
        AppTab.LIBRARY -> BadgedBox(
            badge = {
                if (libraryCount > 0) {
                    Badge(containerColor = CyberCyan, contentColor = MidnightCanvas) {
                        Text(libraryCount.toString())
                    }
                }
            },
        ) {
            Icon(
                imageVector = if (selected) Icons.Filled.VideoLibrary else Icons.Outlined.VideoLibrary,
                contentDescription = tab.label,
            )
        }
    }
}
