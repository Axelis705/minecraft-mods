#!/usr/bin/env python3
"""La música de la pelea del dragón: metal original, compuesta y tocada por este programa.

    python3 end_update/herramientas/musica.py [carpeta de salida] [nombre...]

Guitarras y bajo: cuerdas pulsadas calculadas (Karplus-Strong) por un amplificador y una bocina simulados, dobladas a izquierda y derecha.
Batería, coro, cuerdas y campanas: FluidR3 GM (licencia MIT) tocado con fluidsynth. Cada pieza se repite sin que se note: la cola del
final (platillos, eco) se suma al principio.
"""
import os
import subprocess
import sys
import tempfile
import wave

import numpy as np
from scipy.signal import butter, fftconvolve, lfilter, resample_poly, sosfilt

SR = 44100
SF = "/usr/share/sounds/sf2/FluidR3_GM.sf2"
RAIZ = 38            # re grave: afinación en re, para que pese
rng = np.random.RandomState(1225)


# ------------------------------------------------------------------ herramientas de sonido
def filtro(x, tipo, f, orden=2):
    return sosfilt(butter(orden, np.array(f) / (SR / 2) if np.ndim(f) else f / (SR / 2), tipo, output="sos"), x)


def campana_eq(x, f, db, q=1.0):
    a = 10 ** (db / 40)
    w = 2 * np.pi * f / SR
    al = np.sin(w) / (2 * q)
    b = [1 + al * a, -2 * np.cos(w), 1 - al * a]
    d = [1 + al / a, -2 * np.cos(w), 1 - al / a]
    return lfilter(np.array(b) / d[0], np.array(d) / d[0], x)


def cuerda(nota, dur, sorda=0.0, fuerza=1.0, desafina=0.0, vib=0.0):
    """Una cuerda pulsada. sorda 1 = apagada con la palma."""
    f = 440 * 2 ** ((nota + desafina / 100 - 69) / 12)
    n = int(dur * SR)
    largo = SR / f
    s = 0.5 + 0.0 * sorda                                # cuánto se come los agudos en cada vuelta
    N = int(largo - s)
    fr = largo - s - N
    t60 = (0.24 - 0.10 * (nota - 38) / 40) if sorda > 0.5 else 6.0
    g = 10 ** (-3 / (t60 * f))
    a = np.zeros(N + 3)
    a[0] = 1
    # (1-fr) z^-N + fr z^-(N+1), por el filtro de la cuerda (1-s) + s z^-1
    k = [(1 - fr) * (1 - s), (1 - fr) * s + fr * (1 - s), fr * s]
    for i, v in enumerate(k):
        a[N + i] -= g * v
    ex = np.zeros(n)
    m = min(n, N)
    pu = rng.uniform(-1, 1, m)
    pu = lfilter([1 - 0.35 - 0.35 * sorda], [1, -(0.35 + 0.35 * sorda)], pu)
    ex[:m] = pu
    pico = max(1, int(N * 0.13))
    e2 = ex.copy()
    e2[pico:] -= 0.8 * ex[:-pico]
    y = lfilter([1.0], a, e2)
    if vib > 0:
        t = np.arange(n) / SR
        pos = np.arange(n) + vib * f / 440 * 14 * np.sin(2 * np.pi * 5.6 * t) * np.clip((t - 0.18) * 4, 0, 1)
        y = np.interp(pos, np.arange(n), y)
    fin = min(n, int(0.012 * SR))
    y[-fin:] *= np.linspace(1, 0, fin)
    return y * fuerza / (np.abs(y).max() + 1e-9)


def ampli(x, ganancia=30.0, grave=95, brillo=4.0, presencia=3000):
    x = filtro(x, "highpass", grave, 2)
    x = campana_eq(x, 800, 5, 0.7)                       # lo que empuja la distorsión: medios, como un pedal verde
    u = resample_poly(x, 4, 1)
    u = np.tanh(u * ganancia)
    u = lfilter([1, -1], [1, -0.9985], u)
    u = np.tanh(u * 2.2 + 0.18) - np.tanh(0.18)
    y = resample_poly(u, 1, 4)
    # la bocina de 12 pulgadas
    y = filtro(y, "highpass", 78, 2)
    y = campana_eq(y, 115, 3.5, 1.1)
    y = campana_eq(y, 430, -4.5, 0.9)
    y = campana_eq(y, presencia, brillo, 1.0)
    y = filtro(y, "lowpass", 5200, 4)
    return filtro(y, "lowpass", 7800, 2)


