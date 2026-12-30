"""Dibuja las letras grandes "AXELIS STUDIO" del menú (pixel art propio, 256x64)."""
import sys
from PIL import Image
L = {
 'A': ["01110","10001","10001","11111","10001","10001","10001"],
 'X': ["10001","10001","01010","00100","01010","10001","10001"],
 'E': ["11111","10000","10000","11110","10000","10000","11111"],
 'L': ["10000","10000","10000","10000","10000","10000","11111"],
 'I': ["111","010","010","010","010","010","111"],
 'S': ["01111","10000","10000","01110","00001","00001","11110"],
 'T': ["11111","00100","00100","00100","00100","00100","00100"],
 'U': ["10001","10001","10001","10001","10001","10001","01110"],
 'D': ["11110","10001","10001","10001","10001","10001","11110"],
 'O': ["01110","10001","10001","10001","10001","10001","01110"],
}
def palabra(txt, b):
    ancho = sum(len(L[c][0]) * b + b for c in txt) - b
    return ancho, 7 * b
im = Image.new('RGBA', (256, 64), (0, 0, 0, 0))
def pinta(txt, b, y0, arriba, abajo, prof):
    w, h = palabra(txt, b)
    x0 = (256 - w) // 2
    celdas = []
    x = x0
    for c in txt:
        for j, fila in enumerate(L[c]):
            for i, ch in enumerate(fila):
                if ch == '1':
                    celdas.append((x + i * b, y0 + j * b))
        x += len(L[c][0]) * b + b
    # fondo morado oscuro (contorno y profundidad hacia abajo-derecha)
    for d in range(prof, 0, -1):
        for (cx, cy) in celdas:
            for yy in range(cy - 1 + d, cy + b + 1 + d):
                for xx in range(cx - 1 + d // 2, cx + b + 1 + d // 2):
                    if 0 <= xx < 256 and 0 <= yy < 64:
                        im.putpixel((xx, yy), (40, 16, 70, 255) if d > 1 else (70, 30, 110, 255))
    for (cx, cy) in celdas:
        for yy in range(cy - 1, cy + b + 1):
            for xx in range(cx - 1, cx + b + 1):
                if 0 <= xx < 256 and 0 <= yy < 64 and im.getpixel((xx, yy))[3] == 0:
                    im.putpixel((xx, yy), (40, 16, 70, 255))
    # cara: degradado de arriba (claro) a abajo (dorado)
    for (cx, cy) in celdas:
        for yy in range(cy, cy + b):
            t = (yy - y0) / max(1, h - 1)
            col = tuple(int(arriba[k] + (abajo[k] - arriba[k]) * t) for k in range(3)) + (255,)
            for xx in range(cx, cx + b):
                im.putpixel((xx, yy), col)
        # brillo en la orilla de arriba de cada bloque
        for xx in range(cx, cx + b):
            r, g, bb, a = im.getpixel((xx, cy))
            im.putpixel((xx, cy), (min(255, r + 25), min(255, g + 25), min(255, bb + 25), 255))
pinta("AXELIS", 5, 2, (255, 248, 220), (242, 186, 48), 3)
pinta("STUDIO", 3, 42, (235, 225, 255), (176, 140, 235), 2)
im.save(sys.argv[1])
print('ok')
