package com.music.bitchord.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * El tema Cuadrante: un instrumento de aguja, copiado de la referencia que mando
 * Shiro, no interpretado.
 *
 * Estructura, de arriba abajo: la linea de "ahora suena" con el contador de la
 * cola, la portada grande con la pastilla del album encima, titulo, artista y la
 * linea del formato; y debajo el arco abierto de velocimetro con los controles y
 * los tiempos DENTRO del arco. La barra de progreso es la linea roja corta sobre
 * la escala, abajo a la izquierda.
 *
 * Todo se dibuja sobre un marco fijo de 1080 x 2340 y se escala al ancho real,
 * asi las posiciones son las de la lamina aprobada en cualquier telefono.
 */
private const val MARCO_ANCHO = 1080f
private const val MARCO_ALTO = 2340f

/** El rojo del cuadrante: es de este tema y no cambia con la piel. */
private val ACENTO = Color(0xFFD6262C)
private val TEXTO = Color(0xFFF2F0F3)
private val TEXTO_SUAVE = Color(0xFF96919A)
private val TEXTO_TENUE = Color(0xFFE4E1E7)

/** Zonas que responden a un toque, en pixeles del marco. */
private enum class ZonaCuadrante { PLAY, ANTERIOR, SIGUIENTE, COLA, LETRA, SALIDA, FAVORITO, ALEATORIO, MENU, REPETIR }

private data class BlancoCuadrante(val zona: ZonaCuadrante, val x: Float, val y: Float, val r: Float)

private val BLANCOS_CUADRANTE = listOf(
    // Cada tecla responde en el centro de su celda de la banda.
    BlancoCuadrante(ZonaCuadrante.ALEATORIO, 131f, 1907f, 66f),
    BlancoCuadrante(ZonaCuadrante.FAVORITO, 247f, 1817f, 66f),
    BlancoCuadrante(ZonaCuadrante.COLA, 389f, 1762f, 66f),
    BlancoCuadrante(ZonaCuadrante.PLAY, 540f, 1747f, 74f),
    BlancoCuadrante(ZonaCuadrante.LETRA, 683f, 1762f, 66f),
    BlancoCuadrante(ZonaCuadrante.REPETIR, 820f, 1817f, 66f),
    BlancoCuadrante(ZonaCuadrante.MENU, 930f, 1902f, 66f),
    // Y abajo, los tiempos y el anterior/siguiente.
    BlancoCuadrante(ZonaCuadrante.ANTERIOR, 315f, 2202f, 74f),
    BlancoCuadrante(ZonaCuadrante.SIGUIENTE, 751f, 2202f, 74f),
)

