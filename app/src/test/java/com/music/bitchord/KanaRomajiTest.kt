package com.music.bitchord

import com.music.bitchord.data.lyrics.KanaRomaji
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * El transliterador japones: cada silaba a su romaji, con las cosas que
 * aparecen de verdad en una letra (digrafos, la tsu pequena, la raya, la n).
 */
class KanaRomajiTest {

    @Test
    fun silabas_simples() {
        assertEquals("sakura", KanaRomaji.convert("さくら"))
        assertEquals("arigatou", KanaRomaji.convert("ありがとう"))
        assertEquals("katakana", KanaRomaji.convert("カタカナ"))
    }

    @Test
    fun digrafos_con_ya_yu_yo() {
        assertEquals("kyou", KanaRomaji.convert("きょう"))
        assertEquals("sha", KanaRomaji.convert("しゃ"))
        assertEquals("chu", KanaRomaji.convert("ちゅ"))
        assertEquals("ja", KanaRomaji.convert("じゃ"))
    }

    @Test
    fun la_tsu_pequena_dobla_la_consonante() {
        assertEquals("gakkou", KanaRomaji.convert("がっこう"))
        assertEquals("kitte", KanaRomaji.convert("きって"))
        assertEquals("zutto", KanaRomaji.convert("ずっと"))
    }

    @Test
    fun la_raya_alarga_la_vocal() {
        assertEquals("koohii", KanaRomaji.convert("コーヒー"))
        assertEquals("raamen", KanaRomaji.convert("ラーメン"))
    }

    @Test
    fun la_n_necesita_apostrofo_antes_de_vocal_o_y() {
        assertEquals("shin'you", KanaRomaji.convert("しんよう"))
        assertEquals("shinbun", KanaRomaji.convert("しんぶん"))
        assertEquals("onna", KanaRomaji.convert("おんな"))
    }

    @Test
    fun lo_que_no_es_kana_queda_igual() {
        assertEquals("Tokyo 2026", KanaRomaji.convert("Tokyo 2026"))
        // La coma ideografica no es kana: se queda como esta, y el kana de
        // alrededor se translitera igual.
        assertEquals("sakura、sakura", KanaRomaji.convert("さくら、さくら"))
        // El kanji no se toca (leerlo necesita diccionario y esta version no lo
        // trae), pero el kana que lo rodea si se translitera.
        assertEquals("東京hatoukyou", KanaRomaji.convert("東京はとうきょう"))
    }
}
