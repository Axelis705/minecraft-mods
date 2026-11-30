#!/usr/bin/env python3
"""Los sonidos del hotel (capítulo 1), hechos a mano (sin descargar nada):

- timbre.ogg     el timbre de recepción del Botones: ¡ding! metálico y brillante, con su eco por el pasillo
- carrito.ogg    el carrito de maletas rodando: retumbo grave de ruedas de madera, la rueda floja y un crujido (sin chillidos)
- cuerda.ogg     la cuerda de la rata de juguete: el trinquete que hace clic-clic-clic
- chillido.ogg   el chillido de la rata (metálico, de juguete)
- puerta.ogg     la puerta de servicio que se abre despacio (29-nov-2026: antes rechinaba y era muy molesto): la manija de metal, el
                 pestillo que se suelta, la hoja pesada que se mueve con un soplo grave y el tope suave al final
- cuarto_abre.ogg / cuarto_cierra.ogg  las puertas de madera de los cuartos: la perilla, el pestillo y el golpe suave al cerrar
- pasos.ogg / toc.ogg / portazo.ogg  los sustos (30-nov-2026): pasos en el piso de arriba, alguien que toca una puerta, un portazo lejos
- tobogan.ogg    la caída por el tubo de colores: el viento que zumba, el plástico que retumba y un "¡boing!" al final
- reloj.ogg      el tic de un reloj de péndulo viejo (los últimos 30 segundos; el juego lo alterna con un tono más grave: tic-tac)

Uso: python3 herramientas/hotel_sonidos.py [nombre ...]  (sin nombres, todos; necesita ffmpeg con libvorbis)
"""
import os
import sys

import numpy as np

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, AQUI)
from caja_sonidos import SR, t_, lp, hp, bp, eco, normal  # noqa: E402
import sorpresa_sonidos  # noqa: E402

sorpresa_sonidos.SND = os.path.join(AQUI, '..', 'src', 'main', 'resources', 'assets', 'coleccionista', 'sounds', 'hotel')
guardar = sorpresa_sonidos.guardar
R = np.random.RandomState(9090)


def timbre():
    tt = t_(2.2)
    x = np.zeros_like(tt)
    # una campanita: parciales inarmónicos que se apagan a distinto ritmo
    for f, a, d in ((2093, 1.0, 2.2), (2093 * 2.76, 0.5, 4.5), (2093 * 5.4, 0.25, 8), (2093 * 0.5, 0.15, 3)):
        x += a * np.sin(2 * np.pi * f * tt + R.rand()) * np.exp(-tt * d)
    golpe = hp(R.randn(len(tt)), 3000) * np.exp(-tt * 120) * 0.6
    return normal(eco(x + golpe, 1.4, 0.4, 5000))


def carrito():
    """El carrito de maletas rodando (28-nov: el de antes, con dos chillidos agudos, era horrible): ruedas de madera pesadas que retumban
    bajo sobre la alfombra, un golpecito de la rueda floja en cada vuelta, un crujido grave de la madera y las hebillas de las maletas que
    tintinean muy bajito. Dura lo mismo que un paso del Botones (0.9 s) para que al repetirse suene parejo."""
    tt = t_(0.9)
    x = np.zeros_like(tt)
    # el retumbo de las ruedas: ruido grave que sube y baja con cada vuelta (6 vueltas por segundo)
    ret = lp(R.randn(len(tt)), 160) * (0.75 + 0.25 * np.sin(2 * np.pi * 6.2 * tt))
    x += ret * 1.4
    # la rueda floja: un golpecito sordo dos veces
    for t0 in (0.08, 0.53):
        m = tt >= t0
        k = tt[m] - t0
        x[m] += (np.sin(2 * np.pi * 85 * k) * np.exp(-k * 38) + lp(R.randn(m.sum()), 600) * np.exp(-k * 90) * 0.5) * 0.9
    # un crujido grave de madera (no un chillido)
    m = (tt >= 0.28) & (tt < 0.5)
    k = (tt[m] - 0.28) / 0.22
    f = 210 * (1 + 0.06 * np.sin(2 * np.pi * 9 * tt[m]))
    fase = 2 * np.pi * np.cumsum(f) / SR
    x[m] += np.sin(fase) * np.sin(np.pi * k) ** 2 * 0.22
    # las hebillas de las maletas: dos tintineos muy bajitos
    for t0 in (0.33, 0.78):
        m = tt >= t0
        k = tt[m] - t0
        x[m] += (np.sin(2 * np.pi * 3100 * k) + 0.6 * np.sin(2 * np.pi * 4700 * k)) * np.exp(-k * 55) * 0.05
    # entra y sale suave (al repetirse no se notan las costuras)
    env = np.minimum(1, np.minimum(tt / 0.06, (tt[-1] - tt) / 0.08))
    return normal(lp(x * env, 5000), 0.6)


