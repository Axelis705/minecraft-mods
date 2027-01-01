"""Ver una época sin abrir el juego: python3 mirador.py salida.png epoca az_camara alto_mira [t] [cambio 0..1] [antes] [dist] ... (usa los mismos shaders y escenarios)"""
import json
import math
import os
import re
import sys

import moderngl
import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import verm  # noqa: E402
import visor as V  # noqa: E402

NOM = {1: "pasado", 2: "futuro", 3: "caida"}
R = V.RES


def rot(eje, g):
    a = math.radians(g)
    c, s = math.cos(a), math.sin(a)
    m = np.eye(4)
    i, j = {"x": (1, 2), "y": (2, 0), "z": (0, 1)}[eje]
    m[i, i] = m[j, j] = c
    m[i, j], m[j, i] = -s, s
    return m


def tra(x, y, z):
    m = np.eye(4); m[:3, 3] = x, y, z
    return m


def adelante(g):
    a = math.radians(g)
    return np.array([-math.sin(a), 0, math.cos(a)])


def suave(a, b, x):
    k = min(1, max(0, (x - a) / (b - a)))
    return k * k * (3 - 2 * k)


def matriz(q, t, entra, sale, epoca, rumbo):
    """Lo mismo que Mundo.java."""
    az = q["az"] + q.get("orbita", 0) * t
    y = q["y"]
    if "sube" in q:
        a, l = q["tramo"]
        y = a + (y - a + q["sube"] * t) % l
    ta = q.get("tarda", 0)
    k = min(1, max(0, (entra - ta) / max(.05, 1 - ta))) if entra < 1 else 1
    k = 1 - (1 - k) ** 3
    y -= (1 - k) * q.get("desde", 100)
    c = q.get("corte")
    c = list(c) if c else None
    if c and "crece" in q:
        a, b, du = q["crece"]
        c[1] = a + (b - a) * min(1, t / du)
        if q.get("sobre"):
            pass
    f = adelante(rumbo + az)
    M = tra(f[0] * q["d"], y, f[2] * q["d"]) @ rot("y", -(rumbo + az) + q.get("giro", 0) + q.get("vel", 0) * t)
    if q.get("cuelga"):
        M = M @ tra(0, 26 * q["s"] / 16, 0) @ rot("x", q["mece"][0] * math.sin(t / q["mece"][1] * math.tau)) @ tra(0, -26 * q["s"] / 16, 0)
    elif "mece" in q:
        M = M @ rot("y", q["mece"][0] * math.sin(t / q["mece"][1] * math.tau))
    if "ladea" in q:
        M = M @ rot("z", q["ladea"])
    if "incl" in q:
        M = M @ rot("x", q["incl"] + q.get("tumba", 0) * t)
    if "rueda" in q:
        M = M @ rot("z", q["rueda"] * t)
    s = q["s"]
    M = M @ np.diag([-s, -s, s, 1]) @ tra(0, -1.5 + q.get("eje", 0), 0)
    return M, c


