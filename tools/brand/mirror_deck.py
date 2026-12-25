"""El mismo dibujo que hace el composable, calculado fuera del telefono."""
import math
from PIL import Image
import numpy as np

DEST = '/workspace/app-musica/app/src/main/assets/turntable'
MARCO_W, MARCO_H = 756.0, 604.0
PIN = (381.0, 313.0)
R = 260.7
PIVOTE = (588.0, 821.0)
REPOSO = 15.0

base = Image.open(DEST + '/base.webp').convert('RGB')
disco = Image.open(DEST + '/disco.webp').convert('RGBA')
luz = Image.open(DEST + '/luz.webp').convert('RGBA')
brazo = Image.open(DEST + '/brazo.webp').convert('RGBA')
sombra = Image.open(DEST + '/sombra.webp').convert('RGBA')

def gira_sobre(im, grados, pivote_en_marco, escala):
    w = int(round(MARCO_W * escala)); h = int(round(MARCO_H * escala))
    capa = im.resize((w, h), Image.LANCZOS)
    px, py = pivote_en_marco[0] * escala, pivote_en_marco[1] * escala
    dx, dy = w / 2 - px, h / 2 - py
    movida = Image.new('RGBA', (w, h), (0, 0, 0, 0))
    movida.paste(capa, (int(round(dx)), int(round(dy))))
    girada = movida.rotate(-grados, resample=Image.BICUBIC, center=(w / 2, h / 2))
    final = Image.new('RGBA', (w, h), (0, 0, 0, 0))
    final.paste(girada, (int(round(-dx)), int(round(-dy))))
    return final

def cuadro(giro, brazo_alfa=1.0, ancho=1080):
    escala = ancho / MARCO_W
    w = int(round(MARCO_W * escala)); h = int(round(MARCO_H * escala))
    out = base.resize((w, h), Image.LANCZOS).convert('RGBA')
    cx, cy = PIN[0] * escala, PIN[1] * escala
    r = R * escala
    lado = int(round(r * 2))
    d = disco.resize((lado, lado), Image.LANCZOS).rotate(-giro, resample=Image.BICUBIC)
    capa = Image.new('RGBA', (w, h), (0, 0, 0, 0))
    capa.paste(d, (int(round(cx - r)), int(round(cy - r))))
    out = Image.alpha_composite(out, capa)
    l = luz.resize((lado, lado), Image.LANCZOS)
    lc = Image.new('RGBA', (w, h), (0, 0, 0, 0))
    lc.paste(l, (int(round(cx - r)), int(round(cy - r))))
    o = np.asarray(out, np.float32) / 255.0
    m = np.asarray(lc, np.float32) / 255.0
    a = m[..., 3:4]
    o = np.dstack([o[..., i:i+1] * (1 - a + m[..., i:i+1] * a) for i in range(3)] + [o[..., 3:4]])
    out = Image.fromarray((np.clip(o, 0, 1) * 255).astype(np.uint8), 'RGBA')
    if brazo_alfa > 0:
        for capa_br in (sombra, brazo):
            im = capa_br.resize((w, h), Image.LANCZOS)
            if brazo_alfa < 1:
                a = np.asarray(im, np.float32).copy()
                a[..., 3] *= brazo_alfa
                im = Image.fromarray(a.astype(np.uint8), 'RGBA')
            out = Image.alpha_composite(out, im)
    return out.convert('RGB')

if __name__ == '__main__':
    a = cuadro(0, 0.0)
    b = cuadro(137, 1.0)
    c = cuadro(263, 0.55)
    for n, im in (('1-apagado', a), ('2-sonando', b), ('3-frenando', c)):
        im.save('/workspace/tex/refcapas/deck-' + n + '.png')
    tira = Image.new('RGB', (a.width, a.height * 3 + 24), (18, 18, 20))
    for i, im in enumerate((a, b, c)):
        tira.paste(im, (0, i * (a.height + 12)))
    tira.resize((tira.width // 2, tira.height // 2), Image.LANCZOS).save('/workspace/tex/refcapas/deck-tira.png')
    print('listo', a.size)
