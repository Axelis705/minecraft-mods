#!/usr/bin/env python3
"""Sonidos propios de Divine Pacts, hechos con síntesis (numpy + scipy) y guardados en .ogg con ffmpeg.

- poder/<dios>: el sonido único del poder de cada dios (25).
- ui/pacto (sellar el pacto), ui/nivel (subir de nivel de favor), ui/baja (bajar), ui/listo (el poder volvió), ui/no (no se puede),
  ui/pasar (pasar de dios en la ventana), ui/abrir (abrir la ventana), ui/azar (la ruleta del dios al azar).

Uso: python3 herramientas/sonidos.py     (escribe los .ogg y sounds.json)
Para agregar el de un dios nuevo: una función con su nombre que devuelva el sonido y sumarla a PODERES.
"""
import json
import os
import subprocess

import numpy as np
from scipy.signal import butter, fftconvolve, sosfilt

SR = 44100
AQUI = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(AQUI, '..', 'src', 'main', 'resources', 'assets', 'divine_pacts')
PI2 = 2 * np.pi


# ============================================================================================== piezas
def t_(d):
    return np.arange(int(d * SR)) / SR


def aj(x, n):
    """El sonido (o la envolvente) con exactamente n muestras: recorta o repite el último valor."""
    x = np.asarray(x, dtype=float)
    return x[:n] if len(x) >= n else np.concatenate([x, np.full(n - len(x), x[-1] if len(x) else 0.0)])


def suma(*xs):
    """Suma sonidos de distinto largo (todos empiezan a la vez)."""
    out = np.zeros(max(len(x) for x in xs))
    for x in xs:
        out[:len(x)] += x
    return out


def ruido(rng, d):
    return rng.uniform(-1, 1, int(d * SR))


def _f(x, corte, tipo, orden=2):
    w = np.clip(np.atleast_1d(corte) / (SR / 2), 0.0005, 0.98)
    return sosfilt(butter(orden, w if len(w) > 1 else w[0], btype=tipo, output='sos'), x)


def bajos(x, corte, orden=2):
    return _f(x, corte, 'low', orden)


def altos(x, corte, orden=2):
    return _f(x, corte, 'high', orden)


def banda(x, lo, hi, orden=2):
    return _f(x, [lo, hi], 'band', orden)


def barrido_f(x, f0, f1, ancho=0.5, pasos=40):
    """Pasa-bandas que se mueve de f0 a f1 a lo largo del sonido (por bloques, con fundido)."""
    n = len(x)
    out = np.zeros(n)
    bloque = n // pasos + 1
    vent = np.hanning(bloque * 2)
    for i in range(pasos * 2 - 1):
        a = i * bloque // 2
        b = min(n, a + bloque * 2)
        if a >= n:
            break
        fr = (a + b) / 2 / n
        f = f0 * (f1 / f0) ** fr
        seg = banda(x[a:b], f * (1 - ancho / 2), f * (1 + ancho / 2))
        out[a:b] += seg * vent[:b - a]
    return out


def tono(f, d, forma='seno', fase=0.0):
    """Un tono; f puede ser un número o una curva (una frecuencia por muestra)."""
    n = int(d * SR)
    f = np.full(n, float(f)) if np.isscalar(f) else aj(f, n)
    ph = PI2 * np.cumsum(f) / SR + fase
    if forma == 'sierra':
        return 2 * ((ph / PI2) % 1) - 1
    if forma == 'cuadro':
        return np.sign(np.sin(ph))
    if forma == 'tri':
        return 2 * np.abs(2 * ((ph / PI2) % 1) - 1) - 1
    return np.sin(ph)


def curva(f0, f1, d, exp=1.0):
    """Frecuencia que va de f0 a f1 (exp > 1: tarda en moverse; < 1: se mueve pronto)."""
    x = np.linspace(0, 1, int(d * SR)) ** exp
    return f0 * (f1 / f0) ** x


def cae(d, tau, ataque=0.004):
    """Envolvente: sube en 'ataque' y cae con constante tau (segundos)."""
    t = t_(d)
    e = np.exp(-t / tau)
    k = max(1, int(ataque * SR))
    e[:k] *= np.linspace(0, 1, k)
    return e


def sube(d, exp=2.0):
    return np.linspace(0, 1, int(d * SR)) ** exp


def arco(d, a=0.3, r=0.4):
    """Sube en la fracción a, se sostiene y baja en la fracción r."""
    n = int(d * SR)
    e = np.ones(n)
    ka, kr = max(1, int(n * a)), max(1, int(n * r))
    e[:ka] = np.sin(np.linspace(0, np.pi / 2, ka)) ** 2
    e[-kr:] = np.cos(np.linspace(0, np.pi / 2, kr)) ** 2
    return e


def golpe(f0, f1, d, tau=None):
    """Golpe grave: un seno que baja de tono y se apaga."""
    return tono(curva(f0, f1, d, 0.5), d) * cae(d, tau or d / 3, 0.002)


def campana(f, d, parciales=((1, 1), (2.76, 0.5), (5.4, 0.25), (8.93, 0.12)), tau=None):
    """Campana: parciales que no son armónicos, los agudos se apagan antes."""
    out = np.zeros(int(d * SR))
    for mult, amp in parciales:
        out += tono(f * mult, d) * cae(d, (tau or d / 3) / (mult ** 0.6), 0.002) * amp
    return out


def metal(rng, f, d, n=7, tau=None):
    """Golpe metálico: varios parciales al azar alrededor de f."""
    out = np.zeros(int(d * SR))
    for i in range(n):
        m = rng.uniform(0.8, 6.5)
        out += tono(f * m, d, fase=rng.uniform(0, 6)) * cae(d, (tau or d / 4) / m ** 0.5, 0.001) / (1 + i * 0.4)
    return out