def cuerda():
    tt = t_(1.0)
    x = np.zeros_like(tt)
    for k, t0 in enumerate(np.arange(0.02, 0.95, 0.075)):
        i = int(t0 * SR)
        n = int(0.012 * SR)
        clic = hp(R.randn(n), 2500) * np.exp(-np.arange(n) / (0.0015 * SR))
        x[i:i + n] += clic * (0.8 if k % 2 == 0 else 0.5)
        # el resorte que zumbita
        m = int(0.03 * SR)
        x[i:i + m] += np.sin(2 * np.pi * 3200 * np.arange(m) / SR) * np.exp(-np.arange(m) / (0.006 * SR)) * 0.25
    return normal(x, 0.85)


def chillido():
    tt = t_(0.45)
    f = 2600 + 900 * np.sin(np.pi * tt / 0.45) + 120 * np.sin(2 * np.pi * 28 * tt)
    fase = 2 * np.pi * np.cumsum(f) / SR
    x = (np.sin(fase) + 0.5 * np.sin(fase * 2.01) + 0.3 * np.sign(np.sin(fase))) * np.sin(np.pi * tt / 0.45) ** 0.6
    return normal(bp(x, 900, 9000), 0.8)


def golpecito(tt, t0, f, decae, a):
    """Un golpe de madera o metal: un seno que se apaga rápido (con su ataque de ruido)."""
    x = np.zeros_like(tt)
    m = tt >= t0
    k = tt[m] - t0
    x[m] = np.sin(2 * np.pi * f * k) * np.exp(-k * decae) * a
    return x


def puerta():
    """La puerta de servicio (metal pesado, bisagras aceitadas): clac de la manija, el pestillo, la hoja que se mueve con un soplo grave
    (sin chirridos: nada arriba de 1 kHz que dure) y el tope suave. Dura lo que la animación (1.6 s)."""
    r = np.random.RandomState(4242)
    tt = t_(1.75)
    x = np.zeros_like(tt)
    # la manija: un clac corto y apagado
    x += bp(r.randn(len(tt)), 900, 4000) * np.exp(-tt * 180) * 0.35
    x += golpecito(tt, 0.0, 1150, 90, 0.18)
    # el pestillo que se suelta: un tunc grave
    x += golpecito(tt, 0.07, 140, 32, 0.8) + golpecito(tt, 0.07, 310, 55, 0.3)
    m = tt >= 0.07
    x[m] += lp(r.randn(m.sum()), 700) * np.exp(-(tt[m] - 0.07) * 60) * 0.35
    # la hoja moviéndose: un soplo grave que crece y se va (aire empujado) y un zumbido muy bajo de la bisagra, liso
    sw = (tt >= 0.18) & (tt < 1.5)
    k = (tt[sw] - 0.18) / 1.32
    env = np.sin(np.pi * k) ** 2
    x[sw] += lp(r.randn(sw.sum()), 260 + 200 * env) * env * 0.55
    f = 72 * (1 + 0.03 * np.sin(2 * np.pi * 1.7 * tt[sw]))
    x[sw] += np.sin(2 * np.pi * np.cumsum(f) / SR) * env * 0.12
    # el tope: la hoja llega y descansa (un golpe sordo y un temblor de metal muy bajito)
    x += golpecito(tt, 1.5, 110, 26, 0.55) + golpecito(tt, 1.5, 230, 40, 0.2)
    m = tt >= 1.5
    x[m] += bp(r.randn(m.sum()), 200, 1200) * np.exp(-(tt[m] - 1.5) * 35) * 0.15
    return normal(eco(lp(x, 4500), 0.7, 0.18, 2200), 0.9)


