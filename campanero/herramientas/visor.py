"""Vista previa del modelo y sus animaciones sin abrir el juego (mismas cuentas que GeoRenderer/Animator del Core).

python3 visor.py salida.png "clip@segundos@giro[@altura]" ... [--fase N] [--horas N] [--ancho px] [--zoom z] [--centro y]
"""
import json
import math
import os
import re
import sys

import moderngl
import numpy as np
from PIL import Image

AQUI = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(AQUI, "..", "src", "main", "resources", "assets", "campanero")


def rotx(a): c, s = math.cos(a), math.sin(a); return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])
def roty(a): c, s = math.cos(a), math.sin(a); return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])
def rotz(a): c, s = math.cos(a), math.sin(a); return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def rzyx(r):
    return rotz(r[2]) @ roty(r[1]) @ rotx(r[0])


def _in(n):
    return {"sine": lambda t: 1 - math.cos(t * math.pi / 2), "quad": lambda t: t ** 2, "cubic": lambda t: t ** 3, "quart": lambda t: t ** 4,
            "quint": lambda t: t ** 5, "expo": lambda t: 0 if t == 0 else 2 ** (10 * t - 10), "back": lambda t: 2.70158 * t ** 3 - 1.70158 * t * t,
            "circ": lambda t: 1 - math.sqrt(max(0, 1 - t * t)),
            "elastic": lambda t: t if t in (0, 1) else -2 ** (10 * t - 10) * math.sin((t * 10 - 10.75) * (2 * math.pi / 3))}[n]


def ease(n, t):
    n = (n or "linear").lower()
    if n == "linear":
        return t
    if n == "step":
        return 0 if t < 1 else 1
    if n.startswith("easeinout"):
        f = _in(n[9:])
        return f(2 * t) / 2 if t < .5 else 1 - f((1 - t) * 2) / 2
    if n.startswith("easeout"):
        return 1 - _in(n[7:])(1 - t)
    return _in(n[6:])(t)


def num(x, t):
    if isinstance(x, (int, float)):
        return float(x)
    s = x.replace("math.sin", "SEN").replace("math.cos", "COS").replace("q.anim_time", "T").replace("q.life_time", "T")
    return float(eval(s, {"SEN": lambda a: math.sin(math.radians(a)), "COS": lambda a: math.cos(math.radians(a)), "T": t}))


def canal(c, t):
    if c is None:
        return None
    if isinstance(c, list):
        return [num(v, t) for v in c]
    ks = sorted((float(k), v) for k, v in c.items())

    def val(v):
        v = v if isinstance(v, list) else v.get("vector") or v.get("post")
        return np.array([num(q, t) for q in v])
    if t <= ks[0][0]:
        return val(ks[0][1])
    for i in range(len(ks) - 1):
        a, b = ks[i], ks[i + 1]
        if t < b[0]:
            u = (t - a[0]) / (b[0] - a[0])
            v = b[1]
            if isinstance(v, dict) and v.get("lerp_mode") == "catmullrom":
                p0 = val(ks[max(0, i - 1)][1]); p3 = val(ks[min(len(ks) - 1, i + 2)][1]); p1, p2 = val(a[1]), val(b[1])
                return 0.5 * (2 * p1 + (p2 - p0) * u + (2 * p0 - 5 * p1 + 4 * p2 - p3) * u * u + (3 * p1 - p0 - 3 * p2 + p3) * u ** 3)
            return val(a[1]) + (val(v) - val(a[1])) * ease(v.get("easing") if isinstance(v, dict) else None, u)
    return val(ks[-1][1])


