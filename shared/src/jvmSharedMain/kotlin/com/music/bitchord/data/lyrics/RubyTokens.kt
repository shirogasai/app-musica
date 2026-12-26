package com.music.bitchord.data.lyrics

/**
 * Una pieza de la linea con su lectura, para el ruby.
 *
 * [base] es lo que se lee (un caracter japones, una silaba hangul, o una
 * palabra entera en latin). [lectura] es lo que va chiquito ARRIBA de eso, y es
 * null cuando no hay nada que poner: un kanji sin diccionario de lecturas, un
 * numero, una palabra que ya esta en latin.
 */
data class RubyToken(val base: String, val lectura: String? = null)

/**
 * Parte una linea de letra en las piezas que llevan ruby.
 *
 * La regla es la de la app que Shiro puso de ejemplo: cada caracter lleva su
 * lectura encima, chiquita, alineada con el. Por eso el japones se corta por
 * mora (la kana mas su kana chica y sus alargues: きょ es una pieza, no dos) y
 * el coreano por silaba, que es donde el hangul ya trae su sonido completo.
 *
 * Lo que no es silabario queda entero y sin lectura: los kanji (hasta que haya
 * diccionario), el latin, los numeros y la puntuacion. Nunca se mezcla una
 * lectura adentro de la escritura: o va arriba, o no va.
 */
object RubyTokens {

    private const val KANA_CHICA = "ゃゅょぁぃぅぇぉゎゃゅょャュョァィゥェォヮ"

    fun of(text: String): List<RubyToken> {
        if (text.isEmpty()) return emptyList()
        // Japones: la lectura sale del diccionario (Kuromoji), que corta la
        // linea en palabras. Sin el, un kanji no tiene lectura posible.
        if (text.any { esKana(it) || esKanji(it) }) {
            conDiccionario(text)?.let { if (it.isNotEmpty()) return it }
            return porSilabario(text)
        }
        // Coreano: se romaniza palabra por palabra, que es donde las reglas de
        // pronunciacion (enlace, nasalizacion) tienen sentido completo.
        if (text.any { esHangul(it) }) return coreanoPorPalabra(text)
        return listOf(RubyToken(text))
    }

    /**
     * El coreano, una pieza por palabra. Se romaniza la palabra entera y no
     * silaba por silaba: "줄래" es "jullae", no "ju llae", porque el sonido de
     * una silaba depende de la que viene.
     */
    private fun coreanoPorPalabra(text: String): List<RubyToken> {
        val salida = ArrayList<RubyToken>()
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c.isWhitespace()) {
                salida += RubyToken(c.toString())
                i++
                continue
            }
            var j = i
            while (j < text.length && !text[j].isWhitespace()) j++
            val palabra = text.substring(i, j)
            val lectura = KoreanRomaji.convert(palabra).lowercase()
            salida += RubyToken(palabra, lectura.takeIf { it.isNotBlank() && it != palabra })
            i = j
        }
        return salida
    }

    /**
     * La linea partida por el diccionario: una pieza por palabra, con la lectura
     * de esa palabra arriba. Las palabras que son solo kana se vuelven a cortar
     * por mora para que el ruby quede caracter por caracter, como el resto.
     */
    private fun conDiccionario(text: String): List<RubyToken>? {
        val piezas = LecturaJaponesa.piezas(text) ?: return null
        val salida = ArrayList<RubyToken>(piezas.size)
        var cursor = 0
        for ((superficie, lectura) in piezas) {
            val donde = text.indexOf(superficie, cursor)
            if (donde < 0) continue
            if (donde > cursor) salida += RubyToken(text.substring(cursor, donde))
            cursor = donde + superficie.length
            salida += if (lectura == null) RubyToken(superficie) else RubyToken(superficie, lectura)
        }
        if (cursor < text.length) salida += RubyToken(text.substring(cursor))
        return salida
    }

    private fun porSilabario(text: String): List<RubyToken> {
        if (text.isEmpty()) return emptyList()
        val salida = ArrayList<RubyToken>(text.length)
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                c.isWhitespace() -> {
                    salida += RubyToken(c.toString())
                    i++
                }

                esKana(c) -> {
                    var j = i + 1
                    if (j < text.length && KANA_CHICA.indexOf(text[j]) >= 0) j++
                    while (j < text.length && text[j] == 'ー') j++
                    val mora = text.substring(i, j)
                    val lectura = KanaRomaji.convert(mora)
                    salida += RubyToken(mora, lectura.takeIf { it.isNotBlank() && it != mora })
                    i = j
                }

                esHangul(c) -> {
                    val uno = c.toString()
                    val lectura = KoreanRomaji.convert(uno).lowercase()
                    salida += RubyToken(uno, lectura.takeIf { it.isNotBlank() && it != uno })
                    i++
                }

                else -> {
                    var j = i
                    while (j < text.length) {
                        val d = text[j]
                        if (d.isWhitespace() || esKana(d) || esHangul(d)) break
                        j++
                    }
                    salida += RubyToken(text.substring(i, j))
                    i = j
                }
            }
        }
        return salida
    }

    private fun esKana(c: Char): Boolean = c in '\u3041'..'\u30FF' && c != 'ー'

    private fun esKanji(c: Char): Boolean =
        c in '\u4E00'..'\u9FFF' || c in '\u3400'..'\u4DBF' || c == '\u3005' || c == '\u3006'

    private fun esHangul(c: Char): Boolean =
        c in '\uAC00'..'\uD7A3' || c in '\u1100'..'\u11FF' || c in '\u3130'..'\u318F'
}
