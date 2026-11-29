package com.tuan.tingting.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SouthWest
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.tuan.tingting.parser.AppNotificationRule
import com.tuan.tingting.parser.NotificationMode
import com.tuan.tingting.parser.VietnameseNumberReader
import com.tuan.tingting.parser.parseKeywordCsv
import com.tuan.tingting.speech.ChimeSound
import com.tuan.tingting.speech.TtsStatus
import com.tuan.tingting.ui.RuleDisplayItem
import com.tuan.tingting.ui.SettingsUiState
import com.tuan.tingting.ui.theme.TingTingBadgeColors
import com.tuan.tingting.util.InstalledAppInfo
import com.tuan.tingting.util.QuietHoursSchedule
import kotlin.math.roundToInt

private val PRESET_TEMPLATES = listOf(
    "Đã nhận {amount}",
    "Ting ting, {amount}",
    "{bank} +{amount}"
)

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onToggleRuleItem: (RuleDisplayItem, Boolean) -> Unit,
    onSaveRuleConfig: (RuleDisplayItem, Boolean, NotificationMode, String, String, Boolean, Boolean) -> Unit,
    onAddCustomAppRule: (InstalledAppInfo, Boolean, NotificationMode, String, String, Boolean, Boolean) -> Unit,
    onDeleteCustomRule: (String) -> Unit,
    onEnableInstalledBanks: () -> Unit,
    onDisableAllApps: () -> Unit,
    onSetPlayChime: (Boolean) -> Unit,
    onSelectChimeSound: (ChimeSound) -> Unit,
    onPreviewChimeSound: (ChimeSound) -> Unit,
    onImportCustomChime: (Uri) -> Unit,
    onSetReadNote: (Boolean) -> Unit,
    onSetSpeechRate: (Float) -> Unit,
    onSetAutoBoostVolume: (Boolean) -> Unit,
    onSetTargetVolumePercent: (Int) -> Unit,
    onSetSpeechTemplate: (String) -> Unit,
    onSetOutgoingTemplate: (String) -> Unit,
    onSetBlockOtp: (Boolean) -> Unit,
    onSetPauseDuringCalls: (Boolean) -> Unit,
    onSetQuietHoursEnabled: (Boolean) -> Unit,
    onSetQuietHoursRange: (Int, Int) -> Unit,
    onSetGlobalExcludeKeywords: (String) -> Unit,
    onSetKeepForegroundService: (Boolean) -> Unit,
    onTestVoice: () -> Unit,
    onOpenParserTest: () -> Unit,
    onRequestNotificationListener: () -> Unit,
    onRequestBatteryIgnore: () -> Unit,
    onOpenTtsSettings: () -> Unit,
    onReinitTts: () -> Unit,
    modifier: Modifier = Modifier
) {
    val settings = uiState.settings
    val enabledItems = remember(uiState.ruleItems) {
        uiState.ruleItems.filter { it.rule.isEnabled }
    }

    var editingItem by remember { mutableStateOf<RuleDisplayItem?>(null) }
    var showAppSelector by remember { mutableStateOf(false) }
    var pendingNewApp by remember { mutableStateOf<InstalledAppInfo?>(null) }
    var showTemplateDialog by remember { mutableStateOf(false) }
    var showExcludeDialog by remember { mutableStateOf(false) }
    var showTipsDialog by remember { mutableStateOf(false) }
    var showChimePicker by remember { mutableStateOf(false) }
    var showQuietHoursSheet by remember { mutableStateOf(false) }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportCustomChime(uri)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Ứng dụng", style = MaterialTheme.typography.titleMedium)
                        Surface(
                            color = if (enabledItems.isEmpty()) {
                                MaterialTheme.colorScheme.surfaceVariant
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "${enabledItems.size} bật",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (enabledItems.isEmpty()) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    if (enabledItems.isNotEmpty()) {
                        TextButton(onClick = onDisableAllApps) {
                            Text("Tắt hết")
                        }
                    }
                }

                if (enabledItems.isEmpty()) {
                    Text(
                        text = "Chưa chọn ứng dụng nào",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                } else {
                    enabledItems.forEach { item ->
                        CompactEnabledAppRow(
                            item = item,
                            onConfigure = { editingItem = item },
                            onToggle = { checked -> onToggleRuleItem(item, checked) }
                        )
                    }
                }

                FilledTonalButton(
                    onClick = { showAppSelector = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Chọn ứng dụng", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        item {
            SectionCard {
                Text("Âm thanh", style = MaterialTheme.typography.titleMedium)

                CompactSwitchRow(
                    title = "Chuông ting ting",
                    checked = settings.playChime,
                    onCheckedChange = onSetPlayChime
                )

                if (settings.playChime) {
                    val activeChime = ChimeSound.fromCode(settings.chimeSoundCode)
                    val chimeLabel = if (activeChime == ChimeSound.CUSTOM) {
                        settings.customChimeName ?: activeChime.label
                    } else {
                        activeChime.label
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showChimePicker = true }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Âm thanh chuông", style = MaterialTheme.typography.bodyMedium)
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End)
                        ) {
                            Text(
                                text = chimeLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Nội dung đọc",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = !settings.readNote,
                            onClick = { onSetReadNote(false) },
                            label = { Text("Chỉ biến động số dư") },
                            shape = RoundedCornerShape(12.dp)
                        )
                        FilterChip(
                            selected = settings.readNote,
                            onClick = { onSetReadNote(true) },
                            label = { Text("Đọc cả nội dung") },
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    val readPreviewText = remember(settings.speechTemplate, settings.readNote) {
                        VietnameseNumberReader.formatSpeechText(
                            template = settings.speechTemplate,
                            amountVnd = 150_000L,
                            note = "Tra sua ban 1",
                            readNote = settings.readNote,
                            bankName = "Vietcombank"
                        )
                    }
                    Text(
                        text = "Ví dụ: \"$readPreviewText\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                CompactSwitchRow(
                    title = "Tự tăng âm lượng",
                    checked = settings.autoBoostVolume,
                    onCheckedChange = onSetAutoBoostVolume
                )

                if (settings.autoBoostVolume) {
                    var volumeSlider by remember(settings.targetVolumePercent) {
                        mutableFloatStateOf(settings.targetVolumePercent.toFloat())
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "${volumeSlider.roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.width(40.dp)
                        )
                        Slider(
                            value = volumeSlider,
                            onValueChange = { volumeSlider = it },
                            onValueChangeFinished = {
                                onSetTargetVolumePercent(volumeSlider.roundToInt())
                            },
                            valueRange = 40f..100f,
                            steps = 5,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                var speechRateSlider by remember(settings.speechRate) {
                    mutableFloatStateOf(settings.speechRate)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Tốc độ ${String.format("%.1fx", speechRateSlider)}",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.width(96.dp)
                    )
                    Slider(
                        value = speechRateSlider,
                        onValueChange = { speechRateSlider = it },
                        onValueChangeFinished = { onSetSpeechRate(speechRateSlider) },
                        valueRange = 0.7f..1.4f,
                        steps = 6,
                        modifier = Modifier.weight(1f)
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Mẫu câu", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    TextButton(onClick = { showTemplateDialog = true }) {
                        Text("Tùy chỉnh")
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PRESET_TEMPLATES.forEach { preset ->
                        FilterChip(
                            selected = settings.speechTemplate == preset,
                            onClick = { onSetSpeechTemplate(preset) },
                            label = { Text(preset) },
                            shape = RoundedCornerShape(10.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = onTestVoice,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Nghe thử", fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = onOpenParserTest,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Test tin nhắn", fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        item {
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("An toàn & Hệ thống", style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = { showTipsDialog = true }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                            contentDescription = "Mẹo chạy nền",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                CompactSwitchRow(
                    title = "Chặn mã OTP",
                    checked = settings.blockOtp,
                    onCheckedChange = onSetBlockOtp
                )

                CompactSwitchRow(
                    title = "Hoãn đọc khi gọi điện",
                    checked = settings.pauseDuringCalls,
                    onCheckedChange = onSetPauseDuringCalls
                )

                CompactSwitchRow(
                    title = "Giờ im lặng",
                    checked = settings.quietHoursEnabled,
                    onCheckedChange = onSetQuietHoursEnabled
                )

                if (settings.quietHoursEnabled) {
                    val rangeLabel = "${QuietHoursSchedule.formatMinutes(settings.quietStartMinutes)} – ${
                        QuietHoursSchedule.formatMinutes(settings.quietEndMinutes)
                    }"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showQuietHoursSheet = true }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Khung giờ", style = MaterialTheme.typography.bodyMedium)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = rangeLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium
                            )
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                CompactSwitchRow(
                    title = "Chạy nền",
                    subtitle = "Giữ nút bật/tắt nhanh trên thanh thông báo",
                    checked = settings.keepForegroundService,
                    onCheckedChange = onSetKeepForegroundService
                )

                val excludeCount = parseKeywordCsv(settings.globalExcludeKeywords).size
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showExcludeDialog = true }
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Từ khóa bỏ qua", style = MaterialTheme.typography.bodyMedium)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (excludeCount == 0) "Trống" else "$excludeCount từ",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                SystemStatusRow(
                    label = "Quyền đọc thông báo",
                    isReady = uiState.status.notificationListenerGranted,
                    readyText = "Đã bật",
                    pendingText = "Cần bật",
                    onClick = onRequestNotificationListener
                )
                SystemStatusRow(
                    label = "Không giới hạn pin",
                    isReady = uiState.status.batteryOptimizationIgnored,
                    readyText = "Đã tắt tiết kiệm",
                    pendingText = "Cần bật",
                    onClick = onRequestBatteryIgnore
                )
                SystemStatusRow(
                    label = "Giọng đọc tiếng Việt",
                    isReady = uiState.status.ttsStatus == TtsStatus.READY_VIETNAMESE,
                    readyText = "Sẵn sàng",
                    pendingText = "Cài đặt",
                    onClick = onOpenTtsSettings
                )

                if (uiState.status.ttsStatus != TtsStatus.READY_VIETNAMESE) {
                    TextButton(
                        onClick = onReinitTts,
                        modifier = Modifier.align(Alignment.End),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("Nạp lại giọng nói", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }

    if (showAppSelector) {
        AppSelectorBottomSheet(
            ruleItems = uiState.ruleItems,
            availableAppsToAdd = uiState.availableAppsToAdd,
            onDismiss = { showAppSelector = false },
            onToggleRuleItem = onToggleRuleItem,
            onConfigureItem = { item ->
                showAppSelector = false
                editingItem = item
            },
            onEnableInstalledBanks = onEnableInstalledBanks,
            onSelectNewApp = { selected ->
                showAppSelector = false
                pendingNewApp = selected
            }
        )
    }

    editingItem?.let { item ->
        RuleConfigBottomSheet(
            appName = item.appName,
            initialRule = item.rule,
            globalReadNote = settings.readNote,
            canDelete = item.rule.isCustomApp,
            onDismiss = { editingItem = null },
            onSave = { isEnabled, mode, includeCsv, excludeCsv, playChime, readContent ->
                onSaveRuleConfig(item, isEnabled, mode, includeCsv, excludeCsv, playChime, readContent)
                editingItem = null
            },
            onDelete = {
                onDeleteCustomRule(item.rule.packageName)
                editingItem = null
            }
        )
    }

    pendingNewApp?.let { appInfo ->
        RuleConfigBottomSheet(
            appName = appInfo.appName,
            initialRule = AppNotificationRule(
                packageName = appInfo.packageName,
                appName = appInfo.appName,
                isEnabled = true,
                mode = NotificationMode.ALL_NOTIFICATIONS,
                isCustomApp = true
            ),
            globalReadNote = settings.readNote,
            canDelete = false,
            onDismiss = { pendingNewApp = null },
            onSave = { isEnabled, mode, includeCsv, excludeCsv, playChime, readContent ->
                onAddCustomAppRule(appInfo, isEnabled, mode, includeCsv, excludeCsv, playChime, readContent)
                pendingNewApp = null
            },
            onDelete = {}
        )
    }

    if (showChimePicker) {
        ChimePickerBottomSheet(
            selectedSound = ChimeSound.fromCode(settings.chimeSoundCode),
            customChimeName = settings.customChimeName,
            hasCustomChime = !settings.customChimePath.isNullOrBlank(),
            onDismiss = { showChimePicker = false },
            onSelectSound = onSelectChimeSound,
            onPreviewSound = onPreviewChimeSound,
            onPickCustomFile = {
                showChimePicker = false
                audioPickerLauncher.launch(arrayOf("audio/*"))
            }
        )
    }

    if (showQuietHoursSheet) {
        QuietHoursBottomSheet(
            initialStartMinutes = settings.quietStartMinutes,
            initialEndMinutes = settings.quietEndMinutes,
            onDismiss = { showQuietHoursSheet = false },
            onSave = { startMin, endMin ->
                onSetQuietHoursRange(startMin, endMin)
                showQuietHoursSheet = false
            }
        )
    }

    if (showTemplateDialog) {
        TemplateEditDialog(
            incomingInitial = settings.speechTemplate,
            outgoingInitial = settings.outgoingTemplate,
            onDismiss = { showTemplateDialog = false },
            onSave = { inc, out ->
                onSetSpeechTemplate(inc)
                onSetOutgoingTemplate(out)
                showTemplateDialog = false
            }
        )
    }

    if (showExcludeDialog) {
        ExcludeKeywordsDialog(
            initialKeywords = settings.globalExcludeKeywords,
            onDismiss = { showExcludeDialog = false },
            onSave = { updated ->
                onSetGlobalExcludeKeywords(updated)
                showExcludeDialog = false
            }
        )
    }

    if (showTipsDialog) {
        AlertDialog(
            onDismissRequest = { showTipsDialog = false },
            title = { Text("Giữ app chạy 24/7") },
            text = {
                Text(
                    "• Xiaomi / Oppo / Vivo: Bật Tự khởi chạy (Autostart) và khóa app trong đa nhiệm.\n" +
                        "• Samsung: Thêm app vào mục Không bao giờ ngủ trong phần Pin."
                )
            },
            confirmButton = {
                TextButton(onClick = { showTipsDialog = false }) { Text("Đóng") }
            }
        )
    }
}

@Composable
private fun SectionCard(
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}

@Composable
private fun CompactSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SystemStatusRow(
    label: String,
    isReady: Boolean,
    readyText: String,
    pendingText: String,
    onClick: () -> Unit
) {
    val warningBadge = TingTingBadgeColors.warning
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                color = if (isReady) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    warningBadge.container
                },
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = if (isReady) readyText else pendingText,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isReady) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        warningBadge.onContainer
                    },
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun CompactEnabledAppRow(
    item: RuleDisplayItem,
    onConfigure: () -> Unit,
    onToggle: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
            .clickable(onClick = onConfigure)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.appName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            ModePill(mode = item.rule.mode)
        }

        IconButton(onClick = onConfigure) {
            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = "Cấu hình",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }

        Switch(checked = item.rule.isEnabled, onCheckedChange = onToggle)
    }
}

@Composable
private fun ModePill(mode: NotificationMode) {
    val warningBadge = TingTingBadgeColors.warning
    val infoBadge = TingTingBadgeColors.info
    val bg: Color
    val fg: Color
    val shortLabel: String
    when (mode) {
        NotificationMode.INCOMING_TRANSFER -> {
            bg = MaterialTheme.colorScheme.primaryContainer
            fg = MaterialTheme.colorScheme.onPrimaryContainer
            shortLabel = "Tiền vào"
        }
        NotificationMode.INCOMING_AND_OUTGOING -> {
            bg = warningBadge.container
            fg = warningBadge.onContainer
            shortLabel = "Vào & Ra"
        }
        NotificationMode.ALL_NOTIFICATIONS -> {
            bg = infoBadge.container
            fg = infoBadge.onContainer
            shortLabel = "Tất cả"
        }
        NotificationMode.KEYWORD_FILTER -> {
            bg = MaterialTheme.colorScheme.secondaryContainer
            fg = MaterialTheme.colorScheme.onSecondaryContainer
            shortLabel = "Từ khóa"
        }
    }
    Surface(color = bg, shape = RoundedCornerShape(6.dp)) {
        Text(
            text = shortLabel,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppSelectorBottomSheet(
    ruleItems: List<RuleDisplayItem>,
    availableAppsToAdd: List<InstalledAppInfo>,
    onDismiss: () -> Unit,
    onToggleRuleItem: (RuleDisplayItem, Boolean) -> Unit,
    onConfigureItem: (RuleDisplayItem) -> Unit,
    onEnableInstalledBanks: () -> Unit,
    onSelectNewApp: (InstalledAppInfo) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tabIndex by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    val q = query.trim().lowercase()

    val bankItems = remember(ruleItems, q) {
        ruleItems.filter { item ->
            q.isEmpty() || item.appName.lowercase().contains(q)
        }
    }
    val deviceApps = remember(availableAppsToAdd, q) {
        availableAppsToAdd.filter { app ->
            q.isEmpty() || app.appName.lowercase().contains(q) || app.packageName.lowercase().contains(q)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Chọn ứng dụng", style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = onDismiss) { Text("Xong") }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = tabIndex == 0,
                    onClick = { tabIndex = 0 },
                    label = { Text("Ngân hàng & Ví") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = tabIndex == 1,
                    onClick = { tabIndex = 1 },
                    label = { Text("App trên máy") },
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                placeholder = { Text("Tìm ứng dụng...") },
                shape = RoundedCornerShape(14.dp)
            )

            if (tabIndex == 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onEnableInstalledBanks,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("Bật tất cả đã cài")
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                ) {
                    items(bankItems, key = { it.key }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onConfigureItem(item) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = item.rule.isEnabled,
                                onCheckedChange = { checked -> onToggleRuleItem(item, checked) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = item.appName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (item.isInstalled) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = "Đã cài",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                                ModePill(mode = item.rule.mode)
                            }
                            IconButton(onClick = { onConfigureItem(item) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = "Cấu hình",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                if (deviceApps.isEmpty()) {
                    Text(
                        text = "Không có ứng dụng phù hợp",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp)
                    ) {
                        items(deviceApps, key = { it.packageName }) { app ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectNewApp(app) }
                                    .padding(vertical = 10.dp, horizontal = 4.dp)
                            ) {
                                Text(
                                    text = app.appName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = app.packageName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RuleConfigBottomSheet(
    appName: String,
    initialRule: AppNotificationRule,
    globalReadNote: Boolean,
    canDelete: Boolean,
    onDismiss: () -> Unit,
    onSave: (Boolean, NotificationMode, String, String, Boolean, Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var isEnabled by remember { mutableStateOf(initialRule.isEnabled) }
    var selectedMode by remember { mutableStateOf(initialRule.mode) }
    var includeCsv by remember { mutableStateOf(initialRule.includeKeywords.joinToString(", ")) }
    var excludeCsv by remember { mutableStateOf(initialRule.excludeKeywords.joinToString(", ")) }
    var playChime by remember { mutableStateOf(initialRule.playChime) }
    var readContent by remember { mutableStateOf(initialRule.readContent) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 4.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = appName,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                Switch(checked = isEnabled, onCheckedChange = { isEnabled = it })
            }

            Text(
                text = "Loại thông báo",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ModeOptionTile(
                        icon = Icons.Rounded.SouthWest,
                        label = "Tiền vào",
                        selected = selectedMode == NotificationMode.INCOMING_TRANSFER,
                        onClick = { selectedMode = NotificationMode.INCOMING_TRANSFER },
                        modifier = Modifier.weight(1f)
                    )
                    ModeOptionTile(
                        icon = Icons.Rounded.SwapVert,
                        label = "Vào & Ra",
                        selected = selectedMode == NotificationMode.INCOMING_AND_OUTGOING,
                        onClick = { selectedMode = NotificationMode.INCOMING_AND_OUTGOING },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ModeOptionTile(
                        icon = Icons.Rounded.NotificationsActive,
                        label = "Tất cả",
                        selected = selectedMode == NotificationMode.ALL_NOTIFICATIONS,
                        onClick = { selectedMode = NotificationMode.ALL_NOTIFICATIONS },
                        modifier = Modifier.weight(1f)
                    )
                    ModeOptionTile(
                        icon = Icons.AutoMirrored.Rounded.Label,
                        label = "Từ khóa",
                        selected = selectedMode == NotificationMode.KEYWORD_FILTER,
                        onClick = { selectedMode = NotificationMode.KEYWORD_FILTER },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (selectedMode == NotificationMode.KEYWORD_FILTER) {
                OutlinedTextField(
                    value = includeCsv,
                    onValueChange = { includeCsv = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Từ khóa muốn đọc") },
                    placeholder = { Text("đơn mới, đã nhận...") },
                    shape = RoundedCornerShape(14.dp)
                )
            }

            OutlinedTextField(
                value = excludeCsv,
                onValueChange = { excludeCsv = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Từ khóa bỏ qua") },
                placeholder = { Text("quảng cáo, đang nhập...") },
                shape = RoundedCornerShape(14.dp)
            )

            CompactSwitchRow(
                title = "Chuông ting ting",
                checked = playChime,
                onCheckedChange = { playChime = it }
            )

            CompactSwitchRow(
                title = "Đọc cả nội dung",
                subtitle = when {
                    !globalReadNote -> "Đang tắt ở cài đặt chung (chỉ đọc số dư)"
                    readContent -> "Đọc biến động số dư kèm lời nhắn"
                    else -> "Chỉ đọc biến động số dư (số tiền)"
                },
                checked = readContent,
                onCheckedChange = { readContent = it }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (canDelete) {
                    TextButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Xóa")
                    }
                }
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(vertical = 12.dp)
                ) {
                    Text("Hủy")
                }
                Button(
                    onClick = {
                        onSave(isEnabled, selectedMode, includeCsv, excludeCsv, playChime, readContent)
                    },
                    enabled = selectedMode != NotificationMode.KEYWORD_FILTER ||
                        parseKeywordCsv(includeCsv).isNotEmpty(),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(vertical = 12.dp)
                ) {
                    Text("Lưu")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ModeOptionTile(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuietHoursBottomSheet(
    initialStartMinutes: Int,
    initialEndMinutes: Int,
    onDismiss: () -> Unit,
    onSave: (Int, Int) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var startMinutes by remember { mutableIntStateOf(initialStartMinutes) }
    var endMinutes by remember { mutableIntStateOf(initialEndMinutes) }
    var pickingStart by remember { mutableStateOf<Boolean?>(null) }

    val presets = listOf(
        Triple("22:00 – 07:00", 22 * 60, 7 * 60),
        Triple("23:00 – 06:00", 23 * 60, 6 * 60),
        Triple("12:00 – 14:00", 12 * 60, 14 * 60)
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Giờ im lặng", style = MaterialTheme.typography.titleLarge)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEach { (label, pStart, pEnd) ->
                    FilterChip(
                        selected = startMinutes == pStart && endMinutes == pEnd,
                        onClick = {
                            startMinutes = pStart
                            endMinutes = pEnd
                        },
                        label = { Text(label) },
                        shape = RoundedCornerShape(10.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TimeSlotTile(
                    label = "Bắt đầu",
                    timeText = QuietHoursSchedule.formatMinutes(startMinutes),
                    onClick = { pickingStart = true },
                    modifier = Modifier.weight(1f)
                )
                TimeSlotTile(
                    label = "Kết thúc",
                    timeText = QuietHoursSchedule.formatMinutes(endMinutes),
                    onClick = { pickingStart = false },
                    modifier = Modifier.weight(1f)
                )
            }

            Button(
                onClick = { onSave(startMinutes, endMinutes) },
                enabled = startMinutes != endMinutes,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(vertical = 14.dp)
            ) {
                Text("Lưu", fontWeight = FontWeight.SemiBold)
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    pickingStart?.let { isStart ->
        val current = if (isStart) startMinutes else endMinutes
        val pickerState = rememberTimePickerState(
            initialHour = current / 60,
            initialMinute = current % 60,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { pickingStart = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 360.dp),
            title = { Text(if (isStart) "Bắt đầu" else "Kết thúc") },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.Center
                ) {
                    TimePicker(state = pickerState)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val chosen = pickerState.hour * 60 + pickerState.minute
                        if (isStart) startMinutes = chosen else endMinutes = chosen
                        pickingStart = null
                    }
                ) {
                    Text("Chọn")
                }
            },
            dismissButton = {
                TextButton(onClick = { pickingStart = null }) { Text("Hủy") }
            }
        )
    }
}

@Composable
private fun TimeSlotTile(
    label: String,
    timeText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChimePickerBottomSheet(
    selectedSound: ChimeSound,
    customChimeName: String?,
    hasCustomChime: Boolean,
    onDismiss: () -> Unit,
    onSelectSound: (ChimeSound) -> Unit,
    onPreviewSound: (ChimeSound) -> Unit,
    onPickCustomFile: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Âm thanh chuông", style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = onDismiss) { Text("Xong") }
            }

            ChimeSound.builtIn.forEach { sound ->
                ChimeOptionRow(
                    label = sound.label,
                    selected = selectedSound == sound,
                    onClick = { onSelectSound(sound) },
                    onPreview = { onPreviewSound(sound) }
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            if (hasCustomChime) {
                ChimeOptionRow(
                    label = customChimeName ?: ChimeSound.CUSTOM.label,
                    selected = selectedSound == ChimeSound.CUSTOM,
                    onClick = { onSelectSound(ChimeSound.CUSTOM) },
                    onPreview = { onPreviewSound(ChimeSound.CUSTOM) }
                )
            }

            OutlinedButton(
                onClick = onPickCustomFile,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    if (hasCustomChime) "Đổi file âm thanh" else "Chọn file âm thanh (.mp3, .wav)"
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ChimeOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    onPreview: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Đang chọn",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }

            IconButton(onClick = onPreview) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = "Nghe thử",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun TemplateEditDialog(
    incomingInitial: String,
    outgoingInitial: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var incoming by remember { mutableStateOf(incomingInitial) }
    var outgoing by remember { mutableStateOf(outgoingInitial) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Mẫu câu đọc") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = incoming,
                    onValueChange = { incoming = it },
                    label = { Text("Tiền vào ({amount}, {bank})") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = outgoing,
                    onValueChange = { outgoing = it },
                    label = { Text("Tiền ra ({amount}, {bank})") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(incoming, outgoing) },
                enabled = incoming.isNotBlank() && outgoing.isNotBlank()
            ) {
                Text("Lưu")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Hủy") }
        }
    )
}

@Composable
private fun ExcludeKeywordsDialog(
    initialKeywords: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var keywords by remember { mutableStateOf(initialKeywords) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Từ khóa bỏ qua") },
        text = {
            OutlinedTextField(
                value = keywords,
                onValueChange = { keywords = it },
                label = { Text("Cách nhau bằng dấu phẩy") },
                placeholder = { Text("quảng cáo, khuyến mãi, voucher") },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = { onSave(keywords) }) { Text("Lưu") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Hủy") }
        }
    )
}
