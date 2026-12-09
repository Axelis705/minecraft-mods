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
        self.c = Creature(f'geometry.divine_pacts.{self.nombre}', 128, 128, seed=sum(map(ord, dios)) + nivel)
        self.c.bone('head', [0, 24, 0])
        self.c.bone('body', [0, 24, 0])
        self.c.bone('right_arm', [-5, 22, 0])
        self.c.bone('left_arm', [5, 22, 0])
        self.luces = {}

    def caja(self, hueso, o, s, pintar, rot=None, piv=None, inflar=0):
        self.c.part(hueso, o, s, pintar, inflate=inflar, rotation=rot, pivot=piv)

    def luz(self, padre, o, s, pintar, rot=None, piv=None):
        """Una pieza que brilla (va en un hueso hijo de esa parte)."""
        n = padre + '_luz'
        if n not in self.luces:
            pivote = {'head': [0, 24, 0], 'body': [0, 24, 0], 'right_arm': [-5, 22, 0], 'left_arm': [5, 22, 0]}[padre]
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
            self.caja('body', [-4, 0, -2], [3.9, 12, 4], piedra(p3))
            self.caja('body', [0.1, 0, -2], [3.9, 12, 4], piedra(p3))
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


# ---------------------------------------------------------------------------------------------- Poseidón
def poseidon(n):
    m = Marca('poseidon', n)
    piel, osc, claro, aleta = (46, 150, 170), (22, 92, 116), (120, 226, 230), (70, 196, 214)
    # 1: branquias a los lados del cuello y aletas chicas donde irían las orejas
    for z in (-1.6, -0.2, 1.2):
        m.par('head', [-4.25, 24.4, z], [0.3, 2.4, 0.7], liso(osc))
    m.par('head', [-5.6, 27.2, 0.2], [1.6, 2.6, 0.4], punta(piel, claro), rot=[0, 25, 0], piv=[-4, 28, 0.4])
    if n >= 2:
        # 2: escamas en los hombros y una aleta en cada antebrazo
        m.par('right_arm', [-8.3, 21.2, -2.3], [4.6, 3.1, 4.6], rayas(piel, osc, 1))
        m.par('right_arm', [-9.8, 13, -0.2], [1.8, 6.5, 0.4], punta(osc, aleta))
        m.caja('body', [-4.3, 20.5, -2.3], [8.6, 1.2, 4.6], rayas(piel, osc, 1, True))
    if n >= 3:
        # 3: aleta en la espalda, corona de coral y el tridente que brilla en el pecho
        m.caja('body', [-0.25, 13.5, 2], [0.5, 10, 2.6], punta(osc, aleta))
        m.caja('body', [-0.25, 15, 4.4], [0.5, 6, 1.2], punta(osc, claro))
        for x, alto in ((-3.4, 2.2), (-1.7, 3.2), (0, 4.2), (1.7, 3.2), (3.4, 2.2)):
            m.caja('head', [x - 0.45, 32, -3.9], [0.9, alto, 0.9], punta((226, 110, 96), (255, 196, 170)))
        m.caja('head', [-4.2, 31.4, -4.2], [8.4, 0.8, 8.4], bisel((226, 110, 96)))
        m.luz('body', [-0.3, 17, -2.45], [0.6, 5, 0.3], liso(claro))
        m.luz('body', [-1.7, 20, -2.45], [3.4, 0.6, 0.3], liso(claro))
        m.luz('body', [-1.7, 20, -2.45], [0.6, 2.2, 0.3], liso(claro))
        m.luz('body', [1.1, 20, -2.45], [0.6, 2.2, 0.3], liso(claro))
    m.guardar()


