#!/usr/bin/env python3
"""Genera los gestos del jugador del Core: src/main/resources/assets/axelis_core/animations/gestos.animation.json

Uso: python3 herramientas/gestos.py            (escribe el archivo)
     python3 herramientas/ver_gestos.py        (dibuja una hoja con cada gesto para revisarlos)

Los giros van en grados sobre las partes del modelo de jugador de Minecraft (así los aplica PosesJugadorCliente):
- brazo derecho: x negativo = hacia adelante/arriba (-90 al frente, -180 arriba); z positivo = hacia afuera (de lado, 150 = arriba
  por un lado); y negativo = hacia adentro (con el brazo al frente).
- brazo izquierdo: igual en x; z negativo = hacia afuera; y positivo = hacia adentro.
- cabeza: x positivo = ve hacia abajo; y = voltea a un lado; z = ladea. Se suma a donde ve el jugador.
Las partes que no salen en un gesto siguen como siempre (por ejemplo, las piernas caminan mientras saluda).
"""
import json
import os

AQUI = os.path.dirname(os.path.abspath(__file__))
SALIDA = os.path.join(AQUI, "..", "src", "main", "resources", "assets", "axelis_core", "animations", "gestos.animation.json")

REPOSO_D = [0, 0, 5]
REPOSO_I = [0, 0, -5]
SUAVE = "easeInOutSine"


def k(v, easing=SUAVE):
    return {"vector": [round(x, 2) for x in v], "easing": easing}


def cm(v):
    return {"post": [round(x, 2) for x in v], "lerp_mode": "catmullrom"}


def pista(*cuadros):
    """cuadros: (tiempo, valor) o (tiempo, valor, easing)."""
    out = {}
    for c in cuadros:
        t, v = c[0], c[1]
        e = c[2] if len(c) > 2 else SUAVE
        out[f"{t:.2f}".rstrip("0").rstrip(".") if t else "0.0"] = k(v, e) if e != "cm" else cm(v)
    return {"rotation": out}


def gesto(largo, loop=False, **huesos):
    return {"loop": loop, "animation_length": largo, "bones": huesos}


G = {}

# saluda con la mano derecha en alto, moviéndola de lado a lado
G["saludar"] = gesto(1.9,
    right_arm=pista((0, REPOSO_D), (0.3, [-15, 0, 150], "easeOutBack"), (0.5, [-15, 0, 128]), (0.7, [-15, 0, 160]), (0.9, [-15, 0, 128]),
                    (1.1, [-15, 0, 160]), (1.3, [-15, 0, 132]), (1.5, [-15, 0, 150]), (1.9, REPOSO_D)),
    head=pista((0, [0, 0, 0]), (0.4, [-4, 0, 6]), (1.5, [-4, 0, 6]), (1.9, [0, 0, 0])))

# los dos brazos arriba de lado a lado (para llamar la atención)
G["saludar_dos"] = gesto(2.0,
    right_arm=pista((0, REPOSO_D), (0.3, [-8, 0, 150], "easeOutBack"), (0.55, [-8, 0, 172]), (0.8, [-8, 0, 138]), (1.05, [-8, 0, 172]),
                    (1.3, [-8, 0, 138]), (1.55, [-8, 0, 160]), (2.0, REPOSO_D)),
    left_arm=pista((0, REPOSO_I), (0.3, [-8, 0, -150], "easeOutBack"), (0.55, [-8, 0, -138]), (0.8, [-8, 0, -172]), (1.05, [-8, 0, -138]),
                   (1.3, [-8, 0, -172]), (1.55, [-8, 0, -160]), (2.0, REPOSO_I)),
    head=pista((0, [0, 0, 0]), (0.4, [-8, 0, 0]), (1.6, [-8, 0, 0]), (2.0, [0, 0, 0])))

# aplaude: brazos al frente, las manos se juntan y se separan
cuadros_d = [(0, REPOSO_D), (0.2, [-68, -8, 0])]
cuadros_i = [(0, REPOSO_I), (0.2, [-68, 8, 0])]
t = 0.32
for i in range(4):
    cuadros_d += [(t, [-66, -23, 0], "linear"), (t + 0.14, [-70, -6, 0])]
    cuadros_i += [(t, [-66, 23, 0], "linear"), (t + 0.14, [-70, 6, 0])]
    t += 0.28
