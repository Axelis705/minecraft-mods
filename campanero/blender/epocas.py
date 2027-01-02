"""Los escenarios de la pelea (solo se ven: la pelea es en la misma arena) y las campanas de cristal de las doce.
Uso: python3 epocas.py ver <pieza> salida.png [giro alto lejos mira] | python3 epocas.py hornear [pasado futuro caida cristal]

Cada pieza se hace por gajos: se esculpe y se hornea uno, y la malla lleva todos (así su textura rinde 4, 6 o 12 veces más)."""
import math
import os
import sys

import bpy
import numpy as np
from mathutils import Matrix, Vector
from shapely import affinity
from shapely.geometry import LineString, Point, Polygon, box
from shapely.ops import unary_union

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import esculpir as E  # noqa: E402
import taller as T  # noqa: E402
from taller import Nodos, anillos, caja, letra, pieza, placa, superelipse, torno, tubo  # noqa: E402

TAU = math.tau
SIM = {}                                                       # grupo -> cuántos gajos
ROM = E.ROM


def frente(z0):
    """Plano de la cara de enfrente (mira a -z)."""
    return lambda u, v, w: np.stack([u, v, z0 - w], -1)


# ------------------------------------------------------------------ materiales
def materiales():
    M = E.materiales()

    def muros(N, ancho, alto, junta=.02, sesgo=0.0):
        """Coordenadas de pared (da igual hacia dónde mire) y su ladrillo."""
        s = N.n("ShaderNodeSeparateXYZ")
        N.u(N.punto(), s.inputs[0])
        c = N.n("ShaderNodeCombineXYZ")
        N.u(N.mat("ADD", s.outputs[0], s.outputs[1]), c.inputs[0])
        N.u(s.outputs[2], c.inputs[1])
        q = N.n("ShaderNodeTexBrick")
        N.u(c.outputs[0], q.inputs["Vector"])
        q.inputs["Scale"].default_value = 1
        q.inputs["Brick Width"].default_value = ancho
        q.inputs["Row Height"].default_value = alto
        q.inputs["Mortar Size"].default_value = junta
        q.inputs["Mortar Smooth"].default_value = .3
        q.inputs["Bias"].default_value = sesgo
        q.inputs["Color1"].default_value = (0, 0, 0, 1)
        q.inputs["Color2"].default_value = (1, 1, 1, 1)
        q.inputs["Mortar"].default_value = (.5, .5, .5, 1)
        return q, s, c

    def piedra(nom, osc, base, cla, ancho=.62, alto=.26):
        N = Nodos(nom)
        q, s, _ = muros(N, ancho, alto)
        v = N.mat("ADD", N.mat("MULTIPLY", N.ruido(3.2, 6, .66), .7), N.mat("MULTIPLY", q.outputs[0], .30))
        c = N.rampa(v, (.28, osc), (.5, base), (.78, cla))
        c = N.mezcla(N.mat("MULTIPLY", q.outputs[1], .75), c, osc)
        c = N.mezcla(N.mat("MULTIPLY", N.orilla(.05), 1.0, clamp=True), c, cla)
        # escurre: más oscura bajo las cornisas
        c = N.mezcla(N.mat("MULTIPLY", N.mat("SUBTRACT", 1, N.hueco(.9, 8)), 1.0, clamp=True), c, tuple(int(x * .28) for x in osc))
        nor = N.relieve(N.mat("SUBTRACT", 1, q.outputs[1]), .55, .05, N.relieve(N.ruido(20, 5, .7), .35, .04))
        return N.fin(c, .85, 0, nor)
    M["caliza"] = piedra("caliza", (92, 70, 58), (186, 156, 122), (244, 222, 184))
    M["caliza_l"] = piedra("caliza_l", (110, 86, 70), (204, 174, 138), (250, 232, 198), 9, 9)
    M["ruina"] = piedra("ruina", (48, 44, 62), (112, 104, 128), (186, 178, 200))

    N = Nodos("tejas")
    q, s, _ = muros(N, .34, .22, .03)
    c = N.rampa(N.mat("ADD", N.mat("MULTIPLY", N.ruido(5, 5), .6), N.mat("MULTIPLY", q.outputs[0], .4)), (.25, (22, 34, 56)), (.55, (52, 78, 112)), (.85, (110, 150, 176)))
    c = N.mezcla(q.outputs[1], c, (12, 16, 30))
    M["tejas"] = N.fin(N.mezcla(N.mat("MULTIPLY", N.mat("SUBTRACT", 1, N.hueco(.5)), .9, clamp=True), c, (8, 10, 22)), .6, .1, N.relieve(N.mat("SUBTRACT", 1, q.outputs[1]), .8, .06))

    N = Nodos("vitral")
    v = N.n("ShaderNodeTexVoronoi", feature="F1")
    v.inputs["Scale"].default_value = 5.5
    N.u(N.punto(), v.inputs["Vector"])
    vo = N.n("ShaderNodeTexVoronoi", feature="DISTANCE_TO_EDGE")
    vo.inputs["Scale"].default_value = 5.5
    N.u(N.punto(), vo.inputs["Vector"])
    sc = N.n("ShaderNodeSeparateColor")
    N.u(v.outputs["Color"], sc.inputs[0])
    col = N.rampa(sc.outputs[0], (0, (255, 120, 30)), (.35, (255, 176, 70)), (.62, (255, 226, 150)), (.8, (90, 170, 220)), (.92, (220, 60, 50)))
    plomo = N.mat("LESS_THAN", vo.outputs[0], .035)
    col = N.mezcla(plomo, col, (0, 0, 0))
    M["vitral"] = N.fin(N.mezcla(.6, col, (20, 14, 20)), .3, 0, None, N.mezcla(N.ruido(1.1, 2), N.mezcla(.75, col, (0, 0, 0)), col))

    # ------ el futuro
    N = Nodos("titanio")
    c = N.rampa(N.ruido(4, 5, .6), (.3, (26, 28, 44)), (.55, (58, 62, 88)), (.8, (124, 132, 168)))
    q, s, _ = muros(N, 1.4, .7, .012)
    c = N.mezcla(q.outputs[1], c, (8, 8, 18))
    c = N.mezcla(N.mat("MULTIPLY", N.orilla(.05), 1.2, clamp=True), c, (190, 200, 236))
    M["titanio"] = N.fin(N.mezcla(N.mat("MULTIPLY", N.mat("SUBTRACT", 1, N.hueco(.8, 8)), .95, clamp=True), c, (5, 5, 14)), .35, .6, N.relieve(N.mat("SUBTRACT", 1, q.outputs[1]), .5, .03))

    def ventanas(nom, a, b_, d, parte=.48, ancho=.20, alto=.24):
        N = Nodos(nom)
        q, s, c = muros(N, ancho, alto, .035)
        q.offset = 0
        q2, _, _ = muros(N, ancho * 7, alto * 5, 0, .0)
        zona = N.mat("MULTIPLY", q2.outputs[0], .45)
        on = N.mat("MULTIPLY", N.mat("GREATER_THAN", N.mat("ADD", N.mat("MULTIPLY", q.outputs[0], .75), zona), 1.2 - parte), N.mat("SUBTRACT", 1, q.outputs[1]))
        col = N.rampa(N.mat("FRACT", N.mat("MULTIPLY", q.outputs[0], 7.31)), (0, a), (.45, b_), (.8, d))
        vid = N.rampa(N.ruido(2, 4), (.3, (10, 12, 28)), (.7, (30, 40, 74)))
        ba = N.mezcla(q.outputs[1], vid, (40, 44, 66))
        return N.fin(ba, .18, .3, N.relieve(q.outputs[1], .5, .03), N.mezcla(on, (2, 3, 8), col))
    M["vent_c"] = ventanas("vent_c", (40, 190, 255), (190, 240, 255), (255, 214, 150))
    M["vent_m"] = ventanas("vent_m", (255, 70, 190), (255, 190, 240), (120, 110, 255), .44, .26, .20)

    def neon(nom, a):
        N = Nodos(nom)
        return N.fin(a, .4, 0, None, N.rampa(N.ruido(2, 2), (.3, a), (.8, tuple(min(255, int(x * .5 + 140)) for x in a))))
    M["neon_c"], M["neon_m"], M["neon_o"] = neon("neon_c", (60, 220, 255)), neon("neon_m", (255, 60, 200)), neon("neon_o", (255, 170, 60))

    # ------ roca y cristal
    N = Nodos("roca")
    c = N.rampa(N.ruido(2.6, 8, .7, .5), (.25, (26, 22, 36)), (.5, (74, 64, 84)), (.8, (150, 134, 150)))
    c = N.mezcla(N.mat("MULTIPLY", N.orilla(.08), 1.0, clamp=True), c, (190, 176, 190))
    m, cc = T.grietas(N, .8, (.05, .05, .05), 2.2)
    M["roca"] = N.fin(N.mezcla(N.mat("MULTIPLY", N.mat("SUBTRACT", 1, N.hueco(.8)), .9, clamp=True), c, (10, 8, 18)), .9, 0, N.relieve(N.ruido(6, 7, .7), .9, .15), cc)
    N = Nodos("cristal")
    v = N.ruido(5, 5, .6, 1.2)
    c = N.rampa(v, (.25, (70, 120, 190)), (.5, (150, 205, 240)), (.8, (240, 250, 255)))
    c = N.mezcla(N.mat("MULTIPLY", N.orilla(.05), 1.4, clamp=True), c, (255, 255, 255))
    M["cristal"] = N.fin(c, .1, 0, N.relieve(v, .3, .04), N.mezcla(N.mat("MULTIPLY", N.orilla(.05), 1.2, clamp=True), N.rampa(v, (.4, (10, 30, 60)), (.8, (60, 130, 190))), (200, 236, 255)))
    return M


