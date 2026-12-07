#!/usr/bin/env python3
"""La campana de la granja: el armazón (modelo de bloque con texturas de Minecraft: base de tablas, dos postes de abeto, travesaño y un
tejadito de dos aguas) y la campana de bronce que cuelga (modelo del Core: huesos yugo, campana y badajo, la mueve CampanaRenderer).

Uso: python3 harvest_crops/herramientas/campana.py"""
import json
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(AQUI, '..', '..', 'axelis_core', 'herramientas'))
sys.path.insert(0, AQUI)
from geo import Creature  # noqa: E402
import materiales as m  # noqa: E402

A = os.path.join(AQUI, '..', 'src', 'main', 'resources', 'assets', 'harvest_crops')
BRONCE, BRONCE_OSC, BRONCE_CLARO = (176, 120, 52), (118, 74, 28), (230, 182, 96)
VERDIN = (96, 150, 120)


def bronce(face, x, y, w, h):
    c = BRONCE
    if face == 'top':
        c = BRONCE_CLARO if (x + y) % 3 else BRONCE
    elif face == 'bottom':
        c = BRONCE_OSC
    else:
        if y == 0:
            c = BRONCE_CLARO
        elif y >= h - 1:
            c = BRONCE_OSC
        elif x == w // 2 and face in ('front', 'right'):
            c = m.mix(BRONCE, BRONCE_CLARO, 0.7)      # el brillo
        if (x * 5 + y * 3) % 17 == 0:
            c = m.mix(c, VERDIN, 0.5)                  # verdín de la intemperie
    return c


def labio(face, x, y, w, h):
    c = bronce(face, x, y, w, h)
    if face in ('front', 'back', 'right', 'left') and y == 0:
        return BRONCE_OSC
    return c


def campana():
    c = Creature('geometry.harvest_crops.campana_granja', 64, 64, seed=11)
    c.bone('yugo', [0, 13.2, 0])
    c.part('yugo', [-2.2, 12.4, -0.9], [4.4, 1.2, 1.8], m.roble)        # yugo de madera
    c.part('yugo', [-0.5, 11.6, -0.5], [1.0, 1.0, 1.0], m.acero)         # argolla
    c.bone('campana', [0, 11.6, 0], 'yugo')
    c.part('campana', [-1.8, 10.8, -1.8], [3.6, 0.9, 3.6], bronce)       # corona
    c.part('campana', [-2.3, 9.2, -2.3], [4.6, 1.6, 4.6], bronce)        # hombro
    c.part('campana', [-2.7, 7.4, -2.7], [5.4, 1.8, 5.4], bronce)        # cuerpo
    c.part('campana', [-3.2, 6.2, -3.2], [6.4, 1.2, 6.4], labio)         # boca abierta
    c.part('campana', [-3.25, 8.0, -3.25], [6.5, 0.5, 6.5], m.liso(BRONCE_OSC))   # franja
    c.bone('badajo', [0, 10.6, 0], 'campana')
    c.part('badajo', [-0.25, 7.0, -0.25], [0.5, 3.6, 0.5], m.acero)
    c.part('badajo', [-0.7, 6.0, -0.7], [1.4, 1.4, 1.4], m.acero)
    c.build(os.path.join(A, 'geo', 'campana_granja.geo.json'), os.path.join(A, 'textures', 'block', 'campana_granja_campana.png'))


def cara(t, uv=None):
    f = {'texture': t}
    if uv:
        f['uv'] = uv
    return f


def elemento(desde, hasta, tex, rot=None, uvs=None):
    caras = {}
    for n in ('north', 'south', 'east', 'west', 'up', 'down'):
        caras[n] = cara(tex[n] if isinstance(tex, dict) else tex)
    e = {'from': desde, 'to': hasta, 'faces': caras}
    if rot:
        e['rotation'] = rot
    return e


