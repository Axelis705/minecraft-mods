#!/usr/bin/env python3
"""Los sonidos de la pelea del dragón a partir de grabaciones de verdad (rugidos, cadenas, vidrio, truenos, cañones, espadas al aire...).

    python3 end_update/herramientas/sonidos_reales.py [nombre...]

Las grabaciones son todas CC0 (dominio público), de OpenGameArt, tomadas de los repositorios https://github.com/zuujis-cc0/opengameart-sound-effect*
(ver CREDITOS_SONIDOS.txt). Hay que tenerlas en CC0 (variable de entorno; de fábrica /home/claude/cc0). Aquí se cortan, se hacen más graves,
se enciman y se les pone la sala: así suena algo enorme que nadie grabó tal cual. Cada sonido tiene varias versiones y el juego escoge una al
azar, para que no se oiga siempre lo mismo.
"""
import glob
import json
import os
import subprocess
import sys

import numpy as np
from scipy.signal import butter, resample_poly, sosfilt
from fractions import Fraction

SR = 44100
AQUI = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(AQUI, "..", "src", "main", "resources", "assets", "end_update")
CC0 = os.environ.get("CC0", "/home/claude/cc0")
USADOS = set()
_mem = {}


def g(nombre):
    """Una grabación, por el nombre de su archivo."""
    if nombre not in _mem:
        f = sorted(glob.glob(os.path.join(CC0, "opengameart*", "**", glob.escape(nombre)), recursive=True))[0]
        p = subprocess.run(["ffmpeg", "-v", "error", "-i", f, "-ac", "1", "-ar", str(SR), "-f", "f32le", "-"], capture_output=True).stdout
        x = np.frombuffer(p, np.float32).astype(float)
        x = filtro(x, "highpass", 28)
        _mem[nombre] = x / (np.abs(x).max() + 1e-9)
        USADOS.add(os.path.relpath(f, CC0).split(os.sep)[1])
    return _mem[nombre].copy()


def filtro(x, tipo, f, orden=2):
    f = np.clip(np.array(f, float), 15, SR / 2 - 200) / (SR / 2)
    return sosfilt(butter(orden, f, tipo, output="sos"), x)


def tomas(nombre, junta=0.12, minimo=0.15, umbral=0.05):
    """Las tomas de una grabación que trae varias seguidas con silencio en medio."""
    x = g(nombre)
    v = int(0.02 * SR)
    e = np.sqrt(np.convolve(x * x, np.ones(v) / v, "same"))
    si = e > umbral * e.max()
    b, r, i = [], [], 0
    k = np.flatnonzero(np.diff(np.concatenate([[0], si.astype(int), [0]])))
    for a, z in zip(k[::2], k[1::2]):
        if b and a - b[-1][1] < junta * SR:
            b[-1][1] = z
        else:
            b.append([a, z])
    for a, z in b:
        if z - a > minimo * SR:
            q = x[max(0, a - int(0.01 * SR)):z + int(0.05 * SR)]
            r.append(orillas(q / np.abs(q).max(), 0.004, 0.04))
    return r


def orillas(x, sube=0.004, baja=0.05):
    x = x.copy()
    a, b = min(len(x), int(sube * SR)), min(len(x), int(baja * SR))
    if a:
        x[:a] *= np.linspace(0, 1, a)
    if b:
        x[-b:] *= np.linspace(1, 0, b)
    return x


def tono(x, k):
    """Más grave y más largo (k < 1) o más agudo y más corto."""
    f = Fraction(1 / k).limit_denominator(60)
    return resample_poly(x, f.numerator, f.denominator)


def baja_de_tono(x, k0, k1):
    """El tono cambia de k0 a k1 a lo largo del sonido."""
    n = len(x)
    paso = np.linspace(k0, k1, int(n / ((k0 + k1) / 2)))
    pos = np.cumsum(paso)
    return np.interp(pos[pos < n - 1], np.arange(n), x)


def corta(x, a=0, b=None):
    return orillas(x[int(a * SR):None if b is None else int(b * SR)], 0.004, 0.06)


def mezcla(seg, *capas):
    """capas: (onda, segundo en que entra, fuerza)."""
    y = np.zeros(int(seg * SR))
    for x, t, f in capas:
        i = int(t * SR)
        n = min(len(x), len(y) - i)
        if n > 0:
            y[i:i + n] += orillas(x[:n], 0, 0.05) * f
    return y


def curva(n, *p):
    a = np.array(p, float)
    return np.interp(np.arange(n) / SR, a[:, 0], a[:, 1])


