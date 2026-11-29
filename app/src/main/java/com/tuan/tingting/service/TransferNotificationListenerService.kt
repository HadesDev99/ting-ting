package com.tuan.tingting.service

import android.app.Notification
import android.content.Context
import android.os.PowerManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import com.tuan.tingting.TingTingApp
import com.tuan.tingting.data.local.TransactionEntity
import com.tuan.tingting.data.preferences.AppSettings
import com.tuan.tingting.parser.AppNotificationRule
import com.tuan.tingting.parser.VietnameseNumberReader
import com.tuan.tingting.parser.parseKeywordCsv
import com.tuan.tingting.speech.ChimeSound
import com.tuan.tingting.speech.SpeechRequest
import com.tuan.tingting.util.QuietHoursSchedule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TransferNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var settingsState: StateFlow<AppSettings?>? = null
    private var rulesState: StateFlow<Map<String, AppNotificationRule>?>? = null

    override fun onCreate() {
        super.onCreate()
        val container = (application as TingTingApp).container
        settingsState = container.settingsRepository.settingsFlow.stateIn(
            scope = serviceScope,
            started = SharingStarted.Eagerly,
            initialValue = null
        )
        rulesState = container.appRuleRepository.observeRulesByPackage().stateIn(
            scope = serviceScope,
            started = SharingStarted.Eagerly,
            initialValue = null
        )
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isServiceConnected.value = true
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        _isServiceConnected.value = false
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val statusBarNotification = sbn ?: return
        val pkg = statusBarNotification.packageName ?: return
        if (pkg == applicationContext.packageName) return

        val notification = statusBarNotification.notification ?: return
        if (statusBarNotification.isOngoing) return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = notification.extras ?: return
        val baseTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val baseText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val baseBigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        val textLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)

        val messagingStyle = try {
            NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification)
        } catch (_: Exception) {
            null
        }
        val latestMessage = messagingStyle?.messages?.lastOrNull()
        val effectiveTitle = latestMessage?.person?.name?.toString()?.takeIf { it.isNotBlank() }
            ?: baseTitle
        val effectiveText = latestMessage?.text?.toString()?.takeIf { it.isNotBlank() }
            ?: baseText
        val effectiveBigText = when {
            latestMessage?.text != null -> latestMessage.text.toString()
            !baseBigText.isNullOrBlank() -> baseBigText
            !textLines.isNullOrEmpty() -> textLines.lastOrNull()?.toString()
            else -> null
        }

        val receivedAtMillis = System.currentTimeMillis()
        val container = (application as TingTingApp).container
        val wakeLock = try {
            val powerManager = applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
            powerManager?.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "TingTing:NotifIngest"
            )?.apply {
                setReferenceCounted(false)
                acquire(10_000L)
            }
        } catch (_: Exception) {
            null
        }

        serviceScope.launch {
            try {
                val settings = settingsState?.value ?: container.settingsRepository.settingsFlow.first()
                if (!settings.isEnabled) return@launch

                val rulesMap = rulesState?.value ?: container.appRuleRepository.observeRulesByPackage().first()
                val rule = rulesMap[pkg] ?: return@launch
                if (!rule.isEnabled) return@launch

                val parsed = container.parserEngine.parseWithRule(
                    rule = rule,
                    title = effectiveTitle,
                    text = effectiveText,
                    bigText = effectiveBigText,
                    blockOtp = settings.blockOtp,
                    globalExcludeKeywords = parseKeywordCsv(settings.globalExcludeKeywords)
                ) ?: return@launch

                val normalizedKeyText = "${parsed.title}\n${parsed.rawText}"
                if (container.deduplicator.isDuplicate(pkg, parsed.amountVnd, normalizedKeyText)) {
                    return@launch
                }

                val spokenText = VietnameseNumberReader.formatNotificationSpeech(
                    parsed = parsed,
                    incomingTemplate = settings.speechTemplate,
                    outgoingTemplate = settings.outgoingTemplate,
                    readContent = settings.readNote && rule.readContent
                )

                val entity = TransactionEntity(
                    bankCode = parsed.bankCode,
                    bankName = parsed.appName,
                    packageName = parsed.packageName,
                    amountVnd = parsed.amountVnd,
                    note = parsed.note,
                    rawText = parsed.rawText,
                    spokenText = spokenText,
                    timestampMillis = receivedAtMillis,
                    isTest = false,
                    eventType = parsed.eventType.code
                )

                container.transactionRepository.insert(entity)

                val inQuietHours = QuietHoursSchedule.isWithinQuietHours(
                    enabled = settings.quietHoursEnabled,
                    startMinutes = settings.quietStartMinutes,
                    endMinutes = settings.quietEndMinutes,
                    nowMinutes = QuietHoursSchedule.currentMinuteOfDay()
                )
                if (!inQuietHours) {
                    container.speechQueueManager.enqueue(
                        SpeechRequest(
                            text = spokenText,
                            playChime = settings.playChime && rule.playChime,
                            speechRate = settings.speechRate,
                            autoBoostVolume = settings.autoBoostVolume,
                            targetVolumePercent = settings.targetVolumePercent,
                            deferDuringCall = settings.pauseDuringCalls,
                            initialDelayMs = 350L,
                            chimeSound = ChimeSound.fromCode(settings.chimeSoundCode),
                            customChimePath = settings.customChimePath,
                            createdAtMillis = receivedAtMillis
                        )
                    )
                }
            } finally {
                try {
                    if (wakeLock?.isHeld == true) wakeLock.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    override fun onDestroy() {
        _isServiceConnected.value = false
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private val _isServiceConnected = MutableStateFlow(false)
        val isServiceConnected: StateFlow<Boolean> = _isServiceConnected.asStateFlow()
    }
}
