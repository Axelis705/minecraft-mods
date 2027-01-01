"""Grabaciones reales (CC0) y cómo se mezclan. Las bibliotecas se bajan de GitHub a SON (ver CREDITOS_SONIDOS.txt):
  sgossner/VCSL y sgossner/VSCO-2-CE (Versilian Studios, CC0) y ChrisWu132/game-sfx (Kenney, OpenGameArt y Freesound, CC0)."""
import functools
import glob
import os
import re
import subprocess

import numpy as np
from scipy import signal

SON = os.environ.get("SON", "/home/claude/son")
SR = 44100
RNG = np.random.default_rng(7)
S = "VCSL/Idiophones/Struck Idiophones/"
ALIAS = {
    "gong_f": S + "Gong 1/gong_f.wav", "gong_fff": S + "Gong 1/gong_fff.wav", "gong_mf": S + "Gong 1/gong_mf.wav", "gong_p": S + "Gong 1/gong_p.wav",
    "gong2": S + "Gong 2/hit_full1.mp3", "gong2_f": S + "Gong 2/hit_full2_loudest_ST.mp3", "gong_raspa": S + "Gong 1/gong_scrape_mf.wav", "gong_raspa2": S + "Gong 2/scrape1.mp3",
    "tubo_re": S + "Tubular Bells 1/chimes_D3_ff_rr1.wav", "tubo_do": S + "Tubular Bells 1/chimes_C3_f_rr1.wav", "tubo_la": S + "Tubular Bells 1/chimes_A#3_ff_rr1.wav",
    "tubo_fa": S + "Tubular Bells 1/chimes_F#3_fff_rr1.wav", "tubo_mi": S + "Tubular Bells 1/chimes_E3_ff_rr2.wav", "tubo_re_p": S + "Tubular Bells 1/chimes_D3_pp_rr3.wav",
    "yunque1": S + "Anvil/Anvil_Hit1_v3_rr1_Mid.wav", "yunque2": S + "Anvil/Anvil_Hit2_v3_rr1_Mid.wav", "yunque3": S + "Anvil/Anvil_Hit3_v3_rr1_Mid.wav",
    "freno": S + "Brake Drum/BrakeDrum1_Hammer_v3_rr1_Mid.wav", "freno_s": S + "Brake Drum/BrakeDrum1_Susp_v3_rr1_Mid.wav", "freno_arco": S + "Brake Drum/BrakeDrum1_Bowed_rr2_Mid.wav",
    "plato_f": S + "Suspended Cymbal 1/susCymb1_hit_fff1.wav", "plato_crece": S + "Suspended Cymbal 1/susCymb1_cresc_2s.wav", "plato_crece4": S + "Suspended Cymbal 1/susCymb1_cresc_4s.wav",
    "plato_arco": S + "Suspended Cymbal 1/susCymb1_bow_13.wav", "plato_arco2": S + "Suspended Cymbal 2/susCymb2_bowed_4.wav", "plato_raspa": S + "Suspended Cymbal 1/susCymb1_scrape_1.wav",
    "plato_campana": S + "Suspended Cymbal 1/susCymb1_hit_bell_fff1.wav", "choque": S + "Clash Cymbals 2/cymbal_crash2_fff1.wav",
    "bombo": "VCSL/Membranophones/Struck Membranophones/Bass Drum 2/bassdrum_hit_ff.wav", "bombo_crece": "VCSL/Membranophones/Struck Membranophones/Bass Drum 2/bassdrum_cresc_med.wav",
    "bombo_frota": "VCSL/Membranophones/Struck Membranophones/Bass Drum 2/bassdrum_rub7.wav", "bombo_rueda": "VCSL/Membranophones/Struck Membranophones/Bass Drum 2/bassdrum_roll_ff.wav",
    "mar": "VCSL/Membranophones/Other Membranophones/Ocean Drum/OceanDrum_Sus_1_Mid.wav",
    "gigante1": "VSCO-2-CE/VSCO 1 Percussion/drums/other/ethnic/giant/mallet/EthnicLargeMallet_hit_ff_1.wav", "gigante2": "VSCO-2-CE/VSCO 1 Percussion/drums/other/ethnic/giant/mallet/EthnicLargeMallet_hit_ff_2.wav",
    "gong_x": "VSCO-2-CE/VSCO 1 Percussion/varMetal/Gong/gong_hit_fff.wav", "gong_roda": "VSCO-2-CE/VSCO 1 Percussion/varMetal/Gong/gong_roll_medium_ff.wav", "gong_roda_l": "VSCO-2-CE/VSCO 1 Percussion/varMetal/Gong/gong_roll_long_f.wav",
    "gong_r1": "VSCO-2-CE/VSCO 1 Percussion/varMetal/Gong/gong_scrape_1.wav", "gong_r3": "VSCO-2-CE/VSCO 1 Percussion/varMetal/Gong/gong_scrape_3.wav", "gong_palma": "VSCO-2-CE/VSCO 1 Percussion/varMetal/Gong/gong_smack_3.wav",
    "viento_ch": S + "Mark Trees/Legacy/windchimes_desc1.wav", "viento_ch2": S + "Mark Trees/Legacy/windchimes_asc1.wav", "viento_r": S + "Mark Trees/Legacy/windchimes_random.wav",
}
for n in range(1, 15):
    ALIAS[f"metal{n}"] = f"VSCO-2-CE/Miscellania Raw/Misc 1/metal_hit{n}.wav"
    ALIAS[f"vidrio{n}"] = f"VSCO-2-CE/Miscellania Raw/Misc 1/glass_break{n if n > 1 else ''}.wav"
