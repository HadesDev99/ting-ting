package com.tuan.tingting.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TransferParserEngineTest {

    private val engine = TransferParserEngine()

    @Test
    fun `parses Vietcombank incoming notification`() {
        val result = engine.parse(
            packageName = "com.VCB",
            title = "Biến động số dư",
            text = "TK 1234567890 +150,000 VND lúc 27-11-2026 10:30:15. SD 5,200,000 VND. ND: NGUYEN VAN A chuyen tien com"
        )
        assertNotNull(result)
        assertEquals("VCB", result!!.bankCode)
        assertEquals(150_000L, result.amountVnd)
        assertEquals("NGUYEN VAN A chuyen tien com", result.note)
    }

    @Test
    fun `parses MB Bank notification and strips technical ref prefix`() {
        val result = engine.parse(
            packageName = "com.mbmobile",
            title = "Thông báo biến động số dư",
            text = "TK 0912345678 | GD: +250,000 VND | 27/11/2026 10:30 | SD: 1,500,000 VND | ND: MBVCB.123456.789012.tra tien cafe"
        )
        assertNotNull(result)
        assertEquals("MB", result!!.bankCode)
        assertEquals(250_000L, result.amountVnd)
        assertEquals("tra tien cafe", result.note)
    }

    @Test
    fun `parses Techcombank incoming notification`() {
        val result = engine.parse(
            packageName = "vn.com.techcombank.bb.app",
            title = "Techcombank",
            text = "+ 85,000 VND Tài khoản: 1903666888999 Nội dung: Thanh toan don hang"
        )
        assertNotNull(result)
        assertEquals("TCB", result!!.bankCode)
        assertEquals(85_000L, result.amountVnd)
        assertEquals("Thanh toan don hang", result.note)
    }

    @Test
    fun `parses BIDV incoming notification`() {
        val result = engine.parse(
            packageName = "com.vnpay.bidv",
            title = "BIDV SmartBanking",
            text = "TK 123xxxx890 +500,000 VND luc 27/11/2026. So du: 2,000,000 VND. Noi dung: CK tra tien com"
        )
        assertNotNull(result)
        assertEquals("BIDV", result!!.bankCode)
        assertEquals(500_000L, result.amountVnd)
        assertEquals("CK tra tien com", result.note)
    }

    @Test
    fun `parses VietinBank incoming notification`() {
        val result = engine.parse(
            packageName = "com.vietinbank.ipay",
            title = "VietinBank iPay",
            text = "TK 101xxxx890 +350.000 VND. So du: 10.000.000 VND. ND: Ban tra sua"
        )
        assertNotNull(result)
        assertEquals("VTB", result!!.bankCode)
        assertEquals(350_000L, result.amountVnd)
        assertEquals("Ban tra sua", result.note)
    }

    @Test
    fun `parses ACB, TPBank, and VPBank incoming notifications`() {
        val acb = engine.parse(
            packageName = "mobile.acb.com.vn",
            title = "ACB ONE",
            text = "Tài khoản 123456 đã cộng +95,000 VND. Số dư hiện tại: 2,000,000 VND. Nội dung: Thanh toan QR"
        )
        assertEquals(95_000L, acb?.amountVnd)
        assertEquals("Thanh toan QR", acb?.note)

        val tpb = engine.parse(
            packageName = "com.tpb.mb.gprsandroid",
            title = "TPBank",
            text = "TK 0123456789: +200.000 VND. ND: Mua banh mi"
        )
        assertEquals(200_000L, tpb?.amountVnd)
        assertEquals("Mua banh mi", tpb?.note)

        val vpb = engine.parse(
            packageName = "com.vnpay.vpbankonline",
            title = "VPBank NEO",
            text = "TK 123456789 vừa nhận +450,000 VND. Nội dung: Coc ban tiec"
        )
        assertEquals(450_000L, vpb?.amountVnd)
        assertEquals("Coc ban tiec", vpb?.note)
    }

    @Test
    fun `parses MoMo and ZaloPay incoming notifications`() {
        val momo = engine.parse(
            packageName = "com.mservice.momotransfer",
            title = "Bạn nhận được tiền!",
            text = "Nguyễn Văn A vừa chuyển 100.000đ cho bạn. Lời nhắn: Tiền trà đá"
        )
        assertNotNull(momo)
        assertEquals("MOMO", momo!!.bankCode)
        assertEquals(100_000L, momo.amountVnd)
        assertEquals("Tiền trà đá", momo.note)

        val zalo = engine.parse(
            packageName = "vn.com.vng.zalopay",
            title = "Nhận tiền thành công",
            text = "Bạn vừa nhận được 75.000đ từ Lê Văn C"
        )
        assertNotNull(zalo)
        assertEquals("ZALOPAY", zalo!!.bankCode)
        assertEquals(75_000L, zalo.amountVnd)
        assertEquals("Từ Lê Văn C", zalo.note)
    }

    @Test
    fun `prefers bigText over truncated text and handles generic bank package`() {
        val result = engine.parse(
            packageName = "com.example.custombank",
            title = "Custom Bank",
            text = "TK 998877...",
            bigText = "TK 998877 +1.250.000 đ lúc 12:00. Nội dung: Thanh toan hoa don 12"
        )
        assertNotNull(result)
        assertEquals("OTHER", result!!.bankCode)
        assertEquals(1_250_000L, result.amountVnd)
        assertEquals("Thanh toan hoa don 12", result.note)
    }

    @Test
    fun `rejects outgoing transfers, OTPs, and promotions`() {
        val outgoingMinus = engine.parse(
            packageName = "com.VCB",
            title = "Biến động số dư",
            text = "TK 1234567890 -150,000 VND lúc 27-11-2026. SD 5,000,000 VND. ND: Chuyen tien"
        )
        assertNull(outgoingMinus)

        val outgoingText = engine.parse(
            packageName = "com.mservice.momotransfer",
            title = "Chuyển tiền thành công",
            text = "Bạn đã chuyển 100.000đ cho Nguyễn Văn B"
        )
        assertNull(outgoingText)

        val otp = engine.parse(
            packageName = "com.VCB",
            title = "Mã xác thực OTP",
            text = "Mã OTP của bạn là 482910 cho giao dịch 200,000 VND. Không chia sẻ mã này."
        )
        assertNull(otp)

        val promo = engine.parse(
            packageName = "com.mservice.momotransfer",
            title = "Ưu đãi cuối tuần!",
            text = "Hoàn tiền lên tới 500.000đ khi thanh toán hóa đơn điện nước."
        )
        assertNull(promo)
    }

    @Test
    fun `parseWithRule supports incoming and outgoing mode`() {
        val rule = AppNotificationRule(
            packageName = "com.VCB",
            appName = "Vietcombank",
            isEnabled = true,
            mode = NotificationMode.INCOMING_AND_OUTGOING
        )

        val outgoing = engine.parseWithRule(
            rule = rule,
            title = "Biến động số dư",
            text = "TK 1234567890 -120,000 VND lúc 27-11-2026. SD 4,880,000 VND. ND: Mua nguyen lieu"
        )
        assertNotNull(outgoing)
        assertEquals(NotificationEventType.OUTGOING, outgoing!!.eventType)
        assertEquals(120_000L, outgoing.amountVnd)
        assertEquals("Mua nguyen lieu", outgoing.note)

        val incoming = engine.parseWithRule(
            rule = rule,
            title = "Biến động số dư",
            text = "TK 1234567890 +300,000 VND lúc 27-11-2026. ND: Khach ban 1"
        )
        assertNotNull(incoming)
        assertEquals(NotificationEventType.INCOMING, incoming!!.eventType)
        assertEquals(300_000L, incoming.amountVnd)
    }

    @Test
    fun `parseWithRule supports all notifications mode and respects OTP block`() {
        val rule = AppNotificationRule(
            packageName = "com.grabtaxi.passenger",
            appName = "GrabMerchant",
            isEnabled = true,
            mode = NotificationMode.ALL_NOTIFICATIONS
        )

        val order = engine.parseWithRule(
            rule = rule,
            title = "Đơn hàng mới #GF-102",
            text = "Khách đặt 2 trà sữa trân châu"
        )
        assertNotNull(order)
        assertEquals(NotificationEventType.GENERAL, order!!.eventType)
        assertEquals("GrabMerchant", order.appName)
        assertEquals("Khách đặt 2 trà sữa trân châu", order.note)

        val otpBlocked = engine.parseWithRule(
            rule = rule,
            title = "Mã xác thực",
            text = "Mã OTP của bạn là 991122",
            blockOtp = true
        )
        assertNull(otpBlocked)
    }

    @Test
    fun `parseWithRule supports keyword filter and exclude keywords`() {
        val rule = AppNotificationRule(
            packageName = "com.zing.zalo",
            appName = "Zalo",
            isEnabled = true,
            mode = NotificationMode.KEYWORD_FILTER,
            includeKeywords = listOf("chuyển khoản", "đơn mới"),
            excludeKeywords = listOf("spam")
        )

        val matched = engine.parseWithRule(
            rule = rule,
            title = "Khách bàn 4",
            text = "Anh ơi em có đơn mới cần giao ngay"
        )
        assertNotNull(matched)
        assertEquals(NotificationEventType.GENERAL, matched!!.eventType)

        val notMatched = engine.parseWithRule(
            rule = rule,
            title = "Nhóm gia đình",
            text = "Hôm nay ăn gì mọi người ơi"
        )
        assertNull(notMatched)

        val excluded = engine.parseWithRule(
            rule = rule,
            title = "Tin nhắn",
            text = "Có đơn mới nhưng là tin spam",
            globalExcludeKeywords = listOf("quảng cáo")
        )
        assertNull(excluded)
    }

    @Test
    fun `known banks are opt-in by default`() {
        assertTrue(KnownBanks.defaultEnabledPackages().isEmpty())
    }

    @Test
    fun `does not drop real incoming transfer when customer note contains global exclude keyword`() {
        val rule = AppNotificationRule(
            packageName = "com.VCB",
            appName = "Vietcombank",
            isEnabled = true,
            mode = NotificationMode.INCOMING_TRANSFER
        )

        val result = engine.parseWithRule(
            rule = rule,
            title = "Biến động số dư",
            text = "TK 1234567890 +180,000 VND lúc 28-11-2026. ND: mua voucher cafe",
            globalExcludeKeywords = listOf("quảng cáo", "khuyến mãi", "voucher")
        )
        assertNotNull(result)
        assertEquals(NotificationEventType.INCOMING, result!!.eventType)
        assertEquals(180_000L, result.amountVnd)
        assertEquals("mua voucher cafe", result.note)
    }

    @Test
    fun `ignores bare international phone numbers and thanh cong messages`() {
        val phoneResult = engine.parse(
            packageName = "com.google.android.apps.messaging",
            title = "8149",
            text = "Lien he CSKH +84912345678 de duoc ho tro"
        )
        assertNull(phoneResult)

        val successOnlyResult = engine.parse(
            packageName = "com.VCB",
            title = "Thông báo",
            text = "Dang ky goi dich vu thanh cong 200.000đ cho thue bao"
        )
        assertNull(successOnlyResult)
    }

    @Test
    fun `honors blockOtp flag and avoids false positive on hotpot while blocking security phrases`() {
        val hotpotIncoming = engine.parse(
            packageName = "com.VCB",
            title = "Biến động số dư",
            text = "TK 123456 +150,000 VND. ND: thanh toan hotpot ban 3"
        )
        assertNotNull(hotpotIncoming)
        assertEquals(150_000L, hotpotIncoming!!.amountVnd)
        assertEquals("thanh toan hotpot ban 3", hotpotIncoming.note)

        val otpText = "Ma bao mat giao dich: +200,000 VND. Khong chia se ma cho bat ky ai."
        assertNull(engine.parse("com.VCB", "Bảo mật", otpText, blockOtp = true))
        val allowedWhenUnblocked = engine.parse("com.VCB", "Bảo mật", otpText, blockOtp = false)
        assertNotNull(allowedWhenUnblocked)
        assertEquals(200_000L, allowedWhenUnblocked!!.amountVnd)

        val incomingRule = AppNotificationRule(
            packageName = "com.VCB",
            appName = "Vietcombank",
            isEnabled = true,
            mode = NotificationMode.INCOMING_TRANSFER
        )
        val otpMsg = "Ma OTP 123456 cho giao dich +250,000 VND"
        assertNull(engine.parseWithRule(incomingRule, "OTP", otpMsg, blockOtp = true))
        assertEquals(
            250_000L,
            engine.parseWithRule(incomingRule, "OTP", otpMsg, blockOtp = false)?.amountVnd
        )
    }

    @Test
    fun `does not match VND as ND note label and preserves refund lucas SDCard in notes`() {
        val balanceOnly = engine.parse(
            packageName = "com.VCB",
            title = "Biến động số dư",
            text = "TK 123456 +100,000 VND - SD: 85,000,000 VND"
        )
        assertNotNull(balanceOnly)
        assertEquals(100_000L, balanceOnly!!.amountVnd)
        assertNull(balanceOnly.note)

        val refundNote = engine.parse(
            packageName = "com.VCB",
            title = "Biến động số dư",
            text = "TK 123456 +120,000 VND. ND: tien refund ban 2"
        )
        assertEquals("tien refund ban 2", refundNote?.note)

        val lucasNote = engine.parse(
            packageName = "com.VCB",
            title = "Biến động số dư",
            text = "TK 123456 +120,000 VND. ND: gap anh lucas"
        )
        assertEquals("gap anh lucas", lucasNote?.note)

        val sdCardNote = engine.parse(
            packageName = "com.VCB",
            title = "Biến động số dư",
            text = "TK 123456 +120,000 VND. ND: mua the SDCard"
        )
        assertEquals("mua the SDCard", sdCardNote?.note)

        val trailingMetadataStripped = engine.parse(
            packageName = "com.VCB",
            title = "Biến động số dư",
            text = "TK 123456 +120,000 VND. ND: Tra sua ban 2 SD: 5,000,000 VND"
        )
        assertEquals("Tra sua ban 2", trailingMetadataStripped?.note)
    }

    @Test
    fun `rejects non-currency numbers rates phone segments and bare dash numbers`() {
        assertNull(engine.parse("com.VCB", "Lãi suất", "Lai suat tiet kiem +1.5000%/năm"))
        assertNull(engine.parse("com.VCB", "Liên hệ", "Goi tong dai +84.909.1234"))
        assertNull(engine.parse("com.VCB", "Điểm thưởng", "Ban vua nhan +500 điểm"))
        assertNull(engine.parse("com.VCB", "Đơn hàng", "Shop dat +1000 đơn"))
        assertNull(engine.parse("com.VCB", "Điểm thưởng", "Tang +2,000 điểm tich luy"))
        assertNull(engine.parse("com.VCB", "Hóa đơn", "Tổng cộng: 350,000 VND"))

        val incomingWithHotline = engine.parse(
            packageName = "com.VCB",
            title = "Biến động số dư",
            text = "Da nhan 100,000 VND. Ho tro hotline 1900 - 545413"
        )
        assertNotNull(incomingWithHotline)
        assertEquals(100_000L, incomingWithHotline!!.amountVnd)

        val inOutRule = AppNotificationRule(
            packageName = "com.VCB",
            appName = "Vietcombank",
            isEnabled = true,
            mode = NotificationMode.INCOMING_AND_OUTGOING
        )
        assertNull(engine.parseWithRule(inOutRule, "Thông báo", "Lich bao tri - 2026 he thong"))
        assertNull(engine.parseWithRule(inOutRule, "Đơn hàng", "Don hang - 102 dang xu ly"))
        assertNull(engine.parseWithRule(inOutRule, "Tra cứu", "Ma GD - 202611270001"))
        assertNull(engine.parseWithRule(inOutRule, "Liên hệ", "hotline 1900 - 545413"))
    }

    @Test
    fun `parses optional two-digit decimal fractions cleanly`() {
        val bareDecimal = engine.parse(
            packageName = "com.VCB",
            title = "Biến động số dư",
            text = "TK 123456 +500.00 VND. ND: Phi dich vu"
        )
        assertEquals(500L, bareDecimal?.amountVnd)

        val formattedDecimal = engine.parse(
            packageName = "com.VCB",
            title = "Biến động số dư",
            text = "TK 123456 +100,000.00đ. ND: Thanh toan"
        )
        assertEquals(100_000L, formattedDecimal?.amountVnd)

        val senderDecimal = engine.parse(
            packageName = "com.mservice.momotransfer",
            title = "Nhận tiền",
            text = "Nguyễn Văn A vừa chuyển 250.00 VND cho bạn"
        )
        assertEquals(250L, senderDecimal?.amountVnd)
    }

    @Test
    fun `blocks promo with strong incoming wording unless explicit plus or minus amount exists`() {
        val promoOpenCard = engine.parse(
            packageName = "com.VCB",
            title = "Ưu đãi đặc biệt",
            text = "Ưu đãi hấp dẫn! Bạn sẽ nhận được 500.000đ khi mở thẻ tín dụng mới."
        )
        assertNull(promoOpenCard)

        val promoVoucher = engine.parse(
            packageName = "com.mservice.momotransfer",
            title = "Khuyến mãi",
            text = "Khuyến mãi: Bạn vừa nhận 100.000đ voucher mua sắm"
        )
        assertNull(promoVoucher)

        val inOutRule = AppNotificationRule(
            packageName = "com.VCB",
            appName = "Vietcombank",
            isEnabled = true,
            mode = NotificationMode.INCOMING_AND_OUTGOING
        )
        val outgoingWithVoucherNote = engine.parseWithRule(
            rule = inOutRule,
            title = "Biến động số dư",
            text = "-180,000 VND ND: mua voucher cafe"
        )
        assertNotNull(outgoingWithVoucherNote)
        assertEquals(NotificationEventType.OUTGOING, outgoingWithVoucherNote!!.eventType)
        assertEquals(180_000L, outgoingWithVoucherNote.amountVnd)
        assertEquals("mua voucher cafe", outgoingWithVoucherNote.note)
    }

    @Test
    fun `parses newly added outgoing keywords in incoming and outgoing mode`() {
        val rule = AppNotificationRule(
            packageName = "com.VCB",
            appName = "Vietcombank",
            isEnabled = true,
            mode = NotificationMode.INCOMING_AND_OUTGOING
        )

        val transferSuccess = engine.parseWithRule(
            rule = rule,
            title = "Thông báo",
            text = "Chuyển khoản thành công 200.000đ tới TK 987654"
        )
        assertEquals(NotificationEventType.OUTGOING, transferSuccess?.eventType)
        assertEquals(200_000L, transferSuccess?.amountVnd)

        val billPayment = engine.parseWithRule(
            rule = rule,
            title = "Thông báo",
            text = "Thanh toán hóa đơn 150.000đ thành công"
        )
        assertEquals(NotificationEventType.OUTGOING, billPayment?.eventType)
        assertEquals(150_000L, billPayment?.amountVnd)

        val debitTx = engine.parseWithRule(
            rule = rule,
            title = "Thông báo",
            text = "Giao dịch trừ 50,000 VND tại POS"
        )
        assertEquals(NotificationEventType.OUTGOING, debitTx?.eventType)
        assertEquals(50_000L, debitTx?.amountVnd)
    }
}
