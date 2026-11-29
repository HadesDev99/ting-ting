package com.tuan.tingting.util

import com.tuan.tingting.data.local.TransactionEntity
import com.tuan.tingting.parser.NotificationEventType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReportFormatter {

    fun buildShiftSummaryText(
        periodLabel: String,
        transactions: List<TransactionEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val realTransactions = transactions.filter { !it.isTest }
        val incoming = realTransactions.filter { it.eventType == NotificationEventType.INCOMING.code }
        val outgoing = realTransactions.filter { it.eventType == NotificationEventType.OUTGOING.code }
        val general = realTransactions.filter { it.eventType == NotificationEventType.GENERAL.code }

        val incomingTotal = incoming.sumOf { it.amountVnd }
        val outgoingTotal = outgoing.sumOf { it.amountVnd }
        val netTotal = incomingTotal - outgoingTotal

        val timeFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US)
        val generatedAt = timeFormat.format(Date(nowMillis))

        return buildString {
            appendLine("CHỐT CA TING TING ($periodLabel)")
            appendLine("Thời điểm: $generatedAt")
            appendLine("----------------------------")
            appendLine("• Tiền vào (${incoming.size} GD): ${CurrencyFormatter.formatVnd(incomingTotal)}")
            if (outgoing.isNotEmpty()) {
                appendLine("• Tiền ra (${outgoing.size} GD): ${CurrencyFormatter.formatVnd(outgoingTotal)}")
                appendLine("• Thực nhận: ${CurrencyFormatter.formatVnd(netTotal)}")
            }
            if (general.isNotEmpty()) {
                appendLine("• Thông báo khác: ${general.size}")
            }
            if (realTransactions.isEmpty()) {
                append("Chưa có giao dịch thật nào trong bộ lọc này.")
            }
        }.trim()
    }

    fun buildCsv(transactions: List<TransactionEntity>): String {
        val realTransactions = transactions.filter { !it.isTest }
        val timeFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

        return buildString {
            append('\uFEFF')
            append("Thoi gian,Ngan hang / Ung dung,Loai,So tien (VND),Noi dung,Tin goc\r\n")
            for (tx in realTransactions) {
                val timestamp = timeFormat.format(Date(tx.timestampMillis))
                val typeLabel = NotificationEventType.fromCode(tx.eventType).label
                val amount = if (tx.eventType == NotificationEventType.GENERAL.code) "" else tx.amountVnd.toString()
                val note = tx.note.orEmpty()
                append(escapeCsv(timestamp)).append(',')
                append(escapeCsv(tx.bankName)).append(',')
                append(escapeCsv(typeLabel)).append(',')
                append(escapeCsv(amount)).append(',')
                append(escapeCsv(note)).append(',')
                append(escapeCsv(tx.rawText)).append("\r\n")
            }
        }
    }

    internal fun escapeCsv(value: String): String {
        val safeValue = if (
            value.isNotEmpty() &&
            (value[0] == '=' || value[0] == '+' || value[0] == '-' ||
                value[0] == '@' || value[0] == '\t' || value[0] == '\r')
        ) {
            "'$value"
        } else {
            value
        }
        val needsQuotes = safeValue.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        if (!needsQuotes) return safeValue
        return "\"" + safeValue.replace("\"", "\"\"") + "\""
    }
}