for n in ("alien1", "alien2_pp", "alien3_1", "alien4", "alien5", "alien6", "chain_grind", "chaingrindLoop", "brick_scrape", "brick_scrape2", "ambience1", "cymb_gong", "vibraring3", "siren1", "siren3"):
    ALIAS[n] = f"VSCO-2-CE/Miscellania Raw/Misc 1/{n}.wav"
_G = None


def ruta(n):
    global _G
    if n in ALIAS:
        return os.path.join(SON, ALIAS[n])
    if os.path.isabs(n):
        return n
    if _G is None:
        _G = {os.path.basename(p)[:-4]: p for p in glob.glob(SON + "/game-sfx/public/sounds/*/*.mp3")}
    return _G[n]


@functools.lru_cache(maxsize=900)
def _lee(p, canales):
    r = subprocess.run(["ffmpeg", "-v", "error", "-i", p, "-ac", str(canales), "-ar", str(SR), "-f", "f32le", "-"], capture_output=True, check=True).stdout
    x = np.frombuffer(r, "f4").astype("f8")
    return x if canales == 1 else x.reshape(-1, 2)


def voz(n, semis=0.0, corta=True):
    """Una grabación en mono, emparejada a pico 1, sin el silencio del principio; semis: la cambia de tamaño (grave = más grande)."""
    x = _lee(ruta(n), 1)
    x = x / (np.abs(x).max() + 1e-9)
    if corta:
        i = int(np.argmax(np.abs(x) > .02))
        x = x[max(0, i - 60):]
    if semis:
        f = 2 ** (semis / 12)
        k = np.arange(0, len(x) - 1, f)
        if f > 1:
            x = filtro(x, None, SR * .48 / f)
        x = np.interp(k, np.arange(len(x)), x)
    return x


def filtro(x, bajo=None, alto=None, orden=2):
    """Deja pasar de `bajo` a `alto` hertz."""
    if bajo:
        x = signal.sosfilt(signal.butter(orden, bajo, "high", fs=SR, output="sos"), x, axis=0)
    if alto and alto < SR * .49:
        x = signal.sosfilt(signal.butter(orden, alto, "low", fs=SR, output="sos"), x, axis=0)
    return x


def env(x, entra=0.0, dura=None, sale=.05, curva=1.0):
    """Recorta y da forma."""
    x = x[:int(dura * SR)].copy() if dura else x.copy()
    a, b = int(entra * SR), min(len(x), int(sale * SR))
    if a:
        x[:a] *= np.linspace(0, 1, min(a, len(x)))[:len(x[:a])] ** curva
    if b:
        x[-b:] *= np.linspace(1, 0, b) ** 1.5
    return x


def desliza(x, a, b, curva=1.0):
    """Cambia el tono mientras suena: de `a` a `b` semitonos."""
    n, s, i = len(x), [], 0.0
    t = np.linspace(0, 1, 400) ** curva
    vel = 2 ** ((a + (b - a) * t) / 12)
    largo = int(n / vel.mean())
    v = np.interp(np.linspace(0, 1, largo), np.linspace(0, 1, 400), vel)
    p = np.cumsum(v)
    p = p * (n - 2) / p[-1]
    return np.interp(p, np.arange(n), x)


class Mezcla:
    def __init__(self, dura):
        self.x = np.zeros(int(dura * SR) + 1)

    def pon(self, y, t=0.0, g=1.0):
        i = int(t * SR)
        if i >= len(self.x):
            return self
        y = y[:len(self.x) - i]
        self.x[i:i + len(y)] += y * g
        return self


@functools.lru_cache(maxsize=8)
def _ir(seg, brillo, semilla):
    r = np.random.default_rng(semilla)
    n = int(seg * SR)
    t = np.arange(n) / SR
    x = r.standard_normal(n) * 10 ** (-3 * t / seg)
    # las paredes se comen los agudos poco a poco
    y = np.zeros(n)
    for k, (f0, f1, c) in enumerate(((20, 300, 1.15), (300, 1200, 1.0), (1200, 3500, .72), (3500, brillo, .42))):
        y += filtro(x, f0, f1) * 10 ** (-3 * t / seg * (1 / c - 1))
    for d, g in ((.013, .8), (.021, -.6), (.034, .55), (.047, -.45), (.061, .4)):          # primeros rebotes
        y[int(d * SR)] += g * 14
    return y / np.sqrt((y ** 2).sum())


