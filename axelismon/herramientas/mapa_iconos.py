#!/usr/bin/env python3
"""Iconos del mapa de la isla (16x16 cada uno): torre, torre descubierta, gimnasio, curar, centro comercial, candado, flecha del jugador, brillo, banco, tienda, casas, faro."""
from PIL import Image
import os
P = {'.': None, 'k': '15131C', 'w': 'FFFFFF', 'g': 'F2C14E', 'G': 'B9822A', 's': 'B9C0CE', 'S': '7D8596', 'd': '4B5160', 'v': '7BD66A', 'V': '3E8F3A', 'r': 'F0574F', 'R': 'A8302C', 'b': '59B8FF', 'B': '2C6FC0', 'm': 'B98BFF', 'p': 'F58FB9', 'c': 'FFF3D0'}
T = ['......kk........', '.....kkkk.......', '....kkssk.k.....', '..kkkkkkkkkkk...', '..kskskskskkk...', '..kssssssssk....', '...kkkkkkkk.....', '....ksSSsk......', '....ksddsk......', '....ksSSsk......', '....ksSSsk......', '....ksddsk......', '....ksSSsk......', '...kssSSssk.....', '...kskddksk.....', '...kkkkkkkk.....']
I = {
 'torre': ['.......kk.......', '......kSSk......', '.....kSSSSk.....', '..kk.kSSSSk.kk..', '..kSkSSSSSSkSk..', '..kSSSSSSSSSSk..', '...kkkkkkkkkk...', '....kSSddSSk....', '....kSSddSSk....', '....kSSSSSSk....', '....kSSSSSSk....', '....kSSddSSk....', '....kSSddSSk....', '...kSSSSSSSSk...', '...kSSkddkSSk...', '...kkkkkkkkkk...'],
 'torre_si': ['.......gg.......', '......kwwk......', '.....kgwwgk.....', '..kk.kgggGk.kk..', '..kgkgggGGGkGk..', '..kggggggGGGGk..', '...kkkkkkkkkk...', '....kcckkcck....', '....kcckkcGk....', '....kccccGGk....', '....kccccGGk....', '....kcckkGGk....', '....kcckkGGk....', '...kccccccGGk...', '...kcckddkGGk...', '...kkkkkkkkkk...'],
 'gimnasio': ['................', '..kk........kk..', '.kwwk......kwwk.', '.kwwwk....kwwwk.', '..kwwwk..kwwwk..', '...kwwwkkwwwk...', '....kwwwwwwk....', '.....kwwwwk.....', '.....kwwwwk.....', '....kwwwwwwk....', '.kk.kwwkkwwk.kk.', '.kgkwwk..kwwkgk.', '..kggk....kggk..', '..kggk....kggk..', '.kGkkGk..kGkkGk.', '.kkk.kk..kk.kkk.'],
 'curar': ['................', '................', '...kkk....kkk...', '..krrrk..krrrk..', '.krwrrrkkrrrrrk.', '.krwrrrrrrrrrrk.', '.krrrrrwwrrrrRk.', '.krrrrrwwrrrrRk.', '..krrwwwwwwrRk..', '..krrwwwwwwrRk..', '...krrrwwrrRk...', '....krrwwrRk....', '.....krrrRk.....', '......krRk......', '.......kk.......', '................'],
 'comercial': ['................', '..kkkkkkkkkkkk..', '..krrwwrrwwrrk..', '..krrwwrrwwrrk..', '..krrwwrrwwrrk..', '..kRkwkkRkwkRk..', '..kkkkkkkkkkkk..', '..kccccccccccк..'.replace('к', 'k'), '..kcbbbbckkkck..', '..kcbwbbckGkck..', '..kcbbbbckGkck..', '..kcccccckggck..', '..kcccccckGkck..', '..kkkkkkkkkkkk..', '................', '................'],
 'candado': ['................', '.....kkkkkk.....', '....kssssssk....', '...kssk..kssk...', '...ksk....ksk...', '...ksk....ksk...', '..kkkkkkkkkkkk..', '..kggggggggGGk..', '..kgggkkggGGGk..', '..kggkkkkGGGGk..', '..kgggkkggGGGk..', '..kgggkkggGGGk..', '..kgggggGGGGGk..', '..kkkkkkkkkkkk..', '................', '................'],
 'flecha': ['.......kk.......', '......kwwk......', '......kwwk......', '.....kwwwwk.....', '.....kwwwwk.....', '....kwwwwwwk....', '....kwwwwssk....', '...kwwwwwsssk...', '...kwwwwwsssk...', '..kwwwwwssssSk..', '..kwwwwkkssssk..', '.kwwwkk..kkssSk.', '.kwkk......kkSk.', '.kk..........kk.', '................', '................'],
 'brillo': ['................'] * 16,
 'banco': ['................', '.......kk.......', '.....kkggkk.....', '...kkggggGGkk...', '..kggggkkgGGGk..', '..kkkkkkkkkkkk..', '...kcck..kcck...', '...kcckkkkcck...', '...kcckggkcck...', '...kcckgGkcck...', '...kcckggkcck...', '...kcckkkkcck...', '..kkkkkkkkkkkk..', '..kggggggGGGGk..', '..kkkkkkkkkkkk..', '................'],
 'tienda': ['................', '......kkkk......', '.....kk..kk.....', '.....k....k.....', '...kkkkkkkkkk...', '...kbbbbbbBBk...', '...kbkbbbbkBk...', '...kbbbbbbBBk...', '..kbbbbggbbBBk..', '..kbbggggggBBk..', '..kbbbggggbBBk..', '..kbbbgbbgbBBk..', '..kbbbbbbbBBBk..', '..kkkkkkkkkkkk..', '................', '................'],
 'casas': ['................', '.......kk.......', '......krrk......', '.....krrrRk.kk..', '....krrrrRRkkk..', '...krrrrrRRRkk..', '..krrrrrrRRRRk..', '.kkkkkkkkkkkkkk.', '..kccccccccccк..'.replace('к', 'k'), '..kcbbckkkcGck..', '..kcbbckGkccGk..', '..kcccckGkccck..', '..kcccckGkccGk..', '..kkkkkkkkkkkk..', '................', '................'],
 'faro': ['.......kk.......', '......krrk......', '.gg..krrrRk..gg.', '..gg.kkkkkk.gg..', '.....kgwwgk.....', '..gg.kgwwgk.gg..', '.gg..kkkkkk..gg.', '.....kwwwsk.....', '.....krrrRk.....', '.....krrrRk.....', '....kwwwwssk....', '....krrrrRRk....', '....krrrrRRk....', '....kwwkkssk....', '...kwwwkkwssk...', '...kkkkkkkkkk...']}