def duro(x, k=2.0):
    """Lo aprieta: más cuerpo sin subir el tope."""
    return np.tanh(x / (np.abs(x).max() + 1e-9) * k) / np.tanh(k)


def sala(x, seg=1.8, claro=2600, cuanto=0.25, sem=4):
    """El eco de la isla."""
    r = np.random.RandomState(sem)
    n = int(seg * SR)
    t = np.arange(n) / SR
    ir = filtro(r.normal(size=n) * np.exp(-t * 6.9 / seg), "lowpass", claro, 1)
    for d, f in ((0.031, 0.8), (0.067, 0.6), (0.113, 0.5), (0.190, 0.35)):
        ir[int(d * SR)] += f * np.abs(ir).max() * 6
    m = len(x) + n
    y = np.fft.irfft(np.fft.rfft(x, m) * np.fft.rfft(ir, m), m)
    y *= np.sqrt((x ** 2).sum() / ((y ** 2).sum() + 1e-9))
    s = np.zeros(m)
    s[:len(x)] = x
    return s * (1 - cuanto * 0.4) + y * cuanto


def grave(seg, f0, f1, cae):
    """El empujón que se siente en el pecho y que un micrófono casi nunca agarra."""
    t = np.arange(int(seg * SR)) / SR
    f = f1 + (f0 - f1) * np.exp(-t * 14)
    return np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-t * cae)


def al_reves(x):
    return x[::-1].copy()


# ---------------------------------------------------------------------------------------------- el dragón

def roca(k=1.0):
    return tono(g("qubodupImpactStone.flac"), 0.62 * k)


def escombro(sem, seg=1.6, n=9, k=0.7):
    r = np.random.RandomState(sem)
    a = ["bfh1_rock_falling_0%d.ogg" % i for i in (1, 2, 3, 5, 7, 8, 9)] + ["bfh1_rock_breaking_01.ogg", "bfh1_rock_breaking_02.ogg", "stones_01.ogg", "stones_02.ogg", "stones_03.ogg"]
    return mezcla(seg + 1.4, *[(tono(g(a[r.randint(len(a))]), k * r.uniform(0.75, 1.2)), seg * (i / n) ** 1.4, r.uniform(0.35, 1) * (1 - 0.6 * i / n)) for i in range(n)])


def rugido(i):
    T, S, L = tomas("troll-roars_0.ogg"), tomas("monster-snarls_0.ogg", junta=0.4), tomas("scrapped-troll-sounds.ogg")
    a, b, c = T[[4, 1, 2][i]], S[i % len(S)], L[[1, 3, 4][i % 3] % len(L)]
    x = mezcla(4.2, (baja_de_tono(a, 0.66, 0.50), 0.05, 1.0), (baja_de_tono(c, 0.52, 0.40), 0.0, 0.85), (tono(b, 0.58), 0.10, 0.55), (tono(b, 0.40), 0.18, 0.40),
               (filtro(tono(g("sfx100v2_thunder_01.ogg"), 0.8), "lowpass", 320), 0.05, 0.45))
    x = duro(x, 2.6) * curva(len(x), (0, 0.5), (0.18, 1), (2.6, 1), (3.9, 0.15), (4.2, 0))
    return sala(x, 2.6, 2200, 0.34, i)


def grunido(i):
    T, S = tomas("troll-idle-noises_0.ogg"), tomas("monster-snarl-5.ogg")
    a, b = T[(i * 2 + 1) % len(T)], S[(i * 3) % len(S)]
    x = mezcla(2.2, (baja_de_tono(corta(a, 0, 1.5), 0.66, 0.56), 0, 1.0), (tono(b, 0.55), 0.06, 0.55))
    return sala(duro(x, 2.0) * curva(len(x), (0, 1), (1.5, 1), (2.2, 0)), 1.6, 2000, 0.24, i)


def dolor(i):
    A, T = tomas("monster-snarl-attack.ogg"), tomas("troll-roars_0.ogg")
    x = mezcla(2.4, (baja_de_tono(A[(i * 2) % len(A)], 0.78, 0.50), 0, 1.0), (baja_de_tono(T[(i + 1) % len(T)], 0.80, 0.52), 0.02, 0.9))
    return sala(duro(x, 2.4) * curva(len(x), (0, 1), (1.5, 0.9), (2.3, 0)), 1.9, 2300, 0.28, i)


