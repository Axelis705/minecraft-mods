"""Hace todo lo de los líderes que no es código: skins de los ayudantes, archivos de entrenador para Cobblemon, trofeos y la llave.
Uso: python3 herramientas/lideres.py"""
import json, os, random
from PIL import Image, ImageDraw

AQUI = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(AQUI, '..', 'src', 'main', 'resources')
A = os.path.join(RES, 'assets', 'axelismon')
D = os.path.join(RES, 'data', 'axelismon')
TROFEOS = {'rafa': 'Rafa'}


def ruta(*p):
    f = os.path.join(*p)
    os.makedirs(os.path.dirname(f), exist_ok=True)
    return f


def guarda(o, *p):
    with open(ruta(*p), 'w', encoding='utf-8') as f:
        json.dump(o, f, ensure_ascii=False, indent=1)


# ---------------------------------------------------------------- skins de los ayudantes (dibujadas aquí, píxel por píxel)
def hexa(c):
    return tuple(int(c[i:i + 2], 16) for i in (0, 2, 4))


class Skin:
    def __init__(self, semilla):
        self.im = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
        self.r = random.Random(semilla)

    def p(self, x, y, c, ruido=5):
        if c is None:
            return
        c = hexa(c) if isinstance(c, str) else c
        n = self.r.randint(-ruido, ruido)
        self.im.putpixel((x, y), tuple(max(0, min(255, v + n)) for v in c) + (255,))

    def rect(self, x, y, w, h, c, ruido=5, sombra=0.0):
        c = hexa(c)
        for j in range(h):
            k = 1 - sombra * j / max(1, h - 1)
            for i in range(w):
                self.p(x + i, y + j, tuple(int(v * k) for v in c), ruido)

    def caja(self, x, y, w, h, d, c, sombra=0.12):
        """una caja de skin completa (arriba, abajo y los 4 lados) en un color"""
        self.rect(x + d, y, w, d, c)
        self.rect(x + d + w, y, w, d, c)
        self.rect(x, y + d, 2 * (w + d), h, c, sombra=sombra)

    def dibujo(self, x, y, filas, pal, ruido=3):
        for j, f in enumerate(filas):
            for i, ch in enumerate(f):
                if ch != '.':
                    self.p(x + i, y + j, pal[ch], ruido)


def beto():
    s = Skin(1)
    piel, casco, chal, cinta, jean, bota, cam = 'C98F62', 'F5BE2A', 'F07A22', 'F3EFC2', '3F5E8C', '6B4527', '7F8790'
    s.caja(0, 0, 8, 8, 8, piel, 0.05)
    s.rect(8, 0, 8, 8, '4A3222')
    for x in (0, 16, 24):
        s.rect(x, 8, 8, 4, '4A3222')
    s.rect(8, 8, 8, 1, '4A3222')
    s.dibujo(8, 8, ['........', '........', '........', '.bb..bb.', '.wk..kw.', '...nn...', '.mmmmmm.', '.m.ll.m.'],
             {'b': '3A2616', 'w': 'FFFFFF', 'k': '2A1A10', 'n': 'B5794E', 'm': '3A2616', 'l': '9B5B43'})
    # casco (capa de afuera)
    s.rect(40, 0, 8, 8, casco)
    s.rect(43, 0, 2, 8, 'FFD95E')
    s.rect(32, 8, 32, 3, casco, sombra=0.1)
    s.rect(32, 11, 32, 1, 'C98F14')
    s.rect(43, 8, 2, 3, 'FFD95E')
    # cuerpo: camisa gris y chaleco naranja con cinta reflejante
    s.caja(16, 16, 8, 12, 4, cam)
    s.rect(16, 20, 24, 10, chal, sombra=0.1)
    s.rect(23, 20, 2, 10, cam)
    s.rect(16, 25, 24, 1, cinta)
    s.rect(16, 28, 24, 1, cinta)
    s.rect(21, 20, 1, 8, cinta)
    s.rect(26, 20, 1, 8, cinta)
    s.rect(16, 30, 24, 2, '4B3420')
    s.p(23, 30, 'E8C658'); s.p(24, 30, 'E8C658')
    for x, y in ((40, 16), (32, 48)):
        s.caja(x, y, 4, 12, 4, cam)
        s.rect(x, y + 9, 16, 5, piel)
        s.rect(x, y + 13, 16, 3, 'D8C08A')
        s.rect(x + 8, y, 4, 4, 'D8C08A')
    for x, y in ((0, 16), (16, 48)):
        s.caja(x, y, 4, 12, 4, jean)
        s.rect(x, y + 9, 16, 1, '34507A')
        s.rect(x, y + 12, 16, 4, bota, sombra=0.2)
        s.rect(x + 8, y, 4, 4, '3A2515')
    return s.im