def chasquidos(rng, d, cada, brillo=3000, caida=0.004):
    """Chasquidos secos; 'cada' es una lista de momentos (segundos)."""
    out = np.zeros(int(d * SR))
    for m in cada:
        i = int(m * SR)
        k = int(0.03 * SR)
        if i + k < len(out):
            out[i:i + k] += altos(ruido(rng, 0.03), brillo) * cae(0.03, caida, 0.0005)
    return out


def brillos(rng, d, n, f0=2000, f1=6000, largo=0.25, desde=0.0, hasta=None):
    """Campanitas agudas repartidas al azar (cristales, chispas, destellos)."""
    out = np.zeros(int(d * SR))
    hasta = d - largo if hasta is None else hasta
    for _ in range(n):
        i = int(rng.uniform(desde, max(desde + 0.01, hasta)) * SR)
        c = campana(rng.uniform(f0, f1), largo, tau=largo / 4) * rng.uniform(0.3, 1)
        out[i:i + len(c)] += c[:len(out) - i]
    return out


def eco(x, retraso, veces=3, caida=0.5, cola=None):
    k = int(retraso * SR)
    out = np.zeros(len(x) + k * veces if cola is None else int(cola * SR))
    for i in range(veces + 1):
        a = i * k
        seg = x[:max(0, len(out) - a)]
        out[a:a + len(seg)] += seg * caida ** i
    return out


def sala(rng, x, d=0.9, mezcla=0.25, brillo=3500):
    """Reverberación sencilla: convolución con ruido que se apaga."""
    ir = bajos(ruido(rng, d), brillo) * np.exp(-t_(d) / (d / 5))
    mojado = fftconvolve(x, ir)[:len(x) + len(ir)]
    mojado /= max(1e-9, np.max(np.abs(mojado)))
    seco = np.concatenate([x, np.zeros(len(ir))])[:len(mojado)]
    return seco * (1 - mezcla) + mojado * mezcla * np.max(np.abs(x))


def mezcla(d, *capas):
    """Suma capas (sonido, cuándo empieza, volumen) en un sonido de d segundos."""
    out = np.zeros(int(d * SR))
    for x, cuando, vol in capas:
        i = int(cuando * SR)
        seg = x[:max(0, len(out) - i)]
        out[i:i + len(seg)] += seg * vol
    return out


def satura(x, fuerza=2.0):
    return np.tanh(x * fuerza) / np.tanh(fuerza)


def listo(x, pico=0.92):
    x = x - np.mean(x)
    x = x / max(1e-9, np.max(np.abs(x)))
    # un poco de compresión: los sonidos con un solo pico fuerte no se quedan bajitos al lado de los demás
    x = np.tanh(x * 1.7) / np.tanh(1.7)
    return x * pico


# ============================================================================================== los 25 poderes
def poseidon(rng):
    """La ola: el mar que se levanta, rompe y se retira, con burbujas."""
    d = 1.9
    ola = barrido_f(ruido(rng, d), 220, 1800, 1.2) * aj(np.concatenate([sube(0.55, 1.6), cae(d - 0.55, 0.45)]), int(d * SR))
    rompe = bajos(ruido(rng, 1.2), 5000) * cae(1.2, 0.3)
    grave = golpe(70, 38, 1.2, 0.5)
    burb = np.zeros(int(d * SR))
    for _ in range(14):
        i = int(rng.uniform(0.6, 1.5) * SR)
        b = tono(curva(rng.uniform(300, 700), rng.uniform(900, 1600), 0.07), 0.07) * cae(0.07, 0.03)
        burb[i:i + len(b)] += b * rng.uniform(0.3, 1)
    return listo(mezcla(d, (ola, 0, 0.9), (rompe, 0.5, 0.7), (grave, 0.5, 0.9), (burb, 0, 0.25)))


def thor(rng):
    """El trueno del martillo: golpe de metal, chasquido eléctrico y el trueno que retumba."""
    d = 2.0
    marro = metal(rng, 180, 0.7, 8, 0.25)
    crac = altos(ruido(rng, 0.25), 1500) * cae(0.25, 0.04, 0.0005)
    trueno = bajos(ruido(rng, 1.8), 260) * cae(1.8, 0.55) * (1 + 0.5 * np.sin(PI2 * 7 * t_(1.8)))
    zumbido = bajos(tono(58, 0.5, 'sierra') * (0.5 + 0.5 * ruido(rng, 0.5)), 2500) * cae(0.5, 0.15)
    return listo(sala(rng, mezcla(d, (marro, 0, 0.8), (crac, 0, 0.9), (golpe(110, 40, 0.8, 0.3), 0.01, 1.0), (trueno, 0.05, 1.2), (zumbido, 0.02, 0.4)),
                      0.8, 0.2))


def anubis(rng):
    """El juicio: un gong hondo, la arena que cae y dos notas que bajan."""
    d = 2.2
    gong = campana(74, 2.1, ((1, 1), (2.1, 0.7), (3.4, 0.45), (5.2, 0.3), (7.7, 0.15)), 0.9)
    arena = altos(ruido(rng, 1.6), 4000) * cae(1.6, 0.5) * (0.6 + 0.4 * np.sin(PI2 * 11 * t_(1.6)))
    n1 = tono(196, 0.7, 'tri') * arco(0.7, 0.1, 0.6)
    n2 = tono(155.6, 1.0, 'tri') * arco(1.0, 0.1, 0.7)
    return listo(sala(rng, mezcla(d, (gong, 0, 1.0), (arena, 0.05, 0.22), (n1, 0.25, 0.3), (n2, 0.8, 0.35)), 1.0, 0.3))


