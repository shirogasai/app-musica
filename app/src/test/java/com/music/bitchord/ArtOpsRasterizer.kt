package com.music.bitchord

import com.music.bitchord.themes.ArtOp
import java.awt.BasicStroke
import java.awt.Color
import java.awt.GradientPaint
import java.awt.Graphics2D
import java.awt.RadialGradientPaint
import java.awt.RenderingHints
import java.awt.geom.Ellipse2D
import java.awt.geom.Path2D
import java.awt.geom.Point2D
import java.awt.geom.Rectangle2D
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/**
 * Dibuja una lista de [ArtOp] a un PNG, sin Compose y sin Android.
 *
 * Existe para probar el arte de los temas: recorre exactamente la misma lista de
 * figuras que recorre la app ([com.music.bitchord.themes.buildArtOps]), asi que
 * el PNG muestra la geometria real que la app va a pintar. Lo unico distinto es
 * el dibujante: aca es java.awt, alla es Compose. Si una flor queda fuera de la
 * pantalla o una bombilla se sale del borde, se ve en los dos lados.
 */
object ArtOpsRasterizer {

    fun render(
        ops: List<ArtOp>,
        width: Int,
        height: Int,
        background: Color,
        out: File,
    ) {
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
        val g = image.createGraphics()
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
            g.color = background
            g.fillRect(0, 0, width, height)
            ops.forEach { op -> draw(g, op) }
        } finally {
            g.dispose()
        }
        out.parentFile?.mkdirs()
        ImageIO.write(image, "png", out)
    }

    private fun awt(argb: Int) = Color(argb, true)

    private fun draw(g: Graphics2D, op: ArtOp) {
        when (op) {
            is ArtOp.LinearFill -> {
                g.paint = GradientPaint(
                    op.startX, op.startY, awt(op.from),
                    op.endX, op.endY, awt(op.to),
                )
                // El degradado cubre toda la capa, como en la app.
                val bounds = g.clipBounds
                g.fillRect(bounds.x, bounds.y, bounds.width, bounds.height)
            }

            is ArtOp.Glow -> {
                if (op.radius <= 0f) return
                val center = Point2D.Float(op.cx, op.cy)
                val fractions = floatArrayOf(0f, 1f)
                val colors = arrayOf(awt(op.color), Color(0, 0, 0, 0))
                g.paint = RadialGradientPaint(center, op.radius, fractions, colors)
                g.fill(Ellipse2D.Float(op.cx - op.radius, op.cy - op.radius, op.radius * 2f, op.radius * 2f))
            }

            is ArtOp.Polygon -> {
                val p = op.points
                if (p.size < 6) return
                val path = Path2D.Float()
                path.moveTo(p[0], p[1])
                var i = 2
                while (i + 1 < p.size) {
                    path.lineTo(p[i], p[i + 1])
                    i += 2
                }
                path.closePath()
                g.paint = awt(op.color)
                g.fill(path)
            }

            is ArtOp.Circle -> {
                val shape = Ellipse2D.Float(op.cx - op.radius, op.cy - op.radius, op.radius * 2f, op.radius * 2f)
                if (op.strokeWidth > 0f) {
                    g.paint = awt(op.color)
                    g.stroke = BasicStroke(op.strokeWidth)
                    g.draw(shape)
                } else {
                    g.paint = awt(op.color)
                    g.fill(shape)
                }
            }

            is ArtOp.Oval -> {
                val previous = g.transform
                g.rotate(Math.toRadians(op.rotationDeg.toDouble()), op.cx.toDouble(), op.cy.toDouble())
                val shape = Ellipse2D.Float(op.cx - op.rx, op.cy - op.ry, op.rx * 2f, op.ry * 2f)
                if (op.strokeWidth > 0f) {
                    g.paint = awt(op.color)
                    g.stroke = BasicStroke(op.strokeWidth)
                    g.draw(shape)
                } else {
                    g.paint = awt(op.color)
                    g.fill(shape)
                }
                g.transform = previous
            }

            is ArtOp.StrokeRect -> {
                g.paint = awt(op.color)
                g.stroke = BasicStroke(op.width)
                g.draw(
                    Rectangle2D.Float(
                        op.left,
                        op.top,
                        (op.right - op.left).coerceAtLeast(0f),
                        (op.bottom - op.top).coerceAtLeast(0f),
                    ),
                )
            }
        }
    }
}
