#!/usr/bin/env python3
"""Las animaciones del dragón del End. Cada una es una función del tiempo que devuelve cuánto se aparta cada hueso de su reposo.

Signos (con el frente en -z): x negativo levanta cuello y hocico, y echa las patas hacia adelante; x positivo levanta la cola. En las
alas, «arriba» es subir, «atras» es barrer hacia la cola.
"""
import math
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(AQUI, "..", "..", "axelis_core", "herramientas"))
from geo import Anim, save_anims  # noqa: E402

TAU = 2 * math.pi
C = "catmullrom"


def clamp(t, a=0.0, b=1.0):
    return max(a, min(b, t))


def suave(a, b, t):
    t = clamp((t - a) / (b - a))
    return t * t * (3 - 2 * t)


def curva(t, *puntos):
    """Pasa por (tiempo, valor) con entradas y salidas suaves."""
    for (t0, v0), (t1, v1) in zip(puntos, puntos[1:]):
        if t <= t1:
            return v0 + (v1 - v0) * suave(t0, t1, t)
    return puntos[-1][1]


class Pose(dict):
    """hueso -> [rx, ry, rz], y ("pos", hueso) -> [x, y, z], ("esc", hueso) -> [x, y, z]."""

    def r(self, h, x=0.0, y=0.0, z=0.0):
        a = self.setdefault(h, [0.0, 0.0, 0.0])
        a[0] += x
        a[1] += y
        a[2] += z
        return self

    def p(self, h, x=0.0, y=0.0, z=0.0):
        a = self.setdefault(("pos", h), [0.0, 0.0, 0.0])
        a[0] += x
        a[1] += y
        a[2] += z
        return self

    def e(self, h, x=1.0, y=1.0, z=1.0):
        a = self.setdefault(("esc", h), [1.0, 1.0, 1.0])
        a[0] *= x
        a[1] *= y
        a[2] *= z
        return self

    def ala(self, arriba=0, atras=0, codo=0, codo_atras=0, muneca=0, muneca_atras=0, giro=0, lados="rl"):
        for l in lados:
            s = 1 if l == "l" else -1
            self.r(f"ala_{l}", giro, -s * atras, -s * arriba)
            self.r(f"ala2_{l}", 0, -s * codo_atras, -s * codo)
            self.r(f"ala3_{l}", 0, -s * muneca_atras, -s * muneca)
        return self

    def plegar(self, k=1.0):
        """Las alas recogidas contra el cuerpo (k = 0 abiertas, 1 plegadas)."""
        self.ala(arriba=6 * k, atras=52 * k, codo=14 * k, codo_atras=-98 * k, muneca=62 * k, muneca_atras=132 * k)
        for l in "rl":
            self.e(f"tela_{l}", 1, 1, 1 - 0.60 * k)
            self.e(f"ala2_{l}", 1 - 0.12 * k, 1, 1)
            self.e(f"tela2_{l}", 1, 1, 1 - 0.72 * k)
            # el dedo del codo se acuesta sobre el antebrazo
            self.r(f"dedo_{l}", 0, (1 if l == "l" else -1) * 84 * k, 0).e(f"dedo_{l}", 1, 1, 1 - 0.2 * k)
            # la mano se cierra como un abanico: dedos y tela juntos
            self.e(f"ala3_{l}", 1 - 0.10 * k, 1, 1 - 0.80 * k)
        return self

    def cuello(self, x=0, y=0, z=0, cabeza=(0, 0, 0)):
        for i in range(1, 6):
            self.r(f"cuello{i}", x / 5, y / 5, z / 5)
        return self.r("cabeza", *cabeza)

    def cola(self, x=0, y=0, onda=0, fase=0.0, vert=0):
        for i in range(1, 9):
            k = i / 8
            self.r(f"cola{i}", x / 8 + vert * math.sin(fase - i * 0.55) * k, y / 8 + onda * math.sin(fase - i * 0.6) * (0.35 + k))
        return self


def volando(P, k=1.0):
    """El cuerpo estirado: cuello al frente, cola recta y patas recogidas."""
    for h, v in (("cuello1", 20), ("cuello2", 12), ("cuello3", 2), ("cuello4", -12), ("cuello5", -14), ("cabeza", -10)):
        P.r(h, v * k)
    for i, v in enumerate((15, 9, 3, -5, -8, -8, -6, -4)):
        P.r(f"cola{i + 1}", v * k)
    for l in "rl":
        P.r(f"brazo_{l}", 46 * k).r(f"brazo2_{l}", -58 * k).r(f"mano_{l}", 52 * k)
        P.r(f"pierna_{l}", 62 * k).r(f"pierna2_{l}", -30 * k).r(f"tobillo_{l}", 34 * k).r(f"pie_{l}", 34 * k)
    return P


