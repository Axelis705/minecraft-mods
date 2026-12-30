"""Los dos estilos extra de las ventanas: 'morado' y 'pokemon' (cada ventana es de un elemento). Usa geometria.json.
uso: temas.py <assets/axelismon/textures/gui/temas> <paquete estilo_axelis/assets/cobbledollars/textures/gui>"""
import json, os, sys, math, random
from PIL import Image
AQ=os.path.dirname(os.path.abspath(__file__)); G=json.load(open(os.path.join(AQ,'geometria.json')))
S,CD=sys.argv[1:3]
B=[[0,8,2,10],[12,4,14,6],[3,11,1,9],[15,7,13,5]]
def mz(a,b,t): t=max(0,min(1,t)); return tuple(round(a[i]+(b[i]-a[i])*t) for i in range(3))+(255,)
ICONOS={
 'hoja':["......##.","...#####.","..##o###.",".##o####.",".#o####..","#o###....","o........"],
 'gota':["....#....","...###...","..#####..",".#o####..",".#o#####.",".##o####.","..#####.."],
 'llama':["...#...","..##...",".###.#.",".#o####","##oo#o#","#oooo##",".#oo##."],
 'rayo':[".....##..","....##...","...##....","..#####..","....##...","...##....","..#......"],
 'roca':["...###...","..#o###..",".#o#####.",".#######.","#########","#########",".#######."],
 'ojo':["...###...",".##...##.","#..###..#","#..#o#..#","#..###..#",".##...##.","...###..."],
 'rombo':["....#....","...#o#...","..#...#..",".#..#..#.","..#...#..","...#.#...","....#...."]}
TEMAS={
 'morado':dict(a=(104,68,158),b=(58,34,102),n=(22,10,42),luz=(188,146,244),som=(36,18,68),filo=(236,188,92),cas=((40,24,70),(52,32,88)),icono='rombo'),
 'planta':dict(a=(82,164,96),b=(34,104,82),n=(12,38,34),luz=(246,250,236),som=(178,202,176),filo=(20,70,56),cas=((22,74,62),(30,90,72)),icono='hoja'),
 'agua':dict(a=(78,150,214),b=(38,84,160),n=(12,26,58),luz=(242,250,255),som=(166,190,222),filo=(22,52,112),cas=((24,58,118),(32,72,138)),icono='gota'),
 'fuego':dict(a=(232,120,62),b=(168,52,52),n=(54,14,22),luz=(255,248,232),som=(232,184,160),filo=(112,30,38),cas=((112,34,40),(132,44,44)),icono='llama'),
 'electrico':dict(a=(214,156,46),b=(158,98,30),n=(52,30,10),luz=(255,252,228),som=(232,208,150),filo=(104,62,18),cas=((102,62,20),(122,76,26)),icono='rayo'),
 'roca':dict(a=(150,132,112),b=(98,84,78),n=(34,28,30),luz=(250,246,238),som=(202,190,176),filo=(62,52,50),cas=((62,53,52),(76,65,62)),icono='roca'),
 'psiquico':dict(a=(208,98,158),b=(124,54,128),n=(46,14,48),luz=(255,240,250),som=(226,178,212),filo=(86,30,90),cas=((80,30,86),(98,40,102)),icono='ojo')}
POK={'inventory':'planta','generic_54':'agua','shulker_box':'psiquico','furnace':'fuego','blast_furnace':'fuego','smoker':'fuego','crafting_table':'electrico','dispenser':'roca','hopper':'roca'}
def icono(im,n,x0,y0,c,co,libre):
    f=ICONOS[n]
    pts=[(x0+i,y0+j,ch) for j,l in enumerate(f) for i,ch in enumerate(l) if ch!='.']
    if not all(libre(x,y) for x,y,_ in pts): return
    for x,y,ch in pts: im.putpixel((x,y),c if ch=='#' else co)
