"""Las paletas y los pinceles de End Update: con esto se pintan el dragón, la campana y lo que siga (ver escultor.py)."""
import math

import numpy as np

from escultor import Pintura, azar, celdas, nube, rayon

RAMPAS = {
    # de la sombra fría a la luz: nunca negro puro ni gris
    "obsi": [(9, 7, 20), (16, 12, 33), (25, 19, 49), (37, 29, 67), (52, 42, 88), (71, 58, 113), (96, 80, 143), (131, 112, 178), (184, 166, 220)],
    "piel": [(14, 10, 26), (24, 17, 42), (36, 26, 60), (50, 37, 79), (66, 50, 99), (84, 65, 120), (106, 84, 143), (136, 112, 170)],
    "panza": [(38, 24, 46), (62, 42, 70), (90, 66, 96), (120, 92, 122), (150, 121, 146), (180, 151, 168), (208, 183, 190), (232, 215, 214)],
    "hueso": [(40, 28, 44), (70, 53, 70), (104, 84, 96), (140, 118, 122), (174, 153, 148), (204, 187, 174), (228, 215, 198), (246, 239, 224)],
    "bronce": [(34, 15, 20), (62, 30, 26), (96, 50, 31), (134, 76, 38), (172, 106, 48), (206, 142, 64), (236, 184, 94), (254, 228, 150)],
    "oxido": [(18, 34, 38), (30, 56, 58), (46, 84, 80), (68, 116, 104), (98, 150, 130), (140, 186, 160)],
    "cristal": [(46, 10, 92), (76, 20, 140), (112, 38, 188), (150, 62, 224), (188, 98, 246), (218, 148, 255), (242, 204, 255), (255, 246, 255)],
    "tela": [(24, 8, 36), (38, 12, 56), (56, 18, 78), (78, 27, 104), (104, 40, 132), (134, 58, 162), (168, 86, 194), (206, 132, 226)],
    "carne": [(26, 6, 26), (48, 10, 42), (76, 18, 62), (110, 30, 86), (146, 50, 112), (184, 84, 144)],
    "hierro": [(16, 16, 24), (28, 28, 40), (44, 44, 60), (64, 64, 84), (90, 90, 112), (122, 122, 146), (166, 166, 190), (216, 216, 234)],
    "piedra": [(16, 12, 26), (28, 22, 42), (44, 36, 62), (64, 54, 84), (88, 76, 110), (118, 104, 140), (156, 142, 176)],
}

