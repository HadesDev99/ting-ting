package com.tuan.tingting.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.tuan.tingting.MainActivity
import com.tuan.tingting.R
import com.tuan.tingting.TingTingApp
import com.tuan.tingting.data.preferences.AppSettings
import com.tuan.tingting.util.CurrencyFormatter
import com.tuan.tingting.util.PermissionUtils
import com.tuan.tingting.util.QuietHoursSchedule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import java.util.Calendar

class MonitorForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observerJob: Job? = null

    @Volatile
    private var lastSnapshot: Triple<Long, Int, AppSettings>? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createChannel(this)
        val snapshot = lastSnapshot
        val initialNotification = buildNotification(
            todayTotal = snapshot?.first ?: 0L,
            todayCount = snapshot?.second ?: 0,
            settings = snapshot?.third ?: AppSettings()
        )
        startForegroundCompat(initialNotification)

        val container = (application as TingTingApp).container

        if (intent?.action == ACTION_TOGGLE_ENABLED) {
            serviceScope.launch(Dispatchers.IO) {
                val current = container.settingsRepository.settingsFlow.first()
                container.settingsRepository.setEnabled(!current.isEnabled)
            }
        }

        if (observerJob == null) {
            val minuteTickerFlow = flow {
                while (true) {
                    val cal = Calendar.getInstance()
                    emit(QuietHoursSchedule.currentMinuteOfDay(cal))
                    val msIntoMin = cal.get(Calendar.SECOND) * 1000L + cal.get(Calendar.MILLISECOND)
                    delay((60_000L - msIntoMin).coerceAtLeast(1_000L))
                }
            }.distinctUntilChanged()

            observerJob = serviceScope.launch {
                combine(
                    container.transactionRepository.observeTodayTotal(),
                    container.transactionRepository.observeTodayCount(),
                    container.settingsRepository.settingsFlow,
                    minuteTickerFlow
                ) { total, count, settings, _ ->
                    Triple(total, count, settings)
                }.collect { snap ->
                    lastSnapshot = snap
                    val (total, count, settings) = snap
                    updateNotification(total, count, settings)
                }
            }
        }
        return START_STICKY
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(todayTotal: Long, todayCount: Int, settings: AppSettings) {
        if (!PermissionUtils.isPostNotificationGranted(this)) return
        try {
            val manager = getSystemService(NotificationManager::class.java)
            manager.notify(NOTIFICATION_ID, buildNotification(todayTotal, todayCount, settings))
        } catch (_: SecurityException) {
        }
    }

    private fun buildNotification(
        todayTotal: Long,
        todayCount: Int,
        settings: AppSettings
    ): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleIntent = Intent(this, MonitorForegroundService::class.java).apply {
            action = ACTION_TOGGLE_ENABLED
        }
        val togglePendingIntent = PendingIntent.getService(
            this,
            1,
            toggleIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val isInQuietHours = QuietHoursSchedule.isWithinQuietHours(
            enabled = settings.quietHoursEnabled,
            startMinutes = settings.quietStartMinutes,
            endMinutes = settings.quietEndMinutes,
            nowMinutes = QuietHoursSchedule.currentMinuteOfDay()
        )

        val title = when {
            !settings.isEnabled -> "Đã tạm tắt loa báo tiền"
            isInQuietHours -> {
                val startStr = QuietHoursSchedule.formatMinutes(settings.quietStartMinutes)
                val endStr = QuietHoursSchedule.formatMinutes(settings.quietEndMinutes)
                "Đang im lặng ($startStr–$endStr)"
            }
            else -> "Đang nghe chuyển khoản"
        }
        val actionLabel = if (settings.isEnabled) "Tạm tắt" else "Bật lại"

        val formattedTotal = CurrencyFormatter.formatVnd(todayTotal)
        val contentText = "Hôm nay: $formattedTotal ($todayCount giao dịch)"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(contentText)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingIntent)
            .addAction(0, actionLabel, togglePendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    override fun onDestroy() {
        observerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "tingting_monitor_channel"
        const val ACTION_TOGGLE_ENABLED = "com.tuan.tingting.action.TOGGLE_ENABLED"
        private const val NOTIFICATION_ID = 1001

        fun createChannel(context: Context) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing != null) return

            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.monitor_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.monitor_channel_description)
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
            }
            manager.createNotificationChannel(channel)
        }

        fun start(context: Context) {
            val intent = Intent(context, MonitorForegroundService::class.java)
            try {
                context.startForegroundService(intent)
            } catch (_: Exception) {
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, MonitorForegroundService::class.java)
            context.stopService(intent)
        }
    }
}