# ------------------------------------------------------------------ figuras
def ojiva(x, y0, w, h):
    """Arco apuntado: ancho w, del piso y0 a la punta y0 + h."""
    r = w * 1.0
    b0 = y0 + h - math.sqrt(r * r - (r - w / 2) ** 2)
    p = [(x - w / 2, y0), (x - w / 2, b0)]
    for k in range(1, 7):
        yy = b0 + (y0 + h - b0) * math.sin(k / 6 * math.pi / 2)
        d = yy - b0
        p.append((x - (math.sqrt(max(0, r * r - d * d)) - (r - w / 2)), yy))
    q = [(2 * x - a, c) for a, c in p[::-1][1:]]
    return Polygon(p + q)


def caratula(pre, M, y, z, r, g, luz="luz", borde="oro_g", fondo="bronce"):
    """Una carátula de torre que mira a -z."""
    torno(pre + "d", [(0, 0), (r, 0), (r, -1.2)], [0, y, z], M[fondo], "todo", 24, "z", grupo=g, afuera=(0, 0, -1), doble=True)
    torno(pre + "b", [(r * .93, .2), (r * .96, 1.4), (r * 1.12, 1.6), (r * 1.18, .4), (r * 1.18, -1.4)], [0, y, z], M[borde], "todo", 28, "z", grupo=g, afuera=(0, 0, -1), doble=True)
    for h in range(12):
        a = (h + 1) / 12 * TAU
        letra(f"{pre}n{h}", ROM[h], r * .22, .5, M[luz], "todo", lambda u, v, w, a=a: np.stack([math.sin(a) * (r * .76 + v) + math.cos(a) * u, y + math.cos(a) * (r * .76 + v) - math.sin(a) * u, z - .5 - w], -1), bisel=0, grupo=g)
    for a, l, an in ((-54, .48, .05), (62, .68, .035)):
        placa(f"{pre}m{a}", affinity.rotate(Polygon([(-r * an, -r * .12), (-r * an * 1.5, r * l * .6), (0, r * l), (r * an * 1.5, r * l * .6), (r * an, -r * .12)]), a, origin=(0, 0)), .6, M[luz], "todo", lambda u, v, w: np.stack([u, v + y, z - 1.4 - w], -1), 0, grupo=g)


def florones(pre, M, p0, p1, n, t, g, mat="oro"):
    """Hojitas que trepan por una arista."""
    p0, p1 = np.array(p0, float), np.array(p1, float)
    for k in range(n):
        q = p0 + (p1 - p0) * ((k + .5) / n)
        e = t * (1 - .5 * k / n)
        torno(f"{pre}{k}", [(0, -e), (e * .9, 0), (e * .5, e * .9), (0, e * 1.7)], q, M[mat], "todo", 4, grupo=g, liso=False)


# ------------------------------------------------------------------ el pasado
def torre(M, mat="caliza", g="torre"):
    SIM[g], SIM[g + "_c"] = 4, 1
    P, L = M[mat], M["caliza_l" if mat == "caliza" else mat]
    W = 16
    hue = unary_union([ojiva(x, 12, 5.4, 24) for x in (-6, 6)] + [ojiva(x, 46, 5.4, 26) for x in (-6, 6)])
    placa("tm", box(-W, 0, W, 84).difference(hue), 3, P, "todo", frente(-W + 1.5), 0, grupo=g)
    for y0, h in ((12, 24), (46, 26)):
        for x in (-6, 6):
            f = ojiva(x, y0, 5.4, h)
            placa(f"tv{y0}{x}", f.buffer(.3), .4, M["vitral"], "todo", frente(-W + 2.6), 0, grupo=g)
            placa(f"tr{y0}{x}", f.buffer(1.0).difference(f.buffer(-.1)), 1.0, L, "todo", frente(-W - .4), .25, grupo=g)
            placa(f"tx{y0}{x}", unary_union([box(x - .3, y0, x + .3, y0 + h * .72), box(x - 2.8, y0 + h * .34, x + 2.8, y0 + h * .34 + .6), Point(x, y0 + h * .74).buffer(1.5, 5).difference(Point(x, y0 + h * .74).buffer(.9, 5))]).intersection(f), .7, L, "todo", frente(-W + 1.2), 0, grupo=g)
    # el cuerpo de la carátula
    placa("tc", box(-W, 84, W, 122).difference(Point(0, 103).buffer(12.4, 7)), 3, P, "todo", frente(-W + 1.5), 0, grupo=g)
    caratula("tq", M, 103, -W - .2, 12.4, g)
    for s in (-1, 1):
        torno(f"tk{s}", [(0, .8), (2.0, .6), (2.4, 0)], [13 * s, 117.5, -W - .2], M["oro"], "todo", 8, "z", grupo=g, afuera=(0, 0, -1), doble=True)
    # cornisas
    for y, e, h in ((0, 3.2, 5), (5, 2.0, 3), (40, 1.2, 2.2), (82, 1.8, 3), (121, 2.4, 3.4), (150, 1.8, 2.6)):
        w = W + e
        pieza(f"tl{y}", [[-w, y, -w], [w, y, -w], [w, y + h * .7, -w], [-w, y + h * .7, -w], [-(w - 1), y + h, -(w - 1)], [w - 1, y + h, -(w - 1)], [-(W - 2), y + h, -(W - 2)], [W - 2, y + h, -(W - 2)], [-(W - 2), y, -(W - 2)], [W - 2, y, -(W - 2)]],
              [(0, 1, 2, 3), (3, 2, 5, 4), (4, 5, 7, 6), (8, 9, 1, 0)], L, "todo", liso=False, grupo=g, doble=True, afuera=(0, .3, -1))
    for k in range(9):
        caja(f"tt{k}", [-14.4 + k * 3.4, 118.4, -W - 2], [1.6, 2.8, 2.4], L, "todo", .3, grupo=g)
    # campanario: un arco grande en cada cara
    placa("ta", box(-W + 1, 124, W - 1, 150).difference(unary_union([ojiva(-6.6, 124, 10, 21), ojiva(6.6, 124, 10, 21)])), 2.4, P, "todo", frente(-W + 2), .3, grupo=g)
    for x in (-6.6, 6.6):
        f = ojiva(x, 124, 10, 21)
        placa(f"tar{x}", f.buffer(.9).difference(f.buffer(-.2)).intersection(box(-40, 124, 40, 200)), 1.2, L, "todo", frente(-W + .3), .25, grupo=g)
    # gablete
    ga = Polygon([(-13, 150), (13, 150), (0, 178)])
    placa("tg", ga.difference(Point(0, 159).buffer(4, 7)), 2, P, "todo", frente(-W + 1), .3, grupo=g)
    placa("tgr", Point(0, 159).buffer(4.8, 7).difference(Point(0, 159).buffer(3.6, 7)), 1.2, L, "todo", frente(-W - .4), .25, grupo=g)
    placa("tgv", Point(0, 159).buffer(4, 7), .4, M["vitral"], "todo", frente(-W + 1.4), 0, grupo=g)
    for s in (-1, 1):
        tubo(f"tgb{s}", [[13.6 * s, 149.6, -W], [0, 179, -W]], .8, M["oro"], "todo", 5, grupo=g)
        florones(f"tgf{s}", M, [13 * s, 152, -W], [1 * s, 177, -W], 5, 1.0, g)
    torno("tgc", [(0, 178), (1.2, 179), (.6, 181), (1.6, 183), (0, 188)], [0, 0, -W], M["oro"], "todo", 6, grupo=g)
    # contrafuerte de esquina, con su pináculo
    torno("te", [(7.0, 0), (7.0, 26), (5.6, 31), (5.6, 62), (4.6, 67), (4.6, 118), (5.4, 120), (5.4, 126), (4.2, 128), (4.2, 142), (5.0, 143), (5.0, 146), (0, 176)], [-W, 0, -W], P, "todo", 8, grupo=g, liso=False)
    torno("tef", [(0, 174), (1.3, 175.5), (.6, 177.4), (1.5, 179.4), (0, 185)], [-W, 0, -W], M["oro"], "todo", 6, grupo=g)
    for y in (29, 65, 127, 145):
        torno(f"tea{y}", [(5.4, y - 1.6), (6.4, y - .8), (6.4, y + .6), (5.0, y + 1.4)], [-W, 0, -W], L, "todo", 8, grupo=g, liso=False)
    for k in range(4):
        a = k / 4 * TAU + TAU / 8
        florones(f"ten{k}", M, [-W + math.sin(a) * 4.6, 149, -W + math.cos(a) * 4.6], [-W + math.sin(a) * .8, 172, -W + math.cos(a) * .8], 4, .8, g, mat="oro")
    # techo: un cuarto de aguja de ocho lados
    r = 15.5
    k0 = [[r * math.sin(a), 152, -r * math.cos(a)] for a in (-TAU / 8, 0, TAU / 8)]
    c1 = [[.9 * math.sin(a), 232, -.9 * math.cos(a)] for a in (-TAU / 8, 0, TAU / 8)]
    anillos("th", [np.array(k0) * (1 - t) + np.array(c1) * t for t in np.linspace(0, 1, 9)], M["tejas"], "todo", cerrado=False, grupo=g, liso=False, doble=True, afuera=(0, 0, -1))
    for i, a in enumerate((-TAU / 8, 0)):
        tubo(f"thn{i}", [k0[i], c1[i]], .6, M["oro"], "todo", 5, grupo=g)
    florones("thf", M, k0[0], c1[0], 9, 1.3, g)
    # buhardilla encendida a media aguja
    placa("tb", ojiva(0, 176, 4.4, 9), .5, M["vitral"], "todo", lambda u, v, w: np.stack([u, v, -11.4 - w], -1), 0, grupo=g)
    placa("tbr", ojiva(0, 175.6, 5.8, 10.6).difference(ojiva(0, 176, 4.4, 9)), 4.5, L, "todo", lambda u, v, w: np.stack([u, v, -9.7 - w], -1), .2, grupo=g)
    c = g + "_c"
    E.campana_("tcam", [0, 126, 0], .95, M["bronce"], M["dentro"], "todo", 20, c, 10)
    caja("tcv", [-12, 146, -1.2], [24, 2, 2.4], M["madera"], "todo", .3, grupo=c)
    caja("tcp", [-15, 122.4, -15], [30, 1, 30], L, "todo", .1, grupo=c)
    torno("tcf", [(1.2, 230), (1.6, 234), (.6, 236), (2.4, 239), (.6, 242), (.5, 254), (0, 256)], [0, 0, 0], M["oro"], "todo", 8, grupo=c)
    placa("tcs", unary_union([Point(0, 247).buffer(3.4, 6).difference(Point(0, 247).buffer(2.5, 6)), box(-.3, 243.6, .3, 250.4), box(-3.4, 246.7, 3.4, 247.3)]), .7, M["oro"], "todo", frente(0), 0, grupo=c)


