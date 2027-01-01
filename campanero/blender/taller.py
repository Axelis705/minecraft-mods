"""Taller de escultura en Blender (bpy): piezas curvas hechas con anillos, tornos, trazos y letras, con sus materiales y sus huesos.

Las medidas van en las unidades del modelo de siempre (16 = un bloque; x a los lados, y arriba, z hacia atrás; el frente es -z).
En Blender quedan como (x, z, y) / 16, con el frente hacia -Y.
"""
import math
import os

import bpy
import bmesh
import numpy as np
from mathutils import Vector

AQUI = os.path.dirname(os.path.abspath(__file__))
PARTES = []
TAU = math.tau


def limpiar():
    bpy.ops.wm.read_factory_settings(use_empty=True)
    PARTES.clear()


def b(v):
    v = np.asarray(v, float)
    return np.stack([v[..., 0], v[..., 2], v[..., 1]], -1) / 16


def suave(a, c, x):
    k = np.clip((np.asarray(x, float) - a) / (c - a), 0, 1)
    return k * k * (3 - 2 * k)


# ------------------------------------------------------------------ piezas
def pieza(nombre, v, caras, mat, peso, uv=None, liso=True, grupo="cuerpo", doble=False, angulo=40, girar=None, afuera=None):
    """v: vértices (modelo); caras: listas de índices; peso: nombre de hueso o función(v) -> {hueso: peso}; uv: por esquina, para el relieve."""
    v = np.asarray(v, float)
    if girar:
        v = gira(v, *girar)
    m = bpy.data.meshes.new(nombre)
    m.from_pydata(b(v).tolist(), [], [list(map(int, c)) for c in caras])
    m.update()
    if uv is not None:
        l = m.uv_layers.new(name="detalle")
        k = 0
        for p, q in zip(m.polygons, uv):
            for j, i in enumerate(p.loop_indices):
                l.data[i].uv = q[j]
    o = bpy.data.objects.new(nombre, m)
    bpy.context.scene.collection.objects.link(o)
    return terminar(o, mat, peso, liso, grupo, doble, angulo, afuera)


def abertura(bm):
    return any(len(e.link_faces) == 1 for e in bm.edges)


def terminar(o, mat, peso, liso=True, grupo="cuerpo", doble=False, angulo=40, afuera=None):
    m = o.data
    bm = bmesh.new()
    bm.from_mesh(m)
    bmesh.ops.remove_doubles(bm, verts=bm.verts, dist=1e-5)
    if not doble:
        bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    # hacia afuera: lejos de su propio eje, o hacia donde se diga
    c = sum((v.co for v in bm.verts), Vector()) / max(1, len(bm.verts))
    bm.normal_update()
    if afuera is not None:
        q = Vector((afuera[0], afuera[2], afuera[1]))
        s = sum(f.normal.dot(q) * f.calc_area() for f in bm.faces)
    else:
        s = 0
        for f in bm.faces:
            d = f.calc_center_median() - c
            s += f.normal.dot(d.normalized() if d.length > 1e-6 else d) * f.calc_area()
    if s < 0 and (doble or abertura(bm)):
        bmesh.ops.reverse_faces(bm, faces=bm.faces)
    bm.to_mesh(m)
    bm.free()
    m.materials.clear()
    m.materials.append(mat)
    for p in m.polygons:
        p.use_smooth = liso
    if liso:
        m.set_sharp_from_angle(angle=math.radians(angulo))
    co = np.array([q.co for q in m.vertices]) * 16
    co = co[:, [0, 2, 1]]
    w = {}
    if isinstance(peso, str):
        w = {peso: np.ones(len(co))}
    else:
        w = {k: np.broadcast_to(np.asarray(x, float), (len(co),)) for k, x in peso(co).items()}
    for h, x in w.items():
        g = o.vertex_groups.new(name=h)
        for i, q in enumerate(x):
            if q > 0.001:
                g.add([i], float(q), "REPLACE")
    o["grupo"] = grupo
    o["doble"] = doble
    PARTES.append(o)
    return o


def gira(v, eje, grados, pivote):
    """Gira como los cubos del modelo viejo: en el espacio del juego (y hacia abajo)."""
    a = math.radians(grados)
    c, s = math.cos(a), math.sin(a)
    q = np.asarray(v, float) - pivote
    q = q * [1, -1, 1]
    R = {"x": [[1, 0, 0], [0, c, -s], [0, s, c]], "y": [[c, 0, s], [0, 1, 0], [-s, 0, c]], "z": [[c, -s, 0], [s, c, 0], [0, 0, 1]]}[eje]
    return (q @ np.array(R).T) * [1, -1, 1] + pivote