# ---------------------------------------------------------------------------------------------- Thor
def thor(n):
    m = Marca('thor', n)
    cuero, acero, oro, rojo, chispa = (104, 66, 40), (168, 176, 188), (236, 196, 84), (176, 34, 38), (255, 244, 170)
    # 1: brazales de cuero con remaches y cinturón con hebilla de runa
    m.par('right_arm', [-8.3, 12.4, -2.3], [4.6, 4, 4.6], bisel(cuero))
    m.par('right_arm', [-8.45, 14.8, -2.45], [4.9, 0.8, 4.9], liso(acero))
    m.caja('body', [-4.3, 12, -2.3], [8.6, 1.8, 4.6], bisel(cuero))
    m.caja('body', [-1.2, 11.8, -2.6], [2.4, 2.2, 0.5], bisel(oro))
    if n >= 2:
        # 2: casco con alas y capa roja
        m.caja('head', [-4.35, 30.6, -4.35], [8.7, 1.9, 8.7], bisel(acero))
        m.caja('head', [-0.5, 28.6, -4.45], [1.0, 2.2, 0.5], liso(acero))
        m.par('head', [-5.3, 30.4, -1.4], [0.6, 5.2, 3.2], punta((214, 220, 228), (255, 255, 255)), rot=[-18, 0, 0], piv=[-4.6, 31, 0])
        m.caja('body', [-4, 3.5, 2.15], [8, 20.5, 0.5], punta((120, 20, 26), rojo))
        m.par('body', [-4.9, 22.4, 1.2], [1.8, 1.8, 1.8], bisel(oro))
    if n >= 3:
        # 3: hombreras, el martillo a la espalda y las runas encendidas
        m.par('right_arm', [-8.7, 21.4, -2.7], [5.2, 3.2, 5.4], bisel(acero))
        m.caja('body', [-0.5, 12, 2.7], [1.0, 10, 0.9], bisel(cuero), rot=[0, 0, 20], piv=[0, 18, 3.1])
        m.caja('body', [-2.6, 20.5, 2.5], [5.2, 3.4, 2.4], bisel((128, 134, 146)), rot=[0, 0, 20], piv=[0, 18, 3.1])
        m.luz('body', [-0.5, 12.4, -2.7], [1.0, 1.0, 0.3], liso(chispa))
        m.par('right_arm', [-8.5, 13.2, -0.5], [0.25, 1.0, 1.0], liso(chispa), luz=True)
        m.luz('head', [-0.4, 31.2, -4.5], [0.8, 0.8, 0.3], liso(chispa))
    m.guardar()


# ---------------------------------------------------------------------------------------------- Anubis
def anubis(n):
    m = Marca('anubis', n)
    oro, azul, negro, gris, luz = (232, 186, 70), (38, 92, 170), (26, 24, 30), (60, 56, 66), (120, 236, 220)
    # 1: collar ancho de oro y lapislázuli
    m.caja('body', [-4.5, 21.2, -2.55], [9, 2.9, 5.1], rayas(oro, azul, 1))
    m.caja('body', [-3.4, 19.9, -2.5], [6.8, 1.4, 0.5], rayas(oro, azul, 1, True))
    if n >= 2:
        # 2: orejas de chacal y brazaletes
        m.par('head', [-3.6, 32, -0.4], [2.0, 4.6, 1.0], punta(negro, gris), rot=[0, 0, -8], piv=[-2.6, 32, 0])
        m.par('head', [-3.1, 32.4, -0.55], [1.0, 3.2, 0.3], liso(oro), rot=[0, 0, -8], piv=[-2.6, 32, 0])
        m.par('right_arm', [-8.3, 19.5, -2.3], [4.6, 1.4, 4.6], bisel(oro))
        m.par('right_arm', [-8.3, 13, -2.3], [4.6, 1.2, 4.6], rayas(oro, azul, 1, True))
    if n >= 3:
        # 3: la máscara del chacal (capucha negra con hocico) y el anj que brilla en el pecho
        m.caja('head', [-4.3, 27.5, -4.3], [8.6, 4.8, 8.6], bisel(negro, 0.12))
        m.caja('head', [-1.5, 24.6, -7.4], [3.0, 2.6, 3.4], bisel(negro, 0.12))
        m.caja('head', [-0.6, 26.4, -7.6], [1.2, 0.8, 0.5], liso(gris))
        m.par('head', [-3.2, 28.6, -4.45], [2.0, 0.7, 0.3], liso(luz), luz=True)
        m.caja('head', [-4.45, 24.2, -1], [0.5, 4, 5.2], rayas(oro, azul, 1))
        m.caja('head', [3.95, 24.2, -1], [0.5, 4, 5.2], rayas(oro, azul, 1))
        m.luz('body', [-0.3, 13.6, -2.45], [0.6, 3.4, 0.3], liso(luz))
        m.luz('body', [-1.3, 16.4, -2.45], [2.6, 0.6, 0.3], liso(luz))
        m.luz('body', [-0.9, 17.4, -2.45], [0.5, 1.8, 0.3], liso(luz))
        m.luz('body', [0.4, 17.4, -2.45], [0.5, 1.8, 0.3], liso(luz))
        m.luz('body', [-0.9, 18.9, -2.45], [1.8, 0.5, 0.3], liso(luz))
    m.guardar()


