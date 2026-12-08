#!/usr/bin/env python3
"""Todos los sonidos de Harvest Crops Axelis, sintetizados aquí (sin muestras de nadie):

- Disparos: chasquido supersónico (ruido muy corto y agudo), estampido grave que baja de tono, el mecanismo (clic de la corredera o del
  martillo), la cola del eco al aire libre y un rebote lejano. Cada arma con su carácter (pistola seca, revólver más grave, escopeta con
  mucho cuerpo, fusil con chasquido fuerte, francotirador con eco largo, ametralladora corta y pareja). Dos o tres variantes de cada uno.
- Mecanismos: cargadores que entran, correderas, bombas, cerrojos, palancas, cartuchos, tambores; ligas y cuerdas que se tensan.
- Explosiones: golpe grave, ráfaga de ruido, escombros y retumbo.
- Cuervos: graznidos ("¡craa!") con aspereza, picoteo, quejido, el último graznido; bandadas (muchos graznidos y aleteos).
- La granja: campana de bronce (parciales de campana de verdad), la cuenta regresiva, monedas, compra, victoria y derrota.

Uso: python3 harvest_crops/herramientas/sonidos.py"""
import json
import os
import subprocess
import tempfile

import numpy as np
from scipy.signal import butter, sosfilt

SR = 44100
AQUI = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(AQUI, '..', 'src', 'main', 'resources', 'assets', 'harvest_crops', 'sounds')
rng = np.random.default_rng(1234)


def t_(d):
    return np.arange(int(d * SR)) / SR


def sos(kind, f):
    if kind == 'band':
        return butter(2, [max(20, f[0]) / (SR / 2), min(f[1], SR / 2 - 200) / (SR / 2)], btype='band', output='sos')
    return butter(2, min(f, SR / 2 - 200) / (SR / 2), btype=kind, output='sos')


def banda(x, lo, hi):
    return sosfilt(sos('band', (lo, hi)), x)


def bajos(x, f):
    return sosfilt(sos('low', f), x)


def altos(x, f):
    return sosfilt(sos('high', f), x)


def env(t, at, caida, ini=0.0):
    tt = t - ini
    return np.where(tt < 0, 0, np.where(tt < at, tt / max(at, 1e-5), np.exp(-(tt - at) / caida)))


def ruido(n):
    return rng.standard_normal(n)


def pad(x, n):
    return x[:n] if len(x) >= n else np.concatenate([x, np.zeros(n - len(x))])


def sat(x, k=2.0):
    return np.tanh(x * k) / np.tanh(k)


def norm(x, p=0.9):
    return x / (np.max(np.abs(x)) + 1e-9) * p


def tono(t, f, fase=0.0):
    """Seno con frecuencia que puede variar (f arreglo o número)."""
    if np.isscalar(f):
        return np.sin(2 * np.pi * f * t + fase)
    return np.sin(2 * np.pi * np.cumsum(f) / SR + fase)


def eco(x, retraso, nivel, corte=2500):
    n = int(retraso * SR)
    y = np.concatenate([x, np.zeros(n)])
    y[n:] += bajos(x, corte) * nivel
    return y


def mezclar(*partes):
    n = max(len(p) for p in partes)
    return sum(pad(p, n) for p in partes)


# ================================================================================ disparos
# Un disparo que "pega" se arma en capas (como en los juegos): 1) el chasquido (2-3 ms, muy agudo), 2) el golpe grave que se siente en el
# pecho (un "bombo" de 50-90 Hz que cae rapidísimo, sin que se oiga como "piu"), 3) el cuerpo (ruido medio que se apaga en 30-80 ms),
# 4) el soplido de los gases, todo apretado con saturación suave (suena fuerte sin tronar), y luego 5) los rebotes del campo (tres ecos
# cortos y apagados), 6) la cola del aire libre (reverberación oscura) y 7) el mecanismo del arma y el casquillo que cae.
def ping(t, frecs, caida, ini=0.0, nivel=1.0):
    """Golpecito metálico: varias resonancias que se apagan."""
    x = np.zeros(len(t))
    for k, f in enumerate(frecs):
        x += tono(t, f, k * 1.3) * env(t, 0.0003, caida / (1 + 0.35 * k), ini) / (1 + 0.6 * k)
    return x * nivel


def clac(t, ini, nivel=1.0, lo=1200, hi=6500, metal=(1900, 3400, 5200), caida=0.012):
    """Un clac de mecanismo: ruido seco + un poco de metal."""
    n = len(t)
    return (banda(ruido(n), lo, hi) * env(t, 0.0003, 0.004, ini) * 1.3 + ping(t, metal, caida, ini, 0.5)) * nivel


