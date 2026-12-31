"""Dibuja las pantallas con estilo Minecraft pulido (Axelis Studio), a partir de la geometría medida (geometria.json)."""
import json, os, sys, random
from PIL import Image, ImageDraw
G=json.load(open(os.path.join(os.path.dirname(__file__),'geometria.json')))
SALIDA=sys.argv[1] if len(sys.argv)>1 else 'salida'
N=(28,25,33,255); BLANCO=(252,250,246,255); SOMBRA=(92,86,96,255)
OSC=(52,48,58,255); CLARO=(255,255,255,255)
def mezcla(a,b,t): return tuple(int(a[i]+(b[i]-a[i])*t) for i in range(3))+(255,)
def panel(im,W,H):
    d=ImageDraw.Draw(im)
    rnd=random.Random(7)
    for y in range(H):
        c=mezcla((210,207,203),(188,184,180),y/H)
        for x in range(W):
            im.putpixel((x,y),c)
    # granito muy suave
    for _ in range(W*H//9):
        x=rnd.randrange(3,W-3); y=rnd.randrange(3,H-3); r,g,b,a=im.getpixel((x,y)); k=rnd.choice((-5,-3,3,4))
        im.putpixel((x,y),(r+k,g+k,b+k,255))
    # contorno con esquinas redondeadas (como Minecraft)
    for x in range(W):
        for y in range(H):
            borde = x==0 or y==0 or x==W-1 or y==H-1
            if borde: im.putpixel((x,y),N)
    for (x,y) in [(0,0),(1,0),(0,1),(W-1,0),(W-2,0),(W-1,1),(0,H-1),(1,H-1),(0,H-2),(W-1,H-1),(W-2,H-1),(W-1,H-2)]:
        im.putpixel((x,y),(0,0,0,0))
    im.putpixel((1,1),N); im.putpixel((W-2,1),N); im.putpixel((1,H-2),N); im.putpixel((W-2,H-2),N)
    # brillo arriba/izquierda y sombra abajo/derecha (2 px)
    for i in (1,2):
        for x in range(2,W-2): im.putpixel((x,i),BLANCO)
        for y in range(2,H-2): im.putpixel((i,y),BLANCO)
        for x in range(2,W-2): im.putpixel((x,H-1-i),SOMBRA)
        for y in range(2,H-2): im.putpixel((W-1-i,y),SOMBRA)
    im.putpixel((2,2),BLANCO); im.putpixel((W-3,H-3),SOMBRA)
    im.putpixel((W-3,2),mezcla(BLANCO,SOMBRA,.5)); im.putpixel((2,H-3),mezcla(BLANCO,SOMBRA,.5))
def caja(im,x,y,w,h,tipo,dorada=False):
    # hundida: oscuro arriba/izq, claro abajo/der
    for yy in range(y+1,y+h-1):
        t=(yy-y)/max(1,h-2)
        c=mezcla((38,35,44),(20,18,24),t) if tipo=='negro' else mezcla((131,127,138),(146,142,152),t)
        for xx in range(x+1,x+w-1): im.putpixel((xx,yy),c)
    if tipo!='negro':
        for xx in range(x+1,x+w-1): im.putpixel((xx,y+1),(120,116,127,255))
    for xx in range(x,x+w-1): im.putpixel((xx,y),OSC)
    for yy in range(y,y+h-1): im.putpixel((x,yy),OSC)
    for xx in range(x+1,x+w): im.putpixel((xx,y+h-1),CLARO)
    for yy in range(y+1,y+h): im.putpixel((x+w-1,yy),CLARO)
    im.putpixel((x+w-1,y),(139,135,146,255)); im.putpixel((x,y+h-1),(139,135,146,255))
    if dorada:
        d=ImageDraw.Draw(im); d.rectangle([x+1,y+1,x+w-2,y+h-2],outline=(201,164,74,255))
    if tipo=='negro':
        # brillo morado suave al pie, para que el jugador resalte
        cx=x+w//2; cy=y+h-6
        for yy in range(y+1,y+h-1):
            for xx in range(x+1,x+w-1):
                dd=((xx-cx)/(w*0.5))**2+((yy-cy)/(h*0.35))**2
                if dd<1:
                    r,g,b,a=im.getpixel((xx,yy)); k=(1-dd)*0.35
                    im.putpixel((xx,yy),(int(r+(110-r)*k),int(g+(60-g)*k),int(b+(170-b)*k),255))
def forma(im,f):
    # flecha o llama grabada en el panel: relleno de casilla, borde claro abajo/derecha como en Minecraft
    for x,y,c in f['px']:
        im.putpixel((x,y),(139,135,146,255) if c=='s' else CLARO)
def logo_grabado(im,x0,y0):
    # el logo de Axelis (A con rombo) de 9x8, grabado en el panel
    A=["....#....",
       "...###...",
       "..##.##..",
       "..#...#..",
       ".##.#.##.",
       ".#..#..#.",
       "##.....##",
       "#.......#"]
    A=["....#....",
       "...###...",
       "..#####..",
       "..##.##..",
       ".##...##.",
       ".##.#.##.",
       "##.###.##",
       "##..#..##"]
    for j,f in enumerate(A):
        for i,ch in enumerate(f):
            if ch=='#':
                im.putpixel((x0+i+1,y0+j+1),(250,248,244,255))
    for j,f in enumerate(A):
        for i,ch in enumerate(f):
            if ch=='#':
                im.putpixel((x0+i,y0+j),(150,128,190,255))
def pantalla(nombre, logo=True):
    g=G[nombre]; W,H=g['tam']
    im=Image.new('RGBA',(256,256),(0,0,0,0)); p=Image.new('RGBA',(W,H)); panel(p,W,H); im.paste(p,(0,0))
    grandes=[c for c in g['cajas'] if c[2]>=26 and c[3]>=26 and c[4]=='gris']
    for x,y,w,h,tipo in g['cajas']:
        caja(im,x,y,w,h,tipo,dorada=(w==26 and h==26))
    for f in g['formas']: forma(im,f)
    if logo: logo_grabado(im,W-16,5)
    return im
os.makedirs(SALIDA,exist_ok=True)
for n in ['inventory','generic_54','shulker_box','furnace','blast_furnace','smoker','crafting_table','dispenser','hopper']:
    pantalla(n, "--sin-logo" not in sys.argv).save(os.path.join(SALIDA,n+'.png'))
print('listo')
