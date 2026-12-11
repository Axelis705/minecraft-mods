#!/usr/bin/env python3
"""Recursos de "Aldeanos con vida": la corona de flores (modelo 3D para la cabeza + ícono), idiomas, receta e ícono del mod.
Uso: python3 aldeanos_vivos/herramientas/recursos.py"""
import json
import math
import os

from PIL import Image, ImageDraw

AQUI = os.path.dirname(os.path.abspath(__file__))
R = os.path.join(AQUI, '..', 'src', 'main', 'resources')
A = os.path.join(R, 'assets', 'aldeanos_vivos')
D = os.path.join(R, 'data', 'aldeanos_vivos')
M = 'aldeanos_vivos'


def c(h, a=255):
    h = h.lstrip('#')
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def escribir(ruta, obj):
    os.makedirs(os.path.dirname(ruta), exist_ok=True)
    with open(ruta, 'w', encoding='utf-8') as f:
        json.dump(obj, f, ensure_ascii=False, indent=2)


def guardar(im, *partes):
    ruta = os.path.join(A, 'textures', *partes)
    os.makedirs(os.path.dirname(ruta), exist_ok=True)
    im.save(ruta)


# --------------------------------------------------------------------------------------------- corona: textura del modelo 3D
FLORES = {  # pétalos, sombra, centro
    'roja': ('e53935', 'b71c1c', 'fdd835'),
    'amarilla': ('ffd54f', 'f9a825', 'fb8c00'),
    'azul': ('5c8ee6', '3949ab', 'e8eaf6'),
    'blanca': ('fafafa', 'cfd8dc', 'fbc02d'),
    'rosa': ('f48fb1', 'd81b60', 'fff59d'),
    'morada': ('ba68c8', '7b1fa2', 'f8bbd0'),
}
ORDEN = list(FLORES)


