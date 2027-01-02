"""Dónde va cada edificio de cada época y cómo se mueve -> assets/campanero/epocas/*.json (los leen el juego y mirador.py).
az: grados alrededor de la arena (180 = detrás de él al empezar); d: bloques desde el centro; y: su base respecto al piso; s: escala."""
import json
import os

import numpy as np

RES = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "campanero", "epocas")


def p(m, t, az, d, y, s, **k):
    d = d + 3 if 0 < d < 60 and "fijo" not in k else d                     # la arena creció tres bloques: lo de cerca se recorre
    r = dict(m=m, t=t, az=round(az, 2), d=round(d, 2), y=round(y, 1), s=round(s, 2))
    if "t_" in k:
        r["t"] = k.pop("t_")
    if "sobre_" in k:
        r["y"] = round(k.pop("sobre_"), 1)
    r.update({a: (round(b, 2) if isinstance(b, float) else b) for a, b in k.items()})
    return r


def pilares():
    """Dónde están los doce pilares de verdad (Arena.java los pone en bloques enteros): (hora, az, distancia, alto)."""
    for h in range(1, 13):
        a = np.radians(30 * h)
        x, z = np.floor(np.sin(a) * 24 + .5), np.floor(-np.cos(a) * 24 + .5)
        yield h, float(np.degrees(np.arctan2(-x, z))), float(np.hypot(x, z))


def pasado():
    r = np.random.default_rng(4)
    L = []
    T = lambda m, *a, **k: L.append(p(m, "pasado", *a, **{"desde": 120, **k}))                    # noqa: E731
    # la torre madre, detrás de él, y sus hermanas
    T("torre", 169, 74, -30, 8.6, giro=0, tarda=.10)
    for az, d, s in ((118, 92, 7.4), (243, 86, 7.0), (38, 98, 7.8), (-52, 112, 8.2)):
        T("torre", az, d, -34, s, giro=float(r.uniform(-20, 20)), tarda=float(r.uniform(.15, .55)))
    # dos en obra: van creciendo
    for az, d, s in ((150, 58, 5.2), (-8, 62, 5.6)):
        T("torre", az, d, -28, s, giro=12, corte=[-9, 5.2, 1.1, .5], crece=[5.0, 11.0, 70], tarda=.3)
        T("grua", az + 13, d - 3, -28 + 5.0 * s + 2, s * .95, giro=float(r.uniform(0, 360)), mece=[42, 17], sobre=1, tarda=.5)
        T("grua", az - 12, d + 4, -28 + 4.0 * s, s * .85, giro=float(r.uniform(0, 360)), mece=[-36, 21], tarda=.6)
    for az, d, s, y in ((165, 50, 5.0, -34), (214, 50, 5.4, -30), (222, 64, 6.6, -34), (92, 56, 5.4, -33), (70, 80, 7, -34), (12, 52, 5.0, -35), (-30, 60, 6.2, -33), (-82, 58, 5.8, -32), (-105, 82, 7.4, -34), (135, 110, 9, -36), (182, 122, 9.6, -36), (-20, 130, 9, -36)):
        T("aguja_g", az, d, y, s, giro=float(r.uniform(0, 45)), tarda=float(r.uniform(.1, .6)))
    # el viaducto da media vuelta
    s, R = 6.4, 104
    paso = np.degrees(78 / 16 * s / R)
    for k in range(13):
        T("viaducto", 172 + (k - 6) * paso + 8, R, -40, s, giro=0, tarda=.2 + abs(k - 6) * .05)
    # maquinaria y campanas colgadas del aire
    for az, d, y, s, v in ((152, 96, 26, 15, 7), (222, 104, 10, 20, -5), (-64, 84, 8, 13, 9), (55, 88, 30, 12, -10), (100, 120, 14, 22, 4)):
        L.append(p("engrane", "enseres", az, d, y, s, rueda=float(v), desde=120, tarda=.35, br=1.4))
    for az, d, y, s in ((146, 47, 27, 4.4), (218, 44, 32, 3.8), (-40, 46, 30, 4.2), (30, 50, 25, 4.8), (-120, 60, 36, 5.4)):
        L.append(p("gran_campana", "enseres", az, d, y, s, mece=[14, float(r.uniform(5, 7.5))], cuelga=1, desde=-90, tarda=float(r.uniform(.3, .7)), br=1.3))
    # la arena, entera: los pilares con sus arcos y sus lámparas (fijo = no gira con el rumbo del jefe; giro = az para quedar derechos como los bloques)
    for h, az, d in pilares():
        T("columna", az, d, 0, 2, giro=az, fijo=1, desde=26, tarda=round(h / 12 * .5, 2), br=1.3, t_="arena")
        T("arcada", 180 + 30 * h + 15, 23.18, 0, 2, giro=180, fijo=1, desde=26, tarda=round(.2 + h / 12 * .5, 2), br=1.4, t_="arena")
    return L