def aguja_g(M, g="aguja_g"):
    """Aguja delgada de iglesia, de ocho lados."""
    SIM[g], SIM[g + "_c"] = 8, 1
    P, L = M["caliza"], M["caliza_l"]
    t = math.tan(TAU / 16)
    w = 9 * t
    f = [ojiva(0, 10, 3.6, 22), ojiva(0, 42, 3.6, 26), ojiva(0, 76, 3.6, 18)]
    placa("am", box(-w, 0, w, 98).difference(unary_union(f)), 1.6, P, "todo", frente(-8.2), 0, grupo=g)
    for i, q in enumerate(f):
        placa(f"av{i}", q.buffer(.2), .3, M["vitral"], "todo", frente(-7.8), 0, grupo=g)
        placa(f"ar{i}", q.buffer(.7).difference(q.buffer(-.1)), .8, L, "todo", frente(-9.2), .2, grupo=g)
    for y, e in ((0, 2), (36, 1), (70, 1), (97, 1.8)):
        q = (9 + e) * t
        pieza(f"al{y}", [[-q, y, -9 - e], [q, y, -9 - e], [q, y + 2.4, -9 - e], [-q, y + 2.4, -9 - e], [-w, y + 3.2, -8.8], [w, y + 3.2, -8.8], [-w, y, -8.8], [w, y, -8.8]], [(0, 1, 2, 3), (3, 2, 5, 4), (6, 7, 1, 0)], L, "todo", liso=False, grupo=g, doble=True, afuera=(0, .3, -1))
    a = TAU / 16
    torno("ap", [(1.9, 0), (1.9, 100), (2.4, 101), (2.4, 104), (0, 118)], [-9.6 * math.sin(a) / math.cos(a), 0, -9.6], P, "todo", 6, grupo=g, liso=False)
    torno("apo", [(0, 117), (.8, 118), (0, 122)], [-9.6 * t, 0, -9.6], M["oro"], "todo", 4, grupo=g)
    k0, k1 = [[-w, 99, -9], [w, 99, -9]], [[-.15, 178, -.4], [.15, 178, -.4]]
    anillos("ah", [np.array(k0) * (1 - s) + np.array(k1) * s for s in np.linspace(0, 1, 7)], M["tejas"], "todo", cerrado=False, grupo=g, liso=False, doble=True, afuera=(0, 0, -1))
    tubo("ahn", [k0[0], k1[0]], .4, M["oro"], "todo", 4, grupo=g)
    florones("ahf", M, k0[0], k1[0], 7, .9, g)
    torno("acf", [(.5, 176), (1.2, 179), (.4, 181), (1.8, 183.6), (.4, 186), (0, 196)], [0, 0, 0], M["oro"], "todo", 8, grupo=g + "_c")


def viaducto(M, g="viaducto"):
    SIM[g] = 2
    P, L = M["caliza"], M["caliza_l"]
    a1 = [ojiva(x, -4, 22, 62) for x in (-26, 0, 26)]
    a2 = [ojiva(-39 + 13 * k + 6.5, 70, 7.5, 16) for k in range(6)]
    placa("vm", box(-39, 0, 39, 92).difference(unary_union(a1 + a2)), 3, P, "todo", frente(-5), .3, grupo=g)
    for i, f in enumerate(a1):
        placa(f"vr{i}", f.buffer(1.5).difference(f.buffer(-.2)).intersection(box(-60, 0, 60, 200)), 1.4, L, "todo", frente(-6.6), .3, grupo=g)
        pi = f.exterior.coords
        pt = [(u, v) for u, v in pi if v >= 0]
        pieza(f"vi{i}", [[u, v, z] for z in (-5, 0) for u, v in pt], [(k, k + 1, len(pt) + k + 1, len(pt) + k) for k in range(len(pt) - 1)], P, "todo", liso=False, grupo=g, doble=True, afuera=(0, -1, 0))
    for y, h, e in ((64, 2.6, 1.6), (90, 3.4, 2.2)):
        caja(f"vc{y}", [-39, y, -6.6 - e], [78, h, 6.6 + e], L, "todo", .4, grupo=g)
    for k in range(13):
        caja(f"va{k}", [-39 + k * 6.2, 93.4, -8.4], [3.4, 4, 2], L, "todo", .3, grupo=g)
    for x in (-39, -13, 13):
        torno(f"vp{x}", [(3.6, 0), (3.6, 60), (2.6, 64), (2.6, 96), (3.2, 97), (0, 112)], [x, 0, -7], P, "todo", 6, grupo=g, liso=False)
        torno(f"vf{x}", [(0, 111), (.9, 112), (0, 117)], [x, 0, -7], M["oro"], "todo", 5, grupo=g)
        torno(f"vl{x}", [(0, 74), (1.3, 75), (1.3, 78), (0, 79.5)], [x, 0, -10.6], M["luz"], "todo", 6, grupo=g)