class Modelo:
    def __init__(self, fase=1):
        g = json.load(open(os.path.join(RES, "geo", "campanero.geo.json")))["minecraft:geometry"][0]
        self.tw, self.th = g["description"]["texture_width"], g["description"]["texture_height"]
        self.b = g["bones"]
        self.glow = set(g.get("axelis_glow", []))
        p = os.path.join(RES, "animations", "campanero.animation.json")
        self.an = {k.split(".")[-1]: v for k, v in json.load(open(p))["animations"].items()} if os.path.exists(p) else {}
        self.idx = {b["name"]: i for i, b in enumerate(self.b)}
        self.cubos = []
        for b in self.b:
            out = []
            for c in b.get("cubes", []):
                out += self._cubo(b, c)
            self.cubos.append(np.array(out, dtype="f4").reshape(-1, 8))

    def _cubo(self, b, c):
        o, s = c["origin"], c["size"]
        x0, y0, z0 = o[0], 24 - (o[1] + s[1]), o[2]
        x1, y1, z1 = x0 + s[0], y0 + s[1], z0 + s[2]
        v = [(x1, y0, z0), (x1, y1, z0), (x0, y1, z0), (x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1), (x0, y0, z0)]
        quads = {"up": (4, 3, 7, 0), "down": (1, 2, 6, 5), "east": (7, 3, 6, 2), "north": (0, 7, 2, 1), "west": (4, 0, 1, 5), "south": (3, 4, 5, 6)}
        nor = {"up": (0, -1, 0), "down": (0, 1, 0), "east": (-1, 0, 0), "north": (0, 0, -1), "west": (1, 0, 0), "south": (0, 0, 1)}
        R = rzyx([math.radians(a) for a in c.get("rotation", (0, 0, 0))])
        pv = c.get("pivot", (0, 0, 0)); pv = np.array([pv[0], 24 - pv[1], pv[2]])
        bp = np.array([b["pivot"][0], 24 - b["pivot"][1], b["pivot"][2]])
        out = []
        for k, q in quads.items():
            f = c["uv"].get(k)
            if not f:
                continue
            u, w = f["uv"]; du, dv = f["uv_size"]
            fu = (u, w + dv, u + du, w) if k == "down" else (u, w, u + du, w + dv)
            t = [(fu[2], fu[1]), (fu[0], fu[1]), (fu[0], fu[3]), (fu[2], fu[3])]
            n = R @ np.array(nor[k], float)
            P = [np.concatenate([(R @ (np.array(v[m], float) - pv) + pv - bp) / 16, [t[i][0] / self.tw, t[i][1] / self.th], n]) for i, m in enumerate(q)]
            out += [P[0], P[1], P[2], P[0], P[2], P[3]]
        return out

    def huesos(self, poses):
        """poses: lista de (clip, t, peso). Devuelve matriz 4x4 por hueso en espacio del mundo (y arriba, frente a -z)."""
        n = len(self.b)
        rot, pos, scl = np.zeros((n, 3)), np.zeros((n, 3)), np.ones((n, 3))
        for clip, t, w in poses:
            a = self.an.get(clip)
            if not a:
                continue
            L = a["animation_length"]
            if a.get("loop") is True:
                t = t % L
            t = min(t, L)
            for bn, ch in a["bones"].items():
                if bn not in self.idx:
                    print("hueso que no existe:", clip, bn)
                    continue
                i = self.idx[bn]
                r, p, s = canal(ch.get("rotation"), t), canal(ch.get("position"), t), canal(ch.get("scale"), t)
                if r is not None:
                    rot[i] = rot[i] * (1 - w) + np.radians(r) * w
                if p is not None:
                    pos[i] = pos[i] * (1 - w) + np.array([p[0], -p[1], p[2]]) * w
                if s is not None:
                    scl[i] = scl[i] * (1 - w) + np.array(s) * w
        base = np.diag([-1.0, -1.0, 1.0, 1.0])
        base[1, 3] = 1.5
        M = []
        for i, b in enumerate(self.b):
            pv = np.array([b["pivot"][0], 24 - b["pivot"][1], b["pivot"][2]])
            pa = self.idx[b["parent"]] if "parent" in b else -1
            pp = np.zeros(3) if pa < 0 else np.array([self.b[pa]["pivot"][0], 24 - self.b[pa]["pivot"][1], self.b[pa]["pivot"][2]])
            m = np.eye(4)
            m[:3, :3] = rzyx(np.radians(b.get("rotation", (0, 0, 0))) + rot[i]) @ np.diag(np.where(np.abs(scl[i]) < 1e-4, 1e-4, scl[i]))
            m[:3, 3] = (pv - pp + pos[i]) / 16
            M.append((base if pa < 0 else M[pa]) @ m)
        return M

    def vertices(self, M, ocultos=()):
        a, g = [], []
        for i, b in enumerate(self.b):
            n, oc = b["name"], False
            j = i
            while j >= 0:
                oc |= self.b[j]["name"] in ocultos
                j = self.idx[self.b[j]["parent"]] if "parent" in self.b[j] else -1
            v = self.cubos[i]
            if oc or not len(v):
                continue
            o = v.copy()
            o[:, :3] = v[:, :3] @ M[i][:3, :3].T + M[i][:3, 3]
            nn = v[:, 5:8] @ np.linalg.inv(M[i][:3, :3] + np.eye(3) * 1e-9)
            o[:, 5:8] = nn / np.maximum(1e-9, np.linalg.norm(nn, axis=1, keepdims=True))
            (g if n in self.glow else a).append(o)
        z = np.zeros((0, 8), "f4")
        return (np.concatenate(a).astype("f4") if a else z), (np.concatenate(g).astype("f4") if g else z)


