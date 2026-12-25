package com.music.bitchord

import com.music.bitchord.themes.ThemeFormat
import com.music.bitchord.themes.isBlank
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * El bloque `art` de un tema: que se lea, que sea opcional y que un campo que
 * esta version todavia no conoce no rompa el tema entero.
 */
class ThemeArtTest {

    private val base = """{"format":1,"name":"Prueba","colors":{"primary":"#FF0000"}}"""

    @Test
    fun sin_arte_no_hay_nada_que_pintar() {
        assertTrue(ThemeFormat.parse(base).getOrThrow().art.isBlank())
    }

    @Test
    fun el_arte_se_lee_del_json() {
        val text = """
            {"format":1,"name":"Prueba","colors":{"primary":"#FF0000"},
             "art":{"gradient":{"from":"#000000","to":"#111111","angle":90},
                    "ornaments":[{"kind":"flower","color":"#FF2D6F","x":0.8,"y":0.1,"size":0.06}],
                    "bulbs":{"color":"#FF5FA2","side":"left","spacing":0.03}}}
        """.trimIndent()
        val art = ThemeFormat.parse(text).getOrThrow().art
        assertFalse(art.isBlank())
        assertTrue(art.gradient?.angle == 90f)
        assertEquals(1, art.ornaments.size)
        assertEquals("left", art.bulbs?.side)
    }

    @Test
    fun un_campo_de_arte_desconocido_no_rompe_el_tema() {
        val text = """
            {"format":1,"name":"Prueba","colors":{"primary":"#FF0000"},
             "art":{"holograma":true,"gradient":{"from":"#000000","to":"#111111"}}}
        """.trimIndent()
        assertFalse(ThemeFormat.parse(text).getOrThrow().art.isBlank())
    }
}
