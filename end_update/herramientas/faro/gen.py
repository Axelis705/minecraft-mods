"""Boceto en bloques de «El Faro y su Reflejo»: la misma torre hacia arriba (viva) y hacia abajo (muerta)."""
import numpy as np
R=100; N=2*R+1; H=256; W=128   # W: altura del mar de vidrio
v=np.zeros((H,N,N),np.uint8)
xx,zz=np.meshgrid(np.arange(-R,R+1),np.arange(-R,R+1),indexing='ij')
rr=np.hypot(xx,zz); an=np.arctan2(zz,xx)
rng=np.random.default_rng(7)
AIR,CLARO,CLARO2,HUECO,BRONCE,VERDE,OSC,OSC2,VID,V1,V2,V3,V4,LUZ,PIEDRA,PIEDRA2,CAD,M1,M2,M3,NEG,ORO=range(22)
def octo(x,z):
    a=np.abs(x);b=np.abs(z); return np.maximum(np.maximum(a,b),(a+b)*0.7071)
ruido=rng.random((H,N,N)).astype(np.float32)
def pon(y,m,c):
    if 0<=y<H: v[y][m]=c
def torre(cx,cz,perfil,h0,h1,arriba,ventanas=True,caras=8,chica=False):
    """perfil(t)->radio; h: altura desde el mar"""
    x=xx-cx;z=zz-cz;o=octo(x,z);a=np.arctan2(z,x)
    for h in range(h0,h1):
        t=(h-h0)/(h1-h0); r=perfil(h); y=W+h if arriba else W-h
        if not 0<=y<H: continue
        muro=(o<=r)&(o>r-2)
        n=ruido[y]
        piel=np.where(n<0.82,CLARO,CLARO2) if arriba else np.where(n<0.8,OSC,OSC2)
        v[y][muro]=piel[muro]
        # contrafuertes en las esquinas del octágono
        esq=np.abs(((a+np.pi/8)%(np.pi/4))-np.pi/8*1.0)
        ang=((a)%(np.pi/4))-np.pi/8       # 0 en la esquina
        lat=np.abs(ang)*o
        if not chica:
            c=(lat<1.6)&(o>r-1)&(o<=r+2.2+ (1.2 if h%26<4 else 0))
            v[y][c]=BRONCE if (h%26<2) else (HUECO if arriba else OSC2)
        # ventanales: ojivas altas en cada cara
        if ventanas:
            alto=26 if not chica else 14; k=h%alto; lado=((a+np.pi/8)%(np.pi/4))-np.pi/8; d=np.abs(np.tan(lado))*o*0.99
            w=r*0.40-1.9 if not chica else r*0.30
            sube=alto-6
            if 3<=k<alto-2:
                ww=w if k<sube-4 else w*np.sqrt(max(0,1-((k-(sube-4))/(alto-2-(sube-4)))**2))
                m=(d<=ww)&(o<=r-0.0)&(o>r-2)
                if ww>0.4:
                    tono=(np.floor(d/2)+k//3+np.floor((a+np.pi)/(np.pi/4))).astype(int)%4
                    col=np.array([V1,V2,V3,V4] if arriba else [M1,M2,M3,M1],np.uint8)[tono]
                    marco=(d>ww-1)|(k in(3,)) 
                    nerv=(np.abs(d)<0.5)&(w>2.5)|(k%8==0)
                    col=np.where(nerv,BRONCE if arriba else NEG,col)
                    if not arriba: 
                        roto=n>0.66; col=np.where(roto,AIR,col)
                    v[y][m]=col[m]
        if h%26==0 and not chica:
            c=(o<=r+1.6)&(o>r-2); v[y][c]=BRONCE if arriba else NEG
        if h%26==1 and not chica and arriba:
            c=(o<=r+1.6)&(o>r+0.4)&(((xx+zz)%3)==0); v[y][c]=ORO
def perfil(h):
    base=20-0.055*h
    for s in (26,52,78): base-= 1.7 if h>=s else 0
    return base+ (5*np.exp(-h/5.0))
for arriba in (True,False):
    torre(0,0,perfil,0,98,arriba)
    for i in range(4):
        a=np.pi/4+i*np.pi/2; cx,cz=round(np.cos(a)*34),round(np.sin(a)*34); alto=[62,50,56,44][i]
        torre(cx,cz,lambda h:6.2-(0.8 if h>28 else 0),0,alto,arriba,True,chica=True)
        x=xx-cx;z=zz-cz;o=octo(x,z)
        for h in range(alto,alto+26):   # aguja
            r=(1-(h-alto)/26)*7.4; y=W+h if arriba else W-h
            if 0<=y<H:
                m=(o<=r)&(o>r-1.5); 
                if not arriba: m&=ruido[y]>0.25
                v[y][m]=(VERDE if (h-alto)%6 else BRONCE) if arriba else OSC2
        # puente al cuerpo principal
        for s in np.arange(14,30,0.4):
            px,pz=np.cos(a)*s,np.sin(a)*s; arc=int(30+5*np.sin((s-14)/16*np.pi))
            m=(np.hypot(xx-px,zz-pz)<2.0)
            for q in (0,1):
                pon(W+arc-q if arriba else W-arc+q,m,CLARO2 if arriba else OSC2)
            mb=(np.hypot(xx-px,zz-pz)<2.0)&(np.hypot(xx-px,zz-pz)>1.2)
            pon(W+arc+1 if arriba else W-arc-1,mb,BRONCE if arriba else NEG)
    # arbotantes: ocho costillas que suben desde la orilla
    for i in range(8):
        a=i*np.pi/4
        if not arriba and i in (1,4): continue
        for s in np.linspace(0,1,260):
            d=60-42*s**1.0*(1) ; h=4+58*np.sin(s*np.pi/2)**0.8
            px,pz=np.cos(a)*d,np.sin(a)*d; g=2.3-1.0*s
            m=np.hypot(xx-px,zz-pz)<g
            if not arriba and (0.42<s<0.55 and i%3==0): continue
            for q in range(-2,2): pon(int(W+h+q) if arriba else int(W-h-q),m&(v[min(H-1,int(W+h+q)) if arriba else max(0,int(W-h-q))]==0),(HUECO if s%0.12>0.02 else BRONCE) if arriba else OSC2)
        # pináculo en el pie
        for h in range(0,30):
            r=3.4 if h<12 else 3.4*(1-(h-12)/18); m=octo(xx-np.cos(a)*61,zz-np.sin(a)*61)<=r
            pon(W+h if arriba else W-h,m,(CLARO if h<12 else VERDE) if arriba else OSC)
    # la linterna
    o=octo(xx,zz)
    for h in range(98,122):
        y=W+h if arriba else W-h
        if not 0<=y<H: continue
        if h<101: v[y][o<=14-(h-98)*0.6]=BRONCE if arriba else NEG
        else:
            r=10.5 if h<112 else 10.5*np.sqrt(max(0,1-((h-112)/10)**2))
            lat=np.abs(((an)%(np.pi/4))-np.pi/8)*o
            m=(o<=r)&(o>r-1.6)
            v[y][m&(lat<0.9)]=BRONCE if arriba else NEG
            m2=np.sqrt(xx**2+zz**2+(h-107)**2)<5.6
            v[y][m2]=LUZ if arriba else NEG
    for h in range(120,127):
        y=W+h if arriba else W-h
        if 0<=y<H: v[y][rr<=1.2]=ORO if arriba else NEG
# el mar de vidrio
borde=58+3*np.sin(an*5)+2.5*np.sin(an*11+1)
mar=rr<=borde
v[W][mar]=VID
v[W][mar&(np.abs(rr-46)<0.8)]=BRONCE; v[W][mar&(np.abs(rr-30)<0.8)]=BRONCE
ray=(np.abs(((an+np.pi/8)%(np.pi/4))-np.pi/8)*rr<0.7)&(rr>22)&mar; v[W][ray]=BRONCE
for q in (1,2,3):
    m=(rr<=borde+5)&(rr>borde-1+q*0.8); 
    for s in (1,-1): v[W+s*(q-1)][m]=np.where(ruido[W+s*q]<0.6,PIEDRA,PIEDRA2)[m]
m=(rr<=borde+5)&(rr>borde-0.5); v[W][m]=PIEDRA
# rocas sueltas alrededor
for i in range(34):
    a=rng.random()*2*np.pi; d=70+rng.random()*27; y0=W+rng.integers(-46,40); r=1.3+rng.random()**2*5.5
    cx,cz=np.cos(a)*d,np.sin(a)*d
    for h in range(-int(r*1.5),int(r*0.6)+1):
        rad=r*np.sqrt(max(0,1-(h/(r*1.5 if h<0 else r*0.6+0.01))**2)); y=int(y0+h)
        if 0<=y<H:
            m=np.hypot(xx-cx,zz-cz)+ruido[y]*1.4<=rad; v[y][m&(v[y]==0)]=np.where(ruido[y]<0.7,PIEDRA,PIEDRA2)[m&(v[y]==0)]
# la isla de abajo-lejos y las cadenas que la amarran
def cadena(p,q,cae=6):
    p=np.array(p,float);q=np.array(q,float);L=np.linalg.norm(q-p);n=int(L/5.0)
    for i in range(n):
        for j in range(26):
            f=(i+0.5)/n; c=p+(q-p)*f; c[1]-=cae*np.sin(f*np.pi); u=(q-p)/L; 
            lado=np.cross(u,[0,1,0]); lado/=np.linalg.norm(lado); arr=np.cross(lado,u)
            w=lado if i%2 else arr; t=j/26*2*np.pi; z=c+u*np.cos(t)*3.7+w*np.sin(t)*2.1
            X,Y,Z=int(round(z[0]))+R,int(round(z[1])),int(round(z[2]))+R
            for a in (0,1):
                for b in (0,1):
                    if 0<=X+a<N and 0<=Y<H and 0<=Z+b<N and v[Y,X+a,Z+b]==0: v[Y,X+a,Z+b]=CAD
for i,(a,y1,d1) in enumerate([(0.35,70,96),(1.9,168,92),(3.5,84,96),(5.0,176,90)]):
    fin=(np.cos(a)*d1,y1,np.sin(a)*d1); cadena((np.cos(a)*60,W+(3 if y1>W else -3),np.sin(a)*60),fin)
    r=9 if i==0 else 5
    for h in range(-int(r*1.3),4):
        rad=r*np.sqrt(max(0,1-(h/(r*1.3 if h<0 else 4))**2)); y=int(y1+h)
        if 0<=y<H:
            m=(np.hypot(xx-fin[0],zz-fin[2])+ruido[y]*2<=rad); v[y][m]=np.where(ruido[y]<0.7,PIEDRA,PIEDRA2)[m]
v.tofile('faro.bin'); print(v.shape,(v>0).sum())
