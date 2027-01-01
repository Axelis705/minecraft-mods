"""Sonidos y música de El Campanero, hechos SOLO con grabaciones reales (CC0): gongs, campanas tubulares, yunques, piedra, cadenas y
orquesta. Uso: python3 sonidos.py [efectos|musica] [nombre...]   (ver muestras.py y CREDITOS_SONIDOS.txt)"""
import json
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import muestras as M  # noqa: E402
from muestras import SR, Mezcla, desliza, env, filtro, limita, sala, voz  # noqa: E402

RES = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "campanero")
DO = {}


def efecto(nombre, lejos=32, variantes=1, sub=True):
    def f(fn):
        DO[nombre] = (fn, lejos, variantes, sub)
        return fn
    return f


def golpe_bronce(s, tubo="tubo_re", dura=11.0, fuerza=1.0, badajo=1.0):
    """La gran campana: dos campanas tubulares bajadas más de una octava (baten entre sí), un gong por cuerpo y el badajo de yunque."""
    m = Mezcla(dura)
    a = voz(tubo, s)
    m.pon(env(a, 0, dura, 3), 0, .95)
    m.pon(env(voz(tubo, s + .09), 0, dura, 3), .004, .6)
    m.pon(env(voz("tubo_la", s - 7.1), 0, dura, 4), .002, .42)                 # la quinta de abajo: el zumbido
    m.pon(env(filtro(voz("gong_f", -5 + s * .2), 30, 900), 0, dura, 4), 0, .85 * fuerza)
    m.pon(env(filtro(voz("gong_mf", -12), 25, 320), .01, dura, 5), 0, .9)
    m.pon(env(voz("yunque3", -9), 0, .8, .5), 0, .5 * badajo)
    m.pon(env(filtro(voz("metal8", -5), None, 3200), 0, 1.4, .9), 0, .55 * badajo)
    m.pon(env(voz("gigante1", -4), 0, 1.2, .6), 0, .75 * fuerza)
    # vibra: el volumen ondula como en una campana grande
    t = np.arange(len(m.x)) / SR
    m.x *= 1 + .16 * np.sin(2 * np.pi * 1.35 * t) * np.minimum(1, t / 1.2)
    return m.x


@efecto("campanada", 96, 3)
def _(k):
    return limita(sala(golpe_bronce((-14, -14.4, -13.7)[k], ("tubo_re", "tubo_mi", "tubo_re")[k], 10), 4.2, .34, 5200), 1, 1.5)


@efecto("lejana", 64)
def _(k):
    x = golpe_bronce(-13, "tubo_re_p", 6, .5, .3)
    return limita(sala(filtro(x, None, 1900), 4.5, .55, 3000), .7)


@efecto("ultima", 96)
def _(k):
    """Las doce: la más grande de todas, con un gong que se abre y el cielo que truena."""
    m = Mezcla(14)
    m.pon(golpe_bronce(-19, "tubo_re", 13, 1.2), 0, 1.0)
    m.pon(golpe_bronce(-12, "tubo_fa", 11, .6, .5), .03, .45)
    m.pon(env(voz("gong_fff", -7), 0, 12, 5), .0, .75)
    m.pon(env(filtro(voz("thunder-1", -5), None, 900), .05, 4, 2), .15, .8)
    m.pon(env(voz("gigante2", -8), 0, 1.5, .8), 0, 1)
    return limita(sala(m.x, 5.5, .38, 5600), 1, 1.8)


@efecto("congelar", 96)
def _(k):
    """El tiempo se jala hacia atrás y se detiene: platillos al revés, un arco sobre el metal y vidrio que se tensa. 2 s y cola."""
    m = Mezcla(5.5)
    al_reves = env(voz("gong_x", -3), 0, 2.0, .2)[::-1]
    m.pon(al_reves, 0, .8)
    m.pon(env(voz("plato_crece", -4), 0, 2.0, .05), 0, .55)
    m.pon(env(voz("choque", -5), 0, 1.3, .1)[::-1], .7, .6)
    m.pon(env(desliza(voz("plato_arco2", -6), 0, 7), .3, 2.2, .3), 0, .5)
    for i in range(7):
        m.pon(env(voz(f"vidrio{i % 6 + 1}", -5 + i), 0, .5, .3)[::-1], .9 + i * .14, .10 + .02 * i)
    m.pon(env(voz("tubo_fa", 5), 0, 3, 2.5), 2.0, .30)
    m.pon(env(voz("vibraring3", 7), 0, 2, 1.5), 2.02, .25)
    return limita(sala(m.x, 3.5, .35, 9000), .95, 1.2)


@efecto("romper", 96, 2)
def _(k):
    """Le rompen la última campanada: el vidrio del tiempo estalla y la campana se queja."""
    m = Mezcla(6)
    for i, (t, g) in enumerate(((0, 1), (.03, .8), (.09, .7), (.2, .45), (.34, .35), (.52, .25))):
        m.pon(voz(f"vidrio{(i * 2 + k) % 8 + 1}", -6 + i * 1.5), t, g)
        m.pon(voz(f"vidrio{(i + 3) % 8 + 1}", -12 + i), t + .01, g * .8)
    m.pon(env(voz("gong_x", -2), 0, 5, 3), 0, .7)
    m.pon(env(voz("tubo_fa", -9), 0, 5, 3), 0, .7)
    m.pon(env(desliza(voz("freno_s", -6), 0, -5), 0, 3, 2), .02, .6)
    m.pon(env(voz("gigante1", -5), 0, 1, .5), 0, 1)
    m.pon(env(voz("viento_ch", 2), 0, 4, 2), .3, .30)
    return limita(sala(m.x, 3.0, .30, 9000), 1, 1.5)


def aire(d, grave=0, k=0):
    """Una hoja enorme que corta el aire: un azote y un gong raspado que pasa, sin ruido fabricado."""
    m = Mezcla(d + .6)
    x = filtro(voz(("whoosh-4", "wind-3", "whoosh-1")[k % 3], -7 + grave), 120, 5200)[:int(d * 1.2 * SR)]
    n = len(x)
    f = np.exp(-((np.arange(n) / n - .55) / .20) ** 2)
    m.pon(desliza(x * f, -3, 3), 0, 1.0)
    y = filtro(voz("whip-1", -12 + grave), 90, 4000)
    m.pon(env(y, .03, .5, .3), d * .35, .7)
    z = env(voz(("gong_r1", "gong_r3", "plato_raspa")[k % 3], -4 + grave), .1, d, d * .5)
    m.pon(filtro(z, 300, 6500), d * .15, .35)
    return m.x


