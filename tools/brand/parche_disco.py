"""Saca del disco el fantasma del brazo, detectandolo por brillo contra su anillo."""
import math
import numpy as np
from PIL import Image
from scipy.ndimage import gaussian_filter, binary_dilation, map_coordinates

OUT = '/workspace/tex/refcapas'
disco = np.asarray(Image.open(OUT + '/disco.png').convert('RGBA'), np.float32) / 255.0
LADO = disco.shape[0]
c = LADO / 2
yy, xx = np.mgrid[0:LADO, 0:LADO].astype(np.float32)
r = np.sqrt((xx - c) ** 2 + (yy - c) ** 2) / c
lum = disco[..., :3].mean(axis=2)
bandas = np.clip((r * 240).astype(int), 0, 239)
med = np.zeros(240, np.float32)
for k in range(240):
    sel = bandas == k
    if sel.sum() > 20:
        med[k] = np.median(lum[sel])
resid = lum - med[bandas]
import json
from scipy.ndimage import map_coordinates
mm = json.load(open(OUT + '/medida.json'))
PIN = np.array(mm['pin'], np.float64)
A, B = mm['semiejes']
brazo = np.asarray(Image.open(OUT + '/brazo.png').convert('RGBA'), np.float32) / 255.0
yy2, xx2 = np.mgrid[0:LADO, 0:LADO].astype(np.float32)
nx = (xx2 - LADO / 2) / (LADO / 2)
ny = (yy2 - LADO / 2) / (LADO / 2)
ca, sa = math.cos(math.radians(mm['giro_grados'])), math.sin(math.radians(mm['giro_grados']))
xs = PIN[0] + (nx * ca - ny * sa) * A
ys = PIN[1] + (nx * sa + ny * ca) * B
mano = np.clip(map_coordinates(brazo[..., 3], [ys, xs], order=1, mode='nearest'), 0, 1)
zona = binary_dilation(mano > 0.10, iterations=62)
zona = zona & (r > 0.34) & (r < 1.001)
zona = zona | (binary_dilation(mano > 0.10, iterations=78) & (resid > 0.055) & (r > 0.34))
print('px detectados', int(zona.sum()))
tapa = gaussian_filter(zona.astype(np.float32), 9.0)
rr = r * c
th = np.arctan2(yy - c, xx - c) + math.pi
sx = c + rr * np.cos(th)
sy = c + rr * np.sin(th)
fuente = np.dstack([map_coordinates(disco[..., i], [sy, sx], order=1, mode='nearest')
                    for i in range(3)])
rgb = disco[..., :3] * (1 - tapa[..., None]) + fuente * tapa[..., None]
out = np.dstack([np.clip(rgb, 0, 1), disco[..., 3]])
Image.fromarray((out * 255).astype(np.uint8), 'RGBA').save(OUT + '/disco.png')
print('tapado %d px' % int((tapa > 0.5).sum()))