I['parada'] = ['................', '............kkk.', '..........kkwwk.', '........kkwwwbk.', '......kkwwwwbk..', '.....kwwwwwbbk..', '....kwwwwwbbk...', '...kwwwwwbbk....', '...kwwwwbbk.....', '..kwwwwbbk......', '..kwwbbbk.......', '..kwbkkk........', '.kgkk...........', '.kgk............', '.kk.............', '................']
I['parada_no'] = [l.replace('w', 's').replace('b', 'S').replace('g', 'd') for l in I['parada']]
I['campamento'] = ['................', '.......kk.......', '......kwrk......', '.....kwwrrk.....', '.....kwwrrk.....', '....kwwkkrrk....', '....kwkddkrk....', '...kwwkddkrrk...', '...kwkddddkrk...', '..kwwkddddkrrk..', '..kwkddggddkrk..', '.kwwkdggggdkrrk.', '.kwkddgwwgddkrk.', '.kkkkkkggkkkkkk.', '................', '................']
I['ruina'] = ['................', '..kkkk....kkk...', '..kssk....ksSk..', '.kkssSk..kksSkk.', '.kssssSkkssssSk.', '.kkkkkkkkkkkkkk.', '..kssk....kssk..', '..ksSk....ksSk..', '..kssk.....kSk..', '..ksSk.kkkkksk..', '..ksvk.kggGksk..', '..kvSk.kkkkkSk..', '..kssk.kgGGkssk.', '.kkkkkkkkkkkkkk.', '.kvssSSssvssSSk.', '.kkkkkkkkkkkkkk.']
I['ayuntamiento'] = ['.......kk.......', '......kddk......', '.....kwwwwk.....', '.....kwkwwk.....', '.....kwkkwk.....', '.....kwwwwk.....', '...kkkkkkkkkk...', '..kddddddddddk..', '.kddddddddddddk.', '.kkkkkkkkkkkkkk.', '..kckcckkcckck..', '..kckcckkcckck..', '..kckcckGcckck..', '..kckcckkcckck..', '.kssssssssssssk.', '.kkkkkkkkkkkkkk.']
im = Image.new('RGBA', (16 * len(I), 16), (0, 0, 0, 0))
for n, (k, f) in enumerate(I.items()):
    for y, l in enumerate(f):
        assert len(l) == 16, (k, y, len(l))
        for x, c in enumerate(l):
            if P[c]:
                im.putpixel((n * 16 + x, y), tuple(int(P[c][i:i + 2], 16) for i in (0, 2, 4)) + (255,))
for y in range(16):
    for x in range(16):
        d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** .5
        im.putpixel((112 + x, y), (255, 255, 255, max(0, int(255 * (1 - d / 8) ** 1.6)) if d < 8 else 0))
f = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../src/main/resources/assets/axelismon/textures/gui/mapa.png'); im.save(f)
im.resize((1792, 128), 0).save('/tmp/m/iconos.png')
