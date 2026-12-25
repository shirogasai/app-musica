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
 * Hay dos composiciones: [figures], horizontal, como un tocadiscos de verdad
 * (plato a la izquierda, brazo desde arriba a la derecha, caja de discos abajo);
 * y [vertical], a pantalla completa, que es la que usa el reproductor en el
 * telefono. Las medidas son relativas a la caja que le toca, asi que el mismo
 * codigo sirve en un telefono chico y en uno grande.
 */
object Turntable {

    /** Cuantas fundas se ven en la caja, contando la que esta adelante. */
    const val CRATE_SIZE = 6

    /** Las texturas que trae la app, por nombre. */
    const val WOOD = "plinth-wood"
    const val METAL = "plinth-metal"

    /** El papel de la etiqueta del centro. */
    const val LABEL = "label-paper"

    /** Los surcos del disco: pocos, porque a tamano de telefono se leen como textura. */
    private const val GROOVES = 26

    /** Los puntos del aro del plato: la banda de estrobo, que es su firma. */
    private const val STROBE_DOTS = 120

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
        /**
         * Una franja de luz recortada al disco: el reflejo del vinilo. [angle]
         * es hacia donde apunta el degradado, en grados.
         */
        data class Sheen(
            val cx: Float,
            val cy: Float,
            val radius: Float,
            val color: Int,
            val angle: Float,
        ) : Figure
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
        val out = ArrayList<Figure>(220)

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
        val out = ArrayList<Figure>(230)

        val radius = width * 0.385f
        val cx = width * 0.5f
        val cy = height * 0.335f

        // La base es un mueble: la sombra abajo, el canto oscuro (el espesor)
        // y la tapa de madera un pelo mas arriba, que es lo que le da filo.
        out += Figure.Glow(width * 0.5f, height * 0.99f, width * 0.62f, 0x73000000)
        out += Figure.Plate(
            left = width * 0.058f,
            top = height * 0.050f,
            right = width * 0.942f,
            bottom = height * 0.962f,
            corner = width * 0.072f,
            color = 0xFF0A0705.toInt(),
        )
        out += Figure.Plate(
            left = width * 0.058f,
            top = height * 0.038f,
            right = width * 0.942f,
            bottom = height * 0.950f,
            corner = width * 0.070f,
            color = 0x0A000000,
            texture = WOOD,
        )
        // El filo de arriba, donde pega la luz.
        out += Figure.Bar(
            x0 = width * 0.110f,
            y0 = height * 0.0455f,
            x1 = width * 0.890f,
            y1 = height * 0.0455f,
            width = maxOf(1.5f, width * 0.0035f),
            color = 0x33FFFFFF,
        )
        // La sombra que la tapa le hace al canto.
        out += Figure.Bar(
            x0 = width * 0.095f,
            y0 = height * 0.9440f,
            x1 = width * 0.905f,
            y1 = height * 0.9440f,
            width = maxOf(2f, width * 0.006f),
            color = 0x4D000000,
        )