@Composable
fun CuadranteDeck(
    modifier: Modifier = Modifier,
    playing: Boolean = false,
    progreso: Float = 0f,
    volumen: Float = 0.5f,
    caratula: ImageBitmap? = null,
    placa: ImageBitmap? = null,
    titulo: String = "",
    artista: String = "",
    formato: String = "",
    cola: String = "",
    transcurrido: String = "",
    restante: String = "",
    onPlayPause: () -> Unit = {},
    onAnterior: () -> Unit = {},
    onSiguiente: () -> Unit = {},
    onLetra: () -> Unit = {},
    onCola: () -> Unit = {},
    onSalida: () -> Unit = {},
    onVolumen: (Float) -> Unit = {},
    favorito: Boolean = false,
    aleatorio: Boolean = false,
    onFavorito: () -> Unit = {},
    onAleatorio: () -> Unit = {},
    onMenu: () -> Unit = {},
    onRepetir: () -> Unit = {},
) {
    val medidor = rememberTextMeasurer()
    var arrastrando by remember { mutableFloatStateOf(0f) }

    Box(
        modifier.pointerInput(Unit) {
            detectTapGestures { punto ->
                val escala = size.width / MARCO_ANCHO
                val x = punto.x / escala
                val y = punto.y / escala
                val golpe = BLANCOS_CUADRANTE.firstOrNull { hypot(x - it.x, y - it.y) <= it.r }
                when (golpe?.zona) {
                    ZonaCuadrante.PLAY -> onPlayPause()
                    ZonaCuadrante.ANTERIOR -> onAnterior()
                    ZonaCuadrante.SIGUIENTE -> onSiguiente()
                    ZonaCuadrante.COLA -> onCola()
                    ZonaCuadrante.LETRA -> onLetra()
                    ZonaCuadrante.SALIDA -> onSalida()
                    ZonaCuadrante.FAVORITO -> onFavorito()
                    ZonaCuadrante.ALEATORIO -> onAleatorio()
                    ZonaCuadrante.MENU -> onMenu()
                    ZonaCuadrante.REPETIR -> onRepetir()
                    null -> Unit
                }
            }
        }.pointerInput(Unit) {
            // Arrastrar sobre el arco cambia el volumen: el angulo se lleva al
            // tramo del arco y se convierte en 0..1.
            detectDragGestures(
                onDragStart = { arrastrando = 1f },
                onDragEnd = { arrastrando = 0f },
                onDragCancel = { arrastrando = 0f },
            ) { cambio, _ ->
                val escala = size.width / MARCO_ANCHO
                val x = cambio.position.x / escala
                val y = cambio.position.y / escala
                var ang = (atan2(y - CUAD_CY, x - CUAD_CX) * 180f / PI.toFloat() + 360f) % 360f
                if (ang < 180f) ang += 360f
                val t = ((ang - MARCA_INICIO) / (MARCA_FIN - MARCA_INICIO)).coerceIn(0f, 1f)
                onVolumen(t)
            }
        },
    ) {
        // 1) El fondo: la portada misma, estirada y borroneada como cristal, para
        // que la pantalla tome su color. Si cambia la caratula, cambia el fondo.
        if (caratula != null) {
            Image(
                bitmap = caratula,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(64.dp),
            )
        } else if (placa != null) {
            Image(
                bitmap = placa,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        // El velo: sin el, el cristal se come los textos. Arriba menos, abajo
        // mas, que es donde viven los controles.
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.60f),
                            Color.Black.copy(alpha = 0.72f),
                            Color.Black.copy(alpha = 0.90f),
                        ),
                    ),
                ),
        )
        Canvas(Modifier.fillMaxSize()) {
            drawRoundRect(
                color = Color(0xFF4A464E).copy(alpha = 0.55f),
                topLeft = Offset(6f, 6f),
                size = Size(size.width - 12f, size.height - 12f),
                cornerRadius = CornerRadius(44f, 44f),
                style = Stroke(width = 3f),
            )
            val escala = size.width / MARCO_ANCHO
            val alto = MARCO_ALTO * escala
            fun px(v: Float) = v * escala

            // 2) Linea de arriba.
            circulo(px(84f), px(240f), px(40f))
            chevron(px(84f), px(240f), escala)
            texto(medidor, "AHORA SUENA", px(540f), px(196f), 26f * escala, TEXTO_SUAVE, centrado = true, espaciado = 3f)
            texto(medidor, cola, px(540f), px(238f), 24f * escala, TEXTO_TENUE, centrado = true)
            circulo(px(996f), px(228f), px(40f))
            cast(px(996f), px(228f), escala)

            // 3) La portada, grande, con las pastillas encima del borde.
            val arte = px(980f)
            val ax = px(50f)
            val ay = px(405f)
            if (caratula != null) {
                // Zoom al centro: la caratula ocupa todo el cuadrado, sin el
                // marco claro que traen muchas portadas.
                val m = (minOf(caratula.width, caratula.height) / ZOOM_PORTADA).toInt()
                val recorte = Path().apply {
                    addRoundRect(
                        androidx.compose.ui.geometry.RoundRect(
                            Rect(Offset(ax, ay), Size(arte, arte)),
                            CornerRadius(px(28f), px(28f)),
                        ),
                    )
                }
                clipPath(recorte) {
                    drawImage(
                        image = caratula,
                        srcOffset = IntOffset((caratula.width - m) / 2, (caratula.height - m) / 2),
                        srcSize = IntSize(m, m),
                        dstOffset = IntOffset(ax.roundToInt(), ay.roundToInt()),
                        dstSize = IntSize(arte.roundToInt(), arte.roundToInt()),
                        filterQuality = FilterQuality.High,
                    )
                }
            }
            // Pastilla del album, sobre el borde superior del arte.
            pastilla(medidor, titulo, px(540f), ay + px(34f), escala)
            // Pastilla chica de la fuente, arriba a la izquierda del arte.
            drawRoundRect(
                color = Color(0xFF141315),
                topLeft = Offset(ax + px(24f), ay - px(8f)),
                size = Size(px(118f), px(38f)),
                cornerRadius = CornerRadius(px(6f), px(6f)),
            )
            texto(medidor, "SINT", ax + px(36f), ay + px(2f), 20f * escala, Color(0xFFE6E2E8), espaciado = 2f)

            // 4) Titulo, artista y formato, pegados debajo del arte.
            val abajo = ay + arte
            texto(medidor, artista, px(540f), abajo + px(196f), 30f * escala, TEXTO_SUAVE, centrado = true)
            texto(medidor, titulo, px(540f), abajo + px(140f), 34f * escala, TEXTO, centrado = true, negrita = true)
            texto(medidor, formato, px(540f), abajo + px(252f), 20f * escala, TEXTO_TENUE, centrado = true, espaciado = 2f)

            // 5) El cuadrante, copiado del vector que mando Shiro: el centro
            // queda abajo, fuera de la pantalla, y todo se ordena en anillos
            // concentricos alrededor de el. Las marcas van por dentro, la banda
            // de las teclas por fuera, y los tiempos y el anterior/siguiente
            // cerca del centro.
            val centro = Offset(px(CUAD_CX), px(CUAD_CY))

            // 5a) Las marcas: alternan largas y cortas sobre su propio arco.
            val marcas = 44
            for (i in 0..marcas) {
                val a = (MARCA_INICIO + (MARCA_FIN - MARCA_INICIO) * i / marcas) * PI.toFloat() / 180f
                val larga = i % 4 == 0
                val fuera = px(MARCA_R)
                val dentro = px(MARCA_R - if (larga) 44f else 30f)
                drawLine(
                    color = if (larga) Color(0xFFCFCBD2) else Color(0xFF8A868E),
                    start = Offset(centro.x + fuera * cos(a), centro.y + fuera * sin(a)),
                    end = Offset(centro.x + dentro * cos(a), centro.y + dentro * sin(a)),
                    strokeWidth = if (larga) px(3.5f) else px(3f),
                )
            }

            // 5b) La banda curva de las teclas: un anillo dividido en celdas por
            // lineas radiales finas, con sus dos bordes curvos.
            val banda = Path().apply {
                val a0 = BANDA_INICIO * PI.toFloat() / 180f
                val a1 = BANDA_FIN * PI.toFloat() / 180f
                val pasos = 64
                for (i in 0..pasos) {
                    val a = a0 + (a1 - a0) * i / pasos
                    val x = centro.x + px(BANDA_FUERA) * cos(a)
                    val y = centro.y + px(BANDA_FUERA) * sin(a)
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                }
                for (i in pasos downTo 0) {
                    val a = a0 + (a1 - a0) * i / pasos
                    lineTo(centro.x + px(BANDA_DENTRO) * cos(a), centro.y + px(BANDA_DENTRO) * sin(a))
                }
                close()
            }
            drawPath(banda, Color(0xFF1A191B).copy(alpha = 0.55f))
            drawPath(banda, Color(0xFF6E6A72).copy(alpha = 0.85f), style = Stroke(width = px(2.4f)))
            // Las divisiones entre celdas.
            for (ang in DIVISIONES) {
                val a = ang * PI.toFloat() / 180f
                drawLine(
                    color = Color(0xFF6E6A72).copy(alpha = 0.85f),
                    start = Offset(centro.x + px(BANDA_DENTRO) * cos(a), centro.y + px(BANDA_DENTRO) * sin(a)),
                    end = Offset(centro.x + px(BANDA_FUERA) * cos(a), centro.y + px(BANDA_FUERA) * sin(a)),
                    strokeWidth = px(2f),
                )
            }

            // 5c) La celda del play: mas alta, sobresale hacia arriba y tiene su
            // propio contorno, como el testigo de un velocimetro.
            val celdaPlay = Path().apply {
                val a0 = CELDA_PLAY_INICIO * PI.toFloat() / 180f
                val a1 = CELDA_PLAY_FIN * PI.toFloat() / 180f
                // El borde de arriba es una recta, no un arco: asi la tecla se
                // ve levantada sobre la banda, como en el vector.
                moveTo(centro.x + px(BANDA_PLAY_FUERA) * cos(a0), centro.y + px(BANDA_PLAY_FUERA) * sin(a0))
                lineTo(centro.x + px(BANDA_PLAY_FUERA) * cos(a1), centro.y + px(BANDA_PLAY_FUERA) * sin(a1))
                val pasos = 24
                val ancho = 2.6f * PI.toFloat() / 180f
                for (i in pasos downTo 0) {
                    val a = (a0 - ancho) + ((a1 + ancho) - (a0 - ancho)) * i / pasos
                    lineTo(centro.x + px(CELDA_PLAY_DENTRO) * cos(a), centro.y + px(CELDA_PLAY_DENTRO) * sin(a))
                }
                close()
            }
            drawPath(celdaPlay, Color(0xFF232124).copy(alpha = 0.75f))
            drawPath(celdaPlay, Color(0xFFE8E5EA), style = Stroke(width = px(3f)))

            // 6) El progreso: una aguja recta que nace en la escala y baja en
            // diagonal hasta su punto rojo.
            val avance = progreso.coerceIn(0f, 1f)
            val anguloAguja = (MARCA_INICIO + (MARCA_FIN - MARCA_INICIO) * avance) * PI.toFloat() / 180f
            val desdeR = px(MARCA_R)
            val hastaR = px(MARCA_R - 150f)
            val punta = Offset(centro.x + hastaR * cos(anguloAguja), centro.y + hastaR * sin(anguloAguja))
            drawLine(
                color = ACENTO,
                start = Offset(centro.x + desdeR * cos(anguloAguja), centro.y + desdeR * sin(anguloAguja)),
                end = punta,
                strokeWidth = px(5.5f),
            )
            drawCircle(color = ACENTO, radius = px(8f), center = punta)

            // 7) Las teclas, cada una en el centro de su celda.
            aleatorio(px(132f), px(1938f), escala * 1.18f, aleatorio)
            corazon(px(251f), px(1852f), escala * 1.18f, favorito)
            texto(medidor, "99", px(391f), px(1797f), 40f * escala, TEXTO, centrado = true)
            play(px(534f), px(1778f), escala * 1.18f, playing)
            lista(px(696f), px(1799f), escala * 1.18f)
            repetir(px(818f), px(1847f), escala * 1.18f)
            puntosSuspensivos(px(941f), px(1932f), escala * 1.18f)

            // 8) Los tiempos, centrados, con anterior y siguiente en circulos.
            texto(medidor, transcurrido, px(540f), px(2184f), 44f * escala, TEXTO, centrado = true, negrita = true)
            texto(medidor, restante, px(540f), px(2236f), 40f * escala, TEXTO_SUAVE, centrado = true)
            circulo(px(316f), px(2256f), px(62f))
            anterior(px(316f), px(2256f), escala * 1.4f)
            circulo(px(751f), px(2255f), px(62f))
            siguiente(px(751f), px(2255f), escala * 1.4f)

            // El volumen se dibuja como una aguja corta sobre la escala.
            val av = (MARCA_INICIO + (MARCA_FIN - MARCA_INICIO) * volumen.coerceIn(0f, 1f)) * PI.toFloat() / 180f
            drawLine(
                color = Color(0xFFCFCDD2),
                start = Offset(centro.x + px(MARCA_R - 70f) * cos(av), centro.y + px(MARCA_R - 70f) * sin(av)),
                end = Offset(centro.x + px(MARCA_R - 6f) * cos(av), centro.y + px(MARCA_R - 6f) * sin(av)),
                strokeWidth = px(3f),
            )
        }
    }
}

