"""Baja los paquetes elegidos a una carpeta de mods (y los que son datapack, a datapacks/) para ver si arrancan juntos con Cobblemon."""
import json, os, sys, urllib.parse, urllib.request
M, P = sys.argv[1], sys.argv[2]; os.makedirs(M, exist_ok=True); os.makedirs(P, exist_ok=True)
def pide(u): return urllib.request.urlopen(urllib.request.Request(u, headers={'User-Agent': 'Axelis705/minecraft-mods (pruebas)'}), timeout=120).read()
API = 'https://api.modrinth.com/v2'; hechos = set()
def baja(s, por=''):
    p = json.loads(pide(f'{API}/project/{s}'))
    if p['id'] in hechos: return
    hechos.add(p['id'])
    vs = json.loads(pide(f"{API}/project/{p['id']}/version?" + urllib.parse.urlencode({'game_versions': '["1.21.1"]'})))
    f = [v for v in vs if 'fabric' in v['loaders']]; v = (f or [v for v in vs if set(v['loaders']) & {'datapack', 'minecraft'}])[0]
    if p['slug'] == 'cobblemon': v = next(x for x in f if '1.8.4' in x['version_number'])
    if p['slug'] == 'fabric-api': v = next(x for x in f if x['version_number'].startswith('0.116'))
    a = next((x for x in v['files'] if x['primary']), v['files'][0]); d = M if f else P
    open(os.path.join(d, a['filename']), 'wb').write(pide(a['url'])); print('MOD' if f else 'DATAPACK', p['slug'], v['version_number'], a['filename'], a['size'], por, flush=True)
    for q in v['dependencies']:
        if q['dependency_type'] == 'required' and q['project_id']: baja(q['project_id'], 'lo pide ' + p['slug'])
for s in sys.argv[3:]:
    try: baja(s)
    except Exception as e: print('NO SE PUDO', s, repr(e)[:120], flush=True)