def aleteo(P, f, amp=1.0, arriba=0.0):
    """f: de 0 a 1. Baja con fuerza (rápido) y sube doblando el ala (más lento)."""
    f = f % 1.0
    g = f / 0.42 * 0.5 if f < 0.42 else 0.5 + (f - 0.42) / 0.58 * 0.5
    a = math.cos(TAU * g)                                    # 1 arriba, -1 abajo
    b = math.cos(TAU * (g - 0.10))
    c = math.cos(TAU * (g - 0.19))
    sube = max(0.0, math.sin(TAU * (g - 0.5))) if g > 0.5 else 0.0
    P.ala(arriba=arriba + (-14 + 44 * a) * amp, atras=(6 * a + 10 * sube) * amp, codo=(4 + 22 * b - 16 * sube) * amp, codo_atras=-14 * sube * amp,
          muneca=(4 + 26 * c - 12 * sube) * amp, muneca_atras=22 * sube * amp, giro=(-6 * math.sin(TAU * g)) * amp)
    P.p("cuerpo", 0, -3.4 * math.cos(TAU * (g - 0.12)) * amp, 0)
    return P


def respira(P, f, k=1.0):
    s = math.sin(TAU * f)
    P.r("pecho", -1.0 * s * k).cuello(x=1.6 * math.sin(TAU * f - 0.5) * k, cabeza=(0.8 * s * k, 0, 0)).r("mandibula", (-9 + 2.2 * s) * k)
    return P.r("cadena", 4 * math.sin(TAU * f - 0.8) * k, 0, 5 * math.sin(TAU * f) * k)


# ------------------------------------------------------------------------------------------------ en el aire
def vuelo(t, L):
    P = aleteo(volando(Pose()), t / L)
    f = TAU * t / L
    P.cola(vert=4.5, fase=f, onda=2).cuello(x=3.5 * math.sin(f + 0.8), cabeza=(-3 * math.sin(f + 0.8), 0, 0))
    P.r("mandibula", -13).r("cadena", 26 + 8 * math.sin(f), 0, 6 * math.sin(f * 2))
    return P


def planeo(t, L):
    f = TAU * t / L
    P = volando(Pose()).ala(arriba=-14 + 3 * math.sin(f), codo=8, muneca=10 + 5 * math.sin(f - 0.7), atras=4)
    P.cola(vert=2.2, fase=f, onda=3.5).cuello(x=2 * math.sin(f)).r("mandibula", -13)
    return P.r("cadena", 30 + 5 * math.sin(f))


def flota(t, L):
    """Se queda en el aire casi parado, con el pecho al frente y la cadena colgando."""
    P = volando(Pose(), 0.35)
    aleteo(P, t / L, 1.12, 4)
    f = TAU * t / L
    P.r("cuerpo", -34 + 2.5 * math.sin(f)).cuello(x=34, cabeza=(8, 0, 0)).cola(x=26, vert=4, fase=f)
    for l in "rl":
        P.r(f"pierna_{l}", 14 + 5 * math.sin(f)).r(f"brazo_{l}", 6 - 5 * math.sin(f))
    return P.r("mandibula", 6).r("cadena", 30 + 6 * math.sin(f), 0, 8 * math.sin(f))


def tiron(t, L):
    """La cadena lo jala del cuello: se retuerce y aletea sin control."""
    f = TAU * t / L
    P = volando(Pose(), 0.4)
    aleteo(P, t / L * 2, 0.85, 10)
    P.r("cuerpo", -20 + 8 * math.sin(f), 0, 16 * math.sin(f)).cuello(x=-46 + 12 * math.sin(f * 2), y=22 * math.sin(f), cabeza=(26, 14 * math.sin(f * 2), 0))
    P.cola(x=-20, onda=13, fase=f * 2, vert=8).r("mandibula", 26)
    for l, s in (("r", -1), ("l", 1)):
        P.r(f"pierna_{l}", -20 + 18 * math.sin(f * 2 + s)).r(f"brazo_{l}", -26 + 20 * math.sin(f * 2 - s))
    return P.r("cadena", -30)


