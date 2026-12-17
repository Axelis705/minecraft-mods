#!/usr/bin/env python3
"""Los logros de Spiritlings (pestaña propia). Todos se dan por código (`Espiritus.logro`), por eso su condición es "imposible".

    python3 spiritlings/herramientas/logros.py     (los textos están en textos.py)

El icono lleva "item" (1.20.1) e "id" (1.20.5 en adelante): cada versión lee la suya y no le estorba la otra.
"""
import json
import os

D = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "data", "spiritlings", "advancements", "spiritlings")

# id: (padre, icono, marco, escondido)
LOGROS = {
    "amigo": (None, "spiritlings:semilla", "task", False),
    "maceta": ("amigo", "spiritlings:maceta", "task", False),
    "golosina": ("amigo", "spiritlings:golosina", "task", False),
    "regalo": ("amigo", "minecraft:poppy", "task", False),
    "cabeza": ("amigo", "minecraft:leather_helmet", "task", False),
    "hogar": ("amigo", "spiritlings:cama", "task", False),
    "evolucion": ("golosina", "minecraft:nether_star", "goal", False),
    "maximo": ("evolucion", "minecraft:dragon_breath", "challenge", False),
    "jinete": ("montura", "minecraft:elytra", "goal", False),
    "montura": ("maximo", "spiritlings:montura", "task", False),
    "cinco": ("amigo", "minecraft:amethyst_cluster", "challenge", False),
    "flauta": ("amigo", "spiritlings:flauta", "task", False),
    "pelea": ("flauta", "minecraft:iron_sword", "task", False),
    "habilidad": ("evolucion", "minecraft:blaze_powder", "goal", False),
    "secreto": ("cinco", "minecraft:crying_obsidian", "challenge", True),
}


def main():
    os.makedirs(D, exist_ok=True)
    for nombre, (padre, icono, marco, escondido) in LOGROS.items():
        a = {
            "display": {
                "icon": {"item": icono, "id": icono},
                "title": {"translate": f"advancements.spiritlings.{nombre}.title"},
                "description": {"translate": f"advancements.spiritlings.{nombre}.description"},
                "frame": marco,
                "show_toast": True,
                "announce_to_chat": marco != "task",
                "hidden": escondido,
            },
            "criteria": {"hecho": {"trigger": "minecraft:impossible"}},
        }
        if padre is None:
            a["display"]["background"] = "minecraft:textures/block/amethyst_block.png"
        else:
            a["parent"] = f"spiritlings:spiritlings/{padre}"
        with open(os.path.join(D, nombre + ".json"), "w") as f:
            json.dump(a, f, indent=1)
    print("logros:", len(LOGROS))


if __name__ == "__main__":
    main()