def textura_corona():
    """16x16. Arriba (filas 0-3): la enredadera trenzada. Filas 4-11: seis flores de 4x4 (pétalos con su centro). Filas 12-15: hoja y
    los colores lisos de los costados de cada flor."""
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    px = im.load()
    verde, oscuro, claro = c('5aa84a'), c('2f6e2b'), c('9ccc65')
    for x in range(16):
        for y in range(4):
            px[x, y] = verde
        # la trenza: una diagonal oscura y un brillo, repetidos
        px[x, (x // 2) % 4] = oscuro
        px[x, (x // 2 + 2) % 4] = claro if x % 2 == 0 else verde
    for i, n in enumerate(ORDEN):
        pet, som, cen = FLORES[n]
        ox, oy = (i % 4) * 4, 4 + (i // 4) * 4
        dibujo = ['.PP.', 'PCCP', 'PCSP', '.PS.'] if n != 'azul' else ['P.P.', '.CP.', 'PCCP', '.P.S']
        for y, fila in enumerate(dibujo):
            for x, ch in enumerate(fila):
                if ch == 'P':
                    px[ox + x, oy + y] = c(pet)
                elif ch == 'S':
                    px[ox + x, oy + y] = c(som)
                elif ch == 'C':
                    px[ox + x, oy + y] = c(cen)
                else:
                    px[ox + x, oy + y] = c(som)
    # hoja (filas 12-15, columnas 0-3)
    for y, fila in enumerate(['.LL.', 'LLDL', 'LDLL', '.L..']):
        for x, ch in enumerate(fila):
            if ch == 'L':
                px[x, 12 + y] = c('66bb6a')
            elif ch == 'D':
                px[x, 12 + y] = c('2e7d32')
    # colores lisos (costados): 2x2 por flor en las columnas 4-15
    for i, n in enumerate(ORDEN):
        ox, oy = 4 + (i % 6) * 2, 12
        for x in range(2):
            for y in range(4):
                px[ox + x, oy + y] = c(FLORES[n][0] if y < 2 else FLORES[n][1])
    guardar(im, 'item', 'corona_flores_modelo.png')


def uv_flor(i):
    ox, oy = (i % 4) * 4, 4 + (i // 4) * 4
    return [ox, oy, ox + 4, oy + 4]


def uv_lado(i):
    ox = 4 + (i % 6) * 2
    return [ox, 12, ox + 2, 16]


def modelo_corona():
    """La corona en la cabeza: un aro de enredadera alrededor de la frente con flores de colores que salen hacia afuera y unas hojas.
    (Las coordenadas son las de un bloque; en la cabeza, la cabeza ocupa más o menos de 1.6 a 14.4.)"""
    t = "#t"
    todas = ("north", "south", "east", "west", "up", "down")
    el = []
    y0, y1 = 12.2, 14.4
    aro = "[0, 0, 16, 4]"
    # el aro: cuatro barras
    for (a, b) in (([0.9, y0, 0.9], [15.1, y1, 1.7]), ([0.9, y0, 14.3], [15.1, y1, 15.1]), ([0.9, y0, 1.7], [1.7, y1, 14.3]),
                   ([14.3, y0, 1.7], [15.1, y1, 14.3])):
        el.append({"from": a, "to": b, "faces": {f: {"texture": t, "uv": [0, 0, 16, 4]} for f in todas}})
    # flores alrededor (sobresalen del aro); de frente al norte, al sur, al este y al oeste
    k = 0

    def flor(cx, cz, cara, tam=2.4, alto=13.3):
        nonlocal k
        i = k % len(ORDEN)
        k += 1
        h = tam / 2
        fondo = 0.9
        if cara == 'north':
            a, b = [cx - h, alto - h, 0.9 - fondo], [cx + h, alto + h, 0.9]
        elif cara == 'south':
            a, b = [cx - h, alto - h, 15.1], [cx + h, alto + h, 15.1 + fondo]
        elif cara == 'west':
            a, b = [0.9 - fondo, alto - h, cz - h], [0.9, alto + h, cz + h]
        else:
            a, b = [15.1, alto - h, cz - h], [15.1 + fondo, alto + h, cz + h]
        caras = {f: {"texture": t, "uv": uv_lado(i)} for f in todas}
        caras[cara] = {"texture": t, "uv": uv_flor(i)}
        caras['up'] = {"texture": t, "uv": uv_flor(i)}
        el.append({"from": [round(v, 2) for v in a], "to": [round(v, 2) for v in b], "faces": caras})

    for x in (3.2, 7.4, 11.6):
        flor(x, 0, 'south')
    for z in (4.4, 8.0, 11.6):
        flor(0, z, 'west')
        flor(0, z - 0.6, 'east')
    # enfrente: un ramito de tres flores grandes (sin encimarse) y dos chiquitas en las esquinas
    for (x, tam, alto) in ((3.6, 2.8, 13.9), (6.8, 3.2, 14.5), (10.0, 2.8, 13.9)):
        flor(x, 0, 'north', tam, alto)
    for x in (1.9, 13.0):
        flor(x, 0, 'north', 2.0, 13.2)
    # hojitas (planas, inclinadas) entre las flores de enfrente
    for (x, rot) in ((4.9, 30), (8.5, -30)):
        el.append({"from": [x, 12.6, -1.4], "to": [x + 2.2, 12.6, 0.2], "rotation": {"angle": rot / 4 * 3 if abs(rot) > 22.5 else rot, "axis": "z", "origin": [x + 1.1, 12.6, -0.6]},
                   "faces": {"up": {"texture": t, "uv": [0, 12, 4, 16]}, "down": {"texture": t, "uv": [0, 12, 4, 16]}}})
    return {
        "textures": {"t": f"{M}:item/corona_flores_modelo", "particle": f"{M}:item/corona_flores"},
        "elements": el,
        "display": {
            "head": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
            "gui": {"rotation": [30, 45, 0], "translation": [0, -9, 0], "scale": [0.9, 0.9, 0.9]},
            "ground": {"rotation": [0, 0, 0], "translation": [0, -8, 0], "scale": [0.5, 0.5, 0.5]},
            "fixed": {"rotation": [-90, 0, 0], "translation": [0, 0, -6], "scale": [0.8, 0.8, 0.8]},
            "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, -2, -3], "scale": [0.45, 0.45, 0.45]},
            "thirdperson_lefthand": {"rotation": [75, 45, 0], "translation": [0, -2, -3], "scale": [0.45, 0.45, 0.45]},
            "firstperson_righthand": {"rotation": [10, -20, 0], "translation": [1, -6, 0], "scale": [0.5, 0.5, 0.5]},
            "firstperson_lefthand": {"rotation": [10, -20, 0], "translation": [1, -6, 0], "scale": [0.5, 0.5, 0.5]},
        },
    }


def icono_corona():
    """El ícono del inventario (16x16): la corona vista un poco desde arriba, con sus flores (atrás chiquitas, adelante grandes)."""
    import math
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    px = im.load()
    verde, oscuro, claro = c('5aa84a'), c('2f6e2b'), c('9ccc65')
    for k in range(720):
        a = k / 720 * math.tau
        for (rx, ry, col) in ((6.6, 3.9, None), (6.0, 3.3, None)):
            x, y = 7.5 + math.cos(a) * rx, 8.6 + math.sin(a) * ry
            adelante = math.sin(a) > 0
            if not adelante and rx < 6.5:
                continue  # atrás el aro es más delgado
            px[int(round(x)), int(round(y))] = (claro if adelante and rx < 6.5 else verde) if adelante else oscuro

    def flor(x, y, n, grande):
        pet, som, cen = (c(v) for v in FLORES[n])
        if grande:
            for (dx, dy) in ((0, -1), (-1, 0), (1, 0), (0, 1)):
                px[x + dx, y + dy] = pet
            px[x + 1, y + 1] = som
            px[x, y] = cen
        else:
            px[x, y] = pet
            px[x + 1, y] = pet
            px[x, y + 1] = som
    flor(4, 5, 'morada', False)
    flor(7, 4, 'amarilla', False)
    flor(10, 5, 'roja', False)
    flor(2, 9, 'azul', True)
    flor(5, 12, 'roja', True)
    flor(8, 13, 'blanca', True)
    flor(11, 12, 'amarilla', True)
    flor(13, 9, 'rosa', True)
    for (x, y) in ((3, 11), (7, 11), (10, 14), (12, 10)):
        px[x, y] = c('66bb6a')
    guardar(im, 'item', 'corona_flores.png')


def modelos():
    B = os.path.join(A, 'models', 'item')
    escribir(os.path.join(B, 'corona_flores_3d.json'), modelo_corona())
    escribir(os.path.join(B, 'corona_flores_icono.json'), {"parent": "minecraft:item/generated", "textures": {"layer0": f"{M}:item/corona_flores"}})
    icono = {"parent": f"{M}:item/corona_flores_icono"}
    # 1.20.1: el mismo objeto con dos modelos (el ícono plano en el inventario, la corona 3D en la cabeza y en la mano)
    escribir(os.path.join(B, 'corona_flores.json'), {
        "loader": "forge:separate_transforms",
        "gui_light": "front",
        "base": {"parent": f"{M}:item/corona_flores_3d"},
        "perspectives": {"gui": icono, "fixed": icono, "ground": icono},
    })
    # 26.x: ese modelo no se copia (su "loader" es de Forge 1.20.1); la definición del objeto elige el ícono o la corona 3D
    viejo = os.path.join(B, 'corona_flores@1.21.4.json')
    if os.path.exists(viejo):
        os.remove(viejo)
    open(os.path.join(B, 'corona_flores.json@1.21.2.quitar'), 'w').close()
    escribir(os.path.join(A, 'items', 'corona_flores.json'), {"model": {
        "type": "minecraft:select", "property": "minecraft:display_context",
        "cases": [{"when": ["gui", "ground", "fixed"], "model": {"type": "minecraft:model", "model": f"{M}:item/corona_flores_icono"}}],
        "fallback": {"type": "minecraft:model", "model": f"{M}:item/corona_flores_3d"}}})


def receta():
    escribir(os.path.join(D, 'recipes', 'corona_flores.json'), {
        "type": "minecraft:crafting_shapeless", "category": "equipment",
        "ingredients": [{"tag": "minecraft:small_flowers"}, {"tag": "minecraft:small_flowers"}, {"tag": "minecraft:small_flowers"},
                        {"tag": "minecraft:small_flowers"}, {"item": "minecraft:vine"}],
        "result": {"item": f"{M}:corona_flores", "count": 1}})


ES = {
    f"itemGroup.{M}": "Aldeanos con vida",
    f"item.{M}.corona_flores": "Corona de flores",
    f"entity.{M}.asiento": "Asiento",
    f"{M}.escondidas.listos": "¡Listos o no, allá voy!",
    f"{M}.escondidas.donde": "¿Dónde están?",
    f"{M}.escondidas.te_encontre": "¡Te encontré!",
    f"{M}.escondidas.me_encontraste": "¡Ay, me encontraste!",
    f"{M}.escondidas.todos": "¡Los encontré a todos!",
    f"{M}.escondidas.aqui_estaba": "¡Aquí estaba!",
    f"{M}.escondidas.no_nos_encontraste": "¡No nos encontraste!",
    f"{M}.escondidas.tu_cuentas": "¡Sí! Tú cuentas hasta diez",
    f"{M}.escondidas.ocupado": "Ahorita no puedo…",
    f"{M}.escondidas.de_noche": "Ya es tarde… ¡mañana jugamos!",
    f"{M}.escondidas.sin_lugar": "Aquí no hay dónde esconderse…",
    f"{M}.escondidas.para_ti": "¡Toma, es para ti!",
    f"{M}.escondidas.cuenta": "Cuenta… %s (¡no espíes!)",
    f"{M}.escondidas.a_buscar": "¡A buscar! Encuéntralos a todos",
    f"{M}.escondidas.marcador": "Encontrados: %s de %s · Quedan %s",
    f"{M}.escondidas.ganaste": "¡Los encontraste a todos!",
    f"{M}.escondidas.perdiste": "Se acabó el tiempo… ¡ganaron los niños!",
    f"{M}.golem.flor": "El golem te regaló una flor ♥",
}
EN = {
    f"itemGroup.{M}": "Living Villagers",
    f"item.{M}.corona_flores": "Flower Crown",
    f"entity.{M}.asiento": "Seat",
    f"{M}.escondidas.listos": "Ready or not, here I come!",
    f"{M}.escondidas.donde": "Where are you?",
    f"{M}.escondidas.te_encontre": "Found you!",
    f"{M}.escondidas.me_encontraste": "Aw, you found me!",
    f"{M}.escondidas.todos": "I found everyone!",
    f"{M}.escondidas.aqui_estaba": "I was right here!",
    f"{M}.escondidas.no_nos_encontraste": "You didn't find us!",
    f"{M}.escondidas.tu_cuentas": "Yes! You count to ten",
    f"{M}.escondidas.ocupado": "Not right now…",
    f"{M}.escondidas.de_noche": "It's late… let's play tomorrow!",
    f"{M}.escondidas.sin_lugar": "There's nowhere to hide here…",
    f"{M}.escondidas.para_ti": "Here, this is for you!",
    f"{M}.escondidas.cuenta": "Counting… %s (no peeking!)",
    f"{M}.escondidas.a_buscar": "Go find them all!",
    f"{M}.escondidas.marcador": "Found: %s of %s · %s left",
    f"{M}.escondidas.ganaste": "You found everyone!",
    f"{M}.escondidas.perdiste": "Time's up… the kids win!",
    f"{M}.golem.flor": "The golem gave you a flower ♥",
}


def idiomas():
    for n, d in (('en_us', EN), ('es_es', ES), ('es_mx', ES), ('es_ar', ES), ('es_cl', ES), ('es_ec', ES), ('es_uy', ES), ('es_ve', ES)):
        escribir(os.path.join(A, 'lang', n + '.json'), d)


def mezcla(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(4))


def dibujo_icono():
    im = Image.new('RGBA', (32, 32))
    px = im.load()
    # cielo del atardecer
    for y in range(32):
        if y <= 13:
            col = mezcla(c('3d3470'), c('d8708a'), y / 13)
        else:
            col = mezcla(c('d8708a'), c('ffb25e'), min(1, (y - 13) / 9))
        for x in range(32):
            px[x, y] = col
    # estrellitas arriba
    for (x, y) in ((3, 2), (9, 4), (17, 1), (28, 3), (23, 6)):
        px[x, y] = c('fff2c8')
    # el sol poniéndose (medio disco) y el mar con su reflejo
    for y in range(14, 23):
        for x in range(16, 32):
            d = math.hypot(x - 24.5, y - 22.5)
            if d <= 6.2:
                px[x, y] = c('fff1a8') if d < 4.2 else c('ffd36b')
    for y in range(23, 32):
        for x in range(0, 32):
            px[x, y] = mezcla(c('3c5f93'), c('2a3f6a'), (y - 23) / 8)
    for (y, x0, x1) in ((24, 20, 29), (26, 21, 28), (28, 22, 27), (30, 23, 26)):
        for x in range(x0, x1):
            px[x, y] = c('ffd36b') if (x + y) % 3 else c('fff1a8')
    # la orilla (barranco) a la izquierda: pasto y tierra
    borde = 13
    for y in range(19, 32):
        for x in range(0, borde + 1):
            if y <= 19:
                px[x, y] = c('6cc24a') if (x % 3) else c('5aa83a')
            elif y == 20:
                px[x, y] = c('4f8f30') if x % 2 else c('6b4a2a')
            else:
                px[x, y] = c('7a5432') if (x * 7 + y * 3) % 5 else c('5f3f24')
    # florecitas en el pasto
    px[2, 18] = c('ff5a5a')
    px[5, 18] = c('ffe066')
    # el aldeano grande sentado en la orilla, de perfil, mirando al sol
    piel, sombra, nariz = c('bd8a68'), c('9c6b4c'), c('8f5a40')
    for y in range(7, 14):
        for x in range(8, 14):
            px[x, y] = piel
    for x in range(8, 14):
        px[x, 7] = c('5a3a26')  # pelo / gorro
    px[8, 8] = c('5a3a26')
    for x in range(10, 14):
        px[x, 9] = c('3e2618')  # la ceja
    px[12, 10] = c('ffffff')
    px[13, 10] = c('2e7d32')  # el ojo verde
    # la narizota de aldeano (sale dos pixeles y baja cuatro)
    for y in range(10, 15):
        px[14, y] = nariz
    for y in range(11, 15):
        px[15, y] = nariz
    px[16, 13] = nariz
    px[16, 14] = nariz
    px[14, 10] = c('a8735a')
    for y in range(12, 14):
        px[8, y] = sombra
    # la túnica (sentado): cuerpo y brazos cruzados
    for y in range(14, 20):
        for x in range(8, 14):
            px[x, y] = c('6b4428') if x > 9 else c('573620')
    for x in range(9, 14):
        px[x, 16] = c('8a5c34')
        px[x, 17] = c('8a5c34')
    # las piernas colgando por fuera de la orilla
    for y in range(19, 24):
        for x in range(13, 16):
            px[x, y] = c('4a3020') if x < 15 else c('3a2418')
    # el niño, sentado a su lado (más chiquito)
    for y in range(13, 18):
        for x in range(3, 7):
            px[x, y] = piel
    for x in range(3, 7):
        px[x, 13] = c('5a3a26')
    px[5, 14] = c('3e2618')
    px[6, 14] = c('3e2618')
    px[6, 15] = c('2e7d32')
    px[7, 15] = nariz
    px[7, 16] = nariz
    for y in range(18, 20):
        for x in range(3, 7):
            px[x, y] = c('3f6fb0')  # el niño trae túnica azul
    # una notita (tararea)
    for (x, y) in ((18, 3), (18, 4), (18, 5), (18, 6), (19, 3), (20, 4), (17, 6), (17, 7), (16, 7)):
        px[x, y] = c('fff2c8')
    return im


def icono_mod():
    """El ícono del mod (32x32 en pixel art, escalado a 128): un aldeano y un niño sentados en la orilla mirando el atardecer."""
    dibujo_icono().resize((128, 128), Image.NEAREST).save(os.path.join(R, 'icon.png'))

if __name__ == '__main__':
    textura_corona()
    icono_corona()
    modelos()
    receta()
    idiomas()
    icono_mod()
    print('listo')
