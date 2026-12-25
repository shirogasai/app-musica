# Letras y romaji

La app muestra la letra de la canción que suena, con la línea actual resaltada
cuando la letra trae tiempos. Además puede mostrar esa misma letra en romaji,
para japonés y coreano, sin salir del teléfono y sin mandar nada a ningún lado.

## De dónde salen las letras

| Fuente | Estado |
|---|---|
| Letra incluida en el archivo de audio (etiqueta) | Encendida |
| [LRCLIB](https://lrclib.net) (biblioteca libre, sin cuenta) | Encendida |
| Las demás fuentes que trae la app | **Apagadas por defecto**, con una línea honesta en Ajustes que dice qué son y qué implican |
| Letra pegada o cargada por el usuario (`.lrc` / `.ttml`) | Encendida |

Si una letra no trae tiempos (texto pegado a mano), se muestra igual y se
translitera igual; lo que no hay es resaltado por línea.

## Romaji

El botón de romaji vive en la pantalla de letras y se recuerda entre canciones.
No descarga nada: los dos motores son código dentro del APK.

### Japonés

`KanaRomaji` convierte kana a romaji a mano, sin dependencias:

- silabarios completos (hiragana y katakana) y los dígrafos con ゃ ゅ ょ;
- っ dobla la consonante siguiente (がっこう → gakkou);
- ー alarga la vocal anterior (コーヒー → koohii);
- ん lleva apóstrofo cuando hace falta (しんよう → shin'you, no shinyou).

**Lo que no hace:** el kanji no se translitera. Leer 東京 como *Tōkyō* requiere
un diccionario, y esa es una decisión aparte (tamaño, licencia y descarga). Hoy
una línea con kanji muestra el kanji tal cual y el kana alrededor en romaji.

### Coreano

`KoreanRomaji` usa [`korean-romanizer`](https://github.com/crizin/korean-romanizer)
(MIT, 48 KB, sin dependencias). No es letra por letra: aplica antes los cambios
de sonido entre sílabas (enlace, nasalización, tensificación, palatalización),
que es lo que hace que el romaji se parezca a lo que se canta.

Su límite: depende de dónde corta las palabras, así que en algunas frases puede
errar una sílaba. Todo pasa por `KoreanRomaji.convert`, que es el lugar donde se
va a meter una tabla de correcciones por palabra cuando aparezcan casos en
canciones reales. La tabla no existe todavía a propósito: primero hay que ver
qué se equivoca de verdad.

### Otros idiomas

`Transliteration` es la puerta única y elige el motor según la escritura de la
línea. Chino, tailandés e hindi entran ahí como motores nuevos, cada uno con su
técnica, sin tocar la pantalla de letras ni el resto de la app.

## Qué se manda afuera

Nada. Los dos motores son locales. La descarga del diccionario japonés (opción
que se evaluó) no está implementada: si algún día entra, avisa antes de empezar,
dice cuánto pesa, y se puede saltar.
