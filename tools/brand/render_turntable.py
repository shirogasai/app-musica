#!/usr/bin/env python3
"""Genera el tocadiscos como imagen, no como formas.

Tres piezas, cada una una foto: la base con el plato y el brazo en reposo
(capa 1), el disco con transparencia (capa 2) y el brazo suelto (capa 3). Aca
se calcula todo por pixel con una luz: normales, difusa, especular, sombras
suaves y desgaste. Las texturas son fotos CC0.

Uso:
  python3 render_turntable.py            -> escribe capa1.png, capa2.png, prueba.png
"""
import math
import os

import numpy as np
from PIL import Image, ImageFilter
from scipy.ndimage import gaussian_filter, zoom

TEX = "/workspace/tex"
OUT = "/workspace/tex/capas"
W, H = 1080, 2340
SS = 1  # resolucion final; el antialias lo hace el suavizado de bordes

# --- Luz ---------------------------------------------------------------------
L = np.array([-0.42, -0.58, 0.70])
L = L / np.linalg.norm(L)
V = np.array([0.0, 0.0, 1.0])
HALF = (L + V)
HALF = HALF / np.linalg.norm(HALF)


def cargar(nombre, tam=None):
    im = Image.open(os.path.join(TEX, nombre)).convert("RGB")
    if tam:
        im = im.resize(tam, Image.LANCZOS)
    return np.asarray(im).astype(np.float32) / 255.0


def smoothstep(e0, e1, x):
    t = np.clip((x - e0) / (e1 - e0), 0.0, 1.0)
    return t * t * (3 - 2 * t)


def muestrear(tex, u, v):
    """Bilinear de una textura sobre coordenadas en pixeles."""
    h, w = tex.shape[:2]
    u = np.clip(u, 0, w - 1.001)
    v = np.clip(v, 0, h - 1.001)
    x0 = u.astype(np.int32)
    y0 = v.astype(np.int32)
    fx = (u - x0)[..., None]
    fy = (v - y0)[..., None]
    a = tex[y0, x0]
    b = tex[y0, x0 + 1]
    c = tex[y0 + 1, x0]
    d = tex[y0 + 1, x0 + 1]
    return (a * (1 - fx) * (1 - fy) + b * fx * (1 - fy) + c * (1 - fx) * fy + d * fx * fy)


def sombra(alfa, dx, dy, sigma, fuerza):
    """Sombra suave: la silueta corrida, desenfocada, restada del fondo."""
    s = np.zeros_like(alfa)
    ys, xs = np.nonzero(alfa > 0.01)
    if len(xs) == 0:
        return s
    ys2 = np.clip(ys + int(dy), 0, alfa.shape[0] - 1)
    xs2 = np.clip(xs + int(dx), 0, alfa.shape[1] - 1)
    s[ys2, xs2] = alfa[ys, xs]
    s = gaussian_filter(s, sigma)
    return np.clip(s * fuerza, 0, 1)


def rect_redondeado(x, y, l, t, r, b, rad):
    dx = np.maximum(np.maximum(l + rad - x, x - (r - rad)), 0)
    dy = np.maximum(np.maximum(t + rad - y, y - (b - rad)), 0)
    fuera = np.sqrt(dx * dx + dy * dy) - rad
    dentro = -np.minimum(np.minimum(x - l, r - x), np.minimum(y - t, b - y))
    d = np.where((x > l + rad) & (x < r - rad) | (y > t + rad) & (y < b - rad), dentro, fuera)
    return d  # negativo adentro


def seg_dist(x, y, x0, y0, x1, y1):
    """Distancia al segmento, y el signo del lado (para la normal del tubo)."""
    dx, dy = x1 - x0, y1 - y0
    largo2 = max(dx * dx + dy * dy, 1e-6)
    t = np.clip(((x - x0) * dx + (y - y0) * dy) / largo2, 0, 1)
    px, py = x0 + t * dx, y0 + t * dy
    d = np.sqrt((x - px) ** 2 + (y - py) ** 2)
    # Lado: producto cruz con la direccion del tubo.
    lado = np.sign((x - x0) * dy - (y - y0) * dx)
    return d, lado, t


