"""Baja de Modrinth los mods recomendados que van en el SERVIDOR (con lo que necesitan) a una carpeta, para ver que arrancan juntos."""
import json, os, sys, urllib.request, urllib.parse
D = sys.argv[1]; os.makedirs(D, exist_ok=True)
def pide(u): return urllib.request.urlopen(urllib.request.Request(u, headers={'User-Agent': 'Axelis705/minecraft-mods (pruebas)'}))
API = 'https://api.modrinth.com/v2'
FIJAS = {'cobblemon': '1.8.4'}
hechos = {}
def baja(slug, por=''):
    try: p = json.load(pide(f'{API}/project/{slug}'))
    except Exception as e: print('NO EXISTE', slug, por, e); return
    if p['id'] in hechos: return
    hechos[p['id']] = p['slug']
    if p['server_side'] == 'unsupported' and not por and 'cliente' not in sys.argv: print('SOLO CLIENTE', p['slug']); return
    q = urllib.parse.urlencode({'loaders': '["fabric"]', 'game_versions': '["1.21.1"]'})
    vs = json.load(pide(f'{API}/project/{p["id"]}/version?{q}'))
    if not vs: print('SIN VERSION', p['slug'], por); return
    f = FIJAS.get(p['slug']); v = next((x for x in vs if f and f in x['version_number']), vs[0])
    a = next((x for x in v['files'] if x['primary']), v['files'][0])
    open(os.path.join(D, a['filename']), 'wb').write(pide(a['url']).read())
    print('MOD', p['title'], '|', p['slug'], '|', v['version_number'], '|', a['filename'], '|', por)
    for d in v['dependencies']:
        if d['dependency_type'] == 'required' and d['project_id']: baja(d['project_id'], 'lo pide ' + p['slug'])
for s in '\n'.join(open(x).read() for x in sys.argv[2:] if x != 'cliente').split('\n'):
    s = s.split('#')[0].strip()
    if s: baja(s)
