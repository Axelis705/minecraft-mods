"""Las 5 cajas de premios y sus llaves: texturas, modelos (base y tapa por separado, para que la tapa se abra) y archivos.
Uso: python3 herramientas/cajas.py"""
import json, math, os, random
from PIL import Image

AQUI = os.path.dirname(os.path.abspath(__file__))
A = os.path.join(AQUI, '..', 'src', 'main', 'resources', 'assets', 'axelismon')
N = 32


def ruta(*p):
    f = os.path.join(A, *p)
    os.makedirs(os.path.dirname(f), exist_ok=True)
    return f


def hexa(c):
    return tuple(int(c[i:i + 2], 16) for i in (0, 2, 4))


def mez(a, b, k):
    return tuple(int(a[i] + (b[i] - a[i]) * k) for i in range(3))


def guarda(o, *p):
    json.dump(o, open(ruta(*p), 'w', encoding='utf-8'), ensure_ascii=False, indent=1)


# base, base oscura, metal, metal oscuro, brillo de adentro, llave
T = {'comun': ('A9683B', '7A4527', 'D8DCE4', '8E95A5', 'FFC98A'),
     'rara': ('2F5FA8', '1E3E78', 'E8EEF8', '92A4C4', '9FD4FF'),
     'epica': ('3A2458', '241539', 'F2C14E', 'A9761E', 'D49BFF'),
     'evento': ('F7F0FA', 'DCC8EA', 'FF8CC6', 'C2508F', 'FFD0EC'),
     'legendaria': ('101B44', '070C22', 'FFE9AE', 'C99A3C', 'C8FFF4')}


def panel(t, r):
    b, o = hexa(T[t][0]), hexa(T[t][1])
    im = Image.new('RGBA', (N, N))
    for y in range(N):
        for x in range(N):
            if t == 'comun':  # tablas
                f = y // 8
                k = 0.10 * math.sin((x + f * 11) * 0.9 + math.sin(y * 1.3 + f)) + r.uniform(-.06, .06)
                c = mez(b, o, max(0, min(1, 0.22 + k + (0.75 if y % 8 == 7 else 0) - (0.18 if y % 8 == 0 else 0))))
                if x == (9 + f * 13) % N and y % 8 != 7:
                    c = mez(c, o, .7)
            elif t == 'rara':  # placas de acero con remaches
                q, w = x % 16, y % 16
                k = 0.12 + r.uniform(-.04, .04) + 0.25 * (w / 16) - (0.12 if (x + y) % 23 == 0 else 0)
                c = mez(b, o, max(0, k))
                if q in (0, 15) or w in (0, 15):
                    c = mez(b, o, .85)
                elif q == 1 or w == 1:
                    c = mez(b, (255, 255, 255), .16)
                if (q, w) in ((3, 3), (12, 3), (3, 12), (12, 12)):
                    c = mez(b, (255, 255, 255), .45)
            elif t == 'epica':  # piedra morada con vetas que brillan
                v = math.sin(x * .55 + 2.2 * math.sin(y * .33)) + math.sin(y * .47 + 1.7 * math.sin(x * .29 + 1))
                c = mez(b, o, max(0, min(1, .45 + r.uniform(-.12, .12))))
                if abs(v) < .10:
                    c = hexa('B868FF')
                elif abs(v) < .24:
                    c = mez(c, hexa('8A3FE0'), .55)
            elif t == 'legendaria':  # cielo de noche con aurora y estrellas
                c = mez(b, o, max(0, min(1, y / N + r.uniform(-.05, .05))))
                for q, (col, h) in enumerate((('2FE0C4', 9), ('7A5CFF', 17), ('2FB8FF', 24))):
                    w = abs(y - h - 3.2 * math.sin(x * .2 + q * 2) - 1.4 * math.sin(x * .55 + q))
                    if w < 3.4:
                        c = mez(c, hexa(col), .75 * (1 - w / 3.4))
                if (x * 37 + y * 91 + x * y * 13) % 67 == 0:
                    c = (255, 255, 240)
            else:  # evento: rombos claros con estrellitas
                q = (x + y) // 8 % 2 ^ ((x - y) // 8) % 2
                c = mez(b, o, .75 if q else .05)
                c = mez(c, (255, 255, 255), max(0, r.uniform(-.05, .08)))
                if (x % 16, y % 16) in ((8, 7), (7, 8), (8, 8), (9, 8), (8, 9)):
                    c = hexa('FFD257')
            im.putpixel((x, y), c + (255,))
    return im


def metal(t, r):
    b, o = hexa(T[t][2]), hexa(T[t][3])
    im = Image.new('RGBA', (N, N))
    for y in range(N):
        for x in range(N):
            k = .28 + .28 * math.sin((x + y) * .32) + r.uniform(-.05, .05)
            c = mez(b, o, max(0, min(1, k)))
            if (x + y) % 32 in (6, 7):
                c = mez(b, (255, 255, 255), .6)
            im.putpixel((x, y), c + (255,))
    return im


