package com.music.bitchord.ui.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * La geometria del tocadiscos, en pixeles de la foto del usuario.
 *
 * Las cinco capas (mueble, disco, luz, brazo, sombra) salen de su foto y se
 * recortan al mismo marco: la ventana del mueble que se ve en el reproductor.
 * Todo lo que la app necesita saber para armarlo esta aca, medido sobre la
 * foto, no estimado a ojo.
 *
 * El marco es de 756 x 604: se ve el disco entero y la aguja apoyada, y el
 * brazo se va por el borde de abajo, como en una foto de cerca. El pivote del
 * brazo queda fuera del marco a proposito; girar sobre un punto que no se ve
 * es lo que hace que la aguja se mueva creible.
 */
object Tocadiscos {
    const val MARCO_W = 756f
    const val MARCO_H = 604f

    /** El ancho sobre el alto del marco, para el `aspectRatio` de la pantalla. */
    const val MARCO_ASPECTO = MARCO_W / MARCO_H

    /** El pin del centro del disco: el eje sobre el que gira. */
    const val PIN_X = 381f
    const val PIN_Y = 313f

    /** Radio del vinilo. Las capas del disco y de la luz cubren +/- este radio. */
    const val RADIO_DISCO = 260.7f

    /** El pivote del brazo, abajo a la derecha, fuera del marco. */
    const val PIVOTE_X = 588f
    const val PIVOTE_Y = 821f

    /** Cuanto se aparta el brazo del disco cuando esta en su descanso. */
    const val BRAZO_REPOSO = 15f

    /**
     * 33 vueltas y un tercio por minuto: una vuelta cada 1800 ms, o sea
     * 0,2 grados por milisegundo.
     */
    const val MS_POR_VUELTA = 1800f
}

/**
 * El tocadiscos del reproductor, armado con las capas de la foto del usuario.
 *
 * [playing] dice si hay sonido saliendo y [hayPista] si hay algo cargado. Con
 * las dos en true el disco agarra velocidad y el brazo baja hasta el surco; al
 * pausar, el disco frena solo y el brazo se levanta y vuelve a su descanso.
 * Sin pista no se mueve nada: es un plato apagado.
 *
 * [layer] entrega cada capa por nombre. Si la plataforma no las tiene (el
 * escritorio todavia no las trae), se dibuja el tocadiscos de figuras de
 * siempre, para que prender el ajuste no deje un hueco.
 */
