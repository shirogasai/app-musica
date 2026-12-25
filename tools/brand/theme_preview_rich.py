#!/usr/bin/env python3
"""Version rica de la previsualizacion: textura, patron, ornamento y tipografia.

Todo se dibuja o se genera aqui: ni una imagen descargada. Las tramas, el
grano, los petalos y los haces de luz salen de codigo.

Uso:
    python3 tools/brand/theme_preview_rich.py <tema.json> <estilo> <salida.png>
    estilo: sakura | nocturno
"""
import json
import math
import os
import random
import sys

from PIL import Image, ImageDraw, ImageFilter, ImageFont

W, H = 1080, 2340
FD = "/usr/share/fonts/truetype"


def font(name, size):
    path = os.path.join(FD, name)
    if os.path.exists(path):
        return ImageFont.truetype(path, size)
    return ImageFont.load_default()


def hexc(s, fallback="#000000"):
    s = (s or fallback).strip().lstrip("#")
    if len(s) == 6:
        s = "FF" + s
    try:
        v = int(s, 16)
    except ValueError:
        v = 0xFF000000
    return ((v >> 16) & 255, (v >> 8) & 255, v & 255, (v >> 24) & 255)


def mix(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(4))


def vgrad(size, top, bottom):
    w, h = size
    img = Image.new("RGBA", (1, h))
    px = img.load()
    for y in range(h):
        px[0, y] = mix(top, bottom, y / max(1, h - 1))
    return img.resize((w, h), Image.BILINEAR)


def radial(size, center, radius, inner, outer):
    w, h = size
    small = 300
    img = Image.new("RGBA", (small, small))
    px = img.load()
    cx, cy = center[0] / w * small, center[1] / h * small
    r = max(1e-6, radius / w * small)
    for y in range(small):
        for x in range(small):
            d = min(1.0, math.hypot(x - cx, y - cy) / r)
            px[x, y] = mix(inner, outer, d ** 0.9)
    return img.resize((w, h), Image.BICUBIC)


