#!/usr/bin/env python3
"""Sonidos de Axelis Cocktails (sintetizados desde cero, sin grabaciones):
hipo, desmayo, servir (chorro), descorchar, brindis (choque de copas), agitar (coctelera con hielo), pisar (uvas aplastadas),
burbujas (fermentando), goteo (alambique), lanzar (botella al aire), atrapar, aplausos, hielo, tijeras (poda) y tapa (barril).
Uso: python3 herramientas/sonidos.py"""
import json
import os
import subprocess

import numpy as np
from scipy.signal import butter, sosfilt

SR = 44100
AQUI = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(AQUI, "..", "src", "main", "resources", "assets", "axelis_cocktails", "sounds")
rng = np.random.default_rng(1844)


def t_(d):
    return np.arange(int(d * SR)) / SR


def banda(x, lo, hi, orden=2):
    sos = butter(orden, [max(20, lo) / (SR / 2), min(hi, SR / 2 - 200) / (SR / 2)], btype="band", output="sos")
    return sosfilt(sos, x)


def bajos(x, f, orden=2):
    return sosfilt(butter(orden, f / (SR / 2), output="sos"), x)


def altos(x, f, orden=2):
    return sosfilt(butter(orden, f / (SR / 2), btype="high", output="sos"), x)


def env(n, a, d, forma=1.0):
    """Ataque lineal de a segundos y caída exponencial de d segundos."""
    t = np.arange(n) / SR
    e = np.minimum(1, t / max(1e-4, a)) * np.exp(-np.maximum(0, t - a) / max(1e-4, d)) ** forma
    return e


def ruido(d):
    return rng.standard_normal(int(d * SR))


def mezclar(dur, *partes):
    """partes = (inicio_segundos, señal)."""
    out = np.zeros(int(dur * SR))
    for ini, x in partes:
        a = int(ini * SR)
        b = min(len(out), a + len(x))
        if b > a:
            out[a:b] += x[:b - a]
    return out


def tono(f, d, fin=None):
    t = t_(d)
    if fin is None:
        return np.sin(2 * np.pi * f * t)
    fr = f * (fin / f) ** (t / d)
    return np.sin(2 * np.pi * np.cumsum(fr) / SR)


def guardar(x, nombre, vol=0.85):
    x = np.asarray(x, float)
    m = np.max(np.abs(x)) or 1
    x = x / m * vol
    k = int(0.003 * SR)
    x[:k] *= np.linspace(0, 1, k)
    x[-k:] *= np.linspace(1, 0, k)
    os.makedirs(OUT, exist_ok=True)
    ruta = os.path.join(OUT, nombre + ".ogg")
    raw = ruta + ".raw"
    (x * 32767).astype("<i2").tofile(raw)
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-f", "s16le", "-ar", str(SR), "-ac", "1", "-i", raw, "-c:a", "libvorbis", "-q:a", "5",
                    ruta], check=True)
    os.remove(raw)


# ---------------------------------------------------------------------------------------------------------------------------- sonidos

def hipo(var):
    """'¡hic!': golpe de glotis + vocal corta que sube."""
    d = 0.32
    f0 = [330, 360, 300][var]
    v = tono(f0, 0.16, f0 * 1.5)
    voz = (v + 0.5 * np.sign(v) * 0.3) * env(len(v), 0.004, 0.05)
    voz = banda(voz + 0.3 * ruido(0.16) * env(len(v), 0.002, 0.02), 250, 3500)
    golpe = bajos(ruido(0.03), 900) * env(int(0.03 * SR), 0.001, 0.008)
    return mezclar(d, (0, golpe * 0.6), (0.012, voz))


def desmayo():
    """Silbido que baja (se va la cabeza), latido y golpe sordo al caer."""
    d = 1.6
    silbido = tono(900, 0.9, 120) * env(int(0.9 * SR), 0.05, 0.5) * 0.4
    zumbido = banda(ruido(0.9), 200, 1200) * env(int(0.9 * SR), 0.3, 0.4) * 0.3
    lat = sum(mezclar(0.5, (i * 0.22, bajos(ruido(0.08), 120) * env(int(0.08 * SR), 0.005, 0.03))) for i in range(2))
    golpe = bajos(ruido(0.35), 180, 3) * env(int(0.35 * SR), 0.003, 0.08) * 2.2
    tela = banda(ruido(0.25), 800, 4000) * env(int(0.25 * SR), 0.002, 0.05) * 0.35
    return mezclar(d, (0, silbido + zumbido), (0.45, lat), (1.05, golpe), (1.05, tela))


def servir(var):
    """Chorro de líquido en un vaso: ruido con 'glu glu' (modulado) cuya nota sube al llenarse."""
    d = 1.15
    n = int(d * SR)
    t = np.arange(n) / SR
    base = ruido(d)
    agua = barrido_simple(base, 500 + var * 60, 1400 + var * 100)
    glu = 0.55 + 0.45 * np.sin(2 * np.pi * (11 + 3 * var) * t + np.sin(2 * np.pi * 2.3 * t) * 2)
    burb = np.zeros(n)
    for _ in range(26):
        p = rng.uniform(0.05, d - 0.1)
        f = rng.uniform(700, 1700) * (1 + p / d * 0.6)
        b = tono(f, 0.03, f * 1.6) * env(int(0.03 * SR), 0.002, 0.008)
        burb += mezclar(d, (p, b * rng.uniform(0.2, 0.5)))
    e = np.minimum(1, t / 0.05) * np.minimum(1, (d - t) / 0.18)
    return (agua * glu * 0.9 + burb) * e


