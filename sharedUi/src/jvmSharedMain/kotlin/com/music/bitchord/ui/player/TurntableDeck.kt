package com.music.bitchord.ui.player

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.music.bitchord.ui.graphics.toImageBitmap
import kotlin.math.roundToInt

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

    /**
     * El marco es la foto entera del mueble, y mide 9:16 exactos, asi que en un
     * telefono vertical entra justo sin recortar nada: se ve el plato, el brazo
     * y la botonera completa. Antes el marco era un recorte de 604 px que
     * cortaba justo por encima de las teclas.
     */
    const val MARCO_H = 1344f

    /** El ancho sobre el alto del marco, para el `aspectRatio` de la pantalla. */
    const val MARCO_ASPECTO = MARCO_W / MARCO_H

    /** El pin del centro del disco: el eje sobre el que gira. */
    const val PIN_X = 381f
    const val PIN_Y = 409f

    /** Radio del vinilo. Las capas del disco y de la luz cubren +/- este radio. */
    const val RADIO_DISCO = 260.7f

    /** El pivote del brazo, abajo a la derecha. */
    const val PIVOTE_X = 588f
    const val PIVOTE_Y = 917f

    /**
     * Cuanto gira el brazo desde el borde del disco hasta cerca de la
     * etiqueta. Medido sobre la foto: con este arco la aguja recorre la cara
     * que suena y se queda dentro del vinilo.
     */
    const val ARCO_AGUJA = 13.5f

    /** 33 vueltas y un tercio por minuto: una vuelta cada 1800 ms. */
    const val MS_POR_VUELTA_33 = 1800f

    /** 45 vueltas por minuto: una vuelta cada 1333 ms. */
    const val MS_POR_VUELTA_45 = 1333f

    /** Cuanto se hunde una tecla al pulsarla, en pixeles del marco. */
    const val HUNDIDO = 9f

    /** La luz del 33/45, apagada en reposo y encendida cuando el plato va a 45. */
    const val LUZ_X0 = 521f
    const val LUZ_Y0 = 1144f
    const val LUZ_X1 = 534f
    const val LUZ_Y1 = 1149f

    /**
     * Las ocho teclas del mueble, medidas sobre su foto.
     *
     * Cada una hace algo de verdad; no hay ninguna de relleno. El balancin de
     * la izquierda es una sola pieza partida en dos: arriba sube el volumen,
     * abajo lo baja.
     */
    val ZONAS = listOf(
        Zona(Tecla.VOLUMEN_ARRIBA, 59f, 1114f, 198f, 1182f),
        Zona(Tecla.VOLUMEN_ABAJO, 59f, 1182f, 198f, 1252f),
        Zona(Tecla.BALANCE, 198f, 1114f, 252f, 1252f),
        Zona(Tecla.ANTERIOR, 252f, 1114f, 336f, 1252f),
        Zona(Tecla.SIGUIENTE, 336f, 1114f, 418f, 1252f),
        Zona(Tecla.LETRA, 418f, 1114f, 502f, 1252f),
        Zona(Tecla.VELOCIDAD, 502f, 1114f, 585f, 1252f),
        Zona(Tecla.PLAY, 585f, 1114f, 669f, 1252f),
    )

    /** Que tecla hay bajo un punto de la pantalla, o null si no hay ninguna. */
    fun zonaEn(punto: Offset, anchoPx: Float): Zona? {
        if (anchoPx <= 0f) return null
        val escala = anchoPx / MARCO_W
        val x = punto.x / escala
        val y = punto.y / escala
        return ZONAS.firstOrNull { x >= it.x0 && x <= it.x1 && y >= it.y0 && y <= it.y1 }
    }

    /**
     * El balance que marca el fader segun donde se toque: +1 arriba del todo
     * (derecha), -1 abajo (izquierda), 0 en el centro.
     */
    fun balanceEn(yPx: Float, altoPx: Float): Float {
        if (altoPx <= 0f) return 0f
        val escala = altoPx / MARCO_H
        val f = ZONAS.first { it.tecla == Tecla.BALANCE }
        val t = ((yPx / escala - f.y0) / (f.y1 - f.y0)).coerceIn(0f, 1f)
        return (1f - 2f * t).coerceIn(-1f, 1f)
    }
}

/** Las teclas del mueble. Cada una tiene una funcion; ninguna es de relleno. */
enum class Tecla { VOLUMEN_ARRIBA, VOLUMEN_ABAJO, BALANCE, ANTERIOR, SIGUIENTE, LETRA, VELOCIDAD, PLAY }

