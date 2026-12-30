package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Translate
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.ai.configureAppCheck
import com.example.data.model.InterpretLanguage
import com.example.ui.InterpreterViewModel
import com.example.ui.components.OfflineModelDialog
import com.example.ui.screens.FaceToFaceScreen
import com.example.ui.screens.FullscreenCardOverlay
import com.example.ui.screens.InterpretScreen
import com.example.ui.screens.PhrasebookScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.TaiVietTheme
import com.example.ui.theme.TaiVietTokens

private enum class AppDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    INTERPRET(
        route = "interpret",
        label = "口譯",
        selectedIcon = Icons.Rounded.Translate,
        unselectedIcon = Icons.Outlined.Translate,
    ),
    PHRASEBOOK(
        route = "phrasebook",
        label = "常用語",
        selectedIcon = Icons.Rounded.Book,
        unselectedIcon = Icons.Outlined.Book,
    ),
    SETTINGS(
        route = "settings",
        label = "離線設定",
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
    ),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must run with launch intent before Compose UI, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            TaiVietTheme {
                TaiVietInterpreterApp()
            }
        }
    }
}

@Composable
private fun TaiVietInterpreterApp(
    viewModel: InterpreterViewModel = viewModel(),
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppDestination.INTERPRET.route

    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val phrases by viewModel.phrases.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val modelStatus by viewModel.modelStatus.collectAsStateWithLifecycle()
    val speechState by viewModel.speechState.collectAsStateWithLifecycle()
    val zhSpeechStatus by viewModel.zhSpeechPackStatus.collectAsStateWithLifecycle()
    val viSpeechStatus by viewModel.viSpeechPackStatus.collectAsStateWithLifecycle()
    val isInstallingAll by viewModel.isInstallingAll.collectAsStateWithLifecycle()
    val speakingId by viewModel.speakingUtteranceId.collectAsStateWithLifecycle()
    val diagnostics by viewModel.voiceDiagnostics.collectAsStateWithLifecycle()
    val isFaceToFace by viewModel.isFaceToFaceMode.collectAsStateWithLifecycle()
    val fullscreenCard by viewModel.fullscreenPhrase.collectAsStateWithLifecycle()
    val showModelDialog by viewModel.showModelDialog.collectAsStateWithLifecycle()
    val lastFtfZh by viewModel.lastFaceToFaceZh.collectAsStateWithLifecycle()
    val lastFtfVi by viewModel.lastFaceToFaceVi.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var pendingMicLanguage by remember { mutableStateOf<InterpretLanguage?>(null) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val pending = pendingMicLanguage
        pendingMicLanguage = null
        if (granted && pending != null) {
            viewModel.startOrToggleListening(pending)
        } else if (!granted) {
            viewModel.notifyMessage("需要麥克風權限才能使用即時語音口譯，您也可使用鍵盤輸入。")
        }
    }

    val requestMicAndListen: (InterpretLanguage) -> Unit = { language ->
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.startOrToggleListening(language)
        } else {
            pendingMicLanguage = language
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.toastEvent.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            if (useNavRail) {
                Row(modifier = Modifier.fillMaxSize()) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.safeDrawing,
                    ) {
                        AppDestination.entries.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(AppDestination.INTERPRET.route) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label,
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("nav_${dest.route}"),
                            )
                        }
                    }

                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        contentWindowInsets = WindowInsets.safeDrawing,
                        modifier = Modifier.weight(1f),
                    ) { innerPadding ->
                        AppNavHost(
                            navController = navController,
                            modifier = Modifier.padding(innerPadding),
                            messages = messages,
                            phrases = phrases,
                            settings = settings,
                            modelStatus = modelStatus,
                            speechState = speechState,
                            speakingId = speakingId,
                            diagnostics = diagnostics,
                            viewModel = viewModel,
                            requestMicAndListen = requestMicAndListen,
                        )
                    }
                }
            } else {
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    contentWindowInsets = WindowInsets.safeDrawing,
                    bottomBar = {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 4.dp,
                        ) {
                            AppDestination.entries.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(dest.route) {
                                            popUpTo(AppDestination.INTERPRET.route) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label,
                                            tint = if (selected) {
                                                TaiVietTokens.colors.zhAccent
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag("nav_${dest.route}"),
                                )
                            }
                        }
                    },
                ) { innerPadding ->
                    AppNavHost(
                        navController = navController,
                        modifier = Modifier.padding(innerPadding),
                        messages = messages,
                        phrases = phrases,
                        settings = settings,
                        modelStatus = modelStatus,
                        speechState = speechState,
                        speakingId = speakingId,
                        diagnostics = diagnostics,
                        viewModel = viewModel,
                        requestMicAndListen = requestMicAndListen,
                    )
                }
            }
        }

        // Face-to-Face rotated split screen overlay
        if (isFaceToFace) {
            FaceToFaceScreen(
                lastFromZh = lastFtfZh,
                lastFromVi = lastFtfVi,
                speechState = speechState,
                onMicClick = requestMicAndListen,
                onSpeak = { text, lang, key -> viewModel.speakMessage(text, lang, key) },
                onSpeakSlow = { text, lang, key ->
                    viewModel.speakMessage(text, lang, key, speechRateOverride = 0.75f)
                },
                onExit = { viewModel.setFaceToFaceMode(false) },
            )
        }

        // High-contrast fullscreen phrase display card overlay
        fullscreenCard?.let { data ->
            FullscreenCardOverlay(
                data = data,
                onSpeak = {
                    viewModel.speakMessage(data.primaryText, data.language, "fullscreen_card")
                },
                onDismiss = { viewModel.dismissFullscreenCard() },
            )
        }

        // Offline model download/status dialog
        if (showModelDialog) {
            OfflineModelDialog(
                status = modelStatus,
                zhSpeechStatus = zhSpeechStatus,
                viSpeechStatus = viSpeechStatus,
                isInstallingAll = isInstallingAll,
                requireWifi = settings.requireWifiForDownload,
                onInstallAll = { viewModel.installAllOfflinePacks() },
                onOpenTtsInstaller = { viewModel.openTtsInstaller() },
                onOpenVoiceSettings = { viewModel.openVoiceSettings() },
                onDismiss = { viewModel.setShowModelDialog(false) },
            )
        }
    }
}