def grua(M, g="grua"):
    """Grúa de obra con su rueda de andar; cuelga una piedra."""
    SIM[g] = 1
    W = M["madera"]
    for sx in (-1, 1):
        for sz in (-1, 1):
            tubo(f"gp{sx}{sz}", [[7 * sx, 0, 7 * sz], [2.4 * sx, 62, 2.4 * sz]], 1.0, W, "todo", 4, grupo=g, liso=False)
    for y in (8, 24, 40, 54):
        q = 7 - y / 62 * 4.6
        for s in (-1, 1):
            caja(f"gt{y}{s}", [-q - 1, y, q * s - .6], [2 * q + 2, 1.3, 1.2], W, "todo", .1, grupo=g)
            caja(f"gu{y}{s}", [q * s - .6, y + 1.3, -q - 1], [1.2, 1.3, 2 * q + 2], W, "todo", .1, grupo=g)
            tubo(f"gx{y}{s}", [[-q, y, q * s], [q * .84, y + 13, q * .84 * s]], .5, W, "todo", 4, grupo=g, liso=False)
    caja("gb", [-1.6, 61, -44], [3.2, 3, 66], W, "todo", .2, grupo=g)
    caja("gm", [-1.4, 62, -1.4], [2.8, 22, 2.8], W, "todo", .2, grupo=g)
    for z in (-42, -24, 20):
        tubo(f"gc{z}", [[0, 83, 0], [0, 64, z]], .35, M["cuerda"], "todo", 4, grupo=g)
    torno("gr", [(11, -2.4), (12, -2.4), (12, 2.4), (11, 2.4)], [0, 30, 12], W, "todo", 18, "x", grupo=g, liso=False)
    for k in range(6):
        a = k / 6 * TAU
        for s in (-1, 1):
            tubo(f"gq{k}{s}", [[2.2 * s, 30, 12], [2.2 * s, 30 + math.cos(a) * 11.4, 12 + math.sin(a) * 11.4]], .5, W, "todo", 4, grupo=g, liso=False)
    tubo("gs", [[0, 62, -41], [0, 26, -41]], .3, M["cuerda"], "todo", 4, grupo=g)
    caja("gpi", [-5, 15, -46], [10, 9, 10], M["caliza_l"], "todo", .8, grupo=g)
    for s in (-1, 1):
        tubo(f"gse{s}", [[5 * s, 15, -41], [5.2 * s, 24, -41], [0, 30, -41]], .35, M["cuerda"], "todo", 4, grupo=g)
    torno("glu", [(0, 58), (1.6, 59), (1.6, 62), (0, 64)], [0, -1, -44.5], M["luz"], "todo", 6, grupo=g)


# ------------------------------------------------------------------ el futuro
def rasca_a(M, g="rasca_a"):
    """Torre de seis lados con aletas de luz y una corona de anillos."""
    SIM[g], SIM[g + "_c"] = 6, 1
    t = math.tan(TAU / 12)
    for i, (y0, y1, r) in enumerate(((0, 96, 20), (100, 176, 16.5), (180, 236, 12.5))):
        w = r * t
        pieza(f"rv{i}", [[-w, y0, -r], [w, y0, -r], [w, y1, -r], [-w, y1, -r]], [(0, 1, 2, 3)], M["vent_c"], "todo", liso=False, grupo=g, doble=True, afuera=(0, 0, -1))
        placa(f"rb{i}", unary_union([Polygon([(-w, y1), (w, y1), (w, y1 + 4), (-w, y1 + 4)]), Polygon([(-w, y0 - .1), (w, y0 - .1), (w, y0 + 3), (-w, y0 + 3)])]), 1.6, M["titanio"], "todo", frente(-r - .4), .2, grupo=g)
        pieza(f"rt{i}", [[-w, y1 + 4, -r], [w, y1 + 4, -r], [0, y1 + 4, 0]], [(0, 1, 2)], M["titanio"], "todo", liso=False, grupo=g, doble=True, afuera=(0, 1, 0))
        # aleta en la esquina, con su filo de neón
        a = -TAU / 12
        rr = r / math.cos(TAU / 12)
        s, c = math.sin(a), math.cos(a)
        pl = lambda u, v, w, s=s, c=c: np.stack([s * u + c * w, v, -c * u + s * w], -1)          # noqa: E731
        placa(f"rf{i}", Polygon([(rr - 1, y0), (rr + 4.5, y0), (rr + 4.5, y1 - 8), (rr + 2, y1 + 10), (rr - 1, y1 + 10)]), 1.5, M["titanio"], "todo", pl, .2, grupo=g)
        placa(f"rn{i}", Polygon([(rr + 4.4, y0 + 4), (rr + 5.0, y0 + 4), (rr + 5.0, y1 - 8), (rr + 2.5, y1 + 10), (rr + 1.9, y1 + 10), (rr + 4.4, y1 - 8.2)]), .7, M["neon_c"], "todo", pl, 0, grupo=g)
    for y in (48, 138, 208):
        r = 20 if y < 96 else 16.5 if y < 176 else 12.5
        w = r * t
        caja(f"rh{y}", [-w, y, -r - 1.2], [2 * w, 2.4, 1.6], M["titanio"], "todo", .3, grupo=g)
        caja(f"rhn{y}", [-w, y + .9, -r - 1.5], [2 * w, .6, .5], M["neon_m"], "todo", 0, grupo=g)
    c = g + "_c"
    torno("rcm", [(6, 240), (5, 250), (2.4, 262), (1.2, 296), (.3, 318), (0, 319)], [0, 0, 0], M["titanio"], "todo", 8, grupo=c)
    for k, (y, r) in enumerate(((258, 15), (272, 11), (286, 7.5))):
        torno(f"rca{k}", [(r, y - .7), (r + 1.4, y - .7), (r + 1.4, y + .7), (r, y + .7), (r, y - .7)], [0, 0, 0], M["neon_m" if k % 2 else "neon_c"], "todo", 24, grupo=c)
        for j in range(3):
            a = j / 3 * TAU
            tubo(f"rcb{k}{j}", [[0, y - 3, 0], [math.sin(a) * r, y, math.cos(a) * r]], .4, M["titanio"], "todo", 4, grupo=c)


def rasca_b(M, g="rasca_b"):
    """Torre que se va torciendo piso por piso."""
    SIM[g], SIM[g + "_c"] = 4, 1
    n, pisos = 7, 30

    def arco(r, y, gi):
        p = superelipse(r, r, 4 * (n - 1), 4.5, 0, 0, y, math.radians(gi))[:n].copy()
        a = math.radians(gi * 0)
        return p if not a else p
    for k in range(pisos):
        y = k * 8
        q = k / (pisos - 1)
        r = 17 * (1 - .42 * q ** 1.4) * (1 + .10 * math.sin(q * math.pi))
        # se tuerce: cada piso gira un poco respecto al de abajo
        def gira(p, g_):
            a = math.radians(g_)
            return np.stack([p[:, 0] * math.cos(a) - p[:, 2] * math.sin(a), p[:, 1], p[:, 0] * math.sin(a) + p[:, 2] * math.cos(a)], -1)
        g0 = k * 4.0
        v = lambda rr, yy: gira(arco(rr, yy, 0), g0)                                              # noqa: E731
        anillos(f"bv{k}", [v(r - 1.2, y + 1.6), v(r - 1.2, y + 8)], M["vent_m"], "todo", cerrado=False, grupo=g, liso=False, doble=True, afuera=(1, 0, -1))
        anillos(f"bp{k}", [v(r - 2, y), v(r + .8, y), v(r + .8, y + 1.6), v(r - 2, y + 1.6)], M["titanio"], "todo", cerrado=False, grupo=g, liso=False, doble=False, afuera=(1, 0, -1))
        if k % 3 == 0:
            anillos(f"bn{k}", [v(r + .8, y + .5), v(r + 1.2, y + .5), v(r + 1.2, y + 1.1), v(r + .8, y + 1.1)], M["neon_m"], "todo", cerrado=False, grupo=g, liso=False, afuera=(1, 0, -1))
    c = g + "_c"
    torno("bct", [(11, 240), (10, 242), (0, 243)], [0, 0, 0], M["titanio"], "todo", 16, grupo=c)
    torno("bca", [(1.2, 242), (.8, 262), (.2, 280), (0, 281)], [0, 0, 0], M["titanio"], "todo", 6, grupo=c)
    caratula_f(M, "bcr", c, 262)


