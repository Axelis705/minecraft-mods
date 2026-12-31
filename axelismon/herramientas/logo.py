"""La moneda con el logo oficial de Axelis (marca/logo.py), un archivo por cada tamaño de interfaz para que cada píxel caiga en su lugar.
uso: logo.py <textures/gui> <icon.png>"""
import sys, os
import numpy as np
from PIL import Image
S, ICONO = sys.argv[1:3]
A = [(50,4),(97,96),(73,96),(50,51),(27,96),(3,96)]
D = [(50,65),(59,75),(50,85),(41,75)]
def dentro(p, x, y):
    r = np.zeros(x.shape, bool); n = len(p); j = n-1
    for i in range(n):
        (xi,yi),(xj,yj) = p[i],p[j]
        if yi != yj: r ^= ((yi>y)!=(yj>y)) & (x < (xj-xi)*(y-yi)/(yj-yi)+xi)
        j = i
    return r
def m(a,b,t): return np.array(a,float)*(1-t[...,None])+np.array(b,float)*t[...,None]
def moneda(n, detalle):
    """n = lado en pixeles. Se calcula a 12x y se promedia; la mitad derecha es el espejo de la izquierda."""
    k = 12; N = n*k; c = (np.arange(N)+.5)/N*2-1; X,Y = np.meshgrid(c,c); R = np.hypot(X,Y); t = (Y+1)/2
    borde = .13 if not detalle else .06; oro = .13 if not detalle else .15
    col = m((255,226,128),(214,142,34),t)                               # aro dorado
    if detalle:
        brillo = np.clip(1-np.abs(R-.875)/.035,0,1)*(1-t); col += (np.array((255,250,214.))-col)*brillo[...,None]*.85
        surco = (R<.80)&(R>=.765); col[surco] = m((150,88,20),(108,58,14),t)[surco]
    r1 = 1-borde-oro if not detalle else .765
    cara = R<r1; col[cara] = m((150,76,226),(78,28,150),np.clip(t*1.1+R*.12-.06,0,1))[cara]
    col[(R>=1-borde)] = (74,36,12)                                       # contorno
    # la A: centrada a lo ancho; a lo alto, entre su caja y su centro visual
    h = r1*(1.32 if detalle else 1.48); u = 50+X/h*92; v = 57+Y/h*92
    if detalle:
        so = dentro(A,u,v-4.5)|dentro(D,u,v-4.5); col[so&cara] = (46,14,96)
    a = dentro(A,u,v)|(dentro(D,u,v) if detalle or n>=36 else False); col[a&cara] = (255,255,255)
    if detalle: col[a&cara] = m((255,255,255),(226,214,250),np.clip((t-.3)*1.6,0,1))[a&cara]
    al = (R<=1).astype(float)
    col = (col+col[:,::-1])/2; al = (al+al[:,::-1])/2
    f = lambda q: q.reshape(n,k,n,k,-1).mean((1,3))
    w = f(al[...,None]); rgb = f(col*al[...,None])/np.maximum(w,1e-6)
    rgb[w[...,0]<=0] = (74,36,12)                                        # lo transparente lleva el color del contorno: no deja orilla gris
    return Image.fromarray(np.clip(np.concatenate([rgb,w*255],2)+.5,0,255).astype('uint8'),'RGBA')
for e in range(1,7):
    moneda(12*e,False).save(os.path.join(S,f'moneda_{e}.png'),optimize=True)
    moneda(48*e,True).save(os.path.join(S,f'logo_{e}.png'),optimize=True)
moneda(128,True).save(ICONO,optimize=True)
for e in (3,): 
    a=np.asarray(moneda(48*e,True)); print('simétrico:',(a==a[:,::-1]).all())
