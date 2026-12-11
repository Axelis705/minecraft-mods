#!/usr/bin/env python3
"""Recursos de "Lo que Minecraft olvidó": idiomas, la tumba (modelo y textura), los sonidos y el ícono.

Los sonidos se mezclan con grabaciones libres de Kenney (CC0) que ya están en el repo (divine_pacts/.../sounds/k/).
Uso: python3 olvidado/herramientas/recursos.py
"""
import json
import os
import random
import subprocess

import numpy as np
from PIL import Image, ImageDraw

AQUI = os.path.dirname(os.path.abspath(__file__))
RAIZ = os.path.join(AQUI, '..')
A = os.path.join(RAIZ, 'src', 'main', 'resources', 'assets', 'olvidado')
KENNEY = os.path.join(RAIZ, '..', 'divine_pacts', 'src', 'main', 'resources', 'assets', 'divine_pacts', 'sounds', 'k')
SR = 44100

ENC = {
    'protection': ('Reduces most kinds of damage.', 'Reduce casi cualquier tipo de daño.'),
    'fire_protection': ('Less damage from fire and lava, and you burn for less time.', 'Menos daño del fuego y la lava, y te quemas menos tiempo.'),
    'feather_falling': ('Reduces fall damage.', 'Reduce el daño por caída.'),
    'blast_protection': ('Less damage and knockback from explosions.', 'Menos daño y menos empujón de las explosiones.'),
    'projectile_protection': ('Less damage from arrows and other projectiles.', 'Menos daño de flechas y otros proyectiles.'),
    'respiration': ('Hold your breath longer underwater.', 'Aguantas más la respiración bajo el agua.'),
    'aqua_affinity': ('Mine at normal speed underwater.', 'Picas a velocidad normal bajo el agua.'),
    'thorns': ('Hurts whoever attacks you.', 'Lastima a quien te ataca.'),
    'depth_strider': ('Walk faster underwater.', 'Caminas más rápido bajo el agua.'),
    'frost_walker': ('Freezes the water under your feet as you walk.', 'Congela el agua bajo tus pies al caminar.'),
    'binding_curse': ('Once you put it on, you cannot take it off.', 'Una vez puesta, no te la puedes quitar.'),
    'soul_speed': ('Run faster on soul sand and soul soil.', 'Corres más rápido sobre arena y tierra de almas.'),
    'swift_sneak': ('Move faster while sneaking.', 'Te mueves más rápido agachado.'),
    'sharpness': ('Deals extra damage.', 'Hace más daño.'),
    'smite': ('Extra damage to undead mobs (zombies, skeletons...).', 'Más daño a los no muertos (zombis, esqueletos...).'),
    'bane_of_arthropods': ('Extra damage to spiders, bees and other arthropods.', 'Más daño a arañas, abejas y otros artrópodos.'),
    'knockback': ('Knocks enemies farther back.', 'Empuja más lejos a los enemigos.'),
    'fire_aspect': ('Sets what you hit on fire.', 'Prende fuego a lo que golpeas.'),
    'looting': ('Mobs drop more loot.', 'Las criaturas sueltan más botín.'),
    'sweeping': ('More damage on sweeping attacks.', 'Más daño en el barrido de la espada.'),
    'sweeping_edge': ('More damage on sweeping attacks.', 'Más daño en el barrido de la espada.'),
    'efficiency': ('Mine and chop faster.', 'Picas y cortas más rápido.'),
    'silk_touch': ('Blocks drop themselves (glass, ores, grass...).', 'Los bloques se sueltan tal cual (vidrio, minerales, pasto...).'),
    'unbreaking': ('The item lasts longer before breaking.', 'El objeto dura más antes de romperse.'),
    'fortune': ('Ores and some blocks drop more.', 'Los minerales y algunos bloques sueltan más.'),
    'power': ('Arrows deal more damage.', 'Las flechas hacen más daño.'),
    'punch': ('Arrows knock targets farther back.', 'Las flechas empujan más lejos.'),
    'flame': ('Arrows set targets on fire.', 'Las flechas prenden fuego.'),
    'infinity': ('Shoot without using up arrows (you need just one).', 'Disparas sin gastar flechas (solo necesitas una).'),
    'luck_of_the_sea': ('Better chances of fishing up treasure.', 'Más probabilidad de pescar tesoros.'),
    'lure': ('Fish bite sooner.', 'Los peces pican más rápido.'),
    'loyalty': ('The trident comes back after you throw it.', 'El tridente regresa a ti después de lanzarlo.'),
    'impaling': ('Extra damage to sea creatures.', 'Más daño a las criaturas del mar.'),
    'riptide': ('Throwing it in water or rain launches you with it.', 'Al lanzarlo en agua o lluvia, sales disparado con él.'),
    'channeling': ('During a thunderstorm, calls lightning where it hits.', 'En una tormenta, invoca un rayo donde golpea.'),
    'multishot': ('Shoots three arrows at once.', 'Dispara tres flechas a la vez.'),
    'quick_charge': ('Load your crossbow faster.', 'Cargas la ballesta más rápido.'),
    'piercing': ('Arrows go through several mobs.', 'Las flechas atraviesan a varias criaturas.'),
    'mending': ('The experience you collect repairs the item.', 'La experiencia que recoges repara el objeto.'),
    'vanishing_curse': ('The item disappears when you die.', 'El objeto desaparece cuando mueres.'),
    'density': ('More damage the farther you fall before the hit.', 'Más daño mientras más alto caes antes de golpear.'),
    'breach': ('Ignores part of the target\'s armor.', 'Atraviesa parte de la armadura del enemigo.'),
    'wind_burst': ('Launches you upward after a smash attack.', 'Te lanza hacia arriba después de un golpe en caída.'),
    'lunge': ('Pushes you forward when you attack with the spear.', 'Te impulsa hacia adelante al atacar con la lanza.'),
}

