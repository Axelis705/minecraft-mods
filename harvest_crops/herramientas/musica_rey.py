#!/usr/bin/env python3
"""Música del Rey Cuervo (tres fases, bucles exactos de 8 compases) y sus sonidos (graznido enorme, picada, muerte), con los
instrumentos de axelis_core/herramientas/musica.py.

  fase 1 "La corte": mi menor, lenta y solemne; campana de granja que da la hora, cuerdas graves y tambor de marcha.
  fase 2 "Furia": más rápida, bajo en corcheas, coro, campanas en arpegio y caja.
  fase 3 "Último vuelo": rápida y tensa, doble bombo, arpegio veloz y coro alto.

Uso: python3 harvest_crops/herramientas/musica_rey.py"""
import json
import os
import subprocess
import sys
import tempfile
import wave

import numpy as np

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(AQUI, '..', '..', 'axelis_core', 'herramientas'))
import musica as mu  # noqa: E402
from musica import Pista, bajo, bombo, caja, campana, coro, cuerda, eco, metal, nota, platillo, tambor, zumbido  # noqa: E402

A = os.path.join(AQUI, '..', 'src', 'main', 'resources', 'assets', 'harvest_crops')
SR = mu.SR

# mi menor: Em - C - Am - B (dos compases cada uno); tensos con la séptima
ACORDES = [(52, (64, 67, 71)), (48, (60, 64, 67)), (45, (57, 60, 64)), (47, (59, 63, 66))]
TENSOS = [(52, (64, 67, 70)), (48, (60, 63, 67)), (45, (57, 60, 63)), (47, (59, 63, 66))]


