"""Sonidos y música de El Campanero, hechos por síntesis (nada descargado). Uso: python3 herramientas/sonidos.py"""
import json
import os
import subprocess
import sys
import tempfile
import wave

import numpy as np

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(AQUI, "..", "..", "axelis_core", "herramientas"))
import musica as M  # noqa: E402
from musica import SR, lp, hp, bp, nota  # noqa: E402

RES = os.path.join(AQUI, "..", "src", "main", "resources", "assets", "campanero")
R = np.random.default_rng(12)


def tt(d):
    return np.arange(int(d * SR)) / SR


def ruido(d):
    return R.standard_normal(int(d * SR))


def bronce(f=98.0, dur=6.0, golpe=1.0, roto=0.0, brillo=1.0):
    """Una campana de iglesia: zumbido, prima, tercera menor, quinta, nominal... cada parcial doble (por eso ondula) y con su caída."""
    t = tt(dur)
    x = np.zeros(len(t))
    for r, a, c in ((0.5, .9, .35), (1.0, 1.0, .55), (1.183, .75, .8), (1.506, .45, 1.1), (2.0, .85, .95), (2.514, .4, 1.7), (2.662, .35, 1.9), (3.011, .4, 2.0),
                    (4.166, .3, 2.8), (5.433, .22, 3.8), (6.796, .16, 5), (8.215, .1, 6.5)):
        for d in (-0.0012, 0.0014):
            x += a * (brillo if r > 2 else 1) * np.sin(2 * np.pi * f * r * (1 + d) * t + R.uniform(0, 6)) * np.exp(-t * c * 4.2 / dur * 1.3)
    x += golpe * 2.2 * bp(ruido(dur), 300, 3800) * np.exp(-t * 55)
    x += golpe * 1.4 * np.sin(2 * np.pi * f * .5 * t) * np.exp(-t * 9)
    if roto:
        x += roto * bp(np.sign(np.sin(2 * np.pi * f * 2.0 * t)) * (1 + .5 * ruido(dur)), 900, 5200) * np.exp(-t * 3.2) * .5      # el zumbido de la grieta
    return x


def sala(x, s=2.2, m=.3, pre=.02):
    n = int(s * SR)
    ir = R.standard_normal(n) * np.exp(-np.arange(n) / SR * (5.5 / s))
    ir = lp(ir, 4200)
    ir /= np.sqrt(np.sum(ir ** 2))
    y = np.zeros(len(x) + n)
    y[:len(x)] += x * (1 - m)
    w = M.signal.fftconvolve(x, ir) * m * 2.0
    k = int(pre * SR)
    y[k:k + min(len(w), len(y) - k)] += w[:len(y) - k]
    return y


def barrido(d, a, b, pico=.5, q=.5):
    """Aire que pasa: ruido filtrado cuyo tono va de a hacia b."""
    t = tt(d)
    x = ruido(d)
    y = np.zeros(len(t))
    blk = SR // 50
    for i in range(0, len(t), blk):
        f = a * (b / a) ** (i / len(t))
        seg = x[max(0, i - blk):i + blk]
        y[i:i + blk] = bp(seg, f * (1 - q * .6), min(SR * .48, f * (1 + q)))[min(i, blk):][:len(y[i:i + blk])]
    u = t / d
    return y * np.where(u < pico, (u / pico) ** 2, ((1 - u) / (1 - pico)) ** 1.5)


def juntar(*p):
    n = max(int(t * SR) + len(x) for t, x in p)
    y = np.zeros(n)
    for t, x in p:
        i = int(t * SR)
        y[i:i + len(x)] += x
    return y


def boom(f=52, d=1.6):
    t = tt(d)
    x = np.sin(2 * np.pi * np.cumsum(f * (1 + 1.6 * np.exp(-t * 22))) / SR) * np.exp(-t * 3.2)
    return np.tanh(1.6 * (x + .5 * lp(ruido(d), 420) * np.exp(-t * 7)))


def vidrio(d=1.4, n=46, s=3):
    r = np.random.default_rng(s)
    p = []
    for _ in range(n):
        t0 = abs(r.normal(0, .22))
        f = r.uniform(1800, 9000)
        t = tt(r.uniform(.08, .5))
        p.append((min(t0, d), r.uniform(.1, .5) * np.sin(2 * np.pi * f * t) * np.exp(-t * r.uniform(10, 30))))
    return juntar(*p)


def tic(f=1500, d=.14):
    t = tt(d)
    return (np.sin(2 * np.pi * f * t) + .6 * np.sin(2 * np.pi * f * 2.3 * t)) * np.exp(-t * 60) + .8 * bp(ruido(d), 900, 5000) * np.exp(-t * 130)


