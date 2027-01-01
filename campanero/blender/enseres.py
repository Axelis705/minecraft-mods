"""Lo gigante de la pelea, esculpido en Blender: la Gran Campana, el péndulo, el engrane, la aguja del cielo y las esquirlas de su campana
(partida de verdad y con física). Uso: python3 enseres.py ver salida.png | hornear | marco"""
import json
import math
import os
import struct
import sys

import bpy
import bmesh
import numpy as np
from mathutils import Matrix, Vector
from shapely import affinity
from shapely.geometry import LineString, Point, Polygon, box
from shapely.ops import unary_union

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import esculpir as E  # noqa: E402
import relieves as R  # noqa: E402
import taller as T  # noqa: E402
from taller import Nodos, anillos, caja, grietas, letra, pieza, placa, torno, tubo  # noqa: E402

TAU = math.tau


def ver_encendido(M):
    """Bronce de la Gran Campana: el lema y las horas encendidos en oro."""
    m = M["campana"].copy()
    m.name = "gran"
    t = m.node_tree
    N = Nodos.__new__(Nodos)
    N.m, N.t = m, t
    N.p = t.nodes["Principled BSDF"]
    im = [n for n in t.nodes if n.type == "TEX_IMAGE"][0]
    uv = N.n("ShaderNodeSeparateXYZ")
    u = N.n("ShaderNodeUVMap", uv_map="detalle")
    N.u(u.outputs[0], uv.inputs[0])
    v = uv.outputs[1]
    banda = N.mat("MAXIMUM", N.mat("MULTIPLY", N.mat("GREATER_THAN", v, .095), N.mat("LESS_THAN", v, .225)), N.mat("MULTIPLY", N.mat("GREATER_THAN", v, .33), N.mat("LESS_THAN", v, .68)))
    k = N.mat("MULTIPLY", N.mat("GREATER_THAN", im.outputs[0], .80), banda)
    e = t.nodes["BRILLO"]
    for l in list(e.inputs[0].links):
        t.links.remove(l)
    N.u(N.mezcla(k, (0, 0, 0), (255, 176, 60)), e.inputs[0])
    return m


def gran_campana(M, gr):
    n0 = len(T.PARTES)
    E.campana_("g", [0, 0, 0], 1.0, gr, M["dentro"], "todo", 60, "gran_campana", 24)
    for k in range(6):
        a = k / 6 * TAU
        p = [[math.sin(a) * rr, yy, -math.cos(a) * rr] for rr, yy in ((3.2, 18.6), (4.1, 20.2), (3.5, 22.0), (1.6, 22.6), (.4, 22.6))]
        tubo(f"ga{k}", p, [.75, .85, .85, .8, .7], M["bronce"], "todo", 7, grupo="gran_campana")
    torno("gc", [(1.4, 18), (1.3, 23.6), (2.1, 24.2), (2.1, 25), (0, 25.6)], [0, 0, 0], M["oro"], "todo", 12, grupo="gran_campana")
    torno("gb", [(0, 15), (.6, 14.6), (.5, 3), (1.1, 1.5), (2.3, -.8), (2.6, -2.4), (2.0, -3.8), (.9, -4.9), (0, -5.3)], [0, 0, 0], M["hierro"], "todo", 16, grupo="gran_campana")
    torno("gaz", [(8.9, .9), (10.5, 1.0), (10.7, .3), (10.3, -.5), (9.2, -.5)], [0, 0, 0], M["oro_g"], "todo", 60, grupo="gran_campana")
    for k in range(12):                                                    # gárgolas de sol en el hombro
        a = k / 12 * TAU
        placa(f"gr{k}", Polygon([(-.5, 0), (.5, 0), (0, 3.0)]), .5, M["oro"], "todo", lambda u, v, w, a=a: np.stack([math.sin(a) * (5.9 + v * .8) + math.cos(a) * u, 17.6 + v * .5 + w * .2, -math.cos(a) * (5.9 + v * .8) + math.sin(a) * u], -1), 0, grupo="gran_campana")
    for k in range(9):
        E._eslabon(f"gcad{k}", [0, 27.4 + k * 3.0, 0], k % 2, 1.7, M["hierro"], "todo", "gran_campana", 1.3, .55)
    return T.PARTES[n0:]


