#!/usr/bin/env python3
"""Las marcas de los dioses de Divine Pacts: lo que se ve en el cuerpo del jugador y crece con el favor (3 niveles por dios).

    python3 divine_pacts/herramientas/marcas.py

Cada marca es un modelo sobre la plantilla de jugador (prenda tipo "modelo" del Vestuario del Core): los huesos de arriba se llaman
head, body, right_arm, left_arm (siguen a esa parte del jugador) y lo que brilla va en un hueso hijo con glow.
Medidas del jugador (píxeles, y hacia arriba, el frente mira a -z): cabeza y 24..32 (x,z de -4 a 4); cuerpo y 12..24 (x -4..4,
z -2..2); brazo derecho x -8..-4, izquierdo x 4..8 (y 12..24); piernas y 0..12.
Cada nivel incluye lo del anterior. Salen geo/marca/<dios>_<n>.geo.json y textures/marca/<dios>_<n>.png.
"""
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(AQUI, '..', '..', 'axelis_core', 'herramientas'))
from geo import Creature  # noqa: E402

A = os.path.join(AQUI, '..', 'src', 'main', 'resources', 'assets', 'divine_pacts')


def mix(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def liso(c):
    return lambda face, x, y, w, h: c


def bisel(c, k=0.25):
    """Color con orilla clara arriba y oscura abajo."""
    def f(face, x, y, w, h):
        if y == 0 and h > 1:
            return mix(c, (255, 255, 255), k)
        if y == h - 1 and h > 2:
            return mix(c, (0, 0, 0), k)
        return c
    return f


def rayas(a, b, paso=2, vertical=False):
    return lambda face, x, y, w, h: a if ((x if vertical else y) // paso) % 2 == 0 else b


def punta(base, fin):
    """De un color en la base a otro en la punta (hacia arriba)."""
    return lambda face, x, y, w, h: mix(fin, base, y / max(1, h - 1))


def pluma(base, fin, raquis):
    def f(face, x, y, w, h):
        if w >= 3 and x == w // 2:
            return raquis
        return mix(fin, base, y / max(1, h - 1))
    return f


class Marca:
    def __init__(self, dios, nivel):
        self.nombre = f'{dios}_{nivel}'
        self.c = Creature(f'geometry.divine_pacts.{self.nombre}', 256, 256, seed=sum(map(ord, dios)) + nivel)
        self.c.bone('head', [0, 24, 0])
        self.c.bone('body', [0, 24, 0])
        self.c.bone('right_arm', [-5, 22, 0])
        self.c.bone('left_arm', [5, 22, 0])
        self.c.bone('right_leg', [-1.9, 12, 0])
        self.c.bone('left_leg', [1.9, 12, 0])
        self.luces = {}

    def caja(self, hueso, o, s, pintar, rot=None, piv=None, inflar=0):
        self.c.part(hueso, o, s, pintar, inflate=inflar, rotation=rot, pivot=piv)

    def luz(self, padre, o, s, pintar, rot=None, piv=None):
        """Una pieza que brilla (va en un hueso hijo de esa parte)."""
        n = padre + '_luz'
        if n not in self.luces:
            pivote = {'head': [0, 24, 0], 'body': [0, 24, 0], 'right_arm': [-5, 22, 0], 'left_arm': [5, 22, 0],
                      'right_leg': [-1.9, 12, 0], 'left_leg': [1.9, 12, 0]}[padre]
            self.c.bone(n, pivote, padre)
            self.c.glow(n)
            self.luces[n] = True
        self.c.part(n, o, s, pintar, rotation=rot, pivot=piv)

    def par(self, hueso_der, o, s, pintar, rot=None, piv=None, luz=False):
        """Lo mismo en los dos lados (lo que se da es el lado derecho del jugador, x negativa)."""
        izq = hueso_der.replace('right', 'left')
        o2 = [-o[0] - s[0], o[1], o[2]]
        rot2 = None if rot is None else [rot[0], -rot[1], -rot[2]]
        piv2 = None if piv is None else [-piv[0], piv[1], piv[2]]
        if luz:
            self.luz(hueso_der, o, s, pintar, rot, piv)
            self.luz(izq, o2, s, pintar, rot2, piv2)
        else:
            self.caja(hueso_der, o, s, pintar, rot, piv)
            self.caja(izq, o2, s, pintar, rot2, piv2)

    def guardar(self):
        if os.environ.get('MANIQUI'):
            # la estatua: el mismo modelo sobre un cuerpo de piedra (python3 marcas.py estatuas). De ahí salen las imágenes de la
            # ventana del pacto y sirve de vista previa sin abrir el juego.
            p1, p2, p3 = (112, 116, 130), (92, 96, 110), (74, 78, 92)

            def piedra(base):
                def f(face, x, y, w, h):
                    c = mix(base, (0, 0, 0), 0.22 * y / max(1, h - 1))
                    if y == 0:
                        c = mix(c, (255, 255, 255), 0.12)
                    if (x * 5 + y * 3) % 11 == 0:
                        c = mix(c, (0, 0, 0), 0.12)
                    return c
                return f
            self.caja('head', [-4, 24, -4], [8, 8, 8], piedra(p1))
            self.caja('head', [-2.6, 27, -4.05], [1.6, 1, 0.2], liso((44, 46, 58)))
            self.caja('head', [1, 27, -4.05], [1.6, 1, 0.2], liso((44, 46, 58)))
            self.caja('body', [-4, 12, -2], [8, 12, 4], piedra(p2))
            self.caja('right_arm', [-8, 12, -2], [4, 12, 4], piedra(p1))
            self.caja('left_arm', [4, 12, -2], [4, 12, 4], piedra(p1))
            self.caja('right_leg', [-4, 0, -2], [3.9, 12, 4], piedra(p3))
            self.caja('left_leg', [0.1, 0, -2], [3.9, 12, 4], piedra(p3))
            d = os.environ['MANIQUI']
            os.makedirs(os.path.join(d, 'geo'), exist_ok=True)
            os.makedirs(os.path.join(d, 'animations'), exist_ok=True)
            self.c.build(os.path.join(d, 'geo', self.nombre + '.geo.json'), os.path.join(d, self.nombre + '.png'))
            with open(os.path.join(d, 'animations', self.nombre + '.animation.json'), 'w') as fh:
                fh.write('{"format_version":"1.8.0","animations":{"animation.%s.idle":{"loop":true,"animation_length":1,"bones":{}}}}' % self.nombre)
            return
        os.makedirs(os.path.join(A, 'geo', 'marca'), exist_ok=True)
        os.makedirs(os.path.join(A, 'textures', 'marca'), exist_ok=True)
        self.c.build(os.path.join(A, 'geo', 'marca', self.nombre + '.geo.json'), os.path.join(A, 'textures', 'marca', self.nombre + '.png'))


# ============================================================================================== piezas que se repiten
def metal(c, k=0.3):
    """Metal: orilla clara arriba, oscura abajo y un brillo que cruza."""
    def f(face, x, y, w, h):
        col = c
        if y == 0 and h > 1:
            col = mix(c, (255, 255, 255), k)
        elif y == h - 1 and h > 2:
            col = mix(c, (0, 0, 0), k)
        if w > 3 and (x + y) % 7 == 2:
            col = mix(col, (255, 255, 255), 0.18)
        return col
    return f


def tela_p(arriba, abajo, borde=None, franja=None):
    """Tela: de un color arriba a otro abajo, con pliegues, y si se pide una orilla (borde) y una franja al centro."""
    def f(face, x, y, w, h):
        col = mix(arriba, abajo, y / max(1, h - 1))
        if x % 3 == 1 and w > 4:
            col = mix(col, (0, 0, 0), 0.10)
        if borde is not None and (y >= h - 2 or x == 0 or x == w - 1):
            col = borde if y >= h - 1 or x in (0, w - 1) else mix(borde, col, 0.4)
        if franja is not None and w >= 5 and abs(x - (w - 1) / 2) < 1:
            col = franja
        return col
    return f


def escamas(a, b):
    return lambda face, x, y, w, h: a if (x + (y % 2)) % 2 == 0 else b


def punta_arma(m, hueso, x, y, z, ancho, alto, base, medio, fin, rot=None, espejo=False, luz=False):
    """Un pico de dos piezas (base gruesa y punta delgada) que giran juntas: cristales, carámbanos, púas, llamas."""
    piv = [x, y, z]
    o1, s1 = [x - ancho / 2, y, z - ancho / 2], [ancho, alto * 0.6, ancho]
    o2, s2 = [x - ancho * 0.3, y + alto * 0.6, z - ancho * 0.3], [ancho * 0.6, alto * 0.4, ancho * 0.6]
    if espejo:
        m.par(hueso, o1, s1, punta(base, medio), rot=rot, piv=piv, luz=luz)
        m.par(hueso, o2, s2, punta(medio, fin), rot=rot, piv=piv, luz=luz)
    elif luz:
        m.luz(hueso, o1, s1, punta(base, medio), rot, piv)
        m.luz(hueso, o2, s2, punta(medio, fin), rot, piv)
    else:
        m.caja(hueso, o1, s1, punta(base, medio), rot=rot, piv=piv)
        m.caja(hueso, o2, s2, punta(medio, fin), rot=rot, piv=piv)


def capa(m, arriba, abajo, largo=20, borde=None, tiras=None):
    """Capa que cuelga de los hombros y se mueve sola (hueso tela_atras). {@code tiras}: largos distintos para una capa rota."""
    m.c.bone('tela_atras', [0, 24, 2.2], 'body')
    if tiras:
        ancho = 8.4 / len(tiras)
        for i, l in enumerate(tiras):
            m.caja('tela_atras', [-4.2 + i * ancho, 24 - l, 2.15], [ancho, l, 0.5], tela_p(arriba, abajo, borde))
    else:
        m.caja('tela_atras', [-4.2, 24 - largo, 2.15], [8.4, largo, 0.5], tela_p(arriba, abajo, borde))


def faldellin(m, arriba, abajo, borde, franja, largo=7):
    """Faldellín que cuelga del cinto por delante y se mueve al caminar (hueso tela_frente)."""
    m.c.bone('tela_frente', [0, 12.5, -2.2], 'body')
    m.caja('tela_frente', [-2.5, 12.5 - largo, -2.6], [5, largo, 0.5], tela_p(arriba, abajo, borde, franja))


def ala_hombro(m, colores, largos=(6.5, 5.4, 4.3), angulos=(26, 6, -14), y=22.6, z=1.4):
    """Ala de plumas en capas que sale del hombro hacia afuera (las dos, en espejo)."""
    for i, (largo, ang) in enumerate(zip(largos, angulos)):
        base, fin = colores[i % len(colores)]
        m.par('right_arm', [-8 - largo, y - i * 0.3, z + i * 0.35], [largo, 2.0, 0.4],
              lambda face, x, yy, w, h, a=base, b=fin: mix(b, a, min(1.0, (x if face != 'back' else w - 1 - x) / max(1, w - 1) * 1.4)),
              rot=[0, 0, ang], piv=[-8, y + 0.8, z])


# ============================================================================================== Poseidón
def poseidon(n):
    m = Marca('poseidon', n)
    piel, osc, claro, aleta, coral, coral2, perla = (46, 150, 170), (22, 92, 116), (120, 226, 230), (70, 196, 214), (226, 110, 96), (255, 196, 170), (244, 236, 226)
    # 1: branquias en el cuello y aletas de tres radios donde irían las orejas
    for z in (-1.7, -0.3, 1.1):
        m.par('head', [-4.22, 24.3, z], [0.3, 2.3, 0.7], punta(osc, (12, 60, 80)))
    for i, (alto, ang) in enumerate(((3.4, 34), (2.8, 12), (2.0, -10))):
        m.par('head', [-5.9, 27.6, 0.3], [2.0, 0.6, 0.4], punta(piel, claro), rot=[0, 20, ang], piv=[-4.1, 27.9, 0.5])
    m.par('head', [-5.2, 26.6, 0.35], [1.3, 2.2, 0.25], liso(aleta), rot=[0, 20, 0], piv=[-4.1, 27.9, 0.5])
    if n >= 2:
        # 2: hombreras de escamas en dos capas, aletas en los antebrazos, collar de perlas y cinto de escamas
        m.par('right_arm', [-8.35, 21.4, -2.35], [4.7, 2.9, 4.7], escamas(piel, osc))
        m.par('right_arm', [-8.7, 22.6, -2.6], [3.2, 1.9, 5.2], escamas(aleta, piel))
        for i, (largo, y) in enumerate(((2.6, 17.4), (2.0, 15.4), (1.4, 13.4))):
            m.par('right_arm', [-8 - largo, y, -0.2], [largo, 1.6, 0.4], punta(osc, aleta), rot=[0, 0, 12], piv=[-8, y + 0.8, 0])
        for x in (-3, -1.5, 0, 1.5, 3):
            m.caja('body', [x - 0.45, 22.1 - abs(x) * 0.25, -2.55], [0.9, 0.9, 0.5], bisel(perla, 0.15))
        m.caja('body', [-4.3, 12, -2.3], [8.6, 1.6, 4.6], escamas(osc, piel))
    if n >= 3:
        # 3: aleta dorsal escalonada, corona de coral con ramas y el tridente a la espalda, con las puntas encendidas
        for i, (alto, zz) in enumerate(((10, 2.0), (7, 3.2), (4, 4.4))):
            m.caja('body', [-0.25, 13.5 + i * 1.4, zz], [0.5, alto, 1.3], punta(osc, aleta))
        m.caja('head', [-4.25, 31.3, -4.25], [8.5, 0.9, 8.5], bisel(coral))
        for x, alto in ((-3.4, 2.4), (-1.7, 3.4), (0, 4.6), (1.7, 3.4), (3.4, 2.4)):
            m.caja('head', [x - 0.45, 32.1, -3.9], [0.9, alto, 0.9], punta(coral, coral2))
            if alto > 3:
                m.caja('head', [x + 0.3, 32.1 + alto * 0.45, -3.8], [1.2, 0.6, 0.6], liso(coral2), rot=[0, 0, 30], piv=[x + 0.3, 32.3 + alto * 0.45, -3.5])
        piv = [0, 18, 3.4]
        m.caja('body', [-0.4, 8, 3.0], [0.8, 20, 0.8], metal((196, 164, 84)), rot=[0, 0, 24], piv=piv)
        m.caja('body', [-2.6, 27.6, 3.0], [5.2, 0.9, 0.8], metal((196, 164, 84)), rot=[0, 0, 24], piv=piv)
        for x in (-2.6, -0.4, 1.8):
            m.luz('body', [x, 28.5, 3.0], [0.8, 3.4 if x == -0.4 else 2.6, 0.8], punta(aleta, (220, 255, 255)), rot=[0, 0, 24], piv=piv)
        m.luz('body', [-0.5, 19.6, -2.55], [1.0, 1.0, 0.3], liso(claro))
    m.guardar()


# ============================================================================================== Thor
def thor(n):
    m = Marca('thor', n)
    cuero, cuero2, acero, oro, rojo, chispa = (104, 66, 40), (72, 44, 28), (168, 176, 188), (236, 196, 84), (176, 34, 38), (255, 244, 170)
    # 1: brazales de cuero con remaches de acero, cinturón ancho con hebilla y dos correas
    m.par('right_arm', [-8.3, 12.4, -2.3], [4.6, 4.2, 4.6], bisel(cuero))
    m.par('right_arm', [-8.45, 15.4, -2.45], [4.9, 0.7, 4.9], metal(acero))
    m.par('right_arm', [-8.45, 12.6, -2.45], [4.9, 0.7, 4.9], metal(acero))
    m.caja('body', [-4.3, 12, -2.3], [8.6, 2.0, 4.6], bisel(cuero))
    m.caja('body', [-1.3, 11.7, -2.65], [2.6, 2.6, 0.5], metal(oro))
    m.caja('body', [-3.4, 9.2, -2.45], [0.9, 3.0, 0.3], liso(cuero2))
    m.caja('body', [2.5, 9.8, -2.45], [0.9, 2.4, 0.3], liso(cuero2))
    if n >= 2:
        # 2: casco de acero con protector de nariz, alas de tres plumas y capa roja que se mueve
        m.caja('head', [-4.35, 30.4, -4.35], [8.7, 2.1, 8.7], metal(acero))
        m.caja('head', [-4.45, 30.0, -4.45], [8.9, 0.7, 8.9], metal(oro))
        m.caja('head', [-0.5, 27.8, -4.45], [1.0, 2.6, 0.5], metal(acero))
        for i, (alto, ang) in enumerate(((5.6, -8), (4.4, -26), (3.2, -44))):
            m.par('head', [-5.3, 30.6, -0.9 + i * 0.1], [0.5, alto + 0.6, 2.0], punta((206, 212, 222), (255, 255, 255)), rot=[ang - 14, 0, 16],
                  piv=[-5, 31, 0])
        capa(m, rojo, (118, 18, 26), largo=20, borde=oro)
        m.par('body', [-4.9, 22.3, 1.0], [1.9, 1.9, 1.9], metal(oro))
    if n >= 3:
        # 3: hombreras en capas, Mjölnir a la espalda con su runa encendida y chispas en los brazales
        m.par('right_arm', [-8.8, 21.6, -2.8], [5.4, 3.0, 5.6], metal(acero))
        m.par('right_arm', [-9.3, 22.8, -2.4], [2.4, 2.2, 4.8], metal((130, 138, 150)))
        m.par('right_arm', [-8.9, 21.2, -2.9], [5.6, 0.6, 5.8], metal(oro))
        piv = [0, 17, 3.6]
        m.caja('body', [-0.55, 10.5, 3.0], [1.1, 9.5, 1.1], rayas(cuero, cuero2, 1), rot=[0, 0, -18], piv=piv)
        m.caja('body', [-3.0, 19.5, 2.7], [6.0, 3.8, 2.6], metal((122, 128, 142)), rot=[0, 0, -18], piv=piv)
        m.caja('body', [-3.2, 19.3, 2.5], [0.9, 4.2, 3.0], metal(acero), rot=[0, 0, -18], piv=piv)
        m.caja('body', [2.3, 19.3, 2.5], [0.9, 4.2, 3.0], metal(acero), rot=[0, 0, -18], piv=piv)
        m.luz('body', [-0.6, 20.4, 5.25], [1.2, 2.0, 0.2], liso(chispa), rot=[0, 0, -18], piv=piv)
        m.luz('body', [-0.6, 12.5, -2.75], [1.2, 1.0, 0.2], liso(chispa))
        m.par('right_arm', [-8.5, 13.6, -0.6], [0.25, 1.4, 1.2], liso(chispa), luz=True)
        m.luz('head', [-0.5, 31.0, -4.55], [1.0, 1.0, 0.3], liso(chispa))
    m.guardar()


# ============================================================================================== Anubis
def anubis(n):
    m = Marca('anubis', n)
    oro, azul, turq, negro, gris, lino, luz = (232, 186, 70), (38, 92, 170), (64, 190, 180), (26, 24, 30), (60, 56, 66), (236, 228, 204), (120, 236, 220)
    # 1: collar ancho de dos vueltas (oro, lapislázuli y turquesa)
    m.caja('body', [-4.5, 21.6, -2.55], [9, 2.5, 5.1], rayas(oro, azul, 1))
    m.caja('body', [-3.6, 20.2, -2.6], [7.2, 1.5, 0.5], rayas(turq, oro, 1, True))
    m.caja('body', [-2.2, 19.0, -2.55], [4.4, 1.3, 0.4], rayas(oro, azul, 1, True))
    if n >= 2:
        # 2: orejas de chacal, brazaletes y el faldellín de lino con su franja
        m.par('head', [-3.7, 32, -0.5], [2.0, 5.4, 1.1], punta(negro, gris), rot=[0, 0, -7], piv=[-2.7, 32, 0])
        m.par('head', [-3.3, 32.5, -0.65], [1.2, 3.8, 0.3], punta((150, 110, 40), oro), rot=[0, 0, -7], piv=[-2.7, 32, 0])
        m.par('right_arm', [-8.3, 19.6, -2.3], [4.6, 1.5, 4.6], metal(oro))
        m.par('right_arm', [-8.3, 12.8, -2.3], [4.6, 1.4, 4.6], rayas(oro, azul, 1, True))
        m.caja('body', [-4.3, 12, -2.3], [8.6, 1.5, 4.6], metal(oro))
        faldellin(m, lino, (206, 196, 168), oro, azul)
    if n >= 3:
        # 3: la máscara del chacal (capucha, hocico largo y ojos encendidos), caídas de rayas, cola y el anj que brilla
        m.caja('head', [-4.3, 27.2, -4.3], [8.6, 5.1, 8.6], bisel(negro, 0.12))
        m.caja('head', [-1.6, 24.4, -6.4], [3.2, 2.9, 2.4], bisel(negro, 0.12))
        m.caja('head', [-1.2, 24.6, -8.2], [2.4, 2.2, 1.9], bisel(negro, 0.12))
        m.caja('head', [-0.6, 26.2, -8.4], [1.2, 0.7, 0.5], liso(gris))
        m.caja('head', [-4.4, 31.3, -4.4], [8.8, 0.7, 8.8], metal(oro))
        m.par('head', [-3.3, 28.6, -4.45], [2.2, 0.7, 0.3], liso(luz), luz=True)
        m.par('head', [-4.5, 23.4, -1.2], [0.6, 5.0, 5.4], rayas(oro, azul, 1))
        m.caja('body', [-0.5, 8, 2.0], [1.0, 5.5, 1.0], punta(gris, negro), rot=[35, 0, 0], piv=[0, 13, 2.2])
        for o, s in (([-0.3, 13.8, -2.7], [0.6, 3.2, 0.3]), ([-1.4, 16.2, -2.7], [2.8, 0.6, 0.3]), ([-1.0, 17.2, -2.7], [0.5, 1.9, 0.3]),
                     ([0.5, 17.2, -2.7], [0.5, 1.9, 0.3]), ([-1.0, 18.7, -2.7], [2.0, 0.5, 0.3])):
            m.luz('body', o, s, liso(luz))
    m.guardar()


# ============================================================================================== Quetzalcóatl
def quetzalcoatl(n):
    m = Marca('quetzalcoatl', n)
    verde, jade, rojo, oro, osc, turq = (40, 170, 96), (88, 214, 170), (214, 60, 52), (236, 196, 84), (22, 96, 64), (64, 200, 214)
    # 1: banda de oro con una piedra de jade, tres plumas y orejeras de jade
    m.caja('head', [-4.3, 29, -4.3], [8.6, 1.4, 8.6], metal(oro))
    m.caja('head', [-0.8, 28.9, -4.5], [1.6, 1.6, 0.4], bisel(jade))
    for x, alto, col in ((-2, 3.8, verde), (0, 5.4, turq), (2, 3.8, verde)):
        m.caja('head', [x - 0.7, 30.4, -4.5], [1.4, alto, 0.4], pluma(col, rojo, osc), rot=[8, 0, -x * 5], piv=[x, 30.4, -4.3])
    m.par('head', [-4.6, 24.4, -0.7], [0.7, 1.8, 1.4], bisel(jade))
    m.par('head', [-4.7, 23.2, -0.3], [0.5, 1.2, 0.6], liso(oro))
    if n >= 2:
        # 2: las alas de pluma en los brazos (tres capas), pectoral de jade y ajorcas de pluma en las piernas
        for i, (y, largo) in enumerate(((19.6, 5.0), (16.6, 6.2), (13.6, 7.4))):
            m.par('right_arm', [-8 - largo, y, -0.3 + i * 0.3], [largo, 2.4, 0.4],
                  lambda face, x, yy, w, h, k=i: mix(rojo, (verde, turq, verde)[k], min(1.0, (x if face != 'back' else w - 1 - x) / max(1, w - 1) * 1.5)),
                  rot=[0, 0, 18], piv=[-8, y + 1, 0])
        m.caja('body', [-3.2, 18.8, -2.55], [6.4, 3.6, 0.5], rayas(jade, oro, 1, True))
        m.caja('body', [-1, 17.6, -2.55], [2, 1.2, 0.4], bisel(jade))
        m.par('right_leg', [-4.3, 2.2, -2.3], [4.5, 1.4, 4.6], metal(oro))
        m.par('right_leg', [-4.4, 0.6, -2.4], [4.7, 1.7, 0.4], pluma(verde, rojo, osc))
    if n >= 3:
        # 3: el gran penacho, la cabeza de la serpiente sobre la frente y la cola de plumas que se mueve
        for k, ang in enumerate((-60, -40, -20, 0, 20, 40, 60)):
            alto = 10.5 - abs(k - 3) * 1.1
            m.caja('head', [-1.1, 30, 4.1], [2.2, alto, 0.4], pluma((verde, turq)[k % 2], rojo, osc), rot=[-12, 0, ang], piv=[0, 29.5, 4.3])
        m.caja('head', [-3.2, 27.4, 4], [6.4, 3.2, 0.7], metal(oro))
        m.caja('head', [-1.6, 30.3, -6.6], [3.2, 1.9, 2.6], escamas(verde, osc))
        m.caja('head', [-1.2, 29.7, -6.2], [2.4, 0.7, 2.0], liso(rojo))
        m.par('head', [-1.5, 31.4, -6.0], [0.7, 0.7, 0.7], liso((255, 220, 90)), luz=True)
        m.par('head', [-1.0, 29.0, -6.5], [0.4, 0.8, 0.4], liso((246, 240, 226)))
        m.c.bone('tela_atras', [0, 13, 2.2], 'body')
        for k, (x, largo) in enumerate(((-2.4, 9), (-0.9, 12), (0.9, 12), (2.4, 9))):
            m.caja('tela_atras', [x - 0.9, 13 - largo, 2.2 + (k % 2) * 0.3], [1.8, largo, 0.4], pluma((turq, verde)[k % 2], rojo, osc))
        m.luz('body', [-0.8, 19.8, -2.65], [1.6, 1.6, 0.3], liso((190, 255, 220)))
    m.guardar()


# ============================================================================================== Lithara
def lithara(n):
    m = Marca('lithara', n)
    cri, claro, osc, roca, roca2, luz = (150, 110, 236), (224, 204, 255), (86, 56, 170), (92, 88, 104), (64, 60, 76), (236, 214, 255)

    def cristal(hueso, x, y, z, ancho, alto, rot, espejo=True, brilla=False):
        punta_arma(m, hueso, x, y, z, ancho, alto, osc, cri, claro if not brilla else luz, rot, espejo, brilla)

    # 1: vetas de cristal en los brazos, un cristal chico en el hombro derecho y otro en el antebrazo izquierdo
    m.par('right_arm', [-8.15, 14, -1], [0.3, 6, 0.6], liso(cri))
    m.par('right_arm', [-8.15, 17, 0.5], [0.3, 4, 0.6], liso(osc))
    m.par('right_arm', [-7, 12.05, -2.15], [1.6, 3, 0.3], liso(osc))
    cristal('right_arm', -6.6, 23.6, 0, 1.5, 3.2, [0, 0, 18], espejo=False)
    cristal('left_arm', 8.0, 15, 0, 1.1, 2.4, [0, 0, -70], espejo=False)
    if n >= 2:
        # 2: hombreras de roca con racimos de amatista, nudillos de cristal y un racimo en la espalda
        m.par('right_arm', [-8.4, 21.8, -2.4], [4.8, 2.6, 4.8], bisel(roca))
        m.par('right_arm', [-8.7, 22.6, -1.6], [1.6, 2.0, 3.2], bisel(roca2))
        cristal('right_arm', -7.6, 24, -0.8, 1.7, 4.6, [8, 0, 28])
        cristal('right_arm', -5.6, 24, 1.0, 1.3, 3.0, [-14, 0, 6])
        cristal('right_arm', -6.6, 24, -1.6, 1.0, 2.2, [24, 0, 12])
        for z in (-1.3, 0.3):
            m.par('right_arm', [-8.5, 12.2, z], [0.6, 1.2, 1.0], punta(osc, claro))
        cristal('body', -1.9, 19, 2.4, 1.5, 4.4, [-50, 0, 14])
        cristal('body', 0, 21, 2.4, 1.8, 5.6, [-42, 0, 0], espejo=False)
        cristal('body', -1.0, 15.5, 2.4, 1.1, 2.8, [-60, 0, 20])
    if n >= 3:
        # 3: corona de cristales sobre roca, el núcleo encendido con sus rayos y dos esquirlas que flotan junto a la cabeza
        m.caja('head', [-4.3, 30.4, -4.3], [8.6, 1.3, 8.6], bisel(roca))
        for x, alto, rz in ((-3.3, 3.2, 22), (-1.7, 4.8, 10), (0, 6.2, 0), (1.7, 4.8, -10), (3.3, 3.2, -22)):
            cristal('head', x, 31.6, -2.6, 1.4, alto, [-8, 0, rz], espejo=False)
        for x, alto, rz in ((-2.6, 3.0, 16), (2.6, 3.0, -16)):
            cristal('head', x, 31.6, 2.4, 1.2, alto, [10, 0, rz], espejo=False)
        m.caja('body', [-2.1, 16.4, -2.8], [4.2, 4.2, 0.7], bisel(roca))
        m.luz('body', [-1.2, 17.3, -3.05], [2.4, 2.4, 0.5], punta(cri, luz))
        for ang in (45, 135, 225, 315):
            m.luz('body', [-0.25, 20.2, -2.95], [0.5, 1.5, 0.3], liso(luz), rot=[0, 0, ang], piv=[0, 18.5, -2.8])
        cristal('head', -6.6, 29, 1.0, 1.0, 2.8, [0, 0, 14], espejo=True, brilla=True)
        m.par('right_arm', [-8.25, 14, -1], [0.3, 6, 0.6], liso(luz), luz=True)
    m.guardar()


# ============================================================================================== Zeus
def zeus(n):
    m = Marca('zeus', n)
    oro, blanco, sombra, nube, nube2, rayo, hoja = (236, 196, 84), (240, 240, 234), (200, 202, 208), (214, 222, 236), (170, 180, 200), (255, 250, 190), (196, 160, 60)
    # 1: corona de laurel de oro, con las hojas hacia atrás a cada lado
    m.caja('head', [-4.3, 29.3, -4.3], [8.6, 0.9, 8.6], metal(oro))
    for i, z in enumerate((-3.2, -1.2, 0.8, 2.8)):
        m.par('head', [-4.9, 29.8, z], [0.5, 1.9, 1.5], punta(hoja, oro), rot=[-28, 0, 0], piv=[-4.6, 29.8, z + 0.7])
    m.caja('head', [-0.6, 29.0, -4.5], [1.2, 1.4, 0.4], metal(oro))
    if n >= 2:
        # 2: la toga: paños blancos que caen en diagonal del hombro izquierdo a la cadera (delante y detrás), broche y brazaletes
        for z in (-2.5, 2.05):
            m.caja('body', [0.2, 19.2, z], [4.1, 4.9, 0.45], tela_p(blanco, sombra))
            m.caja('body', [-2.0, 16.2, z], [6.3, 3.0, 0.45], tela_p(blanco, sombra))
            m.caja('body', [-4.25, 13.2, z], [8.5, 3.0, 0.45], tela_p(sombra, blanco, oro))
        m.caja('body', [4.0, 13.2, -2.5], [0.45, 10.9, 5.0], tela_p(blanco, sombra))
        m.caja('left_arm', [3.8, 21.8, -2.4], [4.5, 2.5, 4.8], tela_p(blanco, sombra))
        m.caja('body', [2.4, 21.6, -2.9], [1.9, 1.9, 0.6], metal(oro))
        m.par('right_arm', [-8.3, 13, -2.3], [4.6, 1.6, 4.6], metal(oro))
        m.caja('body', [-4.3, 12, -2.3], [8.6, 1.3, 4.6], metal(oro))
        faldellin(m, blanco, sombra, oro, None, largo=6)
    if n >= 3:
        # 3: nubes de tormenta en los hombros, rayos en zigzag en los brazos, ojos encendidos y el rayo de Zeus a la espalda
        for o, s, col in (([-9.6, 22.2, -3.2], [6.2, 2.6, 6.4], nube), ([-8.6, 24.2, -2.2], [4.2, 1.8, 4.4], nube),
                          ([-10.2, 21.4, -1.6], [2.2, 2.0, 3.4], nube2)):
            m.par('right_arm', o, s, bisel(col, 0.15))
        for (y, ang) in ((18.2, 24), (15.4, -24), (12.6, 24)):
            m.par('right_arm', [-9.0, y, -0.3], [0.6, 3.4, 0.6], liso(rayo), rot=[0, 0, ang], piv=[-8.7, y + 1.7, 0], luz=True)
        m.par('head', [-3.3, 27, -4.12], [2.2, 1.0, 0.2], liso((255, 255, 255)), luz=True)
        piv = [0, 18, 3.2]
        for (y, dx) in ((24.5, 1.6), (20.5, -1.6), (16.5, 1.6), (12.5, -1.6)):
            m.luz('body', [-0.6 + dx * 0.5, y, 2.7], [1.2, 4.6, 0.9], punta(oro, rayo), rot=[0, 0, 22 * (1 if dx > 0 else -1) + 20], piv=[dx * 0.5, y + 2.3, 3.1])
    m.guardar()


# ============================================================================================== Hades
def hades(n):
    m = Marca('hades', n)
    negro, gris, hueso, llama, llama2, morado = (30, 28, 38), (70, 66, 82), (214, 206, 184), (90, 200, 255), (210, 244, 255), (52, 44, 70)
    # 1: grilletes de hierro negro con dos eslabones colgando
    m.par('right_arm', [-8.35, 12.6, -2.35], [4.7, 1.9, 4.7], metal(gris, 0.2))
    m.par('right_arm', [-8.7, 10.8, -0.6], [0.6, 1.9, 1.2], liso(negro))
    m.par('right_arm', [-8.5, 9.4, -0.3], [0.6, 1.7, 0.6], liso(gris))
    if n >= 2:
        # 2: corona de puntas negras, manto oscuro hecho jirones que se mueve y hombreras
        m.caja('head', [-4.3, 30.4, -4.3], [8.6, 1.4, 8.6], metal(negro, 0.2))
        for x in (-3.6, -1.8, 0, 1.8, 3.6):
            punta_arma(m, 'head', x, 31.8, -3.7, 1.0, 2.6 + (1.6 if x == 0 else 0), negro, gris, (120, 114, 136))
        for x in (-3.2, 3.2):
            punta_arma(m, 'head', x, 31.8, 3.2, 0.9, 2.0, negro, gris, (120, 114, 136))
        capa(m, (20, 18, 28), morado, tiras=(19, 21.5, 18, 22, 20, 17.5))
        m.par('body', [-4.9, 21.8, -2.6], [2.2, 2.6, 5.2], metal(negro, 0.2))
    if n >= 3:
        # 3: llamas azules en los hombros, la gema de la corona, la calavera del cinto y el bidente a la espalda
        for dx, alto, z in ((-7.6, 3.6, -0.9), (-6.1, 5.4, 0.1), (-4.9, 3.2, 0.9), (-6.6, 2.6, 1.4)):
            punta_arma(m, 'right_arm', dx, 24, z, 1.2, alto, (40, 120, 220), llama, llama2, espejo=True, luz=True)
        m.luz('head', [-0.6, 30.5, -4.5], [1.2, 1.2, 0.3], liso(llama))
        m.caja('body', [-4.3, 12, -2.3], [8.6, 1.6, 4.6], metal(negro, 0.2))
        m.caja('body', [-1.4, 11.2, -2.9], [2.8, 2.8, 0.8], bisel(hueso))
        m.caja('body', [-0.9, 10.6, -2.85], [1.8, 0.8, 0.7], liso((180, 172, 150)))
        m.luz('body', [-1.0, 12.5, -3.0], [0.7, 0.7, 0.2], liso(llama))
        m.luz('body', [0.3, 12.5, -3.0], [0.7, 0.7, 0.2], liso(llama))
        piv = [0, 18, 3.4]
        m.caja('body', [-0.4, 6, 3.0], [0.8, 19, 0.8], metal(gris, 0.2), rot=[0, 0, -22], piv=piv)
        m.caja('body', [-1.9, 24.6, 3.0], [3.8, 0.8, 0.8], metal(gris, 0.2), rot=[0, 0, -22], piv=piv)
        for x in (-1.9, 1.1):
            m.luz('body', [x, 25.4, 3.0], [0.8, 3.6, 0.8], punta(llama, llama2), rot=[0, 0, -22], piv=piv)
    m.guardar()


# ============================================================================================== Odín
def odin(n):
    m = Marca('odin', n)
    cuero, gris, gris2, azul, azul2, negro, runa, piel_ = (60, 44, 34), (196, 200, 208), (150, 154, 162), (44, 62, 108), (24, 34, 66), (26, 26, 34), (150, 220, 255), (206, 196, 180)
    # 1: el parche del ojo que entregó, con su correa
    m.caja('head', [-3.5, 26.3, -4.25], [2.7, 2.4, 0.3], bisel(cuero))
    m.caja('head', [-4.2, 28.4, -4.2], [8.4, 0.5, 8.4], liso(cuero))
    if n >= 2:
        # 2: sombrero de ala ancha con la punta caída y barba gris en tres capas
        m.caja('head', [-7.2, 31.2, -7.2], [14.4, 0.9, 14.4], bisel(azul, 0.12))
        m.caja('head', [-4.3, 32, -4.3], [8.6, 3.0, 8.6], bisel(azul, 0.12))
        m.caja('head', [-4.4, 32, -4.4], [8.8, 0.8, 8.8], liso(cuero))
        m.caja('head', [-2.8, 34.8, -2.6], [5.6, 2.0, 5.6], bisel(azul, 0.12))
        m.caja('head', [-1.4, 36.4, -0.6], [2.8, 2.0, 2.8], liso(azul2), rot=[-30, 0, 0], piv=[0, 36.4, 0])
        m.caja('head', [-3.6, 22.4, -4.6], [7.2, 2.6, 1.2], punta(gris2, gris))
        m.caja('head', [-2.6, 20.4, -4.5], [5.2, 2.2, 1.0], punta(gris2, gris))
        m.caja('head', [-1.4, 18.4, -4.4], [2.8, 2.2, 0.8], punta(gris2, gris))
    if n >= 3:
        # 3: Hugin y Munin en los hombros, manto con cuello de piel, la lanza Gungnir a la espalda y la runa del ojo encendida
        for lado in (-1, 1):
            hueso = 'right_arm' if lado < 0 else 'left_arm'
            x = -7.5 if lado < 0 else 4.7
            m.caja(hueso, [x, 24, -1.8], [2.8, 2.8, 3.8], bisel(negro, 0.2))
            m.caja(hueso, [x + 0.5, 26.4, -2.9], [1.8, 1.9, 2.2], bisel(negro, 0.2))
            m.caja(hueso, [x + 1.0, 26.8, -4.0], [0.8, 0.7, 1.2], liso((220, 180, 70)))
            m.caja(hueso, [x + 0.5, 24.6, 1.8], [1.8, 0.8, 3.0], liso(negro), rot=[-22, 0, 0], piv=[x + 1.4, 25, 2])
            m.caja(hueso, [x - 0.3 if lado < 0 else x + 2.7, 24.6, -1.2], [0.4, 2.0, 3.2], liso((44, 44, 58)))
            m.luz(hueso, [x + (0.4 if lado < 0 else 2.0), 27.4, -3.0], [0.4, 0.4, 0.3], liso((255, 90, 80)))
        capa(m, azul2, azul, largo=21, borde=(150, 160, 190))
        m.caja('body', [-4.8, 21.6, 1.2], [9.6, 2.6, 2.0], bisel(piel_, 0.2))
        m.par('body', [-4.9, 21.6, -2.6], [1.6, 2.6, 3.8], bisel(piel_, 0.2))
        piv = [0, 18, 3.6]
        m.caja('body', [-0.4, 4, 3.2], [0.8, 26, 0.8], rayas((120, 84, 50), (92, 62, 38), 3), rot=[0, 0, 20], piv=piv)
        m.caja('body', [-0.9, 30, 3.1], [1.8, 2.2, 1.0], metal(gris), rot=[0, 0, 20], piv=piv)
        m.caja('body', [-0.5, 32.2, 3.2], [1.0, 2.4, 0.8], metal(gris), rot=[0, 0, 20], piv=piv)
        m.luz('body', [-0.3, 30.4, 4.15], [0.6, 1.4, 0.2], liso(runa), rot=[0, 0, 20], piv=piv)
        m.luz('head', [-2.6, 26.9, -4.45], [0.9, 1.3, 0.2], liso(runa))
    m.guardar()


# ============================================================================================== Ra
def ra(n):
    m = Marca('ra', n)
    oro, azul, rojo, sol, sol2, lino = (236, 190, 70), (34, 84, 170), (206, 70, 40), (255, 206, 80), (255, 246, 190), (238, 230, 206)
    # 1: el ojo de Ra pintado (línea y lágrima) y brazales de oro con una piedra roja
    m.par('head', [-4.25, 26.3, -4.2], [1.3, 0.5, 0.3], liso(azul))
    m.par('head', [-4.25, 24.9, -4.2], [0.5, 1.5, 0.3], liso(azul))
    m.par('head', [-3.4, 25.4, -4.2], [0.5, 0.9, 0.3], liso(azul))
    m.par('right_arm', [-8.3, 18.4, -2.3], [4.6, 2.2, 4.6], metal(oro))
    m.par('right_arm', [-8.5, 18.9, -0.6], [0.4, 1.2, 1.2], bisel(rojo))
    if n >= 2:
        # 2: el nemes de rayas con sus caídas, el collar ancho y el faldellín de lino
        m.caja('head', [-4.4, 28.4, -4.4], [8.8, 4.0, 8.8], rayas(oro, azul, 1, True))
        m.caja('head', [-4.5, 28.2, -4.5], [9.0, 0.8, 9.0], metal(oro))
        m.par('head', [-5.2, 21.8, -2.6], [1.6, 7.0, 4.8], rayas(oro, azul, 1))
        m.caja('head', [-4.2, 22.5, 3.6], [8.4, 6.0, 0.9], rayas(oro, azul, 1))
        m.caja('body', [-4.5, 21.2, -2.55], [9.0, 3.0, 5.1], rayas(oro, rojo, 1, True))
        m.caja('body', [-3.2, 19.8, -2.6], [6.4, 1.5, 0.5], rayas(azul, oro, 1, True))
        m.caja('body', [-4.3, 12, -2.3], [8.6, 1.4, 4.6], metal(oro))
        faldellin(m, lino, (208, 198, 170), oro, rojo)
    if n >= 3:
        # 3: el disco solar entre cuernos con la cobra al frente, alas de halcón en los hombros y el escarabajo del pecho
        m.caja('head', [-2.8, 33.6, -0.5], [5.6, 5.6, 1.0], metal(sol, 0.35))
        m.caja('head', [-2.0, 34.4, -0.7], [4.0, 4.0, 1.4], metal((255, 226, 120), 0.3))
        m.luz('head', [-1.0, 35.4, -0.85], [2.0, 2.0, 1.7], liso(sol2))
        m.caja('head', [-3.6, 32.4, -0.6], [1.1, 4.4, 1.2], metal(oro), rot=[0, 0, 26], piv=[-3.0, 32.4, 0])
        m.caja('head', [2.5, 32.4, -0.6], [1.1, 4.4, 1.2], metal(oro), rot=[0, 0, -26], piv=[3.0, 32.4, 0])
        m.caja('head', [-0.6, 31.8, -5.2], [1.2, 2.6, 0.9], metal(oro))
        m.caja('head', [-0.9, 33.6, -5.6], [1.8, 1.4, 1.0], metal(oro))
        m.luz('head', [-0.5, 34.0, -5.7], [0.3, 0.3, 0.2], liso((255, 60, 40)))
        m.luz('head', [0.2, 34.0, -5.7], [0.3, 0.3, 0.2], liso((255, 60, 40)))
        ala_hombro(m, ((oro, azul), (oro, rojo), (oro, azul)), largos=(8.0, 6.6, 5.2))
        m.caja('body', [-1.6, 15.6, -2.6], [3.2, 2.6, 0.5], bisel(azul))
        m.luz('body', [-0.9, 16.2, -2.75], [1.8, 1.4, 0.3], liso(sol2))
    m.guardar()


# ============================================================================================== Nivara
def nivara(n):
    m = Marca('nivara', n)
    hielo, claro, osc, nieve, luz, sombra = (150, 214, 244), (232, 248, 255), (84, 150, 206), (240, 246, 252), (214, 244, 255), (170, 200, 226)

    def pico(hueso, x, y, z, ancho, alto, rot=None, espejo=True, brilla=False):
        punta_arma(m, hueso, x, y, z, ancho, alto, osc, hielo, luz if brilla else claro, rot, espejo, brilla)

    def colgante(x, y, z, ancho, alto):
        m.par('right_arm', [x - ancho / 2, y - alto * 0.6, z - ancho / 2], [ancho, alto * 0.6, ancho], punta(hielo, osc))
        m.par('right_arm', [x - ancho * 0.3, y - alto, z - ancho * 0.3], [ancho * 0.6, alto * 0.4, ancho * 0.6], punta(claro, hielo))

    # 1: escarcha en los hombros con carámbanos colgando y una horquilla de hielo
    m.par('right_arm', [-8.35, 22.3, -2.35], [4.7, 2.0, 4.7], bisel(nieve, 0.1))
    colgante(-7.6, 22.3, 1.3, 0.9, 2.4)
    colgante(-6.0, 22.3, -1.5, 0.7, 1.7)
    colgante(-8.0, 22.3, -0.6, 0.7, 1.3)
    pico('head', 3.0, 31.6, 1.0, 0.8, 2.6, [0, 0, -24], espejo=False)
    if n >= 2:
        # 2: diadema de cinco picos, brazales congelados con espina y cuello de nieve
        m.caja('head', [-4.3, 29.5, -4.3], [8.6, 1.0, 8.6], bisel(hielo))
        for x, alto in ((-3.2, 1.8), (-1.6, 2.8), (0, 4.2), (1.6, 2.8), (3.2, 1.8)):
            pico('head', x, 30.3, -3.8, 1.0, alto, None, espejo=False)
        m.par('right_arm', [-8.35, 12.6, -2.35], [4.7, 3.4, 4.7], bisel(hielo))
        pico('right_arm', -8.4, 14.2, 0, 1.0, 3.0, [0, 0, 62])
        m.caja('body', [-4.6, 21.8, -2.7], [9.2, 2.4, 5.4], bisel(nieve, 0.1))
    if n >= 3:
        # 3: alas de hielo en la espalda (tres esquirlas por lado, encendidas), capa de nieve que se mueve y la gema del pecho
        for largo, rz in ((12, 58), (10, 38), (7.5, 18)):
            pico('body', -1.6, 17.5, 3.5, 1.3, largo, [0, 0, -rz], espejo=True)
        capa(m, nieve, sombra, largo=20, borde=hielo)
        for x, alto, rz in ((-3.4, 2.6, 18), (3.4, 2.6, -18)):
            pico('head', x, 30.3, 3.0, 1.0, alto, [8, 0, rz], espejo=False)
        m.luz('body', [-1.0, 17.2, -2.85], [2.0, 2.0, 0.3], punta(hielo, luz))
        m.luz('head', [-0.5, 30.5, -4.5], [1.0, 1.0, 0.3], liso(luz))
    m.guardar()


# ============================================================================================== Atenea
def atenea(n):
    m = Marca('atenea', n)
    bronce, bronce2, azul, rojo, blanco, pluma_, ojo = (198, 150, 74), (150, 106, 50), (44, 70, 140), (176, 40, 40), (236, 232, 220), (150, 124, 96), (255, 230, 120)
    # 1: una hombrera de bronce y el broche del búho
    m.caja('right_arm', [-8.6, 21.6, -2.6], [5.0, 3.0, 5.2], metal(bronce))
    m.caja('right_arm', [-8.9, 21.2, -2.8], [5.4, 0.7, 5.6], metal(bronce2))
    m.caja('body', [1.6, 20.6, -2.6], [1.8, 1.8, 0.5], metal(bronce))
    m.caja('body', [2.0, 21.2, -2.75], [0.4, 0.4, 0.2], liso((40, 34, 30)))
    m.caja('body', [2.6, 21.2, -2.75], [0.4, 0.4, 0.2], liso((40, 34, 30)))
    if n >= 2:
        # 2: yelmo corintio echado hacia atrás con su cimera, la otra hombrera y peto de bronce
        m.caja('head', [-4.4, 29.0, -4.4], [8.8, 3.6, 8.8], metal(bronce))
        m.caja('head', [-0.6, 27.2, -4.5], [1.2, 2.4, 0.5], metal(bronce))
        m.par('head', [-4.5, 25.6, -3.6], [0.6, 3.6, 2.6], metal(bronce))
        for i, (z, alto) in enumerate(((-3.6, 2.6), (-1.8, 3.6), (0, 4.0), (1.8, 3.6), (3.6, 2.4))):
            m.caja('head', [-0.6, 32.6, z - 0.9], [1.2, alto, 1.8], punta(rojo, (236, 90, 70)) if i % 2 == 0 else punta(azul, (90, 130, 220)))
        m.caja('left_arm', [3.6, 21.6, -2.6], [5.0, 3.0, 5.2], metal(bronce))
        m.caja('body', [-4.3, 15.5, -2.4], [8.6, 5.6, 0.5], metal(bronce))
        m.caja('body', [-1.0, 16.6, -2.6], [2.0, 2.6, 0.3], metal(bronce2))
        m.caja('body', [-4.3, 12, -2.3], [8.6, 1.4, 4.6], metal(bronce2))
    if n >= 3:
        # 3: el búho en el hombro izquierdo, la égida (escudo redondo) a la espalda y la capa azul
        x = 4.6
        m.caja('left_arm', [x, 24.6, -1.6], [3.0, 3.4, 3.0], bisel(pluma_, 0.2))
        m.caja('left_arm', [x + 0.2, 27.6, -1.5], [2.6, 2.4, 2.8], bisel((176, 150, 120), 0.2))
        m.caja('left_arm', [x + 0.3, 29.7, -1.2], [0.6, 0.8, 0.5], liso(pluma_))
        m.caja('left_arm', [x + 2.1, 29.7, -1.2], [0.6, 0.8, 0.5], liso(pluma_))
        m.caja('left_arm', [x + 1.2, 28.0, -1.9], [0.6, 0.6, 0.5], liso((220, 170, 60)))
        m.luz('left_arm', [x + 0.4, 28.6, -1.65], [0.7, 0.7, 0.2], liso(ojo))
        m.luz('left_arm', [x + 1.9, 28.6, -1.65], [0.7, 0.7, 0.2], liso(ojo))
        capa(m, azul, (24, 40, 90), largo=19, borde=bronce)
        m.caja('body', [-3.4, 14.4, 2.7], [6.8, 6.8, 0.8], metal(bronce))
        m.caja('body', [-4.2, 15.6, 2.75], [8.4, 4.4, 0.7], metal(bronce))
        m.caja('body', [-2.2, 13.6, 2.75], [4.4, 8.4, 0.7], metal(bronce))
        m.caja('body', [-1.6, 16.2, 3.3], [3.2, 3.2, 0.5], metal(bronce2))
        m.luz('body', [-1.0, 17.8, 3.75], [0.6, 0.6, 0.2], liso(ojo))
        m.luz('body', [0.4, 17.8, 3.75], [0.6, 0.6, 0.2], liso(ojo))
    m.guardar()


# ============================================================================================== Ares
def ares(n):
    m = Marca('ares', n)
    rojo, rojo2, negro, acero, hueso, fuego = (176, 32, 32), (110, 16, 20), (38, 34, 40), (150, 154, 166), (214, 206, 184), (255, 120, 60)
    # 1: pintura de guerra: rayas rojas en la cara y vendas en los puños
    m.par('head', [-3.6, 25.2, -4.15], [0.6, 2.6, 0.25], liso(rojo))
    m.par('head', [-2.4, 25.6, -4.15], [0.6, 1.8, 0.25], liso(rojo))
    m.par('right_arm', [-8.2, 12.2, -2.2], [4.4, 2.6, 4.4], rayas((196, 180, 160), (150, 30, 30), 1))
    if n >= 2:
        # 2: hombreras negras con púas, casco abierto con cresta y capa roja hecha jirones
        m.par('right_arm', [-8.7, 21.6, -2.7], [5.2, 3.0, 5.4], metal(negro, 0.2))
        for z in (-1.6, 0, 1.6):
            punta_arma(m, 'right_arm', -7.2, 24.4, z, 1.0, 2.8, negro, acero, (220, 224, 232), [0, 0, 24], espejo=True)
        m.caja('head', [-4.4, 29.4, -4.4], [8.8, 3.2, 8.8], metal(negro, 0.2))
        m.par('head', [-4.5, 25.0, -4.4], [1.4, 4.6, 2.2], metal(negro, 0.2))
        m.caja('head', [-0.7, 32.4, -4.6], [1.4, 3.4, 9.6], punta(rojo2, rojo))
        capa(m, rojo, rojo2, tiras=(18, 20.5, 17, 21, 19.5, 16.5))
    if n >= 3:
        # 3: dos espadas cruzadas a la espalda, calaveras en el cinto y los ojos encendidos
        for sg in (-1, 1):
            piv = [0, 18, 3.4]
            m.caja('body', [-0.5, 9, 3.0], [1.0, 16, 0.6], metal(acero), rot=[0, 0, 32 * sg], piv=piv)
            m.caja('body', [-1.9, 24.6, 2.9], [3.8, 0.9, 0.8], metal((120, 90, 40)), rot=[0, 0, 32 * sg], piv=piv)
            m.caja('body', [-0.5, 25.4, 2.9], [1.0, 3.2, 0.8], rayas((70, 44, 30), (40, 26, 20), 1), rot=[0, 0, 32 * sg], piv=piv)
        m.caja('body', [-4.3, 12, -2.3], [8.6, 1.6, 4.6], metal(negro, 0.2))
        for x in (-3.2, 2.0):
            m.caja('body', [x, 9.8, -2.9], [1.8, 2.0, 0.8], bisel(hueso))
            m.caja('body', [x + 0.3, 10.8, -2.95], [0.4, 0.5, 0.2], liso(negro))
            m.caja('body', [x + 1.1, 10.8, -2.95], [0.4, 0.5, 0.2], liso(negro))
        m.par('head', [-3.2, 27, -4.5], [2.0, 1.0, 0.2], liso(fuego), luz=True)
    m.guardar()


# ============================================================================================== Hermes
def hermes(n):
    m = Marca('hermes', n)
    oro, blanco, gris, cuero, verde, luz = (236, 196, 84), (244, 244, 240), (204, 210, 220), (150, 98, 54), (60, 150, 110), (255, 250, 200)

    def ala(hueso, x, y, z, largo, capas, sg):
        for i in range(capas):
            m.caja(hueso, [x - (largo - i * 1.2 if sg < 0 else 0), y + i * 0.9, z + i * 0.2], [largo - i * 1.2, 1.2, 0.4],
                   punta(gris, blanco), rot=[0, 0, (16 + i * 10) * (-sg)], piv=[x, y + i * 0.9 + 0.6, z])

    # 1: alitas en los tobillos
    ala('right_leg', -4.1, 1.6, 0.6, 3.0, 2, -1)
    ala('left_leg', 4.1, 1.6, 0.6, 3.0, 2, 1)
    m.par('right_leg', [-4.25, 1.2, -2.25], [4.4, 1.0, 4.5], metal(oro))
    if n >= 2:
        # 2: el pétaso (sombrero de viajero) con sus alas y el morral de mensajero
        m.caja('head', [-5.6, 31.4, -5.6], [11.2, 0.8, 11.2], bisel(cuero, 0.15))
        m.caja('head', [-3.6, 32.1, -3.6], [7.2, 2.4, 7.2], bisel(cuero, 0.15))
        m.caja('head', [-3.7, 32.1, -3.7], [7.4, 0.7, 7.4], metal(oro))
        for sg in (-1, 1):
            for i in range(3):
                largo = 4.4 - i * 1.0
                m.caja('head', [-5.0 if sg < 0 else 4.6, 32.6 + i * 0.3, -0.6 + i * 0.3], [0.4, 1.3, largo], punta(gris, blanco),
                       rot=[-(18 + i * 14), 0, 0], piv=[4.8 * sg, 33.2, 0])
        m.caja('body', [-4.6, 13.2, -2.5], [1.0, 9.4, 0.4], liso(cuero), rot=[0, 0, -30], piv=[0, 18, -2.3])
        m.caja('body', [3.6, 11.6, -2.4], [1.4, 4.4, 4.8], bisel(cuero, 0.15))
        m.caja('body', [4.9, 13.0, -0.6], [0.3, 1.2, 1.2], metal(oro))
    if n >= 3:
        # 3: alas grandes en los tobillos, el caduceo a la espalda (dos serpientes y alas) y las sandalias que brillan
        ala('right_leg', -4.1, 2.8, 1.0, 5.4, 3, -1)
        ala('left_leg', 4.1, 2.8, 1.0, 5.4, 3, 1)
        piv = [0, 18, 3.4]
        r = [0, 0, -20]
        m.caja('body', [-0.4, 7, 3.0], [0.8, 20, 0.8], metal(oro), rot=r, piv=piv)
        m.caja('body', [-0.8, 27, 2.8], [1.6, 1.6, 1.2], metal(oro), rot=r, piv=piv)
        for i, y in enumerate((14, 17, 20, 23)):
            dx = 1.0 if i % 2 == 0 else -1.8
            m.caja('body', [dx, y, 2.9], [0.8, 3.2, 0.5], escamas(verde, (30, 96, 70)), rot=r, piv=piv)
            m.caja('body', [-1.8 if i % 2 == 0 else 1.0, y, 3.3], [0.8, 3.2, 0.5], escamas((90, 190, 150), verde), rot=r, piv=piv)
        for sg in (-1, 1):
            m.caja('body', [-4.4 if sg < 0 else 0.8, 24.6, 3.0], [3.6, 1.6, 0.4], punta(gris, blanco), rot=r, piv=piv)
            m.caja('body', [-3.4 if sg < 0 else 0.8, 23.4, 3.0], [2.6, 1.2, 0.4], punta(gris, blanco), rot=r, piv=piv)
        m.par('right_leg', [-4.3, 0, -2.3], [4.5, 0.5, 4.6], liso(luz), luz=True)
    m.guardar()


# ============================================================================================== Loki
def loki(n):
    m = Marca('loki', n)
    verde, verde2, oro, negro, esc, esc2, llama, llama2 = (36, 110, 70), (20, 64, 44), (226, 186, 80), (30, 30, 36), (60, 160, 90), (30, 100, 60), (120, 255, 150), (220, 255, 220)
    # 1: antifaz verde oscuro
    m.caja('head', [-4.2, 26.4, -4.2], [8.4, 2.0, 0.3], liso(verde2))
    m.par('head', [-4.25, 26.4, -4.2], [0.3, 2.0, 3.4], liso(verde2))
    if n >= 2:
        # 2: media máscara dorada que sonríe, capa verde de cuello alto y cinto con dos dagas
        m.caja('head', [0.2, 24.2, -4.4], [4.0, 6.4, 0.5], metal(oro))
        m.caja('head', [1.2, 27.0, -4.55], [1.6, 0.8, 0.2], liso(negro))
        m.caja('head', [0.8, 25.0, -4.55], [2.4, 0.5, 0.2], liso(negro))
        m.caja('head', [3.0, 25.4, -4.55], [0.5, 0.8, 0.2], liso(negro))
        capa(m, verde, verde2, largo=20, borde=oro)
        m.caja('body', [-4.6, 21.8, 0.6], [9.2, 4.4, 2.2], tela_p(verde, verde2, oro))
        m.caja('body', [-4.3, 12, -2.3], [8.6, 1.4, 4.6], metal(negro, 0.2))
        for x, ang in ((-3.4, 20), (2.4, -20)):
            m.caja('body', [x, 8.6, -2.8], [1.0, 3.6, 0.5], metal((180, 186, 196)), rot=[0, 0, ang], piv=[x + 0.5, 12.4, -2.6])
            m.caja('body', [x - 0.4, 12.0, -2.9], [1.8, 0.7, 0.7], metal(oro), rot=[0, 0, ang], piv=[x + 0.5, 12.4, -2.6])
    if n >= 3:
        # 3: la serpiente enroscada en los hombros con los ojos encendidos y fuego verde en la mano izquierda
        m.caja('body', [-5.2, 23.0, -2.9], [10.4, 1.6, 1.6], escamas(esc, esc2))
        m.caja('body', [-5.2, 23.0, 1.6], [10.4, 1.6, 1.6], escamas(esc, esc2))
        m.caja('body', [-5.4, 23.0, -2.9], [1.6, 1.6, 6.1], escamas(esc, esc2))
        m.caja('left_arm', [4.0, 23.4, -3.4], [2.0, 1.8, 3.0], escamas(esc, esc2))
        m.caja('left_arm', [4.2, 23.2, -5.6], [2.2, 2.0, 2.6], escamas((90, 190, 120), esc))
        m.caja('left_arm', [5.0, 23.5, -6.6], [0.5, 0.3, 1.2], liso((214, 60, 60)))
        m.luz('left_arm', [4.3, 24.4, -5.5], [0.5, 0.5, 0.3], liso((255, 230, 90)))
        m.luz('left_arm', [5.8, 24.4, -5.5], [0.5, 0.5, 0.3], liso((255, 230, 90)))
        for dx, alto, z in ((5.0, 3.2, -1.0), (6.2, 4.4, 0.2), (7.2, 2.8, 1.0)):
            punta_arma(m, 'left_arm', dx, 9.0, z, 1.1, alto, (30, 150, 70), llama, llama2, luz=True)
        m.luz('head', [-3.2, 27, -4.4], [1.8, 0.8, 0.2], liso(llama))
    m.guardar()


# ============================================================================================== Hela
def hela(n):
    m = Marca('hela', n)
    hueso, hueso2, negro, gris, pluma_, luz = (222, 214, 194), (168, 158, 138), (24, 24, 30), (60, 60, 72), (36, 36, 48), (140, 255, 220)
    # 1: medio rostro de hueso (el lado muerto)
    m.caja('head', [0.1, 24.1, -4.3], [4.1, 7.6, 0.4], bisel(hueso, 0.12))
    m.caja('head', [1.1, 26.8, -4.45], [1.8, 1.4, 0.2], liso(negro))
    m.caja('head', [0.3, 25.6, -4.45], [0.7, 0.9, 0.2], liso(negro))
    for x in (0.9, 1.9, 2.9):
        m.caja('head', [x, 24.2, -4.45], [0.3, 1.2, 0.2], liso(hueso2))
    if n >= 2:
        # 2: el brazo izquierdo en los huesos, costillas sobre medio torso y diadema de vértebras
        m.caja('left_arm', [5.2, 12.2, -2.4], [1.6, 11.4, 0.5], bisel(hueso, 0.12))
        m.caja('left_arm', [4.2, 21.6, -2.5], [3.8, 2.2, 0.6], bisel(hueso, 0.12))
        m.caja('left_arm', [4.3, 12.0, -2.5], [3.6, 1.6, 0.6], bisel(hueso, 0.12))
        m.caja('left_arm', [8.0, 13, -1.4], [0.4, 9.6, 1.2], bisel(hueso, 0.12))
        for y in (20.6, 18.6, 16.6, 14.6):
            m.caja('body', [0.2, y, -2.5], [3.9, 1.0, 0.45], bisel(hueso, 0.12))
            m.caja('body', [4.0, y, -2.4], [0.4, 1.0, 4.6], bisel(hueso2, 0.12))
        m.caja('body', [-0.5, 13.4, -2.55], [1.0, 9.4, 0.5], bisel(hueso2, 0.12))
        for x in (-3.4, -1.7, 0, 1.7, 3.4):
            m.caja('head', [x - 0.6, 30.6, -4.4], [1.2, 1.6 + (0.8 if x == 0 else 0), 1.0], bisel(hueso, 0.12))
    if n >= 3:
        # 3: capa de plumas de cuervo, la hoz de hueso a la espalda y el ojo del lado muerto encendido
        m.c.bone('tela_atras', [0, 24, 2.2], 'body')
        for fila, (y, largo) in enumerate(((24, 8), (19, 8), (14, 9))):
            for k in range(6):
                x = -4.2 + k * 1.4
                m.caja('tela_atras', [x, y - largo, 2.15 + fila * 0.25], [1.4, largo, 0.4], pluma(pluma_ if (k + fila) % 2 == 0 else gris, negro, (70, 70, 90)))
        m.caja('body', [-4.8, 21.8, 0.8], [9.6, 2.6, 2.4], bisel(pluma_, 0.2))
        piv = [0, 18, 3.8]
        r = [0, 0, 24]
        m.caja('body', [-0.4, 5, 3.4], [0.8, 23, 0.8], bisel(hueso2, 0.12), rot=r, piv=piv)
        m.caja('body', [-6.4, 26.6, 3.4], [6.8, 1.6, 0.7], bisel(hueso, 0.12), rot=r, piv=piv)
        m.caja('body', [-7.6, 24.2, 3.4], [1.6, 3.2, 0.7], bisel(hueso, 0.12), rot=r, piv=piv)
        m.caja('body', [-8.2, 22.2, 3.4], [1.0, 2.4, 0.7], bisel(hueso2, 0.12), rot=r, piv=piv)
        m.luz('head', [1.4, 27.1, -4.55], [1.0, 0.9, 0.2], liso(luz))
        m.luz('body', [1.4, 17.6, -2.7], [1.4, 1.4, 0.3], liso(luz))
    m.guardar()


# ============================================================================================== piezas de la cuarta tanda
def motas(c, mota):
    return lambda face, x, y, w, h: mota if (x * 3 + y * 5) % 7 == 0 else c


def faro(m, hueso, o, s, color):
    """Una luz que también se ve en la estatua: la pieza de color y, encima, la misma un pelo más grande que brilla."""
    m.caja(hueso, o, s, liso(color))
    m.luz(hueso, [o[0] - 0.05, o[1] - 0.05, o[2] - 0.05], [s[0] + 0.1, s[1] + 0.1, s[2] + 0.1], liso(color))


def seta(m, hueso, x, y, z, alto, ancho, sombrero, tallo, mota=None, luz=False):
    """Un hongo: tallo y sombrero de dos capas (ala ancha y copa)."""
    m.caja(hueso, [x - 0.4, y, z - 0.4], [0.8, alto, 0.8], punta(tallo, mix(tallo, (255, 255, 255), 0.3)))
    pint = motas(sombrero, mota) if mota else bisel(sombrero, 0.2)
    f = m.luz if luz else m.caja
    f(hueso, [x - ancho / 2, y + alto, z - ancho / 2], [ancho, 0.9, ancho], pint)
    f(hueso, [x - ancho * 0.32, y + alto + 0.9, z - ancho * 0.32], [ancho * 0.64, 0.7, ancho * 0.64], pint)


def aro(m, hueso, c, r, g, pintar, alto=0.6, rot=None, luz=False):
    """Aro cuadrado acostado (cuatro barras) de radio r y grosor g alrededor del punto c; gira entero con rot."""
    x, y, z = c
    f = m.luz if luz else m.caja
    for o, t in (([x - r, y, z - r], [2 * r, alto, g]), ([x - r, y, z + r - g], [2 * r, alto, g]),
                 ([x - r, y, z - r + g], [g, alto, 2 * r - 2 * g]), ([x + r - g, y, z - r + g], [g, alto, 2 * r - 2 * g])):
        f(hueso, o, t, pintar, rot, [x, y, z])


def aro8(m, hueso, c, r, g, pintar, alto=0.7, nodos=None):
    """Aro de ocho lados acostado (se ve redondo); {@code nodos}: color de cuatro cuentas de luz repartidas en el aro."""
    import math
    x, y, z = c
    largo = 2 * r * math.tan(math.radians(22.5)) + g * 0.8
    for k in range(8):
        m.caja(hueso, [x - largo / 2, y, z - r - g / 2], [largo, alto, g], pintar, [0, k * 45, 0], [x, y, z])
    if nodos:
        for k in range(4):
            m.luz(hueso, [x - 0.7, y - 0.2, z - r - g / 2 - 0.2], [1.4, alto + 0.4, g + 0.4], liso(nodos), [0, k * 90 + 22.5, 0], [x, y, z])


def aro_v(m, hueso, c, r, g, pintar, fondo=0.5, rot=None):
    """Aro cuadrado de pie (mira al frente y atrás), para la esfera de un reloj o un monóculo."""
    x, y, z = c
    for o, t in (([x - r, y + r - g, z], [2 * r, g, fondo]), ([x - r, y - r, z], [2 * r, g, fondo]),
                 ([x - r, y - r + g, z], [g, 2 * r - 2 * g, fondo]), ([x + r - g, y - r + g, z], [g, 2 * r - 2 * g, fondo])):
        m.caja(hueso, o, t, pintar, rot, [x, y, z + fondo / 2])


def brazo_curvo(m, base, z, angulos, largos, gruesos, pintar, punta_luz=None):
    """Un tentáculo (los dos, en espejo) detrás del cuerpo: tramos que salen hacia afuera y se van curvando; cada ángulo es cuánto
    sube (o baja, negativo) ese tramo respecto a la horizontal."""
    import math
    x, y = base
    n = len(angulos)
    for i, (a, largo, g) in enumerate(zip(angulos, largos, gruesos)):
        ultimo = i == n - 1
        m.par('body', [x - largo, y - g / 2, z], [largo, g, g], pintar, rot=[0, 0, a], piv=[x, y, z + g / 2])
        if ultimo and punta_luz:
            m.par('body', [x - largo - 0.05, y - g / 2 - 0.05, z - 0.05], [largo * 0.45, g + 0.1, g + 0.1], liso(punta_luz), rot=[0, 0, a], piv=[x, y, z + g / 2], luz=True)
        x, y = x - (largo - 0.3) * math.cos(math.radians(a)), y + (largo - 0.3) * math.sin(math.radians(a))


# ============================================================================================== Morvek (hongos)
def morvek(n):
    m = Marca('morvek', n)
    rojo, crema, tallo, musgo, musgo2, luz = (176, 46, 62), (238, 228, 204), (214, 200, 172), (74, 98, 58), (52, 72, 44), (255, 140, 214)
    naranja = (214, 138, 70)
    # 1: tres honguitos en el hombro derecho y una mancha de musgo en el pecho
    seta(m, 'right_arm', -6.4, 24, 0.5, 1.7, 2.6, rojo, tallo, crema)
    seta(m, 'right_arm', -4.9, 24, -1.0, 1.0, 1.8, rojo, tallo, crema)
    seta(m, 'right_arm', -7.4, 24, -1.0, 0.7, 1.4, naranja, tallo)
    m.caja('body', [-3.7, 18.6, -2.3], [3.2, 3.6, 0.35], escamas(musgo, musgo2))
    m.caja('body', [-1.2, 17.6, -2.3], [1.6, 1.6, 0.35], escamas(musgo, musgo2))
    if n >= 2:
        # 2: musgo en brazos y cintura, hongos de repisa en el brazo izquierdo, más hongos en el otro hombro y raíces en la pierna
        m.par('right_arm', [-8.25, 15.6, -2.25], [4.5, 3.0, 4.5], escamas(musgo, musgo2))
        m.caja('body', [-4.25, 12, -2.25], [8.5, 2.8, 4.5], escamas(musgo, musgo2))
        m.caja('body', [0.6, 14.8, -2.3], [2.4, 2.2, 0.35], escamas(musgo, musgo2))
        for y, largo, fondo in ((20.4, 2.0, 3.4), (18.0, 1.5, 2.8), (13.6, 1.2, 2.2)):
            m.caja('left_arm', [7.9, y, -fondo / 2], [largo, 0.6, fondo], bisel(naranja, 0.3))
            m.caja('left_arm', [7.9, y - 0.3, -fondo / 2 + 0.3], [largo - 0.4, 0.3, fondo - 0.6], liso(crema))
        seta(m, 'left_arm', 6.2, 24, 0.2, 1.2, 2.2, rojo, tallo, crema)
        seta(m, 'left_arm', 4.8, 24, -1.1, 0.7, 1.4, naranja, tallo)
        m.caja('right_leg', [-4.2, 3.0, -2.2], [4.3, 2.6, 4.4], escamas(musgo, musgo2))
        m.caja('right_leg', [-4.2, 5.6, -2.2], [2.0, 1.2, 0.3], escamas(musgo, musgo2))
        m.caja('left_leg', [1.6, 8.0, -2.2], [2.5, 2.0, 0.3], escamas(musgo, musgo2))
        if n == 2:
            seta(m, 'head', 2.2, 32, 1.4, 1.0, 2.0, rojo, tallo, crema)
            seta(m, 'head', -1.6, 32, -1.8, 0.6, 1.4, naranja, tallo)
    if n >= 3:
        # 3: el gran sombrero de hongo con motas que brillan, musgo colgando del ala, hongos de luz y los ojos encendidos
        m.caja('head', [-6.4, 30.4, -6.4], [12.8, 0.6, 12.8], rayas(crema, tallo, 1, vertical=True))
        m.caja('head', [-7, 31, -7], [14, 1.7, 14], motas(rojo, crema))
        m.caja('head', [-5.6, 32.7, -5.6], [11.2, 1.6, 11.2], motas(rojo, crema))
        m.caja('head', [-3.6, 34.3, -3.6], [7.2, 1.2, 7.2], motas(mix(rojo, (255, 255, 255), 0.08), crema))
        for o, t in (([-7.1, 31.5, -4.0], [0.2, 0.8, 1.4]), ([-7.1, 31.4, 1.6], [0.2, 0.9, 1.8]), ([6.9, 31.5, -2.0], [0.2, 0.8, 1.6]),
                     ([6.9, 31.4, 3.2], [0.2, 0.9, 1.4]), ([-3.4, 31.5, -7.1], [1.6, 0.8, 0.2]), ([2.2, 31.4, -7.1], [1.4, 0.9, 0.2]),
                     ([-1.0, 31.5, 6.9], [1.8, 0.8, 0.2]), ([-2.0, 35.45, -1.0], [1.4, 0.15, 1.4]), ([1.2, 34.25, 3.2], [1.2, 0.15, 1.0])):
            m.luz('head', o, t, liso(luz))
        for x, z, largo in ((-6.6, -6.7, 2.8), (-3.0, -6.8, 1.6), (4.6, -6.7, 2.2), (6.5, -2.4, 3.0), (-6.7, 3.4, 2.4), (5.6, 6.4, 3.2), (-2.4, 6.5, 2.0)):
            m.caja('head', [x, 30.6 - largo, z], [0.6, largo, 0.4], punta(musgo2, musgo))
        seta(m, 'body', -2.6, 24, 2.6, 1.4, 2.0, luz, tallo, luz=True)
        seta(m, 'body', 2.4, 24, 2.8, 0.9, 1.5, luz, tallo, luz=True)
        m.par('head', [-3.2, 27, -4.15], [1.8, 0.9, 0.2], liso(luz), luz=True)
    m.guardar()


# ============================================================================================== Zumbra (enjambre)
def zumbra(n):
    m = Marca('zumbra', n)
    quitina, quitina2, ambar, negro, ala, vena, luz = (66, 44, 30), (40, 26, 20), (236, 172, 40), (26, 22, 20), (214, 232, 238), (128, 156, 168), (206, 244, 84)
    ojo, ojo2 = (150, 34, 30), (84, 16, 20)

    def alas(face, x, y, w, h):
        return vena if (y == 0 or (x + y * 2) % 6 == 0) else ala
    # 1: dos antenas y brazaletes a rayas
    m.par('head', [-2.0, 32, -3.2], [0.5, 3.6, 0.5], liso(quitina), rot=[0, 0, -14], piv=[-1.75, 32, -3])
    m.par('head', [-2.2, 35.4, -3.4], [0.9, 0.9, 0.9], liso(ambar), rot=[0, 0, -14], piv=[-1.75, 32, -3])
    m.par('right_arm', [-8.2, 13.4, -2.2], [4.4, 3.0, 4.4], rayas(ambar, negro, 1))
    if n >= 2:
        # 2: ojos compuestos, mandíbulas, hombreras de quitina y el torso a rayas
        m.par('head', [-4.5, 26.0, -4.5], [2.7, 2.8, 1.8], escamas(ojo, ojo2))
        m.par('head', [-1.9, 23.2, -4.7], [0.7, 1.9, 0.7], bisel(quitina2, 0.3), rot=[0, 0, 16], piv=[-1.5, 25, -4.4])
        m.par('right_arm', [-8.7, 21.4, -2.7], [4.9, 3.2, 5.4], metal(quitina, 0.22))
        m.par('right_arm', [-8.4, 24.4, -2.2], [3.6, 0.9, 4.4], metal(quitina, 0.22))
        m.caja('body', [-4.25, 12, -2.25], [8.5, 5.2, 4.5], rayas(ambar, negro, 1))
        m.caja('body', [-3.4, 17.6, -2.5], [6.8, 5.0, 0.5], metal(quitina, 0.22))
        m.caja('body', [-0.4, 17.6, -2.6], [0.8, 5.0, 0.2], liso(quitina2))
    if n >= 3:
        # 3: cuatro alas de insecto, el abdomen con aguijón y el brillo en los ojos y el pecho
        m.par('body', [-7.5, 18.4, 2.5], [6.0, 5.6, 0.3], alas, rot=[0, 0, 26], piv=[-1.5, 20.5, 2.6])
        m.par('body', [-13.0, 19.6, 2.5], [5.6, 4.0, 0.3], alas, rot=[0, 0, 26], piv=[-1.5, 20.5, 2.6])
        m.par('body', [-14.6, 20.6, 2.5], [1.8, 2.4, 0.3], alas, rot=[0, 0, 26], piv=[-1.5, 20.5, 2.6])
        m.par('body', [-6.5, 13.6, 2.9], [5.0, 4.0, 0.3], alas, rot=[0, 0, -18], piv=[-1.5, 17, 3.0])
        m.par('body', [-10.8, 14.0, 2.9], [4.4, 2.8, 0.3], alas, rot=[0, 0, -18], piv=[-1.5, 17, 3.0])
        m.caja('body', [-2.3, 10.4, 2.0], [4.6, 4.4, 3.0], rayas(ambar, negro, 1, vertical=False))
        m.caja('body', [-1.8, 9.4, 5.0], [3.6, 3.8, 2.6], rayas(negro, ambar, 1))
        m.caja('body', [-1.2, 8.7, 7.6], [2.4, 2.8, 2.0], rayas(ambar, negro, 1))
        m.caja('body', [-0.3, 9.4, 9.6], [0.6, 0.8, 2.0], liso(negro))
        m.par('head', [-4.0, 27.5, -4.6], [1.1, 0.9, 0.15], liso(luz), luz=True)
        for o in ([-1.2, 19.6, -2.75], [0.0, 20.6, -2.75], [-0.2, 18.4, -2.75]):
            m.luz('body', o, [1.2, 1.0, 0.2], liso(luz))
    m.guardar()


# ============================================================================================== Oor (abismo marino)
def oor(n):
    m = Marca('oor', n)
    piel, piel2, indigo, cian, violeta = (24, 26, 52), (40, 40, 86), (58, 50, 128), (96, 240, 255), (178, 128, 255)

    def abismo(face, x, y, w, h):
        return piel2 if (x * 7 + y * 3) % 9 == 0 else piel

    def ventosas(face, x, y, w, h):
        return (150, 140, 200) if y == h - 1 and x % 2 == 0 else (piel2 if y == 0 else piel)
    # 1: los ojos que brillan y puntos de luz en las mejillas y los brazos
    faro(m, 'head', [-3.5, 26.7, -4.15], [2.2, 1.5, 0.2], cian)
    faro(m, 'head', [1.3, 26.7, -4.15], [2.2, 1.5, 0.2], cian)
    m.par('head', [-3.2, 25.4, -4.1], [0.5, 0.5, 0.15], liso(cian), luz=True)
    m.par('head', [-2.2, 24.7, -4.1], [0.5, 0.5, 0.15], liso(violeta), luz=True)
    for y in (20.6, 18.0, 15.4):
        m.par('right_arm', [-8.15, y, -0.4], [0.2, 0.8, 0.8], liso(cian), luz=True)
    if n >= 2:
        # 2: piel del abismo en brazos y pecho con hileras de luces, la cresta y el farol de pez abisal
        m.par('right_arm', [-8.2, 12, -2.2], [4.4, 6.6, 4.4], abismo)
        m.caja('body', [-4.2, 16.6, -2.3], [8.4, 7.4, 0.4], abismo)
        m.caja('body', [-4.2, 16.6, 1.9], [8.4, 7.4, 0.4], abismo)
        for i, x in enumerate((-3.2, -1.9, -0.6)):
            m.par('body', [x, 22.0 - i * 1.5, -2.45], [0.6, 0.6, 0.2], liso(cian if i % 2 == 0 else violeta), luz=True)
        m.caja('head', [-0.5, 32, -2.5], [1.0, 1.8, 6.0], punta(piel2, indigo))
        m.caja('head', [-0.4, 33.8, -0.5], [0.8, 1.0, 3.6], punta(indigo, violeta))
        m.caja('head', [-0.3, 32, -3.8], [0.6, 3.4, 0.6], liso(piel2))
        m.caja('head', [-0.3, 34.8, -7.0], [0.6, 0.6, 3.8], liso(piel2))
        m.caja('head', [-0.2, 33.4, -7.0], [0.4, 1.4, 0.4], liso(piel2))
        faro(m, 'head', [-0.8, 31.8, -7.6], [1.6, 1.6, 1.6], (200, 250, 255))
    if n >= 3:
        # 3: cuatro tentáculos en la espalda con las puntas encendidas, barbas en el mentón y el ojo del abismo en el pecho
        brazo_curvo(m, (-2.2, 21.5), 2.4, (28, 58, 96, 140), (4.6, 4.2, 3.4, 2.6), (3.2, 2.6, 2.0, 1.4), ventosas, cian)
        brazo_curvo(m, (-2.2, 16.5), 3.0, (-18, -48, -84, -50), (5.0, 4.4, 3.6, 2.8), (3.2, 2.6, 2.0, 1.4), ventosas, violeta)
        for x, largo in ((-2.6, 2.4), (-0.3, 3.2), (2.0, 2.4)):
            m.caja('head', [x, 24 - largo, -4.3], [0.6, largo, 0.6], punta(indigo, piel))
            m.luz('head', [x - 0.05, 24 - largo - 0.3, -4.35], [0.7, 0.5, 0.7], liso(cian))
        m.caja('body', [-1.9, 17.6, -2.6], [3.8, 3.4, 0.3], liso(piel))
        faro(m, 'body', [-1.3, 18.2, -2.75], [2.6, 2.2, 0.25], violeta)
        m.caja('body', [-0.4, 18.5, -2.85], [0.8, 1.6, 0.15], liso(piel))
    m.guardar()


# ============================================================================================== Resonna (eco)
def resonna(n):
    m = Marca('resonna', n)
    plata, pizarra, verde, luz = (224, 230, 240), (72, 82, 108), (36, 176, 190), (176, 250, 255)
    # 1: marcas de onda en las sienes, un rombo en la frente, pulseras y el diapasón al cuello
    for i, (z, alto) in enumerate(((-3.0, 1.2), (-1.9, 2.4), (-0.8, 3.6))):
        m.par('head', [-4.2, 27.4 - alto / 2, z], [0.2, alto, 0.5], liso(verde))
    m.caja('head', [-0.5, 29.6, -4.15], [1.0, 1.0, 0.15], liso(verde))
    for y in (13.0, 14.6):
        m.par('right_arm', [-8.2, y, -2.2], [4.4, 0.8, 4.4], metal(plata))
    m.caja('body', [-0.25, 17.6, -2.4], [0.5, 2.2, 0.3], metal(plata))
    m.caja('body', [-0.9, 19.6, -2.4], [1.8, 0.4, 0.3], metal(plata))
    m.caja('body', [-0.9, 20.0, -2.4], [0.4, 2.0, 0.3], metal(plata))
    m.caja('body', [0.5, 20.0, -2.4], [0.4, 2.0, 0.3], metal(plata))
    if n >= 2:
        # 2: orejas largas de aleta, la gargantilla que resuena y una bocina en cada hombro
        m.par('head', [-9.0, 27.2, 0.2], [5.0, 2.0, 0.5], punta(verde, plata), rot=[0, 0, 32], piv=[-4, 28, 0.45])
        m.par('head', [-7.4, 25.8, 0.2], [3.4, 1.3, 0.5], punta(pizarra, verde), rot=[0, 0, 12], piv=[-4, 26.4, 0.45])
        aro(m, 'body', (0, 22.4, 0), 4.7, 0.7, metal(plata), alto=1.6)
        m.caja('body', [-4.7, 22.4, -2.9], [9.4, 1.6, 0.7], metal(plata))
        m.caja('body', [-4.7, 22.4, 2.2], [9.4, 1.6, 0.7], metal(plata))
        faro(m, 'body', [-0.6, 22.7, -3.05], [1.2, 1.0, 0.2], verde)
        for i, (lado, alto) in enumerate(((2.0, 24.0), (3.2, 24.8), (4.6, 25.6))):
            m.par('right_arm', [-6.0 - lado / 2, alto, -lado / 2], [lado, 0.8, lado], metal(plata))
        m.par('right_arm', [-7.7, 26.35, -1.7], [3.4, 0.1, 3.4], liso(pizarra))
    if n >= 3:
        # 3: tres anillos de sonido alrededor (cuerpo, cintura y cabeza), el resonador del pecho y los ojos encendidos
        aro8(m, 'head', (0, 30.2, 0), 6.4, 0.8, metal(plata, 0.4), nodos=luz)
        aro8(m, 'body', (0, 20.6, 0), 9.4, 0.9, metal(verde, 0.4), nodos=luz)
        aro8(m, 'body', (0, 13.4, 0), 11.0, 0.9, metal(plata, 0.4), nodos=luz)
        m.caja('body', [-2.0, 15.2, -2.6], [4.0, 4.0, 0.3], metal(pizarra))
        faro(m, 'body', [-1.4, 15.8, -2.75], [2.8, 2.8, 0.25], verde)
        m.caja('body', [-0.6, 16.6, -2.85], [1.2, 1.2, 0.15], liso(pizarra))
        m.par('head', [-3.2, 27, -4.15], [1.8, 0.9, 0.2], liso(luz), luz=True)
    m.guardar()


# ============================================================================================== Aevum (tiempo)
def aevum(n):
    m = Marca('aevum', n)
    bronce, bronce2, arena, arena2, vidrio, crema, luz = (198, 142, 72), (118, 78, 40), (236, 208, 150), (204, 170, 110), (190, 226, 236), (240, 232, 210), (255, 196, 96)

    def granos(face, x, y, w, h):
        return arena2 if (x * 5 + y * 3) % 7 == 0 else arena

    def bulbo(lleno):
        return lambda face, x, y, w, h: arena if y >= h * (1 - lleno) else vidrio

    def engrane(hueso, x, y, z, lado, fondo=0.4):
        engrane_m(m, hueso, x, y, z, lado, bronce, bronce2, fondo)
    # 1: arena en las manos y un reloj de bolsillo colgado del cinto
    m.par('right_arm', [-8.2, 12, -2.2], [4.4, 4.2, 4.4], granos)
    m.par('right_arm', [-8.15, 16.2, -2.15], [4.3, 0.8, 4.3], lambda face, x, y, w, h: arena if x % 2 == 0 else arena2)
    m.caja('body', [-3.8, 13.2, -2.4], [3.0, 0.3, 0.3], liso(bronce2))
    m.caja('body', [-1.2, 10.9, -2.6], [2.4, 2.4, 0.5], metal(bronce))
    m.caja('body', [-0.8, 11.3, -2.75], [1.6, 1.6, 0.2], liso(crema))
    m.caja('body', [-0.15, 12.0, -2.85], [0.3, 0.8, 0.12], liso(bronce2))
    m.caja('body', [-0.15, 12.0, -2.85], [0.7, 0.3, 0.12], liso(bronce2))
    if n >= 2:
        # 2: brazales de bronce, el engrane del pecho, el monóculo y el reloj de arena que flota junto al hombro
        m.par('right_arm', [-8.3, 16.8, -2.3], [4.6, 1.3, 4.6], metal(bronce))
        engrane('body', 0, 19.2, -2.6, 3.0)
        aro_v(m, 'head', (-2.3, 27.4, -4.5), 1.6, 0.45, metal(bronce), fondo=0.35)
        m.caja('head', [-4.15, 23.6, -4.4], [0.25, 2.4, 0.25], liso(bronce2))
        for x, z in ((5.5, -1.5), (8.2, 1.2)):
            m.caja('body', [x, 27.1, z], [0.3, 6.0, 0.3], metal(bronce2))
        m.caja('body', [5.3, 26.5, -1.7], [3.4, 0.6, 3.4], metal(bronce))
        m.caja('body', [5.3, 33.1, -1.7], [3.4, 0.6, 3.4], metal(bronce))
        m.caja('body', [5.8, 27.1, -1.2], [2.4, 1.7, 2.4], bulbo(0.75))
        m.caja('body', [6.2, 28.8, -0.8], [1.6, 0.9, 1.6], liso(vidrio))
        m.caja('body', [6.2, 30.4, -0.8], [1.6, 0.9, 1.6], liso(vidrio))
        m.caja('body', [5.8, 31.3, -1.2], [2.4, 1.8, 2.4], bulbo(0.35))
        faro(m, 'body', [6.75, 29.6, -0.25], [0.5, 0.9, 0.5], luz)
    if n >= 3:
        # 3: la gran esfera de reloj a la espalda con sus manecillas encendidas, engranes sueltos y el ojo del tiempo
        aro_v(m, 'body', (0, 18, 2.6), 7.2, 1.1, metal(bronce), fondo=0.7)
        aro_v(m, 'body', (0, 18, 2.75), 7.0, 0.7, metal(bronce2, 0.2), fondo=0.4, rot=[0, 0, 45])
        for o, t in (([-0.4, 22.6, 2.7], [0.8, 1.5, 0.5]), ([-0.4, 11.9, 2.7], [0.8, 1.5, 0.5]), ([-6.1, 17.6, 2.7], [1.5, 0.8, 0.5]),
                     ([4.6, 17.6, 2.7], [1.5, 0.8, 0.5])):
            m.caja('body', o, t, liso(crema))
        for largo, ancho, ang in ((4.4, 0.9, -38), (6.2, 0.6, 66)):
            m.caja('body', [-ancho / 2, 18, 3.1], [ancho, largo, 0.4], liso(luz), rot=[0, 0, ang], piv=[0, 18, 3.3])
            m.luz('body', [-ancho / 2 - 0.05, 18, 3.05], [ancho + 0.1, largo + 0.05, 0.5], liso(luz), [0, 0, ang], [0, 18, 3.3])
        m.caja('body', [-0.8, 17.2, 2.9], [1.6, 1.6, 0.8], metal(bronce2))
        engrane('body', -8.4, 27.6, 1.0, 2.1)
        engrane('body', -6.6, 30.6, 1.6, 1.4)
        m.luz('head', [-3.1, 27, -4.15], [1.6, 0.9, 0.15], liso(luz))
    m.guardar()


# ============================================================================================== Ferrox (máquinas)
def engrane_m(m, hueso, x, y, z, lado, color, centro, fondo=0.4):
    """Un engrane de frente: cuadro con cuatro dientes y su eje."""
    d = lado / 3
    m.caja(hueso, [x - lado / 2, y - lado / 2, z], [lado, lado, fondo], metal(color))
    for o, t in (([x - d / 2, y + lado / 2, z], [d, d * 0.8, fondo]), ([x - d / 2, y - lado / 2 - d * 0.8, z], [d, d * 0.8, fondo]),
                 ([x - lado / 2 - d * 0.8, y - d / 2, z], [d * 0.8, d, fondo]), ([x + lado / 2, y - d / 2, z], [d * 0.8, d, fondo])):
        m.caja(hueso, o, t, metal(color))
    m.caja(hueso, [x - d / 2, y - d / 2, z - 0.12], [d, d, fondo + 0.24], liso(centro))


def ferrox(n):
    m = Marca('ferrox', n)
    acero, acero2, oxido, laton, rojo, negro, brasa = (186, 196, 208), (96, 104, 118), (176, 98, 52), (204, 160, 80), (255, 70, 50), (30, 30, 36), (255, 150, 40)
    base = metal(acero)

    def placa(face, x, y, w, h):
        if x in (0, w - 1) and y % 3 == 1:
            return acero2
        if (x * 5 + y * 7) % 13 == 0:
            return oxido
        return base(face, x, y, w, h)
    # 1: el antebrazo y la mano derecha de metal, con su tornillo
    m.caja('right_arm', [-8.25, 12, -2.25], [4.5, 6.2, 4.5], placa)
    m.caja('right_arm', [-8.35, 12.0, -2.35], [4.7, 1.0, 4.7], metal(acero2, 0.2))
    m.caja('right_arm', [-8.55, 16.4, -1.0], [0.4, 1.8, 2.0], metal(laton))
    if n >= 2:
        # 2: el brazo entero mecánico (junta en el hombro y pistón), cinturón de metal, engrane y dos tubos de escape en la espalda
        m.caja('right_arm', [-8.25, 18.4, -2.25], [4.5, 5.6, 4.5], placa)
        m.caja('right_arm', [-8.9, 21.2, -2.9], [5.2, 3.6, 5.8], metal(acero2, 0.25))
        m.caja('right_arm', [-9.25, 22.0, -1.2], [0.5, 2.2, 2.4], metal(laton))
        m.caja('right_arm', [-8.75, 13.5, 0.7], [0.6, 7.6, 0.9], metal(laton))
        m.caja('right_arm', [-8.85, 15.6, 0.6], [0.8, 2.2, 1.1], metal(acero2))
        m.caja('body', [-4.25, 12, -2.25], [8.5, 1.6, 4.5], metal(acero2, 0.25))
        m.caja('body', [-1.0, 11.8, -2.5], [2.0, 2.0, 0.4], metal(laton))
        for x in (-6.4, 5.2):
            m.caja('body', [x, 16.5, 2.1], [1.2, 12.5, 1.2], metal(laton, 0.25))
            m.caja('body', [x - 0.2, 28.8, 1.9], [1.6, 0.9, 1.6], metal(oxido, 0.2))
            m.caja('body', [x - 0.15, 20.0, 1.95], [1.5, 0.6, 1.5], metal(acero2, 0.2))
        m.caja('body', [-5.4, 17.4, 2.3], [10.8, 0.8, 0.8], metal(acero2, 0.25))
        m.caja('right_arm', [-8.3, 18.2, -2.3], [4.6, 0.7, 4.6], metal(laton))
        m.caja('right_arm', [-7.2, 12.4, -2.4], [0.4, 5.6, 0.2], liso(rojo))
        engrane_m(m, 'body', 0, 17, 2.1, 3.0, acero, acero2)
    if n >= 3:
        # 3: media cara de metal con el ojo de linterna, el horno del pecho encendido, lumbre en los escapes y la antena
        m.caja('head', [-4.3, 24.0, -4.3], [4.4, 8.2, 0.5], placa)
        m.caja('head', [-4.3, 24.0, -3.8], [0.5, 8.2, 4.2], placa)
        m.caja('head', [-4.3, 31.9, -4.3], [4.4, 0.4, 4.7], placa)
        m.caja('head', [-3.9, 26.1, -4.55], [2.9, 2.9, 0.3], metal(laton))
        faro(m, 'head', [-3.4, 26.6, -4.7], [1.9, 1.9, 0.25], rojo)
        m.caja('head', [-0.5, 24.6, -4.45], [0.6, 0.6, 0.3], liso(acero2))
        m.caja('head', [-0.5, 30.6, -4.45], [0.6, 0.6, 0.3], liso(acero2))
        m.caja('head', [-3.2, 32.2, 1.0], [0.3, 3.0, 0.3], liso(acero2))
        faro(m, 'head', [-3.45, 35.2, 0.75], [0.8, 0.8, 0.8], rojo)
        m.caja('body', [-2.7, 16.4, -2.75], [5.4, 5.4, 0.5], metal(acero2, 0.25))
        faro(m, 'body', [-2.0, 17.1, -2.9], [4.0, 4.0, 0.25], brasa)
        for x in (-1.3, -0.2, 0.9):
            m.caja('body', [x, 17.1, -3.0], [0.4, 4.0, 0.15], liso(negro))
        for x in (-6.4, 5.2):
            punta_arma(m, 'body', x + 0.6, 29.7, 2.7, 1.0, 2.8, rojo, brasa, (255, 236, 190), luz=True)
        m.caja('left_arm', [3.75, 12, -2.25], [4.5, 3.4, 4.5], placa)
    m.guardar()


# ============================================================================================== Mirelle (espejos)
def mirelle(n):
    m = Marca('mirelle', n)
    plata, claro, azul, lila, marco, luz = (206, 220, 236), (246, 250, 255), (150, 186, 226), (200, 160, 255), (84, 66, 128), (236, 220, 255)

    def espejo(face, x, y, w, h):
        if (x + y) % 5 == 0:
            return claro
        return mix(plata, azul, y / max(1, h - 1))

    def esquirla(hueso, x, y, z, ancho, alto, ang=0, brilla=False):
        f = m.luz if brilla else m.caja
        piv = [x, y, z]
        f(hueso, [x - ancho / 2, y, z - 0.15], [ancho, alto * 0.55, 0.3], espejo, [0, 0, ang], piv)
        f(hueso, [x - ancho * 0.3, y + alto * 0.55, z - 0.15], [ancho * 0.6, alto * 0.3, 0.3], espejo, [0, 0, ang], piv)
        f(hueso, [x - ancho * 0.12, y + alto * 0.85, z - 0.15], [ancho * 0.24, alto * 0.15, 0.3], espejo, [0, 0, ang], piv)
    # 1: esquirlas de espejo en la mejilla, el hombro y el brazo, y un espejo de mano colgado del cinto
    m.caja('head', [-3.9, 25.0, -4.15], [1.5, 1.1, 0.2], espejo)
    m.caja('head', [-2.8, 24.1, -4.15], [0.9, 0.9, 0.2], espejo)
    esquirla('left_arm', 6.2, 24, 0.2, 1.7, 3.2, -14)
    esquirla('left_arm', 4.9, 24, -0.9, 1.2, 2.0, 10)
    m.caja('right_arm', [-8.25, 14.0, -1.4], [0.25, 3.4, 2.4], espejo)
    m.caja('right_arm', [-8.25, 18.6, -0.4], [0.25, 1.8, 1.4], espejo)
    m.caja('body', [-4.25, 12.6, -2.3], [8.5, 0.5, 4.6], liso(lila))
    m.caja('body', [2.2, 9.4, -2.5], [0.5, 2.4, 0.4], liso(marco))
    m.caja('body', [1.2, 11.6, -2.6], [2.5, 2.9, 0.5], metal(marco, 0.2))
    m.caja('body', [1.5, 11.9, -2.75], [1.9, 2.3, 0.2], espejo)
    if n >= 2:
        # 2: tiara de esquirlas, hombrera de espejo, el broche del pecho y fragmentos flotando alrededor
        m.caja('head', [-4.2, 30.4, -4.3], [8.4, 0.9, 0.4], metal(marco, 0.2))
        m.par('head', [-4.3, 30.4, -4.3], [0.4, 0.9, 5.0], metal(marco, 0.2))
        for x, alto in ((-3.0, 2.0), (-1.5, 2.6), (0, 3.6), (1.5, 2.6), (3.0, 2.0)):
            esquirla('head', x, 31.2, -4.1, 1.2, alto)
        m.caja('left_arm', [3.6, 21.6, -2.7], [5.0, 3.2, 5.4], espejo)
        m.caja('left_arm', [3.5, 21.3, -2.8], [5.2, 0.5, 5.6], metal(marco, 0.2))
        m.caja('body', [-1.6, 18.4, -2.5], [3.2, 3.2, 0.3], metal(marco, 0.2), rot=[0, 0, 45], piv=[0, 20, -2.35])
        m.caja('body', [-1.1, 18.9, -2.65], [2.2, 2.2, 0.3], espejo, rot=[0, 0, 45], piv=[0, 20, -2.5])
        esquirla('body', -8.2, 26.4, 1.5, 1.7, 3.4, 22)
        esquirla('body', 8.6, 28.2, 0.5, 1.4, 2.8, -26)
        esquirla('body', -10.0, 19.5, 0.5, 1.3, 2.6, 40)
        esquirla('body', 10.2, 21.5, 1.5, 1.5, 3.0, -12)
    if n >= 3:
        # 3: la cara de espejo, el gran espejo en rombo a la espalda y más fragmentos, estos de luz
        m.caja('head', [-4.25, 24, -4.45], [8.5, 6.6, 0.45], espejo)
        m.caja('head', [-0.15, 24, -4.55], [0.2, 4.2, 0.12], liso(marco), rot=[0, 0, 24], piv=[0, 26, -4.5])
        m.caja('head', [1.2, 26.5, -4.55], [0.2, 3.2, 0.12], liso(marco), rot=[0, 0, -38], piv=[1.3, 28, -4.5])
        m.luz('head', [-3.4, 28.6, -4.6], [2.6, 0.4, 0.12], liso(luz), [0, 0, -40], [-2.1, 28.8, -4.5])
        aro_v(m, 'body', (0, 23, 3.2), 6.6, 1.0, metal(lila, 0.35), fondo=0.6, rot=[0, 0, 45])
        m.caja('body', [-5.6, 17.4, 3.35], [11.2, 11.2, 0.3], espejo, rot=[0, 0, 45], piv=[0, 23, 3.5])
        for x, y in ((-0.5, 32.0), (-0.5, 13.2), (-9.6, 22.5), (8.6, 22.5)):
            faro(m, 'body', [x, y, 3.1], [1.0, 1.0, 0.9], luz)
        esquirla('body', -11.6, 27.5, -0.5, 1.2, 2.4, 30, brilla=True)
        esquirla('body', 11.8, 25.5, -0.8, 1.1, 2.2, -34, brilla=True)
        esquirla('body', -7.0, 31.5, 2.0, 1.0, 2.0, 12, brilla=True)
        esquirla('body', 7.2, 32.2, 2.0, 1.0, 2.0, -16, brilla=True)
    m.guardar()


# ============================================================================================== Sangrel (sangre)
def sangrel(n):
    m = Marca('sangrel', n)
    sangre, oscuro, vivo, palido, luz = (150, 16, 32), (86, 8, 20), (222, 40, 60), (232, 216, 216), (255, 70, 90)

    def gotea(face, x, y, w, h):
        return mix(vivo, oscuro, y / max(1, h - 1))
    # 1: las venas marcadas en brazos y cuello y una lágrima de sangre
    for o, t in (([-6.6, 12.6, -2.15], [0.4, 9.0, 0.2]), ([-7.6, 16.0, -2.15], [1.0, 0.4, 0.2]), ([-7.6, 13.4, -2.15], [0.4, 2.6, 0.2]),
                 ([-6.2, 19.0, -2.15], [1.2, 0.4, 0.2]), ([-5.4, 19.0, -2.15], [0.4, 3.0, 0.2])):
        m.par('right_arm', o, t, liso(sangre))
    for o, t in (([-1.9, 22.2, -2.15], [0.4, 1.8, 0.2]), ([1.3, 21.4, -2.15], [0.4, 2.6, 0.2]), ([-0.2, 20.6, -2.15], [0.4, 1.6, 0.2])):
        m.caja('body', o, t, liso(sangre))
    m.caja('head', [-2.5, 24.1, -4.12], [0.4, 2.8, 0.15], liso(vivo))
    m.caja('head', [1.9, 25.4, -4.12], [0.4, 1.5, 0.15], liso(vivo))
    if n >= 2:
        # 2: ojos rojos, colmillos, el corazón a la vista con sus venas y espinas de sangre cuajada en los hombros
        faro(m, 'head', [-3.2, 27, -4.15], [1.8, 0.9, 0.2], luz)
        faro(m, 'head', [1.4, 27, -4.15], [1.8, 0.9, 0.2], luz)
        m.caja('head', [-1.5, 24.2, -4.25], [0.5, 1.1, 0.3], liso(palido))
        m.caja('head', [1.0, 24.2, -4.25], [0.5, 1.1, 0.3], liso(palido))
        m.caja('body', [-1.7, 17.4, -2.6], [3.4, 2.8, 0.45], bisel(sangre, 0.25))
        m.caja('body', [-2.0, 20.0, -2.6], [1.7, 1.1, 0.45], bisel(sangre, 0.25))
        m.caja('body', [0.3, 20.0, -2.6], [1.7, 1.1, 0.45], bisel(sangre, 0.25))
        m.caja('body', [-0.8, 16.4, -2.6], [1.6, 1.0, 0.45], liso(oscuro))
        faro(m, 'body', [-0.7, 18.0, -2.8], [1.4, 1.6, 0.2], luz)
        for o, t in (([1.7, 19.0, -2.45], [2.5, 0.4, 0.2]), ([-4.2, 18.2, -2.45], [2.5, 0.4, 0.2]), ([-0.2, 12.8, -2.45], [0.4, 3.6, 0.2]),
                     ([2.6, 15.0, -2.45], [0.4, 4.0, 0.2]), ([-3.0, 14.4, -2.45], [0.4, 3.8, 0.2])):
            m.caja('body', o, t, liso(sangre))
        punta_arma(m, 'right_arm', -6.0, 24, 0.2, 1.5, 3.8, oscuro, sangre, vivo, rot=[0, 0, -12], espejo=True)
        punta_arma(m, 'right_arm', -7.5, 23.6, -1.2, 1.0, 2.6, oscuro, sangre, vivo, rot=[0, 0, -30], espejo=True)
        punta_arma(m, 'right_arm', -4.9, 24, 1.2, 0.9, 2.0, oscuro, sangre, vivo, espejo=True)
    if n >= 3:
        # 3: alas de sangre que gotean y la corona de espinas
        piv, rot = [-1.5, 21, 2.8], [0, 0, 36]
        m.par('body', [-13.0, 20.4, 2.5], [11.5, 1.3, 0.6], bisel(oscuro, 0.3), rot=rot, piv=piv)
        for x, largo in ((-3.6, 5.0), (-5.6, 7.6), (-7.6, 6.2), (-9.6, 8.8), (-11.6, 6.4), (-13.0, 3.6)):
            m.par('body', [x, 20.5 - largo, 2.65], [2.0 if x > -13 else 1.4, largo, 0.3], gotea, rot=rot, piv=piv)
        piv2, rot2 = [-1.5, 17.5, 3.1], [0, 0, 4]
        m.par('body', [-10.5, 17.0, 2.9], [9.0, 1.1, 0.5], bisel(oscuro, 0.3), rot=rot2, piv=piv2)
        for x, largo in ((-3.6, 3.6), (-5.4, 5.4), (-7.2, 4.4), (-9.0, 6.0), (-10.5, 3.2)):
            m.par('body', [x, 17.1 - largo, 3.0], [1.8 if x > -10 else 1.5, largo, 0.3], gotea, rot=rot2, piv=piv2)
        for x, z, alto in ((-3.2, -3.4, 2.2), (-1.1, -3.6, 3.0), (1.1, -3.6, 3.0), (3.2, -3.4, 2.2), (-3.5, 0, 2.6), (3.5, 0, 2.6), (-2.0, 3.4, 2.0),
                           (2.0, 3.4, 2.0)):
            punta_arma(m, 'head', x, 31.8, z, 0.9, alto, oscuro, sangre, vivo)
        m.caja('head', [-4.3, 31.2, -4.3], [8.6, 0.8, 8.6], liso(oscuro))
        for o, t in (([-4.35, 28.6, -1.4], [0.2, 2.6, 0.5]), ([4.15, 29.4, 1.0], [0.2, 1.8, 0.5]), ([-1.2, 29.0, -4.4], [0.5, 2.2, 0.2]),
                     ([2.6, 29.8, -4.4], [0.5, 1.4, 0.2])):
            m.caja('head', o, t, liso(vivo))
    m.guardar()


# ============================================================================================== Nulo (vacío)
def nulo(n):
    m = Marca('nulo', n)
    vacio, morado, estrella, luz, ojos = (12, 10, 24), (52, 22, 96), (240, 236, 255), (206, 110, 255), (240, 214, 255)

    def noche(face, x, y, w, h):
        if (x * 7 + y * 13) % 23 == 0:
            return estrella
        if (x * 5 + y * 3) % 17 == 0:
            return (150, 110, 230)
        return mix(vacio, morado, 0.6 * y / max(1, h - 1))
    # 1: manos de vacío y motas moradas flotando alrededor
    m.par('right_arm', [-8.2, 12, -2.2], [4.4, 3.6, 4.4], noche)
    for x, y, z, t in ((-9.8, 20, -1, 0.7), (-10.4, 26, 1, 0.5), (9.9, 23, 0.5, 0.6), (9.2, 28.5, -1, 0.5), (-6.8, 31, 2.5, 0.5), (6.5, 17, 2.8, 0.6)):
        faro(m, 'body', [x, y, z], [t, t, t], luz)
    if n >= 2:
        # 2: piel de noche estrellada en brazos, torso y piernas, y pedazos de vacío flotando sobre los hombros
        m.par('right_arm', [-8.2, 15.6, -2.2], [4.4, 8.6, 4.4], noche)
        m.caja('body', [-4.2, 12, -2.2], [8.4, 12.2, 4.4], noche)
        m.par('right_leg', [-4.15, 0, -2.15], [4.2, 5.4, 4.3], noche)
        m.caja('body', [-8.8, 26.6, -0.9], [1.8, 1.8, 1.8], noche, rot=[20, 30, 45], piv=[-7.9, 27.5, 0])
        m.caja('body', [7.2, 27.8, -0.4], [1.4, 1.4, 1.4], noche, rot=[40, 10, 30], piv=[7.9, 28.5, 0.3])
        m.caja('body', [-7.0, 30.2, 1.2], [1.0, 1.0, 1.0], noche, rot=[10, 45, 20], piv=[-6.5, 30.7, 1.7])
    if n >= 3:
        # 3: sin cara: la cabeza es vacío con dos rendijas de luz; un aro roto de pedazos sobre ella y la capa hecha jirones
        import math
        m.caja('head', [-4.3, 23.8, -4.3], [8.6, 8.6, 8.6], noche)
        faro(m, 'head', [-2.9, 26.0, -4.45], [1.0, 2.8, 0.2], ojos)
        faro(m, 'head', [1.9, 26.0, -4.45], [1.0, 2.8, 0.2], ojos)
        for k in range(7):
            a = math.radians(k * 51.4 + 12)
            x, z, t = 6.4 * math.cos(a), 6.4 * math.sin(a), (1.5, 0.9, 1.2)[k % 3]
            y = 33.2 + (k % 2) * 0.9
            m.caja('head', [x - t / 2, y, z - t / 2], [t, t, t], noche, rot=[k * 17, k * 40, 45], piv=[x, y + t / 2, z])
            if k % 2 == 0:
                m.luz('head', [x * 0.82 - 0.25, y + 1.4, z * 0.82 - 0.25], [0.5, 0.5, 0.5], liso(luz))
        capa(m, (44, 20, 86), vacio, tiras=(19, 13, 21, 11, 18, 15))
    m.guardar()


# ============================================================================================== Ignar (magma)
def ignar(n):
    m = Marca('ignar', n)
    roca, roca2, naranja, amarillo, rojo = (60, 46, 46), (36, 28, 30), (255, 122, 24), (255, 212, 84), (206, 52, 20)

    def grietas(face, x, y, w, h):
        if (x * 3 + y * 5) % 11 == 0 or (x + y * 2) % 9 == 0:
            return naranja if (x + y) % 2 == 0 else rojo
        return roca if (x * 7 + y) % 5 else roca2
    # 1: brasas en el pelo y chispas en los hombros
    m.caja('head', [-3.2, 31.9, -3.2], [6.4, 0.35, 6.4], liso(roca2))
    for x, z, alto in ((-2.2, -1.6, 1.6), (0.5, 0.9, 2.3), (2.2, -2.0, 1.4), (-0.8, -2.8, 1.2)):
        punta_arma(m, 'head', x, 32.1, z, 1.1, alto, rojo, naranja, amarillo, luz=True)
    m.par('right_arm', [-7.0, 24, -1.2], [1.0, 0.5, 1.0], liso(naranja), luz=True)
    m.par('right_arm', [-5.4, 24, 0.6], [0.7, 0.4, 0.7], liso(amarillo), luz=True)
    if n >= 2:
        # 2: piel de roca caliente: antebrazos, hombros y pecho de piedra con grietas de magma que brillan
        m.par('right_arm', [-8.25, 12, -2.25], [4.5, 6.4, 4.5], grietas)
        m.par('right_arm', [-8.8, 21.2, -2.8], [5.0, 3.6, 5.6], grietas)
        m.par('right_arm', [-8.4, 24.7, -1.8], [2.6, 1.3, 3.4], liso(roca2))
        m.par('right_arm', [-8.4, 13.0, -0.3], [0.2, 4.6, 0.6], liso(naranja), luz=True)
        m.caja('body', [-4.25, 16, -2.45], [8.5, 8.1, 0.5], grietas)
        m.caja('body', [-4.25, 16, 1.95], [8.5, 8.1, 0.5], grietas)
        for o, t in (([-0.3, 16.6, -2.6], [0.6, 6.6, 0.15]), ([-2.8, 20.4, -2.6], [2.6, 0.5, 0.15]), ([0.3, 18.2, -2.6], [2.8, 0.5, 0.15]),
                     ([-3.4, 17.2, -2.6], [0.5, 3.2, 0.15])):
            m.luz('body', o, t, liso(naranja))
        faro(m, 'body', [-1.0, 20.6, -2.65], [2.0, 2.0, 0.2], amarillo)
    if n >= 3:
        # 3: cuernos de magma, ceño de roca, ojos encendidos, llama entre los cuernos y picos al rojo en la espalda
        m.par('head', [-6.8, 29.2, -1.3], [2.8, 2.4, 2.6], grietas)
        m.par('head', [-7.6, 31.0, -1.0], [2.0, 3.6, 2.0], punta(roca, rojo), rot=[0, 0, 8], piv=[-6.6, 31, 0])
        m.par('head', [-7.0, 34.2, -0.7], [1.4, 3.0, 1.4], punta(rojo, naranja), rot=[0, 0, 24], piv=[-6.3, 34.2, 0])
        m.par('head', [-7.05, 35.6, -0.75], [1.5, 1.7, 1.5], liso(amarillo), rot=[0, 0, 24], piv=[-6.3, 34.2, 0], luz=True)
        m.caja('head', [-4.35, 28.8, -4.6], [8.7, 1.5, 1.0], grietas)
        m.par('head', [-3.2, 27, -4.15], [1.8, 0.9, 0.2], liso(amarillo), luz=True)
        punta_arma(m, 'head', 0, 32.1, -0.4, 1.8, 3.8, rojo, naranja, amarillo, luz=True)
        for y, largo in ((22.4, 3.4), (19.4, 4.4), (16.4, 3.6), (13.6, 2.4)):
            m.caja('body', [-0.9, y, 2.2], [1.8, 1.8, largo * 0.6], grietas)
            m.caja('body', [-0.5, y + 0.4, 2.2 + largo * 0.6], [1.0, 1.0, largo * 0.4], liso(naranja))
            m.luz('body', [-0.55, y + 0.35, 2.2 + largo * 0.6], [1.1, 1.1, largo * 0.4 + 0.05], liso(naranja))
    m.guardar()


DIOSES = [poseidon, thor, anubis, quetzalcoatl, lithara, zeus, hades, odin, ra, nivara, atenea, ares, hermes, loki, hela,
          morvek, zumbra, oor, resonna, aevum, ferrox, mirelle, sangrel, nulo, ignar]


def estatuas():
    """Las imágenes de la ventana: cada dios como estatua con su marca (3 niveles, textures/gui/estatua/<dios>_<n>.png, 288x384 con
    fondo transparente) y su busto para la tira de arriba (textures/gui/busto/<dios>.png, 66x66). Usa el visor del Core
    (/home/claude/visor.sh): si no está, no hace nada."""
    import subprocess
    import tempfile
    from PIL import Image
    visor = os.environ.get('VISOR', '/home/claude/visor.sh')
    if not os.path.exists(visor):
        print('sin visor: no se hicieron las estatuas')
        return
    d = tempfile.mkdtemp()
    os.environ['MANIQUI'] = d
    for dios in DIOSES:
        for nivel in (1, 2, 3):
            dios(nivel)
    del os.environ['MANIQUI']
    for sub in ('estatua', 'busto'):
        os.makedirs(os.path.join(A, 'textures', 'gui', sub), exist_ok=True)
    for dios in DIOSES:
        for nivel in (1, 2, 3):
            n = f'{dios.__name__}_{nivel}'
            sal = os.path.join(d, n + '_v.png')
            subprocess.run([visor, n, os.path.join(d, n + '.png'), sal, 'idle@0@22'], check=True, capture_output=True,
                           env=dict(os.environ, R=d, W='288', H='384', ESC='118', CLAVE='si'))
            img = Image.open(sal).convert('RGBA').crop((0, 0, 288, 384))
            px = img.load()
            for y in range(384):
                for x in range(288):
                    r, g, b, _ = px[x, y]
                    if r > 200 and g < 60 and b > 200:
                        px[x, y] = (0, 0, 0, 0)
            img.save(os.path.join(A, 'textures', 'gui', 'estatua', n + '.png'))
            if nivel == 3:
                caja = img.getbbox()
                cx = (caja[0] + caja[2]) // 2
                lado = 132
                arriba = max(0, caja[1] - 4)
                img.crop((cx - lado // 2, arriba, cx + lado // 2, arriba + lado)).resize((66, 66), Image.LANCZOS).save(
                    os.path.join(A, 'textures', 'gui', 'busto', dios.__name__ + '.png'))
    print('estatuas listas:', len(DIOSES) * 3)


if __name__ == '__main__':
    for d in DIOSES:
        for nivel in (1, 2, 3):
            d(nivel)
    print('marcas listas:', len(DIOSES) * 3)
    if 'estatuas' in sys.argv:
        estatuas()