class Mirador:
    def __init__(self, W=960, H=540):
        self.W, self.H = W, H
        self.c = moderngl.create_standalone_context(backend="egl")
        sh = lambda n: open(os.path.join(R, "shaders", "core", n)).read().replace("#version 150", "#version 330")   # noqa: E731
        self.ci = self.c.program(vertex_shader=sh("cielo.vsh"), fragment_shader=sh("cielo.fsh"))
        self.ep = self.c.program(vertex_shader=sh("epoca.vsh").replace("in vec4 Hueso;", "").replace("in vec4 Peso;", ""), fragment_shader=sh("epoca.fsh"))
        self.fb = self.c.framebuffer([self.c.texture((W * 2, H * 2), 4)], self.c.depth_texture((W * 2, H * 2)))
        self.esc = self.c.framebuffer([self.c.texture((W * 2, H * 2), 4)], self.c.depth_texture((W * 2, H * 2)))
        self.T, self.mal = {}, {}

    def tex(self, t, l):
        k = ("entity/enseres" if t == "enseres" else "epocas/" + t) + ("_luz" if l else "")
        if k not in self.T:
            im = Image.open(os.path.join(R, "textures", k + ".png")).convert("RGB")
            x = self.c.texture(im.size, 3, im.tobytes()); x.build_mipmaps(); self.T[k] = x
        return self.T[k]

    def malla(self, n):
        if n not in self.mal:
            _, pos, nor, _, _, q = verm.leer(os.path.join(R, "mallas", n + ".malla"))
            e = q["e"][:, [0, 1, 2, 0, 2, 3]].reshape(-1)
            d = np.concatenate([pos[e["v"]], np.stack([e["u"], e["w"]], 1), nor[e["v"]]], 1).astype("f4")
            self.mal[n] = self.c.vertex_array(self.ep, self.c.buffer(d.tobytes()), "Position", "UV0", "Normal"), float(np.abs(pos).max())
        return self.mal[n][0]

    def pon(self, pr, k, v):
        if k in pr:
            pr[k].value = v

    def foto(self, epoca, cam, mira, t=10, entra=1.0, antes=0, rumbo=0, fov=70, rayo=0, sol_w=1.0):
        cam, mira = np.array(cam, float), np.array(mira, float)
        vi = V.mirar(tuple(cam), tuple(mira))
        pr = V.persp(fov, self.W / self.H)
        vr = vi.copy(); vr[:3, 3] = 0
        s = adelante(rumbo + 180 + 14); s = s * math.cos(math.radians(9)); s[1] = math.sin(math.radians(9))
        h = -cam * [1, 0, 1]; h = h / (np.linalg.norm(h) + 1e-6)
        # un piso de prueba
        self.esc.use(); self.esc.clear(.02, .02, .05, 1, 1.0)
        self.c.enable(moderngl.DEPTH_TEST)
        P = self.c.program(vertex_shader="#version 330\nin vec3 p; in vec3 k; uniform mat4 M; out vec3 q; void main(){ q = k; gl_Position = M * vec4(p, 1.); }", fragment_shader="#version 330\nin vec3 q; out vec4 c; void main(){ c = vec4(q, 1.); }")
        P["M"].write((pr @ vi).T.astype("f4").tobytes())
        g = []
        for i in range(96):
            a, b = i / 96 * math.tau, (i + 1) / 96 * math.tau
            k = .13 + .03 * (i % 2)
            for x in ((0, 0, 0), (math.sin(a) * 23, 0, math.cos(a) * 23), (math.sin(b) * 23, 0, math.cos(b) * 23)):
                g.append([*x, k, k, k * 1.1])
        for i in range(12):
            a = i / 12 * math.tau
            x0, z0, al = math.sin(a) * 21, math.cos(a) * 21, 13 if i % 3 == 0 else 7
            for f in range(4):
                u = [(-1, -1), (1, -1), (1, 1), (-1, 1)]
                (ax, az), (bx, bz) = u[f], u[(f + 1) % 4]
                q = [(ax, 0, az), (bx, 0, bz), (bx, al, bz), (ax, 0, az), (bx, al, bz), (ax, al, az)]
                g += [[x0 + X * 1.4, Y, z0 + Z * 1.4, .16, .15, .17] for X, Y, Z in q]
        self.c.vertex_array(P, self.c.buffer(np.array(g, "f4").tobytes()), "p", "k").render()
        self.fb.use(); self.fb.clear(0, 0, 0, 1, 1.0)
        self.c.enable(moderngl.DEPTH_TEST); self.c.depth_func = "1"
        self.esc.color_attachments[0].use(0); self.esc.depth_attachment.compare_func = ""; self.esc.depth_attachment.use(1)
        C = self.ci
        C["Escena"], C["Profundo"] = 0, 1
        C["Inversa"].write(np.linalg.inv(pr @ vr).T.astype("f4").tobytes())
        self.pon(C, "Camara", (*cam, 24.5)); self.pon(C, "Epoca", (float(epoca), float(antes), float(entra), float(t))); self.pon(C, "Sol", (*s, sol_w)); self.pon(C, "Hacia", (*h, rayo))
        self.c.vertex_array(C, self.c.buffer(np.array([[0, 0, 0], [1, 0, 0], [1, 1, 0], [0, 0, 0], [1, 1, 0], [0, 1, 0]], "f4").tobytes()), "Position").render()
        self.c.depth_func = "<="
        E = self.ep
        E["Sampler0"], E["Brillo"] = 0, 1
        E["ProjMat"].write(pr.T.astype("f4").tobytes())
        self.pon(E, "Sol", (*(vi[:3, :3] @ s), float(epoca))); self.pon(E, "Arriba", (*(vi[:3, :3] @ [0, 1, 0]), float(t)))
        for i, q in enumerate(json.load(open(os.path.join(R, "epocas", NOM[epoca] + ".json")))):
            M, co = matriz(q, t, entra, 0, epoca, rumbo)
            E["Pieza"].write((vi @ M).T.astype("f4").tobytes())
            self.pon(E, "Corte", tuple(co) if co else (-999., 999., 0., 0.))
            self.pon(E, "Ajuste", (q.get("br", 1.2), 0., 1., float(i * 1.7)))
            self.tex(q["t"], 0).use(0); self.tex(q["t"], 1).use(1)
            self.malla(q["m"]).render()
        return Image.frombytes("RGB", (self.W * 2, self.H * 2), self.fb.read(components=3)).transpose(Image.FLIP_TOP_BOTTOM).resize((self.W, self.H), Image.LANCZOS)


if __name__ == "__main__":
    ep = int(sys.argv[2])
    v = Mirador(640, 360)
    ce = []
    for az in (0, 90, 180, 270):                                          # de pie en la orilla, mirando al centro y más allá
        a = adelante(az) * 12
        ce.append(v.foto(ep, (a[0], 1.7, a[2]), (0, 6, 0), t=float(sys.argv[3]) if len(sys.argv) > 3 else 20))
    a = adelante(20) * 38
    ce.append(v.foto(ep, (a[0], 20, a[2]), (0, 2, 0), t=22))
    a = adelante(0) * 15
    ce.append(v.foto(ep, (a[0], 1.7, a[2]), (0, 14, 0), t=3, entra=.55, antes=ep - 1))
    o = Image.new("RGB", (1280, 1080))
    for i, c in enumerate(ce):
        o.paste(c, (i % 2 * 640, i // 2 * 360))
    o.save(sys.argv[1])