def muere(i):
    L, T, S = tomas("scrapped-troll-sounds.ogg"), tomas("troll-roars_0.ogg"), tomas("monster-snarls-2_0.ogg", junta=0.5)
    x = mezcla(8.0, (baja_de_tono(L[1], 0.62, 0.34), 0, 1.0), (baja_de_tono(T[4], 0.58, 0.32), 0.25, 0.9), (baja_de_tono(L[3 % len(L)], 0.46, 0.26), 3.0, 0.75), (tono(S[0], 0.45), 1.0, 0.35),
               (filtro(tono(g("rumble.wav"), 0.7), "lowpass", 200)[: int(7 * SR)], 0.5, 0.5))
    return sala(duro(x, 2.4) * curva(len(x), (0, 0.8), (0.3, 1), (4.5, 0.8), (7.9, 0)), 3.4, 1900, 0.4, 5)


def aleteo(i):
    W = tomas("wings_flap_large.flac", junta=0.05)
    x = mezcla(1.6, (tono(W[i % len(W)], 0.62 + 0.04 * i), 0, 1.0), (tono(g("dragonflap.wav"), 0.9)[: int(1.3 * SR)], 0.0, 0.8), (filtro(tono(W[(i + 1) % len(W)], 0.45), "lowpass", 900), 0.03, 0.7))
    return sala(duro(x, 1.6) * curva(len(x), (0, 1), (0.8, 0.8), (1.6, 0)), 1.0, 1800, 0.14, i)


def aire_cortado(nombre, i, k):
    q = [t for t in tomas(nombre, junta=0.05, minimo=0.06, umbral=0.12)]
    x = filtro(q[i % len(q)], "highpass", 70)
    return tono(x / np.abs(x).max(), k)


def zarpa(i):
    x = mezcla(1.1, (aire_cortado("Spear Swing.wav", i, 0.62), 0, 1.0), (aire_cortado("Katana Swing.wav", i + 1, 0.70), 0.05, 0.5), (tono(g("qubodupImpactMeat02.flac"), 0.75), 0.17, 0.9),
               (tono(g("bfh1_rock_hit_01.ogg"), 0.55), 0.17, 0.6), (tono(tomas("Seax Draw Fast.wav")[i % 2], 0.62), 0.12, 0.28))
    return sala(duro(x, 1.8), 0.7, 3200, 0.12, i)


def muerde(i):
    A = tomas("monster-snarl-attack.ogg")
    x = mezcla(1.5, (baja_de_tono(A[(i * 3 + 1) % len(A)], 0.80, 0.62), 0, 0.8), (tono(g("qubodupImpactMeat01.flac"), 0.6), 0.20, 1.0), (tono(g("wood_breaking_01.ogg"), 0.55), 0.21, 0.6),
               (tono(g("wood_slam_01.ogg"), 0.6), 0.20, 0.9), (grave(0.5, 95, 42, 9), 0.2, 0.6))
    return sala(duro(x, 2.0), 0.8, 2800, 0.14, i)


def cola(i):
    x = mezcla(2.4, (aire_cortado("Axe Swing.wav", i, 0.42), 0, 1.0), (aire_cortado("Spear Swing.wav", i + 2, 0.45), 0.08, 0.8), (roca(0.9), 0.34, 1.0), (escombro(20 + i, 0.8, 6), 0.36, 0.55),
               (grave(0.7, 90, 36, 7), 0.34, 0.8))
    return sala(duro(x, 2.0), 1.2, 2400, 0.18, i)


def pisoton(i):
    x = mezcla(2.8, (tono(g("cannon_02.ogg"), 0.62), 0, 0.8), (roca(0.8), 0, 1.0), (grave(0.8, 95, 38, 6), 0, 0.6), (escombro(30 + i, 1.0, 9), 0.05, 0.6))
    return sala(duro(x, 2.2), 1.6, 1900, 0.22, i)


def choca(i):
    x = mezcla(5.6, (tono(g("cannon_01.ogg"), 0.5), 0, 1.0), (tono(g("bang_03.ogg"), 0.6), 0.02, 0.9), (roca(0.55), 0, 1.0), (grave(1.4, 85, 32, 3.5), 0, 0.7), (escombro(41, 2.6, 22, 0.6), 0.05, 0.75),
               (filtro(tono(g("sfx100v2_thunder_01.ogg"), 0.75), "lowpass", 420), 0.1, 0.6), (tono(g("wood_breaking_01.ogg"), 0.4), 0.04, 0.5))
    return sala(duro(x, 2.6) * curva(len(x), (0, 1), (3.4, 0.7), (5.6, 0)), 2.6, 2000, 0.3, i)


