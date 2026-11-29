package com.tuan.tingting.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.tuan.tingting.data.preferences.AppSettings
import com.tuan.tingting.parser.AppNotificationRule
import com.tuan.tingting.parser.NotificationEventType
import com.tuan.tingting.speech.ChimeSound
import com.tuan.tingting.ui.ParserPreviewResult
import com.tuan.tingting.ui.RuleDisplayItem
import com.tuan.tingting.ui.theme.TingTingBadgeColors
import com.tuan.tingting.util.CurrencyFormatter
import com.tuan.tingting.util.QuietHoursSchedule
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceAndParserTestSheet(
    settings: AppSettings,
    isQuietHoursActive: Boolean,
    enabledRuleItems: List<RuleDisplayItem>,
    initialTab: Int = 0,
    onSetReadNote: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onConfirmAmount: (Long, String?) -> Unit,
    onPreviewRawText: (String, AppNotificationRule?) -> ParserPreviewResult,
    onSpeakPreview: (String, Boolean) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var amountInput by remember { mutableStateOf("150000") }
    var noteInput by remember { mutableStateOf("Thanh toan ban 1") }
    var rawTextInput by remember { mutableStateOf("") }
    var selectedRuleKey by remember(enabledRuleItems) {
        mutableStateOf<String?>(null)
    }

    val selectedRuleItem = remember(selectedRuleKey, enabledRuleItems) {
        enabledRuleItems.firstOrNull { it.key == selectedRuleKey }
    }

    val samples = remember {
        listOf(
            "VCB" to "SD TK 1012345678 +350,000 VND luc 14:20 27/11. ND: BAN 5 THANH TOAN",
            "MB" to "TK 0901234567 GD +125,000 VND luc 14:25. ND: Tra sua matcha",
            "MoMo" to "Bạn vừa nhận 85.000đ từ NGUYEN VAN A. Lời nhắn: Tiền cà phê",
            "OTP" to "Ma OTP xac thuc giao dich cua quy khach la 482910. Khong chia se ma nay."
        )
    }

    val activeConfigSummary = remember(settings, selectedTab, selectedRuleItem) {
        val activeChime = ChimeSound.fromCode(settings.chimeSoundCode)
        val chimeEnabled = settings.playChime && (selectedRuleItem?.rule?.playChime ?: true)
        val chimeLabel = if (!chimeEnabled) {
            "Tắt chuông"
        } else if (activeChime == ChimeSound.CUSTOM) {
            settings.customChimeName ?: activeChime.label
        } else {
            activeChime.label
        }
        val readNoteEnabled = settings.readNote && (selectedRuleItem?.rule?.readContent ?: true)
        val parts = mutableListOf(
            chimeLabel,
            String.format(Locale.US, "%.1fx", settings.speechRate),
            if (readNoteEnabled) "Đọc cả nội dung" else "Chỉ biến động số dư"
        )
        if (settings.autoBoostVolume) {
            parts.add("Âm lượng ${settings.targetVolumePercent}%")
        }
        if (selectedTab == 1) {
            parts.add(if (settings.blockOtp) "Chặn OTP" else "Không chặn OTP")
        }
        parts.joinToString(" • ")
    }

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
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Kiểm tra loa & tin nhắn",
                style = MaterialTheme.typography.titleLarge
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
            ) {
                Text(
                    text = "Cấu hình áp dụng: $activeConfigSummary",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }

            if (!settings.isEnabled || isQuietHoursActive) {
                val warningBadge = TingTingBadgeColors.warning
                val statusNotice = if (!settings.isEnabled) {
                    "Loa đang tạm tắt — chỉ nghe thử tại đây, giao dịch thật sẽ chưa đọc."
                } else {
                    val startStr = QuietHoursSchedule.formatMinutes(settings.quietStartMinutes)
                    val endStr = QuietHoursSchedule.formatMinutes(settings.quietEndMinutes)
                    "Đang trong giờ im lặng ($startStr–$endStr) — giao dịch thật sẽ không kêu."
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = warningBadge.container
                ) {
                    Text(
                        text = statusNotice,
                        style = MaterialTheme.typography.bodySmall,
                        color = warningBadge.onContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    label = { Text("Thử giọng") },
                    shape = RoundedCornerShape(12.dp)
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    label = { Text("Test tin nhắn thật") },
                    shape = RoundedCornerShape(12.dp)
                )
            }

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

            if (selectedTab == 0) {
                val parsedAmount = amountInput.toLongOrNull()
                val isValidAmount = parsedAmount != null && parsedAmount >= 100L

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { input ->
                        amountInput = input.filter { it.isDigit() }.take(10)
                    },
                    label = { Text("Số tiền (VND)") },
                    isError = !isValidAmount,
                    supportingText = if (!isValidAmount) {
                        { Text("Tối thiểu 100 đ") }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    label = { Text("Lời nhắn") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        if (parsedAmount != null && parsedAmount >= 100L) {
                            onConfirmAmount(parsedAmount, noteInput.trim().takeIf { it.isNotEmpty() })
                        }
                    },
                    enabled = isValidAmount,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(vertical = 14.dp)
                ) {
                    Text("Đọc thử ngay", fontWeight = FontWeight.SemiBold)
                }
            } else {
                if (enabledRuleItems.isNotEmpty()) {
                    Text(
                        text = "Áp dụng quy tắc của app",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedRuleKey == null,
                            onClick = { selectedRuleKey = null },
                            label = { Text("Mặc định (Vào & Ra)") },
                            shape = RoundedCornerShape(12.dp)
                        )
                        enabledRuleItems.forEach { item ->
                            FilterChip(
                                selected = selectedRuleKey == item.key,
                                onClick = { selectedRuleKey = item.key },
                                label = { Text("${item.appName} (${item.rule.mode.label})") },
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    samples.forEach { (label, sampleText) ->
                        FilterChip(
                            selected = rawTextInput == sampleText,
                            onClick = { rawTextInput = sampleText },
                            label = { Text(label) },
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = rawTextInput,
                    onValueChange = { rawTextInput = it },
                    label = { Text("Nội dung tin nhắn ngân hàng") },
                    placeholder = { Text("Dán nguyên văn thông báo / SMS...") },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                val preview = remember(rawTextInput, selectedRuleItem, settings) {
                    onPreviewRawText(rawTextInput, selectedRuleItem?.rule)
                }
                val parsed = preview.parsed
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = if (parsed != null) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (parsed != null) {
                            val amountDisplay = if (parsed.eventType == NotificationEventType.GENERAL) {
                                parsed.eventType.label
                            } else {
                                "${parsed.eventType.label} • ${CurrencyFormatter.formatVnd(parsed.amountVnd)}"
                            }
                            Text(
                                text = amountDisplay,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            if (!parsed.note.isNullOrBlank()) {
                                Text(
                                    text = "Nội dung: ${parsed.note}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            if (!preview.spokenText.isNullOrBlank()) {
                                Text(
                                    text = "Sẽ đọc: \"${preview.spokenText}\"",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                        } else {
                            Text(
                                text = preview.skipReason ?: "Không khớp giao dịch",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        preview.spokenText?.let { text ->
                            onSpeakPreview(text, preview.playChime)
                        }
                    },
                    enabled = preview.spokenText != null,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(vertical = 14.dp)
                ) {
                    Text("Đọc thử ngay", fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