def quetzalcoatl(rng):
    """El vuelo: un aleteo, el viento que sube y un silbo de flauta."""
    d = 1.5
    viento = barrido_f(ruido(rng, 1.2), 300, 3200, 0.9) * arco(1.2, 0.35, 0.5)
    aleteo = bajos(ruido(rng, 0.9), 900) * (0.5 + 0.5 * np.sin(PI2 * 16 * t_(0.9))) ** 3 * cae(0.9, 0.4)
    vib = 1 + 0.012 * np.sin(PI2 * 6 * t_(0.9))
    flauta = (tono(np.concatenate([np.full(int(0.3 * SR), 587.0), curva(587, 880, 0.15), np.full(int(0.45 * SR), 880.0)]) * vib, 0.9)
              + 0.3 * tono(np.concatenate([np.full(int(0.3 * SR), 1174.0), curva(1174, 1760, 0.15), np.full(int(0.45 * SR), 1760.0)]) * vib, 0.9)) \
        * arco(0.9, 0.12, 0.5)
    soplo = banda(ruido(rng, 0.9), 2000, 6000) * arco(0.9, 0.1, 0.6)
    return listo(sala(rng, mezcla(d, (viento, 0, 0.8), (aleteo, 0, 0.7), (flauta, 0.3, 0.5), (soplo, 0.3, 0.08)), 0.6, 0.2))


def lithara(rng):
    """Las púas: la roca que cruje y los cristales que brotan, cada uno más agudo."""
    d = 1.6
    roca = bajos(ruido(rng, 0.5), 500) * cae(0.5, 0.12, 0.001)
    out = mezcla(d, (roca, 0, 1.0), (golpe(90, 45, 0.5), 0, 0.8))
    for i in range(7):
        c = campana(700 * 1.19 ** i, 0.8, ((1, 1), (2.4, 0.6), (4.1, 0.35), (6.8, 0.2)), 0.22)
        out += mezcla(d, (c, 0.08 + i * 0.075, 0.5))
    return listo(sala(rng, out + brillos(rng, d, 10, 3000, 7000, 0.2, 0.3) * 0.25, 0.7, 0.22))


def zeus(rng):
    """La tormenta: el zumbido que avisa, el rayo que cae y un trueno enorme."""
    d = 2.4
    aviso = tono(curva(300, 2400, 0.3, 2), 0.3, 'sierra') * sube(0.3, 2) * 0.5
    zap = tono(curva(5000, 150, 0.22, 0.4), 0.22, 'sierra') * cae(0.22, 0.07, 0.0005)
    crac = altos(ruido(rng, 0.3), 1200) * cae(0.3, 0.05, 0.0005)
    crac2 = altos(ruido(rng, 0.25), 900) * cae(0.25, 0.05, 0.0005)
    trueno = bajos(ruido(rng, 2.0), 220) * cae(2.0, 0.7) * (1 + 0.6 * np.sin(PI2 * 5 * t_(2.0)))
    return listo(sala(rng, mezcla(d, (bajos(aviso, 4000), 0, 0.35), (zap, 0.3, 0.6), (crac, 0.3, 1.0), (crac2, 0.48, 0.6),
                                   (golpe(120, 32, 1.0, 0.4), 0.31, 1.1), (trueno, 0.35, 1.3)), 1.0, 0.25))


def hades(rng):
    """El yelmo: las sombras que se cierran sobre él, un coro grave y brasas."""
    d = 1.9
    cierra = barrido_f(ruido(rng, 1.0), 1800, 160, 0.9) * sube(1.0, 2.2)
    coro = sum(bajos(tono(f * (1 + dt), 1.5, 'sierra'), 700) for f in (65.4, 98, 155.6) for dt in (-0.006, 0.006)) * arco(1.5, 0.3, 0.5)
    corte = golpe(60, 30, 0.7, 0.3)
    brasas = chasquidos(rng, d, sorted(rng.uniform(1.0, 1.8, 9)), 2500, 0.006)
    return listo(sala(rng, mezcla(d, (cierra, 0, 0.8), (coro, 0.2, 0.12), (corte, 1.0, 1.0), (brasas, 0, 0.25)), 0.9, 0.25))


def odin(rng):
    """El ojo: un cuerno nórdico de dos notas y el pulso de la mirada que todo lo ve."""
    d = 2.0

    def cuerno(f, dur):
        x = sum(tono(f * (1 + dt), dur, 'sierra') for dt in (-0.004, 0, 0.004))
        n = len(x)
        return bajos(x, 500) * 0.4 + bajos(x * np.linspace(0.2, 1, n), 1500) * 0.6
    c = np.concatenate([cuerno(146.8, 0.5) * arco(0.5, 0.25, 0.2), cuerno(220, 1.0) * arco(1.0, 0.15, 0.55)])
    pulso = campana(1568, 0.5, ((1, 1), (2.0, 0.4), (3.0, 0.15)), 0.14)
    return listo(sala(rng, mezcla(d, (c, 0, 0.5), (eco(pulso, 0.22, 3, 0.55), 0.55, 0.45)), 1.0, 0.3))


def ra(rng):
    """El disco solar: un acorde que sube como el amanecer, el chisporroteo del calor y una campana de oro."""
    d = 1.8
    acorde = sum(tono(curva(f * 0.5, f, 0.9, 0.5), 0.9, 'sierra') for f in (261.6, 329.6, 392, 523.3))
    n = len(acorde)
    acorde = bajos(acorde * sube(0.9, 1.3), 900) * 0.5 + altos(bajos(acorde, 5000), 900) * np.linspace(0, 1, n) ** 2 * 0.5
    calor = altos(ruido(rng, 1.2), 5000) * arco(1.2, 0.5, 0.4) * (0.6 + 0.4 * ruido(rng, 1.2))
    oro = campana(1046.5, 1.0, ((1, 1), (2, 0.5), (3.01, 0.3), (4.2, 0.2)), 0.3) + campana(1568, 1.0, tau=0.25) * 0.4
    return listo(sala(rng, mezcla(d, (acorde, 0, 0.35), (calor, 0.1, 0.12), (oro, 0.85, 0.7), (golpe(140, 70, 0.4), 0.85, 0.5)), 0.8, 0.25))


