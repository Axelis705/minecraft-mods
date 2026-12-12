"""Siluetas para las láminas de los espiritines (alas, aletas, hojas, llamas, orejas, estrellas…).

Cada `f_algo(...)` devuelve una función `fn(u, v)` con u y v de 0 a 1 (u = a lo largo, v = hacia arriba) que da el color de ese punto
o None si queda fuera de la silueta. `silueta(fn, ...)` la convierte en un pintor de lámina y le dibuja el contorno (un píxel más
oscuro en la orilla, como se pinta a mano).
"""
import math

from modelado import fijo, luz, mix


def clamp(t, a=0.0, b=1.0):
    return a if t < a else b if t > b else t


def silueta(fn, borde=0.34, inv=False, vinv=False, girar=False):
    """borde: cuánto se oscurece la orilla (o un color fijo, o None para no dibujarla). inv: u al revés (para el lado -x).
    vinv: v al revés. girar: intercambia u y v (la forma crece hacia arriba en vez de a lo largo)."""
    def f(p):
        def ev(a, b):
            if a < 0 or b < 0 or a >= p.na or b >= p.nb:
                return 0  # fuera del lienzo: no cuenta como orilla
            u = (a + 0.5) / p.na
            v = (b + 0.5) / p.nb
            if inv:
                u = 1 - u
            if vinv:
                v = 1 - v
            if girar:
                u, v = v, u
            return fn(u, v)
        c = ev(p.a, p.b)
        if c is None or c == 0:
            return None
        if borde is not None:
            for da, db in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                if ev(p.a + da, p.b + db) is None:
                    if isinstance(borde, tuple):
                        return borde
                    o = luz(c[:3], -borde)
                    return fijo(o) if len(c) == 4 else o
        return c
    return f


