package com.tuan.tingting.speech

import org.junit.Assert.assertEquals
import org.junit.Test

class ChimeSoundTest {

    @Test
    fun `fromCode resolves known chimes and falls back to TING_TING`() {
        assertEquals(ChimeSound.TING_TING, ChimeSound.fromCode("ting_ting"))
        assertEquals(ChimeSound.CASH_REGISTER, ChimeSound.fromCode("keng_keng"))
        assertEquals(ChimeSound.SOFT_CHIME, ChimeSound.fromCode("soft"))
        assertEquals(ChimeSound.PING_SINGLE, ChimeSound.fromCode("ping"))
        assertEquals(ChimeSound.CUSTOM, ChimeSound.fromCode("custom"))
        assertEquals(ChimeSound.TING_TING, ChimeSound.fromCode(null))
        assertEquals(ChimeSound.TING_TING, ChimeSound.fromCode("unknown"))
    }
}