def pendulo(M):
    """El eje está en (0, 0, 0) y cuelga hacia abajo 122."""
    g = "pendulo"
    pl = lambda u, v, w: np.stack([u, v, -w], -1)                                          # noqa: E731
    for s in (-1, 1):
        caja(f"pv{s}", [1.5 * s - .6, -92, -.8], [1.2, 92, 1.6], M["hierro"], "todo", .25, grupo=g)
    for k in range(11):
        y = -6 - k * 8
        placa(f"pt{k}", unary_union([LineString([(-1.6, y - 3.4), (1.6, y + 3.4)]).buffer(.38, 1), LineString([(1.6, y - 3.4), (-1.6, y + 3.4)]).buffer(.38, 1), Point(0, y).buffer(.95, 4)]), 1.1, M["oro"], "todo", pl, 0, grupo=g)
        caja(f"pc{k}", [-2.6, y - 4.5, -1.2], [5.2, 1.0, 2.4], M["bronce"], "todo", .25, grupo=g)
    E._engrane("pe", 8.5, 7.0, 16, 2.4, [0, 0, 0], M["bronce"], "todo", 6, grupo=g)
    torno("pe2", [(0, 3.2), (1.6, 3.0), (2.8, 1.8), (3.2, 0)], [0, 0, 0], M["oro"], "todo", 16, "z", grupo=g)
    # el disco con su carátula y la gran hoja de media luna
    c = (0, -104)
    for s, d in ((1, "a"), (-1, "b")):
        torno("pd" + d, [(0, 2.6), (7, 2.6), (7.6, 2.2), (11.2, 2.0), (12.0, 1.3), (12.2, 0)], [0, c[1], 0], M["bronce"], "todo", 36, "z", grupo=g)
        if s < 0:
            o = T.PARTES[-1]
            for v in o.data.vertices:
                v.co[1] = -v.co[1]
            o.data.flip_normals()
        for h in range(12):
            a = h / 12 * TAU
            letra(f"ph{d}{h}", R.ROM[h], 3.1, .9, M["luz"], "todo", lambda u, v, w, a=a, s=s: np.stack([(math.sin(a) * (9.5 + v) + math.cos(a) * u) * s, c[1] + math.cos(a) * (9.5 + v) - math.sin(a) * u, (-2.3 - w) * s], -1), bisel=0, grupo=g)
        placa("pm" + d, unary_union([Polygon([(-.5, 0), (-.9, 5), (0, 7), (.9, 5), (.5, 0)]), affinity.rotate(Polygon([(-.6, 0), (-1.1, 3.4), (0, 5), (1.1, 3.4), (.6, 0)]), -60, origin=(0, 0)), Point(0, 0).buffer(1.2, 5)]), .7, M["oro"], "todo",
              lambda u, v, w, s=s: np.stack([u * s, c[1] + v, (-3.0 - w) * s], -1), 0, grupo=g)
    an = np.linspace(math.radians(-118), math.radians(118), 44)
    fu = [(math.sin(a) * 25, c[1] - math.cos(a) * 25 + 3) for a in an]
    de = [(math.sin(a) * 15.5, c[1] - math.cos(a) * 15.5 + 6) for a in an[::-1]]
    luna = Polygon(fu + de).buffer(0)
    placa("pl", unary_union([luna, box(-3, c[1] - 14, 3, c[1]), affinity.rotate(box(-1.6, -17, 1.6, 0), 62, origin=(0, 0)).buffer(0), ]) if False else unary_union([luna, box(-3, c[1] - 14, 3, c[1])]), 2.6, M["oro_g"], "todo", pl, .9, grupo=g, angulo=20)
    fi = Polygon([(math.sin(a) * 25.4, c[1] - math.cos(a) * 25.4 + 3) for a in an] + [(math.sin(a) * 23.4, c[1] - math.cos(a) * 23.4 + 3.2) for a in an[::-1]]).buffer(0)
    placa("pf", fi, .9, M["filo"], "todo", pl, .1, grupo=g)
    for s in (-1, 1):
        for k, (a, l) in enumerate(((118, 9), (96, 6), (74, 4))):           # garfios en las puntas
            a = math.radians(a) * s
            p = (math.sin(a) * 24, c[1] - math.cos(a) * 24 + 3)
            placa(f"pg{s}{k}", affinity.rotate(affinity.translate(Polygon([(-1.4, 0), (1.4, 0), (0, l)]), *p), -math.degrees(a) + 180, origin=p), 1.6, M["bronce"], "todo", pl, .3, grupo=g)


