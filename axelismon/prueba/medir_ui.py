"""Mide (sin copiar dibujos) dónde están las casillas y las zonas de las pantallas de Minecraft 1.21.1, para redibujarlas a mano."""
import sys, zipfile, io
from PIL import Image
z = zipfile.ZipFile(sys.argv[1])
FONDOS = ['inventory', 'generic_54', 'shulker_box', 'furnace', 'blast_furnace', 'smoker', 'crafting_table', 'dispenser', 'hopper', 'anvil']
def cat(p):
    r, g, b, a = p
    if a == 0: return '.'
    if (r, g, b) == (198, 198, 198): return 'p'
    if (r, g, b) == (255, 255, 255): return 'w'
    if (r, g, b) == (85, 85, 85): return 'd'
    if (r, g, b) == (55, 55, 55): return 'k'
    if (r, g, b) == (139, 139, 139): return 's'
    if (r, g, b) == (0, 0, 0): return 'n'
    return '?'
for n in FONDOS:
    ruta = 'assets/minecraft/textures/gui/container/%s.png' % n
    try:
        im = Image.open(io.BytesIO(z.read(ruta))).convert('RGBA')
    except KeyError:
        print('FALTA', ruta); continue
    # tamaño útil
    bb = im.getbbox()
    print('=== %s %s útil=%s' % (n, im.size, bb))
    w, h = bb[2], bb[3]
    otros = {}
    for y in range(h):
        fila = ''.join(cat(im.getpixel((x, y))) for x in range(w))
        print('%3d %s' % (y, fila))
        for x in range(w):
            p = im.getpixel((x, y))
            if cat(p) == '?':
                otros[p[:3]] = otros.get(p[:3], 0) + 1
    print('colores otros:', sorted(otros.items(), key=lambda kv: -kv[1])[:12])
# sprites de contenedores que dibuja el código
print('=== sprites')
for i in z.infolist():
    if i.filename.startswith('assets/minecraft/textures/gui/sprites/container/') and i.filename.endswith('.png'):
        im = Image.open(io.BytesIO(z.read(i.filename)))
        print(i.filename.split('sprites/')[1], im.size)