def caida(t, L):
    k = suave(0, L * 0.6, t)
    P = volando(Pose(), 0.4 * (1 - k))
    P.r("cuerpo", 26 * k, 0, 34 * k).ala(arriba=34 * k, codo=-20 * k, codo_atras=16 * k, muneca=34 * k, muneca_atras=26 * k)
    P.cuello(x=-34 * k, y=26 * k, cabeza=(-14 * k, 0, 18 * k)).cola(x=60 * k, onda=9, fase=t * 9)
    for l in "rl":
        P.r(f"pierna_{l}", -30 * k).r(f"brazo_{l}", -38 * k)
    return P.r("mandibula", 20)


# ------------------------------------------------------------------------------------------------ en el suelo
def parado():
    return Pose().plegar().r("mandibula", -9)


def tirado(P, k=1.0):
    """Panza al suelo, cuello tendido y alas desparramadas."""
    P.p("cuerpo", 0, -20 * k, 0).r("cuerpo", 3 * k, 0, 7 * k)
    P.r("cuello1", 40 * k, 6 * k).r("cuello2", 22 * k, 8 * k).r("cuello3", 0, 9 * k).r("cuello4", -20 * k, 9 * k).r("cuello5", -22 * k, 7 * k).r("cabeza", -18 * k, 6 * k, 14 * k)
    P.ala(arriba=-33 * k, atras=16 * k, codo=7 * k, codo_atras=-10 * k, muneca=13 * k, muneca_atras=16 * k)
    for l, s in (("r", -1), ("l", 1)):
        P.r(f"brazo_{l}", -46 * k, 0, -s * 30 * k).r(f"brazo2_{l}", -34 * k).r(f"mano_{l}", 70 * k)
        P.r(f"pierna_{l}", -42 * k, 0, -s * 26 * k).r(f"pierna2_{l}", 50 * k).r(f"tobillo_{l}", -30 * k).r(f"pie_{l}", 24 * k)
    for i, v in enumerate((10, 6, 2, -6, -8, -8, -6, -4)):
        P.r(f"cola{i + 1}", v * k, 5 * k)
    return P


def derribado(t, L):
    f = TAU * t / L
    P = tirado(Pose())
    s = math.sin(f)
    P.p("cuerpo", 0, 0.7 * s, 0).r("pecho", -2.2 * s).r("mandibula", 8 + 7 * math.sin(f - 0.6)).r("cola7", 0, 8 * math.sin(f)).r("cola8", 0, 12 * math.sin(f - 0.5))
    P.ala(muneca=4 * math.sin(f - 0.4))
    return P.r("cadena", -40)


def levanta(t, L):
    k = 1 - suave(L * 0.25, L * 0.85, t)
    sacude = math.sin(t * 22) * suave(L * 0.55, L * 0.7, t) * (1 - suave(L * 0.85, L, t))
    P = tirado(Pose(), k).plegar(suave(L * 0.5, L, t))
    P.cuello(y=20 * sacude, z=10 * sacude, cabeza=(0, 0, 16 * sacude)).cola(onda=6 * abs(sacude), fase=t * 16)
    return P.r("mandibula", -9 + 14 * k)


def idle(t, L):
    f = t / L
    P = respira(parado(), f)
    P.cola(onda=3.6, fase=TAU * f).cuello(y=5 * math.sin(TAU * f + 1.0))
    P.ala(arriba=1.6 * math.sin(TAU * f - 0.5))
    # parpadea
    P.e("ojos", 1, 1 - 0.92 * curva(f, (0.60, 0), (0.62, 1), (0.64, 1), (0.67, 0)), 1)
    return P


def walk(t, L):
    f = TAU * t / L
    P = parado()
    for l, d in (("r", 0.0), ("l", math.pi)):
        for (a, b, c), e, g in ((("pierna", "tobillo", "pie"), d, 1.0), (("brazo", "brazo2", "mano"), d + math.pi * 0.55, 0.9)):
            s, alza = math.sin(f + e), max(0.0, math.cos(f + e))
            P.r(f"{a}_{l}", 23 * s * g - 8 * alza).r(f"{b}_{l}", -26 * alza).r(f"{c}_{l}", -14 * s * g + 24 * alza)
    P.p("cuerpo", 0, 1.3 * math.cos(2 * f), 0).r("cuerpo", 0, 0, 2.4 * math.sin(f)).r("pecho", 0, 4 * math.sin(f)).r("cadera", 0, -4 * math.sin(f))
    P.cuello(x=3 * math.sin(2 * f), y=-7 * math.sin(f), cabeza=(-2 * math.sin(2 * f), 3 * math.sin(f), 0)).cola(onda=5, fase=f)
    P.ala(arriba=3 * math.sin(2 * f)).r("cadena", 8 * math.sin(2 * f), 0, 12 * math.sin(f))
    return P


