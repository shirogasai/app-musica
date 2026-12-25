package com.music.bitchord.themes

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * La geometria del arte de un tema, calculada una sola vez y sin Compose.
 *
 * Esta es la unica definicion de donde va cada cosa: cuantas bombillas caben,
 * que tan adentro se corre una flor para no cortarse, cuantos puntos de grano
 * entran. El pintor de la app recorre esta lista y la dibuja; el test que
 * renderiza a PNG recorre la misma lista y la dibuja. Si el dibujo sale mal,
 * sale mal en los dos lados, que es lo que hace que el PNG sea prueba de lo que
 * la app pinta y no una maqueta aparte.
 *
 * Los colores son ARGB empaquetados en un Int, igual que en Android, para que
 * esto no dependa de Compose.
 */
sealed interface ArtOp {
    /** Degradado que cubre toda la capa. */
    data class LinearFill(
        val from: Int,
        val to: Int,
        val startX: Float,
        val startY: Float,
        val endX: Float,
        val endY: Float,
    ) : ArtOp

    /** Mancha de luz que se apaga hacia el borde. */
    data class Glow(val color: Int, val cx: Float, val cy: Float, val radius: Float) : ArtOp

    /** Poligono relleno: haces, estrella. */
    data class Polygon(val points: FloatArray, val color: Int) : ArtOp

    /** Circulo relleno o de contorno. */
    data class Circle(
        val cx: Float,
        val cy: Float,
        val radius: Float,
        val color: Int,
        val strokeWidth: Float = 0f,
    ) : ArtOp

    /** Elipse rotada: un petalo. */
    data class Oval(
        val cx: Float,
        val cy: Float,
        val rx: Float,
        val ry: Float,
        val rotationDeg: Float,
        val color: Int,
        val strokeWidth: Float = 0f,
        /**
         * La figura es parte de una trama que se repite y puede sangrar por el
         * borde. Un ornamento suelto no: ese entra completo o no se pinta.
         */
        val decoration: Boolean = false,
    ) : ArtOp

    /** Segmento suelto: una marca del dial. */
    data class Line(
        val x0: Float,
        val y0: Float,
        val x1: Float,
        val y1: Float,
        val color: Int,
        val width: Float,
    ) : ArtOp

    /** Marco: rectangulo de contorno. */
    data class StrokeRect(
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float,
        val color: Int,
        val width: Float,
    ) : ArtOp
}

