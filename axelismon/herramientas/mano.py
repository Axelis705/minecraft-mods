"""La mano de la isla: modelo, textura y animación en un solo lugar.
Escribe assets/axelismon/mano.json, textures/entity/mano.png y mano_brillo.png. Con --ver dibuja cuadros de muestra (sin abrir el juego).
Ejes: +X hacia el portal, +Y arriba, +Z hacia quien mira (la palma). Unidades = bloques."""
import json,math,os,sys,random
import numpy as np
from PIL import Image,ImageDraw
AQUI=os.path.dirname(os.path.abspath(__file__)); RES=os.path.join(AQUI,'../src/main/resources/assets/axelismon')
D=16 # píxeles por bloque
H=[] # huesos: nombre, padre, pivote, cajas (nombre, x0,y0,z0,x1,y1,z1, material)
def h(n,p,piv,*c): H.append(dict(n=n,p=p,piv=piv,c=c))
h('brazo',None,(0,0,0),('brazo',-1.25,-7,-.95,1.25,2.3,.95,'piedra'),('pulsera',-1.5,.9,-1.2,1.5,1.9,1.2,'oro'))
h('palma','brazo',(0,2.2,0),('palma',-1.95,0,-.75,1.95,3.65,.75,'dorso'),('monte',-1.85,.25,.7,-.35,2.1,1.1,'piedra'),('canto',.55,.25,.7,1.85,2.3,1.0,'piedra'))
def dedo(n,x,y,l,g=.97):
    a,b,c=l;w=g/2
    h(n+'1','palma',(x,y,0),(n+'1',-w,-.3,-.5,w,a,.5,'dedo'))
    h(n+'2',n+'1',(0,a-.05,0),(n+'2',-w+.03,-.2,-.47,w-.03,b,.47,'dedo'))
    h(n+'3',n+'2',(0,b-.05,0),(n+'3',-w+.06,-.18,-.44,w-.06,c,.44,'punta'))
dedo('indice',-1.47,3.5,(1.3,1.0,.9)); dedo('medio',-.49,3.62,(1.4,1.05,.95)); dedo('anular',.49,3.52,(1.3,1.0,.9)); dedo('menique',1.45,3.3,(1.0,.8,.8),.9)
h('pulgar1','palma',(-1.55,.95,.25),('pulgar1',-.6,-.4,-.55,.6,1.3,.6,'dedo'))
h('pulgar2','pulgar1',(0,1.25,0),('pulgar2',-.55,-.25,-.5,.55,1.05,.55,'dedo'))
h('pulgar3','pulgar2',(0,1.0,0),('pulgar3',-.51,-.2,-.46,.51,.95,.51,'punta'))

# ---------------------------------------------------------------- textura
random.seed(7); rs=np.random.RandomState(7)
caras={} ; rect=[]
for b in H:
    for c in b['c']:
        n,x0,y0,z0,x1,y1,z1,m=c; w,al,p=[max(2,round(v*D)) for v in(x1-x0,y1-y0,z1-z0)]
        for f,(a,q) in dict(E=(p,al),O=(p,al),N=(w,al),S=(w,al),A=(w,p),B=(w,p)).items(): rect.append((q,a,n,f,m))
rect.sort(reverse=True); T=512; x=y=fila=0; pos={}
for q,a,n,f,m in rect:
    if x+a+2>T: x=0;y+=fila+2;fila=0
    pos[n,f]=(x,y,a,q,m); x+=a+2; fila=max(fila,q)
