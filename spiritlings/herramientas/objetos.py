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


def main():
    pintar("semilla", SEMILLA, PALETA_SEMILLA)
    pintar("golosina", GOLOSINA, PALETA_GOLOSINA)
    farol()
    print("objetos listos")


if __name__ == "__main__":
    main()
