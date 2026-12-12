#!/usr/bin/env python3
"""La maceta de espíritu: sus texturas, los modelos de lo que crece en ella y su archivo de estados.

    python3 spiritlings/herramientas/maceta.py

En la maceta se planta la semilla y se cultiva al espiritín: brote (etapa 1), capullo chico (2), capullo grande (3) y listo para
nacer (4, abre los ojos). El color sale de su elemento (0 = todavía no se sabe). Cuando tiene sed, encima le sale un globito con el
dibujo de lo que pide. Todo va en el estado del bloque (etapa, elemento, sed, hacia dónde mira): no hay nada más que guardar.
"""
import json
import os
import random

from PIL import Image

from espiritines import PALETAS, mix

A = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "spiritlings")
D = os.path.join(A, "..", "..", "data")
# el 0 es "todavía no se sabe" (recién plantada)
IDS = ["nada", "fuego", "agua", "tierra", "aire", "luz", "sombra"]
PALIDO = ((226, 232, 210), (246, 248, 236), (150, 160, 130), (190, 214, 160), (255, 255, 255))
# lo que se dibuja en el globito cuando tiene sed: un dibujito propio por elemento (una gota de lava, una gota de agua, una hoja,
# un copo, un destello, un orbe) y un «¿?» cuando todavía no se sabe qué será
ICONOS = {
    "fuego": ("......a.......", ".....aa.......", ".....aba......", "....abba......", "....abbba.....", "...abbcba.....", "...abccba.....",
              "..abccccba....", "..abcddcba....", "..abcddcba....", "...abccba.....", "....aaaa......"),
    "agua": ("......a.......", "......a.......", ".....aba......", ".....aba......", "....abbba.....", "....abcba.....", "...abbccba....",
             "...abcccba....", "...abcdcba....", "...abccdba....", "....abbba.....", ".....aaa......"),
    "tierra": ("..........aa..", "........aabca.", "......aabbcca.", ".....abbbccba.", "....abbbccbba.", "...abbdccbba..", "...abdccbbba..",
               "..abdcbbbba...", "..adcbbbaa....", ".adabbaa......", ".da.aa........", "d............."),
    "aire": ("......a.......", "...a..a..a....", "....a.a.a.....", ".....aba......", ".aaaabdbaaaa..", ".....aba......", "....a.a.a.....",
             "...a..a..a....", "......a.......", "..............", "..............", ".............."),
    "luz": ("......a.......", "......a.......", ".....aba......", ".....aba......", "..aaabdbaaa...", "...abbdbba....", "....abdba.....",
            "...abbdbba....", "..aaabdbaaa...", ".....aba......", "......a.......", "......a......."),
    "sombra": ("....aaaaa.....", "...abbbbba....", "..abbcccbba...", ".abbcddccbba..", ".abcdbbdccba..", ".abcdbbdccba..", ".abccddccbba..",
               "..abbcccbba...", "...abbbbba....", "....aaaaa.....", "..............", ".............."),
    "nada": ("....aaaa......", "...abbbba.....", "..abba.abba...", "..aba...aba...", "........aba...", ".......abba...", "......abba....",
             ".....abba.....", ".....aba......", "..............", ".....aba......", ".....aba......"),
}
COLORES = {
    "fuego": {"a": (150, 40, 20), "b": (240, 90, 30), "c": (255, 170, 50), "d": (255, 240, 150)},
    "agua": {"a": (30, 78, 160), "b": (66, 150, 236), "c": (130, 210, 255), "d": (235, 250, 255)},
    "tierra": {"a": (52, 104, 48), "b": (104, 180, 80), "c": (160, 224, 120), "d": (120, 86, 44)},
    "aire": {"a": (120, 170, 230), "b": (190, 225, 255), "d": (255, 255, 255)},
    "luz": {"a": (220, 150, 30), "b": (255, 214, 86), "d": (255, 255, 220)},
    "sombra": {"a": (44, 26, 84), "b": (92, 62, 150), "c": (160, 107, 255), "d": (226, 208, 255)},
    "nada": {"a": (80, 64, 150), "b": (150, 130, 235)},
}
PIDE = {e: f"spiritlings:block/pide_{e}" for e in ("nada", "fuego", "agua", "tierra", "aire", "luz", "sombra")}
HOJA, HOJA_CLARA, TALLO = (92, 160, 72), (150, 214, 110), (120, 86, 44)


