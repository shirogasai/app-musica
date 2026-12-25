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
     * hacia adelante: primero la caja de discos, despues el plato, el disco,
     * la etiqueta y al final el brazo, que va arriba de todo.
     */
    fun figures(width: Float, height: Float, state: State = State()): List<Figure> {
        if (width <= 0f || height <= 0f) return emptyList()
        val out = ArrayList<Figure>(72)

        // El plato ocupa la izquierda; el brazo se apoya desde arriba a la
        // derecha y la caja de discos queda abajo a la derecha, debajo del
        // brazo, que pasa por encima sin tocarla.
        val radius = minOf(height * 0.40f, width * 0.19f)
        val cx = width * 0.29f
        val cy = height * 0.50f

        crate(width, height, radius, state, out)
        platter(cx, cy, radius, out)
        record(cx, cy, radius * 0.94f, state.spin, out)
        label(cx, cy, radius * 0.94f, out)
        arm(width, height, cx, cy, radius, out)
        return out
    }

    /**
     * La caja: seis fundas paradas y abanicadas, la de adelante mas alta y
     * entera, las de atras asomando apenas por detras.
     */
    private fun crate(
        width: Float,
        height: Float,
        radius: Float,
        state: State,
        out: MutableList<Figure>,
    ) {
        val sleeveW = width * 0.115f
        val sleeveH = sleeveW * 1.36f
        val baseY = height * 0.90f
        val baseX = width * 0.615f
        val step = sleeveW * 0.42f
        val front = state.crateFront.coerceIn(0, CRATE_SIZE - 1)
        for (i in CRATE_SIZE - 1 downTo 0) {
            // La de adelante se dibuja ultima: queda arriba de las otras.
            val lift = if (i == front) sleeveH * 0.06f else 0f
            val x = baseX + i * step
            val y = baseY - lift
            val tilt = (-4f + i * 1.6f) * PI.toFloat() / 180f
            val alpha = if (i == front) 0.22f else 0.09f + 0.018f * (CRATE_SIZE - i)
            out += Figure.Sleeve(
                points = corners(x, y, sleeveW, sleeveH, tilt),
                color = withAlpha(0xFFFFFFFF.toInt(), alpha),
            )
            // El lomo de la funda: una linea en el borde izquierdo, que es lo
            // que hace que se lean seis y no una mancha.
            out += Figure.Bar(
                x0 = x + sleeveW * 0.04f,
                y0 = y - sleeveH * 0.06f,
                x1 = x + sleeveW * 0.04f,
                y1 = y - sleeveH * 0.94f,
                width = maxOf(1f, radius * 0.010f),
                color = withAlpha(0xFFFFFFFF.toInt(), alpha + 0.10f),
            )
            // La boca de la funda: una linea clara arriba, para que se lea
            // como seis y no como una mancha.
            if (i == front) {
                out += Figure.Bar(
                    x0 = x + sleeveW * 0.12f,
                    y0 = y - sleeveH * 0.96f,
                    x1 = x + sleeveW * 0.88f,
                    y1 = y - sleeveH * 0.96f,
                    width = maxOf(1f, radius * 0.012f),
                    color = 0x33FFFFFF,
                )
            }
        }
        // La barandilla de la caja, para que las fundas no floten.
        out += Figure.Bar(
            x0 = baseX - sleeveW * 0.18f,
            y0 = baseY + sleeveH * 0.04f,
            x1 = baseX + (CRATE_SIZE - 1) * step + sleeveW * 1.18f,
            y1 = baseY + sleeveH * 0.04f,
            width = maxOf(1.2f, radius * 0.022f),
            color = 0x2EFFFFFF,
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

    /** El plato: un aro grueso con su sombra, y las marcas de estrobo. */
    private fun platter(cx: Float, cy: Float, radius: Float, out: MutableList<Figure>) {
        out += Figure.Disc(cx, cy + radius * 0.03f, radius, 0x40000000)
        out += Figure.Ring(cx, cy, radius, 0x38FFFFFF, maxOf(1.5f, radius * 0.030f))
        for (i in 0 until 3) {
            val a = (-118f + i * 28f) * PI.toFloat() / 180f
            out += Figure.Dot(
                cx = cx + cos(a) * radius * 1.07f,
                cy = cy + sin(a) * radius * 1.07f,
                radius = maxOf(1.2f, radius * 0.020f),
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
            x0 = cx + cos(a) * radius * 0.52f,
            y0 = cy + sin(a) * radius * 0.52f,
            x1 = cx + cos(a) * radius * 0.90f,
            y1 = cy + sin(a) * radius * 0.90f,
            width = maxOf(1f, radius * 0.010f),
            color = 0x1FFFFFFF,
        )
    }

    /** La etiqueta del centro, con el agujero. */
    private fun label(cx: Float, cy: Float, radius: Float, out: MutableList<Figure>) {
        out += Figure.Disc(cx, cy, radius * 0.34f, 0xFF2B2140.toInt())
        out += Figure.Ring(cx, cy, radius * 0.34f, 0x33FFFFFF, maxOf(1f, radius * 0.008f))
        out += Figure.Disc(cx, cy, radius * 0.028f, 0xFF0A0A0A.toInt())
    }

    /**
     * El brazo: pivote arriba a la derecha, la aguja apoyada sobre el surco de
     * afuera del disco.
     *
     * El angulo sale de apuntar al centro y correrse un poco, no de un numero
     * fijo: asi la pua cae sobre el disco en cualquier tamano de caja.
     */
    private fun arm(
        width: Float,
        height: Float,
        cx: Float,
        cy: Float,
        radius: Float,
        out: MutableList<Figure>,
    ) {
        val pivotX = width * 0.875f
        val pivotY = height * 0.19f
        // La pua se calcula sobre el disco, no al reves: asi cae siempre sobre
        // el surco de afuera, sea cual sea el tamano de la caja. El brazo es la
        // recta que va del pivote a ese punto.
        val haciaElBrazo = kotlin.math.atan2(pivotY - cy, pivotX - cx)
        val needleAngle = haciaElBrazo - 4f * PI.toFloat() / 180f
        val needleDist = radius * 0.94f * 0.88f
        val needleX = cx + cos(needleAngle) * needleDist
        val needleY = cy + sin(needleAngle) * needleDist
        val armAngle = kotlin.math.atan2(needleY - pivotY, needleX - pivotX)
        // Contrapeso, del otro lado del pivote.
        out += Figure.Bar(
            x0 = pivotX - cos(armAngle) * radius * 0.42f,
            y0 = pivotY - sin(armAngle) * radius * 0.42f,
            x1 = pivotX,
            y1 = pivotY,
            width = maxOf(2f, radius * 0.055f),
            color = 0xB3FFFFFF.toInt(),
        )
        out += Figure.Dot(pivotX, pivotY, radius * 0.065f, 0xCCFFFFFF.toInt())
        out += Figure.Bar(
            x0 = pivotX,
            y0 = pivotY,
            x1 = needleX,
            y1 = needleY,
            width = maxOf(1.5f, radius * 0.030f),
            color = 0xE6FFFFFF.toInt(),
        )
        // La pua, apoyada en el disco.
        out += Figure.Bar(
            x0 = needleX,
            y0 = needleY,
            x1 = needleX - cos(armAngle) * radius * 0.08f,
            y1 = needleY - sin(armAngle) * radius * 0.08f,
            width = maxOf(2f, radius * 0.045f),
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
