"""Dibuja el paisaje de la pantalla de inicio, por capas de 480x270 (cada capa se mueve distinto en el juego).
uso: fondo.py <carpeta de salida>"""
import sys, os, math
import numpy as np
from PIL import Image, ImageDraw
S = sys.argv[1]; os.makedirs(S, exist_ok=True)
W, H = 480, 270; HOR = 176
rng = np.random.default_rng(705)
BAYER = np.array([[0,8,2,10],[12,4,14,6],[3,11,1,9],[15,7,13,5]])/16.0
def hexa(h): return np.array([int(h[i:i+2],16) for i in (0,2,4)],float)
def mez(a,b,t): return a+(b-a)*t
def guarda(a,n):
    im = Image.fromarray(np.clip(a,0,255).astype('uint8'),'RGBA'); im.save(os.path.join(S,n),optimize=True); return im
def vacia(w=W,h=H): return np.zeros((h,w,4),float)
def onda(w, semilla, partes, periodica=False):
    r = np.random.default_rng(semilla); x = np.arange(w); y = np.zeros(w)
    for f,a in partes:
        k = 2*math.pi*(round(f) if periodica else f)/w
        y += a*np.sin(x*k + r.uniform(0,6.28))
    return y

# ---------------- cielo: bandas de color con trama
paleta = [(0,'150b36'),(38,'24114f'),(76,'41196f'),(108,'6d2787'),(134,'a83c8c'),(152,'dd6180'),(166,'f79270'),(177,'ffc878')]
a = vacia(); a[...,3]=255
pasos = 26
for y in range(H):
    for x in range(W):
        yy = min(y,HOR)/HOR*pasos; b = int(yy); b += 1 if (yy-b) > BAYER[y%4,x%4] else 0
        yq = b/pasos*177
        for i in range(len(paleta)-1):
            if yq <= paleta[i+1][0]:
                t=(yq-paleta[i][0])/(paleta[i+1][0]-paleta[i][0]); a[y,x,:3]=mez(hexa(paleta[i][1]),hexa(paleta[i+1][1]),t); break
guarda(a,'cielo.png')

# ---------------- sol con halo (64 de radio de halo)
n=160; a=vacia(n,n); c=n/2-.5
for y in range(n):
    for x in range(n):
        d=math.hypot(x-c,y-c)
        if d<25:
            t=(y-c+25)/50; a[y,x]=[*mez(hexa('fff6cf'),hexa('ffb85c'),t),255]
        else:
            f=max(0,1-(d-25)/54); f=f*f*150; q=int(f/14+BAYER[y%4,x%4])*14
            if q>0: a[y,x]=[255,214,150,q]
guarda(a,'sol.png')

# ---------------- nubes que se repiten a lo ancho
def nubes(nombre, semilla, bolas, y0, y1, luz, medio, sombra, alfa):
    r=np.random.default_rng(semilla); m=np.zeros((H,W)); puestas=[]
    for _ in range(bolas):
        for _i in range(200):
            cx=r.uniform(0,W); base=r.uniform(y0,y1); largo=r.uniform(26,74)
            if all(abs(base-b)>15 or min(abs(cx-q),W-abs(cx-q))>(largo+l)/2+14 for q,b,l in puestas): break
        else: continue
        puestas.append((cx,base,largo))
        for i in range(int(largo/5)):
            ox=(i/(largo/5)-.5)*largo; rad=r.uniform(3,9)*(1-abs(ox)/largo*1.3)+2
            for y in range(int(base-rad),int(base)+1):
                an=math.sqrt(max(0,rad*rad-(y-base)**2))*1.7
                for x in range(int(cx+ox-an),int(cx+ox+an)):
                    if 0<=y<H: m[y,x%W]=1
    a=vacia()
    for y in range(H):
        for x in range(W):
            if not m[y,x]: continue
            arriba=0
            while arriba<9 and y-arriba-1>=0 and m[y-arriba-1,x]: arriba+=1
            abajo=0
            while abajo<5 and y+abajo+1<H and m[y+abajo+1,x]: abajo+=1
            t=arriba+BAYER[y%4,x%4]*3
            col=luz if abajo<2 else (medio if t<5 else sombra)
            a[y,x]=[*hexa(col),alfa]
    guarda(a,nombre)
nubes('nubes_lejos.png',3,15,96,150,'ffc58a','d9698c','a5488d',215)
nubes('nubes_cerca.png',9,9,26,84,'f08aa0','8a3f96','5a2a80',200)

# ---------------- mar
a=vacia()
for y in range(HOR,H):
    t=(y-HOR)/(H-HOR)
    for x in range(W):
        q=min(1,max(0,round((t+ (BAYER[y%4,x%4]-.5)*.09)*12)/12))
        base=mez(hexa('c7617f'),hexa('2a1552'),min(1,q*1.55)) if q<.65 else hexa('2a1552')
        a[y,x]=[*base,255]