def nivara(rng):
    """La ventisca: el viento helado que aúlla y el hielo que cruje y tintinea."""
    d = 2.0
    viento = barrido_f(ruido(rng, d), 700, 2600, 0.6) * arco(d, 0.25, 0.5) + barrido_f(ruido(rng, d), 2600, 900, 0.4) * arco(d, 0.4, 0.4) * 0.6
    aullido = tono(curva(520, 760, d, 0.6) * (1 + 0.02 * np.sin(PI2 * 4 * t_(d))), d) * arco(d, 0.4, 0.5)
    hielo = chasquidos(rng, d, sorted(rng.uniform(0.1, 1.2, 12)), 3500, 0.003)
    return listo(sala(rng, mezcla(d, (viento, 0, 0.9), (aullido, 0, 0.1), (hielo, 0, 0.5), (brillos(rng, d, 16, 3500, 8000, 0.3, 0.2), 0, 0.3)),
                      0.7, 0.2))


def atenea(rng):
    """La égida: el golpe de bronce del escudo y el resplandor que protege."""
    d = 1.7
    escudo = metal(rng, 240, 1.3, 9, 0.45)
    seco = altos(ruido(rng, 0.06), 1500) * cae(0.06, 0.012, 0.0005)
    luz = sum(tono(f, 1.3) for f in (392, 493.9, 587.3, 784)) * arco(1.3, 0.25, 0.6)
    return listo(sala(rng, mezcla(d, (escudo, 0, 0.9), (seco, 0, 0.8), (golpe(150, 70, 0.4), 0, 0.7), (luz, 0.1, 0.12),
                                   (brillos(rng, d, 8, 2500, 5000, 0.3, 0.2), 0, 0.2)), 0.9, 0.28))


def ares(rng):
    """El grito de guerra: un rugido de garganta, dos tambores y el choque del hierro."""
    d = 1.8
    f = curva(105, 78, 1.1, 0.7) * (1 + 0.03 * ruido(rng, 1.1))
    voz = tono(f, 1.1, 'sierra') + 0.6 * bajos(ruido(rng, 1.1), 1200)
    rugido = satura(banda(voz, 350, 900) * 1.5 + banda(voz, 1000, 1700) * 0.9 + bajos(voz, 250) * 0.8, 3) * arco(1.1, 0.12, 0.45)
    tambor = golpe(95, 45, 0.5, 0.16) + bajos(ruido(rng, 0.5), 400) * cae(0.5, 0.06) * 0.5
    return listo(sala(rng, mezcla(d, (tambor, 0, 1.0), (rugido, 0.08, 0.8), (tambor, 0.95, 1.0), (tambor, 1.15, 0.9),
                                   (metal(rng, 520, 0.5, 6, 0.12), 1.15, 0.35)), 0.7, 0.2))


def hermes(rng):
    """El impulso: un zumbido veloz, las alitas y un destello que sube."""
    d = 1.0
    zum = barrido_f(ruido(rng, 0.45), 500, 7000, 0.8, 24) * arco(0.45, 0.5, 0.3)
    alas = banda(ruido(rng, 0.5), 1500, 5000) * (0.5 + 0.5 * np.sin(PI2 * 28 * t_(0.5))) ** 2 * cae(0.5, 0.2)
    out = mezcla(d, (zum, 0, 1.0), (alas, 0.05, 0.4))
    for i, f in enumerate((1046.5, 1318.5, 1568, 2093)):
        out += mezcla(d, (campana(f, 0.4, ((1, 1), (2, 0.3)), 0.1), 0.22 + i * 0.045, 0.35))
    return listo(sala(rng, out, 0.4, 0.15))


def loki(rng):
    """El trueque: una voltereta de tono, un 'pop' y una risita."""
    d = 1.3
    f = np.concatenate([curva(900, 240, 0.22, 0.7), curva(240, 1300, 0.2, 1.4)])
    vuelta = tono(f * (1 + 0.04 * np.sin(PI2 * 22 * t_(0.42))), 0.42, 'tri') * arco(0.42, 0.1, 0.25)
    pop = suma(tono(curva(180, 900, 0.05), 0.05) * cae(0.05, 0.02), altos(ruido(rng, 0.03), 2000) * cae(0.03, 0.006) * 0.5)
    out = mezcla(d, (vuelta, 0, 0.6), (pop, 0.42, 1.0))
    for i, f0 in enumerate((620, 560, 500, 440)):
        ja = tono(curva(f0, f0 * 0.8, 0.09), 0.09, 'sierra')
        ja = (banda(ja, 700, 1300) + banda(ja, 2000, 2800) * 0.5) * cae(0.09, 0.035, 0.008)
        out += mezcla(d, (ja, 0.55 + i * 0.11, 0.55 - i * 0.08))
    return listo(sala(rng, out + brillos(rng, d, 6, 2500, 6000, 0.2, 0.45, 0.9) * 0.2, 0.5, 0.18))


