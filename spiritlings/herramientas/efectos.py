#!/usr/bin/env python3
"""Los efectos de partículas de Spiritlings (efectos por capas del Core): el brillito que suelta cada espiritín, nacer, llamar,
guardar, subir de nivel, evolucionar y los cinco trucos.

    python3 spiritlings/herramientas/efectos.py
"""
import json
import os

A = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "spiritlings", "efectos")
# color fuerte, color claro, color oscuro
COLORES = {
    "fuego": ("#FF8A3D", "#FFE08A", "#C23A12"),
    "agua": ("#5FB4FF", "#D6F2FF", "#2A64C8"),
    "tierra": ("#7BD45A", "#E4FFB0", "#2F8A3A"),
    "aire": ("#C9D6FF", "#FFFFFF", "#8E9CD8"),
    "luz": ("#FFD94D", "#FFFBE0", "#E09A1E"),
    "sombra": ("#A06BFF", "#E2D0FF", "#4A2A8A"),
}


def guardar(nombre, capas, sonido=None, vol=1.0, tono=1.0):
    d = {}
    if sonido:
        d.update({"sonido": sonido, "volumen": vol, "tono": tono})
    d["capas"] = capas
    os.makedirs(A, exist_ok=True)
    with open(os.path.join(A, nombre + ".json"), "w") as f:
        json.dump(d, f, indent=1)


