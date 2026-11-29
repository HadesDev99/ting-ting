package com.tuan.tingting.ui

import android.app.Application
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tuan.tingting.TingTingApp
import com.tuan.tingting.data.TransactionRepository
import com.tuan.tingting.data.local.TransactionEntity
import com.tuan.tingting.data.preferences.AppSettings
import com.tuan.tingting.parser.AppNotificationRule
import com.tuan.tingting.parser.BankProfile
import com.tuan.tingting.parser.KnownBanks
import com.tuan.tingting.parser.NotificationEventType
import com.tuan.tingting.parser.NotificationMode
import com.tuan.tingting.parser.ParsedNotification
import com.tuan.tingting.parser.VietnameseNumberReader
import com.tuan.tingting.parser.parseKeywordCsv
import com.tuan.tingting.service.TransferNotificationListenerService
import com.tuan.tingting.speech.ChimeSound
import com.tuan.tingting.speech.SpeechRequest
import com.tuan.tingting.speech.TtsStatus
import com.tuan.tingting.util.InstalledAppInfo
import com.tuan.tingting.util.PermissionUtils
import com.tuan.tingting.util.QuietHoursSchedule
import com.tuan.tingting.util.ReportFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class HistoryFilter(val label: String) {
    TODAY("Hôm nay"),
    YESTERDAY("Hôm qua"),
    LAST_7_DAYS("7 ngày"),
    ALL("Tất cả")
}

enum class HistoryTypeFilter(val label: String, val eventType: NotificationEventType?) {
    ALL("Tất cả", null),
    INCOMING("Tiền vào", NotificationEventType.INCOMING),
    OUTGOING("Tiền ra", NotificationEventType.OUTGOING),
    GENERAL("Thông báo", NotificationEventType.GENERAL)
}

data class ParserPreviewResult(
    val parsed: ParsedNotification? = null,
    val spokenText: String? = null,
    val skipReason: String? = null,
    val playChime: Boolean = true
)

data class SystemStatus(
    val notificationListenerGranted: Boolean = false,
    val listenerServiceConnected: Boolean = false,
    val postNotificationsGranted: Boolean = true,
    val batteryOptimizationIgnored: Boolean = false,
    val ttsStatus: TtsStatus = TtsStatus.INITIALIZING
) {
    val allPermissionsReady: Boolean
        get() = notificationListenerGranted &&
            postNotificationsGranted &&
            batteryOptimizationIgnored &&
            ttsStatus == TtsStatus.READY_VIETNAMESE
}

data class RuleDisplayItem(
    val key: String,
    val appName: String,
    val subtitle: String,
    val packageNames: List<String>,
    val bankProfile: BankProfile?,
    val rule: AppNotificationRule,
    val isInstalled: Boolean
)

data class DashboardUiState(
    val settings: AppSettings = AppSettings(),
    val settingsLoaded: Boolean = false,
    val status: SystemStatus = SystemStatus(),
    val todayTotalVnd: Long = 0L,
    val todayCount: Int = 0,
    val recentTransactions: List<TransactionEntity> = emptyList(),
    val selectedAppNames: List<String> = emptyList(),
    val isQuietHoursActive: Boolean = false
)

