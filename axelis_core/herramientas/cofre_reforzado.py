"""El cofre reforzado: el cofre de siempre con herrajes del metal de su placa (hierro, oro, diamante, netherita).

python3 herramientas/cofre_reforzado.py

Salen: los modelos `geo/cofre_reforzado.geo.json` (sencillo) y `geo/cofre_reforzado_doble.geo.json` (doble: mide dos bloques y lo
dibuja una sola mitad), las texturas `textures/entity/cofre_reforzado_<n>.png` y `..._doble_<n>.png` (n = 1 hierro, 2 oro, 3 diamante,
4 netherita), los dibujos de las cuatro placas (`textures/item/placa_<metal>.png`) y una animación de muestra para verlo fuera del juego.

El frente del modelo mira a -z. La tapa ("tapa") gira en su bisagra de atrás; el broche y los herrajes de arriba van con ella.
"""
import os
import random

from PIL import Image

from geo import Anim, Model, save_anims

R = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "axelis_core")

# la madera (como la del cofre de Minecraft: tablas claras con vetas y un marco oscuro)
TABLA = (164, 116, 46)
TABLA_L = (184, 136, 60)
VETA = (128, 88, 32)
MARCO = (62, 42, 16)
HUECO = (30, 20, 8)
ALTO_TEX = 72

# cada metal: claro, medio, oscuro
METALES = {
    1: ("hierro", (232, 232, 232), (176, 176, 176), (104, 104, 108)),
    2: ("oro", (255, 240, 130), (240, 190, 48), (166, 110, 18)),
    3: ("diamante", (190, 255, 245), (78, 214, 204), (26, 128, 132)),
    4: ("netherita", (122, 110, 116), (74, 64, 70), (38, 32, 36)),
}


def caras(u, v, w, h, d):
    """Dónde cae cada cara de una caja en la textura (UV de caja de Blockbench): nombre -> (x, y, ancho, alto)."""
    return {"arriba": (u + d, v, w, d), "abajo": (u + d + w, v, w, d), "lado1": (u, v + d, d, h), "frente": (u + d, v + d, w, h),
            "lado2": (u + d + w, v + d, d, h), "atras": (u + d + w + d, v + d, w, h)}


def pintar(im, u, v, w, h, d, fn):
    for cara, (x0, y0, cw, ch) in caras(u, v, w, h, d).items():
        for y in range(ch):
            for x in range(cw):
                c = fn(cara, x, y, cw, ch)
                if c is not None:
                    im.putpixel((x0 + x, y0 + y), tuple(c) + (255,))


def madera(rnd, metal, parte):
    """La madera de una parte ('tapa' o 'base'): tablas, marco oscuro y un filo de metal donde la tapa cierra con la base."""
    claro, medio, oscuro = metal

    def fn(cara, x, y, w, h):
        borde = x == 0 or y == 0 or x == w - 1 or y == h - 1
        if cara in ("arriba", "abajo"):
            if borde:
                return MARCO
            # por dentro (lo que se ve al abrir): oscuro, con una orilla de madera
            if (parte == "base" and cara == "arriba") or (parte == "tapa" and cara == "abajo"):
                return VETA if x == 1 or y == 1 or x == w - 2 or y == h - 2 else HUECO
            # tablas a lo largo, con una junta cada 4
            if (y - 1) % 4 == 3:
                return VETA
            return TABLA_L if (x * 7 + y * 3) % 11 == 0 else TABLA
        # lados: el filo de metal en la junta entre tapa y base
        if parte == "tapa" and y == h - 1:
            return oscuro
        if parte == "base" and y == 0:
            return medio
        if borde:
            return MARCO
        if parte == "base" and (y - 1) % 4 == 3:
            return VETA
        return TABLA_L if (x * 5 + y * 7) % 13 == 0 else TABLA
    return fn


def metalico(rnd, metal):
    claro, medio, oscuro = metal

    def fn(cara, x, y, w, h):
        if cara == "arriba":
            return claro
        if cara == "abajo":
            return oscuro
        # un brillo arriba y sombra abajo de cada cara, para que el herraje se vea con volumen
        if y == 0:
            return claro
        if y == h - 1 and h > 2:
            return oscuro
        return medio
    return fn


def broche(metal):
    claro, medio, oscuro = metal

    def fn(cara, x, y, w, h):
        if cara == "frente":
            if x in (0, w - 1) or y in (0, h - 1):
                return oscuro if (y == h - 1 or x == w - 1) else claro
            # el ojo de la cerradura
            if (x, y) in ((1, 1), (2, 1), (1, 2), (2, 2)) and w == 4:
                return HUECO if y == 2 or x == 1 else oscuro
            return medio
        return oscuro if cara == "abajo" else medio
    return fn


