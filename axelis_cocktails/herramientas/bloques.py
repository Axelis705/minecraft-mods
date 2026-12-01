"""Bloques de Axelis Cocktails: texturas (pintadas aquí), modelos 3D, estados (blockstates) y modelos de objeto de los bloques.

Cultivos: la espaldera y las vides/lúpulo (8 etapas, plano a lo largo de la espaldera), y los cultivos de suelo (5 etapas, en cruz).
Bar: barras (3 maderas), taburetes (4 colores), estante, letrero de neón, dispensador de soda (3 niveles), estación de coctelería.
Procesos: tina de pisar, barril (abierto/cerrado) y alambique de cobre.
"""
import json
import math
import os
import random

from px import ASSETS, alfa, bola, c, contorno, guardar, img, line, mix, mul, ovalo, put, rect, ruido, texto

M = "axelis_cocktails"


def guardar_json(rel, data):
    p = os.path.join(ASSETS, rel)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w", encoding="utf-8") as fh:
        json.dump(data, fh, indent=1)


def modelo(rel, m):
    guardar_json(f"models/{rel}.json", m)


def estado(nombre, variantes):
    guardar_json(f"blockstates/{nombre}.json", {"variants": variantes})


def caja(frm, to, faces, rot=None, sombra=True):
    e = {"from": [round(v, 3) for v in frm], "to": [round(v, 3) for v in to], "faces": faces}
    if rot:
        e["rotation"] = rot
    if not sombra:
        e["shade"] = False
    return e


def todas(tex, uv=None, sin=(), cull=None):
    """Las 6 caras con la misma textura (uv automático si no se da)."""
    d = {}
    for f in ("north", "south", "east", "west", "up", "down"):
        if f in sin:
            continue
        d[f] = {"texture": tex}
        if uv:
            d[f]["uv"] = uv
        if cull and f in cull:
            d[f]["cullface"] = f
    return d


def tapar(el, *dirs):
    """Marca caras que tocan el borde del bloque para que no se dibujen si hay un bloque al lado (y no parpadeen)."""
    for d in dirs:
        if d in el["faces"]:
            el["faces"][d]["cullface"] = d
    return el


def caras(**kw):
    """caras(north=("#a", [0,0,16,16]), up="#b", ...)"""
    d = {}
    for k, v in kw.items():
        if isinstance(v, tuple):
            d[k] = {"texture": v[0], "uv": v[1]}
            if len(v) > 2:
                d[k]["rotation"] = v[2]
        else:
            d[k] = {"texture": v}
    return d


ROT = {"north": 0, "east": 90, "south": 180, "west": 270}


def estado_orientado(nombre, modelo_ref, extra=None):
    """Bloque con 'facing' (el modelo mira al norte). extra = lista de (clave_extra, modelo) para otras propiedades."""
    v = {}
    if extra:
        for clave, ref in extra:
            for f, r in ROT.items():
                v[f"facing={f},{clave}"] = {"model": ref, **({"y": r} if r else {})}
    else:
        for f, r in ROT.items():
            v[f"facing={f}"] = {"model": modelo_ref, **({"y": r} if r else {})}
    estado(nombre, v)


def objeto_de_bloque(nombre, ref=None):
    modelo(f"item/{nombre}", {"parent": ref or f"{M}:block/{nombre}"})


# ================================================================================================= texturas de madera, metal, etc.

