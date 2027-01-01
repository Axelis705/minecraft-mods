"""Lista en Modrinth los mods de ayuda para Cobblemon y los de calidad de vida y rendimiento (Fabric 1.21.1), con la fecha de su última versión."""
import json, urllib.request, urllib.parse
from concurrent.futures import ThreadPoolExecutor
def js(u): return json.loads(urllib.request.urlopen(urllib.request.Request('https://api.modrinth.com/v2' + u, headers={'User-Agent': 'Axelis705/minecraft-mods (pruebas)'}), timeout=90).read())
V = {}
F = '[["versions:1.21.1"],["categories:fabric"],["project_type:mod"]]'
for q in ('cobblemon', 'cobblemon ui', 'cobblemon battle', 'cobblemon quality of life', 'cobblemon pokedex', 'cobblemon spawn', 'cobblemon music', 'cobblemon integration', 'cobblemon riding', 'cobblemon evolution', 'cobblemon breeding', 'cobblemon party', 'cobblemon tooltip'):
    for off in (0, 100, 200):
        for h in js('/search?' + urllib.parse.urlencode({'query': q, 'limit': 100, 'offset': off, 'facets': F}))['hits']: V.setdefault(h['project_id'], (h, 'C'))
for off in range(0, 400, 100):
    for h in js('/search?' + urllib.parse.urlencode({'query': '', 'limit': 100, 'offset': off, 'index': 'downloads', 'facets': '[["versions:1.21.1"],["categories:fabric"],["project_type:mod"]]'}))['hits']: V.setdefault(h['project_id'], (h, 'Q'))
def uno(t):
    h, k = t
    try:
        vs = js(f"/project/{h['project_id']}/version?" + urllib.parse.urlencode({'game_versions': '["1.21.1"]', 'loaders': '["fabric"]'})); v = vs[0]
        f = next((x for x in v['files'] if x['primary']), v['files'][0])
        return dict(k=k, slug=h['slug'], t=h['title'], d=h['description'], b=h['downloads'], cat=h['categories'], cl=h['client_side'], sv=h['server_side'], ver=v['version_number'], f=v['date_published'][:10], tam=f['size'], lic=h['license'],
                    pide=[q['project_id'] for q in v['dependencies'] if q['dependency_type'] == 'required'])
    except Exception as e: return dict(k=k, slug=h['slug'], e=repr(e)[:80])
with ThreadPoolExecutor(6) as p: R = list(p.map(uno, V.values()))
json.dump(R, open('buscar.json', 'w')); print(len(R))