def picada(i):
    P, T = tomas("Scythian Recurve Heavy Arrow Pass.wav", junta=0.02, minimo=0.2, umbral=0.12), tomas("troll-roars_0.ogg")
    n = int(3.4 * SR)
    v = filtro(np.tile(g("whoosh2_0.wav"), 2)[:n], "bandpass", (180, 2600)) * curva(n, (0, 0), (0.4, 0.25), (2.0, 1), (2.7, 0.5), (3.4, 0)) ** 1.5
    x = mezcla(3.6, (v / np.abs(v).max(), 0, 0.9), (baja_de_tono(T[4], 0.85, 0.52), 0.35, 0.75), (tono(P[0], 0.4), 1.5, 0.6), (tono(tomas("wings_flap_large.flac", junta=0.05)[0], 0.5), 0.0, 0.8))
    return sala(duro(x, 1.9) * curva(len(x), (0, 1), (2.7, 0.9), (3.6, 0)), 2.0, 2400, 0.26, i)


def llama(i):
    f = g("LEGIT_FIR_Fire_Staff 22-Audio.wav")[int(0.5 * SR):]
    a = tomas("LEGIT_FIR_Fire_Staff 11-Audio.wav")[0]
    n = int(3.0 * SR)
    x = mezcla(3.2, (tono(a, 0.6), 0, 1.0), (f[:n] / np.abs(f[:n]).max() * curva(n, (0, 0.2), (0.35, 1), (2.3, 1), (3.0, 0)), 0.05, 1.0), (filtro(tono(f, 0.55)[:n], "lowpass", 500) * curva(n, (0, 0), (0.3, 1), (2.4, 0.9), (3, 0)), 0, 0.8),
               (tono(tomas("troll-idle-noises_0.ogg")[4], 0.55)[: int(2.2 * SR)], 0.0, 0.35))
    return sala(duro(x, 1.8), 1.2, 2600, 0.14, i)


# ---------------------------------------------------------------------------------------------- la cadena

def eslabones(i, seg, n, k=0.6, sem=0):
    r = np.random.RandomState(100 + sem + i)
    a = ["chain_01.ogg", "chain_02.ogg", "chain_03.ogg", "metal_hit_02.ogg", "bfh1_metal_falling_03.ogg", "bfh1_metal_hit_04.ogg", "keys_02.ogg"]
    return mezcla(seg + 0.8, *[(tono(g(a[r.randint(len(a))]), k * r.uniform(0.7, 1.15)), seg * j / n + r.uniform(0, 0.04), r.uniform(0.35, 1)) for j in range(n)])


def winch(i):
    return tomas("winch - Marker #%d.wav" % (8, 9, 5)[i % 3], junta=0.5)[0]


def cadena_toma(i):
    return sala(duro(mezcla(1.2, (eslabones(i, 0.35, 5, 0.62), 0, 1.0), (tono(g("metal_slam_01.ogg"), 0.8), 0.02, 0.7)), 1.6), 0.6, 4200, 0.10, i)


def cadena_arrastra(i):
    d = g("DraggingMetallicObject.ogg")
    return mezcla(1.0, (orillas(tono(d[int((0.4 + i) * SR):int((1.1 + i) * SR)], 0.8), 0.05, 0.2), 0, 0.8), (eslabones(i, 0.5, 5, 0.6, 7), 0, 0.6))


def cadena_tensa(i):
    x = mezcla(1.7, (tono(winch(i), 0.8)[: int(1.3 * SR)], 0, 0.9), (filtro(tono(g("wood_squeak_01.ogg"), 0.35), "lowpass", 1800), 0.1, 0.7), (tono(g("metal_sheet_06.ogg"), 0.45), 0.3, 0.6))
    return sala(duro(x, 1.8) * curva(len(x), (0, 0.5), (1.1, 1), (1.7, 0)), 0.8, 3000, 0.14, i)


def cadena_tiron(i):
    x = mezcla(1.6, (tono(g("metal_slam_01.ogg"), 0.55), 0, 1.0), (tono(g("bfh1_metal_hit_05.ogg"), 0.5), 0, 0.9), (eslabones(i, 0.4, 6, 0.5, 3), 0.02, 0.8), (grave(0.5, 110, 45, 9), 0, 0.7))
    return sala(duro(x, 2.0), 0.9, 3000, 0.16, i)


def cadena_enreda(i):
    x = mezcla(2.8, (tono(winch(1), 0.7)[: int(1.9 * SR)], 0, 0.8), (eslabones(i, 1.4, 16, 0.55, 5), 0, 0.9), (tono(g("metal_slam_01.ogg"), 0.45), 1.45, 1.0), (roca(0.9), 1.45, 0.7), (grave(0.7, 90, 38, 7), 1.45, 0.7))
    return sala(duro(x, 1.9), 1.2, 2800, 0.18, i)