# ---------------------------------------------------------------------------------------------- Quetzalcóatl
def quetzalcoatl(n):
    m = Marca('quetzalcoatl', n)
    verde, jade, rojo, oro, osc = (40, 170, 96), (88, 214, 170), (214, 60, 52), (236, 196, 84), (22, 96, 64)
    # 1: banda de oro con tres plumas y aretes de jade
    m.caja('head', [-4.3, 29, -4.3], [8.6, 1.4, 8.6], bisel(oro))
    for x, alto, col in ((-2, 3.6, verde), (0, 5, jade), (2, 3.6, verde)):
        m.caja('head', [x - 0.7, 30.4, -4.5], [1.4, alto, 0.4], pluma(col, rojo, osc))
    m.par('head', [-4.5, 24.6, -0.6], [0.6, 1.6, 1.2], bisel(jade))
    if n >= 2:
        # 2: plumas que cuelgan de los brazos (alas de serpiente emplumada) y pectoral de jade
        for i, (y, largo) in enumerate(((19.5, 4.5), (16.5, 5.5), (13.5, 6.5))):
            m.par('right_arm', [-8 - largo, y, -0.2 + i * 0.25], [largo, 2.2, 0.4],
                  lambda face, x, yy, w, h, k=i: mix(rojo, (verde, jade, verde)[k], min(1.0, (x if face != 'back' else w - 1 - x) / max(1, w - 1) * 1.5)),
                  rot=[0, 0, 18], piv=[-8, y + 1, 0])
        m.caja('body', [-3, 19, -2.5], [6, 3.4, 0.5], rayas(jade, oro, 1, True))
    if n >= 3:
        # 3: el gran penacho detrás de la cabeza y la cola de plumas
        for k, ang in enumerate((-54, -36, -18, 0, 18, 36, 54)):
            alto = 9 - abs(k - 3) * 0.9
            m.caja('head', [-1, 30, 4.1], [2, alto, 0.4], pluma((verde, jade)[k % 2], rojo, osc), rot=[-10, 0, ang], piv=[0, 29.5, 4.3])
        m.caja('head', [-3, 27.5, 4], [6, 3, 0.6], bisel(oro))
        for k, ang in enumerate((-22, 0, 22)):
            m.caja('body', [-1.1, 2, 2.2], [2.2, 11, 0.4], pluma((jade, verde, jade)[k], rojo, osc), rot=[18, 0, ang], piv=[0, 13, 2.2])
        m.luz('body', [-0.8, 19.9, -2.6], [1.6, 1.6, 0.3], liso((190, 255, 220)))
    m.guardar()


