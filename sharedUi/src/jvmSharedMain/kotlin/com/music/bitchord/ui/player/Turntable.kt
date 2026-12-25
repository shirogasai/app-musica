package com.music.bitchord.ui.player

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * La geometria del tocadiscos, sin Compose y sin dibujar nada.
 *
 * Todo lo que se ve en el tocadiscos sale de aca: la base, el plato, el disco
 * con sus surcos, la etiqueta, el brazo con su base y su capsula, y la caja con
 * los discos de atras. La pantalla solo recorre la lista y pinta; un test
 * vuelca la misma lista a JSON para poder mirarla sin instalar la app.
 *
 * Va en horizontal, como un tocadiscos de verdad: el plato a la izquierda, el
 * brazo apoyado desde arriba a la derecha y la caja de discos abajo a la
 * derecha. Las medidas son relativas a la caja que le toca, asi que el mismo
 * codigo sirve en un telefono chico y en uno grande.
 */
object Turntable {

    /** Cuantas fundas se ven en la caja, contando la que esta adelante. */
    const val CRATE_SIZE = 6

    /** Las texturas que trae la app, por nombre. */
    const val WOOD = "plinth-wood"
    const val METAL = "plinth-metal"

    /** Los surcos del disco: pocos, porque a tamano de telefono se leen como textura. */
    private const val GROOVES = 14

