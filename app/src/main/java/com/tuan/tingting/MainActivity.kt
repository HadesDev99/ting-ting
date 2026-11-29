package com.tuan.tingting

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.core.app.ActivityCompat
import androidx.core.content.FileProvider
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tuan.tingting.service.MonitorForegroundService
import com.tuan.tingting.speech.TtsStatus
import com.tuan.tingting.ui.MainViewModel
import com.tuan.tingting.ui.components.VoiceAndParserTestSheet
import com.tuan.tingting.ui.screens.DashboardScreen
import com.tuan.tingting.ui.screens.HistoryScreen
import com.tuan.tingting.ui.screens.SettingsScreen
import com.tuan.tingting.ui.theme.TingTingTheme
import com.tuan.tingting.util.PermissionUtils
import kotlinx.coroutines.launch

private enum class AppTab(val label: String, val icon: ImageVector) {
    HOME("Trang chủ", Icons.Rounded.Home),
    HISTORY("Lịch sử", Icons.Rounded.History),
    SETTINGS("Cài đặt", Icons.Rounded.Settings)
}

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TingTingTheme {
                TingTingRootScreen(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TingTingRootScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }

    val dashboardState by viewModel.dashboardUiState.collectAsStateWithLifecycle()
    val historyState by viewModel.historyUiState.collectAsStateWithLifecycle()
    val settingsState by viewModel.settingsUiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var hasRequestedPostNotif by rememberSaveable { mutableStateOf(false) }
    var isHistorySearchOpen by rememberSaveable { mutableStateOf(false) }
    var showTestSheet by rememberSaveable { mutableStateOf(false) }
    var testSheetInitialTab by rememberSaveable { mutableIntStateOf(0) }
    val currentTtsStatus by rememberUpdatedState(dashboardState.status.ttsStatus)

    LaunchedEffect(Unit) {
        viewModel.userMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val postNotificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshSystemStatus()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshSystemStatus()
                if (currentTtsStatus == TtsStatus.FALLBACK_LOCALE ||
                    currentTtsStatus == TtsStatus.UNAVAILABLE
                ) {
                    viewModel.reinitializeTts()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(dashboardState.settingsLoaded, dashboardState.settings.keepForegroundService) {
        if (!dashboardState.settingsLoaded) return@LaunchedEffect
        if (dashboardState.settings.keepForegroundService) {
            MonitorForegroundService.start(context)
        } else {
            MonitorForegroundService.stop(context)
        }
    }

    val currentTab = AppTab.entries[selectedTabIndex]

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = when (currentTab) {
                            AppTab.HOME -> "Ting Ting"
                            AppTab.HISTORY -> "Lịch sử"
                            AppTab.SETTINGS -> "Cài đặt"
                        },
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    when (currentTab) {
                        AppTab.HOME -> {
                            IconButton(
                                onClick = {
                                    testSheetInitialTab = 0
                                    showTestSheet = true
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = "Thử loa & tin nhắn"
                                )
                            }
                        }
                        AppTab.HISTORY -> {
                            IconButton(
                                onClick = {
                                    if (isHistorySearchOpen) {
                                        viewModel.setHistoryQuery("")
                                        isHistorySearchOpen = false
                                    } else {
                                        isHistorySearchOpen = true
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = if (isHistorySearchOpen) {
                                        Icons.Rounded.Close
                                    } else {
                                        Icons.Rounded.Search
                                    },
                                    contentDescription = if (isHistorySearchOpen) "Đóng tìm kiếm" else "Tìm kiếm"
                                )
                            }
                        }
                        AppTab.SETTINGS -> Unit
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    AppTab.entries.forEachIndexed { index, tab ->
                        NavigationBarItem(
                            selected = selectedTabIndex == index,
                            onClick = { selectedTabIndex = index },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        when (currentTab) {
            AppTab.HOME -> DashboardScreen(
                uiState = dashboardState,
                onToggleEnabled = viewModel::toggleEnabled,
                onRequestNotificationListener = { PermissionUtils.openNotificationListenerSettings(context) },
                onRequestPostNotification = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val activity = context.findActivity()
                        val shouldShowRationale = activity != null &&
                            ActivityCompat.shouldShowRequestPermissionRationale(
                                activity,
                                Manifest.permission.POST_NOTIFICATIONS
                            )
                        if (hasRequestedPostNotif && !shouldShowRationale) {
                            PermissionUtils.openAppNotificationSettings(context)
                        } else {
                            hasRequestedPostNotif = true
                            postNotificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                },
                onRequestBatteryIgnore = { PermissionUtils.requestIgnoreBatteryOptimization(context) },
                onOpenTtsSettings = { PermissionUtils.openTtsSettings(context) },
                onReplayTransaction = viewModel::replayTransaction,
                onOpenHistoryTab = { selectedTabIndex = AppTab.HISTORY.ordinal },
                onOpenSettingsTab = { selectedTabIndex = AppTab.SETTINGS.ordinal },
                modifier = Modifier.padding(innerPadding)
            )

            AppTab.HISTORY -> HistoryScreen(
                uiState = historyState,
                isSearchOpen = isHistorySearchOpen,
                onFilterChange = viewModel::setHistoryFilter,
                onTypeFilterChange = viewModel::setHistoryTypeFilter,
                onQueryChange = viewModel::setHistoryQuery,
                onShareSummary = {
                    val summary = viewModel.buildShareSummaryText()
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Chốt ca Ting Ting")
                        putExtra(Intent.EXTRA_TEXT, summary)
                    }
                    try {
                        context.startActivity(Intent.createChooser(shareIntent, "Chia sẻ chốt ca"))
                    } catch (_: Exception) {
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("Không tìm thấy ứng dụng chia sẻ")
                        }
                    }
                },
                onExportCsv = {
                    coroutineScope.launch {
                        try {
                            val csvFile = viewModel.exportFilteredCsvFile()
                            val uri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                csvFile
                            )
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/csv"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                putExtra(Intent.EXTRA_SUBJECT, "Bao cao Ting Ting CSV")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Xuất file CSV"))
                        } catch (_: Exception) {
                            snackbarHostState.showSnackbar("Không thể xuất file CSV")
                        }
                    }
                },
                onReplayTransaction = viewModel::replayTransaction,
                onDeleteTransaction = viewModel::deleteTransaction,
                onClearAll = viewModel::clearAllTransactions,
                modifier = Modifier.padding(innerPadding)
            )

            AppTab.SETTINGS -> SettingsScreen(
                uiState = settingsState,
                onToggleRuleItem = viewModel::toggleRuleItem,
                onSaveRuleConfig = viewModel::saveRuleConfig,
                onAddCustomAppRule = viewModel::addCustomAppRule,
                onDeleteCustomRule = viewModel::deleteCustomAppRule,
                onEnableInstalledBanks = viewModel::enableAllInstalledBanks,
                onDisableAllApps = viewModel::disableAllApps,
                onSetPlayChime = viewModel::setPlayChime,
                onSelectChimeSound = viewModel::selectChimeSound,
                onPreviewChimeSound = viewModel::previewChimeSound,
                onImportCustomChime = viewModel::importCustomChime,
                onSetReadNote = viewModel::setReadNote,
                onSetSpeechRate = viewModel::setSpeechRate,
                onSetAutoBoostVolume = viewModel::setAutoBoostVolume,
                onSetTargetVolumePercent = viewModel::setTargetVolumePercent,
                onSetSpeechTemplate = viewModel::setSpeechTemplate,
                onSetOutgoingTemplate = viewModel::setOutgoingTemplate,
                onSetBlockOtp = viewModel::setBlockOtp,
                onSetPauseDuringCalls = viewModel::setPauseDuringCalls,
                onSetQuietHoursEnabled = viewModel::setQuietHoursEnabled,
                onSetQuietHoursRange = viewModel::setQuietHoursRange,
                onSetGlobalExcludeKeywords = viewModel::setGlobalExcludeKeywords,
                onSetKeepForegroundService = viewModel::setKeepForegroundService,
                onTestVoice = {
                    viewModel.runTestAnnouncement(150_000L, "Thanh toan quay 1", saveToHistory = false)
                },
                onOpenParserTest = {
                    testSheetInitialTab = 1
                    showTestSheet = true
                },
                onRequestNotificationListener = { PermissionUtils.openNotificationListenerSettings(context) },
                onRequestBatteryIgnore = { PermissionUtils.requestIgnoreBatteryOptimization(context) },
                onOpenTtsSettings = { PermissionUtils.openTtsSettings(context) },
                onReinitTts = viewModel::reinitializeTts,
                modifier = Modifier.padding(innerPadding)
            )
        }
    }

    if (showTestSheet) {
        val enabledRules = remember(settingsState.ruleItems) {
            settingsState.ruleItems.filter { it.rule.isEnabled }
        }
        VoiceAndParserTestSheet(
            settings = dashboardState.settings,
            isQuietHoursActive = dashboardState.isQuietHoursActive,
            enabledRuleItems = enabledRules,
            initialTab = testSheetInitialTab,
            onSetReadNote = viewModel::setReadNote,
            onDismiss = { showTestSheet = false },
            onConfirmAmount = { amount, note ->
                showTestSheet = false
                viewModel.runTestAnnouncement(amount, note, saveToHistory = false)
            },
            onPreviewRawText = viewModel::previewRawNotificationText,
            onSpeakPreview = { spokenText, playChime ->
                showTestSheet = false
                viewModel.speakCustomPreview(spokenText, playChimeOverride = playChime)
            }
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
