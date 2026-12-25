# Temas

Un tema es un archivo `.json`. No hay que recompilar nada, ni pedir permiso, ni
esperar una actualización: se escribe el archivo, se importa desde
**Ajustes → Apariencia → Temas**, y la app cambia de aspecto entera.

La app trae cuatro de ejemplo: `Medianoche`, `Vinilo`, `Neón` y `Papel`. Se
pueden compartir desde la misma galería (menú de cada tema → Compartir), y el
que se comparte es el JSON completo, así que sirve de base para hacer otro.

## Importar

1. Guarda el archivo en el teléfono, donde lo encuentres (Descargas sirve).
2. Ajustes → Apariencia → Temas → **Importar un tema (.json)**.
3. Elígelo. Se aplica al instante y queda copiado dentro de la app: si luego
   borras el archivo, el tema sigue puesto.

Para volver al aspecto de siempre: **Aspecto original**, arriba de la lista.

## Formato

```json
{
  "format": 1,
  "id": "mi-tema",
  "name": "Mi tema",
  "author": "Tu nombre",
  "description": "Cómo se ve, en una línea.",
  "dark": true,
  "colors": {
    "primary": "#B388FF",
    "onPrimary": "#16002E",
    "background": "#07060B",
    "onBackground": "#ECE8F5",
    "surface": "#0E0B16",
    "onSurface": "#ECE8F5",
    "surfaceVariant": "#1B1626",
    "onSurfaceVariant": "#A79FBB",
    "outline": "#3A3348"
  },
  "shapes": { "small": 12, "medium": 18, "large": 26 },
  "typography": { "font": "sfpro", "scale": 1.0 }
}
```

| Campo | Obligatorio | Qué hace |
|---|---|---|
| `format` | sí | Versión del formato. Hoy es `1`. Un archivo con un número mayor se rechaza con un mensaje claro. |
| `id` | no | Identificador del tema. Minúsculas, números y guiones. Si falta, se saca del nombre. Importar dos veces el mismo `id` reemplaza el anterior. |
| `name` | sí | El nombre que se ve en la galería. |
| `author` | no | Quién lo hizo. Se muestra debajo del nombre. |
| `description` | no | Una línea sobre el aspecto. |
| `dark` | no | `true` (por defecto) o `false`. De qué esquema base parte. **Manda sobre el ajuste claro/oscuro**: si el tema es oscuro, la app se ve oscura aunque el sistema esté en claro, que es lo que se espera de un tema. |
| `colors` | sí | Al menos un color. Ver abajo. |
| `shapes` | no | Radio de las esquinas, en dp. |
| `typography` | no | Familia y tamaño de letra. |

Los campos que no existen se ignoran: un tema escrito para una versión futura
del formato carga igual en esta, con lo que esta entiende.

## Arte

Además de los colores, un tema puede dibujar cosas detrás del contenido. Todo
se dibuja en código, en el teléfono: un tema no trae imágenes, ni archivos, ni
pesa más por tener arte. Por eso se ve igual en cualquier pantalla y se puede
escribir entero en un editor de texto.

El bloque es opcional y va al mismo nivel que `colors`:

```json
"art": {
  "gradient": { "from": "#150F26", "to": "#0B0714", "angle": 90 },
  "glow": [{ "color": "#7B4DFF", "x": 0.3, "y": 0.12, "radius": 1.05, "alpha": 0.28 }],
  "beams": { "color": "#FF5FA2", "x": 0.5, "y": 0, "count": 9, "spread": 130, "width": 3, "alpha": 0.09 },
  "burst": { "color": "#7B4DFF", "x": 0.5, "y": 0.28, "outer": 0.42, "inner": 0.13, "spikes": 18, "alpha": 0.13 },
  "pattern": { "kind": "flowers", "color": "#FF2D6F", "spacing": 0.16, "size": 0.011, "alpha": 0.07, "fadeDown": true },
  "ornaments": [
    { "kind": "flower", "color": "#FF2D6F", "center": "#FFF1F7", "outline": "#0A0A0A", "x": 0.86, "y": 0.085, "size": 0.055, "alpha": 0.9, "rotation": 12 },
    { "kind": "flower", "color": "#FF2D6F", "outline": "#FF2D6F", "x": 0.86, "y": 0.9, "size": 0.13, "alpha": 0.35, "ring": true }
  ],
  "bulbs": { "color": "#FF5FA2", "side": "left", "inset": 0.05, "spacing": 0.03, "size": 0.0065, "alpha": 0.5, "glow": true },
  "frame": { "color": "#0A0A0A", "inset": 0.026, "width": 0.0026, "alpha": 0.3 },
  "grain": { "alpha": 0.05, "seed": 23, "density": 55 }
}
```