def mordida(t, L):
    a = curva(t, (0, 0), (0.40, 1), (0.54, 0), (L, 0))
    b = curva(t, (0.40, 0), (0.54, 1), (0.68, 0.92), (L, 0))
    P = parado()
    P.r("cuello1", -26 * a + 40 * b).r("cuello2", -20 * a + 26 * b).r("cuello3", 6 * a + 4 * b).r("cuello4", 22 * a - 24 * b).r("cuello5", 24 * a - 26 * b)
    P.r("cabeza", 6 * a - 4 * b).r("mandibula", 40 * a + 4 * b).p("cuerpo", 0, 1.5 * a - 2.5 * b, 5 * a - 9 * b).r("cuerpo", -5 * a + 7 * b)
    for l in "rl":
        P.r(f"brazo_{l}", -5 * a + 16 * b).r(f"pierna_{l}", 4 * a + 14 * b)
    P.ala(arriba=16 * a + 10 * b, codo_atras=20 * b)
    return P.cola(x=-10 * a + 14 * b).r("cadena", 30 * b)


def coletazo(t, L):
    a = curva(t, (0, 0), (0.50, 1), (0.74, -1), (0.95, -0.7), (L, 0))
    k = curva(t, (0, 0), (0.45, 1), (1.0, 1), (L, 0))
    P = parado()
    P.r("cuerpo", 0, 24 * a, 6 * a).cuello(y=-40 * a, cabeza=(0, -14 * a, 0)).cola(x=-14 * k)
    for i in range(1, 9):
        r = curva(t - i * 0.022, (0, 0), (0.50, 1), (0.74, -1), (0.95, -0.7), (L, 0))
        P.r(f"cola{i}", 0, 17 * r)
    for l in "rl":
        P.r(f"pierna_{l}", 0, -10 * a).r(f"brazo_{l}", 0, -10 * a)
    return P.ala(arriba=14 * k).r("mandibula", 16 * k)


def aletazo(t, L):
    a = curva(t, (0, 0), (0.55, 1), (0.78, 0), (L, 0))
    b = curva(t, (0.55, 0), (0.78, 1), (1.0, 0.9), (L, 0))
    k = max(a, b)
    P = Pose().plegar(1 - k)
    P.r("cuerpo", -30 * a - 6 * b).p("cuerpo", 0, 7 * a, 4 * a - 5 * b).cuello(x=26 * a - 4 * b, cabeza=(6 * a, 0, 0)).cola(x=22 * a)
    P.ala(arriba=30 * a - 52 * b, atras=16 * a - 40 * b, codo=16 * a - 10 * b, muneca=14 * a - 16 * b)
    for l in "rl":
        P.r(f"brazo_{l}", 0 - 24 * a + 4 * b).r(f"brazo2_{l}", -34 * a).r(f"pierna_{l}", 28 * a + 6 * b)
    return P.r("mandibula", -9 + 34 * k)


def aliento(t, L):
    a = curva(t, (0, 0), (0.70, 1), (0.95, 0), (L, 0))
    b = curva(t, (0.70, 0), (0.95, 1), (L - 0.45, 1), (L, 0))
    P = parado().r("pecho", -7 * a + 3 * b)
    P.r("cuello1", -14 * a + 24 * b).r("cuello2", -16 * a + 14 * b).r("cuello4", 16 * a - 12 * b).r("cuello5", 12 * a - 10 * b)
    barre = 26 * math.sin((t - 0.95) * 2.6) * b
    P.cuello(y=barre, cabeza=(2 * b, barre * 0.25, 0)).r("mandibula", 10 * a + 42 * b).ala(arriba=20 * max(a, b), codo_atras=16 * max(a, b))
    tiembla = 1.2 * math.sin(t * 60) * b
    return P.r("cabeza", tiembla).cola(onda=3, fase=t * 4).p("cuerpo", 0, -1.5 * b, 0)