def armazon():
    tablas, poste, viga, techo, pie = '#tablas', '#poste', '#viga', '#techo', '#pie'
    els = [
        elemento([1, 0, 3], [15, 2, 13], {'north': pie, 'south': pie, 'east': pie, 'west': pie, 'up': tablas, 'down': tablas}),   # base
        elemento([2, 2, 7], [4, 15, 9], {'north': poste, 'south': poste, 'east': poste, 'west': poste, 'up': viga, 'down': viga}),
        elemento([12, 2, 7], [14, 15, 9], {'north': poste, 'south': poste, 'east': poste, 'west': poste, 'up': viga, 'down': viga}),
        elemento([1, 13.4, 6.5], [15, 15.4, 9.5], viga),                                                                           # travesaño
        # escuadras (en diagonal)
        elemento([4, 11, 7.5], [5, 14, 8.5], viga, {'angle': -45, 'axis': 'z', 'origin': [4, 13.4, 8]}),
        elemento([11, 11, 7.5], [12, 14, 8.5], viga, {'angle': 45, 'axis': 'z', 'origin': [12, 13.4, 8]}),
        # tejadito de dos aguas
        elemento([0, 15.2, 4], [8.6, 16, 12], techo, {'angle': 22.5, 'axis': 'z', 'origin': [8, 16, 8]}),
        elemento([7.4, 15.2, 4], [16, 16, 12], techo, {'angle': -22.5, 'axis': 'z', 'origin': [8, 16, 8]}),
        elemento([7.4, 16.6, 4], [8.6, 17.4, 12], viga),                                                                          # cumbrera
    ]
    tex = {'tablas': 'minecraft:block/spruce_planks', 'poste': 'minecraft:block/stripped_spruce_log', 'viga': 'minecraft:block/dark_oak_planks',
           'techo': 'minecraft:block/dark_oak_planks', 'pie': 'minecraft:block/cobblestone', 'particle': 'minecraft:block/spruce_planks'}
    mb = os.path.join(A, 'models', 'block')
    os.makedirs(mb, exist_ok=True)
    with open(os.path.join(mb, 'campana_granja.json'), 'w', encoding='utf-8') as fh:
        json.dump({'parent': 'minecraft:block/block', 'ambientocclusion': False, 'textures': tex, 'elements': els}, fh, indent=1)
    # el objeto: el armazón con la campana quieta (cajitas doradas)
    bron = '#bronce'
    item_els = els + [
        elemento([5.5, 6.2, 5.5], [10.5, 7.4, 10.5], bron),
        elemento([5.8, 7.4, 5.8], [10.2, 9.2, 10.2], bron),
        elemento([6.2, 9.2, 6.2], [9.8, 10.8, 9.8], bron),
        elemento([6.6, 10.8, 6.6], [9.4, 11.6, 9.4], bron),
        elemento([7.5, 11.6, 7.5], [8.5, 13.4, 8.5], viga),
    ]
    tex_item = dict(tex)
    tex_item['bronce'] = 'minecraft:block/raw_gold_block'
    mi = os.path.join(A, 'models', 'item')
    os.makedirs(mi, exist_ok=True)
    with open(os.path.join(mi, 'campana_granja.json'), 'w', encoding='utf-8') as fh:
        json.dump({'parent': 'minecraft:block/block', 'textures': tex_item, 'elements': item_els,
                   'display': {'gui': {'rotation': [30, 225, 0], 'translation': [0, -1, 0], 'scale': [0.6, 0.6, 0.6]},
                               'fixed': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [0.5, 0.5, 0.5]}}}, fh, indent=1)
    bs = os.path.join(A, 'blockstates')
    os.makedirs(bs, exist_ok=True)
    with open(os.path.join(bs, 'campana_granja.json'), 'w', encoding='utf-8') as fh:
        # mira hacia su zona: el armazón tal cual mira al sur (la zona queda enfrente)
        giros = {'south': 0, 'west': 90, 'north': 180, 'east': 270}
        json.dump({'variants': {'facing=' + k: ({'model': 'harvest_crops:block/campana_granja', 'y': v} if v else
                                                {'model': 'harvest_crops:block/campana_granja'}) for k, v in giros.items()}}, fh, indent=1)


if __name__ == '__main__':
    campana()
    armazon()
    print('campana lista')