def anillos(nombre, r, mat, peso, cerrado=True, tapa0=False, tapa1=False, **k):
    """r: (M, N, 3): M anillos de N puntos."""
    r = np.asarray(r, float)
    M, N = r.shape[:2]
    v = r.reshape(-1, 3)
    caras, uv = [], []
    for j in range(M - 1):
        for i in range(N if cerrado else N - 1):
            q = (i + 1) % N
            caras.append((j * N + i, j * N + q, (j + 1) * N + q, (j + 1) * N + i))
            d = N if cerrado else N - 1
            uv.append(((i / d, j / (M - 1)), ((i + 1) / d, j / (M - 1)), ((i + 1) / d, (j + 1) / (M - 1)), (i / d, (j + 1) / (M - 1))))
    extra = []
    for si, j in ((tapa0, 0), (tapa1, M - 1)):
        if si:
            extra.append(r[j].mean(0))
            c = len(v) + len(extra) - 1
            for i in range(N):
                caras.append((j * N + i, j * N + (i + 1) % N, c))
                uv.append(((0, 0), (0, 0), (0, 0)))
    if extra:
        v = np.concatenate([v, np.array(extra)])
    return pieza(nombre, v, caras, mat, peso, uv, **k)


def torno(nombre, perfil, centro, mat, peso, n=32, eje="y", **k):
    """perfil: [(radio, altura)]."""
    a = np.arange(n) / n * TAU
    r = []
    for rr, h in perfil:
        x, y, z = rr * np.sin(a), np.full(n, float(h)), -rr * np.cos(a)
        r.append(np.stack({"y": [x, y, z], "z": [x, -z, y], "x": [y, x, z]}[eje], -1) + np.asarray(centro, float))
    return anillos(nombre, r, mat, peso, **k)


def superelipse(rx, rz, n=40, p=2.6, cx=0, cz=0, y=0, fase=0):
    a = np.arange(n) / n * TAU + fase
    s, c = np.sin(a), -np.cos(a)
    f = (np.abs(s) ** p + np.abs(c) ** p) ** (-1 / p)
    return np.stack([cx + rx * s * f, np.full(n, float(y)), cz + rz * c * f], -1)


def tubo(nombre, camino, radio, mat, peso, n=8, cerrado=False, perfil=None, tapas=True, **k):
    """Un perfil (círculo u otro) que recorre un camino. radio: número o lista."""
    p = np.asarray(camino, float)
    M = len(p)
    R = np.broadcast_to(np.asarray(radio, float), (M,))
    d = np.gradient(p, axis=0) if not cerrado else np.roll(p, -1, 0) - np.roll(p, 1, 0)
    d /= np.linalg.norm(d, axis=1, keepdims=True) + 1e-9
    u = np.array([0, 1.0, 0]) if abs(d[0][1]) < 0.9 else np.array([1.0, 0, 0])
    a = np.arange(n) / n * TAU + TAU / n / 2
    pf = np.stack([np.cos(a), np.sin(a)], -1) if perfil is None else np.asarray(perfil, float)
    r = []
    for i in range(M):
        u = u - d[i] * (u @ d[i])
        u /= np.linalg.norm(u) + 1e-9
        w = np.cross(d[i], u)
        r.append(p[i] + R[i] * (pf[:, :1] * u + pf[:, 1:] * w))
    if cerrado:
        r.append(r[0])
    return anillos(nombre, r, mat, peso, tapa0=tapas and not cerrado, tapa1=tapas and not cerrado, **k)


def caja(nombre, o, t, mat, peso, bisel=0.35, seg=1, **k):
    o, t = np.asarray(o, float), np.asarray(t, float)
    bm = bmesh.new()
    bmesh.ops.create_cube(bm, size=1)
    for v in bm.verts:
        v.co = [v.co[i] * t[i] for i in range(3)]
    bi = min(bisel, t.min() * 0.45)
    if bi > 0:
        bmesh.ops.bevel(bm, geom=bm.edges[:], offset=bi, segments=seg, affect="EDGES", profile=0.6)
    bm.verts.ensure_lookup_table()
    v = np.array([q.co for q in bm.verts]) + o + t / 2
    f = [[q.index for q in c.verts] for c in bm.faces]
    bm.free()
    k.setdefault("angulo", 30)
    return pieza(nombre, v, f, mat, peso, **k)


