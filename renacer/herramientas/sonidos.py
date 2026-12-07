#!/usr/bin/env python3
"""Hace los sonidos propios del ritual del Renacer (síntesis con numpy; sin muestras de nadie).

    python3 renacer/herramientas/sonidos.py          # escribe los .ogg en src/main/resources/assets/renacer/sounds
    python3 renacer/herramientas/sonidos.py --wav    # además deja los .wav en /tmp para escucharlos

grieta_abre: el aire se rompe (chasquido, desgarro, cristales y un golpe grave).
vacio:       el zumbido de la otra dimensión.
coro:        un coro que crece cuando sale el cuerpo.
latido:      tres latidos que se aceleran (el corazón vuelve).
renace:      golpe brillante con campanas y cola larga.
grieta_cierra: succión y portazo de la grieta al cerrarse.
alma:        el alma se separa del cuerpo al morir.
"""
import os
import subprocess
import sys
import tempfile

import numpy as np
from scipy import signal

SR = 44100
AQUI = os.path.dirname(os.path.abspath(__file__))
SALIDA = os.path.join(AQUI, "..", "src", "main", "resources", "assets", "renacer", "sounds")
rng = np.random.default_rng(1234)


def t_(seg):
    return np.arange(int(seg * SR)) / SR


def env(n, ataque, caida, total=None):
    """Envolvente: sube en `ataque` s y baja exponencial con constante `caida` s."""
    t = np.arange(n) / SR
    e = np.minimum(1, t / max(ataque, 1e-4)) * np.exp(-np.maximum(0, t - ataque) / caida)
    return e


def pasa(x, lo=None, hi=None, orden=4):
    if lo and hi:
        sos = signal.butter(orden, [lo, hi], btype="band", fs=SR, output="sos")
    elif lo:
        sos = signal.butter(orden, lo, btype="high", fs=SR, output="sos")
    else:
        sos = signal.butter(orden, hi, btype="low", fs=SR, output="sos")
    return signal.sosfilt(sos, x)


def reverb(x, seg=2.2, mezcla=0.35, brillo=5000):
    n = int(seg * SR)
    ir = rng.standard_normal(n) * np.exp(-np.arange(n) / SR / (seg / 6.5))
    ir = pasa(ir, hi=brillo)
    ir /= np.sqrt(np.sum(ir ** 2))
    mojado = signal.fftconvolve(x, ir)
    seco = np.concatenate([x, np.zeros(len(mojado) - len(x))])
    return (1 - mezcla) * seco + mezcla * mojado * 2.2


def norm(x, pico=0.89):
    m = np.max(np.abs(x)) + 1e-9
    return x / m * pico


def fundido(x, entra=0.005, sale=0.08):
    n = len(x)
    a, b = int(entra * SR), int(sale * SR)
    x = x.copy()
    if a:
        x[:a] *= np.linspace(0, 1, a)
    if b:
        x[-b:] *= np.linspace(1, 0, b)
    return x


def sierra(f, t, fase=0.0):
    return 2 * ((f * t + fase) % 1.0) - 1


# ---------------------------------------------------------------- sonidos

def grieta_abre():
    dur = 3.4
    n = int(dur * SR)
    x = np.zeros(n)
    t = t_(dur)
    # chasquido inicial (como un hielo que se parte)
    for k in range(9):
        i0 = int((0.0 + k * 0.018 + rng.random() * 0.01) * SR)
        m = int(0.03 * SR)
        clic = rng.standard_normal(m) * np.exp(-np.arange(m) / SR / 0.004)
        x[i0:i0 + m] += pasa(clic, lo=1500) * (1.0 - k * 0.08)
    # desgarro: ruido con un filtro que baja de agudo a grave
    ruido = rng.standard_normal(n)
    corte = np.linspace(6000, 300, n)
    desg = np.zeros(n)
    bloque = 2048
    for i in range(0, n, bloque):
        c = float(corte[i])
        sos = signal.butter(2, [max(80, c * 0.5), min(SR / 2 - 100, c * 1.6)], btype="band", fs=SR, output="sos")
        desg[i:i + bloque] = signal.sosfilt(sos, ruido[i:i + bloque])
    desg *= env(n, 0.05, 0.9) * 0.9
    x += desg
    # chisporroteo (como electricidad) los primeros 1.5 s
    chis = (rng.random(n) < 0.0025) * rng.standard_normal(n)
    chis = pasa(chis, lo=2500) * env(n, 0.02, 0.6) * 3
    x += chis
    # cristales que se rompen (campanitas agudas que decaen)
    for k in range(26):
        i0 = int((0.02 + rng.random() * 0.7) * SR)
        f = 2200 + rng.random() * 5200
        m = int(0.5 * SR)
        tt = np.arange(m) / SR
        ping = np.sin(2 * np.pi * f * tt) * np.exp(-tt / (0.05 + rng.random() * 0.12))
        x[i0:i0 + m] += ping[: max(0, min(m, n - i0))] * (0.18 + rng.random() * 0.2)
    # golpe grave y retumbo
    boom = np.sin(2 * np.pi * (48 * np.exp(-t * 2.5) + 28) * t) * env(n, 0.01, 0.55)
    x += boom * 1.3
    x += pasa(rng.standard_normal(n), hi=120) * env(n, 0.2, 1.2) * 1.5
    return fundido(norm(reverb(x, 2.6, 0.4)), 0.0, 0.6)