def cilindro(d, radio, lado):
    """Normal de un cilindro visto desde arriba, a distancia d del eje."""
    q = np.clip(d / max(radio, 1e-6), 0, 1)
    nx = lado * q
    nz = np.sqrt(np.clip(1 - q * q, 0, 1))
    return nx, nz


def iluminar(nx, ny, nz, albedo, brillo=42.0, especular=1.0, ambiente=0.30):
    ndl = np.clip(nx * L[0] + ny * L[1] + nz * L[2], 0, 1)
    ndh = np.clip(nx * HALF[0] + ny * HALF[1] + nz * HALF[2], 0, 1)
    esp = (ndh ** brillo) * especular
    return albedo * (ambiente + 0.95 * ndl)[..., None] + esp[..., None]


def compilar_base():
    """La madera del mueble, con su canto, su bisel y su sombra."""
    yy, xx = np.mgrid[0:H * SS, 0:W * SS].astype(np.float32)
    x = xx / SS
    y = yy / SS

    fondo = np.array([0.043, 0.043, 0.050], np.float32)
    img = np.ones((H * SS, W * SS, 3), np.float32) * fondo

    # El mueble: canto oscuro abajo y tapa de madera arriba.
    l, r = 62, W - 62
    t, b = 96, H - 108
    d_canto = rect_redondeado(x, y, l, t + 14, r, b, 78)
    d_tapa = rect_redondeado(x, y, l, t, r, b - 14, 78)

    madera = cargar("plinth-wood.png")
    mh, mw = madera.shape[:2]
    u = (x - l) / (r - l) * mw * 1.0
    v = (y - t) / (b - t) * mh * 1.0
    base_madera = muestrear(madera, u, v)

    # Bisel: cerca del borde la normal se inclina hacia afuera y la madera se
    # oscurece; es lo que hace que la tapa tenga espesor.
    bisel = smoothstep(-7, 0, d_tapa)
    nx = np.zeros_like(x)
    ny = np.zeros_like(y)
    grad_y, grad_x = np.gradient(d_tapa)
    norm = np.sqrt(grad_x ** 2 + grad_y ** 2) + 1e-6
    nx = -grad_x / norm * bisel * 0.9
    ny = -grad_y / norm * bisel * 0.9
    nz = np.sqrt(np.clip(1 - nx * nx - ny * ny, 0, 1))

    luz = iluminar(nx, ny, nz, base_madera, brillo=16, especular=0.14, ambiente=0.72)
    # El canto: casi negro, apenas mas claro arriba.
    canto = np.array([0.035, 0.026, 0.019], np.float32)
    canto_luz = canto * (0.7 + 0.5 * np.clip((y - (t + 14)) / 60, 0, 1))[..., None]

    alfa_tapa = (d_tapa < 0).astype(np.float32)
    alfa_canto = ((d_canto < 0) & (d_tapa >= 0)).astype(np.float32)

    # La sombra de la tapa sobre el canto, abajo.
    sh = sombra(alfa_tapa, 0, 12, 6, 0.85)
    canto_luz = canto_luz * (1 - sh[..., None] * 0.9)

    img = img * (1 - alfa_canto[..., None]) + canto_luz * alfa_canto[..., None]
    img = img * (1 - alfa_tapa[..., None]) + luz * alfa_tapa[..., None]

    # La sombra del mueble sobre el fondo.
    sh = sombra(np.maximum(alfa_tapa, alfa_canto), 6, 30, 26, 0.75)
    img = img * (1 - sh[..., None] * 0.85)

    # Desgaste: un poco de grano, para que no sea una superficie perfecta.
    rng = np.random.default_rng(7)
    grano = rng.normal(0, 1, (H * SS // 4, W * SS // 4)).astype(np.float32)
    grano = zoom(grano, (4, 4), order=1)[: H * SS, : W * SS]
    img = img * (1 + grano[..., None] * 0.012)

    return img, (x, y)


def plato(img, x, y, cx, cy, radio):
    """El plato: metal cepillado radial, con su banda de puntos y su bisel."""
    dx = x - cx
    dy = y - cy
    r = np.sqrt(dx * dx + dy * dy)
    ang = np.arctan2(dy, dx)

    dentro = (r < radio).astype(np.float32)
    if dentro.max() < 0.5:
        return img

    # Metal: la foto cepillada, estirada en circulos (cepillado radial).
    metal = cargar("plinth-metal.png")
    mh, mw = metal.shape[:2]
    u = (r / radio) * mw * 1.6 % mw
    v = (ang / (2 * math.pi) + 0.5) * mh
    base = muestrear(metal, u, v)

    # El especular del metal: dos lobulos anchos, como el reflejo de una sala.
    lob = (0.55 * np.cos(2 * (ang - 2.3)) ** 12 + 0.35 * np.cos(2 * (ang + 0.6)) ** 24)
    base = base * (0.75 + 0.55 * lob)[..., None]

    # Bisel del filo: la normal se inclina hacia afuera en los ultimos 9 px.
    borde = smoothstep(radio - 9, radio, r)
    nx = np.cos(ang) * borde * 1.0
    ny = np.sin(ang) * borde * 1.0
    nz = np.sqrt(np.clip(1 - nx * nx - ny * ny, 0, 1))
    lit = iluminar(nx, ny, nz, base, brillo=60, especular=1.15, ambiente=0.42)

    # La banda oscura y los puntos de estrobo, que son la firma del plato.
    banda = ((r > radio - 22) & (r < radio - 8)).astype(np.float32)
    lit = lit * (1 - banda[..., None] * 0.72)
    paso = 2 * math.pi / 120
    fase = np.mod(ang, paso) / paso
    punto = (1 - smoothstep(0.0, 0.24, np.minimum(fase, 1 - fase))) * banda
    lit = lit + punto[..., None] * 0.34

    # El surco donde apoya el disco.
    surco = ((r > radio * 0.945) & (r < radio * 0.955)).astype(np.float32)
    lit = lit * (1 - surco[..., None] * 0.35)

    # La sombra del plato sobre la madera, y la del filo sobre si mismo.
    sh = sombra(dentro, 12, 30, 22, 0.80)
    img = img * (1 - sh[..., None] * 0.9)
    img = img * (1 - dentro[..., None]) + lit * dentro[..., None]
    return img


def brazo(img, x, y, pivot, needle, radio_tubo, base_r, contrapeso):
    """El brazo: tubo cilindrico, base con cubo de cromo, contrapeso y capsula."""
    px, py = pivot
    nx_, ny_ = needle
    d, lado, t = seg_dist(x, y, px, py, nx_, ny_)
    dxs, dys = nx_ - px, ny_ - py
    largo = math.hypot(dxs, dys)
    ux, uy = dxs / largo, dys / largo
    perx, pery = -uy, ux

    # La sombra del brazo sobre la madera, antes de pintarlo.
    silueta = (d < radio_tubo * 1.05).astype(np.float32)
    dm, ladom, tm = seg_dist(x, y, px - ux * base_r * 1.2, py - uy * base_r * 1.2, nx_, ny_)
    silueta = np.maximum(silueta, (dm < base_r * 0.55).astype(np.float32))
    dm2, _, _ = seg_dist(x, y, px - ux * base_r * 2.2, py - uy * base_r * 2.2, px, py)
    silueta = np.maximum(silueta, (dm2 < base_r * 0.5).astype(np.float32))
    sh = sombra(silueta, 14, 26, 11, 0.70)
    img = img * (1 - sh[..., None] * 0.9)

    # --- El tubo: cilindro con su especular alargado.
    q = np.clip(d / radio_tubo, 0, 1)
    nxp = perx * lado * q
    nyp = pery * lado * q
    nzp = np.sqrt(np.clip(1 - q * q, 0, 1))
    cromo = np.array([0.62, 0.64, 0.67], np.float32)
    lit = iluminar(nxp, nyp, nzp, cromo, brillo=34, especular=1.25, ambiente=0.34)
    alfa = (d < radio_tubo).astype(np.float32)
    # Cerca de la punta se afina: es la union con el portacapsula.
    alfa = alfa * smoothstep(0.0, 0.06, 1 - t)
    img = img * (1 - alfa[..., None]) + lit * alfa[..., None]

    # --- El portacapsula: un bloque, mas ancho, con dos tornillos.
    hx = nx_ - ux * 84
    hy = ny_ - uy * 84
    db, ladob, tb = seg_dist(x, y, hx, hy, nx_, ny_)
    alfa_b = (db < 38).astype(np.float32)
    # Bisel: la normal se inclina en los bordes del bloque.
    qb = np.clip(db / 38, 0, 1)
    nxb = perx * ladob * qb * 0.8
    nyb = pery * ladob * qb * 0.8
    nzb = np.sqrt(np.clip(1 - nxb * nxb - nyb * nyb, 0, 1))
    oscuro = np.array([0.115, 0.120, 0.135], np.float32)
    lit_b = iluminar(nxb, nyb, nzb, oscuro, brillo=24, especular=0.55, ambiente=0.42)
    # Los tornillos: dos cabezas de metal.
    for k in (0.34, 0.68):
        sx = hx + (nx_ - hx) * k
        sy = hy + (ny_ - hy) * k
        for l in (1, -1):
            tx = sx + perx * 21 * l
            ty = sy + pery * 21 * l
            dt = np.sqrt((x - tx) ** 2 + (y - ty) ** 2)
            tornillo = smoothstep(7.5, 6.0, dt)
            cabeza = np.array([0.70, 0.72, 0.76], np.float32) * (0.55 + 0.45 * tornillo)[..., None]
            lit_b = lit_b * (1 - tornillo[..., None]) + cabeza * tornillo[..., None]
    img = img * (1 - alfa_b[..., None]) + lit_b * alfa_b[..., None]

    # --- La capsula: mas angosta, debajo del portacapsula, con la pua.
    c0 = (hx + (nx_ - hx) * 0.30, hy + (ny_ - hy) * 0.30)
    dc, ladoc, _ = seg_dist(x, y, c0[0], c0[1], nx_, ny_)
    alfa_c = (dc < 19).astype(np.float32)
    qc = np.clip(dc / 19, 0, 1)
    lit_c = iluminar(perx * ladoc * qc * 0.8, pery * ladoc * qc * 0.8,
                     np.sqrt(np.clip(1 - qc * qc, 0, 1)),
                     np.array([0.10, 0.10, 0.115], np.float32), brillo=18, especular=0.4, ambiente=0.35)
    img = img * (1 - alfa_c[..., None]) + lit_c * alfa_c[..., None]
    d_pua = np.sqrt((x - nx_) ** 2 + (y - ny_) ** 2)
    pua = smoothstep(4.0, 3.0, d_pua)
    img = img * (1 - pua[..., None] * 0.9) + (0.95 * pua)[..., None]

    # --- El contrapeso: un cilindro detras del pivote.
    cxw = px - ux * base_r * 1.35
    cyw = py - uy * base_r * 1.35
    dw, ladw, _ = seg_dist(x, y, px - ux * base_r * 0.55, py - uy * base_r * 0.55, cxw, cyw)
    alfa_w = (dw < base_r * 0.30).astype(np.float32)
    qw = np.clip(dw / (base_r * 0.30), 0, 1)
    lit_w = iluminar(perx * ladw * qw, pery * ladw * qw, np.sqrt(np.clip(1 - qw * qw, 0, 1)),
                     np.array([0.42, 0.44, 0.47], np.float32), brillo=40, especular=0.95, ambiente=0.32)
    img = img * (1 - alfa_w[..., None]) + lit_w * alfa_w[..., None]

    # --- La base del pivote: plato oscuro, aro y cubo de cromo con perilla.
    db0 = np.sqrt((x - px) ** 2 + (y - py) ** 2)
    shb = sombra((db0 < base_r).astype(np.float32), 10, 26, 16, 0.8)
    img = img * (1 - shb[..., None] * 0.9)

    alfa_base = (db0 < base_r).astype(np.float32)
    q0 = np.clip(db0 / base_r, 0, 1)
    ang0 = np.arctan2(y - py, x - px)
    nx0 = np.cos(ang0) * q0 * 0.55
    ny0 = np.sin(ang0) * q0 * 0.55
    lit0 = iluminar(nx0, ny0, np.sqrt(np.clip(1 - nx0 * nx0 - ny0 * ny0, 0, 1)),
                    np.array([0.075, 0.078, 0.09], np.float32), brillo=26, especular=0.45, ambiente=0.4)
    img = img * (1 - alfa_base[..., None]) + lit0 * alfa_base[..., None]

    # El cubo de cromo: un domo, con su brillo en el medio.
    rc = base_r * 0.70
    alfa_cubo = (db0 < rc).astype(np.float32)
    qc2 = np.clip(db0 / rc, 0, 1)
    nxc = np.cos(ang0) * qc2 * 0.95
    nyc = np.sin(ang0) * qc2 * 0.95
    nzc = np.sqrt(np.clip(1 - nxc * nxc - nyc * nyc, 0, 1))
    lit_cubo = iluminar(nxc, nyc, nzc, np.array([0.60, 0.62, 0.66], np.float32),
                        brillo=48, especular=1.5, ambiente=0.30)
    img = img * (1 - alfa_cubo[..., None]) + lit_cubo * alfa_cubo[..., None]
    # La perilla: mas chica, mas clara, con su centro hundido.
    rk = base_r * 0.34
    alfa_k = (db0 < rk).astype(np.float32)
    qk = np.clip(db0 / rk, 0, 1)
    lit_k = iluminar(np.cos(ang0) * qk * 0.8, np.sin(ang0) * qk * 0.8,
                     np.sqrt(np.clip(1 - qk * qk, 0, 1)),
                     np.array([0.66, 0.68, 0.71], np.float32), brillo=22, especular=0.55, ambiente=0.44)
    img = img * (1 - alfa_k[..., None]) + lit_k * alfa_k[..., None]
    img = img * (1 - (db0 < rk * 0.22)[..., None] * 0.55)

    # --- La palanca de cue, al costado de la base.
    dl, ladol, _ = seg_dist(x, y, px - base_r * 0.75, py + base_r * 0.95, px - base_r * 0.25, py + base_r * 0.72)
    alfa_l = (dl < 9).astype(np.float32)
    ql = np.clip(dl / 9, 0, 1)
    lit_l = iluminar(perx * ladol * ql, pery * ladol * ql, np.sqrt(np.clip(1 - ql * ql, 0, 1)),
                     np.array([0.48, 0.50, 0.53], np.float32), brillo=30, especular=0.8, ambiente=0.35)
    img = img * (1 - alfa_l[..., None]) + lit_l * alfa_l[..., None]
    return img


def disco(cx, cy, radio, radio_etiqueta, tinte=None, caratula=None):
    """El disco solo, con transparencia: surcos, reflejo y etiqueta.

    tinte: color de la etiqueta cuando no hay caratula (lo pone el tema).
    caratula: imagen cuadrada que se imprime en la etiqueta, como un disco
    con etiqueta de foto. Se le aplica el papel y el grano de impresion, no
    se pega tal cual.
    """
    n = int(radio * 2)
    yy, xx = np.mgrid[0:n, 0:n].astype(np.float32)
    x = xx - radio
    y = yy - radio
    r = np.sqrt(x * x + y * y)
    ang = np.arctan2(y, x)

    # El vinilo: negro con un pelo de azul, surcos y el reflejo de la luz.
    base = np.array([0.070, 0.070, 0.078], np.float32)
    # Surcos: dos frecuencias, para que no se lea una reja perfecta.
    surco = (0.5 + 0.5 * np.cos(r * 2 * math.pi / 4.3)) * 0.6 + \
            (0.5 + 0.5 * np.cos(r * 2 * math.pi / 2.7)) * 0.4
    base = base * (0.74 + 0.52 * surco)[..., None]

    # El reflejo: dos franjas opuestas. Se ven mas fuertes cerca del filo,
    # que es donde el vinilo se curva.
    lob = np.exp(-((np.mod(ang + 2.4, 2 * math.pi) - math.pi) ** 2) / 0.95) + \
          np.exp(-((np.mod(ang + 2.4 + math.pi, 2 * math.pi) - math.pi) ** 2) / 0.95)
    peso = 0.30 + 0.70 * smoothstep(0.35, 1.0, r / radio)
    base = base + (lob * peso * 0.115)[..., None]
    # La banda de surcos de afuera, que siempre agarra luz.
    banda_ext = smoothstep(radio * 0.93, radio * 0.99, r) * (1 - smoothstep(radio * 0.995, radio, r))
    base = base + (banda_ext * (0.035 + 0.055 * lob))[..., None]

    # El polvo y el desgaste: ruido suave, sin manchas grandes.
    rng = np.random.default_rng(11)
    ruido = gaussian_filter(rng.normal(0, 1, (n, n)).astype(np.float32), 1.1)
    base = base * (1 + ruido[..., None] * 0.10)

    rgb = base

    # El canto: un filo con luz y, adentro, la sombra del propio filo.
    filo = smoothstep(radio - 4.0, radio - 1.0, r)
    rgb = rgb + filo[..., None] * 0.13
    rgb = rgb * (1 - smoothstep(radio - 7.0, radio - 4.0, r)[..., None] * 0.35)

    # La etiqueta: papel tenido, apenas gastado, con su hundimiento.
    rl = radio_etiqueta
    papel = cargar("label-paper.png")
    ph, pw = papel.shape[:2]
    u = (x / (2 * rl) + 0.5) * pw
    v = (y / (2 * rl) + 0.5) * ph
    papel_m = muestrear(papel, u, v)
    # Papel impreso: se aplana la textura (las arrugas de la foto se leen como
    # manchas) y se le pone el grano fino de la impresion.
    papel_m = gaussian_filter(papel_m, (9, 9, 0))
    papel_m = papel_m / max(papel_m.mean(), 1e-6) * 0.72
    rng2 = np.random.default_rng(23)
    grano_papel = gaussian_filter(rng2.normal(0, 1, (n, n)).astype(np.float32), 0.8)
    papel_m = papel_m + grano_papel[..., None] * 0.034
    # Un pelo de luz de arriba a la izquierda: el papel no es un plano parejo.
    papel_m = papel_m * (1.0 - 0.055 * (x / rl) - 0.045 * (y / rl))[..., None]
    tinte = np.array([0.52, 0.46, 0.60] if tinte is None else tinte, np.float32)
    papel_m = np.clip(papel_m * tinte * 0.96, 0, 1)
    if caratula is not None:
        # La portada impresa en el papel: se le multiplica la fibra y se le
        # suma el grano, para que no se lea una calcomania pegada encima.
        art_src = caratula if isinstance(caratula, np.ndarray) else np.asarray(caratula.convert('RGB'), np.float32) / 255.0
        art = muestrear(art_src, u, v)
        # La tinta manda y el papel solo la mancha: si se multiplica entera, la
        # portada se lava y parece una calcomania descolorida.
        fibra = papel_m / max(float(papel_m.mean()), 1e-6)
        art = np.clip(art * (0.80 + 0.20 * fibra), 0, 1)
        art = art + grano_papel[..., None] * 0.016
        # Un pelo de sombra en el borde de la impresion, y el papel a la vista
        # en el aro de afuera, como en un disco de foto.
        borde = smoothstep(rl * 0.97, rl * 0.90, r)
        papel_m = np.clip(papel_m * (1 - borde[..., None]) + art * borde[..., None], 0, 1)
    dentro_et = smoothstep(rl, rl - 1.5, r)
    # El hundimiento de la etiqueta va pegado al borde: si se calcula como
    # banda ancha se come toda la etiqueta y deja un aro claro en el filo.
    sombra_et = smoothstep(rl - 9.0, rl - 2.0, r) * (1 - smoothstep(rl, rl + 1.5, r))
    rgb = rgb * (1 - dentro_et[..., None]) + papel_m * dentro_et[..., None]
    rgb = rgb * (1 - sombra_et[..., None] * 0.45)
    # El aro de la etiqueta, que la hace papel pegado y no un manchon.
    aro = smoothstep(rl - 3.0, rl - 5.0, r) * smoothstep(rl - 8.0, rl - 6.0, r)
    rgb = rgb * (1 - aro[..., None] * 0.45)

    # El pin del eje: cromo con su brillo.
    d_pin = r
    pin = smoothstep(8.5, 7.0, d_pin)
    pin_lit = 0.50 + 0.50 * smoothstep(8.5, 2.5, d_pin)
    rgb = rgb * (1 - pin[..., None]) + (pin * pin_lit)[..., None]

    alfa = smoothstep(radio, radio - 1.2, r)
    out = np.dstack([np.clip(rgb, 0, 1), alfa])
    return Image.fromarray((out * 255).astype(np.uint8), "RGBA")


def main():
    os.makedirs(OUT, exist_ok=True)
    img, (x, y) = compilar_base()

    cx, cy = 540.0, 800.0
    radio_plato = 430.0
    img = plato(img, x, y, cx, cy, radio_plato)

    # El brazo, en reposo, sobre su soporte a la derecha del plato.
    img = brazo(
        img, x, y,
        pivot=(838.0, 1706.0),
        needle=(884.0, 1148.0),
        radio_tubo=15.5,
        base_r=88.0,
        contrapeso=110.0,
    )

    # Un pelin de viñeta: los bordes del telefono no llegan tan iluminados.
    yy, xx = np.mgrid[0:H * SS, 0:W * SS].astype(np.float32)
    dx = (xx / SS - W / 2) / (W / 2)
    dy = (yy / SS - H / 2) / (H / 2)
    vig = 1 - 0.18 * np.clip(np.sqrt(dx * dx * 0.6 + dy * dy * 0.5), 0, 1) ** 2
    img = img * vig[..., None]

    capa1 = Image.fromarray((np.clip(img, 0, 1) * 255).astype(np.uint8), "RGB")
    capa1 = capa1.resize((W, H), Image.LANCZOS)
    capa1.save(os.path.join(OUT, "capa1.png"))

    capa2 = disco(cx, cy, radio_plato * 0.905, radio_plato * 0.905 * 0.335)
    capa2.save(os.path.join(OUT, "capa2.png"))

    # La capa 3: el brazo solo, con su sombra, para poder girarlo sobre el
    # pivote. Se pinta sobre negro y sobre blanco: la diferencia da el alfa y
    # el negro da el color ya multiplicado.
    negro = np.zeros((H * SS, W * SS, 3), np.float32)
    blanco = np.ones((H * SS, W * SS, 3), np.float32)
    args = dict(pivot=(838.0, 1706.0), needle=(884.0, 1148.0), radio_tubo=15.5, base_r=88.0, contrapeso=110.0)
    sobre_negro = brazo(negro, x, y, **args)
    sobre_blanco = brazo(blanco, x, y, **args)
    alfa = np.clip(1.0 - (sobre_blanco - sobre_negro).mean(axis=2), 0, 1)
    color = sobre_negro / np.maximum(alfa, 1e-3)[..., None]
    rgba = np.dstack([np.clip(color, 0, 1), alfa])
    capa3 = Image.fromarray((rgba * 255).astype(np.uint8), "RGBA").resize((W, H), Image.LANCZOS)
    capa3.save(os.path.join(OUT, "capa3.png"))

    prueba = capa1.copy()
    prueba.paste(capa2, (int(cx - capa2.width / 2), int(cy - capa2.height / 2)), capa2)
    prueba.save(os.path.join(OUT, "prueba.png"))
    for f in ("capa1.png", "capa2.png", "prueba.png"):
        p = os.path.join(OUT, f)
        print(f, os.path.getsize(p), "bytes")


if __name__ == "__main__":
    main()
