package com.music.bitchord.ui.player

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * La geometria del tocadiscos, sin Compose y sin dibujar nada.
 *
 * Todo lo que se ve en el tocadiscos sale de aca: el plato, el disco con sus
 * surcos, la etiqueta, el brazo y la caja con los discos de atras. La pantalla
 * solo recorre la lista y pinta; un test vuelca la misma lista a JSON para
 * poder mirarla sin instalar la app.
 *
 * Va en horizontal, como un tocadiscos de verdad: el plato a la izquierda y el
 * brazo apoyado desde arriba a la derecha. Las medidas son relativas a la caja
 * que le toca, asi que el mismo codigo sirve en un telefono chico y en uno
 * grande.
 */
object Turntable {

    /** Cuantas fundas se ven en la caja, contando la que esta adelante. */
    const val CRATE_SIZE = 6

    /** Los surcos del disco: pocos, porque a tamano de telefono se leen como textura. */
    private const val GROOVES = 14

    sealed interface Figure {
        data class Disc(val cx: Float, val cy: Float, val radius: Float, val color: Int) : Figure
        data class Ring(
            val cx: Float,
            val cy: Float,
            val radius: Float,
            val color: Int,
            val width: Float,
        ) : Figure
        data class Dot(val cx: Float, val cy: Float, val radius: Float, val color: Int) : Figure
        data class Sleeve(val points: FloatArray, val color: Int) : Figure
        data class Bar(
            val x0: Float,
            val y0: Float,
            val x1: Float,
            val y1: Float,
            val width: Float,
            val color: Int,
        ) : Figure
    }

    /**
     * Lo que cambia mientras suena: el giro del disco (0..1 de una vuelta) y
     * cual de las fundas de la caja esta adelante.
     */
    data class State(
        val spin: Float = 0f,
        val crateFront: Int = 0,
    )

    /**
     * Las figuras del tocadiscos en una caja de [width] x [height], de atras
     * hacia adelante: primero la caja, despues el plato, el disco, la etiqueta
     * y al final el brazo, que va arriba de todo.
     */
    fun figures(width: Float, height: Float, state: State = State()): List<Figure> {
        if (width <= 0f || height <= 0f) return emptyList()
        val out = ArrayList<Figure>(64)

        // El plato ocupa la izquierda; la caja se asoma detras, a la derecha.
        val radius = minOf(height * 0.42f, width * 0.26f)
        val cx = radius + width * 0.05f
        val cy = height * 0.54f

        crate(width, height, cx, cy, radius, state, out)
        platter(cx, cy, radius, out)
        record(cx, cy, radius * 0.94f, state.spin, out)
        label(cx, cy, radius * 0.94f, out)
        arm(width, height, cx, cy, radius, out)
        return out
    }

    /** La caja: seis fundas paradas, abanicadas, la de adelante un poco mas alta. */
    private fun crate(
        width: Float,
        height: Float,
        cx: Float,
        cy: Float,
        radius: Float,
        state: State,
        out: MutableList<Figure>,
    ) {
        val sleeveW = radius * 0.92f
        val sleeveH = radius * 1.12f
        val baseX = cx + radius * 0.72f
        val baseY = cy + radius * 0.62f
        val front = state.crateFront.coerceIn(0, CRATE_SIZE - 1)
        for (i in CRATE_SIZE - 1 downTo 0) {
            val t = if (CRATE_SIZE == 1) 0f else i.toFloat() / (CRATE_SIZE - 1)
            // Cada funda se corre a la derecha y se inclina un poco mas.
            val x = baseX + t * sleeveW * 0.62f
            val y = baseY - (if (i == front) sleeveH * 0.10f else 0f)
            val tilt = (-6f + t * 12f) * PI.toFloat() / 180f
            // El de adelante se ve entero; los de atras, un poco mas oscuros.
            val shade = if (i == front) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
            val alpha = if (i == front) 0.20f else 0.10f + 0.02f * (CRATE_SIZE - i)
            out += Figure.Sleeve(
                points = corners(x, y, sleeveW, sleeveH, tilt),
                color = withAlpha(shade, alpha),
            )
        }
        // La barandilla de la caja, para que las fundas no floten.
        out += Figure.Bar(
            x0 = baseX - sleeveW * 0.10f,
            y0 = baseY + sleeveH * 0.02f,
            x1 = baseX + sleeveW * 0.72f,
            y1 = baseY + sleeveH * 0.02f,
            width = maxOf(1f, radius * 0.02f),
            color = 0x33FFFFFF,
        )
    }

    private fun corners(x: Float, y: Float, w: Float, h: Float, tilt: Float): FloatArray {
        val c = cos(tilt)
        val s = sin(tilt)
        // Esquina inferior izquierda como pivote: la funda se inclina parada.
        val pts = floatArrayOf(0f, 0f, w, 0f, w, -h, 0f, -h)
        val out = FloatArray(8)
        for (i in 0 until 4) {
            val px = pts[i * 2]
            val py = pts[i * 2 + 1]
            out[i * 2] = x + px * c - py * s
            out[i * 2 + 1] = y + px * s + py * c
        }
        return out
    }

