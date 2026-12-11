#!/usr/bin/env python3
"""Revisa los textos de los .jar ya compilados antes de publicarlos: que estén en UTF-8 y que no traigan los acentos rotos
("colecci" + "Ã³" + "n" en vez de "colección").

    python3 tools/check_jar.py <carpeta con .jar | archivo.jar> [...]

Por qué existe (11-dic-2026): en 1.20.1 el nombre y la descripción del mod salen de gradle.properties, y Java lee ese archivo como
ISO-8859-1; los acentos llegaban rotos a META-INF/mods.toml y así se veían en la lista de mods del juego. El build.gradle de cada mod
ya lo recompone; esta revisión es el seguro: si un jar vuelve a salir con acentos rotos, la compilación falla y no se publica.
"""
import glob
import os
import re
import sys
import zipfile

# lo que deja un texto UTF-8 leído como ISO-8859-1 / Windows-1252: "Ã" o "Â" seguidas de un signo raro, o "â€" + comilla
ROTO = re.compile("Ã[\u0080-¿]|Â[ -¿]|â€[\u0090-¦œ™“”˜]")
# los textos que el jugador ve: la ficha del mod, el paquete de recursos y los idiomas
TEXTOS = re.compile(r"^(META-INF/(neoforge\.)?mods\.toml|pack\.mcmeta|assets/[^/]+/lang/[^/]+\.json)$")
FICHA = re.compile(r"^\s*(displayName|description)\s*=\s*(.*)$", re.M)


def revisar(jar):
    fallos = []
    with zipfile.ZipFile(jar) as z:
        for nombre in z.namelist():
            if not TEXTOS.match(nombre):
                continue
            crudo = z.read(nombre)
            try:
                texto = crudo.decode("utf-8")
            except UnicodeDecodeError as e:
                fallos.append(f"{nombre}: no está en UTF-8 ({e.reason} en el byte {e.start})")
                continue
            m = ROTO.search(texto)
            if m:
                linea = texto.count("\n", 0, m.start()) + 1
                trozo = texto[max(0, m.start() - 30):m.start() + 20].replace("\n", " ")
                fallos.append(f"{nombre}:{linea}: acentos rotos cerca de «{trozo}»")
            if nombre.endswith("mods.toml"):
                for clave, valor in FICHA.findall(texto):
                    print(f"    {clave} = {valor.strip()}")
    return fallos


def main(args):
    jars = []
    for a in args:
        if os.path.isdir(a):
            jars += sorted(glob.glob(os.path.join(a, "*.jar")))
        else:
            jars.append(a)
    jars = [j for j in jars if not j.endswith(("-sources.jar", "-slim.jar"))]
    if not jars:
        print("check_jar: no hay ningún .jar que revisar en", " ".join(args))
        return 1
    mal = 0
    for j in jars:
        print("check_jar:", j)
        for f in revisar(j):
            mal += 1
            print(f"::error::{os.path.basename(j)} -> {f}")
    if mal:
        print(f"check_jar: {mal} texto(s) con problemas. Los acentos de gradle.properties los recompone el bloque ACENTOS del build.gradle "
              "del mod; el resto de los archivos tiene que estar guardado en UTF-8.")
        return 1
    print("check_jar: textos bien")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
