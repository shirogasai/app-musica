package com.music.bitchord.data.lyrics

/**
 * Kana a romaji, escrito a mano y sin dependencias.
 *
 * La regla que manda aca es la de la letra cantada: cada silaba japonesa se
 * convierte en su propia silaba latina, sin pegar ni cortar nada, para que el
 * resaltado por linea y por tiempo siga cayendo donde cae la voz. No es una
 * traduccion ni un diccionario: es transliteracion, y lo que no es kana (kanji,
 * latin, numeros) queda tal cual.
 *
 * Cubre lo que aparece de verdad en una letra: silabarios completos, los
 * digrafos con ya/yu/yo, la っ que dobla la consonante siguiente, el ー que
 * alarga la vocal anterior, y la ん que se separa con apostrofo cuando hace
 * falta (しんよう -> shin'you, no shinyou).
 */
object KanaRomaji {

    private val digraphs: Map<String, String> = mapOf(
        // k
        "きゃ" to "kya", "きゅ" to "kyu", "きょ" to "kyo",
        "ぎゃ" to "gya", "ぎゅ" to "gyu", "ぎょ" to "gyo",
        // sh / ch / ny
        "しゃ" to "sha", "しゅ" to "shu", "しょ" to "sho",
        "じゃ" to "ja", "じゅ" to "ju", "じょ" to "jo",
        "ちゃ" to "cha", "ちゅ" to "chu", "ちょ" to "cho",
        "にゃ" to "nya", "にゅ" to "nyu", "にょ" to "nyo",
        "ひゃ" to "hya", "ひゅ" to "hyu", "ひょ" to "hyo",
        "びゃ" to "bya", "びゅ" to "byu", "びょ" to "byo",
        "ぴゃ" to "pya", "ぴゅ" to "pyu", "ぴょ" to "pyo",
        "みゃ" to "mya", "みゅ" to "myu", "みょ" to "myo",
        "りゃ" to "rya", "りゅ" to "ryu", "りょ" to "ryo",
        // vocales pequenas sueltas
        "ふぁ" to "fa", "ふぃ" to "fi", "ふぇ" to "fe", "ふぉ" to "fo",
        "てぃ" to "ti", "でぃ" to "di", "とぅ" to "tu", "どぅ" to "du",
        "うぇ" to "we", "うぃ" to "wi", "ゔぁ" to "va", "ゔぃ" to "vi",
        "ゔ" to "vu", "ゔぇ" to "ve", "ゔぉ" to "vo",
        "しぇ" to "she", "じぇ" to "je", "ちぇ" to "che",
        "つぁ" to "tsa", "つぃ" to "tsi", "つぇ" to "tse", "つぉ" to "tso",
        "いぇ" to "ye", "きぇ" to "kye", "ぎぇ" to "gye",
    )

    private val singles: Map<Char, String> = buildMap {
        val rows = listOf(
            "あいうえお" to listOf("a", "i", "u", "e", "o"),
            "かきくけこ" to listOf("ka", "ki", "ku", "ke", "ko"),
            "がぎぐげご" to listOf("ga", "gi", "gu", "ge", "go"),
            "さしすせそ" to listOf("sa", "shi", "su", "se", "so"),
            "ざじずぜぞ" to listOf("za", "ji", "zu", "ze", "zo"),
            "たちつてと" to listOf("ta", "chi", "tsu", "te", "to"),
            "だぢづでど" to listOf("da", "ji", "zu", "de", "do"),
            "なにぬねの" to listOf("na", "ni", "nu", "ne", "no"),
            "はひふへほ" to listOf("ha", "hi", "fu", "he", "ho"),
            "ばびぶべぼ" to listOf("ba", "bi", "bu", "be", "bo"),
            "ぱぴぷぺぽ" to listOf("pa", "pi", "pu", "pe", "po"),
            "まみむめも" to listOf("ma", "mi", "mu", "me", "mo"),
            "やゆよ" to listOf("ya", "yu", "yo"),
            "らりるれろ" to listOf("ra", "ri", "ru", "re", "ro"),
            "わをん" to listOf("wa", "o", "n"),
        )
        rows.forEach { (kana, romaji) -> kana.forEachIndexed { i, c -> put(c, romaji[i]) } }
        put('ゐ', "i")
        put('ゑ', "e")
        put('を', "o")
    }

    /** Kana de katakana a hiragana, para no duplicar la tabla. */
    private fun toHiragana(c: Char): Char = when (c) {
        in '\u30A1'..'\u30F6' -> (c.code - 0x60).toChar()
        'ー' -> 'ー'
        else -> c
    }

    private fun isKana(c: Char): Boolean = toHiragana(c) in '\u3041'..'\u3096' || c == 'ー'

    private val vowels = "aeiou"

    /**
     * Translitera [text]. Lo que no es kana se queda como esta, y los espacios y
     * la puntuacion tambien: la linea conserva su forma.
     */
    fun convert(text: String): String {
        if (text.isEmpty()) return text
        val out = StringBuilder(text.length * 2)
        val chars = text.toCharArray()
        var i = 0
        var lastVowel: Char? = null
        var pendingDouble = false
        while (i < chars.length) {
            val raw = chars[i]
            val c = toHiragana(raw)
            // っ: la consonante de la silaba siguiente se dobla.
            if (c == 'っ') {
                pendingDouble = true
                i++
                continue
            }
            // ー: alarga la vocal anterior.
            if (raw == 'ー') {
                lastVowel?.let { out.append(it) }
                i++
                continue
            }
            if (!isKana(raw)) {
                out.append(raw)
                if (raw == ' ' || raw == '\n' || raw == '\t') lastVowel = null
                i++
                continue
            }
            // Digrafo: dos kana que suenan como una silaba.
            var romaji: String? = null
            var consumed = 1
            if (i + 1 < chars.length) {
                val pair = buildString { append(c); append(toHiragana(chars[i + 1])) }
                romaji = digraphs[pair]
                if (romaji != null) consumed = 2
            }
            if (romaji == null) romaji = singles[c] ?: raw.toString()
            if (pendingDouble) {
                // Solo se dobla si empieza con consonante: っあ no existe, pero
                // si aparece algo raro no se rompe la linea.
                val first = romaji.firstOrNull()
                if (first != null && first !in vowels && first != 'n') {
                    out.append(first)
                } else if (first == 'n') {
                    out.append('n')
                }
                pendingDouble = false
            }
            // ん antes de vocal o de y necesita apostrofo: shin'you, no shinyou.
            if (romaji == "n") {
                val next = if (i + consumed < chars.length) toHiragana(chars[i + consumed]) else null
                val nextRomajiStart = next?.let { n ->
                    if (n == 'や' || n == 'ゆ' || n == 'よ') 'y'
                    else singles[n]?.firstOrNull()
                }
                if (nextRomajiStart != null && (nextRomajiStart in vowels || nextRomajiStart == 'y')) {
                    romaji = "n'"
                }
            }
            out.append(romaji)
            lastVowel = romaji.lastOrNull()?.takeIf { it in vowels }
            i += consumed
        }
        return out.toString()
    }
}
