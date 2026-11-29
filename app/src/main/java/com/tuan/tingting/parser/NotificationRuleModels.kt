package com.tuan.tingting.parser

enum class NotificationMode(val label: String, val description: String) {
    INCOMING_TRANSFER(
        label = "Chỉ tiền vào",
        description = "Chỉ đọc giao dịch cộng tiền / nhận chuyển khoản"
    ),
    INCOMING_AND_OUTGOING(
        label = "Tiền vào & Tiền ra",
        description = "Đọc cả giao dịch nhận tiền và chi tiêu / trừ tiền"
    ),
    ALL_NOTIFICATIONS(
        label = "Tất cả thông báo",
        description = "Đọc tiêu đề và nội dung mọi thông báo từ ứng dụng này"
    ),
    KEYWORD_FILTER(
        label = "Theo từ khóa",
        description = "Chỉ đọc thông báo có chứa từ khóa bạn cài đặt"
    );

    companion object {
        fun fromName(name: String): NotificationMode {
            return entries.firstOrNull { it.name == name } ?: INCOMING_TRANSFER
        }
    }
}

enum class NotificationEventType(val code: String, val label: String) {
    INCOMING("INCOMING", "Tiền vào"),
    OUTGOING("OUTGOING", "Tiền ra"),
    GENERAL("GENERAL", "Thông báo");

    companion object {
        fun fromCode(code: String): NotificationEventType {
            return entries.firstOrNull { it.code == code } ?: INCOMING
        }
    }
}

data class AppNotificationRule(
    val packageName: String,
    val appName: String,
    val isEnabled: Boolean,
    val mode: NotificationMode = NotificationMode.INCOMING_TRANSFER,
    val includeKeywords: List<String> = emptyList(),
    val excludeKeywords: List<String> = emptyList(),
    val playChime: Boolean = true,
    val readContent: Boolean = true,
    val isCustomApp: Boolean = false
)

data class ParsedNotification(
    val eventType: NotificationEventType,
    val bankCode: String,
    val appName: String,
    val packageName: String,
    val amountVnd: Long,
    val title: String,
    val note: String?,
    val rawText: String
)

fun parseKeywordCsv(csv: String): List<String> {
    return csv.split(',', ';', '\n')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
}
