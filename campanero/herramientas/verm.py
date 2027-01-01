"""Vista rápida de la malla horneada con su esqueleto (mismas cuentas que el juego).
python3 verm.py salida.png "clip@t@giro[@alto]" ... [--fase N] [--horas N] [--ancho px] [--zoom z] [--centro y] [--col n]"""
import os
import struct
import sys

import moderngl
import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import visor as V  # noqa: E402


def leer(p):
    d = open(p, "rb").read()
    o = 4
    n, = struct.unpack_from(">H", d, o); o += 2
    nom = []
    for _ in range(n):
        q = d[o]; nom.append(d[o + 1:o + 1 + q].decode()); o += 1 + q
    nv, = struct.unpack_from(">i", d, o); o += 4
    pos, nor, H, W = np.zeros((nv, 3)), np.zeros((nv, 3)), np.zeros((nv, 4), int), np.zeros((nv, 4))
    for i in range(nv):
        f = struct.unpack_from(">6fB", d, o); o += 25
        pos[i], nor[i] = f[:3], f[3:6]
        for j in range(f[6]):
            H[i, j], W[i, j] = struct.unpack_from(">Bf", d, o); o += 5
    nq, = struct.unpack_from(">i", d, o); o += 4
    q = np.frombuffer(d, np.dtype([("e", [("v", ">i4"), ("u", ">f4"), ("w", ">f4")], 4), ("h", "u1"), ("b", "u1")]), nq, o)
    return nom, pos, nor, H, W, q


FS = """#version 330
in vec2 q; in vec3 N; uniform sampler2D T; uniform sampler2D L; out vec4 c;
void main(){ vec3 t = texture(T, q).rgb; vec3 e = texture(L, q).rgb;
 float l = min(1., (max(0., dot(N, normalize(vec3(.2,1,-.7)))) + max(0., dot(N, normalize(vec3(-.2,1,.7))))) * .6 + .4);
 c = vec4(t * l + e * 1.1, 1); }"""


class Ver:
    def __init__(self, W=420, H=None):
        self.W, self.H = W, H or int(W * 1.1)
        self.m = V.Modelo()
        self.nom, self.pos, self.nor, self.hu, self.pe, self.q = leer(os.path.join(V.RES, "mallas", "campanero.malla"))
        assert [b["name"] for b in self.m.b] == self.nom, "el esqueleto cambió: hay que volver a hornear"
        self.piv = np.array([[b["pivot"][0], 24 - b["pivot"][1], b["pivot"][2]] for b in self.m.b]) / 16
        self.c = moderngl.create_standalone_context(backend="egl")
        self.T = {}
        self.pr = self.c.program(vertex_shader=V.VS.replace("uniform mat4 M;", "uniform mat4 M;"), fragment_shader=FS)
        self.fb = self.c.framebuffer([self.c.texture((self.W * 2, self.H * 2), 4)], self.c.depth_renderbuffer((self.W * 2, self.H * 2)))

    def tex(self, n):
        if n not in self.T:
            im = Image.new("RGB", (4, 4), (96, 92, 104)) if n == "piso" else Image.open(os.path.join(V.RES, "textures", "entity", n + ".png")).convert("RGB")
            t = self.c.texture(im.size, 3, im.tobytes()); t.build_mipmaps(); self.T[n] = t
        return self.T[n]

    def malla(self, M, ocultos):
        v = np.zeros_like(self.pos); n = np.zeros_like(self.nor)
        for k in range(4):
            for h in np.unique(self.hu[:, k]):
                s = (self.hu[:, k] == h) & (self.pe[:, k] > 0)
                if s.any():
                    w = self.pe[s, k][:, None]
                    v[s] += w * ((self.pos[s] - self.piv[h]) @ M[h][:3, :3].T + M[h][:3, 3])
                    n[s] += w * (self.nor[s] @ M[h][:3, :3].T)
        n /= np.maximum(1e-9, np.linalg.norm(n, axis=1, keepdims=True))
        oc = {self.nom.index(o) for o in ocultos if o in self.nom}
        ver = np.array([h not in oc for h in range(len(self.nom))])[self.q["h"]]
        e = self.q["e"][ver][:, [0, 1, 2, 0, 2, 3]].reshape(-1)
        return np.concatenate([v[e["v"]], np.stack([e["u"], e["w"]], 1), n[e["v"]]], 1).astype("f4")

    def foto(self, M, yaw=30, alto=2.6, zoom=1.0, centro=2.3, fase=1, horas=4, arma=True):
        vv = self.malla(M, V.ocultos(fase, horas))
        yaw = np.radians(yaw)
        d = 10.5 / zoom
        ojo = (np.sin(yaw) * d * 1, alto, -np.cos(yaw) * d)
        MM = V.persp(38, self.W / self.H) @ V.mirar(ojo, (0, centro, 0))
        self.fb.use(); self.fb.clear(0.33, 0.37, 0.46, 1); self.c.enable(moderngl.DEPTH_TEST)
        self.pr["M"].write(MM.T.astype("f4").tobytes())
        self.pr["T"], self.pr["L"] = 0, 1
        self.tex("campanero").use(0); self.tex(f"campanero_luz{fase}").use(1)
        # el piso
        self.c.vertex_array(self.pr, self.c.buffer(vv.tobytes()), "p", "uv", "n").render()
        self.tex("piso").use(0)
        g = np.array([[-5, 0, -5, .0, .0, 0, 1, 0], [5, 0, -5, 0, 0, 0, 1, 0], [5, 0, 5, 0, 0, 0, 1, 0], [-5, 0, -5, 0, 0, 0, 1, 0], [5, 0, 5, 0, 0, 0, 1, 0], [-5, 0, 5, 0, 0, 0, 1, 0]], "f4")
        self.c.vertex_array(self.pr, self.c.buffer(g.tobytes()), "p", "uv", "n").render()
        return Image.frombytes("RGB", (self.W * 2, self.H * 2), self.fb.read(components=3)).transpose(Image.FLIP_TOP_BOTTOM).resize((self.W, self.H), Image.LANCZOS)


def main():
    a = sys.argv[1:]
    op = {"--fase": "1", "--horas": "4", "--ancho": "380", "--zoom": "1", "--centro": "2.3", "--col": "5"}
    for k in list(op):
        if k in a:
            i = a.index(k); op[k] = a[i + 1]; del a[i:i + 2]
    v = Ver(int(op["--ancho"]))
    ce = []
    for q in a[1:]:
        s = q.split("@")
        M = v.m.huesos([(s[0], float(s[1]), 1)])
        ce.append(v.foto(M, float(s[2]), float(s[3]) if len(s) > 3 else 2.6, float(op["--zoom"]), float(op["--centro"]), int(op["--fase"]), int(op["--horas"])))
    col = min(len(ce), int(op["--col"]))
    o = Image.new("RGB", (v.W * col, v.H * ((len(ce) + col - 1) // col)))
    for i, c in enumerate(ce):
        o.paste(c, (i % col * v.W, i // col * v.H))
    o.save(a[0])


if __name__ == "__main__":
    main()
