#!/usr/bin/env python3
"""Pone el nombre de la app en todo el proyecto, de una sola pasada.

Uso:
    python3 tools/brand/rebrand.py --check
    python3 tools/brand/rebrand.py --name "Sincopa"

`--check` no cambia nada: cuenta donde aparece el nombre actual y lista los
sitios que necesitan una decision humana (por ejemplo, textos que hablan del
servidor del proyecto original).

Que toca:
  - Los recursos de texto de la app, el reloj y la TV (todas las idiomas).
  - El nombre que Android muestra en el lanzador y en el reloj.
  - El prefijo de los APK que publica el workflow y el repo del que se
    comprueban las actualizaciones.
  - El enlace del proyecto en el Discord Rich Presence y en la pantalla de
    Connect, y el User-Agent que se manda a Last.fm.

Que NO toca, a proposito:
  - `com.music.bitchord`: es el nombre interno del paquete. Cambiarlo obliga a
    desinstalar y perder la biblioteca, y no se ve en ninguna parte.
  - La URL de descarga de los modelos de Automix: esos archivos viven en las
    releases del proyecto original y si se cambia, Automix deja de funcionar.
  - La licencia ni los avisos de copyright: la GPL exige conservarlos.
"""

import argparse
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))

# El nombre con el que el proyecto se llama a si mismo en los textos.
CURRENT_NAMES = ["BitChord"]

RES_GLOBS = [
    "app/src/main/res",
    "tv/src/main/res",
    "wearos/src/main/res",
]

# Archivos de codigo con marca visible o enlaces al proyecto original.
CODE_FILES = [
    "app/src/main/java/com/music/bitchord/data/discord/DiscordRPC.kt",
    "app/src/main/java/com/music/bitchord/ui/screens/ConnectSettings.kt",
    "app/src/main/java/com/music/bitchord/BitChordApplication.kt",
    "app/src/main/java/com/music/bitchord/data/scrobbling/LastFM.kt",
    "app/src/main/java/com/music/bitchord/data/stats/ArtistFacts.kt",
    "app/src/main/java/com/music/bitchord/ui/screens/SettingsSheet.kt",
]

# Frases que mencionan al proyecto de una forma que un reemplazo ciego estropea.
REVIEW_HINTS = [
    "official",
    "oficial",
    "BitChord Connect",
    "BitChord for Wear",
    "BitChord-PC",
    "TeamBitChord",
]


def read(path):
    with open(os.path.join(ROOT, path), encoding="utf-8") as f:
        return f.read()


def write(path, text):
    with open(os.path.join(ROOT, path), "w", encoding="utf-8") as f:
        f.write(text)


def resource_files():
    out = []
    for base in RES_GLOBS:
        for dirpath, _dirnames, filenames in os.walk(os.path.join(ROOT, base)):
            if "strings.xml" in filenames:
                out.append(os.path.relpath(os.path.join(dirpath, "strings.xml"), ROOT))
    return sorted(out)


def count_occurrences():
    counts = {}
    for path in resource_files():
        n = sum(read(path).count(name) for name in CURRENT_NAMES)
        if n:
            counts[path] = n
    for path in CODE_FILES:
        full = os.path.join(ROOT, path)
        if os.path.exists(full):
            n = sum(read(path).count(name) for name in CURRENT_NAMES)
            if n:
                counts[path] = n
    return counts


def review_items():
    items = []
    for path in resource_files():
        text = read(path)
        for line in text.splitlines():
            if not any(name in line for name in CURRENT_NAMES):
                continue
            if any(hint in line for hint in REVIEW_HINTS):
                items.append((path, line.strip()))
    return items


def apply_name(new_name):
    new_name = new_name.strip()
    if not new_name:
        sys.exit("Falta el nombre.")
    if new_name in CURRENT_NAMES:
        sys.exit("Ese es el nombre actual.")
    changed = []
    for path in resource_files():
        text = read(path)
        original = text
        for old in CURRENT_NAMES:
            text = text.replace(old, new_name)
        if text != original:
            write(path, text)
            changed.append(path)
    for path in CODE_FILES:
        full = os.path.join(ROOT, path)
        if not os.path.exists(full):
            continue
        text = read(path)
        original = text
        for old in CURRENT_NAMES:
            text = text.replace(old, new_name)
        if text != original:
            write(path, text)
            changed.append(path)
    # El prefijo de los APK y el repo de actualizaciones siguen al nombre.
    prefix = re.sub(r"[^A-Za-z0-9]", "", new_name)
    if not prefix:
        prefix = "App"
    gradle = "app/build.gradle.kts"
    text = read(gradle)
    text = re.sub(
        r'buildConfigField\("String", "UPDATE_APK_PREFIX", "\\"[^"\\]*\\""\)',
        'buildConfigField("String", "UPDATE_APK_PREFIX", "\\"%s-\\"")' % prefix,
        text,
    )
    write(gradle, text)
    changed.append(gradle)
    return sorted(set(changed)), prefix


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--name", help="Nombre nuevo de la app.")
    parser.add_argument("--check", action="store_true", help="Solo informar, sin cambiar nada.")
    args = parser.parse_args()

    if args.check or not args.name:
        counts = count_occurrences()
        total = sum(counts.values())
        print(f"El nombre actual aparece {total} veces en {len(counts)} archivos:")
        for path, n in sorted(counts.items(), key=lambda kv: -kv[1]):
            print(f"  {n:5d}  {path}")
        items = review_items()
        if items:
            print("\nRevisar a mano (el reemplazo ciego los deja mal):")
            for path, line in items[:20]:
                print(f"  {path}: {line[:140]}")
            if len(items) > 20:
                print(f"  ... y {len(items) - 20} mas")
        return

    changed, prefix = apply_name(args.name)
    print(f"Nombre aplicado: {args.name} (prefijo de APK: {prefix}-)")
    for path in changed:
        print(f"  cambiado  {path}")
    print("\nFalta, y no lo hace este script:")
    print("  1. Los iconos (tools/brand/make_launcher_icons.py con el PNG elegido).")
    print("  2. Revisar las frases listadas por --check que hablan del proyecto original.")
    print("  3. El README del fork y el nombre del repo en GitHub.")


if __name__ == "__main__":
    main()
