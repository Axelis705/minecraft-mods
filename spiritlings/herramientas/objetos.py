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
            v = 92 + rnd.randint(-8, 8) - (10 if (x in (0, 15) or y in (0, 15)) else 0)
            piedra.putpixel((x, y), (v, v + 2, v + 12, 255))
    for x in range(16):  # filo dorado arriba y abajo
        piedra.putpixel((x, 1), (236, 196, 92, 255))
        piedra.putpixel((x, 14), (176, 132, 52, 255))
    cristal = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            d = abs(x - 7.5) + abs(y - 7.5)
            t = max(0.0, 1 - d / 11)
            r, g, b = (int(150 + 105 * t), int(190 + 65 * t), int(255))
            if (x + y) % 5 == 0:
                r, g, b = min(255, r + 30), min(255, g + 20), 255
            cristal.putpixel((x, y), (r, g, b, 255))
    for i in range(16):  # aristas más oscuras: se lee como cristal tallado
        for x, y in ((i, 0), (i, 15), (0, i), (15, i)):
            cristal.putpixel((x, y), (110, 140, 235, 255))
    os.makedirs(os.path.join(A, "textures", "block"), exist_ok=True)
    piedra.save(os.path.join(A, "textures", "block", "farol_base.png"))
    cristal.save(os.path.join(A, "textures", "block", "farol_cristal.png"))

    def caja(desde, hasta, tex, sombra=True, giro=None):
        e = {"from": desde, "to": hasta, "faces": {c: {"texture": tex} for c in ("north", "south", "east", "west", "up", "down")}}
        if not sombra:
            e["shade"] = False
        if giro:
            e["rotation"] = giro
        return e

    modelo = {
        "parent": "minecraft:block/block",
        "textures": {"base": "spiritlings:block/farol_base", "cristal": "spiritlings:block/farol_cristal", "particle": "spiritlings:block/farol_cristal"},
        "elements": [
            caja([3, 0, 3], [13, 2, 13], "#base"),
            caja([5, 2, 5], [11, 4, 11], "#base"),
            caja([7, 4, 7], [9, 6, 9], "#base"),
            caja([5.5, 6, 5.5], [10.5, 12, 10.5], "#cristal", False, {"angle": 45, "axis": "y", "origin": [8, 8, 8]}),
            caja([6.5, 5, 6.5], [9.5, 13.5, 9.5], "#cristal", False),
            caja([7, 13.5, 7], [9, 15, 9], "#base"),
        ],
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
        json.dump({"replace": False, "values": ["spiritlings:farol"]}, f, indent=1)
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
