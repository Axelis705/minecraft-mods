"""Las cinemáticas, vistas sin abrir el juego: python3 cine.py entrada|salida salida.png [paso] [desde] [hasta] [col] [ancho]
Los planos salen de assets/campanero/cine/*.json (los mismos que lee el juego)."""
import json
import os
import sys

import numpy as np
from PIL import Image, ImageDraw

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import verm  # noqa: E402
import visor as V  # noqa: E402
import moderngl  # noqa: E402

ESC = 1.45


def plano(ps, t):
    i = 0
    while i + 1 < len(ps) and ps[i + 1]["t"] <= t:
        i += 1
    a = ps[i]
    b = ps[i + 1] if i + 1 < len(ps) and not ps[i + 1].get("corte") else a
    k = 0 if a is b else min(1, max(0, (t - a["t"]) / (b["t"] - a["t"])))
    k = k * k * (3 - 2 * k)
    r = {c: a.get(c, d) + (b.get(c, d) - a.get(c, d)) * k for c, d in (("giro", 0), ("lejos", 8), ("alto", 2), ("mira", 3), ("delante", .8), ("lado", 0), ("fov", 60))}
    return r


class Cine(verm.Ver):
    def cuadro(self, clip, t, p, fase, horas, cielo):
        M = self.m.huesos([(clip, t, 1)])
        vv = self.malla(M, V.ocultos(fase, horas))
        g = np.radians(p["giro"])
        # su frente es -z; en el juego el giro crece hacia su izquierda
        f = lambda a: np.array([-np.sin(a), 0, -np.cos(a)])                                       # noqa: E731
        ojo = f(g) * p["lejos"] / ESC + [0, p["alto"] / ESC, 0]
        la = np.cross(-f(g), [0, 1, 0])
        mira = f(0) * p["delante"] / ESC + [0, p["mira"] / ESC, 0] + la * p["lado"] / ESC
        MM = V.persp(p["fov"], self.W / self.H) @ V.mirar(tuple(ojo), tuple(mira))
        self.fb.use(); self.fb.clear(*cielo, 1); self.c.enable(moderngl.DEPTH_TEST)
        self.pr["M"].write(MM.T.astype("f4").tobytes())
        self.pr["T"], self.pr["L"] = 0, 1
        self.tex("campanero").use(0); self.tex(f"campanero_luz{fase}").use(1)
        self.c.vertex_array(self.pr, self.c.buffer(vv.tobytes()), "p", "uv", "n").render()
        self.tex("piso").use(0)
        q = 13
        g = np.array([[x, 0, z, 0, 0, 0, 1, 0] for x, z in ((-q, -q), (q, -q), (q, q), (-q, -q), (q, q), (-q, q))], "f4")
        self.c.vertex_array(self.pr, self.c.buffer(g.tobytes()), "p", "uv", "n").render()
        return Image.frombytes("RGB", (self.W * 2, self.H * 2), self.fb.read(components=3)).transpose(Image.FLIP_TOP_BOTTOM).resize((self.W, self.H), Image.LANCZOS)


def main():
    n, sal = sys.argv[1:3]
    paso, desde, hasta = (float(x) for x in (sys.argv[3:6] + ["0.3", "0", "99"][len(sys.argv[3:6]):]))
    col = int(sys.argv[6]) if len(sys.argv) > 6 else 6
    an = int(sys.argv[7]) if len(sys.argv) > 7 else 320
    d = json.load(open(os.path.join(V.RES, "cine", n + ".json")))
    v = Cine(an, an * 9 // 16)
    ce = []
    t = desde
    while t <= min(hasta, d["dura"]):
        i = v.cuadro(d["clip"], t, plano(d["planos"], t), 1 if n == "entrada" else 3, 1, (.72, .52, .40) if n == "entrada" else (.36, .30, .46))
        ImageDraw.Draw(i).text((4, 3), f"{t:.2f}", fill=(255, 255, 0))
        ce.append(i)
        t += paso
    o = Image.new("RGB", (v.W * col, v.H * ((len(ce) + col - 1) // col)))
    for i, c in enumerate(ce):
        o.paste(c, (i % col * v.W, i // col * v.H))
    o.save(sal)


if __name__ == "__main__":
    main()
