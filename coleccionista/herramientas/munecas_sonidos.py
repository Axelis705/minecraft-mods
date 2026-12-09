#!/usr/bin/env python3
"""Los sonidos del cuarto de las muñecas (9-dic-2026), hechos a mano (sin descargar nada). Todos graves o suaves (regla 17 y 30):

- linterna_click.ogg   el clic del botón de la linterna (plástico, corto)
- munecas_mueve.ogg    una muñeca de porcelana que alguien cambió de lugar: un tintineo apagado y un arrastre corto en la madera
- munecas_nota_1/2/3   la palanca correcta: una nota de caja de música (las tres juntas son el principio de una canción de cuna)
- munecas_mal.ogg      la palanca equivocada: la caja de música se desafina y se frena (como si se riera)

Uso: python3 herramientas/munecas_sonidos.py  (necesita ffmpeg con libvorbis). Escribe también sus entradas en sounds.json.
"""
import json
import os
import subprocess
import tempfile
import wave
from collections import OrderedDict

import numpy as np

AQUI = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(AQUI, '..', 'src', 'main', 'resources', 'assets', 'coleccionista')
SND = os.path.join(RES, 'sounds', 'munecas')
SR = 44100
R = np.random.RandomState(909)


def t_(seg):
    return np.arange(int(seg * SR)) / SR


def lp(x, corte):
    corte = np.broadcast_to(np.asarray(corte, float), x.shape)
    a = np.exp(-2 * np.pi * corte / SR)
    y = np.zeros_like(x)
    prev = 0.0
    for i in range(len(x)):
        prev = (1 - a[i]) * x[i] + a[i] * prev
        y[i] = prev
    return y


def hp(x, corte):
    return x - lp(x, corte)


def eco(x, seg=1.2, mezcla=0.3, oscuro=1800):
    n = int(seg * SR)
    tt = np.arange(n) / SR
    ir = R.randn(n) * np.exp(-tt * 4.5)
    ir = lp(ir, oscuro * np.exp(-tt * 1.5) + 250)
    ir[: int(0.01 * SR)] = 0
    ir /= np.max(np.abs(ir)) + 1e-9
    y = np.convolve(x, ir) * mezcla * 0.05
    out = np.zeros(len(y))
    out[: len(x)] += x
    return out + y


def normal(x, pico=0.9):
    return x / (np.max(np.abs(x)) + 1e-9) * pico


def guardar(nombre, x):
    os.makedirs(SND, exist_ok=True)
    x = np.clip(x, -1, 1)
    # entrada y salida suaves (sin chasquidos)
    n = min(len(x) // 4, int(0.004 * SR))
    x[:n] *= np.linspace(0, 1, n)
    m = min(len(x) // 4, int(0.03 * SR))
    x[-m:] *= np.linspace(1, 0, m)
    with tempfile.TemporaryDirectory() as d:
        w = os.path.join(d, 'a.wav')
        with wave.open(w, 'wb') as f:
            f.setnchannels(1)
            f.setsampwidth(2)
            f.setframerate(SR)
            f.writeframes((x * 32767).astype(np.int16).tobytes())
        subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', w, '-c:a', 'libvorbis', '-q:a', '6',
                        os.path.join(SND, nombre + '.ogg')], check=True)
    print(nombre, f'{len(x) / SR:.2f} s')


def click():
    tt = t_(0.12)
    r = R.randn(len(tt))
    # dos golpecitos de plástico (bajar y soltar el resorte), graves
    a = lp(r, 2200) * np.exp(-tt * 180)
    b = np.zeros_like(tt)
    k = int(0.045 * SR)
    b[k:] = lp(R.randn(len(tt) - k), 1600) * np.exp(-(tt[k:] - tt[k]) * 220) * 0.7
    cuerpo = np.sin(2 * np.pi * 180 * tt) * np.exp(-tt * 90) * 0.4
    return normal(a + b + cuerpo, 0.7)


