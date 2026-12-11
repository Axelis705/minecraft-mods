#!/usr/bin/env python3
"""Sonidos del Espantapájaros Maldito (jefe de la oleada 10) y del ventarrón del Rey Cuervo.

Axelis prefiere grabaciones de verdad antes que sonidos fabricados, así que aquí NO se sintetiza nada:
  - se mezclan grabaciones libres de Kenney (CC0, dominio público; las mismas que usa Divine Pacts en
    divine_pacts/.../sounds/k/), cambiando su tono y poniéndolas una sobre otra, y
  - se usan sonidos del propio Minecraft por referencia ("type": "event"), con otro tono.

Escribe harvest_crops/sounds/espantajo/*.ogg y las entradas espantajo.* y rey.ventarron de sounds.json (deja las demás).
Uso: python3 harvest_crops/herramientas/sonidos_jefes.py"""
import json
import os
import subprocess
import tempfile
import wave

import numpy as np

AQUI = os.path.dirname(os.path.abspath(__file__))
A = os.path.join(AQUI, '..', 'src', 'main', 'resources', 'assets', 'harvest_crops')
KENNEY = os.path.join(AQUI, '..', '..', 'divine_pacts', 'src', 'main', 'resources', 'assets', 'divine_pacts', 'sounds', 'k')
SR = 44100
RNG = np.random.default_rng(10)


def k(nombre):
    """Una grabación de Kenney como arreglo de numpy (mono, 44.1 kHz)."""
    crudo = subprocess.run(['ffmpeg', '-loglevel', 'error', '-i', os.path.join(KENNEY, nombre + '.ogg'), '-f', 'f32le', '-ac', '1',
                            '-ar', str(SR), '-'], check=True, capture_output=True).stdout
    return np.frombuffer(crudo, dtype='<f4').astype(float)


def tono(x, f):
    """Como una cinta: f < 1 lo hace más grave y más largo."""
    n = int(len(x) / f)
    return np.interp(np.arange(n) * f, np.arange(len(x)), x)


def mezcla(partes, largo=None):
    """partes = [(sonido, segundo_en_que_empieza, volumen), ...]"""
    fin = max(int(t * SR) + len(x) for x, t, _ in partes)
    out = np.zeros(max(fin, int((largo or 0) * SR)))
    for x, t, v in partes:
        i = int(t * SR)
        out[i:i + len(x)] += x * v
    return out


def guardar(x, nombre, pico=0.89, maximo=None):
    x = x - np.mean(x)
    m = np.max(np.abs(x)) + 1e-9
    x = x / m * pico
    # sin el silencio del final (lo que queda por debajo de -46 dB) y nunca más largo que 'maximo' segundos
    fuerte = np.nonzero(np.abs(x) > 0.005)[0]
    x = x[:(fuerte[-1] + int(0.05 * SR)) if len(fuerte) else len(x)]
    if maximo:
        x = x[:int(maximo * SR)]
    cola = min(len(x), int(0.12 * SR))
    x[-cola:] *= np.linspace(1, 0, cola) ** 2
    ruta = os.path.join(A, 'sounds', 'espantajo', nombre + '.ogg')
    os.makedirs(os.path.dirname(ruta), exist_ok=True)
    tmp = os.path.join(tempfile.gettempdir(), 'espantajo_son.wav')
    with wave.open(tmp, 'wb') as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes((np.clip(x, -1, 1) * 32767).astype('<i2').tobytes())
    subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', tmp, '-c:a', 'libvorbis', '-q:a', '4', ruta], check=True)
    return 'harvest_crops:espantajo/' + nombre


# ============================================================================== los sonidos
def brinco(i):
    """Al despegar: cruje el palo y se sacude la paja."""
    return mezcla([(tono(k(f'impact_wood_heavy_{i}'), 0.62), 0, 0.55), (tono(k(f'cloth_{i}'), 0.8), 0.02, 0.9)])


def aterriza(i):
    """Al caer: golpe sordo contra la tierra, el palo y la paja."""
    return mezcla([(tono(k(f'impact_soft_heavy_{i}'), 0.7), 0, 1.0), (tono(k(f'impact_wood_heavy_{i + 2}'), 0.55), 0.01, 0.5),
                   (tono(k(f'cloth_{i + 1}'), 0.7), 0.03, 0.55), (tono(k(f'explosion_crunch_{i}'), 0.8), 0.0, 0.25)])


def guadana(i):
    """La guadaña: se desliza el filo y corta el aire, pesado."""
    return mezcla([(tono(k(f'draw_knife_{i}'), 0.72), 0, 0.8), (tono(k(f'knife_slice_{i}'), 0.8), 0.06, 1.0),
                   (tono(k(f'cloth_{i}'), 0.5), 0.03, 0.6)])


def lanzar(i):
    """Lanza una calabaza: el brazo de paja corta el aire."""
    return mezcla([(tono(k(f'cloth_{i}'), 0.55), 0, 0.9), (tono(k(f'draw_knife_{i}'), 0.45), 0.04, 0.35)])


def calabaza(i):
    """La calabaza revienta al caer."""
    return mezcla([(tono(k(f'impact_soft_heavy_{i + 1}'), 0.9), 0, 1.0), (tono(k('slime_0'), 0.75 + 0.1 * i), 0.01, 0.8),
                   (tono(k(f'explosion_crunch_{i + 1}'), 1.05), 0.0, 0.45)])


def raices(i):
    """Las raíces rompen la tierra."""
    return mezcla([(tono(k(f'explosion_crunch_{i + 2}'), 0.6), 0, 1.0), (tono(k(f'impact_wood_heavy_{i}'), 0.5), 0.02, 0.7),
                   (tono(k('chop_0'), 0.55), 0.09, 0.6), (tono(k(f'impact_mining_{i}'), 0.6), 0.05, 0.35)])


