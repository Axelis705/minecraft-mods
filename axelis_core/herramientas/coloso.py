#!/usr/bin/env python3
"""El Coloso de cristal: el JEFE DE MUESTRA del Core (lo que hay que igualar al hacer un jefe para un mod nuevo).

    python3 axelis_core/herramientas/coloso.py

Hace el modelo (geo/coloso.geo.json), las tres texturas (una por fase: coloso.png, coloso_f2.png, coloso_f3.png) y las animaciones
(animations/coloso.animation.json). Lo que hace que se vea bien, para copiarlo en otros jefes:

  * SILUETA: brazos enormes que casi tocan el suelo, cabeza chica hundida entre hombros como rocas, joroba y una fila de cristales
    en la espalda. Nada simétrico del todo (el hombro derecho tiene más cristales).
  * CAPAS: encima de cada bloque grande hay placas, bandas, rodilleras y remates; unos 80 cubos en total (antes eran 16).
  * TEXTURA pintada con reglas (no colores planos): bisel claro arriba y oscuro abajo en cada cara, grietas, picaduras, musgo que
    escurre desde arriba y vetas de cristal que se encienden en las fases 2 y 3.
  * BRILLO: el núcleo, los ojos y las grietas del pecho son luz pura ("glow"); los cristales son sólidos con luz propia
    encima ("axelis_luz"), para que conserven su color de día y brillen de noche.
  * FASES que se ven: en la fase 1 hay piezas invisibles (textura transparente) que aparecen después: fragmentos que flotan girando
    alrededor, vetas brillantes en el pecho y cuchillas de cristal en los antebrazos.
  * ANIMACIONES con peso: cada golpe tiene preparación (se echa atrás), golpe rápido, rebote y recuperación; la cabeza, la quijada,
    los hombros y los cristales van un poco después que el cuerpo. Los tiempos de golpe son los de Coloso.java.
"""
import json
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from geo import Anim, Creature, save_anims  # noqa: E402

A = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "axelis_core")
S = "easeInOutSine"
OUT, IN, BACK = "easeOutQuad", "easeInQuart", "easeOutBack"

# piedra (pizarra azulada) y musgo
P_OSC, P_MED, P_CLA, P_LUZ = (60, 62, 84), (118, 121, 142), (158, 161, 180), (206, 208, 220)
MUSGO, MUSGO_O = (92, 134, 74), (60, 98, 58)
# cristales de cada fase: (base, punta, sombra)
FASES = {"": ((96, 214, 255), (214, 246, 255), (104, 96, 226)),
         "_f2": ((255, 110, 84), (255, 214, 170), (196, 40, 110)),
         "_f3": ((120, 200, 255), (232, 248, 255), (58, 108, 232))}