def caratula_f(M, pre, g, y):
    """Un reloj holográfico (dos caras) flotando sobre la torre."""
    r = 13
    torno(pre, [(r, -.4), (r + 1, -.4), (r + 1, .4), (r, .4), (r, -.4)], [0, y, 0], M["neon_c"], "todo", 32, "z", grupo=g)
    for h in range(12):
        a = h / 12 * TAU
        placa(f"{pre}{h}", box(-.45, r - (4.2 if h % 3 == 0 else 2.6), .45, r - 1), .5, M["neon_c"], "todo", lambda u, v, w, a=a: np.stack([math.sin(a) * v + math.cos(a) * u, y + math.cos(a) * v - math.sin(a) * u, w], -1), 0, grupo=g)
    for a, l in ((-50, 7), (20, 10)):
        placa(f"{pre}m{a}", affinity.rotate(Polygon([(-.5, 0), (0, l), (.5, 0)]), a, origin=(0, 0)), .5, M["neon_m"], "todo", lambda u, v, w: np.stack([u, v + y, w], -1), 0, grupo=g)


def rasca_d(M, g="rasca_d"):
    """Dos losas gemelas unidas por puentes, con una pantalla enorme."""
    SIM[g] = 2
    for i, (x0, x1, h, z) in enumerate(((-23, -6, 250, 9), (6, 23, 205, 9))):
        pieza(f"cv{i}", [[x0, 0, -z], [x1, 0, -z], [x1, h, -z], [x0, h, -z]], [(0, 1, 2, 3)], M["vent_c" if i else "vent_m"], "todo", liso=False, grupo=g, doble=True, afuera=(0, 0, -1))
        lado = x0 if i == 0 else x1
        pieza(f"cw{i}", [[lado, 0, -z], [lado, 0, z], [lado, h, z], [lado, h, -z]], [(0, 1, 2, 3)], M["vent_c"], "todo", liso=False, grupo=g, doble=True, afuera=(-1 if i == 0 else 1, 0, 0))
        pieza(f"ct{i}", [[x0, h, -z], [x1, h, -z], [x1, h, 0], [x0, h, 0]], [(0, 1, 2, 3)], M["titanio"], "todo", liso=False, grupo=g, doble=True, afuera=(0, 1, 0))
        for k in range(9):
            y = k * h / 8
            caja(f"cb{i}{k}", [x0 - .6, y - 1, -z - .9], [x1 - x0 + 1.2, 2.2, 1.2], M["titanio"], "todo", .2, grupo=g)
        for x in (x0, x1):
            caja(f"ce{i}{x}", [x - .8, 0, -z - 1], [1.6, h + 7, 1.6], M["titanio"], "todo", .2, grupo=g)
            caja(f"cn{i}{x}", [x - .3, 6, -z - 1.5], [.6, h - 2, .6], M["neon_c" if i else "neon_m"], "todo", 0, grupo=g)
    for y in (52, 118, 176):
        caja(f"cp{y}", [-7, y, -4.5], [14, 7, 4.5], M["titanio"], "todo", .5, grupo=g)
        caja(f"cpn{y}", [-6, y + 2.6, -4.9], [12, 1.6, .6], M["neon_o"], "todo", 0, grupo=g)
    # la pantalla: un reloj enorme de números romanos
    caja("cs", [-21, 190, -11.6], [13, 46, 1.6], M["titanio"], "todo", .3, grupo=g)
    for k, n in enumerate(("XII", "I", "II", "III")):
        letra(f"csl{k}", n, 9, .5, M["neon_c" if k % 2 else "neon_m"], "todo", lambda u, v, w, k=k: np.stack([-14.5 + u, 229 - k * 10.6 + v, -12 - w], -1), bisel=0, grupo=g)


def nave(M, g="nave"):
    SIM[g] = 1
    t = np.linspace(0, 1, 9)
    an = lambda q: 3.4 * math.sin(math.pi * min(1, q * .8 + .1)) ** .7                              # noqa: E731
    anillos("nc", [superelipse(an(q), an(q) * .55, 10, 2.6, 0, 0, 0)[:, [0, 2, 1]] * [1, 1, 1] + [0, .25 * math.sin(math.pi * q), -11 + 22 * q] for q in t], M["titanio"], "todo", tapa0=True, tapa1=True, grupo=g)
    torno("nv", [(0, 1.6), (1.5, 1.2), (2.0, 0)], [0, 1.4, -3], M["neon_c"], "todo", 8, grupo=g)
    for s in (-1, 1):
        pieza(f"na{s}", [[2 * s, .2, -1], [10 * s, -.6, 7], [10 * s, -.6, 10], [2 * s, .2, 9], [2 * s, -.6, -1], [2 * s, -.6, 9]], [(0, 1, 2, 3), (4, 5, 2, 1)], M["titanio"], "todo", liso=False, grupo=g, doble=True, afuera=(0, 1, 0))
        tubo(f"nt{s}", [[10 * s, -.6, 3], [10 * s, -.6, 12]], 1.2, M["titanio"], "todo", 6, grupo=g)
        torno(f"nf{s}", [(0, 1.0), (1.1, .6), (1.3, 0)], [10 * s, -.6, 12.6], M["neon_m"], "todo", 8, "z", grupo=g, doble=True)
    torno("nm", [(0, .8), (2, .4), (2.2, 0)], [0, .1, 11.4], M["neon_m"], "todo", 8, "z", grupo=g, doble=True)
    for s in (-1, 1):
        caja(f"nl{s}", [1.2 * s - .5, -.2, -10.6], [1, .6, 1], M["neon_o"], "todo", 0, grupo=g)


def anillo(M, g="anillo"):
    """Un aro enorme de luz con las doce horas (radio 100)."""
    SIM[g], SIM[g + "_c"] = 12, 1
    a = np.linspace(-TAU / 24, TAU / 24, 7)
    p = lambda r, y: np.stack([r * np.sin(a), np.full(7, float(y)), -r * np.cos(a)], -1)            # noqa: E731
    anillos("oa", [p(97, -3), p(103, -3), p(103.8, 0), p(103, 3), p(97, 3), p(96.4, 0), p(97, -3)], M["titanio"], "todo", cerrado=False, grupo=g, liso=False, afuera=(0, 0, -1))
    for r, y, m in ((96.2, .8, "neon_c"), (104, .6, "neon_m")):
        anillos(f"on{r}", [p(r, -y), p(r + .7, -y), p(r + .7, y), p(r, y), p(r, -y)], M[m], "todo", cerrado=False, grupo=g, liso=False, afuera=(0, 0, -1))
    for k in range(4):
        x = (k - 1.5) / 4 * TAU / 12
        caja(f"oc{k}", [math.sin(x) * 100 - 2.4, 2.6, -math.cos(x) * 100 - 2.4], [4.8, 1.8, 4.8], M["titanio"], "todo", .4, grupo=g)
    for h in range(12):
        b = h / 12 * TAU
        letra(f"oh{h}", ROM[h], 17, .9, M["neon_c"], "todo", lambda u, v, w, b=b: np.stack([math.sin(b) * (97 - w) - math.cos(b) * u, 15 + v, -math.cos(b) * (97 - w) - math.sin(b) * u], -1), bisel=0, grupo=g + "_c")


# ------------------------------------------------------------------ la caída
def aro(M, g="aro"):
    """Un aro de torre de reloj, de piedra y bronce (radio 100), roto: el pozo por el que se cae."""
    SIM[g], SIM[g + "_c"] = 12, 1
    a = np.linspace(-TAU / 24, TAU / 24, 7)
    p = lambda r, y: np.stack([r * np.sin(a), np.full(7, float(y)), -r * np.cos(a)], -1)            # noqa: E731
    anillos("aa", [p(95, -9), p(108, -9), p(108, 9), p(95, 9), p(95, -9)], M["ruina"], "todo", cerrado=False, grupo=g, liso=False)
    for y in (-8, 8):
        anillos(f"ab{y}", [p(93.4, y - 1.6), p(95.4, y - 1.6), p(95.4, y + 1.6), p(93.4, y + 1.6), p(93.4, y - 1.6)], M["bronce"], "todo", cerrado=False, grupo=g, liso=False)
    for k in (0, 1, 3, 4):
        x = (k - 2) / 5 * TAU / 12
        s, c = math.sin(x), math.cos(x)
        placa(f"at{k}", box(-1.6 if k == 2 else -.6, -6, 1.6 if k == 2 else .6, 6), 1.2, M["luz" if k == 2 else "oro"], "todo", lambda u, v, w, s=s, c=c: np.stack([s * (94.6 - w) + c * u, v, -c * (94.6 - w) + s * u], -1), 0, grupo=g)
    x = TAU / 24
    torno("ac", [(6, -16), (7, -12), (5.5, -9), (5.5, 9), (7, 12), (6, 15), (0, 30)], [math.sin(x) * 101, 0, -math.cos(x) * 101], M["ruina"], "todo", 8, grupo=g, liso=False)
    for h in range(12):
        b = h / 12 * TAU
        letra(f"ah{h}", ROM[h], 12, 1.4, M["luz"], "todo", lambda u, v, w, b=b: np.stack([math.sin(b) * (92 - w) - math.cos(b) * u, v, -math.cos(b) * (92 - w) - math.sin(b) * u], -1), bisel=0, grupo=g + "_c")