def pantalla(n,t,morado):
    g=G[n]; W,H=g['tam']; im=Image.new('RGBA',(256,256),(0,0,0,0)); p=Image.new('RGBA',(W,H)); T=TEMAS[t]
    grueso=3 if morado else 4
    oc=set()
    for x,y,w,h,_ in g['cajas']:
        for yy in range(y-1,y+h+1):
            for xx in range(x-1,x+w+1): oc.add((xx,yy))
    for f in g['formas']:
        for x,y,c in f['px']:
            for d in ((0,0),(1,0),(-1,0),(0,1),(0,-1)): oc.add((x+d[0],y+d[1]))
    # donde van los letreros no se ponen adornos
    for yy in range(3,16):
        for xx in range(5 if n!='inventory' else 95,W-4): oc.add((xx,yy))
    inv=min([c[1] for c in g['cajas'] if c[1]>H-90 and c[2]==18] or [H]);
    for yy in range(inv-13,inv):
        for xx in range(5,70): oc.add((xx,yy))
    for y in range(H):
        for x in range(W): p.putpixel((x,y),mz(T['a'],T['b'],round(((y/H)+(B[y%4][x%4]/16-.5)*.05)*14)/14))
    rnd=random.Random(len(n)*7+W+(0 if morado else 5))
    libre=lambda x,y: grueso<=x<W-grueso and grueso<=y<H-grueso and (x,y) not in oc
    # dibujitos del elemento, a tono con el fondo
    paso=15
    for j,y in enumerate(range(5,H-8,paso)):
        for x in range(5+(j%2)*9,W-10,18):
            q=mz(T['a'],T['b'],y/H); icono(p,T['icono'],x,y,mz(q,T['luz'],.13 if morado else .17),mz(q,T['luz'],.30),libre)
    if morado:
        for _ in range(46):
            x,y=rnd.randrange(4,W-4),rnd.randrange(4,H-4)
            if libre(x,y): p.putpixel((x,y),mz(mz(T['a'],T['b'],y/H),(255,236,190),rnd.choice((.35,.6,.9))))
    # marco
    for y in range(H):
        for x in range(W):
            d=min(x,y,W-1-x,H-1-y); arr=min(x,y)<=min(W-1-x,H-1-y)
            if d==0: p.putpixel((x,y),T['n']+(255,))
            elif morado:
                if d==1: p.putpixel((x,y),mz(T['filo'],(150,96,40),y/H*.8+ (0 if arr else .25)))
                elif d==2: p.putpixel((x,y),(T['luz'] if arr else T['som'])+(255,))
            else:
                if d in(1,2): p.putpixel((x,y),(T['luz'] if arr or d==1 and False else T['som'])+(255,))
                elif d==3: p.putpixel((x,y),T['filo']+(255,))
    N=T['n']+(255,)
    for (x,y) in [(0,0),(1,0),(0,1),(W-1,0),(W-2,0),(W-1,1),(0,H-1),(1,H-1),(0,H-2),(W-1,H-1),(W-2,H-1),(W-1,H-2)]: p.putpixel((x,y),(0,0,0,0))
    for (x,y) in [(1,1),(W-2,1),(1,H-2),(W-2,H-2)]: p.putpixel((x,y),N)
    if morado: # remaches dorados en las esquinas
        for cx,cy in ((3,3),(W-5,3),(3,H-5),(W-5,H-5)):
            for a in range(2):
                for b in range(2): p.putpixel((cx+a,cy+b),((255,226,150,255) if a+b==0 else (214,160,70,255)))
    # casillas
    for x,y,w,h,tipo in g['cajas']:
        if tipo=='negro': escena(p,x,y,w,h,morado); continue
        c1,c2=T['cas']; gr=w==26
        for yy in range(y,y+h):
            for xx in range(x,x+w):
                e=min(xx-x,yy-y,x+w-1-xx,y+h-1-yy); esq=(xx in(x,x+w-1)) and (yy in(y,y+h-1))
                if esq: continue
                if e==0:
                    c=N if (xx==x or yy==y) else mz(T['luz'],T['b'],.45 if not morado else .35)
                    if gr: c=mz((255,220,120),(196,134,50),(yy-y)/h)
                elif gr and e==1: c=N
                else: c=mz(c1,c2,(yy-y)/h)
                p.putpixel((xx,yy),c)
    for f in g['formas']:
        for x,y,c in f['px']: p.putpixel((x,y),mz(T['cas'][0],T['cas'][1],.5) if c=='s' else mz(T['luz'],T['b'],.4))
    im.paste(p,(0,0)); return im