@efecto("tajo", 40, 4)
def _(k):
    m = Mezcla(1.6)
    m.pon(aire(.62, (-2, 0, 1, -3)[k], k), 0, 1)
    m.pon(env(voz(("knifeSlice", "knifeSlice2", "drawKnife1", "drawKnife2")[k], -7), 0, .5, .3), .20, .55)
    m.pon(env(voz("tubo_mi", 2 + k), .02, 1.2, 1.0), .24, .10)
    return limita(sala(m.x, 1.3, .18, 7000), .9, 1.3)


@efecto("mandoble", 56, 3)
def _(k):
    """La manecilla parte el piso: hierro, piedra y un golpe que se siente en el pecho."""
    m = Mezcla(3.2)
    m.pon(env(voz(("gigante1", "gigante2", "gigante1")[k], -6), 0, 1.4, .8), 0, 1.0)
    m.pon(voz(("metal10", "metal14", "metal13")[k], -4), 0, .85)
    m.pon(voz(f"impactMining_00{k}", -5), .0, .9)
    m.pon(voz(f"ground_slam-{(2, 3, 5)[k]}", -6), .0, .7)
    m.pon(env(voz("yunque3", -5), 0, 1.5, 1), 0, .45)
    m.pon(env(voz("gong_palma", -6), 0, 2.5, 1.6), 0, .35)
    for i in range(6):                                                          # cascajo
        m.pon(voz(f"impactMining_00{(i + k) % 5}", 5 + i), .16 + i * .09 + .03 * (i % 2), .22 - .025 * i)
    return limita(sala(m.x, 2.0, .22, 5500), 1, 1.7)


@efecto("estocada", 56, 2)
def _(k):
    m = Mezcla(2.8)
    m.pon(aire(.40, -1, 2 * k), 0, .9)
    m.pon(env(filtro(voz("thunder-1", 4), 60, 3000), 0, 1.2, .8), .02, .5)
    m.pon(voz(("metal2", "metal9")[k], -3), .10, .7)
    m.pon(env(voz("yunque2", -8), 0, 1.4, 1), .10, .5)
    m.pon(env(voz("gigante2", -2), 0, .9, .5), .10, .8)
    m.pon(env(voz("plato_campana", -5), 0, 2.2, 1.6), .1, .22)
    return limita(sala(m.x, 1.8, .22, 6500), 1, 1.5)


@efecto("cargar", 40, 2)
def _(k):
    """Tensa el arma: metal arqueado que sube y engranes que aprietan."""
    m = Mezcla(1.9)
    m.pon(env(desliza(voz(("plato_arco", "plato_arco2")[k], -7), 0, 8), .25, 1.15, .12), 0, .8)
    for i in range(7):
        m.pon(voz(("metalClick", "metalLatch")[i % 2], -6 + i * .7), .12 + .13 * i, .18 + .04 * i)
    m.pon(env(voz("gong_r3", -2), .3, 1.1, .1), .05, .35)
    return limita(sala(m.x, 1.4, .22, 7000), .8)


@efecto("clavar", 64)
def _(k):
    m = Mezcla(6)
    m.pon(DO["mandoble"][0](0)[:int(3 * SR)], 0, .9)
    m.pon(env(golpe_bronce(-10, "tubo_mi", 5.5, .6, .3), 0, 5.5, 3), .02, .6)
    m.pon(env(voz("gong_mf", -4), 0, 5, 3), .0, .6)
    return limita(sala(m.x, 3, .25, 5000), 1, 1.3)


@efecto("tic", 48)
def _(k):
    m = Mezcla(1.2)
    m.pon(voz("clock_tick-4", -7), 0, .7)
    m.pon(voz("gavel-1", -2), 0, .6)
    m.pon(env(voz("freno", 1), 0, .7, .5), 0, .35)
    return limita(sala(m.x, 1.6, .28, 6000), .9)


@efecto("tac", 48)
def _(k):
    m = Mezcla(1.2)
    m.pon(voz("clock_tick-3", -10), 0, .7)
    m.pon(voz("gavel-1", -7), 0, .7)
    m.pon(env(voz("freno", -4), 0, .7, .5), 0, .35)
    return limita(sala(m.x, 1.6, .28, 5000), .9)


@efecto("eco", 48)
def _(k):
    """Te arranca la sombra: todo suena de atrás para adelante."""
    m = Mezcla(3.4)
    for i, (n, s) in enumerate((("tubo_la", -5), ("tubo_fa", -6), ("vibraring3", -5))):
        m.pon(env(voz(n, s), 0, 1.0, .1)[::-1], .05 * i, .6)
    m.pon(env(desliza(voz("siren3", -14), 2, -6), .2, 1.5, .8), .8, .30)
    m.pon(env(voz("alien3_1", -12), .1, 1.8, 1.2), .95, .45)
    m.pon(env(voz("gigante1", -5), 0, .8, .5), 1.0, .6)
    m.pon(env(voz("plato_arco", -11), .2, 2, 1.3), 1.0, .4)
    return limita(sala(m.x, 3, .4, 5000), .9)


@efecto("robo", 48)
def _(k):
    """Un reloj al que le dan cuerda al revés, y el chasquido."""
    m = Mezcla(2.6)
    for i in range(14):
        m.pon(voz(("clock_tick-4", "clock_tick-3")[i % 2], 9 - i * .9), .02 + 1.0 * (i / 14) ** .7, .25 + .02 * i)
    m.pon(env(voz("plato_f", -2), 0, 1.0, .05)[::-1], .05, .45)
    m.pon(voz("metalLatch", -3), 1.06, .8)
    m.pon(env(voz("tubo_la", 3), 0, 1.5, 1.2), 1.06, .45)
    m.pon(env(voz("tubo_la", -9), 0, 1.5, 1.2), 1.06, .4)
    return limita(sala(m.x, 2, .3, 7000), .9)


@efecto("regreso", 40)
def _(k):
    m = Mezcla(1.8)
    m.pon(env(voz("choque", -2), 0, .45, .05)[::-1], 0, .6)
    m.pon(env(voz("tubo_fa", 1), 0, 1.2, .9), .44, .5)
    m.pon(voz("vidrio4", -4), .44, .5)
    m.pon(env(voz("gigante2", 0), 0, .6, .4), .44, .6)
    return limita(sala(m.x, 1.8, .3, 8000), .85)


@efecto("paso", 32, 4)
def _(k):
    m = Mezcla(1.1)
    m.pon(voz(f"impactMining_00{k}", -5), 0, .9)
    m.pon(env(voz("gigante1", -9), 0, .6, .4), 0, .55)
    m.pon(filtro(voz(f"impactPlate_heavy_00{k}", -2), 150, 4500), .02, .35)
    m.pon(env(voz(("chain-2", "chain-4", "chain-3", "chain-2")[k], -7 + k), 0, .5, .3), .05, .16)
    return limita(sala(m.x, 1.0, .15, 5000), .85)