def isla(M, g="isla"):
    """Un pedazo del piso del reloj arrancado, con su roca debajo."""
    SIM[g] = 1
    r = np.random.default_rng(5)
    n = 26
    a = np.arange(n) / n * TAU
    f = 1 + .22 * np.sin(a * 3 + 1) + r.uniform(-.10, .10, n)
    an = []
    for y, k in ((0, 1), (-2, 1.03), (-7, .92), (-15, .74), (-25, .48), (-37, .22), (-46, .05)):
        q = f * k * 24 * (1 + (r.uniform(-.14, .14, n) if y < -2 else 0))
        an.append(np.stack([np.sin(a) * q, y + (r.uniform(-2.4, 2.4, n) if y < -2 else np.zeros(n)), -np.cos(a) * q], -1))
    anillos("ir", an, M["roca"], "todo", tapa1=True, grupo=g, liso=False)
    borde = Polygon([(x, -z) for x, _, z in an[0]])
    pl = lambda u, v, w: np.stack([u, w, -v], -1)                                                 # noqa: E731
    placa("ip", borde.buffer(-.4), 1.2, M["ruina"], "todo", lambda u, v, w: pl(u, v, w + .6), .3, grupo=g)
    c = (14, -26)
    for rr, m in ((34, "bronce"), (24, "oro"), (41, "oro")):
        q = Point(*c).buffer(rr, 24).difference(Point(*c).buffer(rr - 1.3, 24)).intersection(borde.buffer(-1.2))
        if not q.is_empty:
            placa(f"ic{rr}", q, .6, M[m], "todo", lambda u, v, w: pl(u, v, w + 1.4), 0, grupo=g)
    letra("il", "XI", 9, .6, M["luz"], "todo", lambda u, v, w: pl(u * .9 - 7, v + 10, w + 1.4), bisel=0, grupo=g)
    torno("io", [(4.2, 0), (4.2, 2), (3.2, 3), (3.2, 21)], [-9, 1, 9], M["ruina"], "todo", 8, grupo=g, liso=False, tapa1=True)
    torno("iq", [(3.2, 0), (3.2, 8)], [10, 1, 12], M["ruina"], "todo", 8, grupo=g, liso=False, tapa1=True)


def escalera(M, g="escalera"):
    SIM[g] = 1
    torno("sp", [(0, -12), (3.4, 0), (3.4, 110), (0, 124)], [0, 0, 0], M["ruina"], "todo", 8, grupo=g, liso=False)
    for k in range(34):
        a = k * 16.5
        q = affinity.rotate(Polygon([(-2.4, 2.6), (-4.6, 17), (4.6, 17), (2.4, 2.6)]), -a, origin=(0, 0))
        placa(f"se{k}", q, 2.2, M["ruina"], "todo", lambda u, v, w, k=k: np.stack([u, k * 3.1 + 2 + w, -v], -1), .25, grupo=g)
        if k % 3 == 0:
            b = math.radians(a)
            torno(f"sb{k}", [(.5, 0), (.5, 9), (.9, 10), (0, 11.5)], [math.sin(b) * 16, k * 3.1 + 3, -math.cos(b) * 16], M["oro"], "todo", 5, grupo=g)
    b = [math.radians(k * 16.5) for k in range(0, 34)]
    tubo("sh", [[math.sin(q) * 16, k * 3.1 + 12.6, -math.cos(q) * 16] for k, q in enumerate(b)], .6, M["oro"], "todo", 5, grupo=g)


# ------------------------------------------------------------------ la arena, en cada época (16 medidas = 1 bloque a escala 1; van a escala 2)
def columna(M, g="columna"):
    """Un pilar de la arena cuando estaba entero. Por dentro caben los bloques de verdad (3 x 3)."""
    SIM[g], SIM[g + "_c"] = 4, 1
    P, L = M["caliza"], M["caliza_l"]
    w = 12.6
    pieza("pf", [[-w, 0, -w], [w, 0, -w], [w, 118, -w], [-w, 118, -w]], [(0, 1, 2, 3)], P, "todo", liso=False, grupo=g, doble=True, afuera=(0, 0, -1))
    # medias cañas al frente y en la esquina
    for x in (-7.2, 0, 7.2):
        torno(f"pc{x}", [(2.9, 8), (2.9, 11), (2.1, 13), (2.1, 98), (3.0, 100), (3.0, 103), (2.2, 104)], [x, 0, -w - .2], L, "todo", 8, grupo=g)
        torno(f"pa{x}", [(2.1, 52), (2.9, 53), (2.9, 56), (2.1, 57)], [x, 0, -w - .2], M["oro"], "todo", 8, grupo=g)
    torno("pe", [(4.4, 6), (4.4, 12), (3.2, 14), (3.2, 100), (4.6, 103), (4.6, 107), (3.4, 110), (3.4, 120), (4.2, 121), (4.2, 124), (0, 146)], [-w, 0, -w], P, "todo", 8, grupo=g, liso=False)
    torno("pg", [(0, 144), (1.1, 145.4), (.5, 147), (1.3, 149), (0, 154)], [-w, 0, -w], M["oro"], "todo", 6, grupo=g)
    torno("ph", [(3.2, 52), (4.1, 53), (4.1, 56), (3.2, 57)], [-w, 0, -w], M["oro"], "todo", 8, grupo=g)
    for y, e, h in ((0, 4.2, 5), (5, 2.8, 3), (104, 2.6, 3), (117, 3.4, 4.4)):
        q = w + e
        pieza(f"pl{y}", [[-q, y, -q], [q, y, -q], [q, y + h * .7, -q], [-q, y + h * .7, -q], [-(q - 1), y + h, -(q - 1)], [q - 1, y + h, -(q - 1)], [-(w - 2), y + h, -(w - 2)], [w - 2, y + h, -(w - 2)], [-(w - 2), y, -(w - 2)], [w - 2, y, -(w - 2)]],
              [(0, 1, 2, 3), (3, 2, 5, 4), (4, 5, 7, 6), (8, 9, 1, 0)], L, "todo", liso=False, grupo=g, doble=True, afuera=(0, .3, -1))
    # el friso: la hora de bronce en cada cara
    placa("pr", Point(0, 110.6).buffer(3.6, 8), 1.2, M["bronce"], "todo", frente(-w - 1.2), .2, grupo=g)
    placa("ps", Point(0, 110.6).buffer(4.4, 10).difference(Point(0, 110.6).buffer(3.5, 10)), 1.8, M["oro"], "todo", frente(-w - 1.2), .2, grupo=g)
    placa("pt", unary_union([affinity.rotate(box(-.45, 110.6, .45, 113.6), 40, origin=(0, 110.6)), affinity.rotate(box(-.35, 110.6, .35, 113.9), -60, origin=(0, 110.6))]), .6, M["luz"], "todo", frente(-w - 2.5), 0, grupo=g)
    # arriba, un templete con su campana
    for s in (-1, 1):
        torno(f"pq{s}", [(1.5, 121), (1.5, 140), (2.1, 141), (2.1, 143)], [8 * s, 0, -8], L, "todo", 8, grupo=g)
    f = ojiva(0, 121, 12, 19)
    placa("pu", box(-10, 121, 10, 145).difference(f), 2, P, "todo", frente(-8.6), .2, grupo=g)
    placa("pv", f.buffer(.9).difference(f.buffer(-.1)).intersection(box(-40, 121, 40, 200)), 1, L, "todo", frente(-10.4), .2, grupo=g)
    pieza("pw", [[-11, 145, -11], [11, 145, -11], [.3, 172, -.3], [-.3, 172, -.3]], [(0, 1, 2, 3)], M["tejas"], "todo", liso=False, grupo=g, doble=True, afuera=(0, .3, -1))
    tubo("px", [[-11, 145, -11], [0, 172, 0]], .6, M["oro"], "todo", 5, grupo=g)
    caja("py", [-11.6, 143.4, -11.6], [23.2, 2, 11.6], L, "todo", .3, grupo=g)
    c = g + "_c"
    E.campana_("pcam", [0, 122, 0], .42, M["bronce"], M["dentro"], "todo", 16, c, 8)
    caja("pcb", [-12, 119.6, -12], [24, 1.4, 24], L, "todo", .1, grupo=c)
    torno("pcf", [(.5, 170), (1.3, 173), (.5, 175), (1.8, 177.6), (.4, 180), (0, 190)], [0, 0, 0], M["oro"], "todo", 8, grupo=c)