# ---------------------------------------------------------------------------------------------- Lithara
def lithara(n):
    m = Marca('lithara', n)
    cri, claro, osc, roca, luz = (150, 110, 236), (224, 204, 255), (86, 56, 170), (92, 88, 104), (236, 214, 255)

    def cristal(hueso, x, y, z, ancho, alto, rot, espejo=True):
        """Un cristal con punta: base gruesa y punta delgada, girados juntos."""
        piv = [x, y, z]
        o1, s1 = [x - ancho / 2, y, z - ancho / 2], [ancho, alto * 0.6, ancho]
        o2, s2 = [x - ancho * 0.3, y + alto * 0.6, z - ancho * 0.3], [ancho * 0.6, alto * 0.4, ancho * 0.6]
        if espejo:
            m.par(hueso, o1, s1, punta(osc, cri), rot=rot, piv=piv)
            m.par(hueso, o2, s2, punta(cri, claro), rot=rot, piv=piv)
        else:
            m.caja(hueso, o1, s1, punta(osc, cri), rot=rot, piv=piv)
            m.caja(hueso, o2, s2, punta(cri, claro), rot=rot, piv=piv)

    # 1: vetas de cristal en los brazos y un cristal chico en el hombro derecho
    m.par('right_arm', [-8.15, 14, -1], [0.3, 6, 0.6], liso(cri))
    m.par('right_arm', [-8.15, 17, 0.4], [0.3, 4, 0.6], liso(osc))
    cristal('right_arm', -6.6, 23.6, 0, 1.4, 3.0, [0, 0, 18], espejo=False)
    if n >= 2:
        # 2: racimos de amatista en los dos hombros y en la espalda, sobre roca
        m.par('right_arm', [-8.3, 22, -2.3], [4.6, 2.3, 4.6], bisel(roca))
        cristal('right_arm', -7.4, 23.8, -0.8, 1.6, 4.2, [8, 0, 28])
        cristal('right_arm', -5.4, 23.8, 1.0, 1.2, 2.6, [-12, 0, 6])
        cristal('body', -1.8, 19, 2.4, 1.4, 4.0, [-50, 0, 12])
        cristal('body', 0, 21, 2.4, 1.6, 5.0, [-42, 0, 0], espejo=False)
    if n >= 3:
        # 3: corona de cristales y el núcleo que late en el pecho
        for x, alto, rz in ((-3.2, 3.0, 20), (-1.7, 4.4, 9), (0, 5.6, 0), (1.7, 4.4, -9), (3.2, 3.0, -20)):
            cristal('head', x, 31.6, -2.6, 1.3, alto, [-8, 0, rz], espejo=False)
        m.caja('head', [-4.25, 30.6, -4.25], [8.5, 1.1, 8.5], bisel(roca))
        m.caja('body', [-1.9, 16.6, -2.75], [3.8, 3.8, 0.6], bisel(roca))
        m.luz('body', [-1.1, 17.4, -2.95], [2.2, 2.2, 0.5], punta(cri, luz))
        m.par('right_arm', [-8.25, 14, -1], [0.3, 6, 0.6], liso(luz), luz=True)
    m.guardar()