@efecto("herido", 40, 4)
def _(k):
    """Pegarle suena a campana: una nota distinta cada vez."""
    m = Mezcla(1.8)
    m.pon(voz(f"impactMetal_heavy_00{k}", -3), 0, .8)
    m.pon(env(voz(("tubo_re", "tubo_fa", "tubo_la", "tubo_mi")[k], -7), 0, 1.6, 1.2), 0, .5)
    m.pon(env(voz("yunque2", -6 + k), 0, .5, .35), 0, .35)
    return limita(sala(m.x, 1.5, .2, 6500), .75)


@efecto("fase", 96, 1)
def _(k):
    """Se abre la grieta (72 ticks; revienta en 2.2 s)."""
    m = Mezcla(8)
    m.pon(env(voz("gong_roda", -5), 0, 2.2, .05), 0, .8)
    m.pon(env(voz("bombo_crece", -2), 0, 2.2, .05), 0, .8)
    m.pon(env(desliza(voz("chaingrindLoop", -9), 0, 5), .4, 2.2, .05), 0, .35)
    for i in range(9):
        m.pon(voz(f"impactMining_00{i % 5}", 2 - i), .3 + 1.8 * (i / 9) ** .8, .2 + .05 * i)
        m.pon(voz(f"vidrio{i % 7 + 1}", -12), .5 + 1.6 * (i / 9) ** .8, .06 + .03 * i)
    m.pon(env(filtro(voz("roar-2", -7), 40, 2400), .2, 2.6, 1.2), 2.05, .7)
    m.pon(env(filtro(voz("roar-3", -9), 40, 2000), .1, 2.6, 1.2), 2.1, .55)
    m.pon(golpe_bronce(-16, "tubo_re", 6, 1.2), 2.2, 1.0)
    m.pon(env(voz("gong_fff", -5), 0, 5.5, 3), 2.2, .7)
    m.pon(env(voz("gigante1", -8), 0, 1.5, .8), 2.2, 1)
    return limita(sala(m.x, 3.6, .3, 6000), 1, 1.5)


@efecto("molinete", 48, 2)
def _(k):
    """Giro completo: tres pasadas cada vez más rápidas."""
    m = Mezcla(2.2)
    for i, t in enumerate((0, .36, .68)):
        m.pon(aire(.5 - .05 * i, -1 + i + k, i + k), t, .8 + .1 * i)
    return limita(sala(m.x, 1.5, .2, 7000), .95, 1.3)


@efecto("pendulo_baja", 96)
def _(k):
    """Del cielo baja un péndulo del tamaño de una torre: cadenas, hierro que rechina y un bombo."""
    m = Mezcla(4.5)
    m.pon(env(desliza(voz("chaingrindLoop", -10), 0, 4), .2, 2.4, .6), 0, .7)
    m.pon(env(desliza(voz("plato_arco2", -14), 0, -4), .3, 3, 1.2), .2, .6)
    m.pon(env(voz("gong_roda_l", -7)[int(2.2 * SR):], .5, 3.4, 1.2), 0, .6)
    m.pon(env(voz("metal10", -10), 0, 2, 1), 2.2, 1)
    m.pon(env(voz("gigante2", -9), 0, 1.5, .8), 2.2, .9)
    return limita(sala(m.x, 3.5, .33, 5000), 1, 1.3)


@efecto("pendulo", 80, 3)
def _(k):
    """La hoja pasa: el aire se abre, zumba el gong y el hierro canta. El centro cae en 0.9 s."""
    m = Mezcla(3.4)
    for g, s, kk in ((1.0, -11, 0), (.8, -8, 1)):
        x = filtro(voz(("whoosh-1", "wind-4")[kk], s), 60, 3000)[:int(1.9 * SR)]
        t = np.arange(len(x)) / SR
        m.pon(desliza(x * np.exp(-((t - .9) / .30) ** 2), -2, 2), 0, g)
    y = env(voz(("gong_r1", "gong_r3", "gong_raspa2")[k], -10), .6, 1.9, .9)
    m.pon(y, .15, .45)
    z = filtro(voz("gong_mf", -14), 30, 420)[:int(2.4 * SR)]
    t = np.arange(len(z)) / SR
    m.pon(desliza(z[int(.0 * SR):] * np.exp(-((t - .95) / .45) ** 2), 2.5, -2.5), 0, 1.0)
    m.pon(env(voz("yunque3", -14), 0, 1.4, 1), .9, .22)
    return limita(sala(m.x, 2.4, .25, 5000), 1, 1.5)


@efecto("gran_campana_baja", 96)
def _(k):
    """La Gran Campana se descuelga del cielo (2 s) y cae."""
    m = Mezcla(3.0)
    m.pon(env(desliza(voz("siren1", -16), 9, -9), .3, 2.2, .1), 0, .30)
    m.pon(env(voz("plato_crece", -5), 0, 2.1, .05), 0, .5)
    m.pon(env(voz("bombo_crece", -4), 0, 2.1, .05), 0, 1.0)
    m.pon(env(desliza(voz("wind-4", -9), 0, 8), .8, 2.1, .05), 0, .7)
    m.pon(env(voz("chain-1", -12), 0, 1.4, .5), 0, .5)
    return limita(sala(m.x, 1.8, .25, 5000), .95, 1.3)


@efecto("gran_campana", 128)
def _(k):
    """Cae: el golpe más pesado de la pelea."""
    m = Mezcla(13)
    m.pon(golpe_bronce(-22, "tubo_re", 12, 1.4, 1.4), 0, 1.0)
    m.pon(golpe_bronce(-15, "tubo_la", 10, .6, .4), .02, .5)
    m.pon(env(voz("gong_fff", -9), 0, 10, 5), 0, .8)
    m.pon(DO["mandoble"][0](1), 0, 1.0)
    m.pon(env(filtro(voz("thunder-1", -8), None, 700), 0, 4, 2), 0, .9)
    for i in range(14):
        m.pon(voz(f"impactMining_00{i % 5}", -3 + i * .6), .12 + i * .07, .4 - .024 * i)
    return limita(sala(m.x, 5, .32, 5000), 1, 2.0)


@efecto("gran_toque", 128, 2)
def _(k):
    return limita(sala(golpe_bronce((-20, -18)[k], ("tubo_re", "tubo_fa")[k], 9, 1.1), 4.6, .36, 4800), 1, 1.5)