def vacio():
    dur = 6.0
    t = t_(dur)
    n = len(t)
    x = np.zeros(n)
    # zumbido grave que late (dos notas que se rozan)
    for f, a in ((55, 0.5), (55.7, 0.45), (82.4, 0.3), (110.3, 0.18)):
        x += a * np.sin(2 * np.pi * f * t + rng.random() * 6)
    # armónicos altos que brillan (como estrellas)
    for k in range(9):
        f = 600 * (k + 1) ** 0.5 + rng.random() * 40
        trem = 0.5 + 0.5 * np.sin(2 * np.pi * (0.3 + rng.random() * 0.7) * t + rng.random() * 6)
        x += 0.05 * np.sin(2 * np.pi * f * t) * trem
    # susurros (ruido filtrado que va y viene)
    sus = pasa(rng.standard_normal(n), 900, 2600) * (0.5 + 0.5 * np.sin(2 * np.pi * 0.4 * t)) * 0.35
    x += sus
    # sube un poco el tono al final
    sube = np.sin(2 * np.pi * np.cumsum(70 + 60 * (t / dur) ** 2) / SR) * 0.25 * (t / dur)
    x += sube
    x *= np.minimum(1, t / 1.2) * np.minimum(1, (dur - t) / 1.5)
    return fundido(norm(reverb(x, 3.0, 0.45, 3000), 0.8))


def coro():
    dur = 5.5
    t = t_(dur)
    n = len(t)
    x = np.zeros(n)
    # La mayor: A3 C#4 E4 A4 E5, varias voces un poco desafinadas, con vibrato
    notas = [220.0, 277.18, 329.63, 440.0, 659.25]
    for f in notas:
        for v in range(4):
            det = f * (1 + (rng.random() - 0.5) * 0.008)
            vib = 1 + 0.006 * np.sin(2 * np.pi * (5.0 + rng.random()) * t + rng.random() * 6)
            fase = np.cumsum(det * vib) / SR
            x += 2 * ((fase + rng.random()) % 1.0) - 1
    # formantes de "aaa" (bandas que dejan pasar la voz)
    voz = pasa(x, 600, 900, 2) * 1.0 + pasa(x, 1000, 1300, 2) * 0.7 + pasa(x, 2400, 2800, 2) * 0.25
    voz *= np.minimum(1, (t / 2.4) ** 1.6) * np.minimum(1, (dur - t) / 1.4)
    aire = pasa(rng.standard_normal(n), 3000, 8000) * 0.04 * np.minimum(1, t / 2.0) * np.minimum(1, (dur - t) / 1.2)
    return fundido(norm(reverb(voz + aire, 3.4, 0.55, 6000), 0.85))


def latido():
    dur = 2.6
    t = t_(dur)
    n = len(t)
    x = np.zeros(n)

    def golpe(i0, fuerza, f0=62):
        m = int(0.35 * SR)
        tt = np.arange(m) / SR
        g = np.sin(2 * np.pi * (f0 * np.exp(-tt * 6) + 34) * tt) * np.exp(-tt / 0.09) * fuerza
        g += pasa(rng.standard_normal(m), hi=180) * np.exp(-tt / 0.03) * 0.4 * fuerza
        j = min(n, i0 + m)
        x[i0:j] += g[: j - i0]

    tiempos = [0.0, 0.95, 1.7]
    for k, s in enumerate(tiempos):
        golpe(int(s * SR), 0.8 + 0.1 * k)
        golpe(int((s + 0.24 - 0.03 * k) * SR), 0.55 + 0.1 * k, 70)
    return fundido(norm(reverb(x, 1.2, 0.2, 2000), 0.95))


