#!/usr/bin/env python3
"""Recursos de "Animales con vida": sonidos (picotazo), idiomas e ícono.
Uso: python3 animales_vivos/herramientas/recursos.py"""
import json
import os
import subprocess

import numpy as np
from PIL import Image, ImageDraw

AQUI = os.path.dirname(os.path.abspath(__file__))
RAIZ = os.path.join(AQUI, '..')
R = os.path.join(RAIZ, 'src', 'main', 'resources')
A = os.path.join(R, 'assets', 'animales_vivos')
M = 'animales_vivos'
KENNEY = os.path.join(RAIZ, '..', 'divine_pacts', 'src', 'main', 'resources', 'assets', 'divine_pacts', 'sounds', 'k')
SR = 44100


def escribir(ruta, obj):
    os.makedirs(os.path.dirname(ruta), exist_ok=True)
    with open(ruta, 'w', encoding='utf-8') as f:
        json.dump(obj, f, ensure_ascii=False, indent=2)


def k(nombre):
    crudo = subprocess.run(['ffmpeg', '-loglevel', 'error', '-i', os.path.join(KENNEY, nombre + '.ogg'), '-f', 'f32le', '-ac', '1',
                            '-ar', str(SR), '-'], check=True, capture_output=True).stdout
    return np.frombuffer(crudo, dtype='<f4').astype(float)


def guardar(x, nombre, vol=0.9):
    os.makedirs(os.path.join(A, 'sounds'), exist_ok=True)
    m = np.max(np.abs(x))
    x = x / m * vol if m > 0 else x
    pcm = (np.clip(x, -1, 1) * 32767).astype('<i2').tobytes()
    subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', '-f', 's16le', '-ar', str(SR), '-ac', '1', '-i', '-', '-c:a', 'libvorbis',
                    '-q:a', '4', os.path.join(A, 'sounds', nombre + '.ogg')], input=pcm, check=True)


def acelerar(x, f):
    """Más agudo y corto (como subir el tono)."""
    idx = np.arange(0, len(x) - 1, f)
    return np.interp(idx, np.arange(len(x)), x)


def sonidos():
    # picotazo: dos golpecitos secos de pico (madera, muy agudos y cortos)
    g = acelerar(k('impact_wood_heavy_2')[:int(0.25 * SR)], 2.6)
    out = np.zeros(int(0.2 * SR))
    for t, v in ((0.0, 1.0), (0.07, 0.7)):
        i = int(t * SR)
        n = min(len(g), len(out) - i)
        out[i:i + n] += g[:n] * v
    guardar(out, 'picotazo')
    sj = {
        "picotazo": {"subtitle": f"subtitles.{M}.picotazo", "sounds": [f"{M}:picotazo"]},
        # el cacareo de la gallina enojada: el de Minecraft, más agudo
        "cacareo": {"subtitle": f"subtitles.{M}.cacareo", "sounds": [
            {"name": "minecraft:entity.chicken.hurt", "type": "event", "pitch": 1.25}]},
    }
    escribir(os.path.join(A, 'sounds.json'), sj)


def idiomas():
    en = {f'subtitles.{M}.picotazo': 'Hen pecks',
          f'subtitles.{M}.cacareo': 'Angry hen'}
    es = {f'subtitles.{M}.picotazo': 'Una gallina picotea',
          f'subtitles.{M}.cacareo': 'Una gallina enojada'}
    for n, d in (('en_us', en), ('es_es', es), ('es_mx', es), ('es_ar', es), ('es_cl', es), ('es_ec', es), ('es_uy', es), ('es_ve', es)):
        escribir(os.path.join(A, 'lang', n + '.json'), d)


def pollito(d, x, y):
    am, osc, pico = (252, 222, 70, 255), (214, 170, 40, 255), (240, 140, 40, 255)
    d.ellipse([x, y + 2, x + 6, y + 7], fill=am, outline=osc)
    d.ellipse([x + 3, y, x + 7, y + 4], fill=am, outline=osc)
    d.point((x + 6, y + 1), fill=(30, 30, 30, 255))
    d.rectangle([x + 8, y + 2, x + 8, y + 2], fill=pico)
    d.line([(x + 2, y + 8), (x + 2, y + 9)], fill=pico)
    d.line([(x + 4, y + 8), (x + 4, y + 9)], fill=pico)


def icono():
    im = Image.new('RGBA', (32, 32))
    d = ImageDraw.Draw(im)
    for yy in range(32):
        d.line([(0, yy), (31, yy)], fill=(int(140 + yy * 2), int(200 + yy), 250, 255))
    d.rectangle([0, 23, 31, 31], fill=(84, 160, 60, 255))
    d.line([(0, 23), (31, 23)], fill=(120, 196, 80, 255))
    # una gallina guiando y tres pollitos detrás
    d.ellipse([18, 9, 29, 20], fill=(250, 250, 246, 255), outline=(190, 190, 180, 255))
    d.ellipse([24, 5, 30, 11], fill=(250, 250, 246, 255), outline=(190, 190, 180, 255))
    d.rectangle([27, 3, 28, 5], fill=(220, 40, 40, 255))
    d.point((28, 7), fill=(20, 20, 20, 255))
    d.polygon([(30, 7), (31, 8), (30, 9)], fill=(240, 150, 40, 255))
    d.line([(22, 20), (22, 23)], fill=(240, 150, 40, 255))
    d.line([(25, 20), (25, 23)], fill=(240, 150, 40, 255))
    for i, x in enumerate((1, 7, 13)):
        pollito(d, x, 14 - (i % 2))
    d.text((9, 2), "♥", fill=(230, 60, 90, 255))
    d.polygon([(10, 4), (12, 2), (14, 4), (12, 7)], fill=(230, 60, 90, 255))
    im = im.resize((128, 128), Image.NEAREST)
    im.save(os.path.join(R, 'icon.png'))


def sonrisas():
    """Las sonrisas de las mascotas: texturas del mismo tamaño que las de Minecraft (64x32), transparentes salvo la boca. Se dibujan encima
    del modelo (como el collar), así siguen la cabeza en todo momento. Perro: boca abierta con la lengua en la punta del hocico y una
    sonrisa por los lados que sube al final. Gato: una «w» con la lengüita (la nariz va arriba, la boca abajo)."""
    os.makedirs(os.path.join(A, 'textures', 'entity'), exist_ok=True)
    boca, lengua = (52, 30, 30, 255), (232, 112, 134, 255)
    lobo = Image.new('RGBA', (64, 32), (0, 0, 0, 0))
    px = lobo.load()
    # hocico (caja 3x3x4 que empieza en 0,10): frente u 4..6, lados u 0..3 y 7..10, renglones v 14..16
    px[4, 16] = boca
    px[5, 16] = lengua
    px[6, 16] = boca
    for u in (3, 2):
        px[u, 16] = boca
    px[1, 15] = boca
    for u in (7, 8):
        px[u, 16] = boca
    px[9, 15] = boca
    lobo.save(os.path.join(A, 'textures', 'entity', 'sonrisa_lobo.png'))
    gato = Image.new('RGBA', (64, 32), (0, 0, 0, 0))
    px = gato.load()
    # nariz (caja 3x2x2 que empieza en 0,24): frente u 2..4, lados u 0..1 y 5..6, renglones v 26..27
    px[2, 27] = boca
    px[3, 27] = lengua
    px[4, 27] = boca
    px[1, 27] = boca
    px[5, 27] = boca
    gato.save(os.path.join(A, 'textures', 'entity', 'sonrisa_gato.png'))


if __name__ == '__main__':
    sonrisas()
    sonidos()
    idiomas()
    icono()
    print('listo')
