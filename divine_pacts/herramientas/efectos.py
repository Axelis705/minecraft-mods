#!/usr/bin/env python3
"""Los efectos de los poderes de Divine Pacts: uno propio por dios, armado por capas con el sistema de efectos de Axelis Core
(partículas que brillan de verdad: luz, chispas, destellos, ondas, rayos, fuego y humo).

Cada dios puede tener hasta cuatro efectos (los que no usa quedan vacíos):
  <dios>          a los pies del jugador al usar el poder
  <dios>_frente   desde sus ojos hacia donde mira (chorros, conos, líneas)
  <dios>_blanco   a los pies de a quien miraba (si miraba a alguien)
  <dios>_llegada  donde queda el jugador si el poder lo movió de lugar
Y los que el propio poder lance por su cuenta con Dioses.fx (zeus_rayo: el rayo sobre cada enemigo).

Uso: python3 herramientas/efectos.py   (escribe assets/divine_pacts/efectos/*.json)
Para un dios nuevo: una función con su nombre que devuelva {'': [...], 'frente': [...], 'blanco': [...], 'llegada': [...]}.
"""
import json
import os

AQUI = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(AQUI, '..', 'src', 'main', 'resources', 'assets', 'divine_pacts', 'efectos')


def capa(particula, forma='punto', **kw):
    c = {'particula': particula, 'forma': forma, 'cuantas': 1, 'velocidad': 0}
    c.update(kw)
    return c


def flash(c1, c2, tam=3.0, tam2=0.8, vida=8, alto=1.0, brillo=1.3, **kw):
    """Un fogonazo de luz a la altura del pecho."""
    return capa('luz', 'esfera', radio=0.02, alto=alto, color=c1, color2=c2, tam=tam, tam2=tam2, vida=vida, brillo=brillo, **kw)


def onda_suelo(c1, c2, tam=0.3, tam2=4.0, vida=14, **kw):
    """Un anillo de luz que se abre (o se cierra, si tam > tam2) en el suelo."""
    return capa('onda_suelo', color=c1, color2=c2, tam=tam, tam2=tam2, vida=vida, brillo=kw.pop('brillo', 1.0), **kw)


def onda(c1, c2, tam=0.3, tam2=3.0, vida=10, alto=1.0, **kw):
    """Un anillo de luz de frente, a la altura del pecho."""
    return capa('onda', 'esfera', radio=0.02, alto=alto, color=c1, color2=c2, tam=tam, tam2=tam2, vida=vida, brillo=kw.pop('brillo', 0.8), **kw)


def chispas(c1, c2, cuantas=30, vel=0.5, radio=0.3, alto=1.0, grav=0.025, vida=20, tam=0.13, forma='esfera', hacia='afuera', **kw):
    return capa('chispa_luz', forma, radio=radio, alto=alto, color=c1, color2=c2, tam=tam, vida=vida, gravedad=grav, friccion=0.94,
                cuantas=cuantas, velocidad=vel, hacia=hacia, **kw)


def destellos(c1, cuantas=12, radio=1.4, alto=1.0, tam=0.45, vida=14, **kw):
    return capa('destello', 'esfera', radio=radio, alto=alto, color=c1, tam=tam, vida=vida, cuantas=cuantas, velocidad=kw.pop('vel', 0.02),
                hacia=kw.pop('hacia', 'arriba'), **kw)


def humo(c1, c2, cuantas=10, radio=0.8, alto=0.3, tam=0.8, tam2=2.2, vida=36, vel=0.06, forma='anillo', hacia='afuera', **kw):
    return capa('humo_suave', forma, radio=radio, alto=alto, color=c1, color2=c2, tam=tam, tam2=tam2, vida=vida, brillo=kw.pop('brillo', 0.45),
                cuantas=cuantas, velocidad=vel, hacia=hacia, **kw)


def rayo(c1, c2, tam=0.5, tam2=6.0, vida=10, **kw):
    """Una columna de luz que sube desde el suelo."""
    return capa('rayo', color=c1, color2=c2, tam=tam, tam2=tam2, vida=vida, brillo=kw.pop('brillo', 1.0), **kw)


def polvo(c1, c2, forma, cuantas, tam=1.4, **kw):
    return capa('polvo', forma, color=c1, color2=c2, tam=tam, cuantas=cuantas, **kw)


