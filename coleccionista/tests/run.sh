#!/usr/bin/env bash
# Pruebas sin Minecraft: la cuerda que se enreda en los postes (Encadenados de tres).
set -e
cd "$(dirname "$0")/.."
d=$(mktemp -d)
javac -encoding UTF-8 -d "$d" src/main/java/com/coleccionista/prueba/Cuerda.java
java -cp "$d" com.coleccionista.prueba.Cuerda
# El marco girado (celdas, ascensores): de lo local al mundo en los cuatro giros.
javac -encoding UTF-8 -d "$d" src/main/java/com/coleccionista/mapa/Plano.java src/main/java/com/coleccionista/mapa/Marco.java
java -cp "$d" com.coleccionista.mapa.Marco
# Los mapas hechos con planos de texto: que todo se pueda caminar desde la entrada (cuartos y escondites), sin Minecraft.
javac -encoding UTF-8 -nowarn -d "$d" src/main/java/com/coleccionista/mapa/*.java herramientas/mapas/*.java
# Todo junto y estricto (28-nov-2026: cualquier aviso es falla): la mansión, el hotel (los 20 pisos, el pasillo de los 40 ascensores, la sala
# de los equipos y la sala de espera), el patio de las celdas, la ESTRUCTURA de todos los mapas (nada flotando, nada partido, escaleras que
# sirven, bloques que existen), los caminos hacia adelante y las pantallas.
# Las muñecas del cuarto de juegos (9-dic-2026): siempre todas, separadas y con camino de reja a reja.
java -cp "$d" com.coleccionista.mapa.PruebaMunecas
java -Djava.awt.headless=true -cp "$d:src/main/resources" com.coleccionista.mapa.RevisarMapas "$d/vistas" todo --estricto