# ---------------------------------------------------------------------------------------------- Zeus
def zeus(n):
    m = Marca('zeus', n)
    oro, blanco, nube, rayo, hoja = (236, 196, 84), (238, 238, 232), (214, 222, 236), (255, 250, 190), (196, 160, 60)
    # 1: corona de laurel de oro
    m.caja('head', [-4.3, 29.4, -4.3], [8.6, 1.0, 8.6], bisel(oro))
    for x in (-3.6, -2.0, 1.2, 2.8):
        m.caja('head', [x, 30.2, -4.45], [0.8, 1.6, 0.4], punta(hoja, oro), rot=[0, 0, 18 if x < 0 else -18], piv=[x + 0.4, 30.2, -4.3])
    if n >= 2:
        # 2: la banda de la toga cruzada al pecho, broche y brazaletes
        m.caja('body', [-4.25, 17, -2.3], [8.5, 2.6, 4.6], bisel(blanco, 0.1), rot=[0, 0, -32], piv=[0, 18.3, 0])
        m.caja('body', [2.6, 21.2, -2.7], [1.8, 1.8, 0.6], bisel(oro))
        m.par('right_arm', [-8.3, 13, -2.3], [4.6, 1.6, 4.6], bisel(oro))
    if n >= 3:
        # 3: nubes de tormenta en los hombros y rayos que brillan
        m.par('right_arm', [-9.4, 22.2, -3], [6, 2.6, 6], bisel(nube, 0.15))
        m.par('right_arm', [-8.4, 24.4, -2], [4, 1.6, 4], liso(nube))
        m.par('right_arm', [-8.9, 16.8, -0.3], [0.7, 5.4, 0.6], liso(rayo), rot=[0, 0, 14], piv=[-8.5, 22, 0], luz=True)
        m.par('right_arm', [-9.9, 14.6, -0.3], [0.7, 3.6, 0.6], liso(rayo), rot=[0, 0, -22], piv=[-9.5, 18, 0], luz=True)
        m.par('head', [-3.2, 27, -4.12], [2.0, 1.0, 0.2], liso((255, 255, 255)), luz=True)
    m.guardar()


# ---------------------------------------------------------------------------------------------- Hades
def hades(n):
    m = Marca('hades', n)
    negro, gris, hueso, llama, llama2 = (30, 28, 38), (70, 66, 82), (214, 206, 184), (90, 200, 255), (200, 240, 255)
    # 1: grilletes de hierro negro con un eslabón colgando
    m.par('right_arm', [-8.3, 12.6, -2.3], [4.6, 1.8, 4.6], bisel(gris))
    m.par('right_arm', [-8.6, 10.4, -0.5], [0.6, 2.4, 1.0], liso(negro))
    if n >= 2:
        # 2: corona de puntas negras y manto oscuro
        m.caja('head', [-4.3, 30.4, -4.3], [8.6, 1.4, 8.6], bisel(negro, 0.15))
        for x in (-3.6, -1.8, 0, 1.8, 3.6):
            m.caja('head', [x - 0.45, 31.8, -4.2], [0.9, 2.4 + (1.2 if x == 0 else 0), 0.9], punta(negro, gris))
        m.caja('body', [-4.2, 2.5, 2.1], [8.4, 21.5, 0.5], punta((16, 14, 22), (52, 44, 70)))
        m.par('body', [-4.8, 21.8, -2.6], [2.0, 2.4, 5.2], bisel(negro, 0.15))
    if n >= 3:
        # 3: llamas azules en los hombros y una calavera en el cinto
        for dx, alto in ((-7.4, 3.4), (-6.0, 4.8), (-4.8, 3.0)):
            m.par('right_arm', [dx, 24, -0.6], [1.0, alto, 1.2], punta(llama, llama2), luz=True)
        m.caja('body', [-4.3, 12, -2.3], [8.6, 1.6, 4.6], bisel(negro, 0.15))
        m.caja('body', [-1.3, 11.4, -2.8], [2.6, 2.6, 0.7], bisel(hueso))
        m.luz('body', [-0.9, 12.6, -2.9], [0.6, 0.6, 0.2], liso(llama))
        m.luz('body', [0.3, 12.6, -2.9], [0.6, 0.6, 0.2], liso(llama))
    m.guardar()