/**
 * Todo lo de abajo esta medido sobre el vector que mando Shiro, escalado a este
 * marco (1080 de ancho). El centro del cuadrante queda DEBAJO de la pantalla,
 * en y = 2440: por eso el arco es un domo y no un cuenco, y por eso las teclas
 * quedan arriba y los tiempos adentro.
 */
private const val CUAD_CX = 540f
private const val CUAD_CY = 2377f

/** La escala de marcas, por dentro de la banda de teclas. */
private const val MARCA_R = 493f
private const val MARCA_INICIO = 186f
private const val MARCA_FIN = 354f

/** La banda curva de las teclas. */
private const val BANDA_DENTRO = 536f
private const val BANDA_FUERA = 662f
private const val BANDA_INICIO = 216f
private const val BANDA_FIN = 324f

/** La celda del play, que sobresale. */
private const val BANDA_PLAY_FUERA = 662f
private const val CELDA_PLAY_DENTRO = 536f
private const val CELDA_PLAY_INICIO = 261.5f
private const val CELDA_PLAY_FIN = 278.5f

/** Donde termina una celda y empieza la siguiente. */
private val DIVISIONES = listOf(238.4f, 251f, 263.7f, 276f, 288.1f, 300.3f)

private fun DrawScope.texto(
    medidor: TextMeasurer,
    texto: String,
    x: Float,
    y: Float,
    tamano: Float,
    color: Color,
    centrado: Boolean = false,
    negrita: Boolean = false,
    espaciado: Float = 0f,
) {
    if (texto.isEmpty()) return
    val medida = medidor.measure(
        text = texto,
        style = TextStyle(
            color = color,
            fontSize = tamano.sp,
            fontWeight = if (negrita) FontWeight.Bold else FontWeight.Normal,
            letterSpacing = espaciado.sp,
        ),
    )
    val dx = if (centrado) x - medida.size.width / 2f else x
    drawText(medida, topLeft = Offset(dx, y))
}