def cuarto_abre():
    """La puerta de madera de un cuarto al abrirse: la perilla que gira (dos clics chiquitos), el pestillo de madera y un soplo corto."""
    r = np.random.RandomState(4343)
    tt = t_(0.7)
    x = np.zeros_like(tt)
    for t0, a in ((0.0, 0.25), (0.045, 0.18)):
        m = tt >= t0
        x[m] += bp(r.randn(m.sum()), 1800, 6000) * np.exp(-(tt[m] - t0) * 420) * a
    x += golpecito(tt, 0.09, 520, 70, 0.55) + golpecito(tt, 0.09, 860, 95, 0.25) + golpecito(tt, 0.09, 180, 45, 0.35)
    sw = (tt >= 0.12) & (tt < 0.62)
    k = (tt[sw] - 0.12) / 0.5
    x[sw] += lp(r.randn(sw.sum()), 380) * np.sin(np.pi * k) ** 2 * 0.4
    return normal(eco(x, 0.5, 0.15, 2500), 0.85)


def cuarto_cierra():
    """La puerta de madera de un cuarto al cerrarse: el soplo, el golpe suave del marco y el pestillo que entra."""
    r = np.random.RandomState(4444)
    tt = t_(0.7)
    x = np.zeros_like(tt)
    sw = tt < 0.2
    k = tt[sw] / 0.2
    x[sw] += lp(r.randn(sw.sum()), 420) * np.sin(np.pi * k) ** 2 * 0.35
    x += golpecito(tt, 0.2, 95, 30, 0.8) + golpecito(tt, 0.2, 340, 60, 0.35) + golpecito(tt, 0.2, 610, 90, 0.15)
    m = tt >= 0.2
    x[m] += lp(r.randn(m.sum()), 900) * np.exp(-(tt[m] - 0.2) * 70) * 0.3
    m = tt >= 0.24
    x[m] += bp(r.randn(m.sum()), 1500, 5000) * np.exp(-(tt[m] - 0.24) * 380) * 0.22
    return normal(eco(x, 0.5, 0.15, 2500), 0.85)


def pasos():
    """Pasos en el piso de arriba (30-nov-2026, sustos): cinco pisadas lentas y pesadas, apagadas por el techo (solo graves), con un
    crujido de duela bajito en la tercera."""
    r = np.random.RandomState(4545)
    tt = t_(3.6)
    x = np.zeros_like(tt)
    for i, t0 in enumerate((0.15, 0.82, 1.5, 2.2, 2.95)):
        a = 0.9 - 0.08 * i
        x += golpecito(tt, t0, 62 + 6 * (i % 2), 22, a) + golpecito(tt, t0 + 0.012, 120, 35, a * 0.4)
        m = tt >= t0
        x[m] += lp(r.randn(m.sum()), 260) * np.exp(-(tt[m] - t0) * 30) * 0.35 * a
    # el crujido de la duela (grave, corto)
    m = (tt >= 1.55) & (tt < 1.85)
    k = (tt[m] - 1.55) / 0.3
    f = 180 + 40 * k
    x[m] += np.sin(2 * np.pi * np.cumsum(f) / SR) * np.sin(np.pi * k) * 0.08
    return normal(eco(lp(x, 700), 0.6, 0.2, 1200), 0.8)