def reverb(x, largo=0.8, oscuro=2200, nivel=0.2):
    """Cola de aire libre: ruido que se apaga y se oscurece (convolución)."""
    from scipy.signal import fftconvolve
    m = int(largo * SR)
    tt = np.arange(m) / SR
    ir = banda(ruido(m), 250, oscuro) * np.exp(-tt / (largo / 5.5)) + banda(ruido(m), 180, oscuro / 2.5) * np.exp(-tt / (largo / 3.5)) * 0.5
    ir[: int(0.012 * SR)] *= np.linspace(0, 1, int(0.012 * SR))       # sin sonido directo (ya está)
    ir /= np.sqrt(np.sum(ir ** 2)) + 1e-9
    return fftconvolve(x, ir)[: len(x) + m] * nivel * 6


def disparo(d=1.0, cal=1.0, golpe=1.0, chasquido=1.0, cuerpo_ms=45, cola=1.0, cola_s=0.7, brillo=7000, mec=(), casquillo=False,
            lejos=(), var=1.0):
    t = t_(d)
    n = len(t)
    k = 1 + var * (rng.random() - 0.5) * 0.08          # cada variante un poquito distinta
    # 1) el chasquido supersónico
    cr = altos(ruido(n), 2600) * env(t, 0.00008, 0.0022) * 2.2 * chasquido
    cr += altos(ruido(n), 6000) * env(t, 0.00005, 0.0009) * 1.4 * chasquido
    # 2) el golpe grave: cae de ~2.6x a su tono en 7 ms (se siente, no se oye "piu")
    f0 = 78.0 / np.sqrt(cal) * k
    f = f0 + f0 * 1.6 * np.exp(-t / 0.007)
    bombo = tono(t, f) * env(t, 0.0006, 0.028 * cal) * 1.5 * golpe
    bombo += tono(t, 2 * f, 0.7) * env(t, 0.0004, 0.014 * cal) * 0.6 * golpe     # el armónico (que se oiga en bocinas chicas)
    # 3) el cuerpo (lo que más se oye: medio, apretado)
    cu = banda(ruido(n), 260 / cal, 3200) * env(t, 0.0004, cuerpo_ms / 1000 * k) * 2.2
    cu += banda(ruido(n), 90, 380) * env(t, 0.0008, 0.035 * cal) * 1.2 * golpe
    # 4) el soplido de los gases
    gas = bajos(ruido(n), brillo) * env(t, 0.0002, 0.011) * 1.3
    seco = sat(cr + bombo + cu + gas, 1.5)
    # 5) los rebotes del campo (cortos, apagados y sin retumbo grave)
    reb = np.zeros(n)
    for (r, g, c) in ((0.043, 0.16, 3200), (0.081, 0.11, 2400), (0.137, 0.07, 1600)):
        a = int(r * k * SR)
        reb[a:] += banda(seco, 220, c)[: n - a] * g * cola
    # 6) la cola del aire libre
    x = seco + reb
    x = x + pad(reverb(seco, cola_s, 2000, 0.065 * cola), n)
    # ecos lejanos (cerros), para el francotirador
    for (r, g) in lejos:
        a = int(r * SR)
        if a < n:
            x[a:] += bajos(seco, 700)[: n - a] * g
    # 7) el mecanismo y el casquillo
    for (ti, nv) in mec:
        x += clac(t, ti * k, nv)
    if casquillo:
        c0 = 0.34 + rng.random() * 0.12
        x += ping(t, (3100, 5300, 7400), 0.05, c0, 0.10) + ping(t, (3150, 5400), 0.03, c0 + 0.09 + rng.random() * 0.04, 0.05)
    x = altos(x, 45)                                    # nada de retumbo debajo de lo que se oye
    x = norm(x, 1.0)
    return norm(sat(x * 1.15, 1.1), 0.97)             # un poco más fuerte sin tronar


def impacto(cabeza=False):
    """El "¡tac!" de la marca al pegar: seco y corto (en la cabeza, con un tintineo)."""
    t = t_(0.18 if not cabeza else 0.35)
    n = len(t)
    tac = banda(ruido(n), 1800, 7000) * env(t, 0.0002, 0.003) * 1.4
    tac += tono(t, 170 * (1 + np.exp(-t / 0.004))) * env(t, 0.0004, 0.02) * 0.9
    tac += banda(ruido(n), 300, 1400) * env(t, 0.0004, 0.012) * 0.7         # lo blando (pluma y carne)
    if cabeza:
        tac += ping(t, (2400, 4100, 6200), 0.09, 0.0, 0.55)
    return norm(sat(tac, 1.6), 0.8)