cuadros_d.append((1.6, REPOSO_D))
cuadros_i.append((1.6, REPOSO_I))
G["aplaudir"] = gesto(1.6, right_arm=pista(*cuadros_d), left_arm=pista(*cuadros_i),
                      head=pista((0, [0, 0, 0]), (0.3, [4, 0, 0]), (1.3, [4, 0, 0]), (1.6, [0, 0, 0])))

# festeja: los dos brazos arriba, empujando
G["festejar"] = gesto(1.6,
    right_arm=pista((0, REPOSO_D), (0.25, [-10, 0, 150], "easeOutBack"), (0.45, [-10, 0, 168]), (0.65, [-10, 0, 140]), (0.85, [-10, 0, 168]),
                    (1.05, [-10, 0, 140]), (1.25, [-10, 0, 160]), (1.6, REPOSO_D)),
    left_arm=pista((0, REPOSO_I), (0.25, [-10, 0, -150], "easeOutBack"), (0.45, [-10, 0, -168]), (0.65, [-10, 0, -140]), (0.85, [-10, 0, -168]),
                   (1.05, [-10, 0, -140]), (1.25, [-10, 0, -160]), (1.6, REPOSO_I)),
    head=pista((0, [0, 0, 0]), (0.3, [-15, 0, 0]), (1.25, [-15, 0, 0]), (1.6, [0, 0, 0])))

# señala al frente
G["senalar"] = gesto(1.6,
    right_arm=pista((0, REPOSO_D), (0.25, [-90, -8, 0], "easeOutBack"), (1.25, [-88, -8, 0]), (1.6, REPOSO_D)))

# señala al cielo
G["senalar_arriba"] = gesto(2.0,
    right_arm=pista((0, REPOSO_D), (0.3, [-162, -6, 12], "easeOutBack"), (1.6, [-160, -6, 12]), (2.0, REPOSO_D)),
    head=pista((0, [0, 0, 0]), (0.35, [-30, 0, 0]), (1.6, [-30, 0, 0]), (2.0, [0, 0, 0])))

# se encoge de hombros con las manos vacías
G["encogerse"] = gesto(1.6,
    right_arm=pista((0, REPOSO_D), (0.25, [-38, 18, 28]), (1.2, [-38, 18, 28]), (1.6, REPOSO_D)),
    left_arm=pista((0, REPOSO_I), (0.25, [-38, -18, -28]), (1.2, [-38, -18, -28]), (1.6, REPOSO_I)),
    head=pista((0, [0, 0, 0]), (0.3, [6, 0, 12]), (1.2, [6, 0, 12]), (1.6, [0, 0, 0])))

# sí con la cabeza
G["asentir"] = gesto(1.0, head=pista((0, [0, 0, 0]), (0.18, [18, 0, 0]), (0.38, [-2, 0, 0]), (0.58, [18, 0, 0]), (0.8, [0, 0, 0]), (1.0, [0, 0, 0])))

# no con la cabeza
G["negar"] = gesto(1.2, head=pista((0, [0, 0, 0]), (0.18, [4, 28, 0]), (0.42, [4, -28, 0]), (0.66, [4, 28, 0]), (0.9, [4, -22, 0]), (1.2, [0, 0, 0])))

# pensando, la mano en la barbilla
G["pensar"] = gesto(3.0, loop=True,
    right_arm=pista((0, [-112, -38, 0]), (1.5, [-108, -36, 0]), (3.0, [-112, -38, 0])),
    left_arm=pista((0, [-32, 32, 0]), (3.0, [-32, 32, 0])),
    head=pista((0, [8, 0, 6]), (1.5, [10, 8, 8]), (3.0, [8, 0, 6])))

# aburrido: mira a un lado y al otro
G["mirar_lados"] = gesto(4.0,
    head=pista((0, [0, 0, 0]), (0.8, [6, 50, 0]), (1.5, [6, 50, 0]), (2.4, [6, -50, 0]), (3.0, [6, -50, 0]), (3.6, [10, 0, 0]), (4.0, [0, 0, 0])),
    right_arm=pista((0, REPOSO_D), (2.0, [4, 0, 3]), (4.0, REPOSO_D)),
    left_arm=pista((0, REPOSO_I), (2.0, [4, 0, -3]), (4.0, REPOSO_I)))

