#!/bin/bash
# Arranca un servidor Fabric de verdad (no el de desarrollo) con los mods de la carpeta que se le pase.
# uso: servidor_real.sh <carpeta> <fase> <registro> [segundos]
set -e
C=$1; mkdir -p $C/mods
[ -f libs/servidor.jar ] || curl -fsSL -o libs/servidor.jar https://meta.fabricmc.net/v2/versions/loader/1.21.1/0.20.1/1.0.3/server/jar
echo "eula=true" > $C/eula.txt
printf "online-mode=false\nlevel-type=minecraft\\:${NIVEL:-flat}\ngenerate-structures=false\nspawn-protection=0\nview-distance=4\n" > $C/server.properties
A=$PWD; cd $C
ordenes() { if [ "$2" = "arranque" ]; then for i in $(seq 1 ${4:-300}); do sleep 1; grep -q 'Done (' $A/$3 2>/dev/null && break; done; sleep 15; echo "serie"; sleep 2; echo "cobblelvlcap info"; sleep 3; echo stop; sleep 30; else sleep ${4:-600}; fi; }
# por un tubo aparte: así termina en cuanto el servidor se apaga
timeout ${4:-600} java -Xmx5G -Dprueba.fase=$2 -jar $A/libs/servidor.jar nogui > $A/$3 2>&1 < <(ordenes "$@" 2>/dev/null) || true
