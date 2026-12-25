import json, math
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from scipy.ndimage import map_coordinates, gaussian_filter

REF = '/downloads/1000144102-59ef2245-28273dde.jpg'
OUT = '/workspace/tex/refcapas'
aj = json.load(open(OUT + '/ajuste.json'))
CX, CY = aj['centro']; E0, E1 = aj['ejes']; ANG = math.radians(aj['ang'])
W, H = Image.open(REF).size

# --- La geometria del brazo, leida de la foto (coordenadas de la foto).
PIVOTE = (588.0, 917.0)
CAPSULA = (300.0, 622.0)      # centro del cabezal
PUA = (262.0, 648.0)          # punta
CONTRA = ((648.0, 968.0), (700.0, 1000.0))   # eje del contrapeso
DIAL = (566.0, 1014.0)

def mascara_brazo():
    m = Image.new('L', (W, H), 0)
    d = ImageDraw.Draw(m)
    # El tubo, con su ancho real.
    d.line([CAPSULA, PIVOTE], fill=255, width=19)
    # El cabezal: un bloque que se angosta hacia la punta.
    d.line([CAPSULA, PUA], fill=255, width=52)
    d.line([PUA, (PUA[0] + 26, PUA[1] - 14)], fill=255, width=34)
    # La base del pivote, el cubo y el contrapeso.
    d.ellipse([PIVOTE[0]-66, PIVOTE[1]-66, PIVOTE[0]+66, PIVOTE[1]+66], fill=255)
    d.line([CONTRA[0], CONTRA[1]], fill=255, width=46)
    d.ellipse([CONTRA[1][0]-24, CONTRA[1][1]-24, CONTRA[1][0]+24, CONTRA[1][1]+24], fill=255)
    d.ellipse([DIAL[0]-24, DIAL[1]-24, DIAL[0]+24, DIAL[1]+24], fill=255)
    # La palanca de cue.
    d.line([(497, 1000), (521, 1032)], fill=255, width=11)
    return np.asarray(m, np.float32) / 255.0

def a_circulo(src, radio, escala=2):
    lado = int(radio * 2 * escala)
    yy, xx = np.mgrid[0:lado, 0:lado].astype(np.float32)
    nx = (xx - lado / 2) / (lado / 2); ny = (yy - lado / 2) / (lado / 2)
    ca, sa = math.cos(-ANG), math.sin(-ANG)
    xs = CX + (nx * ca - ny * sa) * E0
    ys = CY + (nx * sa + ny * ca) * E1
    if src.ndim == 2:
        return lado, map_coordinates(src, [ys, xs], order=1, mode='nearest')
    canales = [map_coordinates(src[..., i], [ys, xs], order=1, mode='nearest') for i in range(src.shape[2])]
    return lado, np.dstack(canales)