def latigazo(t, L):
    """Agita el cuello y suelta la cadena como un látigo."""
    a = curva(t, (0, 0), (0.55, 1), (0.80, -1), (1.05, -0.8), (L, 0))
    k = curva(t, (0, 0), (0.5, 1), (1.1, 1), (L, 0))
    P = parado().r("cuerpo", -10 * k, 8 * a).cuello(x=-20 * k * max(0, a) + 40 * k * max(0, -a), y=30 * a, cabeza=(-10 * a, 16 * a, 0))
    P.r("cadena", -100 * k * max(0, a) + 95 * k * max(0, -a), 0, 30 * a).ala(arriba=16 * k).cola(onda=6 * k, fase=t * 6)
    for l in "rl":
        P.r(f"brazo_{l}", 10 * k)
    return P.r("mandibula", 14 * k)


def rugido(t, L):
    a = curva(t, (0, 0), (0.45, 1), (0.7, 0), (L, 0))
    b = curva(t, (0.45, 0), (0.75, 1), (L - 0.6, 1), (L, 0))
    P = Pose().plegar(1 - b * 0.9)
    P.r("cuerpo", 5 * a - 14 * b).cuello(x=34 * a - 22 * b, y=9 * math.sin(t * 7) * b, cabeza=(8 * a - 16 * b, 0, 0)).r("mandibula", -9 + 58 * b)
    P.ala(arriba=(26 + 3 * math.sin(t * 30)) * b, codo=10 * b, muneca=14 * b).cola(x=16 * b, onda=6 * b, fase=t * 8)
    for l in "rl":
        P.r(f"brazo_{l}", 14 * b).r(f"pierna_{l}", 13 * b)
    return P.r("cabeza", 1.4 * math.sin(t * 70) * b).r("cadena", 14 * math.sin(t * 20) * b)


def despega(t, L):
    a = curva(t, (0, 0), (0.45, 1), (0.72, 0), (L, 0))
    k = suave(0.45, L, t)
    P = volando(Pose(), k).plegar(1 - suave(0.0, 0.42, t))
    P.ala(arriba=44 * a - 58 * curva(t, (0.45, 0), (0.72, 1), (L, 0)), codo=20 * a, muneca=20 * a)
    P.p("cuerpo", 0, -9 * a, 0).r("cuerpo", 4 * a - 34 * curva(t, (0.45, 0), (0.8, 1), (L, 0.4)))
    for l in "rl":
        P.r(f"brazo_{l}", -24 * a).r(f"brazo2_{l}", 0).r(f"mano_{l}", 24 * a).r(f"pierna_{l}", -24 * a).r(f"tobillo_{l}", -14 * a).r(f"pie_{l}", 38 * a)
    return P.cuello(x=14 * a).r("mandibula", 10 * a)


def muerte(t, L):
    alza = curva(t, (0, 0), (0.9, 1), (1.9, 0.9), (2.7, 0), (L, 0))
    k = suave(1.9, 3.0, t)
    P = Pose().plegar(curva(t, (0, 1), (0.8, 0.1), (L, 0)))
    P.r("cuerpo", -24 * alza).cuello(x=-26 * alza, y=16 * math.sin(t * 6) * alza, cabeza=(-14 * alza, 0, 0)).ala(arriba=24 * alza)
    tirado(P, k)
    # lo último: levanta la cabeza, mira hacia el vacío y la deja caer
    u = curva(t, (3.4, 0), (4.3, 1), (5.0, 1), (5.7, 0), (L, 0))
    P.r("cuello1", -30 * u).r("cuello2", -16 * u).r("cuello5", 14 * u).r("cabeza", 30 * u, -10 * u).r("mandibula", 34 * alza + 12 * u)
    for l in "rl":
        P.r(f"brazo_{l}", -20 * alza)
    return P.cola(x=18 * alza)


