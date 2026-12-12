#!/bin/bash
# Los retratos de la ventana y del HUD (96x96, fondo transparente), sacados del modelo de verdad con el visor del Core.
#   bash spiritlings/herramientas/retratos.sh        (necesita /home/claude/visor.sh, el visor compilado)
set -e
AQUI="$(cd "$(dirname "$0")" && pwd)"
R="$AQUI/../src/main/resources/assets/spiritlings"
mkdir -p "$R/textures/gui/retrato" /tmp/sp_retratos
for e in fuego agua tierra aire luz sombra; do
  for f in 0 1 2; do
    n=spiritling_${e}_$f
    cp "$R/animations/spiritling.animation.json" "$R/animations/$n.animation.json"
    esc=$([ $f = 0 ] && echo 330 || ([ $f = 1 ] && echo 235 || echo 135))
    R="$R" W=384 H=384 ESC=$esc CLAVE=1 /home/claude/visor.sh $n "$R/textures/entity/$n.png" /tmp/sp_retratos/$n.png "idle@0.4@28" >/dev/null 2>&1 || true
    rm "$R/animations/$n.animation.json"
    python3 - "$e" "$f" "$R" <<'P'
import sys
from PIL import Image
e, f, R = sys.argv[1:4]
im = Image.open(f"/tmp/sp_retratos/spiritling_{e}_{f}.png").convert("RGBA")
px = im.load()
for y in range(im.height):
    for x in range(im.width):
        r, g, b, a = px[x, y]
        if r > 200 and g < 70 and b > 200:
            px[x, y] = (0, 0, 0, 0)
# abajo el visor escribe qué animación es: fuera
for y in range(im.height - 40, im.height):
    for x in range(im.width):
        px[x, y] = (0, 0, 0, 0)
caja = im.getbbox()
im = im.crop(caja)
lado = max(im.size) + 16
lienzo = Image.new("RGBA", (lado, lado), (0, 0, 0, 0))
lienzo.paste(im, ((lado - im.width) // 2, (lado - im.height) // 2), im)
lienzo.resize((96, 96), Image.NEAREST if lado < 96 else Image.LANCZOS).save(f"{R}/textures/gui/retrato/{e}_{f}.png")
P
  done
done
echo "retratos listos"