def sabor(e, cuantas, radio, vel, hacia="afuera", forma="esfera"):
    """La capa propia de cada elemento (llamas, gotas, hojas, nubecitas o estrellas)."""
    c, c2, c3 = COLORES[e]
    base = {"forma": forma, "radio": radio, "alto": 0.6, "cuantas": cuantas, "velocidad": vel, "hacia": hacia}
    if e == "fuego":
        return [dict(base, particula="fuego_luz", color=c2, color2="#FF3A00", tam=0.4, tam2=0.1, vida=18, gravedad=-0.006)]
    if e == "agua":
        return [dict(base, particula="salpicar", cuantas=cuantas * 2), dict(base, particula="chispa_luz", color=c2, color2=c, tam=0.09, vida=20, gravedad=0.03)]
    if e == "tierra":
        return [dict(base, particula="hoja"), dict(base, particula="feliz", cuantas=max(2, cuantas // 2))]
    if e == "aire":
        return [dict(base, particula="humo_suave", color="#FFFFFF", color2=c, tam=0.5, tam2=1.4, vida=26, brillo=0.9, cuantas=max(3, cuantas // 2))]
    if e == "sombra":
        return [dict(base, particula="portal", cuantas=cuantas * 2), dict(base, particula="humo_suave", color="#2A1A4A", color2="#0E0818", tam=0.5, tam2=1.5,
                                                                          vida=28, brillo=0.5, cuantas=max(3, cuantas // 2))]
    return [dict(base, particula="destello", color=c2, tam=0.4, vida=16)]


def main():
    for e, (c, c2, c3) in COLORES.items():
        # el brillito de siempre: una lucecita que sube y, a veces, lo suyo
        aura = [{"particula": "luz", "color": c, "color2": c2, "tam": 0.12, "tam2": 0.02, "vida": 18, "brillo": 0.9, "forma": "esfera", "radio": 0.22, "alto": 0.3,
                 "cuantas": 1, "velocidad": 0.012, "hacia": "arriba"}]
        if e == "fuego":
            aura.append({"particula": "fuego_luz", "color": c2, "color2": "#FF3A00", "tam": 0.16, "tam2": 0.04, "vida": 12, "gravedad": -0.004, "forma": "punto",
                         "cuantas": 1, "velocidad": 0.01, "hacia": "arriba"})
        elif e == "luz":
            aura.append({"particula": "destello", "color": c2, "tam": 0.16, "vida": 12, "forma": "esfera", "radio": 0.35, "cuantas": 1, "velocidad": 0, "hacia": "nada"})
        elif e == "sombra":
            aura.append({"particula": "portal", "forma": "esfera", "radio": 0.3, "cuantas": 1, "velocidad": 0.2, "hacia": "adentro"})
        elif e == "agua":
            aura.append({"particula": "chispa_luz", "color": c2, "color2": c, "tam": 0.05, "vida": 14, "gravedad": 0.03, "forma": "punto", "cuantas": 1,
                         "velocidad": 0.02, "hacia": "abajo"})
        guardar("aura_" + e, aura)

        # nacer: columna de luz, onda en el suelo, espiral que sube y lo propio del elemento
        guardar("nacer_" + e, [
            {"particula": "rayo", "color": c, "color2": c2, "tam": 1.0, "tam2": 3.4, "vida": 26, "brillo": 0.9, "forma": "punto", "cuantas": 1, "velocidad": 0},
            {"particula": "luz", "color": c2, "color2": c, "tam": 2.2, "tam2": 0.5, "vida": 12, "brillo": 1.1, "forma": "punto", "cuantas": 1, "velocidad": 0},
            {"particula": "onda_suelo", "color": c, "color2": c3, "tam": 0.2, "tam2": 2.4, "vida": 18, "brillo": 0.9, "forma": "punto", "cuantas": 1, "velocidad": 0},
            {"particula": "luz", "color": c, "color2": c2, "tam": 0.26, "tam2": 0.08, "vida": 22, "brillo": 0.9, "forma": "espiral", "radio": 0.7, "alto": 2.0,
             "vueltas": 2.5, "cuantas": 36, "duracion": 20, "velocidad": 0.01, "hacia": "arriba"},
            {"particula": "luz", "color": c2, "tam": 0.2, "tam2": 0.06, "vida": 22, "brillo": 0.8, "forma": "espiral", "radio": 0.7, "alto": 2.0,
             "vueltas": -2.5, "cuantas": 30, "duracion": 20, "velocidad": 0.01, "hacia": "arriba"},
            {"particula": "chispa_luz", "color": "#FFFFFF", "color2": c, "tam": 0.1, "vida": 22, "gravedad": 0.02, "forma": "esfera", "radio": 0.25, "cuantas": 22,
             "velocidad": 0.32, "hacia": "afuera", "retraso": 10},
            {"particula": "destello", "color": c2, "tam": 0.36, "vida": 14, "forma": "columna", "radio": 0.7, "alto": 1.6, "cuantas": 10, "duracion": 22,
             "velocidad": 0, "hacia": "nada"},
            {"particula": "onda_suelo", "color": "#FFFFFF", "color2": c, "tam": 0.3, "tam2": 5.0, "vida": 22, "brillo": 1.0, "forma": "punto", "cuantas": 1,
             "velocidad": 0, "retraso": 2},
            {"particula": "onda", "color": "#FFFFFF", "color2": c2, "tam": 0.2, "tam2": 3.4, "vida": 12, "brillo": 0.9, "forma": "punto", "cuantas": 1, "velocidad": 0},
            {"particula": "totem", "forma": "esfera", "radio": 0.3, "alto": 0.6, "cuantas": 26, "velocidad": 0.42, "hacia": "afuera"},
            {"particula": "destello", "color": c2, "tam": 0.45, "vida": 18, "forma": "esfera", "radio": 2.4, "cuantas": 24, "duracion": 22, "velocidad": 0.01,
             "hacia": "abajo", "retraso": 8},
        ] + [dict(x, retraso=10) for x in sabor(e, 22, 0.3, 0.22)])

        # carga: luces que vienen de lejos y se juntan en un punto (nacer y evolucionar: se lanza una y otra vez mientras se carga)
        guardar("carga_" + e, [
            {"particula": "luz", "color": c2, "color2": c, "tam": 0.22, "tam2": 0.05, "vida": 14, "brillo": 1.0, "forma": "esfera", "radio": 2.4, "cuantas": 10,
             "velocidad": 0.17, "hacia": "adentro"},
            {"particula": "luz", "color": c, "color2": c2, "tam": 0.16, "tam2": 0.04, "vida": 16, "brillo": 0.9, "forma": "espiral", "radio": 1.6, "alto": 0.2,
             "vueltas": 1.0, "cuantas": 8, "velocidad": 0.1, "hacia": "adentro"},
            {"particula": "onda", "color": c2, "color2": c, "tam": 1.4, "tam2": 0.1, "vida": 9, "brillo": 0.6, "forma": "punto", "cuantas": 1, "velocidad": 0},
        ] + [dict(x, cuantas=max(2, x["cuantas"] // 3)) for x in sabor(e, 6, 1.8, 0.12, hacia="adentro")])
        # pulso: un latido de luz (un anillo que se abre y una lucecita)
        guardar("pulso_" + e, [
            {"particula": "onda", "color": "#FFFFFF", "color2": c, "tam": 0.2, "tam2": 2.6, "vida": 12, "brillo": 0.9, "forma": "punto", "cuantas": 1, "velocidad": 0},
            {"particula": "luz", "color": "#FFFFFF", "color2": c2, "tam": 1.6, "tam2": 0.3, "vida": 8, "brillo": 1.2, "forma": "punto", "cuantas": 1, "velocidad": 0},
            {"particula": "destello", "color": c2, "tam": 0.3, "vida": 12, "forma": "esfera", "radio": 0.9, "cuantas": 6, "velocidad": 0.02, "hacia": "afuera"},
        ])

        # llamar: un anillo que se abre y unas luces
        guardar("llamar_" + e, [
            {"particula": "onda", "color": c2, "color2": c, "tam": 0.1, "tam2": 1.3, "vida": 10, "brillo": 0.8, "forma": "punto", "cuantas": 1, "velocidad": 0},
            {"particula": "luz", "color": c, "color2": c2, "tam": 0.2, "tam2": 0.05, "vida": 16, "brillo": 0.9, "forma": "esfera", "radio": 0.2, "cuantas": 12,
             "velocidad": 0.12, "hacia": "afuera"},
            {"particula": "destello", "color": c2, "tam": 0.3, "vida": 12, "forma": "esfera", "radio": 0.5, "cuantas": 4, "velocidad": 0, "hacia": "nada", "retraso": 3},
        ] + sabor(e, 5, 0.2, 0.08))

        # evolucionar: el estallido grande
        guardar("evolucion_" + e, [
            {"particula": "rayo", "color": c, "color2": "#FFFFFF", "tam": 1.6, "tam2": 6.0, "vida": 34, "brillo": 1.0, "forma": "punto", "cuantas": 1, "velocidad": 0},
            {"particula": "luz", "color": "#FFFFFF", "color2": c, "tam": 4.0, "tam2": 1.0, "vida": 10, "brillo": 1.4, "forma": "punto", "cuantas": 1, "velocidad": 0},
            {"particula": "luz", "color": c2, "color2": c3, "tam": 1.6, "tam2": 4.6, "vida": 16, "brillo": 0.7, "forma": "punto", "cuantas": 1, "velocidad": 0},
            {"particula": "onda_suelo", "color": c, "color2": c3, "tam": 0.3, "tam2": 4.4, "vida": 18, "brillo": 1.0, "forma": "punto", "cuantas": 1, "velocidad": 0},
            {"particula": "onda", "color": "#FFFFFF", "color2": c, "tam": 0.2, "tam2": 3.2, "vida": 11, "brillo": 0.8, "forma": "punto", "cuantas": 1, "velocidad": 0},
            {"particula": "onda", "color": c2, "color2": c, "tam": 0.2, "tam2": 2.2, "vida": 14, "brillo": 0.7, "forma": "punto", "cuantas": 1, "velocidad": 0, "retraso": 5},
            {"particula": "chispa_luz", "color": "#FFFFFF", "color2": c, "tam": 0.14, "vida": 28, "gravedad": 0.022, "friccion": 0.94, "forma": "esfera", "radio": 0.3,
             "cuantas": 60, "velocidad": 0.6, "hacia": "afuera"},
            {"particula": "luz", "color": c, "color2": c2, "tam": 0.3, "tam2": 0.08, "vida": 26, "brillo": 0.9, "forma": "esfera", "radio": 0.4, "cuantas": 40,
             "velocidad": 0.3, "hacia": "afuera"},
            {"particula": "destello", "color": c2, "tam": 0.5, "vida": 16, "forma": "esfera", "radio": 1.6, "cuantas": 26, "velocidad": 0.02, "hacia": "arriba",
             "retraso": 3, "duracion": 16},
            {"particula": "totem", "forma": "esfera", "radio": 0.3, "alto": 0.6, "cuantas": 30, "velocidad": 0.45, "hacia": "afuera"},
        ] + sabor(e, 30, 0.4, 0.3))

    # guardar: las luces se juntan y desaparece
    guardar("guardar", [
        {"particula": "luz", "color": "#FFFFFF", "color2": "#C9D6FF", "tam": 0.2, "tam2": 0.04, "vida": 12, "brillo": 0.9, "forma": "esfera", "radio": 0.8, "cuantas": 16,
         "velocidad": 0.1, "hacia": "adentro"},
        {"particula": "onda", "color": "#FFFFFF", "color2": "#C9D6FF", "tam": 1.2, "tam2": 0.1, "vida": 9, "brillo": 0.7, "forma": "punto", "cuantas": 1, "velocidad": 0},
        {"particula": "destello", "color": "#FFFFFF", "tam": 0.4, "vida": 10, "forma": "punto", "cuantas": 1, "velocidad": 0, "hacia": "nada", "retraso": 8},
    ])
    # forma final: encima del estallido de la evolución, un segundo anillo, columna blanca y una lluvia de estrellas
    guardar("forma_final", [
        {"particula": "rayo", "color": "#FFFFFF", "color2": "#FFE9A0", "tam": 2.4, "tam2": 9.0, "vida": 44, "brillo": 1.2, "forma": "punto", "cuantas": 1, "velocidad": 0},
        {"particula": "onda_suelo", "color": "#FFFFFF", "color2": "#FFD166", "tam": 0.4, "tam2": 8.0, "vida": 24, "brillo": 1.0, "forma": "punto", "cuantas": 1,
         "velocidad": 0, "retraso": 4},
        {"particula": "onda", "color": "#FFFFFF", "color2": "#FFD166", "tam": 0.3, "tam2": 5.5, "vida": 14, "brillo": 0.9, "forma": "punto", "cuantas": 1, "velocidad": 0,
         "retraso": 8},
        {"particula": "luz", "color": "#FFE9A0", "color2": "#FFFFFF", "tam": 0.3, "tam2": 0.08, "vida": 30, "brillo": 1.0, "forma": "espiral", "radio": 1.6, "alto": 4.0,
         "vueltas": 3, "cuantas": 70, "duracion": 24, "velocidad": 0.02, "hacia": "arriba"},
        {"particula": "luz", "color": "#FFFFFF", "color2": "#FFE9A0", "tam": 0.26, "tam2": 0.06, "vida": 30, "brillo": 1.0, "forma": "espiral", "radio": 1.6, "alto": 4.0,
         "vueltas": -3, "cuantas": 70, "duracion": 24, "velocidad": 0.02, "hacia": "arriba"},
        {"particula": "destello", "color": "#FFF6C8", "tam": 0.6, "vida": 20, "forma": "esfera", "radio": 3.5, "cuantas": 50, "duracion": 30, "velocidad": 0.01,
         "hacia": "abajo", "retraso": 6},
        {"particula": "chispa_luz", "color": "#FFFFFF", "color2": "#FFD166", "tam": 0.14, "vida": 34, "gravedad": 0.02, "friccion": 0.95, "forma": "esfera", "radio": 0.4,
         "cuantas": 80, "velocidad": 0.8, "hacia": "afuera"},
        {"particula": "totem", "forma": "esfera", "radio": 0.4, "alto": 0.8, "cuantas": 50, "velocidad": 0.6, "hacia": "afuera"},
    ])
    # subir de nivel: espiral dorada y estrellitas
    guardar("nivel", [
        {"particula": "luz", "color": "#FFE9A0", "color2": "#FFFFFF", "tam": 0.22, "tam2": 0.06, "vida": 20, "brillo": 0.9, "forma": "espiral", "radio": 0.5, "alto": 1.2,
         "vueltas": 2, "cuantas": 24, "duracion": 14, "velocidad": 0.01, "hacia": "arriba"},
        {"particula": "destello", "color": "#FFF6C8", "tam": 0.34, "vida": 14, "forma": "esfera", "radio": 0.6, "cuantas": 8, "duracion": 12, "velocidad": 0.01,
         "hacia": "arriba"},
        {"particula": "chispa_luz", "color": "#FFFFFF", "color2": "#FFD166", "tam": 0.08, "vida": 20, "gravedad": 0.02, "forma": "esfera", "radio": 0.2, "cuantas": 14,
         "velocidad": 0.25, "hacia": "afuera", "retraso": 6},
    ])

    c, c2, c3 = COLORES["fuego"]
    guardar("truco_fuego", [
        {"particula": "luz", "color": c2, "color2": "#FF3A00", "tam": 3.0, "tam2": 1.0, "vida": 9, "brillo": 1.2, "forma": "punto", "cuantas": 1, "velocidad": 0},
        {"particula": "onda_suelo", "color": c, "color2": "#801800", "tam": 0.4, "tam2": 5.0, "vida": 16, "brillo": 0.9, "forma": "punto", "cuantas": 1, "velocidad": 0},
        {"particula": "fuego_luz", "color": c2, "color2": "#FF3A00", "tam": 0.6, "tam2": 0.14, "vida": 20, "gravedad": -0.006, "forma": "anillo", "radio": 0.8, "alto": 0.1,
         "cuantas": 48, "velocidad": 0.42, "hacia": "afuera"},
        {"particula": "fuego_luz", "color": c2, "color2": "#FF3A00", "tam": 0.5, "tam2": 0.12, "vida": 18, "gravedad": -0.008, "forma": "anillo", "radio": 4.6, "alto": 0.1,
         "cuantas": 44, "duracion": 6, "velocidad": 0.03, "hacia": "arriba", "retraso": 8},
        {"particula": "fuego", "forma": "anillo", "radio": 1.0, "alto": 0.1, "cuantas": 30, "velocidad": 0.4, "hacia": "afuera"},
        {"particula": "chispa_luz", "color": "#FFE0A0", "color2": "#FF5A00", "tam": 0.1, "vida": 24, "gravedad": 0.014, "forma": "disco", "radio": 3.5, "cuantas": 30,
         "duracion": 12, "velocidad": 0.16, "hacia": "arriba"},
        {"particula": "humo_suave", "color": "#3A3330", "tam": 0.8, "tam2": 2.2, "vida": 40, "brillo": 0.5, "forma": "anillo", "radio": 4.4, "alto": 0.5, "cuantas": 12,
         "duracion": 14, "velocidad": 0.03, "hacia": "arriba", "retraso": 12},
        {"particula": "lava", "forma": "disco", "radio": 3.5, "cuantas": 6, "duracion": 10, "velocidad": 0.1},
    ])
    c, c2, c3 = COLORES["agua"]
    guardar("truco_agua", [
        {"particula": "rayo", "color": c, "color2": c2, "tam": 1.1, "tam2": 2.8, "vida": 26, "brillo": 0.6, "forma": "punto", "cuantas": 1, "velocidad": 0},
        {"particula": "onda_suelo", "color": c, "color2": c3, "tam": 0.3, "tam2": 4.2, "vida": 20, "brillo": 0.9, "forma": "punto", "cuantas": 1, "velocidad": 0},
        {"particula": "onda_suelo", "color": c2, "color2": c, "tam": 0.3, "tam2": 3.0, "vida": 20, "brillo": 0.8, "forma": "punto", "cuantas": 1, "velocidad": 0, "retraso": 6},
        {"particula": "salpicar", "forma": "anillo", "radio": 0.8, "alto": 0.2, "cuantas": 80, "velocidad": 0.5, "hacia": "afuera"},
        {"particula": "chispa_luz", "color": c2, "color2": c, "tam": 0.1, "vida": 26, "gravedad": 0.03, "forma": "anillo", "radio": 0.6, "alto": 0.2, "cuantas": 40,
         "velocidad": 0.4, "hacia": "arriba"},
        {"particula": "luz", "color": c, "color2": c2, "tam": 0.26, "tam2": 0.08, "vida": 22, "brillo": 0.9, "forma": "espiral", "radio": 0.7, "alto": 2.0, "vueltas": 2.5,
         "cuantas": 34, "duracion": 20, "velocidad": 0.01, "hacia": "arriba"},
        {"particula": "corazon", "forma": "columna", "radio": 0.5, "alto": 1.6, "cuantas": 4, "duracion": 16, "velocidad": 0.02, "hacia": "arriba"},
    ])
    c, c2, c3 = COLORES["tierra"]
    guardar("truco_tierra", [
        {"particula": "onda_suelo", "color": c, "color2": c3, "tam": 5.0, "tam2": 0.4, "vida": 18, "brillo": 0.9, "forma": "punto", "cuantas": 1, "velocidad": 0},
        {"particula": "luz", "color": c, "color2": c2, "tam": 0.24, "tam2": 0.06, "vida": 18, "brillo": 0.9, "forma": "anillo", "radio": 5.0, "alto": 0.6, "cuantas": 50,
         "velocidad": 0.3, "hacia": "adentro"},
        {"particula": "hoja", "forma": "disco", "radio": 4.5, "alto": 1.0, "cuantas": 40, "duracion": 10, "velocidad": 0.2, "hacia": "adentro"},
        {"particula": "feliz", "forma": "disco", "radio": 4.0, "alto": 0.4, "cuantas": 24, "duracion": 14, "velocidad": 0.02, "hacia": "arriba"},
        {"particula": "destello", "color": c2, "tam": 0.4, "vida": 14, "forma": "columna", "radio": 0.6, "alto": 1.6, "cuantas": 10, "duracion": 16, "velocidad": 0,
         "hacia": "nada", "retraso": 10},
        {"particula": "rayo", "color": c, "color2": c2, "tam": 0.9, "tam2": 2.4, "vida": 20, "brillo": 0.5, "forma": "punto", "cuantas": 1, "velocidad": 0, "retraso": 10},
        {"particula": "onda_suelo", "color": c2, "color2": c, "tam": 0.3, "tam2": 3.0, "vida": 16, "brillo": 0.9, "forma": "punto", "cuantas": 1, "velocidad": 0, "retraso": 10},
        {"particula": "chispa_luz", "color": c2, "color2": c, "tam": 0.1, "vida": 24, "gravedad": 0.02, "forma": "anillo", "radio": 4.6, "alto": 0.2, "cuantas": 40,
         "velocidad": 0.3, "hacia": "arriba"},
        {"particula": "luz", "color": c, "color2": c2, "tam": 0.26, "tam2": 0.08, "vida": 22, "brillo": 0.9, "forma": "espiral", "radio": 4.0, "alto": 1.2, "vueltas": 1.5,
         "cuantas": 44, "duracion": 10, "velocidad": 0.02, "hacia": "adentro"},
    ])
    c, c2, c3 = COLORES["aire"]
    guardar("truco_aire", [
        {"particula": "onda", "color": "#FFFFFF", "color2": c, "tam": 0.3, "tam2": 3.6, "vida": 10, "brillo": 0.8, "forma": "punto", "cuantas": 1, "velocidad": 0},
        {"particula": "onda_suelo", "color": "#FFFFFF", "color2": c3, "tam": 0.3, "tam2": 4.0, "vida": 14, "brillo": 0.7, "forma": "punto", "cuantas": 1, "velocidad": 0},
        {"particula": "humo_suave", "color": "#FFFFFF", "color2": c, "tam": 0.7, "tam2": 2.0, "vida": 26, "brillo": 0.9, "forma": "anillo", "radio": 0.6, "alto": 0.3,
         "cuantas": 22, "velocidad": 0.4, "hacia": "afuera"},
        {"particula": "nube", "forma": "anillo", "radio": 0.8, "alto": 0.2, "cuantas": 18, "velocidad": 0.5, "hacia": "afuera"},
        {"particula": "chispa_luz", "color": "#FFFFFF", "color2": c, "tam": 0.08, "vida": 16, "gravedad": -0.01, "forma": "esfera", "radio": 0.5, "cuantas": 26,
         "velocidad": 0.5, "hacia": "afuera"},
        {"particula": "luz", "color": "#FFFFFF", "color2": c, "tam": 0.2, "tam2": 0.05, "vida": 16, "brillo": 0.8, "forma": "espiral", "radio": 0.8, "alto": 2.2, "vueltas": 3,
         "cuantas": 30, "duracion": 8, "velocidad": 0.02, "hacia": "arriba"},
    ])
    c, c2, c3 = COLORES["luz"]
    guardar("truco_luz", [
        {"particula": "rayo", "color": c, "color2": "#FFFFFF", "tam": 2.0, "tam2": 7.0, "vida": 30, "brillo": 1.1, "forma": "punto", "cuantas": 1, "velocidad": 0},
        {"particula": "luz", "color": "#FFFFFF", "color2": c, "tam": 5.0, "tam2": 1.2, "vida": 10, "brillo": 1.5, "forma": "punto", "cuantas": 1, "velocidad": 0},
        {"particula": "onda_suelo", "color": c, "color2": c3, "tam": 0.4, "tam2": 8.0, "vida": 20, "brillo": 1.0, "forma": "punto", "cuantas": 1, "velocidad": 0},
        {"particula": "onda", "color": "#FFFFFF", "color2": c, "tam": 0.3, "tam2": 5.0, "vida": 12, "brillo": 0.9, "forma": "punto", "cuantas": 1, "velocidad": 0},
        {"particula": "luz", "color": c, "color2": c2, "tam": 0.3, "tam2": 0.08, "vida": 26, "brillo": 1.0, "forma": "esfera", "radio": 0.4, "cuantas": 50,
         "velocidad": 0.6, "hacia": "afuera"},
        {"particula": "destello", "color": c2, "tam": 0.55, "vida": 18, "forma": "esfera", "radio": 3.5, "cuantas": 40, "duracion": 14, "velocidad": 0.01, "hacia": "arriba"},
        {"particula": "chispa_luz", "color": "#FFFFFF", "color2": c, "tam": 0.12, "vida": 26, "gravedad": 0.02, "friccion": 0.94, "forma": "esfera", "radio": 0.3,
         "cuantas": 40, "velocidad": 0.55, "hacia": "afuera"},
    ])
    c, c2, c3 = COLORES["sombra"]
    guardar("truco_sombra", [
        {"particula": "luz", "color": c, "color2": c3, "tam": 3.0, "tam2": 0.6, "vida": 10, "brillo": 1.0, "forma": "punto", "cuantas": 1, "velocidad": 0},
        {"particula": "onda_suelo", "color": c, "color2": "#12081E", "tam": 0.4, "tam2": 6.0, "vida": 18, "brillo": 0.9, "forma": "punto", "cuantas": 1, "velocidad": 0},
        {"particula": "onda", "color": c2, "color2": c, "tam": 0.3, "tam2": 3.4, "vida": 11, "brillo": 0.7, "forma": "punto", "cuantas": 1, "velocidad": 0},
        {"particula": "humo_suave", "color": "#2A1A4A", "color2": "#0E0818", "tam": 1.0, "tam2": 3.0, "vida": 44, "brillo": 0.5, "forma": "anillo", "radio": 0.5,
         "alto": 0.8, "cuantas": 26, "velocidad": 0.22, "hacia": "afuera"},
        {"particula": "humo_suave", "color": "#3A2466", "color2": "#12081E", "tam": 0.9, "tam2": 2.4, "vida": 36, "brillo": 0.5, "forma": "columna", "radio": 0.6,
         "alto": 2.0, "cuantas": 14, "velocidad": 0.03, "hacia": "arriba"},
        {"particula": "portal", "forma": "esfera", "radio": 2.5, "alto": 1.5, "cuantas": 90, "velocidad": 0.6, "hacia": "adentro"},
        {"particula": "tinta", "forma": "anillo", "radio": 0.6, "alto": 0.6, "cuantas": 20, "velocidad": 0.25, "hacia": "afuera"},
        {"particula": "chispa_luz", "color": c2, "color2": c, "tam": 0.1, "vida": 24, "gravedad": -0.01, "forma": "esfera", "radio": 0.4, "cuantas": 30,
         "velocidad": 0.4, "hacia": "afuera"},
        {"particula": "destello", "color": c2, "tam": 0.4, "vida": 16, "forma": "esfera", "radio": 2.2, "cuantas": 16, "duracion": 14, "velocidad": 0.01,
         "hacia": "arriba", "retraso": 4},
    ])
    print("efectos listos:", len(os.listdir(A)))


if __name__ == "__main__":
    main()