def texturas():
    rnd = random.Random(21)
    os.makedirs(os.path.join(A, "textures", "block"), exist_ok=True)
    # barro con un filo de amatista
    barro = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            v = rnd.randint(-7, 7) - (14 if y in (4, 15) else 0) + (10 if y == 5 else 0)
            c = (176 + v, 100 + v, 70 + v)
            if y in (1, 2):
                c = (150 + v, 110 + v, 226 + v // 2) if (x + y) % 4 else (214, 190, 255)  # gemas del filo
            elif y in (0, 3):
                c = (112 + v, 60 + v, 44 + v)
            barro.putpixel((x, y), tuple(max(0, min(255, k)) for k in c) + (255,))
    barro.save(os.path.join(A, "textures", "block", "maceta_barro.png"))
    tierra = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            v = rnd.randint(-9, 9)
            c = (74 + v, 52 + v, 36 + v)
            if rnd.random() < 0.06:
                c = (150, 110, 226)  # pedacitos de amatista
            tierra.putpixel((x, y), c + (255,))
    tierra.save(os.path.join(A, "textures", "block", "maceta_tierra.png"))
    # el globito y el "¿?"
    globo = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(1, 13):
        for x in range(1, 15):
            esquina = (x in (1, 14)) and (y in (1, 12))
            if esquina:
                continue
            borde = x in (1, 14) or y in (1, 12) or ((x in (2, 13)) and (y in (2, 11)))
            globo.putpixel((x, y), (60, 50, 80, 255) if borde else (252, 250, 255, 255))
    for x, y in ((7, 13), (8, 13), (7, 14)):
        globo.putpixel((x, y), (60, 50, 80, 255))
    globo.save(os.path.join(A, "textures", "block", "burbuja.png"))
    for e, filas in ICONOS.items():
        ic = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        for y, fila in enumerate(filas):
            for x, ch in enumerate(fila):
                if ch != ".":
                    ic.putpixel((x + 1, y + 2), COLORES[e][ch] + (255,))
        ic.save(os.path.join(A, "textures", "block", f"pide_{e}.png"))
    # el capullo de cada elemento: piel (0,0), cara dormida (8,0), cara despierta (0,8), cresta (8,8), brillo (12,8), hoja (8,12)
    for i, e in enumerate(IDS):
        cuerpo, panza, oscuro, acento, brillo = PALIDO if e == "nada" else PALETAS[e]
        img = Image.new("RGBA", (16, 16))
        r2 = random.Random(40 + i)

        def piel(x, y):
            base = cuerpo
            if y >= 6:
                base = mix(cuerpo, oscuro, 0.2)
            if (x * 5 + y * 3 + i) % 7 == 0:
                base = mix(base, oscuro, 0.3)
            v = r2.randint(-5, 5)
            return tuple(max(0, min(255, k + v)) for k in base)

        for y in range(8):
            for x in range(8):
                img.putpixel((x, y), piel(x, y) + (255,))
                # cara dormida: ojitos cerrados, cachetes y panza clara
                c = piel(x, y)
                if y >= 5 and 1 <= x <= 6:
                    c = panza
                if y == 3 and x in (1, 2, 5, 6):
                    c = (30, 26, 44)
                if y == 4 and x in (0, 7):
                    c = mix(cuerpo, (255, 120, 150), 0.6)
                img.putpixel((8 + x, y), c + (255,))
                # cara despierta: ojotes con brillo
                c = piel(x, y)
                if y >= 5 and 1 <= x <= 6:
                    c = panza
                if y in (2, 3, 4) and x in (1, 2, 5, 6):
                    c = (26, 22, 40)
                if (x, y) in ((1, 2), (5, 2)):
                    c = (255, 255, 255)
                if y == 5 and x in (3, 4):
                    c = oscuro
                if y == 4 and x in (0, 7):
                    c = mix(cuerpo, (255, 120, 150), 0.6)
                img.putpixel((x, 8 + y), c + (255,))
        for y in range(4):
            for x in range(4):
                img.putpixel((8 + x, 8 + y), mix(acento, brillo, y / 6) + (255,))
                img.putpixel((12 + x, 8 + y), brillo + (255,))
        for y in range(4):
            for x in range(8):
                img.putpixel((8 + x, 12 + y), (HOJA_CLARA if (x + y) % 3 == 0 else HOJA) + (255,))
        img.save(os.path.join(A, "textures", "block", f"capullo_{e}.png"))


def caja(desde, hasta, tex, uv=None, caras=None, sombra=True):
    """Una caja del modelo. uv: (x, y, ancho, alto) del pedazo de textura para todas las caras, o {cara: (x, y, ancho, alto)}."""
    f = {}
    for c in caras or ("north", "south", "east", "west", "up", "down"):
        u = uv.get(c, uv.get("*")) if isinstance(uv, dict) else uv
        cara = {"texture": tex if not isinstance(tex, dict) else tex.get(c, tex["*"])}
        if u:
            cara["uv"] = [u[0], u[1], u[0] + u[2], u[1] + u[3]]
        f[c] = cara
    e = {"from": desde, "to": hasta, "faces": f}
    if not sombra:
        e["shade"] = False
    return e


PIEL, DORMIDA, DESPIERTA, CRESTA, BRILLO, HOJAS = (0, 0, 8, 8), (8, 0, 8, 8), (0, 8, 8, 8), (8, 8, 4, 4), (12, 8, 4, 4), (8, 12, 8, 4)


def hojitas(y=8.0):
    """Cuatro hojitas alrededor del pie del capullo."""
    return [caja([3.8, y, 7], [5.6, y + 0.6, 9], "#c", HOJAS), caja([10.4, y, 7], [12.2, y + 0.6, 9], "#c", HOJAS),
            caja([7, y, 3.8], [9, y + 0.6, 5.6], "#c", HOJAS), caja([7, y, 10.4], [9, y + 0.6, 12.2], "#c", HOJAS)]


def huevo(desde, hasta, cara):
    return caja(desde, hasta, "#c", {"*": PIEL, "north": cara})


def modelos():
    os.makedirs(os.path.join(A, "models", "block"), exist_ok=True)

    def guardar(nombre, texturas_, elementos):
        with open(os.path.join(A, "models", "block", nombre + ".json"), "w") as f:
            json.dump({"parent": "minecraft:block/block", "textures": texturas_, "elements": elementos}, f, indent=1)

    b, t = "spiritlings:block/maceta_barro", "spiritlings:block/maceta_tierra"
    guardar("maceta", {"b": b, "t": t, "particle": b}, [
        caja([4.5, 0, 4.5], [11.5, 1, 11.5], "#b", (0, 14, 16, 2)),
        caja([4, 1, 4], [12, 6, 12], "#b", (0, 5, 16, 10)),
        caja([3, 6, 3], [13, 8, 13], "#b", {"*": (0, 0, 16, 4), "up": (0, 6, 16, 8), "down": (0, 6, 16, 8)}),
        caja([4, 7.6, 4], [12, 8.05, 12], "#t", caras=("up",)),
    ])
    for e in IDS:
        tx = {"c": f"spiritlings:block/capullo_{e}", "particle": f"spiritlings:block/capullo_{e}"}
        # etapa 1: un brotecito (y, ya regado, un botón de su color)
        brote = [caja([7.5, 8, 7.5], [8.5, 10.5, 8.5], "#c", HOJAS),
                 caja([5.2, 10.5, 7.2], [8, 11, 8.8], "#c", HOJAS), caja([8, 10.5, 7.2], [10.8, 11, 8.8], "#c", HOJAS)]
        if e != "nada":
            brote.append(caja([7, 11, 7], [9, 13, 9], "#c", PIEL))
            brote.append(caja([7.5, 13, 7.5], [8.5, 13.7, 8.5], "#c", CRESTA))
        guardar(f"maceta_1_{e}", tx, brote)
        # etapa 2: capullo chico, dormido
        guardar(f"maceta_2_{e}", tx, hojitas() + [huevo([5.5, 8, 5.5], [10.5, 13.5, 10.5], DORMIDA),
                                                 caja([7.25, 13.5, 7.25], [8.75, 14.5, 8.75], "#c", CRESTA)])
        # etapa 3: capullo grande, dormido
        grande = hojitas() + [huevo([4.5, 8, 4.5], [11.5, 15, 11.5], DORMIDA), caja([7, 15, 7], [9, 16.2, 9], "#c", CRESTA)]
        guardar(f"maceta_3_{e}", tx, grande)
        # etapa 4: listo, despierto y con la cresta crecida
        listo = hojitas() + [huevo([4.5, 8, 4.5], [11.5, 15, 11.5], DESPIERTA), caja([7, 15, 7], [9, 16.2, 9], "#c", CRESTA),
                             caja([7.4, 16.2, 7.4], [8.6, 17.6, 8.6], "#c", BRILLO, sombra=False),
                             caja([3.6, 10.5, 7.2], [4.5, 12.5, 8.8], "#c", PIEL), caja([11.5, 10.5, 7.2], [12.4, 12.5, 8.8], "#c", PIEL)]
        guardar(f"maceta_4_{e}", tx, listo)
        # el globito con lo que pide (en cruz, para que se vea desde los cuatro lados)
        gl = {"g": "spiritlings:block/burbuja", "i": PIDE[e], "particle": "spiritlings:block/burbuja"}
        guardar(f"maceta_pide_{e}", gl, [
            caja([2.5, 18, 7.95], [13.5, 29, 8.05], "#g", caras=("north", "south"), sombra=False),
            caja([4.5, 21, 7.8], [11.5, 28, 8.2], "#i", caras=("north", "south"), sombra=False),
            caja([7.95, 18, 2.5], [8.05, 29, 13.5], "#g", caras=("east", "west"), sombra=False),
            caja([7.8, 21, 4.5], [8.2, 28, 11.5], "#i", caras=("east", "west"), sombra=False),
        ])
    os.makedirs(os.path.join(A, "models", "item"), exist_ok=True)
    with open(os.path.join(A, "models", "item", "maceta.json"), "w") as f:
        json.dump({"parent": "spiritlings:block/maceta"}, f, indent=1)


def estados():
    partes = [{"apply": {"model": "spiritlings:block/maceta"}}]
    giro = {"north": 0, "east": 90, "south": 180, "west": 270}
    for etapa in (1, 2, 3, 4):
        for i, e in enumerate(IDS):
            for cara, y in giro.items():
                m = {"model": f"spiritlings:block/maceta_{etapa}_{e}"}
                if y:
                    m["y"] = y
                partes.append({"when": {"etapa": str(etapa), "elemento": str(i), "facing": cara}, "apply": m})
    for i, e in enumerate(IDS):
        partes.append({"when": {"sed": "true", "elemento": str(i)}, "apply": {"model": f"spiritlings:block/maceta_pide_{e}"}})
    os.makedirs(os.path.join(A, "blockstates"), exist_ok=True)
    with open(os.path.join(A, "blockstates", "maceta.json"), "w") as f:
        json.dump({"multipart": partes}, f, indent=1)


def datos():
    os.makedirs(os.path.join(D, "spiritlings", "loot_tables", "blocks"), exist_ok=True)
    with open(os.path.join(D, "spiritlings", "loot_tables", "blocks", "maceta.json"), "w") as f:
        json.dump({"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": "spiritlings:maceta"}],
                                                          "conditions": [{"condition": "minecraft:survives_explosion"}]}]}, f, indent=1)
    with open(os.path.join(D, "minecraft", "tags", "blocks", "mineable", "pickaxe.json"), "w") as f:
        json.dump({"replace": False, "values": ["spiritlings:farol", "spiritlings:maceta"]}, f, indent=1)
    with open(os.path.join(D, "spiritlings", "recipes", "maceta.json"), "w") as f:
        json.dump({"type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["A A", " M ", " L "],
                   "key": {"A": {"item": "minecraft:amethyst_shard"}, "M": {"item": "minecraft:flower_pot"}, "L": {"item": "minecraft:brick"}},
                   "result": {"item": "spiritlings:maceta", "count": 1}}, f, indent=1)


def main():
    texturas()
    modelos()
    estados()
    datos()
    print("maceta lista:", 1 + len(IDS) * 5, "modelos")


if __name__ == "__main__":
    main()
