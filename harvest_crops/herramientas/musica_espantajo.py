#!/usr/bin/env python3
"""Música del Espantapájaros Maldito (jefe de la oleada 10): tres fases en re menor, bucles exactos de 8 compases, con los
instrumentos de axelis_core/herramientas/musica.py (nada grabado de nadie).

  fase 1 "La cosecha": lenta y rara; una cajita de música (campanas agudas) que toca una tonada de feria desafinada, cuerdas
           graves que rechinan, un zumbido y un tambor sordo en el 1.
  fase 2 "La hoz": más rápida; bajo que camina en corcheas, caja, golpes de metal a contratiempo (la guadaña) y coro.
  fase 3 "Cosecha maldita": rápida y tensa; doble bombo, arpegio veloz de campanas, coro alto y acordes disminuidos.

Los sonidos de sus ataques están en sonidos_jefes.py.

Uso: python3 harvest_crops/herramientas/musica_espantajo.py"""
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

# re menor: Dm - Bb - Gm - A (dos compases cada uno); en la fase 3 con la séptima disminuida
ACORDES = [(50, (62, 65, 69)), (46, (58, 62, 65)), (43, (55, 58, 62)), (45, (57, 61, 64))]
TENSOS = [(50, (62, 65, 68)), (46, (58, 61, 65)), (43, (55, 58, 61)), (45, (57, 61, 64))]


def fase1():
    p = Pista(88, 8)
    b = p.beat
    p.add(zumbido(nota(38), p.n / SR + 0.5, 0.3), 0, 0.5)
    for c in range(8):
        raiz, ac = ACORDES[c // 2]
        t0 = c * 4 * b
        p.add(tambor(62, 1.1), t0, 0.8)
        p.add(tambor(55, 0.8), t0 + 2.5 * b, 0.35)
        if c % 2 == 0:
            # cuerdas graves que rechinan (poco brillo, notas largas)
            p.add(cuerda(nota(raiz - 12), 8 * b - 0.2, 0.5, 500), t0)
            p.add(cuerda(nota(ac[1] - 12), 8 * b - 0.2, 0.22, 700), t0 + 0.05)
        if c % 4 == 3:
            # el palo que cruje
            p.add(metal(nota(raiz - 24), 1.4), t0 + 3 * b, 0.18)
    # la cajita de música: tonada de feria en re menor, con una nota "desafinada" (un cuarto de tono abajo) de vez en cuando
    mel = [74, 77, 76, 74, 73, 74, 69, 0, 70, 74, 72, 70, 69, 70, 67, 0, 67, 70, 69, 67, 65, 67, 62, 0, 64, 65, 67, 69, 73, 76, 74, 0]
    for i, m in enumerate(mel):
        if m <= 0:
            continue
        f = nota(m) * (0.985 if i % 7 == 5 else 1.0)
        p.add(campana(f, 1.6, 3.2), i * b, 0.32 if i % 2 == 0 else 0.22)
    return eco(p.final(), 1.9, 0.36)


def fase2():
    p = Pista(118, 8)
    b = p.beat
    for c in range(8):
        raiz, ac = ACORDES[c // 2]
        t0 = c * 4 * b
        for k in range(4):
            p.add(bombo(), t0 + k * b, 0.85 if k % 2 == 0 else 0.55)
        p.add(caja(), t0 + b, 0.55)
        p.add(caja(), t0 + 3 * b, 0.55)
        caminito = [raiz, raiz + 3, raiz + 5, raiz + 7, raiz + 10, raiz + 7, raiz + 5, raiz + 3]
        for k in range(8):
            p.add(platillo(), t0 + k * b / 2, 0.55 if k % 2 else 0.28)
            p.add(bajo(nota(caminito[k] - 12), b / 2 - 0.03, 0.5, 600), t0 + k * b / 2)
        # la guadaña: golpes de metal a contratiempo
        for k in (1, 5):
            p.add(metal(nota(ac[0] + 12), 0.9), t0 + k * b / 2, 0.14)
        arp = [ac[0], ac[2], ac[1], ac[2] + 12, ac[1] + 12, ac[2], ac[0] + 12, ac[1]]
        for k in range(8):
            p.add(campana(nota(arp[k] + 12), 0.9, 2.0), t0 + k * b / 2, 0.2 if k % 2 == 0 else 0.13)
        if c % 2 == 0:
            p.add(coro([nota(x) for x in ac], 8 * b - 0.3, 0.38), t0)
    return eco(p.final(), 1.3, 0.26)


def fase3():
    p = Pista(140, 8)
    b = p.beat
    for c in range(8):
        raiz, ac = TENSOS[c // 2]
        t0 = c * 4 * b
        for k in range(8):
            p.add(bombo(118, 40, 0.3), t0 + k * b / 2, 0.85 if k % 2 == 0 else 0.55)
            p.add(bajo(nota(raiz - 12 + (6 if k in (3, 7) else 0)), b / 2 - 0.02, 0.55, 700), t0 + k * b / 2)
        p.add(caja(), t0 + b, 0.7)
        p.add(caja(), t0 + 3 * b, 0.7)
        p.add(caja(0.18), t0 + 3.5 * b, 0.35)
        p.add(caja(0.18), t0 + 3.75 * b, 0.4)
        for k in range(16):
            p.add(platillo(0.05, 0.3), t0 + k * b / 4)
        arp = [ac[0], ac[1], ac[2], ac[0] + 12, ac[2] + 12, ac[1] + 12, ac[2], ac[1]]
        for k in range(16):
            p.add(campana(nota(arp[k % 8] + 12), 0.5, 2.8), t0 + k * b / 4, 0.2)
        if c % 2 == 0:
            p.add(coro([nota(x + 12) for x in ac], 8 * b - 0.2, 0.5), t0)
            p.add(metal(nota(raiz)), t0, 0.32)
    return eco(p.final(), 1.1, 0.22)


def guardar(x, ruta):
    x = x - np.mean(x)
    x = np.tanh(x / (np.max(np.abs(x)) + 1e-9) * 1.3)
    x = x / (np.max(np.abs(x)) + 1e-9) * 0.89
    os.makedirs(os.path.dirname(ruta), exist_ok=True)
    tmp = os.path.join(tempfile.gettempdir(), 'espantajo_tmp.wav')
    with wave.open(tmp, 'wb') as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes((x * 32767).astype('<i2').tobytes())
    subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', tmp, '-c:a', 'libvorbis', '-q:a', '3', ruta], check=True)


def main():
    for i, f in ((1, fase1), (2, fase2), (3, fase3)):
        guardar(f(), os.path.join(A, 'sounds', 'musica', f'espantajo_{i}.ogg'))
    p = os.path.join(A, 'sounds.json')
    d = json.load(open(p, encoding='utf-8'))
    for i in (1, 2, 3):
        d[f'musica.espantajo_{i}'] = {'sounds': [{'name': f'harvest_crops:musica/espantajo_{i}', 'stream': True}]}
    with open(p, 'w', encoding='utf-8') as fh:
        json.dump(d, fh, indent=1, ensure_ascii=False)
    print('música del espantapájaros lista')


if __name__ == '__main__':
    main()