        platter(cx, cy, radius, out)
        record(cx, cy, radius * 0.965f, state.spin, out)
        label(cx, cy, radius * 0.965f, out)
        verticalArm(width, height, cx, cy, radius, out)
        buttonBar(width, height, radius, out)
        return out
    }

    /**
     * El brazo en vertical: la base abajo a la derecha, el contrapeso detras y
     * el tubo subiendo hasta la capsula, apoyada sobre el surco de afuera.
     *
     * La pua se calcula primero, sobre el disco, y el tubo es la recta que la
     * une al pivote: asi cae siempre sobre el surco de afuera, sea cual sea el
     * tamano de la pantalla.
     */
    private fun verticalArm(
        width: Float,
        height: Float,
        cx: Float,
        cy: Float,
        radius: Float,
        out: MutableList<Figure>,
    ) {
        val pivotX = width * 0.775f
        val pivotY = height * 0.735f
        val baseR = radius * 0.215f

        val haciaElBrazo = atan2(pivotY - cy, pivotX - cx)
        val needleAngle = haciaElBrazo + 6f * PI.toFloat() / 180f
        val needleDist = radius * 0.94f * 0.87f
        val needleX = cx + cos(needleAngle) * needleDist
        val needleY = cy + sin(needleAngle) * needleDist
        val armAngle = atan2(needleY - pivotY, needleX - pivotX)
        val ux = cos(armAngle)
        val uy = sin(armAngle)
        // La perpendicular, apuntando siempre hacia arriba: de ahi viene la luz.
        var perX = -uy
        var perY = ux
        if (perY > 0f) {
            perX = -perX
            perY = -perY
        }

        // La sombra del brazo sobre la madera: una ancha y suave y otra corta.
        out += Figure.Bar(
            x0 = pivotX + radius * 0.055f, y0 = pivotY + radius * 0.075f,
            x1 = needleX + radius * 0.055f, y1 = needleY + radius * 0.075f,
            width = maxOf(2f, radius * 0.105f), color = 0x26000000,
        )
        out += Figure.Bar(
            x0 = pivotX + radius * 0.030f, y0 = pivotY + radius * 0.045f,
            x1 = needleX + radius * 0.030f, y1 = needleY + radius * 0.045f,
            width = maxOf(2f, radius * 0.062f), color = 0x3D000000,
        )

        // El contrapeso: un cilindro detras del pivote, con su tapa y su brillo.
        val cw0 = baseR * 0.40f
        val cw1 = baseR * 0.96f
        out += Figure.Bar(
            x0 = pivotX - ux * cw0, y0 = pivotY - uy * cw0,
            x1 = pivotX - ux * cw1, y1 = pivotY - uy * cw1,
            width = maxOf(4f, baseR * 0.46f), color = 0xFF8B9199.toInt(),
        )
        out += Figure.Bar(
            x0 = pivotX - ux * cw0 + perX * baseR * 0.11f,
            y0 = pivotY - uy * cw0 + perY * baseR * 0.11f,
            x1 = pivotX - ux * cw1 + perX * baseR * 0.11f,
            y1 = pivotY - uy * cw1 + perY * baseR * 0.11f,
            width = maxOf(1f, baseR * 0.09f), color = 0x66FFFFFF,
        )
        out += Figure.Disc(pivotX - ux * cw1, pivotY - uy * cw1, baseR * 0.23f, 0xFF5E646C.toInt())
        out += Figure.Ring(
            pivotX - ux * cw1, pivotY - uy * cw1, baseR * 0.23f,
            0x33FFFFFF, maxOf(1f, baseR * 0.05f),
        )

        // La base del pivote: sombra, plato, aro, cubo de cromo y perilla.
        out += Figure.Glow(pivotX + baseR * 0.16f, pivotY + baseR * 0.52f, baseR * 2.05f, 0x8C000000.toInt())
        out += Figure.Disc(pivotX, pivotY, baseR, 0xFF14151A.toInt())
        out += Figure.Ring(pivotX, pivotY, baseR * 0.96f, 0x38FFFFFF, maxOf(1.5f, baseR * 0.055f))
        out += Figure.Disc(pivotX, pivotY, baseR * 0.70f, 0xFF9AA0A8.toInt())
        out += Figure.Ring(pivotX, pivotY, baseR * 0.70f, 0x4DFFFFFF, maxOf(1.2f, baseR * 0.05f))
        out += Figure.Disc(pivotX, pivotY, baseR * 0.50f, 0xFFDDE2E8.toInt())
        out += Figure.Disc(pivotX, pivotY, baseR * 0.16f, 0xFF6A7078.toInt())
        out += Figure.Dot(pivotX - baseR * 0.16f, pivotY - baseR * 0.20f, baseR * 0.11f, 0xB3FFFFFF.toInt())
        // La palanca de cue, pegada a la base.
        out += Figure.Bar(
            x0 = pivotX - baseR * 0.62f, y0 = pivotY + baseR * 0.86f,
            x1 = pivotX - baseR * 0.16f, y1 = pivotY + baseR * 0.70f,
            width = maxOf(2f, baseR * 0.13f), color = 0xFF8A9098.toInt(),
        )

        // El tubo: canto oscuro, cuerpo de cromo y su linea de luz. Asi tiene
        // volumen; de una sola linea se lee como un palo.
        val headLength = width * 0.072f
        val headX = needleX - ux * headLength
        val headY = needleY - uy * headLength
        out += Figure.Bar(
            x0 = pivotX - perX * radius * 0.016f, y0 = pivotY - perY * radius * 0.016f,
            x1 = headX - perX * radius * 0.016f, y1 = headY - perY * radius * 0.016f,
            width = maxOf(3f, radius * 0.074f), color = 0x99000000.toInt(),
        )
        out += Figure.Bar(
            x0 = pivotX, y0 = pivotY, x1 = headX, y1 = headY,
            width = maxOf(2f, radius * 0.058f), color = 0xFFAEB5BE.toInt(),
        )
        out += Figure.Bar(
            x0 = pivotX + perX * radius * 0.015f, y0 = pivotY + perY * radius * 0.015f,
            x1 = headX + perX * radius * 0.015f, y1 = headY + perY * radius * 0.015f,
            width = maxOf(1f, radius * 0.018f), color = 0xCCFFFFFF.toInt(),
        )
        // La union del tubo con el portacapsula.
        out += Figure.Disc(headX, headY, radius * 0.042f, 0xFFC7CDD5.toInt())
        // El portacapsula: mas ancho que el tubo y con dos tornillos.
        out += Figure.Bar(
            x0 = headX, y0 = headY, x1 = needleX, y1 = needleY,
            width = maxOf(4f, radius * 0.125f), color = 0xFF2A2C31.toInt(),
        )
        for (k in floatArrayOf(0.30f, 0.62f)) {
            val sx = headX + (needleX - headX) * k
            val sy = headY + (needleY - headY) * k
            for (lado in floatArrayOf(1f, -1f)) {
                out += Figure.Dot(
                    sx + perX * radius * 0.032f * lado,
                    sy + perY * radius * 0.032f * lado,
                    radius * 0.015f,
                    0xFFB9BFC7.toInt(),
                )
            }
        }
        // La capsula: un bloque mas angosto abajo del portacapsula, con la pua.
        out += Figure.Bar(
            x0 = headX + (needleX - headX) * 0.42f, y0 = headY + (needleY - headY) * 0.42f,
            x1 = needleX, y1 = needleY,
            width = maxOf(3f, radius * 0.075f), color = 0xFF17181C.toInt(),
        )
        out += Figure.Dot(needleX + radius * 0.008f, needleY + radius * 0.012f, radius * 0.020f, 0x66000000)
        out += Figure.Dot(needleX, needleY, radius * 0.014f, 0xFFF2F4F7.toInt())
    }

    /**
     * La botonera al pie: un solo panel oscuro con sus divisiones. Los iconos
     * los pone la app encima; aca van solo las marcas que marcan el ritmo.
     */
    private fun buttonBar(width: Float, height: Float, radius: Float, out: MutableList<Figure>) {
        val top = height * 0.858f
        val bottom = height * 0.920f
        val left = width * 0.052f
        val right = width * 0.948f
        val alto = bottom - top
        val corner = alto * 0.20f

        out += Figure.Glow(width * 0.5f, bottom + alto * 0.34f, width * 0.44f, 0x66000000)
        out += Figure.Plate(left, top, right, bottom, corner, 0xEE0A0A0C.toInt())
        out += Figure.Bar(
            x0 = left + corner, y0 = top + alto * 0.055f,
            x1 = right - corner, y1 = top + alto * 0.055f,
            width = maxOf(1f, alto * 0.035f),
            color = 0x1FFFFFFF,
        )

        val secciones = 6
        val paso = (right - left) / secciones
        for (i in 1 until secciones) {
            val x = left + i * paso
            out += Figure.Bar(
                x0 = x, y0 = top + alto * 0.13f,
                x1 = x, y1 = bottom - alto * 0.13f,
                width = maxOf(1f, alto * 0.030f),
                color = 0x14FFFFFF,
            )
        }
        val medio = (top + bottom) * 0.5f
        // El balancin: su barra.
        out += Figure.Bar(
            x0 = left + paso * 0.20f, y0 = medio,
            x1 = left + paso * 0.80f, y1 = medio,
            width = maxOf(1.5f, alto * 0.055f),
            color = 0x66FFFFFF,
        )
        // La ranura del volumen.
        out += Figure.Bar(
            x0 = left + paso * 1.5f, y0 = top + alto * 0.22f,
            x1 = left + paso * 1.5f, y1 = bottom - alto * 0.22f,
            width = maxOf(1.2f, alto * 0.040f),
            color = 0x40000000,
        )
        // Dos puntos por tecla: el ritmo de las teclas chicas.
        for (i in 2..4) {
            val x = left + paso * (i + 0.5f)
            out += Figure.Dot(x - paso * 0.10f, medio, alto * 0.055f, 0x8CFFFFFF.toInt())
            out += Figure.Dot(x + paso * 0.10f, medio, alto * 0.055f, 0x8CFFFFFF.toInt())
        }
        // El aro de encendido.
        out += Figure.Ring(
            left + paso * 5.5f, medio, alto * 0.17f,
            0x99FFFFFF.toInt(), maxOf(1.5f, alto * 0.045f),
        )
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

    /**
     * El plato: la banda de metal con sus puntos de estrobo, el aro que la
     * cierra y la sombra que lo apoya sobre la madera.
     */
    private fun platter(cx: Float, cy: Float, radius: Float, out: MutableList<Figure>) {
        // Dos sombras: una ancha y corrida, que es la que se ve sobre la
        // madera, y otra pegada al filo, que es el contacto.
        out += Figure.Glow(cx + radius * 0.03f, cy + radius * 0.16f, radius * 1.30f, 0x8C000000.toInt())
        out += Figure.Glow(cx, cy + radius * 0.055f, radius * 1.06f, 0x66000000)
        out += Figure.Disc(cx, cy, radius * 1.048f, 0x14000000, texture = METAL)
        // La banda oscura donde van los puntos.
        out += Figure.Ring(cx, cy, radius * 1.012f, 0xA6121316.toInt(), maxOf(2f, radius * 0.062f))
        for (i in 0 until STROBE_DOTS) {
            val a = i * 2f * PI.toFloat() / STROBE_DOTS
            out += Figure.Dot(
                cx = cx + cos(a) * radius * 1.012f,
                cy = cy + sin(a) * radius * 1.012f,
                radius = maxOf(1f, radius * 0.0060f),
                color = 0xB8E8ECF2.toInt(),
            )
        }
        // El filo de afuera, que es lo que hace que se lea como metal.
        out += Figure.Ring(cx, cy, radius * 1.046f, 0x4DFFFFFF, maxOf(1f, radius * 0.007f))
        out += Figure.Ring(cx, cy, radius * 0.945f, 0x59000000, maxOf(1.5f, radius * 0.014f))
    }

    /** El disco: negro, con los surcos y una luz que gira con el. */
    private fun record(cx: Float, cy: Float, radius: Float, spin: Float, out: MutableList<Figure>) {
        out += Figure.Disc(cx, cy, radius, 0xFF0D0B0A.toInt())
        for (i in 1..GROOVES) {
            val r = radius * (0.42f + 0.55f * i / GROOVES.toFloat())
            out += Figure.Ring(cx, cy, r, 0x17FFFFFF, maxOf(0.8f, radius * 0.0045f))
        }
        // El brillo: dos franjas opuestas, como la luz sobre el vinilo. Giran
        // con el disco, y son lo unico que deja ver que esta sonando.
        out += Figure.Sheen(cx, cy, radius * 0.985f, 0x33FFFFFF, spin * 360f + 105f)
        // El canto del vinilo: siempre tiene una linea de luz.
        out += Figure.Ring(cx, cy, radius * 0.994f, 0x24FFFFFF, maxOf(1f, radius * 0.006f))
    }

    /**
     * La etiqueta del centro: mientras no haya portada, un disco de color con
     * surcos finos, y el pin del eje en el medio.
     */
    private fun label(cx: Float, cy: Float, radius: Float, out: MutableList<Figure>) {
        val r = radius * 0.34f
        // El hundimiento donde entra la etiqueta, para que no sea un sticker.
        out += Figure.Disc(cx, cy, r * 1.03f, 0x40000000)
        // Papel tenido: la textura manda y el violeta va encima como velo, asi
        // no queda un circulo de color plano. El velo es lo que el tema puede
        // cambiar sin tocar la textura.
        out += Figure.Disc(cx, cy, r, 0xC74A3F63.toInt(), texture = LABEL)
        for (i in 1..5) {
            out += Figure.Ring(cx, cy, r * (0.30f + 0.66f * i / 5f), 0x12FFFFFF, maxOf(0.7f, radius * 0.005f))
        }
        out += Figure.Ring(cx, cy, r, 0x2EFFFFFF, maxOf(1f, radius * 0.008f))
        // El pin del eje: sombra, metal, brillo.
        out += Figure.Dot(cx + r * 0.020f, cy + r * 0.030f, r * 0.115f, 0x66000000)
        out += Figure.Dot(cx, cy, r * 0.090f, 0xFFC6CAD2.toInt())
        out += Figure.Dot(cx - r * 0.024f, cy - r * 0.030f, r * 0.032f, 0xCCFFFFFF.toInt())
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
            width = maxOf(2f, radius * 0.042f),
            color = 0xFFC6CCD4.toInt(),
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
