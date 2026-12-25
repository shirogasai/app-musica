package com.music.bitchord

import com.music.bitchord.data.lyrics.KoreanRomaji
import com.music.bitchord.data.lyrics.Transliteration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * La puerta del romaji: que elija motor segun la escritura, que el coreano salga
 * sin hangul, y que una linea sin nada que transliterar no invente nada.
 */
class TransliterationTest {

    @Test
    fun elige_el_motor_por_la_escritura() {
        assertEquals(Transliteration.Script.JAPANESE, Transliteration.scriptOf("さくら"))
        assertEquals(Transliteration.Script.KOREAN, Transliteration.scriptOf("사랑"))
        assertEquals(Transliteration.Script.NONE, Transliteration.scriptOf("love song"))
    }

    @Test
    fun una_linea_sin_kana_ni_hangul_no_tiene_romaji() {
        assertNull(Transliteration.toRomaji("nothing to do here"))
        assertNotNull(Transliteration.toRomaji("さくら"))
    }

    @Test
    fun el_coreano_sale_sin_hangul() {
        val romaji = KoreanRomaji.convert("사랑해")
        assertTrue("no deberia quedar hangul en '$romaji'", !KoreanRomaji.hasHangul(romaji))
        assertTrue(romaji.isNotBlank())
    }

    @Test
    fun el_coreano_respeta_lo_que_no_es_hangul() {
        val romaji = KoreanRomaji.convert("사랑 love")
        assertTrue(romaji.contains("love"))
    }

    @Test
    fun el_japones_pasa_por_la_misma_puerta() {
        assertEquals("sakura", Transliteration.toRomaji("さくら"))
    }
}