# sorprendido
G["sorpresa"] = gesto(1.4,
    right_arm=pista((0, REPOSO_D), (0.14, [-50, 25, 38], "easeOutBack"), (1.0, [-46, 22, 34]), (1.4, REPOSO_D)),
    left_arm=pista((0, REPOSO_I), (0.14, [-50, -25, -38], "easeOutBack"), (1.0, [-46, -22, -34]), (1.4, REPOSO_I)),
    head=pista((0, [0, 0, 0]), (0.14, [-16, 0, 0], "easeOutBack"), (1.0, [-12, 0, 0]), (1.4, [0, 0, 0])))

# triste: cabeza abajo, brazos caídos
G["triste"] = gesto(2.4, loop=True,
    head=pista((0, [32, 0, -3]), (1.2, [34, 0, 3]), (2.4, [32, 0, -3])),
    right_arm=pista((0, [-6, 0, 1]), (2.4, [-6, 0, 1])),
    left_arm=pista((0, [-6, 0, -1]), (2.4, [-6, 0, -1])))

# bailando
G["bailar"] = gesto(1.2, loop=True,
    right_arm=pista((0, [-20, 0, 40], "cm"), (0.3, [-160, 0, 20], "cm"), (0.6, [-20, 0, 40], "cm"), (0.9, [-40, 0, 70], "cm"), (1.2, [-20, 0, 40], "cm")),
    left_arm=pista((0, [-40, 0, -70], "cm"), (0.3, [-20, 0, -40], "cm"), (0.6, [-160, 0, -20], "cm"), (0.9, [-20, 0, -40], "cm"), (1.2, [-40, 0, -70], "cm")),
    head=pista((0, [0, 0, 8], "cm"), (0.3, [-6, 0, 0], "cm"), (0.6, [0, 0, -8], "cm"), (0.9, [-6, 0, 0], "cm"), (1.2, [0, 0, 8], "cm")),
    right_leg=pista((0, [0, 0, 0], "cm"), (0.3, [-18, 0, 4], "cm"), (0.6, [0, 0, 0], "cm"), (0.9, [6, 0, 0], "cm"), (1.2, [0, 0, 0], "cm")),
    left_leg=pista((0, [6, 0, 0], "cm"), (0.3, [0, 0, 0], "cm"), (0.6, [-18, 0, -4], "cm"), (0.9, [0, 0, 0], "cm"), (1.2, [6, 0, 0], "cm")))

# come: la mano a la boca, mordiendo
G["comer"] = gesto(0.6, loop=True,
    right_arm=pista((0, [-104, -34, 0], "cm"), (0.15, [-116, -40, 0], "cm"), (0.3, [-104, -34, 0], "cm"), (0.45, [-116, -40, 0], "cm"),
                    (0.6, [-104, -34, 0], "cm")),
    head=pista((0, [6, 0, 0], "cm"), (0.15, [0, 0, 0], "cm"), (0.3, [6, 0, 0], "cm"), (0.45, [0, 0, 0], "cm"), (0.6, [6, 0, 0], "cm")))

# atrapa algo en el aire y lo trae al pecho
G["atrapar"] = gesto(1.1,
    right_arm=pista((0, REPOSO_D), (0.15, [-162, -14, 0], "easeOutBack"), (0.55, [-160, -14, 0]), (1.0, [-58, -28, 0]), (1.1, [-56, -28, 0])),
    left_arm=pista((0, REPOSO_I), (0.15, [-162, 14, 0], "easeOutBack"), (0.55, [-160, 14, 0]), (1.0, [-58, 28, 0]), (1.1, [-56, 28, 0])),
    head=pista((0, [0, 0, 0]), (0.15, [-25, 0, 0]), (0.55, [-22, 0, 0]), (1.0, [10, 0, 0]), (1.1, [10, 0, 0])))

# carga algo contra el pecho (un regalo)
G["cargar"] = gesto(2.0, loop=True,
    right_arm=pista((0, [-56, -28, 0]), (1.0, [-54, -27, 0]), (2.0, [-56, -28, 0])),
    left_arm=pista((0, [-56, 28, 0]), (1.0, [-54, 27, 0]), (2.0, [-56, 28, 0])))


def main():
    datos = {"format_version": "1.8.0", "animations": {f"animation.gestos.{n}": a for n, a in G.items()}}
    os.makedirs(os.path.dirname(SALIDA), exist_ok=True)
    with open(SALIDA, "w", encoding="utf-8") as f:
        json.dump(datos, f, indent=1, ensure_ascii=False)
    print("gestos:", len(G), "->", os.path.relpath(SALIDA))


if __name__ == "__main__":
    main()