def luces(c1, c2, forma, cuantas, tam=0.35, tam2=0.08, vida=20, **kw):
    """Puntos de luz (para espirales, anillos y estelas)."""
    return capa('luz', forma, color=c1, color2=c2, tam=tam, tam2=tam2, vida=vida, brillo=kw.pop('brillo', 0.9), cuantas=cuantas, **kw)


def fuego(c1, c2, forma, cuantas, tam=0.4, tam2=0.08, vida=18, **kw):
    return capa('fuego_luz', forma, color=c1, color2=c2, tam=tam, tam2=tam2, vida=vida, cuantas=cuantas, **kw)


def mc(nombre, forma, cuantas, **kw):
    """Una partícula del juego ("burbuja", "nieve", "minecraft:falling_water"...)."""
    return capa(nombre, forma, cuantas=cuantas, **kw)


# ============================================================================================== los 25
def poseidon():
    a, b, c = '#DFF6FF', '#3FB6E8', '#1B5FA8'
    camino = dict(largo=11.0, duracion=22, dispersion=1.6)
    return {'': [capa('salpicar', 'linea', cuantas=90, velocidad=0.3, hacia='arriba', **camino),
                 capa('burbuja', 'linea', cuantas=40, velocidad=0.15, hacia='arriba', **camino),
                 capa('polvo', 'linea', color=a, color2=b, tam=1.6, cuantas=60, velocidad=0.25, hacia='arriba', **camino),
                 capa('luz', 'linea', color=a, color2=b, tam=0.4, tam2=0.08, vida=14, brillo=0.9, cuantas=30, velocidad=0.2, hacia='arriba', **camino),
                 capa('humo_suave', 'linea', color='#E8F8FF', color2='#7FC0E8', tam=0.9, tam2=2.6, vida=30, brillo=0.6, cuantas=14, velocidad=0.05,
                      hacia='arriba', largo=11.0, duracion=22, dispersion=1.2, retraso=8)]}


def thor():
    a, b = '#FFFFFF', '#F2D34E'
    golpe = [flash(a, b, 4.0, 1.0, 7, retraso=5), rayo(a, b, 0.7, 9.0, 8, retraso=5), rayo(b, '#FF9A2E', 0.3, 7.0, 12, retraso=8),
             chispas(a, b, 60, 0.8, 0.5, 0.3, 0.03, 26, retraso=5), chispas(a, b, 30, 0.5, 2.0, 0.2, 0.03, 20, forma='disco', hacia='arriba', retraso=6),
             humo('#6A6A78', '#2A2A30', 12, 1.6, 0.2, 0.9, 2.4, 34, 0.12, retraso=6)]
    return {'': [onda_suelo(b, '#FF9A2E', 0.3, 2.4, 10), chispas(a, b, 18, 0.4, 0.3, 1.2, 0.03, 16),
                 luces(a, b, 'espiral', 24, 0.3, 0.08, 12, radio=0.7, alto=2.0, vueltas=2, duracion=6)],
            'blanco': golpe}


def anubis():
    a, b, n = '#FFE6A0', '#D9A441', '#1A1410'
    return {'': [onda_suelo(b, n, 0.3, 2.6, 14), luces(a, b, 'anillo', 16, 0.3, 0.06, 18, radio=0.8, alto=0.1, velocidad=0.06, hacia='arriba')],
            'blanco': [onda_suelo(b, n, 3.0, 0.3, 18), flash(a, b, 2.4, 0.6, 12, 1.2),
                       polvo(n, b, 'espiral', 54, 1.5, radio=1.1, alto=2.6, vueltas=3, duracion=14, velocidad=0.02, hacia='nada'),
                       luces(a, b, 'espiral', 30, 0.34, 0.08, 20, radio=1.1, alto=2.6, vueltas=3, duracion=14, velocidad=0.02, hacia='arriba'),
                       fuego('#7FE8FF', '#2A6A90', 'anillo', 14, 0.4, 0.1, 22, radio=0.9, alto=0.1, velocidad=0.05, hacia='arriba', retraso=6),
                       humo('#3A3020', '#12100C', 10, 0.8, 0.2, 0.8, 2.2, 40, 0.05, retraso=4)]}


