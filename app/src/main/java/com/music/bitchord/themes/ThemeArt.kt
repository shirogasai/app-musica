package com.music.bitchord.themes

import kotlinx.serialization.Serializable

/**
 * El bloque `art` de un tema: lo que se dibuja detras del contenido.
 *
 * Todo sale de codigo, en Compose, sin imagenes ni binarios: un tema describe
 * que quiere (un degradado, unas flores, una tira de bombillas) y la app lo
 * pinta. Por eso un tema con arte se importa igual que uno de solo colores y se
 * ve igual en cualquier telefono, a cualquier densidad.
 *
 * Reglas que el pintor garantiza, para que un tema mal medido no se vea roto:
 * nada se dibuja fuera de la capa, ningun ornamento se corta en el borde, y la
 * tira de bombillas calcula cuantas caben en vez de salirse.
 *
 * Las medidas son fracciones, no pixeles: `x`/`y` van de 0 a 1 sobre el ancho y
 * el alto de la capa, y los tamanos son fraccion del lado menor, asi que el
 * mismo archivo se ve igual en un telefono chico y en uno grande.
 */
@Serializable
data class ThemeArt(
    /** Fondo: degradado vertical (o inclinado). Si falta, se usa el color de fondo del tema. */
    val gradient: ArtGradient? = null,
    /** Manchas de luz suaves, tipo reflector. */
    val glow: List<ArtGlow> = emptyList(),
    /** Haces de luz que salen de un punto, como en un concierto. */
    val beams: ArtBeams? = null,
    /** Estrella de puntas detras de algo, tipo cartel. */
    val burst: ArtBurst? = null,
    /** Trama repetida de flores o puntos. */
    val pattern: ArtPattern? = null,
    /** Flores sueltas puestas a mano. */
    val ornaments: List<ArtOrnament> = emptyList(),
    /** Tira de bombillas de marquesina pegada a un borde. */
    val bulbs: ArtBulbs? = null,
    /** Marcas radiales alrededor de un circulo, como las de un dial. */
    val ticks: ArtTicks? = null,
    /** Marco interior. */
    val frame: ArtFrame? = null,
    /** Grano de papel, lo que hace que no se vea plastico. */
    val grain: ArtGrain? = null,
)

@Serializable
data class ArtGradient(
    /** `#RRGGBB` o `#AARRGGBB`. Arriba. */
    val from: String = "",
    /** Abajo. */
    val to: String = "",
    /** 90 es de arriba a abajo; 0 va de izquierda a derecha. */
    val angle: Float = 90f,
)

@Serializable
data class ArtGlow(
    val color: String,
    /** Centro, de 0 a 1. */
    val x: Float = 0.3f,
    val y: Float = 0.15f,
    /** Radio como fraccion del ancho. */
    val radius: Float = 1f,
    val alpha: Float = 0.35f,
)

@Serializable
data class ArtBeams(
    val color: String,
    val x: Float = 0.5f,
    val y: Float = 0f,
    val count: Int = 7,
    /** Apertura total del abanico, en grados. */
    val spread: Float = 120f,
    /** Ancho de cada haz, en grados. */
    val width: Float = 2.5f,
    val alpha: Float = 0.12f,
)

@Serializable
data class ArtBurst(
    val color: String,
    val x: Float = 0.5f,
    val y: Float = 0.3f,
    /** Radio de las puntas y del valle entre puntas, como fraccion del ancho. */
    val outer: Float = 0.45f,
    val inner: Float = 0.14f,
    val spikes: Int = 18,
    val rotation: Float = 0f,
    val alpha: Float = 0.2f,
)

@Serializable
data class ArtPattern(
    /** `flowers` o `dots`. */
    val kind: String = "flowers",
    val color: String,
    /** Distancia entre figuras, como fraccion del lado menor. */
    val spacing: Float = 0.14f,
    /** Tamano de cada figura. */
    val size: Float = 0.012f,
    val alpha: Float = 0.1f,
    /** Desvanece la trama hacia abajo, para que no compita con el texto. */
    val fadeDown: Boolean = true,
)

@Serializable
data class ArtOrnament(
    /** `flower` o `disc`. */
    val kind: String = "flower",
    val color: String,
    val x: Float = 0.8f,
    val y: Float = 0.1f,
    /** Radio, como fraccion del lado menor. */
    val size: Float = 0.08f,
    val alpha: Float = 0.9f,
    /** Color del centro de la flor, o del aro del disco. */
    val center: String = "",
    val outline: String = "",
    val petals: Int = 5,
    val rotation: Float = 0f,
    /** Solo el contorno, sin relleno: el ornamento grande que no tapa nada. */
    val ring: Boolean = false,
)

@Serializable
data class ArtBulbs(
    val color: String,
    /** `left`, `right`, `top` o `bottom`. */
    val side: String = "left",
    /** Margen desde el borde, como fraccion del lado menor. */
    val inset: Float = 0.045f,
    /** Distancia entre bombillas, como fraccion del lado menor. */
    val spacing: Float = 0.032f,
    /** Radio de cada bombilla. */
    val size: Float = 0.008f,
    val alpha: Float = 0.65f,
    /** Halo alrededor de cada bombilla. */
    val glow: Boolean = true,
)

@Serializable
data class ArtTicks(
    val color: String,
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val radius: Float = 0.3f,
    val count: Int = 60,
    val sweep: Float = 360f,
    val start: Float = 0f,
    val length: Float = 0.12f,
    val width: Float = 0.0022f,
    val alpha: Float = 0.5f,
    val majorEvery: Int = 5,
    val majorLength: Float = 0.22f,
)

@Serializable
data class ArtFrame(
    val color: String,
    /** Distancia al borde, como fraccion del lado menor. */
    val inset: Float = 0.024f,
    val width: Float = 0.0028f,
    val alpha: Float = 0.5f,
)

@Serializable
data class ArtGrain(
    val alpha: Float = 0.05f,
    val seed: Int = 7,
    /** Cuantos puntos por cada 100.000 pixeles cuadrados. */
    val density: Int = 60,
)

/** Si el tema no trae nada que dibujar, la capa no se pinta y no cuesta nada. */
fun ThemeArt.isBlank(): Boolean =
    gradient == null && glow.isEmpty() && beams == null && burst == null &&
        pattern == null && ornaments.isEmpty() && bulbs == null && ticks == null &&
        frame == null && grain == null