# ---------------------------------------------------------------------------------------------- Odín
def odin(n):
    m = Marca('odin', n)
    cuero, gris, azul, pluma_, runa = (60, 44, 34), (186, 190, 198), (44, 62, 108), (26, 26, 34), (150, 220, 255)
    # 1: el parche del ojo que entregó
    m.caja('head', [-3.4, 26.4, -4.25], [2.6, 2.2, 0.3], bisel(cuero))
    m.caja('head', [-4.2, 28.2, -4.2], [8.4, 0.5, 8.4], liso(cuero))
    if n >= 2:
        # 2: sombrero de ala ancha y barba gris
        m.caja('head', [-7, 31.2, -7], [14, 0.9, 14], bisel(azul, 0.12))
        m.caja('head', [-4.2, 32, -4.2], [8.4, 3.2, 8.4], bisel(azul, 0.12))
        m.caja('head', [-2.6, 34.8, -2.6], [5.2, 1.8, 5.2], liso(azul))
        m.caja('head', [-3.2, 21.6, -4.5], [6.4, 3.0, 1.2], punta((150, 154, 162), gris))
        m.caja('head', [-1.8, 19.6, -4.4], [3.6, 2.0, 1.0], liso(gris))
    if n >= 3:
        # 3: Hugin y Munin en los hombros, el manto y la runa del ojo encendida
        for lado in (-1, 1):
            hueso = 'right_arm' if lado < 0 else 'left_arm'
            x = -7.4 if lado < 0 else 4.6
            m.caja(hueso, [x, 24, -1.6], [2.8, 2.6, 3.6], bisel(pluma_, 0.2))
            m.caja(hueso, [x + 0.5, 26.2, -2.6], [1.8, 1.8, 2.0], liso(pluma_))
            m.caja(hueso, [x + 1.0, 26.6, -3.6], [0.8, 0.6, 1.0], liso((220, 180, 70)))
            m.caja(hueso, [x + 0.6, 24.4, 2.0], [1.6, 0.8, 2.4], liso(pluma_), rot=[-20, 0, 0], piv=[x + 1.4, 25, 2])
        m.caja('body', [-4.2, 3, 2.1], [8.4, 21, 0.5], punta((24, 34, 66), azul))
        m.luz('head', [-2.5, 27.0, -4.45], [0.8, 1.2, 0.2], liso(runa))
    m.guardar()


# ---------------------------------------------------------------------------------------------- Ra
def ra(n):
    m = Marca('ra', n)
    oro, azul, rojo, sol, sol2 = (236, 190, 70), (34, 84, 170), (206, 70, 40), (255, 214, 90), (255, 246, 190)
    # 1: el ojo de Ra pintado y un brazal de oro
    m.par('head', [-4.25, 26.2, -4.25], [1.2, 0.5, 0.3], liso(azul))
    m.par('head', [-4.25, 24.8, -4.25], [0.5, 1.5, 0.3], liso(azul))
    m.par('right_arm', [-8.3, 18.5, -2.3], [4.6, 2.0, 4.6], rayas(oro, rojo, 1))
    if n >= 2:
        # 2: el tocado de rayas (nemes) y el pectoral
        m.caja('head', [-4.35, 28.6, -4.35], [8.7, 3.8, 8.7], rayas(oro, azul, 1, True))
        m.par('head', [-5.0, 22.2, -2.4], [1.4, 7.0, 4.6], rayas(oro, azul, 1))
        m.caja('body', [-4.4, 21.4, -2.5], [8.8, 2.8, 5.0], rayas(oro, rojo, 1, True))
    if n >= 3:
        # 3: el disco solar sobre la cabeza y alas de halcón de oro en los hombros
        m.luz('head', [-2.4, 33.4, -0.4], [4.8, 4.8, 0.8], punta(sol, sol2))
        m.caja('head', [-3.0, 32.6, -0.5], [1.0, 3.4, 1.0], bisel(oro), rot=[0, 0, 24], piv=[-2.5, 32.6, 0])
        m.caja('head', [2.0, 32.6, -0.5], [1.0, 3.4, 1.0], bisel(oro), rot=[0, 0, -24], piv=[2.5, 32.6, 0])
        for i, (largo, ang) in enumerate(((6.5, 24), (5.5, 4), (4.5, -16))):
            m.par('right_arm', [-8 - largo, 22.4 - i * 0.2, 1.2 + i * 0.3], [largo, 1.8, 0.4], punta(rojo, oro) if i == 1 else punta(azul, oro),
                  rot=[0, 0, ang], piv=[-8, 23, 1.4])
        m.luz('body', [-0.9, 16.2, -2.6], [1.8, 1.8, 0.3], liso(sol2))
    m.guardar()


