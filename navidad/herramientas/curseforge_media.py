# Arma las imágenes para CurseForge: hojas de recetas (recortes de la mesa de trabajo del juego) y un collage de ropa.
import json, os, random
from PIL import Image, ImageDraw, ImageFont, ImageFilter
SRC='/home/claude/cf/todo/'; OUT='/home/claude/cf/out/'
NAV='/home/claude/nav-main/navidad/src/main/resources/'
L=json.load(open(NAV+'assets/navidad/lang/en_us.json',encoding='utf-8'))
B=lambda s:ImageFont.truetype('/usr/share/fonts/truetype/google-fonts/Poppins-Bold.ttf',s)
Lt=lambda s:ImageFont.truetype('/usr/share/fonts/truetype/google-fonts/Poppins-Light.ttf',s)
M=lambda s:ImageFont.truetype('/usr/share/fonts/truetype/google-fonts/Poppins-Medium.ttf',s) if os.path.exists('/usr/share/fonts/truetype/google-fonts/Poppins-Medium.ttf') else B(s)
W,H=1920,1080

def fondo(semilla):
    im=Image.new('RGB',(W,H))
    px=im.load()
    for y in range(H):
        t=y/H
        c=(int(14+10*t),int(46-18*t),int(34-10*t))
        for x in range(W): px[x,y]=c
    d=ImageDraw.Draw(im,'RGBA')
    r=random.Random(semilla)
    for _ in range(170):
        x,y,s=r.uniform(0,W),r.uniform(0,H),r.choice((2,2,3,3,4,6))
        d.ellipse([x,y,x+s,y+s],fill=(255,255,255,r.randint(25,90)))
    return im

def cabecera(im,titulo,sub):
    d=ImageDraw.Draw(im)
    d.text((60,36),'AXELIS CHRISTMAS',font=B(30),fill=(226,58,62))
    d.text((60,74),titulo,font=B(58),fill=(255,255,255))
    if sub: d.text((62,150),sub,font=Lt(26),fill=(200,214,206))
    d.rectangle([60,194,W-60,197],fill=(226,58,62))

def nombre(receta):
    r=json.load(open(NAV+'data/navidad/recipes/%s.json'%receta))['result']
    i=r['item'].split(':')[1]
    n=L.get('item.navidad.'+i) or L.get('block.navidad.'+i) or i
    return n+(' ×%d'%r['count'] if r.get('count',1)>1 else '')

# De la foto de 1280x720 se toman la rejilla, la flecha y el resultado, y se juntan un poco (así caben cinco por renglón)
PARTES=((454,632),(638,718),(726,816)); Y0,Y1=152,328
CAJA=(0,Y0,sum(b-a for a,b in PARTES),Y1)
def recorte(receta):
    foto=Image.open(SRC+'navidad_recetas_receta_%s.png'%receta).convert('RGB')
    im=Image.new('RGB',(CAJA[2],Y1-Y0),(198,198,198)); x=0
    for a,b in PARTES:
        im.paste(foto.crop((a,Y0,b,Y1)),(x,0)); x+=b-a
    return im

def tarjeta(im,x,y,pic,texto):
    d=ImageDraw.Draw(im,'RGBA')
    w,h=pic.size
    d.rounded_rectangle([x-8,y-44,x+w+8,y+h+8],10,fill=(8,22,16,235),outline=(226,58,62,255),width=2)
    f=M(22)
    while d.textlength(texto,font=f)>w-8 and f.size>14: f=M(f.size-1)
    d.text((x+w/2,y-24),texto,font=f,fill=(255,255,255),anchor='mm')
    im.paste(pic,(x,y))

