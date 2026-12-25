import json, math
import numpy as np
from PIL import Image
from scipy.ndimage import map_coordinates

OUT = '/workspace/tex/refcapas'
REF = '/downloads/1000144102-59ef2245-28273dde.jpg'
aj = json.load(open(OUT + '/ajuste.json'))
CX, CY = aj['centro']; E0, E1 = aj['ejes']; ANG = math.radians(aj['ang'])
base = Image.open(OUT + '/base.png').convert('RGB')
brazo = Image.open(OUT + '/brazo.png').convert('RGBA')
disco = Image.open(OUT + '/disco.png').convert('RGBA')
W, H = base.size

def coloca(disco_rgba, angulo):
    """Pone el disco rectificado en su elipse de la foto, girado angulo."""
    girado = disco_rgba.rotate(angulo, resample=Image.BICUBIC, expand=False)
    a = np.asarray(girado, np.float32) / 255.0
    lado = a.shape[0]
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    A = (xx - CX) / E0; B = (yy - CY) / E1
    ca, sa = math.cos(-ANG), math.sin(-ANG)
    nx = A * ca + B * sa
    ny = -A * sa + B * ca
    u = (nx + 1) * lado / 2; v = (ny + 1) * lado / 2
    rgb = np.dstack([map_coordinates(a[..., i], [v, u], order=1, mode='nearest') for i in range(3)])
    alfa = map_coordinates(a[..., 3], [v, u], order=1, mode='nearest')
    return rgb, np.clip(alfa, 0, 1)

def cuadro(angulo):
    rgb, alfa = coloca(disco, angulo)
    b = np.asarray(base, np.float32) / 255.0
    out = b * (1 - alfa[..., None]) + rgb * alfa[..., None]
    img = Image.fromarray((np.clip(out, 0, 1) * 255).astype(np.uint8), 'RGB').convert('RGBA')
    img.alpha_composite(brazo)
    return img.convert('RGB')

if __name__ == '__main__':
    q = cuadro(0)
    q.save(OUT + '/compuesto.png')
    frames = [cuadro(a).resize((378, 672), Image.LANCZOS) for a in range(0, 360, 30)]
    frames[0].save(OUT + '/girando.gif', save_all=True, append_images=frames[1:], duration=90, loop=0)
    # Una tira de tres cuadros para verlo quieto.
    tira = Image.new('RGB', (378 * 3 + 40, 672 + 20), (12, 12, 14))
    for i, ang in enumerate((0, 15, 30)):
        tira.paste(cuadro(ang).resize((378, 672), Image.LANCZOS), (10 + i * 388, 10))
    tira.save(OUT + '/tira.png')
    print('ok')