for _ in range(420):
    y=int(HOR+2+(H-HOR-3)*rng.random()**1.3); l=int(3+(y-HOR)/6*rng.random()+2); x=int(rng.integers(0,W)); t=(y-HOR)/(H-HOR)
    col=mez(hexa('ffb487'),hexa('6a3a94'),min(1,t*1.5))
    a[y,x:min(W,x+l),:3]=col
guarda(a,'mar.png')

# ---------------- isla: montañas al fondo, colinas con ciudad y torre
a=vacia()
def relieve(alt, claro, oscuro, borde, x0=0, x1=W):
    for x in range(x0,x1):
        top=int(HOR+2-alt[x])
        if top>=HOR+2: continue
        for y in range(top,HOR+3):
            t=(y-top)/max(1,HOR+2-top); q=round((t+(BAYER[y%4,x%4]-.5)*.3)*5)/5
            a[y,x]=[*mez(hexa(claro),hexa(oscuro),min(1,max(0,q))),255]
        a[top,x,:3]=hexa(borde)
x=np.arange(W)
def campana(c,an,al,p=1.6): return al*np.clip(1-np.abs((x-c)/an),0,1)**p
m=np.maximum.reduce([campana(196,62,64),campana(236,48,46),campana(300,66,58),campana(350,52,38),campana(150,46,30)])
m+=np.where(m>3,onda(W,11,[(23,2.4),(41,1.6),(77,1.1)]),0)
relieve(m,'8d4a9c','b25a8f','e58aa0')
# nieve de los picos
for cx,al in ((196,64),(300,58)):
    for px in range(cx-9,cx+10):
        t=int(HOR+2-m[px]); l=int(10-abs(px-cx)*.9+rng.integers(0,3))
        for y in range(t,t+max(0,l)): a[y,px,:3]=hexa('ffd9cf' if px>cx-2 else 'dfa3c4')
