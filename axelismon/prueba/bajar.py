"""Baja Cobblemon y Fabric Language Kotlin de Modrinth a libs/ (solo para compilar y probar)."""
import json, os, urllib.request, urllib.parse
os.makedirs('libs', exist_ok=True)
def pide(u):
    return urllib.request.urlopen(urllib.request.Request(u, headers={'User-Agent': 'Axelis705/minecraft-mods (pruebas)'}))
def baja(proyecto, quiero, destino):
    q = urllib.parse.urlencode({'loaders': '["fabric"]', 'game_versions': '["1.21.1"]'})
    vs = json.load(pide('https://api.modrinth.com/v2/project/%s/version?%s' % (proyecto, q)))
    v = next((x for x in vs if quiero and quiero in x['version_number'] + ' ' + x['name']), vs[0])
    f = next((x for x in v['files'] if x['primary']), v['files'][0])
    open(destino, 'wb').write(pide(f['url']).read())
    print(proyecto, v['version_number'], f['filename'], os.path.getsize(destino))
import sys
if 'fabric-api' in sys.argv:
    baja('fabric-api', '0.116', 'libs/fabric-api.jar')
else:
    baja('cobblemon', '1.8.4', 'libs/cobblemon.jar')
    baja('fabric-language-kotlin', '', 'libs/kotlin.jar')
