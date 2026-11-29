package com.tuan.tingting.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tuan.tingting.data.local.TransactionEntity
import com.tuan.tingting.speech.TtsStatus
import com.tuan.tingting.ui.DashboardUiState
import com.tuan.tingting.ui.components.TransactionDetailSheet
import com.tuan.tingting.ui.components.TransactionRow
import com.tuan.tingting.ui.theme.BrandBlue
import com.tuan.tingting.ui.theme.BrandBlueLight
import com.tuan.tingting.ui.theme.HeroObsidianEnd
import com.tuan.tingting.ui.theme.HeroObsidianStart
import com.tuan.tingting.ui.theme.HeroPausedEnd
import com.tuan.tingting.ui.theme.HeroPausedStart
import com.tuan.tingting.ui.theme.TingTingBadgeColors
import com.tuan.tingting.util.CurrencyFormatter
import com.tuan.tingting.util.QuietHoursSchedule

@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    onToggleEnabled: (Boolean) -> Unit,
    onRequestNotificationListener: () -> Unit,
    onRequestPostNotification: () -> Unit,
    onRequestBatteryIgnore: () -> Unit,
    onOpenTtsSettings: () -> Unit,
    onReplayTransaction: (TransactionEntity) -> Unit,
    onOpenHistoryTab: () -> Unit,
    onOpenSettingsTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTransaction by remember { mutableStateOf<TransactionEntity?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroRevenueCard(
                isEnabled = uiState.settings.isEnabled,
                listenerGranted = uiState.status.notificationListenerGranted,
                isQuietHoursActive = uiState.isQuietHoursActive,
                quietStartMinutes = uiState.settings.quietStartMinutes,
                quietEndMinutes = uiState.settings.quietEndMinutes,
                todayTotalVnd = uiState.todayTotalVnd,
                todayCount = uiState.todayCount,
                onToggleEnabled = onToggleEnabled
            )
        }

        if (!uiState.status.allPermissionsReady) {
            item {
                MissingPermissionsStrip(
                    uiState = uiState,
                    onRequestNotificationListener = onRequestNotificationListener,
                    onRequestPostNotification = onRequestPostNotification,
                    onRequestBatteryIgnore = onRequestBatteryIgnore,
                    onOpenTtsSettings = onOpenTtsSettings
                )
            }
        }

        item {
            SelectedAppsCard(
                selectedAppNames = uiState.selectedAppNames,
                onClick = onOpenSettingsTab
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Gần đây",
                    style = MaterialTheme.typography.titleMedium
                )
                if (uiState.recentTransactions.isNotEmpty()) {
                    TextButton(
                        onClick = onOpenHistoryTab,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("Xem tất cả")
                    }
                }
            }
        }

        if (uiState.recentTransactions.isEmpty()) {
            item {
                val emptyMessage = when {
                    !uiState.status.notificationListenerGranted ->
                        "Bật quyền đọc thông báo để bắt đầu nghe báo tiền"
                    uiState.selectedAppNames.isEmpty() ->
                        "Chọn ứng dụng ngân hàng để bắt đầu nhận thông báo"
                    !uiState.settings.isEnabled ->
                        "Loa đang tạm tắt — bật công tắc phía trên khi mở bán"
                    else ->
                        "Sẵn sàng — giao dịch mới sẽ hiện tại đây"
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp, horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsNone,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Text(
                            text = emptyMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(uiState.recentTransactions, key = { it.id }) { tx ->
                TransactionRow(
                    transaction = tx,
                    showFullDate = false,
                    onClick = { selectedTransaction = tx },
                    onReplay = { onReplayTransaction(tx) }
                )
            }
        }
    }

    selectedTransaction?.let { tx ->
        TransactionDetailSheet(
            transaction = tx,
            onDismiss = { selectedTransaction = null },
            onReplay = { onReplayTransaction(tx) }
        )
    }
}

@Composable
private fun HeroRevenueCard(
    isEnabled: Boolean,
    listenerGranted: Boolean,
    isQuietHoursActive: Boolean,
    quietStartMinutes: Int,
    quietEndMinutes: Int,
    todayTotalVnd: Long,
    todayCount: Int,
    onToggleEnabled: (Boolean) -> Unit
) {
    val active = isEnabled && listenerGranted
    val gradientColors = if (active) {
        listOf(HeroObsidianStart, HeroObsidianEnd)
    } else {
        listOf(HeroPausedStart, HeroPausedEnd)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(gradientColors))
            .padding(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = Color.White.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        !isEnabled -> Color(0xFFCBD5E1)
                                        !listenerGranted -> Color(0xFFFCD34D)
                                        isQuietHoursActive -> Color(0xFFA5B4FC)
                                        else -> BrandBlueLight
                                    }
                                )
                        )
                        Text(
                            text = when {
                                !isEnabled -> "Tạm tắt"
                                !listenerGranted -> "Thiếu quyền"
                                isQuietHoursActive ->
                                    "Im lặng • ${QuietHoursSchedule.formatMinutes(quietStartMinutes)}–${QuietHoursSchedule.formatMinutes(quietEndMinutes)}"
                                else -> "Đang nghe"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                    }
                }

                Switch(
                    checked = isEnabled,
                    onCheckedChange = onToggleEnabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = if (active) BrandBlue else HeroPausedStart,
                        checkedTrackColor = Color.White,
                        checkedBorderColor = Color.White,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = Color.White.copy(alpha = 0.25f),
                        uncheckedBorderColor = Color.Transparent
                    )
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Hôm nay",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.7f)
                )
                Text(
                    text = CurrencyFormatter.formatVnd(todayTotalVnd),
                    style = MaterialTheme.typography.displaySmall,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(2.dp))
                Surface(
                    color = Color.White.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "$todayCount giao dịch",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.92f),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MissingPermissionsStrip(
    uiState: DashboardUiState,
    onRequestNotificationListener: () -> Unit,
    onRequestPostNotification: () -> Unit,
    onRequestBatteryIgnore: () -> Unit,
    onOpenTtsSettings: () -> Unit
) {
    val status = uiState.status
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!status.notificationListenerGranted) {
            CompactPermissionRow("Quyền đọc thông báo", "Bật", onRequestNotificationListener)
        }
        if (!status.postNotificationsGranted) {
            CompactPermissionRow("Thông báo nền", "Bật", onRequestPostNotification)
        }
        if (!status.batteryOptimizationIgnored) {
            CompactPermissionRow("Tắt tiết kiệm pin", "Bật", onRequestBatteryIgnore)
        }
        if (status.ttsStatus != TtsStatus.READY_VIETNAMESE) {
            CompactPermissionRow("Giọng tiếng Việt", "Mở", onOpenTtsSettings)
        }
    }
}

@Composable
private fun CompactPermissionRow(
    label: String,
    actionLabel: String,
    onClick: () -> Unit
) {
    val warningBadge = TingTingBadgeColors.warning
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = warningBadge.container
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = warningBadge.onContainer
            )
            Surface(
                color = warningBadge.onContainer,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = warningBadge.container,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun SelectedAppsCard(
    selectedAppNames: List<String>,
    onClick: () -> Unit
) {
    val empty = selectedAppNames.isEmpty()
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = if (empty) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = if (empty) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(
                        if (empty) {
                            MaterialTheme.colorScheme.surface
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Apps,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (empty) "Chưa chọn ứng dụng" else "${selectedAppNames.size} ứng dụng đang bật",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (empty) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                )
                if (!empty) {
                    val preview = selectedAppNames.take(3).joinToString(", ") +
                        if (selectedAppNames.size > 3) " +${selectedAppNames.size - 3}" else ""
                    Text(
                        text = preview,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (empty) {
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "Chọn",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
