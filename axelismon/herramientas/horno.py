"""La flecha y la llama del horno sin recuadro de fondo, para que sirvan en cualquier estilo. uso: horno.py <estilo_axelis/assets/minecraft/textures/gui/sprites/container>"""
import json, os, sys
from PIL import Image
G=json.load(open(os.path.join(os.path.dirname(os.path.abspath(__file__)),'geometria.json')))['furnace']; S=sys.argv[1]
px=[(x,y) for f in G['formas'] for x,y,c in f['px'] if c=='s']
def saca(x0,y0,w,h,color):
    im=Image.new('RGBA',(w,h))
    for x,y in px:
        if x0<=x<x0+w and y0<=y<y0+h: im.putpixel((x-x0,y-y0),color((y-y0)/h))
    return im
m=lambda a,b,t: tuple(int(a[i]+(b[i]-a[i])*t) for i in range(3))+(255,)
fl=saca(79,34,24,17,lambda t:m((255,255,255),(214,226,240),t)); ll=saca(56,36,14,14,lambda t:m((255,236,130),(255,120,40),t))
for n in ('furnace','blast_furnace','smoker'):
    os.makedirs(os.path.join(S,n),exist_ok=True); fl.crop((0,0,24,16)).save(os.path.join(S,n,'burn_progress.png')); ll.save(os.path.join(S,n,'lit_progress.png'))
print(fl.getbbox(),ll.getbbox())
