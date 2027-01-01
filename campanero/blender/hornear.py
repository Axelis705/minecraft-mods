"""Hornea la escultura: una textura con su luz pintada, tres de brillo (una por fase) y la malla con sus huesos para el juego."""
import os
import struct
import sys
import time

import bpy
import bmesh
import numpy as np

import esculpir as E
import esqueleto as Q
import taller as T

RES = Q.RES
TAM = int(os.environ.get("TAM", 2048))
MUE = int(os.environ.get("MUESTRAS", 40))


def unir(partes, nombre):
    bpy.ops.object.select_all(action="DESELECT")
    for o in partes:
        o.select_set(True)
    bpy.context.view_layer.objects.active = partes[0]
    if len(partes) > 1:
        bpy.ops.object.join()
    o = bpy.context.view_layer.objects.active
    o.name = nombre
    return o


def desplegar(obs, margen=.0016, angulo=55, crece=None):
    bpy.ops.object.select_all(action="DESELECT")
    for o in obs:
        o.select_set(True)
        l = o.data.uv_layers.get("atlas") or o.data.uv_layers.new(name="atlas")
        o.data.uv_layers.active = l
        l.active_render = True
    bpy.context.view_layer.objects.active = obs[0]
    bpy.ops.object.mode_set(mode="EDIT")
    bpy.ops.mesh.select_all(action="SELECT")
    bpy.ops.uv.smart_project(angle_limit=np.radians(angulo), island_margin=0, area_weight=0.3, correct_aspect=False, scale_to_bounds=False)
    bpy.ops.uv.select_all(action="SELECT")
    bpy.ops.uv.average_islands_scale()
    if crece:                                                               # lo que se ve más de cerca lleva más textura
        bpy.ops.object.mode_set(mode="OBJECT")
        for o in obs:
            k = crece.get(o.name, 1)
            l = o.data.uv_layers["atlas"].data
            u = np.empty(len(l) * 2, "f4")
            l.foreach_get("uv", u)
            l.foreach_set("uv", u * k)
        bpy.ops.object.mode_set(mode="EDIT")
        bpy.ops.mesh.select_all(action="SELECT")
        bpy.ops.uv.select_all(action="SELECT")
    bpy.ops.uv.pack_islands(rotate=True, rotate_method="CARDINAL", margin_method="FRACTION", margin=margen, shape_method="AABB")
    bpy.ops.object.mode_set(mode="OBJECT")


def imagen(nombre, t=None):
    t = t or TAM
    im = bpy.data.images.new(nombre, t, t, alpha=True, float_buffer=False)
    im.generated_color = (0, 0, 0, 0)
    return im


def apuntar(im, obs):
    for m in {m for o in obs for m in o.data.materials}:
        t = m.node_tree
        n = t.nodes.get("LIENZO") or t.nodes.new("ShaderNodeTexImage")
        n.name = "LIENZO"
        n.image = im
        for q in t.nodes:
            q.select = False
        n.select = True
        t.nodes.active = n


def solo_brillo(si, obs):
    for m in {m for o in obs for m in o.data.materials}:
        t = m.node_tree
        s = [n for n in t.nodes if n.type == "OUTPUT_MATERIAL"][0]
        t.links.new(t.nodes["BRILLO" if si else "Principled BSDF"].outputs[0], s.inputs[0])


def hornear(obs, im, tipo, muestras, limpia=False):
    s = bpy.context.scene
    s.cycles.samples = muestras
    apuntar(im, obs)
    for o in obs:                                                          # cada grupo solo: nadie le hace sombra a nadie
        for q in obs:
            q.hide_render = q is not o
        bpy.ops.object.select_all(action="DESELECT")
        o.select_set(True)
        bpy.context.view_layer.objects.active = o
        t = time.time()
        bpy.ops.object.bake(type=tipo, margin=6, use_clear=False)
        print("HORNO", tipo, o.name, round(time.time() - t), "s", flush=True)
    for q in obs:
        q.hide_render = False


def pixeles(im):
    a = np.empty(im.size[0] * im.size[1] * 4, "f4")
    im.pixels.foreach_get(a)
    return a.reshape(im.size[1], im.size[0], 4)[::-1]


