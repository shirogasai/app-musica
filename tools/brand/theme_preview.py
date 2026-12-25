#!/usr/bin/env python3
"""Dibuja una pantalla de reproductor con los colores de un tema JSON.

No es una captura de la app: es el tema aplicado a la pantalla del teléfono,
para poder decidir sin compilar. Lee el mismo archivo JSON que importa la app.
"""
import json
import os
import sys
from PIL import Image, ImageDraw, ImageFilter, ImageFont

W, H = 1080, 2340
FONT_DIR = "/usr/share/fonts/truetype/dejavu"


def font(size, bold=False):
    name = "DejaVuSans-Bold.ttf" if bold else "DejaVuSans.ttf"
    path = os.path.join(FONT_DIR, name)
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
        v = int(fallback.lstrip("#"), 16) | 0xFF000000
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


def render(theme_path, out_path):
    t = json.load(open(theme_path, encoding="utf-8"))
    c = t.get("colors", {})
    bg = hexc(c.get("background"), "#000000")
    surface = hexc(c.get("surface"), "#111111")
    surface_hi = hexc(c.get("surfaceContainerHigh"), "#1a1a1a")
    on_bg = hexc(c.get("onBackground"), "#ffffff")
    on_var = hexc(c.get("onSurfaceVariant"), "#aaaaaa")
    primary = hexc(c.get("primary"), "#ff00ff")
    on_primary = hexc(c.get("onPrimary"), "#000000")
    secondary = hexc(c.get("secondary"), "#00ffff")
    outline = hexc(c.get("outline"), "#333333")
    radius = int(t.get("shapes", {}).get("large", 26)) * 2

    img = vgrad((W, H), bg, mix(bg, surface, 0.85)).convert("RGBA")
    d = ImageDraw.Draw(img)

    # barra de estado
    d.text((64, 56), "1:50", font=font(38, True), fill=on_bg)
    for i in range(3):
        d.rounded_rectangle([W - 96 - i * 38, 66, W - 74 - i * 38, 80], radius=6, fill=on_bg)

    # cabecera
    d.text((W // 2, 150), "REPRODUCIENDO DESDE TU BIBLIOTECA", font=font(26, True), fill=on_var, anchor="ma")
    d.polygon([(64, 190), (96, 222), (128, 190)], fill=on_var)
    d.rounded_rectangle([W - 132, 186, W - 64, 226], radius=20, fill=surface_hi)

    # El acento de la portada es el color mas saturado del tema: en los oscuros
    # es primary, en un tema claro con primary negro es secondary.
    def sat(col):
        r, g, b = col[0] / 255, col[1] / 255, col[2] / 255
        mx, mn = max(r, g, b), min(r, g, b)
        return 0 if mx == 0 else (mx - mn) / mx

    accent_a = primary if sat(primary) >= sat(secondary) else secondary
    accent_b = secondary if accent_a == primary else primary

    # portada: degradado del tema, porque no hay arte real
    art = 880
    ax, ay = (W - art) // 2, 300
    cover_end = mix(accent_b, bg, 0.30) if t.get("dark", True) else mix(accent_a, bg, 0.55)
    cover = vgrad((art, art), mix(accent_a, surface, 0.10), cover_end).convert("RGBA")
    mask = Image.new("L", (art, art), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, art - 1, art - 1], radius=radius, fill=255)
    img.paste(cover, (ax, ay), mask)
    # onda decorativa en la portada
    d.line([(ax + 120, ay + art - 200), (ax + art - 120, ay + art - 200)], fill=(255, 255, 255, 40), width=3)
    for i in range(26):
        x = ax + 140 + i * 23
        h = 30 + (i * 37) % 90
        d.rounded_rectangle([x, ay + art - 210 - h, x + 9, ay + art - 200], radius=4, fill=(255, 255, 255, 120))
    d.text((ax + 40, ay + art - 70), "PORTADA", font=font(24, True), fill=(255, 255, 255, 110))

    # titulo y artista
    ty = ay + art + 56
    d.text((64, ty), "La Cumbia del Olvido", font=font(52, True), fill=on_bg)
    d.text((64, ty + 74), "Agua Marina", font=font(34), fill=on_var)

    # progreso
    py = ty + 168
    d.rounded_rectangle([64, py, W - 64, py + 8], radius=4, fill=surface_hi)
    d.rounded_rectangle([64, py, 64 + int((W - 128) * 0.38), py + 8], radius=4, fill=primary)
    d.ellipse([64 + int((W - 128) * 0.38) - 12, py - 8, 64 + int((W - 128) * 0.38) + 12, py + 16], fill=primary)
    d.text((64, py + 28), "1:42", font=font(26), fill=on_var)
    d.text((W - 64, py + 28), "4:31", font=font(26), fill=on_var, anchor="ra")

    # controles
    cy = py + 180
    d.polygon([(150, cy - 26), (150, cy + 26), (108, cy)], fill=on_bg)
    d.rounded_rectangle([140, cy - 26, 156, cy + 26], radius=4, fill=on_bg)
    d.polygon([(W - 150, cy - 26), (W - 150, cy + 26), (W - 108, cy)], fill=on_bg)
    d.rounded_rectangle([W - 156, cy - 26, W - 140, cy + 26], radius=4, fill=on_bg)
    pr = 78
    d.ellipse([W // 2 - pr, cy - pr, W // 2 + pr, cy + pr], fill=primary)
    d.polygon([(W // 2 - 26, cy - 40), (W // 2 - 26, cy + 40), (W // 2 + 44, cy)], fill=on_primary)
    # shuffle / repeat
    d.rounded_rectangle([96, cy + 96, 200, cy + 130], radius=17, fill=surface_hi)
    d.rounded_rectangle([W - 200, cy + 96, W - 96, cy + 130], radius=17, fill=surface_hi)

    # chips de acento
    chy = cy + 190
    labels = ["Automix", "Hi-Res", "Sin anuncios"]
    x = 64
    for i, lab in enumerate(labels):
        col = primary if i == 0 else (secondary if i == 1 else surface_hi)
        txt = on_primary if i == 0 else (on_bg if i == 1 else on_var)
        wch = d.textlength(lab, font=font(26, True)) + 56
        d.rounded_rectangle([x, chy, x + wch, chy + 56], radius=max(6, radius // 2), fill=col)
        d.text((x + 28, chy + 15), lab, font=font(26, True), fill=txt)
        x += wch + 16

    # barra inferior
    bar_y = H - 200
    d.rounded_rectangle([64, bar_y, W - 64, bar_y + 120], radius=max(12, radius), fill=surface_hi)
    for i in range(4):
        cx = 64 + 90 + i * ((W - 128 - 180) // 3)
        r = 16 if i else 20
        col = primary if i == 0 else outline
        d.ellipse([cx - r, bar_y + 60 - r, cx + r, bar_y + 60 + r], fill=col)
    d.rounded_rectangle([W // 2 - 130, H - 56, W // 2 + 130, H - 44], radius=6, fill=on_var)

    # (el nombre del tema no se dibuja: lo dice el nombre del archivo)
    img.convert("RGB").save(out_path, "PNG")
    return out_path


if __name__ == "__main__":
    out_dir = "/downloads/preview"
    os.makedirs(out_dir, exist_ok=True)
    for path in sys.argv[1:]:
        slug = os.path.basename(path).replace(".json", "")
        out = os.path.join(out_dir, f"tema-{slug}.png")
        render(path, out)
        print("ok", out)