# las variantes del dragón (al revivirlo): los mismos dibujos con otras rampas. Lo que no se nombra se queda igual
VARIANTES = {
    "brasa": {
        "obsi": [(12, 6, 8), (24, 11, 13), (38, 18, 18), (56, 27, 24), (77, 38, 30), (104, 54, 38), (138, 78, 50), (182, 116, 72), (232, 176, 120)],
        "piel": [(18, 8, 10), (32, 14, 15), (50, 22, 20), (70, 32, 26), (92, 44, 32), (118, 60, 40), (148, 82, 52), (184, 112, 72)],
        "panza": [(44, 16, 14), (74, 28, 20), (108, 44, 26), (142, 66, 34), (176, 94, 46), (206, 126, 64), (230, 164, 92), (250, 208, 140)],
        "cristal": [(96, 12, 4), (150, 26, 4), (204, 54, 6), (240, 96, 14), (255, 146, 36), (255, 192, 76), (255, 228, 140), (255, 250, 220)],
        "tela": [(32, 6, 6), (56, 11, 8), (86, 19, 10), (120, 31, 12), (158, 50, 16), (196, 78, 24), (228, 118, 40), (252, 172, 76)],
        "carne": [(34, 4, 2), (64, 8, 4), (104, 18, 6), (150, 36, 10), (196, 66, 18), (236, 110, 40)],
        "hueso": [(30, 18, 18), (54, 34, 30), (84, 56, 46), (118, 84, 66), (154, 116, 90), (190, 152, 118), (222, 190, 150), (248, 228, 192)],
    },
    "escarcha": {
        "obsi": [(8, 14, 28), (14, 25, 46), (22, 40, 68), (33, 59, 94), (48, 82, 122), (70, 110, 152), (102, 146, 184), (148, 190, 216), (212, 236, 246)],
        "piel": [(12, 18, 34), (20, 31, 54), (31, 48, 78), (46, 69, 104), (64, 93, 130), (88, 120, 156), (118, 152, 184), (156, 188, 212)],
        "panza": [(44, 66, 92), (70, 98, 126), (100, 132, 158), (132, 164, 186), (164, 194, 210), (192, 218, 228), (216, 236, 242), (240, 250, 252)],
        "cristal": [(10, 60, 120), (18, 92, 164), (34, 130, 204), (64, 170, 232), (112, 206, 248), (164, 230, 255), (210, 246, 255), (246, 255, 255)],
        "tela": [(8, 24, 50), (14, 40, 76), (24, 62, 106), (38, 90, 140), (60, 124, 174), (92, 160, 204), (138, 198, 228), (198, 234, 248)],
        "carne": [(14, 16, 48), (26, 32, 78), (44, 56, 112), (70, 88, 146), (104, 128, 182), (148, 172, 214)],
        "hueso": [(40, 56, 78), (66, 88, 112), (98, 124, 146), (132, 160, 180), (166, 194, 208), (198, 222, 232), (224, 241, 246), (246, 254, 255)],
        "bronce": [(20, 28, 44), (36, 48, 70), (58, 74, 100), (86, 106, 134), (120, 142, 168), (158, 180, 202), (200, 218, 232), (240, 250, 255)],
    },
    "tormenta": {
        "obsi": [(7, 9, 14), (13, 17, 25), (21, 28, 39), (32, 42, 56), (46, 59, 76), (65, 81, 100), (92, 110, 130), (132, 150, 168), (194, 208, 220)],
        "piel": [(11, 13, 20), (19, 23, 33), (30, 36, 49), (44, 52, 67), (60, 70, 87), (80, 91, 109), (104, 116, 134), (136, 148, 164)],
        "panza": [(34, 38, 44), (56, 62, 68), (82, 90, 94), (110, 118, 120), (140, 148, 146), (170, 176, 170), (200, 204, 194), (228, 230, 218)],
        "cristal": [(70, 58, 4), (116, 98, 6), (164, 142, 12), (208, 186, 30), (240, 220, 66), (255, 240, 118), (255, 250, 182), (255, 255, 240)],
        "tela": [(12, 16, 26), (20, 27, 42), (32, 42, 62), (48, 60, 84), (70, 84, 108), (112, 122, 128), (178, 178, 132), (242, 230, 130)],
        "carne": [(20, 14, 34), (36, 26, 56), (56, 44, 84), (82, 68, 112), (112, 98, 142), (148, 136, 174)],
        "hueso": [(28, 32, 36), (50, 56, 60), (78, 86, 88), (110, 118, 116), (144, 150, 144), (180, 184, 172), (212, 214, 198), (242, 242, 224)],
    },
}