def grain(img, amount=18, seed=7):
    rnd = random.Random(seed)
    w, h = img.size
    small = Image.new("L", (w // 2, h // 2))
    px = small.load()
    for y in range(h // 2):
        for x in range(w // 2):
            px[x, y] = 128 + rnd.randint(-amount, amount)
    small = small.resize((w, h), Image.BILINEAR)
    noise = Image.merge("RGBA", (small, small, small, Image.new("L", (w, h), 26)))
    return Image.alpha_composite(img, noise)


def halftone(img, box, color, step=14, max_r=6, angle=27, fade="left"):
    """Trama de puntos cuyo tamano crece hacia un lado: el degradado de imprenta."""
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    x0, y0, x1, y1 = box
    rad = math.radians(angle)
    width = x1 - x0
    for j in range(int((y1 - y0) / step) + 1):
        for i in range(int((x1 - x0) / step) + 1):
            px = x0 + i * step + (j % 2) * step // 2
            py = y0 + j * step
            rx = (px - x0) * math.cos(rad) - (py - y0) * math.sin(rad)
            ry = (px - x0) * math.sin(rad) + (py - y0) * math.cos(rad)
            t = (rx % width) / width if fade == "wrap" else (rx + width) % width / width
            r = max(0.0, (1 - t) * max_r)
            if r < 0.6:
                continue
            d.ellipse([px - r, py - r, px + r, py + r], fill=(*color[:3], color[3] if len(color) > 3 else 255))
    return Image.alpha_composite(img, layer)


def petal(draw, cx, cy, length, width, rot, fill, outline=None):
    pts = []
    for t in [i / 24 for i in range(25)]:
        x = length * t
        y = width * math.sin(math.pi * t) * (0.5 + 0.5 * math.sin(math.pi * t))
        pts.append((x, y))
    right = [(cx + x * math.cos(rot) - y * math.sin(rot), cy + x * math.sin(rot) + y * math.cos(rot)) for x, y in pts]
    left = [(cx + x * math.cos(rot) + y * math.sin(rot), cy + x * math.sin(rot) - y * math.cos(rot)) for x, y in reversed(pts)]
    draw.polygon(right + left, fill=fill, outline=outline)


def beams(img, origin, color, count=7, spread=110, length=2600):
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    for i in range(count):
        a = math.radians(-spread / 2 + i * spread / max(1, count - 1) + 12)
        wdt = math.radians(2.2 + (i % 3))
        p1 = (origin[0] + length * math.cos(a - wdt), origin[1] + length * math.sin(a - wdt))
        p2 = (origin[0] + length * math.cos(a + wdt), origin[1] + length * math.sin(a + wdt))
        d.polygon([origin, p1, p2], fill=color)
    return Image.alpha_composite(img, layer.filter(ImageFilter.GaussianBlur(2)))


def burst(draw, cx, cy, r_out, r_in, spikes, color, rot=0.0):
    pts = []
    for i in range(spikes * 2):
        a = rot + i * math.pi / spikes
        r = r_out if i % 2 == 0 else r_in
        pts.append((cx + r * math.cos(a), cy + r * math.sin(a)))
    draw.polygon(pts, fill=color)


def spaced_text(draw, xy, text, f, fill, tracking=6, anchor_center=False):
    widths = [draw.textlength(ch, font=f) for ch in text]
    total = sum(widths) + tracking * (len(text) - 1)
    x, y = xy
    if anchor_center:
        x -= total / 2
    for ch, w in zip(text, widths):
        draw.text((x, y), ch, font=f, fill=fill)
        x += w + tracking


def shadowed_cover(img, cover, pos, radius, shadow_color, blur=34, offset=(0, 26)):
    sh = Image.new("RGBA", img.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(sh)
    x, y = pos
    w, h = cover.size
    d.rounded_rectangle([x + offset[0], y + offset[1], x + w + offset[0], y + h + offset[1]],
                        radius=radius, fill=shadow_color)
    sh = sh.filter(ImageFilter.GaussianBlur(blur))
    return Image.alpha_composite(img, sh)


def flower(d, cx, cy, r, petal_fill, center_fill=None, petals=5, rot=0.0, outline=None, width=0):
    """Flor de cinco petalos: cinco elipses giradas alrededor del centro."""
    pr = r * 0.62
    for i in range(petals):
        a = rot + i * 2 * math.pi / petals
        px = cx + (r - pr * 0.55) * math.cos(a)
        py = cy + (r - pr * 0.55) * math.sin(a)
        d.ellipse([px - pr, py - pr * 0.72, px + pr, py + pr * 0.72], fill=petal_fill, outline=outline, width=width)
    if center_fill:
        cr = r * 0.2
        d.ellipse([cx - cr, cy - cr, cx + cr, cy + cr], fill=center_fill)


def halftone_band(img, box, color, step=18, max_r=7, angle=35, mask_shape="diag"):
    """Trama de puntos solo dentro de una banda, no sobre toda la portada."""
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    x0, y0, x1, y1 = box
    w, h = x1 - x0, y1 - y0
    for j in range(int(h / step) + 1):
        for i in range(int(w / step) + 1):
            px = x0 + i * step + (j % 2) * step // 2
            py = y0 + j * step
            if mask_shape == "diag":
                t = ((px - x0) / w * 0.6 + (py - y0) / h * 0.4)
            else:
                t = (px - x0) / w
            r = max(0.0, (t - 0.35) * max_r * 2.2)
            if r < 0.7:
                continue
            d.ellipse([px - r, py - r, px + r, py + r], fill=color)
    return Image.alpha_composite(img, layer)


def barcode(d, x, y, h, color, seed=5):
    rnd = random.Random(seed)
    while x < 300:
        bw = rnd.choice([2, 3, 5, 8])
        gap = rnd.choice([3, 4, 6])
        d.rectangle([x, y, x + bw, y + h], fill=color)
        x += bw + gap


def style_sakura(img, c, t):
    """Risograph: papel rosa, flores dibujadas, trama de imprenta y serif editorial."""
    bg = hexc(c.get("background"), "#FFD7E6")
    accent = hexc(c.get("secondary"), "#FF2D6F")
    ink = hexc(c.get("onBackground"), "#0A0A0A")
    paper = mix(bg, (255, 255, 255, 255), 0.45)

    img = vgrad((W, H), paper, bg).convert("RGBA")

    # retícula diagonal de flores diminutas, casi imperceptible
    pat = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    pd = ImageDraw.Draw(pat)
    for j in range(-2, int(H / 150) + 3):
        for i in range(-1, int(W / 150) + 2):
            cx = i * 150 + (j % 2) * 75
            cy = j * 150
            flower(pd, cx, cy, 15, (*accent[:3], 26))
    img = Image.alpha_composite(img, pat)
    d = ImageDraw.Draw(img)

    # rama y flores: arriba a la derecha, una sola, bien dibujada
    d.arc([W - 420, -120, W + 120, 330], 100, 250, fill=ink, width=7)
    flower(d, W - 150, 190, 78, (*accent[:3], 235), (*paper[:3], 255), outline=ink, width=4)
    flower(d, W - 300, 120, 52, (*paper[:3], 255), (*accent[:3], 255), outline=ink, width=3)
    flower(d, W - 250, 300, 38, (*accent[:3], 200), None, outline=ink, width=3)
    # una flor grande abajo a la izquierda, en linea y sin estorbar al pie
    flower(d, 120, H - 470, 96, None, None, outline=(*accent[:3], 120), width=4)

    # marco y cabecera
    d.rectangle([26, 26, W - 26, H - 26], outline=ink, width=3)
    f_label = font("liberation/LiberationSans-Bold.ttf", 26)
    spaced_text(d, (64, 74), "REPRODUCIENDO", f_label, ink, tracking=9)
    spaced_text(d, (64, 112), "TU BIBLIOTECA", f_label, accent, tracking=9)
    d.line([(64, 158), (W - 64, 158)], fill=ink, width=3)

    # portada: rosa plano, disco negro, flor, trama solo en una esquina
    art = 820
    ax, ay = (W - art) // 2, 300
    cover = Image.new("RGBA", (art, art), accent)
    cover = halftone_band(cover, (0, 0, art, art), (*ink[:3], 55), step=20, max_r=7)
    cd = ImageDraw.Draw(cover)
    cd.ellipse([art // 2 - 240, art // 2 - 240, art // 2 + 240, art // 2 + 240], fill=ink)
    flower(cd, art // 2, art // 2, 150, (*paper[:3], 245), accent)
    cd.ellipse([art // 2 - 12, art // 2 - 12, art // 2 + 12, art // 2 + 12], fill=ink)
    img = shadowed_cover(img, cover, (ax, ay), 3, (12, 10, 14, 110), blur=30, offset=(0, 22))
    img.paste(cover, (ax, ay), cover)
    d = ImageDraw.Draw(img)
    d.rectangle([ax, ay, ax + art, ay + art], outline=ink, width=5)

    # titulo editorial
    f_title = font("liberation/LiberationSerif-Bold.ttf", 88)
    f_sub = font("liberation/LiberationSans-Bold.ttf", 30)
    ty = ay + art + 58
    d.text((64, ty), "La Cumbia", font=f_title, fill=ink)
    d.text((64, ty + 96), "del Olvido", font=f_title, fill=ink)
    spaced_text(d, (64, ty + 214), "AGUA MARINA", f_sub, accent, tracking=10)

    # progreso
    py = ty + 296
    d.line([(64, py), (W - 64, py)], fill=ink, width=3)
    fx = 64 + int((W - 128) * 0.38)
    d.line([(64, py), (fx, py)], fill=accent, width=9)
    d.ellipse([fx - 11, py - 11, fx + 11, py + 11], fill=ink)
    f_time = font("liberation/LiberationSans-Bold.ttf", 26)
    d.text((64, py + 32), "1:42", font=f_time, fill=ink)
    d.text((W - 64, py + 32), "4:31", font=f_time, fill=ink, anchor="ra")

    # controles
    cy = py + 186
    d.polygon([(150, cy - 30), (150, cy + 30), (104, cy)], fill=ink)
    d.polygon([(W - 150, cy - 30), (W - 150, cy + 30), (W - 104, cy)], fill=ink)
    d.ellipse([W // 2 - 84, cy - 84, W // 2 + 84, cy + 84], fill=ink)
    d.ellipse([W // 2 - 66, cy - 66, W // 2 + 66, cy + 66], outline=accent, width=6)
    d.polygon([(W // 2 - 24, cy - 40), (W // 2 - 24, cy + 40), (W // 2 + 42, cy)], fill=accent)

    # chips risograph, con el ancho medido de verdad
    chy = cy + 176
    x = 64
    f_chip = font("liberation/LiberationSans-Bold.ttf", 24)
    for lab, fill, txt in (("AUTOMIX", accent, paper), ("HI-RES", ink, paper), ("SIN ANUNCIOS", paper, ink)):
        tw = sum(d.textlength(ch, font=f_chip) for ch in lab) + 3 * (len(lab) - 1)
        wch = tw + 56
        d.rectangle([x, chy, x + wch, chy + 54], fill=fill, outline=ink, width=3)
        spaced_text(d, (x + 28, chy + 15), lab, f_chip, txt, tracking=3)
        x += wch + 18

    # pie de imprenta
    fy = chy + 150
    barcode(d, 64, fy, 54, ink)
    spaced_text(d, (64, fy + 74), "LADO A · 33 RPM · SIN ANUNCIOS", f_label, (*ink[:3], 170), tracking=5)
    return img


def style_nocturno(img, c, t):
    """Cartel de concierto: haces de luz, marquesina, numeral enorme y sans pesada."""
    bg = hexc(c.get("background"), "#0B0714")
    surface = hexc(c.get("surface"), "#120C1F")
    accent = hexc(c.get("primary"), "#7B4DFF")
    hot = hexc(c.get("secondary"), "#FF5FA2")
    ink = hexc(c.get("onBackground"), "#EDE7FF")

    img = vgrad((W, H), surface, bg).convert("RGBA")
    img = Image.alpha_composite(img, radial((W, H), (W * 0.30, H * 0.16), W * 1.15, (*accent[:3], 95), (0, 0, 0, 0)))
    img = beams(img, (W * 0.5, H * 0.01), (*hot[:3], 30), count=9, spread=132)
    img = beams(img, (W * 0.5, H * 0.01), (*accent[:3], 44), count=5, spread=66)
    d = ImageDraw.Draw(img)

    burst(d, W // 2, 720, 470, 140, 18, (*accent[:3], 55), rot=0.12)

    # marco de marquesina con sus bombillas
    d.rectangle([26, 26, W - 26, H - 26], outline=(*accent[:3], 150), width=3)
    for i in range(int((H - 120) / 34)):
        y = 60 + i * 34
        d.ellipse([46, y, 56, y + 10], fill=(*hot[:3], 170))

    f_label = font("dejavu/DejaVuSans-Bold.ttf", 26)
    spaced_text(d, (96, 78), "EN VIVO DESDE TU BIBLIOTECA", f_label, ink, tracking=7)
    d.line([(96, 122), (W - 96, 122)], fill=(*accent[:3], 120), width=2)

    # portada: degradado, trama en banda y un numeral enorme
    art = 780
    ax, ay = (W - art) // 2, 340
    cover = vgrad((art, art), accent, hot).convert("RGBA")
    cover = halftone_band(cover, (0, 0, art, art), (12, 4, 22, 80), step=18, max_r=8)
    cd = ImageDraw.Draw(cover)
    f_num = font("dejavu/DejaVuSans-Bold.ttf", 520)
    cd.text((art // 2, art // 2 + 10), "7", font=f_num, fill=(12, 4, 22, 235), anchor="mm")
    cd.text((art // 2, art // 2 + 10), "7", font=f_num, fill=None, anchor="mm",
            stroke_width=6, stroke_fill=(*ink[:3], 235))
    img = shadowed_cover(img, cover, (ax, ay), 34, (0, 0, 0, 210), blur=40, offset=(0, 26))
    img.paste(cover, (ax, ay), cover)
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([ax, ay, ax + art, ay + art], radius=34, outline=(*ink[:3], 90), width=3)

    # tipografia de cartel
    f_title = font("dejavu/DejaVuSans-Bold.ttf", 84)
    f_sub = font("dejavu/DejaVuSans-Bold.ttf", 30)
    ty = ay + art + 52
    d.text((W // 2, ty), "LA CUMBIA", font=f_title, fill=ink, anchor="ma")
    d.text((W // 2, ty + 92), "DEL OLVIDO", font=f_title, fill=hot, anchor="ma")
    spaced_text(d, (W // 2, ty + 206), "AGUA MARINA", f_sub, ink, tracking=12, anchor_center=True)

    py = ty + 286
    d.line([(W // 2 - 380, py), (W // 2 + 380, py)], fill=(*accent[:3], 120), width=4)
    fx = W // 2 - 380 + int(760 * 0.38)
    d.line([(W // 2 - 380, py), (fx, py)], fill=hot, width=8)
    d.ellipse([fx - 11, py - 11, fx + 11, py + 11], fill=ink)
    f_time = font("dejavu/DejaVuSans.ttf", 26)
    d.text((W // 2 - 380, py + 28), "1:42", font=f_time, fill=(*ink[:3], 190))
    d.text((W // 2 + 380, py + 28), "4:31", font=f_time, fill=(*ink[:3], 190), anchor="ra")

    cy = py + 178
    for sx in (-1, 1):
        cx = W // 2 + sx * 250
        d.polygon([(cx - 18 * sx, cy - 32), (cx - 18 * sx, cy + 32), (cx + 40 * sx, cy)], fill=ink)
        d.line([(cx + 18 * sx, cy - 32), (cx + 18 * sx, cy + 32)], fill=ink, width=8)
    d.ellipse([W // 2 - 84, cy - 84, W // 2 + 84, cy + 84], fill=accent)
    d.ellipse([W // 2 - 84, cy - 84, W // 2 + 84, cy + 84], outline=(*hot[:3], 200), width=5)
    d.polygon([(W // 2 - 26, cy - 42), (W // 2 - 26, cy + 42), (W // 2 + 46, cy)], fill=ink)

    chy = cy + 172
    f_chip = font("dejavu/DejaVuSans-Bold.ttf", 24)
    x = W // 2 - 330
    for lab, fill, txt in (("AUTOMIX", hot, bg), ("HI-RES", accent, ink), ("SIN ANUNCIOS", surface, ink)):
        tw = sum(d.textlength(ch, font=f_chip) for ch in lab) + 3 * (len(lab) - 1)
        wch = tw + 52
        d.rounded_rectangle([x, chy, x + wch, chy + 54], radius=27, fill=fill)
        spaced_text(d, (x + 26, chy + 15), lab, f_chip, txt, tracking=3)
        x += wch + 18

    # pie tipo entrada de concierto
    fy = chy + 116
    for i in range(26):
        d.rectangle([96 + i * 34, fy, 96 + i * 34 + 18, fy + 4], fill=(*accent[:3], 140))
    spaced_text(d, (96, fy + 24), "NOCTURNO 7 · FILA A · SIN ANUNCIOS", f_label, (*ink[:3], 170), tracking=5)
    return img


def main():
    theme_path, style, out = sys.argv[1], sys.argv[2], sys.argv[3]
    t = json.load(open(theme_path, encoding="utf-8"))
    c = t.get("colors", {})
    img = Image.new("RGBA", (W, H), (0, 0, 0, 255))
    if style == "sakura":
        img = style_sakura(img, c, t)
    elif style == "nocturno":
        img = style_nocturno(img, c, t)
    else:
        sys.exit("estilo desconocido: " + style)
    img = grain(img, amount=10 if style == "sakura" else 14, seed=11 if style == "sakura" else 23)
    img.convert("RGB").save(out, "PNG")
    print("ok", out)


if __name__ == "__main__":
    main()
