"""Dibuja la tienda y el banco de CobbleDollars con el estilo de Axelis Studio.
Lee solo las medidas (qué zona es marco, casilla o ventana) de la pantalla original y pinta todo de nuevo.
uso: tienda.py <carpeta textures/gui de CobbleDollars> <carpeta de salida> <moneda.png>"""
import os, sys, random
from PIL import Image, ImageDraw
O, S, MONEDA = sys.argv[1:4]
BLANCO=(252,250,246,255); SOMBRA=(92,86,96,255); OSC=(52,48,58,255); CLARO=(255,255,255,255); N=(28,25,33,255)
def mez(a,b,t): return tuple(int(a[i]+(b[i]-a[i])*t) for i in range(3))+(255,)
moneda=Image.open(MONEDA).convert('RGBA')
def clases(im):
    W,H=im.size; m=[[' ']*W for _ in range(H)]
    for y in range(H):
        for x in range(W):
            r,g,b,a=im.getpixel((x,y))
            if a<128: c=' '
            elif r==g==b: c={47:'v',75:'s',89:'s',103:'m',141:'M',0:'n'}.get(r,'e')
            else: c='p' if b>r+30 else 'e'
            m[y][x]=c
    return m
def limpiar(m):
    """Los puntitos de adorno del marco original no se copian."""
    H=len(m);W=len(m[0]);visto=set()
    for y in range(H):
        for x in range(W):
            if m[y][x]!='s' or (x,y) in visto: continue
            pila=[(x,y)];visto.add((x,y));g=[]
            while pila:
                a,b=pila.pop();g.append((a,b))
                for dx,dy in((1,0),(-1,0),(0,1),(0,-1)):
                    p=(a+dx,b+dy)
                    if 0<=p[0]<W and 0<=p[1]<H and p not in visto and m[p[1]][p[0]]=='s': visto.add(p);pila.append(p)
            if len(g)<=6:
                for a,b in g: m[b][a]='m'
def pinta(im,claro=True,placa=None):
    """placa(x,y): los letreros con letras blancas encima van en morado grisáceo para que se lean."""
    m=clases(im); limpiar(m); H=len(m);W=len(m[0]); o=Image.new('RGBA',(W,H)); rnd=random.Random(7)
    def k(x,y): return m[y][x] if 0<=x<W and 0<=y<H else ' '
    marco='mM'
    for y in range(H):
        for x in range(W):
            c=m[y][x]
            if c==' ': continue
            if c in 'ep': c='v'
            if c in marco:
                p=mez((210,207,203),(188,184,180),y/H)
                if rnd.random()<.11: q=rnd.choice((-5,-3,3,4)); p=(p[0]+q,p[1]+q,p[2]+q,255)
                pl=placa and placa(x,y)
                if pl: p=mez((104,96,120),(84,77,99),y/H)
                fuera=lambda dx,dy: k(x+dx,y+dy) in ' vne' or k(x+dx,y+dy)=='p'
                if fuera(-1,0) or fuera(0,-1): p=(150,142,168,255) if pl else BLANCO
                if fuera(1,0) or fuera(0,1): p=(58,52,70,255) if pl else SOMBRA
            elif c in 'sn':
                p=mez((74,68,86),(58,53,68),y/H) if not claro else (133,129,140,255)
                if c=='n': p=mez((38,35,44),(20,18,24),y/H)
                es=lambda dx,dy: k(x+dx,y+dy) not in 'sn'
                if es(-1,0) or es(0,-1): p=OSC
                elif es(1,0) or es(0,1): p=CLARO if claro else (120,112,134,255)
            else:
                p=(30,26,37,255)
                if k(x-1,y) in marco or k(x,y-1) in marco: p=(18,15,23,255)
            o.putpixel((x,y),p)
    return o,m
