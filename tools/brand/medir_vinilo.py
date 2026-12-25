"""Borde del vinilo con umbral adaptativo: el nivel oscuro y el claro se
estiman en cada rayo, asi el reflejo no corre el borde."""
import json, math
import numpy as np
from PIL import Image
from scipy.ndimage import gaussian_filter
from scipy.optimize import least_squares

REF = '/downloads/1000144102-59ef2245-28273dde.jpg'
OUT = '/workspace/tex/refcapas'
src = np.asarray(Image.open(REF).convert('RGB'), np.float32) / 255.0
lum = src.mean(axis=2)
H, W = lum.shape
sub = lum[300:520, 280:480]
iy, ix = np.unravel_index(np.argmax(gaussian_filter(sub, 1.0)), sub.shape)
PIN = np.array([280.0 + ix, 300.0 + iy], np.float64)

R0, R1 = 150.0, 330.0
rs = np.arange(R0, R1, 0.1)

def perfil(ang):
    xs = PIN[0] + math.cos(ang) * rs
    ys = PIN[1] + math.sin(ang) * rs
    ok = (xs > 2) & (xs < W - 3) & (ys > 2) & (ys < H - 3)
    v = np.full(len(rs), np.nan, np.float32)
    v[ok] = lum[ys[ok].astype(int), xs[ok].astype(int)]
    if np.isnan(v).any(): return None, None
    return rs, gaussian_filter(v, 2.0)

pts = []
for i in range(0, 360):
    if 96 <= i <= 136: continue
    ang = math.radians(i)
    r, v = perfil(ang)
    if r is None: continue
    oscuro = np.median(v[(r > 160) & (r < 210)])
    claro = np.median(v[(r > 285) & (r < 305)])
    if claro - oscuro < 0.10: continue
    umbral = (oscuro + claro) / 2
    idx = np.nonzero((v[:-1] < umbral) & (v[1:] >= umbral))[0]
    if len(idx) == 0: continue
    k = idx[0]
    t = (umbral - v[k]) / max(v[k+1] - v[k], 1e-6)
    rr = r[k] + t * (r[k+1] - r[k])
    pts.append((PIN[0] + math.cos(ang) * rr, PIN[1] + math.sin(ang) * rr))
pts = np.array(pts, np.float64)
print('puntos', len(pts))

def radio_modelo(theta, a, b, phi):
    t = theta - phi
    return a * b / np.sqrt((b * np.cos(t)) ** 2 + (a * np.sin(t)) ** 2)

def resid(p, P):
    cx, cy, a, b, phi = p
    dx = P[:, 0] - cx; dy = P[:, 1] - cy
    return np.hypot(dx, dy) - radio_modelo(np.arctan2(dy, dx), a, b, phi)

sol = least_squares(resid, [PIN[0], PIN[1], 258.0, 250.0, 0.0], args=(pts,),
                    loss='soft_l1', f_scale=1.5,
                    bounds=([PIN[0]-20, PIN[1]-20, 210, 210, -math.pi],
                            [PIN[0]+20, PIN[1]+20, 300, 300, math.pi]))
p = sol.x; r = resid(p, pts)
cx, cy, a, b, phi = p
res = {
  'pin': PIN.tolist(),
  'centro': [float(cx), float(cy)],
  'semiejes': [float(a), float(b)],
  'giro_grados': float(math.degrees(phi)),
  'residuo_medio_px': float(np.abs(r).mean()),
  'residuo_p95_px': float(np.percentile(np.abs(r), 95)),
  'residuo_max_px': float(np.abs(r).max()),
  'aplastamiento': float(min(a, b) / max(a, b)),
  'centro_menos_pin_px': [float(cx - PIN[0]), float(cy - PIN[1])],
  'puntos': int(len(pts)),
}
json.dump(res, open(OUT + '/medida.json', 'w'), indent=1)
for k, v in res.items():
    print(k, np.round(v, 3) if isinstance(v, (list, float)) else v)