def cadena_rompe(i):
    x = mezcla(2.8, (tono(g("bfh1_metal_hit_05.ogg"), 0.4), 0, 1.0), (tono(g("cannon_03.ogg"), 0.8), 0, 0.8), (eslabones(i, 1.3, 14, 0.62, 9), 0.05, 0.9), (tono(g("bfh1_metal_falling_01.ogg"), 0.7), 0.35, 0.7),
               (grave(0.6, 120, 40, 8), 0, 0.8))
    return sala(duro(x, 2.0), 1.4, 3400, 0.2, i)


def cadena_latigo(i):
    """Las tres líneas del piso: la cadena corta el aire, truena y se estrella contra la piedra."""
    truena = filtro(g("shot_02.ogg"), "highpass", 700)
    x = mezcla(1.9, (aire_cortado("Axe Swing.wav", i + 1, 0.50), 0, 0.8), (aire_cortado("Katana Swing.wav", i, 0.55), 0.06, 0.6), (truena / np.abs(truena).max(), 0.20, 0.55), (tono(g("metal_slam_01.ogg"), 0.7), 0.21, 0.9),
               (roca(1.1), 0.21, 1.0), (eslabones(i, 0.45, 7, 0.6, 13), 0.16, 0.8), (escombro(60 + i, 0.5, 5, 0.9), 0.24, 0.4), (grave(0.5, 110, 40, 9), 0.21, 0.8))
    return sala(duro(x, 2.0), 1.0, 3200, 0.16, i)


# ---------------------------------------------------------------------------------------------- cristales

def repique(i, k=0.5, n=4, sem=0):
    """Vidrio que se queda sonando."""
    r = np.random.RandomState(200 + sem + i)
    a = ["sfx100v2_glass_01.ogg", "sfx100v2_glass_02.ogg", "sfx100v2_glass_05.ogg", "glass_02.ogg", "GemDink.ogg", "bfh1_glass_hit_01.ogg"]
    return mezcla(1.8, *[(tono(g(a[r.randint(len(a))]), k * r.uniform(0.7, 1.3)), j * 0.045, r.uniform(0.4, 1)) for j in range(n)])


def cristal_lanza(i):
    P = tomas("Scythian Recurve Arrow Passby.wav", junta=0.02, minimo=0.06, umbral=0.12)
    C = tomas("Crossbow Shoot.wav", minimo=0.04)
    x = mezcla(1.6, (tono(C[i % len(C)], 0.55), 0, 0.9), (tono(P[i % len(P)], 0.62), 0.03, 0.9), (repique(i, 0.62, 3, 1), 0, 0.6), (aire_cortado("Spear Swing.wav", i, 0.7), 0, 0.7))
    return sala(duro(x, 1.7), 1.2, 4200, 0.2, i)


def cristal_clava(i):
    x = mezcla(1.8, (roca(1.15), 0, 1.0), (repique(i, 0.48, 4, 2), 0, 0.8), (tono(g("bfh1_glass_breaking_0%d.ogg" % (i + 1)), 0.6), 0.01, 0.55), (grave(0.35, 130, 50, 12), 0, 0.6), (escombro(70 + i, 0.4, 4, 1.0), 0.05, 0.35))
    return sala(duro(x, 1.8), 1.0, 4200, 0.16, i)


def cristal_brota(i):
    x = mezcla(1.7, (tono(g("bfh1_rock_breaking_0%d.ogg" % (i + 1)), 0.7), 0, 1.0), (tono(g("bfh1_glass_falling_0%d.ogg" % (i + 1)), 0.55), 0.05, 0.6), (repique(i, 0.42, 5, 3), 0.06, 0.7), (grave(0.3, 90, 55, 10), 0, 0.5))
    return sala(duro(x, 1.7), 1.0, 4000, 0.16, i)


def cristal_rompe(i):
    x = mezcla(1.8, (tono(g("bfh1_glass_breaking_0%d.ogg" % (3, 4, 6)[i]), 0.72), 0, 1.0), (tono(g("bfh1_glass_falling_0%d.ogg" % (i + 1)), 0.8), 0.12, 0.6), (repique(i, 0.7, 4, 4), 0.02, 0.5))
    return sala(duro(x, 1.6), 0.9, 5200, 0.14, i)


def cristal_canta(i):
    """Los del cielo, que lo están curando: un vidrio que vibra."""
    a = tono(g("sfx100v2_glass_01.ogg"), 0.30)
    x = mezcla(3.0, (a, 0, 1.0), (tono(g("sfx100v2_glass_01.ogg"), 0.45), 0.35, 0.7), (tono(g("bell_03.ogg"), 0.30), 0.1, 0.4), (al_reves(tono(g("sfx100v2_glass_02.ogg"), 0.4)), 0.7, 0.4))
    return sala(x, 2.8, 5000, 0.6, i)