def hundirse():
    return mezcla([(tono(k('explosion_crunch_3'), 0.5), 0, 1.0), (tono(k('low_frequency_explosion_0'), 0.8), 0.0, 0.45),
                   (tono(k('cloth_0'), 0.5), 0.15, 0.7), (tono(k('explosion_crunch_4'), 0.55), 0.45, 0.6)])


def emerger():
    """3 s: retumba, la tierra se agrieta varias veces, cruje la madera y al final un golpe (ya está arriba)."""
    p = [(tono(k('low_frequency_explosion_1'), 0.6), 0, 0.55)]
    for j, t in enumerate((0.15, 0.55, 0.95, 1.3)):
        p.append((tono(k(f'explosion_crunch_{j}'), 0.52 + 0.04 * j), t, 0.75 + 0.05 * j))
    p.append((tono(k('impact_wood_heavy_3'), 0.5), 0.8, 0.5))
    p.append((tono(k('impact_wood_heavy_4'), 0.48), 1.2, 0.55))
    p.append((tono(k('cloth_2'), 0.6), 1.0, 0.6))
    p.append((tono(k('impact_soft_heavy_4'), 0.62), 1.6, 1.0))
    return mezcla(p)


def absorber():
    """Chupa la vida de los cultivos: un zumbido que va y viene y burbujeos."""
    p = []
    for j, t in enumerate((0.0, 0.7, 1.4, 2.1)):
        p.append((tono(k(f'force_field_{j}'), 0.42), t, 0.6))
    for j, t in enumerate((0.4, 1.2, 2.0, 2.8)):
        p.append((tono(k('slime_0'), 0.55 + 0.05 * j), t, 0.55))
    return mezcla(p)


def aturdido():
    """¡Bonk! se le cae la calabaza de lado."""
    return mezcla([(tono(k('impact_plate_heavy_0'), 0.7), 0, 0.9), (tono(k('bong_0'), 0.85), 0.01, 0.6),
                   (tono(k('impact_wood_heavy_2'), 0.6), 0.0, 0.6)])


def muere():
    """Se desarma: cruje, se parte el palo, cae la paja y por último la calabaza."""
    return mezcla([(tono(k('impact_wood_heavy_0'), 0.5), 0, 0.9), (tono(k('chop_0'), 0.6), 0.12, 0.8),
                   (tono(k('cloth_3'), 0.55), 0.25, 0.7), (tono(k('cloth_1'), 0.6), 0.5, 0.6),
                   (tono(k('impact_soft_heavy_2'), 0.6), 0.95, 1.0), (tono(k('explosion_crunch_1'), 0.7), 1.0, 0.5)])


def paja(i):
    """El señuelo escupe paja: un soplido."""
    return mezcla([(tono(k(f'cloth_{i + 2}'), 1.15), 0, 0.9), (tono(k('slime_0'), 1.25 - 0.1 * i), 0.02, 0.45)])


def ev(nombre, pitch=1.0, volume=1.0):
    """Sonido del propio Minecraft (por referencia)."""
    return {'name': nombre, 'type': 'event', 'pitch': pitch, 'volume': volume}


def main():
    E = {}
    E['espantajo.brinco'] = [guardar(brinco(i), f'brinco_{i + 1}') for i in range(2)]
    E['espantajo.aterriza'] = [guardar(aterriza(i), f'aterriza_{i + 1}') for i in range(2)]
    E['espantajo.guadana'] = [guardar(guadana(i), f'guadana_{i + 1}') for i in range(2)]
    E['espantajo.lanzar'] = [guardar(lanzar(i), f'lanzar_{i + 1}') for i in range(2)]
    E['espantajo.calabaza'] = [guardar(calabaza(i), f'calabaza_{i + 1}') for i in range(2)]
    E['espantajo.raices'] = [guardar(raices(i), f'raices_{i + 1}') for i in range(2)]
    E['espantajo.hundirse'] = [guardar(hundirse(), 'hundirse', maximo=2.0)]
    E['espantajo.emerger'] = [guardar(emerger(), 'emerger', maximo=3.0)]
    E['espantajo.absorber'] = [guardar(absorber(), 'absorber', maximo=4.4)]
    E['espantajo.aturdido'] = [guardar(aturdido(), 'aturdido')]
    E['espantajo.muere'] = [guardar(muere(), 'muere')]
    E['espantajo.paja'] = [guardar(paja(i), f'paja_{i + 1}') for i in range(2)]
    # la risa: la carcajada de la bruja del juego, mucho más grave (suena a otra cosa)
    E['espantajo.risa'] = [ev('minecraft:entity.witch.celebrate', 0.58, 1.0), ev('minecraft:entity.witch.celebrate', 0.52, 1.0)]
    # el ventarrón del Rey Cuervo: un aletazo enorme
    E['rey.ventarron'] = [ev('minecraft:entity.ender_dragon.flap', 0.75, 1.0), ev('minecraft:entity.ender_dragon.flap', 0.68, 1.0)]

    p = os.path.join(A, 'sounds.json')
    d = json.load(open(p, encoding='utf-8'))
    for clave, sonidos in E.items():
        d[clave] = {'sounds': sonidos, 'subtitle': 'harvest_crops.subtitle.' + clave.replace('.', '_')}
    with open(p, 'w', encoding='utf-8') as fh:
        json.dump(d, fh, indent=1, ensure_ascii=False)
    print('sonidos de los jefes listos:', len(E))


if __name__ == '__main__':
    main()
