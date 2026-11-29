package com.tuan.tingting.parser

import com.tuan.tingting.data.preferences.AppSettings

object VietnameseNumberReader {

    private val digits = arrayOf(
        "không", "một", "hai", "ba", "bốn",
        "năm", "sáu", "bảy", "tám", "chín"
    )

    private val baseScales = arrayOf("", "nghìn", "triệu")

    fun toVietnameseWords(amountVnd: Long): String {
        if (amountVnd <= 0L) return "không đồng"

        val groups = mutableListOf<Int>()
        var remaining = amountVnd
        while (remaining > 0L) {
            groups.add((remaining % 1000L).toInt())
            remaining /= 1000L
        }

        val parts = mutableListOf<String>()
        for (i in groups.indices.reversed()) {
            val group = groups[i]
            if (group == 0) continue

            val hasHigherNonZero = (i + 1 until groups.size).any { groups[it] > 0 }
            val groupWords = readThreeDigits(group, readZeroHundreds = hasHigherNonZero)
            val scale = scaleForGroup(i)
            if (scale.isNotEmpty()) {
                parts.add("$groupWords $scale")
            } else {
                parts.add(groupWords)
            }
        }

        return "${parts.joinToString(" ")} đồng"
    }

    private fun scaleForGroup(index: Int): String {
        if (index < baseScales.size) return baseScales[index]
        val tyCount = index / 3
        val prefix = baseScales[index % 3]
        val tySuffix = List(tyCount) { "tỷ" }.joinToString(" ")
        return if (prefix.isEmpty()) tySuffix else "$prefix $tySuffix"
    }

    fun formatSpeechText(
        template: String,
        amountVnd: Long,
        note: String?,
        readNote: Boolean,
        bankName: String,
        defaultTemplate: String = AppSettings.DEFAULT_TEMPLATE
    ): String {
        val amountWords = toVietnameseWords(amountVnd)
        val safeTemplate = template.trim().ifEmpty { defaultTemplate }
        val base = safeTemplate
            .replace("{amount}", amountWords)
            .replace("{bank}", bankName)
            .trim()

        val cleanNote = note?.trim()
        return if (readNote && !cleanNote.isNullOrEmpty()) {
            val trimmedBase = base.trimEnd('.', '!', '?')
            "$trimmedBase. Nội dung: $cleanNote"
        } else {
            base
        }
    }

    fun formatNotificationSpeech(
        parsed: ParsedNotification,
        incomingTemplate: String,
        outgoingTemplate: String,
        readContent: Boolean
    ): String {
        return when (parsed.eventType) {
            NotificationEventType.INCOMING -> formatSpeechText(
                template = incomingTemplate,
                amountVnd = parsed.amountVnd,
                note = parsed.note,
                readNote = readContent,
                bankName = parsed.appName,
                defaultTemplate = AppSettings.DEFAULT_TEMPLATE
            )

            NotificationEventType.OUTGOING -> formatSpeechText(
                template = outgoingTemplate,
                amountVnd = parsed.amountVnd,
                note = parsed.note,
                readNote = readContent,
                bankName = parsed.appName,
                defaultTemplate = AppSettings.DEFAULT_OUTGOING_TEMPLATE
            )

            NotificationEventType.GENERAL -> {
                val base = "Thông báo từ ${parsed.appName}"
                if (!readContent) return base

                val titlePart = parsed.title.trim()
                val notePart = parsed.note?.trim().orEmpty()
                val details = buildList {
                    if (titlePart.isNotEmpty() && !titlePart.equals(parsed.appName, ignoreCase = true)) {
                        add(titlePart)
                    }
                    if (notePart.isNotEmpty() && !notePart.equals(titlePart, ignoreCase = true)) {
                        add(notePart)
                    }
                }
                if (details.isEmpty()) base else "$base. ${details.joinToString(". ")}"
            }
        }
    }

    private fun readThreeDigits(number: Int, readZeroHundreds: Boolean): String {
        val hundreds = number / 100
        val tens = (number % 100) / 10
        val ones = number % 10

        val parts = mutableListOf<String>()

        if (hundreds > 0 || readZeroHundreds) {
            parts.add("${digits[hundreds]} trăm")
        }

        when {
            tens > 1 -> {
                parts.add("${digits[tens]} mươi")
                when (ones) {
                    1 -> parts.add("mốt")
                    4 -> parts.add("tư")
                    5 -> parts.add("lăm")
                    in 2..9 -> parts.add(digits[ones])
                }
            }

            tens == 1 -> {
                parts.add("mười")
                when (ones) {
                    5 -> parts.add("lăm")
                    in 1..9 -> parts.add(digits[ones])
                }
            }

            tens == 0 && ones > 0 -> {
                if (hundreds > 0 || readZeroHundreds) {
                    parts.add("linh")
                }
                parts.add(digits[ones])
            }
        }

        return parts.joinToString(" ")
    }
}