def acento(r):
    """gris claro: el juego lo pinta del color de la ciudad"""
    im = Image.new('RGBA', (N, N))
    for y in range(N):
        for x in range(N):
            v = 225 + r.randint(-8, 8) + (22 if (x + y) % 16 < 3 else 0) - (40 if y % 8 == 7 else 0)
            im.putpixel((x, y), (min(255, v),) * 3 + (255,))
    return im


def dentro(t):
    b = hexa(T[t][4])
    im = Image.new('RGBA', (N, N))
    for y in range(N):
        for x in range(N):
            d = min(1, math.hypot(x - 15.5, y - 15.5) / 19)
            im.putpixel((x, y), mez(mez(b, (255, 255, 255), .55), (18, 10, 26), min(1, d ** 1.5 * 1.1)) + (255,))
    return im


def placa(t):
    """la cerradura, con la A de Axelis"""
    b, o = hexa(T[t][2]), hexa(T[t][3])
    f = ['.oooooooooo.', 'ohhhhhhhhhho', 'ohbbbbbbbbdo', 'ohbbbkkbbbdo', 'ohbbkkkkbbdo', 'ohbbkbbkbbdo', 'ohbkkbbkkbdo', 'ohbkbbbbkbdo', 'ohbkbkkbkbdo', 'ohbbbkkbbbdo', 'ohbbbkkbbbdo',
         'ohbbbkkbbbdo', 'ohbbbbbbbbdo', 'odddddddddoo', '.oooooooooo.', '............']
    pal = {'o': mez(o, (0, 0, 0), .45), 'h': mez(b, (255, 255, 255), .55), 'b': b, 'd': o, 'k': (24, 14, 34)}
    im = Image.new('RGBA', (16, 16), pal['b'] + (255,))
    for y, l in enumerate(f):
        for x, c in enumerate(l):
            im.putpixel((x + 2, y), pal.get(c, pal['b']) + (255,))
    return im


def llave(t):
    b, o = hexa(T[t][2]), hexa(T[t][3])
    g = {'comun': 'E08A4A', 'rara': '4FA3FF', 'epica': 'B05CFF', 'evento': 'FFD257', 'legendaria': '3DF0D0'}[t]
    pal = {'o': mez(o, (0, 0, 0), .55), 'd': o, 'g': b, 'l': mez(b, (255, 255, 255), .65), 'm': hexa(g), 'n': mez(hexa(g), (0, 0, 0), .4), 'w': mez(hexa(g), (255, 255, 255), .75)}
    f = ['................', '....ooooo.......', '...ogllggo......', '..oglooogdo.....', '..oglomwogdo....', '..ogomnmogdo....', '..oggomnogdo....', '...ogdoogddo....', '...oogdddddoo...',
         '.....ooddoglo...', '........ooglgo..', '.........oogldo.', '........ogdoglgo', '........oddogdgo', '.........oo.odo.', '.............o..']
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y, l in enumerate(f):
        for x, c in enumerate(l[:16]):
            if c != '.':
                im.putpixel((x, y), pal[c] + (255,))
    return im


def caja(a, b, tex, tinta=False, solo=None):
    ejes = {'north': (0, 1), 'south': (0, 1), 'east': (2, 1), 'west': (2, 1), 'up': (0, 2), 'down': (0, 2)}
    lim = lambda v: max(0, min(16, round(v, 3)))
    caras = {}
    for n, (i, j) in ejes.items():
        if solo and n not in solo:
            continue
        uv = [lim(a[i]), lim(16 - b[j]) if j == 1 else lim(a[j]), lim(b[i]), lim(16 - a[j]) if j == 1 else lim(b[j])]
        caras[n] = {'uv': uv, 'texture': tex, **({'tintindex': 0} if tinta else {})}
    return {'from': a, 'to': b, 'faces': caras}


def emblema(a, b):
    e = caja(a, b, '#metal')
    e['faces']['north'] = {'uv': [2, 0, 14, 15], 'texture': '#placa'}
    return e


