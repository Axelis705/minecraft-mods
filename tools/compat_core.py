#!/usr/bin/env python3
"""¿Un mod YA PUBLICADO (trae un Axelis Core viejo adentro) sigue encajando con un Core más nuevo?

Forge carga solo el Core más nuevo de los que haya en la carpeta de mods. Este programa lee el .class de cada clase del mod publicado
y comprueba que todo lo que usa del Core (clases, métodos, campos, herencia, lambdas) sigue existiendo IGUAL en el Core nuevo.
No necesita Minecraft ni compilar nada.

Uso: python3 tools/compat_core.py <mod-publicado.jar> <jar-que-trae-el-Core-nuevo.jar>
     (los dos traen el Core en META-INF/jarjar/). Sale con error si encuentra algún problema.
La prueba de verdad (servidor y juego con fotos) es: gh workflow run cliente-core.yml --ref core-2.0 -f publicados=si
"""
import struct, zipfile, io, sys, json
def parse(b):
    f=io.BytesIO(b); r=lambda n: f.read(n)
    u1=lambda: r(1)[0]; u2=lambda: struct.unpack('>H',r(2))[0]; u4=lambda: struct.unpack('>I',r(4))[0]
    assert u4()==0xCAFEBABE; u2(); u2()
    n=u2(); cp=[None]*n; i=1
    while i<n:
        t=u1()
        if t==1: l=u2(); cp[i]=('U',r(l).decode('utf8','replace'))
        elif t in (3,4): cp[i]=('N',r(4))
        elif t in (5,6): cp[i]=('N',r(8)); i+=1
        elif t==7: cp[i]=('C',u2())
        elif t==8: cp[i]=('S',u2())
        elif t in (9,10,11): cp[i]=({9:'F',10:'M',11:'I'}[t],u2(),u2())
        elif t==12: cp[i]=('NT',u2(),u2())
        elif t==15: cp[i]=('MH',u1(),u2())
        elif t==16: cp[i]=('MT',u2())
        elif t in (17,18): cp[i]=('ID',u2(),u2())
        elif t in (19,20): cp[i]=('X',u2())
        else: raise Exception('tag %d'%t)
        i+=1
    U=lambda k: cp[k][1]
    C=lambda k: U(cp[k][1])
    acc=u2(); this=C(u2()); s=u2(); sup=C(s) if s else None
    ifs=[C(u2()) for _ in range(u2())]
    def members():
        out=[]
        for _ in range(u2()):
            a=u2(); nm=U(u2()); d=U(u2())
            for _ in range(u2()):
                u2(); l=u4(); r(l)
            out.append((nm,d,a))
        return out
    fields=members(); methods=members()
    refs=[]; classes=set(); indy=[]
    for e in cp:
        if not e: continue
        if e[0]=='C': classes.add(U(e[1]))
        elif e[0] in 'FMI' and len(e)==3 and e[0]!='ID':
            nt=cp[e[2]]; refs.append((e[0],C(e[1]),U(nt[1]),U(nt[2])))
        elif e[0]=='ID':
            nt=cp[e[2]]; indy.append((U(nt[1]),U(nt[2])))
    return dict(name=this,sup=sup,ifs=ifs,acc=acc,fields=fields,methods=methods,refs=refs,classes=classes,indy=indy)
def load(zf, prefix_filter=None):
    out={}
    for n in zf.namelist():
        if n.endswith('.class'):
            try:
                c=parse(zf.read(n)); out[c['name']]=c
            except Exception as ex:
                print('no se pudo leer',n,ex)
    return out

import zipfile, io, sys, re
def core_de(jarpath):
    z=zipfile.ZipFile(jarpath)
    n=[x for x in z.namelist() if x.startswith('META-INF/jarjar/axelis_core') and x.endswith('.jar')][0]
    return n.split('/')[-1], load(zipfile.ZipFile(io.BytesIO(z.read(n))))
ACC_STATIC=0x8; ACC_FINAL=0x10; ACC_ABSTRACT=0x400; ACC_INTERFACE=0x200; ACC_PRIVATE=0x2
def busca(owner, name, desc, kind, mundo):
    """Busca el miembro en owner y sus ancestros dentro de 'mundo' (dict de clases). Devuelve (clase, acc) | 'FUERA' (sale a clases que no conocemos) | None."""
    vistos=set(); cola=[owner]; fuera=False
    while cola:
        c=cola.pop(0)
        if c in vistos: continue
        vistos.add(c)
        k=mundo.get(c)
        if k is None:
            fuera=True; continue
        for (n,d,a) in (k['fields'] if kind=='F' else k['methods']):
            if n==name and d==desc: return (c,a)
        if k['sup']: cola.append(k['sup'])
        cola.extend(k['ifs'])
    return 'FUERA' if fuera else None