def futuro():
    r = np.random.default_rng(11)
    L = []
    T = lambda m, *a, **k: L.append(p(m, "futuro", *a, **{"desde": 190, **k}))                    # noqa: E731
    T("rasca_b", 180, 66, -92, 11.5, tarda=.05, br=1.7)
    T("rasca_a", 160, 58, -96, 9.5, tarda=.12, br=1.6)
    T("rasca_d", 202, 60, -94, 9.2, giro=8, tarda=.18)
    tip = ["rasca_a", "rasca_b", "rasca_d"]
    k = 0
    for d0, n, s0 in ((62, 7, 8.6), (98, 11, 11.0), (150, 15, 14.0)):
        for i in range(n):
            az = (i + .5) / n * 360 + r.uniform(-9, 9) + (0 if d0 > 62 else 222)
            if d0 == 62:
                az = 222 + (i + .5) / n * 276 + r.uniform(-6, 6)
            T(tip[k % 3], az, d0 + r.uniform(-6, 12), -96 - r.uniform(0, 12), s0 * r.uniform(.82, 1.22), giro=float(r.uniform(0, 90)), tarda=float(r.uniform(.05, .6)), br=1.7)
            k += 1
    T("anillo", 0, 0, 24, 8.6, vel=5.0, incl=9, tarda=.5, desde=150, br=1.5)
    T("anillo", 0, 0, 58, 13.5, vel=-3.0, incl=-14, tarda=.65, desde=190, br=1.4)
    for i in range(30):                                                    # el tráfico
        d = float(r.choice([30, 36, 44, 74, 82, 118]))
        se = 1 if int(d) % 4 == 0 else -1
        T("nave", r.uniform(0, 360), d + r.uniform(-2, 2), {30: 12, 36: -7, 44: 19, 74: 6, 82: 34, 118: 20}[int(d)] + r.uniform(-2, 2), r.uniform(2.2, 3.4), orbita=float(se * r.uniform(.85, 1.2) * 1500 / d), giro=90 * se, ladea=-10 * se, desde=0, tarda=.75, br=2.0)
    for h, az, d in pilares():
        T("pilon", az, d, 0, 2, giro=az, fijo=1, desde=30, tarda=round(h / 12 * .5, 2), br=1.7, t_="arena")
    return L