def barrido_simple(x, f0, f1, pasos=24):
    n = len(x)
    out = np.zeros(n)
    blo = n // pasos + 1
    for i in range(pasos):
        a, b = i * blo, min(n, (i + 1) * blo)
        f = f0 * (f1 / f0) ** (i / (pasos - 1))
        y = banda(x[max(0, a - 400):b], f * 0.6, f * 1.6)
        out[a:b] = y[-(b - a):]
    return out


def descorchar():
    """¡Pop! del corcho: golpe hueco con nota que baja y un poquito de gas."""
    d = 0.6
    pop = tono(620, 0.09, 260) * env(int(0.09 * SR), 0.001, 0.025)
    clic = altos(ruido(0.01), 2000) * env(int(0.01 * SR), 0.0005, 0.002) * 0.6
    gas = banda(ruido(0.45), 3000, 9000) * env(int(0.45 * SR), 0.01, 0.15) * 0.25
    return mezclar(d, (0, clic), (0.003, pop), (0.03, gas))


def cristal(f, d, brillo=1.0):
    """Campanita de vidrio: parciales inarmónicos que se apagan."""
    x = np.zeros(int(d * SR))
    for k, (mult, amp, cae) in enumerate(((1, 1, 0.5), (2.76, 0.6, 0.3), (5.4, 0.35 * brillo, 0.18), (8.93, 0.2 * brillo, 0.1))):
        x += amp * tono(f * mult * (1 + rng.uniform(-0.003, 0.003)), d) * env(len(x), 0.001, d * cae)
    return x


def brindis():
    """Dos copas que chocan: clink brillante con un segundo rebote."""
    d = 1.3
    a = cristal(2350, 1.2)
    b = cristal(2780, 1.1) * 0.8
    golpe = altos(ruido(0.008), 3000) * env(int(0.008 * SR), 0.0003, 0.002)
    return mezclar(d, (0, golpe), (0.001, a), (0.006, b), (0.09, cristal(2350, 0.6) * 0.18))


def agitar(var):
    """Coctelera con hielo: dos sacudidas, ráfagas de cubitos chocando contra el metal."""
    d = 0.5
    out = np.zeros(int(d * SR))
    for golpe in (0.0, 0.22):
        for _ in range(16):
            p = golpe + rng.uniform(0, 0.12)
            f = rng.uniform(2500, 6000)
            c = cristal(f, 0.05, 0.5) * rng.uniform(0.15, 0.45)
            out += mezclar(d, (p, c))
        metal = banda(ruido(0.12), 1500 + var * 300, 7000) * env(int(0.12 * SR), 0.004, 0.04)
        out += mezclar(d, (golpe, metal * 0.6))
        out += mezclar(d, (golpe + 0.005, bajos(ruido(0.05), 300) * env(int(0.05 * SR), 0.002, 0.015) * 0.6))
    return out


def pisar(var):
    """Pie que aplasta uvas: golpe blando + jugo que salpica."""
    d = 0.45
    blando = bajos(ruido(0.12), 260 + var * 40, 3) * env(int(0.12 * SR), 0.004, 0.035) * 1.8
    jugo = banda(ruido(0.3), 900, 4500) * env(int(0.3 * SR), 0.01, 0.07) * 0.5
    burb = sum(mezclar(0.3, (rng.uniform(0.02, 0.2), tono(f, 0.025, f * 1.8) * env(int(0.025 * SR), 0.001, 0.006) * 0.3))
               for f in rng.uniform(500, 1400, 7))
    return mezclar(d, (0, blando), (0.015, jugo), (0.03, burb))


def burbujas():
    """Fermentando: burbujitas sueltas que suben de nota."""
    d = 2.0
    out = np.zeros(int(d * SR))
    for _ in range(22):
        p = rng.uniform(0, d - 0.1)
        f = rng.uniform(300, 900)
        b = tono(f, 0.05, f * 2.2) * env(int(0.05 * SR), 0.002, 0.012) * rng.uniform(0.2, 0.6)
        out += mezclar(d, (p, b))
    out += banda(ruido(d), 150, 500) * 0.05
    return out


def goteo():
    """Gota del alambique cayendo en la botella: 'plic' que sube y un eco hueco."""
    d = 0.5
    gota = tono(900, 0.06, 2100) * env(int(0.06 * SR), 0.001, 0.015)
    hueco = tono(420, 0.3) * env(int(0.3 * SR), 0.002, 0.07) * 0.25
    return mezclar(d, (0, gota), (0.004, hueco))


