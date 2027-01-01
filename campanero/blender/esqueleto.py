"""El esqueleto del juego dentro de Blender. Todos los huesos quedan derechos (sin giro de reposo), así que su giro en Blender es el del
juego pasado por L: (x, y, z) del modelo de Minecraft (y hacia abajo) -> (x, z, -y) de Blender."""
import json
import math
import os
import sys

import bpy
import numpy as np
from mathutils import Euler, Matrix, Vector

AQUI = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(AQUI, "..", "src", "main", "resources", "assets", "campanero")
sys.path.insert(0, os.path.join(AQUI, "..", "herramientas"))
L = Matrix(((1, 0, 0), (0, 0, 1), (0, -1, 0)))
HUESOS = None


def huesos():
    global HUESOS
    if HUESOS is None:
        g = json.load(open(os.path.join(RES, "geo", "campanero.geo.json")))["minecraft:geometry"][0]
        HUESOS = [(b["name"], b.get("parent"), b["pivot"], b.get("rotation", [0, 0, 0])) for b in g["bones"]]
    return HUESOS


def giro_b(r):
    """Grados del juego (rx, ry, rz) -> matriz en Blender."""
    rx, ry, rz = (math.radians(a) for a in r)
    m = Matrix.Rotation(rz, 3, "Z") @ Matrix.Rotation(ry, 3, "Y") @ Matrix.Rotation(rx, 3, "X")
    return L @ m @ L.transposed()


def giro_juego(m, cerca=None):
    """Matriz en Blender -> grados del juego (lo más cerca posible de los de antes, para que no brinque)."""
    q = L.transposed() @ m @ L
    e = q.to_euler("XYZ", Euler([math.radians(a) for a in cerca], "XYZ")) if cerca is not None else q.to_euler("XYZ")
    return [math.degrees(a) for a in e]


def armadura():
    a = bpy.data.armatures.new("esqueleto")
    o = bpy.data.objects.new("esqueleto", a)
    bpy.context.scene.collection.objects.link(o)
    bpy.context.view_layer.objects.active = o
    bpy.ops.object.mode_set(mode="EDIT")
    for n, p, pv, _ in huesos():
        b = a.edit_bones.new(n)
        b.head = Vector((pv[0], pv[2], pv[1])) / 16
        b.tail = b.head + Vector((0, .15, 0))
        b.roll = 0
        if p:
            b.parent = a.edit_bones[p]
    bpy.ops.object.mode_set(mode="OBJECT")
    for b in o.pose.bones:
        b.rotation_mode = "QUATERNION"
    return o


def vestir(o, partes):
    for p in partes:
        p.parent = o
        m = p.modifiers.new("esqueleto", "ARMATURE")
        m.object = o


def poner(o, rot, pos, esc):
    """rot: grados por hueso (sin contar el giro de reposo), pos: unidades del modelo, esc."""
    for n, p, pv, r0 in huesos():
        b = o.pose.bones[n]
        r, q, s = rot.get(n, (0, 0, 0)), pos.get(n, (0, 0, 0)), esc.get(n, (1, 1, 1))
        b.rotation_quaternion = giro_b([r0[i] + r[i] for i in range(3)]).to_quaternion()
        b.location = Vector((q[0], q[2], q[1])) / 16
        b.scale = (s[0], s[2], s[1])


def de_clip(clip, t):
    """La pose de una animación ya guardada en el juego."""
    from visor import canal
    an = json.load(open(os.path.join(RES, "animations", "campanero.animation.json")))["animations"]
    a = an["animation.campanero." + clip]
    rot, pos, esc = {}, {}, {}
    for h, c in a["bones"].items():
        for k, d in (("rotation", rot), ("position", pos), ("scale", esc)):
            if c.get(k) is not None:
                d[h] = list(canal(c[k], t))
    return rot, pos, esc