private fun DrawScope.circulo(x: Float, y: Float, r: Float) {
    drawCircle(color = Color(0xFF78747A), radius = r, center = Offset(x, y), style = Stroke(width = 3f))
}

private fun DrawScope.chevron(x: Float, y: Float, escala: Float) {
    val p = Path().apply {
        moveTo(x - 12f * escala, y - 6f * escala)
        lineTo(x, y + 8f * escala)
        lineTo(x + 12f * escala, y - 6f * escala)
    }
    drawPath(p, Color(0xFFF2F0F3), style = Stroke(width = 4f * escala))
}

private fun DrawScope.cast(x: Float, y: Float, escala: Float) {
    val w = 14f * escala
    val h = 12f * escala
    drawRect(
        color = Color(0xFFF2F0F3),
        topLeft = Offset(x - w, y - h),
        size = Size(w * 2f, h * 2f),
        style = Stroke(width = 3f * escala),
    )
    drawArc(
        color = Color(0xFFF2F0F3),
        startAngle = 180f,
        sweepAngle = 90f,
        useCenter = false,
        topLeft = Offset(x - 22f * escala, y - 2f * escala),
        size = Size(24f * escala, 24f * escala),
        style = Stroke(width = 3f * escala),
    )
}

private fun DrawScope.play(x: Float, y: Float, escala: Float, playing: Boolean) {
    if (playing) {
        drawRect(
            color = Color(0xFFF2F0F3),
            topLeft = Offset(x - 12f * escala, y - 22f * escala),
            size = Size(9f * escala, 44f * escala),
        )
        drawRect(
            color = Color(0xFFF2F0F3),
            topLeft = Offset(x + 3f * escala, y - 22f * escala),
            size = Size(9f * escala, 44f * escala),
        )
    } else {
        val p = Path().apply {
            moveTo(x - 14f * escala, y - 26f * escala)
            lineTo(x - 14f * escala, y + 26f * escala)
            lineTo(x + 30f * escala, y)
            close()
        }
        drawPath(p, Color(0xFFF2F0F3))
    }
}