def tirachinas():
    t = t_(0.35)
    n = len(t)
    goma = tono(t, 220 * np.exp(-t / 0.08) + 90) * env(t, 0.001, 0.03) * 0.8
    zum = banda(ruido(n), 900, 3500) * env(t, 0.003, 0.05) * 0.8
    chas = altos(ruido(n), 2500) * env(t, 0.0003, 0.004) * 1.0
    return norm(goma + zum + chas, 0.8)


def estirar(d=0.5, f0=120, f1=260, brillo=2500):
    """Liga o cuerda que se estira (crujido que sube)."""
    t = t_(d)
    n = len(t)
    f = f0 + (f1 - f0) * (t / d) ** 0.7
    cruj = banda(ruido(n), 600, brillo) * (0.5 + 0.5 * np.sin(2 * np.pi * np.cumsum(f / 8) / SR) ** 2)
    x = cruj * env(t, d * 0.6, 0.08) * 0.8 + tono(t, f) * 0.08 * env(t, d * 0.5, 0.1)
    return norm(x, 0.6)


def arco():
    t = t_(0.5)
    n = len(t)
    cuerda = tono(t, 160 * (1 + 0.02 * np.sin(2 * np.pi * 9 * t))) * env(t, 0.001, 0.12) * 0.9
    cuerda += tono(t, 320) * env(t, 0.001, 0.06) * 0.3
    sil = banda(ruido(n), 1500, 6000) * env(t, 0.005, 0.12, 0.01) * 0.5     # la flecha que silba
    return norm(cuerda + sil, 0.8)


def ballesta():
    t = t_(0.6)
    n = len(t)
    golpe = bajos(ruido(n), 700) * env(t, 0.001, 0.04) * 1.6
    cuerda = tono(t, 110 * np.exp(-t / 0.3) + 70) * env(t, 0.001, 0.15) * 1.0
    mad = banda(ruido(n), 300, 1500) * env(t, 0.001, 0.06) * 0.8
    sil = banda(ruido(n), 1800, 7000) * env(t, 0.004, 0.1, 0.01) * 0.4
    return norm(sat(golpe + cuerda + mad + sil, 1.5), 0.85)


def clic(f_lo=2000, f_hi=8000, d=0.04, nivel=1.0, ini=0.0, tono_f=0):
    t = t_(d + ini)
    n = len(t)
    x = banda(ruido(n), f_lo, f_hi) * env(t, 0.0003, d / 5, ini) * nivel
    if tono_f:
        x += tono(t, tono_f) * env(t, 0.0005, d / 3, ini) * nivel * 0.5
    return x


def mecanismo(eventos, d):
    """Varios clics/golpes metálicos: [(tiempo, f_lo, f_hi, nivel, tono)]"""
    n = int(d * SR)
    x = np.zeros(n)
    for (ti, lo, hi, nv, tf) in eventos:
        c = clic(lo, hi, 0.05, nv, 0, tf)
        a = int(ti * SR)
        x[a:a + len(c)] += c[:max(0, n - a)]
    return norm(x, 0.7)


def cartucho():
    """Un cartucho que entra (deslizar + clic)."""
    t = t_(0.25)
    n = len(t)
    desliza = banda(ruido(n), 1500, 5000) * env(t, 0.03, 0.03) * 0.4
    return norm(desliza + pad(clic(2500, 7000, 0.04, 1.0, 0.09, 1800), n), 0.65)


# ================================================================================ explosiones
def explosion(d=2.2, grande=False):
    t = t_(d)
    n = len(t)
    golpe = tono(t, 55 * np.exp(-t / 0.15) + 30) * env(t, 0.002, 0.25 if grande else 0.16) * 1.6
    rafaga = bajos(ruido(n), 2500) * env(t, 0.002, 0.18 if grande else 0.12) * 1.4
    retumbo = bajos(ruido(n), 220) * env(t, 0.05, 0.8 if grande else 0.5, 0.02) * 1.3
    escombros = np.zeros(n)
    for _ in range(60 if grande else 35):
        a = int(rng.uniform(0.05, d * 0.7) * SR)
        m = int(rng.uniform(0.002, 0.01) * SR)
        g = ruido(m) * np.hanning(m) * rng.uniform(0.2, 0.7) * np.exp(-a / SR / 0.6)
        escombros[a:a + m] += g[:max(0, n - a)]
    escombros = banda(escombros, 1000, 6000) * 0.8
    # el golpe de pecho (como el de los disparos, más grave)
    pecho = tono(t, 42 + 70 * np.exp(-t / 0.012)) * env(t, 0.001, 0.12 if grande else 0.09) * 1.6
    cr = altos(ruido(n), 2000) * env(t, 0.0001, 0.004) * 1.5
    x = sat(golpe + rafaga + retumbo + escombros + pecho + cr, 2.4)
    x = x + pad(reverb(x, 1.6 if grande else 1.1, 900, 0.14), n)
    return norm(eco(x, 0.35, 0.2, 700)[:n], 0.97)


