#!/usr/bin/env python3
"""Recursos de "Se siente real": viñeta del vértigo, escarcha de la pantalla, la nieve encima del jugador (4 niveles, con el acomodo
de una skin de 64x64), sonidos (latido, viento, eco, sacudir nieve), idiomas e ícono.
Uso: python3 se_siente_real/herramientas/recursos.py"""
import json
import math
import os
import subprocess

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

AQUI = os.path.dirname(os.path.abspath(__file__))
RAIZ = os.path.join(AQUI, '..')
R = os.path.join(RAIZ, 'src', 'main', 'resources')
A = os.path.join(R, 'assets', 'se_siente_real')
M = 'se_siente_real'
SR = 44100


def escribir(ruta, obj):
    os.makedirs(os.path.dirname(ruta), exist_ok=True)
    with open(ruta, 'w', encoding='utf-8') as f:
        json.dump(obj, f, ensure_ascii=False, indent=2)


def guardar_png(img, *partes):
    ruta = os.path.join(A, 'textures', *partes)
    os.makedirs(os.path.dirname(ruta), exist_ok=True)
    img.save(ruta)


# ------------------------------------------------------------------------------------------------ viñeta y escarcha
def vineta():
    n = 256
    y, x = np.mgrid[0:n, 0:n]
    dx, dy = (x - n / 2 + 0.5) / (n / 2), (y - n / 2 + 0.5) / (n / 2)
    r = np.sqrt(dx * dx * 1.0 + dy * dy * 1.15)
    a = np.clip((r - 0.45) / 0.75, 0, 1) ** 1.6
    img = np.zeros((n, n, 4), np.uint8)
    img[..., 3] = (a * 255).astype(np.uint8)
    guardar_png(Image.fromarray(img, 'RGBA'), 'misc', 'vineta.png')