def rocio():
    s = Skin(2)
    piel, pelo, banda, top, short, cuerda = 'E0A878', '6B3B22', 'E0483F', '35A897', 'C9B48A', 'F0C23C'
    s.caja(0, 0, 8, 8, 8, piel, 0.05)
    s.rect(8, 0, 8, 8, pelo)
    s.rect(24, 8, 8, 8, pelo, sombra=0.2)
    s.rect(0, 8, 8, 3, pelo); s.rect(16, 8, 8, 3, pelo)
    s.rect(0, 8, 3, 7, pelo); s.rect(21, 8, 3, 7, pelo)
    s.dibujo(8, 8, ['hhhhhhhh', 'rrrrrrrr', 'hh....hh', 'h......h', '.wg..gw.', '..o..o..', '...ss...', '........'],
             {'h': pelo, 'r': banda, 'w': 'FFFFFF', 'g': '2E7D4F', 'o': 'EDB08A', 's': 'B8604E'})
    s.rect(0, 9, 8, 1, banda); s.rect(16, 9, 16, 1, banda)
    # coleta y flequillo por fuera
    s.rect(58, 8, 4, 8, pelo, sombra=0.25)
    s.dibujo(40, 8, ['pp....pp', '........', 'p......p', 'p......p', 'p.......'], {'p': pelo})
    # blusa verde agua, arnés y cuerda cruzada
    s.caja(16, 16, 8, 12, 4, top)
    s.rect(22, 20, 4, 1, piel)
    s.rect(16, 29, 24, 3, short)
    s.rect(16, 28, 24, 1, '3A3F4A')
    s.p(23, 28, 'D9DEE6'); s.p(24, 28, 'D9DEE6')
    for i in range(8):
        s.p(20 + i, 20 + i, cuerda); s.p(32 + i, 27 - i, cuerda)
        if i < 7:
            s.p(20 + i, 21 + i, 'C99A22')
    for x, y in ((40, 16), (32, 48)):
        s.caja(x, y, 3, 12, 4, piel)
        s.rect(x, y + 4, 14, 2, top)
        s.rect(x + 4, y, 3, 4, top)
        s.rect(x, y + 13, 14, 3, '3A3F4A')
        s.rect(x, y + 12, 14, 1, banda)
        s.rect(x + 7, y, 3, 4, '3A3F4A')
    for x, y in ((0, 16), (16, 48)):
        s.caja(x, y, 4, 12, 4, piel)
        s.rect(x, y + 4, 16, 4, short, sombra=0.1)
        s.rect(x + 4, y, 4, 4, short)
        s.rect(x, y + 12, 16, 1, 'F4F1EA')
        s.rect(x, y + 13, 16, 3, banda, sombra=0.15)
        s.rect(x + 8, y, 4, 4, '2B2F38')
    return s.im


# ---------------------------------------------------------------- trofeos: un pedestal con la figura de la skin, brazo arriba
E = 0.39  # cuánto mide un píxel de la skin en el modelo (16 = un bloque)


def cara(x, y, w, h):
    return [round(v / 4, 4) for v in (x, y, x + w, y + h)]