def papa_golpe():
    t = t_(0.4)
    n = len(t)
    blando = bajos(ruido(n), 600) * env(t, 0.002, 0.05) * 1.3
    plaf = tono(t, 140 * np.exp(-t / 0.05) + 60) * env(t, 0.001, 0.06) * 1.0
    puré = banda(ruido(n), 800, 3000) * env(t, 0.004, 0.07, 0.01) * 0.6
    return norm(sat(blando + plaf + puré, 1.5), 0.85)


def piedra_golpe():
    t = t_(0.25)
    n = len(t)
    toc = banda(ruido(n), 800, 4000) * env(t, 0.0005, 0.02) * 1.2 + tono(t, 520) * env(t, 0.0005, 0.03) * 0.4
    return norm(toc, 0.8)


# ================================================================================ cuervos
def graznido(f0=720, d=0.36, aspero=1.0, baja=0.18):
    t = t_(d)
    n = len(t)
    f = f0 * (1 + 0.08 * np.exp(-t / 0.04)) * (1 - baja * t / d)
    voz = np.zeros(n)
    for h in range(1, 14):
        voz += tono(t, f * h) / h ** 0.9
    # aspereza (la garganta del cuervo): modulación rápida + ruido
    voz *= 1 + 0.6 * aspero * np.sign(np.sin(2 * np.pi * 70 * t))
    voz += banda(ruido(n), 1200, 3800) * 0.9 * aspero
    # formantes "a"
    x = banda(voz, 700, 1400) * 1.2 + banda(voz, 1800, 3000) * 0.8 + banda(voz, 400, 800) * 0.4
    e = np.minimum(1, t / 0.02) * np.exp(-np.maximum(0, t - d * 0.55) / 0.05)
    return norm(sat(x * e, 1.6), 0.8)


def craa_doble():
    a = graznido(700, 0.3)
    b = graznido(680, 0.34)
    gap = np.zeros(int(0.12 * SR))
    return norm(np.concatenate([a, gap, b]), 0.8)


def aleteo(d=1.0, dens=11):
    t = t_(d)
    n = len(t)
    x = np.zeros(n)
    tt = 0.0
    while tt < d:
        a = int(tt * SR)
        m = int(0.06 * SR)
        g = banda(ruido(m), 200, 1500) * np.hanning(m)
        x[a:a + m] += g[:max(0, n - a)] * rng.uniform(0.5, 1)
        tt += 1 / dens * rng.uniform(0.85, 1.15)
    return x


def bandada(d=3.2, lejos=False):
    n = int(d * SR)
    x = np.zeros(n)
    for _ in range(14 if not lejos else 10):
        g = graznido(rng.uniform(560, 900), rng.uniform(0.25, 0.42), rng.uniform(0.7, 1.2))
        a = int(rng.uniform(0, d - 0.5) * SR)
        x[a:a + len(g)] += g[:max(0, n - a)] * rng.uniform(0.3, 1.0)
    for _ in range(4):
        x += pad(aleteo(d, rng.uniform(8, 13)), n) * 0.35
    if lejos:
        x = bajos(x, 1800)
        x = eco(x, 0.4, 0.4, 1200)[:n]
    t = t_(d)
    x *= np.minimum(1, t / 0.4) * np.minimum(1, (d - t) / 0.6)
    return norm(x, 0.85 if not lejos else 0.6)


def picoteo():
    n = int(0.42 * SR)
    x = np.zeros(n)
    for ti in (0.0, 0.14, 0.27):
        c = clic(900, 3500, 0.03, 1.0, 0, 0) + pad(banda(ruido(int(0.06 * SR)), 1500, 5000) * np.hanning(int(0.06 * SR)) * 0.5,
                                                   int(0.03 * SR + 0 * SR))
        a = int(ti * SR)
        x[a:a + len(c)] += c[:max(0, n - a)]
    return norm(x, 0.6)


def cuervo_herido():
    return graznido(960, 0.22, 1.4, 0.05)


def cuervo_muere():
    t = t_(0.6)
    g = graznido(820, 0.5, 1.2, 0.45)
    return norm(pad(g, len(t)) + pad(aleteo(0.5, 16) * 0.4, len(t)), 0.8)


def casco():
    t = t_(0.8)
    n = len(t)
    x = np.zeros(n)
    for f, a, dcy in ((1830, 1.0, 0.18), (2710, 0.7, 0.12), (4120, 0.5, 0.08), (930, 0.6, 0.25)):
        x += tono(t, f) * env(t, 0.0005, dcy) * a
    x += altos(ruido(n), 2000) * env(t, 0.0003, 0.01) * 1.2
    return norm(x, 0.8)