def comprime(x, umbral=0.3, razon=4.0, ataque=0.004, suelta=0.12):
    env = np.abs(x).max(axis=0) if x.ndim > 1 else np.abs(x)
    e = lfilter([1 - np.exp(-1 / (suelta * SR))], [1, -np.exp(-1 / (suelta * SR))], env)
    e = np.maximum(e, lfilter([1 - np.exp(-1 / (ataque * SR))], [1, -np.exp(-1 / (ataque * SR))], env))
    g = np.where(e > umbral, (np.maximum(e, 1e-9) / umbral) ** (1 / razon - 1), 1.0)
    return x * g


def sala(x, segundos=1.8, claro=5000, semilla=3):
    r = np.random.RandomState(semilla)
    n = int(segundos * SR)
    ir = r.normal(size=(2, n)) * np.exp(-np.arange(n) / SR * 6.9 / segundos)
    ir = filtro(ir, "lowpass", claro, 1)
    ir[:, : int(0.018 * SR)] = 0
    ir /= np.sqrt((ir ** 2).sum(axis=1, keepdims=True))
    x = np.vstack([x, x]) if x.ndim == 1 else x
    return np.vstack([fftconvolve(x[c], ir[c])[: x.shape[1]] for c in (0, 1)])


# ------------------------------------------------------------------ midi por fluidsynth
def vlq(n):
    o = [n & 127]
    while n > 127:
        n >>= 7
        o.append(n & 127 | 128)
    return bytes(reversed(o))


