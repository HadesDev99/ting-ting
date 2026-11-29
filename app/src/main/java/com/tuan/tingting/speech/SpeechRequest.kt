package com.tuan.tingting.speech

data class SpeechRequest(
    val text: String,
    val playChime: Boolean,
    val speechRate: Float,
    val autoBoostVolume: Boolean,
    val targetVolumePercent: Int,
    val deferDuringCall: Boolean = true,
    val initialDelayMs: Long = 0L,
    val chimeSound: ChimeSound = ChimeSound.TING_TING,
    val customChimePath: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)