# ================================================================================ la granja
def campana(fund=262.0, d=3.5):
    t = t_(d)
    n = len(t)
    parciales = ((0.5, 0.5, 2.2), (1.0, 1.0, 1.6), (1.19, 0.7, 1.2), (1.5, 0.45, 1.0), (2.0, 0.55, 0.9), (2.5, 0.25, 0.6), (3.0, 0.2, 0.5),
                 (4.2, 0.12, 0.3))
    x = np.zeros(n)
    for r, a, dcy in parciales:
        x += tono(t, fund * r * (1 + 0.0015 * np.sin(2 * np.pi * 3 * t))) * env(t, 0.002, dcy) * a
    x += banda(ruido(n), 1500, 6000) * env(t, 0.0005, 0.01) * 0.8     # el golpe del badajo
    return norm(x, 0.85)


def cuenta():
    t = t_(0.25)
    n = len(t)
    madera = banda(ruido(n), 900, 2600) * env(t, 0.0005, 0.02) * 1.0 + tono(t, 1150) * env(t, 0.0005, 0.04) * 0.6
    return norm(madera, 0.7)


def moneda(f=2600, d=0.5):
    t = t_(d)
    x = sum(tono(t, f * r) * env(t, 0.0005, dc) * a for r, a, dc in ((1, 1, 0.18), (2.76, 0.5, 0.1), (5.4, 0.25, 0.05)))
    return x


def monedas():
    n = int(0.7 * SR)
    x = np.zeros(n)
    for i, ti in enumerate((0.0, 0.07, 0.15, 0.21)):
        m = moneda(rng.uniform(2300, 3200), 0.45)
        a = int(ti * SR)
        x[a:a + len(m)] += m[:max(0, n - a)] * (1 - i * 0.12)
    return norm(x, 0.6)


def compra():
    n = int(0.9 * SR)
    x = np.zeros(n)
    caja = clic(1500, 6000, 0.04, 1.2, 0, 0)
    x[:len(caja)] += caja
    for i, f in enumerate((1318, 1568, 2093)):
        tn = t_(0.5)
        nota = tono(tn, f) * env(tn, 0.002, 0.15) + tono(tn, f * 2) * env(tn, 0.002, 0.08) * 0.3
        a = int((0.08 + i * 0.09) * SR)
        x[a:a + len(nota)] += nota[:max(0, n - a)] * 0.7
    return norm(x, 0.65)


def nota_metal(f, d, vol=1.0):
    t = t_(d)
    x = np.zeros(len(t))
    for h, a in ((1, 1), (2, 0.4), (3, 0.25), (4, 0.12)):
        x += tono(t, f * h) * a
    fin = np.clip((d - t) / 0.04, 0, 1)        # sin chasquido al cortar la nota
    return x * env(t, 0.01, d * 0.5) * vol * fin


def victoria():
    n = int(2.4 * SR)
    x = np.zeros(n)
    notas = ((0.0, 392, 0.35), (0.15, 523, 0.35), (0.3, 659, 0.35), (0.45, 784, 1.6))
    for ti, f, d in notas:
        s = nota_metal(f, d, 0.8) + nota_metal(f * 0.5, d, 0.3)
        a = int(ti * SR)
        x[a:a + len(s)] += s[:max(0, n - a)]
    acorde = sum(nota_metal(f, 1.5, 0.35) for f in (523, 659, 784))
    a = int(0.45 * SR)
    x[a:a + len(acorde)] += acorde[:n - a]
    return norm(eco(x, 0.18, 0.25)[:n], 0.75)


def derrota():
    n = int(2.6 * SR)
    x = np.zeros(n)
    for ti, f, d in ((0.0, 392, 0.45), (0.4, 370, 0.45), (0.8, 349, 0.45), (1.2, 330, 1.4)):
        t = t_(d)
        s = nota_metal(f, d, 0.7) * (1 + 0.02 * np.sin(2 * np.pi * 5 * t))
        s += nota_metal(f / 2, d, 0.4)
        a = int(ti * SR)
        x[a:a + len(s)] += s[:max(0, n - a)]
    x = bajos(x, 2500)
    return norm(x, 0.7)


# ================================================================================ guardar
REGISTRO = {}


