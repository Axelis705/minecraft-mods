"""Hoja con todos los efectos del shader, sin abrir el juego. Uso: python3 ver_magia.py salida.png"""
import os
import sys
import moderngl
import numpy as np
from PIL import Image, ImageDraw
S = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src/main/resources/assets/campanero/shaders/core")
c = moderngl.create_standalone_context(backend="egl")
p = c.program(vertex_shader=open(S + "/magia.vsh").read(), fragment_shader=open(S + "/magia.fsh").read())
W = 420
I = np.eye(4, dtype="f4").tobytes()
CASOS = [("caratula 5h", 0, (-1, 1, -1, 1), 3, (5, 1, 0, .6), 1), ("caratula naciendo", 0, (-1, 1, -1, 1), 3, (0, .55, 0, 0), 1), ("caratula 12h furia", 0, (-1, 1, -1, 1), 7, (12, 1, 1, 1), 1),
         ("onda", 1, (-1, 1, -1, 1), 2, (.7, .07, 1, 0), 1), ("manecilla minutos", 2, (0, 1, -1, 1), 2, (9, 1, 0, 0), .22), ("manecilla horas", 2, (0, 1, -1, 1), 2, (6, 1, 1, 0), .33),
         ("cortina", 3, (0, 1, 0, 1), 2, (9, 1, 0, 0), .2), ("marca", 4, (-1, 1, -1, 1), 1.3, (.35, 1, 0, 0), 1), ("tajo", 5, (0, 1, 0, 1), 1, (.9, 1, 0, 0), .5), ("destello", 6, (-1, 1, -1, 1), 1, (1, .4, 0, 0), 1),
         ("columna", 7, (-1, 1, 0, 1), 1, (8, 1, .22, 0), -.25), ("lanza", 8, (-1, 1, 0, 1), 1, (8, 1, 0, 0), -.25), ("grieta", 9, (0, 1, -1, 1), 1, (.85, 1, 7, 0), .28), ("mota", 10, (-1, 1, -1, 1), 1, (0, 0, 0, 0), .5)]
hoja = Image.new("RGB", (W * 5, W * 3))
t = c.texture((W, W), 4)
fb = c.framebuffer([t])
for n, (nom, m, (u0, u1, v0, v1), T, A, asp) in enumerate(CASOS):
    sx, sy = (1, asp) if asp > 0 else (-asp, 1)
    sx *= .97; sy *= .97
    q = []
    for x, y, u, v in ((-sx, -sy, u0, v0), (sx, -sy, u1, v0), (sx, sy, u1, v1), (-sx, -sy, u0, v0), (sx, sy, u1, v1), (-sx, sy, u0, v1)):
        q += [x, y, 0, u, v, 1, .85 if m in (6, 10) else 1, .6 if m in (6, 10) else 1, 1]
    fb.use(); fb.clear(.10, .12, .17, 1)
    c.enable(moderngl.BLEND); c.blend_func = moderngl.ONE, moderngl.ONE_MINUS_SRC_ALPHA
    for k, v in (("ModelViewMat", I), ("ProjMat", I)):
        p[k].write(v)
    for k, v in (("ColorModulator", (1, 1, 1, 1)), ("Modo", m), ("Tiempo", T), ("A", A), ("B", (3, 0, 0, 0))):
        if k in p:
            p[k] = v
    c.vertex_array(p, c.buffer(np.array(q, "f4").tobytes()), "Position", "UV0", "Color").render()
    im = Image.frombytes("RGB", (W, W), fb.read(components=3)).transpose(Image.FLIP_TOP_BOTTOM)
    ImageDraw.Draw(im).text((8, 6), nom, fill=(255, 255, 255))
    hoja.paste(im, (n % 5 * W, n // 5 * W))
hoja.save(sys.argv[1])
