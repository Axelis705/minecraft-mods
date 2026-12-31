#!/usr/bin/env python3
"""Hace los sonidos y la melodía (Canon en re de Johann Pachelbel, dominio público, arreglo propio para caja musical).
   python3 herramientas/sonidos.py  ->  sounds/*.ogg  y  /tmp/melodia.wav (estéreo, para el video)"""
import os, subprocess
import numpy as np
SR = 48000; R = np.random.default_rng(3)
D = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src/main/resources/assets/cajita_musical/sounds'); os.makedirs(D, exist_ok=True)

def ogg(n, x, q=5):
    x = x / max(1e-6, np.abs(x).max()) * .9; canales = 1 if x.ndim == 1 else 2
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'f32le', '-ar', str(SR), '-ac', str(canales), '-i', '-', '-c:a', 'libvorbis', '-q:a', str(q), f'{D}/{n}.ogg'], input=x.astype(np.float32).tobytes(), check=True)

def t(s): return np.arange(int(s * SR)) / SR
def filtro(x, a, b):
    F = np.fft.rfft(x, axis=0); f = np.fft.rfftfreq(len(x), 1 / SR); w = 1 / (1 + (np.maximum(f, 1) / b) ** 4) * (1 if a <= 0 else 1 / (1 + (a / np.maximum(f, 1)) ** 4)); return np.fft.irfft((F.T * w).T, len(x), axis=0)
def env(x, a, r): n = len(x); e = np.ones(n); i, j = int(a * SR), int(r * SR); e[:i] = np.linspace(0, 1, i) ** 1.5; e[-j:] *= np.linspace(1, 0, j) ** 1.8; return x * e
def reverb(x, s=2.2, mez=.25, seed=1):
    r = np.random.default_rng(seed); n = int(s * SR); c = []
    for _ in range(2):
        h = r.standard_normal(n) * np.exp(-np.arange(n) / SR * 6.9 / s); h = filtro(h, 250, 5200); h /= np.sqrt((h ** 2).sum()); m = len(x) + n; c.append(np.fft.irfft(np.fft.rfft(x, m) * np.fft.rfft(h, m), m))
    y = np.zeros((len(x) + n, 2)); y[:len(x)] += x[:, None]; return y + mez * np.stack(c, 1)

def lamina(f, dur=3.2, v=1.0, seed=0):
    """Una lámina de caja musical: casi pura, con parciales que no son múltiplos exactos y el clic del diente."""
    x = t(dur); r = np.random.default_rng(int(f * 10) + seed); y = np.zeros_like(x)
    for k, a, d in ((1, 1, 1.05), (2.003, .20, 1.7), (3.01, .10, 2.6), (5.42, .13, 5.5), (8.9, .045, 11)):
        if f * k < 15000: y += a * np.sin(2 * np.pi * f * k * x + r.random() * .3) * np.exp(-x * d * (f / 700) ** .45 * 2.1)
    cl = filtro(r.standard_normal(int(.012 * SR)), 2500, 9000) * np.exp(-np.arange(int(.012 * SR)) / SR * 420); y[:len(cl)] += cl * .22
    y[:60] *= np.linspace(0, 1, 60); y[-2400:] *= np.linspace(1, 0, 2400); return y * v

N = {'C': 0, 'D': 2, 'E': 4, 'F': 5, 'G': 7, 'A': 9, 'B': 11}
def hz(s): return 440 * 2 ** ((N[s[0]] + (1 if '#' in s else 0) + 12 * (int(s[-1]) + 1) - 69) / 12)

