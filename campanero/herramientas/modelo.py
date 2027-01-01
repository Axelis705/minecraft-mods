"""El Campanero de la Última Hora: modelo y texturas (una por fase). Uso: python3 herramientas/modelo.py

Un gigante encorvado que carga un yugo de madera; donde iría la cabeza cuelga una campana agrietada con una luz adentro. A la espalda
lleva la carátula rota de un reloj (cada hora que toca se enciende en ella) y su arma es la manecilla que le arrancó.
"""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from modelado import Escultor, mix, luz, fijo  # noqa: E402

AQUI = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(AQUI, "..", "src", "main", "resources", "assets", "campanero")

INDIGO, INDIGO_O, INDIGO_C = (38, 40, 74), (17, 17, 36), (70, 78, 128)
FORRO = (92, 34, 52)
ORO, ORO_O, ORO_C = (214, 160, 62), (118, 74, 26), (255, 226, 140)
BRONCE, BRONCE_O, BRONCE_C = (152, 98, 46), (70, 41, 24), (226, 168, 92)
PATINA, PATINA_O = (88, 142, 126), (44, 82, 80)
MADERA, MADERA_O, MADERA_C = (88, 58, 40), (44, 27, 22), (128, 90, 60)
PIEL, PIEL_O, PIEL_C = (122, 120, 134), (64, 62, 80), (172, 170, 180)
LUZ, LUZ_C, LUZ_O = (255, 196, 84), (255, 246, 206), (255, 138, 40)
FASE = 1
SUBE = 7


def rnd(x, y, s=0):
    n = (int(x) * 374761393 + int(y) * 668265263 + int(s) * 2147483647) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


def nube(x, y, s=0, esc=4.0):
    x, y = x / esc, y / esc
    i, j = math.floor(x), math.floor(y)
    f, g = x - i, y - j
    f, g = f * f * (3 - 2 * f), g * g * (3 - 2 * g)
    a = rnd(i, j, s) * (1 - f) + rnd(i + 1, j, s) * f
    b = rnd(i, j + 1, s) * (1 - f) + rnd(i + 1, j + 1, s) * f
    return a * (1 - g) + b * g


def lados(p):
    """Coordenadas para pintar según la cara: a lo ancho y a lo alto del modelo."""
    if p.cara in ("north", "south"):
        return p.x, p.y, p.ix, p.iy, p.nx, p.ny
    if p.cara in ("east", "west"):
        return p.z, p.y, p.iz, p.iy, p.nz, p.ny
    return p.x, p.z, p.ix, p.iz, p.nx, p.nz


def orilla(c, i, j, n, m, claro, oscuro, f=0.5):
    if n < 4 or m < 4:
        return c
    if j == m - 1 or i == 0:
        return mix(c, claro, f)
    if j == 0 or i == n - 1:
        return mix(c, oscuro, f)
    return c


# ---------------------------------------------------------------- materiales
def tela(dobleces=1.0, orla=None, semilla=0, base=INDIGO):
    """Tela pesada: dobleces a lo largo, sombra hacia abajo y una orla bordada. orla = altura (y del modelo) donde va el bordado."""
    def f(p):
        a, b, i, j, n, m = lados(p)
        d = math.sin(a * 1.15 * dobleces + 1.3 * nube(a, b, semilla, 6) * 3) * 0.5 + 0.5
        c = mix(INDIGO_O if base is INDIGO else luz(base, -0.45), base, 0.25 + 0.75 * d)
        if d > 0.86:
            c = mix(c, INDIGO_C if base is INDIGO else luz(base, 0.25), 0.55)
        c = mix(c, INDIGO_O, 0.35 * nube(a * 2, b, semilla + 3, 5))
        if orla is not None and p.cara not in ("up", "down"):
            h = b - orla
            if 0 <= h < 3:
                k = int(h * 2)
                if k in (0, 5):
                    c = ORO
                elif (int(a * 2 + 400) + k) % 4 == 0 or (int(a * 2 + 400) - k) % 4 == 0:
                    c = ORO_C
                else:
                    c = mix(INDIGO_O, ORO_O, 0.35)
                c = mix(c, ORO_O, 0.35 * nube(a, b, 8, 2))
        if FASE == 3 and nube(a, b, semilla + 21, 3) > 0.9:
            return fijo(mix(LUZ_O, c, 0.35))                                  # en la última fase la tela se quema por dentro
        return c
    return f