@efecto("sector", 72, 3)
def _(k):
    """Una hora del piso revienta en luz."""
    m = Mezcla(2.6)
    m.pon(env(voz(("gigante1", "gigante2", "gigante1")[k], -7), 0, 1.2, .7), 0, .9)
    m.pon(env(filtro(voz("lowFrequency_explosion_001", -3), None, 1500), 0, 1.6, .9), 0, .8)
    m.pon(env(voz(("tubo_la", "tubo_fa", "tubo_re")[k], -6), 0, 2.2, 1.6), 0, .5)
    m.pon(voz(f"vidrio{k * 2 + 1}", -7), .01, .4)
    m.pon(env(filtro(voz("thunder-1", 1 - k), 80, 2500), 0, 1.4, 1), .0, .5)
    return limita(sala(m.x, 2.4, .26, 6000), 1, 1.5)


@efecto("marca_sector", 64)
def _(k):
    m = Mezcla(2.0)
    for i in range(6):
        m.pon(env(voz("tubo_la", [0, 3, 5, 7, 10, 12][i] - 2), 0, 1.0, .8), i * .045, .30)
    m.pon(env(voz("plato_arco", -4), .2, 1.3, .5), 0, .4)
    return limita(sala(m.x, 2.2, .35, 8000), .7)


@efecto("engranes", 80, 2)
def _(k):
    """Ruedas de hierro más altas que una casa, rodando sobre piedra. 3.4 s."""
    m = Mezcla(4.2)
    g = voz("chaingrindLoop", -14)
    m.pon(env(filtro(g, 30, 2200), .5, 3.4, 1.0), 0, .9)
    m.pon(env(filtro(voz("sawing-2", -17), 30, 1600), .5, 3.4, 1.0), 0, .6)
    r = np.random.default_rng(k)
    for i in range(17):
        t = .1 + i * .19
        m.pon(voz(f"impactPlate_heavy_00{int(r.integers(5))}", -7), t, .30)
        m.pon(voz(("metalClick", "metalLatch")[i % 2], -12), t, .35)
        m.pon(voz(f"impactMining_00{int(r.integers(5))}", -4), t + .03, .35)
    return limita(sala(m.x, 1.6, .18, 4500), .95, 1.4)


@efecto("engrane_sale", 80)
def _(k):
    m = Mezcla(3.2)
    for i in range(8):
        m.pon(voz(f"impactMining_00{i % 5}", -6 + i * .5), i * .07, .6)
    m.pon(env(voz("metal14", -9), 0, 2, 1), .1, .8)
    m.pon(env(voz("gigante2", -8), 0, 1.5, .9), .1, .9)
    m.pon(env(desliza(voz("plato_arco2", -12), -3, 3), .2, 2, 1), .1, .6)
    return limita(sala(m.x, 2.2, .25, 5000), 1, 1.4)


@efecto("despertar", 64, 1)
def _(k):
    """La estatua despierta (10 s): un toque dormido (1.05), planta el pie (2.3), se levanta rugiendo (3.6), arranca la manecilla (5.0), la hace
    girar y salta; la campanada va aparte (7.0)."""
    m = Mezcla(10.0)
    m.pon(env(filtro(voz("gong_mf", -14), 20, 260), 1, 7, 2), 0, .5)
    m.pon(env(voz("gong_roda_l", -9), 1.2, 6.9, .1), 0, .55)
    for t, g, st in ((.35, .25, 4), (1.1, .5, 1), (1.5, .35, 2), (2.3, 1.0, -5), (2.36, .7, -2), (2.9, .5, 0), (3.3, .7, -3), (3.6, 1.0, -7), (4.1, .5, -2), (4.75, .6, -3), (5.0, 1.0, -6)):
        m.pon(voz(f"impactMining_00{int(t * 10) % 5}", st), t, g * .6)
        m.pon(env(voz("brick_scrape2", st - 6), .05, .9, .4), t, g * .4)
    m.pon(env(voz("gigante1", -7), 0, 1.2, .6), 2.31, .8)
    for t, n in ((1.1, "chain-1"), (2.9, "chain-3"), (3.5, "chain_grind"), (4.7, "chain-1"), (6.4, "chain-3")):
        m.pon(env(voz(n, -7), .02, 1.4, .6), t, .3)
    m.pon(env(filtro(voz("roar-2", -10), 30, 1700), .5, 3.0, 1.2), 3.1, 1.0)           # se levanta: algo ruge adentro
    m.pon(env(desliza(voz("plato_arco2", -16), 0, 3), .4, 2.0, .6), 3.0, .5)
    m.pon(DO["mandoble"][0](2), 4.95, .6)
    for q, t in enumerate((5.3, 5.62, 5.92, 6.2)):                                       # las vueltas de la manecilla
        m.pon(aire(.42, -3, q), t, .34)
    m.pon(env(voz("plato_crece4", -4)[-int(1.6 * SR) - int(2.2 * SR):], .5, 1.6, .05), 5.42, .75)
    return limita(sala(m.x, 3.0, .28, 5200), .95, 1.35)


@efecto("epoca", 128)
def _(k):
    """El mundo se dobla y aparece otra época: todo se jala al revés, truena y se abre un acorde de campanas tubulares."""
    m = Mezcla(7.5)
    m.pon(env(voz("gong_x", -7), 0, 1.3, .1)[::-1], 0, .7)
    m.pon(env(voz("plato_crece", -2)[-int(1.3 * SR) - int(1.0 * SR):], .2, 1.3, .04), 0, .55)
    m.pon(env(filtro(voz("thunder-1", -7), None, 1100), .01, 4, 2), 1.25, .9)
    m.pon(env(voz("gigante2", -9), 0, 1.6, .8), 1.28, 1.0)
    m.pon(env(voz("gong_fff", -9), 0, 5.5, 3), 1.28, .6)
    for i, (n, st) in enumerate((("tubo_re", -12), ("tubo_la", -12), ("tubo_fa", -12), ("tubo_re", 0), ("tubo_mi", 0))):
        m.pon(env(voz(n, st), 0, 5, 3), 1.32 + i * .11, .34)
    m.pon(env(voz("viento_ch2", -3), .05, 2.6, 1.2), 1.4, .28)
    m.pon(env(voz("brick_scrape2", -12), .1, 2.0, 1), 1.5, .4)
    return limita(sala(m.x, 4.6, .4, 7000), .95, 1.35)


@efecto("cristal_prende", 64)
def _(k):
    """Una campana de cristal se enciende: clara, para saber hacia dónde correr."""
    m = Mezcla(4)
    m.pon(env(voz("tubo_re", 12), 0, 3.4, 2.4), 0, .7)
    m.pon(env(voz("tubo_la", 12), 0, 3.0, 2.2), .10, .45)
    m.pon(env(voz("glass_004", -5), 0, .6, .4), 0, .5)
    m.pon(env(voz("viento_ch2", 2), .02, 1.4, .9), .02, .22)
    return limita(sala(m.x, 3.0, .4, 10000), .9, 1.1)