def modelos(t):
    base = [caja([1, 1, 1], [15, 9, 15], '#panel', solo=('north', 'south', 'east', 'west', 'down')),
            {'from': [1, 1, 1], 'to': [15, 8.6, 15], 'faces': {'up': {'uv': [0, 0, 16, 16], 'texture': '#dentro'}}},
            caja([.9, 8.2, .9], [15.1, 8.95, 2], '#metal'), caja([.9, 8.2, 14], [15.1, 8.95, 15.1], '#metal'), caja([.9, 8.2, 2], [2, 8.95, 14], '#metal'), caja([14, 8.2, 2], [15.1, 8.95, 14], '#metal'),
            caja([.7, 3.6, .7], [15.3, 5.4, 15.3], '#acento', True)]
    for x in (.4, 13.1):
        for z in (.4, 13.1):
            base.append(caja([x, 0, z], [x + 2.5, 9, z + 2.5], '#metal'))
    base.append(caja([6.2, 5.6, .35], [9.8, 7.6, 1], '#metal'))
    tapa = [caja([1, 9, 1], [15, 12.4, 15], '#panel'), caja([2, 12.4, 2], [14, 13.6, 14], '#panel'),
            caja([.7, 9, .7], [15.3, 10, 15.3], '#acento', True, ('north', 'south', 'east', 'west', 'up'))]
    for x in (3, 11):
        tapa += [caja([x, 9, .4], [x + 2, 12.8, 15.6], '#metal', solo=('north', 'south', 'east', 'west', 'up')), caja([x, 12.8, 1.6], [x + 2, 14, 14.4], '#metal')]
    tapa.append(emblema([6, 7.2, 0], [10, 12.2, .9]))
    tapa += [caja([6.6, 13.6, 6.6], [9.4, 14.6, 9.4], '#metal'), caja([7.1, 14.6, 7.1], [8.9, 15.8, 8.9], '#acento', True)]
    if t == 'epica':
        tapa += [caja([.9, 12.2, .9], [2.6, 14.2, 2.6], '#metal'), caja([13.4, 12.2, .9], [15.1, 14.2, 2.6], '#metal'), caja([.9, 12.2, 13.4], [2.6, 14.2, 15.1], '#metal'), caja([13.4, 12.2, 13.4], [15.1, 14.2, 15.1], '#metal')]
    if t == 'evento':  # moño
        tapa += [caja([4, 14, 7], [7, 16.2, 9], '#acento', True), caja([9, 14, 7], [12, 16.2, 9], '#acento', True)]
    if t == 'legendaria':  # corona y una joya grande
        for x in (3, 7, 11):
            for z in (3, 11):
                tapa.append(caja([x + .4, 13.6, z + .4], [x + 1.6, 16.4 if x == 7 else 15.4, z + 1.6], '#metal'))
        tapa += [caja([6.4, 14.2, 6.4], [9.6, 17.4, 9.6], '#acento', True), caja([6, 13.6, 6], [10, 14.4, 10], '#metal')]
        for x in (.2, 14.3):
            for z in (.2, 14.3):
                tapa.append(caja([x, 9, z], [x + 1.5, 15, z + 1.5], '#metal'))
    tex = {**{k: f'axelismon:block/caja_{t}_{k}' for k in ('panel', 'metal', 'dentro', 'placa')}, 'acento': 'axelismon:block/caja_acento', 'particle': f'axelismon:block/caja_{t}_panel'}
    guarda({'parent': 'block/block', 'textures': tex, 'elements': base}, 'models', 'block', f'caja_{t}.json')
    guarda({'parent': 'block/block', 'textures': tex, 'elements': tapa}, 'models', 'block', f'caja_{t}_tapa.json')
    guarda({'parent': 'block/block', 'textures': tex, 'elements': base + tapa,
            'display': {'gui': {'rotation': [25, 215, 0], 'scale': [.62, .62, .62]}}}, 'models', 'item', f'caja_{t}.json')
    v = {}
    for z in range(10):
        for d, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
            v[f'facing={d},girada=false,zona={z}'] = {'model': f'axelismon:block/caja_{t}', **({'y': y} if y else {})}
            v[f'facing={d},girada=true,zona={z}'] = {'model': f'axelismon:block/caja_{t}_girada'}
    guarda({'textures': {'particle': f'axelismon:block/caja_{t}_panel'}, 'elements': []}, 'models', 'block', f'caja_{t}_girada.json')
    guarda({'variants': v}, 'blockstates', f'caja_{t}.json')


r = random.Random(4)
acento(r).save(ruta('textures', 'block', 'caja_acento.png'))
lang = json.load(open(ruta('lang', 'en_us.json'), encoding='utf-8'))
for k in [k for k in lang if '.llave' in k or '.caja' in k]:
    del lang[k]
for t, n in (('comun', 'Común'), ('rara', 'Rara'), ('epica', 'Épica'), ('evento', 'de Evento'), ('legendaria', 'Legendaria')):
    panel(t, r).save(ruta('textures', 'block', f'caja_{t}_panel.png'))
    metal(t, r).save(ruta('textures', 'block', f'caja_{t}_metal.png'))
    dentro(t).save(ruta('textures', 'block', f'caja_{t}_dentro.png'))
    placa(t).save(ruta('textures', 'block', f'caja_{t}_placa.png'))
    llave(t).save(ruta('textures', 'item', f'llave_{t}.png'))
    guarda({'parent': 'item/generated', 'textures': {'layer0': f'axelismon:item/llave_{t}'}}, 'models', 'item', f'llave_{t}.json')
    modelos(t)
    lang[f'block.axelismon.caja_{t}'] = f'Caja {n}'
    lang[f'item.axelismon.llave_{t}'] = f'Llave {n}'
    lang[f'item.axelismon.llave_{t}.que'] = f'Abre una Caja {n}'
guarda(lang, 'lang', 'en_us.json')