private fun DrawScope.ecualizador(x: Float, y: Float, escala: Float) {
    val alturas = listOf(18f, 34f, 12f, 28f)
    alturas.forEachIndexed { i, h ->
        val cx = x + i * 16f * escala
        drawLine(
            color = Color(0xFFF2F0F3),
            start = Offset(cx, y - h / 2f * escala),
            end = Offset(cx, y + h / 2f * escala),
            strokeWidth = 5f * escala,
        )
    }
}

private fun DrawScope.anterior(x: Float, y: Float, escala: Float) {
    drawRect(
        color = Color(0xFFF2F0F3),
        topLeft = Offset(x - 22f * escala, y - 16f * escala),
        size = Size(6f * escala, 32f * escala),
    )
    val p = Path().apply {
        moveTo(x + 10f * escala, y - 16f * escala)
        lineTo(x + 10f * escala, y + 16f * escala)
        lineTo(x - 16f * escala, y)
        close()
    }
    drawPath(p, Color(0xFFF2F0F3))
}

private fun DrawScope.siguiente(x: Float, y: Float, escala: Float) {
    drawRect(
        color = Color(0xFFF2F0F3),
        topLeft = Offset(x + 16f * escala, y - 16f * escala),
        size = Size(6f * escala, 32f * escala),
    )
    val p = Path().apply {
        moveTo(x - 10f * escala, y - 16f * escala)
        lineTo(x - 10f * escala, y + 16f * escala)
        lineTo(x + 16f * escala, y)
        close()
    }
    drawPath(p, Color(0xFFF2F0F3))
}

