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


def main():
    pintar("semilla", SEMILLA, PALETA_SEMILLA)
    pintar("golosina", GOLOSINA, PALETA_GOLOSINA)
    print("objetos listos")


if __name__ == "__main__":
    main()
