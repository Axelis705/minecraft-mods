#!/usr/bin/env python3
"""Las texturas de los objetos (16x16): la semilla de espíritu y la golosina. También sus modelos.

    python3 spiritlings/herramientas/objetos.py
"""
import json
import os

from PIL import Image

A = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "spiritlings")

SEMILLA = [
    "................",
    "..........1.....",
    ".....1...121....",
    "....121...1.....",
    ".....1..........",
    "......aaaa......",
    ".....abbbba.....",
    "....abbccbba....",
    "....abcwccba..1.",
    "....abccccba.121",
    "....abbccbba..1.",
    ".1...abbbba.....",
    "121...daad......",
    ".1....dddd......",
    ".......dd.......",
    "................",
]
PALETA_SEMILLA = {"a": (58, 110, 170), "b": (110, 190, 240), "c": (200, 240, 255), "w": (255, 255, 255), "d": (40, 72, 130), "1": (255, 244, 170),
                  "2": (255, 255, 255)}
GOLOSINA = [
    "................",
    "................",
    "..aa........aa..",
    ".abba......abba.",
    ".abcbaaaaaabcba.",
    "..abbdddddddba..",
    "...adeeffeeda...",
    "...adefwwfeda...",
    "...adefwffeda...",
    "...adeeffeeda...",
    "..abbdddddddba..",
    ".abcbaaaaaabcba.",
    ".abba......abba.",
    "..aa........aa..",
    "................",
    "................",
]
PALETA_GOLOSINA = {"a": (150, 60, 110), "b": (240, 130, 180), "c": (255, 200, 225), "d": (200, 120, 30), "e": (255, 190, 70), "f": (255, 232, 150),
                   "w": (255, 255, 255)}


# la montura de espíritu: cuero con filo dorado sobre una mantita morada con estrellas, y su estribo
MONTURA = [
    "................",
    "................",
    "...ab......ga...",
    "..abba....agga..",
    "..abbbaaaaabga..",
    "..abbbbbbbbbba..",
    ".cccccccccccccc.",
    ".dddddddddddddd.",
    ".ddeddddddddedd.",
    ".dddddfddeddddd.",
    ".dddddfdddddddd.",
    "..cccdfcccccccc.",
    "......f.........",
    ".....ggg........",
    ".....g.g........",
    ".....ggg........",
]
PALETA_MONTURA = {"a": (84, 46, 24), "b": (150, 92, 48), "g": (246, 204, 80), "c": (226, 180, 64), "d": (104, 70, 168), "e": (255, 240, 160),
                  "f": (66, 38, 20)}


# la flauta de espíritu: de bambú, en diagonal, con sus agujeritos, amarres dorados y una gema de amatista en la punta
FLAUTA = [
    "............ww..",
    "...........wppw.",
    "..........wpqpw.",
    "..........wppw..",
    ".........gbgw...",
    "........bhbg....",
    ".......bkbd.....",
    "......bhbd......",
    ".....bkbd.......",
    "....gbgd........",
    "...bhbd.........",
    "..bkbd..........",
    ".bhbd...........",
    "bbbd............",
    "bdd.............",
    "................",
]
PALETA_FLAUTA = {"b": (190, 160, 90), "h": (232, 210, 140), "d": (120, 96, 52), "k": (60, 40, 20), "g": (240, 196, 70), "w": (90, 50, 140),
                 "p": (176, 120, 230), "q": (240, 220, 255)}


def pintar(nombre, filas, paleta):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, fila in enumerate(filas):
        for x, ch in enumerate(fila):
            if ch in paleta:
                img.putpixel((x, y), paleta[ch] + (255,))
    os.makedirs(os.path.join(A, "textures", "item"), exist_ok=True)
    img.save(os.path.join(A, "textures", "item", nombre + ".png"))
    os.makedirs(os.path.join(A, "models", "item"), exist_ok=True)
    with open(os.path.join(A, "models", "item", nombre + ".json"), "w") as f:
        json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "spiritlings:item/" + nombre}}, f, indent=1)