# ================================================================================ la camioneta y "???"
def motor(d=1.5):
    """Motor viejo al ralentí que avanza: pulsos graves (los cilindros) y un zumbido."""
    t = t_(d)
    n = len(t)
    f = 34 + 4 * np.sin(2 * np.pi * 0.7 * t)
    pulsos = np.sign(np.sin(2 * np.pi * np.cumsum(f) / SR)) * 0.5 + tono(t, f) * 0.6
    x = bajos(pulsos, 260) * 1.2 + banda(ruido(n), 80, 600) * 0.35 * (0.6 + 0.4 * np.abs(np.sin(2 * np.pi * f * t / 2)))
    x *= np.minimum(1, t / 0.08) * np.minimum(1, (d - t) / 0.15)
    return norm(sat(x, 1.4), 0.7)


def pip(d=0.3, f=1150):
    t = t_(d)
    x = (np.sign(np.sin(2 * np.pi * f * t)) * 0.4 + tono(t, f) * 0.6) * np.where(t < 0.18, 1.0, 0.0)
    x *= np.minimum(1, t / 0.005)
    return norm(bajos(x, 4000), 0.55)


def claxon():
    """Dos bocinazos ("¡pa-páa!") de camioneta vieja: dos tonos juntos que suenan medio desafinados."""
    out = []
    for (d, k) in ((0.16, 1.0), (0.42, 1.0)):
        t = t_(d)
        x = sum(np.sign(np.sin(2 * np.pi * ff * t)) * 0.3 + tono(t, ff) * 0.4 for ff in (392 * k, 494 * k))
        x = banda(x, 250, 3000) * np.minimum(1, t / 0.01) * np.minimum(1, (d - t) / 0.03)
        out.append(x)
        out.append(np.zeros(int(0.07 * SR)))
    return norm(sat(np.concatenate(out), 1.6), 0.8)


def toldo_abre():
    """La compuerta que baja (clanc metálico) y la lona que se sacude."""
    t = t_(1.4)
    n = len(t)
    lona = banda(ruido(n), 300, 2500) * env(t, 0.05, 0.15, 0.1) * 0.6 * (0.6 + 0.4 * np.sin(2 * np.pi * 9 * t))
    clanc = clac(t, 1.0, 1.2, 400, 3000, (620, 1130, 1870), 0.08)
    return norm(lona + clanc, 0.75)


def vendedor_voz():
    """"???" murmura: un "mm-hm-hm" grave y misterioso (con vibrato)."""
    t = t_(0.9)
    out = np.zeros(len(t))
    for (ini, dur, f0) in ((0.0, 0.28, 130), (0.32, 0.18, 150), (0.54, 0.3, 118)):
        tt = t - ini
        f = f0 * (1 + 0.03 * np.sin(2 * np.pi * 6 * t))
        voz = tono(t, f) * 0.7 + tono(t, 2 * f, 0.3) * 0.25 + tono(t, 3 * f, 0.6) * 0.1
        out += voz * np.where((tt >= 0) & (tt < dur), np.sin(np.pi * np.clip(tt / dur, 0, 1)), 0)
    return norm(bajos(out, 1800), 0.6)


def guardar(nombre, x, sub=None):
    os.makedirs(OUT, exist_ok=True)
    ruta = os.path.join(OUT, nombre + '.ogg')
    os.makedirs(os.path.dirname(ruta), exist_ok=True)
    pcm = (np.clip(x, -1, 1) * 32767).astype('<i2').tobytes()
    with tempfile.NamedTemporaryFile(suffix='.raw', delete=False) as fh:
        fh.write(pcm)
        raw = fh.name
    subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-f', 's16le', '-ar', str(SR), '-ac', '1', '-i', raw, '-c:a', 'libvorbis', '-q:a', '5',
                    ruta], check=True)
    os.unlink(raw)
    return 'harvest_crops:' + nombre


def evento(id_, variantes, sub=None):
    """Guarda las variantes y registra el evento en sounds.json."""
    nombres = []
    for i, x in enumerate(variantes):
        nombres.append(guardar(id_.replace('.', '/') + (f'_{i + 1}' if len(variantes) > 1 else ''), x))
    REGISTRO[id_] = {'sounds': nombres}
    if sub:
        REGISTRO[id_]['subtitle'] = 'harvest_crops.subtitle.' + sub


