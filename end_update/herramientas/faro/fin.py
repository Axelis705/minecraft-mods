
import sys,numpy as np,cv2
W,H,f,o=int(sys.argv[1]),int(sys.argv[2]),sys.argv[3],sys.argv[4]
cam=np.array(list(map(float,sys.argv[5].split(','))));tar=np.array(list(map(float,sys.argv[6].split(','))));fov=float(sys.argv[7])
a=np.fromfile(f,np.float32).reshape(H,W,6);c=a[...,:3].copy();e=a[...,3:]
s=W/700; rng=np.random.default_rng(3)
F=tar-cam;F/=np.linalg.norm(F);R=np.array([-F[2],0,F[0]]);R/=np.linalg.norm(R);U=np.cross(R,F);k=np.tan(np.radians(fov)/2)
def pr(p):
    d=np.array(p,float)-cam;z=d@F;return np.array([(d@R/z/(k*W/H)+1)/2*W,(1-d@U/z/k)/2*H])
cielo=(c.sum(-1)<0.10)
st=np.zeros((H,W,3),np.float32)
for i in range(420):
    x,y=rng.integers(0,W),rng.integers(0,H);q=rng.random()**3
    cv2.circle(st,(int(x),int(y)),max(1,int(s*(.4+q*.5))),(np.array([.8,.7,1.])*(.05+.5*q)).tolist(),-1,cv2.LINE_AA)
c+=st*cielo[...,None]
# el haz del faro
haz=np.zeros((H,W),np.float32);O=pr((100.5,235,100.5))
for an,fu in ((-0.55,1.0),(-0.55+np.pi,.75)):
    d=np.array([np.cos(an),0.03,np.sin(an)]);l=np.array([-d[2],0,d[0]])
    for t in np.linspace(0,1,46):
        w=1-abs(t-.5)*2; A=pr(np.array([100.5,235,100.5])+d*7); 
        v=np.array([0,1,0])*(t-.5)*26+l*0
        B=pr(np.array([100.5,235,100.5])+d*230+v*1.9)
        lay=np.zeros((H,W),np.float32); cv2.line(lay,tuple(int(q) for q in A),tuple(int(q) for q in B),float(w*fu*.030),max(1,int(4*s)),cv2.LINE_AA); haz+=lay
yy,xx=np.mgrid[0:H,0:W];di=np.hypot(xx-O[0],yy-O[1])/W
haz=cv2.GaussianBlur(haz,(0,0),3*s)*np.exp(-di*2.6)
c+=haz[...,None]*np.array([1.,.88,.72])*1.5
b=sum(cv2.GaussianBlur(e,(0,0),q*s)*kk for q,kk in((2.5,.30),(9,.30),(34,.50)))
c=c+b
c=1-np.exp(-c*1.9); c=np.clip(c,0,1)**(1/1.55)
v=1-.35*(np.hypot((xx-W/2)/W,(yy-H/2)/H)*1.4)**2
c*=v[...,None]
cv2.imwrite(o,(np.clip(c,0,1)[...,::-1]*255).astype(np.uint8))