def engrane(M):
    g = "engrane"
    n, R1, r1 = 16, 24, 19.5
    p = []
    for k in range(n):
        for q, rr in ((-.33, r1), (-.17, R1), (.17, R1), (.33, r1)):
            a = (k + q) / n * TAU
            p.append((math.sin(a) * rr, math.cos(a) * rr))
    f = Polygon(p).difference(Point(0, 0).buffer(14.5, 10))
    rad = []
    for k in range(6):
        a = k * 60
        rad.append(affinity.rotate(Polygon([(-2.2, 3), (-1.2, 9), (-2.6, 15.2), (2.6, 15.2), (1.2, 9), (2.2, 3)]), a, origin=(0, 0)))
        rad.append(affinity.rotate(Point(0, 10).buffer(2.5, 5).difference(Point(0, 10).buffer(1.3, 4)), a, origin=(0, 0)))
    pl = lambda u, v, w: np.stack([u, v, -w], -1)                                          # noqa: E731
    placa("en1", f, 5.0, M["bronce"], "todo", pl, .7, grupo=g)
    placa("en2", unary_union(rad + [Point(0, 0).buffer(5, 6)]), 3.2, M["bronce_g"], "todo", pl, .4, grupo=g)
    placa("en3", Point(0, 0).buffer(17.6, 12).difference(Point(0, 0).buffer(15.6, 12)), 6.2, M["oro"], "todo", pl, .3, grupo=g)
    for s in (-1, 1):
        for h in range(12):
            a = h / 12 * TAU
            letra(f"enh{s}{h}", R.ROM[h], 2.9, .8, M["luz"], "todo", lambda u, v, w, a=a, s=s: np.stack([(math.sin(a) * (20.0 - 1.9 + .2 + v) + math.cos(a) * u) * s, math.cos(a) * (18.3 + v) - math.sin(a) * u, (-2.6 - w) * s], -1), bisel=0, grupo=g)
        torno(f"enc{s}", [(0, 3.4), (1.6, 3.2), (3.0, 2.2), (3.6, 1.2), (3.6, 0)], [0, 0, 0], M["oro"], "todo", 16, "z", grupo=g)
        if s < 0:
            o = T.PARTES[-1]
            for v in o.data.vertices:
                v.co[1] = -v.co[1]
            o.data.flip_normals()
    torno("enl", [(4.3, -2.0), (4.9, -2.0), (4.9, 2.0), (4.3, 2.0)], [0, 0, 0], M["filo"], "todo", 20, "z", grupo=g)


def aguja(M):
    """La manecilla del cielo: la punta en (0, 0, 0), hacia arriba 84."""
    g = "aguja"
    n0 = len(T.PARTES)
    E.arma({**M})
    for o in T.PARTES[n0:]:
        o["grupo"] = g
        for v in o.data.vertices:
            x, y, z = v.co
            # arma: punta en z = -76 (Blender y = -76/16), centro x = -15.5, y = 17.4
            v.co = (x + 15.5 / 16, z - 17.4 / 16, y + 76 / 16)
        o.data.flip_normals()
        for gr in list(o.vertex_groups):
            gr.name = "todo"