def parte(cx, y0, w, h, d, u, v, crece=0.0, alreves=False):
    """caja de la skin: cx = centro en x (píxeles, + hacia el este), y0 = altura de los pies"""
    x0, x1 = 8 + (cx - w / 2 - crece) * E, 8 + (cx + w / 2 + crece) * E
    y, y1 = 3 + (y0 - crece) * E, 3 + (y0 + h + crece) * E
    z0, z1 = 8 - (d / 2 + crece) * E, 8 + (d / 2 + crece) * E

    def f(r):
        r = [r[0], r[3], r[2], r[1]] if alreves else r
        return {'uv': r, 'texture': '#skin'}
    arriba, abajo = cara(u + d, v, w, d), cara(u + d + w, v, w, d)
    gira = [arriba[2], arriba[3], arriba[0], arriba[1]]
    return {'from': [round(q, 4) for q in (x0, y, z0)], 'to': [round(q, 4) for q in (x1, y1, z1)], 'faces': {
        'north': f(cara(u + d, v + d, w, h)), 'south': f(cara(u + 2 * d + w, v + d, w, h)),
        'east': f(cara(u, v + d, d, h)), 'west': f(cara(u + d + w, v + d, d, h)),
        'up': {'uv': abajo if alreves else gira, 'texture': '#skin'}, 'down': {'uv': gira if alreves else abajo, 'texture': '#skin'}}}


def liso(a, b, tex):
    caras = {}
    for n in ('north', 'south', 'east', 'west', 'up', 'down'):
        i, j = {'north': (0, 1), 'south': (0, 1), 'east': (2, 1), 'west': (2, 1), 'up': (0, 2), 'down': (0, 2)}[n]
        caras[n] = {'uv': [a[i], 16 - b[j] if j == 1 else a[j], b[i], 16 - a[j] if j == 1 else b[j]], 'texture': tex}
    return {'from': a, 'to': b, 'faces': caras}


def trofeo(n):
    im = Image.open(os.path.join(AQUI, 'lideres', n + '.png')).convert('RGBA')
    fino = all(im.getpixel((x, y))[3] == 0 for x in (54, 55) for y in range(20, 32))
    b = 3 if fino else 4
    im.save(ruta(A, 'textures', 'block', 'trofeo_' + n + '.png'))
    el = [liso([2, 0, 2], [14, 1, 14], '#piedra'), liso([2.5, 1, 2.5], [13.5, 1.5, 13.5], '#oro'),
          liso([3, 1.5, 3], [13, 2.6, 13], '#piedra'), liso([3.4, 2.6, 3.4], [12.6, 3, 12.6], '#oro')]
    placa = {'from': [5, 1.65, 2.9], 'to': [11, 2.45, 3], 'faces': {'north': {'uv': [0, 0, 16, 2], 'texture': '#placa'}}}
    el.append(placa)
    # la derecha del muñeco queda al este (mira al norte)
    for c, dv in ((0, 0), (0.28, 16)):
        el += [parte(2, 0, 4, 12, 4, 0, 16 + dv, c), parte(-2, 0, 4, 12, 4, 0 if dv else 16, 48, c),
               parte(0, 12, 8, 12, 4, 16, 16 + dv, c), parte(-4 - b / 2, 12, b, 12, 4, 48 if dv else 32, 48, c),
               parte(4 + b / 2, 22, b, 12, 4, 40, 16 + dv, c, True)]
    el += [parte(0, 24, 8, 8, 8, 0, 0), parte(0, 24, 8, 8, 8, 32, 0, 0.4)]
    guarda({'parent': 'block/block', 'textures': {'skin': 'axelismon:block/trofeo_' + n, 'piedra': 'axelismon:block/trofeo_piedra', 'oro': 'axelismon:block/trofeo_oro',
                                                  'placa': 'axelismon:block/trofeo_placa', 'particle': 'axelismon:block/trofeo_piedra'},
            'elements': el, 'display': {'gui': {'rotation': [20, 205, 0], 'translation': [0, -0.6, 0], 'scale': [0.86, 0.86, 0.86]},
                                        'fixed': {'rotation': [0, 180, 0], 'translation': [0, 0, 0], 'scale': [0.75, 0.75, 0.75]}}}, A, 'models', 'block', 'trofeo_' + n + '.json')
    guarda({'parent': 'axelismon:block/trofeo_' + n}, A, 'models', 'item', 'trofeo_' + n + '.json')
    guarda({'variants': {'facing=' + d: {'model': 'axelismon:block/trofeo_' + n, **({'y': g} if g else {})} for d, g in (('north', 0), ('east', 90), ('south', 180), ('west', 270))}},
           A, 'blockstates', 'trofeo_' + n + '.json')
    guarda({'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': 'axelismon:trofeo_' + n}]}]}, D, 'loot_table', 'blocks', 'trofeo_' + n + '.json')


