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
import os
import sys

from PIL import Image, ImageChops, ImageDraw

SS = 2  # supermuestreo: se dibuja al doble y se baja, para bordes suaves


def rgba(argb):
    a = (argb >> 24) & 0xFF
    r = (argb >> 16) & 0xFF
    g = (argb >> 8) & 0xFF
    b = argb & 0xFF
    return (r, g, b, a)


def linear_gradient(size, p0, p1, c0, c1):
    """Degradado entre dos puntos, cubriendo toda la imagen.

    Se calcula en una grilla chica (64x64) proyectando cada punto sobre la
    direccion y despues se estira: sin rotar nada, asi no quedan esquinas
    transparentes como pasaba con rotate(expand=True).
    """
    w, h = size
    dx, dy = p1[0] - p0[0], p1[1] - p0[1]
    largo2 = (dx * dx + dy * dy) or 1.0
    n = 64
    chico = Image.new("RGBA", (n, n))
    px = chico.load()
    for y in range(n):
        for x in range(n):
            fx = x / (n - 1) * w
            fy = y / (n - 1) * h
            t = ((fx - p0[0]) * dx + (fy - p0[1]) * dy) / largo2
            t = 0.0 if t < 0.0 else (1.0 if t > 1.0 else t)
            px[x, y] = (
                int(c0[0] + (c1[0] - c0[0]) * t),
                int(c0[1] + (c1[1] - c0[1]) * t),
                int(c0[2] + (c1[2] - c0[2]) * t),
                int(c0[3] + (c1[3] - c0[3]) * t),
            )
    return chico.resize((w, h), Image.BILINEAR)