def rota(base, largo_y, semilla=0, diente=2.2, orla=True, cae=3.0, ancho=None):
    """Lámina de tela con la orilla de abajo desgarrada; la orla sigue el desgarro."""
    def f(p):
        a = p.x if p.nx > 2 else p.z
        corte = largo_y + cae * nube(a + 50, 3, semilla, 2.6) + diente * rnd(int(a * 2), 7, semilla) * 0.5
        if p.y < corte:
            return None
        if nube(a * 2 + 90, p.y * 2, semilla + 9, 3.2) > 0.9 and p.y < largo_y + 9:
            return None                                                      # agujeros cerca de la orilla
        c = base(p)
        h = p.y - corte
        if orla and h < 2.6:
            k = int(h * 2)
            c = ORO if k == 1 else ORO_C if (int(a * 2 + 400) + k) % 4 == 0 else mix(ORO_O, INDIGO_O, 0.5)
            if rnd(int(a * 2), k, semilla + 4) < 0.28:
                c = mix(INDIGO_O, ORO_O, 0.4)                                # hilo perdido
        elif h < 1:
            c = luz(c, -0.3)
        return c
    return f


def metal(base=BRONCE, osc=BRONCE_O, cla=BRONCE_C, patina=0.45, semilla=0, remaches=False):
    def f(p):
        a, b, i, j, n, m = lados(p)
        v = nube(a * 2, b * 2, semilla, 5)
        c = mix(osc, base, 0.45 + 0.55 * v)
        r = (a * 0.35 + b * 0.5 + semilla) % 7
        if r < 0.9:
            c = mix(c, cla, 0.45)                                             # reflejo en diagonal
        q = nube(a * 2 + 31, b * 2 + 7, semilla + 5, 4) + 0.25 * (1 - j / max(1, m - 1))
        if q > 1.12 - patina:
            c = mix(PATINA_O, PATINA, rnd(int(a * 2), int(b * 2), semilla))
        c = orilla(c, i, j, n, m, cla, osc, 0.6)
        if remaches and n > 8 and m > 4 and j in (1, m - 2) and i % 5 == 2:
            c = cla if j == m - 2 else osc
        return c
    return f


oro = metal(ORO, ORO_O, ORO_C, 0.08, 3)
oro_r = metal(ORO, ORO_O, ORO_C, 0.08, 5, True)


def madera(semilla=0, eje="x"):
    def f(p):
        a, b, i, j, n, m = lados(p)
        u, w = (a, b) if eje == "x" else (b, a)
        v = math.sin(w * 3.1 + 2.4 * nube(u, w * 3, semilla, 7)) * 0.5 + 0.5
        c = mix(MADERA_O, MADERA, 0.3 + 0.7 * v)
        if rnd(int(u * 0.6), int(w * 2), semilla) < 0.13:
            c = mix(c, MADERA_C, 0.7)
        if rnd(int(w * 2), int(u * 0.35), semilla + 2) < 0.09:
            c = luz(MADERA_O, -0.3)
        return orilla(c, i, j, n, m, MADERA_C, MADERA_O, 0.5)
    return f


def piel(semilla=0):
    """Piedra gris agrietada; por las grietas se ve la luz de la campana (más en cada fase)."""
    def f(p):
        a, b, i, j, n, m = lados(p)
        c = mix(PIEL_O, PIEL, 0.35 + 0.65 * nube(a * 2, b * 2, semilla, 4))
        c = orilla(c, i, j, n, m, PIEL_C, PIEL_O, 0.55)
        v = abs(nube(a * 2 + 13, b * 2, semilla + 7, 5) - 0.5)
        if v < 0.012 + 0.014 * FASE:
            return fijo(mix(LUZ_O, LUZ_C, rnd(int(a * 2), int(b * 2), 1))) if FASE > 1 else fijo(LUZ_O) if v < 0.014 else luz(PIEL_O, -0.3)
        return c
    return f


