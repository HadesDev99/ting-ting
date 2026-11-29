package com.tuan.tingting.data.preferences

import com.tuan.tingting.speech.ChimeSound
import com.tuan.tingting.util.QuietHoursSchedule

data class AppSettings(
    val isEnabled: Boolean = true,
    val playChime: Boolean = true,
    val chimeSoundCode: String = ChimeSound.TING_TING.code,
    val customChimePath: String? = null,
    val customChimeName: String? = null,
    val readNote: Boolean = true,
    val speechRate: Float = 1.0f,
    val autoBoostVolume: Boolean = false,
    val targetVolumePercent: Int = 75,
    val speechTemplate: String = DEFAULT_TEMPLATE,
    val outgoingTemplate: String = DEFAULT_OUTGOING_TEMPLATE,
    val blockOtp: Boolean = true,
    val pauseDuringCalls: Boolean = true,
    val quietHoursEnabled: Boolean = false,
    val quietStartMinutes: Int = QuietHoursSchedule.DEFAULT_START_MINUTES,
    val quietEndMinutes: Int = QuietHoursSchedule.DEFAULT_END_MINUTES,
    val globalExcludeKeywords: String = DEFAULT_GLOBAL_EXCLUDE,
    val keepForegroundService: Boolean = true
) {
    companion object {
        const val DEFAULT_TEMPLATE = "Đã nhận {amount}"
        const val DEFAULT_OUTGOING_TEMPLATE = "Tài khoản vừa trừ {amount}"
        const val DEFAULT_GLOBAL_EXCLUDE = "quảng cáo, khuyến mãi, voucher"
    }
}