@efecto("cristal_golpe", 48, 3)
def _(k):
    m = Mezcla(2.2)
    m.pon(voz(f"impactGlass_heavy_00{k + 1}", -4), 0, 1)
    m.pon(voz(f"impactGlass_medium_00{k}", -2), .012, .8)
    m.pon(env(voz("tubo_mi", 14 + k), 0, 1.6, 1.2), 0, .5)
    m.pon(env(voz(f"vidrio{k + 2}", 2), 0, .5, .3), .02, .35)
    return limita(sala(m.x, 1.8, .26, 10000), .9, 1.5)


@efecto("cristal_rompe", 72, 2)
def _(k):
    """Estalla en mil pedazos."""
    m = Mezcla(4.2)
    for i, (t, st, g) in enumerate(((0, -5, 1), (.03, 0, .8), (.08, 4, .6), (.16, -2, .5), (.26, 6, .35), (.40, 2, .25))):
        m.pon(voz(f"vidrio{(i + k * 3) % 8 + 1}", st), t, g)
    m.pon(voz("impactGlass_heavy_000", -7), 0, 1)
    m.pon(env(voz("tubo_re", 2), 0, 3.4, 2.4), 0, .55)
    m.pon(env(voz("gigante1", -2), 0, .7, .4), 0, .55)
    m.pon(env(voz("viento_ch", 0), .01, 2.4, 1.4), .06, .35)
    return limita(sala(m.x, 2.8, .32, 11000), .95, 1.5)


@efecto("cristal_apagado", 40, 2)
def _(k):
    """El golpe rebota: todavía no se puede."""
    m = Mezcla(1.4)
    m.pon(voz("impactGlass_light_001", -7 - k), 0, .8)
    m.pon(env(filtro(voz("freno", 4 + k), 200, 2600), 0, .8, .6), 0, .6)
    return limita(sala(m.x, 1.3, .25, 5000), .8)


@efecto("cae", 64)
def _(k):
    """Cae de rodillas."""
    m = Mezcla(3.5)
    m.pon(DO["mandoble"][0](0), 0, .8)
    m.pon(env(voz("metal6", -8), 0, 2.4, 1), .12, .8)
    m.pon(env(voz("tubo_mi", -12), 0, 3, 2), 0, .5)
    m.pon(env(voz("chain-1", -6), 0, 1.5, .8), .15, .4)
    return limita(sala(m.x, 2.4, .25, 5000), 1, 1.3)


@efecto("ultimo_golpe", 96)
def _(k):
    """El golpe final: el mundo se queda sin aire."""
    m = Mezcla(5)
    m.pon(env(voz("gigante1", -10), 0, 2, 1.2), 0, 1)
    m.pon(env(voz("gong_x", -5), 0, 4.5, 3), 0, .8)
    m.pon(env(voz("tubo_re", -17), 0, 4.5, 3), 0, .7)
    for i in range(5):
        m.pon(voz(f"vidrio{i + 1}", -9 + i), i * .02, .6)
    return limita(sala(m.x, 4, .4, 5000), 1, 1.5)


@efecto("muerte", 96)
def _(k):
    """La campana se parte y las horas se van al cielo (revienta al principio; cola larga)."""
    m = Mezcla(12)
    m.pon(golpe_bronce(-17, "tubo_fa", 9, 1.3), 0, .9)
    m.pon(env(desliza(voz("tubo_re", -9), 0, -4), 0, 7, 4), 0, .6)
    m.pon(env(voz("gong_fff", -4), 0, 10, 6), 0, .8)
    m.pon(DO["romper"][0](1), 0, .8)
    for i, n in enumerate(("metal2", "metal13", "metal5", "metal9", "metal3", "metal1", "metal4")):
        m.pon(voz(n, -5 + i), .35 + i * .17, .5 - .05 * i)
    for i in range(5):                                                          # las horas suben
        m.pon(env(voz(("viento_ch2", "viento_r")[i % 2], -3 + i * 2), .3, 4, 2), 2.0 + i * 1.3, .28)
    m.pon(env(voz("plato_arco2", -5), 2, 7, 4), 2, .3)
    return limita(sala(m.x, 5, .42, 7000), 1, 1.4)


@efecto("final", 96)
def _(k):
    """La última campanada de verdad: sola, lejos, en paz."""
    m = Mezcla(11)
    m.pon(env(voz("tubo_re_p", -12), 0, 10, 6), 0, 1)
    m.pon(env(voz("tubo_la", -12), 0, 9, 6), .01, .22)
    m.pon(env(filtro(voz("gong_p", -5), 25, 400), .05, 9, 6), 0, .5)
    return limita(sala(m.x, 6, .5, 4200), .8)


# ================================================================== música
I = None


def orquesta():
    global I
    q = M.Instrumento
    V = "VSCO-2-CE/"
    A = "VCSL/Aerophones/Edge-blown Aerophones/Pipe Organ/"
    I = {"vc": q(V + "Strings/Cello Section/spic/*", .8, 1, .2), "cb": q(V + "Strings/Solo Contrabass/Spic/*", .8, 1, .3), "va": q(V + "Strings/Viola Section/spic/*", .7, 1, .1),
         "vn": q(V + "Strings/Violin Section/Spic/*", .62, 1, -.3), "VC": q(V + "Strings/Cello Section/susvib/*", .7, 1, .2), "VA": q(V + "Strings/Viola Section/susvib/*", .6, 1, .1),
         "VN": q(V + "Strings/Violin Section/susVib/*", .6, 1, -.3), "VT": q(V + "Strings/Violin Section/Trem/*", .5, 1, -.3), "CB": q(V + "Strings/Solo Contrabass/SusVib/*", .8, 1, .3),
         "co": q(V + "Brass/F Horn/sus/*", .85, 1, -.15), "tb": q(V + "Brass/Tenor Trombone/sus/*", .8, 1, .2), "ts": q(V + "Brass/Tenor Trombone/stac/*", .85, 1, .2),
         "tu": q(V + "Brass/Tuba/sus/*", .8, 1, .1), "us": q(V + "Brass/Tuba/stac/*", .85, 1, .1), "tp": q(V + "Brass/Trumpet/sus/*", .6, 1, .05), "ar": q(V + "Strings/Harp/*", .8, 0, -.4),
         "or": q(A + "Loud/*", .55, 0, 0), "oq": q(A + "Quiet/*", .6, 1, 0), "pe": q(A + "Loud Pedal/*", .8, 0, 0), "ca": q("VCSL/Idiophones/Struck Idiophones/Tubular Bells 2/*", .75, 0, -.1)}