# ---------------------------------------------------------------------------------------------- Nivara
def nivara(n):
    m = Marca('nivara', n)
    hielo, claro, osc, nieve, luz = (150, 214, 244), (232, 248, 255), (84, 150, 206), (240, 246, 252), (214, 244, 255)

    def carambano(hueso, x, y, z, ancho, alto, rot, espejo=True, abajo=False):
        piv = [x, y, z]
        s = -1 if abajo else 1
        o1 = [x - ancho / 2, y if not abajo else y - alto * 0.6, z - ancho / 2]
        o2 = [x - ancho * 0.3, y + alto * 0.6 if not abajo else y - alto, z - ancho * 0.3]
        s1, s2 = [ancho, alto * 0.6, ancho], [ancho * 0.6, alto * 0.4, ancho * 0.6]
        f = m.par if espejo else m.caja
        f(hueso, o1, s1, punta(osc, hielo) if s > 0 else punta(hielo, osc), rot=rot, piv=piv)
        f(hueso, o2, s2, punta(hielo, claro) if s > 0 else punta(claro, hielo), rot=rot, piv=piv)

    # 1: escarcha en los hombros y carámbanos chicos colgando
    m.par('right_arm', [-8.3, 22.4, -2.3], [4.6, 1.9, 4.6], bisel(nieve, 0.1))
    carambano('right_arm', -7.6, 22.4, 1.2, 0.9, 2.2, None, abajo=True)
    carambano('right_arm', -6.0, 22.4, -1.4, 0.7, 1.6, None, abajo=True)
    if n >= 2:
        # 2: diadema de hielo y brazales congelados
        m.caja('head', [-4.3, 29.6, -4.3], [8.6, 1.0, 8.6], bisel(hielo))
        for x, alto in ((-2.6, 2.4), (0, 3.6), (2.6, 2.4)):
            carambano('head', x, 30.4, -3.8, 1.0, alto, None, espejo=False)
        m.par('right_arm', [-8.3, 12.6, -2.3], [4.6, 3.2, 4.6], bisel(hielo))
        carambano('right_arm', -8.4, 14, 0, 0.9, 2.6, [0, 0, 60])
    if n >= 3:
        # 3: gran corona de hielo, capa de nieve y esquirlas que brillan en la espalda
        for x, alto, rz in ((-3.6, 3.4, 22), (-1.8, 4.8, 10), (1.8, 4.8, -10), (3.6, 3.4, -22)):
            carambano('head', x, 30.2, 2.6, 1.1, alto, [-10, 0, rz], espejo=False)
        m.caja('body', [-4.2, 4, 2.1], [8.4, 20, 0.5], punta((170, 200, 226), nieve))
        m.caja('body', [-4.6, 22, 1.6], [9.2, 2.2, 1.6], bisel(nieve, 0.1))
        for x, alto, rz in ((-3.4, 6, 34), (-1.6, 8, 14)):
            piv = [x, 17, 2.8]
            m.par('body', [x - 0.5, 17, 2.6], [1.0, alto, 0.5], punta(hielo, luz), rot=[-24, 0, rz], piv=piv, luz=False)
        m.luz('body', [-0.9, 17.4, -2.6], [1.8, 1.8, 0.3], liso(luz))
        m.luz('head', [-0.5, 30.4, -4.5], [1.0, 1.0, 0.3], liso(luz))
    m.guardar()


DIOSES = [poseidon, thor, anubis, quetzalcoatl, lithara, zeus, hades, odin, ra, nivara]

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