# ---------------------------------------------------------------------------------------------- rayo y supernova

def rayo_carga(i):
    e = g("ElectricSpark.ogg")
    n = int(1.6 * SR)
    r = filtro(np.tile(g("FieryBeam.ogg"), 1)[:n], "bandpass", (90, 3000)) * curva(n, (0, 0), (1.3, 1), (1.6, 0.6)) ** 2
    x = mezcla(1.9, (al_reves(tono(e, 1.3))[: int(1.6 * SR)], 0, 0.7), (r / np.abs(r).max(), 0, 0.9), (al_reves(tono(g("LightningStrike.ogg"), 1.6)), 0.0, 0.5))
    return sala(duro(x, 1.8), 1.0, 3800, 0.18, i)


def rayo_dispara(i):
    b = g("FieryBeam.ogg")
    n = int(4.7 * SR)
    b = b[:n] * curva(n, (0, 1), (0.4, 0.85), (4.1, 0.85), (4.7, 0))
    l = filtro(g("Laser3.ogg")[:n], "highpass", 60) * curva(n, (0, 1), (4.0, 0.9), (4.7, 0))
    x = mezcla(5.2, (tono(g("LightningStrike.ogg"), 0.7), 0, 1.0), (tono(g("cannon_01.ogg"), 0.7), 0, 0.7), (b / np.abs(b).max(), 0.05, 0.9), (l / np.abs(l).max(), 0.05, 0.6), (grave(0.8, 100, 36, 5), 0, 0.8))
    return sala(duro(x, 2.0), 1.4, 3000, 0.2, i)


def rayo_golpe(i):
    x = mezcla(3.4, (g("LightningStrike.ogg"), 0, 1.0), (g("shot_0%d.ogg" % (i + 1)), 0, 0.6), (tono(g("sfx100v2_thunder_01.ogg"), 0.95), 0.05, 0.7), (roca(0.9), 0.01, 0.5), (grave(0.8, 95, 34, 5), 0, 0.8))
    return sala(duro(x, 2.2) * curva(len(x), (0, 1), (1.6, 0.6), (3.4, 0)), 1.8, 3000, 0.24, i)


def nova_carga(i):
    """Doce segundos: crece sin parar hasta que estalla."""
    seg = 12.0
    n = int(seg * SR)
    r = np.tile(g("rumble.wav"), 2)
    r = np.interp(np.cumsum(np.linspace(0.55, 1.5, n)), np.arange(len(r)), r)
    v = np.tile(g("whoosh2_0.wav"), 6)
    v = filtro(np.interp(np.cumsum(np.linspace(0.6, 2.2, n)), np.arange(len(v)), v), "bandpass", (200, 5000))
    f = np.tile(g("FieryBeam.ogg"), 4)
    f = np.interp(np.cumsum(np.linspace(0.45, 1.25, n)), np.arange(len(f)), f)
    k = curva(n, (0, 0.10), (3, 0.22), (7, 0.45), (10.5, 0.85), (11.8, 1.0), (12, 0.2))
    x = r / np.abs(r).max() * k + v / np.abs(v).max() * k ** 1.6 * 0.7 + f / np.abs(f).max() * k ** 1.3 * 0.7
    # latidos que se van juntando, y al final todo se va para adentro
    t, paso = 0.4, 1.15
    while t < 11.6:
        p = mezcla(0.8, (grave(0.7, 70, 34, 7), 0, 1.0), (tono(roca(0.6), 0.8), 0, 0.35))
        a = int(t * SR)
        m = min(len(p), n - a)
        x[a:a + m] += p[:m] * (0.3 + 0.7 * t / 12)
        t += paso
        paso = max(0.22, paso * 0.90)
    z = al_reves(tono(g("LightningStrike.ogg"), 1.1))
    z = z[-int(2.4 * SR):]
    x[n - len(z):] += z * 0.9
    return duro(x, 1.7) * curva(n, (0, 0), (0.3, 1), (11.95, 1), (12, 0))