class Pista:
    def __init__(self, compases, tiempos, bpm):
        self.b = 60 / bpm
        self.dura = compases * tiempos * self.b
        self.t4 = tiempos
        self.x = np.zeros((int((self.dura + 8) * SR), 2))
        self.b0 = 0.0

    def y(self, s, t, g=1.0):
        i = int(max(0, t) * SR)
        s = s if s.ndim == 2 else np.repeat(s[:, None], 2, 1)
        s = s[:len(self.x) - i]
        self.x[i:i + len(s)] += s * g

    def n(self, ins, midi, c, p, dur, vel=.7, g=1.0, sale=.2):
        """compás c, pulso p (pueden ser fracciones), dura `dur` pulsos."""
        h = M.RNG.normal(0, .006)
        self.y(I[ins].toca(midi, dur * self.b, vel, sale), (c * self.t4 + p) * self.b + h, g)

    def perc(self, nombre, semis, c, p, g, dura=None, sale=.3, pan=0.0):
        x = voz(nombre, semis)
        x = env(x, 0, dura, sale) if dura else x
        self.y(np.stack([x * min(1, 1 - pan), x * min(1, 1 + pan)], 1), (c * self.t4 + p) * self.b, g)

    def fin(self, nombre, seg=2.6, m=.22):
        l = sala(self.x[:, 0], seg, m, 7500, .02, 3)
        r = sala(self.x[:, 1], seg, m, 7500, .02, 4)
        x = np.stack([l, r], 1)
        n = int(self.dura * SR)
        y = x[:n].copy()
        k = 1
        while k * n < len(x):                                                 # la cola cae sobre el principio: la vuelta no se nota
            q = x[k * n:(k + 1) * n]
            y[:len(q)] += q
            k += 1
        y = filtro(y, 28)
        y = np.tanh(y / (np.percentile(np.abs(y), 99.7) + 1e-9) * .85)
        M.guarda(y / np.abs(y).max() * .52, os.path.join(RES, "sounds", "musica", nombre + ".ogg"), 4)
        print("MUSICA", nombre, round(self.dura, 1), "s")


# El tema cita el «Dies irae» gregoriano (siglo XIII): fa mi fa re / mi do re re. Lo demás es nuestro.
DIES = [(65, 1), (64, 1), (65, 1), (62, 1), (64, 1), (60, 1), (62, 2)]
ACOR = {"Dm": (50, 53, 57), "Bb": (46, 50, 53), "Gm": (43, 50, 58), "A": (45, 49, 52), "F": (41, 48, 57), "C": (48, 52, 55), "Eb": (51, 55, 58), "Am": (45, 48, 52), "D": (50, 54, 57)}


def musica1():
    """Las horas: un reloj que camina. 3/4 pesado, 92."""
    P = Pista(32, 3, 104)
    ac = ["Dm", "Dm", "Bb", "Bb", "Gm", "Gm", "A", "A", "Dm", "C", "Bb", "A", "Gm", "Eb", "A", "A"] * 2
    for c, a in enumerate(ac):
        r, t, q = ACOR[a]
        baja = r - 12 if r > 45 else r
        for p in range(3):
            P.perc("clock_tick-4" if (c * 3 + p) % 2 == 0 else "clock_tick-3", -4, c, p, .16, pan=.35)
            P.perc("gavel-1", -5 if (c * 3 + p) % 2 else 0, c, p, .10, pan=-.3)
        for p, n in ((0, baja), (1, baja + 12), (1.5, t), (2, q), (2.5, t)):
            P.n("vc", n, c, p, .45, .55 + .2 * (p == 0) + .12 * (c >= 16), .8)
        P.n("cb", baja, c, 0, .6, .7, .9)
        for p, n in ((0, t), (.5, q), (1, r + 12), (1.5, q), (2, t + 12), (2.5, q)):
            if c % 16 >= 4 or c >= 16:
                P.n("ar", n + 12, c, p, 1.4, .45, .55)
        if c % 4 == 0:
            P.n("ca", 62 if c % 8 == 0 else 57, c, 0, 8, .7, .55, 2)
            P.perc("gong_mf", -5, c, 0, .28, 6, 3)
            P.perc("gigante1", -5, c, 0, .32)
        if c >= 8:
            for n in (r, t, q):
                P.n("VA" if n < 55 else "VN", n + 12, c, 0, 3, .42, .34, .5)
            P.n("CB", baja, c, 0, 3, .5, .45, .5)
        if c >= 16 and c % 2 == 1:
            P.perc("gigante2", -2, c, 2, .22)
    for base, oc, ins, vel in ((8, 0, "co", .62), (16, 0, "co", .8), (24, 0, "co", .9)):
        p = 0.0
        for n, d in DIES:                                                       # el canto, a nota por compás
            P.n(ins, n - 12 + oc, base + p, 0, 3 * d * .98, vel, .75, .4)
            if base >= 16:
                P.n("tb", n - 24, base + p, 0, 3 * d * .98, .6, .5, .4)
            if base >= 24:
                P.n("VN", n + 12, base + p, 0, 3 * d * .98, .7, .5, .4)
            p += d
    P.perc("plato_crece", -2, 15, 0, .25, 1.9, .1)
    P.perc("plato_crece", -2, 31, 0, .2, 1.7, .1)
    P.fin("campanero_1", 3.0, .28)