def hacer():
    S = {}
    S["campanada"] = sala(juntar((0, bronce(87.3, 7, 1.1)), (0, .9 * boom(46, 1.8))), 3, .32)
    S["ultima"] = sala(juntar((0, bronce(55, 9, 1.4, .5)), (0, 1.5 * boom(36, 2.8)), (.02, .5 * bronce(82.4, 7, .3, .6)), (.05, .5 * bronce(110, 6, .2))), 4, .38)
    S["lejana"] = lp(sala(bronce(87.3, 5, .35), 4, .6), 900)
    t = tt(3.0)
    al_reves = bronce(110, 3.0, .2)[::-1]
    S["congelar"] = sala(juntar((0, .9 * al_reves), (.4, .7 * barrido(2.6, 300, 5200, .97)), (2.98, 1.6 * boom(40, 2)), (2.98, .8 * vidrio(1.2, 30, 5)), (2.98, .5 * bronce(220, 3, .1, .2))), 2.6, .3)
    S["romper"] = sala(juntar((0, 1.3 * boom(60, 1.6)), (0, 1.2 * vidrio(2, 90, 8)), (0, .8 * bronce(123.5, 4, 1.5, 1.6)), (.1, .5 * barrido(1.4, 4000, 250, .05))), 2.4, .3)
    S["tajo"] = juntar((0, 1.3 * barrido(.42, 380, 2400, .45)), (.13, .25 * bronce(523, .6, .2)))
    S["mandoble"] = sala(juntar((0, 1.4 * boom(54, 1.5)), (0, .9 * bp(ruido(.7), 200, 2600) * np.exp(-tt(.7) * 7)), (0, .5 * bronce(196, 2.4, .8, .4))), 1.4, .25)
    S["estocada"] = sala(juntar((0, 1.5 * barrido(.5, 3200, 280, .1)), (0, .9 * boom(70, .9)), (0, .35 * bronce(392, 1.6, .3))), 1.2, .22)
    S["cargar"] = juntar((0, .8 * barrido(.7, 200, 1900, .95)), (.05, .3 * bronce(330, .8, .0)[::-1]))
    S["clavar"] = sala(juntar((0, 1.5 * boom(44, 1.8)), (0, .9 * bronce(146.8, 3, 1.3, .5)), (.02, .8 * bp(ruido(.9), 120, 1500) * np.exp(-tt(.9) * 5))), 1.8, .25)
    S["tic"] = sala(tic(1560), .5, .2)
    S["tac"] = sala(tic(1180), .5, .2)
    S["eco"] = sala(juntar((0, .8 * bronce(174.6, 1.6, 0)[::-1]), (0, .7 * barrido(1.5, 2600, 180, .8)), (1.5, .5 * boom(60, .7))), 2, .4)
    S["robo"] = sala(juntar(*[(.9 * (1 - (1 - i / 14) ** .6), (.4 + .6 * i / 14) * tic(900 + 90 * i)) for i in range(14)], (.2, .6 * barrido(.9, 3000, 400, .9))), 1, .25)
    S["regreso"] = sala(juntar((0, 1.0 * barrido(.35, 400, 5200, .9)), (.33, .8 * vidrio(.7, 24, 11)), (.33, .7 * boom(75, .6))), 1.2, .3)
    S["paso"] = juntar((0, .9 * boom(58, .5)), (0, .4 * bp(ruido(.25), 300, 2200) * np.exp(-tt(.25) * 22)), (.03, .12 * bronce(392, .5, .2)))
    S["herido"] = juntar((0, .8 * bronce(261.6, 1.1, .9, .5)))
    S["fase"] = sala(juntar((0, .8 * barrido(1.9, 120, 2800, .98)), (1.9, 1.5 * boom(40, 2.4)), (1.9, 1.0 * bronce(73.4, 6, 1.4, 1.1)), (1.9, .8 * vidrio(1.6, 60, 13))), 2.8, .32)
    S["muerte"] = sala(juntar((0, .9 * bronce(65.4, 7, .8, .7)), (1.5, 1.0 * boom(44, 1.6)), *[(2.6 + 3 * (1 - (1 - i / 34) ** .5), (.2 + .5 * i / 34) * tic(1100 + 22 * i)) for i in range(34)],
                              (3.4, .9 * bronce(130.8, 2.4, .1)[::-1]), (5.7, 1.4 * boom(38, 2.5)), (5.7, 1.1 * vidrio(2.2, 110, 17)), (5.7, .8 * bronce(261.6, 4.5, .3)), (5.75, .6 * bronce(329.6, 4.5, .2)), (5.8, .6 * bronce(392, 4.5, .2))), 3, .34)
    return S


# ------------------------------------------------------------------ música: el reloj marca el compás y la campana cae en cada vuelta
AC = [(50, (62, 65, 69)), (48, (60, 65, 69)), (46, (58, 62, 67)), (45, (57, 61, 67))]