POSES = {'normal': ('Default', 'Normal'), 'firme': ('No pose', 'Firme'), 'solemne': ('Solemn', 'Solemne'), 'atenea': ('Athena', 'Atenea'),
         'blandir': ('Brandish', 'Blandir'), 'honor': ('Honor', 'Honor'), 'entretener': ('Entertain', 'Entretener'),
         'saludo': ('Salute', 'Saludo'), 'estocada': ('Riposte', 'Estocada'), 'zombi': ('Zombie', 'Zombi'),
         'cancan_a': ('Cancan A', 'Cancán A'), 'cancan_b': ('Cancan B', 'Cancán B'), 'heroe': ('Hero', 'Héroe')}


def idiomas():
    en = {
        'block.olvidado.tumba': 'Grave',
        'key.olvidado.zoom': 'Zoom',
        'key.categories.olvidado': 'What Minecraft Forgot',
        'key.category.olvidado.main': 'What Minecraft Forgot',
        'olvidado.tumba.aqui': '☠ Your items are safe in your grave at %s, %s, %s',
        'olvidado.tumba.ajena': 'This is %s\'s grave. Only its owner can open it.',
        'olvidado.tumba.recuperaste': 'You got your items back (%s)',
        'olvidado.mascota.cuidado': 'Careful, that\'s your pet! (%s) Sneak if you really mean to hit it.',
        'olvidado.soporte.pose': 'Pose: %s (%s/%s)',
        'olvidado.encantamientos.shift': 'Hold Shift to see what each enchantment does',
        'subtitles.olvidado.toc': 'Someone knocks on a door',
        'subtitles.olvidado.toc_metal': 'Someone knocks on an iron door',
        'subtitles.olvidado.tumba_abrir': 'A grave opens',
    }
    es = {
        'block.olvidado.tumba': 'Tumba',
        'key.olvidado.zoom': 'Zoom',
        'key.categories.olvidado': 'Lo que Minecraft olvidó',
        'key.category.olvidado.main': 'Lo que Minecraft olvidó',
        'olvidado.tumba.aqui': '☠ Tus cosas quedaron a salvo en tu tumba: %s, %s, %s',
        'olvidado.tumba.ajena': 'Esta es la tumba de %s. Solo su dueño la puede abrir.',
        'olvidado.tumba.recuperaste': 'Recuperaste tus cosas (%s)',
        'olvidado.mascota.cuidado': '¡Cuidado, es tu mascota! (%s) Agáchate si de verdad quieres pegarle.',
        'olvidado.soporte.pose': 'Pose: %s (%s/%s)',
        'olvidado.encantamientos.shift': 'Mantén Shift para ver qué hace cada encantamiento',
        'subtitles.olvidado.toc': 'Tocan la puerta',
        'subtitles.olvidado.toc_metal': 'Tocan una puerta de hierro',
        'subtitles.olvidado.tumba_abrir': 'Se abre una tumba',
    }
    for k, (e, s) in POSES.items():
        en['olvidado.pose.' + k] = e
        es['olvidado.pose.' + k] = s
    for k, (e, s) in ENC.items():
        en[f'enchantment.minecraft.{k}.desc'] = e
        es[f'enchantment.minecraft.{k}.desc'] = s
    os.makedirs(os.path.join(A, 'lang'), exist_ok=True)
    for nombre, d in (('en_us', en), ('es_es', es), ('es_mx', es), ('es_ar', es), ('es_cl', es), ('es_ec', es), ('es_uy', es), ('es_ve', es)):
        with open(os.path.join(A, 'lang', nombre + '.json'), 'w', encoding='utf-8') as f:
            json.dump(d, f, ensure_ascii=False, indent=2)


