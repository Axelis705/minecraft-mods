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
def disparo(d=0.9, grave=90, cuerpo=1.0, chasquido=1.0, cola=0.5, brillo=3500, mecanismo=0.3, eco_s=0.18, var=0.0):
    t = t_(d)
    n = len(t)
    k = 1 + var * (rng.random() - 0.5) * 0.12
    # chasquido de la boca (muy corto, muy agudo)
    cr = altos(ruido(n), 1800) * env(t, 0.0002, 0.004) * 1.6 * chasquido
    # el estampido: grave que baja rapidito
    f = (grave * 2.4 * k) * np.exp(-t / 0.035) + grave * k
    boom = tono(t, f) * env(t, 0.001, 0.07) * 1.4 * cuerpo
    boom += bajos(ruido(n), 260) * env(t, 0.001, 0.09) * 1.8 * cuerpo
    # el aire / gases (ruido medio que se apaga)
    gas = banda(ruido(n), 400, brillo) * env(t, 0.001, 0.05) * 1.1
    # cola del eco al aire libre (ruido grave que retumba)
    col = bajos(ruido(n), 900) * env(t, 0.02, 0.22 * cola + 0.05, 0.02) * 0.55 * cola
    # el mecanismo (clic metálico)
    mec = altos(ruido(n), 3000) * env(t, 0.0003, 0.006, 0.045) * mecanismo
    x = sat(cr + boom + gas + col + mec, 1.8)
    x = eco(x, eco_s, 0.22 * cola, 1800)
    return norm(x[:int(d * SR)], 0.95)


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
    x = sat(golpe + rafaga + retumbo + escombros, 2.2)
    return norm(eco(x, 0.35, 0.25, 800)[:n], 0.97)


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
    evento('arma.pistola', [D(0.8, 110, 0.9, 1.1, 0.45, 4200, 0.5, 0.16, 1) for _ in range(3)], 'disparo')
    evento('arma.pistola_recarga', [mecanismo([(0.0, 1500, 5000, 0.6, 0), (0.15, 900, 3000, 0.5, 0), (0.55, 1600, 6000, 1.0, 1800)], 0.8)],
           'recarga')
    evento('arma.pistola_lista', [mecanismo([(0.0, 2000, 7000, 0.9, 1500), (0.08, 2500, 8000, 0.8, 2200)], 0.25)], 'lista')
    evento('arma.revolver', [D(1.0, 85, 1.2, 1.0, 0.6, 3600, 0.25, 0.2, 1) for _ in range(3)], 'disparo')
    evento('arma.revolver_recarga', [mecanismo([(0.0, 1200, 4000, 0.7, 0)] + [(0.18 + i * 0.12, 2500, 7000, 0.5, 2600) for i in range(6)] +
                                                [(1.0, 1500, 5000, 0.8, 0)], 1.2)], 'recarga')
    evento('arma.revolver_lista', [mecanismo([(0.0, 1500, 6000, 1.0, 1200), (0.1, 3000, 9000, 0.6, 3000)], 0.3)], 'lista')
    evento('arma.escopeta', [D(1.3, 70, 1.6, 0.9, 0.9, 3000, 0.2, 0.24, 1) for _ in range(3)], 'escopeta')
    evento('arma.escopeta_quiebre', [mecanismo([(0.0, 800, 3000, 1.0, 600), (0.05, 2000, 6000, 0.4, 0)], 0.4)], 'quiebre')
    evento('arma.escopeta_cierra', [mecanismo([(0.0, 700, 2500, 1.0, 500), (0.03, 2500, 8000, 0.6, 0)], 0.3)], 'cierra')
    evento('arma.subfusil', [D(0.45, 100, 0.8, 1.0, 0.3, 4000, 0.4, 0.12, 1) for _ in range(3)], 'subfusil')
    evento('arma.rifle_recarga', [mecanismo([(0.0, 1400, 4500, 0.7, 0), (0.12, 800, 2500, 0.5, 0), (0.55, 1500, 5000, 1.0, 1200),
                                             (0.62, 2000, 6000, 0.5, 0)], 0.85)], 'recarga')
    evento('arma.rifle_lista', [mecanismo([(0.0, 1500, 5000, 0.9, 900), (0.12, 2000, 7000, 1.0, 1500)], 0.3)], 'lista')
    evento('arma.escopeta_bomba', [D(1.3, 68, 1.7, 0.9, 0.9, 2800, 0.15, 0.24, 1) for _ in range(3)], 'escopeta')
    evento('arma.escopeta_bomba_rack', [mecanismo([(0.0, 600, 2500, 1.0, 400), (0.04, 2000, 6000, 0.5, 0), (0.2, 600, 2500, 1.0, 450),
                                                   (0.23, 2500, 7000, 0.6, 0)], 0.4)], 'bomba')
    evento('arma.escopeta_cartucho', [cartucho() for _ in range(2)], 'cartucho')
    evento('arma.rifle', [D(1.2, 80, 1.3, 1.3, 0.8, 3800, 0.2, 0.26, 1) for _ in range(3)], 'disparo')
    evento('arma.rifle_palanca', [mecanismo([(0.0, 900, 3500, 0.9, 700), (0.03, 2500, 7000, 0.5, 0), (0.2, 900, 3500, 1.0, 800),
                                             (0.22, 2500, 8000, 0.6, 1600)], 0.35)], 'palanca')
    evento('arma.rifle_cartucho', [cartucho() for _ in range(2)], 'cartucho')
    evento('arma.fusil', [D(0.6, 90, 1.0, 1.4, 0.45, 4500, 0.3, 0.16, 1) for _ in range(3)], 'fusil')
    evento('arma.francotirador', [D(1.9, 70, 1.5, 1.8, 1.4, 4000, 0.15, 0.42, 1) for _ in range(2)], 'francotirador')
    evento('arma.francotirador_cerrojo', [mecanismo([(0.0, 1000, 3500, 0.8, 0), (0.12, 1500, 5000, 0.7, 0), (0.32, 1500, 5000, 0.8, 0),
                                                     (0.42, 1000, 3500, 1.0, 900)], 0.55)], 'cerrojo')
    evento('arma.lanzapapas', [norm(mezclar(D(0.9, 55, 1.3, 0.3, 0.6, 1500, 0.0, 0.2, 1), bajos(ruido(int(0.5 * SR)), 500)
                                            * env(t_(0.5), 0.005, 0.12) * 0.8), 0.9) for _ in range(2)], 'lanzapapas')
    evento('arma.lanzapapas_recarga', [norm(mezclar(mecanismo([(0.0, 400, 1500, 0.8, 0), (0.6, 2000, 6000, 0.6, 1800)], 0.9),
                                                    pad(papa_golpe() * 0.3, int(0.9 * SR))), 0.7)], 'recarga')
    evento('arma.papa_golpe', [papa_golpe() for _ in range(2)], 'papa')
    evento('arma.lanzagranadas', [norm(mezclar(D(0.7, 60, 1.4, 0.4, 0.4, 1800, 0.3, 0.2, 1),
                                               tono(t_(0.3), 140 * np.exp(-t_(0.3) / 0.05) + 70) * env(t_(0.3), 0.001, 0.06)), 0.9)
                                  for _ in range(2)], 'granada')
    evento('arma.explosion', [explosion(2.0) for _ in range(2)], 'explosion')
    evento('arma.ametralladora', [D(0.5, 85, 1.1, 1.3, 0.35, 3800, 0.3, 0.12, 1) for _ in range(3)], 'ametralladora')
    evento('arma.lanzacohetes', [norm(mezclar(D(1.2, 50, 1.6, 0.6, 0.9, 2200, 0.0, 0.3, 1),
                                              banda(ruido(int(1.2 * SR)), 300, 3000) * env(t_(1.2), 0.02, 0.35) * 1.2), 0.95)], 'cohete')
    evento('arma.lanzacohetes_recarga', [mecanismo([(0.0, 500, 1800, 0.8, 0), (0.4, 600, 2200, 0.7, 0), (0.75, 1200, 5000, 1.0, 900)], 1.0)],
           'recarga')
    evento('arma.explosion_grande', [explosion(3.0, True)], 'explosion')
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