@Composable
fun TurntableDeck(
    modifier: Modifier = Modifier,
    playing: Boolean = false,
    hayPista: Boolean = false,
    layer: (String) -> ImageBitmap? = { null },
) {
    val mueble = layer("base")
    val disco = layer("disco")
    val luz = layer("luz")
    val brazo = layer("brazo")
    val sombra = layer("sombra")

    val girando = playing && hayPista

    // El giro se acumula cuadro a cuadro y no se saca de la posicion del
    // reproductor: esa posicion llega a saltos de medio segundo, y al girar
    // sobre ella el disco se veia temblar en cada salto. Un plato de verdad no
    // sabe en que segundo va la cancion; solo gira.
    val giro = remember { mutableFloatStateOf(0f) }
    val velocidad = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(girando) {
        var antes = 0L
        while (true) {
            val sigue = withFrameNanos { ahora ->
                if (antes != 0L) {
                    val dt = ((ahora - antes) / 1_000_000.0).toFloat().coerceIn(0f, 64f)
                    // Ni arranca ni frena de golpe: medio segundo para llegar a
                    // las 33 y un poco mas para quedarse quieto.
                    val objetivo = if (girando) 1f else 0f
                    val paso = dt / if (objetivo > velocidad.floatValue) 420f else 900f
                    velocidad.floatValue = if (objetivo > velocidad.floatValue) {
                        (velocidad.floatValue + paso).coerceAtMost(1f)
                    } else {
                        (velocidad.floatValue - paso).coerceAtLeast(0f)
                    }
                    if (velocidad.floatValue > 0f) {
                        giro.floatValue = (
                            giro.floatValue + dt * velocidad.floatValue * (360f / Tocadiscos.MS_POR_VUELTA)
                            ) % 360f
                    }
                }
                antes = ahora
                velocidad.floatValue > 0f || girando
            }
            if (!sigue) break
        }
    }

    // El brazo. Baja al surco cuando empieza la musica y se levanta cuando
    // termina: no salta, se toma casi un segundo en cada viaje.
    val anguloBrazo = remember { Animatable(Tocadiscos.BRAZO_REPOSO) }
    LaunchedEffect(girando) {
        if (girando) {
            anguloBrazo.animateTo(
                targetValue = 0f,
                animationSpec = tween(950, easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)),
            )
        } else {
            // Primero frena el disco; el brazo se levanta despues.
            delay(180)
            anguloBrazo.animateTo(
                targetValue = Tocadiscos.BRAZO_REPOSO,
                animationSpec = tween(850, easing = CubicBezierEasing(0.45f, 0f, 0.3f, 1f)),
            )
        }
    }

    if (mueble == null || disco == null) {
        DeckDibujado(
            modifier = modifier,
            spin = giro.floatValue / 360f,
            texture = { null },
        )
        return
    }

    Canvas(modifier) {
        val escala = size.width / Tocadiscos.MARCO_W
        val ancho = (Tocadiscos.MARCO_W * escala).roundToInt()
        val alto = (Tocadiscos.MARCO_H * escala).roundToInt()
        clipRect(0f, 0f, size.width, size.height) {
            // 1) El mueble, con su plato y su botonera: la foto, recortada.
            capa(mueble, escala, ancho, alto)

            // 2) El disco, girando sobre el pin. La luz NO gira con el: va
            //    despues y quieta, porque el reflejo lo pone la habitacion.
            val r = Tocadiscos.RADIO_DISCO * escala
            val cx = Tocadiscos.PIN_X * escala
            val cy = Tocadiscos.PIN_Y * escala
            val lado = (r * 2f).roundToInt()
            rotate(giro.floatValue, pivot = Offset(cx, cy)) {
                drawImage(
                    image = disco,
                    srcOffset = IntOffset.Zero,
                    srcSize = IntSize(disco.width, disco.height),
                    dstOffset = IntOffset((cx - r).roundToInt(), (cy - r).roundToInt()),
                    dstSize = IntSize(lado, lado),
                    filterQuality = FilterQuality.High,
                )
            }
            if (luz != null) {
                drawImage(
                    image = luz,
                    srcOffset = IntOffset.Zero,
                    srcSize = IntSize(luz.width, luz.height),
                    dstOffset = IntOffset((cx - r).roundToInt(), (cy - r).roundToInt()),
                    dstSize = IntSize(lado, lado),
                    blendMode = BlendMode.Multiply,
                    filterQuality = FilterQuality.High,
                )
            }

            // 3) El brazo y su sombra. Mientras viaja, la sombra se corre y se
            //    aclara: es la unica forma de que un brazo pintado en una foto
            //    se lea levantado.
            val angulo = anguloBrazo.value
            val despegue = sin(PI * (angulo / Tocadiscos.BRAZO_REPOSO).toDouble())
                .toFloat()
                .coerceIn(0f, 1f)
            val pivote = Offset(Tocadiscos.PIVOTE_X * escala, Tocadiscos.PIVOTE_Y * escala)
            if (sombra != null) {
                rotate(angulo, pivot = pivote) {
                    translate(left = despegue * 7f * escala, top = despegue * 13f * escala) {
                        capa(sombra, escala, ancho, alto, alfa = 1f - 0.35f * despegue)
                    }
                }
            }
            if (brazo != null) {
                rotate(angulo, pivot = pivote) {
                    capa(brazo, escala, ancho, alto)
                }
            }
        }
    }
}

