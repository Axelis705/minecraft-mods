#!/usr/bin/env python3
"""El audio de las tomas grabadas cuadro por cuadro (la grabadora del Core/Navidad).

Mientras se graba una toma, el juego apunta cada sonido en `sonidos.txt` (en qué cuadro sonó, qué archivo, volumen, tono, dónde
estaba y dónde estaba la cámara). Aquí se arma el audio de cada toma con esos mismos archivos .ogg del juego y del mod, igual que los
toca Minecraft: volumen que baja con la distancia (en línea recta hasta 16 bloques por volumen), tono (más rápido o más lento),
izquierda/derecha según hacia dónde mira la cámara y los sonidos de interfaz sin distancia.

Uso: python3 tools/grabar_audio.py <carpeta de tomas> <raíz de recursos>... [--indice <assets/indexes/N.json>]
Escribe <toma>/audio.wav (48 kHz, estéreo) del largo exacto de la toma (cuadros / fps)."""
import glob
import json
import math
import os
import subprocess
import sys

import numpy as np

SR = 48000


def buscar_indice():
    for p in glob.glob(os.path.expanduser('~/.gradle/caches/**/assets/indexes/*.json'), recursive=True):
        try:
            j = json.load(open(p))
            if 'minecraft/sounds.json' in j.get('objects', {}):
                return p
        except Exception:
            pass
    return None


class Archivos:
    def __init__(self, raices, indice):
        self.raices = raices
        self.obj = {}
        self.dir_obj = None
        if indice:
            self.obj = json.load(open(indice))['objects']
            self.dir_obj = os.path.join(os.path.dirname(os.path.dirname(indice)), 'objects')
        self.cache = {}

    def ruta(self, rl):
        ns, path = rl.split(':', 1) if ':' in rl else ('minecraft', rl)
        for r in self.raices:
            p = os.path.join(r, 'assets', ns, path)
            if os.path.isfile(p):
                return p
        k = f'{ns}/{path}'
        if k in self.obj and self.dir_obj:
            h = self.obj[k]['hash']
            p = os.path.join(self.dir_obj, h[:2], h)
            if os.path.isfile(p):
                return p
        return None

    def audio(self, rl):
        if rl in self.cache:
            return self.cache[rl]
        p = self.ruta(rl)
        a = None
        if p:
            try:
                raw = subprocess.run(['ffmpeg', '-v', 'error', '-i', p, '-f', 'f32le', '-ac', '2', '-ar', str(SR), '-'],
                                     capture_output=True, check=True).stdout
                a = np.frombuffer(raw, dtype=np.float32).reshape(-1, 2).copy()
            except Exception as e:
                print('  no se pudo leer', rl, e)
        self.cache[rl] = a
        return a


def tono(a, p):
    if abs(p - 1) < 1e-3:
        return a
    n = max(1, int(len(a) / p))
    x = np.linspace(0, len(a) - 1, n)
    i = np.arange(len(a))
    return np.stack([np.interp(x, i, a[:, 0]), np.interp(x, i, a[:, 1])], axis=1).astype(np.float32)


def mezclar(toma, arch):
    info = dict(l.strip().split('=', 1) for l in open(os.path.join(toma, 'toma.txt')) if '=' in l)
    cuadros, fps = int(info['cuadros']), int(info.get('fps', 30))
    largo = int(round(cuadros / fps * SR))
    mix = np.zeros((largo, 2), dtype=np.float32)
    lista = os.path.join(toma, 'sonidos.txt')
    n = faltan = 0
    for linea in (open(lista, encoding='utf-8').read().splitlines() if os.path.exists(lista) else []):
        c = linea.split('\t')
        if len(c) < 14:
            continue
        cuadro, rl = int(c[0]), c[1]
        vol, pit = float(c[2]), float(c[3])
        x, y, z = float(c[4]), float(c[5]), float(c[6])
        relativo, aten = c[7] == 'true', c[8]
        cx, cy, cz, yaw, maxd = float(c[9]), float(c[10]), float(c[11]), float(c[12]), float(c[13])
        a = arch.audio(rl)
        if a is None:
            faltan += 1
            continue
        g = min(max(vol, 0), 1)
        pan = 0.0
        if not relativo and aten != 'NONE':
            dx, dy, dz = x - cx, y - cy, z - cz
            d = math.sqrt(dx * dx + dy * dy + dz * dz)
            g *= max(0.0, 1 - d / max(1.0, maxd))
            if d > 0.5:
                r = math.radians(yaw)
                # a la derecha de donde mira la cámara (en Minecraft, yaw 0 = sur, +z)
                der = (-math.cos(r), -math.sin(r))
                pan = max(-1, min(1, (dx * der[0] + dz * der[1]) / math.hypot(dx, dz) if math.hypot(dx, dz) > 0 else 0)) * 0.65
        if g <= 0.002:
            continue
        s = tono(a, min(2, max(0.5, pit)))
        ang = (pan + 1) * math.pi / 4
        s = s * np.array([math.cos(ang) * math.sqrt(2), math.sin(ang) * math.sqrt(2)], dtype=np.float32) * g
        i0 = int(round(cuadro / fps * SR))
        if i0 >= largo:
            continue
        m = min(len(s), largo - i0)
        mix[i0:i0 + m] += s[:m]
        n += 1
    pico = float(np.abs(mix).max()) if len(mix) else 0
    if pico > 0.95:
        mix *= 0.95 / pico
    pcm = (np.clip(mix, -1, 1) * 32767).astype('<i2')
    import wave
    with wave.open(os.path.join(toma, 'audio.wav'), 'wb') as w:
        w.setnchannels(2)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(pcm.tobytes())
    print(f'{os.path.basename(toma)}: {cuadros} cuadros, {n} sonidos (sin archivo: {faltan}), pico {pico:.2f}')


def main():
    args = sys.argv[1:]
    indice = None
    if '--indice' in args:
        k = args.index('--indice')
        indice = args[k + 1]
        del args[k:k + 2]
    tomas, raices = args[0], args[1:]
    indice = indice or buscar_indice()
    print('índice de sonidos de Minecraft:', indice)
    arch = Archivos(raices, indice)
    for t in sorted(glob.glob(os.path.join(tomas, '*/'))):
        if os.path.exists(os.path.join(t, 'toma.txt')):
            mezclar(t.rstrip('/'), arch)


if __name__ == '__main__':
    main()
