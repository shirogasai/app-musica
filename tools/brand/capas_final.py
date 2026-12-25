"""Base y brazo, con una mascara que solo contiene brazo.

El problema de antes: la mascara del brazo se armaba con lineas dibujadas a mano
mas todo lo que brillara cerca, y se llevaba un pedazo del aro del plato. Al
girar el brazo, ese pedazo viajaba con el y aparecia duplicado sobre el vinilo.

Aca la mascara sale de comparar la foto con una primera base rellenada: lo que
la foto tiene y la base no, es el brazo. Despues la base se rellena de nuevo,
ahora con esa mascara fina, para que el aro quede entero en la base.
"""
import json, math, os
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from scipy.ndimage import gaussian_filter, binary_dilation

REF = '/downloads/1000144102-59ef2245-28273dde.jpg'
OUT = '/workspace/tex/refcapas'
aj = json.load(open(OUT + '/ajuste.json'))
CX, CY = aj['centro']; E0, E1 = aj['ejes']; ANG = math.radians(aj['ang'])
W, H = Image.open(REF).size

PIVOTE = (588.0, 917.0)
CAPSULA = (300.0, 622.0)
PUA = (262.0, 648.0)
CONTRA = ((648.0, 968.0), (700.0, 1000.0))
DIAL = (566.0, 1014.0)

def mascara_brazo():
    m = Image.new('L', (W, H), 0)
    d = ImageDraw.Draw(m)
    d.line([CAPSULA, PIVOTE], fill=255, width=19)
    d.line([CAPSULA, PUA], fill=255, width=42)
    d.line([PUA, (PUA[0] + 26, PUA[1] - 14)], fill=255, width=30)
    d.ellipse([PIVOTE[0]-66, PIVOTE[1]-66, PIVOTE[0]+66, PIVOTE[1]+66], fill=255)
    d.line([CONTRA[0], CONTRA[1]], fill=255, width=46)
    d.ellipse([CONTRA[1][0]-24, CONTRA[1][1]-24, CONTRA[1][0]+24, CONTRA[1][1]+24], fill=255)
    d.ellipse([DIAL[0]-24, DIAL[1]-24, DIAL[0]+24, DIAL[1]+24], fill=255)
    d.line([(497, 1000), (521, 1032)], fill=255, width=11)
    return np.asarray(m, np.float32) / 255.0

def rellena(src, tapa, plato=True):
    """Devuelve la foto sin el brazo: el hueco se difunde desde alrededor."""
    tapa3 = np.clip(gaussian_filter(tapa, 2.2) * 1.6, 0, 1)[..., None]
    w = 1 - tapa3
    num = np.dstack([gaussian_filter(src[..., i] * w[..., 0], 34.0) for i in range(3)])
    den = gaussian_filter(w[..., 0], 34.0)[..., None]
    relleno = num / np.maximum(den, 1e-3)
    ruido = gaussian_filter(np.random.default_rng(13).normal(0, 1, (H, W)).astype(np.float32), 0.7)
    relleno = relleno * (1 + (ruido * tapa3[..., 0] * 0.10)[..., None])
    out = src.copy()
    out = out * (1 - tapa3) + relleno * tapa3
    return out

def main():
    src = np.asarray(Image.open(REF).convert('RGB'), np.float32) / 255.0
    mano = mascara_brazo()

    # Pasada 1: base con la geometria a mano, bien holgada, solo para comparar.
    base1 = rellena(src, mano)

    # La mascara fina: lo que la foto tiene y esa base no, cerca del brazo.
    cercania = gaussian_filter(mano, 10.0) > 0.01
    dif = np.abs(src - base1).mean(axis=2)
    fina = np.clip((dif - 0.025) / 0.02, 0, 1) * cercania
    fina = binary_dilation(fina > 0.5, iterations=2)
    # Nada de recortar por la banda del aro: si el brazo pasa por encima del aro,
    # el brazo se lleva sus propios pixeles. Lo que no puede entrar es un trozo
    # de aro suelto, y de eso se encarga quedarse solo con la pieza del brazo.
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    ca, sa = math.cos(ANG), math.sin(ANG)
    ex = (xx - CX) * ca + (yy - CY) * sa
    ey = -(xx - CX) * sa + (yy - CY) * ca
    rn = np.sqrt((ex / E0) ** 2 + (ey / E1) ** 2)
    banda = (rn > 0.905) & (rn < 1.015)
    from scipy.ndimage import label as _lbl, binary_dilation as _dil2
    _l, _n = _lbl(fina > 0.5)
    if _n > 1:
        _t = np.bincount(_l.ravel()); _t[0] = 0
        _keep = _t.argmax()
        _arm = _l == _keep
        # se queda la pieza del brazo y lo que este pegado a ella
        for _ in range(3):
            _arm = _dil2(_arm, iterations=3) & (_l > 0)
        fina = _arm.astype(np.float32)
    mar = np.clip(gaussian_filter(fina.astype(np.float32), 1.3) * 1.2, 0, 1)

    # Pasada 2: la base definitiva, con el hueco exacto del brazo.
    base2 = rellena(src, mar)
    # Nota: probe a rellenar el hueco del brazo espejando el lado de enfrente del
    # plato. La banda de puntos sale bien, pero el brazo de enfrente entra en el
    # parche y se ve doble. Queda pendiente; el hueco hoy lo tapa el propio brazo.
    Image.fromarray((np.clip(base2, 0, 1) * 255).astype(np.uint8), 'RGB').save(OUT + '/base.png')

    # Fuera las motas sueltas: solo queda la pieza grande del brazo.
    from scipy.ndimage import label as _label, binary_dilation as _dil
    _lab, _n = _label(mar > 0.25)
    if _n > 1:
        _tam = np.bincount(_lab.ravel())
        _tam[0] = 0
        _grande = _tam.argmax()
        _basura = (_lab > 0) & (_lab != _grande)
        _basura = _dil(_basura, iterations=2)
        mar = np.where(_basura, 0.0, mar)
        print('motas quitadas: %d px' % int(_basura.sum()))
    brazo = np.dstack([src, np.clip(mar, 0, 1)])
    Image.fromarray((brazo * 255).astype(np.uint8), 'RGBA').save(OUT + '/brazo.png')

    # La sombra: la silueta del brazo, corrida y desenfocada.
    alfa = Image.fromarray((mar * 255).astype(np.uint8))
    sombra = alfa.filter(ImageFilter.GaussianBlur(9)).point(lambda v: int(v * 0.55))
    negro = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    negro.putalpha(sombra)
    negro.save(OUT + '/sombra.png')

    # Autocomprobacion: base + brazo tiene que dar la foto otra vez.
    comp = base2 * (1 - np.clip(mar, 0, 1)[..., None]) + src * np.clip(mar, 0, 1)[..., None]
    dif2 = np.abs(comp - src).mean(axis=2)
    print('brazo: %d px  (sobre el aro: %d)' % (int((mar > 0.4).sum()), int(((mar > 0.4) & banda).sum())))
    print('base+brazo contra la foto: px con error >0.06: %d' % int((dif2 > 0.06).sum()))

if __name__ == '__main__':
    main()