def tex_lapida():
    random.seed(7)
    im = Image.new('RGBA', (16, 16))
    px = im.load()
    for y in range(16):
        for x in range(16):
            v = 128 + random.randint(-12, 12)
            if x in (0, 15) or y in (0, 15):
                v -= 22
            px[x, y] = (v, v, v + 3, 255)
    # cruz grabada (más oscura con luz arriba-izquierda)
    for y in range(3, 13):
        for x in (7, 8):
            px[x, y] = (78, 78, 82, 255)
    for x in range(4, 12):
        for y in (5, 6):
            px[x, y] = (78, 78, 82, 255)
    for y in range(3, 13):
        px[9, y] = (160, 160, 164, 255)
    for x in range(4, 12):
        if x not in (7, 8):
            px[x, 7] = (160, 160, 164, 255)
    # musgo en la base
    for x in range(16):
        for y in range(13, 16):
            if random.random() < 0.45:
                g = random.randint(80, 110)
                px[x, y] = (60, g, 45, 255)
    os.makedirs(os.path.join(A, 'textures', 'block'), exist_ok=True)
    im.save(os.path.join(A, 'textures', 'block', 'lapida.png'))


def modelo():
    m = {
        "parent": "minecraft:block/block",
        "textures": {"particle": "olvidado:block/lapida", "lapida": "olvidado:block/lapida", "piedra": "minecraft:block/stone",
                     "tierra": "minecraft:block/coarse_dirt", "pasto": "minecraft:block/moss_block"},
        "elements": [
            {"from": [1, 0, 1], "to": [15, 2, 15], "faces": {
                "up": {"uv": [1, 1, 15, 15], "texture": "#pasto"}, "down": {"uv": [1, 1, 15, 15], "texture": "#tierra", "cullface": "down"},
                "north": {"uv": [1, 14, 15, 16], "texture": "#tierra"}, "south": {"uv": [1, 14, 15, 16], "texture": "#tierra"},
                "east": {"uv": [1, 14, 15, 16], "texture": "#tierra"}, "west": {"uv": [1, 14, 15, 16], "texture": "#tierra"}}},
            {"from": [2, 2, 7], "to": [14, 13, 9], "faces": {
                "north": {"uv": [2, 3, 14, 14], "texture": "#lapida"}, "south": {"uv": [2, 3, 14, 14], "texture": "#lapida"},
                "east": {"uv": [7, 3, 9, 14], "texture": "#piedra"}, "west": {"uv": [7, 3, 9, 14], "texture": "#piedra"},
                "up": {"uv": [2, 7, 14, 9], "texture": "#piedra"}}},
            {"from": [4, 13, 7], "to": [12, 15, 9], "faces": {
                "north": {"uv": [4, 1, 12, 3], "texture": "#lapida"}, "south": {"uv": [4, 1, 12, 3], "texture": "#lapida"},
                "east": {"uv": [7, 1, 9, 3], "texture": "#piedra"}, "west": {"uv": [7, 1, 9, 3], "texture": "#piedra"},
                "up": {"uv": [4, 7, 12, 9], "texture": "#piedra"}}},
            {"from": [3, 2, 9], "to": [6, 4, 12], "faces": {
                "north": {"texture": "#piedra"}, "south": {"texture": "#piedra"}, "east": {"texture": "#piedra"},
                "west": {"texture": "#piedra"}, "up": {"texture": "#piedra"}}},
        ]
    }
    os.makedirs(os.path.join(A, 'models', 'block'), exist_ok=True)
    with open(os.path.join(A, 'models', 'block', 'tumba.json'), 'w') as f:
        json.dump(m, f, indent=2)
    bs = {"variants": {f"facing={d}": ({"model": "olvidado:block/tumba", "y": r} if r else {"model": "olvidado:block/tumba"})
                       for d, r in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}}
    os.makedirs(os.path.join(A, 'blockstates'), exist_ok=True)
    with open(os.path.join(A, 'blockstates', 'tumba.json'), 'w') as f:
        json.dump(bs, f, indent=2)


def k(nombre):
    crudo = subprocess.run(['ffmpeg', '-loglevel', 'error', '-i', os.path.join(KENNEY, nombre + '.ogg'), '-f', 'f32le', '-ac', '1',
                            '-ar', str(SR), '-'], check=True, capture_output=True).stdout
    return np.frombuffer(crudo, dtype='<f4').astype(float)