def quetzalcoatl():
    a, b, c = '#E8FFD0', '#3FD68A', '#E84A3A'
    return {'': [onda_suelo(a, b, 0.3, 3.6, 14), mc('nube', 'anillo', 26, radio=0.6, alto=0.1, velocidad=0.3),
                 luces(a, b, 'espiral', 46, 0.4, 0.08, 22, radio=1.0, alto=3.2, vueltas=3, duracion=10, velocidad=0.05, hacia='arriba'),
                 polvo(b, c, 'espiral', 40, 1.5, radio=1.3, alto=3.0, vueltas=2, duracion=10, velocidad=0.04, hacia='arriba'),
                 mc('hoja', 'esfera', 24, radio=1.2, alto=1.0, velocidad=0.2, hacia='azar'),
                 chispas(a, b, 16, 0.3, 0.4, 0.4, -0.01, 20, hacia='arriba')],
            'llegada': [mc('nube', 'anillo', 12, radio=0.5, alto=0.1, velocidad=0.15), destellos(a, 8, 1.0, 1.0)]}


def lithara():
    a, b, c = '#F4E8FF', '#B98CFF', '#6A3FC0'
    return {'': [onda_suelo(a, b, 0.3, 5.0, 14), flash(a, b, 2.6, 0.6, 8, 0.4),
                 chispas(a, b, 44, 0.75, 2.2, 0.1, 0.035, 26, 0.15, forma='disco', hacia='arriba'),
                 polvo(b, c, 'disco', 50, 1.8, radio=3.6, alto=0.1, velocidad=0.5, hacia='arriba'),
                 destellos(a, 18, 3.0, 0.8, 0.5, 16, retraso=3, duracion=8),
                 luces(a, c, 'anillo', 22, 0.5, 0.1, 14, radio=3.4, alto=0.2, velocidad=0.25, hacia='arriba')]}


def zeus():
    a, b, c = '#FFFFFF', '#F4E27A', '#9AD0FF'
    caida = [flash(a, c, 5.0, 1.2, 8), rayo(a, c, 1.0, 14.0, 7), rayo(b, a, 0.5, 12.0, 12, retraso=2),
             onda_suelo(a, b, 0.4, 6.0, 12), onda_suelo(c, b, 0.3, 4.0, 16, retraso=4),
             chispas(a, b, 60, 0.9, 0.3, 0.3, 0.03, 28, 0.15), humo('#70707C', '#2A2A30', 10, 0.6, 0.2, 0.9, 2.4, 34, 0.1)]
    return {'': [rayo(a, c, 0.6, 12.0, 8), onda_suelo(a, b, 0.4, 7.0, 16), flash(a, c, 4.0, 1.0, 8, 1.2),
                 chispas(a, b, 40, 0.8, 0.4, 1.0, 0.03, 26),
                 luces(a, c, 'anillo', 30, 0.5, 0.1, 14, radio=1.0, alto=1.0, velocidad=0.5, hacia='afuera'),
                 humo('#8A8A98', '#3A3A44', 14, 2.0, 3.2, 1.2, 3.0, 40, 0.1)],
            'rayo': caida}


def hades():
    a, b, n = '#BFE8FF', '#3A8AD0', '#0A0E18'
    return {'': [onda_suelo(b, n, 3.4, 0.2, 14), flash(b, n, 1.6, 3.0, 12, 1.0, 0.6),
                 humo('#101624', '#04060A', 22, 2.2, 1.0, 1.4, 0.5, 22, 0.16, forma='esfera', hacia='adentro'),
                 fuego(a, b, 'espiral', 34, 0.42, 0.08, 20, radio=1.0, alto=2.2, vueltas=3, duracion=10, velocidad=0.03, hacia='arriba'),
                 polvo(n, '#1A2A48', 'esfera', 40, 1.8, radio=2.0, alto=1.0, velocidad=0.2, hacia='adentro'),
                 mc('fuego_alma', 'anillo', 12, radio=0.6, alto=0.1, velocidad=0.04, hacia='arriba')]}


def odin():
    a, b = '#FFFFFF', '#8FB4E8'
    return {'': [onda_suelo(a, b, 0.4, 9.0, 22), onda_suelo(a, b, 0.4, 9.0, 22, retraso=7), onda_suelo(a, b, 0.4, 9.0, 22, retraso=14),
                 flash(a, b, 1.2, 2.6, 14, 1.7, 0.8), destellos(a, 16, 2.2, 1.6, 0.5, 18, duracion=14),
                 mc('encantar', 'esfera', 50, radio=2.4, alto=1.4, velocidad=0.8, hacia='adentro', duracion=10),
                 luces(a, b, 'anillo', 12, 0.3, 0.06, 26, radio=0.5, alto=1.75, velocidad=0.02, hacia='arriba')]}


