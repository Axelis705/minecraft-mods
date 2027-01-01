"""Motor de animación: de unas cuantas poses clave a movimiento completo, a 30 cuadros por segundo.
  * los pies se plantan (cinemática inversa): a.pies["r"] = {t: [x, z, alto, punta, giro]}
  * el arma puede quedarse clavada en el mundo (a.fija) y la mano la busca; la otra mano también la agarra (a.agarre)
  * el movimiento sale de la cadera y llega tarde a pecho, brazos y mano (TARDE)
  * nada se queda congelado: un vaivén mínimo mientras sostiene una pose
"""
import json
import math
import os
import sys

import numpy as np

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, AQUI)
sys.path.insert(0, os.path.join(AQUI, "..", "..", "axelis_core", "herramientas"))
import visor as V  # noqa: E402
from geo import Anim  # noqa: E402

FPS = 30
TARDE = {"hips": -.045, "torso": -.030, "chest": -.012, "shoulder_r": .01, "shoulder_l": .01, "hand_r": .02, "hand_l": .03, "dedos_l": .05, "halo": .05}
MODELO = V.Modelo()
NOM = [b["name"] for b in MODELO.b]
IDX = MODELO.idx
PA = [IDX[b["parent"]] if "parent" in b else -1 for b in MODELO.b]
PIV = np.array([[b["pivot"][0], 24 - b["pivot"][1], b["pivot"][2]] for b in MODELO.b])
R0 = np.array([b.get("rotation", (0, 0, 0)) for b in MODELO.b], float)


def pista(a):
    """Le agrega a una animación los campos nuevos."""
    a.pies, a.peso_pies, a.agarre, a.fija, a.ruido, a.tarde, a.mano = {}, {0: [1]}, {0: [0]}, [], 1.0, True, {0: [0]}
    a.suelta = {}
    return a


def euler(m, cerca):
    """Matriz -> (rx, ry, rz) en grados con Rz Ry Rx, la solución más cercana a la de antes."""
    sy = -m[2, 0]
    ry = math.asin(max(-1, min(1, sy)))
    if abs(sy) < .99999:
        a = (math.atan2(m[2, 1], m[2, 2]), ry, math.atan2(m[1, 0], m[0, 0]))
        b = (a[0] + math.pi, math.pi - ry, a[2] + math.pi)
    else:
        z = math.radians(cerca[2])
        a = b = (math.atan2(m[0, 1] * math.copysign(1, sy), m[1, 1]) + math.copysign(1, sy) * z if sy > 0 else math.atan2(-m[0, 1], m[1, 1]) - z, ry, z)
    mejor, r = 1e9, None
    for q in (a, b):
        q = [math.degrees(x) for x in q]
        q = [x + 360 * round((c - x) / 360) for x, c in zip(q, cerca)]
        d = sum(abs(x - c) for x, c in zip(q, cerca))
        if d < mejor:
            mejor, r = d, q
    return r


def eje(v, a):
    v = v / (np.linalg.norm(v) + 1e-9)
    c, s = math.cos(a), math.sin(a)
    K = np.array([[0, -v[2], v[1]], [v[2], 0, -v[0]], [-v[1], v[0], 0]])
    return np.eye(3) + s * K + (1 - c) * K @ K


def dos_huesos(a, obj, l1, l2, polo, signo):
    """Giros (en el mundo) del muslo y la pierna (o brazo y antebrazo) para llegar de a a obj con la rodilla hacia polo."""
    d = obj - a
    L = np.linalg.norm(d)
    L = min(max(L, abs(l1 - l2) + .3), (l1 + l2) * .9985)
    d = d / (np.linalg.norm(d) + 1e-9)
    h = np.cross(polo, d)
    h /= np.linalg.norm(h) + 1e-9
    al = math.acos(max(-1, min(1, (l1 * l1 + L * L - l2 * l2) / (2 * l1 * L))))
    be = math.acos(max(-1, min(1, (l2 * l2 + L * L - l1 * l1) / (2 * l2 * L))))
    u, l = eje(h, -al) @ d, eje(h, be) @ d
    x = h * signo
    m = []
    for y in (u, l):
        m.append(np.stack([x, y, np.cross(x, y)], 1))
    return m


