#!/usr/bin/env python3
"""Comprueba que cada idioma que la app ofrece tenga todas las claves de values/strings.xml.

Es la misma regla que LocaleStringsTest, pero sin Gradle ni Kotlin: corre en
segundos, así que un texto sin traducir se ve al minuto y no después de una
compilación completa. El test de Kotlin se queda: uno avisa rápido, el otro
prueba la app de verdad.
"""

from __future__ import annotations

import sys
import xml.etree.ElementTree as ET
from pathlib import Path

# Los mismos tags que SUPPORTED_LANGUAGES en AppLanguageDialog.kt. "en" es la base.
LANGUAGES = [
    "es", "fr", "de", "pl", "pt", "id", "hi", "ja", "ru",
    "zh-CN", "zh-TW", "he", "it", "tr", "th", "vi", "ko", "sv", "fa",
]

# Android resuelve el chino simplificado como "values-zh" y el tradicional como
# "values-zh-rTW"; los demás tags son el directorio tal cual.
QUALIFIER = {"zh-CN": "zh", "zh-TW": "zh-rTW"}

TAGS = ("string", "plurals", "string-array")


def keys(path: Path) -> set[str]:
    root = ET.parse(path).getroot()
    found: set[str] = set()
    for tag in TAGS:
        for element in root.iter(tag):
            if element.get("translatable") == "false":
                continue
            name = element.get("name")
            if name:
                found.add(name)
    return found


def main() -> int:
    res = Path(__file__).resolve().parent.parent / "app" / "src" / "main" / "res"
    base_file = res / "values" / "strings.xml"
    if not base_file.exists():
        print(f"no encuentro {base_file}", file=sys.stderr)
        return 2

    base = keys(base_file)
    problems: list[str] = []

    for tag in LANGUAGES:
        qualifier = QUALIFIER.get(tag, tag)
        locale_file = res / f"values-{qualifier}" / "strings.xml"
        if not locale_file.exists():
            problems.append(f"falta values-{qualifier}/strings.xml (idioma {tag})")
            continue
        missing = sorted(base - keys(locale_file))
        if missing:
            problems.append(
                f"values-{qualifier}/strings.xml (idioma {tag}) no tiene {len(missing)} "
                f"claves de values/strings.xml: {', '.join(missing)}"
            )

    if problems:
        print("Cadenas sin traducir:\n")
        for problem in problems:
            print(f"  - {problem}")
        print(
            "\nCada idioma que la app ofrece necesita todas las claves: si falta una, "
            "la pantalla cambia a inglés a media frase."
        )
        return 1

    print(f"OK: {len(LANGUAGES)} idiomas completos ({len(base)} claves en values/strings.xml).")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
