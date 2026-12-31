"""La pared de la cúpula: panal de energía que se repite (64x64). Blanco: el color lo pone cada zona."""
import os,math
from PIL import Image
D=os.path.join(os.path.dirname(os.path.abspath(__file__)),'../src/main/resources/assets/axelismon/textures/entity/cupula.png')
N=64; im=Image.new('RGBA',(N,N)); W,H=32,64/2 # dos columnas y dos filas de hexágonos por mosaico
C=[(x*W+(y%2)*W/2,y*H*.75*4/3) for y in range(-1,4) for x in range(-1,4)]
def d(px,py,c):
    x=abs(px-c[0]);y=abs(py-c[1])*.92
    return max(x,x*.5+y*.866)
for y in range(N):
    for x in range(N):
        v=sorted(d(x+.5,y+.5,c) for c in C); b=v[1]-v[0]
        a=235 if b<1.6 else 120 if b<3.2 else 26+int(26*max(0,1-v[0]/16))
        im.putpixel((x,y),(255,255,255,a))
im.save(D,optimize=True)