def guardar(a, ruta, colores=None):
    from PIL import Image
    q = Image.fromarray((np.clip(a, 0, 1) * 255 + .5).astype("u1"), "RGBA" if a.shape[2] == 4 else "RGB")
    if colores:
        q = q.quantize(colores, method=Image.Quantize.FASTOCTREE if q.mode == "RGBA" else Image.Quantize.MEDIANCUT, dither=Image.Dither.FLOYDSTEINBERG)
    q.save(ruta, optimize=True)
    print("TEXTURA", os.path.basename(ruta), os.path.getsize(ruta) // 1024, "KB")


def exportar(obs, ruta, encendidos=("luz", "filo"), con_huesos=True, rejilla=None, brillo=None):
    """La malla para el juego (big endian). Espacio del modelo de Minecraft: (x, 24 - y, z) / 16."""
    nom = [h[0] for h in Q.huesos()] if con_huesos else ["todo"]
    idx = {n: i for i, n in enumerate(nom)}
    V, W, caras = {}, [], []
    lista = []
    for o in obs:
        m = o.data
        uv = m.uv_layers["atlas"].data
        gn = {g.index: idx.get(g.name, 0) for g in o.vertex_groups}
        pes = []
        for v in m.vertices:
            p = sorted(((g.weight, gn[g.group]) for g in v.groups if g.weight > .004), reverse=True)[:4] or [(1, 0)]
            s = sum(a for a, _ in p)
            pes.append(tuple((h, round(a / s, 4)) for a, h in p))
        ln = m.corner_normals
        for p in m.polygons:
            li = list(p.loop_indices)
            trozos = [li] if len(li) <= 4 else [[li[0], li[i], li[i + 1]] + ([li[i + 2]] if i + 2 < len(li) else []) for i in range(1, len(li) - 1, 2)]
            mat = m.materials[p.material_index].name
            for tr in trozos:
                if len(tr) == 3:
                    tr = tr + [tr[2]]
                es = []
                for k in tr:
                    vi = m.loops[k].vertex_index
                    c, n = m.vertices[vi].co, ln[k].vector
                    pos = (c[0], 1.5 - c[2], c[1])
                    nor = (n[0], -n[2], n[1])
                    q = (o.name, vi, round(nor[0], 2), round(nor[1], 2), round(nor[2], 2))
                    if q not in V:
                        V[q] = len(lista)
                        lista.append((pos, nor, pes[vi]))
                    u = uv[k].uv
                    es.append((V[q], u[0], 1 - u[1]))
                prim = max(((w, h) for k in tr[:1] for h, w in pes[m.loops[k].vertex_index]))[1]
                ba = 1 if mat.split(".")[0] in encendidos else 0
                if o.name == "capa":
                    ba |= 2
                if brillo is not None:
                    h, w = brillo.shape
                    us = np.array([(e[1], e[2]) for e in es])
                    a, b = np.clip((us.min(0) * [w, h]).astype(int), 0, w - 1), np.clip((us.max(0) * [w, h]).astype(int) + 1, 1, w)
                    if brillo[a[1]:b[1], a[0]:b[0]].max() > .03:
                        ba |= 4
                caras.append((es, prim, ba))
    with open(ruta, "wb") as f:
        f.write(struct.pack(">iH", 0x4D414C4C, len(nom)))
        for n in nom:
            b = n.encode()
            f.write(struct.pack(">B", len(b)) + b)
        f.write(struct.pack(">i", len(lista)))
        for pos, nor, pe in lista:
            f.write(struct.pack(">6fB", *pos, *nor, len(pe)))
            for h, w in pe:
                f.write(struct.pack(">Bf", h, w))
        f.write(struct.pack(">i", len(caras)))
        for es, prim, ba in caras:
            for v, u, w in es:
                f.write(struct.pack(">iff", v, u, w))
            f.write(struct.pack(">BB", prim, ba))
    print("MALLA", os.path.basename(ruta), "vértices", len(lista), "cuadros", len(caras), "con brillo", sum(1 for c in caras if c[2] & 4), os.path.getsize(ruta) // 1024, "KB", flush=True)


def componer(col, oc=None):
    """Del horno a la textura: un poco más de contraste y color, como pintada a mano."""
    a = np.clip(col[..., :3], 0, 1)
    l = a @ np.array([.299, .587, .114])
    a = l[..., None] + (a - l[..., None]) * 1.18
    a = np.clip((a - .5) * 1.10 + .53, 0, 1)
    return np.dstack([a, np.ones(a.shape[:2])])


def todo():
    gr = {}
    for o in T.PARTES:
        gr.setdefault("capa" if o["grupo"] == "capa" else o["grupo"], []).append(o)
    obs = [unir(v, k) for k, v in gr.items()]
    print("GRUPOS", [(o.name, len(o.data.polygons)) for o in obs], flush=True)
    desplegar(obs)
    E.estudio(bake=True)
    bpy.context.scene.cycles.use_denoising = False
    bpy.context.scene.cycles.max_bounces = 3
    tex = os.path.join(RES, "textures", "entity")
    solo_brillo(True, obs)
    br = None
    for f in (1, 2, 3):
        E.poner_fase(f)
        im = imagen(f"brillo{f}")
        hornear(obs, im, "EMIT", 4)
        a = pixeles(im)[..., :3]
        br = a.max(2) if br is None else np.maximum(br, a.max(2))
        guardar(a, os.path.join(tex, f"campanero_luz{f}.png"), 64)
    E.poner_fase(1)
    exportar(obs, os.path.join(RES, "mallas", "campanero.malla"), brillo=br)
    solo_brillo(False, obs)
    im = imagen("color")
    hornear(obs, im, "COMBINED", MUE)
    guardar(componer(pixeles(im))[..., :3], os.path.join(tex, "campanero.png"), 256)
    for f in ("_f2", "_f3"):
        p = os.path.join(tex, f"campanero{f}.png")
        if os.path.exists(p):
            os.remove(p)
