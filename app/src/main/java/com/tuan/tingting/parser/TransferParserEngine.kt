package com.tuan.tingting.parser

import java.util.Locale

class TransferParserEngine {

    fun parse(
        packageName: String,
        title: String,
        text: String,
        bigText: String? = null,
        blockOtp: Boolean = true
    ): ParsedTransfer? {
        val bodyText = selectRichestBody(text, bigText)
        val cleanTitle = title.trim()
        val combined = listOf(cleanTitle, bodyText)
            .filter { it.isNotBlank() }
            .joinToString("\n")
            .trim()

        if (combined.isBlank()) return null

        val lower = combined.lowercase(Locale.ROOT)
        if (blockOtp && isOtpOrSecurityMessage(lower)) return null

        val hasStrongIncoming = STRONG_INCOMING_REGEX.containsMatchIn(lower)
        val hasExplicitPlusAmount = EXPLICIT_PLUS_REGEX.containsMatchIn(combined)

        if (isPromoMessage(lower) && !hasExplicitPlusAmount) {
            return null
        }

        if (isDebitMessage(lower) && !hasStrongIncoming && !hasExplicitPlusAmount) {
            return null
        }

        if (EXPLICIT_MINUS_REGEX.containsMatchIn(combined) && !hasExplicitPlusAmount && !hasStrongIncoming) {
            return null
        }

        val amountVnd = extractIncomingAmount(combined) ?: return null
        if (amountVnd !in MIN_AMOUNT_VND..MAX_AMOUNT_VND) return null

        val profile = KnownBanks.findByPackage(packageName)
        val bankCode = profile?.code ?: "OTHER"
        val bankName = profile?.displayName ?: fallbackBankName(packageName, cleanTitle)
        val note = extractNote(combined)

        return ParsedTransfer(
            bankCode = bankCode,
            bankName = bankName,
            packageName = packageName,
            amountVnd = amountVnd,
            note = note,
            rawTitle = cleanTitle,
            rawText = bodyText
        )
    }

    fun parseWithRule(
        rule: AppNotificationRule,
        title: String,
        text: String,
        bigText: String? = null,
        blockOtp: Boolean = true,
        globalExcludeKeywords: List<String> = emptyList()
    ): ParsedNotification? {
        if (!rule.isEnabled) return null

        val bodyText = selectRichestBody(text, bigText)
        val cleanTitle = title.trim()
        val combined = listOf(cleanTitle, bodyText)
            .filter { it.isNotBlank() }
            .joinToString("\n")
            .trim()

        if (combined.isBlank()) return null

        val lower = combined.lowercase(Locale.ROOT)
        if (blockOtp && isOtpOrSecurityMessage(lower)) return null

        val perAppExcluded = rule.excludeKeywords
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }
        if (perAppExcluded.any { lower.contains(it) }) return null

        val hasGenuineTransferSignal = (
            rule.mode == NotificationMode.INCOMING_TRANSFER ||
                rule.mode == NotificationMode.INCOMING_AND_OUTGOING
            ) && (
            STRONG_INCOMING_REGEX.containsMatchIn(lower) ||
                EXPLICIT_PLUS_REGEX.containsMatchIn(combined) ||
                EXPLICIT_MINUS_REGEX.containsMatchIn(combined) ||
                isDebitMessage(lower)
            )

        if (!hasGenuineTransferSignal) {
            val globalExcluded = globalExcludeKeywords
                .map { it.trim().lowercase(Locale.ROOT) }
                .filter { it.isNotEmpty() }
            if (globalExcluded.any { lower.contains(it) }) return null
        }

        val bankCode = KnownBanks.findByPackage(rule.packageName)?.code
            ?: rule.appName
                .filter { it.isLetterOrDigit() }
                .take(3)
                .uppercase(Locale.ROOT)
                .ifEmpty { "APP" }

