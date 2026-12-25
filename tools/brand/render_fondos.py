#!/usr/bin/env python3
"""Los cuatro fondos de tema, con material y luz.

Cada fondo es una superficie de verdad: se toma la foto CC0 del material, de
ahi sale un mapa de altura, del mapa salen las normales, y con una luz se
calculan la difusa y el especular. Es el mismo criterio que el tocadiscos: si
la pantalla tiene que parecer un material, se calcula con luz, no con un
degradado.

Uso: python3 render_fondos.py
"""
import math
import os

import numpy as np
from PIL import Image
from scipy.ndimage import gaussian_filter

TEX = "/workspace/tex"
OUT = "/workspace/tex/fondos"
DL = "/workspace/tex/dl"
# El fondo va a 720 de ancho: es una superficie detras del contenido, no
# necesita el ancho completo, y a 1080 el grano del material pesa el triple.
W, H = 720, 1560

L = np.array([-0.45, -0.55, 0.70])
L = L / np.linalg.norm(L)
V = np.array([0.0, 0.0, 1.0])
HALF = (L + V) / np.linalg.norm(L + V)


def foto(ruta, tam=(720, 1560)):
    im = Image.open(ruta).convert("RGB").resize(tam, Image.LANCZOS)
    return np.asarray(im).astype(np.float32) / 255.0


def altura_desde(gris, sigma=0.0, anisotropo=0.0):
    g = gris.copy()
    if anisotropo:
        # Cepillado: se estira el relieve en una direccion, asi el brillo se
        # corre a lo largo de las rayas y no en todas direcciones.
        g = gaussian_filter(g, (anisotropo, 0.0))
    if sigma:
        g = gaussian_filter(g, sigma)
    return g


def normales(alto, fuerza):
    dy, dx = np.gradient(alto)
    nx = -dx * fuerza
    ny = -dy * fuerza
    nz = np.ones_like(nx)
    largo = np.sqrt(nx * nx + ny * ny + nz * nz)
    return nx / largo, ny / largo, nz / largo


def iluminar(nx, ny, nz, albedo, brillo, especular, ambiente, tinte_luz):
    ndl = np.clip(nx * L[0] + ny * L[1] + nz * L[2], 0, 1)
    ndh = np.clip(nx * HALF[0] + ny * HALF[1] + nz * HALF[2], 0, 1)
    esp = ndh ** brillo * especular
    difusa = albedo * (ambiente + 0.90 * ndl)[..., None] * tinte_luz
    return difusa + esp[..., None] * np.array([1.0, 0.99, 0.96], np.float32)


def fondo(nombre, ruta, ruta_alto, albedo_de, brillo, especular, ambiente,
          tinte_luz, fuerza_normales, sigma=1.5, anisotropo=0.0, vineta=0.35,
          grano=0.012):
    color = foto(ruta)
    if color.shape[:2] != (H, W):
        color = np.asarray(
            Image.fromarray((color * 255).astype(np.uint8)).resize((W, H), Image.LANCZOS)
        ).astype(np.float32) / 255.0
    # El relieve sale del mapa de desplazamiento del material: en las fotos de
    # papel y de cuero el color es casi liso, la forma esta en el relieve.
    alto = foto(ruta_alto).mean(axis=2)
    nx, ny, nz = normales(alto, fuerza_normales)
    albedo = albedo_de(color)
    img = iluminar(nx, ny, nz, albedo, brillo, especular, ambiente, tinte_luz)

    # La luz ambiente se apaga hacia abajo: la pantalla tiene una luz arriba.
    yy = np.linspace(0, 1, H, dtype=np.float32)[:, None, None]
    img = img * (1.0 - 0.22 * yy)

    # Viñeta y grano: sin esto la superficie se ve infinita y falsa.
    xx = np.linspace(-1, 1, W, dtype=np.float32)[None, :]
    yy2 = np.linspace(-1, 1, H, dtype=np.float32)[:, None]
    r = np.sqrt(xx * xx * 0.55 + yy2 * yy2 * 0.45)
    img = img * (1 - vineta * np.clip(r, 0, 1) ** 2)[..., None]
    rng = np.random.default_rng(hash(nombre) % 1000)
    ruido = gaussian_filter(rng.normal(0, 1, (H, W)).astype(np.float32), 1.2)
    img = img * (1 + ruido[..., None] * grano)

    img = np.clip(img, 0, 1)
    # Un pelo de suavizado final: el ruido de un pixel no se ve y cuesta
    # cientos de KB en el WebP.
    img = gaussian_filter(img, (0.6, 0.6, 0))
    im = Image.fromarray((img * 255).astype(np.uint8), "RGB")
    ruta_out = os.path.join(OUT, f"{nombre}.webp")
    for q in (72, 80):
        im.save(ruta_out.replace(".webp", f"-q{q}.webp"), "WEBP", quality=q, method=6)
    im.save(os.path.join(OUT, f"{nombre}.png"))
    print(nombre, {q: os.path.getsize(ruta_out.replace('.webp', f'-q{q}.webp')) for q in (72, 80)})
    return im