def escarcha():
    n = 256
    rng = np.random.default_rng(5)
    y, x = np.mgrid[0:n, 0:n]
    dx, dy = (x - n / 2 + 0.5) / (n / 2), (y - n / 2 + 0.5) / (n / 2)
    borde = np.clip((np.maximum(np.abs(dx), np.abs(dy)) * 0.7 + np.sqrt(dx * dx + dy * dy) * 0.45 - 0.62) / 0.4, 0, 1)
    ruido = rng.random((n // 8, n // 8))
    ruido = np.array(Image.fromarray((ruido * 255).astype(np.uint8)).resize((n, n), Image.BICUBIC), float) / 255
    alfa = np.clip(borde * (0.7 + 0.5 * ruido), 0, 1)
    im = Image.new('RGBA', (n, n), (0, 0, 0, 0))
    base = np.zeros((n, n, 4), np.uint8)
    base[..., 0] = 225
    base[..., 1] = 240
    base[..., 2] = 255
    base[..., 3] = (alfa * 170).astype(np.uint8)
    im = Image.fromarray(base, 'RGBA')
    d = ImageDraw.Draw(im)
    # cristales de hielo (ramitas) que crecen desde las orillas
    for _ in range(70):
        lado = rng.integers(4)
        t = rng.random()
        if lado == 0:
            x0, y0, ang = t * n, 0, math.pi / 2
        elif lado == 1:
            x0, y0, ang = t * n, n - 1, -math.pi / 2
        elif lado == 2:
            x0, y0, ang = 0, t * n, 0
        else:
            x0, y0, ang = n - 1, t * n, math.pi
        ang += rng.normal(0, 0.5)
        largo = rng.uniform(14, 46)
        rama(d, x0, y0, ang, largo, 3, rng)
    im = im.filter(ImageFilter.GaussianBlur(0.6))
    guardar_png(im, 'misc', 'escarcha.png')


def vaho():
    """El vaho propio en primera persona (128x64): una nube suave de bolitas que se juntan, sin orillas duras."""
    w, h = 128, 64
    rng = np.random.default_rng(11)
    y, x = np.mgrid[0:h, 0:w].astype(float)
    a = np.zeros((h, w))
    bolas = [(64, 36, 22, 1.0), (46, 38, 16, 0.85), (82, 38, 16, 0.85), (56, 27, 14, 0.7), (73, 27, 14, 0.7),
             (34, 42, 11, 0.55), (94, 42, 11, 0.55), (64, 22, 11, 0.5)]
    for cx, cy, r, f in bolas:
        a = np.maximum(a, f * np.exp(-((x - cx) ** 2 + ((y - cy) * 1.25) ** 2) / (2 * (r * 0.62) ** 2)))
    ruido = rng.random((h // 4, w // 4))
    ruido = np.array(Image.fromarray((ruido * 255).astype(np.uint8)).resize((w, h), Image.BICUBIC), float) / 255
    a = np.clip(a * (0.82 + 0.3 * ruido), 0, 1)
    # que se apague del todo en las orillas de la textura
    borde = np.clip(np.minimum.reduce([x, w - 1 - x, y * 2, (h - 1 - y) * 2]) / 10, 0, 1)
    a *= borde
    img = np.zeros((h, w, 4), np.uint8)
    img[..., 0], img[..., 1], img[..., 2] = 238, 244, 252
    img[..., 3] = (a * 235).astype(np.uint8)
    guardar_png(Image.fromarray(img, 'RGBA'), 'misc', 'vaho.png')


def rama(d, x, y, ang, largo, nivel, rng):
    x1, y1 = x + math.cos(ang) * largo, y + math.sin(ang) * largo
    d.line([(x, y), (x1, y1)], fill=(255, 255, 255, 200), width=1)
    if nivel > 0:
        for k in range(3):
            t = rng.uniform(0.3, 0.9)
            px, py = x + (x1 - x) * t, y + (y1 - y) * t
            for s in (-1, 1):
                rama(d, px, py, ang + s * rng.uniform(0.6, 1.0), largo * rng.uniform(0.25, 0.45), nivel - 1, rng)


# ------------------------------------------------------------------------------------------------ nieve encima (acomodo de skin 64x64)
CAJAS = [(0, 0, 8, 8, 8, True), (16, 16, 8, 12, 4, True), (40, 16, 4, 12, 4, True), (32, 48, 4, 12, 4, True), (0, 16, 4, 12, 4, False),
         (16, 48, 4, 12, 4, False)]


def nieve(nivel):
    rng = np.random.default_rng(10 + nivel)
    im = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
    px = im.load()

    def blanco():
        t = rng.random()
        if t < 0.08:
            return (255, 255, 255, 255)
        if t < 0.35:
            return (226, 236, 248, 255)
        return (244, 248, 255, 255)

    cubre_arriba = [0.5, 0.82, 1.0, 1.0][nivel - 1]
    filas = [1, 2, 3, 5][nivel - 1]
    for (u, v, w, h, d, arriba) in CAJAS:
        # arriba
        if arriba or nivel >= 3:
            for x in range(w):
                for y in range(d):
                    borde = min(x, y, w - 1 - x, d - 1 - y)
                    p = cubre_arriba if borde > 0 else cubre_arriba * 0.75
                    if rng.random() < p:
                        px[u + d + x, v + y] = blanco()
        # lados: la orilla de arriba con nieve que escurre
        if not arriba and nivel < 4:
            continue
        lados = [(u, d), (u + d, w), (u + d + w, d), (u + 2 * d + w, w)]
        f = filas if arriba else max(1, filas - 3)
        for (x0, ancho) in lados:
            for x in range(ancho):
                hondo = f + (rng.integers(0, 3) if nivel >= 3 else rng.integers(0, 2))
                if rng.random() < 0.15 * nivel:
                    hondo += rng.integers(1, 3)
                for y in range(min(h, hondo)):
                    if y < f or rng.random() < 0.7:
                        px[x0 + x, v + d + y] = blanco()
    guardar_png(im, 'entity', f'nieve_{nivel}.png')


# ------------------------------------------------------------------------------------------------ sonidos
def guardar_ogg(x, nombre, vol=0.9):
    os.makedirs(os.path.join(A, 'sounds'), exist_ok=True)
    m = np.max(np.abs(x))
    x = x / m * vol if m > 0 else x
    pcm = (np.clip(x, -1, 1) * 32767).astype('<i2').tobytes()
    subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', '-f', 's16le', '-ar', str(SR), '-ac', '1', '-i', '-', '-c:a', 'libvorbis',
                    '-q:a', '4', os.path.join(A, 'sounds', nombre + '.ogg')], input=pcm, check=True)


def pasa_bajos(x, corte):
    a = math.exp(-2 * math.pi * corte / SR)
    y = np.zeros_like(x)
    acc = 0.0
    for i in range(len(x)):
        acc = (1 - a) * x[i] + a * acc
        y[i] = acc
    return y


def sonidos():
    rng = np.random.default_rng(3)
    # latido: "pum-pum" grave
    t = np.arange(int(0.55 * SR)) / SR
    def golpe(t0, f, v):
        tt = np.clip(t - t0, 0, None)
        return v * np.sin(2 * np.pi * f * tt * (1 - 0.3 * tt)) * np.exp(-tt * 22) * (t >= t0)
    lat = golpe(0.0, 52, 1.0) + golpe(0.0, 104, 0.25) + golpe(0.17, 46, 0.75) + golpe(0.17, 92, 0.18)
    guardar_ogg(lat, 'latido', 0.95)
    # viento de las alturas: ruido grave que sube y baja
    n = int(3.2 * SR)
    t = np.arange(n) / SR
    ruido = pasa_bajos(rng.normal(0, 1, n), 500)
    ruido2 = pasa_bajos(rng.normal(0, 1, n), 1600) * 0.3
    env = np.sin(np.pi * t / t[-1]) ** 1.5 * (0.7 + 0.3 * np.sin(2 * np.pi * 0.7 * t))
    guardar_ogg((ruido + ruido2) * env, 'viento', 0.7)
    # eco: un "susurro" que se repite cada vez más lejos (ruido filtrado con resonancia de cueva)
    n = int(1.6 * SR)
    t = np.arange(n) / SR
    base = pasa_bajos(rng.normal(0, 1, n), 900) * np.exp(-t * 10) * np.clip(t / 0.02, 0, 1)
    out = np.zeros(n)
    for k, (dly, v) in enumerate(((0.0, 1.0), (0.21, 0.5), (0.44, 0.27), (0.69, 0.14))):
        i = int(dly * SR)
        out[i:] += base[:n - i] * v
    tono = np.sin(2 * np.pi * 330 * t) * np.exp(-t * 3.5) * 0.12 + np.sin(2 * np.pi * 495 * t) * np.exp(-t * 4) * 0.06
    guardar_ogg(out + tono, 'eco', 0.6)
    # sacudir nieve: crujidito suave
    n = int(0.6 * SR)
    t = np.arange(n) / SR
    out = np.zeros(n)
    for p in np.nonzero(rng.random(n) < 2500 / SR)[0]:
        k = np.arange(min(int(0.006 * SR), n - p))
        out[p:p + len(k)] += rng.uniform(0.2, 1) * np.sin(2 * np.pi * rng.uniform(700, 3500) * k / SR) * np.exp(-k / (0.0012 * SR))
    out *= np.sin(np.pi * np.clip(t / 0.6, 0, 1)) ** 0.8
    guardar_ogg(out, 'sacudir_nieve', 0.6)
    escribir(os.path.join(A, 'sounds.json'), {
        "latido": {"subtitle": f"subtitles.{M}.latido", "sounds": [f"{M}:latido"]},
        "viento": {"subtitle": f"subtitles.{M}.viento", "sounds": [f"{M}:viento"]},
        "eco": {"subtitle": f"subtitles.{M}.eco", "sounds": [f"{M}:eco"]},
        "sacudir_nieve": {"subtitle": f"subtitles.{M}.sacudir_nieve", "sounds": [f"{M}:sacudir_nieve"]},
    })


def idiomas():
    es = {f'subtitles.{M}.latido': 'Late tu corazón', f'subtitles.{M}.viento': 'Sopla el viento',
          f'subtitles.{M}.eco': 'Eco en la cueva', f'subtitles.{M}.sacudir_nieve': 'Se sacuden la nieve'}
    en = {f'subtitles.{M}.latido': 'Heart pounds', f'subtitles.{M}.viento': 'Wind blows', f'subtitles.{M}.eco': 'Cave echo',
          f'subtitles.{M}.sacudir_nieve': 'Snow shaken off'}
    for n, d in (('en_us', en), ('es_es', es), ('es_mx', es), ('es_ar', es), ('es_cl', es), ('es_ec', es), ('es_uy', es), ('es_ve', es)):
        escribir(os.path.join(A, 'lang', n + '.json'), d)


def c(h, a=255):
    h = h.lstrip('#')
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def mezcla(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(4))


def dibujo_icono():
    im = Image.new('RGBA', (32, 32))
    px = im.load()
    for y in range(32):
        col = mezcla(c('1d2b45'), c('5f84ad'), y / 31)
        for x in range(32):
            px[x, y] = col
    # copos
    for (x, y) in ((2, 3), (7, 1), (27, 2), (30, 9), (1, 12), (29, 17), (4, 26), (26, 28), (14, 2), (21, 5)):
        px[x, y] = c('ffffff')
    # escarcha en las esquinas
    for (cx, cy) in ((0, 0), (31, 0), (0, 31), (31, 31)):
        for y in range(32):
            for x in range(32):
                d = abs(x - cx) + abs(y - cy)
                if d < 6 and (x + y * 3) % 4 != 0:
                    px[x, y] = mezcla(px[x, y], c('e6f4ff'), 0.85 if d < 4 else 0.5)
    # la cabeza (cara de frente, pelo café)
    piel, sombra = c('c99a76'), c('a97a58')
    x0, y0 = 8, 10
    for y in range(y0, y0 + 15):
        for x in range(x0, x0 + 15):
            px[x, y] = piel
    for x in range(x0, x0 + 15):
        for y in range(y0, y0 + 3):
            px[x, y] = c('5b3a22')
    for y in range(y0 + 3, y0 + 6):
        px[x0, y] = c('5b3a22')
        px[x0 + 14, y] = c('5b3a22')
    for (ex, col) in ((x0 + 3, None), (x0 + 9, None)):
        px[ex, y0 + 7] = c('ffffff')
        px[ex + 1, y0 + 7] = c('3a6fd0')
        px[ex + 2, y0 + 7] = c('ffffff') if ex > x0 + 5 else c('3a6fd0')
    for x in range(x0 + 6, x0 + 9):
        px[x, y0 + 9] = sombra
    for x in range(x0 + 5, x0 + 10):
        px[x, y0 + 11] = c('8a4b3c')
    # mejillas rojas de frío
    px[x0 + 2, y0 + 10] = c('e07a7a')
    px[x0 + 12, y0 + 10] = c('e07a7a')
    # nieve encima de la cabeza (con orilla irregular)
    for x in range(x0 - 1, x0 + 16):
        alto = 3 + ((x * 5) % 3)
        for y in range(y0 - 3, y0 - 3 + alto):
            px[x, y] = c('f6faff') if (x + y) % 5 else c('d9e8f7')
    # el aliento (nubecitas a la derecha de la boca)
    for (cx, cy, r) in ((25, 21, 2.2), (28, 19, 1.8), (30, 22, 1.2)):
        for y in range(32):
            for x in range(32):
                if math.hypot(x - cx, y - cy) <= r:
                    px[x, y] = mezcla(px[x, y], c('ffffff'), 0.75)
    return im


def icono():
    """El ícono del mod (32x32 en pixel art, escalado a 128): una cara con nieve en el pelo, cachetes rojos de frío y su aliento."""
    dibujo_icono().resize((128, 128), Image.NEAREST).save(os.path.join(R, 'icon.png'))

if __name__ == '__main__':
    vineta()
    escarcha()
    vaho()
    for nv in (1, 2, 3, 4):
        nieve(nv)
    sonidos()
    idiomas()
    icono()
    print('listo')
