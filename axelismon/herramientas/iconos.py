"""La mano que invita a hacer clic y los iconos de las pestañas (mochila, misiones, facciones). uso: iconos.py <textures/gui>"""
import sys, os
from PIL import Image
S=sys.argv[1]
def dib(filas,pal,n):
    w=max(map(len,filas)); im=Image.new('RGBA',(w,len(filas)))
    for y,f in enumerate(filas):
        for x,c in enumerate(f):
            if c in pal: im.putpixel((x,y),pal[c]+(255,))
    im.save(os.path.join(S,n),optimize=True); return im
# mano que señala, contorno oscuro
dib(["....kk........","...kwwk.......","...kwwk.......","...kwwk.......","...kwwkkk.....","...kwwkwwkkk..","...kwwkwwkwwk.",".kkkwwkwwkwwkk","kwwkwwwwwwkwwk","kwwwwwwwwwwwwk",".kwwwwwwwwwwwk","..kwwwwwwwwwwk","..kwwwwwwwwwsk","...kwwwwwwwsk.","....kwwwwwssk.","....ksssssssk.",".....kkkkkkk.."],
    {'k':(28,16,48),'w':(255,255,255),'s':(206,196,226)},'mano.png')
dib(["....kkkkkkkk....","...krrrrrrrrk...","..krk......krk..","..kkkkkkkkkkkk..",".kaaaaaaaaaaaak.","kaallllllllllaak","kalllllllllllbbk","kalllllllllllbbk","kkkkkkkkkkkkkkkk","kabbbkyyyykbbbck","kabbbkyyyykbbbck","kabbbbkkkkbbbbck","kabbbbbbbbbbbbck","kabbbbbbbbbbbcck",".kcccccccccccck.","..kkkkkkkkkkkk.."],
    {'k':(40,20,12),'r':(120,70,34),'a':(226,140,70),'l':(214,120,54),'b':(186,94,40),'c':(136,62,28),'y':(255,220,110)},'ic_mochila.png')
dib(["..kkkkkkkkkkkk..",".kppppppppppqqk.",".kppppppppppkqqk","..kkppprrpppkkk.","...kppprrpppk...","...kppprrpppk...","...kppprrpppk...","...kppprrpppk...","...kppprrpppk...","...kppppppppk...","...kppprrpppk...","...kppprrpppk...",".kkkkkkkppppk...","kqqqqqqqkpppqk..","kqqqqqqqqkqqqk..",".kkkkkkkkkkkk..."],
    {'k':(62,36,18),'p':(255,240,204),'q':(226,196,142),'r':(224,58,52)},'ic_misiones.png')
dib(["kkkkkkkkkkkkkkk.","kbbbbbbkrrrrrrk.","kbllbbbkrrrrrrk.","kblbbbbkrrrrrrk.","kblbbbbkrrrrrrk.","kbbbbbbkrrrrrrk.","kbbbbbbkrrrrrrk.","kkkkkkkkkkkkkkk.","krrrrrrkbbbbbbk.","krrrrrrkbbbbbbk.","krrrrrrkbbbbbbk.",".krrrrrkbbbbbk..","..krrrrkbbbbk...","...krrrkbbbk....","....kkrkbkk.....","......kkk......."],
    {'k':(28,24,44),'b':(70,120,214),'l':(160,196,250),'r':(216,70,70)},'ic_facciones.png')
