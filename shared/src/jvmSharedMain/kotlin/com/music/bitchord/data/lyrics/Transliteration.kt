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

    /**
     * La romanizacion que se puede mostrar de verdad, o null si esta linea no
     * lleva.
     *
     * No alcanza con que el motor devuelva algo: si el resultado conserva un
     * solo caracter de la escritura original (un kanji, que no es silabario y
     * por lo tanto no se puede leer sin diccionario; una linea que ya venia
     * mezclada en el LRC), entonces no hay romaji. Esa linea se muestra tal
     * como vino. Nunca una linea con dos escrituras adentro.
     */
    fun romajiLine(text: String): RomajiLine? {
        if (scriptOf(text) == Script.NONE) return null
        val crudo = toRomaji(text) ?: return null
        if (crudo.isBlank() || crudo == text) return null
        if (conservaEscrituraOriginal(crudo)) return null
        val limpio = sinDuplicadoEnParentesis(crudo)
        if (limpio.isBlank() || limpio == text) return null
        return RomajiLine(romaji = limpio, original = text)
    }

    /** True si [text] trae algun caracter que no es latin: kana, hangul o han. */
    fun conservaEscrituraOriginal(text: String): Boolean = text.any { c ->
        c in '\u3041'..'\u30FF' || c in '\uAC00'..'\uD7A3' ||
            c in '\u1100'..'\u11FF' || c in '\u3130'..'\u318F' ||
            c in '\u4E00'..'\u9FFF' || c in '\u3400'..'\u4DBF' || c == '\u3005'
    }

    /**
     * "saranghae (saranghae)" queda "saranghae". Hay LRC coreanos que ya traen
     * el romaji entre parentesis al final de la linea; al transliterar
     * quedaria repetido, asi que se cae el parentesis cuando dice lo mismo.
     */
    private val parentesisFinal = Regex("""\s*[\(\[\{]([^\)\]\}]*)[\)\]\}]\s*\z""")

    private fun sinDuplicadoEnParentesis(romaji: String): String {
        val m = parentesisFinal.find(romaji) ?: return romaji
        val dentro = m.groupValues[1].trim()
        if (dentro.isEmpty()) return romaji
        if (conservaEscrituraOriginal(dentro)) return romaji
        val fuera = romaji.substring(0, m.range.first).trim()
        if (fuera.isEmpty()) return romaji
        return if (normalizado(fuera) == normalizado(dentro)) fuera else romaji
    }

    private fun normalizado(texto: String): String =
        texto.lowercase().filter { it.isLetterOrDigit() }

    /** Lo que la pantalla necesita para poner el romaji arriba y el original abajo. */
    data class RomajiLine(val romaji: String, val original: String)
}