def campana(p):
    """Bronce viejo con relieves: franjas, un friso de llamas y puntos. La pátina escurre desde arriba."""
    a, b, i, j, n, m = lados(p)
    if p.cara == "down":
        r = math.hypot(p.x, p.z + 13)
        return luz(BRONCE_O, -0.35) if r > 7.6 else fijo(mix(LUZ_C, LUZ_O, min(1, r / 7.6)))
    ang = math.atan2(p.x, -(p.z + 13))
    c = mix(BRONCE_O, BRONCE, 0.4 + 0.6 * nube(ang * 9, b * 2, 2, 4))
    brillo = max(0.0, math.cos(ang - 0.75)) ** 6
    c = mix(c, BRONCE_C, 0.65 * brillo)
    c = mix(c, BRONCE_O, 0.5 * max(0.0, math.cos(ang + 2.0)) ** 2)
    y = b - 44
    t = ang * 9 / math.pi
    if 1.6 < y < 2.2 or 5.0 < y < 5.5 or 15.2 < y < 15.8:
        c = mix(c, ORO_C, 0.75)
    elif 2.2 <= y < 2.7 or 5.5 <= y < 6.0:
        c = mix(c, BRONCE_O, 0.7)
    elif 3.0 < y < 4.4 and abs((t * 1.5) % 1 - 0.5) < 0.2:
        c = ORO_C if y > 3.6 else ORO_O                                        # puntos
    elif 9.8 < y < 14.6:
        alto = 14.4 - 4.0 * abs(math.sin(t * math.pi * 0.75))
        if abs(y - alto) < 0.45:
            c = mix(ORO, ORO_C, brillo)                                        # friso de llamas
        elif y > alto:
            c = mix(c, BRONCE_O, 0.35)
    escurre = 6 * nube(ang * 7, 4, 11, 1.6)
    if b > 63.5 - escurre and nube(ang * 12, b * 1.4, 5, 2.5) > 0.38 or y < 1.6 and nube(ang * 14, b, 6, 2) > 0.66:
        c = mix(PATINA_O, PATINA, rnd(int(ang * 20), int(b * 2), 4))
    if FASE == 3:
        q = max(0.0, 1 - y / 9.0) + 0.5 * nube(ang * 8, b, 17, 3) - 0.25
        if q > 0.15:
            return fijo(mix(c, LUZ_O if q < 0.6 else LUZ, min(0.85, q)))      # al rojo vivo desde el labio
    return c


def brasa(c0=LUZ_C, c1=LUZ, c2=LUZ_O):
    def f(p):
        v = rnd(p.ix + p.iz * 3, p.iy, 2)
        return fijo(c0 if v > 0.6 else c1 if v > 0.18 else c2)
    return f


# ---------------------------------------------------------------- el cuerpo
def octagono(e, hueso, cx, y, cz, w, h, pintar, caras=None):
    """Un anillo de ocho lados: cuatro cajas cruzadas (un pelo distintas de alto, para que no parpadeen las tapas)."""
    k = w * 0.4142
    for n in range(4):
        d = 0.02 * n
        e.caja(hueso, [cx - w / 2, y - d, cz - k / 2], [w, h + 2 * d, k], pintar, rotation=[0, 45 * n, 0] if n else None, pivot=[cx, y, cz],
               caras=caras)