def simbolo(o,im):
    """Donde estaba el símbolo de la moneda original va la Axelis Coin."""
    xs=[(x,y) for y in range(im.height) for x in range(im.width) if im.getpixel((x,y))[3]>128 and im.getpixel((x,y))[0]>=150 and len(set(im.getpixel((x,y))[:3]))==1]
    if not xs: return
    x0=min(x for x,_ in xs);x1=max(x for x,_ in xs);y0=min(y for _,y in xs);y1=max(y for _,y in xs)
    t=11; c=moneda.resize((t,t),Image.LANCZOS if moneda.width>16 else 0); o.paste(c,((x0+x1+1-t)//2,(y0+y1+1-t)//2+0),c)
def guarda(o,n):
    p=os.path.join(S,n); os.makedirs(os.path.dirname(p),exist_ok=True); o.save(p)
def abre(n): return Image.open(os.path.join(O,n)).convert('RGBA')
for n in ('shop/shop_base.png','bank/bank_base.png'):
    im=abre(n); o,m=pinta(im,True,(lambda x,y: 2<x<89 and 76<y<88) if n.startswith('shop') else None)
    if n.startswith('shop'):
        # los letreros de arriba (Categorías / Ofertas) y la cantidad llevan letras blancas: fondo oscuro
        d,_=pinta(im,False)
        for (a,b,c,e) in ((94,2,170,15),(172,2,251,15),(37,60,92,76)): o.paste(d.crop((a,b,c,e)),(a,b))
        sub=im.crop((0,70,92,92)); t=o.crop((0,70,92,92)); simbolo(t,sub); o.paste(t,(0,70))
    guarda(o,n)
im=abre('cobbledollars_background.png'); o,_=pinta(im,True,lambda x,y:True); sub=im.crop((32,0,54,14)); q=o.crop((32,0,54,14)); simbolo(q,sub); o.paste(q,(32,0)); guarda(o,'cobbledollars_background.png')
def boton(n):
    im=abre(n); W,H=im.size; h=H//3; o=Image.new('RGBA',(W,H))
    est=[((150,146,158),(118,113,127),(205,201,212),(74,69,82)),((150,118,214),(112,80,178),(206,184,250),(70,44,120)),((84,80,92),(72,68,80),(98,94,106),(52,48,58))]
    for i,(a,b,l,s) in enumerate(est):
        y0=i*h
        for y in range(h):
            for x in range(W):
                if im.getpixel((x,y0+y))[3]<128: continue
                p=mez(a,b,y/h)
                if x in(0,W-1) or y in(0,h-1): p=N
                elif x==1 or y==1: p=l+(255,)
                elif x==W-2 or y==h-2: p=s+(255,)
                o.putpixel((x,y0+y),p)
    guarda(o,n)
boton('shop/buy_button.png'); boton('shop/bank_button.png')
def tinte(n,tabla):
    im=abre(n); o=Image.new('RGBA',im.size)
    for y in range(im.height):
        for x in range(im.width):
            r,g,b,a=im.getpixel((x,y))
            if a>0: o.putpixel((x,y),min(tabla,key=lambda t:abs(t[0]-(r+g+b)//3))[1]+(a,))
    guarda(o,n)
for n in ('shop/category_background.png','shop/category_background_short.png','shop/offer_background.png'):
    im=abre(n); W,H=im.size; o=Image.new('RGBA',im.size)
    for y in range(H):
        for x in range(W):
            if im.getpixel((x,y))[3]: o.putpixel((x,y),mez((76,69,92),(60,54,74),y/H) if 0<y<H-1 else ((96,88,114,255) if y==0 else (44,39,55,255)))
    guarda(o,n)
for n in ('shop/category_outline.png','shop/category_outline_short.png'):
    tinte(n,[(47,(30,26,37)),(75,(76,69,92)),(103,(166,128,236)),(141,(196,164,255)),(255,(255,214,102))])
tinte('shop/offer_outline.png',[(47,(120,84,20)),(255,(255,209,92))])
im=abre('shop/stock.png'); o,_=pinta(im,False,lambda x,y:True); guarda(o,'shop/stock.png')
print('listo')