    /** El plato: un aro grueso con su sombra, y las marcas de velocidad. */
    private fun platter(cx: Float, cy: Float, radius: Float, out: MutableList<Figure>) {
        out += Figure.Disc(cx, cy + radius * 0.03f, radius, 0x40000000)
        out += Figure.Ring(cx, cy, radius, 0x38FFFFFF, maxOf(1.5f, radius * 0.035f))
        for (i in 0 until 4) {
            val a = (-135f + i * 45f) * PI.toFloat() / 180f
            out += Figure.Dot(
                cx = cx + cos(a) * radius * 1.16f,
                cy = cy + sin(a) * radius * 1.16f,
                radius = maxOf(1.2f, radius * 0.022f),
                color = 0x40FFFFFF,
            )
        }
    }

    /** El disco: negro, con los surcos y una luz que gira con el. */
    private fun record(cx: Float, cy: Float, radius: Float, spin: Float, out: MutableList<Figure>) {
        out += Figure.Disc(cx, cy, radius, 0xFF12100F.toInt())
        for (i in 1..GROOVES) {
            val r = radius * (0.42f + 0.56f * i / GROOVES.toFloat())
            out += Figure.Ring(cx, cy, r, 0x14FFFFFF, maxOf(0.8f, radius * 0.006f))
        }
        // Una sola raya de luz: es lo unico que deja ver que el disco gira.
        val a = (spin * 360f) * PI.toFloat() / 180f
        out += Figure.Bar(
            x0 = cx + cos(a) * radius * 0.44f,
            y0 = cy + sin(a) * radius * 0.44f,
            x1 = cx + cos(a) * radius * 0.94f,
            y1 = cy + sin(a) * radius * 0.94f,
            width = maxOf(1f, radius * 0.012f),
            color = 0x2EFFFFFF,
        )
    }

    /** La etiqueta del centro, con el agujero. */
    private fun label(cx: Float, cy: Float, radius: Float, out: MutableList<Figure>) {
        out += Figure.Disc(cx, cy, radius * 0.34f, 0xFF2B2140.toInt())
        out += Figure.Ring(cx, cy, radius * 0.34f, 0x33FFFFFF, maxOf(1f, radius * 0.008f))
        out += Figure.Disc(cx, cy, radius * 0.028f, 0xFF0A0A0A.toInt())
    }

    /** El brazo: pivote arriba a la derecha, aguja sobre el surco de afuera. */
    private fun arm(
        width: Float,
        height: Float,
        cx: Float,
        cy: Float,
        radius: Float,
        out: MutableList<Figure>,
    ) {
        val pivotX = minOf(width - radius * 0.30f, cx + radius * 1.55f)
        val pivotY = maxOf(radius * 0.34f, cy - radius * 1.12f)
        val angle = 58f * PI.toFloat() / 180f
        val reach = distance(pivotX, pivotY, cx, cy) - radius * 0.06f
        val needleX = pivotX + cos(angle) * reach
        val needleY = pivotY + sin(angle) * reach
        // Contrapeso, del otro lado del pivote.
        out += Figure.Bar(
            x0 = pivotX - cos(angle) * radius * 0.34f,
            y0 = pivotY - sin(angle) * radius * 0.34f,
            x1 = pivotX,
            y1 = pivotY,
            width = maxOf(2f, radius * 0.045f),
            color = 0xB3FFFFFF.toInt(),
        )
        out += Figure.Dot(pivotX, pivotY, radius * 0.055f, 0xCCFFFFFF.toInt())
        out += Figure.Bar(
            x0 = pivotX,
            y0 = pivotY,
            x1 = needleX,
            y1 = needleY,
            width = maxOf(1.5f, radius * 0.028f),
            color = 0xE6FFFFFF.toInt(),
        )
        // La pua, apoyada en el disco.
        out += Figure.Bar(
            x0 = needleX,
            y0 = needleY,
            x1 = needleX + cos(angle) * radius * 0.10f,
            y1 = needleY + sin(angle) * radius * 0.10f,
            width = maxOf(2f, radius * 0.04f),
            color = 0xFFFFFFFF.toInt(),
        )
    }

    private fun distance(x0: Float, y0: Float, x1: Float, y1: Float): Float {
        val dx = x1 - x0
        val dy = y1 - y0
        return kotlin.math.sqrt(dx * dx + dy * dy)
    }

    /** Color ARGB con otro alfa, sin depender de Compose. */
    private fun withAlpha(color: Int, alpha: Float): Int {
        val a = (alpha.coerceIn(0f, 1f) * 255f).toInt()
        return (a shl 24) or (color and 0x00FFFFFF)
    }
}