    sealed interface Figure {
        /**
         * Un disco. Con [texture] se pinta con esa textura (el plato de metal);
         * sin ella, con [color].
         */
        data class Disc(
            val cx: Float,
            val cy: Float,
            val radius: Float,
            val color: Int,
            val texture: String? = null,
        ) : Figure
        data class Ring(
            val cx: Float,
            val cy: Float,
            val radius: Float,
            val color: Int,
            val width: Float,
        ) : Figure
        data class Dot(val cx: Float, val cy: Float, val radius: Float, val color: Int) : Figure
        /** Mancha suave que se apaga hacia el borde: sombras y brillos. */
        data class Glow(val cx: Float, val cy: Float, val radius: Float, val color: Int) : Figure
        data class Sleeve(val points: FloatArray, val color: Int) : Figure
        data class Bar(
            val x0: Float,
            val y0: Float,
            val x1: Float,
            val y1: Float,
            val width: Float,
            val color: Int,
        ) : Figure
        /**
         * Una placa redondeada. Con [texture] se pinta con esa textura (la
         * madera de la base); sin ella, con [color], que ademas queda encima
         * como velo.
         */
        data class Plate(
            val left: Float,
            val top: Float,
            val right: Float,
            val bottom: Float,
            val corner: Float,
            val color: Int,
            val texture: String? = null,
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
     * hacia adelante: la sombra y la base, la caja de discos, el plato, el
     * disco, la etiqueta y al final el brazo, que va arriba de todo.
     */
    fun figures(width: Float, height: Float, state: State = State()): List<Figure> {
        if (width <= 0f || height <= 0f) return emptyList()
        val out = ArrayList<Figure>(96)

        val radius = minOf(height * 0.34f, width * 0.17f)
        val cx = width * 0.28f
        val cy = height * 0.54f

        plinth(width, height, out)
        crate(width, height, radius, state, out)
        platter(cx, cy, radius, out)
        record(cx, cy, radius * 0.94f, state.spin, out)
        label(cx, cy, radius * 0.94f, out)
        arm(width, height, cx, cy, radius, out)
        return out
    }

    /**
     * El tocadiscos en vertical, a pantalla completa: el plato arriba ocupando
     * el ancho, el brazo saliendo desde la base de abajo a la derecha, y la
     * botonera al pie.
     *
     * Es la misma maquina que [figures], solo que puesta de pie. La caja de
     * discos no entra aca: en esta composicion la pantalla es el tocadiscos.
     */
    fun vertical(width: Float, height: Float, state: State = State()): List<Figure> {
        if (width <= 0f || height <= 0f) return emptyList()
        val out = ArrayList<Figure>(96)

        val radius = width * 0.40f
        val cx = width * 0.5f
        val cy = height * 0.33f

        // La base ocupa la pantalla, con una sombra suave abajo.
        out += Figure.Glow(width * 0.5f, height * 1.03f, width * 0.62f, 0x66000000)
        out += Figure.Plate(
            left = width * 0.035f,
            top = height * 0.02f,
            right = width * 0.965f,
            bottom = height * 0.985f,
            corner = width * 0.075f,
            color = 0x1A000000,
            texture = WOOD,
        )

        platter(cx, cy, radius, out)
        record(cx, cy, radius * 0.94f, state.spin, out)
        label(cx, cy, radius * 0.94f, out)
        verticalArm(width, height, cx, cy, radius, out)
        buttonBar(width, height, radius, out)
        return out
    }

    /**
     * El brazo en vertical: la base abajo a la derecha y el tubo subiendo hasta
     * la capsula, apoyada sobre el surco de afuera.
     */
    private fun verticalArm(
        width: Float,
        height: Float,
        cx: Float,
        cy: Float,
        radius: Float,
        out: MutableList<Figure>,
    ) {
        val pivotX = width * 0.76f
        val pivotY = height * 0.80f
        val baseR = radius * 0.17f

        val haciaElBrazo = atan2(pivotY - cy, pivotX - cx)
        val needleAngle = haciaElBrazo + 5f * PI.toFloat() / 180f
        val needleDist = radius * 0.94f * 0.86f
        val needleX = cx + cos(needleAngle) * needleDist
        val needleY = cy + sin(needleAngle) * needleDist
        val armAngle = atan2(needleY - pivotY, needleX - pivotX)
        val ux = cos(armAngle)
        val uy = sin(armAngle)

        // Base: sombra, plato de apoyo y eje.
        out += Figure.Glow(pivotX, pivotY + baseR * 0.35f, baseR * 1.7f, 0x73000000)
        out += Figure.Disc(pivotX, pivotY, baseR, 0xFF141416.toInt())
        out += Figure.Ring(pivotX, pivotY, baseR, 0x40FFFFFF, maxOf(1.2f, baseR * 0.10f))
        out += Figure.Disc(pivotX, pivotY, baseR * 0.42f, 0xFF35353B.toInt())

        // Contrapeso, del otro lado del pivote.
        out += Figure.Bar(
            x0 = pivotX - ux * baseR * 1.9f,
            y0 = pivotY - uy * baseR * 1.9f,
            x1 = pivotX,
            y1 = pivotY,
            width = maxOf(3f, radius * 0.055f),
            color = 0x8CFFFFFF.toInt(),
        )
        // Tubo: canto oscuro y cuerpo claro.
        val headLength = width * 0.075f
        val headX = needleX - ux * headLength
        val headY = needleY - uy * headLength
        out += Figure.Bar(
            x0 = pivotX, y0 = pivotY + radius * 0.010f,
            x1 = headX, y1 = headY + radius * 0.010f,
            width = maxOf(3f, radius * 0.050f),
            color = 0x8A5A5F66.toInt(),
        )
        out += Figure.Bar(
            x0 = pivotX, y0 = pivotY,
            x1 = headX, y1 = headY,
            width = maxOf(2f, radius * 0.036f),
            color = 0xE6EDEFF3.toInt(),
        )
        // Capsula: mas gruesa y oscura, con la pua.
        out += Figure.Bar(
            x0 = headX, y0 = headY,
            x1 = needleX, y1 = needleY,
            width = maxOf(4f, radius * 0.085f),
            color = 0xFF1A1A1E.toInt(),
        )
        out += Figure.Dot(needleX, needleY, radius * 0.026f, 0xFFE8E8EE.toInt())
    }

    /** La botonera al pie: seis teclas redondeadas con su canto. */
    private fun buttonBar(width: Float, height: Float, radius: Float, out: MutableList<Figure>) {
        val top = height * 0.905f
        val bottom = height * 0.955f
        val alto = bottom - top
        val margen = width * 0.055f
        val hueco = width * 0.012f
        val ancho = (width - margen * 2 - hueco * (CRATE_SIZE - 1)) / CRATE_SIZE
        for (i in 0 until CRATE_SIZE) {
            val l = margen + i * (ancho + hueco)
            out += Figure.Plate(
                left = l, top = top, right = l + ancho, bottom = bottom,
                corner = alto * 0.22f,
                color = 0x1FFFFFFF,
            )
            out += Figure.Plate(
                left = l + alto * 0.06f, top = top + alto * 0.07f,
                right = l + ancho - alto * 0.06f, bottom = bottom - alto * 0.07f,
                corner = alto * 0.16f,
                color = 0x33000000,
            )
        }
    }

    /** La base de la maquina: apenas mas clara que el fondo, con su sombra abajo. */
    private fun plinth(width: Float, height: Float, out: MutableList<Figure>) {
        // La sombra va primero: una mancha oscura debajo de la base.
        out += Figure.Glow(width * 0.5f, height * 1.02f, width * 0.52f, 0x59000000)
        out += Figure.Plate(
            left = width * 0.03f,
            top = height * 0.10f,
            right = width * 0.97f,
            bottom = height * 0.94f,
            corner = width * 0.055f,
            color = 0x1A000000,
            texture = WOOD,
        )
        // El canto de la base, para que no sea un manchon parejo.
        out += Figure.Plate(
            left = width * 0.03f,
            top = height * 0.10f,
            right = width * 0.97f,
            bottom = height * 0.94f,
            corner = width * 0.055f,
            color = 0x14FFFFFF,
        )
        out += Figure.Plate(
            left = width * 0.045f,
            top = height * 0.125f,
            right = width * 0.955f,
            bottom = height * 0.915f,
            corner = width * 0.048f,
            color = 0x0A000000,
        )
    }

    /**
     * La caja: seis fundas paradas, con aire entre una y otra, la de adelante
     * inclinada hacia adelante. Cada funda lleva su borde, que es lo que las
     * hace contarse de un vistazo.
     */
    private fun crate(
        width: Float,
        height: Float,
        radius: Float,
        state: State,
        out: MutableList<Figure>,
    ) {
        val sleeveW = width * 0.064f
        val sleeveH = sleeveW * 1.34f
        val baseY = height * 0.865f
        val baseX = width * 0.620f
        val step = sleeveW * 0.82f
        val front = state.crateFront.coerceIn(0, CRATE_SIZE - 1)
        val borde = maxOf(1f, radius * 0.011f)
        for (i in CRATE_SIZE - 1 downTo 0) {
            // La de adelante se dibuja ultima: queda arriba de las otras.
            val lift = if (i == front) sleeveH * 0.10f else 0f
            // La de adelante se corre un poco mas a la izquierda: se ve
            // sacada de la caja, no una mas del monton.
            val x = baseX + i * step - (if (i == front) sleeveW * 0.22f else 0f)
            val y = baseY - lift
            // Solo la de adelante se inclina hacia adelante; las de atras van
            // casi derechas, apenas abanicadas.
            val tilt = if (i == front) 4.5f else (-3f + i * 1.1f)
            val rad = tilt * PI.toFloat() / 180f
            val alpha = if (i == front) 0.92f else 0.62f + 0.05f * (CRATE_SIZE - i)
            // El borde: la misma funda un poco mas grande y un poco mas clara.
            out += Figure.Sleeve(
                points = corners(x, y, sleeveW, sleeveH, rad, grow = borde * 1.6f),
                color = withAlpha(0xFF0E0C0B.toInt(), alpha),
            )
            out += Figure.Sleeve(
                points = corners(x, y, sleeveW, sleeveH, rad),
                color = withAlpha(0xFF171412.toInt(), alpha),
            )
        }
        // La barandilla de la caja, para que las fundas no floten.
        out += Figure.Bar(
            x0 = baseX - sleeveW * 0.16f,
            y0 = baseY + sleeveH * 0.03f,
            x1 = baseX + (CRATE_SIZE - 1) * step + sleeveW * 1.06f,
            y1 = baseY + sleeveH * 0.03f,
            width = maxOf(1.2f, radius * 0.020f),
            color = 0x2EFFFFFF,
        )
    }

    private fun corners(
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        tilt: Float,
        grow: Float = 0f,
    ): FloatArray {
        val c = cos(tilt)
        val s = sin(tilt)
        // Esquina inferior izquierda como pivote: la funda se inclina parada.
        val pts = floatArrayOf(-grow, grow, w + grow, grow, w + grow, -h - grow, -grow, -h - grow)
        val out = FloatArray(8)
        for (i in 0 until 4) {
            val px = pts[i * 2]
            val py = pts[i * 2 + 1]
            out[i * 2] = x + px * c - py * s
            out[i * 2 + 1] = y + px * s + py * c
        }
        return out
    }

    /** El plato: el aro de metal, su sombra y las marcas de estrobo. */
    private fun platter(cx: Float, cy: Float, radius: Float, out: MutableList<Figure>) {
        out += Figure.Disc(cx, cy + radius * 0.035f, radius * 1.02f, 0x45000000)
        out += Figure.Disc(cx, cy, radius * 1.04f, 0x14FFFFFF, texture = METAL)
        out += Figure.Ring(cx, cy, radius, 0x38FFFFFF, maxOf(1.5f, radius * 0.030f))
        for (i in 0 until 3) {
            val a = (-118f + i * 28f) * PI.toFloat() / 180f
            out += Figure.Dot(
                cx = cx + cos(a) * radius * 1.12f,
                cy = cy + sin(a) * radius * 1.12f,
                radius = maxOf(1.2f, radius * 0.020f),
                color = 0x40FFFFFF,
            )
        }
    }

    /** El disco: negro, con los surcos y una luz que gira con el. */
    private fun record(cx: Float, cy: Float, radius: Float, spin: Float, out: MutableList<Figure>) {
        out += Figure.Disc(cx, cy, radius, 0xFF12100F.toInt())
        for (i in 1..GROOVES) {
            val r = radius * (0.40f + 0.58f * i / GROOVES.toFloat())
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

    /**
     * La etiqueta del centro: mientras no haya portada, un disco de color con
     * surcos finos, y el pin del eje en el medio.
     */
    private fun label(cx: Float, cy: Float, radius: Float, out: MutableList<Figure>) {
        val r = radius * 0.33f
        out += Figure.Disc(cx, cy, r, 0xFF2B2140.toInt())
        for (i in 1..5) {
            out += Figure.Ring(cx, cy, r * (0.30f + 0.66f * i / 5f), 0x18FFFFFF, maxOf(0.7f, radius * 0.005f))
        }
        out += Figure.Ring(cx, cy, r, 0x33FFFFFF, maxOf(1f, radius * 0.008f))
        // El pin del eje: sombra, metal y brillo.
        out += Figure.Dot(cx, cy, r * 0.115f, 0x66000000)
        out += Figure.Dot(cx, cy, r * 0.085f, 0xFFB9BDC6.toInt())
        out += Figure.Dot(cx - r * 0.022f, cy - r * 0.022f, r * 0.030f, 0x99FFFFFF.toInt())
    }

    /**
     * El brazo, en tres partes: la base del pivote (un cilindro con su sombra),
     * el tubo corto que sale hacia adentro y la capsula al final, mas gruesa
     * que el tubo, apoyada sobre el surco.
     *
     * La pua se calcula primero, sobre el disco, y el tubo es la recta que la
     * une al pivote: asi cae siempre sobre el surco de afuera, sea cual sea el
     * tamano de la caja.
     */
    private fun arm(
        width: Float,
        height: Float,
        cx: Float,
        cy: Float,
        radius: Float,
        out: MutableList<Figure>,
    ) {
        val pivotX = width * 0.735f
        val pivotY = height * 0.235f
        val baseR = radius * 0.145f

        val haciaElBrazo = atan2(pivotY - cy, pivotX - cx)
        val needleAngle = haciaElBrazo - 4f * PI.toFloat() / 180f
        val needleDist = radius * 0.94f * 0.86f
        val needleX = cx + cos(needleAngle) * needleDist
        val needleY = cy + sin(needleAngle) * needleDist
        val armAngle = atan2(needleY - pivotY, needleX - pivotX)
        val ux = cos(armAngle)
        val uy = sin(armAngle)

        // La base: sombra, cilindro y aro, en ese orden.
        out += Figure.Glow(pivotX + baseR * 0.10f, pivotY + baseR * 0.34f, baseR * 1.35f, 0x66000000)
        out += Figure.Disc(pivotX, pivotY, baseR, 0xFF1B1B21.toInt())
        out += Figure.Ring(pivotX, pivotY, baseR, 0x33FFFFFF, maxOf(1.2f, baseR * 0.14f))
        out += Figure.Dot(pivotX, pivotY, baseR * 0.46f, 0xFF3A3A44.toInt())

        // El tubo: sale del pivote y va hasta el cabezal.
        val headLength = width * 0.058f
        val headX = needleX - ux * headLength
        val headY = needleY - uy * headLength
        // El tubo se lee como un cilindro: el canto oscuro abajo y el cuerpo
        // claro arriba, un pelo corrido.
        out += Figure.Bar(
            x0 = pivotX,
            y0 = pivotY + radius * 0.012f,
            x1 = headX,
            y1 = headY + radius * 0.012f,
            width = maxOf(2f, radius * 0.055f),
            color = 0x8A5A5F66.toInt(),
        )
        out += Figure.Bar(
            x0 = pivotX,
            y0 = pivotY,
            x1 = headX,
            y1 = headY,
            width = maxOf(2f, radius * 0.040f),
            color = 0xE6E9EDF2.toInt(),
        )
        // El cabezal: mas grueso que el tubo, y un poco mas oscuro.
        out += Figure.Bar(
            x0 = headX,
            y0 = headY,
            x1 = needleX,
            y1 = needleY,
            width = maxOf(3f, radius * 0.062f),
            color = 0xFFEDEDF2.toInt(),
        )
        out += Figure.Dot(needleX, needleY, radius * 0.030f, 0xFFFFFFFF.toInt())
        // El contrapeso, del otro lado del pivote.
        out += Figure.Bar(
            x0 = pivotX - ux * baseR * 1.15f,
            y0 = pivotY - uy * baseR * 1.15f,
            x1 = pivotX,
            y1 = pivotY,
            width = maxOf(2f, radius * 0.055f),
            color = 0x8CFFFFFF.toInt(),
        )
    }

    /** Color ARGB con otro alfa, sin depender de Compose. */
    private fun withAlpha(color: Int, alpha: Float): Int {
        val a = (alpha.coerceIn(0f, 1f) * 255f).toInt()
        return (a shl 24) or (color and 0x00FFFFFF)
    }
}
