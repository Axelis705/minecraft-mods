"""Cómo se sostiene el celular en cada postura. Para cada una se elige a dónde va la mano, dónde queda el centro del celular y hacia dónde
miran su parte de arriba y su pantalla (en el modelo del jugador: y hacia abajo, el frente es -z, +x es la izquierda del jugador); de ahí
sale el «display» del modelo. Los blancos de las manos son los mismos de PhonePoses.java.
Uso: python3 posturas.py salida.png  (dibuja todas) · assets.py importa display()."""
import math, os, sys
import numpy as np
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import hand
from java_check import aim_java

HOMBRO = (-5, 2, 0)


def uni(v):
    v = np.array(v, float)
    return v / np.linalg.norm(v)


def brazo(mano, palma, right=True):
    p = HOMBRO if right else (5, 2, 0)
    return aim_java(right, mano[0] - p[0], mano[1] - p[1], mano[2] - p[2], *palma)


G = math.radians
# nombre: (rotación del brazo derecho, del izquierdo, centro del celular, arriba, pantalla, escala)
def inclinado(grados, giro=0):
    """Celular parado e inclinado hacia atrás (la pantalla mira a la cara); giro: 90 = acostado."""
    a = G(grados)
    up, n = np.array([0, -math.cos(a), -math.sin(a)]), np.array([0, -math.sin(a), math.cos(a)])
    if giro:
        x = np.cross(up, n)
        g = G(giro)
        up = math.cos(g) * up + math.sin(g) * x
    return up, n


def posturas():
    P = {}
    up, n = inclinado(32)
    P["lit"] = (brazo((-2.4, 6.6, -7.8), (1, -.9, 0)), brazo((1.9, 5.6, -7.6), (-1, -.5, 0), False), (-1.5, 2.6, -9.0), up, n, .5)
    up, n = inclinado(4)
    P["photo"] = (brazo((-3.0, -0.4, -9), (1, -.6, 0)), brazo((2.2, -0.6, -8.6), (-1, -.4, 0), False), (-.6, -4.6, -10.0), up, n, .5)
    up, n = inclinado(32, 90)
    P["game"] = (brazo((-3.7, 5.0, -8), (1, -.7, 0)), brazo((3.7, 5.0, -8), (-1, -.7, 0), False), (0, 3.4, -9.0), up, n, .5)
    up, n = inclinado(6)
    P["flash"] = (brazo((-5, 2, -9), (.4, -1, 0)), (0, 0, 0), (-4.9, -1.9, -9.6), up, n, .5)
    up = uni((0, -.62, -.78))
    n0 = uni(np.cross(np.array([1, 0, 0]), up)); n0 = -n0 if n0[1] > 0 else n0
    x0 = np.cross(up, n0); g = G(38)
    n = math.cos(g) * n0 + math.sin(g) * np.array([1, 0, 0]); n = uni(n - up * (n @ up))
    P["base"] = ((-math.pi / 10, 0, 0), (0, 0, 0), (-5.6, 10.0, -6.4), up, n, .45)
    up = uni((0, -.9, .43))
    n = np.array((1, 0, -.12)); n = uni(n - up * (n @ up))
    P["ear"] = (brazo((-7.3, -6.5, -3.2), (1, .2, -.3)), (0, 0, 0), (-4.8, -2.6, -1.8), up, n, .5)
    return P


def resolver(rot_brazo, centro, up, n, esc):
    up, n = uni(up), uni(n)
    D = np.eye(4)
    D[:3, 0], D[:3, 1], D[:3, 2] = np.cross(up, n), up, n
    D[:3, 3] = np.array(centro, float) / 16
    A = hand.chain(rot_brazo, (0, 0, 0), (0, 0, 0), 1)
    Q = np.linalg.inv(A) @ D
    R = Q[:3, :3]                                  # Rx · Ry · Rz
    ry = math.asin(max(-1, min(1, R[0, 2])))
    rx = math.atan2(-R[1, 2], R[2, 2])
    rz = math.atan2(-R[0, 1], R[0, 0])
    r = [round(math.degrees(v), 2) for v in (rx, ry, rz)]
    t = [round(float(v) * 16, 3) for v in Q[:3, 3]]
    return {"rotation": r, "translation": t, "scale": [esc] * 3}


def display(nombre):
    ar, al, c, up, n, e = posturas()[nombre]
    return resolver(ar, c, up, n, e)


if __name__ == "__main__":
    import render_pose as rp
    from PIL import Image
    tiles = []
    for k, scr in (("lit", "messages"), ("photo", "camera"), ("game", "home"), ("flash", "flash"), ("base", "lock")):
        ar, al, c, up, n, e = posturas()[k]
        d = resolver(ar, c, up, n, e)
        print(k, d, [round(v, 3) for v in ar])
        assert max(abs(v) for v in d["translation"]) < 80
        rp.disp = d
        q = rp.player(ar, al, head=(.35 if k in ("lit", "game") else 0, 0, 0), screen=scr)
        tiles.append(np.concatenate([rp.render(q, y, 8) for y in (0, 40, 90, 150)], 0))
    Image.fromarray(np.concatenate(tiles, 1)).resize((1300, 1040)).save(sys.argv[1])