data class HistoryUiState(
    val filter: HistoryFilter = HistoryFilter.TODAY,
    val typeFilter: HistoryTypeFilter = HistoryTypeFilter.ALL,
    val query: String = "",
    val transactions: List<TransactionEntity> = emptyList(),
    val filteredTotalVnd: Long = 0L,
    val filteredCount: Int = 0,
    val filteredOutgoingTotalVnd: Long = 0L,
    val filteredOutgoingCount: Int = 0
)

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val status: SystemStatus = SystemStatus(),
    val ruleItems: List<RuleDisplayItem> = emptyList(),
    val availableAppsToAdd: List<InstalledAppInfo> = emptyList()
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as TingTingApp
    private val container = app.container
    private val settingsRepo = container.settingsRepository
    private val transactionRepo = container.transactionRepository
    private val ruleRepo = container.appRuleRepository
    private val speechManager = container.speechQueueManager

    private val installedKnownPackagesState = MutableStateFlow<Set<String>>(emptySet())
    private val installedUserAppsState = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    private val permissionsState = MutableStateFlow(readPermissionsSnapshot())
    private val historyFilterState = MutableStateFlow(HistoryFilter.TODAY)
    private val historyTypeFilterState = MutableStateFlow(HistoryTypeFilter.ALL)
    private val historyQueryState = MutableStateFlow("")
    private val _userMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val userMessages: SharedFlow<String> = _userMessages.asSharedFlow()

    private val systemStatusFlow: StateFlow<SystemStatus> = combine(
        permissionsState,
        TransferNotificationListenerService.isServiceConnected,
        speechManager.ttsStatus
    ) { perms, connected, tts ->
        perms.copy(
            listenerServiceConnected = connected,
            ttsStatus = tts
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SystemStatus())

    private val selectedAppsFlow = ruleRepo.observeRulesByPackage().map { rulesMap ->
        rulesMap.values
            .filter { it.isEnabled }
            .map { it.appName }
            .distinct()
            .sorted()
    }

    private val minuteOfDayFlow = flow {
        while (true) {
            val cal = Calendar.getInstance()
            emit(QuietHoursSchedule.currentMinuteOfDay(cal))
            val msIntoMinute = cal.get(Calendar.SECOND) * 1000L + cal.get(Calendar.MILLISECOND)
            delay((60_000L - msIntoMinute).coerceAtLeast(1_000L))
        }
    }.distinctUntilChanged()

    private val settingsAndQuietFlow = combine(
        settingsRepo.settingsFlow,
        minuteOfDayFlow
    ) { settings, nowMin ->
        val quiet = QuietHoursSchedule.isWithinQuietHours(
            enabled = settings.quietHoursEnabled,
            startMinutes = settings.quietStartMinutes,
            endMinutes = settings.quietEndMinutes,
            nowMinutes = nowMin
        )
        settings to quiet
    }

    private val todaySummaryFlow = combine(
        transactionRepo.observeTodayTotal(),
        transactionRepo.observeTodayCount()
    ) { total, count -> total to count }

    val dashboardUiState: StateFlow<DashboardUiState> = combine(
        settingsAndQuietFlow,
        systemStatusFlow,
        todaySummaryFlow,
        transactionRepo.observeRecent(limit = 10),
        selectedAppsFlow
    ) { (settings, isQuiet), status, (total, count), recent, selectedApps ->
        DashboardUiState(
            settings = settings,
            settingsLoaded = true,
            status = status,
            todayTotalVnd = total,
            todayCount = count,
            recentTransactions = recent,
            selectedAppNames = selectedApps,
            isQuietHoursActive = isQuiet
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardUiState())

    val historyUiState: StateFlow<HistoryUiState> = combine(
        transactionRepo.observeAll(),
        historyFilterState,
        historyTypeFilterState,
        historyQueryState,
        transactionRepo.observeTodayStartMillis()
    ) { all, filter, typeFilter, query, todayStart ->
        val filteredByDate = filterByDate(all, filter, todayStart)
        val filteredByType = if (typeFilter.eventType == null) {
            filteredByDate
        } else {
            filteredByDate.filter { it.eventType == typeFilter.eventType.code }
        }
        val trimmedQuery = query.trim().lowercase()
        val filtered = if (trimmedQuery.isEmpty()) {
            filteredByType
        } else {
            filteredByType.filter { tx ->
                tx.bankName.lowercase().contains(trimmedQuery) ||
                    tx.amountVnd.toString().contains(trimmedQuery) ||
                    (tx.note?.lowercase()?.contains(trimmedQuery) == true)
            }
        }
        val realIncoming = filtered.filter {
            !it.isTest && it.eventType == NotificationEventType.INCOMING.code
        }
        val realOutgoing = filtered.filter {
            !it.isTest && it.eventType == NotificationEventType.OUTGOING.code
        }
        HistoryUiState(
            filter = filter,
            typeFilter = typeFilter,
            query = query,
            transactions = filtered,
            filteredTotalVnd = realIncoming.sumOf { it.amountVnd },
            filteredCount = realIncoming.size,
            filteredOutgoingTotalVnd = realOutgoing.sumOf { it.amountVnd },
            filteredOutgoingCount = realOutgoing.size
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HistoryUiState())

    val settingsUiState: StateFlow<SettingsUiState> = combine(
        settingsRepo.settingsFlow,
        systemStatusFlow,
        ruleRepo.observeRulesByPackage(),
        installedKnownPackagesState,
        installedUserAppsState
    ) { settings, status, rulesMap, installedKnown, installedApps ->
        val launchableMap = installedApps.associateBy { it.packageName }

        val bankItems = KnownBanks.all.map { profile ->
            val defaultRule = AppNotificationRule(
                packageName = profile.primaryPackage,
                appName = profile.displayName,
                isEnabled = profile.enabledByDefault
            )
            val rule = profile.packageNames.firstNotNullOfOrNull { pkg ->
                rulesMap[pkg]?.takeIf { it.isEnabled }
            } ?: profile.packageNames.firstNotNullOfOrNull { rulesMap[it] } ?: defaultRule
            val isInstalled = profile.packageNames.any { it in installedKnown || it in launchableMap }
            RuleDisplayItem(
                key = profile.code,
                appName = profile.displayName,
                subtitle = profile.category.label,
                packageNames = profile.packageNames,
                bankProfile = profile,
                rule = rule,
                isInstalled = isInstalled
            )
        }

        val customItems = rulesMap.values
            .filter { it.isCustomApp }
            .map { rule ->
                RuleDisplayItem(
                    key = rule.packageName,
                    appName = rule.appName,
                    subtitle = "Ứng dụng tùy chỉnh",
                    packageNames = listOf(rule.packageName),
                    bankProfile = null,
                    rule = rule,
                    isInstalled = rule.packageName in launchableMap
                )
            }

        val allItems = (customItems + bankItems).sortedWith(
            compareByDescending<RuleDisplayItem> { it.rule.isEnabled }
                .thenByDescending { it.rule.isCustomApp }
                .thenByDescending { it.isInstalled }
                .thenBy { it.bankProfile?.category?.ordinal ?: -1 }
                .thenBy { it.appName.lowercase() }
        )

        val existingPackages = rulesMap.keys
        val availableAppsToAdd = installedApps.filter { it.packageName !in existingPackages }

        SettingsUiState(
            settings = settings,
            status = status,
            ruleItems = allItems,
            availableAppsToAdd = availableAppsToAdd
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsUiState())

    init {
        refreshSystemStatus()
    }

    fun refreshSystemStatus() {
        permissionsState.value = readPermissionsSnapshot()
        viewModelScope.launch {
            val (knownInstalled, launchableApps) = withContext(Dispatchers.IO) {
                val known = KnownBanks.all
                    .flatMap { it.packageNames }
                    .filter { PermissionUtils.isPackageInstalled(app, it) }
                    .toSet()
                val launchable = PermissionUtils.getLaunchableInstalledApps(app)
                known to launchable
            }
            installedKnownPackagesState.value = knownInstalled
            installedUserAppsState.value = launchableApps
        }
    }

    fun toggleEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setEnabled(enabled) }
    }

    fun runTestAnnouncement(
        amountVnd: Long = 150_000L,
        note: String? = "Thanh toan quay 1",
        saveToHistory: Boolean = false
    ) {
        val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }
        viewModelScope.launch {
            val current = settingsRepo.settingsFlow.first()
            val spokenText = VietnameseNumberReader.formatSpeechText(
                template = current.speechTemplate,
                amountVnd = amountVnd,
                note = cleanNote,
                readNote = current.readNote,
                bankName = "Ngân hàng mẫu"
            )
            if (saveToHistory) {
                transactionRepo.insert(
                    TransactionEntity(
                        bankCode = "TEST",
                        bankName = "Đọc thử loa",
                        packageName = app.packageName,
                        amountVnd = amountVnd,
                        note = cleanNote,
                        rawText = "Thông báo giả lập đọc thử $amountVnd VND",
                        spokenText = spokenText,
                        timestampMillis = System.currentTimeMillis(),
                        isTest = true,
                        eventType = NotificationEventType.INCOMING.code
                    )
                )
            }
            speechManager.enqueue(
                SpeechRequest(
                    text = spokenText,
                    playChime = current.playChime,
                    speechRate = current.speechRate,
                    autoBoostVolume = current.autoBoostVolume,
                    targetVolumePercent = current.targetVolumePercent,
                    deferDuringCall = false,
                    chimeSound = ChimeSound.fromCode(current.chimeSoundCode),
                    customChimePath = current.customChimePath
                )
            )
        }
    }

    fun replayTransaction(transaction: TransactionEntity) {
        viewModelScope.launch {
            val current = settingsRepo.settingsFlow.first()
            val eventType = NotificationEventType.fromCode(transaction.eventType)
            val spokenText = if (eventType == NotificationEventType.GENERAL && transaction.spokenText.isNotBlank()) {
                transaction.spokenText
            } else {
                VietnameseNumberReader.formatNotificationSpeech(
                    parsed = ParsedNotification(
                        eventType = eventType,
                        bankCode = transaction.bankCode,
                        appName = transaction.bankName,
                        packageName = transaction.packageName,
                        amountVnd = transaction.amountVnd,
                        title = transaction.bankName,
                        note = transaction.note,
                        rawText = transaction.rawText
                    ),
                    incomingTemplate = current.speechTemplate,
                    outgoingTemplate = current.outgoingTemplate,
                    readContent = current.readNote
                )
            }
            speechManager.enqueue(
                SpeechRequest(
                    text = spokenText,
                    playChime = current.playChime,
                    speechRate = current.speechRate,
                    autoBoostVolume = current.autoBoostVolume,
                    targetVolumePercent = current.targetVolumePercent,
                    deferDuringCall = false,
                    chimeSound = ChimeSound.fromCode(current.chimeSoundCode),
                    customChimePath = current.customChimePath
                )
            )
        }
    }

    fun deleteTransaction(id: Long) {
        viewModelScope.launch { transactionRepo.deleteById(id) }
    }

    fun clearAllTransactions() {
        viewModelScope.launch { transactionRepo.clearAll() }
    }

    fun setHistoryFilter(filter: HistoryFilter) {
        historyFilterState.value = filter
    }

    fun setHistoryTypeFilter(typeFilter: HistoryTypeFilter) {
        historyTypeFilterState.value = typeFilter
    }

    fun setHistoryQuery(query: String) {
        historyQueryState.value = query
    }

    fun buildShareSummaryText(): String {
        val state = historyUiState.value
        val periodLabel = if (state.typeFilter == HistoryTypeFilter.ALL) {
            state.filter.label
        } else {
            "${state.filter.label} • ${state.typeFilter.label}"
        }
        return ReportFormatter.buildShiftSummaryText(periodLabel, state.transactions)
    }

    suspend fun exportFilteredCsvFile(): File = withContext(Dispatchers.IO) {
        val state = historyUiState.value
        val exportDir = File(app.cacheDir, "exports").apply { mkdirs() }
        exportDir.listFiles()?.forEach { oldFile ->
            if (oldFile.isFile && oldFile.name.endsWith(".csv")) {
                oldFile.delete()
            }
        }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val outFile = File(exportDir, "tingting-$stamp.csv")
        outFile.writeText(ReportFormatter.buildCsv(state.transactions), Charsets.UTF_8)
        outFile
    }

    fun previewRawNotificationText(
        rawText: String,
        selectedRule: AppNotificationRule? = null
    ): ParserPreviewResult {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) {
            return ParserPreviewResult(skipReason = "Dán nội dung thông báo để kiểm tra")
        }
        val current = dashboardUiState.value.settings
        val effectiveRule = selectedRule?.copy(isEnabled = true) ?: AppNotificationRule(
            packageName = "com.tuan.tingting.tester",
            appName = "Ngân hàng mẫu",
            isEnabled = true,
            mode = NotificationMode.INCOMING_AND_OUTGOING,
            readContent = current.readNote
        )
        val title = if (selectedRule != null) effectiveRule.appName else "Thông báo ngân hàng"
        val parsed = container.parserEngine.parseWithRule(
            rule = effectiveRule,
            title = title,
            text = trimmed,
            bigText = null,
            blockOtp = current.blockOtp,
            globalExcludeKeywords = parseKeywordCsv(current.globalExcludeKeywords)
        ) ?: return ParserPreviewResult(
            skipReason = buildString {
                append("Bỏ qua (không khớp chế độ \"")
                append(effectiveRule.mode.label)
                append('"')
                if (current.blockOtp) append(", OTP")
                append(" hoặc từ khóa loại trừ)")
            }
        )
        val spoken = VietnameseNumberReader.formatNotificationSpeech(
            parsed = parsed,
            incomingTemplate = current.speechTemplate,
            outgoingTemplate = current.outgoingTemplate,
            readContent = current.readNote && effectiveRule.readContent
        )
        return ParserPreviewResult(
            parsed = parsed,
            spokenText = spoken,
            playChime = current.playChime && effectiveRule.playChime
        )
    }

    fun speakCustomPreview(spokenText: String, playChimeOverride: Boolean? = null) {
        val clean = spokenText.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val current = settingsRepo.settingsFlow.first()
            speechManager.enqueue(
                SpeechRequest(
                    text = clean,
                    playChime = playChimeOverride ?: current.playChime,
                    speechRate = current.speechRate,
                    autoBoostVolume = current.autoBoostVolume,
                    targetVolumePercent = current.targetVolumePercent,
                    deferDuringCall = false,
                    chimeSound = ChimeSound.fromCode(current.chimeSoundCode),
                    customChimePath = current.customChimePath
                )
            )
        }
    }

    fun toggleRuleItem(item: RuleDisplayItem, enabled: Boolean) {
        viewModelScope.launch {
            if (item.bankProfile != null) {
                ruleRepo.saveBankProfileEnabled(item.bankProfile, enabled)
            } else {
                ruleRepo.toggleRuleEnabled(item.rule, enabled)
            }
        }
    }

    fun saveRuleConfig(
        item: RuleDisplayItem,
        isEnabled: Boolean,
        mode: NotificationMode,
        includeCsv: String,
        excludeCsv: String,
        playChime: Boolean,
        readContent: Boolean
    ) {
        viewModelScope.launch {
            if (item.bankProfile != null) {
                ruleRepo.saveBankProfileRule(
                    profile = item.bankProfile,
                    isEnabled = isEnabled,
                    mode = mode,
                    includeCsv = includeCsv,
                    excludeCsv = excludeCsv,
                    playChime = playChime,
                    readContent = readContent
                )
            } else {
                ruleRepo.saveRule(
                    item.rule.copy(
                        isEnabled = isEnabled,
                        mode = mode,
                        includeKeywords = parseKeywordCsv(includeCsv),
                        excludeKeywords = parseKeywordCsv(excludeCsv),
                        playChime = playChime,
                        readContent = readContent
                    )
                )
            }
        }
    }

    fun addCustomAppRule(
        installedApp: InstalledAppInfo,
        isEnabled: Boolean,
        mode: NotificationMode,
        includeCsv: String,
        excludeCsv: String,
        playChime: Boolean,
        readContent: Boolean
    ) {
        viewModelScope.launch {
            ruleRepo.saveRule(
                AppNotificationRule(
                    packageName = installedApp.packageName,
                    appName = installedApp.appName,
                    isEnabled = isEnabled,
                    mode = mode,
                    includeKeywords = parseKeywordCsv(includeCsv),
                    excludeKeywords = parseKeywordCsv(excludeCsv),
                    playChime = playChime,
                    readContent = readContent,
                    isCustomApp = true
                )
            )
        }
    }

    fun deleteCustomAppRule(packageName: String) {
        viewModelScope.launch { ruleRepo.deleteCustomRule(packageName) }
    }

    fun enableAllInstalledBanks() {
        val installed = installedKnownPackagesState.value
        if (installed.isEmpty()) return
        viewModelScope.launch {
            ruleRepo.enablePackages(installed)
        }
    }

    fun disableAllApps() {
        viewModelScope.launch {
            ruleRepo.disableAll()
        }
    }

    fun setPlayChime(play: Boolean) {
        viewModelScope.launch { settingsRepo.setPlayChime(play) }
    }

    fun selectChimeSound(sound: ChimeSound) {
        viewModelScope.launch {
            val current = settingsRepo.settingsFlow.first()
            settingsRepo.setChimeSound(sound)
            speechManager.previewChime(sound, current.customChimePath)
        }
    }

    fun previewChimeSound(sound: ChimeSound) {
        viewModelScope.launch {
            val current = settingsRepo.settingsFlow.first()
            speechManager.previewChime(sound, current.customChimePath)
        }
    }

    fun importCustomChime(uri: Uri) {
        viewModelScope.launch {
            val copied = withContext(Dispatchers.IO) {
                copyAudioUriToAppStorage(uri)
            } ?: return@launch
            val (path, displayName) = copied
            settingsRepo.setCustomChime(path, displayName)
            speechManager.previewChime(ChimeSound.CUSTOM, path)
            _userMessages.tryEmit("Đã chọn chuông: $displayName")
        }
    }

    private fun copyAudioUriToAppStorage(uri: Uri): Pair<String, String>? {
        val resolver = app.contentResolver
        val chimesDir = app.filesDir.apply { mkdirs() }
        var tempFile: File? = null
        return try {
            val displayName = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else {
                        null
                    }
                }
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: "Âm thanh riêng"

            val candidateFile = File.createTempFile("custom_chime_", ".tmp", chimesDir)
            tempFile = candidateFile

            val totalBytes = resolver.openInputStream(uri)?.use { input ->
                candidateFile.outputStream().use { output ->
                    val buffer = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_CUSTOM_CHIME_BYTES) {
                            return@use -2L
                        }
                        output.write(buffer, 0, read)
                    }
                    total
                }
            } ?: run {
                candidateFile.delete()
                _userMessages.tryEmit("Không thể đọc file âm thanh này")
                return null
            }

            if (totalBytes == -2L) {
                candidateFile.delete()
                _userMessages.tryEmit("File âm thanh vượt quá 5 MB")
                return null
            }
            if (totalBytes <= 0L) {
                candidateFile.delete()
                _userMessages.tryEmit("Không thể đọc file âm thanh này")
                return null
            }

            if (!validateAudioFile(candidateFile)) {
                candidateFile.delete()
                _userMessages.tryEmit("File âm thanh không hợp lệ hoặc bị lỗi")
                return null
            }

            val destFile = File(chimesDir, "custom_chime_audio")
            val backupFile = File(chimesDir, "custom_chime_audio.bak")
            if (backupFile.exists()) backupFile.delete()

            val hadExisting = destFile.exists()
            if (hadExisting && !destFile.renameTo(backupFile)) {
                destFile.copyTo(backupFile, overwrite = true)
                destFile.delete()
            }

            try {
                if (!candidateFile.renameTo(destFile)) {
                    candidateFile.copyTo(destFile, overwrite = true)
                    candidateFile.delete()
                }
                backupFile.delete()
            } catch (e: Exception) {
                candidateFile.delete()
                if (backupFile.exists() && !destFile.exists()) {
                    if (!backupFile.renameTo(destFile)) {
                        runCatching { backupFile.copyTo(destFile, overwrite = true) }
                        backupFile.delete()
                    }
                }
                throw e
            }

            destFile.absolutePath to displayName
        } catch (_: Exception) {
            tempFile?.delete()
            _userMessages.tryEmit("Không thể đọc file âm thanh này")
            null
        }
    }

    private fun validateAudioFile(file: File): Boolean {
        val player = MediaPlayer()
        return try {
            player.setDataSource(file.absolutePath)
            player.prepare()
            true
        } catch (_: Exception) {
            false
        } finally {
            try {
                player.release()
            } catch (_: Exception) {
            }
        }
    }

    private companion object {
        const val MAX_CUSTOM_CHIME_BYTES = 5L * 1024L * 1024L
    }

    fun setReadNote(read: Boolean) {
        viewModelScope.launch { settingsRepo.setReadNote(read) }
    }

    fun setSpeechRate(rate: Float) {
        viewModelScope.launch { settingsRepo.setSpeechRate(rate) }
    }

    fun setAutoBoostVolume(boost: Boolean) {
        viewModelScope.launch { settingsRepo.setAutoBoostVolume(boost) }
    }

    fun setTargetVolumePercent(percent: Int) {
        viewModelScope.launch { settingsRepo.setTargetVolumePercent(percent) }
    }

    fun setSpeechTemplate(template: String) {
        viewModelScope.launch { settingsRepo.setSpeechTemplate(template) }
    }

    fun setOutgoingTemplate(template: String) {
        viewModelScope.launch { settingsRepo.setOutgoingTemplate(template) }
    }

    fun setBlockOtp(blockOtp: Boolean) {
        viewModelScope.launch { settingsRepo.setBlockOtp(blockOtp) }
    }

    fun setPauseDuringCalls(pause: Boolean) {
        viewModelScope.launch { settingsRepo.setPauseDuringCalls(pause) }
    }

    fun setQuietHoursEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setQuietHoursEnabled(enabled) }
    }

    fun setQuietHoursRange(startMinutes: Int, endMinutes: Int) {
        viewModelScope.launch { settingsRepo.setQuietHoursRange(startMinutes, endMinutes) }
    }

    fun setGlobalExcludeKeywords(keywords: String) {
        viewModelScope.launch { settingsRepo.setGlobalExcludeKeywords(keywords) }
    }

    fun setKeepForegroundService(keep: Boolean) {
        viewModelScope.launch { settingsRepo.setKeepForegroundService(keep) }
    }

    fun reinitializeTts() {
        speechManager.reinitializeTts()
    }

    private fun readPermissionsSnapshot(): SystemStatus {
        return SystemStatus(
            notificationListenerGranted = PermissionUtils.isNotificationListenerEnabled(app),
            listenerServiceConnected = TransferNotificationListenerService.isServiceConnected.value,
            postNotificationsGranted = PermissionUtils.isPostNotificationGranted(app),
            batteryOptimizationIgnored = PermissionUtils.isBatteryOptimizationIgnored(app),
            ttsStatus = speechManager.ttsStatus.value
        )
    }

    private fun filterByDate(
        items: List<TransactionEntity>,
        filter: HistoryFilter,
        todayStartMillis: Long
    ): List<TransactionEntity> {
        return when (filter) {
            HistoryFilter.TODAY -> items.filter { it.timestampMillis >= todayStartMillis }
            HistoryFilter.YESTERDAY -> {
                val yesterdayStart = Calendar.getInstance().apply {
                    timeInMillis = todayStartMillis
                    add(Calendar.DAY_OF_YEAR, -1)
                }.timeInMillis
                items.filter { it.timestampMillis in yesterdayStart until todayStartMillis }
            }
            HistoryFilter.LAST_7_DAYS -> {
                val start7Days = Calendar.getInstance().apply {
                    timeInMillis = todayStartMillis
                    add(Calendar.DAY_OF_YEAR, -6)
                }.timeInMillis
                items.filter { it.timestampMillis >= start7Days }
            }
            HistoryFilter.ALL -> items
        }
    }
}
