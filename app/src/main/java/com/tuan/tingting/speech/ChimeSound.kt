package com.tuan.tingting.speech

enum class ChimeSound(val code: String, val label: String) {
    TING_TING("ting_ting", "Ting Ting"),
    CASH_REGISTER("keng_keng", "Keng Keng"),
    SOFT_CHIME("soft", "Êm dịu"),
    PING_SINGLE("ping", "Bíp ngắn"),
    CUSTOM("custom", "Âm thanh riêng");

    companion object {
        val builtIn: List<ChimeSound> = listOf(
            TING_TING,
            CASH_REGISTER,
            SOFT_CHIME,
            PING_SINGLE
        )

        fun fromCode(code: String?): ChimeSound {
            return entries.firstOrNull { it.code == code } ?: TING_TING
        }
    }
}