        return when (rule.mode) {
            NotificationMode.INCOMING_TRANSFER -> {
                val transfer = parse(
                    rule.packageName,
                    title,
                    text,
                    bigText,
                    blockOtp = blockOtp
                ) ?: return null
                ParsedNotification(
                    eventType = NotificationEventType.INCOMING,
                    bankCode = transfer.bankCode,
                    appName = rule.appName.ifBlank { transfer.bankName },
                    packageName = rule.packageName,
                    amountVnd = transfer.amountVnd,
                    title = cleanTitle,
                    note = transfer.note,
                    rawText = bodyText
                )
            }

            NotificationMode.INCOMING_AND_OUTGOING -> {
                val incoming = parse(
                    rule.packageName,
                    title,
                    text,
                    bigText,
                    blockOtp = blockOtp
                )
                if (incoming != null) {
                    return ParsedNotification(
                        eventType = NotificationEventType.INCOMING,
                        bankCode = incoming.bankCode,
                        appName = rule.appName.ifBlank { incoming.bankName },
                        packageName = rule.packageName,
                        amountVnd = incoming.amountVnd,
                        title = cleanTitle,
                        note = incoming.note,
                        rawText = bodyText
                    )
                }

                if (isPromoMessage(lower) && !EXPLICIT_MINUS_REGEX.containsMatchIn(combined)) {
                    return null
                }
                val outgoingAmount = extractOutgoingAmount(combined, lower) ?: return null
                ParsedNotification(
                    eventType = NotificationEventType.OUTGOING,
                    bankCode = bankCode,
                    appName = rule.appName,
                    packageName = rule.packageName,
                    amountVnd = outgoingAmount,
                    title = cleanTitle,
                    note = extractNote(combined),
                    rawText = bodyText
                )
            }

            NotificationMode.ALL_NOTIFICATIONS -> {
                ParsedNotification(
                    eventType = NotificationEventType.GENERAL,
                    bankCode = bankCode,
                    appName = rule.appName,
                    packageName = rule.packageName,
                    amountVnd = 0L,
                    title = cleanTitle,
                    note = summarizeGeneralText(cleanTitle, bodyText),
                    rawText = bodyText
                )
            }

            NotificationMode.KEYWORD_FILTER -> {
                val includeList = rule.includeKeywords
                    .map { it.trim().lowercase(Locale.ROOT) }
                    .filter { it.isNotEmpty() }
                if (includeList.isEmpty() || includeList.none { lower.contains(it) }) {
                    return null
                }

                val incoming = parse(
                    rule.packageName,
                    title,
                    text,
                    bigText,
                    blockOtp = blockOtp
                )
                if (incoming != null) {
                    ParsedNotification(
                        eventType = NotificationEventType.INCOMING,
                        bankCode = incoming.bankCode,
                        appName = rule.appName.ifBlank { incoming.bankName },
                        packageName = rule.packageName,
                        amountVnd = incoming.amountVnd,
                        title = cleanTitle,
                        note = incoming.note,
                        rawText = bodyText
                    )
                } else {
                    ParsedNotification(
                        eventType = NotificationEventType.GENERAL,
                        bankCode = bankCode,
                        appName = rule.appName,
                        packageName = rule.packageName,
                        amountVnd = 0L,
                        title = cleanTitle,
                        note = summarizeGeneralText(cleanTitle, bodyText),
                        rawText = bodyText
                    )
                }
            }
        }
    }

    private fun selectRichestBody(text: String, bigText: String?): String {
        val trimmedText = text.trim()
        val trimmedBig = bigText?.trim().orEmpty()
        return if (trimmedBig.length > trimmedText.length) trimmedBig else trimmedText
    }

    private fun isOtpOrSecurityMessage(lower: String): Boolean {
        return OTP_WORD_REGEX.containsMatchIn(lower) || OTP_KEYWORDS.any { lower.contains(it) }
    }

    private fun isPromoMessage(lower: String): Boolean {
        return PROMO_KEYWORDS.any { lower.contains(it) }
    }

    private fun isDebitMessage(lower: String): Boolean {
        return DEBIT_KEYWORDS.any { lower.contains(it) }
    }

    private fun extractIncomingAmount(text: String): Long? {
        extractExplicitAmount(text, EXPLICIT_PLUS_REGEX, '+')?.let { return it }

        for (match in KEYWORD_INCOMING_REGEX.findAll(text)) {
            val parsed = parseAmountDigits(match.groupValues[1])
            if (parsed != null && parsed in MIN_AMOUNT_VND..MAX_AMOUNT_VND) {
                return parsed
            }
        }

        for (match in SENDER_TO_YOU_REGEX.findAll(text)) {
            val parsed = parseAmountDigits(match.groupValues[1])
            if (parsed != null && parsed in MIN_AMOUNT_VND..MAX_AMOUNT_VND) {
                return parsed
            }
        }

        return null
    }

    private fun extractOutgoingAmount(text: String, lower: String): Long? {
        extractExplicitAmount(text, EXPLICIT_MINUS_REGEX, '-')?.let { return it }

        if (isDebitMessage(lower)) {
            for (match in KEYWORD_OUTGOING_REGEX.findAll(text)) {
                val parsed = parseAmountDigits(match.groupValues[1])
                if (parsed != null && parsed in MIN_AMOUNT_VND..MAX_AMOUNT_VND) {
                    return parsed
                }
            }
        }

        return null
    }

    private fun extractExplicitAmount(text: String, regex: Regex, signChar: Char): Long? {
        for (match in regex.findAll(text)) {
            val signIndex = text.indexOf(signChar, match.range.first)
            val anchor = if (signIndex >= 0) signIndex else match.range.first
            val lineStart = if (anchor > 0) {
                text.lastIndexOf('\n', anchor - 1).let { if (it >= 0) it + 1 else 0 }
            } else {
                0
            }
            val prefixStart = maxOf(lineStart, anchor - 24)
            val sameLinePrefix = text.substring(prefixStart, anchor).lowercase(Locale.ROOT)
            if (BALANCE_PREFIX_REGEX.containsMatchIn(sameLinePrefix)) continue

            val rawDigits = match.groupValues[1].ifEmpty { match.groupValues[2] }
            val parsed = parseAmountDigits(rawDigits)
            if (parsed != null && parsed in MIN_AMOUNT_VND..MAX_AMOUNT_VND) {
                return parsed
            }
        }
        return null
    }

    private fun parseAmountDigits(raw: String): Long? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null

        val normalized = if (DECIMAL_FRACTION_REGEX.matches(trimmed)) {
            trimmed.dropLast(3)
        } else {
            trimmed
        }

        val digitsOnly = normalized.replace(".", "").replace(",", "")
        return digitsOnly.toLongOrNull()
    }

    private fun extractNote(text: String): String? {
        val labeledMatch = LABELED_NOTE_REGEX.find(text)
        if (labeledMatch != null) {
            val cleaned = cleanNoteText(labeledMatch.groupValues[1])
            if (cleaned != null) return cleaned
        }

        val fromSenderMatch = FROM_SENDER_REGEX.find(text)
        if (fromSenderMatch != null) {
            val sender = cleanNoteText(fromSenderMatch.groupValues[1])
            if (sender != null) return "Từ $sender"
        }

        return null
    }

    private fun summarizeGeneralText(title: String, body: String): String? {
        val cleanBody = MULTISPACE_REGEX.replace(body.replace('\n', ' '), " ").trim()
        val raw = cleanBody.ifEmpty { title.trim() }
        if (raw.isEmpty()) return null
        return if (raw.length > MAX_GENERAL_LENGTH) {
            raw.take(MAX_GENERAL_LENGTH).trimEnd()
        } else {
            raw
        }
    }

    private fun cleanNoteText(raw: String): String? {
        var note = raw
            .replace(TRAILING_METADATA_REGEX, "")
            .replace(PIPE_REST_REGEX, "")
            .replace('\n', ' ')
            .trim()

        note = BANK_REF_PREFIX_REGEX.replace(note, "").trim()
        note = note.trimEnd('.', ',', ';', ':', '-', ' ')
        note = MULTISPACE_REGEX.replace(note, " ").trim()

        if (note.isBlank()) return null
        return if (note.length > MAX_NOTE_LENGTH) {
            note.take(MAX_NOTE_LENGTH).trimEnd()
        } else {
            note
        }
    }

    private fun fallbackBankName(packageName: String, title: String): String {
        if (title.isNotBlank() && title.length <= 28 && !title.any { it.isDigit() }) {
            return title
        }
        return packageName
            .substringAfterLast('.')
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
    }

    companion object {
        private const val MIN_AMOUNT_VND = 100L
        private const val MAX_AMOUNT_VND = 10_000_000_000L
        private const val MAX_NOTE_LENGTH = 100
        private const val MAX_GENERAL_LENGTH = 160

        private val OTP_WORD_REGEX = Regex("""\botp\b""")

        private val OTP_KEYWORDS = listOf(
            "mã xác thực",
            "ma xac thuc",
            "mã xác nhận",
            "ma xac nhan",
            "verification code",
            "mã bảo mật",
            "ma bao mat",
            "không chia sẻ mã",
            "khong chia se ma"
        )

        private val PROMO_KEYWORDS = listOf(
            "ưu đãi",
            "uu dai",
            "hoàn tiền lên tới",
            "khuyến mãi",
            "khuyen mai",
            "voucher",
            "quà tặng",
            "qua tang",
            "vay tiền",
            "mở thẻ",
            "giảm giá",
            "giam gia",
            "tích điểm"
        )

        private val DEBIT_KEYWORDS = listOf(
            "đã chuyển",
            "da chuyen",
            "chuyển tiền thành công",
            "chuyen tien thanh cong",
            "chuyển khoản thành công",
            "chuyen khoan thanh cong",
            "thanh toán thành công",
            "thanh toan thanh cong",
            "thanh toán hóa đơn",
            "bị trừ",
            "bi tru",
            "ghi nợ",
            "ghi no",
            "rút tiền",
            "rut tien",
            "giao dịch trừ",
            "chi tiêu",
            "bạn đã gửi",
            "ban da gui"
        )

        private val STRONG_INCOMING_REGEX = Regex(
            """nhận được|nhan duoc|đã nhận|da nhan|vừa nhận|vua nhan|ghi có|ghi co|tiền vào|tien vao|vừa chuyển\s+.+\s+cho bạn"""
        )

        private val EXPLICIT_PLUS_REGEX = Regex(
            """(?:^|[\s|:(\[])\+\s*(?:([0-9]{1,3}(?:[.,][0-9]{3})+(?:\.\d{2})?)(?!\d)(?!\.\d{3,})(?:\s*(?:VND|VNĐ|đ|d)(?!\p{L}))?(?!\s*(?:(?:điểm|diem|đơn|don|xu|lượt|luot)(?!\p{L})|%))|([0-9]{3,10}(?:\.\d{2})?)(?!\d)(?!\.\d{3,})\s*(?:VND|VNĐ|đ|d)(?!\p{L})(?!\s*(?:(?:điểm|diem|đơn|don|xu|lượt|luot)(?!\p{L})|%)))""",
            RegexOption.IGNORE_CASE
        )

        private val EXPLICIT_MINUS_REGEX = Regex(
            """(?:^|[\s|:(\[])-\s*(?:([0-9]{1,3}(?:[.,][0-9]{3})+(?:\.\d{2})?)(?!\d)(?!\.\d{3,})(?:\s*(?:VND|VNĐ|đ|d)(?!\p{L}))?(?!\s*(?:(?:điểm|diem|đơn|don|xu|lượt|luot)(?!\p{L})|%))|([0-9]{3,10}(?:\.\d{2})?)(?!\d)(?!\.\d{3,})\s*(?:VND|VNĐ|đ|d)(?!\p{L})(?!\s*(?:(?:điểm|diem|đơn|don|xu|lượt|luot)(?!\p{L})|%)))""",
            RegexOption.IGNORE_CASE
        )

        private val BALANCE_PREFIX_REGEX = Regex(
            """(?:^|\s)(?<!biến động )(?<!bien dong )(?:sd|số dư|so du|số dư hiện tại|so du hien tai)\s*[:.]?\s*$"""
        )

        private val KEYWORD_INCOMING_REGEX = Regex(
            """(?:nhận được|nhan duoc|đã nhận|da nhan|vừa nhận|vua nhan|ghi có|ghi co|tiền vào|tien vao|đã cộng|da cong|vừa cộng|vua cong|cộng tiền|cong tien|(?<!thành )(?<!thanh )(?<!tổng )(?<!tong )\bcộng\b|nhận tiền|nhan tien|số tiền nhận|biến động\s*:\s*\+?)\s*:?\s*\+?\s*([0-9]{1,3}(?:[.,][0-9]{3})+(?:\.\d{2})?|[0-9]{3,10}(?:\.\d{2})?)(?!\d)(?!\.\d{3,})(?:\s*(?:VND|VNĐ|đ|d)(?!\p{L}))?(?!\s*(?:(?:điểm|diem|đơn|don|xu|lượt|luot)(?!\p{L})|%))""",
            RegexOption.IGNORE_CASE
        )

        private val KEYWORD_OUTGOING_REGEX = Regex(
            """(?:đã chuyển|da chuyen|chuyển tiền thành công|chuyen tien thanh cong|chuyển khoản thành công|chuyen khoan thanh cong|thanh toán thành công|thanh toan thanh cong|thanh toán hóa đơn|thanh toan hoa don|thanh toán|thanh toan|bị trừ|bi tru|giao dịch trừ|giao dich tru|rút tiền|rut tien|ghi nợ|ghi no|chi tiêu|bạn đã gửi|ban da gui)\s*:?\s*-?\s*([0-9]{1,3}(?:[.,][0-9]{3})+(?:\.\d{2})?|[0-9]{3,10}(?:\.\d{2})?)(?!\d)(?!\.\d{3,})(?:\s*(?:VND|VNĐ|đ|d)(?!\p{L}))?(?!\s*(?:(?:điểm|diem|đơn|don|xu|lượt|luot)(?!\p{L})|%))""",
            RegexOption.IGNORE_CASE
        )

        private val SENDER_TO_YOU_REGEX = Regex(
            """vừa chuyển\s+([0-9]{1,3}(?:[.,][0-9]{3})+(?:\.\d{2})?|[0-9]{3,10}(?:\.\d{2})?)(?!\d)(?!\.\d{3,})(?:\s*(?:VND|VNĐ|đ|d)(?!\p{L}))?(?!\s*(?:(?:điểm|diem|đơn|don|xu|lượt|luot)(?!\p{L})|%))\s*cho bạn""",
            RegexOption.IGNORE_CASE
        )

        private val DECIMAL_FRACTION_REGEX = Regex("""^\d+(?:,\d{3})*\.\d{2}$""")

        private val LABELED_NOTE_REGEX = Regex(
            """(?<![\p{L}\d])(?:Nội dung|Noi dung|ND|Lời nhắn|Loi nhan|Mô tả|Mo ta|Diễn giải|Dien giai)\s*[:\-]\s*([^\n]+)""",
            RegexOption.IGNORE_CASE
        )

        private val FROM_SENDER_REGEX = Regex(
            """\btừ\s+([^\n.|,;]+)""",
            RegexOption.IGNORE_CASE
        )

        private val TRAILING_METADATA_REGEX = Regex(
            """\s+(?:SD|Số dư|So du|Số dư hiện tại|So du hien tai|lúc|luc|Thời gian|Thoi gian|Mã GD|Ma GD|Ref)(?=\s*[:.\d]|$).*$""",
            RegexOption.IGNORE_CASE
        )

        private val PIPE_REST_REGEX = Regex("""\|.*$""")

        private val BANK_REF_PREFIX_REGEX = Regex(
            """^(?:MBVCB\.[0-9.]+\.|FT[0-9A-Z]+\s*[.\-:]?\s*|IBFT\s*[.\-:]?\s*)""",
            RegexOption.IGNORE_CASE
        )

        private val MULTISPACE_REGEX = Regex("""\s+""")
    }
}