def canon():
    """El bajo de ocho notas se repite; encima van entrando las voces del Canon, cada vez con más movimiento, y termina en calma para repetirse."""
    q = 60 / 66; notas = []   # (tiempo en negras, nota, fuerza)
    bajo = ['D4', 'A3', 'B3', 'F#3', 'G3', 'D3', 'G3', 'A3']; ac = [('D', 'F#', 'A'), ('A', 'C#', 'E'), ('B', 'D', 'F#'), ('F#', 'A', 'C#'), ('G', 'B', 'D'), ('D', 'F#', 'A'), ('G', 'B', 'D'), ('A', 'C#', 'E')]
    arp = [['F#4', 'A4'], ['E4', 'A4'], ['D4', 'F#4'], ['C#4', 'F#4'], ['B3', 'D4'], ['A3', 'D4'], ['B3', 'D4'], ['C#4', 'E4']]
    v1 = ['F#5', 'E5', 'D5', 'C#5', 'B4', 'A4', 'B4', 'C#5']; v2 = ['D5', 'C#5', 'B4', 'A4', 'G4', 'F#4', 'G4', 'A4']
    v3 = 'D5 F#5 A5 G5 F#5 D5 F#5 E5 D5 B4 D5 A5 G5 B5 A5 G5'.split()
    v4 = 'F#5 D5 E5 C#6 D6 F#6 A6 A5 B5 G5 A5 F#5 D5 D6 D6 C#6'.split()
    v5 = 'D6 C#6 D6 D5 C#5 A5 E5 F#5 D5 D6 C#6 B5 C#6 F#6 A6 B6 G6 F#6 E6 G6 F#6 E6 D6 C#6 B5 A5 G5 F#5 E5 G5 F#5 E5'.split()
    b = 0
    for vuelta in range(7):
        for i in range(8):
            f = .46 if vuelta else .55; notas.append((b + i * 2, bajo[i], f))
            if vuelta >= 1:
                for j, a in enumerate(arp[i]): notas.append((b + i * 2 + .5 + j * .5 + (.5 if j else 0) * 0, a, .20)); notas.append((b + i * 2 + 1.5, arp[i][0], .15))
        if vuelta in (1, 2, 6): notas += [(b + i * 2, n, .78) for i, n in enumerate(v1)]
        if vuelta in (2, 6): notas += [(b + i * 2 + .02, n, .42) for i, n in enumerate(v2)]
        if vuelta == 3: notas += [(b + i, n, .72) for i, n in enumerate(v3)]
        if vuelta == 4: notas += [(b + i, n, .72) for i, n in enumerate(v4)]
        if vuelta == 5: notas += [(b + i * .5, n, .60 if i % 2 else .72) for i, n in enumerate(v5)]
        b += 16
    total = b * q; y = np.zeros((int((total + 6) * SR), 2)); r = np.random.default_rng(8)
    for (k, n, v) in notas:
        f = hz(n) * 2; s = lamina(f, 3.6, v * (.9 + .2 * r.random()) * (700 / f) ** .18); i = int((k * q + .05 + abs(r.normal(0, .007))) * SR); pan = np.clip((np.log2(f / 700)) * .22, -.45, .45)
        y[i:i + len(s), 0] += s * np.sqrt(.5 - pan / 2); y[i:i + len(s), 1] += s * np.sqrt(.5 + pan / 2)
    mono = y.mean(1); rv = reverb(mono, 1.9, .20, 5)[:len(y)] - mono[:, None]; y = y + rv
    L = int(total * SR); suelta = y.copy(); y[:len(y) - L] += y[L:]; return y[:L], suelta

def knock(f, d, seed, br=.5):
    r = np.random.default_rng(seed); x = t(d); y = sum(a * np.sin(2 * np.pi * f * k * x) * np.exp(-x * dd) for k, a, dd in ((1, 1, 32), (2.76, .5, 48), (4.9, .25, 70))); n = filtro(r.standard_normal(len(x)), 600, 4200) * np.exp(-x * 120); return y + n * br * 6