c=np.maximum.reduce([campana(170,95,20,.8),campana(262,110,30,.75),campana(350,90,17,.8)]) + 0
c+=np.where(c>2,onda(W,21,[(9,1.8),(19,1.2),(47,.7)]),0)
relieve(c,'4d2a78','6b3585','a3558f')
im=Image.fromarray(np.clip(a,0,255).astype('uint8'),'RGBA'); d=ImageDraw.Draw(im)
suelo=lambda px:int(HOR+2-c[px])
OSC=(56,28,92,255); LUZ=(255,214,120,255); CL=(150,84,150,255)
def casa(px,w,h,techo=True,py=None):
    y=(suelo(px+w//2) if py is None else py)+2
    d.rectangle((px,y-h,px+w-1,y),fill=OSC); d.line((px+w-1,y-h,px+w-1,y),fill=CL)
    if techo:
        for i in range(w//2+1): d.line((px-1+i,y-h-1-i,px+w-i,y-h-1-i),fill=(96,44,112,255))
    for wy in range(y-h+2,y-1,4):
        for wx in range(px+1,px+w-1,3):
            if rng.random()<.62: im.putpixel((wx,wy),LUZ)
def torre(px,w,h,punta):
    y=suelo(px+w//2)+2
    d.rectangle((px,y-h,px+w-1,y),fill=OSC); d.line((px+w-1,y-h,px+w-1,y),fill=CL)
    for i in range(punta): 
        an=(w/2+1)*(1-i/punta); d.line((round(px+w/2-.5-an),y-h-1-i,round(px+w/2-.5+an),y-h-1-i),fill=(112,50,124,255))
    for wy in range(y-h+3,y-3,5): im.putpixel((px+w//2,wy),LUZ)
for px,w,h in ((214,7,8),(224,6,11),(232,8,7),(283,7,9),(293,8,12),(304,6,8),(313,7,7),(158,6,7),(168,7,8),(342,6,7),(351,7,8),(200,6,6)): casa(px,w,h)
torre(246,8,26,12); torre(268,8,26,12); torre(255,12,44,20)
d.line((261,suelo(261)-66,261,suelo(261)-60),fill=OSC); d.rectangle((262,suelo(261)-66,266,suelo(261)-64),fill=(255,196,90,255))
# pinos en la costa
for px in list(range(96,146,5))+list(range(376,424,5))+[185,192,322,330]:
    px+=int(rng.integers(-1,2)); y=suelo(px)+1; h=int(rng.integers(6,11))
    if y>=HOR+2: continue
    for i in range(h): 
        an=(i%4)*.7+i*.18; d.line((round(px-an),y-h+i,round(px+an),y-h+i),fill=(64,32,96,255))
im.save(os.path.join(S,'isla.png'),optimize=True)

# ---------------- primer plano: loma con pasto, flores, valla, farol y cerezo
a=vacia(); im=Image.fromarray(a.astype('uint8'),'RGBA'); d=ImageDraw.Draw(im)
alt=20+16*((x-W*.5)/(W*.5))**2+onda(W,31,[(3,3),(7,1.6),(17,.8)])
P=[(22,10,46),(32,15,62),(46,22,82),(74,34,108)]
for px in range(W):
    top=int(H-alt[px])
    for y in range(top,H):
        t=(y-top)+BAYER[y%4,px%4]*4; col=P[3] if t<1.2 else P[2] if t<6 else P[1] if t<15 else P[0]
        im.putpixel((px,y),(*col,255))
    if rng.random()<.6:
        for k in range(int(rng.integers(1,5))): im.putpixel((px,max(0,top-k)),(*P[2 if k<2 else 3],255))
sl=lambda px:int(H-alt[min(W-1,max(0,px))])
for _ in range(46):
    px=int(rng.integers(2,W-2)); y=sl(px)-int(rng.integers(2,5)); col=[(255,170,200,255),(255,214,120,255),(198,150,255,255)][int(rng.integers(0,3))]
    im.putpixel((px,y),col); im.putpixel((px+1,y),col); 
    for k in range(y+1,sl(px)+1): im.putpixel((px,k),(*P[2],255))
for px in range(330,W,17):
    d.rectangle((px,sl(px)-11,px+2,sl(px)+2),fill=(38,18,66,255)); d.line((px,sl(px)-11,px+2,sl(px)-11),fill=(120,58,120,255))
    if px+17<W:
        for k in (8,4): d.line((px+3,sl(px)-k,px+17,sl(px+17)-k),fill=(46,22,78,255))
def farol(px):
    y=sl(px); d.rectangle((px,y-26,px+1,y),fill=(30,14,54,255)); d.rectangle((px-2,y-33,px+3,y-27),fill=(255,206,110,255)); d.rectangle((px-1,y-32,px+2,y-29),fill=(255,244,196,255)); d.rectangle((px-3,y-35,px+4,y-34),fill=(30,14,54,255))
farol(322)
def cerezo(px,alto,rad,sem):
    r=np.random.default_rng(sem); y=sl(px)
    for i in range(alto):
        w=5-i*2.4/alto; ox=math.sin(i/alto*2.2)*5; d.line((round(px+ox-w/2),y-i+2,round(px+ox+w/2),y-i+2),fill=(34,15,56,255))
    cx,cy=px+4,y-alto-rad*.3
    for lado in (-1,1):
        for i in range(int(rad*.7)): d.line((round(px+3+lado*i),round(y-alto*.72-i*.75),round(px+4+lado*i),round(y-alto*.72-i*.75)+1),fill=(34,15,56,255))
    # copas grandes bien juntas y, encima, ramilletes chicos que rompen el borde
    copas=[(0,-.25,.72),(-.75,.0,.55),(.75,.02,.55),(-.35,-.45,.5),(.42,-.5,.5),(-1.15,.22,.36),(1.15,.24,.36),(0,.18,.5)]
    m={}
    def pon(bx,by,br,peso):
        for yy in range(int(by-br),int(by+br)+1):
            for xx in range(int(bx-br*1.15),int(bx+br*1.15)+1):
                if ((xx-bx)/1.15)**2+(yy-by)**2<=br*br and 0<=xx<W and 0<=yy<H:
                    m[(xx,yy)]=(by-yy)/br*peso+(cy-yy)/rad*.62-(xx-cx)/rad*.12*(1 if px>W/2 else -1)
    for ox,oy,q in copas: pon(cx+ox*rad,cy+oy*rad,q*rad,.45)
    for _ in range(int(rad*4.2)):
        ox,oy,q=copas[int(r.integers(0,len(copas)))]; an=r.uniform(0,6.28); f=r.uniform(.35,1.04)
        pon(cx+ox*rad+math.cos(an)*q*rad*1.15*f,cy+oy*rad+math.sin(an)*q*rad*f,r.uniform(1.6,3.8),.42)
    T=[(78,30,96),(122,46,120),(178,70,140),(230,118,166),(255,170,196),(255,212,218)]
    for (xx,yy),v in m.items():
        i=int(min(5,max(0,2.6+v*2.3+(BAYER[yy%4,xx%4]-.5)*.55))); im.putpixel((xx,yy),(*T[i],255))
    for _ in range(int(rad*1.1)):
        xx=int(cx+r.uniform(-1.5,1.5)*rad); yy=int(r.uniform(cy+rad*.7,y+1))
        if 0<=xx<W and yy<H: im.putpixel((xx,yy),(255,176,200,255))
cerezo(454,52,40,5); cerezo(14,34,30,8)
im.save(os.path.join(S,'loma.png'),optimize=True)
print({f:os.path.getsize(os.path.join(S,f)) for f in os.listdir(S)})
