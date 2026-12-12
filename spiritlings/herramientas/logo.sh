#!/bin/bash
# El logo del mod (512x512), armado con los modelos de verdad: los seis bebés alrededor de Brasa joven.
#   bash spiritlings/herramientas/logo.sh        (necesita /home/claude/visor.sh, el visor compilado, y la letra Poppins)
set -e
AQUI="$(cd "$(dirname "$0")" && pwd)"
R="$AQUI/../src/main/resources/assets/spiritlings"
T=$(mktemp -d /tmp/sp_logo.XXXX)
sacar() {  # sacar <modelo> <escala> <giro>
  n=spiritling_$1
  cp "$R/animations/spiritling.animation.json" "$R/animations/$n.animation.json"
  R="$R" W=640 H=640 ESC=$2 CLAVE=1 /home/claude/visor.sh $n "$R/textures/entity/$n.png" "$T/$1.png" "idle@0.4@$3" >/dev/null 2>&1 || true
  rm "$R/animations/$n.animation.json"
}
for e in fuego agua tierra aire luz sombra; do sacar ${e}_0 560 24; done
sacar fuego_1 420 24
python3 - "$T" "$AQUI/../src/main/resources/spiritlings_logo.png" <<'P'
import math
import random
import sys
from PIL import Image, ImageDraw, ImageFilter, ImageFont
T, salida = sys.argv[1:3]


def recorte(nombre):
    im = Image.open(f"{T}/{nombre}.png").convert("RGBA")
    px = im.load()
    for y in range(im.height):
        for x in range(im.width):
            r, g, b, a = px[x, y]
            if (r > 200 and g < 70 and b > 200) or y >= im.height - 40:
                px[x, y] = (0, 0, 0, 0)
    return im.crop(im.getbbox())


S = 2  # se arma al doble y se achica: orillas limpias
W = 512 * S
fondo = Image.new("RGB", (W, W))
d = ImageDraw.Draw(fondo)
for y in range(W):
    t = y / W
    d.line([(0, y), (W, y)], fill=(int(18 + 22 * t), int(16 + 14 * t), int(44 + 50 * t)))
rnd = random.Random(7)
for _ in range(130):
    x, y = rnd.randrange(W), rnd.randrange(W)
    b = rnd.choice((120, 160, 200, 255))
    r = rnd.choice((1, 1, 1, 2))
    d.ellipse([x - r, y - r, x + r, y + r], fill=(b, b, min(255, b + 20)))
# un resplandor cálido detrás del grupo
luz = Image.new("RGB", (W, W), (0, 0, 0))
ImageDraw.Draw(luz).ellipse([W * 0.2, W * 0.12, W * 0.8, W * 0.72], fill=(120, 80, 60))
luz = luz.filter(ImageFilter.GaussianBlur(70 * S))
fondo = Image.blend(fondo, Image.composite(luz, fondo, Image.new("L", (W, W), 255)), 0.0)
fondo = Image.fromarray(__import__("numpy").clip(__import__("numpy").asarray(fondo).astype("int16") + __import__("numpy").asarray(luz).astype("int16") // 2, 0, 255).astype("uint8"))
lienzo = fondo.convert("RGBA")


def poner(nombre, cx, cy, ancho):
    im = recorte(nombre)
    k = ancho * S / im.width
    im = im.resize((int(im.width * k), int(im.height * k)), Image.LANCZOS)
    # sombra suave para separarlo del fondo
    som = Image.new("RGBA", lienzo.size, (0, 0, 0, 0))
    som.paste((0, 0, 0, 120), (int(cx * S - im.width / 2) + 4 * S, int(cy * S - im.height / 2) + 5 * S), im.split()[3])
    lienzo.alpha_composite(som.filter(ImageFilter.GaussianBlur(4 * S)))
    lienzo.alpha_composite(im, (int(cx * S - im.width / 2), int(cy * S - im.height / 2)))


poner("sombra_0", 104, 150, 132)
poner("agua_0", 408, 150, 132)
poner("fuego_0", 256, 78, 128)
poner("luz_0", 96, 296, 128)
poner("tierra_0", 416, 296, 128)
poner("aire_0", 256, 352, 124)
poner("fuego_1", 256, 216, 196)
d = ImageDraw.Draw(lienzo)
f1 = ImageFont.truetype("/usr/share/fonts/truetype/google-fonts/Poppins-Bold.ttf", 60 * S)
f2 = ImageFont.truetype("/usr/share/fonts/truetype/google-fonts/Poppins-Bold.ttf", 21 * S)
d.text((W / 2, 446 * S), "SPIRITLINGS", font=f1, fill=(255, 232, 150), anchor="mm", stroke_width=5 * S, stroke_fill=(30, 22, 60))
d.text((W / 2, 488 * S), "grow your elemental companion", font=f2, fill=(190, 180, 255), anchor="mm", stroke_width=2 * S, stroke_fill=(30, 22, 60))
lienzo.convert("RGB").resize((512, 512), Image.LANCZOS).save(salida)
print("logo listo")
P