def lanzar(var):
    """Botella que sale volando girando: 'fwip fwip' de aire."""
    d = 0.5
    t = t_(d)
    x = banda(ruido(d), 500 + var * 100, 3500)
    giro = 0.5 + 0.5 * np.sin(2 * np.pi * (16 + var * 4) * t) ** 2
    e = env(len(x), 0.03, 0.15)
    return x * giro * e


def atrapar(var):
    """Atrapar la botella: palmada en la mano + toquecito de vidrio."""
    d = 0.35
    palma = banda(ruido(0.06), 400, 3000) * env(int(0.06 * SR), 0.001, 0.012) * 1.3
    cuerpo = bajos(ruido(0.07), 300) * env(int(0.07 * SR), 0.002, 0.02) * 0.9
    vidrio = cristal(1700 + var * 150, 0.25, 0.4) * 0.12
    return mezclar(d, (0, palma), (0, cuerpo), (0.004, vidrio))


def aplausos():
    """Aplausos de un público pequeño (y un silbido de emoción)."""
    d = 2.6
    out = np.zeros(int(d * SR))
    for _ in range(9):
        ritmo = rng.uniform(0.13, 0.2)
        p = rng.uniform(0, 0.15)
        tim = rng.uniform(900, 2200)
        while p < d - 0.1:
            c = banda(ruido(0.025), tim * 0.5, tim * 2.5) * env(int(0.025 * SR), 0.0007, 0.006) * rng.uniform(0.5, 1)
            vol = min(1, p / 0.25) * min(1, (d - p) / 0.9)
            out += mezclar(d, (p, c * vol))
            p += ritmo * rng.uniform(0.85, 1.15)
    silbido = tono(1800, 0.5, 2600) * env(int(0.5 * SR), 0.05, 0.25) * 0.12
    return out + mezclar(d, (0.5, silbido))


def hielo(var):
    """Cubitos de hielo cayendo en un vaso."""
    d = 0.6
    out = np.zeros(int(d * SR))
    for i in range(3 + var):
        p = i * rng.uniform(0.06, 0.12)
        out += mezclar(d, (p, cristal(rng.uniform(2600, 4200), 0.2, 0.6) * rng.uniform(0.35, 0.7)))
        out += mezclar(d, (p, altos(ruido(0.01), 3000) * env(int(0.01 * SR), 0.0005, 0.002) * 0.4))
    return out


def tijeras():
    """Tijeras de podar: dos 'chak' metálicos (abrir y cortar)."""
    d = 0.4
    def chak(f):
        return mezclar(0.08, (0, banda(ruido(0.06), f, f * 3) * env(int(0.06 * SR), 0.0008, 0.012)), (0, cristal(f * 1.6, 0.08, 0.3) * 0.2))
    rama = bajos(ruido(0.05), 700) * env(int(0.05 * SR), 0.001, 0.015) * 0.7
    return mezclar(d, (0, chak(1800) * 0.5), (0.14, chak(2200)), (0.145, rama))


def tapa():
    """Tapa de madera del barril: golpe hueco grave."""
    d = 0.5
    golpe = bajos(ruido(0.2), 400, 3) * env(int(0.2 * SR), 0.002, 0.04) * 1.8
    hueco = tono(140, 0.35) * env(int(0.35 * SR), 0.003, 0.09) * 0.6
    madera = banda(ruido(0.05), 900, 3000) * env(int(0.05 * SR), 0.001, 0.01) * 0.5
    return mezclar(d, (0, golpe), (0, hueco), (0, madera))


SONIDOS = {
    "hipo": [lambda: hipo(0), lambda: hipo(1), lambda: hipo(2)],
    "desmayo": [desmayo],
    "servir": [lambda: servir(0), lambda: servir(1)],
    "descorchar": [descorchar],
    "brindis": [brindis],
    "agitar": [lambda: agitar(0), lambda: agitar(1), lambda: agitar(2)],
    "pisar": [lambda: pisar(0), lambda: pisar(1), lambda: pisar(2)],
    "burbujas": [burbujas],
    "goteo": [goteo],
    "lanzar": [lambda: lanzar(0), lambda: lanzar(1)],
    "atrapar": [lambda: atrapar(0), lambda: atrapar(1)],
    "aplausos": [aplausos],
    "hielo": [lambda: hielo(0), lambda: hielo(1)],
    "tijeras": [tijeras],
    "tapa": [tapa],
}

if __name__ == "__main__":
    js = {}
    for nombre, fs in SONIDOS.items():
        archivos = []
        for i, f in enumerate(fs):
            n = nombre if len(fs) == 1 else f"{nombre}{i + 1}"
            guardar(f(), n, 0.8 if nombre not in ("aplausos", "burbujas") else 0.7)
            archivos.append(f"axelis_cocktails:{n}")
        js[nombre] = {"sounds": archivos, "subtitle": f"axelis_cocktails.sub.{nombre}"}
    with open(os.path.join(OUT, "..", "sounds.json"), "w", encoding="utf-8") as fh:
        json.dump(js, fh, indent=2, ensure_ascii=False)
    print("sonidos listos:", ", ".join(SONIDOS))
