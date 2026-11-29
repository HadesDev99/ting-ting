package com.tuan.tingting.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tuan.tingting.data.local.TransactionEntity
import com.tuan.tingting.parser.NotificationEventType
import com.tuan.tingting.ui.theme.TingTingBadgeColors
import com.tuan.tingting.util.CurrencyFormatter

@Composable
fun TransactionRow(
    transaction: TransactionEntity,
    showFullDate: Boolean,
    onClick: () -> Unit,
    onReplay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val eventType = NotificationEventType.fromCode(transaction.eventType)
    val warningBadge = TingTingBadgeColors.warning
    val errorBadge = TingTingBadgeColors.error
    val infoBadge = TingTingBadgeColors.info

    val badgeBg = when {
        transaction.isTest -> warningBadge.container
        eventType == NotificationEventType.OUTGOING -> errorBadge.container
        eventType == NotificationEventType.GENERAL -> infoBadge.container
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val badgeFg = when {
        transaction.isTest -> warningBadge.onContainer
        eventType == NotificationEventType.OUTGOING -> errorBadge.onContainer
        eventType == NotificationEventType.GENERAL -> infoBadge.onContainer
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = transaction.bankCode.take(3),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = badgeFg
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    when (eventType) {
                        NotificationEventType.INCOMING -> {
                            Text(
                                text = "+${CurrencyFormatter.formatVnd(transaction.amountVnd)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        NotificationEventType.OUTGOING -> {
                            Text(
                                text = "-${CurrencyFormatter.formatVnd(transaction.amountVnd)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        NotificationEventType.GENERAL -> {
                            Surface(color = infoBadge.container, shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = "Thông báo",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = infoBadge.onContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    if (transaction.isTest) {
                        Surface(color = warningBadge.container, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = "Test",
                                style = MaterialTheme.typography.labelSmall,
                                color = warningBadge.onContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                val timeStr = if (showFullDate) {
                    CurrencyFormatter.formatDateTime(transaction.timestampMillis)
                } else {
                    CurrencyFormatter.formatTime(transaction.timestampMillis)
                }
                Text(
                    text = "${transaction.bankName} • $timeStr",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (!transaction.note.isNullOrBlank()) {
                    Text(
                        text = transaction.note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(onClick = onReplay) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = "Đọc lại",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