def mix(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def ruido(x, y, s=0):
    """Número fijo entre 0 y 1 para cada pixel (siempre el mismo: la textura no cambia al volver a generarla)."""
    n = (x * 374761393 + y * 668265263 + s * 2246822519) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


def piedra(semilla, musgo=0.0, tono=0.0, veta=None):
    """Piedra tallada: bisel, degradado, grietas, picaduras y musgo. tono: -1 más oscura .. 1 más clara. veta: color de las vetas."""
    def f(face, x, y, w, h):
        if face == "bottom":
            return P_OSC
        base = mix(P_MED, P_CLA if tono > 0 else P_OSC, abs(tono))
        if face == "top":
            c = mix(base, P_CLA, 0.35)
            if musgo and ruido(x // 2, y // 2, semilla) < musgo:
                return mix(MUSGO, MUSGO_O, ruido(x, y, semilla + 5))
        else:
            c = mix(mix(base, P_CLA, 0.18), mix(base, P_OSC, 0.45), y / max(1, h - 1))   # más oscura hacia abajo
        # manchas grandes
        c = mix(c, P_OSC, 0.16 * ruido(x // 3, y // 3, semilla + 1))
        # bisel: orilla clara arriba y a la izquierda, oscura abajo y a la derecha
        if face != "top":
            if y == 0:
                c = mix(c, P_LUZ, 0.55)
            elif y == h - 1:
                c = mix(c, P_OSC, 0.45)
            if x == 0:
                c = mix(c, P_LUZ, 0.25)
            elif x == w - 1:
                c = mix(c, P_OSC, 0.4)
        # grietas: líneas seguidas que bajan en zigzag. En la fase 1 son oscuras; en las fases 2 y 3 se encienden (veta)
        if face != "top" and _grieta(face, x, y, w, h, semilla):
            c = mix(veta, (255, 255, 255), 0.2) if veta else mix(c, P_OSC, 0.7)
        elif veta and face != "top" and (_grieta(face, x - 1, y, w, h, semilla) or _grieta(face, x + 1, y, w, h, semilla)):
            c = mix(c, veta, 0.35)                                                          # resplandor a los lados de la grieta
        elif ruido(x, y, semilla + 3) < 0.025:
            c = mix(c, P_OSC, 0.45)
        elif ruido(x, y, semilla + 4) < 0.025:
            c = mix(c, P_LUZ, 0.35)
        # musgo que escurre desde arriba
        if musgo and face != "top" and y < 1 + int(ruido(x // 2, semilla, 6) * 4 * musgo * 2.2):
            c = mix(MUSGO, MUSGO_O, ruido(x, y, semilla + 5) * 0.8 + y * 0.1)
        return c
    return f


def _grieta(face, x, y, w, h, semilla):
    """¿Este pixel es de una grieta? Una por cara (dos en las caras anchas), siempre en el mismo sitio."""
    if w < 7 or h < 6 or y < 1:
        return False
    k = semilla * 13 + {"front": 0, "back": 3, "right": 5, "left": 8}.get(face, 0)
    for n in range(2 if w >= 16 else 1):
        largo = int(h * (0.55 + 0.4 * ruido(k, n, 21)))
        if y > largo:
            continue
        x0 = 2 + int(ruido(k, n, 22) * (w - 5))
        if x == x0 + round(1.3 * math.sin(y * 1.1 + k + n * 2) + 0.9 * math.sin(y * 0.45 + k * 2)):
            return True
        # una rama corta a media grieta
        if largo // 2 <= y <= largo // 2 + 2 and x == x0 + round(1.3 * math.sin(y * 1.1 + k + n * 2) + 0.9 * math.sin(y * 0.45 + k * 2)) + (y - largo // 2 + 1):
            return True
    return False


def placa(semilla, tono=0.25):
    """Placa labrada: marco oscuro, centro más claro y un remache en cada esquina."""
    p = piedra(semilla, 0, tono)

    def f(face, x, y, w, h):
        c = p(face, x, y, w, h)
        if face in ("front", "back") and w > 4 and h > 4:
            if x in (1, w - 2) and y in (1, h - 2):
                return P_LUZ
            if x in (0, w - 1) or y in (0, h - 1):
                return mix(c, P_OSC, 0.5)
        return c
    return f


def cristal(col, punta, sombra):
    """Cristal: de la base (oscura) a la punta (clara), con una faceta de luz a un lado y la orilla contraria en sombra."""
    def f(face, x, y, w, h):
        if face == "top":
            return punta + (255,)
        if face == "bottom":
            return sombra + (255,)
        t = y / max(1, h - 1)
        c = mix(punta, col, min(1.0, 0.3 + t * 1.6))
        c = mix(c, sombra, max(0.0, t - 0.45) * 1.25)
        if x == (1 if w > 2 else 0):
            c = mix(c, (255, 255, 255), 0.6)       # faceta
        if x == w - 1:
            c = mix(c, sombra, 0.45)
        if (x + y * 2) % 7 == 0:
            c = mix(c, punta, 0.35)
        return c + (255,)
    return f


def solo_desde(fase_min, fase, pintar):
    """Una pieza que solo existe desde cierta fase (antes, su textura es transparente y no se ve)."""
    return pintar if fase >= fase_min else (lambda face, x, y, w, h: None)


def modelo(sufijo=""):
    fase = {"": 1, "_f2": 2, "_f3": 3}[sufijo]
    col, punta, sombra = FASES[sufijo]
    veta = col if fase >= 2 else None
    cr = cristal(col, punta, sombra)
    c = Creature("geometry.axelis_core.coloso", 512, 256, seed=41)

    def caja(hueso, x0, y0, z0, w, h, d, pintar, rot=None, piv=None):
        c.part(hueso, [x0, y0, z0], [w, h, d], pintar, rotation=rot, pivot=piv)

    def par(hueso, x0, y0, z0, w, h, d, pintar, rot=None, piv=None):
        """La misma pieza en los dos lados: hueso_r (x negativa, como se dio) y hueso_l (espejo)."""
        def nombre(lado):
            if hueso.endswith("_low"):
                return hueso[:-4] + "_" + lado + "_low"
            return hueso + lado if hueso.startswith("cry_") else hueso + "_" + lado
        caja(nombre("r"), x0, y0, z0, w, h, d, pintar, rot, piv)
        r2 = [rot[0], -rot[1], -rot[2]] if rot else None
        p2 = [-piv[0], piv[1], piv[2]] if piv else None
        caja(nombre("l"), -(x0 + w), y0, z0, w, h, d, pintar, r2, p2)

    def pico(hueso, x0, y0, z0, w, h, rot, piv, pintar=None):
        """Un cristal con punta: una base gruesa y encima una punta más delgada, giradas juntas."""
        pintar = pintar or cr
        hb = round(h * 0.58 * 2) / 2
        caja(hueso, x0, y0, z0, w, hb, w, pintar, rot, piv)
        m = 0.75 if w <= 3 else 1.0
        caja(hueso, x0 + m, y0 + hb, z0 + m, w - 2 * m, h - hb, w - 2 * m, pintar, rot, piv)

    c.bone("root", [0, 0, 0])
    # ---- piernas cortas y gruesas
    c.bone("hips", [0, 20, 0], "root")
    caja("hips", -10, 17, -6, 20, 8, 12, piedra(1, 0.0, -0.2))
    caja("hips", -6, 16, -7, 12, 7, 1, placa(2))
    caja("hips", -2, 13, -7.5, 4, 5, 2, cr, [8, 0, 0], [0, 18, -7])                      # colgante de cristal
    for s, lado in ((-1, "r"), (1, "l")):
        c.bone(f"leg_{lado}", [7 * s, 19, 0], "hips")
        c.bone(f"leg_{lado}_low", [7 * s, 10, 0], f"leg_{lado}")
        c.bend(f"leg_{lado}", f"leg_{lado}_low", 10)
        c.bone(f"foot_{lado}", [7 * s, 0, -2], f"leg_{lado}_low")              # hueso vacío: de aquí sale el polvo de la pisada
    par("leg", -11.5, 10, -5, 9, 10, 10, piedra(3, 0.0, -0.1, veta))
    par("leg", -12.5, 12, -6.5, 11, 4, 3, placa(4))                                       # rodillera
    par("leg_low", -12, 3, -5.5, 10, 8, 11, piedra(5, 0.0, 0.0))
    par("leg_low", -12.5, 0, -8, 11, 4, 14, piedra(6, 0.0, -0.35))                         # pie
    par("leg_low", -12, 0, -10, 4, 3, 2, piedra(7, 0.0, 0.3))                               # dedos
    par("leg_low", -6.5, 0, -10, 4, 3, 2, piedra(8, 0.0, 0.3))

    # ---- cintura y pecho
    c.bone("torso", [0, 24, 0], "hips")
    caja("torso", -9, 24, -5.5, 18, 7, 11, piedra(9, 0.0, -0.3, veta))
    caja("torso", -6, 25, -6.5, 12, 5, 1, placa(10, 0.1))
    c.bone("chest", [0, 31, 0], "torso")
    caja("chest", -15, 30, -8, 30, 15, 17, piedra(11, 0.25, 0.0, veta))
    caja("chest", -12, 39, 0, 24, 11, 11, piedra(12, 0.5, -0.1), [-12, 0, 0], [0, 40, 4])                             # joroba
    caja("chest", -8, 44, -6, 16, 4, 9, piedra(13, 0.3, 0.1))                              # cuello
    c.bone("pec_r", [-9, 44, -8.5], "chest")
    c.bone("pec_l", [9, 44, -8.5], "chest")
    par("pec", -14.5, 35, -9.5, 11, 9, 2, placa(14, 0.3))                                   # placas del pecho (dejan el hueco del núcleo)
    caja("chest", -3, 31, -9, 6, 3, 1.5, placa(15, 0.0))
    # núcleo: un diamante de cristal (un cubo girado 45°) que late
    c.bone("core", [0, 37.5, -9], "chest")
    caja("core", -3.5, 34, -10.5, 7, 7, 3, cr, [0, 0, 45], [0, 37.5, -9])
    caja("core", -1.5, 36, -11.5, 3, 3, 1.5, cristal(punta, (255, 255, 255), col), [0, 0, 45], [0, 37.5, -10.75])
    # vetas del pecho: un plano por delante que solo se ve en las fases 2 y 3
    c.bone("veins", [0, 37, -9.6], "chest")

    def vetas(face, x, y, w, h):
        """Grietas de luz que salen del núcleo hacia afuera (4 cortas en la fase 2, 7 largas en la 3)."""
        if fase < 2:
            return None
        dx, dy = x - (w - 1) / 2, (y - (h - 1) / 2) * 1.15
        dist = math.hypot(dx, dy)
        if dist < 5.2:
            return None
        ang = math.degrees(math.atan2(dy, dx))
        rayos = ((-158, 9), (-22, 10), (24, 9), (160, 10)) if fase == 2 else ((-162, 13), (-128, 8), (-52, 8), (-14, 14), (20, 12), (160, 13))
        for a0, largo in rayos:
            a1 = a0 + 7 * math.sin(dist * 0.9 + a0)                       # zigzag
            dif = abs((ang - a1 + 180) % 360 - 180)
            if dist <= 5 + largo and dist * math.sin(math.radians(min(dif, 89))) < 0.55:
                return mix(punta, col, min(1.0, (dist - 5) / largo + 0.15)) + (255,)
        return None
    c.plane("veins", [-14.5, 30.5, -9.62], 29, 14, vetas)

    # ---- cabeza chica y hundida, con quijada
    c.bone("head", [0, 45, -4], "chest")
    caja("head", -5, 43.5, -12, 10, 8, 9, piedra(16, 0.3, 0.1))
    caja("head", -5.5, 49, -13, 11, 3, 4, piedra(17, 0.0, -0.4))                           # ceño
    caja("head", -7, 46, -9, 2, 6, 5, piedra(27, 0.0, -0.3), [0, 0, 12], [-6, 46, -7])      # orejeras de piedra
    caja("head", 5, 46, -9, 2, 6, 5, piedra(28, 0.0, -0.3), [0, 0, -12], [6, 46, -7])
    caja("head", -1.5, 50.5, -9, 3, 6, 3, cr, [-22, 0, 0], [0, 51, -7.5])                  # cresta
    c.bone("jaw", [0, 45, -5], "head")
    caja("jaw", -4.5, 41.5, -12.5, 9, 3, 8, piedra(18, 0.0, -0.25))

    def dientes(face, x, y, w, h):
        return (punta + (255,)) if x % 2 == 0 and y == 0 else None
    c.plane("jaw", [-4, 44.5, -12.55], 8, 1, dientes)
    c.bone("eyes", [0, 47.5, -12.1], "head")

    def ojos(face, x, y, w, h):
        izq = (y == 0 and x in (0, 1)) or (y == 1 and x in (0, 1, 2))          # ojos en cuña: cara de pocos amigos
        der = (y == 0 and x in (w - 1, w - 2)) or (y == 1 and x in (w - 1, w - 2, w - 3))
        return (mix(punta, (255, 255, 255), 0.5) + (255,)) if izq or der else None
    c.plane("eyes", [-4, 46.6, -12.08], 8, 2, ojos)

    # ---- hombros como rocas y brazos enormes
    for s, lado in ((-1, "r"), (1, "l")):
        c.bone(f"shoulder_{lado}", [17 * s, 42, 0], "chest")
        c.bone(f"arm_{lado}", [20.5 * s, 40, 0], "chest")
        c.bone(f"arm_{lado}_low", [20.5 * s, 28, 0], f"arm_{lado}")
        c.bend(f"arm_{lado}", f"arm_{lado}_low", 28)
        c.bone(f"fist_{lado}", [20.5 * s, 5, 0], f"arm_{lado}_low")           # hueso vacío: de aquí salen los efectos del puño
        c.bone(f"cry_s{lado}", [21 * s, 48, 0], f"shoulder_{lado}")
        c.bone(f"cry_a{lado}", [22 * s, 20, 6], f"arm_{lado}_low")
    par("shoulder", -27.5, 36, -7.5, 13, 12, 15, piedra(19, 0.45, 0.1, veta), [0, 0, 7], [-17, 42, 0])
    par("shoulder", -25, 46.5, -5, 9, 3, 10, piedra(20, 0.7, 0.2), [0, 0, 7], [-17, 42, 0])
    par("arm", -25, 27, -4.5, 9, 12, 9, piedra(21, 0.0, -0.15, veta))
    par("arm_low", -27, 13, -6.5, 13, 15, 13, piedra(22, 0.15, 0.05, veta))               # antebrazo
    par("arm_low", -27.5, 23, -7, 14, 3, 14, placa(23, -0.2))                             # banda
    par("arm_low", -27.5, 5, -7.5, 14, 9, 15, piedra(24, 0.0, -0.25))                      # puño

    def nudillos(face, x, y, w, h):
        return P_OSC if (x % 4 == 3 and y > 0) else mix(P_MED, P_CLA, 0.5 - y * 0.12)
    par("arm_low", -26.5, 6, -8.5, 12, 4, 1, nudillos)
    # cristales del hombro: el derecho trae un racimo grande; el izquierdo, dos (a propósito no son iguales)
    pico("cry_sr", -24.5, 47.5, -3, 5, 14, [-8, 0, 16], [-22, 48, -0.5])
    pico("cry_sr", -19.5, 47.5, 1.5, 3, 10, [12, 0, -8], [-18, 48, 3])
    pico("cry_sr", -27.5, 46, 2, 4, 9, [16, 0, 34], [-25.5, 46.5, 4])
    pico("cry_sr", -22, 47, -6.5, 3, 6, [-30, 0, 4], [-20.5, 47.5, -5])
    pico("cry_sl", 19, 47.5, -1, 4, 10, [6, 0, -14], [21, 48, 1])
    pico("cry_sl", 23.5, 46.5, 2.5, 3, 7, [18, 0, -30], [25, 47, 4])
    # cuchillas de los antebrazos: salen en la fase 3
    f3 = solo_desde(3, fase, cr)
    for s in (-1, 1):
        lado = "r" if s < 0 else "l"
        pico(f"cry_a{lado}", 22 * s - 2, 16, 4.5, 4, 13, [38, 0, 0], [22 * s, 17, 6.5], f3)
        pico(f"cry_a{lado}", 18.5 * s - 1.5, 21, 5, 3, 8, [48, 0, 0], [18.5 * s, 22, 6.5], f3)

    # ---- fila de cristales en la espalda (cada uno con su hueso: se mueven un poco después que el cuerpo)
    for i, (x0, y0, z0, w, h, rot) in enumerate(((-2.5, 33, 7.5, 5, 11, [58, 0, 0]), (-3, 41, 8, 6, 18, [30, 0, 4]), (-2.5, 48, 4, 5, 13, [14, 0, -6]),
                                                 (6.5, 44, 6, 4, 11, [26, 0, -24]), (-10.5, 45, 6, 4, 10, [28, 0, 26]))):
        c.bone(f"back_{i + 1}", [x0 + w / 2, y0, z0 + w / 2], "chest")
        pico(f"back_{i + 1}", x0, y0, z0, w, h, rot, [x0 + w / 2, y0, z0 + w / 2])
    # ---- fragmentos que flotan girando alrededor (desde la fase 2)
    c.bone("orbit", [0, 38, 0], "root")
    f2 = solo_desde(2, fase, cr)
    for i, (x0, y0, z0, w, h, rot) in enumerate(((28, 34, -2, 4, 11, [0, 0, 14]), (-17, 46, -26, 4, 9, [10, 0, -18]), (-15, 28, 25, 4, 10, [-12, 0, 8]),
                                                 (10, 52, 24, 3, 8, [20, 0, 20]), (-30, 40, 4, 3, 7, [0, 0, -22]))):
        c.bone(f"orb_{i + 1}", [x0 + w / 2, y0 + h / 2, z0 + w / 2], "orbit")
        pico(f"orb_{i + 1}", x0, y0, z0, w, h, rot, [x0 + w / 2, y0 + h / 2, z0 + w / 2], f2 if i < 3 else f3)

    # Lo que brilla. "glow": solo luz (núcleo, ojos, grietas del pecho). Los cristales NO van ahí: de día se verían blancos y
    # transparentes. Van en "axelis_luz" (abajo): sólidos y con su color de día, y además con luz propia de noche.
    c.glow("core", "eyes", "veins")
    cristales_luz = ["cry_sr", "cry_sl", "cry_ar", "cry_al", "back_1", "back_2", "back_3", "back_4", "back_5", "orb_1", "orb_2", "orb_3",
                     "orb_4", "orb_5"]
    geo_p = os.path.join(A, "geo", "coloso.geo.json")
    png_p = os.path.join(A, "textures", "entity", "coloso" + sufijo + ".png")
    if sufijo:
        import tempfile
        c.build(os.path.join(tempfile.gettempdir(), "coloso_fase.geo.json"), png_p)
        return
    c.build(geo_p, png_p)
    # el núcleo y los cristales de la espalda laten de brillo
    g = json.load(open(geo_p, encoding="utf-8"))
    g["minecraft:geometry"][0]["axelis_luz"] = [{"bone": b, "fuerza": 0.45} for b in cristales_luz]
    g["minecraft:geometry"][0]["axelis_pulse"] = [{"bone": "core", "min": 0.65, "max": 1, "speed": 1.1}] + [
        {"bone": f"back_{i}", "min": 0.7, "max": 1, "speed": 0.6 + i * 0.07} for i in range(1, 6)]
    json.dump(g, open(geo_p, "w", encoding="utf-8"), indent=1)


# ================================================================================================================ animaciones
def k(*pares):
    """Claves: k(0, [0,0,0], 0.5, ([10,0,0], OUT), ...)"""
    return {pares[i]: pares[i + 1] for i in range(0, len(pares), 2)}


Z = [0, 0, 0]
U = [1, 1, 1]


def vivos(a, fuerza=1.0):
    """Lo que siempre se mueve solo, en cualquier animación de base: los fragmentos giran y flotan, los cristales respiran."""
    a.rot("orbit", [0, "q.life_time*38", 0])
    for i in range(1, 6):
        a.pos(f"orb_{i}", [0, f"math.sin(q.life_time*{90 + i * 23}+{i * 80})*1.4", 0])
        a.rot(f"orb_{i}", [0, f"q.life_time*{60 + i * 17}", 0])
    for i in range(1, 6):
        a.scale(f"back_{i}", [1, f"1+math.sin(q.life_time*{70 + i * 9}+{i * 50})*{0.05 * fuerza}", 1])
    a.scale("core", [f"1+math.sin(q.life_time*200)*{0.08 * fuerza}", f"1+math.sin(q.life_time*200)*{0.08 * fuerza}", 1])


def cristales(a, claves):
    """La misma animación de tamaño para todos los cristales (un poco después cada uno)."""
    for i, h in enumerate(("cry_sr", "cry_sl", "back_1", "back_2", "back_3", "back_4", "back_5")):
        a.scale(h, {round(t + (0.03 * i if 0 < t < a.length else 0), 3): v for t, v in claves.items()})


def animaciones():
    an = []
    # ---- quieto: respira, mira despacio a los lados, los brazos pesan
    a = Anim("idle", 4.0, True)
    a.scale("chest", k(0, U, 2.0, ([1.03, 1.025, 1.04], S), 4.0, (U, S)))
    a.rot("torso", k(0, Z, 2.0, ([2.5, 0, 0], S), 4.0, (Z, S)))
    a.pos("shoulder_r", k(0, Z, 2.2, ([0, 0.7, 0], S), 4.0, (Z, S))).pos("shoulder_l", k(0, Z, 1.8, ([0, 0.7, 0], S), 4.0, (Z, S)))
    a.rot("arm_r", k(0, [0, 0, 5], 2.3, ([-3, 0, 7], S), 4.0, ([0, 0, 5], S))).rot("arm_l", k(0, [0, 0, -5], 1.9, ([-3, 0, -7], S), 4.0, ([0, 0, -5], S)))
    a.rot("arm_r_low", k(0, [-8, 0, 0], 2.5, ([-12, 0, 0], S), 4.0, ([-8, 0, 0], S)))
    a.rot("arm_l_low", k(0, [-8, 0, 0], 2.1, ([-12, 0, 0], S), 4.0, ([-8, 0, 0], S)))
    a.rot("head", k(0, Z, 1.0, ([-2, 9, 0], S), 2.0, ([1, 0, 0], S), 3.0, ([-2, -9, 0], S), 4.0, (Z, S)))
    a.rot("jaw", k(0, Z, 2.0, ([5, 0, 0], S), 4.0, (Z, S)))
    vivos(a)
    an.append(a)

    # ---- caminar: pesado. El cuerpo baja en cada pisada, la cadera se mece, los brazos cuelgan y van al revés que las piernas
    L = 1.8
    a = Anim("walk", L, True)
    for lado, f in (("r", 0.0), ("l", 0.5)):
        t = lambda x, f=f: round(((x + f) % 1.0) * L, 3)                                  # noqa: E731
        pasos = {t(0.0): ([-26, 0, 0], S), t(0.25): ([-4, 0, 0], S), t(0.5): ([22, 0, 0], S), t(0.75): ([-8, 0, 0], S)}
        rod = {t(0.0): ([8, 0, 0], S), t(0.25): ([4, 0, 0], S), t(0.5): ([16, 0, 0], S), t(0.75): ([52, 0, 0], S)}
        for d in (pasos, rod):
            d[0.0] = d.get(0.0, d[min(d)])
            d[L] = d[0.0]
        a.rot(f"leg_{lado}", pasos).rot(f"leg_{lado}_low", rod)
    a.pos("hips", k(0, [0, -1.6, 0], L * 0.25, ([0, 0.8, 0], S), L * 0.5, ([0, -1.6, 0], S), L * 0.75, ([0, 0.8, 0], S), L, ([0, -1.6, 0], S)))
    a.rot("hips", k(0, [0, 6, 4], L * 0.5, ([0, -6, -4], S), L, ([0, 6, 4], S)))
    a.rot("torso", k(0, [5, -8, -3], L * 0.5, ([5, 8, 3], S), L, ([5, -8, -3], S)))
    a.rot("chest", k(0, [1, -3, -1], L * 0.27, ([3, 0, 0], S), L * 0.5, ([1, 3, 1], S), L * 0.77, ([3, 0, 0], S), L, ([1, -3, -1], S)))
    a.rot("arm_r", k(0, [16, 0, 6], L * 0.5, ([-18, 0, 6], S), L, ([16, 0, 6], S))).rot("arm_l", k(0, [-18, 0, -6], L * 0.5, ([16, 0, -6], S), L, ([-18, 0, -6], S)))
    a.rot("arm_r_low", k(0, [-8, 0, 0], L * 0.6, ([-24, 0, 0], S), L, ([-8, 0, 0], S)))
    a.rot("arm_l_low", k(0, [-24, 0, 0], L * 0.4, ([-8, 0, 0], S), L, ([-24, 0, 0], S)))
    a.pos("shoulder_r", k(0, Z, L * 0.08, ([0, -0.8, 0], S), L * 0.3, ([0, 0.5, 0], S), L, (Z, S)))
    a.pos("shoulder_l", k(0, Z, L * 0.58, ([0, -0.8, 0], S), L * 0.8, ([0, 0.5, 0], S), L, (Z, S)))
    a.rot("head", k(0, [-3, 6, 2], L * 0.5, ([-3, -6, -2], S), L, ([-3, 6, 2], S)))
    a.rot("jaw", [4, 0, 0])
    vivos(a)
    a.sound(0.04, "minecraft:entity.iron_golem.step").sound(L / 2 + 0.04, "minecraft:entity.iron_golem.step")
    a.particles(0.04, "axelis_core:pisada", "foot_r").particles(L / 2 + 0.04, "axelis_core:pisada", "foot_l")
    an.append(a)

    # ---- martillazo (golpe en 1.15 s): se alza con los dos puños, aguanta un instante y los estrella contra el suelo
    a = Anim("slam", 2.0, False)
    for lado, s in (("r", -1), ("l", 1)):
        a.rot(f"arm_{lado}", k(0, Z, 0.25, ([14, 0, -8 * s], S), 0.8, ([-172, 0, 14 * s], BACK), 0.98, ([-178, 0, 16 * s], S), 1.15, ([-38, 0, 6 * s], IN),
                               1.24, ([-30, 0, 6 * s], OUT), 1.6, ([-36, 0, 6 * s], S), 2.0, (Z, S)))
        a.rot(f"arm_{lado}_low", k(0, Z, 0.25, ([-20, 0, 0], S), 0.8, ([-46, 0, 0], S), 1.15, ([-4, 0, 0], IN), 1.6, ([-8, 0, 0], S), 2.0, (Z, S)))
        a.rot(f"leg_{lado}", k(0, Z, 0.8, ([4, 0, 0], S), 1.15, ([-18, 0, 0], IN), 1.6, ([-16, 0, 0], S), 2.0, (Z, S)))
        a.rot(f"leg_{lado}_low", k(0, Z, 1.15, ([32, 0, 0], IN), 1.6, ([28, 0, 0], S), 2.0, (Z, S)))
        a.pos(f"shoulder_{lado}", k(0, Z, 0.8, ([0, 1.5, 0], S), 1.15, ([0, -1.2, 0], IN), 1.4, ([0, 0.4, 0], S), 2.0, (Z, S)))
    a.rot("torso", k(0, Z, 0.25, ([8, 0, 0], S), 0.8, ([-20, 0, 0], BACK), 0.98, ([-23, 0, 0], S), 1.15, ([34, 0, 0], IN), 1.26, ([29, 0, 0], OUT),
                     1.6, ([30, 0, 0], S), 2.0, (Z, S)))
    a.rot("chest", k(0, Z, 0.8, ([-8, 0, 0], S), 1.15, ([10, 0, 0], IN), 1.6, ([8, 0, 0], S), 2.0, (Z, S)))
    a.rot("head", k(0, Z, 0.3, ([8, 0, 0], S), 0.9, ([-22, 0, 0], S), 1.2, ([16, 0, 0], S), 1.34, ([6, 0, 3], S), 1.48, ([10, 0, -3], S), 2.0, (Z, S)))
    a.rot("jaw", k(0, Z, 0.8, ([22, 0, 0], S), 1.15, ([2, 0, 0], IN), 2.0, (Z, S)))
    a.pos("hips", k(0, Z, 0.8, ([0, 1.5, 0], S), 1.15, ([0, -4.5, 0], IN), 1.26, ([0, -3.5, 0], OUT), 1.6, ([0, -3.8, 0], S), 2.0, (Z, S)))
    cristales(a, k(0, U, 0.9, ([1.12, 1.25, 1.12], S), 1.15, ([0.9, 0.85, 0.9], IN), 1.4, ([1.05, 1.1, 1.05], S), 2.0, (U, S)))
    a.event(1.15, "impacto").sound(0.3, "minecraft:entity.iron_golem.hurt").sound(1.15, "minecraft:entity.generic.explode")
    a.particles(1.15, "axelis_core:golpe_suelo", "fist_r").particles(1.15, "axelis_core:golpe_suelo", "fist_l")
    an.append(a)

    # ---- barrido (golpe en 0.75 s): se tuerce cargando el brazo derecho atrás y barre de lado a lado; el cuerpo se pasa y regresa
    a = Anim("sweep", 1.4, False)
    a.rot("torso", k(0, Z, 0.5, ([4, 38, 4], OUT), 0.6, ([4, 40, 4], S), 0.78, ([8, -42, -4], IN), 0.95, ([8, -50, -5], OUT), 1.4, (Z, S)))
    a.rot("chest", k(0, Z, 0.5, ([0, 12, 0], S), 0.78, ([4, -14, 0], IN), 0.98, ([4, -18, 0], S), 1.4, (Z, S)))
    a.rot("arm_r", k(0, Z, 0.5, ([-70, 78, 0], OUT), 0.6, ([-74, 82, 0], S), 0.78, ([-82, -64, 0], IN), 0.95, ([-76, -78, 0], OUT), 1.4, (Z, S)))
    a.rot("arm_r_low", k(0, Z, 0.5, ([-42, 0, 0], S), 0.78, ([-2, 0, 0], IN), 1.4, (Z, S)))
    a.rot("arm_l", k(0, Z, 0.5, ([10, 0, -14], S), 0.78, ([-24, 0, -30], IN), 1.4, (Z, S)))
    a.rot("head", k(0, Z, 0.5, ([0, -24, 0], S), 0.85, ([4, 22, 0], S), 1.4, (Z, S)))
    a.rot("jaw", k(0, Z, 0.6, ([14, 0, 0], S), 1.0, ([4, 0, 0], S), 1.4, (Z, S)))
    a.rot("hips", k(0, Z, 0.5, ([0, 10, 0], S), 0.78, ([0, -12, 0], IN), 1.4, (Z, S)))
    a.pos("hips", k(0, Z, 0.5, ([0, -1.5, 0], S), 0.78, ([0, -2.5, 0], IN), 1.4, (Z, S)))
    cristales(a, k(0, U, 0.6, ([1.08, 1.15, 1.08], S), 0.8, ([0.95, 0.9, 0.95], IN), 1.4, (U, S)))
    a.event(0.75, "barrido").sound(0.5, "minecraft:entity.iron_golem.attack")
    an.append(a)

    # ---- pisotón (golpe en 0.6 s): levanta la pierna derecha abriendo los brazos y la clava
    a = Anim("stomp", 1.1, False)
    a.rot("leg_r", k(0, Z, 0.42, ([-68, 0, -6], OUT), 0.6, ([-6, 0, 0], IN), 0.7, ([-10, 0, 0], OUT), 1.1, (Z, S)))
    a.rot("leg_r_low", k(0, Z, 0.42, ([74, 0, 0], OUT), 0.6, ([4, 0, 0], IN), 1.1, (Z, S)))
    a.rot("leg_l_low", k(0, Z, 0.42, ([6, 0, 0], S), 0.6, ([18, 0, 0], IN), 1.1, (Z, S)))
    a.rot("torso", k(0, Z, 0.42, ([-8, 0, 8], OUT), 0.6, ([14, 0, -4], IN), 0.72, ([10, 0, -3], OUT), 1.1, (Z, S)))
    a.rot("arm_r", k(0, Z, 0.42, ([-10, 0, 40], OUT), 0.6, ([10, 0, 12], IN), 1.1, (Z, S)))
    a.rot("arm_l", k(0, Z, 0.42, ([-10, 0, -40], OUT), 0.6, ([10, 0, -12], IN), 1.1, (Z, S)))
    a.rot("head", k(0, Z, 0.42, ([-12, 0, 0], S), 0.64, ([12, 0, 0], S), 1.1, (Z, S)))
    a.pos("hips", k(0, Z, 0.42, ([0, 1.5, 0], S), 0.6, ([0, -3, 0], IN), 0.72, ([0, -2, 0], OUT), 1.1, (Z, S)))
    cristales(a, k(0, U, 0.6, ([0.92, 0.86, 0.92], IN), 0.8, ([1.06, 1.12, 1.06], S), 1.1, (U, S)))
    a.event(0.6, "pisoton").sound(0.6, "minecraft:entity.generic.explode").particles(0.6, "axelis_core:pisada", "foot_r")
    an.append(a)

    # ---- rugido (en 0.4 s): se encoge un instante y se abre de golpe: pecho afuera, cabeza arriba, quijada abierta, todo tiembla
    a = Anim("roar", 2.2, False)
    tiembla = "math.sin(q.anim_time*2400)*1.6"
    a.rot("torso", k(0, Z, 0.18, ([12, 0, 0], S), 0.42, ([-18, 0, 0], BACK), 1.8, ([-16, 0, 0], S), 2.2, (Z, S)))
    a.rot("chest", k(0, Z, 0.18, ([6, 0, 0], S), 0.42, ([-10, 0, 0], BACK), 1.8, ([-9, 0, 0], S), 2.2, (Z, S)))
    a.scale("chest", k(0, U, 0.18, ([0.97, 0.97, 0.97], S), 0.45, ([1.07, 1.05, 1.1], BACK), 1.8, ([1.05, 1.04, 1.07], S), 2.2, (U, S)))
    a.rot("head", k(0, Z, 0.18, ([14, 0, 0], S), 0.42, ([-30, 0, 0], BACK), 0.7, ([-26, 0, 5], S), 1.0, ([-30, 0, -5], S), 1.3, ([-26, 0, 4], S),
                    1.8, ([-27, 0, 0], S), 2.2, (Z, S)))
    a.rot("jaw", k(0, Z, 0.18, Z, 0.42, ([38, 0, 0], BACK), 1.8, ([34, 0, 0], S), 2.05, (Z, S)))
    a.pos("head", k(0, Z, 0.42, [tiembla, 0, 0], 1.8, [tiembla, 0, 0], 2.0, Z))
    for lado, s in (("r", -1), ("l", 1)):
        a.rot(f"arm_{lado}", k(0, Z, 0.18, ([10, 0, 4 * s], S), 0.42, ([-18, 0, -64 * s], BACK), 1.8, ([-14, 0, -60 * s], S), 2.2, (Z, S)))
        a.rot(f"arm_{lado}_low", k(0, Z, 0.42, ([-56, 0, 0], BACK), 1.8, ([-52, 0, 0], S), 2.2, (Z, S)))
        a.pos(f"shoulder_{lado}", k(0, Z, 0.42, ([0, 2, 0], BACK), 1.8, ([0, 1.6, 0], S), 2.2, (Z, S)))
    a.pos("hips", k(0, Z, 0.18, ([0, -2, 0], S), 0.42, ([0, 1, 0], BACK), 1.8, ([0, 0.5, 0], S), 2.2, (Z, S)))
    cristales(a, k(0, U, 0.42, ([1.25, 1.5, 1.25], BACK), 1.8, ([1.2, 1.4, 1.2], S), 2.2, (U, S)))
    a.scale("core", k(0, U, 0.42, ([1.7, 1.7, 1.3], BACK), 1.8, ([1.6, 1.6, 1.3], S), 2.2, (U, S)))
    a.event(0.4, "rugido").sound(0.36, "minecraft:entity.ravager.roar").sound(0.4, "minecraft:block.amethyst_block.chime")
    an.append(a)

    # ---- recibir un golpe: se echa atrás de un tirón
    a = Anim("hurt", 0.45, False)
    a.rot("torso", k(0, Z, 0.09, ([-10, 0, 5], OUT), 0.45, (Z, S)))
    a.rot("chest", k(0, Z, 0.12, ([-5, 0, 3], OUT), 0.45, (Z, S)))
    a.rot("head", k(0, Z, 0.14, ([-14, 0, -6], OUT), 0.45, (Z, S)))
    a.rot("jaw", k(0, Z, 0.12, ([18, 0, 0], OUT), 0.45, (Z, S)))
    a.rot("arm_r", k(0, Z, 0.14, ([8, 0, 14], OUT), 0.45, (Z, S))).rot("arm_l", k(0, Z, 0.14, ([8, 0, -14], OUT), 0.45, (Z, S)))
    cristales(a, k(0, U, 0.1, ([0.9, 0.85, 0.9], OUT), 0.45, (U, S)))
    an.append(a)

    # ---- cambio de fase (2.6 s): cae de rodillas agarrándose el pecho, los cristales crecen y se levanta rugiendo
    a = Anim("phase", 2.6, False)
    for lado, s in (("r", -1), ("l", 1)):
        a.rot(f"leg_{lado}", k(0, Z, 0.6, ([-58, 0, 0], S), 1.5, ([-58, 0, 0], S), 1.9, ([-4, 0, 0], BACK), 2.6, (Z, S)))
        a.rot(f"leg_{lado}_low", k(0, Z, 0.6, ([96, 0, 0], S), 1.5, ([96, 0, 0], S), 1.9, ([6, 0, 0], BACK), 2.6, (Z, S)))
        a.rot(f"arm_{lado}", k(0, Z, 0.6, ([-52, 28 * s, 0], S), 1.45, ([-50, 30 * s, 0], S), 1.85, ([-150, 0, -34 * s], BACK),
                               2.3, ([-142, 0, -30 * s], S), 2.6, (Z, S)))
        a.rot(f"arm_{lado}_low", k(0, Z, 0.6, ([-70, 0, 0], S), 1.45, ([-70, 0, 0], S), 1.85, ([-30, 0, 0], BACK), 2.6, (Z, S)))
    a.pos("hips", k(0, Z, 0.6, ([0, -8, 0], "easeInQuad"), 0.7, ([0, -7, 0], OUT), 1.5, ([0, -7.5, 0], S), 1.9, ([0, 1, 0], BACK), 2.6, (Z, S)))
    a.rot("torso", k(0, Z, 0.6, ([34, 0, 0], S), 1.0, ([30, 0, 3], S), 1.5, ([36, 0, -3], S), 1.9, ([-26, 0, 0], BACK), 2.3, ([-22, 0, 0], S), 2.6, (Z, S)))
    a.rot("head", k(0, Z, 0.6, ([24, 0, 0], S), 1.5, ([28, 0, 0], S), 1.9, ([-32, 0, 0], BACK), 2.3, ([-28, 0, 0], S), 2.6, (Z, S)))
    a.rot("jaw", k(0, Z, 1.5, ([6, 0, 0], S), 1.9, ([40, 0, 0], BACK), 2.35, ([34, 0, 0], S), 2.6, (Z, S)))
    cristales(a, k(0, U, 0.6, ([0.8, 0.7, 0.8], S), 1.5, ([0.85, 0.75, 0.85], S), 1.9, ([1.45, 1.9, 1.45], BACK), 2.6, ([1.0, 1.0, 1.0], S)))
    a.scale("core", k(0, U, 0.6, ([0.6, 0.6, 1], S), 1.5, ([0.7, 0.7, 1], S), 1.9, ([2.2, 2.2, 1.5], BACK), 2.6, (U, S)))
    a.event(1.6, "fase").sound(0.55, "minecraft:entity.iron_golem.damage").sound(1.75, "minecraft:entity.ravager.roar")
    a.particles(1.85, "axelis_core:cristal_estalla", "core").particles(0.62, "axelis_core:pisada", "foot_r")
    an.append(a)

    # ---- despertar (3.2 s): arranca como estatua arrodillada, se le encienden los ojos, se levanta y ruge
    a = Anim("awaken", 3.2, False)
    for lado, s in (("r", -1), ("l", 1)):
        a.rot(f"leg_{lado}", k(0, [-62, 0, 0], 1.0, ([-62, 0, 0], S), 1.9, ([-2, 0, 0], BACK), 3.2, (Z, S)))
        a.rot(f"leg_{lado}_low", k(0, [100, 0, 0], 1.0, ([100, 0, 0], S), 1.9, ([4, 0, 0], BACK), 3.2, (Z, S)))
        a.rot(f"arm_{lado}", k(0, [-28, 0, 4 * s], 1.0, ([-28, 0, 4 * s], S), 1.9, ([-6, 0, -10 * s], S), 2.3, ([-20, 0, -62 * s], BACK),
                               2.85, ([-16, 0, -56 * s], S), 3.2, (Z, S)))
        a.rot(f"arm_{lado}_low", k(0, [-6, 0, 0], 1.9, ([-14, 0, 0], S), 2.3, ([-54, 0, 0], BACK), 2.85, ([-50, 0, 0], S), 3.2, (Z, S)))
    a.pos("hips", k(0, [0, -8.5, 0], 0.7, [0, -8.5, 0], 0.8, [0, -8.2, 0], 0.9, [0, -8.5, 0], 1.0, ([0, -8.5, 0], S), 1.9, ([0, 0.8, 0], BACK), 3.2, (Z, S)))
    a.rot("torso", k(0, [38, 0, 0], 1.0, ([38, 0, 0], S), 1.9, ([4, 0, 0], S), 2.3, ([-18, 0, 0], BACK), 2.85, ([-16, 0, 0], S), 3.2, (Z, S)))
    a.rot("head", k(0, [30, 0, 0], 0.6, [30, 0, 0], 0.9, ([14, 0, 0], OUT), 1.9, ([0, 0, 0], S), 2.3, ([-30, 0, 0], BACK), 2.85, ([-27, 0, 0], S),
                    3.2, (Z, S)))
    a.rot("jaw", k(0, Z, 1.9, Z, 2.3, ([38, 0, 0], BACK), 2.85, ([34, 0, 0], S), 3.1, (Z, S)))
    a.scale("eyes", k(0, [1, 0.01, 1], 0.55, [1, 0.01, 1], 0.7, ([1, 1.4, 1], BACK), 1.0, (U, S)))
    a.scale("core", k(0, [0.25, 0.25, 1], 0.6, [0.25, 0.25, 1], 0.9, ([1.4, 1.4, 1.2], BACK), 1.9, (U, S), 2.3, ([1.7, 1.7, 1.3], BACK), 3.2, (U, S)))
    cristales(a, k(0, [0.45, 0.3, 0.45], 0.8, [0.45, 0.3, 0.45], 1.9, ([0.9, 0.85, 0.9], S), 2.3, ([1.3, 1.6, 1.3], BACK), 3.2, (U, S)))
    a.sound(0.6, "minecraft:block.amethyst_block.chime").sound(1.0, "minecraft:entity.iron_golem.repair")
    a.sound(2.2, "minecraft:entity.ravager.roar").event(2.3, "rugido").particles(1.9, "axelis_core:pisada", "foot_r")
    a.particles(2.3, "axelis_core:cristal_estalla", "core")
    an.append(a)

    # ---- dormido (se repite): la estatua arrodillada del principio del despertar, apagada y quieta
    a = Anim("sleep", 2.0, True)
    for lado, s in (("r", -1), ("l", 1)):
        a.rot(f"leg_{lado}", [-62, 0, 0]).rot(f"leg_{lado}_low", [100, 0, 0])
        a.rot(f"arm_{lado}", [-28, 0, 4 * s]).rot(f"arm_{lado}_low", [-6, 0, 0])
    a.pos("hips", [0, -8.5, 0]).rot("torso", [38, 0, 0]).rot("head", [30, 0, 0])
    a.scale("eyes", [1, 0.01, 1]).scale("core", [0.25, 0.25, 1])
    for h in ("cry_sr", "cry_sl", "back_1", "back_2", "back_3", "back_4", "back_5"):
        a.scale(h, [0.45, 0.3, 0.45])
    an.append(a)

    # ---- morir (3 s, se queda así): se tambalea, cae de rodillas, los cristales se apagan y se desploma de frente
    a = Anim("death", 3.0, "hold")
    for lado, s in (("r", -1), ("l", 1)):
        a.rot(f"leg_{lado}", k(0, Z, 0.5, ([6, 0, 0], S), 1.1, ([-64, 0, 0], "easeInQuad"), 3.0, ([-78, 0, 0], S)))
        a.rot(f"leg_{lado}_low", k(0, Z, 1.1, ([104, 0, 0], "easeInQuad"), 3.0, ([98, 0, 0], S)))
        a.rot(f"arm_{lado}", k(0, Z, 0.5, ([-20, 0, -30 * s], OUT), 1.1, ([-8, 0, -8 * s], S), 2.2, ([-12, 0, -12 * s], S),
                               2.75, ([-74, 0, -38 * s], "easeInQuad"), 3.0, ([-66, 0, -34 * s], OUT)))
        a.rot(f"arm_{lado}_low", k(0, Z, 1.1, ([-10, 0, 0], S), 2.75, ([-30, 0, 0], S), 3.0, ([-24, 0, 0], S)))
    a.pos("hips", k(0, Z, 0.5, ([0, 0.5, 2], S), 1.1, ([0, -9, -1], "easeInQuad"), 1.2, ([0, -8.2, -1], OUT), 2.2, ([0, -8.5, -1], S),
                    2.75, ([0, -12, -7], "easeInQuad"), 3.0, ([0, -12, -7], S)))
    a.rot("torso", k(0, Z, 0.5, ([-14, 0, 6], OUT), 1.1, ([14, 0, -4], S), 2.2, ([22, 0, 3], S), 2.75, ([84, 0, 0], "easeInQuad"),
                     2.86, ([80, 0, 0], OUT), 3.0, ([82, 0, 0], S)))
    a.rot("head", k(0, Z, 0.5, ([-24, 0, -8], OUT), 1.1, ([18, 0, 0], S), 2.2, ([26, 0, 6], S), 3.0, ([8, 0, 14], S)))
    a.rot("jaw", k(0, Z, 0.5, ([30, 0, 0], OUT), 2.2, ([16, 0, 0], S), 3.0, ([24, 0, 0], S)))
    a.scale("eyes", k(0, U, 1.8, (U, S), 2.4, ([1, 0.01, 1], S)))
    a.scale("core", k(0, U, 0.5, ([1.8, 1.8, 1.3], OUT), 2.2, ([0.6, 0.6, 1], S), 2.75, ([0.15, 0.15, 1], S)))
    cristales(a, k(0, U, 0.5, ([1.2, 1.3, 1.2], OUT), 2.2, ([0.7, 0.5, 0.7], S), 3.0, ([0.5, 0.3, 0.5], S)))
    for i in range(1, 6):
        a.pos(f"orb_{i}", k(0, Z, 1.1, Z, 2.4, ([0, -34 + i * 2, 0], "easeInQuad")))
    a.sound(0.4, "minecraft:entity.iron_golem.death").sound(1.1, "minecraft:entity.generic.explode")
    a.sound(2.75, "minecraft:entity.generic.explode").sound(2.2, "minecraft:block.amethyst_cluster.break")
    a.particles(1.12, "axelis_core:pisada", "foot_r").particles(2.76, "axelis_core:pisada", "chest")
    an.append(a)
    save_anims("coloso", an, os.path.join(A, "animations", "coloso.animation.json"))


def _particulas(self, t, efecto, hueso):
    """Un efecto de partículas del Core que sale de un hueso en ese momento de la animación."""
    self.__dict__.setdefault("parts", {}).setdefault(f"{t:.4f}".rstrip("0").rstrip("."), []).append({"effect": efecto, "locator": hueso})
    return self


def _json(self):
    d = _json_viejo(self)
    if self.__dict__.get("parts"):
        d["particle_effects"] = self.parts
    return d


_json_viejo = Anim.json
Anim.particles = _particulas
Anim.json = _json


def pisada():
    """El polvo de las pisadas y los golpes contra el suelo (efecto por capas del Core)."""
    efecto = {"capas": [
        {"particula": "onda_suelo", "color": "#D8D2C4", "tam": 0.3, "tam2": 2.2, "vida": 9, "brillo": 0.35, "forma": "punto", "cuantas": 1,
         "velocidad": 0},
        {"particula": "humo_suave", "color": "#B9B2A6", "color2": "#8E887E", "tam": 0.5, "tam2": 1.1, "vida": 16, "forma": "anillo", "radio": 0.6,
         "cuantas": 9, "velocidad": 0.07, "hacia": "afuera", "gravedad": -0.01},
        {"particula": "polvo", "color": "#9A958C", "tam": 1.2, "forma": "anillo", "radio": 0.5, "cuantas": 6, "velocidad": 0.16, "hacia": "afuera"}]}
    with open(os.path.join(A, "efectos", "pisada.json"), "w", encoding="utf-8") as fh:
        json.dump(efecto, fh, indent=2)
    # el puñetazo contra el suelo: destello, onda grande, esquirlas de cristal que saltan y polvo
    golpe = {"capas": [
        {"particula": "luz", "color": "#FFFFFF", "color2": "#9FE8FF", "tam": 2.4, "tam2": 0.8, "vida": 6, "brillo": 1.2, "forma": "punto", "cuantas": 1,
         "velocidad": 0},
        {"particula": "onda_suelo", "color": "#E8F8FF", "color2": "#7FD8FF", "tam": 0.4, "tam2": 4.6, "vida": 12, "brillo": 0.8, "forma": "punto",
         "cuantas": 1, "velocidad": 0},
        {"particula": "chispa_luz", "color": "#FFFFFF", "color2": "#7FD8FF", "tam": 0.13, "vida": 20, "gravedad": 0.03, "friccion": 0.94,
         "forma": "anillo", "radio": 0.5, "cuantas": 18, "velocidad": 0.42, "hacia": "afuera", "subir": 0.3},
        {"particula": "humo_suave", "color": "#B9B2A6", "color2": "#7E786E", "tam": 0.7, "tam2": 1.8, "vida": 26, "brillo": 0.4, "forma": "anillo",
         "radio": 0.8, "cuantas": 12, "velocidad": 0.12, "hacia": "afuera", "retraso": 1}]}
    with open(os.path.join(A, "efectos", "golpe_suelo.json"), "w", encoding="utf-8") as fh:
        json.dump(golpe, fh, indent=2)
    # los cristales estallan de luz (cambio de fase, despertar)
    estallido = {"sonido": "minecraft:block.amethyst_cluster.break", "volumen": 1.6, "tono": 0.6, "capas": [
        {"particula": "luz", "color": "#FFFFFF", "color2": "#BFEFFF", "tam": 4.5, "tam2": 1.2, "vida": 9, "brillo": 1.4, "forma": "punto", "cuantas": 1,
         "velocidad": 0},
        {"particula": "onda", "color": "#FFFFFF", "color2": "#9FE8FF", "tam": 0.4, "tam2": 5.5, "vida": 12, "brillo": 0.8, "forma": "punto", "cuantas": 1,
         "velocidad": 0},
        {"particula": "chispa_luz", "color": "#FFFFFF", "color2": "#9FE8FF", "tam": 0.15, "vida": 26, "gravedad": 0.02, "friccion": 0.93,
         "forma": "esfera", "radio": 0.6, "cuantas": 46, "velocidad": 0.6, "hacia": "afuera"},
        {"particula": "destello", "color": "#EAFBFF", "tam": 0.5, "vida": 16, "forma": "esfera", "radio": 2.2, "cuantas": 16, "velocidad": 0.02,
         "hacia": "arriba", "retraso": 3, "duracion": 12}]}
    with open(os.path.join(A, "efectos", "cristal_estalla.json"), "w", encoding="utf-8") as fh:
        json.dump(estallido, fh, indent=2)


def todo():
    modelo()
    modelo("_f2")
    modelo("_f3")
    animaciones()
    pisada()


if __name__ == "__main__":
    todo()
    print("coloso listo")