def hoja(archivo,titulo,sub,recetas,cols=5,semilla=1):
    im=fondo(semilla); cabecera(im,titulo,sub)
    w,h=CAJA[2]-CAJA[0],CAJA[3]-CAJA[1]
    filas=(len(recetas)+cols-1)//cols
    paso_x=(W-120-w)//(cols-1) if cols>1 else 0
    alto=h+84
    y0=236+max(0,(H-250-filas*alto)//2)+44
    for i,r in enumerate(recetas):
        fila=i//cols
        en_fila=min(cols,len(recetas)-fila*cols)
        x0=60+((cols-en_fila)*paso_x)//2
        tarjeta(im,x0+(i%cols)*paso_x,y0+fila*alto,recorte(r),nombre(r))
    im.save(OUT+archivo); print(archivo,len(recetas))

hoja('recipes_1_tree_and_ornaments.png','Crafting recipes · Tree & ornaments','Decorate your own Christmas pine: the prettier it is, the better the gifts Santa leaves under it.',
     ['arbol_pino_navidad','arbol_libro_navidad','arbol_estrella','arbol_luces','arbol_guirnalda','arbol_esfera_roja','arbol_esfera_azul','arbol_esfera_dorada','arbol_baston','arbol_mono',
      'arbol_campanita','arbol_copo','arbol_galleta','arbol_pina'],semilla=1)
hoja('recipes_2_gadgets_and_party.png','Crafting recipes · Gadgets, toys & party','Snow Blaster with its backpack tank, a nutcracker that guards your tree, sleds, skates, piñatas and more.',
     ['arbol_lanzanieves','arbol_tanque_nieve','arbol_cascanueces','campanita_santa','farol_nochebuena','trineo_madera','patines','caja_musica','buzon_santa','caja_regalo',
      'calendario_adviento','bengala','pinata','palo_pinata','venda'],semilla=2)
hoja('recipes_3_clothes.png','Crafting recipes · Clothes','Hats, sweaters, scarf, earmuffs and the full Santa suit. They show on top of your skin.',
     ['gorro_santa','gorro_duende','cuernos_reno','orejeras','bufanda','sueter_reno','sueter_pinos','sueter_copos','traje_santa'],semilla=3)
hoja('recipes_4_food_and_drinks.png','Crafting recipes · Food & drinks','Christmas treats, and hot drinks that take the cold away.',
     ['galleta_jengibre','baston_caramelo','dulce','tamal','bunuelo','pavo_navideno','rosca_reyes','uvas','chocolate_caliente','ponche','ponche_manzana','champurrado'],cols=4,semilla=4)

# ---- los bloques de decoración: la caja de adornos, el cortapiedras y la galería
im=fondo(5); cabecera(im,'72 decoration blocks','Craft a Box of decorations, then pick any decoration in a stonecutter.')
tarjeta(im,60+8,300,recorte('caja_adornos'),nombre('caja_adornos'))
corta=Image.open(SRC+'navidad_recetas_receta_cortapiedras.png').convert('RGB').crop((392,150,884,328))
tarjeta(im,60+8,300+176+96,corta,'Stonecutter: one box = one decoration')
gal=Image.open(SRC+'navidad_galeria_2.png').convert('RGB')
gw=W-60-(60+8+492+50); gh=int(gw*720/1280)
gal=gal.resize((gw,gh),Image.LANCZOS)
x=60+8+492+50; y=256+(H-256-gh)//2-10
d=ImageDraw.Draw(im,'RGBA'); d.rounded_rectangle([x-8,y-8,x+gw+8,y+gh+8],10,fill=(8,22,16,235),outline=(226,58,62,255),width=2)
im.paste(gal,(x,y)); im.save(OUT+'recipes_5_decoration_blocks.png'); print('deco')

# ---- la ropa: seis fotos en una
im=fondo(6); cabecera(im,'Christmas clothes','Santa suit, elf hat, reindeer antlers, sweaters, scarf and earmuffs.')
fotos=['ropa_santa','ropa_reno_gorro','ropa_pinos_duende','ropa_copos_cuernos','ropa_bufanda_orejeras','ropa_lado']
tw=(W-120-5*16)//6
for i,f in enumerate(fotos):
    p=Image.open(SRC+'navidad_%s.png'%f).convert('RGB').crop((470,180,810,700))
    th=int(tw*p.size[1]/p.size[0]); p=p.resize((tw,th),Image.LANCZOS)
    x=60+i*(tw+16); y=236+(H-256-th)//2
    d=ImageDraw.Draw(im,'RGBA'); d.rounded_rectangle([x-5,y-5,x+tw+5,y+th+5],8,outline=(226,58,62,255),width=3)
    im.paste(p,(x,y))
im.save(OUT+'clothes.png'); print('ropa')