def placa(nombre, poli, grueso, mat, peso, plano, bisel=0.3, **k):
    """Una figura plana (shapely, con hoyos) con grueso y orillas biseladas. plano: función (u, v, w) -> punto del modelo."""
    polis = [poli] if poli.geom_type == "Polygon" else list(poli.geoms)
    cu = bpy.data.curves.new(nombre, "CURVE")
    cu.dimensions = "2D"
    cu.fill_mode = "BOTH"
    cu.extrude = max(0.0, grueso / 2 - bisel)
    cu.bevel_depth = bisel
    cu.bevel_resolution = 0
    cu.offset = -bisel
    for p in polis:
        for anillo in [p.exterior, *p.interiors]:
            c = list(anillo.coords)[:-1]
            s = cu.splines.new("POLY")
            s.points.add(len(c) - 1)
            for q, (x, y) in zip(s.points, c):
                q.co = (x, y, 0, 1)
            s.use_cyclic_u = True
    return de_curva(nombre, cu, mat, peso, plano, **k)


def _trazos(texto, fuente):
    """La silueta de un texto como figura de shapely (unida: sin pedazos encimados), de alto de mayúscula 1 y centrada."""
    from fontTools.pens.recordingPen import DecomposingRecordingPen
    from fontTools.ttLib import TTFont
    from shapely.geometry import Polygon
    from shapely.ops import unary_union
    from shapely import affinity
    f = TTFont(os.path.join(AQUI, fuente))
    gs, cm = f.getGlyphSet(), f.getBestCmap()
    x, total = 0, []
    for ch in texto:
        g = gs[cm[ord(ch)]]
        p = DecomposingRecordingPen(gs)
        g.draw(p)
        cont, c = [], []
        for op, a in p.value:
            if op == "moveTo":
                c = [a[0]]
            elif op == "lineTo":
                c.append(a[0])
            elif op == "qCurveTo":
                pts = [c[-1], *a]
                q0 = pts[0]
                for k in range(1, len(pts) - 1):
                    q1 = pts[k]
                    q2 = pts[k + 1] if k == len(pts) - 2 else ((pts[k][0] + pts[k + 1][0]) / 2, (pts[k][1] + pts[k + 1][1]) / 2)
                    c.append(tuple(.25 * q0[i] + .5 * q1[i] + .25 * q2[i] for i in (0, 1)))
                    c.append(q2)
                    q0 = q2
            elif op == "curveTo":
                q0 = c[-1]
                for t in (.5, 1):
                    c.append(tuple((1 - t) ** 3 * q0[i] + 3 * (1 - t) ** 2 * t * a[0][i] + 3 * (1 - t) * t * t * a[1][i] + t ** 3 * a[2][i] for i in (0, 1)))
            elif op in ("closePath", "endPath"):
                if len(c) > 2:
                    cont.append(Polygon(c).buffer(0))
                c = []
        cont.sort(key=lambda q: -q.area)
        fig = None
        for q in cont:
            fig = q if fig is None else fig.difference(q) if fig.buffer(1).contains(q) else fig.union(q)
        if fig is not None:
            total.append(affinity.translate(fig, x, 0))
        x += g.width
    u = unary_union(total)
    a, b_, c_, d = u.bounds
    return affinity.scale(affinity.translate(u, -(a + c_) / 2, -(b_ + d) / 2), 1 / (d - b_), 1 / (d - b_), origin=(0, 0))


def letra(nombre, texto, tam, grueso, mat, peso, plano, fuente="Cinzel-Black.ttf", bisel=0.12, **k):
    from shapely import affinity
    f = affinity.scale(_trazos(texto, fuente), tam * .7, tam * .7, origin=(0, 0)).simplify(tam * .006)
    return placa(nombre, f, grueso, mat, peso, plano, bisel, **k)


def de_curva(nombre, cu, mat, peso, plano, **k):
    o = bpy.data.objects.new(nombre + "_c", cu)
    bpy.context.scene.collection.objects.link(o)
    dg = bpy.context.evaluated_depsgraph_get()
    m = bpy.data.meshes.new_from_object(o.evaluated_get(dg))
    bpy.data.objects.remove(o)
    # quita las caras de más: lo plano se junta y se vuelve a cortar en los menos pedazos posibles
    bm = bmesh.new()
    bm.from_mesh(m)
    bmesh.ops.remove_doubles(bm, verts=bm.verts, dist=k.pop("junta", 0.06))
    bmesh.ops.dissolve_limit(bm, angle_limit=math.radians(4), verts=bm.verts, edges=bm.edges)
    bmesh.ops.triangulate(bm, faces=bm.faces)
    bmesh.ops.join_triangles(bm, faces=bm.faces, angle_face_threshold=math.radians(6), angle_shape_threshold=math.radians(180))
    bm.to_mesh(m)
    bm.free()
    v = np.array([q.co for q in m.vertices])
    caras = [list(p.vertices) for p in m.polygons]
    k.setdefault("angulo", 25)
    return pieza(nombre, plano(v[:, 0], v[:, 1], v[:, 2]), caras, mat, peso, **k)


