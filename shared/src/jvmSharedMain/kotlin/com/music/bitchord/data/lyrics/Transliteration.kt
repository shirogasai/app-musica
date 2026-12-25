package com.music.bitchord.data.lyrics

import java.text.Normalizer

/**
 * La puerta unica del romaji: decide que motor usar segun lo que trae la linea.
 *
 * Hoy hay dos motores, japones (kana) y coreano (hangul), y los dos son locales:
 * nada sale del telefono. El dia que haya chino, tailandes o hindi, se agregan
 * aca y el resto de la app no se entera.
 *
 * Las lineas mixtas (una letra con japones y un estribillo en ingles, o coreano
 * con palabras en latin) se transliteran por tramos: lo que no es kana ni hangul
 * queda igual, y los espacios y la puntuacion se conservan, que es lo que deja
 * el resaltado por tiempo en su sitio.
 */
object Transliteration {

    enum class Script { JAPANESE, KOREAN, NONE }

    /** Que motor necesita esta linea, mirando los caracteres que trae. */
    fun scriptOf(text: String): Script {
        var kana = false
        var hangul = false
        for (c in text) {
            if (c in '\u3041'..'\u30FF' && c != 'ー') kana = true
            if (c in '\uAC00'..'\uD7A3') hangul = true
            if (kana && hangul) break
        }
        return when {
            // Una linea con los dos: manda el japones, que ademas arrastra el
            // hangul de los titulos bilingues sin partir la linea.
            kana -> Script.JAPANESE
            hangul -> Script.KOREAN
            else -> Script.NONE
        }
    }

    /**
     * El romaji de [text], con el motor que corresponda, o null si la linea no
     * tiene nada que transliterar.
     */
    fun toRomaji(text: String): String? = when (scriptOf(text)) {
        Script.JAPANESE -> KanaRomaji.convert(text)
        Script.KOREAN -> KoreanRomaji.convert(text)
        Script.NONE -> null
    }

    /**
     * La misma linea en romaji pero sin acentos, por si la letra de la cancion
     * viene con macrones (ō, ū) y la fuente elegida no los tiene.
     */
    fun stripDiacritics(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
}