def arcada(M, g="arcada"):
    """El arco apuntado que une dos pilares (12.4 bloques de eje a eje), con su tracería y su lámpara colgada."""
    SIM[g], SIM[g + "_c"] = 2, 1
    P, L = M["caliza"], M["caliza_l"]
    W = 40
    f = ojiva(0, 34, 66, 62)
    cu = [ojiva(x, 99, 8, 12) for x in (-33, -22, 22, 33)]
    ro = Point(0, 106).buffer(6.4, 10)
    V_ = []
    muro = box(-W, 52, W, 116).difference(unary_union([f, ro] + cu))
    import shapely
    for q in shapely.constrained_delaunay_triangles(muro).geoms:          # a mano: una cara con tantos huecos sale con las caras volteadas
        muros_ = [(u, v, -3.4) for u, v in list(q.exterior.coords)[:3]]
        V_.extend(muros_)
    pieza("am", V_, [(k, k + 1, k + 2) if (V_[k + 1][0] - V_[k][0]) * (V_[k + 2][1] - V_[k][1]) > (V_[k + 2][0] - V_[k][0]) * (V_[k + 1][1] - V_[k][1]) else (k, k + 2, k + 1) for k in range(0, len(V_), 3)], P, "todo", liso=False, grupo=g, doble=True, afuera=(0, 0, -1))
    placa("ar", f.buffer(2.0).difference(f.buffer(-.2)).intersection(box(-W, 52, W, 200)), 2.2, L, "todo", frente(-3.2), .4, grupo=g)
    placa("ao", f.buffer(2.9).difference(f.buffer(2.2)).intersection(box(-W, 52, W, 200)), 1.0, M["oro"], "todo", frente(-3.6), .2, grupo=g)
    placa("arr", ro.buffer(1.3).difference(ro.buffer(-.3)), 1.6, L, "todo", frente(-3.2), .3, grupo=g)
    placa("arv", ro.buffer(.4), .5, M["vitral"], "todo", frente(-2.5), 0, grupo=g)
    for i, q in enumerate(cu):
        placa(f"ac{i}", q.buffer(.8).difference(q.buffer(-.1)), 1.0, L, "todo", frente(-3.4), .2, grupo=g)
        placa(f"av{i}", q.buffer(.3), .5, M["vitral"], "todo", frente(-2.5), 0, grupo=g)
    pt = [(u, v) for u, v in f.exterior.coords if v >= 52]
    pieza("ai", [[u, v, z] for z in (-3.4, 0) for u, v in pt], [(k, k + 1, len(pt) + k + 1, len(pt) + k) for k in range(len(pt) - 1)], P, "todo", liso=False, grupo=g, doble=True, afuera=(0, -1, 0))
    caja("ah", [-W, 115, -5.4], [2 * W, 3.4, 5.4], L, "todo", .4, grupo=g)
    for k in range(11):
        caja(f"ad{k}", [-W + 1.6 + k * 7.2, 118.4, -5], [4.4, 5, 2.4], L, "todo", .3, grupo=g)
    c = g + "_c"
    tubo("al", [[0, 96, 0], [0, 78, 0]], .35, M["oro"], "todo", 5, grupo=c)
    torno("am2", [(0, 68), (1.2, 69), (2.8, 71), (2.8, 76), (1.2, 78), (0, 79)], [0, 0, 0], M["luz"], "todo", 8, grupo=c, liso=False)
    torno("an", [(3.4, 70.4), (3.9, 70.8), (3.9, 71.6), (3.2, 72)], [0, 0, 0], M["oro"], "todo", 8, grupo=c, liso=False)
    torno("ap", [(3.2, 75.4), (3.6, 76), (1.4, 79), (.4, 80)], [0, 0, 0], M["oro"], "todo", 8, grupo=c, liso=False)


def pilon(M, g="pilon"):
    """El mismo pilar, en el futuro: una antena de titanio con un núcleo de luz abierto en canal y dos anillos que flotan."""
    SIM[g], SIM[g + "_c"] = 4, 1
    t = M["titanio"]
    pe = [(15.5, 0), (15.5, 5), (13.4, 8), (13.0, 96), (14.6, 100), (14.6, 108), (10, 124), (4, 168)]
    for i in range(len(pe) - 1):
        (a, y0), (b, y1) = pe[i], pe[i + 1]
        pieza(f"qf{i}", [[-a, y0, -a], [a, y0, -a], [b, y1, -b], [-b, y1, -b]], [(0, 1, 2, 3)], t, "todo", liso=False, grupo=g, doble=True, afuera=(0, 0, -1))
    # aristas biseladas con su filo de luz
    for s in (-1, 1):
        placa(f"qa{s}", Polygon([(s * 13.6, 8), (s * 8.4, 12), (s * 8.4, 92), (s * 13.6, 98)]), 1.6, t, "todo", frente(-13.0), .3, grupo=g)
        placa(f"qn{s}", Polygon([(s * 8.2, 12.6), (s * 7.4, 13.4), (s * 7.4, 90), (s * 8.2, 91)]), .8, M["neon_c"], "todo", frente(-13.3), 0, grupo=g)
    placa("qk", box(-2.2, 16, 2.2, 88), .7, M["neon_m"], "todo", frente(-13.1), 0, grupo=g)
    for y in (24, 40, 56, 72):
        placa(f"qb{y}", Polygon([(-7.4, y), (0, y - 4), (7.4, y), (7.4, y + 3), (0, y - 1), (-7.4, y + 3)]), 1.6, t, "todo", frente(-13.0), .2, grupo=g)
    placa("qc", box(-13, 102.6, 13, 104.6), .7, M["neon_o"], "todo", frente(-14.6), 0, grupo=g)
    placa("qd", box(-14, 1.6, 14, 3), .6, M["neon_c"], "todo", frente(-15.5), 0, grupo=g)
    pieza("qe", [[9.6, 128, -9.6], [10.6, 128, -10.6], [4.9, 168, -4.9], [4.0, 168, -4.0]], [(0, 1, 2, 3)], M["neon_c"], "todo", liso=False, grupo=g, doble=True, afuera=(1, 0, -1))
    c = g + "_c"
    for k, (y, r, m) in enumerate(((118, 21, "neon_c"), (138, 15, "neon_m"))):
        torno(f"qr{k}", [(r, y - 1.2), (r + 2.4, y - .8), (r + 2.4, y + .8), (r, y + 1.2), (r, y - 1.2)], [0, 0, 0], t, "todo", 24, grupo=c, liso=False)
        torno(f"qs{k}", [(r + 2.5, y - .45), (r + 3.0, y - .45), (r + 3.0, y + .45), (r + 2.5, y + .45)], [0, 0, 0], M[m], "todo", 24, grupo=c)
    torno("qt", [(3.0, 168), (1.4, 180), (.5, 204), (0, 205)], [0, 0, 0], t, "todo", 8, grupo=c)
    torno("qu", [(0, 203), (1.3, 205), (0, 207.6)], [0, 0, 0], M["neon_m"], "todo", 6, grupo=c)


# ------------------------------------------------------------------ la campana de cristal (con sus pedazos)
GAJOS = 9