# ------------------------------------------------------------------ materiales
class Nodos:
    def __init__(self, nombre):
        self.m = bpy.data.materials.new(nombre)
        self.m.use_nodes = True
        self.t = self.m.node_tree
        self.t.nodes.clear()
        self.salida = self.n("ShaderNodeOutputMaterial")
        self.p = self.n("ShaderNodeBsdfPrincipled")
        self.t.links.new(self.p.outputs[0], self.salida.inputs[0])
        self.brillo = None

    def n(self, tipo, **k):
        q = self.t.nodes.new(tipo)
        for a, v in k.items():
            setattr(q, a, v)
        return q

    def u(self, a, c):
        self.t.links.new(a, c)

    def val(self, x):
        q = self.n("ShaderNodeValue")
        q.outputs[0].default_value = x
        return q.outputs[0]

    def mat(self, op, a, c=None, d=None, clamp=False):
        q = self.n("ShaderNodeMath", operation=op, use_clamp=clamp)
        for i, x in enumerate((a, c, d)):
            if x is None:
                continue
            if isinstance(x, (int, float)):
                q.inputs[i].default_value = x
            else:
                self.u(x, q.inputs[i])
        return q.outputs[0]

    def rampa(self, x, *puntos):
        q = self.n("ShaderNodeValToRGB")
        e = q.color_ramp.elements
        while len(e) > 1:
            e.remove(e[0])
        for i, (t, c) in enumerate(puntos):
            s = e[0] if i == 0 else e.new(t)
            s.position = t
            s.color = (*lin(c), 1) if len(c) == 3 else c
        self.u(x, q.inputs[0])
        return q.outputs[0]

    def mezcla(self, f, a, c, modo="MIX"):
        q = self.n("ShaderNodeMix", data_type="RGBA", blend_type=modo, clamp_result=False)
        if isinstance(f, (int, float)):
            q.inputs[0].default_value = f
        else:
            self.u(f, q.inputs[0])
        for i, x in ((6, a), (7, c)):
            if isinstance(x, tuple):
                q.inputs[i].default_value = (*lin(x), 1)
            else:
                self.u(x, q.inputs[i])
        return q.outputs[2]

    def punto(self, esc=(1, 1, 1)):
        """Coordenadas del modelo (en bloques)."""
        g = self.n("ShaderNodeNewGeometry")
        q = self.n("ShaderNodeMapping")
        q.inputs["Scale"].default_value = esc
        self.u(g.outputs["Position"], q.inputs[0])
        return q.outputs[0]

    def ruido(self, esc, det=4, asp=0.55, dist=0.0, en=None):
        q = self.n("ShaderNodeTexNoise")
        q.inputs["Scale"].default_value = esc
        q.inputs["Detail"].default_value = det
        q.inputs["Roughness"].default_value = asp
        q.inputs["Distortion"].default_value = dist
        self.u(en or self.punto(), q.inputs["Vector"])
        return q.outputs[0]

    def orilla(self, radio=0.02):
        """1 en los filos de la pieza."""
        be = self.n("ShaderNodeBevel", samples=6)
        be.inputs[0].default_value = radio
        g = self.n("ShaderNodeNewGeometry")
        d = self.n("ShaderNodeVectorMath", operation="DOT_PRODUCT")
        self.u(be.outputs[0], d.inputs[0])
        self.u(g.outputs["Normal"], d.inputs[1])
        return self.mat("SUBTRACT", 1, self.mat("POWER", self.mat("MAXIMUM", d.outputs["Value"], 0.0), 10), clamp=True)

    def hueco(self, dist=0.25, n=6):
        q = self.n("ShaderNodeAmbientOcclusion", samples=n)
        q.inputs["Distance"].default_value = dist
        return q.outputs["AO"]

    def imagen(self, arr, capa="detalle", color=False):
        """arr: matriz (alto, ancho[, 3]) de 0 a 1, con la fila 0 abajo."""
        h, w = arr.shape[:2]
        im = bpy.data.images.new("dib", w, h, float_buffer=True, is_data=not color)
        px = np.ones((h, w, 4), "f4")
        px[..., :3] = arr[..., None] if arr.ndim == 2 else arr
        im.pixels.foreach_set(px.ravel())
        im.pack()
        q = self.n("ShaderNodeTexImage", image=im, interpolation="Cubic" if not color else "Linear")
        uv = self.n("ShaderNodeUVMap", uv_map=capa)
        self.u(uv.outputs[0], q.inputs[0])
        return q.outputs[0]

    def relieve(self, h, fuerza=0.6, dist=0.05, antes=None):
        q = self.n("ShaderNodeBump")
        q.inputs["Strength"].default_value = fuerza
        q.inputs["Distance"].default_value = dist
        self.u(h, q.inputs["Height"])
        if antes:
            self.u(antes, q.inputs["Normal"])
        return q.outputs[0]

    def fin(self, color, rug=0.6, metal=0.0, normal=None, emite=None, fuerza=0.0):
        if isinstance(color, tuple):
            self.p.inputs["Base Color"].default_value = (*lin(color), 1)
        else:
            self.u(color, self.p.inputs["Base Color"])
        for nom, x in (("Roughness", rug), ("Metallic", metal)):
            if isinstance(x, (int, float)):
                self.p.inputs[nom].default_value = x
            else:
                self.u(x, self.p.inputs[nom])
        if normal:
            self.u(normal, self.p.inputs["Normal"])
        # lo que brilla va por su lado (se hornea aparte, una vez por fase)
        e = self.n("ShaderNodeEmission", name="BRILLO")
        if emite is None:
            e.inputs[0].default_value = (0, 0, 0, 1)
        elif isinstance(emite, tuple):
            e.inputs[0].default_value = (*lin(emite), 1)
        else:
            self.u(emite, e.inputs[0])
        return self.m