def ra():
    a, b, c = '#FFFFFF', '#FFD86A', '#FF8A1E'
    return {'': [flash(a, b, 4.5, 1.2, 10, 1.6), onda_suelo(b, c, 0.4, 5.0, 16), rayo(b, c, 0.5, 5.0, 12),
                 destellos(a, 14, 1.6, 1.6, 0.5, 14)],
            'frente': [capa('luz', 'cono', radio=9.0, abertura=14, color=a, color2=b, tam=0.7, tam2=0.15, vida=14, brillo=1.0, cuantas=70,
                            velocidad=0.25, hacia='dir', duracion=6),
                       capa('fuego_luz', 'cono', radio=8.0, abertura=12, color=b, color2=c, tam=0.5, tam2=0.1, vida=16, cuantas=40,
                            velocidad=0.2, hacia='dir', duracion=6),
                       capa('chispa_luz', 'cono', radio=6.0, abertura=18, color=a, color2=c, tam=0.12, vida=18, gravedad=0.01, friccion=0.95,
                            cuantas=30, velocidad=0.5, hacia='dir')]}


def nivara():
    a, b = '#FFFFFF', '#A8E4FF'
    return {'': [onda_suelo(a, b, 0.4, 6.0, 18), flash(a, b, 2.4, 0.8, 10),
                 mc('nieve', 'esfera', 90, radio=1.0, alto=1.0, velocidad=0.45, duracion=8),
                 chispas(a, b, 30, 0.55, 0.4, 1.0, 0.012, 26, 0.12),
                 humo('#FFFFFF', '#BFE4F4', 16, 1.4, 0.4, 1.0, 3.0, 40, 0.2, brillo=0.7),
                 destellos(a, 20, 3.5, 1.0, 0.45, 18, duracion=12, hacia='azar', vel=0.05),
                 polvo(a, b, 'anillo', 40, 1.6, radio=1.0, alto=0.3, velocidad=0.55)]}


def atenea():
    a, b, c = '#FFF6D8', '#D9B36A', '#8A6A2A'
    domo = [luces(a, b, 'anillo', 26, 0.36, 0.12, 30, radio=r, alto=h, velocidad=0.0, hacia='nada', retraso=k * 2)
            for k, (r, h) in enumerate(((2.6, 0.2), (2.4, 1.0), (1.8, 1.9), (0.9, 2.5)))]
    return {'': [onda_suelo(a, b, 0.4, 5.0, 14), flash(a, b, 3.0, 0.8, 9), onda(a, b, 0.4, 3.4, 12)] + domo
            + [destellos(a, 14, 2.4, 1.2, 0.5, 20, retraso=4, duracion=10),
               polvo(b, c, 'anillo', 36, 1.6, radio=2.6, alto=0.1, velocidad=0.08, hacia='arriba')]}


def ares():
    a, b, c = '#FFD0A0', '#E0483C', '#5A0A0A'
    return {'': [onda_suelo(b, c, 0.4, 7.0, 16), onda(a, b, 0.4, 4.5, 10, 1.5), onda(b, c, 0.4, 5.5, 14, 1.5, retraso=3),
                 flash(a, b, 3.0, 0.8, 8, 1.5), chispas(a, b, 44, 0.8, 0.4, 1.2, 0.03, 22),
                 polvo(b, c, 'anillo', 46, 2.0, radio=1.0, alto=0.2, velocidad=0.6),
                 mc('enojado', 'esfera', 8, radio=1.4, alto=2.0, velocidad=0.02, hacia='arriba'),
                 humo('#5A2018', '#1A0806', 12, 1.0, 0.2, 0.9, 2.6, 32, 0.14)]}