def cristal(M, g="cristal"):
    """Huesos: marco, nucleo y 18 pedazos (p0..p17): cada golpe se lleva seis."""
    SIM[g] = 1
    per = [(3.0, 18.5), (5.4, 17.2), (6.4, 13.5), (6.9, 9), (7.8, 5), (9.4, 1.8), (10.6, 0)]
    r = np.random.default_rng(8)
    for k in range(GAJOS):
        a0, a1 = (k + .03) / GAJOS * TAU, (k + .97) / GAJOS * TAU
        co = r.uniform(7.0, 11.5)
        for m in (0, 1):
            y0, y1 = (co + .15, 18.5) if m == 0 else (0, co - .15)
            ys = np.array(sorted({y0, y1, *[y for _, y in per if y0 < y < y1]}))
            P = np.array(per[::-1])
            rr = np.interp(ys, P[:, 1], P[:, 0])
            fue, den = [], []
            for a in (a0, (a0 + a1) / 2, a1):
                e = .55 if a == (a0 + a1) / 2 else 0                       # cada gajo es una faceta con lomo
                fue.append(np.stack([np.sin(a) * (rr + e), ys, -np.cos(a) * (rr + e)], -1))
                den.append(np.stack([np.sin(a) * (rr - 1.1), ys, -np.cos(a) * (rr - 1.1)], -1))
            M_, n = len(ys), 6
            v = np.stack([fue[0], fue[1], fue[2], den[2], den[1], den[0]], 1)                     # (M, 6, 3)
            anillos(f"kp{k}{m}", v, M["cristal"], f"p{k * 2 + m}", grupo=g, liso=False, tapa0=True, tapa1=True)
    for k in range(3):
        a = (k * 3) / GAJOS * TAU
        tubo(f"kc{k}", [[math.sin(a) * (x + .4), y, -math.cos(a) * (x + .4)] for x, y in per], .42, M["oro"], "marco", 5, grupo=g)
    torno("ka", [(10.2, -.9), (11.4, -.5), (11.4, .5), (10.2, .9), (9.6, 0), (10.2, -.9)], [0, 0, 0], M["oro_g"], "marco", 27, grupo=g)
    torno("kt", [(0, 17.6), (3.6, 17.8), (4.0, 19), (2.6, 20.2), (1.4, 21), (1.8, 22.4), (0, 23.4)], [0, 0, 0], M["oro"], "marco", 12, grupo=g)
    tubo("kg", [[math.sin(a) * 2.0, 25 - math.cos(a) * 2.0, 0] for a in np.linspace(0, TAU, 13)[:-1]], .5, M["oro"], "marco", 5, cerrado=True, grupo=g)
    torno("kn", [(0, 3.2), (2.6, 5.4), (3.3, 8), (2.4, 11), (0, 13)], [0, 0, 0], M["luz"], "nucleo", 8, grupo=g, liso=False)
    for k in range(12):
        a = k / 12 * TAU
        placa(f"kr{k}", Polygon([(-.5, 0), (.5, 0), (0, 2.6)]), .5, M["oro"], "marco", lambda u, v, w, a=a: np.stack([math.sin(a) * (11.2 + v) + math.cos(a) * u, w, -math.cos(a) * (11.2 + v) + math.sin(a) * u], -1), 0, grupo=g)


EPOCAS = {"pasado": (torre, aguja_g, viaducto, grua), "futuro": (rasca_a, rasca_b, rasca_d, nave, anillo), "caida": (aro, isla, escalera), "cristal": (cristal,), "arena": (columna, arcada, pilon)}
CRECE = {"nave": .8, "grua": .8, "torre_c": .6, "aguja_g": .9, "escalera": .8}


def hacer(fs):
    T.FASES.clear()
    T.limpiar()
    M = materiales()
    for f in fs:
        f(M)
    print("CARAS", {g: sum(len(o.data.polygons) for o in T.PARTES if o["grupo"] == g) * SIM[g] for g in SIM if any(o["grupo"] == g for o in T.PARTES)}, flush=True)


def copias(o, n):
    """Los otros gajos de una pieza (mallas aparte, ya giradas)."""
    r = []
    for k in range(1, n):
        m = o.data.copy()
        m.transform(Matrix.Rotation(k / n * TAU, 4, "Z"))
        q = bpy.data.objects.new(f"{o.name}~{k}", m)
        bpy.context.scene.collection.objects.link(q)
        r.append(q)
    return r


def ver(nom, ruta, giro=30, alto=.55, lejos=1.5, mira=.5, mu=14):
    f = [x for e in EPOCAS.values() for x in e if x.__name__ == nom][0]
    hacer([f])
    for o in list(T.PARTES):
        copias(o, SIM[o["grupo"]])
    E.estudio()
    E.brillo_a_superficie()
    p = np.concatenate([np.array([o.matrix_world @ Vector(c) for c in o.bound_box]) for o in bpy.context.scene.objects if o.type == "MESH"])
    a, b_ = p.min(0), p.max(0)
    t = float(np.linalg.norm(b_ - a))
    s = bpy.context.scene
    cam = bpy.data.cameras.new("c")
    cam.lens = 50
    o = bpy.data.objects.new("c", cam)
    s.collection.objects.link(o)
    c = Vector(((a + b_) / 2)[:2].tolist() + [a[2] + (b_[2] - a[2]) * mira])
    g = math.radians(giro)
    ojo = Vector((c.x + math.sin(g) * t * lejos, c.y - math.cos(g) * t * lejos, a[2] + (b_[2] - a[2]) * alto))
    o.location = ojo
    o.rotation_euler = (c - ojo).to_track_quat("-Z", "Y").to_euler()
    s.camera = o
    s.render.resolution_x, s.render.resolution_y = (700, 900) if b_[2] - a[2] > (b_[0] - a[0]) * 1.2 else (1000, 700)
    s.cycles.samples = mu
    s.render.filepath = ruta
    bpy.ops.render.render(write_still=True)


def hornear(ep):
    import hornear as H
    import esqueleto as Q
    hacer(EPOCAS[ep])
    gr = {}
    for o in T.PARTES:
        gr.setdefault(o["grupo"], []).append(o)
    obs = [H.unir(v, k) for k, v in gr.items()]
    for o in obs:
        o.name = o.data.name = [k for k, v in gr.items() if v[0] == o][0]
    H.TAM = 1024 if ep == "cristal" else 2048
    H.desplegar(obs, margen=.0014, angulo=50, crece=CRECE)
    E.estudio(bake=True)
    for o in bpy.context.scene.objects:
        if o.type == "LIGHT":
            o.hide_render = True                                          # sin sol: el sol de cada época lo pone el juego
    s = bpy.context.scene
    s.cycles.use_denoising = False
    s.cycles.max_bounces = 3
    bpy.context.view_layer.update()
    otros = {o.name: copias(o, SIM[o.name]) for o in obs}
    tex, mm = os.path.join(Q.RES, "textures", "epocas"), os.path.join(Q.RES, "mallas")
    os.makedirs(tex, exist_ok=True)
    E.poner_fase(2)

    def horno(im, tipo, mu):
        s.cycles.samples = mu
        H.apuntar(im, obs)
        for o in obs:                                                      # con sus gajos y su centro alrededor, para la sombra
            base = o.name.removesuffix("_c")
            for q in s.objects:
                if q.type == "MESH":
                    n = q.name.split("~")[0].removesuffix("_c")
                    q.hide_render = n != base
            bpy.ops.object.select_all(action="DESELECT")
            o.select_set(True)
            bpy.context.view_layer.objects.active = o
            bpy.ops.object.bake(type=tipo, margin=5, use_clear=False)
            print("HORNO", ep, tipo, o.name, flush=True)
    H.solo_brillo(True, obs)
    solo = os.environ.get("SOLO_MALLA")                                     # vuelve a sacar las mallas con las texturas que ya están
    if solo:
        from PIL import Image
        a = np.asarray(Image.open(os.path.join(tex, ep + "_luz.png")).convert("RGB")) / 255
    else:
        im = H.imagen("b", H.TAM)
        horno(im, "EMIT", 4)
        a = H.pixeles(im)[..., :3]
        H.guardar(a, os.path.join(tex, ep + "_luz.png"), 128)
    br = a.max(2)
    if ep == "cristal":
        viejo = Q.HUESOS
        Q.HUESOS = [(h, None, [0, 24, 0], [0, 0, 0]) for h in ["marco", "nucleo"] + [f"p{i}" for i in range(GAJOS * 2)]]
        H.exportar(obs, os.path.join(mm, "cristal.malla"), brillo=br)
        Q.HUESOS = viejo
    else:
        for o in obs:
            if o.name.endswith("_c"):
                continue
            todos = [o] + otros[o.name] + [q for q in obs if q.name == o.name + "_c"]
            for q in todos:
                q.vertex_groups.clear()
            H.exportar(todos, os.path.join(mm, o.name + ".malla"), con_huesos=False, brillo=br)
    if solo:
        return
    H.solo_brillo(False, obs)
    im = H.imagen("c", H.TAM)
    horno(im, "COMBINED", int(os.environ.get("MUESTRAS", 24)))
    H.guardar(H.componer(H.pixeles(im))[..., :3], os.path.join(tex, ep + ".png"), 256)
    print("LISTO", ep, flush=True)


if __name__ == "__main__":
    if sys.argv[1] == "ver":
        ver(sys.argv[2], sys.argv[3], *[float(x) for x in sys.argv[4:8]])
    else:
        for e in sys.argv[2:] or list(EPOCAS):
            SIM.clear()
            hornear(e)