def escena(p,x,y,w,h,morado):
    """El cuadro del jugador: noche con luna (morado) o pradera de dia (pokemon)."""
    r=random.Random(3)
    for yy in range(y,y+h):
        for xx in range(x,x+w):
            t=(yy-y)/h
            e=min(xx-x,yy-y,x+w-1-xx,y+h-1-yy); k=B[yy%4][xx%4]/16
            if e==0: c=(12,8,24,255) if (xx==x or yy==y) else ((150,112,210,255) if morado else (214,236,204,255))
            elif morado: c=mz((20,12,44),(92,48,140),round((t+(k-.5)*.12)*9)/9)
            else: c=mz((86,170,232),(206,238,250),round((t*1.25+(k-.5)*.12)*9)/9)
            p.putpixel((xx,yy),c)
    if morado:
        for _ in range(30):
            a,b=x+r.randrange(2,w-2),y+r.randrange(2,int(h*.7)); p.putpixel((a,b),(236,222,255,255))
        for yy in range(-6,7):
            for xx in range(-6,7):
                if xx*xx+yy*yy<=36 and (xx-3)**2+(yy+2)**2>30: p.putpixel((x+w-12+xx,y+13+yy),(255,236,178,255))
        T=((60,32,104),(44,22,80))
    else:
        for cx,cy,l in ((13,14,8),(37,23,7),(27,8,5)):
            for yy in range(4):
                for xx in range(-l+yy//2*0,l): 
                    if abs(xx)<l-(3-yy)*2: p.putpixel((x+cx+xx,y+cy+yy),(255,255,255,255) if yy<3 else (214,234,246,255))
        T=((112,190,98),(66,146,80))
    for xx in range(x+1,x+w-1):
        for i,(al,fr) in enumerate(((20,.13),(12,.21))):
            top=int(y+h-al-3*math.sin(xx*fr+i*2))
            for yy in range(top,y+h-1): p.putpixel((xx,yy),T[i]+(255,) if yy>top else mz(T[i],(255,255,255),.25))
def tienda(o,t,morado):
    """La tienda y el banco: mismos dibujos nuestros, con la paleta del tema."""
    T=TEMAS[t]
    for base,_,fs in os.walk(CD):
        for f in fs:
            q=os.path.join(base,f); im=Image.open(q).convert('RGBA'); r=im.copy(); H=im.height
            for y in range(im.height):
                for x in range(im.width):
                    a,b,c,al=im.getpixel((x,y))
                    if al==0: continue
                    l=(a+b+c)/3; sat=max(a,b,c)-min(a,b,c)
                    if 'button' in f or 'outline' in f: continue
                    if sat>60: continue                      # la moneda
                    if l>235: n=mz(T['luz'],T['a'],.12)
                    elif l>168: n=mz(T['a'],T['b'],y/H)
                    elif l>112: n=mz(T['cas'][0],T['cas'][1],.5)
                    elif l>84: n=mz(T['cas'][1],T['luz'],.12)
                    elif l>58: n=mz(T['cas'][0],T['cas'][1],1)
                    elif l>40: n=T['n']+(255,)
                    else: n=mz(T['n'],T['cas'][0],.35)
                    r.putpixel((x,y),n[:3]+(al,))
            d=os.path.join(o,'cobbledollars',os.path.relpath(q,CD)); os.makedirs(os.path.dirname(d),exist_ok=True); r.save(d,optimize=True)
for tema in ('morado','pokemon'):
    o=os.path.join(S,tema); os.makedirs(o,exist_ok=True)
    for n,e in POK.items(): pantalla(n,'morado' if tema=='morado' else e,tema=='morado').save(os.path.join(o,n+'.png'),optimize=True)
    tienda(o,'morado' if tema=='morado' else 'agua',tema=='morado')
print('listo')