def band(cx, cy, radius, color, angle_deg, size):
    """Una franja de luz: alfa maximo en el medio de la franja y cero en los bordes.

    Es el reflejo sobre el vinilo. Se calcula en una grilla chica proyectando
    cada punto sobre la direccion de la luz, y despues se recorta al circulo:
    asi el borde del disco no se mancha.
    """
    ang = math.radians(angle_deg)
    ux, uy = math.cos(ang), math.sin(ang)
    r = max(1.0, radius)
    n = 48
    chico = Image.new("RGBA", (n, n), (0, 0, 0, 0))
    px = chico.load()
    alfa = (color >> 24) & 0xFF
    rgb = ((color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF)
    for y in range(n):
        for x in range(n):
            fx = cx - r + (x + 0.5) / n * 2 * r
            fy = cy - r + (y + 0.5) / n * 2 * r
            t = ((fx - cx) * ux + (fy - cy) * uy) / r
            # Dos franjas simetricas, una a cada lado del centro: es como se
            # ve la luz sobre un vinilo, no un manchon en el medio.
            u = (t + 1.0) * 0.5
            k = max(0.0, 1.0 - abs(u - 0.23) / 0.10, 1.0 - abs(u - 0.77) / 0.10)
            if k <= 0.0:
                continue
            px[x, y] = (rgb[0], rgb[1], rgb[2], int(alfa * k))
    lado = max(2, int(2 * r))
    grande = chico.resize((lado, lado), Image.BILINEAR)
    mascara = Image.new("L", (lado, lado), 0)
    ImageDraw.Draw(mascara).ellipse([0, 0, lado - 1, lado - 1], fill=255)
    grande.putalpha(ImageChops.multiply(grande.getchannel("A"), mascara))
    # Sin mascara en el paste: con mascara, PIL multiplica tambien el RGB por
    # el alfa y la franja sale gris oscuro en vez de luz.
    capa = Image.new("RGBA", size, (0, 0, 0, 0))
    capa.paste(grande, (int(cx - r), int(cy - r)))
    return capa


def radial(cx, cy, radius, color, size):
    """Mancha circular que se apaga hacia el borde.

    El alfa va en una mascara de la imagen entera: si se pega un recorte con
    `paste(..., mask)` sobre un lienzo transparente, PIL multiplica tambien el
    RGB por el alfa y la mancha sale oscura en vez de luminosa.
    """
    steps = 96
    chico = Image.new("L", (steps * 2, steps * 2), 0)
    mpx = chico.load()
    for y in range(steps * 2):
        for x in range(steps * 2):
            d = math.hypot(x - steps, y - steps) / steps
            if d <= 1.0:
                mpx[x, y] = int(color[3] * (1.0 - d) ** 0.9)
    lado = max(2, int(radius * 2))
    mascara = Image.new("L", size, 0)
    mascara.paste(chico.resize((lado, lado), Image.BICUBIC), (int(cx - radius), int(cy - radius)))
    capa = Image.new("RGBA", size, color[:3] + (0,))
    capa.putalpha(mascara)
    return capa


_TEX_DIR = None
_TEX_CACHE = {}


def texture(name):
    """La textura de un asset, ya cargada. None si no hay carpeta o no existe."""
    if _TEX_DIR is None or not name:
        return None
    if name in _TEX_CACHE:
        return _TEX_CACHE[name]
    for ext in (".webp", ".png"):
        ruta = os.path.join(_TEX_DIR, name + ext)
        if os.path.exists(ruta):
            im = Image.open(ruta).convert("RGB")
            _TEX_CACHE[name] = im
            return im
    _TEX_CACHE[name] = None
    return None


def _cover(im, w, h):
    """La textura escalada para cubrir (w, h) sin deformarse, recortada al centro."""
    w = max(1, int(w)); h = max(1, int(h))
    esc = max(w / im.width, h / im.height)
    out = im.resize((max(1, int(im.width * esc + 0.5)), max(1, int(im.height * esc + 0.5))), Image.LANCZOS)
    x = (out.width - w) // 2
    y = (out.height - h) // 2
    return out.crop((x, y, x + w, y + h))


def _paste_textured(img, mascara, caja, nombre):
    """Pega la textura adentro de la mascara, en la caja dada."""
    im = texture(nombre)
    if im is None:
        return False
    x0, y0, x1, y1 = [int(round(v)) for v in caja]
    w = max(1, x1 - x0); h = max(1, y1 - y0)
    capa = Image.new("RGBA", img.size, (0, 0, 0, 0))
    capa.paste(_cover(im, w, h), (x0, y0))
    capa.putalpha(mascara)
    img.alpha_composite(capa)
    return True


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
        elif kind == "rrect":
            caja = [op["l"] * scale, op["t0"] * scale, op["r"] * scale, op["b"] * scale]
            radio = op.get("rad", 0) * scale
            mascara = Image.new("L", (w, h), 0)
            ImageDraw.Draw(mascara).rounded_rectangle(caja, radius=radio, fill=255)
            if op.get("tex") and _paste_textured(img, mascara, caja, op["tex"]):
                # El color sigue mandando el velo: el alfa del op va arriba de
                # la textura, para poder apagarla como cualquier otra figura.
                velo = Image.new("RGBA", (w, h), rgba(op["c"]))
                velo.putalpha(mascara.point(lambda v: int(v * (op["c"] >> 24 & 0xFF) / 255)))
                img = Image.alpha_composite(img, velo)
            else:
                layer = Image.new("RGBA", (w, h), (0, 0, 0, 0))
                ImageDraw.Draw(layer).rounded_rectangle(caja, radius=radio, fill=rgba(op["c"]))
                img = Image.alpha_composite(img, layer)
        elif kind == "sheen":
            img = Image.alpha_composite(
                img,
                band(op["cx"] * scale, op["cy"] * scale, op["r"] * scale,
                     op["c"], op.get("ang", 0.0), (w, h)),
            )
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
            box = [cx - r, cy - r, cx + r, cy + r]
            if op.get("tex") and not op.get("sw", 0) > 0:
                mascara = Image.new("L", (w, h), 0)
                ImageDraw.Draw(mascara).ellipse(box, fill=255)
                if _paste_textured(img, mascara, box, op["tex"]):
                    # El color va encima de la textura como velo, igual que en
                    # los rectangulos: es lo que tine la etiqueta.
                    velo = Image.new("RGBA", (w, h), rgba(op["c"]))
                    velo.putalpha(mascara.point(lambda v: int(v * (op["c"] >> 24 & 0xFF) / 255)))
                    img = Image.alpha_composite(img, velo)
                    continue
            layer = Image.new("RGBA", (w, h), (0, 0, 0, 0))
            d = ImageDraw.Draw(layer)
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
        elif kind == "line":
            layer = Image.new("RGBA", (w, h), (0, 0, 0, 0))
            d = ImageDraw.Draw(layer)
            d.line(
                [op["x0"] * scale, op["y0"] * scale, op["x1"] * scale, op["y1"] * scale],
                fill=rgba(op["c"]),
                width=max(1, int(op.get("sw", 1) * scale)),
            )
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
    global _TEX_DIR
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    for i, a in enumerate(sys.argv):
        if a == "--textures" and i + 1 < len(sys.argv):
            _TEX_DIR = sys.argv[i + 1]
            args = [v for v in args if v != sys.argv[i + 1]]
    src, dst = args[0], args[1]
    scale = float(args[2]) if len(args) > 2 else 1.0
    data = json.load(open(src, encoding="utf-8"))
    img = draw_ops(data, scale * SS)
    img = img.resize((int(data["width"] * scale), int(data["height"] * scale)), Image.LANCZOS)
    img.convert("RGB").save(dst, "PNG")
    print("ok", dst, img.size, len(data["ops"]), "figuras")


if __name__ == "__main__":
    main()
