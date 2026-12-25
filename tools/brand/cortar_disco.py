"""Capas del disco centradas en el PIN, y la luz separada del vinilo.

El vinilo gira: sus surcos son simetricos, asi que el reflejo de una luz fija
no puede girar con el. Se separa la parte angular (la luz) de la parte radial
(los surcos): lo que gira son los surcos; la luz queda fija encima.
"""
import json, math
import numpy as np
from PIL import Image
from scipy.ndimage import gaussian_filter, map_coordinates

REF = '/downloads/1000144102-59ef2245-28273dde.jpg'
OUT = '/workspace/tex/refcapas'
m = json.load(open(OUT + '/medida.json'))
PIN = np.array(m['pin'], np.float64)
A, B = m['semiejes']; PHI = math.radians(m['giro_grados'])
R = (A + B) / 2.0

src = np.asarray(Image.open(REF).convert('RGB'), np.float32) / 255.0
H, W = src.shape[:2]

LADO = 1100
esc = LADO / (2 * R)
yy, xx = np.mgrid[0:LADO, 0:LADO].astype(np.float32)
nx = (xx - LADO / 2) / (LADO / 2)
ny = (yy - LADO / 2) / (LADO / 2)
ca, sa = math.cos(PHI), math.sin(PHI)
xs = PIN[0] + (nx * ca - ny * sa) * A
ys = PIN[1] + (nx * sa + ny * ca) * B
rgb = np.dstack([map_coordinates(src[..., i], [ys, xs], order=1, mode='nearest') for i in range(3)])
r = np.sqrt(nx ** 2 + ny ** 2)

# --- Separacion de la luz: perfil angular del vinilo (sin la etiqueta).
radio_etiqueta = 0.335
ang = np.arctan2(ny, nx)
vinilo = (r > radio_etiqueta + 0.02) & (r < 0.96)
nb = 180
bins = ((ang + math.pi) / (2 * math.pi) * nb).astype(np.int32) % nb
lum = rgb.mean(axis=2)
perfil = np.zeros(nb, np.float32)
for k in range(nb):
    sel = vinilo & (bins == k)
    perfil[k] = np.median(lum[sel]) if sel.sum() > 50 else np.nan
# Se rellena lo que falte y se suaviza: la luz es de baja frecuencia.
ok = ~np.isnan(perfil)
perfil = np.interp(np.arange(nb), np.arange(nb)[ok], perfil[ok], period=nb)
perfil = gaussian_filter(perfil, 6, mode='wrap')
luz = perfil / perfil.mean()
factor = luz[bins]
# Los surcos: se divide por la luz. La etiqueta no se toca.
surcos = rgb / np.maximum(factor, 0.2)[..., None]
surcos = np.where((r < radio_etiqueta + 0.02)[..., None], rgb, surcos)

alfa = np.clip((0.985 - r) / 0.006, 0, 1)
out = np.dstack([np.clip(surcos, 0, 1), alfa])
Image.fromarray((out * 255).astype(np.uint8), 'RGBA').save(OUT + '/disco.png')

# --- La luz, como capa aparte que NO gira: un degradado radial por angulo.
luz_img = np.repeat(luz[None, :], LADO, axis=0)[np.arange(LADO)[:, None], bins]
luz_rgb = np.dstack([luz_img, luz_img, luz_img, np.full_like(luz_img, 1.0)])
# La luz va SOLO sobre el anillo de vinilo: ni sobre la etiqueta ni sobre el
# pin. Si se aplica ahi, la division deja estrías radiales, y con una portada
# encima esas estrías cortarian la imagen.
dentro_vinilo = np.clip((r - (radio_etiqueta + 0.035)) / 0.02, 0, 1)
luz_rgb[..., 3] = dentro_vinilo * np.clip((0.99 - r) / 0.01, 0, 1)
Image.fromarray((np.clip(luz_rgb, 0, 1) * 255).astype(np.uint8), 'RGBA').save(OUT + '/luz.png')
print('disco y luz listos; aplastamiento %.3f  R %.1f' % (min(A, B) / max(A, B), R))