def musica2():
    """La grieta: marcha en 4/4 a 126, cuerdas que corren y metales que contestan."""
    P = Pista(28, 4, 126)
    ac = ["Dm", "Dm", "Bb", "C", "Dm", "Dm", "Gm", "A", "Dm", "F", "C", "Gm", "Bb", "Gm", "A", "A"] + ["Dm", "Eb", "Dm", "Eb", "Gm", "A", "Bb", "A", "Dm", "C", "Bb", "A"]
    for c, a in enumerate(ac):
        r, t, q = ACOR[a]
        baja = r - 12 if r > 45 else r
        sub = c >= 16
        for i in range(16):
            p = i / 4
            n = (baja + 12, baja + 12, t, baja + 12, baja + 12, q, baja + 12, t)[i % 8]
            P.n("vc", n, c, p, .2, .85 if i % 4 == 0 else .5, .62)
            if i % 2 == 0:
                P.n("va", (t + 12, q + 12, t + 12, r + 24)[(i // 2) % 4], c, p, .2, .55, .45)
            if sub or c >= 8:
                P.n("vn", (q + 12, r + 24, t + 24, q + 12)[i % 4], c, p, .2, .7 if i % 4 == 0 else .45, .36)
        for p in (0, 1.5, 2, 3.5) if not sub else (0, .5, 1.5, 2, 2.5, 3.5):
            P.n("cb", baja, c, p, .3, .85, .8)
            P.perc("gigante1" if p == int(p) else "gigante2", -3, c, p, .42 if p in (0, 2) else .25)
        P.n("us", baja, c, 0, .6, .9, .8)
        P.n("us", baja, c, 2, .6, .8, .65)
        for p in (1, 3):
            P.perc("freno", -2, c, p, .16, pan=.3)
            P.perc("clock_tick-4", -5, c, p, .18, pan=-.3)
        if c % 4 == 3:
            for p, n in ((2, r), (2.5, r), (3, t), (3.5, q)):
                P.n("ts", n, c, p, .35, .95, .8)
                P.n("ts", n - 12 if n - 12 > 33 else n, c, p, .35, .9, .6)
            P.perc("plato_crece", 0, c, .6, .3, 1.55, .05)
        if c % 4 == 0:
            P.perc("choque", -3, c, 0, .24, 3, 2)
            P.n("ca", 62 if c % 8 == 0 else 69, c, 0, 8, .9, .5, 2)
            P.perc("gong_f", -4, c, 0, .3, 5, 3)
        if c >= 8:
            P.n("oq", r + 12, c, 0, 4, .6, .25, .4)
            P.n("oq", t + 12, c, 0, 4, .6, .22, .4)
    for base in (4, 16):
        p = 0.0
        for n, d in DIES:
            P.n("co", n - 12, base + p / 2 * 1, 0 if p % 1 == 0 else 2, 2 * d * .95, .9, .8, .3)
            P.n("tb", n - 12, base + p / 2, 0, 2 * d * .95, .7, .5, .3)
            if base == 16:
                P.n("tp", n + 12, base + p / 2, 0, 2 * d * .95, .8, .5, .3)
            p += d
    mel = [(74, 2), (77, 1), (76, 1), (74, 2), (70, 2), (69, 2), (72, 1), (70, 1), (69, 4), (70, 2), (74, 2), (67, 2), (70, 2), (69, 4), (73, 4)]
    p = 0.0
    for n, d in mel:
        P.n("VN", n, 8, p, d * .97, .85, .75, .3)
        P.n("VC", n - 24, 8, p, d * .97, .7, .5, .3)
        P.n("co", n - 12, 8, p, d * .97, .7, .5, .3)
        p += d
    p = 0.0
    for n, d in [(74, 3), (77, 1), (79, 2), (77, 1), (76, 1), (74, 2), (72, 2), (70, 2), (69, 2)]:
        P.n("VN", n, 24, p, d * .97, .95, .8, .3)
        P.n("tp", n, 24, p, d * .97, .8, .5, .3)
        P.n("co", n - 12, 24, p, d * .97, .9, .6, .3)
        p += d
    P.fin("campanero_2", 2.2, .2)


def musica3():
    """La última hora: 12/8 a 150, con el órgano de tubos abierto."""
    P = Pista(32, 4, 148)
    ac = ["Dm", "Dm", "Eb", "Dm", "Bb", "Gm", "A", "A"] * 2 + ["Gm", "Dm", "Eb", "Bb", "Gm", "Dm", "A", "A"] + ["Dm", "C", "Bb", "Eb", "Gm", "Gm", "A", "A"]
    for c, a in enumerate(ac):
        r, t, q = ACOR[a]
        baja = r - 12 if r > 45 else r
        for i in range(12):
            p = i / 3
            P.n("vc", (baja + 12, t, q)[i % 3] if c % 2 == 0 else (q, t, baja + 12)[i % 3], c, p, .28, .95 if i % 3 == 0 else .6, .6)
            P.n("vn", (q + 12, t + 24, r + 24, q + 24, r + 24, t + 24)[i % 6], c, p, .26, .85 if i % 3 == 0 else .55, .40)
            if i % 3 == 0:
                P.n("va", t + 12, c, p, .3, .7, .5)
        for p in range(4):
            P.n("cb", baja, c, p, .4, .95, .8)
            P.perc("gigante1", -4 - (p == 0) * 3, c, p, .5 if p % 2 == 0 else .28)
            P.perc("gigante2", 1, c, p + 2 / 3, .2)
            P.perc("yunque3", -3, c, p, .13 if p % 2 else .04, pan=.35)
        P.n("pe", baja if baja >= 24 else baja + 12, c, 0, 4, .9, .55, .3)
        for n in (r + 12, t + 12, q + 12):
            P.n("or", n, c, 0, 3.7, .9, .24, .3)
        P.n("us", baja, c, 0, 1, .95, .7)
        P.n("us", baja, c, 2, 1, .9, .6)
        if c % 2 == 0:
            P.n("ca", 62 if c % 4 == 0 else 74, c, 0, 6, .95, .5, 2)
        if c % 4 == 0:
            P.perc("choque", -2, c, 0, .28, 3, 2)
            P.perc("gong_fff", -4, c, 0, .2, 4, 3)
        if c % 8 == 7:
            for i in range(12):
                P.perc("gigante2", -2 + i * .3, c, i / 3, .22 + .025 * i)
            P.perc("plato_crece", 0, c, .0, .35, 1.6, .05)
    for base, altos in ((0, False), (8, True)):
        p = 0.0
        for n, d in DIES:
            for ins, o, g in (("co", -12, .9), ("tb", -12, .7), ("tb", -24, .5), ("or", 0, .35)) + ((("tp", 12, .6), ("VN", 12, .6), ("or", 12, .3)) if altos else ()):
                P.n(ins, n + o if n + o > 33 else n, base + p, 0, 4 * d * .96, .95, g, .3)
            p += d
    for base, tr in ((16, 0), (24, 0)):
        mel = [(79, 3), (77, 1), (74, 2), (70, 2), (75, 3), (74, 1), (70, 2), (74, 2), (79, 2), (82, 2), (81, 2), (77, 2), (76, 4), (73, 4)] if base == 16 else \
              [(74, 2), (77, 2), (76, 2), (72, 2), (74, 2), (70, 2), (75, 4), (74, 2), (70, 2), (67, 4), (69, 4), (73, 4)]
        p = 0.0
        for n, d in mel:
            for ins, o, g in (("VN", 0, .8), ("tp", 0, .6), ("co", -12, .8), ("or", 0, .3)):
                P.n(ins, n + o, base, p, d * .96, .95, g, .25)
            p += d
    P.fin("campanero_3", 2.4, .2)


# ------------------------------------------------------------------ cómo suena cada época (lazos)
def _lazo(capas, dura, cruce=3.0):
    """capas: [(grabación, semitonos, desde, volumen, grave, agudo)] que se repiten encimándose; cierra sin que se note."""
    n, c = int(dura * SR), int(cruce * SR)
    y = np.zeros((n + c, 2))
    for q, (nom, st, g, a, b) in enumerate(capas):
        x = filtro(voz(nom, st), a, b)
        m = min(len(x) // 3, int(2.0 * SR))
        x = x.copy()
        x[:m] *= np.linspace(0, 1, m) ** .5
        x[-m:] *= np.linspace(1, 0, m) ** .5
        for lado in (0, 1):
            i = -int((q * .37 + lado * .5) % 1 * len(x))
            while i < n + c:
                a0, b0 = max(0, i), min(n + c, i + len(x))
                if b0 > a0:
                    y[a0:b0, lado] += x[a0 - i:b0 - i] * g
                i += len(x) - m
    k = np.sin(np.linspace(0, np.pi / 2, c))[:, None]
    z = y[:n].copy()
    z[:c] = y[:c] * k + y[n:n + c] * k[::-1]
    return z


def _sueltos(z, cosas, seg=4.0, m=.5):
    """Sonidos a lo lejos encima del lazo (el eco da la vuelta al final): [(segundo, onda, volumen, hacia dónde -1..1)]."""
    n = len(z)
    for t, x, g, p in cosas:
        w = sala(x, seg, m, 4200)
        i = (int(t * SR) + np.arange(len(w))) % n
        np.add.at(z[:, 0], i, w * g * np.sqrt((1 - p) / 2))
        np.add.at(z[:, 1], i, w * g * np.sqrt((1 + p) / 2))
    return z


def ambientes():
    def sal(n, z, q=2):
        z = z / (np.abs(z).max() + 1e-9)
        z = np.tanh(z * 1.3) / np.tanh(1.3) * .8
        M.guarda(z, os.path.join(RES, "sounds", "ambiente", n + ".ogg"), q)
        print("ambiente", n, round(len(z) / SR, 1), "s rms", round(20 * np.log10(np.sqrt((z ** 2).mean())), 1))
    # el pasado: viento alto y campanas de otras torres
    z = _lazo([("wind-3", 2, .5, 120, 2600), ("wind-4", 0, .4, 80, 1800)], 26)
    le = lambda st, d=5: env(filtro(voz("tubo_re_p", st), 150, 1500), .01, d, 3)                  # noqa: E731
    sal("pasado", _sueltos(z, [(2, le(-5), .42, -.6), (4.6, le(-5), .30, -.6), (10.5, le(0), .32, .7), (12.4, le(-3), .28, .7), (19, le(-10), .46, .1), (22.2, le(-10), .30, .1),
                               (7.5, env(filtro(voz("chain-3", -5), 200, 2000), .1, 1.2, .6), .10, .4), (16, env(filtro(voz("impactWood_heavy_001", -8), None, 900), 0, .5, .3), .16, -.3)]))
    # el futuro: el zumbido de la ciudad y naves que pasan
    z = _lazo([("vibraring3", -24, .42, 35, 420), ("plato_arco2", -26, .34, 40, 700), ("wind-4", -7, .30, 60, 900), ("rain-1", 0, .05, 1500, 9000)], 26)
    na = lambda a, b: env(filtro(desliza(voz("wind-3", -3), a, b), 120, 1600), 1.6, 4.2, 2.0)     # noqa: E731
    sal("futuro", _sueltos(z, [(1.5, na(5, -4), .55, -.7), (8.5, na(8, -2), .45, .7), (15, na(2, -7), .6, .2), (20.5, na(9, 1), .40, -.5),
                               (5.5, env(filtro(voz("tubo_fa", 12), 300, 5000), 0, 3, 2), .05, .5), (12.2, env(filtro(voz("tubo_mi", 12), 300, 5000), 0, 3, 2), .05, -.5), (18.1, env(filtro(voz("tubo_re", 12), 300, 5000), 0, 3, 2), .05, .2)]))
    # la caída: el aire en los oídos, truenos y piedras que pasan
    z = _lazo([("wind-3", 7, .8, 90, 6500), ("wind-4", 5, .7, 60, 5000), ("wind-3", -5, .7, 25, 500), ("bombo_rueda", -12, .30, 20, 140)], 26)
    tr = lambda st: env(filtro(voz("thunder-1", st), None, 1300), .02, 4, 2.5)                     # noqa: E731
    pa = lambda a, b: env(filtro(desliza(voz("wind-4", 3), a, b), 200, 5000), .5, 1.3, .6)         # noqa: E731
    sal("caida", _sueltos(z, [(4, tr(-6), .55, -.4), (13.5, tr(-9), .6, .5), (21, tr(-4), .45, 0), (2.2, pa(9, -5), .7, .8), (7.4, pa(7, -7), .7, -.8), (11, pa(10, -4), .6, .5), (17.3, pa(8, -6), .7, -.6), (23.6, pa(9, -5), .6, .7)], 3.5, .4))


SUB = None


def main():
    que = sys.argv[1] if len(sys.argv) > 1 else "todo"
    solo = sys.argv[2:]
    if que in ("efectos", "todo"):
        for n, (fn, lejos, var, sub) in DO.items():
            if solo and n not in solo:
                continue
            for k in range(var):
                x = fn(k)
                fin = len(x) - int(np.argmax(np.abs(x[::-1]) > .0025))            # sin silencio al final
                x = env(x[:fin], 0, None, min(.4, fin / SR * .2))
                nom = n + (f"_{k + 1}" if var > 1 else "")
                M.guarda(x, os.path.join(RES, "sounds", nom + ".ogg"), 3)
                print(f"{nom:20s} {len(x) / SR:5.1f} s  rms {20 * np.log10(np.sqrt((x ** 2).mean()) + 1e-9):6.1f}")
        j = {}
        for n, (fn, lejos, var, sub) in DO.items():
            j[n] = {"subtitle": f"campanero.sub.{n}", "sounds": [{"name": f"campanero:{n}" + (f"_{k + 1}" if var > 1 else ""), "attenuation_distance": lejos} for k in range(var)]}
        for k in (1, 2, 3):
            j[f"musica.{k}"] = {"sounds": [{"name": f"campanero:musica/campanero_{k}", "stream": True}]}
        for k in ("pasado", "futuro", "caida"):
            j[f"ambiente.{k}"] = {"sounds": [{"name": f"campanero:ambiente/{k}", "stream": True}]}
        json.dump(j, open(os.path.join(RES, "sounds.json"), "w"), indent=1)
        quedan = {s["name"].split(":")[1] for v in j.values() for s in v["sounds"]}
        for r, _, fs in os.walk(os.path.join(RES, "sounds")):
            for f in fs:
                if os.path.relpath(os.path.join(r, f), os.path.join(RES, "sounds"))[:-4] not in quedan:
                    os.remove(os.path.join(r, f))
    if que in ("ambiente", "todo"):
        ambientes()
    if que in ("musica", "todo"):
        orquesta()
        for n, f in (("1", musica1), ("2", musica2), ("3", musica3)):
            if not solo or n in solo:
                f()


if __name__ == "__main__":
    main()
