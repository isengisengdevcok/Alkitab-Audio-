package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DownloadForOffline
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.components.MiniAudioPlayerBar
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.AiAudioStudioScreen
import com.example.ui.screens.AudioPlayerScreen
import com.example.ui.screens.BibleReaderScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OfflineLibraryScreen
import com.example.ui.screens.SettingsScreen
import com.example.viewmodel.GendevBibleViewModel

object AppRoutes {
    const val HOME = "home"
    const val READER = "reader"
    const val STUDIO = "studio"
    const val ASSISTANT = "assistant"
    const val LIBRARY = "library"
    const val PLAYER = "player"
    const val SETTINGS = "settings"
}

private data class NavTabItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@Composable
fun GendevAudioBibleApp(viewModel: GendevBibleViewModel) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppRoutes.HOME

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val selectedBook by viewModel.selectedBook.collectAsStateWithLifecycle()
    val selectedChapter by viewModel.selectedChapter.collectAsStateWithLifecycle()
    val chapterLoadState by viewModel.chapterLoadState.collectAsStateWithLifecycle()
    val currentChapterVerses by viewModel.currentChapterVerses.collectAsStateWithLifecycle()
    val playerChapterVerses by viewModel.playerChapterVerses.collectAsStateWithLifecycle()
    val syncedChapters by viewModel.syncedChapters.collectAsStateWithLifecycle()
    val generatedAudioList by viewModel.generatedAudioList.collectAsStateWithLifecycle()
    val totalAudioBytes by viewModel.totalAudioBytes.collectAsStateWithLifecycle()
    val syncProgress by viewModel.syncProgress.collectAsStateWithLifecycle()
    val audioBatchProgress by viewModel.audioBatchProgress.collectAsStateWithLifecycle()
    val activeCheckpoint by viewModel.activeCheckpoint.collectAsStateWithLifecycle()
    val offlineSearchResults by viewModel.offlineSearchResults.collectAsStateWithLifecycle()
    val dailyVerse by viewModel.dailyVerse.collectAsStateWithLifecycle()

    val studioBook by viewModel.studioBook.collectAsStateWithLifecycle()
    val studioChapter by viewModel.studioChapter.collectAsStateWithLifecycle()
    val studioTempo by viewModel.studioTempo.collectAsStateWithLifecycle()
    val studioPitch by viewModel.studioPitch.collectAsStateWithLifecycle()
    val studioPauseMs by viewModel.studioPauseMs.collectAsStateWithLifecycle()
    val studioMood by viewModel.studioMood.collectAsStateWithLifecycle()
    val studioState by viewModel.studioState.collectAsStateWithLifecycle()
    val directionSheet by viewModel.lastDirectionSheet.collectAsStateWithLifecycle()
    val localDiagnostics by viewModel.localDiagnostics.collectAsStateWithLifecycle()

    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val assistantState by viewModel.assistantState.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    // Gracefully request POST_NOTIFICATIONS on Android 13+ for Media3 lock-screen & notification controls
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { }
    )
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val navItems = remember {
        listOf(
            NavTabItem(AppRoutes.HOME, "Beranda", Icons.Filled.Home, Icons.Outlined.Home),
            NavTabItem(AppRoutes.READER, "Alkitab", Icons.AutoMirrored.Filled.MenuBook, Icons.AutoMirrored.Outlined.MenuBook),
            NavTabItem(AppRoutes.STUDIO, "Studio", Icons.Filled.Mic, Icons.Outlined.Mic),
            NavTabItem(AppRoutes.ASSISTANT, "Asisten", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
            NavTabItem(AppRoutes.LIBRARY, "Offline", Icons.Filled.DownloadForOffline, Icons.Outlined.DownloadForOffline)
        )
    }

    val isFullScreenOverlay = currentRoute == AppRoutes.PLAYER || currentRoute == AppRoutes.SETTINGS

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val currentChapterAudio = remember(generatedAudioList, settings.translation, selectedBook, selectedChapter) {
        generatedAudioList.firstOrNull {
            it.translation == settings.translation &&
                it.bookAbbr == selectedBook.abbr &&
                it.chapter == selectedChapter
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 840.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useNavigationRail && !isFullScreenOverlay) {
                    Column {
                        MiniAudioPlayerBar(
                            playerState = playerState,
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onOpenFullPlayer = { navController.navigate(AppRoutes.PLAYER) }
                        )
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 8.dp
                        ) {
                            navItems.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag("nav_tab_${tab.route}")
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail && !isFullScreenOverlay) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        navItems.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_tab_${tab.route}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = AppRoutes.HOME
                    ) {
                        composable(AppRoutes.HOME) {
                            HomeScreen(
                                settings = settings,
                                isOnline = isOnline,
                                playerState = playerState,
                                dailyVerse = dailyVerse,
                                syncedChapterCount = syncedChapters.size,
                                generatedAudioList = generatedAudioList,
                                syncProgress = syncProgress,
                                activeCheckpoint = activeCheckpoint,
                                onShuffleDailyVerse = viewModel::shuffleDailyVerse,
                                onListenVerse = { book, chapter, verseNum ->
                                    viewModel.playOrGenerateChapter(book, chapter, verseNum)
                                    navController.navigate(AppRoutes.PLAYER)
                                },
                                onNotifyUser = viewModel::notifyUser,
                                onOpenReader = { book, chapter ->
                                    viewModel.selectChapter(book, chapter)
                                    navigateTopLevel(AppRoutes.READER)
                                },
                                onResumeListening = {
                                    viewModel.resumeLastListening()
                                    navController.navigate(AppRoutes.PLAYER)
                                },
                                onOpenPlayer = { navController.navigate(AppRoutes.PLAYER) },
                                onOpenStudio = { navigateTopLevel(AppRoutes.STUDIO) },
                                onOpenAssistant = { navigateTopLevel(AppRoutes.ASSISTANT) },
                                onOpenLibrary = { navigateTopLevel(AppRoutes.LIBRARY) },
                                onOpenSettings = { navController.navigate(AppRoutes.SETTINGS) },
                                onPlayAudio = { audio ->
                                    viewModel.playGeneratedAudio(audio)
                                    navController.navigate(AppRoutes.PLAYER)
                                },
                                onResumeSync = viewModel::resumeActiveSync
                            )
                        }

                        composable(AppRoutes.READER) {
                            BibleReaderScreen(
                                settings = settings,
                                selectedBook = selectedBook,
                                selectedChapter = selectedChapter,
                                chapterLoadState = chapterLoadState,
                                verses = currentChapterVerses,
                                chapterAudio = currentChapterAudio,
                                playerState = playerState,
                                onSelectChapter = { book, ch -> viewModel.selectChapter(book, ch) },
                                onRefreshChapter = {
                                    viewModel.loadChapter(selectedBook, selectedChapter, forceRefresh = true)
                                },
                                onDownloadBook = viewModel::downloadCurrentBook,
                                onListenChapter = { startVerse ->
                                    viewModel.playOrGenerateChapter(selectedBook, selectedChapter, startVerse)
                                    navController.navigate(AppRoutes.PLAYER)
                                },
                                onOpenStudioForChapter = {
                                    viewModel.selectStudioChapter(selectedBook, selectedChapter)
                                    navigateTopLevel(AppRoutes.STUDIO)
                                },
                                onAskAssistantAboutVerse = { verse ->
                                    viewModel.sendAssistantPrompt(
                                        prompt = "Jelaskan konteks dan makna rohani dari ${verse.bookName} ${verse.chapter}:${verse.verseNumber}: \"${verse.content}\"",
                                        category = "Konteks Ayat"
                                    )
                                    navigateTopLevel(AppRoutes.ASSISTANT)
                                },
                                onUpdateFontSize = viewModel::updateReaderFontSize
                            )
                        }

                        composable(AppRoutes.STUDIO) {
                            AiAudioStudioScreen(
                                settings = settings,
                                isOnline = isOnline,
                                studioBook = studioBook,
                                studioChapter = studioChapter,
                                previewVerses = currentChapterVerses,
                                studioTempo = studioTempo,
                                studioPitch = studioPitch,
                                studioPauseMs = studioPauseMs,
                                studioMood = studioMood,
                                studioState = studioState,
                                directionSheet = directionSheet,
                                localDiagnostics = localDiagnostics,
                                generatedAudioList = generatedAudioList,
                                onSelectChapter = { b, c ->
                                    viewModel.selectChapter(b, c)
                                    viewModel.selectStudioChapter(b, c)
                                },
                                onSelectAiMode = viewModel::updateAiMode,
                                onSelectNarrator = viewModel::selectNarrator,
                                onSelectStyle = viewModel::selectNarrationStyle,
                                onSetTempo = viewModel::setStudioTempo,
                                onSetPitch = viewModel::setStudioPitch,
                                onSetPauseMs = viewModel::setStudioPauseMs,
                                onSetMood = viewModel::setStudioMood,
                                onSetNarratorVolume = viewModel::setNarratorVolume,
                                onPreviewVoice = viewModel::previewNarratorVoice,
                                onStopPreview = viewModel::stopVoicePreview,
                                onRequestGeminiDirection = viewModel::requestAiNarrationDirection,
                                onGenerateAudio = { viewModel.generateChapterAudio() },
                                onGenerateBookBatchAudio = { book ->
                                    viewModel.startBookAudioBatchDownload(book)
                                    navigateTopLevel(AppRoutes.LIBRARY)
                                },
                                onPlayAudio = { audio ->
                                    viewModel.playGeneratedAudio(audio)
                                    navController.navigate(AppRoutes.PLAYER)
                                },
                                onDeleteAudio = viewModel::deleteGeneratedAudio
                            )
                        }

                        composable(AppRoutes.ASSISTANT) {
                            AiAssistantScreen(
                                isOnline = isOnline,
                                activeBook = selectedBook,
                                activeChapter = selectedChapter,
                                translation = settings.translation,
                                messages = chatMessages,
                                assistantState = assistantState,
                                onSendPrompt = viewModel::sendAssistantPrompt,
                                onClearHistory = viewModel::clearAssistantHistory
                            )
                        }

                        composable(AppRoutes.LIBRARY) {
                            OfflineLibraryScreen(
                                isOnline = isOnline,
                                translation = settings.translation,
                                smartOfflinePrefetch = settings.smartOfflinePrefetch,
                                syncedChapters = syncedChapters,
                                generatedAudioList = generatedAudioList,
                                totalAudioBytes = totalAudioBytes,
                                syncProgress = syncProgress,
                                audioBatchProgress = audioBatchProgress,
                                activeCheckpoint = activeCheckpoint,
                                offlineSearchResults = offlineSearchResults,
                                onToggleSmartPrefetch = viewModel::updateSmartOfflinePrefetch,
                                onDownloadBookAudioBatch = viewModel::startBookAudioBatchDownload,
                                onStartAiCuratedPack = viewModel::startAiCuratedOfflinePack,
                                onCancelAudioBatch = viewModel::cancelAudioBatchDownload,
                                onSearchOffline = viewModel::searchOfflineVerses,
                                onDownloadBook = viewModel::downloadBook,
                                onDownloadTestament = viewModel::downloadTestament,
                                onDownloadFullBible = viewModel::downloadFullBible,
                                onResumeSync = viewModel::resumeActiveSync,
                                onPauseSync = viewModel::pauseSync,
                                onPlayAudio = { audio ->
                                    viewModel.playGeneratedAudio(audio)
                                    navController.navigate(AppRoutes.PLAYER)
                                },
                                onDeleteAudio = viewModel::deleteGeneratedAudio,
                                onOpenSyncedChapter = { book, ch ->
                                    viewModel.selectChapter(book, ch)
                                    navigateTopLevel(AppRoutes.READER)
                                },
                                onDeleteSyncedChapter = viewModel::deleteSyncedChapter
                            )
                        }

                        composable(AppRoutes.PLAYER) {
                            AudioPlayerScreen(
                                playerState = playerState,
                                verses = playerChapterVerses.ifEmpty { currentChapterVerses },
                                onBack = { navController.popBackStack() },
                                onTogglePlayPause = viewModel::togglePlayPause,
                                onSeekTo = viewModel::seekTo,
                                onSeekToVerse = viewModel::seekToVerse,
                                onPreviousVerse = viewModel::previousVerse,
                                onNextVerse = viewModel::nextVerse,
                                onCycleRepeat = viewModel::cycleRepeatMode,
                                onToggleAutoAdvance = viewModel::setAutoAdvanceChapter,
                                onSetNarratorVolume = viewModel::setNarratorVolume,
                                onSetMusicVolume = viewModel::setMusicVolume,
                                onSetMusicMuted = viewModel::setMusicMuted,
                                onSetAutoDucking = viewModel::setAutoDucking,
                                onSetMood = viewModel::setPlayerMood,
                                onSetSpeed = viewModel::setPlaybackSpeed,
                                onSetSleepTimerMinutes = viewModel::setSleepTimerMinutes,
                                onSetSleepTimerEndOfChapter = viewModel::setSleepTimerEndOfChapter,
                                onExtendSleepTimer = { viewModel.extendSleepTimer(5) },
                                onCancelSleepTimer = viewModel::cancelSleepTimer,
                                onSetSleepTimerCloseApp = viewModel::setSleepTimerCloseAppOnEnd,
                                onOpenStudio = {
                                    navController.popBackStack()
                                    navigateTopLevel(AppRoutes.STUDIO)
                                }
                            )
                        }

                        composable(AppRoutes.SETTINGS) {
                            SettingsScreen(
                                settings = settings,
                                totalAudioBytes = totalAudioBytes,
                                syncedChapterCount = syncedChapters.size,
                                localDiagnostics = localDiagnostics,
                                onBack = { navController.popBackStack() },
                                onUpdateTranslation = viewModel::updateTranslation,
                                onUpdateGraphQlUrl = viewModel::updateAlkitabGraphQlUrl,
                                onUpdateAiMode = viewModel::updateAiMode,
                                onUpdateNarrator = viewModel::selectNarrator,
                                onUpdateMood = viewModel::setPlayerMood,
                                onUpdateMusicMuted = viewModel::setMusicMuted,
                                onUpdateAutoDucking = viewModel::setAutoDucking,
                                onUpdateTheme = viewModel::updateThemeMode,
                                onUpdateFontSize = viewModel::updateReaderFontSize,
                                onClearMusicCache = viewModel::clearMusicCache,
                                onClearTextCache = viewModel::clearAllSyncedTextCache,
                                onRefreshDiagnostics = viewModel::refreshLocalTtsDiagnostics
                            )
                        }
                    }
                }
            }
        }
    }
}
