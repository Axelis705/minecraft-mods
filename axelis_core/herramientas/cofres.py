"""Los botoncitos de los cofres (ordenar, guardar, sacar, guardar en cofres cercanos) y el candado de los espacios bloqueados.

python3 herramientas/cofres.py

Sale `textures/gui/cofres.png` (64x32). Cada botón mide 11x11 y va en una casilla de 12: la fila de arriba es el botón normal y la de
abajo con el mouse encima. En la columna 5 (x = 48) van el candado (arriba, 7x8 con su filo) y la lupa del buscador (abajo).
Están dibujados para verse sobre el gris de las ventanas de Minecraft: mismo bisel que una ranura, pero hacia afuera.
"""
import os

from PIL import Image

A = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "axelis_core", "textures", "gui")

# colores de las ventanas de Minecraft
BORDE = (55, 55, 55, 255)
LUZ = (255, 255, 255, 255)
CARA = (198, 198, 198, 255)
CARA2 = (172, 172, 172, 255)
SOMBRA = (120, 120, 120, 255)
TINTA = (48, 48, 48, 255)
# con el mouse encima: el botón se aclara y el filo se vuelve blanco, como los botones de Minecraft
BORDE_S = (255, 255, 255, 255)
CARA_S = (226, 232, 255, 255)
CARA2_S = (196, 206, 244, 255)
SOMBRA_S = (140, 150, 200, 255)
# colores de los dibujos
MADERA = (128, 84, 40, 255)
MADERA_L = (176, 124, 62, 255)
MADERA_S = (84, 54, 26, 255)
ORO = (236, 190, 70, 255)
ORO_S = (150, 108, 24, 255)
VERDE = (64, 150, 60, 255)
VERDE_S = (34, 92, 38, 255)
AZUL = (60, 110, 200, 255)
AZUL_S = (30, 62, 130, 255)
HIERRO = (224, 224, 224, 255)
HIERRO_S = (88, 88, 88, 255)

COLORES = {"#": TINTA, "m": MADERA, "M": MADERA_L, "n": MADERA_S, "o": ORO, "O": ORO_S, "v": VERDE, "V": VERDE_S, "a": AZUL,
           "A": AZUL_S, "h": HIERRO, "H": HIERRO_S, "w": LUZ}

# cada dibujo: 9 filas de 9 (lo de adentro del botón)
ORDENAR = [
    ".........",
    ".ooooooo.",
    ".OOOOOOO.",
    ".........",
    ".vvvvv...",
    ".VVVVV...",
    ".........",
    ".aaa.....",
    ".AAA.....",
]
GUARDAR = [
    "....v....",
    "....v....",
    "....v....",
    "..vvvvv..",
    "...VvV...",
    "....V....",
    ".n.....n.",
    ".mMMMMMm.",
    ".nnnnnnn.",
]
SACAR = [
    "....a....",
    "...aaa...",
    "..aaaaa..",
    "....A....",
    "....A....",
    "....A....",
    ".n.....n.",
    ".mMMMMMm.",
    ".nnnnnnn.",
]
CERCANOS = [
    "....v....",
    "....v....",
    "..vvvvv..",
    "...VvV...",
    "....V....",
    ".........",
    "MM.MMM.MM",
    "mo.mom.om",
    "nn.nnn.nn",
]
CANDADO = [
    ".HHH.",
    "H...H",
    "OOOOO",
    "OoooO",
    "Oo#oO",
    "OOOOO",
]
LUPA = [
    ".HHH....",
    "H...H...",
    "H...H...",
    "H...H...",
    ".HHH....",
    "....HH..",
    ".....HH.",
    "......H.",
]


def boton(im, x, y, dibujo, encima):
    borde, cara, cara2, sombra = (BORDE_S, CARA_S, CARA2_S, SOMBRA_S) if encima else (BORDE, CARA, CARA2, SOMBRA)
    for j in range(11):
        for i in range(11):
            orilla = i in (0, 10) or j in (0, 10)
            esquina = i in (0, 10) and j in (0, 10)
            if esquina:
                continue  # esquinas recortadas: se ve redondeado
            if orilla:
                c = borde
            elif j == 1 or i == 1:
                c = LUZ
            elif j == 9 or i == 9:
                c = sombra
            else:
                c = cara if j < 6 else cara2
            im.putpixel((x + i, y + j), c)
    for j, fila in enumerate(dibujo):
        for i, ch in enumerate(fila):
            if ch != ".":
                im.putpixel((x + 1 + i, y + 1 + j), COLORES[ch])


def suelto(im, x, y, dibujo, contorno=None):
    """Un dibujo sin botón. Con contorno, se le pone un filo oscuro alrededor para que se lea encima de cualquier objeto."""
    alto, ancho = len(dibujo), len(dibujo[0])
    if contorno:
        for j in range(alto):
            for i in range(ancho):
                if dibujo[j][i] != ".":
                    for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                        im.putpixel((x + 1 + i + dx, y + 1 + j + dy), contorno)
    for j in range(alto):
        for i in range(ancho):
            if dibujo[j][i] != ".":
                im.putpixel((x + 1 + i, y + 1 + j), COLORES[dibujo[j][i]])


def main():
    im = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
    for k, d in enumerate((ORDENAR, GUARDAR, SACAR, CERCANOS)):
        boton(im, k * 12, 0, d, False)
        boton(im, k * 12, 12, d, True)
    suelto(im, 48, 0, CANDADO, (24, 20, 12, 255))
    suelto(im, 48, 12, LUPA)
    os.makedirs(A, exist_ok=True)
    im.save(os.path.join(A, "cofres.png"))
    print("cofres.png listo")


if __name__ == "__main__":
    main()