def hela(rng):
    """La cosecha: un aliento que se lleva las almas, un lamento grave y el golpe de la guadaña."""
    d = 2.1
    aliento = barrido_f(ruido(rng, 1.2), 400, 2400, 0.7) * sube(1.2, 1.8)
    lamento = sum(tono(curva(f, f * 0.94, 1.6) * (1 + 0.01 * np.sin(PI2 * 5 * t_(1.6))), 1.6) for f in (110, 164.8, 220)) * arco(1.6, 0.3, 0.5)
    susurro = banda(ruido(rng, 1.4), 2500, 6000) * (0.5 + 0.5 * np.sin(PI2 * 9 * t_(1.4))) ** 2 * arco(1.4, 0.3, 0.5)
    corte = altos(ruido(rng, 0.12), 2500) * cae(0.12, 0.02, 0.0005)
    return listo(sala(rng, mezcla(d, (aliento, 0, 0.8), (lamento, 0.1, 0.16), (susurro, 0.2, 0.25), (corte, 1.2, 0.9),
                                   (golpe(85, 34, 0.8, 0.3), 1.2, 1.0)), 1.0, 0.3))


def morvek(rng):
    """Las esporas: un 'pof' blando, la nube que se suelta y burbujeo de podredumbre."""
    d = 1.6
    pof = golpe(150, 55, 0.35, 0.1) + bajos(ruido(rng, 0.35), 700) * cae(0.35, 0.05) * 0.6
    nube = banda(ruido(rng, 1.2), 900, 4200) * cae(1.2, 0.4, 0.03)
    burb = np.zeros(int(d * SR))
    for _ in range(16):
        i = int(rng.uniform(0.15, 1.3) * SR)
        f0 = rng.uniform(140, 420)
        b = tono(curva(f0 * 1.6, f0, 0.06), 0.06) * cae(0.06, 0.025)
        burb[i:i + len(b)] += b[:len(burb) - i] * rng.uniform(0.3, 1)
    return listo(sala(rng, mezcla(d, (pof, 0, 1.0), (nube, 0.03, 0.55), (burb, 0, 0.5)), 0.5, 0.15))


def zumbra(rng):
    """El enjambre: el zumbido que crece, se lanza y pica."""
    d = 1.5
    n = int(1.2 * SR)
    sube_tono = np.concatenate([np.ones(int(0.8 * SR)), np.linspace(1, 1.5, n - int(0.8 * SR))])
    zum = np.zeros(n)
    for _ in range(9):
        f = rng.uniform(170, 250)
        ala = 0.55 + 0.45 * np.sin(PI2 * rng.uniform(24, 36) * t_(1.2) + rng.uniform(0, 6))
        zum += tono(f * sube_tono * (1 + 0.02 * np.sin(PI2 * rng.uniform(3, 7) * t_(1.2))), 1.2, 'sierra') * ala
    zum = (bajos(zum, 2600) + altos(zum, 2600) * 0.3) * np.concatenate([sube(0.8, 1.5), np.ones(n - int(0.8 * SR))])[:n]
    zum[-int(0.05 * SR):] *= np.linspace(1, 0, int(0.05 * SR))
    pica = suma(altos(ruido(rng, 0.05), 3000) * cae(0.05, 0.008, 0.0005), tono(curva(2600, 900, 0.1), 0.1) * cae(0.1, 0.03) * 0.5)
    return listo(mezcla(d, (zum, 0, 0.6), (pica, 1.2, 1.0), (pica, 1.27, 0.6), (pica, 1.33, 0.4)))


def oor(rng):
    """Los tentáculos: una caída al fondo, el canto del abismo y algo húmedo que se arrastra."""
    d = 2.2
    fondo = tono(curva(90, 33, 1.6, 0.6), 1.6) * cae(1.6, 0.7, 0.02)
    canto = tono(curva(230, 150, 1.5, 0.8) * (1 + 0.025 * np.sin(PI2 * 4.5 * t_(1.5))), 1.5) * arco(1.5, 0.3, 0.5)
    canto += 0.3 * tono(curva(345, 225, 1.5, 0.8), 1.5) * arco(1.5, 0.4, 0.5)
    arrastre = bajos(ruido(rng, 1.2), 900) * (0.5 + 0.5 * np.sin(PI2 * 13 * t_(1.2))) ** 4 * arco(1.2, 0.2, 0.4)
    chas = bajos(ruido(rng, 0.2), 1400) * cae(0.2, 0.04, 0.001)
    return listo(sala(rng, mezcla(d, (fondo, 0, 1.0), (canto, 0.15, 0.3), (arrastre, 0.1, 0.5), (chas, 0.9, 0.8)), 1.2, 0.35, 1800))


def resonna(rng):
    """El alarido: una nota de cristal que se quiebra hacia arriba, el golpe del aire y sus ecos que se alejan."""
    d = 2.2
    f = curva(660, 1980, 0.45, 1.6)
    voz = (tono(f, 0.45) + 0.6 * tono(f * 1.5, 0.45) + 0.35 * tono(f * 2.01, 0.45)) * (0.7 + 0.3 * np.sin(PI2 * 38 * t_(0.45)))
    voz *= arco(0.45, 0.12, 0.2)
    aire = bajos(ruido(rng, 0.5), 1800) * cae(0.5, 0.1, 0.001)
    grito = mezcla(0.9, (voz, 0, 0.7), (aire, 0.4, 0.9), (golpe(130, 48, 0.5, 0.15), 0.4, 1.0))
    return listo(sala(rng, eco(grito, 0.3, 4, 0.5, d), 0.6, 0.18))