def toc():
    """Alguien toca una puerta de madera: toc... toc, toc (nudillos), con el eco del pasillo."""
    r = np.random.RandomState(4646)
    tt = t_(2.4)
    x = np.zeros_like(tt)
    for t0, a in ((0.1, 0.9), (0.85, 0.8), (1.12, 0.85)):
        x += golpecito(tt, t0, 410, 55, a) + golpecito(tt, t0, 690, 80, a * 0.45) + golpecito(tt, t0, 160, 40, a * 0.5)
        m = tt >= t0
        x[m] += bp(r.randn(m.sum()), 800, 3500) * np.exp(-(tt[m] - t0) * 260) * 0.3 * a
    return normal(eco(x, 1.1, 0.3, 2000), 0.85)


def portazo():
    """Un portazo a lo lejos: el golpe seco de una puerta pesada, el marco que tiembla y el eco largo del pasillo."""
    r = np.random.RandomState(4747)
    tt = t_(2.6)
    x = np.zeros_like(tt)
    x += golpecito(tt, 0.05, 70, 14, 1.0) + golpecito(tt, 0.05, 145, 26, 0.6) + golpecito(tt, 0.05, 330, 50, 0.3)
    m = tt >= 0.05
    x[m] += lp(r.randn(m.sum()), 1400) * np.exp(-(tt[m] - 0.05) * 22) * 0.55
    # el marco que tiembla (traqueteo corto)
    for t0 in (0.12, 0.16, 0.21):
        x += golpecito(tt, t0, 520, 90, 0.12)
    return normal(eco(lp(x, 2200), 1.6, 0.4, 900), 0.9)


def tobogan():
    tt = t_(3.2)
    viento = bp(R.randn(len(tt)), 300, 3000)
    env = np.clip(tt / 0.3, 0, 1) * np.clip((3.0 - tt) / 0.4, 0, 1)
    # el zumbido sube (cada vez más rápido) y retumba el plástico
    f = 90 + 60 * tt
    retumbo = np.sin(2 * np.pi * np.cumsum(f) / SR) * (0.5 + 0.5 * np.sin(2 * np.pi * 7 * tt))
    golpes = np.zeros_like(tt)
    for t0 in (0.6, 1.3, 1.9, 2.4):
        i = int(t0 * SR)
        n = int(0.12 * SR)
        golpes[i:i + n] += lp(R.randn(n), 300) * np.exp(-np.arange(n) / (0.03 * SR))
    x = viento * 0.5 * env + retumbo * 0.35 * env + golpes * 0.8
    # ¡boing! al caer en el colchón
    t0 = 2.85
    m = tt >= t0
    k = tt[m] - t0
    fb = 180 + 260 * np.exp(-k * 9)
    x[m] += np.sin(2 * np.pi * np.cumsum(fb) / SR) * np.exp(-k * 6) * 0.9
    return normal(x)


def reloj():
    tt = t_(0.35)
    # el golpe del escape (seco, de madera y metal) y la caja que resuena un poquito
    clic = bp(R.randn(len(tt)), 1800, 6000) * np.exp(-tt * 260)
    madera = np.sin(2 * np.pi * 820 * tt) * np.exp(-tt * 45) * 0.5 + np.sin(2 * np.pi * 1340 * tt) * np.exp(-tt * 70) * 0.25
    golpe = np.sin(2 * np.pi * 170 * tt) * np.exp(-tt * 60) * 0.4
    return normal(eco(clic + madera + golpe, 0.35, 0.18, 4000))


TODOS = (('timbre', timbre), ('carrito', carrito), ('cuerda', cuerda), ('chillido', chillido), ('tobogan', tobogan), ('reloj', reloj),
         ('puerta', puerta), ('cuarto_abre', cuarto_abre), ('cuarto_cierra', cuarto_cierra), ('pasos', pasos), ('toc', toc),
         ('portazo', portazo))


def main():
    pedidos = set(sys.argv[1:])
    for nombre, f in TODOS:
        if not pedidos or nombre in pedidos:
            guardar(nombre, f())


if __name__ == '__main__':
    main()