def main():
    D = disparo
    evento('arma.tirachinas', [tirachinas() for _ in range(2)], 'tirachinas')
    evento('arma.tirachinas_tensar', [estirar(0.45, 120, 260)], 'tensar')
    evento('arma.piedra_golpe', [piedra_golpe() for _ in range(2)], 'golpe')
    evento('arma.arco', [arco() for _ in range(2)], 'arco')
    evento('arma.arco_tensar', [estirar(0.6, 90, 180, 1800)], 'tensar')
    evento('arma.ballesta', [ballesta() for _ in range(2)], 'ballesta')
    evento('arma.ballesta_tensar', [norm(mezclar(estirar(1.2, 70, 150, 1500), mecanismo([(0.3, 1500, 5000, 0.4, 0), (0.6, 1500, 5000, 0.5, 0),
                                                                                         (0.9, 1500, 5000, 0.6, 0)], 1.3)), 0.7)], 'tensar')
    evento('arma.ballesta_lista', [mecanismo([(0.0, 1800, 7000, 1.0, 1400)], 0.2)], 'lista')
    evento('arma.pistola', [D(0.85, 0.85, 1.0, 1.15, 34, 0.75, 0.6, 7500, [(0.028, 0.7), (0.06, 0.45)], True) for _ in range(3)], 'disparo')
    evento('arma.pistola_recarga', [mecanismo([(0.0, 1500, 5000, 0.6, 0), (0.15, 900, 3000, 0.5, 0), (0.55, 1600, 6000, 1.0, 1800)], 0.8)],
           'recarga')
    evento('arma.pistola_lista', [mecanismo([(0.0, 2000, 7000, 0.9, 1500), (0.08, 2500, 8000, 0.8, 2200)], 0.25)], 'lista')
    evento('arma.revolver', [D(1.1, 1.2, 1.25, 1.0, 52, 0.95, 0.85, 6500, [(0.035, 0.35)]) for _ in range(3)], 'disparo')
    evento('arma.revolver_recarga', [mecanismo([(0.0, 1200, 4000, 0.7, 0)] + [(0.18 + i * 0.12, 2500, 7000, 0.5, 2600) for i in range(6)] +
                                                [(1.0, 1500, 5000, 0.8, 0)], 1.2)], 'recarga')
    evento('arma.revolver_lista', [mecanismo([(0.0, 1500, 6000, 1.0, 1200), (0.1, 3000, 9000, 0.6, 3000)], 0.3)], 'lista')
    evento('arma.escopeta', [D(1.3, 1.6, 1.45, 0.75, 78, 1.1, 1.0, 5000) for _ in range(3)], 'escopeta')
    evento('arma.escopeta_quiebre', [mecanismo([(0.0, 800, 3000, 1.0, 600), (0.05, 2000, 6000, 0.4, 0)], 0.4)], 'quiebre')
    evento('arma.escopeta_cierra', [mecanismo([(0.0, 700, 2500, 1.0, 500), (0.03, 2500, 8000, 0.6, 0)], 0.3)], 'cierra')
    evento('arma.subfusil', [D(0.42, 0.72, 0.85, 1.0, 26, 0.45, 0.32, 7500, [(0.022, 0.4)]) for _ in range(3)], 'subfusil')
    evento('arma.rifle_recarga', [mecanismo([(0.0, 1400, 4500, 0.7, 0), (0.12, 800, 2500, 0.5, 0), (0.55, 1500, 5000, 1.0, 1200),
                                             (0.62, 2000, 6000, 0.5, 0)], 0.85)], 'recarga')
    evento('arma.rifle_lista', [mecanismo([(0.0, 1500, 5000, 0.9, 900), (0.12, 2000, 7000, 1.0, 1500)], 0.3)], 'lista')
    evento('arma.escopeta_bomba', [D(1.3, 1.65, 1.5, 0.75, 80, 1.1, 1.0, 4800) for _ in range(3)], 'escopeta')
    evento('arma.escopeta_bomba_rack', [mecanismo([(0.0, 600, 2500, 1.0, 400), (0.04, 2000, 6000, 0.5, 0), (0.2, 600, 2500, 1.0, 450),
                                                   (0.23, 2500, 7000, 0.6, 0)], 0.4)], 'bomba')
    evento('arma.escopeta_cartucho', [cartucho() for _ in range(2)], 'cartucho')
    evento('arma.rifle', [D(1.2, 1.2, 1.2, 1.4, 50, 1.0, 0.95, 7500, (), True) for _ in range(3)], 'disparo')
    evento('arma.rifle_palanca', [mecanismo([(0.0, 900, 3500, 0.9, 700), (0.03, 2500, 7000, 0.5, 0), (0.2, 900, 3500, 1.0, 800),
                                             (0.22, 2500, 8000, 0.6, 1600)], 0.35)], 'palanca')
    evento('arma.rifle_cartucho', [cartucho() for _ in range(2)], 'cartucho')
    evento('arma.fusil', [D(0.55, 1.0, 1.05, 1.45, 34, 0.55, 0.4, 8000, [(0.02, 0.45)], True) for _ in range(3)], 'fusil')
    evento('arma.francotirador', [D(2.2, 1.45, 1.35, 1.9, 60, 1.3, 1.5, 8000, (), False, ((0.42, 0.22), (0.78, 0.12), (1.2, 0.06)))
                                  for _ in range(2)], 'francotirador')
    evento('arma.francotirador_cerrojo', [mecanismo([(0.0, 1000, 3500, 0.8, 0), (0.12, 1500, 5000, 0.7, 0), (0.32, 1500, 5000, 0.8, 0),
                                                     (0.42, 1000, 3500, 1.0, 900)], 0.55)], 'cerrojo')
    evento('arma.lanzapapas', [norm(mezclar(D(0.9, 2.0, 1.4, 0.0, 70, 0.6, 0.6, 1400),
                                            banda(ruido(int(0.6 * SR)), 500, 3500) * env(t_(0.6), 0.004, 0.09) * 0.6,
                                            tono(t_(0.6), 95 + 60 * np.exp(-t_(0.6) / 0.02)) * env(t_(0.6), 0.002, 0.08) * 0.8), 0.92)
                               for _ in range(2)], 'lanzapapas')
    evento('arma.lanzapapas_recarga', [norm(mezclar(mecanismo([(0.0, 400, 1500, 0.8, 0), (0.6, 2000, 6000, 0.6, 1800)], 0.9),
                                                    pad(papa_golpe() * 0.3, int(0.9 * SR))), 0.7)], 'recarga')
    evento('arma.papa_golpe', [papa_golpe() for _ in range(2)], 'papa')
    evento('arma.lanzagranadas', [norm(mezclar(D(0.8, 1.7, 1.5, 0.25, 40, 0.6, 0.6, 2500, [(0.05, 0.4)]),
                                               ping(t_(0.8), (310, 620, 930), 0.12, 0.0, 0.35)), 0.92) for _ in range(2)], 'granada')
    evento('arma.explosion', [explosion(2.0) for _ in range(2)], 'explosion')
    evento('arma.ametralladora', [D(0.5, 1.15, 1.2, 1.35, 40, 0.5, 0.38, 7000, [(0.018, 0.35)]) for _ in range(3)], 'ametralladora')
    evento('arma.lanzacohetes', [norm(mezclar(D(1.4, 2.2, 1.5, 0.8, 60, 1.0, 1.0, 3000),
                                              banda(ruido(int(1.4 * SR)), 250, 3200) * env(t_(1.4), 0.015, 0.4, 0.01) * 1.0,
                                              altos(ruido(int(1.4 * SR)), 3000) * env(t_(1.4), 0.03, 0.25, 0.02) * 0.35), 0.95)], 'cohete')
    evento('arma.lanzacohetes_recarga', [mecanismo([(0.0, 500, 1800, 0.8, 0), (0.4, 600, 2200, 0.7, 0), (0.75, 1200, 5000, 1.0, 900)], 1.0)],
           'recarga')
    evento('arma.impacto', [impacto() for _ in range(3)], 'impacto')
    evento('arma.explosion_grande', [explosion(3.0, True)], 'explosion')
    evento('camioneta.motor', [motor() for _ in range(2)], 'motor')
    evento('camioneta.reversa', [pip()], 'reversa')
    evento('camioneta.claxon', [claxon()], 'claxon')
    evento('camioneta.toldo', [toldo_abre()], 'toldo')
    evento('vendedor.voz', [vendedor_voz() for _ in range(2)], 'vendedor')
    # cuervos y granja
    evento('graznido', [graznido(rng.uniform(640, 820), rng.uniform(0.3, 0.4)) for _ in range(3)] + [craa_doble()], 'graznido')
    evento('picoteo', [picoteo() for _ in range(2)], 'picoteo')
    evento('cuervo_herido', [cuervo_herido() for _ in range(2)], 'herido')
    evento('cuervo_muere', [cuervo_muere() for _ in range(2)], 'muere')
    evento('casco', [casco()], 'casco')
    evento('bandada', [bandada(3.2)], 'bandada')
    evento('bandada_lejos', [bandada(3.6, True)], 'bandada_lejos')
    evento('campana', [campana(262), campana(247)], 'campana')
    evento('cuenta', [cuenta()], 'cuenta')
    evento('monedas', [monedas() for _ in range(2)], 'monedas')
    evento('compra', [compra()], 'compra')
    evento('victoria', [victoria()], 'victoria')
    evento('derrota', [derrota()], 'derrota')
    ruta = os.path.join(OUT, '..', 'sounds.json')
    todo = json.load(open(ruta, encoding='utf-8')) if os.path.exists(ruta) else {}
    todo.update(REGISTRO)      # lo de otros generadores (la música de los jefes) se queda
    with open(ruta, 'w', encoding='utf-8') as fh:
        json.dump(todo, fh, indent=1, ensure_ascii=False)
    print(len(REGISTRO), 'sonidos')


if __name__ == '__main__':
    main()