def mezcla_rot(A, B, w):
    if w <= 0:
        return A
    if w >= 1:
        return B
    D = A.T @ B
    an = math.acos(max(-1, min(1, (np.trace(D) - 1) / 2)))
    if an < 1e-5:
        return B
    v = np.array([D[2, 1] - D[1, 2], D[0, 2] - D[2, 0], D[1, 0] - D[0, 1]])
    if np.linalg.norm(v) < 1e-6:
        return B if w > .5 else A
    return A @ eje(v, an * w)


def valor(c, t, L):
    return np.array(V.canal(c, min(max(t, 0), L)), float)


def sen(t, f, s):
    return math.sin(t * f * 2 * math.pi + s)


def hornear(a):
    """Devuelve {hueso: {canal: lista de (t, v)}} de la animación completa."""
    L = a.length
    n = int(round(L * FPS)) + 1
    T = [i * L / (n - 1) for i in range(n)]
    ciclo = a.loop is True
    sal = {}
    ant = {}
    for t in T:
        rot, pos, esc = np.zeros((len(NOM), 3)), np.zeros((len(NOM), 3)), np.ones((len(NOM), 3))
        for h, ch in a.bones.items():
            i = IDX[h]
            d = TARDE.get(h, 0) if a.tarde and not ciclo else 0
            tt = t + (-d)
            if ch.get("rotation") is not None:
                rot[i] = valor(ch["rotation"], tt, L)
            if ch.get("position") is not None:
                pos[i] = valor(ch["position"], tt, L)
            if ch.get("scale") is not None:
                esc[i] = valor(ch["scale"], t, L)
        if a.ruido and not ciclo:
            w = a.ruido * min(1, t / .4, (L - t) / .4)
            for h, f, am in (("torso", .31, (.9, .7, .5)), ("chest", .43, (.6, .5, .4)), ("arm_r", .37, (1.0, .7, .8)), ("arm_l", .33, (1.2, .8, .9)), ("campana", .41, (1.5, 0, 1.3))):
                for k in range(3):
                    rot[IDX[h], k] += w * am[k] * (sen(t, f, k * 2.1 + len(h)) + .5 * sen(t, f * 2.3, k + 1))
        # ---- matrices, de la raíz a las puntas
        M, loc = [None] * len(NOM), {}

        def local(i, R=None, p=None):
            R = V.rzyx(np.radians(R0[i] + rot[i])) if R is None else R
            m = np.eye(4)
            m[:3, :3] = R @ np.diag(np.where(np.abs(esc[i]) < 1e-4, 1e-4, esc[i]))
            pp = np.zeros(3) if PA[i] < 0 else PIV[PA[i]]
            m[:3, 3] = PIV[i] - pp + (pos[i] * [1, -1, 1] if p is None else p)
            return m

        def sube(i, m=None):
            M[i] = (np.eye(4) if PA[i] < 0 else M[PA[i]]) @ (local(i) if m is None else m)

        def orto(m):
            q = m[:3, :3].copy()
            return q / (np.linalg.norm(q, axis=0) + 1e-9)

        def guarda(i, R):
            e = euler(R, ant.get(i, R0[i] + rot[i]))
            ant[i] = e
            rot[i] = np.array(e) - R0[i]
        W = None
        for t0, t1, p, r in a.fija:
            if t0 <= t <= t1:
                W = np.eye(4)
                W[:3, :3] = V.rzyx(np.radians(r))
                W[:3, 3] = [p[0], 24 - p[1], p[2]]
        wp = valor(a.peso_pies, t, L)[0]
        wm = valor(a.mano, t, L)[0]
        wa = valor(a.agarre, t, L)[0]
        for i, h in enumerate(NOM):
            if h in ("leg_r", "leg_l") and a.pies and wp > 0:
                l = h[-1]
                j, k = IDX[f"leg_{l}_low"], IDX[f"foot_{l}"]
                H = M[PA[i]]
                x, z, al, pu, gi = valor(a.pies[l], t, L)
                ob = np.array([x, 24 - 3 - al, z])
                # de puntas: el tobillo sube y se adelanta alrededor de los dedos
                if pu > 0:
                    q = math.radians(pu)
                    ob = ob + np.array([0, -math.sin(q) * 7.0, -(1 - math.cos(q)) * 7.0 * .6])
                ca = (H @ np.append(PIV[i] - PIV[PA[i]], 1))[:3]
                g = math.radians(gi)
                polo = np.array([-math.sin(g) * 1.0 + (.10 if l == "l" else -.10), 0, -math.cos(g)])
                A, B = dos_huesos(ca, ob, 14.0, 12.0, polo, 1)
                F = V.roty(-g) @ V.rotx(math.radians(pu))
                HR = orto(H)
                fk = V.rzyx(np.radians(R0[i] + rot[i]))
                guarda(i, mezcla_rot(fk, HR.T @ A, wp))
                fk2 = V.rzyx(np.radians(R0[j] + rot[j]))
                guarda(j, mezcla_rot(fk2, A.T @ B, wp))
                fk3 = V.rzyx(np.radians(R0[k] + rot[k]))
                guarda(k, mezcla_rot(fk3, B.T @ F, wp))
            if h == "arm_r" and W is not None and wm > 0:
                j = IDX["arm_r_low"]
                S = M[PA[i]]
                ho = (S @ np.append(PIV[i] - PIV[PA[i]], 1))[:3]
                g = W[:3, 3]
                d = ho - g
                ob = g + d / (np.linalg.norm(d) + 1e-9) * 6.1
                A, B = dos_huesos(ho, ob, 14.5, 14.0, np.array([-.75, .5, .55]), -1)
                guarda(i, mezcla_rot(V.rzyx(np.radians(R0[i] + rot[i])), orto(S).T @ A, wm))
                guarda(j, mezcla_rot(V.rzyx(np.radians(R0[j] + rot[j])), A.T @ B, wm))
            sube(i)
            if h == "arma" and W is not None:
                m = np.linalg.inv(M[PA[i]]) @ W
                guarda(i, orto(m))
                pos[i] = (m[:3, 3] - (PIV[i] - PIV[PA[i]])) * [1, -1, 1]
                sube(i)
        # ---- lo que se suelta del cuerpo y sigue su propio camino en el mundo: {hueso: (desde, tarda, pista [x, y, z, rx, ry, rz])}
        for h, (t0, tarda, pi) in a.suelta.items():
            if t <= t0:
                continue
            i = IDX[h]
            p = valor(pi, t, L)
            w = min(1, (t - t0) / tarda)
            w = w * w * (3 - 2 * w)
            R = mezcla_rot(orto(M[i]), V.rzyx(np.radians(p[3:])), w)
            q = np.eye(4)
            q[:3, :3] = R
            q[:3, 3] = M[i][:3, 3] * (1 - w) + np.array([p[0], 24 - p[1], p[2]]) * w
            P = M[PA[i]]
            m = np.linalg.inv(P) @ q
            guarda(i, orto(m))
            pos[i] = (m[:3, 3] - (PIV[i] - PIV[PA[i]])) * [1, -1, 1]
        # ---- la mano izquierda también agarra el arma (el arma ya está puesta)
        if wa > 0:
            i, j = IDX["arm_l"], IDX["arm_l_low"]
            S = M[PA[i]]
            ho = (S @ np.append(PIV[i] - PIV[PA[i]], 1))[:3]
            g = (M[IDX["arma"]] @ np.array([0, 0, getattr(a, "donde", 8.5), 1]))[:3]
            d = ho - g
            ob = g + d / (np.linalg.norm(d) + 1e-9) * 6.0
            A, B = dos_huesos(ho, ob, 14.5, 14.0, np.array([.75, .6, .35]), -1)
            ra, rb = V.rzyx(np.radians(R0[i] + rot[i])), V.rzyx(np.radians(R0[j] + rot[j]))
            guarda(i, mezcla_rot(ra, orto(S).T @ A, wa))
            guarda(j, mezcla_rot(rb, A.T @ B, wa))
            rot[IDX["dedos_l"]] = rot[IDX["dedos_l"]] * (1 - wa) + np.array([46, 0, 0]) * wa
        for i, h in enumerate(NOM):
            for nom, v, base in (("rotation", rot[i], 0), ("position", pos[i], 0), ("scale", esc[i], 1)):
                sal.setdefault(h, {}).setdefault(nom, []).append(v.copy())
    return T, sal