def caida():
    r = np.random.default_rng(23)
    L = []
    T = lambda m, t, az, d, y, s, **k: L.append(p(m, t, az, d, y, s, **{"desde": 260, **k}))      # noqa: E731
    n, paso = 6, 52
    for i in range(n):                                                     # el pozo: aros que pasan volando hacia arriba
        T("aro", "caida", 0, 0, i * paso, 9.4 + .5 * (i % 2), vel=float((-1) ** i * r.uniform(9, 16)), incl=float(r.uniform(-5, 5)), sube=30, tramo=[-170, n * paso], tarda=0, br=1.5)
    def suelto(m, t, d, s, v, **k):                                                              # noqa: E306
        T(m, t, float(r.uniform(0, 360)), float(d), float(r.uniform(-130, 120)), s, giro=float(r.uniform(0, 360)), vel=float(r.uniform(-16, 16)), tumba=float(r.uniform(-9, 9)), incl=float(r.uniform(-22, 22)), sube=float(v), tramo=[-130, 250], tarda=float(r.uniform(0, .2)), **k)
    for i in range(9):
        suelto("isla", "caida", r.uniform(34, 45), float(r.uniform(3.0, 5.6)), r.uniform(10, 20), br=1.6)
    for i in range(4):
        suelto("escalera", "caida", r.uniform(33, 42), float(r.uniform(2.6, 3.6)), r.uniform(13, 22))
    for a, b in ((7.5, 11.6), (4.6, 8.4), (9.2, 16.5)):                    # pedazos de la torre del pasado...
        suelto("torre", "pasado", r.uniform(36, 43), float(r.uniform(3.6, 4.6)), r.uniform(11, 18), corte=[a, b, 1.5, 1.0], eje=(a + b) / 2, br=1.5)
    for m, a, b in (("rasca_a", 5, 9.4), ("rasca_b", 8, 12.5), ("rasca_d", 9, 13.2), ("rasca_a", 9.5, 13)):  # ...y de la ciudad del futuro
        suelto(m, "futuro", r.uniform(36, 44), float(r.uniform(3.6, 4.8)), r.uniform(12, 20), corte=[a, b, 1.5, 1.0], eje=(a + b) / 2, br=1.7)
    for a, b in ((11.5, 17), (2, 6.4)):
        suelto("torre", "pasado", r.uniform(38, 46), float(r.uniform(4.4, 5.6)), r.uniform(12, 20), corte=[a, b, 1.5, 1.0], eje=(a + b) / 2, br=1.5)
    for a, b in ((2, 8), (7, 12.5)):
        suelto("aguja_g", "pasado", r.uniform(35, 44), float(r.uniform(4.4, 5.6)), r.uniform(12, 20), corte=[a, b, 1.2, 1.0], eje=(a + b) / 2, br=1.5)
    suelto("viaducto", "pasado", 42, 3.4, 15, corte=[-2, 7, 1.2, 1.0], eje=3, br=1.5)
    for i in range(4):
        suelto("engrane", "enseres", r.uniform(32, 44), float(r.uniform(4, 8)), r.uniform(14, 24), br=1.5)
    for i in range(2):
        suelto("aguja", "enseres", r.uniform(33, 40), 4.0, r.uniform(16, 24), br=1.8)
    # lo que queda de la arena: muñones de columna que arden por arriba y pedazos que van despegando
    for h, az, d in pilares():
        a = float(r.uniform(3.6, 5.2) if h % 3 else r.uniform(6.4, 7.4))
        T("columna", "arena", az, d, 0, 2, giro=az, fijo=1, desde=40, corte=[-.2, a, .9, 1.0], tarda=0, br=1.2)
        b = a + float(r.uniform(.5, 1.0))
        if b < 7.4:
            T("columna", "arena", az, d + .8, 0, 2, giro=az + float(r.uniform(-12, 12)), fijo=1, desde=60, corte=[b, b + float(r.uniform(1.0, 1.8)), .7, 1.0], eje=b, ladea=float(r.uniform(-14, 14)), mece=[float(r.uniform(5, 11)), float(r.uniform(5, 9))], tarda=.1, br=1.3, sobre_=2 * b + float(r.uniform(.6, 2.2)))
    return L


if __name__ == "__main__":
    os.makedirs(RES, exist_ok=True)
    for f in (pasado, futuro, caida):
        L = f()
        with open(os.path.join(RES, f.__name__ + ".json"), "w") as h:
            h.write("[\n" + ",\n".join(json.dumps(x) for x in L) + "\n]\n")
        print(f.__name__, len(L))
