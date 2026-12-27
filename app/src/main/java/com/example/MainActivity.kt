package com.example

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.local.DataStoreLocalStorageService
import com.example.data.repository.FelScanRepository
import com.example.model.NavTab
import com.example.model.ThemeMode
import com.example.model.ToastTone
import com.example.service.export.LocalFileExportService
import com.example.ui.components.FelScanConfirmDialog
import com.example.ui.components.FelScanLoadingIndicator
import com.example.ui.components.FelScanSplashOverlay
import com.example.ui.components.FelScanToastHost
import com.example.ui.components.FelScanTopBar
import com.example.ui.components.LiquidGlassBackground
import com.example.ui.components.LiquidGlassBottomBar
import com.example.ui.components.SettingsSheet
import com.example.ui.screens.BatchScreen
import com.example.ui.screens.GeneratorScreen
import com.example.ui.screens.HistoryDetailScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.ScanScreen
import com.example.ui.theme.FelScanTheme
import com.example.viewmodel.FelScanViewModel
import com.example.viewmodel.FelScanViewModelFactory
import kotlinx.coroutines.delay

private const val ROUTE_HISTORY_DETAIL = "history_detail/{itemId}"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val localStorage = DataStoreLocalStorageService(applicationContext)
        val repository = FelScanRepository(localStorage)
        val factory = FelScanViewModelFactory(repository)

        setContent {
            val viewModel: FelScanViewModel = viewModel(factory = factory)
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()

            LaunchedEffect(themeMode) {
                val dark = themeMode == ThemeMode.DARK
                val transparent = Color.Transparent.toArgb()
                enableEdgeToEdge(
                    statusBarStyle = if (dark) {
                        SystemBarStyle.dark(transparent)
                    } else {
                        SystemBarStyle.light(transparent, transparent)
                    },
                    navigationBarStyle = if (dark) {
                        SystemBarStyle.dark(transparent)
                    } else {
                        SystemBarStyle.light(transparent, transparent)
                    },
                )
            }

            FelScanTheme(darkTheme = themeMode == ThemeMode.DARK) {
                FelScanApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun FelScanApp(viewModel: FelScanViewModel) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current

    var showSplash by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(520L)
        showSplash = false
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: NavTab.SCAN.route
    val isHistoryDetail = currentRoute.startsWith("history_detail/")
    val currentTab = if (isHistoryDetail) {
        NavTab.HISTORY
    } else {
        NavTab.entries.firstOrNull { it.route == currentRoute } ?: NavTab.SCAN
    }

    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val scannerState by viewModel.scannerState.collectAsStateWithLifecycle()
    val generatorState by viewModel.generatorState.collectAsStateWithLifecycle()
    val generatorPreviewBitmap by viewModel.generatorPreviewBitmap.collectAsStateWithLifecycle()
    val batchState by viewModel.batchState.collectAsStateWithLifecycle()
    val historyItems by viewModel.historyItems.collectAsStateWithLifecycle()
    val historyCapacity by viewModel.historyCapacity.collectAsStateWithLifecycle()
    val isSettingsOpen by viewModel.isSettingsOpen.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val confirmDialog by viewModel.confirmDialog.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()

    val isFullscreenCamera = currentTab == NavTab.SCAN &&
        scannerState.isScanningActive &&
        scannerState.currentResult == null

    val navigateToTab: (NavTab) -> Unit = { tab ->
        if (tab.route != currentRoute) {
            navController.navigate(tab.route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    LiquidGlassBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                AnimatedVisibility(
                    visible = !isFullscreenCamera,
                    enter = fadeIn(tween(180)) + slideInVertically { -it / 2 },
                    exit = fadeOut(tween(150)) + slideOutVertically { -it / 2 },
                ) {
                    FelScanTopBar(
                        themeMode = themeMode,
                        onToggleTheme = viewModel::toggleTheme,
                        onOpenSettings = viewModel::openSettings,
                        showBackButton = isHistoryDetail,
                        onBackClick = { navController.popBackStack() },
                    )
                }
            },
            bottomBar = {
                AnimatedVisibility(
                    visible = !isFullscreenCamera,
                    enter = fadeIn(tween(180)) + slideInVertically { it / 2 },
                    exit = fadeOut(tween(150)) + slideOutVertically { it / 2 },
                ) {
                    LiquidGlassBottomBar(
                        currentTab = currentTab,
                        onSelectTab = navigateToTab,
                    )
                }
            },
        ) { innerPadding ->
            val screenPadding = PaddingValues(
                top = innerPadding.calculateTopPadding(),
                bottom = innerPadding.calculateBottomPadding() + 8.dp,
            )

            NavHost(
                navController = navController,
                startDestination = NavTab.SCAN.route,
                enterTransition = { fadeIn(tween(210)) },
                exitTransition = { fadeOut(tween(160)) },
                modifier = Modifier.fillMaxSize(),
            ) {
                composable(NavTab.SCAN.route) {
                    ScanScreen(
                        state = scannerState,
                        lastScan = historyItems.firstOrNull(),
                        isActiveTab = currentTab == NavTab.SCAN,
                        autoFlashlight = appSettings.autoFlashlight,
                        vibrateOnScan = appSettings.vibrateOnScan,
                        contentPadding = screenPadding,
                        onSyncPermission = viewModel::syncCameraPermission,
                        onPermissionResult = viewModel::onPermissionRequestResult,
                        onStartScan = viewModel::startScanning,
                        onStopScan = viewModel::stopScanning,
                        onCameraStoppedByLifecycle = viewModel::onCameraStoppedByLifecycle,
                        onCameraBound = viewModel::onCameraBound,
                        onCameraError = viewModel::onCameraError,
                        onTorchToggled = viewModel::onTorchToggled,
                        onCodeDetected = viewModel::onCodeDetected,
                        onGalleryScanStarted = viewModel::onGalleryScanStarted,
                        onGalleryScanOutcome = viewModel::onGalleryScanOutcome,
                        onGalleryScanCancelled = viewModel::onGalleryScanCancelled,
                        onClearError = viewModel::clearScannerError,
                        onScanNext = viewModel::scanNext,
                        onBackToScanner = viewModel::backToScanner,
                        onOpenLastScanDetail = { item ->
                            navController.navigate("history_detail/${Uri.encode(item.id)}")
                        },
                        onShortcutGenerator = { format ->
                            viewModel.onGeneratorFormatChange(format)
                            navigateToTab(NavTab.GENERATOR)
                        },
                        onShortcutBatch = {
                            navigateToTab(NavTab.BATCH)
                        },
                        onShowToast = viewModel::showToast,
                    )
                }

                composable(NavTab.GENERATOR.route) {
                    GeneratorScreen(
                        state = generatorState,
                        previewBitmap = generatorPreviewBitmap,
                        onSelectFormat = viewModel::onGeneratorFormatChange,
                        onInputChange = viewModel::onGeneratorInputChange,
                        onSelectResolution = viewModel::onGeneratorResolutionChange,
                        onSelectMargin = viewModel::onGeneratorMarginChange,
                        onSelectCodeColor = viewModel::onGeneratorCodeColorChange,
                        onSelectBackgroundColor = viewModel::onGeneratorBackgroundColorChange,
                        onSelectErrorCorrection = viewModel::onGeneratorErrorCorrectionChange,
                        onGenerateClick = viewModel::generateSingleCode,
                        onDownloadPngClick = { viewModel.downloadSinglePng(context) },
                        onSharePngClick = { viewModel.shareSinglePng(context) },
                        onCopyDataClick = {
                            if (generatorState.inputData.isNotEmpty()) {
                                clipboardManager.setText(AnnotatedString(generatorState.inputData))
                                viewModel.showToast("Data generator disalin", ToastTone.SUCCESS)
                            }
                        },
                        onResetClick = viewModel::resetGenerator,
                        contentPadding = screenPadding,
                    )
                }

                composable(NavTab.BATCH.route) {
                    BatchScreen(
                        state = batchState,
                        onSelectFormat = viewModel::onBatchFormatChange,
                        onInputChange = viewModel::onBatchMultilineInputChange,
                        onAddLines = viewModel::addBatchLines,
                        onAddImportedLines = viewModel::addImportedBatchLines,
                        onAddSingleManual = viewModel::addSingleBatchEntry,
                        onEditEntry = viewModel::editBatchEntry,
                        onRemoveItem = viewModel::removeBatchEntry,
                        onRequestClearAll = viewModel::requestClearBatchEntries,
                        onSelectResolution = viewModel::onBatchResolutionChange,
                        onSelectMargin = viewModel::onBatchMarginChange,
                        onSelectCodeColor = viewModel::onBatchCodeColorChange,
                        onSelectBackgroundColor = viewModel::onBatchBackgroundColorChange,
                        onSelectErrorCorrection = viewModel::onBatchErrorCorrectionChange,
                        onGenerateBatch = viewModel::generateBatchCodes,
                        onDownloadSinglePng = { entry -> viewModel.downloadBatchSinglePng(context, entry) },
                        onDownloadZip = { viewModel.downloadBatchZip(context) },
                        onShareZip = { viewModel.shareBatchZip(context) },
                        onShowToast = viewModel::showToast,
                        contentPadding = screenPadding,
                    )
                }

                composable(NavTab.HISTORY.route) {
                    HistoryScreen(
                        items = historyItems,
                        capacity = historyCapacity,
                        onOpenDetail = { item ->
                            navController.navigate("history_detail/${Uri.encode(item.id)}")
                        },
                        onDeleteItem = viewModel::deleteHistoryItem,
                        onRequestClearHistory = viewModel::requestClearHistory,
                        onShowToast = viewModel::showToast,
                        contentPadding = screenPadding,
                    )
                }

                composable(
                    route = ROUTE_HISTORY_DETAIL,
                    arguments = listOf(navArgument("itemId") { type = NavType.StringType }),
                ) { entry ->
                    val rawId = entry.arguments?.getString("itemId").orEmpty()
                    val decodedId = Uri.decode(rawId)
                    val item = historyItems.firstOrNull { it.id == decodedId }
                    if (item != null) {
                        HistoryDetailScreen(
                            item = item,
                            contentPadding = screenPadding,
                            onCopyText = { text, label ->
                                clipboardManager.setText(AnnotatedString(text))
                                viewModel.showToast("$label disalin", ToastTone.SUCCESS)
                            },
                            onShareText = { text, title ->
                                runCatching {
                                    LocalFileExportService.sharePlainText(context, text, title)
                                }.onFailure {
                                    viewModel.showToast("Gagal membuka menu berbagi", ToastTone.WARNING)
                                }
                            },
                            onScanAgain = {
                                viewModel.scanNext()
                                navigateToTab(NavTab.SCAN)
                            },
                            onBack = { navController.popBackStack() },
                        )
                    } else {
                        LaunchedEffect(Unit) {
                            navController.popBackStack()
                        }
                    }
                }
            }
        }

        FelScanToastHost(
            toast = toastMessage,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp),
        )

        if (isLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                FelScanLoadingIndicator(label = "Memproses data lokal...")
            }
        }

        if (isSettingsOpen) {
            SettingsSheet(
                settings = appSettings,
                historyCount = historyCapacity.count,
                onUpdateSettings = viewModel::updateSettings,
                onRequestClearHistory = viewModel::requestClearHistory,
                onRequestResetPreferences = viewModel::requestResetPreferences,
                onDismiss = viewModel::closeSettings,
            )
        }

        FelScanConfirmDialog(
            state = confirmDialog,
            onDismiss = viewModel::dismissConfirmDialog,
        )

        FelScanSplashOverlay(visible = showSplash)
    }
}