if __name__ == '__main__':
    y, suelta = canon(); ogg('melodia', y.mean(1), 6)
    s = suelta / np.abs(suelta).max() * .89; n = int(3 * SR); s[-n:] *= np.linspace(1, 0, n)[:, None] ** 1.5
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'f32le', '-ar', str(SR), '-ac', '2', '-i', '-', '-c:a', 'pcm_s16le', '/tmp/melodia.wav'], input=s.astype(np.float32).tobytes(), check=True)
    # abrir: pestillo, madera que cruje suave y un suspiro de campanitas
    x = t(2.6); y = np.zeros(len(x)); k = knock(1900, .12, 1, .25) * .35; y[:len(k)] += k
    fr = 210 + 90 * np.sin(np.minimum(x, 1.5) * 1.9); dientes = (np.sin(2 * np.pi * np.cumsum(fr * .16) / SR) > .93).astype(float); cru = filtro(dientes * R.standard_normal(len(x)) + dientes, 350, 2600) * np.exp(-((x - .75) / .42) ** 2); y += cru * .9
    for i, nn in enumerate(['A6', 'D7', 'F#7', 'A7']): l_ = lamina(hz(nn), 1.6, .10); j = int((.75 + i * .13) * SR); y[j:j + len(l_)] += l_[:len(y) - j]
    ogg('abrir', env(y, .002, .4)); z = np.zeros(int(1.3 * SR)); k = knock(420, .3, 5); z[int(.62 * SR):int(.62 * SR) + len(k)] += k; cc = cru[int(.25 * SR):int(.25 * SR) + int(.7 * SR)][::-1]; z[:len(cc)] += cc * .7; ogg('cerrar', z)
    # la ola: aire que crece y pasa, con un acorde de cristal que sube
    x = t(9.0); a = np.interp(x, [0, 1.2, 3.8, 6.0, 9.0], [0, .25, 1, .55, 0]); aire = filtro(R.standard_normal(len(x)), 220, 1500) * .5 + filtro(R.standard_normal(len(x)), 2500, 8000) * .10 * a; y = aire * a * (1 + .25 * np.sin(2 * np.pi * .8 * x)) * 1.1
    for i in range(70):
        f = hz(['D6', 'F#6', 'A6', 'B6', 'D7', 'E7', 'F#7', 'A7'][R.integers(0, 8)]); j = int(np.clip(.4 + 6.8 * (i / 70) ** .8 + R.normal(0, .08), 0, 7.6) * SR); l_ = lamina(f, 1.4, .055 + .05 * R.random()); y[j:j + len(l_)] += l_[:len(y) - j]
    for nn, v in (('D4', .20), ('A4', .16), ('D5', .12), ('F#5', .10)): y += v * np.sin(2 * np.pi * hz(nn) * x + 1.5 * np.sin(2 * np.pi * .23 * x)) * a * .55
    ogg('ola', reverb(env(y, .3, 1.6), 1.8, .25).mean(1))
    for i in (1, 2, 3):
        x = t(.16); f0 = 520 + 130 * i; ogg(f'brote{i}', env(np.sin(2 * np.pi * np.cumsum(f0 * (1 + 1.2 * np.minimum(x / .06, 1))) / SR) * np.exp(-x * 38) + filtro(R.standard_normal(len(x)), 1500, 6000) * np.exp(-x * 60) * .6, .003, .05))
        ogg(f'farol{i}', reverb(lamina(hz(['A5', 'D6', 'F#6'][i - 1]), 1.8, .8) + np.pad(filtro(R.standard_normal(int(.25 * SR)), 300, 1800) * np.hanning(int(.25 * SR)) * 1.6, (0, int(1.8 * SR) - int(.25 * SR))), 1.2, .2).mean(1))
        ogg(f'pieza{i}', knock(250 + 55 * i, .28, 20 + i, .35))
    x = t(3.4); ogg('linterna', env(filtro(R.standard_normal(len(x)), 160, 900) * np.interp(x, [0, .5, 1.4, 3.4], [0, 1, .5, 0]) + .10 * sum(np.sin(2 * np.pi * hz(n) * x) for n in ('D4', 'A4', 'F#5')) * np.interp(x, [0, 1.2, 3.4], [0, 1, 0]), .1, 1))
    x = t(1.5); e = np.zeros(len(x)); [e.__setitem__(slice(i0, i0 + len(h)), e[i0:i0 + len(h)] + h) for i0, h in ((int((.08 + .11 * i + .03 * R.random()) * SR), np.hanning(int(.10 * SR)) * (.4 + .6 * R.random())) for i in range(11))]; ogg('carta', filtro(R.standard_normal(len(x)), 1400, 7000) * e)
    v = '/tmp/f/viento.wav'
    if os.path.exists(v): subprocess.run(['ffmpeg', '-v', 'error', '-y', '-i', v, '-ac', '1', '-c:a', 'libvorbis', '-q:a', '4', f'{D}/viento.ogg'], check=True)