@Composable
private fun AppNavHost(
    navController: androidx.navigation.NavHostController,
    modifier: Modifier,
    messages: List<com.example.data.local.ConversationMessageEntity>,
    phrases: List<com.example.data.local.PhrasebookEntity>,
    settings: com.example.data.model.AppSettings,
    modelStatus: com.example.data.model.OfflineModelStatus,
    speechState: com.example.data.model.SpeechState,
    speakingId: String?,
    diagnostics: com.example.data.model.VoiceDiagnostics,
    viewModel: InterpreterViewModel,
    requestMicAndListen: (InterpretLanguage) -> Unit,
) {
    val zhSpeechStatus by viewModel.zhSpeechPackStatus.collectAsStateWithLifecycle()
    val viSpeechStatus by viewModel.viSpeechPackStatus.collectAsStateWithLifecycle()
    val isInstallingAll by viewModel.isInstallingAll.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val lastAiStatus by viewModel.lastAiStatus.collectAsStateWithLifecycle()

    NavHost(
        navController = navController,
        startDestination = AppDestination.INTERPRET.route,
        modifier = modifier.fillMaxSize(),
    ) {
        composable(AppDestination.INTERPRET.route) {
            InterpretScreen(
                messages = messages,
                settings = settings,
                modelStatus = modelStatus,
                isOnline = isOnline,
                speechState = speechState,
                speakingUtteranceId = speakingId,
                onMicClick = requestMicAndListen,
                onCancelListening = { viewModel.cancelListening() },
                onClearError = { viewModel.clearSpeechError() },
                onTextSubmit = { lang, text -> viewModel.translateText(lang, text) },
                onSpeak = { text, lang, key -> viewModel.speakMessage(text, lang, key) },
                onSpeakSlow = { text, lang, key ->
                    viewModel.speakMessage(text, lang, key, speechRateOverride = 0.75f)
                },
                onToggleStar = { viewModel.toggleMessageStar(it) },
                onDeleteMessage = { viewModel.deleteMessage(it) },
                onShowFullscreen = { p, s, l -> viewModel.showFullscreenCard(p, s, l) },
                onOpenModelDialog = { viewModel.setShowModelDialog(true) },
                onOpenFaceToFace = { viewModel.setFaceToFaceMode(true) },
                onOpenVoiceSettings = { viewModel.openVoiceSettings() },
                onDownloadSpeechPack = { lang -> viewModel.installSpeechPack(lang) },
                onToggleContinuousMode = { viewModel.setContinuousMode(!settings.continuousMode) },
                onToggleDialect = { viewModel.setVietnameseDialect(settings.vietnameseDialect.opposite()) },
                onNotify = { viewModel.notifyMessage(it) },
                speechPacksMissing = zhSpeechStatus is com.example.data.model.PackStatus.NotInstalled ||
                    viSpeechStatus is com.example.data.model.PackStatus.NotInstalled,
            )
        }
        composable(AppDestination.PHRASEBOOK.route) {
            PhrasebookScreen(
                phrases = phrases,
                vietnameseDialect = settings.vietnameseDialect,
                speakingUtteranceId = speakingId,
                onSpeak = { text, lang, key -> viewModel.speakMessage(text, lang, key) },
                onToggleStar = { viewModel.togglePhraseStar(it) },
                onToggleDialect = { viewModel.setVietnameseDialect(settings.vietnameseDialect.opposite()) },
                onAddPhrase = { cat, zh, vi, note -> viewModel.addCustomPhrase(cat, zh, vi, note) },
                onDeletePhrase = { viewModel.deletePhrase(it) },
                onShowFullscreen = { p, s, l -> viewModel.showFullscreenCard(p, s, l) },
                onNotify = { viewModel.notifyMessage(it) },
            )
        }
        composable(AppDestination.SETTINGS.route) {
            SettingsScreen(
                settings = settings,
                modelStatus = modelStatus,
                lastAiStatus = lastAiStatus,
                zhSpeechStatus = zhSpeechStatus,
                viSpeechStatus = viSpeechStatus,
                isInstallingAll = isInstallingAll,
                diagnostics = diagnostics,
                onRefreshStatus = { viewModel.refreshStatus() },
                onDownloadModels = { viewModel.downloadOfflineModels() },
                onInstallAllPacks = { viewModel.installAllOfflinePacks() },
                onDeleteModels = { viewModel.deleteOfflineModels() },
                onOpenVoiceSettings = { viewModel.openVoiceSettings() },
                onOpenTtsInstaller = { viewModel.openTtsInstaller() },
                onSetAutoSpeak = { viewModel.setAutoSpeak(it) },
                onSetContinuousMode = { viewModel.setContinuousMode(it) },
                onSetUseTaiwanTerms = { viewModel.setUseTaiwanTerms(it) },
                onSetRequireWifi = { viewModel.setRequireWifi(it) },
                onSetSpeechRate = { viewModel.setSpeechRate(it) },
                onSetDisplayScale = { viewModel.setDisplayScale(it) },
                onSetVietnameseDialect = { viewModel.setVietnameseDialect(it) },
                onSetPreferredViVoice = { viewModel.setPreferredViVoiceName(it) },
                onClearHistory = { viewModel.clearHistory() },
                onNotify = { viewModel.notifyMessage(it) },
            )
        }
    }
}