def aevum(rng):
    """El retorno: el reloj que corre cada vez más rápido, el tiempo que se devuelve y una campanada."""
    d = 2.0
    momentos, m, paso = [], 0.0, 0.2
    while m < 1.05:
        momentos.append(m)
        m += paso
        paso *= 0.82
    tic = chasquidos(rng, d, momentos, 2200, 0.004)
    for i, m in enumerate(momentos):
        tic += mezcla(d, (campana(1900 if i % 2 == 0 else 1500, 0.05, ((1, 1), (2.9, 0.4)), 0.012), m, 0.5))
    vuelve = campana(523.3, 1.0, ((1, 1), (2.0, 0.6), (3.0, 0.35), (4.1, 0.2)), 0.5)[::-1] * sube(1.0, 1.2)
    silbo = barrido_f(ruido(rng, 0.9), 3000, 400, 0.7) * sube(0.9, 2)
    fin = campana(784, 0.9, ((1, 1), (2.0, 0.5), (3.0, 0.3), (5.1, 0.12)), 0.3) + campana(1175, 0.9, tau=0.25) * 0.4
    return listo(sala(rng, mezcla(d, (tic, 0, 0.7), (vuelve, 0.1, 0.35), (silbo, 0.2, 0.3), (fin, 1.1, 0.8), (golpe(120, 60, 0.3), 1.1, 0.5)),
                      0.7, 0.22))


def ferrox(rng):
    """El gancho: el pistón que suelta aire, el trinquete de la cadena y el golpe del metal que agarra."""
    d = 1.3
    piston = altos(ruido(rng, 0.3), 2500) * cae(0.3, 0.07, 0.002)
    disparo = golpe(170, 70, 0.2, 0.06)
    cadena = chasquidos(rng, d, np.arange(0.08, 0.62, 0.022), 1800, 0.003)
    for m in np.arange(0.08, 0.62, 0.044):
        cadena += mezcla(d, (metal(rng, 1500, 0.04, 3, 0.012), m, 0.4))
    motor = bajos(tono(curva(140, 520, 0.55, 0.8), 0.55, 'sierra'), 1800) * arco(0.55, 0.1, 0.15)
    agarra = suma(metal(rng, 310, 0.6, 9, 0.16), golpe(120, 55, 0.3, 0.08))
    return listo(sala(rng, mezcla(d, (piston, 0, 0.7), (disparo, 0, 0.9), (cadena, 0, 0.6), (motor, 0.06, 0.18), (agarra, 0.64, 1.0)),
                      0.4, 0.14))


def mirelle(rng):
    """El doble: un espejo que se rompe en mil reflejos y ella que se desvanece."""
    d = 1.6
    rompe = altos(ruido(rng, 0.25), 3500) * cae(0.25, 0.05, 0.0005)
    astillas = brillos(rng, d, 34, 2600, 9000, 0.35, 0.0, 0.7)
    brillo = sum(tono(f, 1.2) for f in (1568, 2093, 2637)) * arco(1.2, 0.5, 0.45) * (0.6 + 0.4 * np.sin(PI2 * 9 * t_(1.2)))
    se_va = barrido_f(ruido(rng, 0.9), 5000, 500, 0.6) * arco(0.9, 0.15, 0.6)
    return listo(sala(rng, mezcla(d, (rompe, 0, 0.9), (astillas, 0, 0.6), (brillo, 0.15, 0.06), (se_va, 0.3, 0.4)), 0.8, 0.28, 6000))


def sangrel(rng):
    """El sacrificio: dos latidos, el tajo y un gruñido que se apaga."""
    d = 1.7
    late = golpe(75, 42, 0.22, 0.07)
    tajo = barrido_f(ruido(rng, 0.28), 6000, 700, 0.9, 20) * cae(0.28, 0.08, 0.001)
    mojado = bajos(ruido(rng, 0.25), 1500) * cae(0.25, 0.05, 0.001)
    g = tono(curva(92, 58, 0.9) * (1 + 0.04 * ruido(rng, 0.9)), 0.9, 'sierra')
    grunido = satura(banda(g, 250, 800) * 1.4 + bajos(g, 200), 2.5) * arco(0.9, 0.08, 0.7)
    return listo(sala(rng, mezcla(d, (late, 0, 1.0), (late, 0.17, 0.8), (tajo, 0.5, 1.0), (mojado, 0.6, 0.7), (golpe(110, 40, 0.5, 0.15), 0.6, 1.0),
                                   (grunido, 0.65, 0.4)), 0.5, 0.15))


def nulo(rng):
    """El paso del vacío: el aire que se traga a sí mismo, un instante de nada y el vacío que lo suelta."""
    d = 1.5
    traga = barrido_f(ruido(rng, 0.55), 3500, 180, 0.8) * sube(0.55, 2.5)
    baja = tono(curva(700, 55, 0.55, 1.6), 0.55) * sube(0.55, 1.5)
    suelta = tono(curva(48, 190, 0.12), 0.12) * cae(0.12, 0.06, 0.002)
    womp = golpe(160, 42, 0.6, 0.2)
    lejos = sum(tono(f, 0.8) for f in (1244.5, 1318.5, 1864.7)) * cae(0.8, 0.25, 0.01) * (0.5 + 0.5 * np.sin(PI2 * 12 * t_(0.8)))
    return listo(sala(rng, mezcla(d, (traga, 0, 0.8), (baja, 0, 0.45), (suelta, 0.66, 0.9), (womp, 0.66, 1.0), (lejos, 0.68, 0.1)), 0.7, 0.25))


def ignar(rng):
    """La erupción: la tierra que gruñe, el estallido y la lava que salpica."""
    d = 2.2
    grune = bajos(ruido(rng, 0.6), 160) * sube(0.6, 2) * (1 + 0.5 * np.sin(PI2 * 9 * t_(0.6)))
    estalla = suma(bajos(ruido(rng, 1.4), 3200) * cae(1.4, 0.3, 0.001), altos(ruido(rng, 0.3), 2000) * cae(0.3, 0.06, 0.0005) * 0.5)
    bum = golpe(95, 28, 1.3, 0.5)
    lava = chasquidos(rng, d, sorted(rng.uniform(0.7, 2.0, 22)), 900, 0.008)
    fuego = banda(ruido(rng, 1.4), 300, 2500) * cae(1.4, 0.6, 0.02) * (0.6 + 0.4 * ruido(rng, 1.4))
    return listo(sala(rng, mezcla(d, (grune, 0, 0.9), (estalla, 0.6, 1.0), (bum, 0.6, 1.3), (lava, 0, 0.45), (fuego, 0.65, 0.4)), 0.8, 0.2))