def fase1():
    p = Pista(84, 8)
    b = p.beat
    p.add(zumbido(nota(40), p.n / SR + 0.5), 0, 0.5)
    for c in range(8):
        raiz, ac = ACORDES[c // 2]
        t0 = c * 4 * b
        p.add(tambor(68), t0, 0.9)
        p.add(tambor(68), t0 + 1.5 * b, 0.45)
        p.add(tambor(60), t0 + 2 * b, 0.7)
        p.add(caja(0.15), t0 + 3.5 * b, 0.25)
        if c % 2 == 0:
            p.add(cuerda(nota(raiz - 12), 8 * b - 0.2, 0.5, 700), t0)
            p.add(cuerda(nota(ac[1] - 12), 8 * b - 0.2, 0.25, 900), t0)
        # la campana de la granja dando la hora (al principio de cada par de compases)
        if c % 2 == 0:
            for k, n in enumerate((ac[2] + 12, ac[0] + 12)):
                p.add(campana(nota(n), 1.8, 2.0), t0 + k * 1.5 * b, 0.28)
    mel = [64, 67, 66, 64, 60, 59, 57, 59]
    for i, m in enumerate(mel):
        p.add(cuerda(nota(m), 3.4 * b, 0.22, 1600), i * 4 * b + 0.5 * b)
    return eco(p.final(), 1.7, 0.32)


def fase2():
    p = Pista(116, 8)
    b = p.beat
    for c in range(8):
        raiz, ac = ACORDES[c // 2]
        t0 = c * 4 * b
        for k in range(4):
            p.add(bombo(), t0 + k * b, 0.9 if k % 2 == 0 else 0.6)
        p.add(caja(), t0 + b, 0.55)
        p.add(caja(), t0 + 3 * b, 0.55)
        for k in range(8):
            p.add(platillo(), t0 + k * b / 2, 0.7 if k % 2 else 0.35)
            p.add(bajo(nota(raiz - 12 + (12 if k % 4 == 3 else 0)), b / 2 - 0.03, 0.5), t0 + k * b / 2)
        arp = [ac[0], ac[1], ac[2], ac[1] + 12, ac[2], ac[1], ac[0] + 12, ac[2]]
        for k in range(16):
            p.add(campana(nota(arp[k % 8] + 12), 0.8, 1.6), t0 + k * b / 4, 0.26 if k % 4 == 0 else 0.16)
        if c % 2 == 0:
            p.add(coro([nota(x) for x in ac], 8 * b - 0.3, 0.4), t0)
    return eco(p.final(), 1.3, 0.25)


def fase3():
    p = Pista(136, 8)
    b = p.beat
    for c in range(8):
        raiz, ac = TENSOS[c // 2]
        t0 = c * 4 * b
        for k in range(8):
            p.add(bombo(120, 40, 0.3), t0 + k * b / 2, 0.85 if k % 2 == 0 else 0.55)
            p.add(bajo(nota(raiz - 12 + (7 if k in (3, 7) else 0)), b / 2 - 0.02, 0.55, 700), t0 + k * b / 2)
        p.add(caja(), t0 + b, 0.7)
        p.add(caja(), t0 + 3 * b, 0.7)
        p.add(caja(0.2), t0 + 3.75 * b, 0.35)
        for k in range(16):
            p.add(platillo(0.05, 0.3), t0 + k * b / 4)
        arp = [ac[0], ac[1], ac[2], ac[0] + 12, ac[2] + 12, ac[0] + 12, ac[2], ac[1]]
        for k in range(16):
            p.add(campana(nota(arp[k % 8] + 12), 0.5, 2.6), t0 + k * b / 4, 0.22)
        if c % 2 == 0:
            p.add(coro([nota(x + 12) for x in ac], 8 * b - 0.2, 0.5), t0)
            p.add(metal(nota(raiz)), t0, 0.35)
    return eco(p.final(), 1.1, 0.22)


def guardar(x, ruta, normal=True):
    x = x - np.mean(x)
    if normal:
        x = np.tanh(x / (np.max(np.abs(x)) + 1e-9) * 1.3)
    x = x / (np.max(np.abs(x)) + 1e-9) * 0.89
    os.makedirs(os.path.dirname(ruta), exist_ok=True)
    tmp = os.path.join(tempfile.gettempdir(), 'rey_tmp.wav')
    with wave.open(tmp, 'wb') as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes((x * 32767).astype('<i2').tobytes())
    subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', tmp, '-c:a', 'libvorbis', '-q:a', '3', ruta], check=True)


# ------------------------------------------------------------------ sonidos del rey
def graznido_rey(f0=300, d=1.1):
    t = np.arange(int(d * SR)) / SR
    f = f0 * (1 + 0.12 * np.exp(-t / 0.08)) * (1 - 0.2 * t / d)
    fase = 2 * np.pi * np.cumsum(f) / SR
    voz = sum(np.sin(fase * h) / h ** 0.8 for h in range(1, 18))
    voz *= 1 + 0.7 * np.sign(np.sin(2 * np.pi * 52 * t))
    voz += mu.bp(mu.RNG.standard_normal(len(t)), 600, 2600) * 1.2
    x = mu.bp(voz, 300, 900) * 1.3 + mu.bp(voz, 1200, 2400) * 0.7 + mu.lp(voz, 300) * 0.6
    e = np.minimum(1, t / 0.04) * np.exp(-np.maximum(0, t - d * 0.6) / 0.12)
    return eco(np.tanh(x * e * 1.5), 1.2, 0.3)


def picada():
    d = 1.4
    t = np.arange(int(d * SR)) / SR
    r = mu.RNG.standard_normal(len(t))
    sube = np.minimum(1, t / 0.8) ** 2 * np.exp(-np.maximum(0, t - 0.9) / 0.15)
    x = mu.bp(r, 400, 2500) * sube * 1.2 + mu.lp(r, 250) * sube * 0.8
    return x


def muere():
    a = graznido_rey(260, 1.6)
    t = np.arange(len(a)) / SR
    caida = mu.lp(mu.RNG.standard_normal(len(a)), 200) * np.exp(-np.maximum(0, t - 1.2) / 0.3) * (t > 1.2) * 2.5
    return a + caida


def main():
    for i, f in ((1, fase1), (2, fase2), (3, fase3)):
        guardar(f(), os.path.join(A, 'sounds', 'musica', f'rey_{i}.ogg'))
    for k, f0 in enumerate((300, 270)):
        guardar(graznido_rey(f0), os.path.join(A, 'sounds', 'rey', f'graznido_{k + 1}.ogg'))
    guardar(picada(), os.path.join(A, 'sounds', 'rey', 'picada.ogg'))
    guardar(muere(), os.path.join(A, 'sounds', 'rey', 'muere.ogg'))
    p = os.path.join(A, 'sounds.json')
    d = json.load(open(p, encoding='utf-8'))
    for i in (1, 2, 3):
        d[f'musica.rey_{i}'] = {'sounds': [{'name': f'harvest_crops:musica/rey_{i}', 'stream': True}]}
    d['rey.graznido'] = {'sounds': ['harvest_crops:rey/graznido_1', 'harvest_crops:rey/graznido_2'], 'subtitle': 'harvest_crops.subtitle.rey'}
    d['rey.picada'] = {'sounds': ['harvest_crops:rey/picada'], 'subtitle': 'harvest_crops.subtitle.rey_picada'}
    d['rey.muere'] = {'sounds': ['harvest_crops:rey/muere'], 'subtitle': 'harvest_crops.subtitle.rey_muere'}
    with open(p, 'w', encoding='utf-8') as fh:
        json.dump(d, fh, indent=1, ensure_ascii=False)
    print('música y sonidos del rey listos')


if __name__ == '__main__':
    main()