/** Donde cae una tecla, en pixeles del marco. */
data class Zona(val tecla: Tecla, val x0: Float, val y0: Float, val x1: Float, val y1: Float)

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
    velocidad45: Boolean = false,
    /**
     * Cuanto lleva sonado la cancion, de 0 a 1. Es lo que mueve la aguja: el
     * brazo avanza sobre el disco al ritmo real de la pista.
     */
    progreso: Float = 0f,
    /**
     * La portada de la cancion. Si viene, ES la superficie del disco: se recorta
     * en circulo y los surcos van encima, asi que el disco y la portada son la
     * misma pieza. Sin portada se dibuja el vinilo de la foto.
     */
    caratula: ImageBitmap? = null,
    layer: (String) -> ImageBitmap? = { null },
    onPlayPause: () -> Unit = {},
    onAnterior: () -> Unit = {},
    onSiguiente: () -> Unit = {},
    onLetra: () -> Unit = {},
    onVelocidad: () -> Unit = {},
    onVolumen: (Float) -> Unit = {},
    onBalance: (Float) -> Unit = {},
) {
    val mueble = layer("base")
    val disco = layer("disco")
    val luz = layer("luz")
    val brazo = layer("brazo")
    val sombra = layer("sombra")

    val girando = playing && hayPista
    val msPorVuelta = if (velocidad45) Tocadiscos.MS_POR_VUELTA_45 else Tocadiscos.MS_POR_VUELTA_33

    // La tecla que tiene el dedo encima. Se hunde mientras dura el toque, y la
    // de play ademas se queda hundida todo el rato que suena.
    var apretada by remember { mutableStateOf<Tecla?>(null) }

    // El giro se acumula cuadro a cuadro y no se saca de la posicion del
    // reproductor: esa posicion llega a saltos de medio segundo, y al girar
    // sobre ella el disco se veia temblar en cada salto. Un plato de verdad no
    // sabe en que segundo va la cancion; solo gira.
    val giro = remember { mutableFloatStateOf(0f) }
    val velocidad = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(girando, msPorVuelta) {
        var antes = 0L
        while (true) {
            val sigue = withFrameNanos { ahora ->
                if (antes != 0L) {
                    val dt = ((ahora - antes) / 1_000_000.0).toFloat().coerceIn(0f, 64f)
                    val objetivo = if (girando) 1f else 0f
                    val paso = dt / if (objetivo > velocidad.floatValue) 420f else 900f
                    velocidad.floatValue = if (objetivo > velocidad.floatValue) {
                        (velocidad.floatValue + paso).coerceAtMost(1f)
                    } else {
                        (velocidad.floatValue - paso).coerceAtLeast(0f)
                    }
                    if (velocidad.floatValue > 0f) {
                        giro.floatValue = (
                            giro.floatValue + dt * velocidad.floatValue * (360f / msPorVuelta)
                            ) % 360f
                    }
                }
                antes = ahora
                velocidad.floatValue > 0f || girando
            }
            if (!sigue) break
        }
    }

    // La aguja avanza con la cancion y vuelve a su descanso al pausar o al
    // terminar. Con la barra fuera, este es el unico avance que queda a la
    // vista, asi que se mueve de verdad y no a saltos: la posicion llega cada
    // medio segundo y el arco se anima entre una lectura y la siguiente.
    val anguloBrazo by animateFloatAsState(
        targetValue = if (girando) Tocadiscos.ARCO_AGUJA * progreso.coerceIn(0f, 1f) else 0f,
        animationSpec = tween(durationMillis = 900, easing = LinearEasing),
        label = "anguloBrazo",
    )
    val presenciaBrazo = 1f

    // Las teclas son los controles: no hay botones flotantes encima del mueble.
    val gestos = Modifier.pointerInput(Unit) {
        awaitEachGesture {
            val abajo = awaitFirstDown(requireUnconsumed = false)
            val zona = Tocadiscos.zonaEn(abajo.position, size.width.toFloat())
            if (zona == null) return@awaitEachGesture
            // El toque en una tecla se consume aca: si no, el gesto sigue de
            // largo y el reproductor lo lee como un deslizamiento lateral, que
            // cambia de cancion. Eso es lo que hacia que una tecla pareciera
            // retroceder la pista.
            abajo.consume()
            apretada = zona.tecla
            var recorrido = 0f
            var anterior = abajo.position
            var ultimoBalance = Tocadiscos.balanceEn(abajo.position.y, size.height.toFloat())
            while (true) {
                val evento = awaitPointerEvent()
                val cambio = evento.changes.firstOrNull { it.id == abajo.id } ?: break
                if (cambio.changedToUpIgnoreConsumed()) break
                recorrido += (cambio.position - anterior).getDistance()
                anterior = cambio.position
                if (zona.tecla == Tecla.BALANCE) {
                    val b = Tocadiscos.balanceEn(cambio.position.y, size.height.toFloat())
                    if (b != ultimoBalance) {
                        ultimoBalance = b
                        onBalance(b)
                    }
                }
                cambio.consume()
            }
            apretada = null
            // Un arrastre sobre el fader ya movio el balance; el resto cuenta
            // como toque si el dedo no se fue a ningun lado.
            if (recorrido < 14f) {
                when (zona.tecla) {
                    Tecla.VOLUMEN_ARRIBA -> onVolumen(0.06f)
                    Tecla.VOLUMEN_ABAJO -> onVolumen(-0.06f)
                    Tecla.BALANCE -> onBalance(ultimoBalance)
                    Tecla.ANTERIOR -> onAnterior()
                    Tecla.SIGUIENTE -> onSiguiente()
                    Tecla.LETRA -> onLetra()
                    Tecla.VELOCIDAD -> onVelocidad()
                    Tecla.PLAY -> onPlayPause()
                }
            }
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

    Canvas(modifier.then(gestos)) {
        val escala = size.width / Tocadiscos.MARCO_W
        val ancho = (Tocadiscos.MARCO_W * escala).roundToInt()
        val alto = (Tocadiscos.MARCO_H * escala).roundToInt()
        clipRect(0f, 0f, size.width, size.height) {
            // 1) El mueble, con su plato y su botonera: la foto entera.
            capa(mueble, escala, ancho, alto)

            // 1b) Las teclas hundidas. La de play mientras suena; cualquiera
            //     mientras el dedo esta encima. Es la misma foto corrida hacia
            //     abajo con el hueco en sombra, no un dibujo nuevo.
            if (girando) teclaHundida(mueble, escala, Tocadiscos.ZONAS.first { it.tecla == Tecla.PLAY })
            apretada?.let { t ->
                if (!(t == Tecla.PLAY && girando)) {
                    Tocadiscos.ZONAS.firstOrNull { it.tecla == t }?.let { teclaHundida(mueble, escala, it) }
                }
            }
            // La luz del 33/45 solo esta encendida cuando el plato va a 45.
            if (velocidad45) {
                luzVelocidad(escala, hundida = apretada == Tecla.VELOCIDAD)
            }

            // 2) El disco, girando sobre el pin. La luz NO gira con el.
            val r = Tocadiscos.RADIO_DISCO * escala
            val cx = Tocadiscos.PIN_X * escala
            val cy = Tocadiscos.PIN_Y * escala
            val lado = (r * 2f).roundToInt()
            rotate(giro.floatValue, pivot = Offset(cx, cy)) {
                // El vinilo primero, siempre: es el disco. La portada no lo
                // reemplaza, se imprime encima.
                drawImage(
                    image = disco,
                    srcOffset = IntOffset.Zero,
                    srcSize = IntSize(disco.width, disco.height),
                    dstOffset = IntOffset((cx - r).roundToInt(), (cy - r).roundToInt()),
                    dstSize = IntSize(lado, lado),
                    filterQuality = FilterQuality.High,
                )
                if (caratula != null) {
                    // La portada va impresa en la cara del disco: un circulo
                    // dentro del vinilo, para que el borde del disco y su aro
                    // sigan viendose por fuera.
                    val rCara = r * 0.90f
                    val ladoCara = (rCara * 2f).roundToInt()
                    val m = minOf(caratula.width, caratula.height)
                    val circulo = Path().apply {
                        addOval(
                            androidx.compose.ui.geometry.Rect(
                                Offset(cx - rCara, cy - rCara),
                                androidx.compose.ui.geometry.Size(rCara * 2f, rCara * 2f),
                            ),
                        )
                    }
                    clipPath(circulo) {
                        drawImage(
                            image = caratula,
                            srcOffset = IntOffset(
                                (caratula.width - m) / 2,
                                (caratula.height - m) / 2,
                            ),
                            srcSize = IntSize(m, m),
                            dstOffset = IntOffset((cx - rCara).roundToInt(), (cy - rCara).roundToInt()),
                            dstSize = IntSize(ladoCara, ladoCara),
                            filterQuality = FilterQuality.High,
                        )
                    }
                }
                // Las ranuras del vinilo, dibujadas en codigo, van ENCIMA de la
                // portada: finas, parejas y mas marcadas hacia el borde, como
                // las de un disco de verdad. Se dibujan en codigo porque la
                // textura de la foto no sobrevive al tamano de un telefono y
                // desaparecia sobre la portada.
                val rInterior = r * 0.30f
                val rExterior = r * 0.985f
                var radio = rInterior
                while (radio <= rExterior) {
                    val t = (radio - rInterior) / (rExterior - rInterior)
                    drawCircle(
                        color = Color.Black.copy(alpha = 0.10f + 0.16f * t),
                        radius = radio,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.1f * escala),
                    )
                    radio += 4f * escala
                }
            }
            if (luz != null) {
                drawImage(
                    image = luz,
                    srcOffset = IntOffset.Zero,
                    srcSize = IntSize(luz.width, luz.height),
                    dstOffset = IntOffset((cx - r).roundToInt(), (cy - r).roundToInt()),
                    dstSize = IntSize(lado, lado),
                    // Sobre una portada clara el reflejo de la foto quema: se
                    // deja a media fuerza y el brillo lo ponen los surcos.
                    alpha = if (caratula != null) 0.5f else 1f,
                    blendMode = BlendMode.Multiply,
                    filterQuality = FilterQuality.High,
                )
            }

            // 3) El brazo y su sombra, girando sobre el pivote: la aguja avanza
            //    sobre el disco con la cancion y vuelve al descanso al pausar.
            if (presenciaBrazo > 0.001f) {
                rotate(anguloBrazo, pivot = Offset(Tocadiscos.PIVOTE_X * escala, Tocadiscos.PIVOTE_Y * escala)) {
                    if (sombra != null) capa(sombra, escala, ancho, alto, alfa = presenciaBrazo)
                    if (brazo != null) capa(brazo, escala, ancho, alto, alfa = presenciaBrazo)
                }
            }
        }
    }
}

/**
 * Una tecla hundida: se vuelve a pintar la misma foto de esa tecla corrida
 * hacia abajo, y el hueco que deja arriba se tapa con sombra. Nada inventado.
 */
private fun DrawScope.teclaHundida(mueble: ImageBitmap, escala: Float, zona: Zona) {
    val dz = Tocadiscos.HUNDIDO * escala
    val x = (zona.x0 * escala).roundToInt()
    val y = (zona.y0 * escala).roundToInt()
    val w = ((zona.x1 - zona.x0) * escala).roundToInt()
    val h = ((zona.y1 - zona.y0) * escala).roundToInt()
    drawImage(
        image = mueble,
        srcOffset = IntOffset(zona.x0.roundToInt(), zona.y0.roundToInt()),
        srcSize = IntSize((zona.x1 - zona.x0).roundToInt(), (zona.y1 - zona.y0).roundToInt()),
        dstOffset = IntOffset(x, (y + dz).roundToInt()),
        dstSize = IntSize(w, h),
        filterQuality = FilterQuality.High,
    )
    // El hueco de arriba: la sombra del canto de la tecla que se fue abajo.
    drawRect(Color.Black.copy(alpha = 0.55f), Offset(x.toFloat(), y.toFloat()), Size(w.toFloat(), dz))
    // Y la cara pierde un poco de luz, como una tecla hundida.
    drawRect(Color.Black.copy(alpha = 0.07f), Offset(x.toFloat(), y + dz), Size(w.toFloat(), h.toFloat()))
}

/**
 * La luz del 33/45, encendida.
 *
 * Es el indicador que ya trae el mueble, medido en su foto: 13 x 5 px, la
 * misma pieza que el del 45, que ahi esta apagado. No se agranda ni un pixel;
 * lo unico que se hace es subirle el brillo, con un halo de 1,4 px. Y si la
 * tecla esta hundida, la luz baja con ella.
 */
private fun DrawScope.luzVelocidad(escala: Float, hundida: Boolean) {
    val dz = if (hundida) Tocadiscos.HUNDIDO * escala else 0f
    val x0 = Tocadiscos.LUZ_X0 * escala
    val y0 = Tocadiscos.LUZ_Y0 * escala + dz
    val x1 = Tocadiscos.LUZ_X1 * escala
    val y1 = Tocadiscos.LUZ_Y1 * escala + dz
    val halo = 1.4f * escala
    drawRect(
        Color(0x2EF8F6F0),
        Offset(x0 - halo, y0 - halo),
        Size((x1 - x0) + halo * 2f, (y1 - y0) + halo * 2f),
    )
    drawRect(Color(0xFFF8F6F0), Offset(x0, y0), Size(x1 - x0, y1 - y0))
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

/**
 * La portada de la cancion, como imagen, para que sea la cara del disco.
 *
 * Se pide a 640 px: el disco ocupa media pantalla como mucho, y mas resolucion
 * que eso solo gasta memoria. Null mientras carga o si no hay portada, y ahi el
 * tocadiscos dibuja el vinilo de la foto, que es como estaba antes.
 */
@Composable
internal fun rememberCoverBitmap(url: String?): ImageBitmap? {
    val context: PlatformContext = LocalPlatformContext.current
    var imagen by remember(url) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(url) {
        if (url.isNullOrBlank()) {
            imagen = null
            return@LaunchedEffect
        }
        imagen = runCatching {
            val pedido = ImageRequest.Builder(context).data(url).size(640).build()
            (SingletonImageLoader.get(context).execute(pedido) as? SuccessResult)
                ?.image
                ?.toImageBitmap()
        }.getOrNull()
    }
    return imagen
}