assert y+fila<=T,(y,fila)
def ruido(w,h_,e):
    g=rs.rand(max(2,h_//e+2),max(2,w//e+2)); return np.asarray(Image.fromarray((g*255).astype('uint8')).resize((w,h_),Image.BILINEAR),float)/255-.5
BASE={'piedra':(168,160,154),'dorso':(168,160,154),'dedo':(176,168,160),'punta':(182,174,166),'oro':(240,184,66)}
tex=np.zeros((T,T,4),float); glow=np.zeros((T,T,4),float)
for (n,f),(px,py,w,q,m) in pos.items():
    base=np.array(BASE[m],float); im=np.zeros((q,w,3))+base
    s=ruido(w,q,7)*26+ruido(w,q,3)*20+(rs.rand(q,w)-.5)*12
    s=np.round(s/7)*7 # pocos tonos, como pixel art
    im+=s[...,None]
    Y,X=np.mgrid[0:q,0:w]; borde=np.minimum.reduce([X,Y,w-1-X,q-1-Y])
    if m!='oro':
        im[(Y==0)|(X==0)]+=30; im[(Y==q-1)|(X==w-1)]-=38; im[(borde==1)&((Y==1)|(X==1))]+=10
        # grietas
        for _ in range(max(0,(w*q)//520)):
            cx,cy=random.randrange(w),random.randrange(q)
            for _ in range(random.randint(5,12)):
                if 0<=cx<w and 0<=cy<q:
                    im[cy,cx]-=42
                    if cy+1<q: im[cy+1,cx]+=12
                cx+=random.choice((-1,0,1));cy+=random.choice((0,1,1))
        # musgo: más arriba y en el dorso (cara N), casi nada en la palma
        cant={'N':.66,'A':.85,'E':.46,'O':.46,'S':.24,'B':.1}[f]
        mus=ruido(w,q,6)+ruido(w,q,3)*.6+.5-(Y/q)*.9
        lim=1-cant
        z=mus>lim*.95
        ver=np.array((104,160,62),float)+(ruido(w,q,2)*46+(rs.rand(q,w)-.5)*26)[...,None]*np.array((1,1,.7))
        im[z]=ver[z]
        bajo=np.roll(z,1,0)&~z; bajo[0]=False; im[bajo]-=26
        # florecitas
        if f in 'NA' and m in('dorso','dedo'):
            for _ in range(w*q//700+1):
                cx,cy=random.randint(2,max(2,w-3)),random.randint(2,max(2,q-3))
                if 1<cx<w-2 and 1<cy<q-2 and z[cy,cx]:
                    col=random.choice(((250,246,240),(247,178,206),(255,214,92)))
                    for dx,dy in((1,0),(-1,0),(0,1),(0,-1)): im[cy+dy,cx+dx]=col
                    im[cy,cx]=(240,176,40) if col[2]>150 else (250,250,250)
        if m=='punta' and f=='N': # uña de cristal
            u0,u1,v0,v1=3,w-3,2,int(q*.55); im[v0:v1,u0:u1]=np.array((170,120,226))+(rs.rand(v1-v0,u1-u0)-.5)[...,None]*18
            im[v0,u0:u1]=(214,178,250); im[v0:v1,u0]=(204,164,246); im[v1-1,u0:u1]=(112,70,170)
        if m=='dorso' and f=='S': # líneas de la palma
            for a0,b0,a1,b1 in((.12,.42,.88,.30),(.14,.56,.84,.52),(.30,.98,.40,.45)):
                for t in np.linspace(0,1,80):
                    cx=int((a0+(a1-a0)*t)*w);cy=int((b0+(b1-b0)*t+.05*math.sin(t*3.1))*q)
                    if 0<=cx<w and 0<=cy<q-1: im[cy,cx]-=40; im[cy+1,cx]+=14
    else:
        im+=np.where(Y<2,34,0)[...,None]; im-=np.where(Y>=q-2,56,0)[...,None]; im[(Y==3)|(Y==q-4)]-=44
        for k in range(4,w-3,8): im[q//2-1:q//2+1,k:k+2]=(146,86,206)
        if f in 'NS': # el diamante de Axelis
            cx,cy,r=w//2,q//2,6
            d=np.abs(X-cx+.5)+np.abs(Y-cy+.5); im[d<=r+1]=(120,74,22); z=d<=r; im[z]=(150,88,214); im[(d<=r)&(Y<cy)&(X<cx)]=(196,148,244)
            g=np.zeros((q,w,4)); g[z]=(150,90,220,255); glow[py:py+q,px:px+w]=g
    # runas que brillan en el dorso
    if m=='dorso' and f=='N':
        A=Image.new('L',(w,q),0); d=ImageDraw.Draw(A); c=w//2; o=q//2
        d.line([(c-10,o+13),(c-1,o-14),(c+1,o-14),(c+10,o+13)],fill=255,width=2); d.line([(c-6,o+4),(c+6,o+4)],fill=255,width=2)
        d.polygon([(c,o-24),(c+4,o-19),(c,o-14),(c-4,o-19)],fill=255); z=np.asarray(A)>99
        im[z]=(206,160,255); g=np.zeros((q,w,4)); g[z]=(170,96,255,255); glow[py:py+q,px:px+w]=g
    tex[py:py+q,px:px+w,:3]=np.clip(im,0,255); tex[py:py+q,px:px+w,3]=255
os.makedirs(RES+'/textures/entity',exist_ok=True)
tex=tex.astype('uint8');glow=glow.astype('uint8')
Image.fromarray(tex).save(RES+'/textures/entity/mano.png',optimize=True); Image.fromarray(glow).save(RES+'/textures/entity/mano_brillo.png',optimize=True)

# ---------------------------------------------------------------- animación: cuadros [tick, x, y, z] (grados); entre cuadros se suaviza
GOLPE=158; FIN=246
P={} # pista por hueso
def k(b,*q): P.setdefault(b,[]).extend(q)
def pose(t,**r):
    for b,v in r.items(): k(b,(t,)+tuple(v))
def dedos(t,**v): # v: nombre=(c1,c2,c3[,abre])
    for n,c in v.items():
        k(n+'1',(t,c[0],0,c[3] if len(c)>3 else 0)); k(n+'2',(t,c[1],0,0)); k(n+'3',(t,c[2],0,0))
def pulgar(t,a,b,c): k('pulgar1',(t,)+a); k('pulgar2',(t,b,0,0)); k('pulgar3',(t,c,0,0))
ABIERTA=dict(indice=(4,4,4,9),medio=(2,3,3,2),anular=(4,4,4,-5),menique=(6,6,6,-13))
RELAJA=dict(indice=(18,22,14,6),medio=(20,24,16,2),anular=(24,26,18,-3),menique=(28,28,20,-8))
UNO=dict(indice=(0,2,2,0),medio=(88,98,62,0),anular=(90,98,62,0),menique=(88,96,60,0))
PINZA=dict(indice=(74,96,52,0),medio=(6,10,8,0),anular=(-6,8,8,-3),menique=(-16,6,8,-8))
SUELTA=dict(indice=(30,0,-3,0),medio=(2,8,6,2),anular=(-10,6,6,-5),menique=(-20,4,6,-12))
PUNO=dict(indice=(86,98,64,0),medio=(88,98,64,0),anular=(90,98,64,0),menique=(88,96,62,0))
# salir: y del suelo
S=[(0,-13),(14,-13),(24,-8.6),(27,-9.2),(34,1.1),(39,-.5),(44,0),(GOLPE+56,0),(GOLPE+62,.5),(GOLPE+74,-13),(FIN,-13)]
for t in(0,34): dedos(t,**RELAJA); pulgar(t,(10,0,34),12,10)
dedos(41,**ABIERTA); pulgar(41,(0,0,52),4,2); dedos(54,**ABIERTA); pulgar(54,(0,0,52),4,2)
dedos(64,**UNO); pulgar(64,(38,0,-34),34,34)
# no, no, no
no=[66,74,84,94,104,112]; ang=[0,20,-20,20,-20,0]
for t,a in zip(no,ang): pose(t,palma=(0,0,a)); 
for t,a in zip([66]+[v+2 for v in no[1:]],ang): k('indice2',(t,2,0,-a*.28)) ; k('indice3',(t,2,0,-a*.2))
for t in(0,64): pose(t,palma=(0,0,0),brazo=(0,0,0))
P['brazo'].append((30,6,-14,-4)); P['brazo'].append((44,0,0,0))
for t,a in zip(no,ang): pose(t,brazo=(0,a*.25,-a*.12))
dedos(112,**UNO); pulgar(112,(38,0,-34),34,34)
# se voltea hacia el portal y junta los dedos
pose(116,brazo=(0,0,0),palma=(0,0,0))
pose(130,brazo=(-6,86,0),palma=(44,0,0)); dedos(120,**ABIERTA); pulgar(120,(10,0,30),10,8)
dedos(134,**PINZA); pulgar(134,(52,0,-4),18,20)
pose(138,brazo=(-8,86,0),palma=(46,0,0))
# toma vuelo (tiembla)
pose(GOLPE-4,brazo=(-18,86,0),palma=(36,0,0))
for i,t in enumerate(range(142,GOLPE-4,2)): k('palma',(t,46-(t-138)*.55,(-1)**i*1.6,(-1)**i*1.2))
dedos(GOLPE-3,**{**PINZA,'indice':(80,100,56,0)}); pulgar(GOLPE-3,(54,0,-4),20,22)
pose(GOLPE,brazo=(13,86,0),palma=(48,0,0)); dedos(GOLPE,**SUELTA); pulgar(GOLPE,(8,0,26),6,4)
pose(GOLPE+5,brazo=(5,86,0),palma=(40,0,0)); dedos(GOLPE+5,**{**SUELTA,'indice':(26,8,6,0)})
pose(GOLPE+16,brazo=(0,86,0),palma=(40,0,0)); dedos(GOLPE+16,**{**SUELTA,'indice':(26,8,6,0)}); pulgar(GOLPE+16,(8,0,26),6,4)
# pulgar arriba
pose(GOLPE+27,brazo=(0,0,0),palma=(0,0,-88)); dedos(GOLPE+27,**PUNO); pulgar(GOLPE+27,(0,0,88),-4,-8)
pose(GOLPE+31,brazo=(0,0,4),palma=(0,0,-94)); pose(GOLPE+36,brazo=(0,0,0),palma=(0,0,-88)); pose(GOLPE+42,brazo=(0,0,3),palma=(0,0,-92)); pose(GOLPE+47,brazo=(0,0,0),palma=(0,0,-88))
for t in(GOLPE+56,FIN): pose(t,brazo=(0,0,0),palma=(0,0,-88)); dedos(t,**PUNO); pulgar(t,(0,0,88),-4,-8)
for b in P: P[b]=sorted({q[0]:q for q in P[b]}.values())
# cuánto baja la mano para pegarle a algo bajito (el portal del End): 0 a 1
APUNTA=[(116,0),(134,1),(GOLPE+16,1),(GOLPE+27,0)]
def cajas(b):
    out=[]
    for n,x0,y0,z0,x1,y1,z1,m in b['c']:
        out.append(dict(de=[x0,y0,z0],a=[x1,y1,z1],uv={f:[pos[n,f][0],pos[n,f][1],pos[n,f][2],pos[n,f][3]] for f in 'EONSAB'}))
    return out
json.dump(dict(textura=T,golpe=GOLPE,fin=FIN,huesos=[dict(nombre=b['n'],padre=b['p'],pivote=b['piv'],cajas=cajas(b),pista=[[round(v,2) for v in q] for q in P.get(b['n'],[])]) for b in H],
    sube=S,apunta=APUNTA),open(RES+'/mano.json','w'),separators=(',',':'))

# ---------------------------------------------------------------- muestra
def interp(q,t):
    if not q: return [0,0,0]
    if t<=q[0][0]: return list(q[0][1:])
    for a,b in zip(q,q[1:]):
        if t<=b[0]:
            u=(t-a[0])/(b[0]-a[0]); u=u if b[0]==GOLPE else u*u*(3-2*u); return [i+(j-i)*u for i,j in zip(a[1:],b[1:])]
    return list(q[-1][1:])
def R(e,g):
    c,s=math.cos(math.radians(g)),math.sin(math.radians(g)); m=np.eye(4)
    i,j={'x':(1,2),'y':(2,0),'z':(0,1)}[e]; m[i,i]=c;m[j,j]=c;m[i,j]=-s;m[j,i]=s; return m
def Tr(v): m=np.eye(4); m[:3,3]=v; return m
def quads(t):
    M={}; out=[]
    for b in H:
        r=interp(P.get(b['n'],[]),t); l=Tr(b['piv'])@R('y',r[1])@R('x',r[0])@R('z',r[2])
        M[b['n']]=m=(M[b['p']] if b['p'] else Tr((0,interp(S,t)[0],0)))@l
        for n,x0,y0,z0,x1,y1,z1,_ in b['c']:
            for f,v in dict(S=[(x0,y1,z1),(x1,y1,z1),(x1,y0,z1),(x0,y0,z1)],N=[(x1,y1,z0),(x0,y1,z0),(x0,y0,z0),(x1,y0,z0)],E=[(x1,y1,z1),(x1,y1,z0),(x1,y0,z0),(x1,y0,z1)],
                O=[(x0,y1,z0),(x0,y1,z1),(x0,y0,z1),(x0,y0,z0)],A=[(x0,y1,z0),(x1,y1,z0),(x1,y1,z1),(x0,y1,z1)],B=[(x0,y0,z1),(x1,y0,z1),(x1,y0,z0),(x0,y0,z0)]).items():
                out.append((np.array([(m@np.array(q+(1,)))[:3] for q in v]),pos[n,f][:4]))
    return out
def dibuja(t,W=430,A=400,ojo=(3.4,3.6,17),mira=(3.4,3.6,0),portal=True,mirar_suelo=True):
    im=np.zeros((A,W,3),float)+np.array((120,160,220)); zb=np.full((A,W),1e9)
    o=np.array(ojo,float); fz=np.array(mira,float)-o; fz/=np.linalg.norm(fz); rx=np.cross(fz,(0,1,0)); rx/=np.linalg.norm(rx); up=np.cross(rx,fz); foc=A*1.0
    tx=tex.astype(float)
    Q=[(q*ESC,uv,None) for q,uv in quads(t)]
    g=np.array([(-9,0,-9),(16,0,-9),(16,0,9),(-9,0,9)],float); Q.append((g,None,(96,142,66)))
    if portal and t<GOLPE:
        for (a,b,col) in [((DIST,0),(DIST+4,1),(30,22,46)),((DIST,4),(DIST+4,5),(30,22,46)),((DIST,1),(DIST+1,4),(30,22,46)),((DIST+3,1),(DIST+4,4),(30,22,46)),((DIST+1,1),(DIST+3,4),(128,52,190))]:
            for z in(-.5,.5): Q.append((np.array([(a[0],b[1],z),(b[0],b[1],z),(b[0],a[1],z),(a[0],a[1],z)],float),None,col))
    for v,uv,col in Q:
        c=np.stack([(v-o)@rx,(v-o)@up,(v-o)@fz],1)
        if (c[:,2]<.3).any(): continue
        sx=W/2+c[:,0]/c[:,2]*foc; sy=A/2-c[:,1]/c[:,2]*foc
        nn=np.cross(v[1]-v[0],v[3]-v[0]); nn/=np.linalg.norm(nn)+1e-9; luz=.62+.38*max(0,abs(nn@np.array((.25,.85,.46))))
        for tri in((0,1,2),(0,2,3)):
            X,Y=sx[list(tri)],sy[list(tri)]; x0,x1=int(max(0,X.min())),int(min(W-1,X.max()+1)); y0,y1=int(max(0,Y.min())),int(min(A-1,Y.max()+1))
            if x1<x0 or y1<y0: continue
            gx,gy=np.meshgrid(np.arange(x0,x1+1)+.5,np.arange(y0,y1+1)+.5); d=(Y[1]-Y[2])*(X[0]-X[2])+(X[2]-X[1])*(Y[0]-Y[2])
            if abs(d)<1e-6: continue
            a=((Y[1]-Y[2])*(gx-X[2])+(X[2]-X[1])*(gy-Y[2]))/d; b=((Y[2]-Y[0])*(gx-X[2])+(X[0]-X[2])*(gy-Y[2]))/d; e=1-a-b
            iz=np.array([1/c[i,2] for i in tri]); w=a*iz[0]+b*iz[1]+e*iz[2]; z=1/np.where(w==0,1e-9,w)
            sub=zb[y0:y1+1,x0:x1+1]; ok=(a>=-1e-4)&(b>=-1e-4)&(e>=-1e-4)&(z<sub)
            if not ok.any(): continue
            if uv:
                UV=np.array([(0,0),(1,0),(1,1),(0,1)],float)[list(tri)]
                u=(a*UV[0,0]*iz[0]+b*UV[1,0]*iz[1]+e*UV[2,0]*iz[2])*z; vv=(a*UV[0,1]*iz[0]+b*UV[1,1]*iz[1]+e*UV[2,1]*iz[2])*z
                cc=tx[np.clip(uv[1]+(vv*uv[3]).astype(int),uv[1],uv[1]+uv[3]-1),np.clip(uv[0]+(u*uv[2]).astype(int),uv[0],uv[0]+uv[2]-1)][...,:3]*luz
            else: cc=np.zeros(gx.shape+(3,))+np.array(col,float)
            sub[ok]=z[ok]; im[y0:y1+1,x0:x1+1][ok]=cc[ok]
    return Image.fromarray(np.clip(im,0,255).astype('uint8'))
ESC=.8; DIST=5.0
if '--ver' in sys.argv:
    ts=[28,36,48,64,74,84,122,130,136,146,154,GOLPE,GOLPE+6,GOLPE+27,GOLPE+36,GOLPE+66]
    hoja=Image.new('RGB',(4*434,4*404))
    for i,t in enumerate(ts):
        im=dibuja(t); ImageDraw.Draw(im).text((6,4),str(t),fill='white'); hoja.paste(im,((i%4)*434,(i//4)*404))
    hoja.save('/tmp/mano.png')
