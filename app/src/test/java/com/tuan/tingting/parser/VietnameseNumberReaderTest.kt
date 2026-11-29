package com.tuan.tingting.parser

import com.tuan.tingting.data.preferences.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class VietnameseNumberReaderTest {

    @Test
    fun `converts standard amounts to Vietnamese words`() {
        assertEquals("không đồng", VietnameseNumberReader.toVietnameseWords(0L))
        assertEquals("năm trăm đồng", VietnameseNumberReader.toVietnameseWords(500L))
        assertEquals("một nghìn đồng", VietnameseNumberReader.toVietnameseWords(1_000L))
        assertEquals("một nghìn không trăm linh năm đồng", VietnameseNumberReader.toVietnameseWords(1_005L))
        assertEquals("một nghìn không trăm năm mươi đồng", VietnameseNumberReader.toVietnameseWords(1_050L))
        assertEquals("mười lăm nghìn đồng", VietnameseNumberReader.toVietnameseWords(15_000L))
        assertEquals("hai mươi mốt nghìn đồng", VietnameseNumberReader.toVietnameseWords(21_000L))
        assertEquals("hai mươi tư nghìn đồng", VietnameseNumberReader.toVietnameseWords(24_000L))
        assertEquals("một trăm linh năm nghìn đồng", VietnameseNumberReader.toVietnameseWords(105_000L))
        assertEquals("một trăm năm mươi nghìn đồng", VietnameseNumberReader.toVietnameseWords(150_000L))
        assertEquals("một triệu đồng", VietnameseNumberReader.toVietnameseWords(1_000_000L))
        assertEquals("một triệu không trăm năm mươi đồng", VietnameseNumberReader.toVietnameseWords(1_000_050L))
        assertEquals("một triệu năm trăm đồng", VietnameseNumberReader.toVietnameseWords(1_000_500L))
        assertEquals(
            "một tỷ hai trăm năm mươi triệu đồng",
            VietnameseNumberReader.toVietnameseWords(1_250_000_000L)
        )
    }

    @Test
    fun `formats speech text with template and optional note`() {
        val withNote = VietnameseNumberReader.formatSpeechText(
            template = "Đã nhận {amount}",
            amountVnd = 125_000L,
            note = "Tra sua ban 2",
            readNote = true,
            bankName = "Vietcombank"
        )
        assertEquals(
            "Đã nhận một trăm hai mươi lăm nghìn đồng. Nội dung: Tra sua ban 2",
            withNote
        )

        val withoutNote = VietnameseNumberReader.formatSpeechText(
            template = "{bank} cộng {amount}",
            amountVnd = 50_000L,
            note = "Tra sua ban 2",
            readNote = false,
            bankName = "MoMo"
        )
        assertEquals("MoMo cộng năm mươi nghìn đồng", withoutNote)
    }

    @Test
    fun `formats notification speech for outgoing and general notifications`() {
        val outgoing = ParsedNotification(
            eventType = NotificationEventType.OUTGOING,
            bankCode = "VCB",
            appName = "Vietcombank",
            packageName = "com.VCB",
            amountVnd = 120_000L,
            title = "Biến động số dư",
            note = "Mua da",
            rawText = "TK -120,000 VND"
        )
        assertEquals(
            "Tài khoản vừa trừ một trăm hai mươi nghìn đồng. Nội dung: Mua da",
            VietnameseNumberReader.formatNotificationSpeech(
                parsed = outgoing,
                incomingTemplate = "Đã nhận {amount}",
                outgoingTemplate = "Tài khoản vừa trừ {amount}",
                readContent = true
            )
        )

        val general = ParsedNotification(
            eventType = NotificationEventType.GENERAL,
            bankCode = "ZAL",
            appName = "Zalo",
            packageName = "com.zing.zalo",
            amountVnd = 0L,
            title = "Nguyễn Văn A",
            note = "Cho em đặt 2 ly cà phê sữa",
            rawText = "Cho em đặt 2 ly cà phê sữa"
        )
        assertEquals(
            "Thông báo từ Zalo. Nguyễn Văn A. Cho em đặt 2 ly cà phê sữa",
            VietnameseNumberReader.formatNotificationSpeech(
                parsed = general,
                incomingTemplate = "Đã nhận {amount}",
                outgoingTemplate = "Tài khoản vừa trừ {amount}",
                readContent = true
            )
        )
    }

    @Test
    fun `converts quadrillion and quintillion amounts with ty cycles`() {
        assertEquals(
            "một triệu tỷ đồng",
            VietnameseNumberReader.toVietnameseWords(1_000_000_000_000_000L)
        )
        assertEquals(
            "một tỷ tỷ đồng",
            VietnameseNumberReader.toVietnameseWords(1_000_000_000_000_000_000L)
        )
    }

    @Test
    fun `uses default outgoing template when outgoingTemplate is blank`() {
        val outgoing = ParsedNotification(
            eventType = NotificationEventType.OUTGOING,
            bankCode = "VCB",
            appName = "Vietcombank",
            packageName = "com.VCB",
            amountVnd = 50_000L,
            title = "Biến động số dư",
            note = null,
            rawText = "TK -50,000 VND"
        )

        val expected = AppSettings.DEFAULT_OUTGOING_TEMPLATE
            .replace("{amount}", "năm mươi nghìn đồng")
            .replace("{bank}", "Vietcombank")

        assertEquals(
            expected,
            VietnameseNumberReader.formatNotificationSpeech(
                parsed = outgoing,
                incomingTemplate = "Đã nhận {amount}",
                outgoingTemplate = "   ",
                readContent = false
            )
        )
    }
}
