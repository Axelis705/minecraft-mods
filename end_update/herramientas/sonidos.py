#!/usr/bin/env python3
"""Los sonidos de la pelea del dragón, hechos desde cero (nada grabado ni tomado de otro lado).

    python3 end_update/herramientas/sonidos.py [nombre...]

Cada uno es una función que devuelve una onda; al final se normaliza y se guarda en ogg, en un solo canal (así el juego los coloca en el
espacio). El rugido: un tren de pulsos grave que tiembla, por filtros que imitan una garganta, con aire y arena encima.
"""
import os
import subprocess
import sys

import numpy as np
from scipy.signal import butter, fftconvolve, lfilter, sosfilt

SR = 44100
rng = np.random.RandomState(77)
SAL = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "end_update", "sounds")


def T(s):
    return np.arange(int(s * SR)) / SR


def ruido(n):
    return rng.normal(size=n)


def filtro(x, tipo, f, orden=2):
    f = np.clip(np.array(f, float), 15, SR / 2 - 100) / (SR / 2)
    return sosfilt(butter(orden, f, tipo, output="sos"), x)


def reso(x, f, q):
    """Un tubo que resuena en f."""
    w = 2 * np.pi * f / SR
    r = np.exp(-np.pi * f / q / SR)
    return lfilter([1 - r], [1, -2 * r * np.cos(w), r * r], x)


def curva(t, *p):
    a = np.array(p, float)
    return np.interp(t, a[:, 0], a[:, 1])


def lento(n, hz, sem=0):
    """Azar suave (para que nada suene perfecto)."""
    r = np.random.RandomState(sem)
    k = int(n / SR * hz) + 4
    return np.interp(np.arange(n) / SR * hz, np.arange(k), r.uniform(-1, 1, k))


def sala(x, seg=1.6, claro=3500, cuanto=0.35, sem=4):
    r = np.random.RandomState(sem)
    # (que la parte seca no se corte de golpe)
    k = min(len(x), int(0.25 * SR))
    x = x.copy()
    x[-k:] *= np.linspace(1, 0, k) ** 1.5
    n = int(seg * SR)
    ir = filtro(r.normal(size=n) * np.exp(-np.arange(n) / SR * 6.9 / seg), "lowpass", claro, 1)
    ir[: int(0.012 * SR)] *= 0
    ir /= np.sqrt((ir ** 2).sum())
    m = fftconvolve(x, ir)
    y = np.zeros(max(len(m), len(x)))
    y[: len(x)] += x
    y[: len(m)] += m * cuanto
    return y


