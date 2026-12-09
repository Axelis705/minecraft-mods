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


DIOSES = [poseidon, thor, anubis, quetzalcoatl, lithara]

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
