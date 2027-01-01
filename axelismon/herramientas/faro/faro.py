#!/usr/bin/env python3
"""El faro de Pueblo Raíz: cierra el barandal del mirador y pone la lámpara bien colgada, al centro. Escribe data/axelismon/faro.bin."""
import os, sys
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '../torres'))
import torres as t
X, W = 103, 1087; B = {}
for a in (-2, 2):  # el barandal tenía huecos en las diagonales
    for b in (-6, 6):
        B[X + a, 114, W + b] = B[X + b, 114, W + a] = 'spruce_fence[east=false,north=false,south=false,waterlogged=false,west=false]'
    for b in (-2, 2):
        B[X + a, 120, W + b] = 'lantern[hanging=true,waterlogged=false]'
    for y in (116, 117):  # tablas y faroles que flotaban
        B[X + a, y, W] = B[X, y, W + a] = 'air'
for y in range(116, 120):
    B[X, y, W + 1] = 'air'
B[X, 120, W] = 'chain[axis=y,waterlogged=false]'
for y in (117, 118, 119):
    B[X, y, W] = 'glowstone' if y == 118 else 'sea_lantern'
t.escribe({1: B}, os.path.join(t.AQ, 'faro.bin'))
