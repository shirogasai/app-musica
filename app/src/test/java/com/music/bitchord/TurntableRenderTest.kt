package com.music.bitchord

import com.music.bitchord.ui.player.Turntable
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Vuelca la geometria del tocadiscos a JSON, con el mismo codigo que dibuja la
 * pantalla.
 *
 * No dibuja nada: [Turntable.figures] es lo que recorre el Canvas del
 * reproductor, y esto solo escribe la lista. El Check publica el archivo en la
 * rama `renders`, y `tools/brand/render_art_ops.py` lo pinta con PIL, asi que
 * se puede mirar el tocadiscos sin instalar la app. Si el brazo queda fuera de
 * la caja o una funda tapa el plato, se ve en el PNG y se ve en el telefono.
 */
class TurntableRenderTest {

    private val width = 1080f
    private val height = 520f

    private fun toJson(figures: List<Turntable.Figure>, width: Float, height: Float): String {
        val sb = StringBuilder(figures.size * 80)
        sb.append("{\"width\":").append(width.toInt())
            .append(",\"height\":").append(height.toInt())
            .append(",\"background\":").append(0xFF101014.toInt())
            .append(",\"ops\":[")
        figures.forEachIndexed { index, figure ->
            if (index > 0) sb.append(',')
            when (figure) {
                is Turntable.Figure.Disc -> {
                    sb.append("{\"t\":\"circle\",\"c\":")
                        .append(figure.color)
                        .append(",\"cx\":").append(figure.cx).append(",\"cy\":").append(figure.cy)
                        .append(",\"r\":").append(figure.radius).append(",\"sw\":0")
                    figure.texture?.let { sb.append(",\"tex\":\"").append(it).append('"') }
                    sb.append('}')
                }

                is Turntable.Figure.Ring -> sb.append("{\"t\":\"circle\",\"c\":")
                    .append(figure.color)
                    .append(",\"cx\":").append(figure.cx).append(",\"cy\":").append(figure.cy)
                    .append(",\"r\":").append(figure.radius)
                    .append(",\"sw\":").append(figure.width).append('}')

                is Turntable.Figure.Glow -> sb.append("{\"t\":\"glow\",\"c\":")
                    .append(figure.color)
                    .append(",\"cx\":").append(figure.cx).append(",\"cy\":").append(figure.cy)
                    .append(",\"r\":").append(figure.radius).append('}')

                is Turntable.Figure.Sheen -> sb.append("{\"t\":\"sheen\",\"c\":")
                    .append(figure.color)
                    .append(",\"cx\":").append(figure.cx).append(",\"cy\":").append(figure.cy)
                    .append(",\"r\":").append(figure.radius)
                    .append(",\"ang\":").append(figure.angle).append('}')

                is Turntable.Figure.Plate -> sb.append("{\"t\":\"rrect\",\"c\":")
                    .append(figure.color)
                    .append(",\"l\":").append(figure.left).append(",\"t0\":").append(figure.top)
                    .append(",\"r\":").append(figure.right).append(",\"b\":").append(figure.bottom)
                    .append(",\"rad\":").append(figure.corner)
                    .append(figure.texture?.let { ",\"tex\":\"$it\"" } ?: "")
                    .append('}')

                is Turntable.Figure.Dot -> sb.append("{\"t\":\"circle\",\"c\":")
                    .append(figure.color)
                    .append(",\"cx\":").append(figure.cx).append(",\"cy\":").append(figure.cy)
                    .append(",\"r\":").append(figure.radius).append(",\"sw\":0}")

                is Turntable.Figure.Sleeve -> {
                    sb.append("{\"t\":\"poly\",\"c\":").append(figure.color).append(",\"p\":[")
                    figure.points.forEachIndexed { i, value ->
                        if (i > 0) sb.append(',')
                        sb.append(value)
                    }
                    sb.append("]}")
                }

                is Turntable.Figure.Bar -> sb.append("{\"t\":\"line\",\"c\":")
                    .append(figure.color)
                    .append(",\"x0\":").append(figure.x0).append(",\"y0\":").append(figure.y0)
                    .append(",\"x1\":").append(figure.x1).append(",\"y1\":").append(figure.y1)
                    .append(",\"sw\":").append(figure.width).append('}')
            }
        }
        sb.append("]}")
        return sb.toString()
    }

    @Test
    fun el_tocadiscos_se_escribe_para_mirarlo() {
        val outDir = File("build/reports/theme-art")
        outDir.mkdirs()
        for (spin in listOf(0f, 0.35f)) {
            val figures = Turntable.figures(width, height, Turntable.State(spin = spin, crateFront = 0))
            assertTrue("el tocadiscos deberia producir figuras", figures.size > 20)
            // El brazo no puede salirse de la caja: si se sale, en el telefono
            // se corta contra el borde.
            figures.forEach { figure ->
                when (figure) {
                    is Turntable.Figure.Dot -> {
                        assertTrue("un punto se sale por arriba", figure.cy - figure.radius >= -0.5f)
                        assertTrue("un punto se sale por abajo", figure.cy + figure.radius <= height + 0.5f)
                        assertTrue("un punto se sale por la derecha", figure.cx + figure.radius <= width + 0.5f)
                    }

                    is Turntable.Figure.Bar -> {
                        listOf(figure.x0 to figure.y0, figure.x1 to figure.y1).forEach { (x, y) ->
                            assertTrue("el brazo se sale de la caja en x=$x", x >= -0.5f && x <= width + 0.5f)
                            assertTrue("el brazo se sale de la caja en y=$y", y >= -0.5f && y <= height + 0.5f)
                        }
                    }

                    else -> Unit
                }
            }
            val name = if (spin == 0f) "turntable.json" else "turntable-spin.json"
            val out = File(outDir, name)
            out.writeText(toJson(figures, width, height))
            assertTrue("el archivo $name no deberia estar vacio", out.length() > 1_000)
        }

        // La version vertical, a tamano de pantalla de telefono.
        val alto = 2340f
        val vertical = Turntable.vertical(width, alto, Turntable.State(spin = 0f))
        assertTrue("el tocadiscos vertical deberia producir figuras", vertical.size > 30)
        val verticalOut = File(outDir, "turntable-vertical.json")
        verticalOut.writeText(toJson(vertical, width, alto))
        assertTrue("el vertical no deberia estar vacio", verticalOut.length() > 1_000)
    }
}
