package com.music.bitchord

import com.music.bitchord.themes.ArtOp
import com.music.bitchord.themes.ThemeFormat
import com.music.bitchord.themes.buildArtOps
import com.music.bitchord.themes.isBlank
import com.music.bitchord.themes.parseHexColorArgb
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Saca el arte de los temas a un archivo de figuras, con la misma geometria que
 * usa la app.
 *
 * No dibuja: [buildArtOps] es el codigo que pinta el telefono, y esto solo
 * escribe la lista de figuras que produce (circulos, poligonos, elipses, con sus
 * colores y posiciones). Cualquier dibujante que lea ese archivo dibuja lo mismo
 * que la app: si una flor queda fuera de la pantalla o una bombilla se corta, se
 * ve en el archivo y se ve en el telefono. El Check lo publica en la rama
 * `renders` para poder mirarlo sin instalar nada.
 */
class ThemeArtRenderTest {

    private val width = 1080f
    private val height = 2340f

    private fun themeFile(id: String): File {
        val candidates = listOf(
            File("src/main/assets/themes/$id.json"),
            File("app/src/main/assets/themes/$id.json"),
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("no encuentro el tema $id (busque en ${candidates.map { it.absolutePath }})")
    }

    /** Las figuras en JSON, sin depender de ninguna libreria. */
    private fun toJson(ops: List<ArtOp>, width: Float, height: Float, background: Int): String {
        val sb = StringBuilder(ops.size * 90)
        sb.append("{\"width\":").append(width.toInt())
            .append(",\"height\":").append(height.toInt())
            .append(",\"background\":").append(background)
            .append(",\"ops\":[")
        ops.forEachIndexed { index, op ->
            if (index > 0) sb.append(',')
            when (op) {
                is ArtOp.LinearFill -> sb.append("{\"t\":\"fill\",\"from\":").append(op.from)
                    .append(",\"to\":").append(op.to)
                    .append(",\"x0\":").append(op.startX).append(",\"y0\":").append(op.startY)
                    .append(",\"x1\":").append(op.endX).append(",\"y1\":").append(op.endY).append('}')

                is ArtOp.Glow -> sb.append("{\"t\":\"glow\",\"c\":").append(op.color)
                    .append(",\"cx\":").append(op.cx).append(",\"cy\":").append(op.cy)
                    .append(",\"r\":").append(op.radius).append('}')

                is ArtOp.Polygon -> {
                    sb.append("{\"t\":\"poly\",\"c\":").append(op.color).append(",\"p\":[")
                    op.points.forEachIndexed { i, value ->
                        if (i > 0) sb.append(',')
                        sb.append(value)
                    }
                    sb.append("]}")
                }

                is ArtOp.Circle -> sb.append("{\"t\":\"circle\",\"c\":").append(op.color)
                    .append(",\"cx\":").append(op.cx).append(",\"cy\":").append(op.cy)
                    .append(",\"r\":").append(op.radius)
                    .append(",\"sw\":").append(op.strokeWidth).append('}')

                is ArtOp.Oval -> sb.append("{\"t\":\"oval\",\"c\":").append(op.color)
                    .append(",\"cx\":").append(op.cx).append(",\"cy\":").append(op.cy)
                    .append(",\"rx\":").append(op.rx).append(",\"ry\":").append(op.ry)
                    .append(",\"rot\":").append(op.rotationDeg)
                    .append(",\"sw\":").append(op.strokeWidth).append('}')

                is ArtOp.Line -> sb.append("{\"t\":\"line\",\"c\":").append(op.color)
                    .append(",\"x0\":").append(op.x0).append(",\"y0\":").append(op.y0)
                    .append(",\"x1\":").append(op.x1).append(",\"y1\":").append(op.y1)
                    .append(",\"sw\":").append(op.width).append('}')

                is ArtOp.StrokeRect -> sb.append("{\"t\":\"rect\",\"c\":").append(op.color)
                    .append(",\"l\":").append(op.left).append(",\"t0\":").append(op.top)
                    .append(",\"r\":").append(op.right).append(",\"b\":").append(op.bottom)
                    .append(",\"sw\":").append(op.width).append('}')
            }
        }
        sb.append("]}")
        return sb.toString()
    }

    @Test
    fun el_arte_de_los_temas_se_escribe_para_mirarlo() {
        val outDir = File("build/reports/theme-art")
        outDir.mkdirs()
        for (id in listOf("sakura-brutal", "nocturno-7", "ultravioleta", "aguja")) {
            val spec = ThemeFormat.parse(themeFile(id).readText()).getOrThrow()
            assertTrue("el tema $id deberia traer arte", !spec.art.isBlank())
            val ops = buildArtOps(spec.art, width, height)
            assertTrue("el tema $id deberia producir figuras (fueron ${ops.size})", ops.size > 100)
            val background = spec.colors["background"]?.let(::parseHexColorArgb) ?: 0xFF000000.toInt()
            // Ningun petalo puede salirse de la pantalla: el ornamento entra
            // completo o no se pinta. Esta comprobacion es la que caza el bug
            // que se vio en Sakura (la flor de contorno cortada en el borde).
            val fuera = ops.filterIsInstance<ArtOp.Oval>().filter { !it.decoration }.filter { oval ->
                val alcance = maxOf(oval.rx, oval.ry) + oval.strokeWidth
                oval.cx - alcance < -0.5f || oval.cx + alcance > width + 0.5f ||
                    oval.cy - alcance < -0.5f || oval.cy + alcance > height + 0.5f
            }
            assertTrue("el tema $id tiene ${fuera.size} petalos fuera de la pantalla", fuera.isEmpty())
            val out = File(outDir, "$id.json")
            out.writeText(toJson(ops, width, height, background))
            assertTrue("el archivo de $id deberia existir", out.exists())
            assertTrue("el archivo de $id no deberia estar vacio (${out.length()} bytes)", out.length() > 20_000)
        }
    }
}