def toca_midi(notas, programa, bpm, total, canal=0, volumen=1.0):
    """notas: (paso16, duración en pasos, nota, fuerza 0..1). Devuelve estéreo."""
    ev = []
    for p, d, n, f in notas:
        ev.append((int(p * 120), 1, n, int(np.clip(f * 127, 1, 127))))
        ev.append((int((p + d) * 120) - 4, 0, n, 0))
    ev.sort()
    d = b"\x00\xff\x51\x03" + int(60e6 / bpm).to_bytes(3, "big")
    if canal != 9:
        d += b"\x00" + bytes([0xC0 | canal, programa])
    else:
        d += b"\x00" + bytes([0xC9, programa])
    antes = 0
    for t, on, n, v in ev:
        d += vlq(max(0, t - antes)) + bytes([(0x90 if on else 0x80) | canal, n, v])
        antes = max(t, antes)
    d += b"\x00\xff\x2f\x00"
    with tempfile.TemporaryDirectory() as c:
        m, w = os.path.join(c, "a.mid"), os.path.join(c, "a.wav")
        open(m, "wb").write(b"MThd" + (6).to_bytes(4, "big") + b"\x00\x00\x00\x01" + (480).to_bytes(2, "big") + b"MTrk" + len(d).to_bytes(4, "big") + d)
        subprocess.run(["fluidsynth", "-ni", "-R", "0", "-C", "0", "-g", "0.8", "-r", str(SR), "-F", w, SF, m], check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        x = np.frombuffer(wave.open(w).readframes(1 << 30), "<i2").astype(float).reshape(-1, 2).T / 32768
    y = np.zeros((2, total))
    k = min(total, x.shape[1])
    y[:, :k] = x[:, :k]
    return y * volumen


# ------------------------------------------------------------------ la pieza
class Pieza:
    def __init__(self, bpm, compases):
        self.bpm, self.comp = bpm, compases
        self.paso = 60 / bpm / 4
        self.largo = int(round(compases * 16 * self.paso * SR))
        self.total = self.largo + 5 * SR
        self.gui, self.baj, self.lead, self.bat, self.coro, self.cuer, self.camp, self.metal = [], [], [], [], [], [], [], []

    def riff(self, compas, texto, veces=1, raiz=RAIZ, bajo=True, potencia=(0, 7, 12)):
        """x apagada, número/letra = acorde que suena (semitonos sobre la raíz, a=10 b=11 c=12), - lo sostiene, . silencio."""
        t = texto.replace(" ", "").replace("|", "")
        assert len(t) % 16 == 0, (len(t), texto)
        for v in range(veces):
            i = 0
            while i < len(t):
                c = t[i]
                if c in ".-":
                    i += 1
                    continue
                d = 1
                while i + d < len(t) and t[i + d] == "-":
                    d += 1
                p = (compas * 16) + v * len(t) + i
                if c == "x":
                    self.gui.append((p, d, [raiz, raiz + 7], 1.0))
                    n = raiz
                else:
                    n = raiz + int(c, 16)
                    self.gui.append((p, d, [n + k for k in potencia], 0.0))
                if bajo:
                    self.baj.append((p, d, n - 12 + (12 if n - 12 < 26 else 0) - (0), 0.6 if c == "x" else 0.0))
                i += d

    def acordes(self, compas, lista, tremolo=False):
        """(grado, compases): acordes largos."""
        p = compas * 16
        for n, c in lista:
            if tremolo:
                for k in range(int(c * 16)):
                    self.gui.append((p + k, 1, [RAIZ + n, RAIZ + n + 7], 0.35))
            else:
                self.gui.append((p, int(c * 16), [RAIZ + n, RAIZ + n + 7, RAIZ + n + 12], 0.0))
            for k in range(int(c * 8)):
                self.baj.append((p + k * 2, 2, RAIZ + n - (12 if n > 4 else 0), 0.25))
            p += int(c * 16)

    def melodia(self, compas, notas, donde="lead", octava=0, fuerza=0.8):
        """[(semitonos sobre la raíz + 24 o None, pasos)]"""
        p = compas * 16
        for n, d in notas:
            if n is not None:
                getattr(self, donde).append((p, d, RAIZ + 24 + n + 12 * octava, fuerza))
            p += d

    def coros(self, compas, lista, menor=(0, 3, 7), octava=24, fuerza=0.75):
        p = compas * 16
        for n, c, q in lista:
            for k in q:
                self.coro.append((p, c * 16, RAIZ + octava + n + k, fuerza))
                self.cuer.append((p, c * 16, RAIZ + octava + n + k - 12, fuerza * 0.8))
            p += int(c * 16)

    def golpe(self, compas, veces=1, **pistas):
        """bombo/caja/... = 16 letras: X fuerte, x suave, . nada."""
        N = dict(bombo=36, caja=38, hat=42, abierto=46, ride=51, campana=53, crash=49, crash2=57, china=52, tom1=48, tom2=45, tom3=41)
        for v in range(veces):
            for k, t in pistas.items():
                t = t.replace(" ", "")
                for i, c in enumerate(t):
                    if c != ".":
                        f = {"X": 1.0, "x": 0.72, "o": 0.45}[c]
                        self.bat.append(((compas + v * (len(t) // 16)) * 16 + i, 1, N[k], f * rng.uniform(0.94, 1.0)))

    # -------------------------------------------------------------- mezcla
    def _guitarra(self, semilla, mov):
        global rng
        guarda, rng = rng, np.random.RandomState(semilla)
        x = np.zeros(self.total)
        for p, d, ns, sorda in self.gui:
            ini = int((p * self.paso + rng.uniform(0.0, 0.006) + 0.002) * SR)
            dur = d * self.paso * (0.92 if sorda > 0.5 else 1.0)
            for k, n in enumerate(ns):
                y = cuerda(n, dur, 1.0 if sorda > 0.5 else 0.0, (1.0 if k == 0 else 0.72) * rng.uniform(0.9, 1.0), rng.uniform(-4, 4) + mov)
                x[ini: ini + len(y)] += y[: self.total - ini]
        rng = guarda
        return x

    def mezcla(self):
        g = np.zeros((2, self.total))
        for c, (sem, mov, br, pres) in enumerate([(11, -3, 4.5, 3100), (23, 3, 3.5, 2700)]):
            y = ampli(self._guitarra(sem, mov), 26, 98, br, pres)
            g[c] += y
            g[1 - c] += y * 0.08
        g *= 0.20 / (np.sqrt((g ** 2).mean()) + 1e-9)
        b = np.zeros(self.total)
        for p, d, n, sorda in self.baj:
            ini = int((p * self.paso + 0.002) * SR)
            y = cuerda(n, d * self.paso, 1.0 if sorda > 0.5 else 0.0, 1.0)
            t = np.arange(len(y)) / SR
            f = 440 * 2 ** ((n - 69) / 12)
            y = y * 0.7 + 0.55 * np.sin(2 * np.pi * f * t) * np.exp(-t * (7 if sorda > 0.5 else 1.5)) * np.clip((len(y) - np.arange(len(y))) / 400, 0, 1)
            b[ini: ini + len(y)] += y[: self.total - ini]
        limpio = filtro(b, "lowpass", 260, 2)
        sucio = filtro(np.tanh(filtro(b, "highpass", 300, 2) * 9), "lowpass", 3600, 2)
        b = comprime(limpio * 1.0 + sucio * 0.28, 0.25, 5)
        b *= 0.17 / (np.sqrt((b ** 2).mean()) + 1e-9)
        # batería: cada cuerpo por separado para darle su golpe
        def bate(ns):
            return toca_midi([q for q in self.bat if q[2] in ns], 0, self.bpm, self.total, 9) if any(q[2] in ns for q in self.bat) else np.zeros((2, self.total))
        bombo = bate({36})
        clic = np.zeros(self.total)
        for p, d, n, f in self.bat:
            if n == 36:
                i = int(p * self.paso * SR)
                t = np.arange(int(0.16 * SR)) / SR
                k = np.sin(2 * np.pi * (48 * t + 9 * (1 - np.exp(-t * 60)))) * np.exp(-t * 26) * 0.95 + np.sin(2 * np.pi * 3600 * t) * np.exp(-t * 420) * 0.5
                k += rng.normal(size=len(t)) * np.exp(-t * 500) * 0.35
                clic[i: i + len(k)] += k[: self.total - i] * f
        bombo = campana_eq(campana_eq(bombo, 350, -9, 0.8), 60, 4, 1.0) * 0.9 + clic * 0.62
        caja = bate({38})
        cuerpo = np.zeros(self.total)
        for p, d, n, f in self.bat:
            if n == 38:
                i = int(p * self.paso * SR)
                t = np.arange(int(0.22 * SR)) / SR
                k = np.sin(2 * np.pi * (188 * t + 1.2 * (1 - np.exp(-t * 90)))) * np.exp(-t * 22) * 0.8 + filtro(rng.normal(size=len(t)), "bandpass", [1500, 9000]) * np.exp(-t * 24) * 0.55
                cuerpo[i: i + len(k)] += k[: self.total - i] * f
        caja = campana_eq(caja, 5000, 5, 0.7) * 1.0 + cuerpo * 0.62
        caja = caja + sala(caja, 0.75, 7000, 5) * 0.30
        toms = bate({41, 45, 48}) * 1.5
        toms = campana_eq(toms, 90, 5, 1) + sala(toms, 0.9, 5000, 6) * 0.25
        platos = filtro(bate({42, 46, 51, 53, 49, 57, 52}), "highpass", 380, 2)
        # el soundfont pone el hi hat bajito
        bateria = comprime(np.tanh((bombo + caja + toms) * 1.25), 0.42, 3) + platos * 1.05
        # coro, cuerdas, campanas
        co = toca_midi(self.coro, 52, self.bpm, self.total) if self.coro else np.zeros((2, self.total))
        cu = toca_midi(self.cuer, 48, self.bpm, self.total, 1) if self.cuer else np.zeros((2, self.total))
        ca = toca_midi(self.camp, 14, self.bpm, self.total, 2) if self.camp else np.zeros((2, self.total))
        me = toca_midi(self.metal, 61, self.bpm, self.total, 3) if self.metal else np.zeros((2, self.total))
        def nivel(x, r):
            activo = np.abs(x).max(axis=0) > 0.004
            v = np.sqrt((x[:, activo] ** 2).mean()) if activo.any() else 1
            return x * r / (v + 1e-9)
        co = filtro(nivel(co, 0.12), "highpass", 220)
        cu = filtro(nivel(cu, 0.075), "highpass", 160)
        ca = nivel(ca, 0.095)
        me = nivel(me, 0.095)
        fondo = co + cu + ca + me
        fondo = fondo + sala(fondo, 2.6, 4500, 9) * 0.55
        # la guitarra que canta
        l = np.zeros(self.total)
        for p, d, n, f in self.lead:
            ini = int((p * self.paso + 0.004) * SR)
            y = cuerda(n, d * self.paso + 0.03, 0, f, 0, 0.9 if d >= 4 else 0.0)
            l[ini: ini + len(y)] += y[: self.total - ini]
        lead = np.zeros((2, self.total))
        if self.lead:
            l = ampli(l, 45, 180, 2.0, 2200)
            l = comprime(l, 0.2, 4)
            l *= 0.115 / (np.sqrt((l[np.abs(l) > 0.003] ** 2).mean()) + 1e-9)
            eco = int(3 * self.paso * SR)
            l2 = l.copy()
            for k, v in ((1, 0.32), (2, 0.16), (3, 0.08)):
                l2[eco * k:] += l[: -eco * k] * v
            lead = np.vstack([l2 * 0.95, l2 * 1.0]) + sala(l, 1.8, 4500, 12) * 0.30
        # todo junto; el bombo le abre paso al bajo
        paso_bombo = 1 - 0.45 * np.clip(lfilter([1], [1, -np.exp(-1 / (0.05 * SR))], np.abs(clic)) / 220, 0, 1)
        m = g * 0.78 + np.vstack([b, b]) * paso_bombo * 0.95 + bateria * 1.02 + fondo * 1.0 + lead * 1.05
        # la cola del final suena encima del principio: así la vuelta no se oye
        fin = m[:, : self.largo].copy()
        cola = m[:, self.largo:]
        fin[:, : cola.shape[1]] += cola
        fin = filtro(np.hstack([fin, fin]), "highpass", 32, 2)[:, self.largo:]
        fin = comprime(np.hstack([fin, fin]), 0.42, 2.0, 0.012, 0.18)[:, self.largo:]
        fin = campana_eq(campana_eq(fin, 9500, 2.0, 0.7), 260, -1.5, 0.8)
        fin *= 0.92 / np.percentile(np.abs(fin), 99.6)
        return np.tanh(fin * 0.95) * 0.89


# ------------------------------------------------------------------ las tres piezas
m3, M3 = (0, 3, 7), (0, 4, 7)
RE, MIb, FA, SOL, LA, SIb, DO = 0, 1, 3, 5, 7, 8, 10


def uno():
    """Fases 1 y 2: pesada y amenazante."""
    p = Pieza(148, 44)
    A = "x.xxx.xx1---0---|x.xxx.xx3---1---|x.xxx.xx1---0---|x.xxx.xx6-5-3-1-"
    B = "xxx.xxx.xxx.1-0-|xxx.xxx.xxx.3-1-|xxx.xxx.xxx.1-0-|xxx.xxx.6---5---"
    ba = "X.XXX.XXX.......X.XXX.XXX......."
    # A: el riff, primero con campanas
    p.riff(0, A, 2)
    p.golpe(0, 4, bombo="X.xXX.xXX...X...X.xXX.xXX...X.x.", caja="....X.......X.......X.......X...")
    p.golpe(0, 4, hat="X.x.X.x.X.x.X.x.X.x.X.x.X.x.X.x.")
    for c in (0, 4):
        p.golpe(c, crash="X...............")
    p.golpe(7, tom1="........XxX.....", tom2="...........xX...", tom3=".............XXX")
    for c in (0, 2, 4, 6):
        p.camp.append((c * 16, 16, RAIZ + 24, 0.95))
        p.camp.append((c * 16, 16, RAIZ + 36, 0.5))
    # B: galope
    p.riff(8, B, 2)
    p.golpe(8, 8, bombo="Xxx.Xxx.Xxx.X.X.", caja="....X.......X...", ride="X.x.X.x.X.x.X.x.")
    for c in (8, 12):
        p.golpe(c, crash2="X...............")
    p.metal += [(8 * 16 + k * 32 + 12, 4, RAIZ + 12 + n, 0.9) for k in range(4) for n in (0, 7)]
    p.golpe(15, caja="........XxXxXXXX")
    # C: coro
    ac = [(RE, 2, m3), (SIb - 12, 2, M3), (FA, 2, M3), (DO - 12, 1, M3), (LA - 12, 1, M3)]
    p.acordes(16, [(RE, 2), (SIb, 2), (FA, 2), (DO, 1), (LA, 1)])
    p.coros(16, ac)
    mel = [(0, 8), (3, 4), (5, 4), (7, 12), (5, 4), (8, 8), (7, 4), (5, 4), (3, 12), (5, 4), (7, 8), (8, 4), (10, 4), (12, 12), (10, 4), (10, 8), (7, 8), (13, 6), (12, 2), (7, 8)]
    p.melodia(16, mel)
    p.golpe(16, 8, bombo="X..xX...X.xxX...", caja="....X.......X...", crash="X...x...X...x...")
    p.golpe(23, tom1="........XXx.....", tom2="..........xXX...", tom3="............xXXX")
    # A otra vez, con metales
    p.riff(24, A, 2)
    p.golpe(24, 4, bombo="X.xXX.xXXxx.Xxx.X.xXX.xXXxx.XxX.", caja="....X.......X.......X.......X...", china="X...X...X...X...X...X...X...X...")
    p.metal += [(24 * 16 + c * 16 + 8, 7, RAIZ + 24 + n + k, 0.85) for c, n in enumerate([1, 3, 1, 6, 1, 3, 1, 6]) for k in (0, 7)]
    # D: medio tiempo, aplastante
    D = "0-----x.1-------|0-----x.6---5---|0-----x.1-------|0---3---1---x.x."
    p.riff(32, D, 1)
    p.golpe(32, 4, bombo="X.....X.X.......", caja="........X.......", china="X...X...X...X...")
    p.coros(32, [(RE, 2, m3), (MIb, 1, M3), (LA - 12, 1, M3)], octava=24, fuerza=0.9)
    p.camp += [((32 + c) * 16, 16, RAIZ + 24, 1.0) for c in range(4)]
    # C2: coro con doble bombo
    p.acordes(36, [(RE, 2), (SIb, 2), (SOL, 2), (LA, 2)], tremolo=False)
    p.coros(36, [(RE, 2, m3), (SIb - 12, 2, M3), (SOL - 12, 2, m3), (LA - 12, 2, M3)])
    p.melodia(36, [(12, 12), (10, 4), (8, 8), (7, 8), (8, 12), (5, 4), (3, 16), (5, 12), (7, 4), (8, 8), (10, 8), (7, 8), (13, 4), (12, 4), (11, 16)])
    p.golpe(36, 8, bombo="XxxxXxxxXxxxXxxx", caja="....X.......X...", crash="X...x...X...x...")
    p.golpe(43, tom1="XXxx............", tom2="....XXxx........", tom3="........XXxxXXXX", caja="............X.XX")
    return p


def dos():
    """Fase 3: rápida, sin descanso."""
    p = Pieza(178, 52)
    A = "xxxxxxxx1-0-x.x.|xxxxxxxx3-1-0-x.|xxxxxxxx1-0-x.x.|xxxx6-5-3-1-0-x."
    B = "0-xx1-xx3-xx1-xx|0-xx1-xx6-xx5-xx|0-xx1-xx3-xx1-xx|8-xx6-xx5-xx3-1-"
    p.riff(0, A, 2)
    p.golpe(0, 8, bombo="XxXxXxXxXxXxXxXx", caja="....X.......X...", ride="X.x.X.x.X.x.X.x.")
    p.golpe(0, crash="X...............")
    p.golpe(4, crash2="X...............")
    p.golpe(7, tom1="........XXXX....", tom3="............XXXX")
    # golpes a contratiempo
    p.riff(8, B, 2)
    p.golpe(8, 8, bombo="X.XXX.XXX.XXX.XX", caja="..X...X...X...X.", hat="X.x.X.x.X.x.X.x.")
    p.metal += [(8 * 16 + b * 16 + s, 3, RAIZ + 24 + n, 0.9) for b in range(0, 8, 2) for s, n in ((0, 0), (4, 1), (8, 3), (12, 1))]
    # solo de guitarra
    p.acordes(16, [(RE, 2), (DO, 2), (SIb, 2), (LA, 2)], tremolo=True)
    esc = [0, 2, 3, 5, 7, 8, 11, 12, 14, 15, 17, 19, 20, 23, 24]
    sol = []
    for k in range(4):
        sol += [(esc[(i + k) % 8 + (i // 8)], 1) for i in range(16)]
    sol += [(12, 6), (14, 2), (15, 8), (19, 4), (17, 4), (15, 4), (14, 4), (15, 12), (14, 2), (12, 2), (11, 16)]
    p.melodia(16, sol, fuerza=0.9)
    p.golpe(16, 8, bombo="XxxxXxxxXxxxXxxx", caja="....X.......X...", crash="X...x...X...x...")
    p.coros(16, [(RE, 2, m3), (DO - 12, 2, M3), (SIb - 12, 2, M3), (LA - 12, 2, M3)], fuerza=0.6)
    p.golpe(23, caja="XxXxXxXxXXXXXXXX")
    # coro
    for ini in (24, 44):
        p.acordes(ini, [(RE, 1), (SIb, 1), (FA, 1), (DO, 1), (RE, 1), (SIb, 1), (SOL, 1), (LA, 1)])
        p.coros(ini, [(RE, 1, m3), (SIb - 12, 1, M3), (FA, 1, M3), (DO - 12, 1, M3), (RE, 1, m3), (SIb - 12, 1, M3), (SOL - 12, 1, m3), (LA - 12, 1, M3)], fuerza=0.9)
        p.melodia(ini, [(12, 12), (10, 4), (8, 8), (10, 8), (12, 12), (15, 4), (14, 8), (10, 8), (12, 12), (10, 4), (8, 8), (7, 8), (10, 8), (8, 8), (7, 8), (11, 8)])
        p.golpe(ini, 8, bombo="XxxxXxxxXxxxXxxx", caja="....X.......X...", crash="X...x...X...x...")
        p.golpe(ini + 7, tom1="....XXxx........", tom2="........XXxx....", tom3="............XXXX")
    # quiebre: todo se detiene y vuelve
    Q = "0--.0--.0--.1---|0--.0--.6---5---|0--.0--.0--.1---|0-0-1-1-3-3-6-7-"
    p.riff(32, Q, 1)
    p.golpe(32, 4, bombo="X..XX..XX..XX...", caja="....X.......X...", china="X...X...X...X...")
    p.camp += [((32 + c) * 16, 16, RAIZ + 24, 1.0) for c in range(4)]
    p.golpe(35, caja="X.X.X.X.XXXXXXXX")
    p.riff(36, A, 2)
    p.golpe(36, 8, bombo="XxXxXxXxXxXxXxXx", caja="..X...X...X...X.", china="X...X...X...X...")
    p.metal += [(36 * 16 + c * 16 + 8, 6, RAIZ + 24 + n + k, 0.9) for c, n in enumerate([1, 3, 1, 5] * 2) for k in (0, 7)]
    return p


def tres():
    """La última fase: todo lo que queda."""
    p = Pieza(190, 56)
    # tremolo y coro: el tema, enorme
    pro = [(RE, 2), (SIb, 2), (SOL, 2), (LA, 2)]
    pc = [(RE, 2, m3), (SIb - 12, 2, M3), (SOL - 12, 2, m3), (LA - 12, 2, M3)]
    tema = [(12, 16), (15, 8), (14, 8), (12, 16), (8, 16), (10, 16), (12, 8), (10, 8), (7, 16), (11, 8), (13, 8)]
    for ini, oct_ in ((0, 0), (24, 0), (48, 0)):
        p.acordes(ini, pro, tremolo=True)
        p.coros(ini, pc, fuerza=1.0)
        p.coros(ini, pc, octava=36, fuerza=0.6)
        p.melodia(ini, tema)
        p.golpe(ini, 8, bombo="XxXxXxXxXxXxXxXx", caja="X.X.X.X.X.X.X.X." if ini == 24 else "..X...X...X...X.", ride="X...X...X...X...")
        for c in (0, 2, 4, 6):
            p.golpe(ini + c, crash="X...............")
            p.camp.append(((ini + c) * 16, 32, RAIZ + 24, 1.0))
        p.golpe(ini + 7, tom1="XXXX............", tom2="....XXXX........", tom3="........XXXXXXXX")
    R = "0-xxxx1-xxxx0-xx|0-xxxx3-xxxx1-xx|0-xxxx1-xxxx0-xx|0-xx6-xx5-xx3-1-"
    p.riff(8, R, 2)
    p.golpe(8, 8, bombo="X.xxxxX.xxxxX.xx", caja="....X.......X...", china="X...X...X...X...")
    p.metal += [(8 * 16 + c * 16 + s, 5, RAIZ + 24 + n + k, 0.95) for c in range(0, 8, 2) for s, n in ((0, 0), (6, 1), (12, 0)) for k in (0, 7)]
    # subida
    p.acordes(16, [(RE, 1), (MIb, 1), (FA, 1), (SOL, 1), (LA, 1), (SIb, 1), (DO, 1), (LA, 1)])
    p.coros(16, [(RE, 1, m3), (MIb, 1, M3), (FA, 1, M3), (SOL, 1, m3), (LA, 1, M3), (SIb, 1, M3), (DO, 1, M3), (LA, 1, M3)], octava=12, fuerza=1.0)
    p.golpe(16, 7, bombo="X...X...X...X...", caja="....X.......X...", crash="X.......x.......")
    p.golpe(22, 2, caja="XxXxXxXxXxXxXxXx", bombo="XxXxXxXxXxXxXxXx")
    p.melodia(16, [(None, 64), (12, 2), (14, 2), (15, 2), (17, 2), (19, 8), (20, 4), (19, 4), (17, 8), (22, 8), (20, 4), (19, 4), (19, 14), (None, 2)])
    # aplastante
    D = "0-------....x.x.|1-------....x.x.|0-------....x.x.|6-------5-------"
    p.riff(32, D, 2)
    p.golpe(32, 8, bombo="X.......X...X.X.", caja="........X.......", china="X...X...X...X...")
    p.coros(32, [(RE, 1, m3), (MIb, 1, M3), (RE, 1, m3), (LA - 12, 1, M3)] * 2, fuerza=1.0)
    p.camp += [((32 + c) * 16, 16, RAIZ + 24, 1.0) for c in range(8)]
    p.riff(40, R, 2)
    p.golpe(40, 8, bombo="XxXxXxXxXxXxXxXx", caja="..X...X...X...X.", crash="X...x...X...x...")
    p.golpe(47, tom1="XXxx....XXxx....", tom3="....XXxx....XXXX")
    return p


def guardar(x, ruta, calidad=4):
    os.makedirs(os.path.dirname(ruta), exist_ok=True)
    pcm = (np.clip(x.T, -1, 1) * 32767).astype("<i2").tobytes()
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "s16le", "-ar", str(SR), "-ac", "2", "-i", "-", "-c:a", "libvorbis", "-q:a", str(calidad), "-map_metadata", "-1", ruta], input=pcm, check=True)


if __name__ == "__main__":
    sal = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "end_update", "sounds", "musica")
    for n, f in (("dragon_1", uno), ("dragon_2", dos), ("dragon_3", tres)):
        if len(sys.argv) > 2 and n not in sys.argv[2:]:
            continue
        x = f().mezcla()
        guardar(x, os.path.join(sal, n + ".ogg"))
        r = np.sqrt((x ** 2).mean())
        print(n, "%.1f s, nivel %.1f dB, pico %.2f" % (x.shape[1] / SR, 20 * np.log10(r), np.abs(x).max()), os.path.getsize(os.path.join(sal, n + ".ogg")) // 1024, "KB")