def zarpazo(t, L):
    """Dos manotazos seguidos: derecha (pega a los 0.5 s) e izquierda (0.95 s)."""
    P = parado()
    for l, s, t0, t1 in (("r", -1, 0.0, 0.50), ("l", 1, 0.42, 0.95)):
        a = curva(t, (t0, 0), (t1 - 0.20, 1), (t1 - 0.02, 0), (L, 0))                       # arma el brazo
        b = curva(t, (t1 - 0.20, 0), (t1, 1), (t1 + 0.14, 0.8), (t1 + 0.42, 0), (L, 0))     # y barre hacia adentro
        P.r(f"brazo_{l}", -78 * a - 42 * b, s * 18 * a - s * 30 * b, -s * 46 * a + s * 40 * b).r(f"brazo2_{l}", -30 * a + 26 * b).r(f"mano_{l}", 46 * a - 22 * b)
        P.r("pecho", -7 * a + 5 * b, -s * 14 * a + s * 20 * b, s * 9 * a - s * 5 * b).p("cuerpo", 0, 2.4 * a - 2.6 * b, 2.5 * a - 5 * b).r("cuerpo", -5 * a + 5 * b)
        P.cuello(x=10 * a, y=s * 16 * a - s * 22 * b, cabeza=(-4 * a + 6 * b, -s * 6 * a, -s * 10 * a + s * 8 * b)).r("mandibula", 14 * a + 26 * b)
        P.cola(y=-s * 26 * a + s * 34 * b).ala(arriba=10 * a + 6 * b, codo_atras=10 * a)
        P.r("pierna_r", 6 * a).r("pierna_l", 6 * a)
    return P


def pisoton(t, L):
    """Se para en las patas de atrás, se queda un momento arriba y cae con todo (0.9 s): de ahí salen los cristales."""
    a = curva(t, (0, 0), (0.52, 1), (0.74, 1.04), (0.90, 0), (L, 0))
    b = curva(t, (0.74, 0), (0.90, 1), (1.25, 0.85), (L, 0))
    P = Pose().plegar(1 - max(a, 0.75 * b))
    P.r("cuerpo", -40 * a + 7 * b).p("cuerpo", 0, 8 * a - 8 * b, 5 * a - 4 * b).cuello(x=30 * a + 16 * b, cabeza=(10 * a - 14 * b, 0, 0)).cola(x=34 * a + 6 * b, onda=5 * b, fase=t * 14)
    P.ala(arriba=34 * a - 24 * b, atras=10 * a, codo=16 * a - 8 * b, muneca=16 * a - 12 * b)
    for l, s in (("r", -1), ("l", 1)):
        P.r(f"brazo_{l}", -44 * a - 12 * b, 0, -s * 14 * a - s * 8 * b).r(f"brazo2_{l}", -40 * a - 14 * b).r(f"mano_{l}", 56 * a + 24 * b)
        P.r(f"pierna_{l}", 40 * a - 14 * b).r(f"pierna2_{l}", 10 * b).r(f"pie_{l}", 4 * b)
    tiembla = b * math.exp(-max(0, t - 0.9) * 5) * math.sin(t * 60)
    return P.r("mandibula", -9 + 30 * a + 44 * b).r("cabeza", 1.6 * tiembla).p("cuerpo", 0, 0.7 * tiembla, 0).r("cadena", 34 * a - 30 * b)


def forcejeo(t, L):
    """Alguien le tiene la cadena: tira hacia atrás con las alas mientras el cuello se le estira hacia abajo."""
    f = TAU * t / L
    P = aleteo(volando(Pose(), 0.55), t / L * 2, 0.98, 8)
    k = math.sin(f)
    P.r("cuerpo", -30 + 6 * math.sin(2 * f), 5 * k, 9 * k).cuello(x=52 + 8 * math.sin(2 * f + 0.6), y=20 * k, z=8 * k, cabeza=(-16 + 8 * math.sin(2 * f), 12 * math.sin(f + 0.5), 14 * k))
    P.cola(x=14, onda=11, fase=2 * f, vert=7).r("mandibula", 12 + 16 * abs(math.sin(f + 0.4)))
    for l, s in (("r", -1), ("l", 1)):
        P.r(f"pierna_{l}", 4 + 14 * math.sin(2 * f + s)).r(f"brazo_{l}", -24 + 14 * math.sin(2 * f - s), 0, -s * 14).r(f"brazo2_{l}", -20 * abs(math.sin(f + s))).r(f"mano_{l}", 24)
    return P