def nova_estalla(i):
    vidrios = mezcla(4.5, *[(tono(g("bfh1_glass_breaking_0%d.ogg" % (1 + j % 6)), 0.45 + 0.05 * (j % 5)), 0.15 + j * 0.14, 0.8 * 0.93 ** j) for j in range(22)])
    v = filtro(np.tile(g("whoosh2_0.wav"), 2)[: int(5 * SR)], "bandpass", (90, 2400))
    v = v / np.abs(v).max() * curva(len(v), (0, 1), (1.0, 0.9), (3.5, 0.3), (5, 0))
    x = mezcla(8.0, (tono(g("cannon_01.ogg"), 0.38), 0, 1.0), (tono(g("LightningStrike.ogg"), 0.55), 0, 1.0), (tono(g("bang_03.ogg"), 0.42), 0.02, 1.0), (grave(3.0, 90, 28, 1.6), 0, 0.8), (v, 0.1, 0.8), (vidrios, 0.2, 0.35),
               (tono(g("sfx100v2_thunder_01.ogg"), 0.7), 0.5, 0.8), (escombro(80, 3.5, 24, 0.55), 0.6, 0.4))
    return sala(duro(x, 3.0) * curva(len(x), (0, 1), (2.5, 0.85), (6, 0.35), (8, 0)), 4.0, 2400, 0.36, i)


def nova_onda(i):
    x = mezcla(1.8, (aire_cortado("Axe Swing.wav", i, 0.30), 0, 1.0), (tono(tomas("wings_flap_large.flac", junta=0.05)[i % 3], 0.5), 0, 0.8), (grave(0.9, 75, 34, 5), 0, 0.8), (repique(i, 0.4, 3, 6), 0.02, 0.3))
    return sala(duro(x, 1.8), 1.4, 2400, 0.22, i)


# ---------------------------------------------------------------------------------------------- la campana

def bronce(k, seg, sem=0):
    a = tono(g("gong_02.ogg"), 0.42 * k)
    b = tono(g("gong_01.ogg"), 0.36 * k)
    return mezcla(seg, (a, 0, 1.0), (b, 0, 0.6), (tono(g("metal_10.ogg"), 0.40 * k), 0, 0.7), (tono(g("bell_03.ogg"), 0.22 * k), 0, 0.35), (tono(g("metal_slam_01.ogg"), 0.8), 0, 0.35))


def campana_toque(i):
    x = bronce(1.0 - 0.04 * i, 5.0)
    return sala(x, 5.5, 2600, 0.75, i)


def campana_sorda(i):
    return sala(duro(mezcla(0.9, (tono(g("metal_04.ogg"), 0.55), 0, 1.0), (tono(g("wood_slam_01.ogg"), 0.7), 0, 0.5)), 1.4), 0.6, 2200, 0.12, i)


def campana_rompe(i):
    x = mezcla(5.0, (bronce(0.8, 4.5), 0, 1.0), (tono(g("bfh1_metal_hit_05.ogg"), 0.45), 0, 0.9), (tono(g("cannon_02.ogg"), 0.7), 0, 0.8), (eslabones(0, 1.6, 14, 0.5, 21), 0.1, 0.6), (tono(g("bfh1_metal_falling_01.ogg"), 0.5), 0.5, 0.6),
               (escombro(90, 1.6, 10, 0.7), 0.2, 0.5))
    return sala(duro(x, 2.2), 3.0, 2800, 0.32, i)


def aviso(i):
    """Sale el letrero: cuidado."""
    x = mezcla(1.8, (bronce(1.5, 1.6), 0, 0.8), (bronce(1.5, 1.6), 0.20, 1.0), (tono(g("sfx100v2_glass_01.ogg"), 0.6), 0.2, 0.3))
    return sala(duro(x, 1.4) * curva(len(x), (0, 1), (0.9, 0.8), (1.8, 0)), 1.2, 4200, 0.2, i)


