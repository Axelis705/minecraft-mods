#!/usr/bin/env python3
"""Recursos de "Dulces sueños": idiomas, las ovejitas y la cerca (para la pantalla), las sábanas revueltas, sonidos e ícono.
Uso: python3 dulces_suenos/herramientas/recursos.py"""
import json
import os
import random
import subprocess

import numpy as np
from PIL import Image, ImageDraw

AQUI = os.path.dirname(os.path.abspath(__file__))
RAIZ = os.path.join(AQUI, '..')
A = os.path.join(RAIZ, 'src', 'main', 'resources', 'assets', 'dulces_suenos')
KENNEY = os.path.join(RAIZ, '..', 'divine_pacts', 'src', 'main', 'resources', 'assets', 'divine_pacts', 'sounds', 'k')
SR = 44100


def idiomas():
    en = {
        'item.dulces_suenos.sabanas': 'Rumpled Sheets',
        'dulces_suenos.ovejas.una': '1 sheep...',
        'dulces_suenos.ovejas.muchas': '%s sheep...',
        'dulces_suenos.cama.tendida': 'Bed made! You feel well rested.',
        'subtitles.dulces_suenos.bostezo': 'Someone yawns',
        'subtitles.dulces_suenos.tender': 'Bed is made',
    }
    es = {
        'item.dulces_suenos.sabanas': 'Sábanas revueltas',
        'dulces_suenos.ovejas.una': '1 oveja...',
        'dulces_suenos.ovejas.muchas': '%s ovejas...',
        'dulces_suenos.cama.tendida': '¡Cama tendida! Te sientes bien descansado.',
        'subtitles.dulces_suenos.bostezo': 'Alguien bosteza',
        'subtitles.dulces_suenos.tender': 'Tienden una cama',
    }
    os.makedirs(os.path.join(A, 'lang'), exist_ok=True)
    for n, d in (('en_us', en), ('es_es', es), ('es_mx', es), ('es_ar', es), ('es_cl', es), ('es_ec', es), ('es_uy', es), ('es_ve', es)):
        with open(os.path.join(A, 'lang', n + '.json'), 'w', encoding='utf-8') as f:
            json.dump(d, f, ensure_ascii=False, indent=2)