def arte(filas, colores, espejo=False):
    """Un dibujo hecho letra por letra (la primera fila es la de arriba). '.' = nada."""
    def f(p):
        fila = filas[min(len(filas) - 1, (p.nb - 1 - p.b) * len(filas) // p.nb)]
        k = min(len(fila) - 1, p.a * len(fila) // p.na)
        ch = fila[len(fila) - 1 - k] if espejo else fila[k]
        return colores.get(ch)
    return f


def _seg(u, v, a, b):
    """Distancia del punto (u, v) al segmento a-b."""
    ax, ay = a
    bx, by = b
    dx, dy = bx - ax, by - ay
    t = clamp(((u - ax) * dx + (v - ay) * dy) / max(1e-9, dx * dx + dy * dy))
    return math.hypot(u - ax - dx * t, v - ay - dy * t)


# ---------------------------------------------------------------------- fuego
def f_flama(c0, c1, c2, lenguas=((0.5, 0.40, 1.0, 0.10), (0.2, 0.19, 0.62, -0.07), (0.8, 0.19, 0.52, 0.07))):
    """Una llama (crece hacia arriba): c0 por fuera, c1 en medio, c2 el corazón. lenguas: (centro, ancho, alto, vaivén)."""
    def fn(u, v):
        mejor = None
        for cx, w, h, sw in lenguas:
            if v > h:
                continue
            vv = v / h
            ancho = w * (math.sin(min(1.0, vv / 0.28) * math.pi / 2) if vv < 0.28 else (1 - (vv - 0.28) / 0.72) ** 0.8)
            d = abs(u - cx - sw * math.sin(vv * 4.2) * vv)
            if d < ancho:
                r = d / ancho
                q = 0 if (r < 0.42 and vv < 0.62) else 1 if (r < 0.78 and vv < 0.86) else 2
                mejor = q if mejor is None else min(mejor, q)
        if mejor is None:
            return None
        return fijo((c2, c1, c0)[mejor])
    return fn


def f_ala_dragon(dedo, m0, m1, brilla=False):
    """Ala de dragón o de murciélago: brazo, tres dedos y la tela entre ellos con la orilla en ondas. Raíz en u = 0."""
    W = (0.30, 0.90)
    puntas = [(0.985, 0.66), (0.86, 0.14), (0.56, 0.03), (0.27, 0.10)]
    pts = [(0.0, 0.36)] + puntas[::-1]

    def arriba(u):
        if u < W[0]:
            return 0.74 + (W[1] + 0.06 - 0.74) * (u / W[0])
        return W[1] + 0.06 + (puntas[0][1] + 0.06 - W[1] - 0.06) * ((u - W[0]) / (1 - W[0])) ** 1.35

    def abajo(u):
        for (u0, v0), (u1, v1) in zip(pts, pts[1:]):
            if u0 <= u <= u1:
                s = (u - u0) / (u1 - u0)
                return v0 + (v1 - v0) * s + 0.17 * math.sin(math.pi * s) * (1.0 if u1 < 0.9 else 0.25)
        return 2.0

    def fn(u, v):
        if not (abajo(u) <= v <= arriba(u)):
            return None
        d = min([_seg(u, v, (0.0, 0.78), W)] + [_seg(u, v, W, t) for t in puntas])
        if d < 0.036:
            return fijo(dedo) if brilla else dedo
        g = clamp((arriba(u) - v) / max(0.05, arriba(u) - abajo(u)))
        c = mix(m0, m1, g * 0.9 + 0.1 * u)
        if d < 0.075:
            c = mix(c, dedo, 0.4)  # la sombra que hace el hueso sobre la tela
        elif v - abajo(u) < 0.055:
            c = luz(c, 0.22)  # la orilla, más delgada, deja pasar la luz
        elif int(u * 23 + v * 5) % 5 == 0:
            c = luz(c, -0.10)  # pliegues de la tela
        return fijo(c) if brilla else c
    return fn


# ---------------------------------------------------------------------- agua
def f_aleta(c, claro, rayo, n=5, a0=-68, a1=68, parejo=False, grueso=0.10):
    """Aleta en abanico desde (0, 0.5): rayos gruesos que salen de la raíz y la tela entre ellos, con la orilla en ondas (cada
    onda termina en la punta de un rayo)."""
    def fn(u, v):
        y = (v - 0.5) * 2
        r = math.hypot(u, y)
        th = math.degrees(math.atan2(y, u))
        if th < a0 or th > a1 or r < 0.04:
            return None
        t = (th - a0) / (a1 - a0)
        fr = (t * n) % 1.0
        borde = 0.97 - (0.0 if parejo else 0.12) * (0.5 + 0.5 * math.cos(fr * 2 * math.pi))
        if r >= borde:
            return None
        if abs(fr - 0.5) < grueso * (1.15 - 0.6 * r):
            return fijo(rayo)
        # la tela: más clara hacia la orilla, con una franja suave a media aleta
        g = r ** 1.3
        if 0.52 < r / borde < 0.60:
            g *= 0.75
        return fijo(mix(c, claro, g))
    return fn


def f_cola_pez(c, claro, rayo, abre=62):
    """Cola de pez con horquilla: abanico desde (0, 0.5) más largo en las orillas que en el centro."""
    def fn(u, v):
        y = (v - 0.5) * 2
        r = math.hypot(u, y)
        th = math.degrees(math.atan2(y, u))
        if abs(th) > abre:
            return None
        t = abs(th) / abre
        borde = 0.56 + 0.42 * t ** 0.85
        if r >= borde or r < 0.03:
            return None
        if int(abs(th) / 9.5) % 2 == 1 and r > 0.25 and abs((abs(th) / 9.5) % 1 - 0.5) < 0.2:
            return fijo(rayo)
        return fijo(mix(c, claro, (r / borde) ** 1.5))
    return fn


def f_branquia(c, claro):
    """Branquia de ajolote: un tallito con flequitos (raíz en u = 0)."""
    def fn(u, v):
        d = abs(v - 0.5)
        env = 0.5 * math.sin(math.pi * clamp(u * 0.9 + 0.08) ** 0.75)
        if d < 0.11 and u < 0.93:
            return fijo(c)
        if u > 0.1 and d < env and (u * 6.2) % 1.0 < 0.56:
            return fijo(mix(c, claro, d / 0.5))
        return None
    return fn


def f_cresta(c, claro, rayo, picos=5, alto0=0.55):
    """Aleta del lomo (crece hacia arriba, va a lo largo de u): un arco con picos y rayos."""
    def fn(u, v):
        fr = (u * picos) % 1.0
        tope = (alto0 + (1 - alto0) * math.sin(math.pi * u) ** 0.6) * (0.86 + 0.14 * math.sin(fr * math.pi))
        if v >= tope or u < 0.01 or u > 0.99:
            return None
        if fr < 0.13:
            return fijo(rayo)
        return fijo(mix(c, claro, v / max(0.05, tope)))
    return fn


# ---------------------------------------------------------------------- tierra
def f_hoja(c, claro, nervio, ancho=0.5, muescas=0.0):
    """Una hoja: tallo en u = 0, punta en u = 1, nervio al centro y nervaduras a los lados."""
    def fn(u, v):
        if u < 0.03:
            return None
        w = ancho * math.sin(math.pi * clamp(u) ** 0.85) ** 0.75
        if muescas:
            w *= 1 - muescas * (0.5 + 0.5 * math.cos(u * 9 * math.pi))
        d = abs(v - 0.5)
        if d >= w:
            return None
        if d < 0.055:
            return nervio
        if ((u * 5.2 - d * 2.6) % 1.0) < 0.17 and d < w - 0.06:
            return nervio
        return mix(c, claro, clamp(u * 0.8 + (0.25 if v > 0.5 else 0.0)))
    return fn


def f_pasto(c, claro, n=4):
    """Un mechón de pasto o musgo (crece hacia arriba)."""
    def fn(u, v):
        k = min(n - 1, int(u * n))
        cu = (k + 0.5) / n
        alto = 0.55 + 0.45 * ((k * 7 + 3) % 5) / 4
        if v >= alto:
            return None
        w = (0.5 / n) * (1 - v / alto) ** 0.7
        if abs(u - cu - 0.05 * math.sin(v * 3 + k)) >= w + 0.01:
            return None
        return mix(c, claro, v / alto)
    return fn


def f_flor(petalo, claro, centro, n=5):
    """Una flor vista de frente o desde arriba."""
    def fn(u, v):
        x, y = (u - 0.5) * 2, (v - 0.5) * 2
        r = math.hypot(x, y)
        if r < 0.26:
            return fijo(centro)
        th = math.atan2(y, x)
        borde = 0.55 + 0.42 * abs(math.cos(th * n / 2))
        if r >= borde:
            return None
        return fijo(mix(claro, petalo, r / borde))
    return fn


# ---------------------------------------------------------------------- aire
def f_pluma(c, claro, eje):
    """Una pluma: cañón en u = 0, punta redonda en u = 1, con sus barbas."""
    def fn(u, v):
        if u < 0.02:
            return None
        d = abs(v - 0.5)
        if u < 0.16:
            return eje if d < 0.09 else None
        w = 0.47 * math.sin(math.pi * clamp((u - 0.16) / 0.84) ** 0.55) ** 0.6
        if d >= w:
            return None
        if d < 0.06:
            return eje
        if ((u * 6 + d * 3.5) % 1.0) < 0.14:
            return luz(c, -0.16)
        return mix(c, claro, clamp(u))
    return fn


def arco_ala(u):
    """La orilla de arriba de un ala de plumas (sube hasta media ala y baja hacia la punta)."""
    return 0.60 + 0.37 * math.sin(min(1.0, u / 0.5) * math.pi / 2) - 0.34 * max(0.0, (u - 0.5) / 0.5) ** 1.7


def f_plumas(c, punta, linea, n=7, largo=1.0):
    """Una fila de plumas que cuelga del arco del ala (raíz en u = 0). largo: 1 = las plumas largas de la orilla; menos = las
    filas de arriba, más cortas. Varias filas, una delante de otra, dan un ala con relieve."""
    def abajo(u):
        k = min(n - 1, int(u * n))
        cu = (k + 0.5) / n
        s = (u * n - k) * 2 - 1
        return arco_ala(cu) - largo * (0.40 + 0.46 * math.sin(math.pi * min(1.0, cu * 1.08)) ** 0.9) + 0.11 * math.sqrt(largo) * (
            1 - math.sqrt(max(0.0, 1 - s * s)))

    def fn(u, v):
        t_, b_ = arco_ala(u), abajo(u)
        if not (b_ <= v <= t_) or u > 0.995:
            return None
        f = (t_ - v) / max(0.05, t_ - b_)
        if (u * n) % 1.0 < 0.11 and f > 0.2:
            return linea
        if abs(((u * n) % 1.0) - 0.55) < 0.06 and f > 0.35:
            return luz(mix(c, punta, f ** 1.5), 0.12)  # el cañón de la pluma
        return mix(c, punta, f ** 1.5)
    return fn


def f_ala_pluma(c0, c1, c2, linea, n=7):
    """Ala de plumas en tres filas (raíz en u = 0): las de arriba cortas, las de la orilla largas y redondas."""
    def arriba(u):
        return 0.60 + 0.37 * math.sin(min(1.0, u / 0.5) * math.pi / 2) - 0.34 * max(0.0, (u - 0.5) / 0.5) ** 1.7

    def abajo(u):
        k = min(n - 1, int(u * n))
        cu = (k + 0.5) / n
        largo = 0.14 + 0.46 * math.sin(math.pi * min(1.0, cu * 1.08)) ** 0.9
        s = (u * n - k) * 2 - 1
        return arriba(cu) - 0.26 - largo + 0.11 * (1 - math.sqrt(max(0.0, 1 - s * s)))

    def fn(u, v):
        t_, b_ = arriba(u), abajo(u)
        if not (b_ <= v <= t_) or u > 0.995:
            return None
        s = (u * n) % 1.0
        f = (t_ - v) / max(0.05, t_ - b_)
        s2 = (u * n * 1.5 + 0.5) % 1.0
        if f < 0.24:
            return c0
        if f < 0.24 + 0.05 * (1 - abs(s2 * 2 - 1)) + 0.03:
            return linea
        if f < 0.52:
            return linea if s2 < 0.1 else c1
        if f < 0.52 + 0.05 * (1 - abs(s * 2 - 1)) + 0.03:
            return linea
        return linea if s < 0.1 else mix(c1, c2, (f - 0.52) / 0.48)
    return fn


# ---------------------------------------------------------------------- luz
def f_estrella(c0, c1, puntas=5, hondo=0.42, giro=90):
    """Estrella de puntas rectas (5 por omisión). c1 al centro, c0 hacia las puntas."""
    def fn(u, v):
        x, y = (u - 0.5) * 2, (v - 0.5) * 2
        r = math.hypot(x, y)
        if r < 1e-6:
            return fijo(c1)
        paso = 2 * math.pi / puntas
        a = (math.atan2(y, x) - math.radians(giro)) % paso
        if a > paso / 2:
            a = paso - a
        # la orilla va de la punta (ángulo 0, radio 1) al hueco (ángulo paso/2, radio `hondo`)
        x0, y0 = 0.97, 0.0
        x1, y1 = hondo * math.cos(paso / 2), hondo * math.sin(paso / 2)
        dx, dy = x1 - x0, y1 - y0
        den = math.cos(a) * dy - math.sin(a) * dx
        borde = (x0 * dy - y0 * dx) / den if abs(den) > 1e-9 else 0
        if r >= borde:
            return None
        return fijo(mix(c1, c0, clamp(r / 0.75)))
    return fn


def f_destello(c0, c1, p=0.55):
    """Destello de cuatro puntas (una estrellita de brillo)."""
    def fn(u, v):
        x, y = abs(u - 0.5) * 2, abs(v - 0.5) * 2
        d = x ** p + y ** p
        if d >= 1:
            return None
        return fijo(c1 if d < 0.66 else c0)
    return fn


def f_aro(c0, c1, dentro=0.72):
    """Un aro (halo)."""
    def fn(u, v):
        r = math.hypot((u - 0.5) * 2, (v - 0.5) * 2)
        if r >= 0.98 or r < dentro:
            return None
        return fijo(mix(c1, c0, abs((r - dentro) / (0.98 - dentro) - 0.5) * 2))
    return fn


def f_ala_hada(c0, c1, vena, ocelo, lobulos="ab"):
    """Ala de hada o mariposa (raíz en u = 0): un lóbulo grande arriba (a) y uno chico abajo (b), con venas y un ocelo."""
    def fn(u, v):
        a1 = ((u - 0.50) / 0.49) ** 2 + ((v - 0.67) / 0.31) ** 2 if "a" in lobulos else 9
        a2 = ((u - 0.34) / 0.34) ** 2 + ((v - 0.24) / 0.23) ** 2 if "b" in lobulos else 9
        if a1 >= 1 and a2 >= 1:
            return None
        a = min(a1, a2)
        if a > 0.80:
            return fijo(vena)
        th = math.atan2(v - 0.46, u + 0.06)
        if abs(math.sin(th * 7.5)) < 0.15 and a > 0.10:
            return fijo(vena)
        if (u - 0.70) ** 2 + ((v - 0.70) * 1.25) ** 2 < 0.011 or (u - 0.42) ** 2 + ((v - 0.22) * 1.2) ** 2 < 0.006:
            return fijo(ocelo)
        return fijo(mix(c1, c0, a))
    return fn


# ---------------------------------------------------------------------- sombra y orejas
def f_oreja(c, dentro, inclin=0.0, panza=0.85):
    """Oreja en punta (crece hacia arriba)."""
    def fn(u, v):
        cx = 0.5 + inclin * v
        w = 0.5 * (1 - v) ** panza
        d = abs(u - cx)
        if d >= w:
            return None
        if d < w * 0.52 and 0.10 < v < 0.62:
            return dentro
        return c
    return fn


def f_oreja_murcielago(c, dentro, inclin=0.25):
    """Oreja grande de murciélago, con una muesca en la orilla de afuera."""
    def fn(u, v):
        cx = 0.42 + inclin * v
        w = 0.44 * (1 - v ** 1.6) ** 0.7
        d = u - cx
        if abs(d) >= w:
            return None
        if d > 0 and 0.28 < v < 0.42 and d > w * 0.55:
            return None  # la muesca
        if abs(d) < w * 0.6 and 0.08 < v < 0.72:
            return mix(dentro, c, abs(d) / max(0.01, w * 0.6) * 0.5)
        return c
    return fn


def f_oreja_larga(c, dentro, punta):
    """Oreja larga y redondeada (crece hacia arriba) con la punta de otro color."""
    def fn(u, v):
        w = 0.46 * math.sin(math.pi * clamp(v * 0.92 + 0.08) ** 0.7) ** 0.6
        d = abs(u - 0.5)
        if d >= w:
            return None
        if v > 0.74:
            return fijo(punta)
        if d < w * 0.5 and 0.1 < v < 0.66:
            return dentro
        return c
    return fn


def f_pica(c, claro):
    """Punta de cola en forma de pica o flecha (la punta mira a u = 1)."""
    def fn(u, v):
        d = abs(v - 0.5)
        if u < 0.30:
            return c if d < 0.10 else None
        w = 0.5 * (1 - (u - 0.30) / 0.70) ** 0.9
        if d >= w:
            return None
        if u < 0.42 and d < 0.5 - (0.42 - u) * 3.2 and d > 0.12 and u < 0.36:
            return None
        return fijo(mix(c, claro, clamp((u - 0.3) / 0.7) * 0.9)) if d < w * 0.55 else c
    return fn


def f_sierra(c, claro, dientes=4, cae=0.0):
    """Púas en sierra a lo largo de u (crecen hacia arriba). cae: qué tanto se van haciendo chicas hacia u = 1."""
    def fn(u, v):
        k = min(dientes - 1, int(u * dientes))
        s = (u * dientes) - k
        alto = (1 - cae * k / max(1, dientes - 1)) * (0.75 + 0.25 * ((k * 5 + 2) % 3) / 2)
        # diente inclinado hacia atrás
        tope = alto * (s / 0.72 if s < 0.72 else (1 - s) / 0.28)
        if v >= tope:
            return None
        return fijo(claro) if v > tope - 0.22 and v > 0.2 else c
    return fn


def f_voluta(c, claro):
    """Un jirón de humo o de sombra que sube ondeando."""
    def fn(u, v):
        cx = 0.5 + 0.22 * math.sin(v * 5.0) * v
        w = 0.34 * (1 - v) ** 0.6 * (0.75 + 0.25 * math.sin(v * 9))
        d = abs(u - cx)
        if d >= w:
            return None
        return fijo(mix(c, claro, clamp(1 - d / max(0.01, w)) * (1 - v * 0.5)))
    return fn