/** Una capa entera del marco, escalada al tamano que tiene en pantalla. */
private fun DrawScope.capa(
    imagen: ImageBitmap,
    escala: Float,
    ancho: Int,
    alto: Int,
    alfa: Float = 1f,
) {
    drawImage(
        image = imagen,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(imagen.width, imagen.height),
        dstOffset = IntOffset.Zero,
        dstSize = IntSize(ancho, alto),
        alpha = alfa,
        filterQuality = FilterQuality.High,
    )
}

/**
 * El tocadiscos dibujado con figuras, que es como estaba antes de la foto.
 *
 * Queda como respaldo para las plataformas que todavia no traen las capas.
 * No decide nada: pide las figuras a [Turntable] y las pinta. Todo lo que se
 * ve aca sale de esa lista, la misma que el test vuelca a JSON para mirarla
 * sin instalar la app.
 *
 * [spin] es la vuelta del disco en 0..1 y [crateFront] cual de las seis fundas
 * esta adelante.
 */
@Composable
private fun DeckDibujado(
    modifier: Modifier = Modifier,
    spin: Float = 0f,
    crateFront: Int = 0,
    /** Las texturas de la app por nombre (madera, metal). Sin ellas, color plano. */
    texture: (String) -> ImageBitmap? = { null },
) {
    Canvas(modifier) {
        val figures = Turntable.figures(
            width = size.width,
            height = size.height,
            state = Turntable.State(spin = spin, crateFront = crateFront),
        )
        figures.forEach { figure ->
            when (figure) {
                is Turntable.Figure.Disc -> {
                    val imagen = figure.texture?.let(texture)
                    if (imagen != null) {
                        val centro = Offset(figure.cx, figure.cy)
                        val r = figure.radius
                        clipPath(Path().apply { addOval(androidx.compose.ui.geometry.Rect(centro, r)) }) {
                            val lado = (r * 2).toInt()
                            val origen = cubrir(imagen.width, imagen.height, lado, lado)
                            drawImage(
                                image = imagen,
                                srcOffset = IntOffset(origen[0], origen[1]),
                                srcSize = IntSize(origen[2], origen[3]),
                                dstOffset = IntOffset((centro.x - r).toInt(), (centro.y - r).toInt()),
                                dstSize = IntSize(lado, lado),
                            )
                        }
                        drawCircle(
                            color = Color(figure.color),
                            radius = r,
                            center = centro,
                        )
                    } else {
                        drawCircle(
                            color = Color(figure.color),
                            radius = figure.radius,
                            center = Offset(figure.cx, figure.cy),
                        )
                    }
                }

                is Turntable.Figure.Dot -> drawCircle(
                    color = Color(figure.color),
                    radius = figure.radius,
                    center = Offset(figure.cx, figure.cy),
                )

                is Turntable.Figure.Sheen -> {
                    // La franja de luz va recortada al disco: el degradado
                    // empieza y termina fuera del circulo y el circulo lo corta.
                    val ang = Math.toRadians(figure.angle.toDouble())
                    val ux = kotlin.math.cos(ang).toFloat()
                    val uy = kotlin.math.sin(ang).toFloat()
                    val centro = Offset(figure.cx, figure.cy)
                    val r = figure.radius
                    drawCircle(
                        // Dos franjas simetricas: la luz sobre el vinilo se
                        // ve a los costados, no en el medio del disco.
                        brush = Brush.linearGradient(
                            colorStops = arrayOf(
                                0f to Color.Transparent,
                                0.13f to Color.Transparent,
                                0.23f to Color(figure.color),
                                0.33f to Color.Transparent,
                                0.67f to Color.Transparent,
                                0.77f to Color(figure.color),
                                0.87f to Color.Transparent,
                                1f to Color.Transparent,
                            ),
                            start = Offset(centro.x - ux * r, centro.y - uy * r),
                            end = Offset(centro.x + ux * r, centro.y + uy * r),
                        ),
                        radius = r,
                        center = centro,
                    )
                }

                is Turntable.Figure.Glow -> drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(figure.color), Color.Transparent),
                        center = Offset(figure.cx, figure.cy),
                        radius = figure.radius,
                    ),
                    radius = figure.radius,
                    center = Offset(figure.cx, figure.cy),
                )

                is Turntable.Figure.Plate -> {
                    val imagen = figure.texture?.let(texture)
                    val esquina = androidx.compose.ui.geometry.CornerRadius(figure.corner, figure.corner)
                    val tamano = androidx.compose.ui.geometry.Size(
                        figure.right - figure.left,
                        figure.bottom - figure.top,
                    )
                    if (imagen != null) {
                        val forma = Path().apply {
                            addRoundRect(
                                androidx.compose.ui.geometry.RoundRect(
                                    left = figure.left,
                                    top = figure.top,
                                    right = figure.right,
                                    bottom = figure.bottom,
                                    topLeftCornerRadius = esquina,
                                    topRightCornerRadius = esquina,
                                    bottomRightCornerRadius = esquina,
                                    bottomLeftCornerRadius = esquina,
                                ),
                            )
                        }
                        clipPath(forma) {
                            val origen = cubrir(
                                imagen.width,
                                imagen.height,
                                tamano.width.toInt(),
                                tamano.height.toInt(),
                            )
                            drawImage(
                                image = imagen,
                                srcOffset = IntOffset(origen[0], origen[1]),
                                srcSize = IntSize(origen[2], origen[3]),
                                dstOffset = IntOffset(figure.left.toInt(), figure.top.toInt()),
                                dstSize = IntSize(tamano.width.toInt(), tamano.height.toInt()),
                            )
                        }
                    }
                    // El color va encima de la textura como velo, o solo si no
                    // hay textura.
                    drawRoundRect(
                        color = Color(figure.color),
                        topLeft = Offset(figure.left, figure.top),
                        size = tamano,
                        cornerRadius = esquina,
                    )
                }

                is Turntable.Figure.Ring -> drawCircle(
                    color = Color(figure.color),
                    radius = figure.radius,
                    center = Offset(figure.cx, figure.cy),
                    style = Stroke(width = figure.width),
                )

                is Turntable.Figure.Bar -> drawLine(
                    color = Color(figure.color),
                    start = Offset(figure.x0, figure.y0),
                    end = Offset(figure.x1, figure.y1),
                    strokeWidth = figure.width,
                )

                is Turntable.Figure.Sleeve -> {
                    val points = figure.points
                    val path = Path()
                    if (points.size >= 4) {
                        path.moveTo(points[0], points[1])
                        var i = 2
                        while (i + 1 < points.size) {
                            path.lineTo(points[i], points[i + 1])
                            i += 2
                        }
                        path.close()
                        drawPath(path = path, color = Color(figure.color))
                    }
                }
            }
        }
    }
}

/**
 * El recorte de la textura para cubrir una caja sin deformarla: devuelve
 * izquierda, arriba, ancho y alto de la parte de la imagen que se usa. Es la
 * misma cuenta que hace el render de Python, para que la prueba y el telefono
 * muestren la misma madera.
 */
private fun cubrir(imagenAncho: Int, imagenAlto: Int, cajaAncho: Int, cajaAlto: Int): IntArray {
    if (imagenAncho <= 0 || imagenAlto <= 0 || cajaAncho <= 0 || cajaAlto <= 0) {
        return intArrayOf(0, 0, maxOf(1, imagenAncho), maxOf(1, imagenAlto))
    }
    val escala = maxOf(cajaAncho.toFloat() / imagenAncho, cajaAlto.toFloat() / imagenAlto)
    val ancho = (cajaAncho / escala).toInt().coerceIn(1, imagenAncho)
    val alto = (cajaAlto / escala).toInt().coerceIn(1, imagenAlto)
    return intArrayOf((imagenAncho - ancho) / 2, (imagenAlto - alto) / 2, ancho, alto)
}