def adelgaza(T, v, tol):
    """Quita los cuadros que sobran (los que caen en la recta entre sus vecinos)."""
    v = np.array(v)
    n = len(T)
    if np.ptp(v, axis=0).max() < tol:
        return [0]
    queda = {0, n - 1}
    pila = [(0, n - 1)]
    T = np.array(T)
    while pila:
        i, j = pila.pop()
        if j - i < 2:
            continue
        k = (T[i + 1:j] - T[i]) / (T[j] - T[i])
        e = np.abs(v[i] + (v[j] - v[i]) * k[:, None] - v[i + 1:j]).max(1)
        m = int(np.argmax(e))
        if e[m] > tol:
            queda.add(i + 1 + m)
            pila += [(i, i + 1 + m), (i + 1 + m, j)]
    return sorted(queda)


def a_json(a):
    T, s = hornear(a)
    compas = getattr(a, "compas", None)
    if compas:                                                                  # el mismo movimiento contado en otros tiempos
        V0, V1 = np.array(compas, float).T
        N = np.round(np.arange(0, V0[-1] + 1e-6, 1 / 60), 4)
        D = np.interp(N, V0, V1)
        s = {h: {nom: [np.array([np.interp(d, T, np.array(v)[:, c]) for c in range(np.array(v).shape[1])]) for d in D] for nom, v in ch.items()} for h, ch in s.items()}
        T = list(N)
        a.length = float(V0[-1])
        a.timeline = {f"{np.interp(float(t), V1, V0):.3f}": q for t, q in a.timeline.items() if V1[0] <= float(t) <= V1[-1]}
    b = {}
    for h, ch in s.items():
        for nom, v in ch.items():
            base = 1.0 if nom == "scale" else 0.0
            tol = {"rotation": .30, "position": .04, "scale": .006}[nom]
            if np.abs(np.array(v) - base).max() < tol * .5 and not (h in getattr(a, "clavados", ()) and nom != "scale"):
                continue
            ks = adelgaza(T, v, tol)
            r = (lambda q: [round(float(x), 2 if nom == "rotation" else 3) for x in q])
            if len(ks) == 1:
                b.setdefault(h, {})[nom] = r(v[0])
            else:
                b.setdefault(h, {})[nom] = {f"{T[k]:.3f}".rstrip("0").rstrip("."): r(v[k]) for k in ks}
                # una vuelta completa termina en cero (si no, al mezclarse con lo que sigue se desenrolla)
                if nom == "rotation" and a.loop is False and np.abs(v[-1]).max() > 180:
                    c = b[h][nom]
                    del c[list(c)[-1]]
                    c[f"{a.length - .004:.3f}"] = r(v[-1])
                    c[f"{a.length:g}"] = r(np.array(v[-1]) - 360 * np.round(np.array(v[-1]) / 360))
    d = {"loop": "hold_on_last_frame" if a.loop == "hold" else bool(a.loop), "animation_length": a.length, "bones": b}
    if a.timeline:
        d["timeline"] = a.timeline
    return d


def guardar(prefijo, anims, ruta):
    o = {"format_version": "1.8.0", "animations": {f"animation.{prefijo}.{a.name}": a_json(a) for a in anims}}
    with open(ruta, "w", encoding="utf-8") as f:
        json.dump(o, f, separators=(",", ":"))
    print(len(anims), "animaciones", os.path.getsize(ruta) // 1024, "KB")
