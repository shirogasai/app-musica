package com.music.bitchord

import com.music.bitchord.themes.ThemeSpec
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Que pasa con el mueble del tocadiscos cuando se aplica un tema.
 *
 * La regla que Shiro pidio: un tema que trae mueble lo enciende, y un tema que
 * no lo trae no le toca la eleccion al usuario. Lo que se prueba aca es que
 * apagar el mueble a mano sobreviva a cambiar a un tema sin mueble, y que
 * aplicar un tema con mueble lo prenda sin importar como estaba.
 */
class ThemeDeckRuleTest {

    @Test
    fun `un tema con mueble lo enciende aunque este apagado`() {
        val tema = ThemeSpec(id = "vinilo", deck = true)
        assertEquals(true, tema.deckAfterApply(current = false))
    }

    @Test
    fun `un tema con mueble lo deja encendido si ya lo estaba`() {
        val tema = ThemeSpec(id = "aguja", deck = true)
        assertEquals(true, tema.deckAfterApply(current = true))
    }

    @Test
    fun `un tema sin mueble respeta que el usuario lo haya apagado`() {
        val tema = ThemeSpec(id = "medianoche", deck = false)
        assertEquals(false, tema.deckAfterApply(current = false))
    }

    @Test
    fun `un tema sin mueble respeta que el usuario lo haya prendido`() {
        val tema = ThemeSpec(id = "neon", deck = false)
        assertEquals(true, tema.deckAfterApply(current = true))
    }

    @Test
    fun `por defecto un tema no trae mueble`() {
        assertEquals(false, ThemeSpec(id = "papel").deck)
    }
}