def hermes():
    a, b = '#FFFFFF', '#F2E6A0'
    return {'': [mc('nube', 'anillo', 22, radio=0.5, alto=0.1, velocidad=0.25), onda_suelo(a, b, 0.3, 2.6, 10),
                 chispas(a, b, 20, 0.35, 0.3, 0.6, 0.0, 14)],
            'frente': [capa('luz', 'linea', largo=7.0, color=a, color2=b, tam=0.5, tam2=0.1, vida=14, brillo=1.0, cuantas=28, velocidad=0.02,
                            hacia='dir', duracion=5),
                       capa('destello', 'linea', largo=7.0, color=a, tam=0.4, vida=12, cuantas=10, velocidad=0.0, hacia='nada', duracion=5,
                            dispersion=0.3)],
            'llegada': [mc('nube', 'anillo', 12, radio=0.4, alto=0.1, velocidad=0.12), destellos(b, 8, 0.9, 1.0, 0.4, 12),
                        luces(a, b, 'espiral', 18, 0.3, 0.06, 14, radio=0.6, alto=1.8, vueltas=2, duracion=6)]}


def loki():
    a, b, c = '#E8FFD8', '#6FE07A', '#1F7A3A'
    truco = [flash(a, b, 2.4, 0.5, 8), humo('#3A8A4A', '#12301A', 14, 0.5, 0.8, 0.8, 2.4, 30, 0.12, forma='esfera'),
             destellos(a, 14, 1.2, 1.0, 0.5, 16, hacia='azar', vel=0.06),
             polvo(b, c, 'espiral', 36, 1.5, radio=0.9, alto=2.2, vueltas=2, duracion=6, velocidad=0.05, hacia='afuera'),
             chispas(a, b, 18, 0.4, 0.3, 1.0, 0.02, 18)]
    return {'': truco, 'llegada': truco}


def hela():
    a, b, n = '#D8FFF4', '#8CF0D8', '#0C1A18'
    return {'': [onda_suelo(b, n, 5.5, 0.3, 16), onda_suelo(a, b, 5.5, 0.3, 16, retraso=6),
                 fuego(a, b, 'anillo', 40, 0.45, 0.1, 22, radio=4.6, alto=0.6, velocidad=0.3, hacia='adentro'),
                 luces(a, b, 'esfera', 40, 0.34, 0.08, 20, radio=4.4, alto=1.0, velocidad=0.28, hacia='adentro', duracion=8),
                 humo('#14302C', '#060C0C', 14, 3.6, 0.3, 1.0, 0.4, 24, 0.18, hacia='adentro'),
                 flash(a, b, 0.6, 3.0, 12, 1.0, 0.9, retraso=12),
                 mc('fuego_alma', 'anillo', 14, radio=0.5, alto=0.1, velocidad=0.05, hacia='arriba', retraso=12)]}


def morvek():
    a, b, c = '#FFD6F0', '#E87AB8', '#5A7A3A'
    return {'': [onda_suelo(b, c, 0.4, 5.0, 20),
                 humo('#C86AA0', '#4A6A34', 26, 2.6, 0.9, 1.2, 3.2, 70, 0.05, forma='disco', hacia='azar', brillo=0.6, duracion=10),
                 humo('#7A9A4A', '#2A3A1A', 14, 1.0, 0.4, 1.0, 2.8, 60, 0.12),
                 luces(a, b, 'disco', 50, 0.22, 0.05, 50, radio=3.6, alto=0.4, velocidad=0.03, hacia='arriba', duracion=30, brillo=0.8),
                 polvo(b, c, 'disco', 60, 1.2, radio=3.8, alto=0.6, velocidad=0.04, hacia='azar', duracion=30),
                 mc('minecraft:spore_blossom_air', 'esfera', 40, radio=3.4, alto=1.4, velocidad=0.01, hacia='abajo', duracion=30)]}


def zumbra():
    a, b, n = '#FFF6B0', '#E8B020', '#1A1408'
    nube = [polvo(b, n, 'esfera', 40, 1.0, radio=1.6, alto=1.0, velocidad=0.5, hacia='azar', repetir=4, cada=5),
            polvo(n, b, 'esfera', 40, 0.9, radio=1.6, alto=1.0, velocidad=0.5, hacia='azar', repetir=4, cada=5, retraso=2),
            luces(a, b, 'esfera', 16, 0.2, 0.04, 10, radio=1.4, alto=1.0, velocidad=0.3, hacia='azar', repetir=4, cada=5),
            mc('cera', 'esfera', 20, radio=1.2, alto=1.0, velocidad=2.0, hacia='azar', duracion=20)]
    return {'': [onda_suelo(b, n, 0.3, 2.6, 12), polvo(b, n, 'esfera', 30, 1.0, radio=1.0, alto=1.2, velocidad=0.4, hacia='azar')],
            'frente': [capa('polvo', 'linea', largo=11.0, color=b, color2=n, tam=1.0, cuantas=60, velocidad=0.08, hacia='azar', duracion=8,
                            dispersion=0.35),
                       capa('luz', 'linea', largo=11.0, color=a, color2=b, tam=0.2, tam2=0.04, vida=10, cuantas=24, velocidad=0.05, hacia='azar',
                            duracion=8, dispersion=0.3)],
            'blanco': nube}