def caja_nota(f0, dura=1.6, fuerza=1.0):
    """Una nota de peine de caja de música: pocos armónicos inarmónicos, ataque seco, cola larga; tocada en un cuarto grande."""
    tt = t_(dura)
    x = np.zeros_like(tt)
    for k, (mult, amp, dec) in enumerate(((1.0, 1.0, 2.2), (2.76, 0.32, 5.0), (5.4, 0.12, 9.0), (8.9, 0.05, 14.0))):
        x += np.sin(2 * np.pi * f0 * mult * tt + k) * amp * np.exp(-tt * dec)
    golpe = lp(R.randn(len(tt)), 3000) * np.exp(-tt * 400) * 0.15
    return eco((x + golpe) * fuerza, 1.4, 0.45)


def notas():
    # el principio de una canción de cuna (sol, mi, sol más arriba), en un registro medio: nada agudo
    for i, f in enumerate((392.0, 329.6, 523.3), start=1):
        guardar(f'munecas_nota_{i}', normal(caja_nota(f), 0.65))


def mal():
    """La caja de música se desafina y se frena: notas que bajan de tono y se alargan, con un zumbido grave debajo."""
    tt = t_(2.2)
    x = np.zeros_like(tt)
    inicio = 0.0
    for f, d in ((440.0, 0.18), (415.0, 0.22), (370.0, 0.28), (311.0, 0.38), (262.0, 0.6)):
        k = int(inicio * SR)
        n = caja_nota(f * 0.98, 1.2, 0.8)
        n = n[: len(tt) - k]
        x[k:k + len(n)] += n
        inicio += d
    # el mecanismo que se frena: un zumbido que baja
    f = 70 * np.exp(-tt * 0.5)
    zumbido = np.sin(2 * np.pi * np.cumsum(f) / SR) * 0.12 * np.exp(-tt * 0.8)
    return normal(x + zumbido, 0.7)


def mueve():
    """Una muñeca de porcelana que se movió: un tintineo apagado (lejos), un arrastre corto en la madera."""
    tt = t_(0.9)
    tin = np.zeros_like(tt)
    for f, a in ((1180.0, 0.5), (1730.0, 0.25), (2420.0, 0.12)):
        tin += np.sin(2 * np.pi * f * tt) * a * np.exp(-tt * 18)
    tin = lp(tin, 1500)
    arr = np.zeros_like(tt)
    k = int(0.12 * SR)
    r = lp(hp(R.randn(len(tt) - k), 120), 900)
    env = np.minimum(1, (tt[k:] - tt[k]) * 12) * np.exp(-(tt[k:] - tt[k]) * 5.5)
    arr[k:] = r * env * 0.8
    return normal(eco(tin * 0.6 + arr, 0.8, 0.35), 0.55)


def entradas():
    p = os.path.join(RES, 'sounds.json')
    with open(p, encoding='utf-8') as fh:
        d = json.load(fh, object_pairs_hook=OrderedDict)
    nuevos = {
        'linterna_click': ('players', 'linterna_click', 16),
        'munecas_mueve': ('hostile', 'munecas_mueve', 24),
        'munecas_nota_1': ('blocks', 'munecas_nota', 32),
        'munecas_nota_2': ('blocks', 'munecas_nota', 32),
        'munecas_nota_3': ('blocks', 'munecas_nota', 32),
        'munecas_mal': ('hostile', 'munecas_mal', 32),
    }
    for k, (cat, sub, dist) in nuevos.items():
        d[k] = OrderedDict([('category', cat), ('subtitle', 'coleccionista.sub.' + sub),
                            ('sounds', [OrderedDict([('name', 'coleccionista:munecas/' + k), ('attenuation_distance', dist)])])])
    with open(p, 'w', encoding='utf-8') as fh:
        json.dump(d, fh, ensure_ascii=False, indent=2)
        fh.write('\n')


if __name__ == '__main__':
    guardar('linterna_click', click())
    notas()
    guardar('munecas_mal', mal())
    guardar('munecas_mueve', mueve())
    entradas()