def tono(x, f):
    n = int(len(x) / f)
    return np.interp(np.arange(n) * f, np.arange(len(x)), x)


def mezcla(partes, largo):
    out = np.zeros(int(largo * SR))
    for s, t, v in partes:
        i = int(t * SR)
        n = min(len(s), len(out) - i)
        if n > 0:
            out[i:i + n] += s[:n] * v
    m = np.max(np.abs(out))
    return out / m * 0.9 if m > 0 else out


def guardar(x, nombre):
    os.makedirs(os.path.join(A, 'sounds'), exist_ok=True)
    pcm = (np.clip(x, -1, 1) * 32767).astype('<i2').tobytes()
    subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', '-f', 's16le', '-ar', str(SR), '-ac', '1', '-i', '-', '-c:a', 'libvorbis',
                    '-q:a', '4', os.path.join(A, 'sounds', nombre + '.ogg')], input=pcm, check=True)


def sonidos():
    golpe = tono(k('impact_wood_heavy_1'), 1.7)[:int(0.25 * SR)]
    golpe2 = tono(k('impact_wood_heavy_3'), 1.8)[:int(0.25 * SR)]
    guardar(mezcla([(golpe, 0.0, 1.0), (golpe2, 0.21, 0.9)], 0.55), 'toc')
    metal = tono(k('impact_metal_medium_1'), 1.25)[:int(0.35 * SR)]
    metal2 = tono(k('impact_metal_medium_2'), 1.3)[:int(0.35 * SR)]
    guardar(mezcla([(metal, 0.0, 1.0), (metal2, 0.22, 0.85)], 0.7), 'toc_metal')
    piedra = tono(k('impact_soft_heavy_2'), 0.7)
    aire = tono(k('maximize_4'), 0.8)
    tela = k('cloth_2')
    guardar(mezcla([(piedra, 0.0, 1.0), (tela, 0.05, 0.6), (aire, 0.12, 0.5)], 1.4), 'tumba_abrir')
    sj = {n: {"subtitle": "subtitles.olvidado." + n, "sounds": [{"name": "olvidado:" + n}]} for n in ('toc', 'toc_metal', 'tumba_abrir')}
    with open(os.path.join(A, 'sounds.json'), 'w') as f:
        json.dump(sj, f, indent=2)


def icono():
    """32×32 a mano y agrandado: una puerta doble de madera abierta en un muro de piedra, con brillitos."""
    im = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    for y in range(32):
        c = (int(110 + y * 2.2), int(170 + y * 1.6), 235)
        d.line([(0, y), (31, y)], fill=c + (255,))
    d.rectangle([0, 26, 31, 31], fill=(94, 157, 52, 255))
    d.rectangle([0, 28, 31, 31], fill=(121, 85, 58, 255))
    d.rectangle([4, 6, 27, 26], fill=(122, 122, 122, 255))
    for y in range(6, 26, 3):
        off = 0 if (y // 3) % 2 else 2
        for x in range(4 + off, 28, 5):
            d.line([(x, y), (x, y + 2)], fill=(96, 96, 96, 255))
        d.line([(4, y), (27, y)], fill=(100, 100, 100, 255))
    d.rectangle([9, 10, 22, 26], fill=(40, 30, 20, 255))
    # hojas abiertas (en perspectiva)
    d.polygon([(9, 10), (5, 12), (5, 27), (9, 26)], fill=(168, 125, 70, 255))
    d.polygon([(22, 10), (26, 12), (26, 27), (22, 26)], fill=(168, 125, 70, 255))
    d.line([(7, 13), (7, 25)], fill=(130, 92, 50, 255))
    d.line([(24, 13), (24, 25)], fill=(130, 92, 50, 255))
    d.point([(8, 19), (23, 19)], fill=(230, 200, 80, 255))
    # luz que sale de adentro
    d.rectangle([10, 11, 21, 26], fill=(255, 236, 160, 255))
    d.rectangle([12, 13, 19, 26], fill=(255, 248, 210, 255))
    for x, y in ((3, 3), (28, 4), (15, 3), (29, 15), (2, 17)):
        d.point([(x, y)], fill=(255, 255, 255, 255))
        d.point([(x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)], fill=(255, 230, 120, 255))
    im = im.resize((128, 128), Image.NEAREST)
    im.save(os.path.join(RAIZ, 'src', 'main', 'resources', 'icon.png'))


if __name__ == '__main__':
    idiomas()
    tex_lapida()
    modelo()
    sonidos()
    icono()
    print('listo')