def oor():
    a, b, n = '#A8F4FF', '#7A70FF', '#0A0A20'
    return {'': [onda_suelo(b, n, 0.4, 4.0, 18), humo('#1A1A40', '#04040C', 12, 0.8, 0.2, 1.0, 2.6, 40, 0.1),
                 luces(a, b, 'anillo', 14, 0.3, 0.06, 24, radio=0.9, alto=0.2, velocidad=0.04, hacia='arriba')],
            'frente': [capa('polvo', 'linea', largo=12.0, color=n, color2=b, tam=2.2, cuantas=60, velocidad=0.02, hacia='nada', duracion=6,
                            dispersion=0.12),
                       capa('luz', 'linea', largo=12.0, color=a, color2=b, tam=0.3, tam2=0.06, vida=18, cuantas=20, velocidad=0.0, hacia='nada',
                            duracion=6, dispersion=0.18)],
            'blanco': [onda_suelo(a, b, 3.4, 0.3, 14), mc('tinta', 'columna', 40, radio=0.8, alto=2.2, velocidad=0.05, hacia='arriba'),
                       polvo(n, b, 'espiral', 50, 2.0, radio=1.0, alto=2.4, vueltas=3, duracion=10, velocidad=0.0, hacia='nada'),
                       luces(a, b, 'espiral', 24, 0.34, 0.08, 22, radio=1.0, alto=2.4, vueltas=3, duracion=10, velocidad=0.0, hacia='nada'),
                       flash(a, b, 2.0, 0.5, 10, 1.0, 0.9)]}


def resonna():
    a, b = '#FFFFFF', '#9AE8F4'
    return {'': [onda_suelo(a, b, 0.4, 8.0, 16), onda_suelo(a, b, 0.4, 8.0, 18, retraso=5), onda_suelo(b, '#5AA8C8', 0.4, 8.0, 20, retraso=10),
                 onda(a, b, 0.4, 5.0, 10, 1.5), onda(a, b, 0.4, 5.0, 12, 1.5, retraso=4), onda(a, b, 0.4, 5.0, 14, 1.5, retraso=8),
                 flash(a, b, 2.6, 0.6, 8, 1.5),
                 mc('nota', 'anillo', 7, radio=1.6, alto=1.8, velocidad=1.0, hacia='azar'),
                 luces(a, b, 'anillo', 40, 0.3, 0.06, 16, radio=0.8, alto=1.2, velocidad=0.6, hacia='afuera')],
            'frente': [capa('destello', 'cono', radio=7.0, abertura=22, color=a, tam=0.5, vida=12, cuantas=30, velocidad=0.3, hacia='dir',
                            duracion=8),
                       capa('luz', 'cono', radio=7.0, abertura=22, color=a, color2=b, tam=0.4, tam2=0.08, vida=12, cuantas=40, velocidad=0.4,
                            hacia='dir', duracion=8)]}


def aevum():
    a, b, c = '#FFF0C8', '#F08A4B', '#8A4A1E'
    ida = [onda_suelo(b, c, 3.2, 0.3, 14), flash(a, b, 2.4, 0.4, 10),
           luces(a, b, 'espiral', 50, 0.36, 0.06, 16, radio=1.6, alto=2.2, vueltas=4, duracion=8, velocidad=0.12, hacia='adentro'),
           polvo(b, c, 'esfera', 40, 1.4, radio=1.8, alto=1.0, velocidad=0.25, hacia='adentro')]
    vuelta = [onda_suelo(a, b, 0.3, 4.0, 16), onda_suelo(b, c, 0.3, 2.6, 16, retraso=5), flash(a, b, 3.0, 0.8, 10),
              luces(a, b, 'espiral', 50, 0.36, 0.06, 20, radio=1.2, alto=2.4, vueltas=4, duracion=8, velocidad=0.08, hacia='afuera'),
              luces(a, c, 'anillo', 12, 0.5, 0.2, 26, radio=1.4, alto=1.0, velocidad=0.0, hacia='nada'),
              destellos(a, 12, 1.4, 1.0, 0.5, 18), mc('portal', 'esfera', 30, radio=0.5, alto=1.0, velocidad=0.6)]
    return {'': ida, 'llegada': vuelta}


