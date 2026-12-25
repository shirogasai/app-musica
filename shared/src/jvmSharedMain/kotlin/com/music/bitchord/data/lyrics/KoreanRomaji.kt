package com.music.bitchord.data.lyrics

import net.crizin.KoreanCharacter
import net.crizin.KoreanRomanizer

/**
 * Hangul a romaji, con las reglas de pronunciacion aplicadas antes de convertir.
 *
 * La conversion letra por letra no sirve para cantar: en coreano el sonido de una
 * silaba cambia segun la que viene (enlace, nasalizacion, tensificacion,
 * palatalizacion), y una letra que lee bien pero no suena como el cantante no
 * sirve de nada. La libreria `korean-romanizer` (MIT, 48 KB, sin dependencias)
 * aplica esas reglas y devuelve la romanizacion oficial.
 *
 * Limite honesto: depende de donde corta las palabras, asi que en algunas frases
 * puede errar una silaba. Cuando se detecten casos en canciones reales, se
 * agregan a la tabla de correcciones por palabra; por eso todo pasa por aca y no
 * se llama a la libreria desde la pantalla.
 */
object KoreanRomaji {

    /** True si el texto trae al menos una silaba hangul. */
    fun hasHangul(text: String): Boolean = text.any { c ->
        c in '\uAC00'..'\uD7A3' || c in '\u1100'..'\u11FF' || c in '\u3130'..'\u318F'
    }

    /**
     * Translitera [text] a romaji. Lo que no es hangul queda como esta.
     *
     * [assimilation] elige entre asimilacion progresiva y regresiva cuando las
     * dos son posibles (신라면: "Sillamyeon" o "Sinnamyeon"). La regresiva es la
     * que usa la norma por defecto.
     */
    fun convert(
        text: String,
        assimilation: KoreanCharacter.ConsonantAssimilation =
            KoreanCharacter.ConsonantAssimilation.Regressive,
    ): String {
        if (!hasHangul(text)) return text
        return try {
            KoreanRomanizer.romanize(text, assimilation)
        } catch (_: Throwable) {
            // Una letra nunca debe romper la pantalla: si la libreria falla, se
            // muestra el original.
            text
        }
    }
}