def renace():
    dur = 4.5
    t = t_(dur)
    n = len(t)
    x = np.zeros(n)
    # golpe grave
    x += np.sin(2 * np.pi * (70 * np.exp(-t * 4) + 32) * t) * env(n, 0.005, 0.45) * 1.4
    x += pasa(rng.standard_normal(n), hi=200) * env(n, 0.002, 0.25) * 1.2
    # campanas (parciales inarmónicos de campana) en La mayor agudo
    for f0, a in ((880.0, 0.5), (1108.7, 0.35), (1318.5, 0.35), (1760.0, 0.25)):
        for r, ar in ((1.0, 1.0), (2.0, 0.5), (2.76, 0.35), (5.4, 0.2), (8.93, 0.12)):
            x += a * ar * np.sin(2 * np.pi * f0 * r * t + rng.random() * 6) * env(n, 0.003, 0.9 / r ** 0.4)
    # brillo (chispas) que sube
    chis = (rng.random(n) < 0.004) * rng.standard_normal(n)
    x += pasa(chis, lo=5000) * env(n, 0.05, 1.0) * 2.5
    # soplo
    x += pasa(rng.standard_normal(n), 400, 3000) * env(n, 0.02, 0.35) * 0.5
    return fundido(norm(reverb(x, 3.2, 0.45, 7000), 0.9))


def grieta_cierra():
    dur = 1.6
    t = t_(dur)
    n = len(t)
    # succión: ruido que sube de grave a agudo y se corta
    ruido = rng.standard_normal(n)
    corte = np.linspace(200, 5000, n) ** 1.0
    x = np.zeros(n)
    bloque = 1024
    for i in range(0, n, bloque):
        c = float(corte[i])
        sos = signal.butter(2, [max(80, c * 0.5), min(SR / 2 - 100, c * 1.5)], btype="band", fs=SR, output="sos")
        x[i:i + bloque] = signal.sosfilt(sos, ruido[i:i + bloque])
    x *= np.minimum(1, t / 0.7) ** 2 * (t < 0.72)
    # portazo
    i0 = int(0.72 * SR)
    m = n - i0
    tt = np.arange(m) / SR
    x[i0:] += np.sin(2 * np.pi * (55 * np.exp(-tt * 5) + 30) * tt) * np.exp(-tt / 0.18) * 1.6
    x[i0:] += pasa(rng.standard_normal(m), hi=400) * np.exp(-tt / 0.05)
    return fundido(norm(reverb(x, 1.8, 0.35)), 0.01, 0.3)


def alma():
    dur = 3.2
    t = t_(dur)
    n = len(t)
    # viento que sube y un silbido de alma
    viento = pasa(rng.standard_normal(n), 300, 1400) * np.minimum(1, t / 0.6) * np.exp(-np.maximum(0, t - 1.4) / 0.8) * 0.7
    f = 420 + 380 * (t / dur) ** 0.7
    silbo = np.sin(2 * np.pi * np.cumsum(f * (1 + 0.01 * np.sin(2 * np.pi * 6 * t))) / SR) * np.minimum(1, t / 0.4) * np.exp(-t / 1.4) * 0.45
    campana = np.sin(2 * np.pi * 523.25 * t) * env(n, 0.004, 1.2) * 0.3 + np.sin(2 * np.pi * 523.25 * 2.76 * t) * env(n, 0.004, 0.5) * 0.12
    return fundido(norm(reverb(viento + silbo + campana, 2.5, 0.45, 4000), 0.8))


SONIDOS = {
    "grieta_abre": grieta_abre,
    "vacio": vacio,
    "coro": coro,
    "latido": latido,
    "renace": renace,
    "grieta_cierra": grieta_cierra,
    "alma": alma,
}


def main():
    os.makedirs(SALIDA, exist_ok=True)
    wav = "--wav" in sys.argv
    tmp = tempfile.mkdtemp()
    from scipy.io import wavfile
    for nombre, f in SONIDOS.items():
        x = f()
        pcm = np.int16(np.clip(x, -1, 1) * 32767)
        w = os.path.join(tmp, nombre + ".wav")
        wavfile.write(w, SR, pcm)
        ogg = os.path.join(SALIDA, nombre + ".ogg")
        subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", w, "-ac", "1", "-c:a", "libvorbis", "-q:a", "5", ogg], check=True)
        print(f"  {nombre}.ogg  {len(x) / SR:.1f} s  {os.path.getsize(ogg) // 1024} KB")
        if wav:
            print("    wav:", w)


if __name__ == "__main__":
    main()