def materiales():
    r = random.Random(9)
    for n, c, ru in (('trofeo_piedra', '2C2A35', 5), ('trofeo_oro', 'E9B73C', 9)):
        im = Image.new('RGBA', (16, 16))
        for y in range(16):
            for x in range(16):
                k = r.randint(-ru, ru) + (14 if n.endswith('oro') and (x + y) % 9 == 0 else 0)
                im.putpixel((x, y), tuple(max(0, min(255, v + k)) for v in hexa(c)) + (255,))
        im.save(ruta(A, 'textures', 'block', n + '.png'))
    # placa: una estrella entre dos rayas
    im = Image.new('RGBA', (32, 32), hexa('C9922A') + (255,))
    d = ImageDraw.Draw(im)
    d.rectangle((0, 0, 31, 3), fill=hexa('F6D372') + (255,))
    for x in (*range(4, 12), *range(20, 28)):
        im.putpixel((x, 2), hexa('8A5E16') + (255,))
    for x, y in ((15, 0), (16, 0), (14, 1), (15, 1), (16, 1), (17, 1), (15, 2), (16, 2), (14, 3), (17, 3)):
        im.putpixel((x, y), hexa('8A5E16') + (255,))
    im.save(ruta(A, 'textures', 'block', 'trofeo_placa.png'))


def llave():
    pal = {'o': '5A3510', 'd': 'B9771C', 'g': 'F2B632', 'l': 'FFE58A', 'm': 'B06BF0', 'n': '6E35B5', 'w': 'F3DCFF'}
    f = ['................',
         '....ooooo.......',
         '...ogllggo......',
         '..oglooogdo.....',
         '..oglomwogdo....',
         '..ogomnmogdo....',
         '..oggomnogdo....',
         '...ogdoogddo....',
         '...oogdddddoo...',
         '.....ooddoglo...',
         '........ooglgo..',
         '.........oogldo.',
         '........ogdoglgo',
         '........oddogdgo',
         '.........oo.odo.',
         '.............o..']
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y, l in enumerate(f):
        for x, ch in enumerate(l[:16]):
            if ch != '.':
                im.putpixel((x, y), hexa(pal[ch]) + (255,))
    im.save(ruta(A, 'textures', 'item', 'llave.png'))
    guarda({'parent': 'item/generated', 'textures': {'layer0': 'axelismon:item/llave'}}, A, 'models', 'item', 'llave.json')


# ---------------------------------------------------------------- lo que lee Cobblemon
def entrenadores():
    for e in json.load(open(os.path.join(D, 'entrenadores.json'), encoding='utf-8')):
        guarda({'resourceIdentifier': 'cobblemon:standard', 'names': [e['nombre']], 'hitbox': 'player', 'canDespawn': False, 'isMovable': False, 'isInvulnerable': True,
                'isLeashable': False, 'allowProjectileHits': False, 'hideNameTag': False, 'skill': e['habilidad'], 'autoHealParty': True,
                'battleConfiguration': {'canChallenge': False}, 'party': {'type': 'simple', 'isStatic': False, 'pokemon': e['equipo']},
                'behaviours': [{'type': 'apply_behaviours', 'behaviours': ['cobblemon:core', 'cobblemon:looks_at_players']}]}, D, 'npcs', e['id'] + '.json')
        hecha = os.path.join(AQUI, 'lideres', e['id'] + '.png')
        im = Image.open(hecha).convert('RGBA') if os.path.exists(hecha) else {'beto': beto, 'rocio': rocio}[e['id']]()
        im.save(ruta(A, 'lideres', e['id'] + '.png'))


entrenadores()
materiales()
llave()
for n in TROFEOS:
    trofeo(n)
guarda({'item.axelismon.llave': 'Llave de premios', 'item.axelismon.llave.que': 'Abre las cajas de premios',
        **{'block.axelismon.trofeo_' + n: 'Trofeo de ' + v for n, v in TROFEOS.items()}, 'itemGroup.axelismon': 'Axelismon'}, A, 'lang', 'en_us.json')