def main():
    os.makedirs(OUT, exist_ok=True)

    # Sakura: papel washi. Creases suaves, poca especular, calido.
    fondo(
        "sakura",
        f"{DL}/Paper001/Paper001_1K-JPG_Color.jpg",
        f"{DL}/Paper001/Paper001_1K-JPG_Displacement.jpg",
        lambda c: np.clip(np.array([0.92, 0.885, 0.875], np.float32) * (0.80 + 0.35 * c.mean(axis=2, keepdims=True)), 0, 0.92),
        brillo=8, especular=0.05, ambiente=0.62,
        tinte_luz=np.array([1.02, 0.99, 0.99], np.float32),
        fuerza_normales=9.0, sigma=0.8, vineta=0.20, grano=0.010,
    )

    # Nocturno: cuero oscuro, con su grano y un brillo bajo y ancho.
    fondo(
        "nocturno",
        f"{DL}/Leather026/Leather026_1K-JPG_Color.jpg",
        f"{DL}/Leather026/Leather026_1K-JPG_Displacement.jpg",
        lambda c: np.clip(np.array([0.15, 0.128, 0.120], np.float32) * (0.65 + 0.85 * c.mean(axis=2, keepdims=True)), 0, 1),
        brillo=16, especular=0.42, ambiente=0.40,
        tinte_luz=np.array([1.02, 0.97, 0.92], np.float32),
        fuerza_normales=7.5, sigma=0.4, vineta=0.40, grano=0.014,
    )

    # Ultravioleta: metal esmerilado, frio, con el brillo estirado.
    fondo(
        "ultravioleta",
        f"{DL}/Metal009/Metal009_1K-JPG_Color.jpg",
        f"{DL}/Metal009/Metal009_1K-JPG_Displacement.jpg",
        lambda c: np.clip(np.array([0.30, 0.29, 0.38], np.float32) * (0.80 + 0.45 * c.mean(axis=2, keepdims=True)), 0, 1),
        brillo=18, especular=0.60, ambiente=0.40,
        tinte_luz=np.array([0.96, 0.96, 1.05], np.float32),
        fuerza_normales=5.5, sigma=3.2, anisotropo=2.5, vineta=0.30, grano=0.008,
    )

    # Aguja: acero cepillado, con las rayas horizontales y el brillo largo.
    fondo(
        "aguja",
        f"{DL}/Metal009/Metal009_1K-JPG_Color.jpg",
        f"{DL}/Metal009/Metal009_1K-JPG_Displacement.jpg",
        lambda c: np.clip(np.array([0.40, 0.41, 0.43], np.float32) * (0.78 + 0.42 * c.mean(axis=2, keepdims=True)), 0, 1),
        brillo=30, especular=0.70, ambiente=0.40,
        tinte_luz=np.array([0.99, 0.99, 1.0], np.float32),
        fuerza_normales=7.0, sigma=0.3, anisotropo=5.0, vineta=0.34, grano=0.009,
    )


if __name__ == "__main__":
    main()