def mirar(ojo, a, arriba=(0, 1, 0)):
    ojo, a = np.array(ojo, float), np.array(a, float)
    f = a - ojo; f /= np.linalg.norm(f)
    s = np.cross(f, arriba); s /= np.linalg.norm(s)
    u = np.cross(s, f)
    m = np.eye(4); m[0, :3], m[1, :3], m[2, :3] = s, u, -f
    m[:3, 3] = -m[:3, :3] @ ojo
    return m


def persp(fov, asp, n=0.05, f=400):
    t = 1 / math.tan(math.radians(fov) / 2)
    return np.array([[t / asp, 0, 0, 0], [0, t, 0, 0], [0, 0, (f + n) / (n - f), 2 * f * n / (n - f)], [0, 0, -1, 0]])


def ocultos(fase=1, horas=0):
    o = [f"grieta_{n}" for n in range(1, 4) if n > fase]
    o += [f"hora_on_{h}" for h in range(1, 13) if h > horas] + [f"hora_{h}" for h in range(1, 13) if h <= horas]
    return o


VS = """#version 330
in vec3 p; in vec2 uv; in vec3 n; uniform mat4 M; out vec2 q; out vec3 N;
void main(){ gl_Position = M * vec4(p,1); q = uv; N = n; }"""
FS = """#version 330
in vec2 q; in vec3 N; uniform sampler2D T; uniform float brilla; out vec4 c;
void main(){ vec4 t = texture(T, q); if (t.a < .1) discard;
 float l = min(1., (max(0., dot(N, normalize(vec3(.2,1,-.7)))) + max(0., dot(N, normalize(vec3(-.2,1,.7))))) * .6 + .4);
 c = vec4(t.rgb * mix(l, 1., brilla), 1); }"""


def main():
    a = sys.argv[1:]
    op = {"--fase": "1", "--horas": "0", "--ancho": "330", "--zoom": "1", "--centro": "2"}
    for k in list(op):
        if k in a:
            i = a.index(k); op[k] = a[i + 1]; del a[i:i + 2]
    W = int(op["--ancho"]); H = int(W * 1.25)
    m = Modelo()
    f = int(op["--fase"])
    im = Image.open(os.path.join(RES, "textures", "entity", "campanero" + ("" if f == 1 else f"_f{f}") + ".png")).convert("RGBA")
    c = moderngl.create_standalone_context(backend="egl")
    T = c.texture(im.size, 4, im.tobytes()); T.filter = (moderngl.NEAREST, moderngl.NEAREST)
    pr = c.program(vertex_shader=VS, fragment_shader=FS)
    fb = c.framebuffer([c.texture((W * 2, H * 2), 4)], c.depth_renderbuffer((W * 2, H * 2)))
    celdas = []
    for q in a[1:]:
        s = q.split("@")
        t = float(s[1]) if len(s) > 1 else 0
        yaw = math.radians(float(s[2])) if len(s) > 2 else 0
        alt = float(s[3]) if len(s) > 3 else 2.6
        v, g = m.vertices(m.huesos([(s[0], t, 1)]), ocultos(f, int(op["--horas"])))
        fb.use(); fb.clear(0.33, 0.37, 0.46, 1); c.enable(moderngl.DEPTH_TEST)
        d = 9.5 / float(op["--zoom"])
        cy = float(op["--centro"])
        ojo = (math.sin(yaw) * d, alt, -math.cos(yaw) * d)
        MM = persp(38, W / H) @ mirar(ojo, (0, cy, 0))
        pr["M"].write(MM.T.astype("f4").tobytes()); T.use()
        for vv, br in ((v, 0), (g, 1)):
            if len(vv):
                pr["brilla"] = br
                c.vertex_array(pr, c.buffer(vv.tobytes()), "p", "uv", "n").render()
        ce = Image.frombytes("RGB", (W * 2, H * 2), fb.read(components=3)).transpose(Image.FLIP_TOP_BOTTOM).resize((W, H), Image.LANCZOS)
        celdas.append(ce)
    n = len(celdas); col = min(n, 5); fil = (n + col - 1) // col
    o = Image.new("RGB", (W * col, H * fil))
    for i, ce in enumerate(celdas):
        o.paste(ce, (i % col * W, i // col * H))
    o.save(a[0])


if __name__ == "__main__":
    main()
