package com.music.bitchord

import com.music.bitchord.themes.ThemeFormat
import com.music.bitchord.themes.buildArtOps
import com.music.bitchord.themes.isBlank
import com.music.bitchord.themes.parseHexColorArgb
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.Color
import java.io.File

/**
 * Renderiza el arte de los temas que lo traen a un PNG, con la misma geometria
 * que usa la app.
 *
 * No es una maqueta: [buildArtOps] es el codigo que pinta el telefono, y esto
 * solo lo dibuja con otra pluma. Los PNG quedan en `app/build/reports/theme-art`
 * y el Check los sube como artefacto, para mirarlos con los ojos.
 */
class ThemeArtRenderTest {

    private val width = 1080
    private val height = 2340

    private fun themeFile(id: String): File {
        val candidates = listOf(
            File("src/main/assets/themes/$id.json"),
            File("app/src/main/assets/themes/$id.json"),
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("no encuentro el tema $id (busque en ${candidates.map { it.absolutePath }})")
    }

    @Test
    fun el_arte_de_los_temas_se_renderiza() {
        System.setProperty("java.awt.headless", "true")
        val outDir = File("build/reports/theme-art")
        outDir.mkdirs()
        var rendered = 0
        for (id in listOf("sakura-brutal", "nocturno-7")) {
            val spec = ThemeFormat.parse(themeFile(id).readText()).getOrThrow()
            assertTrue("el tema $id deberia traer arte", !spec.art.isBlank())
            val ops = buildArtOps(spec.art, width.toFloat(), height.toFloat())
            assertTrue("el tema $id deberia producir figuras (fueron ${ops.size})", ops.size > 100)
            val background = spec.colors["background"]?.let(::parseHexColorArgb) ?: 0xFF000000.toInt()
            val out = File(outDir, "$id.png")
            ArtOpsRasterizer.render(ops, width, height, Color(background, true), out)
            assertTrue("el PNG de $id deberia existir", out.exists())
            assertTrue("el PNG de $id no deberia estar vacio (${out.length()} bytes)", out.length() > 20_000)
            rendered++
        }
        assertTrue(rendered == 2)
    }
}
