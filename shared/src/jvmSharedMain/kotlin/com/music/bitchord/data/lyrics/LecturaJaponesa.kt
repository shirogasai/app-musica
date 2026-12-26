package com.music.bitchord.data.lyrics

import com.atilika.kuromoji.ipadic.Tokenizer

/**
 * De donde salen las lecturas de los kanji.
 *
 * Un kanji no se puede romanizar mirandolo: 今日 se lee "kyou", 昨日 se lee
 * "kinou", y el mismo caracter cambia de lectura segun la frase. Por eso hace
 * falta un analizador que corte la linea en palabras y le pregunte al
 * diccionario IPADIC como se lee cada una. Eso es Kuromoji: Java puro, Apache
 * 2.0, y el diccionario viaja adentro del APK.
 *
 * El diccionario se carga una sola vez y se queda; construir el tokenizer es lo
 * caro (medido: ~550 ms en JVM de escritorio, ~13 ms la primera linea y ~0,5 ms
 * por linea despues). Por eso el objeto es perezoso y lo construye el primer
 * verso japones que aparece en pantalla, no el arranque de la app.
 */
object LecturaJaponesa {

    private val tokenizer: Tokenizer? by lazy {
        try {
            Tokenizer()
        } catch (_: Throwable) {
            // Sin diccionario la app sigue: la linea se lee, sin ruby.
            null
        }
    }

    fun disponible(): Boolean = tokenizer != null

    /**
     * La linea partida en palabras, cada una con su lectura ya en romaji.
     *
     * Devuelve null si no hay diccionario o si algo falla: la pantalla entonces
     * usa el camino de siempre, silabario por silabario.
     */
    fun piezas(text: String): List<Pair<String, String?>>? {
        val tk = tokenizer ?: return null
        return try {
            tk.tokenize(text).mapNotNull { token ->
                val superficie = token.surface
                if (superficie.isNullOrBlank()) null else superficie to lectura(token.reading)
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun lectura(katakana: String?): String? {
        if (katakana.isNullOrBlank() || katakana == "*") return null
        val romaji = KanaRomaji.convert(katakana)
        return romaji.takeIf { it.isNotBlank() && it != katakana }
    }
}