def armar(doble):
    """El modelo y dónde va cada pieza en la textura. Devuelve (modelo, piezas) con piezas = [(u, v, w, h, d, tipo)]."""
    ancho = 30 if doble else 14
    tw = 128 if doble else 64
    m = Model("geometry.axelis_core.cofre_reforzado" + ("_doble" if doble else ""), tw, ALTO_TEX)
    m.bone("base", (0, 0, 0))
    m.bone("tapa", (0, 9, 7))
    x0 = -ancho / 2
    piezas = []

    def caja(hueso, origen, tam, uv, tipo, inflar=0):
        m.cube(hueso, origen, tam, uv=uv, inflate=inflar)
        piezas.append((uv[0], uv[1], tam[0], tam[1], tam[2], tipo))

    caja("tapa", (x0, 9, -7), (ancho, 5, 14), (0, 0), "tapa")
    caja("base", (x0, 0, -7), (ancho, 9, 14), (0, 19), "base")
    # los herrajes: todos toman su color del pedazo de metal de abajo de la textura
    mu, mv = 0, 44
    # esquinas de la base (abajo) y de la tapa (arriba)
    for sx in (x0, x0 + ancho - 3):
        for sz in (-7, 4):
            caja("base", (sx, 0, sz), (3, 3, 3), (mu, mv), "metal", 0.3)
            caja("tapa", (sx, 12, sz), (3, 2, 3), (mu + 12, mv), "metal", 0.3)
    # flejes: bajan por el frente y por atrás, y cruzan la tapa
    flejes = (-5, 3) if not doble else (-12, -1, 10)
    # (en piezas delgadas, para que no crucen por dentro del cofre cuando está abierto)
    for fx in flejes:
        caja("tapa", (fx, 13, -7), (2, 1, 14), (mu + 24, mv), "metal", 0.25)
        for fz in (-7, 6):
            caja("tapa", (fx, 9, fz), (2, 4, 1), (mu + 12, mv + 8), "metal", 0.25)
            caja("base", (fx, 0, fz), (2, 9, 1), (mu, mv + 8), "metal", 0.25)
    # el broche, al centro, con la tapa
    caja("tapa", (-2, 6, -8), (4, 5, 1), (0, 0), "broche")
    return m, piezas, tw


def textura(doble, nivel):
    nombre, claro, medio, oscuro = METALES[nivel]
    metal = (claro, medio, oscuro)
    m, piezas, tw = armar(doble)
    rnd = random.Random(7 + nivel)
    im = Image.new("RGBA", (tw, ALTO_TEX), (0, 0, 0, 0))
    # primero el pedazo de metal (los herrajes se enciman en él) y luego la madera y el broche
    for (u, v, w, h, d, tipo) in piezas:
        if tipo == "metal":
            pintar(im, u, v, w, h, d, metalico(rnd, metal))
    for (u, v, w, h, d, tipo) in piezas:
        if tipo in ("tapa", "base"):
            pintar(im, u, v, w, h, d, madera(rnd, metal, tipo))
        elif tipo == "broche":
            pintar(im, u, v, w, h, d, broche(metal))
    return im


def placa(nivel):
    """El dibujo de la placa (16x16): una lámina de metal con remaches en las esquinas y un refuerzo en cruz."""
    nombre, claro, medio, oscuro = METALES[nivel]
    filas = [
        "................",
        "..kkkkkkkkkkkk..",
        ".kLLLLLLLLLLLMk.",
        ".kLrMMMMMMMMrDk.",
        ".kLMMMMDDMMMMDk.",
        ".kLMMMLMMDMMMDk.",
        ".kLMMLMMMMDMMDk.",
        ".kLMDMMMMMMDMDk.",
        ".kLMDMMMMMMDMDk.",
        ".kLMMDMMMMLMMDk.",
        ".kLMMMDMMLMMMDk.",
        ".kLMMMMDDMMMMDk.",
        ".kLrMMMMMMMMrDk.",
        ".kMDDDDDDDDDDDk.",
        "..kkkkkkkkkkkk..",
        "................",
    ]
    contorno = tuple(int(c * 0.45) for c in oscuro)
    col = {"k": contorno, "L": claro, "M": medio, "D": oscuro, "r": tuple(int(c * 0.7) for c in oscuro)}
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, fila in enumerate(filas):
        for x, ch in enumerate(fila):
            if ch != ".":
                im.putpixel((x, y), col[ch] + (255,))
    return im


def main():
    for doble in (False, True):
        suf = "_doble" if doble else ""
        m, _, _ = armar(doble)
        m.save(os.path.join(R, "geo", f"cofre_reforzado{suf}.geo.json"))
        for nivel in METALES:
            os.makedirs(os.path.join(R, "textures", "entity"), exist_ok=True)
            textura(doble, nivel).save(os.path.join(R, "textures", "entity", f"cofre_reforzado{suf}_{nivel}.png"))
        # animación de muestra (el juego mueve la tapa por código): cerrado y abierto, para el visor
        save_anims("cofre_reforzado" + suf, [Anim("cerrado", 1, True).rot("tapa", [0, 0, 0]), Anim("abierto", 1, True).rot("tapa", [-60, 0, 0])],
                   os.path.join(R, "animations", f"cofre_reforzado{suf}.animation.json"))
    os.makedirs(os.path.join(R, "textures", "item"), exist_ok=True)
    for nivel, (nombre, *_r) in METALES.items():
        placa(nivel).save(os.path.join(R, "textures", "item", f"placa_{nombre}.png"))
    print("cofre reforzado listo: 2 modelos, 8 texturas, 4 placas")


if __name__ == "__main__":
    main()