def farol():
    """El farol de espíritus: sus dos texturas (piedra con filo dorado y cristal de luz), su modelo y sus archivos de bloque."""
    import random
    rnd = random.Random(5)
    piedra = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            v = rnd.randint(-6, 6) - (12 if (x in (0, 15) or y in (0, 15)) else 0)
            piedra.putpixel((x, y), (58 + v, 62 + v, 88 + v, 255))
    oro = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            v = rnd.randint(-10, 10) + (22 if (x + y) % 7 == 0 else 0) - (26 if (x in (0, 15) or y in (0, 15)) else 0)
            oro.putpixel((x, y), (max(0, min(255, 232 + v)), max(0, min(255, 186 + v)), max(0, min(255, 78 + v // 2)), 255))
    cristal = Image.new("RGBA", (16, 16))
    arriba, abajo = (150, 240, 255), (150, 110, 255)
    for y in range(16):
        for x in range(16):
            t = y / 15
            r, g, b = (int(arriba[i] + (abajo[i] - arriba[i]) * t) for i in range(3))
            if (x - y) % 6 == 0:  # facetas: rayitas claras en diagonal
                r, g, b = min(255, r + 70), min(255, g + 40), 255
            elif (x + y) % 6 == 3:
                r, g, b = int(r * 0.86), int(g * 0.86), int(b * 0.95)
            if x in (0, 15) or y in (0, 15):
                r, g, b = int(r * 0.62), int(g * 0.62), int(b * 0.85)
            cristal.putpixel((x, y), (r, g, b, 255))
    for x, y in ((4, 3), (5, 3), (4, 4), (10, 9), (11, 9)):  # destellos
        cristal.putpixel((x, y), (255, 255, 255, 255))
    os.makedirs(os.path.join(A, "textures", "block"), exist_ok=True)
    piedra.save(os.path.join(A, "textures", "block", "farol_base.png"))
    oro.save(os.path.join(A, "textures", "block", "farol_oro.png"))
    cristal.save(os.path.join(A, "textures", "block", "farol_cristal.png"))

    def caja(desde, hasta, tex, sombra=True, giro=None):
        e = {"from": desde, "to": hasta, "faces": {c: {"texture": tex} for c in ("north", "south", "east", "west", "up", "down")}}
        if not sombra:
            e["shade"] = False
        if giro:
            e["rotation"] = giro
        return e

    elementos = [
        caja([2, 0, 2], [14, 2, 14], "#base"),
        caja([3, 2, 3], [13, 3, 13], "#oro"),
        caja([6, 3, 6], [10, 4, 10], "#base"),
        # el cristal: un cubo y otro girado 45 grados (se ve tallado)
        caja([5.5, 4.5, 5.5], [10.5, 10.5, 10.5], "#cristal", False),
        caja([5.5, 4.5, 5.5], [10.5, 10.5, 10.5], "#cristal", False, {"angle": 45, "axis": "y", "origin": [8, 8, 8]}),
        caja([7, 10.5, 7], [9, 12, 9], "#cristal", False),
        # techito
        caja([3, 12, 3], [13, 13, 13], "#oro"),
        caja([4.5, 13, 4.5], [11.5, 14, 11.5], "#base"),
        caja([7, 14, 7], [9, 16, 9], "#oro"),
    ]
    for x in (3, 12):  # cuatro postes dorados
        for z in (3, 12):
            elementos.append(caja([x, 3, z], [x + 1, 12, z + 1], "#oro"))
    modelo = {
        "parent": "minecraft:block/block",
        "textures": {"base": "spiritlings:block/farol_base", "oro": "spiritlings:block/farol_oro", "cristal": "spiritlings:block/farol_cristal",
                     "particle": "spiritlings:block/farol_cristal"},
        "elements": elementos,
    }
    os.makedirs(os.path.join(A, "models", "block"), exist_ok=True)
    os.makedirs(os.path.join(A, "blockstates"), exist_ok=True)
    with open(os.path.join(A, "models", "block", "farol.json"), "w") as f:
        json.dump(modelo, f, indent=1)
    with open(os.path.join(A, "models", "item", "farol.json"), "w") as f:
        json.dump({"parent": "spiritlings:block/farol"}, f, indent=1)
    with open(os.path.join(A, "blockstates", "farol.json"), "w") as f:
        json.dump({"variants": {"": {"model": "spiritlings:block/farol"}}}, f, indent=1)
    D = os.path.join(A, "..", "..", "data")
    os.makedirs(os.path.join(D, "spiritlings", "loot_tables", "blocks"), exist_ok=True)
    with open(os.path.join(D, "spiritlings", "loot_tables", "blocks", "farol.json"), "w") as f:
        json.dump({"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": "spiritlings:farol"}],
                                                          "conditions": [{"condition": "minecraft:survives_explosion"}]}]}, f, indent=1)
    os.makedirs(os.path.join(D, "minecraft", "tags", "blocks", "mineable"), exist_ok=True)
    with open(os.path.join(D, "minecraft", "tags", "blocks", "mineable", "pickaxe.json"), "w") as f:
        json.dump({"replace": False, "values": ["spiritlings:farol", "spiritlings:maceta"]}, f, indent=1)
    with open(os.path.join(D, "spiritlings", "recipes", "farol.json"), "w") as f:
        json.dump({"type": "minecraft:crafting_shaped", "category": "misc", "pattern": [" A ", "ALA", " S "],
                   "key": {"A": {"item": "minecraft:amethyst_shard"}, "L": {"item": "minecraft:lantern"}, "S": {"item": "minecraft:smooth_stone_slab"}},
                   "result": {"item": "spiritlings:farol", "count": 1}}, f, indent=1)