def garganta(t, tono, formantes, arena=0.5, aire=0.3, sem=0):
    """tono: Hz en el tiempo; formantes: [(f, q, cuánto)] con f fija o en el tiempo."""
    n = len(t)
    f = tono * (1 + 0.05 * lento(n, 24, sem) + 0.03 * lento(n, 61, sem + 1))
    fase = np.cumsum(f) / SR
    p = fase % 1.0
    pulso = np.where(p < 0.62, np.abs(np.sin(np.pi * p / 0.62)) ** 1.5, 0) - 0.42
    sub = np.sin(np.pi * fase) * 0.6                                   # una octava abajo: el pecho
    amp = 1 + arena * lento(n, 95, sem + 2) + arena * 0.7 * lento(n, 38, sem + 3)
    x = (pulso + sub) * np.clip(amp, 0, 3) + ruido(n) * aire * (0.4 + 0.6 * (p < 0.4))
    y = np.zeros(n)
    for f0, q, k in formantes:
        if np.ndim(f0) == 0:
            y += reso(x, f0, q) * k
        else:
            # formante que se mueve: por pedazos con cruces suaves
            m, paso = 2048, 1024
            v = np.hanning(m + 1)[:-1]
            for i in range(0, n - m, paso):
                y[i: i + m] += reso(np.concatenate([x[max(0, i - 1500): i], x[i: i + m]]), float(f0[i + m // 2]), q)[-m:] * v * k
    return np.tanh(y / (np.std(y) + 1e-9) * 0.9)


def env(t, sube, dura, baja, forma=1.4):
    return np.clip(t / sube, 0, 1) * np.where(t < dura, 1, np.exp(-np.maximum(0, t - dura) / baja) ** forma)


def golpe(seg=0.5, f0=110, f1=38, rapido=22, cae=9):
    t = T(seg)
    return np.sin(2 * np.pi * (f1 * t + (f0 - f1) / rapido * (1 - np.exp(-t * rapido)))) * np.exp(-t * cae)


def pon(x, y, seg, cuanto=1.0):
    """Suma y a x empezando en ese segundo."""
    x = x.copy()
    i = int(seg * SR)
    m = min(len(y), len(x) - i)
    x[i: i + m] += y[:m] * cuanto
    return x


# ------------------------------------------------------------------------------------------------ el dragón
def dragon_rugido():
    t = T(3.4)
    tono = curva(t, (0, 62), (0.25, 104), (0.9, 122), (1.8, 96), (2.8, 58), (3.4, 40))
    a = garganta(t, tono, [(curva(t, (0, 300), (0.4, 640), (1.4, 720), (3.4, 280)), 4.5, 1.0), (curva(t, (0, 900), (0.5, 1350), (3.4, 800)), 6, 0.55), (2600, 7, 0.14), (150, 3, 0.9)], 0.75, 0.16, 1)
    b = garganta(t, tono * 1.49, [(980, 5, 1), (1900, 6, 0.6), (3400, 8, 0.18)], 0.9, 0.22, 9)
    e = env(t, 0.16, 1.9, 0.55)
    x = (a * 0.8 + b * 0.36) * e + filtro(ruido(len(t)), "bandpass", [900, 4200]) * 0.035 * e
    x += np.sin(2 * np.pi * np.cumsum(tono * 0.5) / SR) * 0.35 * e
    return sala(np.tanh(x * 1.5), 2.4, 2600, 0.42)


def dragon_grunido():
    t = T(1.5)
    tono = curva(t, (0, 50), (0.3, 66), (0.9, 54), (1.5, 36))
    return sala(garganta(t, tono, [(330, 4, 1), (760, 5, 0.5), (130, 3, 0.9)], 0.9, 0.4, 21) * env(t, 0.12, 0.8, 0.25), 1.2, 1800, 0.25)


def dragon_dolor():
    t = T(1.5)
    tono = curva(t, (0, 150), (0.12, 236), (0.5, 190), (1.5, 70))
    return sala(garganta(t, tono, [(curva(t, (0, 800), (0.2, 1250), (1.5, 420)), 4.5, 1), (2300, 6, 0.4), (190, 3, 0.5)], 0.6, 0.25, 33) * env(t, 0.03, 0.55, 0.35), 1.6, 3000, 0.35)


def dragon_muere():
    t = T(6.2)
    tono = curva(t, (0, 90), (0.4, 150), (1.6, 118), (3.2, 70), (4.6, 44), (6.2, 26))
    a = garganta(t, tono, [(curva(t, (0, 500), (0.6, 900), (3, 460), (6.2, 190)), 4.5, 1), (1500, 6, 0.35), (120, 3, 0.9)], 0.8, 0.25, 41)
    return sala(np.tanh(a * env(t, 0.1, 3.6, 0.9) * (1 + 0.4 * lento(len(t), 5, 7))), 3.0, 2200, 0.55)


def dragon_aleteo():
    t = T(0.75)
    e = np.exp(-((t - 0.20) / 0.13) ** 2) + 0.35 * np.exp(-((t - 0.46) / 0.12) ** 2)
    x = filtro(ruido(len(t)), "lowpass", 520, 2) * e * 2.2 + filtro(ruido(len(t)), "bandpass", [700, 2600]) * e ** 2 * 0.35
    return pon(x, golpe(0.4, 70, 34, 12, 11), 0.13, 0.8)


def dragon_zarpa():
    t = T(0.42)
    x = filtro(ruido(len(t)), "bandpass", [1200, 6500]) * np.exp(-((t - 0.09) / 0.045) ** 2)
    for d in (0.13, 0.155, 0.18):
        x = pon(x, filtro(ruido(int(0.1 * SR)), "bandpass", [2500, 9000]) * np.exp(-T(0.1) * 60), d, 0.8)
    return pon(x, golpe(0.25, 160, 60, 40, 18), 0.13, 0.7)


def dragon_muerde():
    t = T(0.7)
    x = garganta(t, curva(t, (0, 70), (0.7, 45)), [(420, 4, 1), (160, 3, 1)], 0.9, 0.5, 51) * env(t, 0.02, 0.2, 0.12) * 0.5
    m = T(0.12)
    for d, k in ((0.10, 0.6), (0.135, 0.42)):
        x = pon(x, sum(np.sin(2 * np.pi * f * m) * np.exp(-m * q) for f, q in ((1480, 60), (2210, 80), (3170, 95), (640, 45))) + ruido(len(m)) * np.exp(-m * 130), d, k)
    return sala(pon(x, golpe(0.45, 130, 45, 30, 12), 0.1), 0.7, 2500, 0.2)


def dragon_cola():
    t = T(0.8)
    x = filtro(ruido(len(t)), "bandpass", [250, 1500]) * np.exp(-((t - 0.16) / 0.09) ** 2) * 1.6
    return sala(pon(pon(x, golpe(0.55, 120, 36, 24, 8), 0.2, 1.1), piedras(0.5, 26), 0.22, 0.6), 0.9, 1800, 0.25)


def piedras(seg, n, sem=3, grave=350, agudo=2400):
    r = np.random.RandomState(sem)
    x = np.zeros(int(seg * SR))
    for _ in range(n):
        i = int(r.uniform(0, 0.75) ** 1.6 * len(x))
        m = T(0.05 + 0.05 * r.rand())
        c = filtro(r.normal(size=len(m)), "bandpass", sorted([r.uniform(grave, 900), r.uniform(1000, agudo)])) * np.exp(-m * r.uniform(35, 80)) * r.uniform(0.3, 1)
        k = min(len(m), len(x) - i)
        x[i: i + k] += c[:k]
    return x


def dragon_pisoton():
    t = T(1.1)
    return sala(golpe(1.1, 105, 30, 14, 5) * 1.2 + piedras(1.1, 60, 5) * 0.8 + filtro(ruido(len(t)), "lowpass", 260) * np.exp(-t * 7), 1.4, 1500, 0.3)


def dragon_choca():
    t = T(2.2)
    x = golpe(2.2, 95, 24, 9, 2.6) * 1.3 + piedras(2.2, 150, 6, 200, 2000) + filtro(ruido(len(t)), "lowpass", 180) * np.exp(-t * 2.6) * 1.6
    return sala(np.tanh(x * 1.3), 2.6, 1300, 0.45)


def dragon_picada():
    t = T(1.9)
    f = curva(t, (0, 320), (1.0, 900), (1.35, 1500), (1.9, 420))
    x = np.zeros(len(t))
    m = 2048
    v = np.hanning(m + 1)[:-1]
    n = ruido(len(t))
    for i in range(0, len(t) - m, m // 2):
        c = f[i + m // 2]
        x[i: i + m] += filtro(n[max(0, i - 600): i + m], "bandpass", [c * 0.7, c * 1.5])[-m:] * v
    g = garganta(t, curva(t, (0, 80), (1.2, 150), (1.9, 90)), [(900, 5, 1), (1900, 6, 0.5)], 0.7, 0.5, 61)
    return sala((x * 1.6 + g * 0.35) * curva(t, (0, 0), (0.9, 0.7), (1.3, 1), (1.9, 0)), 1.2, 3000, 0.3)


def dragon_llama():
    t = T(2.4)
    n = len(t)
    x = filtro(ruido(n), "bandpass", [160, 1100]) * 1.4 + filtro(ruido(n), "highpass", 2200) * 0.22 * (1 + lento(n, 30, 5))
    x *= 1 + 0.45 * lento(n, 17, 8)
    c = np.zeros(n)
    r = np.random.RandomState(9)
    for i in r.randint(0, n - 900, 130):
        c[i: i + 400] += r.normal(size=400) * np.exp(-np.arange(400) / 45) * r.uniform(0.2, 0.9)
    return (x + filtro(c, "bandpass", [900, 5000]) * 0.7) * env(t, 0.16, 1.85, 0.16)


# ------------------------------------------------------------------------------------------------ la cadena
def eslabon(t, f, sem=0, cae=11):
    """Un golpe de hierro: parciales que no son múltiplos."""
    r = np.random.RandomState(sem)
    return sum(np.sin(2 * np.pi * f * k * (1 + r.uniform(-0.01, 0.01)) * t + r.rand() * 6) * a * np.exp(-t * cae * d) for k, a, d in
               ((1, 1, 1), (2.32, 0.7, 1.5), (3.71, 0.5, 2.1), (5.18, 0.38, 2.8), (6.93, 0.25, 3.6), (8.9, 0.15, 5))) + r.normal(size=len(t)) * np.exp(-t * 240) * 0.8


def tintineo(seg, n, f=(420, 900), sem=1, desde=0.0, hasta=0.8, cae=16):
    r = np.random.RandomState(sem)
    x = np.zeros(int(seg * SR))
    for k in range(n):
        i = int((desde + (hasta - desde) * (k + r.rand() * 0.8) / n) * len(x))
        t = T(0.35)
        y = eslabon(t, r.uniform(*f), sem * 100 + k, cae) * r.uniform(0.35, 1)
        m = min(len(t), len(x) - i)
        x[i: i + m] += y[:m]
    return x


def cadena_toma():
    return sala(tintineo(0.9, 7, (330, 720), 2, 0, 0.45), 0.9, 4000, 0.22)


def cadena_arrastra():
    return filtro(tintineo(0.4, 5, (300, 560), 3, 0, 0.6, 26), "lowpass", 3200) + piedras(0.4, 12, 8) * 0.35


def cadena_tensa():
    t = T(1.15)
    f = curva(t, (0, 90), (1.15, 175))
    x = garganta(t, f, [(700, 9, 1), (1450, 11, 0.8), (2700, 12, 0.5)], 0.95, 0.12, 71) * curva(t, (0, 0), (0.15, 0.6), (1.0, 1), (1.15, 0))
    return x * 0.8 + tintineo(1.15, 9, (500, 900), 6, 0, 0.9, 30) * 0.4


def cadena_tiron():
    t = T(1.0)
    return sala(eslabon(t, 236, 4, 7) + eslabon(t, 331, 5, 9) * 0.8 + golpe(1.0, 150, 48, 30, 9) * 1.2, 1.2, 3500, 0.3)


def cadena_enreda():
    x = tintineo(1.9, 22, (260, 640), 9, 0, 0.55, 10)
    x = pon(x, eslabon(T(1.0), 172, 14, 4) * 1.4 + golpe(1.0, 120, 34, 18, 5) * 1.5, 0.85)
    return sala(x, 2.0, 3000, 0.4)


def cadena_rompe():
    t = T(1.6)
    x = eslabon(t, 205, 21, 4) * 1.3 + eslabon(t, 411, 22, 6) + ruido(len(t)) * np.exp(-t * 60) * 1.4 + golpe(1.6, 170, 40, 26, 6)
    return sala(x + tintineo(1.6, 16, (500, 1300), 23, 0.08, 0.7, 12) * 0.7, 2.0, 4500, 0.4)


def cadena_latigo():
    t = T(0.7)
    x = filtro(ruido(len(t)), "bandpass", [600, 3200]) * np.exp(-((t - 0.10) / 0.05) ** 2)
    x = pon(x, eslabon(T(0.5), 290, 31, 12) + ruido(int(0.5 * SR)) * np.exp(-T(0.5) * 90), 0.14)
    return sala(x + tintineo(0.7, 6, (420, 800), 32, 0.25, 0.8, 24) * 0.5, 0.8, 4000, 0.2)


# ------------------------------------------------------------------------------------------------ cristal, rayo, estrella, campana
def vidrio(t, f, sem, cae=9):
    r = np.random.RandomState(sem)
    return sum(np.sin(2 * np.pi * f * k * t + r.rand() * 6) * a * np.exp(-t * cae * d) for k, a, d in ((1, 1, 1), (2.76, 0.6, 1.4), (5.40, 0.34, 2), (8.93, 0.2, 2.8)))


def cristal_clava():
    t = T(0.8)
    x = sum(vidrio(t, f, i, 10) * 0.5 for i, f in enumerate((880, 1174, 1568))) + golpe(0.8, 170, 55, 40, 14) * 0.9 + ruido(len(t)) * np.exp(-t * 90) * 0.7
    return sala(x + piedras(0.8, 14, 15) * 0.4, 1.1, 6000, 0.3)


def cristal_brota():
    t = T(0.9)
    x = piedras(0.9, 40, 12, 400, 3200) * 0.9
    for i, f in enumerate((660, 988, 1318, 1760)):
        d = int((0.02 + i * 0.035) * SR)
        x[d:] += vidrio(t, f, 20 + i, 12)[: len(t) - d] * 0.42
    return sala(x + golpe(0.9, 130, 50, 26, 12) * 0.7, 1.0, 6000, 0.28)


def cristal_rompe():
    r = np.random.RandomState(8)
    x = np.zeros(int(0.9 * SR))
    for k in range(26):
        i = int(r.rand() ** 1.8 * 0.55 * len(x))
        t = T(0.3)
        y = vidrio(t, r.uniform(1400, 5200), 60 + k, r.uniform(16, 40)) * r.uniform(0.2, 0.8)
        m = min(len(t), len(x) - i)
        x[i: i + m] += y[:m]
    x[: 3000] += ruido(3000) * np.exp(-np.arange(3000) / 500) * 0.6
    return sala(x, 0.9, 8000, 0.25)


def rayo_carga():
    t = T(1.7)
    f = curva(t, (0, 70), (1.5, 420), (1.7, 640))
    fase = 2 * np.pi * np.cumsum(f) / SR
    x = np.sin(fase + 2.2 * np.sin(fase * 1.5)) * 0.6 + np.sin(fase * 2.01 + 1.4 * np.sin(fase * 0.5)) * 0.4
    x *= 0.7 + 0.3 * np.sin(2 * np.pi * np.cumsum(curva(t, (0, 7), (1.7, 34))) / SR)
    return sala((x + filtro(ruido(len(t)), "bandpass", [1500, 6000]) * 0.22 * (t / 1.7) ** 2) * (t / 1.7) ** 1.1 * np.where(t > 1.62, (1.7 - t) / 0.08, 1), 1.0, 5000, 0.25)


def rayo_dispara():
    t = T(5.0)
    n = len(t)
    f = 88 * (1 + 0.012 * lento(n, 9, 3))
    fase = 2 * np.pi * np.cumsum(f) / SR
    x = np.tanh((np.sin(fase) + 0.7 * np.sin(fase * 2.003 + 0.8 * np.sin(fase * 0.501)) + 0.5 * np.sin(fase * 3.99)) * 1.6) * 0.7
    x += filtro(ruido(n), "bandpass", [900, 7000]) * (0.32 + 0.16 * lento(n, 40, 4)) + np.sin(fase * 7.02 + 3 * np.sin(fase * 0.25)) * 0.12
    x[: int(0.6 * SR)] += golpe(0.6, 220, 50, 20, 7) * 1.4
    return x * env(t, 0.015, 4.55, 0.13)


def rayo_golpe():
    """El trueno que cae encima: un chasquido seco y el retumbo que se aleja."""
    t = T(2.6)
    n = len(t)
    x = ruido(n) * np.exp(-t * 70) * 2.2 + filtro(ruido(n), "bandpass", [1800, 9000]) * np.exp(-t * 16) * 0.9
    for d in (0.03, 0.07, 0.12, 0.21):
        x = pon(x, filtro(ruido(int(0.2 * SR)), "highpass", 1200) * np.exp(-T(0.2) * 55), d, 0.7)
    x += filtro(ruido(n), "lowpass", 230) * np.exp(-t * 1.9) * 3.0 * (1 + 0.7 * lento(n, 7, 12)) + golpe(2.6, 150, 32, 18, 3) * 1.1
    return sala(np.tanh(x * 1.4), 2.2, 2200, 0.45)


def nova_carga():
    t = T(8.0)
    n = len(t)
    f = 41 * 2 ** (curva(t, (0, 0), (6.5, 1.6), (8, 3.1)))
    fase = 2 * np.pi * np.cumsum(f) / SR
    x = sum(np.sin(fase * k * (1 + d)) * a for k, d, a in ((1, 0, 1), (1.5, 0.002, 0.6), (2, -0.003, 0.6), (3, 0.004, 0.42), (4.02, 0, 0.3), (6, 0.003, 0.2)))
    late = 0.62 + 0.38 * np.sin(2 * np.pi * np.cumsum(curva(t, (0, 1.4), (8, 15))) / SR)
    coro = sum(garganta(t, np.full(n, q), [(760, 9, 1), (1180, 10, 0.7), (2700, 12, 0.3)], 0.12, 0.1, 80 + i) for i, q in enumerate((146.8, 174.6, 220.0)))
    aire = filtro(ruido(n), "bandpass", [500, 5200]) * (t / 8) ** 2 * 0.8
    return sala(np.tanh((x * 0.42 * late + coro * 0.26 * (t / 8) + aire) * (0.10 + 0.90 * (t / 8) ** 1.5) * 1.4) * np.where(t > 7.92, (8 - t) / 0.08, 1), 0.6, 4000, 0.2)


def nova_estalla():
    t = T(5.0)
    n = len(t)
    x = golpe(5.0, 180, 21, 7, 0.95) * 1.7 + filtro(ruido(n), "lowpass", 420) * np.exp(-t * 1.25) * 2.4 + ruido(n) * np.exp(-t * 9) * 0.9
    x += filtro(ruido(n), "bandpass", [1200, 7000]) * np.exp(-t * 2.4) * 0.45
    for i, f in enumerate((293, 440, 587, 880)):
        x += vidrio(t, f, 90 + i, 1.4) * 0.16
    return sala(np.tanh(x * 1.6), 3.6, 2400, 0.6)


def nova_onda():
    t = T(1.0)
    f = curva(t, (0, 260), (0.25, 120), (1, 48))
    fase = 2 * np.pi * np.cumsum(f) / SR
    return sala((np.sin(fase) + 0.4 * np.sin(fase * 2.4)) * np.exp(-t * 3.6) + filtro(ruido(len(t)), "bandpass", [400, 2600]) * np.exp(-t * 6) * 0.5, 1.2, 2500, 0.35)


def campana(seg, f, cae=1.0, golpea=1.0):
    """Bronce de verdad: zumbido, fundamental, tercera menor, quinta, nominal... cada uno se apaga a su paso, y con su pareja desafinada."""
    t = T(seg)
    x = np.zeros(len(t))
    for i, (k, a, d) in enumerate(((0.5, 0.75, 0.32), (1, 1, 0.5), (1.2, 0.72, 0.62), (1.5, 0.42, 0.8), (2, 0.85, 0.9), (2.52, 0.30, 1.6), (2.67, 0.26, 1.7), (3.01, 0.36, 1.9), (4.17, 0.24, 2.9), (5.43, 0.15, 4), (6.8, 0.1, 5.5))):
        for s in (-1, 1):
            x += np.sin(2 * np.pi * f * k * (1 + s * 0.0011) * t + i) * a * 0.5 * np.exp(-t * d * cae)
    return x + golpea * filtro(ruido(len(t)), "bandpass", [700, 4200]) * np.exp(-t * 55) * 0.9 + golpea * golpe(seg, 120, 60, 30, 16) * 0.5


def campana_toque():
    return sala(campana(6.5, 146.8, 0.75), 3.4, 3200, 0.45)


def campana_sorda():
    return campana(0.6, 146.8, 11, 0.9) * 0.8


def campana_rompe():
    t = T(2.4)
    x = campana(2.4, 131, 2.6, 1.6) * 0.7 + ruido(len(t)) * np.exp(-t * 26) * 1.2 + golpe(2.4, 160, 34, 20, 4)
    return sala(x + tintineo(2.4, 24, (300, 1500), 77, 0.05, 0.7, 7) * 0.8 + piedras(2.4, 60, 41) * 0.6, 2.4, 4200, 0.4)


SONIDOS = {"dragon.rugido": dragon_rugido, "dragon.grunido": dragon_grunido, "dragon.dolor": dragon_dolor, "dragon.muere": dragon_muere, "dragon.aleteo": dragon_aleteo, "dragon.zarpa": dragon_zarpa,
           "dragon.muerde": dragon_muerde, "dragon.cola": dragon_cola, "dragon.pisoton": dragon_pisoton, "dragon.choca": dragon_choca, "dragon.picada": dragon_picada, "dragon.llama": dragon_llama,
           "cadena.toma": cadena_toma, "cadena.arrastra": cadena_arrastra, "cadena.tensa": cadena_tensa, "cadena.tiron": cadena_tiron, "cadena.enreda": cadena_enreda, "cadena.rompe": cadena_rompe,
           "cadena.latigo": cadena_latigo, "cristal.clava": cristal_clava, "cristal.brota": cristal_brota, "cristal.rompe": cristal_rompe, "rayo.carga": rayo_carga, "rayo.dispara": rayo_dispara, "rayo.golpe": rayo_golpe,
           "nova.carga": nova_carga, "nova.estalla": nova_estalla, "nova.onda": nova_onda, "campana.toque": campana_toque, "campana.sorda": campana_sorda, "campana.rompe": campana_rompe}
# los que deben oírse por toda la isla
LEJOS = {"dragon.rugido", "dragon.muere", "nova.carga", "nova.estalla", "campana.toque", "campana.rompe", "dragon.choca", "rayo.dispara", "rayo.golpe", "rayo.carga", "dragon.picada", "dragon.dolor", "dragon.grunido"}


def guarda(n, x):
    x = filtro(x - x.mean(), "highpass", 24, 1)
    # recorta el silencio del final
    v = np.abs(x) > np.abs(x).max() * 0.0025
    x = x[: min(len(x), np.nonzero(v)[0][-1] + 400)]
    x[-400:] *= np.linspace(1, 0, 400)
    x = x / np.abs(x).max() * 0.92
    r = os.path.join(SAL, n.replace(".", "/") + ".ogg")
    os.makedirs(os.path.dirname(r), exist_ok=True)
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "s16le", "-ar", str(SR), "-ac", "1", "-i", "-", "-c:a", "libvorbis", "-q:a", "4", "-map_metadata", "-1", r], input=(x * 32767).astype("<i2").tobytes(),
                   check=True)
    return len(x) / SR, 20 * np.log10(np.sqrt((x ** 2).mean())), os.path.getsize(r) // 1024


if __name__ == "__main__":
    import json
    for n, f in SONIDOS.items():
        if len(sys.argv) > 1 and n not in sys.argv[1:]:
            continue
        print("%-18s %.2f s  %.1f dB  %d KB" % ((n,) + guarda(n, f())))
    j = {}
    for n in SONIDOS:
        j[n] = {"sounds": [{"name": "end_update:" + n.replace(".", "/"), "attenuation_distance": 160 if n in LEJOS else 40}]}
        j[n]["subtitle"] = "end_update.sonido." + n
    for k in (1, 2, 3):
        j["musica.dragon_%d" % k] = {"sounds": [{"name": "end_update:musica/dragon_%d" % k, "stream": True, "volume": 0.55}]}
    with open(os.path.join(SAL, "..", "sounds.json"), "w", encoding="utf-8") as fh:
        json.dump(j, fh, indent=1, ensure_ascii=False)