PODERES = [poseidon, thor, anubis, quetzalcoatl, lithara, zeus, hades, odin, ra, nivara, atenea, ares, hermes, loki, hela, morvek, zumbra, oor,
           resonna, aevum, ferrox, mirelle, sangrel, nulo, ignar]


# ============================================================================================== la interfaz
def ui_pacto(rng):
    """Sellar el pacto: un acorde que se abre, un golpe solemne y campanas."""
    d = 2.6
    acorde = sum(tono(f * (1 + dt), 2.2, 'sierra') for f in (130.8, 196, 261.6, 329.6, 392) for dt in (-0.004, 0.004))
    n = len(acorde)
    acorde = bajos(acorde, 600) * arco(2.2, 0.2, 0.5) * 0.6 + altos(bajos(acorde, 4000), 600) * np.linspace(0, 1, n) ** 1.5 * arco(2.2, 0.3, 0.4) * 0.5
    out = mezcla(d, (acorde, 0, 0.14), (golpe(110, 45, 0.9, 0.3), 0.02, 0.9))
    for i, f in enumerate((523.3, 659.3, 784, 1046.5)):
        out += mezcla(d, (campana(f, 1.4, ((1, 1), (2, 0.5), (3, 0.25), (4.2, 0.12)), 0.4), 0.25 + i * 0.16, 0.4))
    return listo(sala(rng, out, 1.2, 0.3))


def ui_nivel(rng):
    """Subir de nivel de favor: cuatro campanas que suben."""
    d = 1.5
    out = np.zeros(int(d * SR))
    for i, f in enumerate((659.3, 784, 987.8, 1318.5)):
        out += mezcla(d, (campana(f, 1.0, ((1, 1), (2, 0.45), (3, 0.2)), 0.25), i * 0.1, 0.6 + i * 0.1))
    return listo(sala(rng, out + brillos(rng, d, 8, 3000, 6000, 0.25, 0.3, 0.9) * 0.2, 0.8, 0.25))


def ui_baja(rng):
    """Bajar de nivel: dos notas que caen."""
    d = 1.1
    return listo(sala(rng, mezcla(d, (campana(392, 0.7, tau=0.2), 0, 0.7), (campana(293.7, 0.9, tau=0.3), 0.2, 0.8)), 0.6, 0.25))


def ui_listo(rng):
    """El poder volvió: dos notas suaves."""
    d = 0.7
    return listo(mezcla(d, (campana(880, 0.4, ((1, 1), (2, 0.3)), 0.1), 0, 0.7), (campana(1318.5, 0.5, ((1, 1), (2, 0.3)), 0.14), 0.1, 0.8)), 0.8)


def ui_no(rng):
    """No se puede: un golpe sordo."""
    d = 0.35
    return listo(mezcla(d, (golpe(170, 90, 0.25, 0.06), 0, 1.0), (bajos(ruido(rng, 0.1), 600) * cae(0.1, 0.02), 0, 0.4)), 0.75)


def ui_pasar(rng):
    """Pasar de dios en la ventana: un roce y una campanita."""
    d = 0.4
    roce = banda(ruido(rng, 0.12), 1500, 5000) * cae(0.12, 0.03, 0.005)
    return listo(mezcla(d, (roce, 0, 0.5), (campana(1396.9, 0.35, ((1, 1), (2.0, 0.3)), 0.09), 0.02, 0.7)), 0.7)


def ui_abrir(rng):
    """Abrir la ventana: un soplo que sube y un acorde corto."""
    d = 1.0
    soplo = barrido_f(ruido(rng, 0.5), 600, 3500, 0.8) * arco(0.5, 0.4, 0.4)
    out = mezcla(d, (soplo, 0, 0.4))
    for i, f in enumerate((392, 587.3, 784)):
        out += mezcla(d, (campana(f, 0.8, ((1, 1), (2, 0.4), (3, 0.15)), 0.22), 0.12 + i * 0.05, 0.5))
    return listo(sala(rng, out, 0.6, 0.25), 0.8)


def ui_azar(rng):
    """La ruleta del dios al azar: un tic de madera."""
    d = 0.12
    return listo(mezcla(d, (tono(1100, 0.06, 'tri') * cae(0.06, 0.012, 0.0005), 0, 0.8), (altos(ruido(rng, 0.02), 3000) * cae(0.02, 0.004), 0, 0.5)), 0.7)


INTERFAZ = {'pacto': ui_pacto, 'nivel': ui_nivel, 'baja': ui_baja, 'listo': ui_listo, 'no': ui_no, 'pasar': ui_pasar, 'abrir': ui_abrir,
            'azar': ui_azar}


def guardar(x, ruta):
    os.makedirs(os.path.dirname(ruta), exist_ok=True)
    k = int(0.004 * SR)
    x = x.copy()
    x[:k] *= np.linspace(0, 1, k)
    x[-k:] *= np.linspace(1, 0, k)
    raw = ruta + '.raw'
    (np.clip(x, -1, 1) * 32767).astype('<i2').tofile(raw)
    subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-f', 's16le', '-ar', str(SR), '-ac', '1', '-i', raw, '-c:a', 'libvorbis', '-q:a', '5',
                    ruta], check=True)
    os.remove(raw)


