#!/usr/bin/env python3
"""Texturas propias de la canasta (16x16 cada cuadro) y del poste de la parada, con su modelo."""
import json, os, random
from PIL import Image, ImageDraw
A = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../src/main/resources/assets/axelismon'); R = random.Random(4)
def hx(c): return tuple(int(c[i:i + 2], 16) for i in (0, 2, 4)) + (255,)
def ruido(im, x0, y0, n, k):
    for y in range(n):
        for x in range(n):
            r, g, b, a = im.getpixel((x0 + x, y0 + y)); d = R.randint(-k, k); im.putpixel((x0 + x, y0 + y), tuple(max(0, min(255, c + d)) for c in (r, g, b)) + (a,))
im = Image.new('RGBA', (64, 64)); D = ImageDraw.Draw(im)
def q(n): return n % 4 * 16, n // 4 * 16
x, y = q(0)  # mimbre trenzado
for j in range(16):
    for i in range(16):
        a = (i // 4 + j // 2) % 2; c = (196, 148, 84) if a else (160, 112, 58)
        if i % 4 == 0: c = tuple(int(v * .78) for v in c)
        if j % 2 == 1: c = tuple(int(v * .9) for v in c)
        im.putpixel((x + i, y + j), c + (255,))
ruido(im, x, y, 16, 6)
x, y = q(1)  # madera
D.rectangle([x, y, x + 15, y + 15], fill=hx('7A4F2B'))
for j in (0, 4, 8, 12): D.line([x, y + j, x + 15, y + j], fill=hx('573619'))
for _ in range(18): a, b = R.randint(0, 12), R.randint(0, 15); D.line([x + a, y + b, x + a + 3, y + b], fill=hx(R.choice(['8C5E36', '6C4424'])))
x, y = q(2)  # cojín
D.rectangle([x, y, x + 15, y + 15], fill=hx('B8323A'))
for i in range(0, 16, 8):
    for j in range(0, 16, 8): D.rectangle([x + i, y + j, x + i + 7, y + j + 7], outline=hx('8F222B')); D.point((x + i + 3, y + j + 3), fill=hx('F2C14E')); D.line([x + i + 1, y + j + 1, x + i + 5, y + j + 1], fill=hx('D8525A'))
x, y = q(3)  # lona (se pinta del color de la zona)
D.rectangle([x, y, x + 15, y + 15], fill=(236, 236, 236, 255))
for j in range(0, 16, 2): D.line([x, y + j, x + 15, y + j], fill=(222, 222, 222, 255))
ruido(im, x, y, 16, 5)
x, y = q(4)  # cuerda
for j in range(16):
    for i in range(16): im.putpixel((x + i, y + j), hx('CDB387') if (i + j) % 4 < 2 else hx('9C7F52'))
x, y = q(5)  # oro
D.rectangle([x, y, x + 15, y + 15], fill=hx('E0A93A'))
for i in range(0, 16, 3): D.line([x + i, y, x + i, y + 15], fill=hx('F7D67A' if i % 2 else 'B47F22'))
x, y = q(6); D.rectangle([x, y, x + 15, y + 15], fill=hx('FFE9A8')); D.rectangle([x, y, x + 2, y + 3], fill=hx('FFF8DC'))
x, y = q(7)  # bulto de tela
D.rectangle([x, y, x + 15, y + 15], fill=hx('A88E6A')); D.line([x + 2, y, x + 2, y + 15], fill=hx('5F4326')); D.line([x + 5, y, x + 5, y + 15], fill=hx('5F4326')); D.line([x, y + 2, x + 15, y + 2], fill=hx('5F4326')); ruido(im, x, y, 16, 7)
im.save(A + '/textures/entity/canasta.png')
# poste: 32x32 → madera, tablero con una pluma, oro, piedra
im = Image.new('RGBA', (32, 32)); D = ImageDraw.Draw(im)
D.rectangle([0, 0, 15, 15], fill=hx('6B4526'))
for i in (0, 4, 8, 12): D.line([i, 0, i, 15], fill=hx('4A2E16'))
for _ in range(14): a, b = R.randint(0, 15), R.randint(0, 11); D.line([a, b, a, b + 3], fill=hx(R.choice(['7D5532', '5E3B1F'])))
P = {'.': None, 'o': 'F2C14E', 'O': 'B9822A', 'a': '2C5C9E', 'A': '1F4477', 'w': 'FFFFFF', 's': 'C9D6EA', 'k': '15243D'}
T = ['oooooooooooooooo', 'oaaaaaaaaaaaaaaO', 'oaaaaaaaaaaawwaO', 'oaaaaaaaaawwwsaO', 'oaaaaaaawwwwsaaO', 'oaaaaaawwwwssaaO', 'oaaaaawwwwwsaaaO', 'oaaaawwwwwssaaaO', 'oaaawwwwwssaaaaO', 'oaaawwwwssaaaaaO', 'oaawwwwssaaaaaaO', 'oaawwsssaaaaaaaO', 'oaawsaaaaaaaaaaO', 'oawaaaaaaaaaaaaO', 'oaaaaaaaaaaaaaaO', 'oOOOOOOOOOOOOOOO']
for j, l in enumerate(T):
    for i, c in enumerate(l): im.putpixel((16 + i, j), hx(P[c]))
D.rectangle([0, 16, 15, 31], fill=hx('E0A93A')); D.line([0, 16, 15, 16], fill=hx('F7D67A')); D.line([0, 31, 15, 31], fill=hx('B47F22')); D.line([0, 16, 0, 31], fill=hx('F7D67A'))
D.rectangle([16, 16, 31, 31], fill=hx('8B8F98'))
for j in (16, 24): D.line([16, j, 31, j], fill=hx('63666E'))
for i, j in ((20, 16), (28, 16), (24, 24), (31, 24)): D.line([i, j, i, j + 7], fill=hx('63666E'))
ruido(im, 16, 16, 16, 6)
im.save(A + '/textures/block/parada.png')
def caja(a, b, t, uv=None, **k):
    d = [b[i] - a[i] for i in range(3)]; o = {'madera': (0, 0), 'tablero': (8, 0), 'oro': (0, 8), 'piedra': (8, 8)}[t]
    f = {}
    for n, (w, h) in dict(north=(d[0], d[1]), south=(d[0], d[1]), east=(d[2], d[1]), west=(d[2], d[1]), up=(d[0], d[2]), down=(d[0], d[2])).items():
        w, h = min(w, 16) / 2, min(h, 16) / 2
        f[n] = dict(uv=[o[0], o[1], o[0] + w, o[1] + h], texture='#t')
    return dict({'from': a, 'to': b, 'faces': f}, **k)
E = [caja([3, 0, 3], [13, 2, 13], 'piedra'), caja([5, 2, 5], [11, 4, 11], 'piedra'), caja([7, 4, 7], [9, 24, 9], 'madera'), caja([6.5, 23, 6.5], [9.5, 25, 9.5], 'oro'),
     caja([1, 20, 7.25], [7, 21.5, 8.75], 'madera'), caja([9, 20, 7.25], [15, 21.5, 8.75], 'madera'), caja([.5, 19.5, 6.75], [2, 22, 9.25], 'oro'), caja([14, 19.5, 6.75], [15.5, 22, 9.25], 'oro')]
t = caja([2, 8, 5.5], [14, 20, 6.5], 'madera'); t['faces']['north'] = dict(uv=[8, 0, 16, 8], texture='#t'); t['rotation'] = dict(origin=[8, 14, 6], axis='x', angle=-22.5); E.append(t)
json.dump(dict(textures=dict(t='axelismon:block/parada', particle='axelismon:block/parada'), elements=E, display=dict(gui=dict(rotation=[25, 205, 0], translation=[0, -2.5, 0], scale=[.58] * 3), ground=dict(translation=[0, 2, 0], scale=[.35] * 3),
          fixed=dict(scale=[.6] * 3), thirdperson_righthand=dict(rotation=[75, 45, 0], translation=[0, 2, 0], scale=[.35] * 3), firstperson_righthand=dict(rotation=[0, 45, 0], scale=[.35] * 3))), open(A + '/models/block/parada.json', 'w'))
json.dump(dict(parent='axelismon:block/parada'), open(A + '/models/item/parada.json', 'w'))
json.dump(dict(variants={f'facing={d}': dict({'model': 'axelismon:block/parada'}, **({'y': r} if r else {})) for d, r in (('north', 0), ('east', 90), ('south', 180), ('west', 270))}), open(A + '/blockstates/parada.json', 'w'), indent=1)
p = A + '/lang/en_us.json'; l = json.load(open(p)); l['block.axelismon.parada'] = 'Parada de Vuelo'; l['entity.axelismon.vuelo'] = 'Canasta de vuelo'; json.dump(l, open(p, 'w'), ensure_ascii=False, indent=1)