def abstractos(c, mundo):
    """Métodos abstractos que quedan sin implementar en la cadena de la clase c (solo lo que se ve dentro de 'mundo')."""
    orden=[]; vistos=set(); cola=[c]
    while cola:
        x=cola.pop(0)
        if x in vistos or x not in mundo: continue
        vistos.add(x); orden.append(x); k=mundo[x]
        if k['sup']: cola.append(k['sup'])
        cola.extend(k['ifs'])
    impl=set(); abst={}
    for x in orden:
        for (n,d,a) in mundo[x]['methods']:
            if a & ACC_ABSTRACT: abst.setdefault((n,d),x)
            elif not (a & ACC_STATIC): impl.add((n,d))
    return {k:v for k,v in abst.items() if k not in impl}
def revisar(modjar, corenuevojar):
    zm=zipfile.ZipFile(modjar)
    mod=load(zm)
    vnombre, viejo=core_de(modjar)
    nnombre, nuevo=core_de(corenuevojar)
    mundoV=dict(viejo); mundoV.update(mod)
    mundoN=dict(nuevo); mundoN.update(mod)
    problemas=[]; nrefs=0
    for cn,c in mod.items():
        # clases del Core que ya no existen
        for k in c['classes']:
            k2=k.strip('[').lstrip('L').rstrip(';') if k.startswith('[') else k
            if k2.startswith('com/axeliscore/') and k2 in viejo and k2 not in nuevo:
                problemas.append(('CLASE QUITADA',cn,k2))
        for (kind,owner,name,desc) in c['refs']:
            if owner.startswith('['): continue
            toca_core = owner.startswith('com/axeliscore/') or (owner in mod)
            if not toca_core: continue
            rv=busca(owner,name,desc,kind,mundoV)
            if rv is None or rv=='FUERA':
                continue  # en el Core viejo tampoco estaba en el Core/mod: viene de Minecraft o Forge
            if rv[0] in mod: continue   # lo define el propio mod
            nrefs+=1
            rn=busca(owner,name,desc,kind,mundoN)
            if rn is None or rn=='FUERA' or rn[0] in mod:
                problemas.append(('FALTA',cn,'%s.%s %s'%(owner,name,desc)))
            elif (rv[1]&ACC_STATIC)!=(rn[1]&ACC_STATIC):
                problemas.append(('CAMBIO static',cn,'%s.%s %s'%(owner,name,desc)))
            elif (rn[1]&ACC_PRIVATE) and not (rv[1]&ACC_PRIVATE):
                problemas.append(('AHORA privado',cn,'%s.%s %s'%(owner,name,desc)))
        # herencia: clase/interfaz del Core que cambió de tipo, métodos finales pisados, abstractos nuevos
        padres=[c['sup']]+c['ifs'] if c['sup'] else c['ifs']
        for p in padres:
            if p and p.startswith('com/axeliscore/') and p in nuevo and p in viejo:
                if (viejo[p]['acc']&ACC_INTERFACE)!=(nuevo[p]['acc']&ACC_INTERFACE): problemas.append(('CLASE<->INTERFAZ',cn,p))
                if nuevo[p]['acc']&ACC_FINAL and not viejo[p]['acc']&ACC_FINAL: problemas.append(('PADRE AHORA final',cn,p))
        for (n,d,a) in c['methods']:
            if a&(ACC_STATIC|ACC_PRIVATE) or n in ('<init>','<clinit>'): continue
            if c['sup']:
                r=busca(c['sup'],n,d,'M',mundoN)
                if r not in (None,'FUERA') and r[0] in nuevo and (r[1]&ACC_FINAL):
                    rv=busca(c['sup'],n,d,'M',mundoV)
                    if rv in (None,'FUERA') or not (rv[1]&ACC_FINAL):
                        problemas.append(('PISA UN MÉTODO AHORA final',cn,'%s %s (de %s)'%(n,d,r[0])))
        if not (c['acc']&(ACC_ABSTRACT|ACC_INTERFACE)):
            aN=abstractos(cn,mundoN); aV=abstractos(cn,mundoV)
            for (k,donde) in aN.items():
                if k not in aV and donde in nuevo:
                    problemas.append(('ABSTRACTO NUEVO SIN IMPLEMENTAR',cn,'%s %s (de %s)'%(k[0],k[1],donde)))
        # lambdas hacia interfaces del Core: que su único método abstracto siga igual
        for (n,d) in c['indy']:
            m=re.search(r'\)L(com/axeliscore/[^;]+);$',d)
            if m:
                it=m.group(1)
                if it in viejo and it in nuevo:
                    sv=sorted((x,y) for (x,y,a) in viejo[it]['methods'] if a&ACC_ABSTRACT)
                    sn=sorted((x,y) for (x,y,a) in nuevo[it]['methods'] if a&ACC_ABSTRACT)
                    if sv!=sn: problemas.append(('INTERFAZ DE LAMBDA CAMBIÓ',cn,'%s: %s -> %s'%(it,sv,sn)))
    return vnombre,nnombre,len(mod),nrefs,sorted(set(problemas))
if __name__=='__main__':
    v,n,nc,nr,p=revisar(sys.argv[1],sys.argv[2])
    print('%s | trae %s | contra %s | clases del mod: %d | usos del Core revisados: %d | problemas: %d'%(sys.argv[1].split('/')[-1],v,n,nc,nr,len(p)))
    for x in p[:60]: print('   ',x)
    sys.exit(1 if p else 0)