# Los poderes rehechos "a tiempo" (poder/Actos.java) ya no usan un sonido fabricado: Actos toca, en cada momento de la obra,
# grabaciones de verdad (por ahora las del propio juego). Tampoco la interfaz: a Axelis los fabricados le sonaban "a IA".
A_TIEMPO = {'poseidon', 'thor', 'anubis', 'quetzalcoatl', 'lithara', 'zeus', 'hades', 'odin', 'ra', 'nivara', 'atenea', 'ares', 'hermes', 'loki', 'hela',
            'morvek', 'zumbra', 'oor', 'resonna', 'aevum', 'ferrox', 'mirelle', 'sangrel', 'nulo', 'ignar'}
# Grabaciones libres (CC0, dominio público) de Kenney (www.kenney.nl), bajadas de GitHub el 10-dic-2026:
#   Calinou/kenney-interface-sounds, Boyquotes/kenney-impact-sounds-for-godot, .../kenney-rpg-audio-for-godot y
#   .../kenney-sci-fi-sounds-for-godot. No piden crédito. Aquí se pasan a mono (para que suenen "en su sitio" en el mundo) y quedan
#   en sounds/k/<grupo>_<n>.ogg; cada grupo es un sonido "divine_pacts:k.<grupo>" que elige una de sus variantes al azar.
#   Si la carpeta de origen no está (otra sesión), se usan los .ogg que ya están guardados en el mod.
KENNEY_DIR = '/home/claude/sonidos_libres'
KENNEY = ['impact_bell_heavy', 'impact_glass_heavy', 'impact_glass_medium', 'impact_metal_heavy', 'impact_metal_medium', 'impact_mining', 'impact_plate_heavy',
          'impact_punch_heavy', 'impact_soft_heavy', 'impact_wood_heavy',
          'click', 'select', 'switch', 'tick', 'open', 'close', 'confirmation', 'error', 'maximize', 'minimize', 'bong', 'question', 'drop', 'toggle',
          'draw_knife', 'metal_latch', 'metal_click', 'cloth', 'book_open', 'book_flip', 'chop', 'knife_slice', 'metal_pot',
          'force_field', 'explosion_crunch', 'low_frequency_explosion', 'thruster_fire', 'laser_large', 'space_engine_low', 'space_engine_large', 'slime',
          'engine_circular']
# sonido de la interfaz -> (grabación, volumen, tono)
INTERFAZ_REAL = {
    'abrir': ('divine_pacts:k.open', 0.9, 0.9),
    'pasar': ('divine_pacts:k.select', 0.8, 1.0),
    'azar': ('divine_pacts:k.tick', 0.9, 1.0),
    'listo': ('divine_pacts:k.confirmation', 0.9, 1.0),
    'pacto': ('divine_pacts:k.impact_bell_heavy', 1.0, 0.7),
    'nivel': ('divine_pacts:k.maximize', 1.0, 0.9),
    'baja': ('divine_pacts:k.minimize', 1.0, 0.8),
    'no': ('divine_pacts:k.error', 0.8, 0.9),
}


def importar_kenney(indice):
    import glob
    import re
    destino = os.path.join(ASSETS, 'sounds', 'k')
    os.makedirs(destino, exist_ok=True)
    for grupo in KENNEY:
        if os.path.isdir(KENNEY_DIR):
            origen = sorted(f for f in glob.glob(os.path.join(KENNEY_DIR, '**', grupo + '*'), recursive=True)
                            if re.fullmatch(re.escape(grupo) + r'([_-]?\d+)?\.(ogg|wav)', os.path.basename(f)))
            for n, f in enumerate(origen):
                subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', f, '-ac', '1', '-ar', '44100', '-c:a', 'libvorbis', '-q:a', '4',
                                os.path.join(destino, '%s_%d.ogg' % (grupo, n))], check=True)
        hay = sorted(glob.glob(os.path.join(destino, grupo + '_[0-9]*.ogg')))
        hay = [f for f in hay if re.fullmatch(re.escape(grupo) + r'_\d+\.ogg', os.path.basename(f))]
        if not hay:
            print('AVISO: no hay grabaciones de', grupo)
            continue
        indice['k.' + grupo] = {'sounds': [{'name': 'divine_pacts:k/' + os.path.basename(f)[:-4], 'attenuation_distance': 32} for f in hay]}
    print('grabaciones libres:', sum(1 for k in indice if k.startswith('k.')), 'grupos')


def borrar(ruta):
    if os.path.exists(ruta):
        os.remove(ruta)


if __name__ == '__main__':
    indice = {}
    for k, f in enumerate(PODERES):
        if f.__name__ in A_TIEMPO:
            borrar(os.path.join(ASSETS, 'sounds', 'poder', f.__name__ + '.ogg'))
            continue
        x = f(np.random.default_rng(1000 + k))
        guardar(x, os.path.join(ASSETS, 'sounds', 'poder', f.__name__ + '.ogg'))
        indice['poder.' + f.__name__] = {'subtitle': 'divine_pacts.dios.' + f.__name__ + '.poder.nombre',
                                         'sounds': [{'name': 'divine_pacts:poder/' + f.__name__, 'attenuation_distance': 32}]}
        print('%-13s %.2f s  rms %.3f' % (f.__name__, len(x) / SR, float(np.sqrt(np.mean(x ** 2)))))
    importar_kenney(indice)
    for nombre, (real, vol, tono) in INTERFAZ_REAL.items():
        borrar(os.path.join(ASSETS, 'sounds', 'ui', nombre + '.ogg'))
        indice['ui.' + nombre] = {'sounds': [{'name': real, 'type': 'event', 'volume': vol, 'pitch': tono}]}
    with open(os.path.join(ASSETS, 'sounds.json'), 'w', encoding='utf-8') as fh:
        json.dump(indice, fh, ensure_ascii=False, indent=2)
    print('sonidos listos:', len(indice))