def sala(x, seg=2.6, m=.28, brillo=7000, pre=.015, semilla=1):
    """Una sala de piedra (catedral): el eco de verdad que le falta a una grabación seca."""
    w = signal.fftconvolve(x, _ir(seg, brillo, semilla))
    y = np.zeros(len(x) + int(seg * SR) + int(pre * SR))
    y[:len(x)] += x * (1 - m * .5)
    i = int(pre * SR)
    y[i:i + len(w)] += w[:len(y) - i] * m * 1.5
    return y


def limita(x, pico=.95, empuje=1.0):
    """Más cuerpo sin tronar."""
    x = x / (np.abs(x).max() + 1e-9) * empuje
    x = np.tanh(x * 1.15) / np.tanh(1.15)
    return x / (np.abs(x).max() + 1e-9) * pico


def guarda(x, destino, q=4):
    import soundfile as sf
    os.makedirs(os.path.dirname(destino), exist_ok=True)
    t = destino + ".wav"
    sf.write(t, np.clip(x, -1, 1), SR, subtype="PCM_16")
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", t, "-map_metadata", "-1", "-c:a", "libvorbis", "-q:a", str(q), destino], check=True)
    os.remove(t)


# ------------------------------------------------------------------ la orquesta (para la música)
NOTAS = {"C": 0, "C#": 1, "D": 2, "D#": 3, "E": 4, "F": 5, "F#": 6, "G": 7, "G#": 8, "A": 9, "A#": 10, "B": 11}


def tono(x):
    """La nota de una grabación (midi), por autocorrelación."""
    i = int(np.argmax(np.abs(x) > np.abs(x).max() * .3)) + int(.08 * SR)
    y = x[i:i + int(.35 * SR)]
    if len(y) < 4000:
        y = x[max(0, len(x) // 3):][:int(.3 * SR)]
    y = filtro(y, 28, 2500) * np.hanning(len(y))
    a = signal.fftconvolve(y, y[::-1])[len(y) - 1:]
    a /= a[0] + 1e-9
    lo, hi = int(SR / 1600), int(SR / 30)
    k = lo + int(np.argmax(a[lo:hi]))
    for d in range(lo, k):                                              # la primera cima casi tan alta
        if a[d] > .9 * a[k] and a[d] >= a[d - 1] and a[d] >= a[d + 1]:
            k = d
            break
    return 69 + 12 * np.log2(SR / k / 440)


class Instrumento:
    """Un instrumento hecho de sus grabaciones: nombres con la nota; la octava se averigua oyendo."""

    def __init__(self, patron, volumen=1.0, octava=None, pan=0.0):
        self.v, self.pan = volumen, pan
        self.m = {}
        fs = sorted(glob.glob(os.path.join(glob.escape(SON) + "/" + patron)))
        cru = []
        for p in fs:
            r = re.search(r"_([A-G]#?)(-?\d)(?:_|\.)", os.path.basename(p))
            if r:
                v = re.search(r"_v(\d)", os.path.basename(p))
                cru.append((NOTAS[r[1]] + 12 * (int(r[2]) + 1), int(v[1]) if v else 1, p))
        if octava is None:
            d = [round((tono(_lee(p, 1)) - n) / 12) for n, _, p in cru[:: max(1, len(cru) // 9)]]
            octava = int(np.median(d))
        self.octava = octava
        for n, v, p in cru:
            self.m.setdefault(n + 12 * octava, {}).setdefault(v, []).append(p)

    def toca(self, midi, dura, vel=.8, sale=.18):
        n = min(self.m, key=lambda q: abs(q - midi))
        ca = sorted(self.m[n])
        p = self.m[n][ca[min(len(ca) - 1, int(vel * len(ca)))]]
        x = _lee(p[int(RNG.integers(len(p)))], 2)
        pk = np.abs(x).max() + 1e-9
        x = x / pk
        i = int(np.argmax(np.abs(x).max(1) > .03))
        x = x[max(0, i - 200):]
        f = 2 ** ((midi - n) / 12)
        q = min(int((dura + sale) * SR), int((len(x) - 2) / f))
        k = np.arange(q) * f
        y = np.stack([np.interp(k, np.arange(len(x)), x[:, c]) for c in (0, 1)], 1)
        s = min(q, int(sale * SR))
        y[-s:] *= np.linspace(1, 0, s)[:, None] ** 1.4
        g = self.v * (.25 + .75 * vel)
        y[:, 0] *= g * min(1, 1 - self.pan)
        y[:, 1] *= g * min(1, 1 + self.pan)
        return y