private fun DrawScope.pastilla(medidor: TextMeasurer, texto: String, cx: Float, bordeSuperior: Float, escala: Float) {
    if (texto.isEmpty()) return
    val medida = medidor.measure(
        text = texto.uppercase(),
        style = TextStyle(color = Color(0xFF101012), fontSize = 34f.sp, fontWeight = FontWeight.Bold),
    )
    val ancho = medida.size.width + 52f * escala
    val alto = 66f * escala
    val izq = cx - ancho / 2f
    val arriba = bordeSuperior - alto / 2f
    drawRoundRect(
        color = Color(0xFFEEECEE),
        topLeft = Offset(izq, arriba),
        size = Size(ancho, alto),
        cornerRadius = CornerRadius(8f * escala, 8f * escala),
    )
    drawText(medida, topLeft = Offset(izq + 26f * escala, arriba + (alto - medida.size.height) / 2f))
}

/** Cuanto se acerca el centro de la caratula para que el arte vaya a sangre. */
private const val ZOOM_PORTADA = 1.30f

/** El play grande de encima de la portada: grande, centrado y con su sombra. */
private fun DrawScope.playGrande(x: Float, y: Float, escala: Float, playing: Boolean) {
    if (playing) {
        drawRect(
            color = Color(0xFFFAF8FA),
            topLeft = Offset(x - 26f * escala, y - 44f * escala),
            size = Size(20f * escala, 88f * escala),
        )
        drawRect(
            color = Color(0xFFFAF8FA),
            topLeft = Offset(x + 8f * escala, y - 44f * escala),
            size = Size(20f * escala, 88f * escala),
        )
    } else {
        val p = Path().apply {
            moveTo(x - 30f * escala, y - 52f * escala)
            lineTo(x - 30f * escala, y + 52f * escala)
            lineTo(x + 62f * escala, y)
            close()
        }
        drawPath(p, Color(0xFFFAF8FA))
    }
}

/**
 * El corazon: vacio cuando la cancion no esta en favoritos, lleno y rojo cuando
 * si. Es la misma accion que el corazon del reproductor de siempre.
 */