# ------------------------------------------------------------------ las esquirlas
def esquirlas(M, n=30):
    """Parte su campana por celdas (Voronoi) y deja que Blender calcule cómo vuelan. Devuelve las piezas y la física."""
    sys.path.insert(0, os.path.join(T.AQUI, "..", "herramientas"))
    import movimiento as MV
    import esqueleto as Q
    import coreografia as C
    # dónde está la campana en el instante del estallido
    a = C.morir()
    _, sal = MV.hornear(a)
    f = int(6.97 * MV.FPS)
    rot = {h: list(c["rotation"][f]) for h, c in sal.items()}
    pos = {h: list(c["position"][f]) for h, c in sal.items()}
    esc = {h: [1, 1, 1] for h in sal}
    ob = Q.armadura()
    Q.poner(ob, rot, pos, esc)
    bpy.context.view_layer.update()
    Mc = ob.matrix_world @ ob.pose.bones["campana"].matrix @ Matrix.Translation(-ob.data.bones["campana"].head_local)
    n0 = len(T.PARTES)
    p = E._remuestra(E.PERFIL, 20)
    q = E._remuestra([(0, 18.4), (4.0, 17.5), (5.2, 15), (5.5, 11), (6.0, 6.5), (7.0, 3.6), (8.3, 1.2), (9.0, -.3)], 14)
    ext = torno("ex", p[::-1], [0, 51, -13], M["campana"], "todo", 48, grupo="esquirlas")
    inn = torno("in", q[::-1], [0, 51, -13], M["dentro"], "todo", 48, grupo="esquirlas")
    inn.data.flip_normals()
    del T.PARTES[n0:]
    bpy.ops.object.select_all(action="DESELECT")
    ext.select_set(True)
    inn.select_set(True)
    bpy.context.view_layer.objects.active = ext
    bpy.ops.object.join()
    bm0 = bmesh.new()
    bm0.from_mesh(ext.data)
    bmesh.ops.remove_doubles(bm0, verts=bm0.verts, dist=.02)
    r = np.random.default_rng(3)
    sem = []
    while len(sem) < n:
        y = r.uniform(-.3, 19)
        rr = np.interp(y, [v[1] for v in E.PERFIL[::-1][1:]], [v[0] for v in E.PERFIL[::-1][1:]])
        an = r.uniform(0, TAU)
        c = np.array([math.sin(an) * rr, 51 + y, -13 - math.cos(an) * rr])
        if all(np.linalg.norm(c - s) > 3.1 for s in sem):
            sem.append(c)
    sem = [Vector((s[0], s[2], s[1])) / 16 for s in sem]
    pzs = []
    for i, s in enumerate(sem):
        bm = bm0.copy()
        for j, o in enumerate(sem):
            if i == j or not bm.verts:
                continue
            no = o - s
            if no.length > 1.3:
                continue
            ca = bmesh.ops.bisect_plane(bm, geom=bm.verts[:] + bm.edges[:] + bm.faces[:], plane_co=(s + o) / 2, plane_no=no, clear_outer=True)
            bo = [e for e in ca["geom_cut"] if isinstance(e, bmesh.types.BMEdge)]
            if bo:
                try:
                    fa = bmesh.ops.holes_fill(bm, edges=bo, sides=0)["faces"]
                    for w in fa:
                        w.material_index = 1
                except RuntimeError:
                    pass
        if len(bm.faces) < 4:
            bm.free()
            continue
        m = bpy.data.meshes.new(f"e{len(pzs)}")
        c = sum((v.co for v in bm.verts), Vector()) / len(bm.verts)
        bmesh.ops.translate(bm, verts=bm.verts, vec=-c)
        bm.to_mesh(m)
        bm.free()
        m.materials.append(M["campana"])
        m.materials.append(M["luz"])
        for q_ in m.polygons:
            q_.use_smooth = True
        m.set_sharp_from_angle(angle=math.radians(35))
        o = bpy.data.objects.new(f"e{len(pzs)}", m)
        bpy.context.scene.collection.objects.link(o)
        o.matrix_world = Mc @ Matrix.Translation(c)
        g = o.vertex_groups.new(name=f"e{len(pzs)}")
        g.add(list(range(len(m.vertices))), 1, "REPLACE")
        o["grupo"] = "esquirlas"
        o["doble"] = False
        pzs.append(o)
    bm0.free()
    bpy.data.objects.remove(ext)
    bpy.data.objects.remove(ob)
    # ---- física de verdad: cuerpos rígidos, el piso y una explosión adentro de la campana
    s = bpy.context.scene
    s.render.fps = 30
    s.frame_start, s.frame_end = 1, 110
    bpy.ops.rigidbody.world_add()
    s.rigidbody_world.point_cache.frame_end = 110
    s.rigidbody_world.substeps_per_frame = 20
    bpy.ops.mesh.primitive_plane_add(size=80, location=(0, 0, 0))
    piso = bpy.context.object
    bpy.ops.rigidbody.object_add(type="PASSIVE")
    piso.rigid_body.friction, piso.rigid_body.restitution = .7, .35
    for o in pzs:
        bpy.ops.object.select_all(action="DESELECT")
        o.select_set(True)
        bpy.context.view_layer.objects.active = o
        bpy.ops.rigidbody.object_add(type="ACTIVE")
        rb = o.rigid_body
        rb.collision_shape = "CONVEX_HULL"
        rb.mass = 1.0
        rb.friction, rb.restitution = .6, .3
        rb.linear_damping, rb.angular_damping = .06, .12
        rb.use_margin, rb.collision_margin = True, .004
    cen = Mc @ (Vector((0, -13, 58)) / 16)
    bpy.ops.object.effector_add(type="FORCE", location=cen + Vector((0, .25, -.55)))
    fz = bpy.context.object
    fz.field.falloff_power = .6
    fz.field.strength = 620
    fz.field.keyframe_insert("strength", frame=3)
    fz.field.strength = 0
    fz.field.keyframe_insert("strength", frame=5)
    bpy.ops.object.effector_add(type="TURBULENCE", location=cen)
    tu = bpy.context.object
    tu.field.strength, tu.field.size = 90, .6
    tu.field.keyframe_insert("strength", frame=3)
    tu.field.strength = 0
    tu.field.keyframe_insert("strength", frame=6)
    fis = np.zeros((110, len(pzs), 7), "f4")
    dg = bpy.context.evaluated_depsgraph_get()
    import esqueleto
    Lt = esqueleto.L.transposed()
    for k in range(110):
        s.frame_set(k + 1)
        dg = bpy.context.evaluated_depsgraph_get()
        for i, o in enumerate(pzs):
            mw = o.evaluated_get(dg).matrix_world
            lo = mw.translation
            qq = (Lt @ mw.to_3x3().normalized() @ esqueleto.L).to_quaternion()
            fis[k, i] = (lo[0], 1.5 - lo[2], lo[1], qq.x, qq.y, qq.z, qq.w)
    print("ESQUIRLAS", len(pzs), "caras", sum(len(o.data.polygons) for o in pzs), "altura máx", float(1.5 - fis[:, :, 1].min()), "lejos", float(np.abs(fis[-1, :, [0, 2]]).max()))
    bpy.ops.rigidbody.world_remove()
    for o in (piso, fz, tu):
        bpy.data.objects.remove(o)
    for i, o in enumerate(pzs):
        o.matrix_world = Matrix.Translation(((i % 8) * 1.2, 20 + i // 8 * 1.2, 0))                # separadas para hornearlas
    T.PARTES.extend(pzs)
    return pzs, fis


def marco(ruta):
    """El marco de su barra de vida, retratado en Blender (transparente)."""
    T.limpiar()
    M = E.materiales()
    g = "m"
    pl = lambda u, v, w: np.stack([u, v, -w], -1)                                          # noqa: E731
    X = 118
    for s in (-1, 1):
        for y, h in ((4.6, 1.5), (-4.6, 1.5)):
            caja(f"r{s}{y}", [(13 if s > 0 else -X), y - h / 2, -1.2], [X - 13, h, 2.4], M["oro_g"] if False else M["oro"], "todo", .45, 2, grupo=g)
        # remate: punta de manecilla calada
        f = Polygon([(0, 6.4), (5, 5.0), (9, 8.2), (14, 7.2), (20, 2.6), (30, 0), (20, -2.6), (14, -7.2), (9, -8.2), (5, -5.0), (0, -6.4), (2.4, 0)])
        f = f.difference(Polygon([(9.5, 0), (12.5, 3.2), (18.5, 0), (12.5, -3.2)]))
        placa(f"p{s}", affinity.scale(f, s, 1, origin=(0, 0)), 3.0, M["oro"], "todo", lambda u, v, w, s=s: np.stack([u + X * s, v, -w], -1), .7, grupo=g, angulo=20)
        placa(f"pl{s}", Polygon([(10.4, 0), (12.6, 2.2), (17, 0), (12.6, -2.2)]), 1.2, M["luz"], "todo", lambda u, v, w, s=s: np.stack([u * s + X * s, v, -w], -1), 0, grupo=g)
        for k, x in enumerate((48, 83)):
            E._engrane(f"e{s}{k}", 2.6, 2.0, 9, 1.6, [x * s, 5.6, -1.0], M["bronce"], "todo", 0, grupo=g)
            torno(f"d{s}{k}", [(0, 1.0), (1.3, .5), (0, -2.6)], [x * s, -6.0, -1.2], M["oro"], "todo", 8, grupo=g)
        for t0 in (0,):                                                     # roleos junto al centro
            p = [(s * (15 + math.cos(t) * r * 1.2 + 4), 10.2 + math.sin(t) * r) for t, r in zip(np.linspace(3.4, -3.2, 26), np.linspace(5.0, 1.2, 26))]
            placa(f"v{s}", LineString(p).buffer(.75, 2), 1.8, M["oro"], "todo", pl, .3, grupo=g)
            p = [(s * (15 + math.cos(t) * r * 1.2 + 4), -10.2 - math.sin(t) * r) for t, r in zip(np.linspace(3.4, -3.2, 26), np.linspace(5.0, 1.2, 26))]
            placa(f"w{s}", LineString(p).buffer(.75, 2), 1.8, M["oro"], "todo", pl, .3, grupo=g)
    an = np.arange(64) / 64 * TAU
    pf = [(1.6, 0), (1.1, 1.2), (-1.1, 1.2), (-1.6, 0), (-1.1, -1.2), (1.1, -1.2)]
    anillos("aro", [[[math.sin(a) * (14.2 + u), math.cos(a) * (14.2 + u), -w - .5] for u, w in pf] for a in np.append(an, 0)], M["bronce_g"], "todo", grupo=g)
    anillos("aro2", [[[math.sin(a) * (16.0 + u * .35), math.cos(a) * (16.0 + u * .35), -w * .9 - .6] for u, w in pf] for a in np.append(an, 0)], M["oro"], "todo", grupo=g)
    for k in range(12):
        a = k * 30
        if a in (90, 270):
            continue
        l = 6.5 if k % 3 == 0 else 3.6
        placa(f"s{k}", affinity.rotate(Polygon([(-1.1, 16), (1.1, 16), (.4, 16 + l * .55), (0, 16 + l), (-.4, 16 + l * .55)]), -a, origin=(0, 0)), 1.5, M["oro"], "todo", pl, .3, grupo=g)
    s = bpy.context.scene
    E.estudio()
    E.brillo_a_superficie()
    s.render.film_transparent = True
    cam = bpy.data.cameras.new("c")
    cam.type = "ORTHO"
    cam.ortho_scale = 300 / 16
    o = bpy.data.objects.new("c", cam)
    s.collection.objects.link(o)
    o.location = (0, -10, 0)
    o.rotation_euler = (math.radians(90), 0, 0)
    s.camera = o
    s.render.resolution_x, s.render.resolution_y = 1200, 200
    s.cycles.samples = 96
    s.render.image_settings.color_mode = "RGBA"
    s.render.filepath = ruta
    bpy.ops.render.render(write_still=True)


def armar():
    T.limpiar()
    M = E.materiales()
    gr = ver_encendido(M)
    gran_campana(M, gr)
    pendulo(M)
    engrane(M)
    aguja(M)
    return M


if __name__ == "__main__":
    que = sys.argv[1]
    if que == "marco":
        marco(sys.argv[2])
        sys.exit()
    M = armar()
    if que == "ver":
        for o in T.PARTES:
            d = {"gran_campana": (-3, 0, 1.5), "pendulo": (0, 0, 7.8), "engrane": (3.4, 0, 2), "aguja": (5.6, 0, .2)}[o["grupo"]]
            o.location = d
        E.estudio()
        E.foto(sys.argv[2], 8, 3.5, .62, 1, 0, (1300, 1000), 24, 3.0)
    else:
        pz, fis = esquirlas(M)
        import hornear as H
        H.TAM = 2048
        gr = {}
        for o in T.PARTES:
            gr.setdefault(o["grupo"] if o["grupo"] != "esquirlas" else o.name, []).append(o)
        pzn = [o.name for o in pz]
        obs = [H.unir(v, k) for k, v in gr.items()]
        for o in obs:
            o.data.transform(Matrix.Identity(4))
        H.desplegar(obs, crece={"gran_campana": 2.3, "pendulo": 1.25, "aguja": 1.2})
        E.estudio(bake=True)
        s = bpy.context.scene
        s.cycles.use_denoising = False
        s.cycles.max_bounces = 3
        tex = os.path.join(H.RES, "textures", "entity")
        E.poner_fase(3)
        gran = [o for o in obs if o.name not in pzn]
        esq = [o for o in obs if o.name in pzn]
        if len(esq) > 1:
            pos = {o.name: o.matrix_world.copy() for o in esq}
        H.solo_brillo(True, obs)
        im = H.imagen("luz")
        H.hornear(gran, im, "EMIT", 4)

        def juntos(tipo, mu):
            H.apuntar(im, esq)
            s.cycles.samples = mu
            for q in gran:
                q.hide_render = True
            bpy.ops.object.select_all(action="DESELECT")
            for o in esq:
                o.select_set(True)
            bpy.context.view_layer.objects.active = esq[0]
            bpy.ops.object.bake(type=tipo, margin=4, use_clear=False)
            for q in gran:
                q.hide_render = False
        juntos("EMIT", 4)
        a = H.pixeles(im)[..., :3]
        H.guardar(a, os.path.join(tex, "enseres_luz.png"), 64)
        br = a.max(2)
        mm = os.path.join(H.RES, "mallas")
        for o in gran:
            o.vertex_groups.clear()
            H.exportar([o], os.path.join(mm, o.name + ".malla"), con_huesos=False, brillo=br)
        # las esquirlas: un "hueso" por pedazo, cada uno alrededor de su propio centro
        import esqueleto as Q
        viejo = Q.HUESOS
        Q.HUESOS = [(f"e{i}", None, [0, 24, 0], [0, 0, 0]) for i in range(len(pzn))]
        H.exportar(esq, os.path.join(mm, "esquirlas.malla"), brillo=br)
        Q.HUESOS = viejo
        with open(os.path.join(mm, "esquirlas.fisica"), "wb") as f:
            f.write(struct.pack(">HH", *fis.shape[:2]))
            f.write(fis.astype(">f4").tobytes())
        H.solo_brillo(False, obs)
        im = H.imagen("color")
        H.hornear(gran, im, "COMBINED", 30)
        juntos("COMBINED", 30)
        H.guardar(H.componer(H.pixeles(im))[..., :3], os.path.join(tex, "enseres.png"), 256)
        print("LISTO")
