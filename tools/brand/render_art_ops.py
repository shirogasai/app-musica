#!/usr/bin/env python3
"""Dibuja un archivo de figuras de tema (el que produce ThemeArtRenderTest).

El archivo lo escribe el test a partir de `buildArtOps`, que es la geometria que
usa la app. Este script no decide nada: solo pinta las figuras que le dan. Por
eso el PNG que sale de aca muestra lo que el telefono va a dibujar, y no una
maqueta hecha aparte.

Uso:
    python3 tools/brand/render_art_ops.py entrada.json salida.png [escala]
"""
import json
import math
import sys

from PIL import Image, ImageDraw

SS = 2  # supermuestreo: se dibuja al doble y se baja, para bordes suaves


def rgba(argb):
    a = (argb >> 24) & 0xFF
    r = (argb >> 16) & 0xFF
    g = (argb >> 8) & 0xFF
    b = argb & 0xFF
    return (r, g, b, a)


def linear_gradient(size, p0, p1, c0, c1):
    """Degradado entre dos puntos, cubriendo toda la imagen."""
    w, h = size
    dx, dy = p1[0] - p0[0], p1[1] - p0[1]
    length = math.hypot(dx, dy) or 1.0
    # Franja de 1 x 512 a lo largo de la direccion, rotada y estirada.
    strip = Image.new("RGBA", (1, 512))
    px = strip.load()
    for y in range(512):
        t = y / 511
        px[0, y] = (
            int(c0[0] + (c1[0] - c0[0]) * t),
            int(c0[1] + (c1[1] - c0[1]) * t),
            int(c0[2] + (c1[2] - c0[2]) * t),
            int(c0[3] + (c1[3] - c0[3]) * t),
        )
    angle = math.degrees(math.atan2(dy, dx)) - 90.0
    strip = strip.resize((1, 512), Image.NEAREST)
    rotated = strip.rotate(-angle, expand=True, resample=Image.BICUBIC)
    # Se estira para cubrir la imagen entera.
    cover = rotated.resize((w, h), Image.BILINEAR)
    # El centro del degradado tiene que caer en el punto medio de p0-p1.
    mx, my = (p0[0] + p1[0]) / 2.0, (p0[1] + p1[1]) / 2.0
    canvas = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    canvas.paste(cover, (int(mx - w / 2), int(my - h / 2)))
    return canvas


def radial(cx, cy, radius, color, size):
    """Mancha circular que se apaga hacia el borde."""
    steps = 96
    mask = Image.new("L", (steps * 2, steps * 2), 0)
    mpx = mask.load()
    for y in range(steps * 2):
        for x in range(steps * 2):
            d = math.hypot(x - steps, y - steps) / steps
            if d <= 1.0:
                mpx[x, y] = int(color[3] * (1.0 - d) ** 0.9)
    mask = mask.resize((int(radius * 2), int(radius * 2)), Image.BICUBIC)
    layer = Image.new("RGBA", size, (0, 0, 0, 0))
    blob = Image.new("RGBA", (int(radius * 2), int(radius * 2)), color[:3] + (255,))
    layer.paste(blob, (int(cx - radius), int(cy - radius)), mask)
    return layer


def draw_ops(data, scale=1.0):
    w = int(data["width"] * scale)
    h = int(data["height"] * scale)
    img = Image.new("RGBA", (w, h), rgba(data.get("background", 0xFF000000)))
    for op in data["ops"]:
        kind = op["t"]
        if kind == "fill":
            layer = linear_gradient(
                (w, h),
                (op["x0"] * scale, op["y0"] * scale),
                (op["x1"] * scale, op["y1"] * scale),
                rgba(op["from"]),
                rgba(op["to"]),
            )
            img = Image.alpha_composite(img, layer)
        elif kind == "glow":
            img = Image.alpha_composite(
                img,
                radial(op["cx"] * scale, op["cy"] * scale, op["r"] * scale, rgba(op["c"]), (w, h)),
            )
        elif kind == "poly":
            pts = op["p"]
            xy = [(pts[i] * scale, pts[i + 1] * scale) for i in range(0, len(pts), 2)]
            layer = Image.new("RGBA", (w, h), (0, 0, 0, 0))
            ImageDraw.Draw(layer).polygon(xy, fill=rgba(op["c"]))
            img = Image.alpha_composite(img, layer)
        elif kind == "circle":
            cx, cy, r = op["cx"] * scale, op["cy"] * scale, op["r"] * scale
            layer = Image.new("RGBA", (w, h), (0, 0, 0, 0))
            d = ImageDraw.Draw(layer)
            box = [cx - r, cy - r, cx + r, cy + r]
            if op.get("sw", 0) > 0:
                d.ellipse(box, outline=rgba(op["c"]), width=max(1, int(op["sw"] * scale)))
            else:
                d.ellipse(box, fill=rgba(op["c"]))
            img = Image.alpha_composite(img, layer)
        elif kind == "oval":
            rx, ry = op["rx"] * scale, op["ry"] * scale
            tile = Image.new("RGBA", (max(2, int(rx * 2) + 2), max(2, int(ry * 2) + 2)), (0, 0, 0, 0))
            d = ImageDraw.Draw(tile)
            box = [1, 1, tile.width - 2, tile.height - 2]
            if op.get("sw", 0) > 0:
                d.ellipse(box, outline=rgba(op["c"]), width=max(1, int(op["sw"] * scale)))
            else:
                d.ellipse(box, fill=rgba(op["c"]))
            tile = tile.rotate(-op.get("rot", 0.0), expand=True, resample=Image.BICUBIC)
            layer = Image.new("RGBA", (w, h), (0, 0, 0, 0))
            layer.paste(tile, (int(op["cx"] * scale - tile.width / 2), int(op["cy"] * scale - tile.height / 2)), tile)
            img = Image.alpha_composite(img, layer)
        elif kind == "rect":
            layer = Image.new("RGBA", (w, h), (0, 0, 0, 0))
            d = ImageDraw.Draw(layer)
            d.rectangle(
                [op["l"] * scale, op["t0"] * scale, op["r"] * scale, op["b"] * scale],
                outline=rgba(op["c"]),
                width=max(1, int(op["sw"] * scale)),
            )
            img = Image.alpha_composite(img, layer)
    return img


def main():
    src, dst = sys.argv[1], sys.argv[2]
    scale = float(sys.argv[3]) if len(sys.argv) > 3 else 1.0
    data = json.load(open(src, encoding="utf-8"))
    img = draw_ops(data, scale * SS)
    img = img.resize((int(data["width"] * scale), int(data["height"] * scale)), Image.LANCZOS)
    img.convert("RGB").save(dst, "PNG")
    print("ok", dst, img.size, len(data["ops"]), "figuras")


if __name__ == "__main__":
    main()
