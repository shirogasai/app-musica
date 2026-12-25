#!/usr/bin/env python3
"""Genera los iconos de lanzador de Android a partir de un PNG de 1024x1024.

Uso:
    python3 tools/brand/make_launcher_icons.py --icon icono.png --background "#12061F"

Escribe, dentro de app/src/main/res:
  mipmap-*/ic_launcher.webp            icono clasico, cuadrado redondeado
  mipmap-*/ic_launcher_round.webp      el mismo, circular
  mipmap-*/ic_launcher_foreground.png  capa del icono adaptativo (arte al 66%)
  mipmap-*/ic_launcher_monochrome.png  silueta para el icono tematizado de Android 13
  drawable/ic_launcher_background.xml  color de fondo del adaptativo

El PNG de entrada tiene que traer el arte centrado y ocupando todo el lienzo:
la mascara (redondeada o circular) y el margen seguro del adaptativo los pone
este script.
"""
import argparse
import os

from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
RES = os.path.join(ROOT, "app/src/main/res")

# densidad -> (lado del icono clasico, lado del foreground adaptativo en 108dp)
DENSITIES = {
    "mdpi": (48, 108),
    "hdpi": (72, 162),
    "xhdpi": (96, 216),
    "xxhdpi": (144, 324),
    "xxxhdpi": (192, 432),
}

ADAPTIVE_ART_RATIO = 0.66  # el arte vive en el 66% central, como pide Android


def rounded_mask(size, ratio=0.235):
    m = Image.new("L", (size * 4, size * 4), 0)
    ImageDraw.Draw(m).rounded_rectangle(
        [0, 0, size * 4 - 1, size * 4 - 1], radius=int(size * 4 * ratio), fill=255
    )
    return m.resize((size, size), Image.LANCZOS)


def circle_mask(size):
    m = Image.new("L", (size * 4, size * 4), 0)
    ImageDraw.Draw(m).ellipse([0, 0, size * 4 - 1, size * 4 - 1], fill=255)
    return m.resize((size, size), Image.LANCZOS)


def art(icon, size):
    return icon.resize((size, size), Image.LANCZOS)


def _unused_monochrome(icon, size):
    """Silueta blanca con el alfa del arte: lo que Android tiñe con el tema."""
    small = icon.convert("RGBA").resize((size, size), Image.LANCZOS)
    alpha = small.split()[3]
    # El fondo del icono suele ser opaco: para la silueta se usa la luminancia
    # invertida del arte, que deja las formas claras en blanco.
    gray = small.convert("L")
    mask = Image.eval(gray, lambda v: 255 - v)
    mask = Image.composite(mask, Image.new("L", (size, size), 0), alpha)
    mask = mask.filter(ImageFilter.GaussianBlur(size * 0.002))
    out = Image.new("RGBA", (size, size), (255, 255, 255, 0))
    out.putalpha(mask)
    return out


def background_xml(color):
    return f'''<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="1024"
    android:viewportHeight="1024">
    <path
        android:fillColor="{color}"
        android:pathData="M0,0h1024v1024h-1024z" />
</vector>
'''


def adaptive_xml(with_monochrome: bool):
    mono = '\n    <monochrome android:drawable="@mipmap/ic_launcher_monochrome" />' if with_monochrome else ""
    return f'''<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_background" />
    <foreground android:drawable="@mipmap/ic_launcher_foreground" />{mono}
</adaptive-icon>
'''


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--icon", required=True, help="PNG de 1024x1024.")
    parser.add_argument("--background", default="#12061F", help="Color de fondo del adaptativo.")
    parser.add_argument(
        "--monochrome",
        help="PNG con la silueta (blanco sobre transparente) para el icono tematizado de Android 13. "
             "Sin el, no se toca el que ya exista.",
    )
    args = parser.parse_args()

    icon = Image.open(args.icon).convert("RGBA")
    if icon.size != (1024, 1024):
        icon = icon.resize((1024, 1024), Image.LANCZOS)

    written = []
    for density, (classic, adaptive) in DENSITIES.items():
        folder = os.path.join(RES, f"mipmap-{density}")
        os.makedirs(folder, exist_ok=True)

        square = art(icon, classic)
        square.putalpha(rounded_mask(classic))
        square.save(os.path.join(folder, "ic_launcher.webp"), "WEBP", quality=95, lossless=True)
        written.append(f"mipmap-{density}/ic_launcher.webp")

        round_icon = art(icon, classic)
        round_icon.putalpha(circle_mask(classic))
        round_icon.save(os.path.join(folder, "ic_launcher_round.webp"), "WEBP", quality=95, lossless=True)
        written.append(f"mipmap-{density}/ic_launcher_round.webp")

        inner = int(adaptive * ADAPTIVE_ART_RATIO)
        fg = Image.new("RGBA", (adaptive, adaptive), (0, 0, 0, 0))
        fg.paste(art(icon, inner), ((adaptive - inner) // 2, (adaptive - inner) // 2))
        fg.save(os.path.join(folder, "ic_launcher_foreground.png"), "PNG")
        written.append(f"mipmap-{density}/ic_launcher_foreground.png")

        if args.monochrome:
            mono = Image.open(args.monochrome).convert("RGBA").resize((adaptive, adaptive), Image.LANCZOS)
            mono.save(os.path.join(folder, "ic_launcher_monochrome.png"), "PNG")
            written.append(f"mipmap-{density}/ic_launcher_monochrome.png")

    os.makedirs(os.path.join(RES, "drawable"), exist_ok=True)
    with open(os.path.join(RES, "drawable/ic_launcher_background.xml"), "w", encoding="utf-8") as f:
        f.write(background_xml(args.background))
    for name in ("ic_launcher.xml", "ic_launcher_round.xml"):
        with open(os.path.join(RES, "mipmap-anydpi", name), "w", encoding="utf-8") as f:
            f.write(adaptive_xml(bool(args.monochrome)))

    print(f"{len(written)} archivos escritos desde {args.icon}")
    print(f"fondo: {args.background}")


if __name__ == "__main__":
    main()