# nombre: (función, cuántas versiones, a cuántos bloques se oye, qué tan fuerte queda el pico)
SONIDOS = {
    "dragon.rugido": (rugido, 3, 160, 0.98), "dragon.grunido": (grunido, 4, 160, 0.9), "dragon.dolor": (dolor, 3, 160, 0.95), "dragon.muere": (muere, 1, 160, 0.98), "dragon.aleteo": (aleteo, 3, 40, 0.85),
    "dragon.zarpa": (zarpa, 3, 40, 0.9), "dragon.muerde": (muerde, 3, 40, 0.95), "dragon.cola": (cola, 2, 40, 0.95), "dragon.pisoton": (pisoton, 2, 60, 0.98), "dragon.choca": (choca, 1, 160, 0.98),
    "dragon.picada": (picada, 1, 160, 0.92), "dragon.llama": (llama, 1, 60, 0.92),
    "cadena.toma": (cadena_toma, 2, 40, 0.85), "cadena.arrastra": (cadena_arrastra, 3, 40, 0.6), "cadena.tensa": (cadena_tensa, 2, 40, 0.85), "cadena.tiron": (cadena_tiron, 2, 40, 0.92),
    "cadena.enreda": (cadena_enreda, 1, 60, 0.92), "cadena.rompe": (cadena_rompe, 1, 80, 0.92), "cadena.latigo": (cadena_latigo, 3, 48, 0.92),
    "cristal.lanza": (cristal_lanza, 3, 90, 0.85), "cristal.clava": (cristal_clava, 3, 40, 0.92), "cristal.brota": (cristal_brota, 3, 40, 0.88), "cristal.rompe": (cristal_rompe, 3, 40, 0.8), "cristal.canta": (cristal_canta, 2, 90, 0.7),
    "rayo.carga": (rayo_carga, 1, 160, 0.88), "rayo.dispara": (rayo_dispara, 1, 160, 0.92), "rayo.golpe": (rayo_golpe, 3, 160, 0.95),
    "nova.carga": (nova_carga, 1, 200, 0.92), "nova.estalla": (nova_estalla, 1, 200, 0.99), "nova.onda": (nova_onda, 2, 40, 0.88),
    "campana.toque": (campana_toque, 2, 160, 0.92), "campana.sorda": (campana_sorda, 2, 40, 0.8), "campana.rompe": (campana_rompe, 1, 160, 0.97), "aviso": (aviso, 1, 40, 0.8),
}


# Qué tan fuerte queda todo junto a los sonidos de Minecraft (Axelis: «los ataques suenan muy fuerte»). Va en la grabación y no en sounds.json: el
# juego recorta a 1 lo que pasa de ahí, y casi todos se piden a más de 1 para que se oigan de lejos.
FUERZA, SENALES = 0.45, {"dragon/rugido": 0.6, "dragon/muere": 0.6, "nova/estalla": 0.62, "nova/carga": 0.55, "campana/toque": 0.6, "campana/rompe": 0.55, "aviso": 0.6}


def guarda(ruta, x, pico):
    tope = next((v for k, v in SENALES.items() if ruta.startswith(k)), FUERZA)
    x = filtro(x, "highpass", 26)
    fin = np.flatnonzero(np.abs(x) > 0.0015 * np.abs(x).max())[-1] + 1
    x = orillas(x[:fin], 0.002, 0.08)
    # que se oiga igual de fuerte en unas bocinas chicas: se mide sin los graves que casi nadie alcanza a oír, y lo que sobra se redondea
    x = x / np.abs(x).max()
    m, v = filtro(x, "highpass", 160) ** 2, int(0.3 * SR)
    fuerza = np.sqrt(np.convolve(m, np.ones(v) / v, "same").max())
    k = np.clip((0.30 if pico > 0.93 else 0.22 if pico > 0.84 else 0.15) / fuerza, 0.5, 2.6)
    x = np.tanh(x * k * 1.05) / max(1e-9, np.tanh(k * 1.05)) * pico if k > 1 else x * pico * k ** 0.5
    x = x * tope
    f = os.path.join(RES, "sounds", *ruta.split("/")) + ".ogg"
    os.makedirs(os.path.dirname(f), exist_ok=True)
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "f32le", "-ar", str(SR), "-ac", "1", "-i", "-", "-c:a", "libvorbis", "-q:a", "4", f], input=x.astype(np.float32).tobytes(), check=True)
    return len(x) / SR


def main():
    cuales = sys.argv[1:] or list(SONIDOS)
    sj = os.path.join(RES, "sounds.json")
    d = json.load(open(sj, encoding="utf8"))
    for n in cuales:
        f, cuantas, lejos, pico = SONIDOS[n]
        base = n.replace(".", "/")
        for viejo in glob.glob(os.path.join(RES, "sounds", *base.split("/")) + "*.ogg"):
            os.remove(viejo)
        l = []
        for i in range(cuantas):
            r = base + ("" if cuantas == 1 else "_%d" % (i + 1))
            s = guarda(r, f(i), pico)
            l.append({"name": "end_update:" + r, "attenuation_distance": lejos})
            print("%-22s %.2f s" % (r, s))
        d[n] = {"sounds": l, "subtitle": "end_update.sonido." + n}
    json.dump(d, open(sj, "w", encoding="utf8"), indent=1, ensure_ascii=False)
    if not sys.argv[1:]:
        with open(os.path.join(AQUI, "CREDITOS_SONIDOS.txt"), "w", encoding="utf8") as c:
            c.write("Grabaciones CC0 (dominio público) de https://opengameart.org usadas para armar los sonidos del dragón:\n\n")
            for u in sorted(USADOS):
                c.write("https://opengameart.org/content/%s\n" % u)


if __name__ == "__main__":
    main()