def main():
    src = np.asarray(Image.open(REF).convert('RGB'), np.float32) / 255.0
    mar = mascara_brazo()
    # La mascara a mano se queda corta: el brazo tiene brillos que salen de la
    # linea. Se le suma todo lo que este bastante mas claro que su entorno.
    lum = src.mean(axis=2)
    # Solo se busca brillo cerca del brazo: si no, el mueble entero entra.
    roi = np.clip(gaussian_filter(mar, 26.0) * 6.0, 0, 1)
    fondo = gaussian_filter(lum * (1 - roi), 30.0) / np.maximum(gaussian_filter(1 - roi, 30.0), 1e-3)
    brillante = np.clip((lum - fondo - 0.05) / 0.03, 0, 1) * roi
    brillante = gaussian_filter(brillante, 2.5)
    mar = np.clip(mar + brillante * 1.4, 0, 1)
    mar = np.clip(gaussian_filter(mar, 2.0) * 1.8, 0, 1)

    # ---------- Disco: rectificado, sin el cabezal, y sin el borde del aro.
    radio = max(E0, E1)
    lado, rgb = a_circulo(src, radio, 2)
    _, mal = a_circulo(mar, radio, 2)
    # Lo que tapa el cabezal se rellena con el mismo anillo girado 180 grados:
    # los surcos son simetricos, asi que el parche no se nota.
    girado = np.roll(np.roll(rgb, lado // 2, axis=0), lado // 2, axis=1)
    tapado = gaussian_filter(mal, 2.0)[..., None]
    rgb = rgb * (1 - tapado) + girado * tapado
    yy, xx = np.mgrid[0:lado, 0:lado].astype(np.float32)
    r = np.sqrt((xx - lado / 2) ** 2 + (yy - lado / 2) ** 2) / (lado / 2)
    alfa = np.clip((0.902 - r) / 0.004, 0, 1)
    disco = np.dstack([np.clip(rgb, 0, 1), alfa])
    Image.fromarray((disco * 255).astype(np.uint8), 'RGBA').save(OUT + '/disco.png')

    # ---------- Brazo: se corta con la mascara, con el borde suavizado.
    alfa_b = gaussian_filter(mar, 1.1)
    alfa_b = np.clip(alfa_b * 1.35, 0, 1)
    brazo = np.dstack([src, alfa_b])
    Image.fromarray((brazo * 255).astype(np.uint8), 'RGBA').save(OUT + '/brazo.png')

    # ---------- Base: sin disco y sin brazo.
    base = src.copy()
    # 1) Donde va el disco: el plato, que se ve en el aro de la foto.
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    ca, sa = math.cos(ANG), math.sin(ANG)
    ex = (xx - CX) * ca + (yy - CY) * sa
    ey = -(xx - CX) * sa + (yy - CY) * ca
    rn = np.sqrt((ex / E0) ** 2 + (ey / E1) ** 2)
    dentro = np.clip((0.906 - rn) / 0.006, 0, 1)
    # El plato: metal oscuro con el brillo radial que se ve en el aro.
    ang_p = np.arctan2(ey / E1, ex / E0)
    # El color del aro, muestreado por angulo, estirado hacia el centro: asi el
    # plato que asoma bajo el disco es el de la foto y no un plano inventado.
    ang_n = (ang_p + math.pi) / (2 * math.pi) * 360
    idx = np.clip(ang_n.astype(np.int32) % 360, 0, 359)
    muestras = []
    for k in range(360):
        a_r = math.radians(k - 180)
        rr = 0.975
        px = CX + math.cos(a_r) * rr * E0
        py = CY + math.sin(a_r) * rr * E1
        muestras.append(src[int(np.clip(py, 0, H-1)), int(np.clip(px, 0, W-1))])
    muestras = np.array(muestras, np.float32)
    plato = muestras[idx]
    plato = gaussian_filter(plato, (6, 6, 0)) * 0.92
    # Un poco del grano del metal de la foto, para que no sea un plano.
    grano = gaussian_filter(np.random.default_rng(9).normal(0, 1, (H, W)).astype(np.float32), 0.8)
    plato = plato * (1 + grano[..., None] * 0.06)
    base = base * (1 - dentro[..., None]) + plato * dentro[..., None]

    # 2) Donde va el brazo: se rellena difundiendo el mueble de alrededor.
    #    Es un parche chico, y el mueble es parejo, asi que no se nota.
    tapa = np.clip(gaussian_filter(mar, 2.2) * 1.6, 0, 1)[..., None]
    # El fondo se estima solo con los pixeles que NO son brazo: asi el cromo no
    # se cuela en el relleno.
    w = 1 - tapa
    num = np.dstack([gaussian_filter(src[..., i] * w[..., 0], 34.0) for i in range(3)])
    den = gaussian_filter(w[..., 0], 34.0)[..., None]
    relleno = num / np.maximum(den, 1e-3)
    # Se le devuelve el grano, que la difusion se lo come.
    ruido = gaussian_filter(np.random.default_rng(13).normal(0, 1, (H, W)).astype(np.float32), 0.7)
    relleno = relleno * (1 + (ruido * tapa[..., 0] * 0.10)[..., None])
    base = base * (1 - tapa) + relleno * tapa
    Image.fromarray((np.clip(base, 0, 1) * 255).astype(np.uint8), 'RGB').save(OUT + '/base.png')
    print('listo: disco, brazo, base')

if __name__ == '__main__':
    main()
