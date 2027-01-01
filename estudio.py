"""Busca en Modrinth los mods y paquetes que agregan Pokémon a Cobblemon 1.21.1, los abre y dice qué especies trae cada uno y cuáles se repiten. Solo lee; no guarda nada de ellos."""
import io, json, re, urllib.request, urllib.parse, zipfile, collections
def pide(u): return urllib.request.urlopen(urllib.request.Request(u, headers={'User-Agent': 'Axelis705/minecraft-mods (pruebas)'}), timeout=90).read()
API = 'https://api.modrinth.com/v2'
def js(u): return json.loads(pide(API + u))
vistos = {}
for q in ('cobblemon', 'cobblemon fakemon', 'cobblemon pokemon addon', 'cobblemon legendary', 'cobblemon regional', 'cobblemon species', 'cobblemon new pokemon', 'cobblemon mons', 'cobblemon custom', 'fakemon', 'cobblemon paradox', 'cobblemon mega', 'cobblemon variants', 'cobblemon forms'):
    for off in (0, 100):
        r = js('/search?' + urllib.parse.urlencode({'query': q, 'limit': 100, 'offset': off, 'facets': '[["versions:1.21.1"]]'}))
        for h in r['hits']:
            t = (h['title'] + ' ' + h['description']).lower()
            if 'mon' in t and h['project_type'] in ('mod', 'datapack', 'resourcepack'): vistos[h['project_id']] = h
print('proyectos', len(vistos))
def especies(z):
    """especie -> ¿trae su modelo/implemented?"""
    E, A, M = {}, set(), set()
    for n in z.namelist():
        if n.endswith('.json') and '/species/' in n and n.startswith('data/'):
            try: j = json.loads(z.read(n).decode('utf-8-sig'))
            except Exception: continue
            ns = n.split('/')[1]
            E[n.rsplit('/', 1)[1][:-5]] = dict(nombre=j.get('name'), imp=bool(j.get('implemented')), ns=ns, labels=j.get('labels', []), dex=j.get('nationalPokedexNumber'))
        elif '/species_additions/' in n and n.endswith('.json'): A.add(n.rsplit('/', 1)[1][:-5])
        elif '/bedrock/' in n and n.endswith('.geo.json'): M.add(n.rsplit('/', 1)[1][:-9])
    return E, A, M
def abre(b, prof=0):
    z = zipfile.ZipFile(io.BytesIO(b)); E, A, M = especies(z)
    if prof < 2:
        for n in z.namelist():
            if n.endswith(('.zip', '.jar')) and z.getinfo(n).file_size > 2000:
                try: e, a, m = abre(z.read(n), prof + 1); E.update(e); A |= a; M |= m
                except Exception: pass
    return E, A, M
cob = None; R = {}
vs = js('/project/cobblemon/version?' + urllib.parse.urlencode({'loaders': '["fabric"]', 'game_versions': '["1.21.1"]'}))
v = next(x for x in vs if '1.8.4' in x['version_number']); cob, _, _ = abre(pide(v['files'][0]['url'])); base = {k for k, e in cob.items() if e['imp']}
print('COBBLEMON', v['version_number'], 'especies', len(cob), 'con modelo', len(base))
for h in sorted(vistos.values(), key=lambda h: -h['downloads'])[:330]:
    if h['slug'] == 'cobblemon': continue
    try:
        vs = js(f"/project/{h['project_id']}/version?" + urllib.parse.urlencode({'game_versions': '["1.21.1"]'}))
        vs = [x for x in vs if set(x['loaders']) & {'fabric', 'datapack', 'minecraft'}]
        vs.sort(key=lambda x: ('fabric' not in x['loaders'], ), ) if 0 else None
        if not vs: continue
        v = vs[0]; f = next((x for x in v['files'] if x['primary']), v['files'][0])
        if f['size'] > 400e6: print('GRANDE', h['slug'], f['size']); continue
        E, A, M = abre(pide(f['url']))
        nuevas = {k for k, e in E.items() if e['imp'] and k not in base}
        if not nuevas and len(A) < 3: continue
        R[h['slug']] = dict(titulo=h['title'], desc=h['description'][:140], version=v['version_number'], fecha=v['date_published'][:10], cargadores=v['loaders'], licencia=h['license'], bajadas=h['downloads'], tam=f['size'],
            archivo=f['filename'], nuevas=sorted(nuevas), cambia=sorted(k for k in E if k in base), adiciones=sorted(A), modelos=len(M), oficiales=sorted(k for k in nuevas if k in cob),
            pide=[d['project_id'] for d in v['dependencies'] if d['dependency_type'] == 'required'])
        print(f"{h['slug']:45} {v['date_published'][:10]} {h['downloads']:>8} nuevas {len(nuevas):4} (oficiales {len(R[h['slug']]['oficiales']):3}) cambia {len(R[h['slug']]['cambia']):4} formas {len(A):4} {','.join(v['loaders'])}", flush=True)
    except Exception as e: print('ERROR', h['slug'], repr(e)[:100])
json.dump(R, open('estudio.json', 'w'), indent=1)