def tema(nivel):
    bpm = {1: 84, 2: 108, 3: 132}[nivel]
    p = M.Pista(bpm, 16)
    b = p.beat
    mel = [(0, 74, 1.5), (1.5, 72, .5), (2, 69, 2), (4, 70, 1.5), (5.5, 69, .5), (6, 65, 2), (8, 67, 1), (9, 69, 1), (10, 70, 1), (11, 74, 1), (12, 73, 3), (15, 69, 1)]
    for c in range(16):
        raiz, ac = AC[(c // 2) % 4]
        t0 = c * 4 * b
        for q in range(8 if nivel > 1 else 4):                                   # el segundero nunca para
            p.add(tic(1560 if q % 2 == 0 else 1180), t0 + q * 4 * b / (8 if nivel > 1 else 4), .5)
        if c % 2 == 0:
            p.add(M.cuerda(nota(raiz - 12), 8 * b - .2, .5, 620 + 200 * nivel), t0)
            p.add(M.cuerda(nota(ac[0]), 8 * b - .2, .2, 1100), t0)
            p.add(M.cuerda(nota(ac[1]), 8 * b - .2, .2, 1100), t0)
            p.add(M.coro([nota(x) for x in ac], 8 * b - .2, .22 + .12 * nivel), t0)
        if c % 4 == 0:
            p.add(bronce(nota(raiz - 12 + 12 * (nivel == 1)), 5, .5), t0, .22)
        arp = [ac[0], ac[2], ac[1] + 12, ac[2], ac[0] + 12, ac[2], ac[1] + 12, ac[2]]
        paso = {1: 2, 2: 2, 3: 4}[nivel]
        for q in range(4 * paso):
            p.add(M.campana(nota(arp[q % 8] + 12), 1.1, 1.3), t0 + q * b / paso, .17 if q % 2 else .26)
        if nivel == 1:
            p.add(M.tambor(62), t0, .8)
            p.add(M.tambor(56), t0 + 2.5 * b, .5)
        else:
            for q in range(4):
                p.add(M.bombo(115, 38, .4), t0 + q * b, .9 if q % 2 == 0 else .7)
                if nivel == 3:
                    p.add(M.bombo(115, 40, .25), t0 + (q + .5) * b, .5)
            p.add(M.caja(), t0 + b, .5)
            p.add(M.caja(), t0 + 3 * b, .55)
            if c % 4 == 3:
                for q in range(6):
                    p.add(M.tambor(70 + 8 * q, .5), t0 + (2.5 + q * .25) * b, .5)
            for q in range(8):
                p.add(M.bajo(nota(raiz - 12 + (12 if q in (3, 6) else 0)), b / 2 - .03, .42 + .05 * nivel, 520 + 120 * nivel), t0 + q * b / 2)
    for vuelta in range(4):
        if nivel == 1 and vuelta == 0:
            continue
        for t, n, d in mel:
            p.add(M.cuerda(nota(n + (0 if nivel < 3 else 0)), d * b * .95, .3, 1500 + 500 * nivel), (vuelta * 16 + t) * b)
            if nivel > 1:
                p.add(M.cuerda(nota(n - 12), d * b * .95, .2, 1300), (vuelta * 16 + t) * b)
    return M.eco(p.final(), 1.7, .28)


def guardar(x, nombre, q=4, pico=.92):
    x = x - np.mean(x)
    x = np.tanh(x / (np.max(np.abs(x)) + 1e-9) * 1.5)
    x = x / np.max(np.abs(x)) * pico
    if not nombre.startswith("musica"):
        f = int(.08 * SR)
        x[-f:] *= np.linspace(1, 0, f)
    out = os.path.join(RES, "sounds", nombre + ".ogg")
    os.makedirs(os.path.dirname(out), exist_ok=True)
    tmp = os.path.join(tempfile.gettempdir(), "campanero.wav")
    with wave.open(tmp, "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
        w.writeframes((x * 32767).astype("<i2").tobytes())
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", tmp, "-ar", "44100", "-c:a", "libvorbis", "-q:a", str(q), out], check=True)
    return os.path.getsize(out)


def main():
    d = {}
    tot = 0
    for n, x in hacer().items():
        tot += guardar(x, n)
        lejos = {"attenuation_distance": 64} if n in ("campanada", "ultima", "congelar", "romper", "fase", "muerte", "lejana", "clavar") else {"attenuation_distance": 32}
        d[n] = {"subtitle": f"campanero.sub.{n}", "sounds": [{"name": f"campanero:{n}", **lejos}]}
    for i in (1, 2, 3):
        tot += guardar(tema(i), f"musica/campanero_{i}", 3, .8)
        d[f"musica.{i}"] = {"sounds": [{"name": f"campanero:musica/campanero_{i}", "stream": True}]}
    json.dump(d, open(os.path.join(RES, "sounds.json"), "w", encoding="utf-8"), indent=1, ensure_ascii=False)
    print(len(d), "sonidos,", tot // 1024, "KB")


if __name__ == "__main__":
    main()