/** Convierte `#RRGGBB` o `#AARRGGBB` en ARGB empaquetado; null si no es un color. */
fun parseHexColorArgb(raw: String): Int? {
    val s = raw.trim().removePrefix("#")
    return try {
        when (s.length) {
            3 -> {
                val r = s[0].digitToInt(16) * 17
                val g = s[1].digitToInt(16) * 17
                val b = s[2].digitToInt(16) * 17
                (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
            6 -> (0xFF shl 24) or s.toLong(16).toInt()
            8 -> s.toLong(16).toInt()
            else -> null
        }
    } catch (_: Exception) {
        null
    }
}

/** Aplica [alpha] (0..1) al canal alfa de un color ya empaquetado. */
private fun withAlpha(color: Int, alpha: Float): Int {
    val a = ((color ushr 24 and 0xFF) * alpha.coerceIn(0f, 1f)).toInt().coerceIn(0, 255)
    return (a shl 24) or (color and 0x00FFFFFF)
}

/**
 * Todo lo que hay que dibujar para [art] en una capa de [width] x [height].
 *
 * El orden de la lista es el orden de pintado: de lo grande y suave a lo chico
 * y definido, asi una flor nunca queda tapada por un haz de luz.
 */
fun buildArtOps(art: ThemeArt, width: Float, height: Float): List<ArtOp> {
    if (width <= 0f || height <= 0f) return emptyList()
    val w = width
    val h = height
    val unit = min(w, h)
    val ops = ArrayList<ArtOp>(256)

    art.gradient?.let { gradient ->
        val from = parseHexColorArgb(gradient.from)
        val to = parseHexColorArgb(gradient.to)
        if (from != null && to != null) {
            val radians = gradient.angle * PI.toFloat() / 180f
            val dx = cos(radians)
            val dy = sin(radians)
            val half = (w * dx + h * dy) / 2f
            ops += ArtOp.LinearFill(
                from = from,
                to = to,
                startX = w / 2f - dx * half,
                startY = h / 2f - dy * half,
                endX = w / 2f + dx * half,
                endY = h / 2f + dy * half,
            )
        }
    }

    art.glow.forEach { glow ->
        val color = parseHexColorArgb(glow.color) ?: return@forEach
        ops += ArtOp.Glow(
            color = withAlpha(color, glow.alpha),
            cx = glow.x * w,
            cy = glow.y * h,
            radius = (glow.radius * w).coerceAtLeast(1f),
        )
    }

    art.beams?.let { beams ->
        val color = parseHexColorArgb(beams.color)
        if (color != null) {
            val originX = beams.x * w
            val originY = beams.y * h
            val count = beams.count.coerceIn(1, 40)
            val length = hypot(w, h) * 1.2f
            val step = if (count == 1) 0f else beams.spread / (count - 1)
            val halfWidth = (beams.width / 2f) * PI.toFloat() / 180f
            for (i in 0 until count) {
                val angle = (90f - beams.spread / 2f + i * step) * PI.toFloat() / 180f
                ops += ArtOp.Polygon(
                    points = floatArrayOf(
                        originX, originY,
                        originX + length * cos(angle - halfWidth), originY + length * sin(angle - halfWidth),
                        originX + length * cos(angle + halfWidth), originY + length * sin(angle + halfWidth),
                    ),
                    color = withAlpha(color, beams.alpha),
                )
            }
        }
    }

    art.burst?.let { burst ->
        val color = parseHexColorArgb(burst.color)
        if (color != null) {
            val cx = burst.x * w
            val cy = burst.y * h
            val spikes = burst.spikes.coerceIn(3, 60)
            val outer = burst.outer * w
            val inner = (burst.inner * w).coerceAtMost(outer * 0.95f)
            val points = FloatArray(spikes * 2 * 2)
            var k = 0
            for (i in 0 until spikes * 2) {
                val radius = if (i % 2 == 0) outer else inner
                val angle = (burst.rotation + i * 180f / spikes) * PI.toFloat() / 180f
                points[k++] = cx + radius * cos(angle)
                points[k++] = cy + radius * sin(angle)
            }
            ops += ArtOp.Polygon(points = points, color = withAlpha(color, burst.alpha))
        }
    }

    art.pattern?.let { pattern ->
        val color = parseHexColorArgb(pattern.color)
        if (color != null && pattern.alpha > 0f) {
            val spacing = (pattern.spacing * unit).coerceAtLeast(8f)
            val radius = (pattern.size * unit).coerceAtLeast(1f)
            val flowers = pattern.kind.trim().lowercase() == "flowers"
            var row = 0
            var y = spacing / 2f
            while (y < h) {
                val offset = if (row % 2 == 0) 0f else spacing / 2f
                var x = spacing / 2f + offset - spacing
                while (x < w) {
                    val fade = if (pattern.fadeDown) (1f - y / h).coerceIn(0f, 1f) else 1f
                    val c = withAlpha(color, pattern.alpha * fade)
                    if (flowers) {
                        addFlower(
                            ops = ops,
                            cx = x,
                            cy = y,
                            radius = radius,
                            petalColor = c,
                            centerColor = null,
                            outlineColor = null,
                            petals = 5,
                            rotation = 0f,
                            ring = false,
                            decoration = true,
                        )
                    } else {
                        ops += ArtOp.Circle(cx = x, cy = y, radius = radius, color = c)
                    }
                    x += spacing
                }
                y += spacing
                row++
            }
        }
    }

    art.ornaments.forEach { ornament ->
        val color = parseHexColorArgb(ornament.color) ?: return@forEach
        val radius = (ornament.size * unit).coerceIn(1f, unit / 2f)
        // El ornamento entra completo o no se pinta: nunca se corta en el borde.
        // Los petalos de una flor sobresalen del radio nominal, asi que el
        // margen que se respeta es el de la flor entera, no el del circulo.
        val kind = ornament.kind.trim().lowercase()
        val extent = if (kind == "disc") radius else flowerExtent(radius)
        val cx = (ornament.x * w).coerceIn(extent, (w - extent).coerceAtLeast(extent))
        val cy = (ornament.y * h).coerceIn(extent, (h - extent).coerceAtLeast(extent))
        val alpha = ornament.alpha.coerceIn(0f, 1f)
        val center = parseHexColorArgb(ornament.center)
        val outline = parseHexColorArgb(ornament.outline)
        when (kind) {
            "disc" -> {
                if (!ornament.ring) {
                    ops += ArtOp.Circle(cx = cx, cy = cy, radius = radius, color = withAlpha(color, alpha))
                }
                if (ornament.ring || center != null) {
                    val ringColor = center ?: color
                    ops += ArtOp.Circle(
                        cx = cx,
                        cy = cy,
                        radius = radius,
                        color = withAlpha(ringColor, alpha),
                        strokeWidth = (radius * 0.06f).coerceAtLeast(1f),
                    )
                }
            }
            else -> addFlower(
                ops = ops,
                cx = cx,
                cy = cy,
                radius = radius,
                petalColor = withAlpha(color, alpha),
                centerColor = center?.let { withAlpha(it, alpha) },
                outlineColor = outline?.let { withAlpha(it, alpha) },
                petals = ornament.petals.coerceIn(3, 12),
                rotation = ornament.rotation,
                ring = ornament.ring,
            )
        }
    }

    art.bulbs?.let { bulbs ->
        val color = parseHexColorArgb(bulbs.color)
        if (color != null) {
            val alpha = bulbs.alpha.coerceIn(0f, 1f)
            val inset = (bulbs.inset * unit).coerceAtLeast(1f)
            val spacing = (bulbs.spacing * unit).coerceAtLeast(4f)
            val radius = (bulbs.size * unit).coerceAtLeast(1f)
            val side = bulbs.side.trim().lowercase()
            val vertical = side == "left" || side == "right"
            val available = (if (vertical) h else w) - inset * 2f
            if (available > 0f) {
                // Cuantas caben, en vez de cuantas se piden: la tira no se sale.
                val count = (available / spacing).toInt().coerceAtLeast(1) + 1
                val step = if (count == 1) 0f else available / (count - 1)
                val fixed = when (side) {
                    "right" -> w - inset
                    "bottom" -> h - inset
                    else -> inset
                }
                for (i in 0 until count) {
                    val along = inset + i * step
                    val cx = if (vertical) fixed else along
                    val cy = if (vertical) along else fixed
                    if (bulbs.glow) {
                        ops += ArtOp.Glow(
                            color = withAlpha(color, alpha * 0.5f),
                            cx = cx,
                            cy = cy,
                            radius = radius * 3.2f,
                        )
                    }
                    ops += ArtOp.Circle(cx = cx, cy = cy, radius = radius, color = withAlpha(color, alpha))
                }
            }
        }
    }

    art.ticks?.let { ticks ->
        val color = parseHexColorArgb(ticks.color)
        if (color != null && ticks.count > 0) {
            val cx = ticks.x * w
            val cy = ticks.y * h
            val radius = ticks.radius * unit
            val count = ticks.count.coerceIn(2, 360)
            val sweep = ticks.sweep.coerceIn(1f, 360f)
            val step = if (count == 1) 0f else sweep / (count - 1)
            for (i in 0 until count) {
                val angle = (ticks.start + i * step) * PI.toFloat() / 180f
                val major = ticks.majorEvery > 0 && i % ticks.majorEvery == 0
                val length = radius * if (major) ticks.majorLength else ticks.length
                val inner = radius - length
                ops += ArtOp.Line(
                    x0 = cx + inner * cos(angle),
                    y0 = cy + inner * sin(angle),
                    x1 = cx + radius * cos(angle),
                    y1 = cy + radius * sin(angle),
                    color = withAlpha(color, ticks.alpha),
                    width = (ticks.width * unit).coerceAtLeast(1f),
                )
            }
        }
    }

    art.frame?.let { frame ->
        val color = parseHexColorArgb(frame.color)
        if (color != null) {
            val inset = frame.inset * unit
            ops += ArtOp.StrokeRect(
                left = inset,
                top = inset,
                right = w - inset,
                bottom = h - inset,
                color = withAlpha(color, frame.alpha),
                width = (frame.width * unit).coerceAtLeast(1f),
            )
        }
    }

    art.grain?.let { grain ->
        val alpha = grain.alpha.coerceIn(0f, 1f)
        if (alpha > 0f) {
            val count = ((w * h / 100_000f) * grain.density).toInt().coerceIn(0, 6000)
            // Ruido determinista: el mismo tema se ve igual en cada arranque.
            var state = (grain.seed * 2654435761L) and 0xFFFFFFFFL
            val grainColor = withAlpha(0xFFFFFFFF.toInt(), alpha)
            repeat(count) {
                state = (state * 1664525L + 1013904223L) and 0xFFFFFFFFL
                val x = (state ushr 8).toFloat() / 16777216f * w
                state = (state * 1664525L + 1013904223L) and 0xFFFFFFFFL
                val y = (state ushr 8).toFloat() / 16777216f * h
                ops += ArtOp.Circle(cx = x, cy = y, radius = 0.7f, color = grainColor)
            }
        }
    }

    return ops
}

/** Radio que ocupa una flor entera: los petalos llegan mas lejos que [radius]. */
private fun flowerExtent(radius: Float): Float {
    val petalRadius = radius * 0.42f
    return radius + petalRadius * 0.4f
}

/** Una flor: petalos redondos alrededor de un centro, o solo el contorno. */
private fun addFlower(
    ops: MutableList<ArtOp>,
    cx: Float,
    cy: Float,
    radius: Float,
    petalColor: Int,
    centerColor: Int?,
    outlineColor: Int?,
    petals: Int,
    rotation: Float,
    ring: Boolean,
    decoration: Boolean = false,
) {
    val petalRadius = radius * 0.42f
    val distance = radius - petalRadius * 0.6f
    val strokeWidth = (radius * 0.1f).coerceAtLeast(1f)
    for (i in 0 until petals) {
        val step = rotation + i * 360f / petals
        val angle = step * PI.toFloat() / 180f
        ops += ArtOp.Oval(
            cx = cx + distance * cos(angle),
            cy = cy + distance * sin(angle),
            rx = petalRadius,
            ry = petalRadius * 0.68f,
            rotationDeg = step,
            color = if (ring) (outlineColor ?: petalColor) else petalColor,
            strokeWidth = if (ring) strokeWidth else 0f,
            decoration = decoration,
        )
    }
    centerColor?.let {
        ops += ArtOp.Circle(cx = cx, cy = cy, radius = radius * 0.2f, color = it)
    }
}