def nido():
    """El nido de espíritus: una cama redonda de mimbre de 3x3 bloques con un cojín de estrellas, dos almohaditas y una gema de cada
    elemento en la orilla. Es un solo modelo grande (lo dibuja la parte del centro; las otras 8 partes no dibujan nada, solo son
    sólidas). Texturas, modelos, estados, botín y receta."""
    import math
    import random
    rnd = random.Random(9)
    T = os.path.join(A, "textures", "block")
    os.makedirs(T, exist_ok=True)
    # mimbre: tiras tejidas que se cruzan (arriba/abajo), cálido
    mimbre = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            celda = (x // 4 + y // 4) % 2
            dentro = (y % 4) if celda == 0 else (x % 4)
            v = rnd.randint(-8, 8) + (14 if dentro in (1, 2) else -18)
            base = (178, 122, 66) if celda == 0 else (160, 106, 54)
            mimbre.putpixel((x, y), tuple(max(0, min(255, c + v)) for c in base) + (255,))
    mimbre.save(os.path.join(T, "nido_mimbre.png"))
    # orilla: un rollo de tela crema con costura dorada
    orilla = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            v = rnd.randint(-5, 5) - (16 if y in (0, 15) else 0)
            c = (238 + v, 226 + v, 200 + v)
            if y in (7, 8) and x % 3 != 2:
                c = (232, 186, 74)
            orilla.putpixel((x, y), tuple(max(0, min(255, k)) for k in c) + (255,))
    orilla.save(os.path.join(T, "nido_orilla.png"))
    # cojín: terciopelo azul-morado con estrellitas doradas y un poco de brillo
    cojin = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            v = rnd.randint(-6, 6) + int(10 * math.sin((x + y) * 0.6))
            cojin.putpixel((x, y), (max(0, 84 + v), max(0, 70 + v), min(255, 150 + v), 255))
    for x, y in ((3, 3), (11, 2), (7, 8), (13, 11), (2, 12), (9, 14)):
        cojin.putpixel((x, y), (255, 236, 150, 255))
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            if 0 <= x + dx < 16 and 0 <= y + dy < 16:
                cojin.putpixel((x + dx, y + dy), (214, 176, 90, 255))
    cojin.save(os.path.join(T, "nido_cojin.png"))
    # almohada: crema suave con orilla
    almohada = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            v = rnd.randint(-4, 4) - (20 if x in (0, 15) or y in (0, 15) else 0)
            almohada.putpixel((x, y), (max(0, 246 + v), max(0, 238 + v), max(0, 246 + v), 255))
    almohada.save(os.path.join(T, "nido_almohada.png"))
    # gemas: una casilla de 4x4 por elemento (fuego, agua, tierra, aire, luz, sombra), con su brillo
    gemas = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    colores = [(255, 120, 40), (60, 160, 255), (110, 200, 80), (225, 245, 255), (255, 226, 90), (150, 80, 220)]
    for i, (r, g, b) in enumerate(colores):
        x0, y0 = (i % 4) * 4, (i // 4) * 4
        for y in range(4):
            for x in range(4):
                k = 1.25 if (x, y) in ((1, 1), (1, 0), (0, 1)) else (0.75 if x == 3 or y == 3 else 1.0)
                gemas.putpixel((x0 + x, y0 + y), (min(255, int(r * k + (40 if k > 1 else 0))), min(255, int(g * k + (40 if k > 1 else 0))),
                                                  min(255, int(b * k + (40 if k > 1 else 0))), 255))
    gemas.save(os.path.join(T, "nido_gemas.png"))

    def caja(desde, hasta, tex, giro=None, uv=None):
        # cada cara con su uv dentro del dibujo (0..16): el nido se sale del bloque y, sin esto, la textura se tomaría de afuera
        sx, sy, sz = (hasta[i] - desde[i] for i in range(3))
        medidas = {"north": (sx, sy), "south": (sx, sy), "east": (sz, sy), "west": (sz, sy), "up": (sx, sz), "down": (sx, sz)}
        caras = {}
        for c in ("north", "south", "east", "west", "up", "down"):
            du, dv = medidas[c]
            caras[c] = {"texture": tex, "uv": uv or [0, 0, round(min(16, du), 3), round(min(16, dv), 3)]}
        e = {"from": [round(v, 3) for v in desde], "to": [round(v, 3) for v in hasta], "faces": caras}
        if giro:
            e["rotation"] = giro
        return e

    els = []
    C = 8.0
    # la orilla: un octágono de 8 tramos de mimbre (radio de 15 a 21), con su rollo de tela encima
    for i in range(8):
        a = i * math.pi / 4
        cx, cz = C + 18 * math.cos(a), C + 18 * math.sin(a)
        largo = 17.6
        if i % 2 == 0:  # tramos derechos (este, sur, oeste, norte)
            if i in (0, 4):
                els.append(caja([cx - 3, 0, cz - largo / 2], [cx + 3, 8, cz + largo / 2], "#mimbre"))
                els.append(caja([cx - 2, 8, cz - largo / 2], [cx + 2, 10, cz + largo / 2], "#orilla"))
            else:
                els.append(caja([cx - largo / 2, 0, cz - 3], [cx + largo / 2, 8, cz + 3], "#mimbre"))
                els.append(caja([cx - largo / 2, 8, cz - 2], [cx + largo / 2, 10, cz + 2], "#orilla"))
        else:  # tramos en diagonal: una caja a lo largo de x girada 45 grados (+45 la deja hacia (1,-1), -45 hacia (1,1))
            ang = 45 if (math.cos(a) > 0) == (math.sin(a) > 0) else -45
            g = {"angle": ang, "axis": "y", "origin": [round(cx, 3), 4, round(cz, 3)]}
            els.append(caja([cx - largo / 2, 0, cz - 3], [cx + largo / 2, 8, cz + 3], "#mimbre", g))
            els.append(caja([cx - largo / 2, 8, cz - 2], [cx + largo / 2, 10, cz + 2], "#orilla", dict(g, origin=[round(cx, 3), 9, round(cz, 3)])))
    # el cojín: un cuadrado y otro girado 45 grados (juntos llenan el redondo hasta la orilla)
    els.append(caja([C - 11, 0, C - 11], [C + 11, 4, C + 11], "#cojin"))
    els.append(caja([C - 14, 0.01, C - 14], [C + 14, 3.99, C + 14], "#cojin", {"angle": 45, "axis": "y", "origin": [C, 2, C]}))
    # en medio, una hondonada más clarita para acurrucarse (un poco más alta, como un colchón)
    els.append(caja([C - 6, 4, C - 6], [C + 6, 5, C + 6], "#cojin"))
    # dos almohaditas al fondo (norte)
    els.append(caja([C - 9, 4, C - 13], [C - 1.5, 7, C - 8], "#almohada", {"angle": 22.5, "axis": "y", "origin": [C - 5, 5, C - 10]}))
    els.append(caja([C + 1.5, 4, C - 13], [C + 9, 7, C - 8], "#almohada", {"angle": -22.5, "axis": "y", "origin": [C + 5, 5, C - 10]}))
    # una gema de cada elemento sobre la orilla (cada una, dos cubos: uno derecho y otro girado; se ven talladas)
    for i in range(6):
        a = -math.pi / 2 + (i + 0.5) * math.pi * 2 / 6
        gx, gz = C + 18 * math.cos(a), C + 18 * math.sin(a)
        uv = [(i % 4) * 4, (i // 4) * 4, (i % 4) * 4 + 4, (i // 4) * 4 + 4]
        els.append(caja([gx - 1.5, 10, gz - 1.5], [gx + 1.5, 14, gz + 1.5], "#gemas", None, uv))
        els.append(caja([gx - 1.5, 10.5, gz - 1.5], [gx + 1.5, 13.5, gz + 1.5], "#gemas", {"angle": 45, "axis": "y", "origin": [round(gx, 3), 12, round(gz, 3)]}, uv))
    for e in els:
        for k in ("from", "to"):
            assert all(-16 <= v <= 32 for v in e[k]), e
    tex = {"mimbre": "spiritlings:block/nido_mimbre", "orilla": "spiritlings:block/nido_orilla", "cojin": "spiritlings:block/nido_cojin",
           "almohada": "spiritlings:block/nido_almohada", "gemas": "spiritlings:block/nido_gemas", "particle": "spiritlings:block/nido_mimbre"}
    M = os.path.join(A, "models", "block")
    with open(os.path.join(M, "nido.json"), "w") as f:
        json.dump({"parent": "minecraft:block/block", "ambientocclusion": False, "textures": tex, "elements": els}, f, indent=1)
    # las otras 8 partes: nada que dibujar (solo sus partículas)
    with open(os.path.join(M, "nido_parte.json"), "w") as f:
        json.dump({"textures": {"particle": "spiritlings:block/nido_mimbre"}, "elements": []}, f, indent=1)
    # el objeto: el mismo nido, chiquito
    with open(os.path.join(A, "models", "item", "nido.json"), "w") as f:
        json.dump({"parent": "spiritlings:block/nido", "display": {
            "gui": {"rotation": [30, 225, 0], "translation": [0, 1.5, 0], "scale": [0.3, 0.3, 0.3]},
            "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.15, 0.15, 0.15]},
            "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.3, 0.3, 0.3]},
            "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.15, 0.15, 0.15]},
            "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 2, 0], "scale": [0.2, 0.2, 0.2]},
            "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 2, 0], "scale": [0.2, 0.2, 0.2]}}}, f, indent=1)
    with open(os.path.join(A, "blockstates", "nido.json"), "w") as f:
        json.dump({"variants": {f"parte={i}": {"model": "spiritlings:block/" + ("nido" if i == 4 else "nido_parte")} for i in range(9)}}, f, indent=1)
    D = os.path.join(A, "..", "..", "data")
    # solo la parte del centro suelta el nido (romper cualquier otra rompe el centro)
    with open(os.path.join(D, "spiritlings", "loot_tables", "blocks", "nido.json"), "w") as f:
        json.dump({"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": "spiritlings:nido"}],
                                                          "conditions": [{"condition": "minecraft:survives_explosion"},
                                                                         {"condition": "minecraft:block_state_property", "block": "spiritlings:nido",
                                                                          "properties": {"parte": "4"}}]}]}, f, indent=1)
    os.makedirs(os.path.join(D, "minecraft", "tags", "blocks", "mineable"), exist_ok=True)
    with open(os.path.join(D, "minecraft", "tags", "blocks", "mineable", "axe.json"), "w") as f:
        json.dump({"replace": False, "values": ["spiritlings:nido"]}, f, indent=1)
    with open(os.path.join(D, "spiritlings", "recipes", "montura.json"), "w") as f:
        json.dump({"type": "minecraft:crafting_shaped", "category": "misc", "pattern": [" G ", "LLL", "S S"],
                   "key": {"G": {"item": "minecraft:gold_ingot"}, "L": {"item": "minecraft:leather"}, "S": {"item": "minecraft:string"}},
                   "result": {"item": "spiritlings:montura", "count": 1}}, f, indent=1)


def cama():
    """La cama de espíritu: una camita redonda de mimbre (como un nido chiquito) con su cojín y una almohadita. El cojín es crema
    mientras nadie la tiene y toma el color del elemento de su dueño (cama_1..cama_6). Texturas, modelos, estados, botín y receta."""
    import math
    import random
    T = os.path.join(A, "textures", "block")
    colores = {0: ((236, 226, 206), (214, 196, 160)), 1: ((236, 110, 50), (255, 214, 120)), 2: ((60, 140, 230), (200, 236, 255)),
               3: ((90, 170, 70), (220, 255, 170)), 4: ((180, 196, 236), (255, 255, 255)), 5: ((236, 190, 60), (255, 248, 200)),
               6: ((110, 70, 190), (226, 206, 255))}
    for k, (base, claro) in colores.items():
        rnd = random.Random(20 + k)
        img = Image.new("RGBA", (16, 16))
        for y in range(16):
            for x in range(16):
                v = rnd.randint(-6, 6) + int(8 * math.sin((x + y) * 0.7))
                c = tuple(max(0, min(255, b + v)) for b in base)
                if x in (0, 15) or y in (0, 15):
                    c = tuple(int(b * 0.8) for b in c)
                img.putpixel((x, y), c + (255,))
        for x, y in ((4, 4), (11, 5), (7, 10), (12, 12), (3, 12)):
            img.putpixel((x, y), claro + (255,))
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                img.putpixel((x + dx, y + dy), tuple((a + b) // 2 for a, b in zip(claro, base)) + (255,))
        img.save(os.path.join(T, f"cama_cojin_{k}.png"))

    def caja(desde, hasta, tex, giro=None):
        sx, sy, sz = (hasta[i] - desde[i] for i in range(3))
        medidas = {"north": (sx, sy), "south": (sx, sy), "east": (sz, sy), "west": (sz, sy), "up": (sx, sz), "down": (sx, sz)}
        caras = {c: {"texture": tex, "uv": [0, 0, round(min(16, medidas[c][0]), 3), round(min(16, medidas[c][1]), 3)]} for c in medidas}
        e = {"from": [round(v, 3) for v in desde], "to": [round(v, 3) for v in hasta], "faces": caras}
        if giro:
            e["rotation"] = giro
        return e

    C = 8.0

    def elementos(s, hf):
        """La cama con su tamaño: s la hace más ancha (1 chica, 1.6 mediana, 2.7 grande para un adulto) y hf más alta. El modelo de un
        bloque puede salirse hasta un bloque a cada lado (de -16 a 32): la grande se ve de casi 3x3 aunque el bloque sea uno solo."""
        els = []
        R, largo, g1, g2, alto = 6.2 * s, 6.3 * s, 1.1 * (1 + 0.45 * (s - 1)), 0.8 * (1 + 0.45 * (s - 1)), 5 * hf
        for i in range(8):
            a = i * math.pi / 4
            cx, cz = C + R * math.cos(a), C + R * math.sin(a)
            g = None
            if i % 2 == 0:
                if i in (0, 4):
                    d, h = [cx - g1, 0, cz - largo / 2], [cx + g1, alto, cz + largo / 2]
                    d2, h2 = [cx - g2, alto, cz - largo / 2], [cx + g2, alto + hf, cz + largo / 2]
                else:
                    d, h = [cx - largo / 2, 0, cz - g1], [cx + largo / 2, alto, cz + g1]
                    d2, h2 = [cx - largo / 2, alto, cz - g2], [cx + largo / 2, alto + hf, cz + g2]
            else:
                ang = 45 if (math.cos(a) > 0) == (math.sin(a) > 0) else -45
                g = {"angle": ang, "axis": "y", "origin": [round(cx, 3), 3, round(cz, 3)]}
                d, h = [cx - largo / 2, 0, cz - g1], [cx + largo / 2, alto, cz + g1]
                d2, h2 = [cx - largo / 2, alto, cz - g2], [cx + largo / 2, alto + hf, cz + g2]
            els.append(caja(d, h, "#mimbre", g))
            els.append(caja(d2, h2, "#orilla", g))
        els.append(caja([C - 4.5 * s, 0, C - 4.5 * s], [C + 4.5 * s, 3.5 * hf, C + 4.5 * s], "#cojin"))
        els.append(caja([C - 4.3 * s, 0.01, C - 4.3 * s], [C + 4.3 * s, 3.5 * hf - 0.01, C + 5.0 * s], "#cojin", {"angle": 45, "axis": "y", "origin": [C, 2, C]}))
        els.append(caja([C - 3 * s, 3.5 * hf, C - 5.2 * s], [C + 3 * s, 5.2 * hf, C - 2.6 * s], "#almohada"))
        for e in els:
            for k in ("from", "to"):
                assert all(-16 <= v <= 32 for v in e[k]), e
        return els

    TALLAS = {0: (1.0, 1.0), 1: (1.6, 1.2), 2: (2.7, 1.45)}
    M = os.path.join(A, "models", "block")
    for t, (s, hf) in TALLAS.items():
        els = elementos(s, hf)
        for k in range(7):
            tex = {"mimbre": "spiritlings:block/nido_mimbre", "orilla": "spiritlings:block/nido_orilla", "cojin": f"spiritlings:block/cama_cojin_{k}",
                   "almohada": "spiritlings:block/nido_almohada", "particle": "spiritlings:block/nido_mimbre"}
            with open(os.path.join(M, f"cama_{k}" + (f"_{t}" if t else "") + ".json"), "w") as f:
                json.dump({"parent": "minecraft:block/block", "textures": tex, "elements": els}, f, indent=1)
    with open(os.path.join(A, "models", "item", "cama.json"), "w") as f:
        json.dump({"parent": "spiritlings:block/cama_0"}, f, indent=1)
    with open(os.path.join(A, "blockstates", "cama.json"), "w") as f:
        json.dump({"variants": {f"elemento={k},talla={t}": {"model": f"spiritlings:block/cama_{k}" + (f"_{t}" if t else "")}
                                for k in range(7) for t in range(3)}}, f, indent=1)
    D = os.path.join(A, "..", "..", "data")
    with open(os.path.join(D, "spiritlings", "loot_tables", "blocks", "cama.json"), "w") as f:
        json.dump({"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": "spiritlings:cama"}],
                                                          "conditions": [{"condition": "minecraft:survives_explosion"}]}]}, f, indent=1)
    with open(os.path.join(D, "minecraft", "tags", "blocks", "mineable", "axe.json"), "w") as f:
        json.dump({"replace": False, "values": ["spiritlings:nido", "spiritlings:cama"]}, f, indent=1)
    with open(os.path.join(D, "spiritlings", "recipes", "cama.json"), "w") as f:
        json.dump({"type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["AWA", "SSS"],
                   "key": {"A": {"item": "minecraft:amethyst_shard"}, "W": {"tag": "minecraft:wool"}, "S": {"tag": "minecraft:wooden_slabs"}},
                   "result": {"item": "spiritlings:cama", "count": 1}}, f, indent=1)
    # el nido grande ya no se hace (cada uno tiene su cama)
    vieja = os.path.join(D, "spiritlings", "recipes", "nido.json")
    if os.path.exists(vieja):
        os.remove(vieja)


def main():
    pintar("semilla", SEMILLA, PALETA_SEMILLA)
    pintar("golosina", GOLOSINA, PALETA_GOLOSINA)
    pintar("montura", MONTURA, PALETA_MONTURA)
    pintar("flauta", FLAUTA, PALETA_FLAUTA)
    D = os.path.join(A, "..", "..", "data")
    with open(os.path.join(D, "spiritlings", "recipes", "flauta.json"), "w") as f:
        json.dump({"type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["  A", " B ", "B  "],
                   "key": {"A": {"item": "minecraft:amethyst_shard"}, "B": {"item": "minecraft:bamboo"}},
                   "result": {"item": "spiritlings:flauta", "count": 1}}, f, indent=1)
    farol()
    nido()
    cama()
    print("objetos listos")


if __name__ == "__main__":
    main()