| Bloque | Qué dibuja |
|---|---|
| `gradient` | El fondo, de `from` arriba a `to` abajo. `angle` 90 es vertical, 0 horizontal. Sin degradado se usa el color `background`. |
| `glow` | Manchas de luz suaves. `x`/`y` de 0 a 1, `radius` como fracción del ancho. |
| `beams` | Haces que salen de un punto, como en un concierto. `count`, `spread` (grados) y `width`. |
| `burst` | Estrella de puntas: `outer`/`inner` son los radios, `spikes` cuántas puntas. |
| `pattern` | Trama repetida, `flowers` o `dots`. `fadeDown` la desvanece hacia abajo para que no compita con el texto. |
| `ornaments` | Figuras sueltas: `flower` o `disc`. Con `ring: true` solo se dibuja el contorno, que decora sin tapar nada. |
| `bulbs` | Tira de bombillas de marquesina pegada a un borde (`left`, `right`, `top`, `bottom`). |
| `frame` | Marco interior, a `inset` del borde. |
| `grain` | Grano de papel. `seed` hace que salga siempre igual. |

Las medidas son fracciones, no píxeles: `x`/`y` van de 0 a 1 sobre el ancho y el
alto de la pantalla, y los tamaños son fracción del lado menor. El mismo archivo
se ve igual en un teléfono chico y en uno grande.

Tres cosas que la app garantiza aunque el tema esté mal medido: nada se dibuja
fuera de la pantalla, ningún ornamento se corta en el borde (se corre hacia
adentro lo justo), y la tira de bombillas calcula cuántas caben en vez de
salirse.

El arte va **detrás** del contenido, así que para que el texto se lea conviene
bajarle el `alpha`. Los dos temas que traen arte de fábrica, `Sakura Brutal` y
`Nocturno 7`, se pueden compartir desde la galería y sirven de base: el JSON que
se comparte es el archivo completo, arte incluido.

## Colores

Se aceptan `#RRGGBB` y `#AARRGGBB` (con transparencia), y `#RGB` abreviado.
**Los que falten se heredan del esquema base**, así que un tema con cuatro
colores ya se ve completo; los que estén, mandan.

Los nombres son los roles de Material 3. Los que más se notan:

| Rol | Dónde se ve |
|---|---|
| `primary` | Acento: botones, controles activos, el play. |
| `onPrimary` | Texto e iconos sobre `primary`. |
| `background` | El fondo de todas las pantallas. |
| `onBackground` | El texto sobre el fondo. |
| `surface` | Tarjetas, hojas, la barra de reproducción. |
| `onSurface` | Texto sobre las tarjetas. |
| `surfaceVariant` | Superficies de segundo nivel: campos, chips. |
| `onSurfaceVariant` | Texto secundario: subtítulos, metadatos. |
| `outline` | Bordes y separadores. |
| `outlineVariant` | Separadores suaves. |
| `secondary` / `tertiary` | Acentos alternos. |
| `error` / `onError` | Errores. |
| `surfaceContainer`, `surfaceContainerLow`, `surfaceContainerHigh`, `surfaceContainerHighest`, `surfaceContainerLowest` | Los cinco niveles de superficie que usa la interfaz; si no se tocan, salen del esquema base. |
| `surfaceBright` / `surfaceDim` | Extremos de brillo. |
| `inverseSurface` / `inverseOnSurface` / `inversePrimary` | Las piezas que van al revés (avisos flotantes). |
| `primaryContainer`, `secondaryContainer`, `tertiaryContainer` y sus `on…` | Rellenos de color con su texto. |

La lista completa que acepta la app está en `ThemeSpec.toColorScheme()`
(`app/src/main/java/com/music/bitchord/themes/ThemeSpec.kt`): cualquier rol que
Material 3 tenga en su `ColorScheme` se puede escribir ahí.

## Esquinas

```json
"shapes": { "small": 12, "medium": 18, "large": 26 }
```

- `small`: chips, miniaturas, pastillas pequeñas.
- `medium`: tarjetas y hojas.
- `large`: superficies grandes y botones principales.

En dp. `0` deja todo recto; `40` lo deja casi circular.

## Tipografía

```json
"typography": { "font": "sfpro", "scale": 1.0 }
```

- `font`: `sfpro` (la de siempre), `legacy` (la versión más pesada y apretada
  con la que la app salió), o vacío para respetar lo que el usuario eligió en
  Ajustes → Apariencia → Tipografía.
- `scale`: multiplicador del tamaño de letra. Se limita a `0.85`–`1.30` para
  que un tema no deje la app ilegible.

## Lo que un tema todavía no puede cambiar

Colores, esquinas y tipografía. Lo demás (formas de la barra, animaciones,
disposición de la pantalla de inicio, fondos con imagen) va a ir llegando como
campos nuevos del mismo formato; los temas viejos siguen funcionando porque los
campos nuevos son opcionales.

## Para quien toque el código

- Formato y validación: `themes/ThemeSpec.kt`.
- Dónde se guardan y cuál está puesto: `themes/ThemeStore.kt`. Los de la app
  viven en `assets/themes/`; los importados, en `filesDir/themes/`.
- Dónde se aplica: `ui/theme/Theme.kt`, en `BitChordTheme`.
- Galería: `ui/screens/ThemeGallery.kt`, que se abre desde Ajustes → Apariencia.