def oveja(d, ox, patas):
    """Una oveja de lado (mirando a la derecha) en 32×24, con borde oscuro para que se lea sobre fondo oscuro."""
    lana, sombra, cara, negro = (246, 246, 240, 255), (205, 205, 200, 255), (70, 62, 58, 255), (30, 28, 30, 255)
    # patas
    for px in (8, 12, 19, 23):
        if patas == 2:  # en el aire: recogidas
            d.rectangle([ox + px, 17, ox + px + 1, 18], fill=cara)
        else:
            off = (1 if (px // 4 + patas) % 2 else 0)
            d.rectangle([ox + px + off - (1 if off else 0), 17, ox + px + off, 22], fill=cara)
    # cuerpo de lana (esponjado)
    d.ellipse([ox + 4, 6, ox + 27, 19], fill=lana, outline=negro)
    for cx, cy in ((9, 7), (15, 6), (21, 7), (7, 13), (25, 12)):
        d.ellipse([ox + cx - 3, cy - 2, ox + cx + 3, cy + 3], fill=lana)
    d.arc([ox + 6, 9, ox + 22, 18], 20, 160, fill=sombra)
    # cabeza
    d.rectangle([ox + 24, 7, ox + 30, 14], fill=cara, outline=negro)
    d.point([(ox + 28, 9)], fill=(255, 255, 255, 255))
    d.rectangle([ox + 23, 6, ox + 26, 8], fill=lana)


def texturas():
    os.makedirs(os.path.join(A, 'textures', 'gui'), exist_ok=True)
    im = Image.new('RGBA', (96, 24), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    for i in range(3):
        oveja(d, i * 32, i)
    im.save(os.path.join(A, 'textures', 'gui', 'oveja.png'))
    c = Image.new('RGBA', (32, 24), (0, 0, 0, 0))
    d = ImageDraw.Draw(c)
    madera, osc = (176, 128, 74, 255), (110, 76, 40, 255)
    for x in (3, 15, 27):
        d.rectangle([x - 2, 4, x + 1, 23], fill=madera, outline=osc)
    for y in (8, 15):
        d.rectangle([0, y, 31, y + 2], fill=madera, outline=osc)
    c.save(os.path.join(A, 'textures', 'gui', 'cerca.png'))
    # tela de las sábanas
    random.seed(3)
    s = Image.new('RGBA', (16, 16))
    px = s.load()
    for y in range(16):
        for x in range(16):
            v = 238 + random.randint(-6, 6) - (14 if (x + y // 2) % 7 == 0 else 0)
            px[x, y] = (v, v, max(0, v - 8), 255)
    os.makedirs(os.path.join(A, 'textures', 'item'), exist_ok=True)
    s.save(os.path.join(A, 'textures', 'item', 'sabanas.png'))


def caja(desde, hasta, rot=None):
    e = {"from": desde, "to": hasta, "faces": {k: {"texture": "#tela"} for k in ("north", "south", "east", "west", "up", "down")}}
    if rot is not None:
        e["rotation"] = {"angle": rot[0], "axis": "y", "origin": rot[1]}
    return e


def modelo():
    m = {"textures": {"tela": "dulces_suenos:item/sabanas", "particle": "dulces_suenos:item/sabanas"},
         "elements": [
             caja([2, 0, 2], [14, 3, 13], (22.5, [8, 0, 8])),
             caja([4, 0, 5], [11, 4.5, 11], (-22.5, [8, 0, 8])),
             caja([1, 0, -6], [13, 1, 4], (22.5, [7, 0, -1])),
             caja([5, 3, 6], [10, 5, 9], (22.5, [8, 0, 8])),
             caja([3, 0, 17], [13, 3, 22], (-22.5, [8, 0, 19])),
         ],
         "display": {"gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.45, 0.45, 0.45]},
                     "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.35, 0.35, 0.35]}}}
    os.makedirs(os.path.join(A, 'models', 'item'), exist_ok=True)
    with open(os.path.join(A, 'models', 'item', 'sabanas.json'), 'w') as f:
        json.dump(m, f, indent=2)


def k(nombre):
    crudo = subprocess.run(['ffmpeg', '-loglevel', 'error', '-i', os.path.join(KENNEY, nombre + '.ogg'), '-f', 'f32le', '-ac', '1',
                            '-ar', str(SR), '-'], check=True, capture_output=True).stdout
    return np.frombuffer(crudo, dtype='<f4').astype(float)


def guardar(x, nombre):
    os.makedirs(os.path.join(A, 'sounds'), exist_ok=True)
    m = np.max(np.abs(x))
    x = x / m * 0.9 if m > 0 else x
    pcm = (np.clip(x, -1, 1) * 32767).astype('<i2').tobytes()
    subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', '-f', 's16le', '-ar', str(SR), '-ac', '1', '-i', '-', '-c:a', 'libvorbis',
                    '-q:a', '4', os.path.join(A, 'sounds', nombre + '.ogg')], input=pcm, check=True)


def sonidos():
    t1, t2, t3 = k('cloth_0'), k('cloth_2'), k('cloth_3')
    out = np.zeros(int(0.9 * SR))
    for s, t, v in ((t1, 0.0, 1.0), (t2, 0.18, 0.9), (t3, 0.4, 0.8)):
        i = int(t * SR)
        n = min(len(s), len(out) - i)
        out[i:i + n] += s[:n] * v
    guardar(out, 'tender')
    sj = {
        # el bostezo: el "hmmm" de un aldeano, más grave y lento (no hay grabaciones libres de bostezos)
        "bostezo": {"subtitle": "subtitles.dulces_suenos.bostezo", "sounds": [
            {"name": "minecraft:entity.villager.ambient", "type": "event", "pitch": 0.62}]},
        "tender": {"subtitle": "subtitles.dulces_suenos.tender", "sounds": [{"name": "dulces_suenos:tender"}]},
    }
    with open(os.path.join(A, 'sounds.json'), 'w') as f:
        json.dump(sj, f, indent=2)


def icono():
    im = Image.new('RGBA', (32, 32))
    d = ImageDraw.Draw(im)
    for y in range(32):
        d.line([(0, y), (31, y)], fill=(int(18 + y * 1.2), int(22 + y * 1.4), int(60 + y * 2.0), 255))
    random.seed(5)
    for _ in range(14):
        x, y = random.randint(0, 31), random.randint(0, 14)
        d.point([(x, y)], fill=(255, 255, 230, 255))
    d.ellipse([22, 2, 29, 9], fill=(250, 240, 190, 255))
    d.ellipse([20, 1, 26, 7], fill=(int(18 + 2 * 1.2), int(22 + 2 * 1.4), int(60 + 2 * 2.0), 255))
    d.rectangle([0, 27, 31, 31], fill=(46, 86, 40, 255))
    # cerca
    for x in (13, 19):
        d.rectangle([x, 19, x + 1, 27], fill=(176, 128, 74, 255))
    d.rectangle([11, 21, 21, 22], fill=(150, 108, 60, 255))
    # oveja saltando
    lienzo = Image.new('RGBA', (32, 24), (0, 0, 0, 0))
    oveja(ImageDraw.Draw(lienzo), 0, 2)
    im.alpha_composite(lienzo, (3, 3))
    d.text((22, 12), "z", fill=(210, 220, 255, 255))
    im = im.resize((128, 128), Image.NEAREST)
    im.save(os.path.join(RAIZ, 'src', 'main', 'resources', 'icon.png'))


if __name__ == '__main__':
    idiomas()
    texturas()
    modelo()
    sonidos()
    icono()
    print('listo')