private fun DrawScope.corazon(x: Float, y: Float, escala: Float, lleno: Boolean) {
    val ancho = 30f * escala
    val alto = 27f * escala
    val p = Path().apply {
        moveTo(x, y + alto)
        cubicTo(x - ancho * 1.5f, y - alto * 0.2f, x - ancho * 0.7f, y - alto * 1.4f, x, y - alto * 0.45f)
        cubicTo(x + ancho * 0.7f, y - alto * 1.4f, x + ancho * 1.5f, y - alto * 0.2f, x, y + alto)
        close()
    }
    if (lleno) {
        drawPath(p, ACENTO)
    } else {
        drawPath(p, Color(0xFFF2F0F3), style = Stroke(width = 3.4f * escala))
    }
}

/**
 * El aleatorio: las dos flechas que se cruzan. Apagado es gris; prendido,
 * blanco, como las demas teclas activas.
 */
private fun DrawScope.aleatorio(x: Float, y: Float, escala: Float, prendido: Boolean) {
    val color = if (prendido) Color(0xFFF2F0F3) else Color(0xFFE4E1E7)
    val w = 37f * escala
    val h = 23f * escala
    val grosor = 3.2f * escala
    drawLine(color, Offset(x - w, y - h), Offset(x + w * 0.7f, y + h), strokeWidth = grosor)
    drawLine(color, Offset(x - w, y + h), Offset(x + w * 0.7f, y - h), strokeWidth = grosor)
    // Las puntas de las dos flechas, a la derecha.
    drawLine(color, Offset(x + w * 0.7f, y + h), Offset(x + w * 0.45f, y + h * 0.25f), strokeWidth = grosor)
    drawLine(color, Offset(x + w * 0.7f, y + h), Offset(x + w * 0.3f, y + h * 0.9f), strokeWidth = grosor)
    drawLine(color, Offset(x + w * 0.7f, y - h), Offset(x + w * 0.45f, y - h * 0.25f), strokeWidth = grosor)
    drawLine(color, Offset(x + w * 0.7f, y - h), Offset(x + w * 0.3f, y - h * 0.9f), strokeWidth = grosor)
}

/** Los tres puntos: abren el menu del reproductor, como en el resto de la app. */
private fun DrawScope.puntosSuspensivos(x: Float, y: Float, escala: Float) {
    for (i in -1..1) {
        drawCircle(
            color = Color(0xFFF2F0F3),
            radius = 3.4f * escala,
            center = Offset(x + i * 12f * escala, y),
        )
    }
}

/** La lista de reproduccion: tres lineas y su triangulo. */
private fun DrawScope.lista(x: Float, y: Float, escala: Float) {
    val color = Color(0xFFF2F0F3)
    val w = 26f * escala
    for (i in 0..2) {
        val dy = (i - 1) * 11f * escala
        drawLine(color, Offset(x - w, y + dy), Offset(x + w * 0.35f, y + dy), strokeWidth = 4f * escala)
    }
    val p = Path().apply {
        moveTo(x + w * 0.45f, y - 6f * escala)
        lineTo(x + w * 0.45f, y + 10f * escala)
        lineTo(x + w, y + 2f * escala)
        close()
    }
    drawPath(p, color)
}

/** El repetir: dos flechas que se cierran en circulo. */
private fun DrawScope.repetir(x: Float, y: Float, escala: Float) {
    val color = Color(0xFFF2F0F3)
    val r = 20f * escala
    drawArc(
        color = color,
        startAngle = 40f,
        sweepAngle = 280f,
        useCenter = false,
        topLeft = Offset(x - r, y - r),
        size = Size(r * 2f, r * 2f),
        style = Stroke(width = 4f * escala),
    )
    val p = Path().apply {
        moveTo(x + r * 0.9f, y - r * 0.75f)
        lineTo(x + r * 1.35f, y - r * 0.1f)
        lineTo(x + r * 0.6f, y - r * 0.05f)
        close()
    }
    drawPath(p, color)
}