def nova(t, L):
    """Hecho ovillo alrededor de la estrella: las alas la abrazan, la cola se enrosca y todo le tiembla."""
    f = TAU * t / L
    k = math.sin(f)
    P = volando(Pose(), 0.55)
    P.r("cuerpo", -26 + 2 * k).p("cuerpo", 0, 1.6 * math.sin(f + 0.6), 0).cuello(x=62 + 4 * k, cabeza=(26 + 3 * k, 0, 0)).cola(x=-168 + 8 * k, vert=2.0, fase=f)
    P.ala(arriba=-6 + 4 * k, atras=-46 - 4 * k, codo=-22 + 3 * k, codo_atras=-26 - 5 * k, muneca=-26 + 4 * math.sin(f - 0.6), muneca_atras=-18 - 5 * math.sin(f - 0.6))
    for l, s in (("r", -1), ("l", 1)):
        P.r(f"brazo_{l}", -40 + 4 * k, 0, s * 12).r(f"brazo2_{l}", -30).r(f"pierna_{l}", -36 - 4 * k).r(f"tobillo_{l}", -20)
    tiembla = math.sin(t * 74)
    return P.r("cabeza", 0.9 * tiembla).r("pecho", 0.5 * tiembla).r("mandibula", 4 + 4 * k)


def picada(t, L):
    """Las alas atrás como un halcón, el cuello recto y la cola temblando."""
    f = TAU * t / L
    P = volando(Pose(), 1.0).r("cuerpo", 12, 0, 3 * math.sin(f)).cuello(x=-8, cabeza=(-4, 0, 0)).cola(x=-6, onda=2.4, fase=2 * f)
    P.ala(arriba=16 + 2 * math.sin(2 * f), atras=46, codo=-6, codo_atras=-52, muneca=20 + 3 * math.sin(2 * f + 1), muneca_atras=66)
    for l, s in (("r", -1), ("l", 1)):
        P.e(f"tela_{l}", 1, 1, 0.72).e(f"tela2_{l}", 1, 1, 0.55).r(f"dedo_{l}", 0, s * 44, 0).e(f"ala3_{l}", 1, 1, 0.50)
        P.r(f"brazo_{l}", 12).r(f"pierna_{l}", 8)
    return P.r("mandibula", 22 + 4 * math.sin(2 * f)).r("cabeza", 0.8 * math.sin(t * 66))


YC = -48


def ovillo(P, k=1.0):
    """(Video) Dormido: panza al suelo, alas recogidas, el cuello en curva con la barbilla en el piso y la cola abrazándolo."""
    P.p("cuerpo", 0, -21 * k, 0).r("cuerpo", 2 * k, 0, 0)
    for h, x, y in (("cuello1", 46, 24), ("cuello2", 26, 18), ("cuello3", 2, 0), ("cuello4", -22, -24), ("cuello5", -26, -26)):
        P.r(h, x * k, y * k)
    P.r("cabeza", -20 * k, YC * k, 0).ala(arriba=-26 * k, codo=8 * k)
    for l, s in (("r", -1), ("l", 1)):
        P.r(f"brazo_{l}", -58 * k, 0, -s * 10 * k).r(f"brazo2_{l}", -30 * k).r(f"mano_{l}", 74 * k)
        P.r(f"pierna_{l}", -46 * k, 0, -s * 14 * k).r(f"pierna2_{l}", 52 * k).r(f"tobillo_{l}", -30 * k).r(f"pie_{l}", 24 * k)
    for i, v in enumerate((14, 8, 3, -6, -9, -9, -7, -5)):
        P.r(f"cola{i + 1}", v * k, -27 * k)
    return P


def duerme(t, L):
    f = TAU * t / L
    P = ovillo(Pose().plegar())
    s = math.sin(f)
    P.p("cuerpo", 0, 0.8 * s, 0).r("pecho", -1.8 * s).r("cuello1", 1.8 * s).r("mandibula", -16 + 1.5 * s).e("ojos", 1, 0.06, 1)
    P.ala(arriba=1.6 * s)
    return P.r("cola8", 0, 5 * math.sin(f - 0.8)).r("cola7", 0, 3 * math.sin(f - 0.4)).r("cadena", -40)


def ojo(t, L):
    """Abre un ojo despacio, mira la luz, y se vuelve a dormir."""
    P = duerme(t % 5.0, 5.0)
    k = curva(t, (0, 0), (0.6, 0), (1.5, 1), (3.6, 1), (4.7, 0), (L, 0))
    P.e("ojos", 1, 1 + 14 * k, 1)
    u = curva(t, (0.8, 0), (1.8, 1), (3.5, 1), (4.8, 0), (L, 0))
    return P.r("cuello5", -4 * u).r("cabeza", -3 * u, 0, 5 * u)