def tablones(base, oscuro, claro, vertical=True, semilla=3, juntas=4):
    """Duelas/tablones de 16x16 con vetas."""
    im = img()
    r = random.Random(semilla)
    for y in range(16):
        for x in range(16):
            a, b = (x, y) if vertical else (y, x)
            col = mul(base, 0.92 + r.random() * 0.14)
            if a % juntas == 0:
                col = oscuro
            elif a % juntas == 1:
                col = mix(col, claro, 0.35)
            if (b * 7 + (a // juntas) * 5) % 11 == 0 and a % juntas not in (0,):
                col = mul(col, 0.86)
            put(im, x, y, col)
    return im


def aros(im, filas, col=c("#4a4a52"), brillo=c("#9a9aa6")):
    for y in filas:
        for x in range(16):
            put(im, x, y, brillo if x % 5 == 2 else col)
            put(im, x, y + 1, mul(col, 0.75))
        for x in (3, 11):
            put(im, x, y, c("#2a2a30"))
    return im


def pintar_materiales():
    # barril: duelas de roble viejo con dos aros
    roble = c("#8a5a32")
    duela = tablones(roble, c("#4a2c16"), c("#b07a46"), True, 5)
    guardar(aros(duela, (2, 12)), "block/barril_lado.png")
    # tapa del barril (círculo de tablones con borde)
    t = img()
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            if d < 8.2:
                col = mul(roble, 0.95 + ((x * 13 + y * 7) % 5) / 40)
                if x % 4 == 0:
                    col = mul(col, 0.7)
                if d > 6.8:
                    col = c("#4a4a52") if d < 7.6 else c("#2a2a30")
                put(t, x, y, col)
            else:
                put(t, x, y, c("#4a2c16"))
    for (x, y) in ((7, 2), (7, 13), (2, 7), (13, 7)):
        put(t, x, y, c("#c8c8d0"))
    guardar(t, "block/barril_tapa.png")
    # barril abierto: borde y adentro oscuro con un poco de líquido
    a = img()
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            if d > 6.6:
                col = c("#5a3a1c") if d < 7.6 else c("#2a1a0e")
            else:
                col = mix(c("#3a1e10"), c("#6a2a1a"), 0.3 + 0.2 * math.sin(x * 0.9 + y * 0.6))
            put(a, x, y, col)
    guardar(a, "block/barril_abierto.png")
    # tina: duelas claras con un aro
    tina = tablones(c("#a8743e"), c("#5a3a1c"), c("#d0a060"), True, 9)
    guardar(aros(tina, (4,)), "block/tina.png")
    adentro = tablones(c("#7a4a26"), c("#3a2212"), c("#9a6436"), True, 11)
    guardar(adentro, "block/tina_dentro.png")
    # cobre martillado con remaches
    cob = img()
    r = random.Random(4)
    for y in range(16):
        for x in range(16):
            col = mix(c("#b8642e"), c("#e8925a"), r.random() * 0.5)
            if (x * 3 + y * 5) % 7 == 0:
                col = mul(col, 0.82)
            if (x + y * 2) % 9 == 0:
                col = mix(col, c("#ffc890"), 0.5)
            put(cob, x, y, col)
    for x in range(1, 16, 4):
        put(cob, x, 1, c("#5a2a10"))
        put(cob, x, 14, c("#5a2a10"))
    guardar(cob, "block/cobre.png")
    # cobre con pátina (para la tapa y el tubo)
    pat = cob.copy()
    for y in range(16):
        for x in range(16):
            if (x * 7 + y * 3) % 13 < 2:
                put(pat, x, y, c("#4aa88a"))
    guardar(pat, "block/cobre_patina.png")
    # latón (barandal de la barra) y cromo (taburete, dispensador)
    lat = img()
    for y in range(16):
        for x in range(16):
            col = mix(c("#b8862a"), c("#f0d070"), (math.sin(y * 0.8) + 1) / 2 * 0.7)
            put(lat, x, y, col)
    guardar(lat, "block/laton.png")
    cro = img()
    for y in range(16):
        for x in range(16):
            col = mix(c("#8a8e9a"), c("#f4f6fa"), (math.sin(x * 0.7 + 0.5) + 1) / 2)
            put(cro, x, y, col)
    guardar(cro, "block/cromo.png")
    # espaldera: palo de madera (columna izquierda) y alambre (derecha)
    esp = img()
    for y in range(16):
        for x in range(0, 8):
            col = mul(c("#8a6a42"), 0.9 + ((x * 5 + y * 3) % 4) / 20)
            if x in (0, 7):
                col = mul(col, 0.72)
            if y % 6 == 0:
                col = mul(col, 0.85)
            put(esp, x, y, col)
        for x in range(8, 16):
            put(esp, x, y, c("#9aa0a8") if (y + x) % 3 else c("#c8ccd4"))
    guardar(esp, "block/espaldera.png")


def pintar_barras():
    """Frente con paneles y cubierta para cada barra."""
    VAR = {
        "roble": dict(cuerpo=c("#9a6a3a"), oscuro=c("#5a3a1c"), claro=c("#c8945a"), tapa=c("#b07a46"), tapa_o=c("#6a4424"), marmol=False),
        "oscura": dict(cuerpo=c("#4a2c1a"), oscuro=c("#24140a"), claro=c("#7a4a2a"), tapa=c("#5a3420"), tapa_o=c("#2a180c"), marmol=False),
        "marmol": dict(cuerpo=c("#3a2a24"), oscuro=c("#1a120e"), claro=c("#6a4a3a"), tapa=c("#ecebe6"), tapa_o=c("#b8b6b0"), marmol=True),
    }
    for nombre, v in VAR.items():
        f = tablones(v["cuerpo"], v["oscuro"], v["claro"], False, 21, 16)
        # marco y panel hundido
        for y in range(16):
            for x in range(16):
                borde = x in (0, 15) or y in (0, 15)
                marco = x in (1, 14) or y in (1, 14)
                panel = 3 <= x <= 12 and 3 <= y <= 12
                if borde:
                    put(f, x, y, v["oscuro"])
                elif marco:
                    put(f, x, y, v["claro"])
                elif panel and (x in (3, 12) or y in (3, 12)):
                    put(f, x, y, mul(v["cuerpo"], 0.7) if (x == 3 or y == 3) else v["claro"])
        guardar(f, f"block/barra_{nombre}_frente.png")
        t = img()
        r = random.Random(7)
        for y in range(16):
            for x in range(16):
                if v["marmol"]:
                    col = mul(v["tapa"], 0.96 + r.random() * 0.06)
                    vena = abs(math.sin(x * 0.45 + y * 0.9 + math.sin(y * 0.5) * 2))
                    if vena < 0.12:
                        col = mix(col, c("#8a8a90"), 0.6)
                    elif vena < 0.22:
                        col = mix(col, c("#c8c8cc"), 0.4)
                else:
                    col = mul(v["tapa"], 0.92 + r.random() * 0.12)
                    if y % 5 == 0:
                        col = v["tapa_o"]
                    if (x * 3 + y) % 13 == 0:
                        col = mix(col, c("#ffffff"), 0.15)
                put(t, x, y, col)
        guardar(t, f"block/barra_{nombre}_tapa.png")
        # canto de la cubierta (borde redondeado brillante)
        k = img()
        for y in range(16):
            for x in range(16):
                col = v["tapa"] if not v["marmol"] else c("#e0dfda")
                if y in (0,):
                    col = mix(col, c("#ffffff"), 0.35)
                if y in (14, 15):
                    col = mul(col, 0.7)
                put(k, x, y, col)
        guardar(k, f"block/barra_{nombre}_canto.png")


def pintar_estacion():
    # tapete de goma con agujeros sobre la barra
    t = img()
    for y in range(16):
        for x in range(16):
            col = c("#2a2a30")
            if x in (0, 15) or y in (0, 15):
                col = c("#9a6a3a")
            elif (x % 3 == 1 and y % 3 == 1):
                col = c("#141418")
            elif (x + y) % 7 == 0:
                col = c("#34343c")
            put(t, x, y, col)
    guardar(t, "block/estacion_tapa.png")
    # frente de acero con cajones
    f = img()
    for y in range(16):
        for x in range(16):
            col = mix(c("#9aa0aa"), c("#d8dce4"), (math.sin(x * 0.6) + 1) / 4 + 0.2)
            if x in (0, 15) or y in (0, 15, 7, 8):
                col = c("#5a5e68")
            put(f, x, y, col)
    for (x0, y0) in ((3, 3), (3, 11)):
        rect(f, x0, y0, x0 + 9, y0 + 1, c("#3a3e48"))
        rect(f, x0 + 3, y0, x0 + 6, y0, c("#f0f2f6"))
    guardar(f, "block/estacion_frente.png")


def pintar_dispensador():
    for i, nivel in enumerate((0.0, 0.5, 1.0)):
        f = img()
        for y in range(16):
            for x in range(16):
                col = mix(c("#a8acb6"), c("#e8ecf2"), (math.sin(x * 0.55) + 1) / 3 + 0.2)
                if x in (0, 15) or y in (0, 15):
                    col = c("#6a6e78")
                put(f, x, y, col)
        # ventana del tanque con el nivel de agua
        rect(f, 3, 1, 12, 7, c("#2a3a48"))
        alto = int(round(5 * nivel))
        for y in range(2, 7):
            for x in range(4, 12):
                lleno = y >= 7 - alto
                col = mix(c("#3a8ad8"), c("#8ac8f8"), (x - 4) / 10) if lleno else c("#c8e0ec", 255)
                if lleno and y == 7 - alto:
                    col = c("#c8eaff")
                if lleno and (x * 3 + y * 5) % 11 == 0:
                    col = c("#e8f8ff")
                put(f, x, y, col)
        rect(f, 4, 2, 4, 6, c("#ffffff"))
        # letrero SODA (rojo)
        rect(f, 2, 10, 13, 14, c("#c81e2a"))
        rect(f, 2, 10, 13, 10, c("#e8434e"))
        for (x, y, rr) in ((4, 12, 1), (7, 13, 0), (9, 11, 1), (12, 13, 0), (6, 11, 0)):
            put(f, x, y, c("#ffffff"))
            if rr:
                put(f, x + 1, y, c("#ffd8dc"))
                put(f, x, y + 1, c("#ffd8dc"))
        guardar(f, f"block/dispensador_frente_{i}.png")
    lado = img()
    for y in range(16):
        for x in range(16):
            col = mix(c("#a8acb6"), c("#e8ecf2"), (math.sin(y * 0.55 + x * 0.2) + 1) / 3 + 0.2)
            if x in (0, 15) or y in (0, 15):
                col = c("#6a6e78")
            put(lado, x, y, col)
    guardar(lado, "block/dispensador_lado.png")


LETRAS57 = {
    "B": ["11110", "10001", "10001", "11110", "10001", "10001", "11110"],
    "A": ["01110", "10001", "10001", "11111", "10001", "10001", "10001"],
    "R": ["11110", "10001", "10001", "11110", "10100", "10010", "10001"],
}


def neon(im, pts, col, halo):
    for (x, y) in pts:
        for dx in (-1, 0, 1):
            for dy in (-1, 0, 1):
                if (dx or dy) and im.getpixel((min(31, max(0, x + dx)), min(31, max(0, y + dy))))[:3] == (20, 16, 24):
                    put(im, x + dx, y + dy, halo)
    for (x, y) in pts:
        put(im, x, y, col)
    for (x, y) in pts[::3]:
        put(im, x, y, mix(col, c("#ffffff"), 0.55))


def pintar_letrero():
    """Letrero de neón (32x32; se usa la franja de 6 a 26): marco cian, copa amarilla y BAR en rosa."""
    t = img(32, 32)
    rect(t, 0, 0, 31, 31, c("#141018"))
    marco = [(x, 7) for x in range(2, 30)] + [(x, 24) for x in range(2, 30)] + [(1, y) for y in range(8, 24)] + [(30, y) for y in range(8, 24)]
    neon(t, marco, c("#3af0f0"), c("#16383c"))
    copa = [(3, 11), (4, 11), (5, 11), (6, 11), (7, 11), (8, 11), (9, 11), (4, 12), (8, 12), (5, 13), (7, 13), (6, 14), (6, 15), (6, 16), (6, 17),
            (6, 18), (5, 19), (4, 19), (7, 19), (8, 19)]
    neon(t, copa, c("#ffe84a"), c("#3a3416"))
    for (x, y) in ((5, 12), (6, 12), (7, 12), (6, 13)):
        put(t, x, y, c("#ff5ac8"))
    put(t, 9, 9, c("#7aff5a"))
    put(t, 8, 10, c("#7aff5a"))
    x0 = 12
    for letra in "BAR":
        pts = [(x0 + i, 12 + j) for j, fila in enumerate(LETRAS57[letra]) for i, v in enumerate(fila) if v == "1"]
        neon(t, pts, c("#ff4ab8"), c("#3a1430"))
        x0 += 6
    guardar(t, "block/letrero.png")


# ================================================================================================= plantas

HOJA = [c("#1d4414"), c("#30701f"), c("#4f9e34"), c("#94d468")]
HOJA_OSCURA = [c("#183a14"), c("#2a5e22"), c("#3f8a30"), c("#7ac05a")]
TALLO = c("#5e3e20")
TALLO_OSCURO = c("#3e2812")


def hoja_parra(im, cx, cy, r, pal):
    """Hoja de parra: tres lóbulos con nervio."""
    for (dx, dy, k) in ((0, -0.6, 1.0), (-0.7, 0.2, 0.8), (0.7, 0.2, 0.8)):
        ovalo(im, cx + dx * r * 0.7, cy + dy * r * 0.7, r * 0.62 * k, r * 0.55 * k, pal)
    put(im, round(cx), round(cy), pal[0])
    put(im, round(cx), round(cy - 1), pal[0])


def racimo(im, cx, cy, n, pal):
    """Racimo de uvas en triángulo hacia abajo (n = tamaño 1..3)."""
    filas = [(3, 0), (2, 1), (1, 2)][:max(1, n)] if n <= 3 else [(3, 0), (3, 1), (2, 2), (1, 3)]
    filas = {1: [(2, 0), (1, 1)], 2: [(3, 0), (2, 1), (1, 2)], 3: [(4, 0), (3, 1), (2, 2), (1, 3)]}[n]
    put(im, cx, cy - 1, TALLO_OSCURO)
    for (cuantas, fila) in filas:
        x0 = cx - (cuantas - 1)
        for i in range(cuantas):
            x = x0 + i * 2
            y = cy + fila * 2
            put(im, x, y, pal[1])
            put(im, x + 1, y, pal[0])
            put(im, x, y + 1, pal[0])
            put(im, x + 1, y + 1, mul(pal[0], 0.8))
            put(im, x, y, pal[2] if (i + fila) % 2 == 0 else pal[1])
    put(im, cx - (filas[0][0] - 1), cy, pal[3])


def cono_lupulo(im, cx, cy, tam, pal):
    for j in range(tam + 1):
        w = 1 if j in (0, tam) else 2
        for i in range(-w + 1, w):
            put(im, cx + i, cy + j, pal[2] if (i + j) % 2 == 0 else pal[1])
    put(im, cx, cy - 1, TALLO_OSCURO)
    put(im, cx - 1, cy + 1, pal[3])


def flores(im, puntos, col=c("#f4f0b0")):
    for (x, y) in puntos:
        put(im, x, y, col)
        put(im, x + 1, y, mul(col, 0.85))


UVA_TINTA = {
    "verde": [c("#3a5a12"), c("#6a8e20"), c("#9cc040"), c("#d8f0a0")],
    "envero": [c("#3a1430"), c("#7a3a5a"), c("#a86a50"), c("#e0b0a0")],
    "madura": [c("#1e0a26"), c("#4a1660"), c("#7a3496"), c("#c890e0")],
}
UVA_BLANCA = {
    "verde": [c("#3a5a12"), c("#6a8e20"), c("#9cc040"), c("#d8f0a0")],
    "envero": [c("#5a6a18"), c("#9aa830"), c("#c8d058"), c("#f0f4b0")],
    "madura": [c("#7a7418"), c("#b8b02a"), c("#e4dc5a"), c("#fffcc0")],
}
LUPULO = {
    "verde": [c("#3a6a1e"), c("#5a9a2e"), c("#8ac850"), c("#c8f090")],
    "envero": [c("#4a7a26"), c("#78b040"), c("#a8dc68"), c("#e0ffb0")],
    "madura": [c("#6a8a2a"), c("#9ac048"), c("#c8e47a"), c("#f4ffd0")],
}


def vid(etapa, tipo):
    """Plano de la vid (16x16) para la etapa 0..7. tipo = roja | blanca | lupulo."""
    im = img()
    r = random.Random(100 + etapa)
    alto = [4, 8, 14, 16, 16, 16, 16, 16][etapa]
    # tronco desde abajo (torcido)
    x = 8
    for y in range(15, 15 - alto, -1):
        if y < 14 and r.random() < 0.25:
            x += r.choice((-1, 1))
            x = max(6, min(10, x))
        put(im, x, y, TALLO)
        if etapa >= 3 and y > 10:
            put(im, x + 1, y, TALLO_OSCURO)
    # brazos a lo largo del alambre (alturas 10 y 5 de la textura)
    if etapa >= 2:
        for y in ((10,) if etapa == 2 else (10, 5)):
            for xx in range(0, 16):
                if (xx * 7 + y) % 9 != 0:
                    put(im, xx, y, TALLO if xx % 3 else TALLO_OSCURO)
    pal = HOJA if tipo != "lupulo" else HOJA_OSCURA
    hojas = {0: [(8, 10, 2.2)], 1: [(7, 8, 2.4), (10, 6, 2.2), (6, 11, 2.0)],
             2: [(3, 8, 2.6), (8, 5, 2.6), (12, 8, 2.6), (6, 12, 2.2), (11, 3, 2.0)]}.get(etapa)
    if hojas is None:
        hojas = []
        rr = random.Random(7 + (0 if tipo == "roja" else 3 if tipo == "blanca" else 9))
        for i in range(16 if etapa == 3 else 19):
            hojas.append((rr.uniform(1.5, 14.5), rr.uniform(1.5, 13.5), rr.uniform(2.1, 3.0)))
    for (hx, hy, hr) in hojas:
        if tipo == "lupulo":
            ovalo(im, hx, hy, hr * 0.8, hr * 0.7, pal)
            put(im, round(hx), round(hy), pal[0])
        else:
            hoja_parra(im, hx, hy, hr, pal)
    # flores, frutos
    if etapa == 4:
        flores(im, [(3, 11), (9, 7), (12, 12), (6, 4), (13, 5)], c("#e8f0a0") if tipo != "lupulo" else c("#d0f0a0"))
    if etapa >= 5:
        est = {5: "verde", 6: "envero", 7: "madura"}[etapa]
        if tipo == "lupulo":
            pal_f = LUPULO[est]
            tam = {5: 2, 6: 3, 7: 3}[etapa]
            for (x0, y0) in ((3, 6), (8, 11), (12, 6), (5, 12), (11, 1), (2, 1)):
                cono_lupulo(im, x0, y0, tam, pal_f)
        else:
            pal_f = (UVA_TINTA if tipo == "roja" else UVA_BLANCA)[est]
            n = {5: 1, 6: 2, 7: 3}[etapa]
            for (x0, y0) in ((4, 6), (11, 7), (7, 11)) if etapa < 7 else ((4, 6), (11, 6), (7, 11), (13, 12)):
                racimo(im, x0, y0, n if (x0 + y0) % 2 or etapa < 7 else n - 1, pal_f)
    return im


# ---- cultivos de suelo

def hoja_larga(im, x0, y0, x1, y1, pal, ancho=1):
    n = int(max(abs(x1 - x0), abs(y1 - y0))) + 1
    for i in range(n):
        t = i / max(1, n - 1)
        x = round(x0 + (x1 - x0) * t)
        y = round(y0 + (y1 - y0) * t)
        col = pal[2] if t < 0.5 else pal[1]
        if t > 0.85:
            col = pal[3]
        put(im, x, y, col)
        if ancho > 1 and t < 0.6:
            put(im, x + 1, y, pal[0])


AGAVE = [c("#2e5a52"), c("#4a8a7a"), c("#72b4a0"), c("#b8e4d4")]
PINA_HOJA = [c("#2a5a1a"), c("#4a8a2a"), c("#78b848"), c("#b8e088")]


def hoja_gruesa(im, x0, y0, x1, y1, w, pal, espinas=False):
    """Hoja carnosa que se afina hacia la punta (agave, piña), con luz de un lado y borde oscuro del otro."""
    dx, dy = x1 - x0, y1 - y0
    l = math.hypot(dx, dy) or 1
    nx, ny = -dy / l, dx / l
    pasos = int(l * 3) + 2
    for i in range(pasos + 1):
        t = i / pasos
        cx, cy = x0 + dx * t, y0 + dy * t
        hw = w * (1 - t) ** 0.8
        k = int(math.ceil(hw * 2)) + 1
        for j in range(-k, k + 1):
            o = j / 2
            if abs(o) > hw:
                continue
            lado = o / max(0.01, hw)
            col = pal[2] if lado < -0.2 else pal[1] if lado < 0.45 else pal[0]
            if t > 0.9:
                col = pal[3] if not espinas else c("#7a5030")
            put(im, round(cx + nx * o), round(cy + ny * o), col)
    if espinas and False:
        for i in range(2, int(l), 2):
            t = i / l
            put(im, round(x0 + dx * t + nx * (w * (1 - t) + 0.6)), round(y0 + dy * t + ny * (w * (1 - t) + 0.6)), c("#6a4a2a"))


def roseta(im, etapa, pal, n_hojas, largo, ancho, espinas=False):
    cx, base = 8, 15.5
    orden = sorted(range(n_hojas), key=lambda i: -abs(i - (n_hojas - 1) / 2))  # las de los lados primero, las del centro encima
    for i in orden:
        ang = math.pi * (0.06 + 0.88 * i / max(1, n_hojas - 1))
        l = largo * (0.8 + 0.2 * math.sin(i * 1.7) ** 2)
        x1 = cx - math.cos(ang) * l
        y1 = base - math.sin(ang) * l
        hoja_gruesa(im, cx + (i % 2) * 0.5, base, x1, y1, ancho, pal, espinas)


def arbusto(im, etapa, fruta=None, flor=False):
    alto = [5, 8, 11, 13, 14][etapa]
    line(im, 8, 15, 8, 15 - alto // 2, TALLO)
    if etapa >= 2:
        line(im, 8, 12, 5, 9, TALLO)
        line(im, 8, 11, 11, 8, TALLO)
    r = random.Random(30 + etapa)
    copa = [(8, 15 - alto + 2, 2.4)] if etapa == 0 else []
    if etapa >= 1:
        k = [0, 5, 8, 11, 12][etapa]
        for i in range(k):
            copa.append((r.uniform(3, 13), r.uniform(15 - alto + 1, 12 - etapa * 0.5), r.uniform(1.8, 2.8)))
    for (x, y, rr) in copa:
        ovalo(im, x, y, rr, rr * 0.85, HOJA)
    if flor:
        flores(im, [(4, 6), (11, 5), (7, 9), (12, 9)], c("#ffffff"))
    if fruta:
        for (x, y) in fruta[1]:
            bola(im, x, y, fruta[2], fruta[0])


LIMON = [c("#8a8a10"), c("#d8d020"), c("#f8f05a"), c("#ffffc0")]
NARANJA = [c("#9a4a08"), c("#e07a10"), c("#ffa83a"), c("#ffe0a0")]
CEREZA_CAFE = [c("#5a0a10"), c("#a01820"), c("#e03a3a"), c("#ff9a90")]
CHILE_R = [c("#6a0a0a"), c("#b81818"), c("#ee3a2a"), c("#ffa090")]
CHILE_V = [c("#1e4a10"), c("#3a8a1e"), c("#62b83a"), c("#b8e88a")]
PINA_F = [c("#8a5a10"), c("#c8901e"), c("#f0c040"), c("#fff0a0")]


def cultivo(nombre, etapa):
    im = img()
    if nombre == "agave_planta":
        roseta(im, etapa, AGAVE, [3, 5, 6, 7, 8][etapa], [4, 6, 8, 10, 12][etapa], [1.0, 1.3, 1.6, 1.9, 2.2][etapa], etapa >= 2)
        if etapa == 4:
            # la piña se asoma en el centro
            ovalo(im, 8, 14, 3, 2, [c("#6a7a3a"), c("#a8b060"), c("#d8d890"), c("#f4f4c8")])
    elif nombre == "pina_planta":
        roseta(im, etapa, PINA_HOJA, [3, 5, 7, 9, 10][etapa], [4, 6, 7, 8, 8][etapa], [0.8, 1.0, 1.2, 1.3, 1.3][etapa])
        if etapa >= 3:
            h = 3 if etapa == 3 else 5
            ovalo(im, 8, 14 - h / 2 - 1, 2.2 if etapa == 3 else 3.0, h / 2 + 0.6, PINA_F if etapa == 4 else [c("#3a6a1a"), c("#6a9a2a"), c("#9ac04a"), c("#d0e890")])
            for y in range(int(14 - h - 1), 14):
                for x in range(4, 13):
                    if im.getpixel((x, y))[3] > 0 and (x + y) % 3 == 0 and etapa == 4:
                        put(im, x, y, PINA_F[0])
            for (dx, dy) in ((0, -3), (-1, -2), (1, -2), (0, -4)):
                put(im, 8 + dx, int(14 - h - 1) + dy + 2, PINA_HOJA[2])
    elif nombre == "menta_planta":
        r = random.Random(5)
        n = [2, 4, 7, 10, 13][etapa]
        alto = [4, 6, 8, 10, 12][etapa]
        for i in range(n):
            x = r.uniform(3, 13)
            y = r.uniform(15 - alto, 14)
            line(im, round(x), 15, round(x), round(y), c("#4a7a2a"))
            ovalo(im, x, y, 1.6, 1.2, [c("#2a7a3a"), c("#3fa84e"), c("#6ad47a"), c("#b0f0b8")])
        if etapa == 4:
            flores(im, [(5, 4), (10, 3), (12, 6)], c("#d8b0f0"))
    elif nombre == "chile_planta":
        arbusto(im, etapa)
        if etapa == 3:
            for (x, y) in ((5, 10), (11, 9), (8, 12)):
                line(im, x, y, x, y + 2, CHILE_V[1])
        if etapa == 4:
            for (x, y) in ((4, 9), (11, 8), (8, 11), (13, 11), (6, 6)):
                line(im, x, y, x, y + 2, CHILE_R[2])
                put(im, x, y + 3, CHILE_R[1])
                put(im, x, y - 1, CHILE_V[1])
    else:
        fr = {"limonero": (LIMON, 1.4), "naranjo": (NARANJA, 1.5), "cafeto": (CEREZA_CAFE, 0.9)}[nombre]
        pos = [(4.5, 9.5), (11.5, 8), (7.5, 11.5), (12, 12), (6, 5.5)] if nombre != "cafeto" else \
            [(4.5, 9.5), (5.5, 10.5), (11.5, 8), (12.5, 9), (7.5, 11.5), (8.5, 12.5), (6, 5.5), (10, 6)]
        arbusto(im, etapa, (fr[0], pos, fr[1]) if etapa == 4 else None, flor=etapa == 3)
    return im


VIDES = {"vid_roja": "roja", "vid_blanca": "blanca", "lupulo_planta": "lupulo"}
CULTIVOS = ["agave_planta", "limonero", "naranjo", "cafeto", "pina_planta", "menta_planta", "chile_planta"]


# ================================================================================================= modelos

def modelos_cultivo():
    # espaldera (eje X: corre de oeste a este)
    esp = "#e"
    palo = [0, 0, 8, 16]
    alambre = [8, 0, 16, 1]
    el = [
        caja([7, 0, 7], [9, 16, 9], caras(north=(esp, [2, 0, 4, 16]), south=(esp, [2, 0, 4, 16]), east=(esp, [4, 0, 6, 16]),
                                          west=(esp, [4, 0, 6, 16]), up=(esp, [0, 0, 2, 2]), down=(esp, [0, 0, 2, 2]))),
        caja([0, 14.5, 7.5], [16, 15.5, 8.5], caras(north=(esp, [0, 4, 8, 5]), south=(esp, [0, 4, 8, 5]), up=(esp, [0, 6, 8, 7]),
                                                    down=(esp, [0, 6, 8, 7]))),
    ]
    for y in (5, 10):
        el.append(caja([0, y, 7.9], [16, y + 0.25, 8.1], caras(north=(esp, alambre), south=(esp, alambre), up=(esp, alambre), down=(esp, alambre))))
    base = {"parent": "minecraft:block/block", "render_type": "minecraft:cutout",
            "textures": {"e": f"{M}:block/espaldera", "particle": f"{M}:block/espaldera"}, "elements": el,
            "display": {"gui": {"rotation": [30, 45, 0], "scale": [0.625] * 3}}}
    modelo("block/espaldera", base)
    estado("espaldera", {"axis=x": {"model": f"{M}:block/espaldera"}, "axis=z": {"model": f"{M}:block/espaldera", "y": 90}})
    objeto_de_bloque("espaldera")
    # vides: espaldera + planta a ambos lados
    for nombre, tipo in VIDES.items():
        for e in range(8):
            guardar(vid(e, tipo), f"block/{nombre}_{e}.png")
            p = "#p"
            planos = [caja([0, 0, 6.6], [16, 16, 6.6], caras(north=(p, [0, 0, 16, 16]), south=(p, [16, 0, 0, 16]))),
                      caja([0, 0, 9.4], [16, 16, 9.4], caras(north=(p, [16, 0, 0, 16]), south=(p, [0, 0, 16, 16])))]
            if e >= 3:
                # hojas que salen un poco hacia afuera (más volumen)
                planos.append(caja([0, 0, 5.4], [16, 16, 5.4], caras(north=(p, [16, 0, 0, 16]), south=(p, [0, 0, 16, 16]))))
                planos.append(caja([0, 0, 10.6], [16, 16, 10.6], caras(north=(p, [0, 0, 16, 16]), south=(p, [16, 0, 0, 16]))))
            m = {"parent": "minecraft:block/block", "render_type": "minecraft:cutout", "ambientocclusion": False,
                 "textures": {"e": f"{M}:block/espaldera", "p": f"{M}:block/{nombre}_{e}", "particle": f"{M}:block/{nombre}_{e}"},
                 "elements": el + planos}
            modelo(f"block/{nombre}_{e}", m)
        v = {}
        for e in range(8):
            v[f"age={e},axis=x"] = {"model": f"{M}:block/{nombre}_{e}"}
            v[f"age={e},axis=z"] = {"model": f"{M}:block/{nombre}_{e}", "y": 90}
        estado(nombre, v)
    for nombre in CULTIVOS:
        v = {}
        for e in range(5):
            guardar(cultivo(nombre, e), f"block/{nombre}_{e}.png")
            modelo(f"block/{nombre}_{e}", {"parent": "minecraft:block/cross", "render_type": "minecraft:cutout",
                                             "textures": {"cross": f"{M}:block/{nombre}_{e}"}})
            v[f"age={e}"] = {"model": f"{M}:block/{nombre}_{e}"}
        estado(nombre, v)


def modelos_bar():
    # ---------------- barras
    for var in ("roble", "oscura", "marmol"):
        f, t, k = "#f", "#t", "#k"
        el = [
            tapar(caja([0, 0, 2], [16, 14, 16], caras(north=(f, [0, 2, 16, 16]), south=(f, [0, 2, 16, 16]), east=(f, [2, 2, 16, 16]),
                                                      west=(f, [0, 2, 14, 16]), down=(f, [0, 0, 16, 14]))), "east", "west", "south", "down"),
            tapar(caja([0, 14, 0], [16, 16, 16], caras(north=(k, [0, 0, 16, 2]), south=(k, [0, 0, 16, 2]), east=(k, [0, 0, 16, 2]),
                                                       west=(k, [0, 0, 16, 2]), up=(t, [0, 0, 16, 16]), down=(t, [0, 0, 16, 16]))),
                  "east", "west", "north", "south", "up"),
            # barandal de latón para los pies (del lado de los clientes) y sus soportes
            caja([0, 2.5, 0.6], [16, 3.5, 1.6], caras(north=("#l", [0, 0, 16, 1]), south=("#l", [0, 0, 16, 1]), up=("#l", [0, 0, 16, 1]),
                                                      down=("#l", [0, 0, 16, 1]))),
            caja([3, 2.75, 1.6], [4, 3.25, 2], todas("#l", [0, 0, 1, 1])),
            caja([12, 2.75, 1.6], [13, 3.25, 2], todas("#l", [0, 0, 1, 1])),
        ]
        modelo(f"block/barra_{var}", {"parent": "minecraft:block/block",
                                       "textures": {"f": f"{M}:block/barra_{var}_frente", "t": f"{M}:block/barra_{var}_tapa",
                                                    "k": f"{M}:block/barra_{var}_canto", "l": f"{M}:block/laton",
                                                    "particle": f"{M}:block/barra_{var}_frente"}, "elements": el})
        nombre = {"roble": "barra_roble", "oscura": "barra_oscura", "marmol": "barra_marmol"}[var]
        estado_orientado(nombre, f"{M}:block/barra_{var}")
        objeto_de_bloque(nombre, f"{M}:block/barra_{var}")
    # ---------------- estación de coctelería (misma forma, tapete y frente de acero)
    f, t, k = "#f", "#t", "#k"
    el = [
        tapar(caja([0, 0, 2], [16, 14, 16], caras(north=(f, [0, 2, 16, 16]), south=("#b", [0, 2, 16, 16]), east=("#b", [2, 2, 16, 16]),
                                                  west=("#b", [0, 2, 14, 16]), down=("#b", [0, 0, 16, 14]))), "east", "west", "down"),
        tapar(caja([0, 14, 0], [16, 16, 16], caras(north=(k, [0, 0, 16, 2]), south=(k, [0, 0, 16, 2]), east=(k, [0, 0, 16, 2]),
                                                   west=(k, [0, 0, 16, 2]), up=(t, [0, 0, 16, 16]), down=(t, [0, 0, 16, 16]))),
              "east", "west", "north", "up"),
        # riel de botellas "speed rail" del lado del bartender
        caja([1, 9, 16], [15, 10, 17.5], caras(north=("#c", [0, 0, 14, 1]), south=("#c", [0, 0, 14, 1]), up=("#c", [0, 0, 14, 2]),
                                               down=("#c", [0, 0, 14, 2]), east=("#c", [0, 0, 2, 1]), west=("#c", [0, 0, 2, 1]))),
    ]
    modelo("block/estacion_coctel", {"parent": "minecraft:block/block",
                                     "textures": {"f": f"{M}:block/estacion_frente", "b": f"{M}:block/barra_oscura_frente",
                                                  "t": f"{M}:block/estacion_tapa", "k": f"{M}:block/cromo", "c": f"{M}:block/cromo",
                                                  "particle": f"{M}:block/estacion_frente"}, "elements": el})
    estado_orientado("estacion_coctel", f"{M}:block/estacion_coctel")
    objeto_de_bloque("estacion_coctel")
    # ---------------- taburetes
    for color, lana in (("rojo", "red"), ("negro", "black"), ("cafe", "brown"), ("verde", "green")):
        cr, w = "#c", "#w"
        el = [caja([4, 0, 4], [12, 1, 12], todas(cr)),
              caja([7, 1, 7], [9, 9, 9], todas(cr, [6, 0, 8, 8])),
              caja([5, 4, 5], [11, 4.75, 6], todas(cr, [0, 0, 6, 1])),
              caja([5, 4, 10], [11, 4.75, 11], todas(cr, [0, 0, 6, 1])),
              caja([5, 4, 6], [6, 4.75, 10], todas(cr, [0, 0, 4, 1])),
              caja([10, 4, 6], [11, 4.75, 10], todas(cr, [0, 0, 4, 1])),
              caja([3.5, 8.5, 3.5], [12.5, 9, 12.5], todas(cr)),
              caja([3, 9, 3], [13, 12, 13], caras(north=(w, [3, 4, 13, 7]), south=(w, [3, 4, 13, 7]), east=(w, [3, 4, 13, 7]),
                                                 west=(w, [3, 4, 13, 7]), up=(w, [3, 3, 13, 13]), down=(w, [3, 3, 13, 13]))),
              caja([4, 12, 4], [12, 12.5, 12], caras(north=(w, [4, 4, 12, 5]), south=(w, [4, 4, 12, 5]), east=(w, [4, 4, 12, 5]),
                                                     west=(w, [4, 4, 12, 5]), up=(w, [4, 4, 12, 12])))]
        modelo(f"block/taburete_{color}", {"parent": "minecraft:block/block",
                                           "textures": {"c": f"{M}:block/cromo", "w": f"minecraft:block/{lana}_wool", "particle": f"minecraft:block/{lana}_wool"},
                                           "elements": el})
        estado(f"taburete_{color}", {"": {"model": f"{M}:block/taburete_{color}"}})
        objeto_de_bloque(f"taburete_{color}")
    # ---------------- estante de pared (la pared queda al sur)
    d = "#d"
    el = [caja([0, 2, 9], [16, 4, 16], todas(d)),
          caja([0, 4, 15], [16, 14, 16], todas(d)),
          caja([0, 12, 9], [16, 14, 15], caras(north=(d, [0, 0, 16, 2]), up=(d, [0, 0, 16, 6]), down=(d, [0, 0, 16, 6]),
                                               east=(d, [0, 0, 6, 2]), west=(d, [0, 0, 6, 2]))),
          caja([0, 4, 9], [16, 5, 9.6], todas("#l", [0, 0, 16, 1])),
          caja([2, 0, 13], [3, 2, 16], todas("#h")), caja([13, 0, 13], [14, 2, 16], todas("#h")),
          caja([2, 0, 15], [3, 4, 16], todas("#h")), caja([13, 0, 15], [14, 4, 16], todas("#h"))]
    modelo("block/estante_botellas", {"parent": "minecraft:block/block",
                                      "textures": {"d": "minecraft:block/dark_oak_planks", "l": f"{M}:block/laton", "h": "minecraft:block/iron_block",
                                                   "particle": "minecraft:block/dark_oak_planks"}, "elements": el})
    estado_orientado("estante_botellas", f"{M}:block/estante_botellas")
    objeto_de_bloque("estante_botellas")
    # ---------------- letrero de neón (pegado a la pared del sur)
    el = [caja([0, 3, 15], [16, 13, 16], caras(north=("#n", [0, 3, 16, 13]), south=("#m", [0, 0, 16, 10]), east=("#m", [0, 0, 1, 10]),
                                               west=("#m", [0, 0, 1, 10]), up=("#m", [0, 0, 16, 1]), down=("#m", [0, 0, 16, 1]))),
          caja([0, 3, 14.9], [16, 13, 14.9], caras(north=("#n", [0, 3, 16, 13])), sombra=False)]
    el[1]["forge_data"] = {"block_light": 15, "sky_light": 15}
    modelo("block/letrero_bar", {"parent": "minecraft:block/block", "render_type": "minecraft:cutout",
                                 "textures": {"n": f"{M}:block/letrero", "m": "minecraft:block/black_concrete", "particle": f"{M}:block/letrero"},
                                 "elements": el})
    estado_orientado("letrero_bar", f"{M}:block/letrero_bar")
    objeto_de_bloque("letrero_bar")
    # ---------------- dispensador de soda (3 niveles de agua)
    for i in range(3):
        fr, la, cr = "#f", "#s", "#c"
        el = [caja([2, 0, 3], [14, 14, 14], caras(north=(fr, [0, 0, 16, 16]), south=(la, [0, 0, 16, 16]), east=(la, [0, 0, 16, 16]),
                                                  west=(la, [0, 0, 16, 16]), up=(la, [0, 0, 16, 16]), down=(la, [0, 0, 16, 16]))),
              caja([3, 14, 4], [13, 14.75, 13], todas(cr)),
              caja([6, 5.5, 1], [10, 7, 3], todas(cr)),
              caja([7.5, 4, 1.5], [8.5, 5.5, 2.5], todas(cr, [0, 0, 1, 2])),
              caja([9.5, 7, 1.5], [10.5, 9, 2.5], caras(north=("#r", [0, 0, 1, 2]), south=("#r", [0, 0, 1, 2]), east=("#r", [0, 0, 1, 2]),
                                                              west=("#r", [0, 0, 1, 2]), up=("#r", [0, 0, 1, 1]))),
              caja([4, 0, 0.5], [12, 1, 3], todas(cr))]
        modelo(f"block/dispensador_soda_{i}", {"parent": "minecraft:block/block",
                                               "textures": {"f": f"{M}:block/dispensador_frente_{i}", "s": f"{M}:block/dispensador_lado",
                                                            "c": f"{M}:block/cromo", "r": "minecraft:block/red_concrete",
                                                            "particle": f"{M}:block/dispensador_lado"}, "elements": el})
    v = {}
    for f, r in ROT.items():
        for a in range(9):
            i = 0 if a == 0 else 1 if a <= 4 else 2
            v[f"agua={a},facing={f}"] = {"model": f"{M}:block/dispensador_soda_{i}", **({"y": r} if r else {})}
    estado("dispensador_soda", v)
    objeto_de_bloque("dispensador_soda", f"{M}:block/dispensador_soda_2")
    # ---------------- puesto (solo partícula: lo dibuja el renderer)
    modelo("block/puesto", {"textures": {"particle": "minecraft:block/glass"}})
    estado("puesto", {"": {"model": f"{M}:block/puesto"}})


def modelos_procesos():
    # ---------------- tina
    t, d = "#t", "#d"
    el = [caja([0, 0, 0], [16, 2, 16], caras(north=(t, [0, 14, 16, 16]), south=(t, [0, 14, 16, 16]), east=(t, [0, 14, 16, 16]),
                                             west=(t, [0, 14, 16, 16]), up=(d, [0, 0, 16, 16]), down=(t, [0, 0, 16, 16])))]
    paredes = [([0, 2, 0], [2, 11, 16]), ([14, 2, 0], [16, 11, 16]), ([2, 2, 0], [14, 11, 2]), ([2, 2, 14], [14, 11, 16])]
    for (a, b) in paredes:
        el.append(caja(a, b, caras(north=(t, [a[0], 5, b[0], 14]) if a[2] == 0 else (d, [a[0], 5, b[0], 14]),
                                   south=(t, [a[0], 5, b[0], 14]) if b[2] == 16 else (d, [a[0], 5, b[0], 14]),
                                   east=(t, [a[2], 5, b[2], 14]) if b[0] == 16 else (d, [a[2], 5, b[2], 14]),
                                   west=(t, [a[2], 5, b[2], 14]) if a[0] == 0 else (d, [a[2], 5, b[2], 14]),
                                   up=(t, [0, 0, 2, 16]))))
    # asas
    for (a, b) in (([-1, 8, 6], [0, 9, 10]), ([16, 8, 6], [17, 9, 10])):
        el.append(caja(a, b, todas("#h")))
    modelo("block/tina", {"parent": "minecraft:block/block",
                          "textures": {"t": f"{M}:block/tina", "d": f"{M}:block/tina_dentro", "h": "minecraft:block/iron_block",
                                       "particle": f"{M}:block/tina"}, "elements": el})
    estado("tina", {"": {"model": f"{M}:block/tina"}})
    objeto_de_bloque("tina")
    # ---------------- barril (de pie, con canilla al frente)
    for cerrado in (False, True):
        l, tp = "#l", "#t"
        el = [caja([1, 0, 1], [15, 16, 15], caras(north=(l, [1, 0, 15, 16]), south=(l, [1, 0, 15, 16]), east=(l, [1, 0, 15, 16]),
                                                  west=(l, [1, 0, 15, 16]), up=(tp, [1, 1, 15, 15]), down=("#b", [1, 1, 15, 15]))),
              caja([0.5, 4, 0.5], [15.5, 12, 15.5], caras(north=(l, [0, 4, 16, 12]), south=(l, [0, 4, 16, 12]), east=(l, [0, 4, 16, 12]),
                                                          west=(l, [0, 4, 16, 12]), up=(l, [0, 0, 16, 1]), down=(l, [0, 0, 16, 1]))),
              # canilla
              caja([7, 4, -1.5], [9, 6, 0.5], todas("#h")),
              caja([7.5, 2.5, -1.5], [8.5, 4, -0.5], todas("#h")),
              caja([7.5, 6, -1], [8.5, 7.5, 0], todas("#h"))]
        if cerrado:
            el.append(caja([2, 16, 2], [14, 16.5, 14], caras(up=("#b", [2, 2, 14, 14]), north=(l, [2, 0, 14, 1]), south=(l, [2, 0, 14, 1]),
                                                             east=(l, [2, 0, 14, 1]), west=(l, [2, 0, 14, 1]))))
        n = "barril_cerrado" if cerrado else "barril"
        modelo(f"block/{n}", {"parent": "minecraft:block/block",
                              "textures": {"l": f"{M}:block/barril_lado", "t": f"{M}:block/barril_tapa" if cerrado else f"{M}:block/barril_abierto",
                                           "b": f"{M}:block/barril_tapa", "h": "minecraft:block/iron_block", "particle": f"{M}:block/barril_lado"},
                              "elements": el})
    estado_orientado("barril", None, [("cerrado=false", f"{M}:block/barril"), ("cerrado=true", f"{M}:block/barril_cerrado")])
    objeto_de_bloque("barril", f"{M}:block/barril_cerrado")
    # ---------------- alambique de cobre
    co, pa = "#c", "#p"
    el = [caja([2, 0, 2], [14, 9, 14], todas(co)),
          caja([1.5, 2, 1.5], [14.5, 3, 14.5], todas("#h")),
          caja([2.5, 9, 2.5], [13.5, 10, 13.5], todas(co)),
          caja([5, 10, 5], [11, 12, 11], todas(pa)),
          caja([6, 12, 6], [10, 14, 10], todas(pa)),
          caja([7, 14, 7], [9, 15, 9], todas(pa)),
          # cuello de cisne hacia el frente y bajada al pico
          caja([7, 13, 2], [9, 15, 7], todas(co)),
          caja([7, 11, 0.5], [9, 15, 2.5], todas(co)),
          caja([7.5, 10, 0.75], [8.5, 11, 1.75], todas("#h")),
          # termómetro
          caja([11, 5, 1.5], [12.5, 8.5, 2], caras(north=("#g", [0, 0, 2, 4]), east=("#h", [0, 0, 1, 4]), west=("#h", [0, 0, 1, 4]),
                                                   up=("#h", [0, 0, 2, 1]))),
          # patas
          caja([2, 0, 2], [4, 1, 4], todas("#h")), caja([12, 0, 2], [14, 1, 4], todas("#h")),
          caja([2, 0, 12], [4, 1, 14], todas("#h")), caja([12, 0, 12], [14, 1, 14], todas("#h"))]
    modelo("block/alambique", {"parent": "minecraft:block/block",
                               "textures": {"c": f"{M}:block/cobre", "p": f"{M}:block/cobre_patina", "h": "minecraft:block/iron_block",
                                            "g": "minecraft:block/redstone_block", "particle": f"{M}:block/cobre"}, "elements": el})
    estado_orientado("alambique", f"{M}:block/alambique")
    objeto_de_bloque("alambique")


def etiquetas():
    """Los cultivos mantienen la tierra arada (si no, se seca, se vuelve tierra y la planta se rompe)."""
    import json as _j
    d = os.path.join(os.path.dirname(ASSETS), "..", "data", "minecraft", "tags", "blocks")
    os.makedirs(d, exist_ok=True)
    vals = [f"{M}:{n}" for n in list(VIDES) + CULTIVOS]
    with open(os.path.join(d, "maintains_farmland.json"), "w", encoding="utf-8") as fh:
        _j.dump({"replace": False, "values": vals}, fh, indent=2)


def generar():
    etiquetas()
    pintar_materiales()
    pintar_barras()
    pintar_estacion()
    pintar_dispensador()
    pintar_letrero()
    modelos_cultivo()
    modelos_bar()
    modelos_procesos()


if __name__ == "__main__":
    generar()
    print("bloques listos")
