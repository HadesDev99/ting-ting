package com.tuan.tingting.util

import com.tuan.tingting.data.local.TransactionEntity
import com.tuan.tingting.parser.NotificationEventType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportFormatterTest {

    @Test
    fun buildShiftSummaryText_summarizesRealTransactionsAndIgnoresTests() {
        val transactions = listOf(
            TransactionEntity(
                id = 1,
                bankCode = "VCB",
                bankName = "Vietcombank",
                packageName = "com.VCB",
                amountVnd = 250_000L,
                note = "Ban 1",
                rawText = "SD TK +250,000",
                spokenText = "Nhan duoc 250 nghin dong",
                timestampMillis = 1_700_000_000_000L,
                isTest = false,
                eventType = NotificationEventType.INCOMING.code
            ),
            TransactionEntity(
                id = 2,
                bankCode = "MB",
                bankName = "MB Bank",
                packageName = "com.mbmobile",
                amountVnd = 50_000L,
                note = "Mua da",
                rawText = "GD -50,000",
                spokenText = "Da chi 50 nghin dong",
                timestampMillis = 1_700_000_100_000L,
                isTest = false,
                eventType = NotificationEventType.OUTGOING.code
            ),
            TransactionEntity(
                id = 3,
                bankCode = "TEST",
                bankName = "Doc thu",
                packageName = "com.tuan.tingting",
                amountVnd = 150_000L,
                note = "Thu",
                rawText = "Test",
                spokenText = "Test",
                timestampMillis = 1_700_000_200_000L,
                isTest = true,
                eventType = NotificationEventType.INCOMING.code
            )
        )

        val summary = ReportFormatter.buildShiftSummaryText("Hôm nay", transactions, 1_700_000_300_000L)

        assertTrue(summary.contains("CHỐT CA TING TING (Hôm nay)"))
        assertTrue(summary.contains("Tiền vào (1 GD): 250.000 đ"))
        assertTrue(summary.contains("Tiền ra (1 GD): 50.000 đ"))
        assertTrue(summary.contains("Thực nhận: 200.000 đ"))
        assertFalse(summary.contains("Doc thu"))
    }

    @Test
    fun buildCsv_startsWithUtf8Bom_escapesQuotesCommas_andSkipsTests() {
        val transactions = listOf(
            TransactionEntity(
                id = 1,
                bankCode = "VCB",
                bankName = "Vietcombank",
                packageName = "com.VCB",
                amountVnd = 120_000L,
                note = "Tra sua, \"ban 2\"",
                rawText = "Line1\nLine2",
                spokenText = "spoken",
                timestampMillis = 1_700_000_000_000L,
                isTest = false,
                eventType = NotificationEventType.INCOMING.code
            ),
            TransactionEntity(
                id = 2,
                bankCode = "TEST",
                bankName = "Doc thu",
                packageName = "com.tuan.tingting",
                amountVnd = 150_000L,
                note = "ignored",
                rawText = "ignored",
                spokenText = "ignored",
                timestampMillis = 1_700_000_050_000L,
                isTest = true,
                eventType = NotificationEventType.INCOMING.code
            )
        )

        val csv = ReportFormatter.buildCsv(transactions)

        assertTrue(csv.startsWith("\uFEFFThoi gian,Ngan hang / Ung dung,Loai,So tien (VND),Noi dung,Tin goc\r\n"))
        assertTrue(csv.contains("\"Tra sua, \"\"ban 2\"\"\""))
        assertTrue(csv.contains("\"Line1\nLine2\""))
        assertFalse(csv.contains("Doc thu"))
    }

    @Test
    fun escapeCsv_and_buildCsv_neutralizeSpreadsheetFormulaPrefixes() {
        assertEquals("'=SUM(A1:A2)", ReportFormatter.escapeCsv("=SUM(A1:A2)"))
        assertEquals("\"'+150,000 VND\"", ReportFormatter.escapeCsv("+150,000 VND"))
        assertEquals("\"'-50,000 VND\"", ReportFormatter.escapeCsv("-50,000 VND"))
        assertEquals("'@IMPORTXML", ReportFormatter.escapeCsv("@IMPORTXML"))
        assertEquals("'\t123", ReportFormatter.escapeCsv("\t123"))
        assertEquals("\"'\r123\"", ReportFormatter.escapeCsv("\r123"))

        val tx = TransactionEntity(
            id = 1,
            bankCode = "VCB",
            bankName = "Vietcombank",
            packageName = "com.VCB",
            amountVnd = 180_000L,
            note = "=cmd|' /C calc'!A0",
            rawText = "+180,000 VND ND: =1+1",
            spokenText = "spoken",
            timestampMillis = 1_700_000_000_000L,
            isTest = false,
            eventType = NotificationEventType.INCOMING.code
        )
        val csv = ReportFormatter.buildCsv(listOf(tx))
        assertTrue(csv.contains("'=cmd|' /C calc'!A0"))
        assertTrue(csv.contains("\"'+180,000 VND ND: =1+1\""))
    }
}