def ferrox():
    a, b, c = '#FFF0C0', '#FF9A3A', '#5A6068'
    return {'': [humo('#8A9098', '#3A3E44', 12, 0.4, 1.2, 0.7, 2.0, 30, 0.1, forma='esfera'), chispas(a, b, 22, 0.5, 0.2, 1.2, 0.04, 18),
                 onda_suelo('#C8D0D8', c, 0.3, 2.4, 10)],
            'frente': [capa('chispa_luz', 'linea', largo=12.0, color=a, color2=b, tam=0.12, vida=14, gravedad=0.03, friccion=0.95, cuantas=40,
                            velocidad=0.12, hacia='azar', duracion=5, dispersion=0.06),
                       capa('polvo', 'linea', largo=12.0, color='#B8C0C8', color2=c, tam=1.0, cuantas=60, velocidad=0.0, hacia='nada', duracion=5,
                            dispersion=0.03)],
            'blanco': [flash(a, b, 2.4, 0.5, 7), chispas(a, b, 40, 0.7, 0.3, 1.0, 0.04, 22), mc('critico', 'esfera', 20, radio=0.6, alto=1.0,
                                                                                                   velocidad=0.5),
                       onda(a, b, 0.3, 2.4, 8)],
            'llegada': [humo('#8A9098', '#3A3E44', 8, 0.4, 0.2, 0.7, 1.8, 26, 0.08), chispas(a, b, 14, 0.4, 0.2, 0.3, 0.04, 16)]}


def mirelle():
    a, b, c = '#FFFFFF', '#D8B4FF', '#9AC8F4'
    return {'': [flash(a, b, 3.6, 0.6, 8), onda(a, b, 0.4, 4.0, 12), onda_suelo(b, c, 0.4, 4.0, 14),
                 destellos(a, 34, 1.6, 1.0, 0.55, 18, hacia='azar', vel=0.12),
                 chispas(a, c, 46, 0.6, 0.4, 1.2, 0.03, 26, 0.14),
                 luces(a, b, 'anillo', 22, 0.36, 0.08, 26, radio=0.7, alto=k_alto(0), velocidad=0.0, hacia='nada'),
                 luces(a, c, 'anillo', 22, 0.36, 0.08, 26, radio=0.7, alto=k_alto(1), velocidad=0.0, hacia='nada', retraso=2),
                 luces(a, b, 'anillo', 22, 0.36, 0.08, 26, radio=0.7, alto=k_alto(2), velocidad=0.0, hacia='nada', retraso=4)]}


def k_alto(k):
    return (0.3, 1.0, 1.7)[k]


def sangrel():
    a, b, c = '#FF9AA8', '#C2143C', '#3A0410'
    tajo = [flash(a, b, 3.0, 0.6, 8), onda(a, b, 0.3, 3.2, 9), chispas(a, b, 44, 0.7, 0.3, 1.0, 0.035, 24),
            polvo(b, c, 'esfera', 50, 1.8, radio=0.6, alto=1.0, velocidad=0.5), onda_suelo(b, c, 0.3, 3.0, 12),
            mc('minecraft:falling_lava', 'esfera', 16, radio=0.8, alto=1.6, velocidad=0.0, hacia='nada')]
    return {'': [onda_suelo(b, c, 3.6, 0.3, 12), polvo(b, c, 'esfera', 60, 1.6, radio=2.4, alto=1.0, velocidad=0.3, hacia='adentro'),
                 luces(a, b, 'esfera', 26, 0.3, 0.06, 14, radio=2.2, alto=1.0, velocidad=0.26, hacia='adentro'),
                 flash(b, c, 0.8, 2.6, 12, 1.0, 0.9, retraso=6), onda_suelo(a, b, 0.3, 4.4, 12, retraso=10),
                 chispas(a, b, 30, 0.6, 0.3, 1.0, 0.035, 22, retraso=10)],
            'blanco': tajo}