def armar():
    e = Escultor("geometry.campanero.campanero", seed=12, densidad=2, ruido=3)
    b = e.bone
    b("root", [0, 0, 0])
    b("hips", [0, 23, 0], "root")
    t0 = tela(1, None, 1)
    # ---- piernas: pantalón, greba de bronce y bota
    for s, l in ((-1, "r"), (1, "l")):
        x = 6.2 * s
        b(f"leg_{l}", [x, 22, 0], "hips")
        b(f"leg_{l}_low", [x, 8, 0], f"leg_{l}")
        b(f"foot_{l}", [x, -4, 0], f"leg_{l}_low")
        e.caja(f"leg_{l}", [x - 3.5, 7, -4], [7, 15.5, 8], t0)
        e.caja(f"leg_{l}_low", [x - 3, -4.5, -3.5], [6, 12.5, 7], t0)
        e.redonda(f"leg_{l}_low", [x - 3.5, -3.5, -4.5], [7, 10, 5], metal(semilla=7 + s, remaches=True), r=1, g=0.5, lados="n")
        e.redonda(f"leg_{l}_low", [x - 2.5, 5.5, -5.5], [5, 4.5, 3], oro, r=1, g=0.5, lados="nu")
        e.caja(f"foot_{l}", [x - 3.8, -7, -7.5], [7.6, 3.4, 11.5], metal(semilla=9 + s))
        e.caja(f"foot_{l}", [x - 2.6, -6.98, -10], [5.2, 2.6, 3], oro)
    # ---- cadera y faldones (cada uno con su hueso y otro a media altura: ondean)
    e.redonda("hips", [-9, 20, -5.5], [18, 7, 11], t0, r=1.2, g=0.6, lados="nsew")
    e.caja("hips", [-9.6, 24.2, -6.2], [19.2, 2.6, 12.4], oro_r)
    octagono_plano(e, "hips", 0, 25.4, -6.6, 6.4, 1.6, oro)
    octagono_plano(e, "hips", 0, 25.4, -7.3, 3.0, 1.2, metal(semilla=4, patina=0.7))
    faldones = (("f", 0, -6.4, 12, None, 3), ("b", 0, 6.4, 18, None, 2), ("r", -9.8, 0, None, 11, 4), ("l", 9.8, 0, None, 11, 6))
    for n, x, z, w, d, sem in faldones:
        b(f"falda_{n}", [x, 24, z], "hips")
        b(f"falda_{n}_low", [x, 14, z], f"falda_{n}")
        base = tela(1, None, sem) if n != "f" else tabardo(sem)
        if w:
            e.lamina(f"falda_{n}", [x - w / 2, 14, z], [w, 10.5, 0], base)
            e.lamina(f"falda_{n}_low", [x - w / 2, -3, z], [w, 17, 0], rota(base, -2.8, sem))
        else:
            e.lamina(f"falda_{n}", [x, 14, z - d / 2], [0, 10.5, d], base)
            e.lamina(f"falda_{n}_low", [x, -1, z - d / 2], [0, 15, d], rota(base, -0.8, sem))
    # ---- torso encorvado
    b("torso", [0, 26, 0], "hips", [10, 0, 0])
    e.redonda("torso", [-7.5, 25.5, -5], [15, 10, 10], t0, r=1.2, g=0.7, lados="nsew")
    for k in range(3):                                                        # costillas de bronce
        e.caja("torso", [-6.4 + k * 0.5, 27 + k * 2.6, -6.3], [12.8 - k, 1.5, 1.6], metal(semilla=k + 20, patina=0.5))
    b("chest", [0, 35, 0], "torso", [16, 0, 0])
    e.redonda("chest", [-12, 34, -7], [24, 14, 14], tela(1, 45, 5), r=1.5, g=0.9, lados="nsew")
    e.caja("chest", [-3, 34.6, -8.9], [6, 13, 1.4], oro)                       # peto con el agujero del núcleo
    e.caja("chest", [-9.5, 40, -8.6], [6.5, 1.6, 1.2], oro)
    e.caja("chest", [3, 40, -8.6], [6.5, 1.6, 1.2], oro)
    e.caja("chest", [-10.5, 47.2, -6.5], [21, 2.2, 13], metal(semilla=30, remaches=True))
    b("nucleo", [0, 41, -9.3], "chest")
    e.caja("nucleo", [-1.5, 39.5, -9.6], [3, 3, 0.8], brasa(), rotation=[0, 0, 45])
    # ---- brazos largos, con hombreras de tejado de campanario
    for s, l in ((-1, "r"), (1, "l")):
        x = 15.5 * s
        b(f"shoulder_{l}", [11 * s, 46, 0], "chest")
        for k, (w, dd, hh) in enumerate(((15, 17, 2.2), (12.5, 14, 2.2), (9.5, 11, 2.2), (6, 7.5, 2.0))):
            x0 = 8.5 if s > 0 else -8.5 - w
            e.caja(f"shoulder_{l}", [x0, 45.5 + k * 2.1, -dd / 2], [w, hh, dd], metal(semilla=40 + k + s, patina=0.3 + 0.13 * k, remaches=k == 0),
                   rotation=[0, 0, -9 * s], pivot=[9 * s, 46, 0])
        b(f"arm_{l}", [x, 45, 0], f"shoulder_{l}", [-20, 0, 0])
        e.redonda(f"arm_{l}", [x - 3.6, 30, -3.6], [7.2, 15.5, 7.2], tela(1.2, None, 10 + s), r=1, g=0.5, lados="nsew")
        b(f"arm_{l}_low", [x, 30.5, 0], f"arm_{l}", [-14, 0, 0])
        e.caja(f"arm_{l}_low", [x - 2.9, 16, -2.9], [5.8, 15, 5.8], piel(3 + s))
        e.redonda(f"arm_{l}_low", [x - 4, 18, -4], [8, 9.5, 8], metal(semilla=50 + s, patina=0.35, remaches=True), r=1.2, g=0.6, lados="nsew")
        e.caja(f"arm_{l}_low", [x - 4.5, 26.8, -4.5], [9, 1.7, 9], oro)
        e.caja(f"arm_{l}_low", [x - 4.5, 17.2, -4.5], [9, 1.7, 9], oro)
        b(f"manga_{l}", [x, 29, 3.6], f"arm_{l}_low")
        e.lamina(f"manga_{l}", [x - 5, 14, 4.4], [10, 15, 0], rota(tela(1.3, None, 15 + s), 14.2, 15 + s), rotation=[10, 0, 0], pivot=[x, 29, 4.4])
        b(f"hand_{l}", [x, 16.5, 0], f"arm_{l}_low")
        e.redonda(f"hand_{l}", [x - 3.2, 11.5, -3], [6.4, 5.5, 6], piel(8 + s), r=1, g=0.4, lados="ew")
        b(f"dedos_{l}", [x, 12, -1.5], f"hand_{l}")
        for k in range(3):
            e.caja(f"dedos_{l}", [x - 3.1 + k * 2.2, 7.4, -3.2], [1.8, 5, 2.2], piel(12 + k))
        e.caja(f"hand_{l}", [x - 3.1 * s - (0 if s > 0 else 2), 9.6, -4.2], [2, 4.5, 2], piel(17))
    # ---- el yugo: dos vigas que suben de la espalda y se cierran al frente, con la campana colgando
    b("yugo", [0, 48, 3], "chest", [-6, 0, 0])
    for s in (-1, 1):
        e.caja("yugo", [7.6 * s - 1.7, 46, 1.5], [3.4, 13, 3.4], madera(3 + s, "y"))
        e.caja("yugo", [7.6 * s - 1.5, 57.2, -13], [3, 3, 18], madera(5 + s, "z"), rotation=[-14, 0, 0], pivot=[7.6 * s, 58, 3])
        e.caja("yugo", [7.6 * s - 2.1, 52, 1.1], [4.2, 1.6, 4.2], oro)
        e.caja("yugo", [7.6 * s - 2.1, 48.6, 1.1], [4.2, 1.6, 4.2], oro)
    viga = madera(9)
    e.caja("yugo", [-9, 63.6, -15.2], [18, 3.6, 4.4], viga)
    for s in (-1, 1):
        x0 = 8.5 if s > 0 else -16.5
        e.caja("yugo", [x0, 64, -14.9], [8, 3, 3.8], viga, rotation=[0, 0, -14 * s], pivot=[9 * s, 65, -13])
        e.caja("yugo", [15.6 * s - 1, 63.2, -15.2], [2, 3.8, 4.4], oro, rotation=[0, 0, -14 * s], pivot=[9 * s, 65, -13])
        e.caja("yugo", [5.6 * s - 1, 63.2, -15.6], [2, 4.4, 5.2], oro)
        # una cadena con una campanita en cada punta
        b(f"cadena_{'l' if s > 0 else 'r'}", [14.4 * s, 61.4, -13], "yugo", [-20, 0, 0])
        h = f"cadena_{'l' if s > 0 else 'r'}"
        for k in range(5):
            w = (1.8, 0.7) if k % 2 == 0 else (0.7, 1.8)
            e.caja(h, [14.4 * s - w[0] / 2, 59.6 - k * 1.9, -13 - w[1] / 2], [w[0], 2.2, w[1]], oro)
        for k, (w, hh) in enumerate(((2, 1.2), (3.2, 1.8), (4.2, 1))):
            e.caja(h, [14.4 * s - w / 2, [50.6, 48.9, 47.9][k], -13 - w / 2], [w, hh, w], metal(semilla=60 + k, patina=0.5))
        e.caja(h, [14.4 * s - 0.6, 46.9, -13.6], [1.2, 1.2, 1.2], brasa())
    # ---- la campana (cuelga derecha aunque él vaya agachado)
    b("campana", [0, 64.5, -13], "yugo", [-20, 0, 0])
    e.caja("campana", [-1, 63, -14.6], [2, 3.4, 3.2], oro)
    for y, h, w in ((62, 1.8, 6), (60, 2.2, 10), (57, 3.2, 12.4), (52, 5.2, 13.6), (48.6, 3.6, 14.8), (46, 2.8, 16.8), (44, 2.2, 19)):
        octagono(e, "campana", 0, y, -13, w, h, campana, caras=("up", "north", "south", "east", "west") if y > 44 else None)
    b("badajo", [0, 56, -13], "campana")
    e.caja("badajo", [-0.8, 43, -13.8], [1.6, 12, 1.6], metal(semilla=70))
    e.redonda("badajo", [-2.2, 39.6, -15.2], [4.4, 4.2, 4.4], oro, r=1, g=0.6, lados="udnsew")
    b("luz", [0, 44, -13], "campana")
    octagono(e, "luz", 0, 43.6, -13, 14, 0.3, lambda p: fijo(mix(LUZ_C, LUZ_O, min(1, math.hypot(p.x, p.z + 13) / 7))), caras=("down",))
    e.brilla.append("luz")
    # las grietas por donde sale la luz: una por fase, pegadas a las caras de enfrente
    def camino(n, sem, na, nb):
        """La grieta principal es un ojo vertical (ancha en medio); las otras, rayos delgados que salen de ella."""
        pun = set()
        x = na / 2
        for j in range(nb):
            t = j / (nb - 1)
            x = na / 2 + (1.9 * math.sin(j * 0.9 + sem) + 1.3 * math.sin(j * 0.37 + sem * 2)) * (0.55 if n == 1 else 1)
            if n == 1:
                g = 0.5 + 2.5 * max(0, math.sin(math.pi * min(1, max(0, (t - 0.2) / 0.6)))) ** 1.5
            else:
                x += (t - 0.5) * na * (0.55 if n == 2 else -0.55)
                g = 0.7 if j % 5 < 2 else 0.45
            for i in range(na):
                if abs(i + 0.5 - x) <= g:
                    pun.add((i, j))
            if n == 1 and j in (6, 13, 19):
                d = 1 if j == 13 else -1
                for q in range(1, 6):
                    pun.add((int(x + d * (q + 1)), j + q // 2))
        return pun

    def grieta(n, pun):
        def f(p):
            if (p.a, p.b) not in pun:
                return None
            v = sum((p.a + d, p.b) in pun for d in (-2, -1, 1, 2))
            return fijo(LUZ_C if v >= 3 else LUZ if v else LUZ_O)
        return f
    for n, ox, oy, w, h in ((1, -4, 47.6, 8, 13), (2, 0.5, 50.5, 6.5, 9), (3, -7, 49, 6.5, 10)):
        b(f"grieta_{n}", [0, 53, -13], "campana")
        for q, giro in enumerate((0, 90, -90)):
            e.lamina(f"grieta_{n}", [ox, oy, -20.55 - 0.05 * n], [w, h, 0], grieta(n, camino(n, 1.3 * n + q * 2.1, int(w * 2), int(h * 2))),
                     rotation=[0, giro, 0] if giro else None, pivot=[0, 50, -13])
        e.brilla.append(f"grieta_{n}")
    # ---- la carátula rota en la espalda
    b("halo", [0, 48, 13], "chest", [-24, 0, 0])
    R = 25.0
    aro = metal(ORO, ORO_O, ORO_C, 0.25, 80)
    for k in range(24):
        if k in (4, 5):
            continue                                                           # el pedazo que le falta
        a = 360 / 24 * k
        rr = R + (2.4 if k == 6 else 0)
        e.caja("halo", [-3.5, 48 + rr, 12.2], [7, 2.6, 1.8], aro, rotation=[0, 0, a + (9 if k == 6 else 0)], pivot=[0, 48, 13])
        if k % 2:
            e.caja("halo", [-0.6, 48 + R - 3.2, 12.6], [1.2, 3.4, 1], metal(semilla=83), rotation=[0, 0, a], pivot=[0, 48, 13])
    for k in range(12):                                                        # un aro delgado por dentro
        e.caja("halo", [-4, 48 + 15.2, 12.7], [8, 0.9, 0.8], aro, rotation=[0, 0, 30 * k + 15], pivot=[0, 48, 13])
    for h in range(1, 13):
        ang = math.radians(30 * h)
        hx, hy = math.sin(ang) * 20, 48 + math.cos(ang) * 20
        for nom, pin, g in ((f"hora_{h}", metal(semilla=90 + h, patina=0.6), 0.0), (f"hora_on_{h}", brasa(), 0.35)):
            b(nom, [hx, hy, 13], "halo")
            largo = 7 if h % 3 == 0 else 5
            w = 3 if h % 3 == 0 else 2
            # (el eje z del juego gira al revés que el reloj visto de frente: por eso el signo)
            e.caja(nom, [hx - w / 2 - g, hy - largo / 2 - g, 12.2 - g], [w + 2 * g, largo + 2 * g, 1.6 + 2 * g], pin,
                   rotation=[0, 0, 30 * h], pivot=[hx, hy, 13])
        e.brilla.append(f"hora_on_{h}")
    octagono_plano(e, "halo", 0, 48, 12, 6, 2, oro)
    b("horario", [0, 48, 11], "halo")
    e.caja("horario", [-1.2, 48, 10.6], [2.4, 12, 1], oro)
    e.caja("horario", [-2, 56, 10.5], [4, 4, 1.2], oro, rotation=[0, 0, 45])
    # ---- la capa
    b("capa", [0, 46, 8.6], "chest", [-8, 0, 0])
    b("capa_low", [0, 27, 8.6], "capa", [-6, 0, 0])
    capa = tela(0.8, None, 33, FORRO)
    e.lamina("capa", [-11, 27, 8.6], [22, 20, 0], capa)
    e.lamina("capa_low", [-11, 0, 8.6], [22, 27, 0], rota(capa, 0.5, 33, 3, True, 7))
    # ---- el arma: la manecilla arrancada (apunta al frente con el brazo colgando)
    arma(e)
    for h in e.bones:                                                         # las piernas bajaron 7: todo sube 7 para quedar en el piso
        h["pivot"][1] = round(h["pivot"][1] + SUBE, 4)
        for c in h["cubes"]:
            c["origin"][1] = round(c["origin"][1] + SUBE, 4)
            if "pivot" in c:
                c["pivot"][1] = round(c["pivot"][1] + SUBE, 4)
    return e


def octagono_plano(e, hueso, cx, cy, z, w, g, pintar):
    k = w * 0.4142
    for n in range(4):
        d = 0.02 * n
        e.caja(hueso, [cx - w / 2, cy - k / 2, z - d], [w, k, g + 2 * d], pintar, rotation=[0, 0, 45 * n] if n else None, pivot=[cx, cy, z])


def tabardo(sem):
    """El faldón de enfrente: un reloj bordado en oro sobre la tela."""
    t = tela(0.9, None, sem)

    def f(p):
        r = math.hypot(p.x, p.y - 15)
        if abs(p.x) > 5.0:
            return ORO if int(p.y * 2) % 3 else ORO_C
        if 3.5 < r < 4.2:
            return ORO
        if r < 3.5 and (abs(p.x) < 0.5 and 15 <= p.y < 18 or abs(p.y - 15) < 0.5 and 0 <= p.x < 2.4):
            return ORO_C
        if abs(p.x) < 0.5 and (p.y > 20 or 5 < p.y < 9.5) and int(p.y * 2) % 4 < 2:
            return ORO_O
        return t(p)
    return f


def arma(e):
    x = -15.5
    y = 10.4
    e.bone("arma", [x, y, -1], "hand_r", [34, 0, 0])
    cuero = tela(3, None, 70, (74, 40, 40))
    e.caja("arma", [x - 1.1, y - 1.1, -6], [2.2, 2.2, 21], cuero)
    e.redonda("arma", [x - 1.8, y - 1.8, 14], [3.6, 3.6, 4], oro, r=0.8, g=0.5, lados="nsudew")
    for a in range(4):                                                         # guarda: un engrane
        e.caja("arma", [x - 1 - a * 0.02, y - 5, -8.2], [2 + a * 0.04, 10, 2.2], oro, rotation=[45 * a, 0, 0], pivot=[x, y, -7.1])
    for a in range(4):
        e.caja("arma", [x - 1.5, y - 2, -9.1 - a * 0.01], [3, 4, 4], metal(semilla=72), rotation=[45 * a, 0, 0], pivot=[x, y, -7.1])
    hoja = metal(ORO, ORO_O, ORO_C, 0.12, 75)
    e.caja("arma", [x - 0.8, y - 1.9, -34], [1.6, 3.8, 26], hoja)
    e.caja("arma", [x - 0.6, y - 2.7, -24], [1.2, 5.4, 12], metal(semilla=76, patina=0.3))
    for a in range(8):                                                         # el aro de las manecillas antiguas
        e.caja("arma", [x - 0.9, y + 4.2, -42.2], [1.8, 2.2, 5.2], hoja, rotation=[45 * a, 0, 0], pivot=[x, y, -39.6])
    e.caja("arma", [x - 0.8, y - 2.6, -54], [1.6, 5.2, 9], hoja)
    e.caja("arma", [x - 0.8, y - 1.8, -60], [1.6, 3.6, 7], hoja)
    e.caja("arma", [x - 0.7, y - 1, -66], [1.4, 2, 7], hoja)
    e.caja("arma", [x - 0.5, y - 0.45, -70], [1, 0.9, 5], hoja)
    e.bone("filo", [x, y, -20], "arma")
    filo = brasa()
    e.caja("filo", [x - 1.0, y - 0.43, -33], [2, 0.86, 24], filo)
    e.caja("filo", [x - 0.97, y - 0.37, -64.3], [1.94, 0.74, 18], filo)
    e.caja("filo", [x - 0.5, y - 2, -41.6], [1, 4, 4], filo, rotation=[45, 0, 0], pivot=[x, y, -39.6])
    e.brilla.append("filo")
    e.bone("punta", [x, y, -70], "arma")


def main():
    global FASE
    e = None
    for FASE in (1, 2, 3):
        e = armar()
        g, tam = e.build(os.path.join(RES, "geo", "campanero.geo.json"),
                         os.path.join(RES, "textures", "entity", "campanero" + ("" if FASE == 1 else f"_f{FASE}") + ".png"))
    print("huesos", len(g["bones"]), "cajas", len(e.items), "textura", tam)


if __name__ == "__main__":
    main()
