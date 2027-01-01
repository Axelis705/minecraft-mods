"""Si no arrancó, busca en el registro qué mod lo tiró y quita su jar. Sale con 0 si quitó alguno."""
import glob, json, os, re, sys, zipfile
t = open(sys.argv[1], errors='replace').read(); M = sys.argv[2]
ids = re.findall(r"provided by '([a-z0-9_-]+)'", t) + re.findall(r'Mixin apply for mod ([a-z0-9_-]+) failed', t) + re.findall(r"Mod '[^']*' \(([a-z0-9_-]+)\) [^\n]*(?:requires|is incompatible)", t) + re.findall(r'from mod ([a-z0-9_-]+)\] from phase', t)
ids = [i for i in ids if i not in ('axelismon', 'cobblemon', 'fabric-api', 'minecraft', 'java', 'fabricloader', 'axelismon_prueba')]
print('CULPABLES', list(dict.fromkeys(ids)))
for i in ids:
    for f in glob.glob(M + '/*.jar'):
        try: j = json.loads(zipfile.ZipFile(f).read('fabric.mod.json').decode(), strict=False)
        except Exception: continue
        if j.get('id') == i: os.remove(f); print('FUERA', i, os.path.basename(f)); sys.exit(0)
sys.exit(1)
