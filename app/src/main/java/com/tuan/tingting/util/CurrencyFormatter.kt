package com.tuan.tingting.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CurrencyFormatter {

    private val viLocale = Locale("vi", "VN")

    fun formatVnd(amount: Long): String {
        val formatter = NumberFormat.getNumberInstance(viLocale)
        return "${formatter.format(amount)} đ"
    }

    fun formatTime(timestampMillis: Long): String {
        val sdf = SimpleDateFormat("HH:mm", viLocale)
        return sdf.format(Date(timestampMillis))
    }

    fun formatDateTime(timestampMillis: Long): String {
        val sdf = SimpleDateFormat("dd/MM HH:mm", viLocale)
        return sdf.format(Date(timestampMillis))
    }
}
