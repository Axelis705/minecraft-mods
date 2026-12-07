"""Materiales para pintar las armas y cosas de la granja (funciones face, x, y, w, h -> color).

Caras de la Creature: top/bottom (x a lo ancho, y a lo largo en z), right/left (x a lo largo en z, y hacia abajo), front (la boca, -z) y
back (+z). La veta de la madera va a lo largo del arma (en z)."""


def mix(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def lum(c, k):
    return tuple(max(0, min(255, int(v * k))) for v in c[:3])


# ---------------------------------------------------------------- colores
ACERO, ACERO_OSC, ACERO_CLARO, ACERO_GASTADO = (58, 62, 72), (32, 34, 40), (96, 102, 116), (150, 156, 166)
PAVON = (40, 46, 62)            # acero pavonado (azulado)
NEGRO, NEGRO2 = (34, 34, 38), (52, 52, 58)
NOGAL, NOGAL_OSC, NOGAL_CLARO = (112, 62, 32), (84, 44, 22), (146, 86, 44)
ROBLE, ROBLE_OSC, ROBLE_CLARO = (166, 118, 68), (134, 90, 50), (196, 150, 96)
LATON, LATON_OSC, LATON_CLARO = (204, 164, 72), (150, 112, 40), (240, 212, 128)
COBRE = (184, 108, 62)
OLIVA, OLIVA_OSC, OLIVA_CLARO = (86, 96, 58), (60, 68, 40), (118, 128, 82)
ROJO, ROJO_OSC = (178, 38, 34), (120, 22, 22)
PVC, PVC_OSC = (232, 232, 226), (196, 198, 192)
CINTA = (150, 154, 160)
CUERO, CUERO_OSC, CUERO_CLARO = (134, 86, 46), (100, 62, 32), (166, 112, 66)
GOMA = (160, 58, 40)
CUERDA = (232, 226, 206)
VIDRIO = (120, 200, 255)
PAPA, PAPA_OSC = (196, 156, 92), (160, 120, 66)


def veta(base, osc, clara):
    """Madera con veta a lo largo (z) y nudos."""
    def f(face, x, y, w, h):
        largo = x if face in ('right', 'left') else y if face in ('top', 'bottom') else x
        trans = y if face in ('right', 'left') else x if face in ('top', 'bottom') else y
        c = base
        if (trans * 3 + (largo // 5)) % 4 == 0:
            c = osc
        elif (trans * 5 + largo // 3) % 7 == 0:
            c = clara
        if (largo * 7 + trans * 13) % 37 == 0:
            c = lum(osc, 0.8)       # nudo
        if face == 'bottom':
            c = lum(c, 0.85)
        return c
    return f


nogal = veta(NOGAL, NOGAL_OSC, NOGAL_CLARO)
roble = veta(ROBLE, ROBLE_OSC, ROBLE_CLARO)


def metal(base, osc, claro, gastado=None):
    """Metal con orillas más claras (gastadas) y arriba con brillo."""
    def f(face, x, y, w, h):
        c = base
        if face == 'top':
            c = claro if (x + y) % 5 == 0 else mix(base, claro, 0.35)
        elif face == 'bottom':
            c = osc
        else:
            if y == 0:
                c = mix(base, claro, 0.6)
            elif y == h - 1:
                c = osc
            elif (x * 3 + y * 5) % 11 == 0:
                c = mix(base, claro, 0.25)
        if gastado and (x * 7 + y * 3) % 19 == 0 and face != 'bottom':
            c = gastado
        return c
    return f


acero = metal(ACERO, ACERO_OSC, ACERO_CLARO, ACERO_GASTADO)
pavon = metal(PAVON, ACERO_OSC, (84, 96, 124), (130, 140, 160))
negro = metal(NEGRO, (22, 22, 26), NEGRO2)
laton = metal(LATON, LATON_OSC, LATON_CLARO)
oliva = metal(OLIVA, OLIVA_OSC, OLIVA_CLARO)
rojo = metal(ROJO, ROJO_OSC, (220, 80, 70))
cobre = metal(COBRE, lum(COBRE, 0.7), lum(COBRE, 1.25))


def pvc(face, x, y, w, h):
    if face == 'top':
        return (246, 246, 242) if (x + y) % 6 else PVC
    if face == 'bottom':
        return PVC_OSC
    c = PVC if y < h - 1 else PVC_OSC
    if face in ('right', 'left') and (x % 9) == 0 and y == h // 2:
        return (90, 120, 180)     # letritas azules impresas del tubo
    return c


def cinta(face, x, y, w, h):
    return CINTA if (x + y) % 3 else lum(CINTA, 1.15)


def boca(base):
    """Tubo con la boca hueca (oscura) en la cara de enfrente."""
    def f(face, x, y, w, h):
        if face == 'front':
            if 0 < x < w - 1 and 0 < y < h - 1:
                return (12, 12, 14)
            return lum(base(face, x, y, w, h), 1.15)
        return base(face, x, y, w, h)
    return f


def estriado(base, paso=2):
    """Con estrías (para empuñaduras y la bomba)."""
    def f(face, x, y, w, h):
        c = base(face, x, y, w, h)
        largo = x if face in ('right', 'left') else y
        return lum(c, 0.72) if largo % paso == 0 else c
    return f


def liso(c, top=None, bottom=None):
    def f(face, x, y, w, h):
        if face == 'top' and top:
            return top
        if face == 'bottom':
            return bottom or lum(c, 0.8)
        return c
    return f


def vidrio(face, x, y, w, h):
    if face in ('front', 'back'):
        if x == 0 and y == 0:
            return (255, 255, 255)
        return mix(VIDRIO, (20, 60, 120), (x + y) / max(1, w + h))
    return NEGRO


def fogonazo(face, x, y, w, h):
    """Estrella de luz (con transparencia en las orillas)."""
    cx, cy = (w - 1) / 2, (h - 1) / 2
    dx, dy = abs(x - cx) / max(1, w / 2), abs(y - cy) / max(1, h / 2)
    d = dx + dy
    if d > 1.05:
        return None
    if d < 0.35:
        return (255, 255, 236)
    if d < 0.7:
        return (255, 226, 120)
    return (255, 150, 40)


# ---------------------------------------------------------------- guantes de trabajo y manga de franela
GUANTE, GUANTE_OSC, GUANTE_CLARO = (150, 104, 60), (112, 74, 40), (186, 140, 90)
FRANELA_A, FRANELA_B, FRANELA_C = (170, 36, 36), (40, 30, 34), (120, 26, 30)


def guante(face, x, y, w, h):
    c = GUANTE
    if face == 'top':
        c = GUANTE_CLARO if (x + y) % 4 else GUANTE
    elif face == 'bottom':
        c = GUANTE_OSC
    if (x * 5 + y * 3) % 9 == 0:
        c = lum(c, 0.85)
    return c


def dedos(face, x, y, w, h):
    # nudillos con costura
    if face in ('front', 'top') and x % 2 == 1:
        return GUANTE_OSC
    return guante(face, x, y, w, h)


def puno(face, x, y, w, h):
    # puño tejido
    return (200, 182, 150) if (x + y) % 2 else (176, 158, 128)


def franela(face, x, y, w, h):
    a = (x // 2) % 2
    b = (y // 2) % 2
    if a and b:
        c = FRANELA_B
    elif a or b:
        c = FRANELA_C
    else:
        c = FRANELA_A
    if face == 'bottom':
        c = lum(c, 0.8)
    return c