def suave(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def piel(tono=0.44, tam=(3.4, 2.7, 4.4), rampa="piel", fuerza=1.0, sem=0, sube=0.0, y0=0, y1=1):
    """Cuero con escamas irregulares, cada una abombada; por zonas se pierden y queda liso (eso evita que parezca un mosaico)."""
    def f(p):
        orilla, n, d = celdas(p.x, p.y, p.z, tam, sem)
        zona = suave(0.30, 0.62, nube(p.x, p.y, p.z, 9.0, sem + 5)) * 0.75 + 0.25
        k = zona * fuerza
        bulto = d[1] * 0.42 - d[2] * 0.20
        t = tono + (0.12 * (n - 0.5) + bulto * 0.36) * k + (nube(p.x, p.y, p.z, 13, sem + 9) - 0.5) * 0.16
        t = np.where(orilla < 0.13, t - 0.17 * k, t)
        t = np.where((orilla < 0.24) & (orilla >= 0.13) & (d[1] > 0.12), t + 0.10 * k, t)
        t = t + sube * np.clip((p.y - y0) / max(0.1, y1 - y0), 0, 1)
        return Pintura(p, rampa, t)
    return f


def largo(p, eje, hacia):
    """0 en la raíz de la pieza, 1 en su punta."""
    v = (p.lx / p.sx, p.ly / p.sy, p.lz / p.sz)[eje] + 0.5
    return v if hacia > 0 else 1 - v


def orillas(p):
    """Distancia (en píxeles) a cada orilla de la cara: abajo-u, arriba-u, abajo-v, arriba-v."""
    return p.u, p.nu - 1 - p.u, p.v, p.nv - 1 - p.v


EJE_U = {"north": 0, "south": 0, "up": 0, "down": 0, "east": 2, "west": 2}
EJE_V = {"north": 1, "south": 1, "up": 2, "down": 2, "east": 1, "west": 1}


def placa(eje=2, hacia=1, plana="up", rampa="obsi", tono=0.34, quilla=False, vivo=0.0, rayas=1, sem=0, raiz=True):
    """Una placa de armadura: sale oscura de debajo de la anterior y termina en una orilla gastada que agarra la luz.
    eje/hacia: hacia dónde apunta. plana: su cara grande. vivo: 0..1, qué tanto se le asoma la luz por las grietas."""
    def f(p):
        t = largo(p, eje, hacia)
        pl = plana if isinstance(plana, tuple) else (plana,)
        q = Pintura(p, rampa, tono + 0.17 * (t - 0.4))
        s = sem * 131 + p.i * 7 + sum(map(ord, p.cara))
        if p.cara in pl:
            a, b, c, d = orillas(p)
            eu, ev = EJE_U[p.cara], EJE_V[p.cara]
            lados = []
            for e, m, n in ((eu, a, b), (ev, c, d)):
                if e == eje:
                    lados.append(n if hacia > 0 else m)
                    if not raiz:
                        lados.append(m if hacia > 0 else n)
                else:
                    lados += [m, n]
            dist = np.minimum.reduce(lados)
            # manchas grandes y suaves (no granito)
            q.tono += (nube(p.x, p.y, p.z, 5.5, s % 97) - 0.5) * 0.14
            mella = azar(p.u // 2, p.v // 2, s) < 0.16
            q.tono = np.where(dist == 0, np.where(mella, q.tono - 0.10, 0.74 + 0.10 * (azar(p.u // 3, p.v // 3, s + 1) - 0.5)), q.tono)
            q.tono = np.where(dist == 1, np.where(mella, 0.66, q.tono - 0.09), q.tono)
            if quilla and min(p.nu, p.nv) >= 7:
                m = np.abs((p.v if eu == eje else p.u) - ((p.nv if eu == eje else p.nu) - 1) / 2)
                q.tono = np.where((m < 1) & (dist > 1), q.tono + 0.16, np.where((m < 2) & (dist > 1), q.tono - 0.06, q.tono))
            if rayas and p.nu * p.nv > 60:
                g, l = rayon(p, s, max(1, int(rayas * p.nu * p.nv / 160)), (3, 8))
                q.tono = np.where(g & (dist > 0), q.tono - 0.15, np.where(l & (dist > 0), q.tono + 0.13, q.tono))
            if vivo and p.nu * p.nv > 40:
                g, l = rayon(p, s + 5, max(1, int(vivo * p.nu * p.nv / 70)), (5, 14))
                q.pon(g & (dist > 0), "cristal", 0.62 + 0.25 * t, 0.85, 1)
                q.tono = np.where(l & ~g, 0.10, q.tono)
        else:
            # el canto: una línea de luz arriba, sombra abajo
            q.tono = q.tono - 0.02
            arriba = p.nv - 1 - p.v if p.cara not in ("up", "down") else None
            if arriba is not None and p.nv > 1:
                q.tono = np.where(arriba == 0, q.tono + 0.24, q.tono - 0.05)
        return q
    return f


def cuerno(rampa="hueso", base=0.10, punta=0.86, anillos=0.55, sem=0, oscuro=0.45):
    """Para Escultor.curva: de obsidiana en la raíz a hueso en la punta, con anillos de crecimiento cada vez más juntos."""
    def de(t0, t1):
        def f(p):
            t = t0 + (t1 - t0) * largo(p, 2, 1)
            q = Pintura(p, rampa, base + (punta - base) * suave(0.0, 0.9, t))
            z = np.floor(largo(p, 2, 1) * p.sz * 2).astype(int) + int(t0 * 999)
            an = azar(z // 2, sem, 3) < anillos * (1 - 0.7 * t)
            q.tono = np.where(an & (z % 2 == 0), q.tono - 0.16, np.where(an, q.tono + 0.07, q.tono))
            # vetas a lo largo
            w = p.u if EJE_U[p.cara] != 2 else p.v
            q.tono += (azar(w, sum(map(ord, p.cara)), sem) - 0.5) * 0.12
            # una arista con luz
            m = (p.nu if EJE_U[p.cara] != 2 else p.nv) - 1
            if m > 1 and p.cara not in ("north", "south"):
                q.tono = np.where(w == m, q.tono + 0.12, np.where(w == 0, q.tono - 0.08, q.tono))
            if oscuro:
                # la obsidiana sube por el hueso en vetas largas
                q.rampa[t < oscuro * 0.62 + 0.30 * (azar(w // 2, sum(map(ord, p.cara)), sem, 7) - 0.5) + 0.10 * (azar(w, sem, 8) - 0.5)] = "obsi"
            q.tono = np.where(q.rampa == "obsi", q.tono + 0.18, q.tono)
            return q
        return f
    return de


def garra(sem=0):
    return cuerno("hueso", 0.30, 0.92, 0.25, sem, 0.0)


def liso(rampa, tono, brilla=0.0, eje=None, cambia=0.0, hacia=1):
    """Un color parejo (o un degradado a lo largo de un eje)."""
    def f(p):
        t = tono + (cambia * largo(p, eje, hacia) if eje is not None else 0)
        q = Pintura(p, rampa, t)
        if brilla:
            q.brilla[:] = brilla
            q.liso[:] = 1
        return q
    return f


def cristal(eje=1, hacia=1, brilla=0.55, a=0.18, b=0.92, sem=0):
    """Facetas: cada cara tiene su luz, una veta clara que la cruza y la arista encendida."""
    def f(p):
        t = largo(p, eje, hacia)
        cara = {"up": 0.16, "down": -0.14, "north": 0.04, "south": -0.08, "east": 0.09, "west": -0.10}[p.cara]
        q = Pintura(p, "cristal", a + (b - a) * t ** 1.2 + cara)
        u, v = (p.u, p.v) if EJE_V[p.cara] == eje else (p.v, p.u)
        nu = p.nu if EJE_V[p.cara] == eje else p.nv
        s = p.i * 5 + sum(map(ord, p.cara)) + sem
        veta = (u * 2 + v + int(azar(s) * 9)) % 11
        q.tono = np.where(veta < 2, q.tono + 0.17, np.where(veta == 2, q.tono - 0.10, q.tono))
        if nu > 2:
            q.tono = np.where((u == 0) | (u == nu - 1), np.maximum(q.tono, 0.70 + 0.2 * t), q.tono)
        q.brilla[:] = np.clip(brilla * (0.35 + 0.85 * t), 0, 1)
        q.liso[:] = 0.65
        return q
    return f


# las letras grabadas en el bronce (inventadas): 3 de ancho por 5 de alto
LETRAS = ("#.##.####.#..#.", "####.#.#.###..#", ".#.###.#.#.##.#", "###..####.#.###", "#.#.#.#.#.#.###", "##..#.###.#..##", "#..##..#.###.#.", "###.#.#.##.#..#")


def letras(p, q, s, alto=None):
    """Una hilera de letras encendidas en medio de la cara, con su surco oscuro."""
    n = (p.nu - 4) // 4
    u0, v0 = (p.nu - n * 4 + 1) // 2, (p.nv - 5) // 2
    for k in range(n):
        g = LETRAS[int(azar(s, k, 77) * len(LETRAS))]
        for j in range(5):
            for i in range(3):
                if g[j * 3 + i] == "#":
                    a = (p.u == u0 + k * 4 + i) & (p.v == v0 + 4 - j)
                    q.pon(a, "cristal", 0.74, 0.9, 1)


def bronce(sem=0, viejo=0.55, orilla=True, runas=False, donde="up", chorrea=0.0):
    """Bronce martillado, con óxido verde donde se junta el agua (los rincones) y el filo pulido por el roce."""
    def f(p):
        s = sem + p.i * 3 + sum(map(ord, p.cara))
        q = Pintura(p, "bronce", 0.44 + (nube(p.x, p.y, p.z, 2.2, sem) - 0.5) * 0.34 + (nube(p.x, p.y, p.z, 8, sem + 1) - 0.5) * 0.12)
        a, b, c, d = orillas(p)
        m = np.minimum(np.minimum(a, b), np.minimum(c, d))
        if orilla and min(p.nu, p.nv) >= 4:
            q.tono = np.where(m == 0, 0.74 + 0.16 * (azar(p.u, p.v, s) - 0.5), np.where(m == 1, q.tono - 0.10, q.tono))
        elif orilla:
            q.tono = np.where(d == 0, q.tono + 0.18, q.tono)
        verde = nube(p.x, p.y, p.z, 3.0, sem + 2) * 0.6 + (1 - np.clip(p.ao, 0, 1)) * 0.75 + (azar(p.u, p.v, s + 2) - 0.5) * 0.14
        if chorrea and p.cara not in ("up", "down"):
            # el óxido escurre en hilos
            hilo = nube(np.floor(p.x * 1.0 + p.z * 1.7), p.y * 0.16, 0, 1.6, sem + 4)
            verde = verde + chorrea * (hilo - 0.5) * 1.3
        z = verde > 1.02 - viejo * 0.62
        q.pon(z, "oxido", np.clip(q.tono + 0.10, 0.2, 0.9))
        if runas and p.nu >= 9 and p.nv >= 5 and p.cara == donde:
            letras(p, q, s)
        return q
    return f


def panza(sem=0, eje=2, hacia=-1, plana=("down", "north"), tono=0.50):
    """Las placas pálidas de la garganta y la panza: tersas, con bandas anchas y la orilla mordida."""
    def f(p):
        t = largo(p, eje, hacia)
        q = Pintura(p, "panza", tono + 0.20 * (t - 0.5) + (nube(p.x, p.y, p.z, 4.5, sem + 3) - 0.5) * 0.12)
        a, b, c, d = orillas(p)
        if p.cara in plana or p.cara in ("east", "west"):
            fin = {(True, 1): b, (True, -1): a, (False, 1): d, (False, -1): c}[(EJE_U[p.cara] == eje, 1 if hacia > 0 else -1)] if eje in (EJE_U[p.cara], EJE_V[p.cara]) else np.minimum(c, d)
            q.tono = np.where(fin == 0, 0.80, np.where(fin == 1, q.tono + 0.02, q.tono))
            q.tono = np.where((fin == 0) & (azar(p.u // 2, p.v // 2, sem + p.i) < 0.2), q.tono - 0.22, q.tono)
            # líneas finas de crecimiento
            z = np.floor(t * (p.sx, p.sy, p.sz)[eje] * 2).astype(int)
            q.tono = np.where((z % 4 == 1) & (fin > 1), q.tono - 0.07, q.tono)
        return q
    return f
