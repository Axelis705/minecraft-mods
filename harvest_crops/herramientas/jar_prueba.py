#!/usr/bin/env python3
"""Arma la versión de prueba de Harvest Crops a partir de un jar ya compilado: el mismo jar con com/harvestcrops/prueba.txt adentro
(con eso el mod sabe que es de prueba: los cuervos llegan cada 3 minutos y se empieza con dinero).

Uso: python3 harvest_crops/herramientas/jar_prueba.py HarvestCropsAxelis-1.0.0-1.20.1.jar [salida.jar]"""
import sys
import zipfile


def main():
    if len(sys.argv) < 2:
        print(__doc__)
        sys.exit(1)
    origen = sys.argv[1]
    destino = sys.argv[2] if len(sys.argv) > 2 else origen.replace('.jar', '-PRUEBA.jar')
    with zipfile.ZipFile(origen) as zi, zipfile.ZipFile(destino, 'w', zipfile.ZIP_DEFLATED) as zo:
        for it in zi.infolist():
            if it.filename == 'com/harvestcrops/prueba.txt':
                continue
            zo.writestr(it, zi.read(it.filename))
        zo.writestr('com/harvestcrops/prueba.txt', 'Versión de prueba de Harvest Crops Axelis: los cuervos llegan cada 3 minutos.\n')
    print('listo:', destino)


if __name__ == '__main__':
    main()
