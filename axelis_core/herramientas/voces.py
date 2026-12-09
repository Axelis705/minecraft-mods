#!/usr/bin/env python3
"""Voces de los personajes del Core 2.0, hechas con síntesis (numpy) y guardadas en .ogg con ffmpeg.

    python3 axelis_core/herramientas/voces.py

No son palabras: son sílabas cortas (como en los juegos donde los personajes "hablan" con sonidos). Cada vez que un personaje abre
la boca al hablar suena una al azar, con el TONO de ese personaje (NpcDef.voz: 0.75 grave, 1 normal, 1.3 agudo), así cada uno
tiene su voz sin grabar nada. También: risa, sorpresa, suspiro y gruñido (suenan solos al cambiar de emoción).

Cómo se hace una sílaba: un zumbido con muchos armónicos (la "garganta") al que se le dejan pasar dos bandas (los formantes, que son
lo que distingue una "a" de una "i"), con un ataque rápido y una caída suave.
"""
import os
import subprocess
import tempfile
import wave

import numpy as np

SR = 44100
A = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "axelis_core")
VOCALES = {"a": (800, 1250), "e": (480, 1900), "i": (310, 2300), "o": (480, 900), "u": (340, 720), "m": (260, 1000)}
rng = np.random.default_rng(7)


def garganta(f0, dur, vibrato=0.0, aspero=0.0):
    """Zumbido con armónicos; f0 puede ser un número o una curva (arreglo) para que la voz suba o baje."""
    n = int(SR * dur)
    t = np.arange(n) / SR
    f = np.full(n, float(f0)) if np.isscalar(f0) else np.interp(np.linspace(0, 1, n), np.linspace(0, 1, len(f0)), f0)
    f = f * (1 + vibrato * np.sin(2 * np.pi * 5.5 * t))
    fase = 2 * np.pi * np.cumsum(f) / SR
    x = sum(np.sin(k * fase) / k for k in range(1, 26))
    if aspero:
        x = x * (1 - aspero + aspero * (0.5 + 0.5 * np.sign(np.sin(2 * np.pi * 34 * t))))
    return x


def formantes(x, f1, f2, aire=0.0):
    """Deja pasar dos bandas alrededor de f1 y f2 (en el espectro) y añade un poco de aire (ruido) si se pide."""
    if aire:
        x = x + aire * rng.standard_normal(len(x)) * np.max(np.abs(x))
    X = np.fft.rfft(x)
    fr = np.fft.rfftfreq(len(x), 1 / SR)
    g = 0.05 + np.exp(-((fr - f1) / 130.0) ** 2) + 0.7 * np.exp(-((fr - f2) / 190.0) ** 2) + 0.15 * np.exp(-((fr - 3000) / 500.0) ** 2)
    g *= 1 / (1 + (fr / 5200.0) ** 4)
    return np.fft.irfft(X * g, len(x))


def envolvente(n, ataque=0.008, caida=0.05):
    e = np.ones(n)
    a, c = int(SR * ataque), int(SR * caida)
    e[:a] = np.linspace(0, 1, a)
    e[-c:] = np.linspace(1, 0, c) ** 1.5
    return e


def silaba(vocal, f0=205.0, dur=0.095, sube=1.0):
    f1, f2 = VOCALES[vocal]
    x = formantes(garganta(np.array([f0, f0 * sube]), dur, vibrato=0.01), f1, f2, aire=0.03)
    return x * envolvente(len(x), 0.006, 0.045)


def silencio(dur):
    return np.zeros(int(SR * dur))


def guardar(x, nombre):
    x = x / max(1e-9, np.max(np.abs(x))) * 0.8
    d = os.path.join(A, "sounds", "voz")
    os.makedirs(d, exist_ok=True)
    tmp = os.path.join(tempfile.gettempdir(), nombre + ".wav")
    with wave.open(tmp, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes((x * 32767).astype(np.int16).tobytes())
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", tmp, "-c:a", "libvorbis", "-q:a", "4", os.path.join(d, nombre + ".ogg")],
                   check=True)


def todo():
    for i, (v, sube) in enumerate((("a", 1.06), ("e", 0.96), ("i", 1.1), ("o", 0.94), ("u", 1.03), ("a", 0.9), ("e", 1.08), ("m", 1.0)), 1):
        guardar(silaba(v, 205 + (i % 3) * 9, 0.085 + (i % 4) * 0.012, sube), f"silaba_{i}")
    # risa: cuatro "ja" que bajan
    guardar(np.concatenate([np.concatenate([silaba("a", 300 - k * 22, 0.085, 0.92), silencio(0.045)]) for k in range(4)]), "risa")
    # sorpresa: un "¡oh!" que sube rápido, con aire al principio
    x = formantes(garganta(np.array([215, 300, 330]), 0.22), 480, 900, aire=0.08)
    guardar(x * envolvente(len(x), 0.012, 0.12), "sorpresa")
    # suspiro: aire que baja, con un poco de voz grave
    n = int(SR * 0.55)
    aire = rng.standard_normal(n)
    X = np.fft.rfft(aire)
    fr = np.fft.rfftfreq(n, 1 / SR)
    aire = np.fft.irfft(X * np.exp(-((fr - 1500) / 900.0) ** 2), n)
    voz = formantes(garganta(np.array([190, 150, 120]), 0.55), 600, 1000) * 0.5
    e = np.concatenate([np.linspace(0, 1, int(n * 0.2)), np.linspace(1, 0, n - int(n * 0.2)) ** 1.3])
    guardar((aire / np.max(np.abs(aire)) * 0.8 + voz / np.max(np.abs(voz)) * 0.5) * e, "suspiro")
    # gruñido: grave y áspero
    x = formantes(garganta(np.array([120, 105, 98]), 0.34, aspero=0.6), 420, 900, aire=0.04)
    guardar(x * envolvente(len(x), 0.02, 0.14), "grunido")
    # registrar en sounds.json
    import json
    p = os.path.join(A, "sounds.json")
    s = json.load(open(p, encoding="utf-8"))
    s["voz.silaba"] = {"sounds": [{"name": f"axelis_core:voz/silaba_{i}", "volume": 0.8} for i in range(1, 9)]}
    for n_ in ("risa", "sorpresa", "suspiro", "grunido"):
        s["voz." + n_] = {"sounds": [f"axelis_core:voz/{n_}"]}
    json.dump(s, open(p, "w", encoding="utf-8"), indent=2, ensure_ascii=False)
    open(p, "a").write("\n")


if __name__ == "__main__":
    todo()
    print("voces listas")
