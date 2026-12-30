"""Pregunta a Modrinth por cada mod candidato: última versión para Fabric 1.21.1, fecha, lado y dependencias."""
import json, time, urllib.request, urllib.parse
def pide(u):
    for _ in range(3):
        try:
            return json.load(urllib.request.urlopen(urllib.request.Request('https://api.modrinth.com/v2' + u, headers={'User-Agent': 'Axelis705/minecraft-mods (lista de mods)'})))
        except Exception as e:
            err = e; time.sleep(2)
    return {'error': str(err)}
L = """Sodium|Lithium|FerriteCore|Entity Culling|ImmediatelyFast|ModernFix|Krypton|C2ME|spark|Clumps|Dynamic FPS|Chunky
Iris Shaders|[EMF] Entity Model Features|[ETF] Entity Texture Features|LambDynamicLights|Falling Leaves|Visuality|Particle Rain|Sound Physics Remastered|AmbientSounds|Presence Footsteps|Continuity|Not Enough Animations|3D Skin Layers|First-person Model|Wakes|Smooth Player Animations|Entity Player Compat
Cobblemon: Mega Showdown|Cobbreeding|Radical Cobblemon Trainers|CobbleFurnies|Cobblemon PokeNav|Cobblemon Raid Dens|Catch Rate Display|MoreCobblemonTweaks|Cobblemon Capture XP|SafePastures|Cobblemon Battle Extras|Cobblemon Fight or Flight Reborn|Cobblemon Spawn Notification|SimpleTMs|Cobblemon Quests|CobbleCuisine|Cobblemon Alphas|Cobblemon Size Variations|Cobblemon Research Tasks|Cobblemon Integrations|Cobblemon Legendary Monuments|Recall Beams
Simple Voice Chat|Emotecraft|Jade|JEI|AppleSkin|Mouse Tweaks|LuckPerms|Chat Heads|Mod Menu|Exposure|Handcrafted|Macaw's Furniture|Supplementaries|FancyMenu|No Chat Reports|Essential Commands|Ledger|Easy Auction"""
for n in L.replace('\n', '|').split('|'):
    f = urllib.parse.quote(json.dumps([["versions:1.21.1"], ["project_type:mod"], ["categories:fabric"]]))
    r = pide('/search?limit=4&facets=%s&query=%s' % (f, urllib.parse.quote(n)))
    h = r.get('hits', [])
    limpio = lambda s: ''.join(c for c in s.lower() if c.isalnum())
    e = next((x for x in h if limpio(x['title']) == limpio(n)), None) or next((x for x in h if limpio(n) in limpio(x['title'])), None)
    if not e:
        print('?? %s | parecidos: %s' % (n, [(x['title'], x['downloads']) for x in h])); continue
    v = pide('/project/%s/version?loaders=%s&game_versions=%s' % (e['slug'], urllib.parse.quote('["fabric"]'), urllib.parse.quote('["1.21.1"]')))
    if not isinstance(v, list) or not v:
        print('-- %s sin version' % n); continue
    v = v[0]
    deps = []
    for d in v['dependencies']:
        if d['dependency_type'] in ('required', 'incompatible') and d.get('project_id'):
            deps.append(d['dependency_type'][:3] + ':' + str(pide('/project/' + d['project_id']).get('slug')))
    print('OK %s | %s | %s | %s | cliente=%s servidor=%s | %s | %s' % (e['title'], e['slug'], v['version_number'], v['date_published'][:10], e['client_side'], e['server_side'], e['downloads'], ','.join(deps)))
    c = (v.get('changelog') or '').replace('\n', ' ')
    if 'obble' in e['title'] + e['description']: print('      ' + v['name'][:80] + ' :: ' + c[:200])
print('=== paquetes')
for tipo, nombres in (('resourcepack', ['Fresh Animations', 'Fresh Animations: Player Extension', 'Fresh Moves', 'Cobblemon Interface', 'Low On Fire']), ('shader', ['Complementary Shaders - Reimagined', 'BSL Shaders', 'MakeUp - Ultra Fast'])):
    for n in nombres:
        f = urllib.parse.quote(json.dumps([["versions:1.21.1"], ["project_type:" + tipo]]))
        for x in pide('/search?limit=3&facets=%s&query=%s' % (f, urllib.parse.quote(n))).get('hits', []):
            v = pide('/project/%s/version?game_versions=%s' % (x['slug'], urllib.parse.quote('["1.21.1"]')))
            print('PK %s => %s | %s | %s | %s | %s' % (n, x['title'], x['slug'], v[0]['version_number'] if v else '-', v[0]['date_published'][:10] if v else '-', x['downloads']))