def siesta(t, L):
    """(Video) Se estampa, se sacude la nieve como un perro, bosteza, se enrosca y se duerme."""
    golpe = math.exp(-max(0, t - 0.05) * 5) * math.sin(min(t, 0.6) / 0.6 * math.pi)
    caido = 1 - suave(1.1, 2.3, t)
    dorm = suave(5.3, 7.6, t)
    P = tirado(Pose(), caido).plegar(max(suave(1.6, 2.6, t) - 0.45 * curva(t, (2.3, 0), (2.7, 1), (3.3, 1), (3.8, 0), (L, 0)), 0))
    ovillo(P, dorm)
    P.p("cuerpo", 0, 5 * golpe, 0)
    # la sacudida
    k = curva(t, (2.1, 0), (2.5, 1), (3.3, 0.9), (3.8, 0), (L, 0))
    w = math.sin(t * 24)
    P.r("cuerpo", 0, 0, 7 * w * k).cuello(y=26 * w * k, z=14 * math.sin(t * 24 - 0.7) * k, cabeza=(0, 0, 24 * math.sin(t * 24 - 1.2) * k)).cola(onda=9 * k, fase=t * 22)
    # el bostezo
    b = curva(t, (3.9, 0), (4.5, 1), (5.3, 1), (5.9, 0), (L, 0))
    P.r("cuello1", -16 * b).r("cuello2", -10 * b).r("cuello5", -10 * b).r("cabeza", -16 * b, 0, 7 * b)
    P.r("mandibula", -9 + 12 * caido + 54 * b - 7 * dorm)
    ojos = curva(t, (0, 1), (0.05, 0.1), (0.7, 0.1), (0.95, 1), (1.9, 1), (2.3, 0.1), (3.5, 0.1), (3.8, 0.7), (4.4, 0.1), (5.6, 0.15), (5.9, 0.5), (6.9, 0.06), (L, 0.06))
    P.e("ojos", 1, ojos, 1)
    s = math.sin(TAU * t / 5.0) * dorm
    return P.p("cuerpo", 0, 0.8 * s, 0).r("cadena", -40 * max(caido, dorm))


CLIPS = [(duerme, 5.0, True, 30), (ojo, 6.0, False, 60), (siesta, 8.6, "hold", 172),
         (zarpazo, 1.4, False, 28), (pisoton, 2.2, False, 33), (forcejeo, 1.3, True, 20), (nova, 1.8, True, 24), (picada, 0.8, True, 14),
         (vuelo, 1.15, True, 12), (planeo, 2.6, True, 10), (flota, 0.95, True, 12), (tiron, 1.4, True, 16), (caida, 0.9, "hold", 9), (derribado, 2.6, True, 10), (levanta, 1.9, False, 20),
         (idle, 3.4, True, 68), (walk, 1.7, True, 14), (mordida, 1.15, False, 14), (coletazo, 1.45, False, 18), (aletazo, 1.5, False, 16), (aliento, 3.2, False, 30), (latigazo, 1.6, False, 18),
         (rugido, 2.6, False, 30), (despega, 1.2, False, 14), (muerte, 6.4, "hold", 50)]
NOMBRES = {"muerte": "death"}


def guardar(ruta):
    anims = []
    for fn, L, bucle, n in CLIPS:
        a = Anim(NOMBRES.get(fn.__name__, fn.__name__), L, bucle)
        cuadros = [(round(L * i / n, 4), fn(L * i / n, L)) for i in range(n + 1)]
        huesos = []
        for _, p in cuadros:
            huesos += [h for h in p if h not in huesos]
        for h in huesos:
            clave = isinstance(h, tuple)
            cero = [1.0, 1.0, 1.0] if clave and h[0] == "esc" else [0.0, 0.0, 0.0]
            v = {t: (p.get(h, cero), C) for t, p in cuadros}
            if bucle is True:
                v[round(L, 4)] = v[0.0]
            if all(abs(x - y) < 1e-3 for q, _ in v.values() for x, y in zip(q, cero)):
                continue
            (a.pos if clave and h[0] == "pos" else a.scale if clave else a.rot)(h[1] if clave else h, v)
        anims.append(a)
    save_anims("dragon_end", anims, ruta)
    return len(anims)
