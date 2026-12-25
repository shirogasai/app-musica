"""Prepara las capas del tocadiscos para la app: recortadas al marco que se ve
en el reproductor y en el tamano que se dibuja, no la foto entera."""
import json, os
from PIL import Image

OUT = '/workspace/tex/refcapas'
DEST = '/workspace/app-musica/app/src/main/assets/turntable'
MARCO = (0, 96, 756, 700)
LADO_DISCO = 512

def recorta(nombre, destino, calidad=88):
    im = Image.open(OUT + '/' + nombre + '.png').crop(MARCO)
    im.save(destino, 'WEBP', quality=calidad, method=6)
    return im.size, os.path.getsize(destino)

for capa in ('base', 'brazo', 'sombra'):
    tam, peso = recorta(capa, DEST + '/' + capa + '.webp')
    print(capa, tam, round(peso/1024, 1), 'KB')

for capa in ('disco', 'luz'):
    im = Image.open(OUT + '/' + capa + '.png').resize((LADO_DISCO, LADO_DISCO), Image.LANCZOS)
    im.save(DEST + '/' + capa + '.webp', 'WEBP', quality=88, method=6)
    print(capa, LADO_DISCO, round(os.path.getsize(DEST + '/' + capa + '.webp')/1024, 1), 'KB')

m = json.load(open(OUT + '/medida.json'))
pin = m['pin']; a, b = m['semiejes']
print('marco', MARCO, 'aspecto', round((MARCO[2]-MARCO[0])/(MARCO[3]-MARCO[1]), 4))
print('pin en marco', [pin[0]-MARCO[0], pin[1]-MARCO[1]], 'radio', round((a+b)/2, 2))
print('pivote en marco', [588.0-MARCO[0], 917.0-MARCO[1]])