def nulo():
    a, b, n = '#F0D8FF', '#C23DFF', '#08040E'
    ida = [onda_suelo(b, n, 3.0, 0.2, 10), flash(b, n, 2.6, 0.2, 9),
           polvo(n, b, 'esfera', 60, 1.8, radio=2.0, alto=1.0, velocidad=0.4, hacia='adentro'),
           luces(a, b, 'esfera', 30, 0.3, 0.05, 10, radio=1.8, alto=1.0, velocidad=0.36, hacia='adentro'),
           mc('portal', 'esfera', 40, radio=1.2, alto=1.0, velocidad=0.8, hacia='adentro')]
    llega = [flash(a, b, 0.4, 3.4, 9), onda_suelo(a, b, 0.2, 3.6, 12), onda(a, b, 0.3, 3.0, 10),
             polvo(b, n, 'esfera', 60, 1.8, radio=0.4, alto=1.0, velocidad=0.5),
             chispas(a, b, 34, 0.6, 0.3, 1.0, 0.01, 22), destellos(a, 10, 1.4, 1.0, 0.45, 16, hacia='azar', vel=0.05),
             humo('#2A0A40', '#060208', 10, 0.5, 0.2, 0.8, 2.2, 30, 0.1)]
    return {'': ida, 'llegada': llega}


def ignar():
    a, b, c = '#FFF0A0', '#FF6A1A', '#8A1A08'
    return {'': [flash(a, b, 4.5, 1.2, 10), onda_suelo(a, b, 0.4, 6.5, 14), onda_suelo(b, c, 0.4, 5.0, 18, retraso=4),
                 fuego(a, b, 'disco', 70, 0.6, 0.12, 24, radio=4.2, alto=0.1, velocidad=0.5, hacia='arriba', duracion=6),
                 chispas(a, b, 60, 1.0, 2.5, 0.2, 0.04, 34, 0.16, forma='disco', hacia='arriba'),
                 mc('lava', 'disco', 30, radio=4.0, alto=0.2, velocidad=0.0, hacia='nada'),
                 rayo(b, c, 0.8, 5.0, 12), humo('#3A2A28', '#0E0A0A', 8, 2.6, 1.4, 0.9, 2.2, 40, 0.1, forma='disco', hacia='arriba', retraso=6, brillo=0.3),
                 polvo(b, c, 'anillo', 46, 2.0, radio=1.2, alto=0.2, velocidad=0.6)]}


# Los dioses que ya tienen su modelo animado (herramientas/poderes.py): el modelo es lo principal, así que aquí no llevan los anillos de
# luz que se abren en el suelo (Axelis: «se repite mucho el mismo ataque de una onda alrededor del personaje»).
CON_MODELO = {'poseidon', 'thor', 'anubis', 'quetzalcoatl', 'lithara', 'zeus', 'hades', 'odin', 'ra', 'nivara', 'atenea', 'ares', 'hermes', 'loki',
              'hela', 'morvek', 'zumbra', 'oor', 'resonna', 'aevum'}

DIOSES = [poseidon, thor, anubis, quetzalcoatl, lithara, zeus, hades, odin, ra, nivara, atenea, ares, hermes, loki, hela, morvek, zumbra, oor,
          resonna, aevum, ferrox, mirelle, sangrel, nulo, ignar]
PARTES = ('', 'frente', 'blanco', 'llegada')

if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    total = 0
    for f in DIOSES:
        partes = f()
        for parte in list(PARTES) + [k for k in partes if k not in PARTES]:
            capas = partes.get(parte, [])
            if f.__name__ in CON_MODELO:
                capas = [c for c in capas if c['particula'] not in ('onda_suelo', 'onda')]
            nombre = f.__name__ + ('_' + parte if parte else '')
            with open(os.path.join(OUT, nombre + '.json'), 'w', encoding='utf-8') as fh:
                json.dump({'capas': capas}, fh, ensure_ascii=False, indent=1)
            total += sum(c.get('cuantas', 1) * c.get('repetir', 1) for c in capas)
    print('efectos listos:', len(DIOSES) * len(PARTES), 'archivos;', total, 'partículas en total')