def lin(c):
    """De color 0-255 a lineal."""
    r = []
    for x in c[:3]:
        x = x / 255
        r.append(x / 12.92 if x <= 0.04045 else ((x + 0.055) / 1.055) ** 2.4)
    return tuple(r)


FASES = []       # los nodos "fase" (valor 1, 2 o 3) que se cambian al hornear cada una


def nodo_fase(N):
    q = N.n("ShaderNodeValue")
    q.outputs[0].default_value = 1
    FASES.append(q)
    return q.outputs[0]


def grietas(N, esc, umbral, semilla=0.0, dist=0.35):
    """Grietas encendidas: más anchas y más en cada fase. umbral: [f1, f2, f3]. Devuelve (máscara 0-1, color)."""
    f = nodo_fase(N)
    p = N.n("ShaderNodeMapping")
    p.inputs["Location"].default_value = (semilla, semilla * 1.7, 0)
    N.u(N.punto(), p.inputs[0])
    w = N.n("ShaderNodeTexNoise")
    w.inputs["Scale"].default_value = esc * 1.7
    N.u(p.outputs[0], w.inputs["Vector"])
    mz = N.n("ShaderNodeMix", data_type="RGBA", blend_type="LINEAR_LIGHT")
    mz.inputs[0].default_value = dist * 0.35
    N.u(p.outputs[0], mz.inputs[6])
    N.u(w.outputs["Color"] if "Color" in w.outputs else w.outputs[1], mz.inputs[7])
    v = N.n("ShaderNodeTexVoronoi", feature="DISTANCE_TO_EDGE")
    v.inputs["Scale"].default_value = esc
    N.u(mz.outputs[2], v.inputs["Vector"])
    zona = N.ruido(esc * 0.45, 2, 0.5)
    # ancho según la fase y la zona (no se agrieta parejo)
    g = N.mat("ADD", umbral[0], N.mat("ADD", N.mat("MULTIPLY", N.mat("GREATER_THAN", f, 1.5), umbral[1] - umbral[0]),
                                       N.mat("MULTIPLY", N.mat("GREATER_THAN", f, 2.5), umbral[2] - umbral[1])))
    g = N.mat("MULTIPLY", g, N.mat("MAXIMUM", N.mat("SUBTRACT", N.mat("MULTIPLY", zona, 4.2), 1.75), 0.0))
    m = N.mat("SUBTRACT", 1, N.mat("DIVIDE", v.outputs["Distance"], N.mat("MAXIMUM", g, 0.0001)), clamp=True)
    col = N.rampa(m, (0.0, (0, 0, 0)), (0.12, (150, 40, 6)), (0.45, (255, 150, 40)), (0.9, (255, 240, 190)))
    return m, col
