"""Prepara las texturas y las formas para ver.c, y arma la imagen final."""
import json, sys, os, numpy as np, cv2
T="tex/assets/minecraft/textures/block/"
N=json.load(open("faro.json"))
LUZ={"sea_lantern":15,"glowstone":15,"ochre_froglight":15,"end_rod":14,"lantern":15,"light":15,"soul_lantern":10,"crying_obsidian":10}
def lee(n):
    p=T+n+".png"
    if not os.path.exists(p): return None
    a=cv2.imread(p,cv2.IMREAD_UNCHANGED)
    if a.ndim==2: a=cv2.cvtColor(a,cv2.COLOR_GRAY2BGRA)
    if a.shape[2]==3: a=np.dstack([a,np.full(a.shape[:2],255,np.uint8)])
    return a[:16,:16][...,[2,1,0,3]]
tex=np.zeros((256,3,16,16,4),np.uint8); info=np.zeros((256,4),np.int32)
for i,n in enumerate(N):
    if i<2: continue
    b=n.split(":")[1]; e={}
    if "[" in b: b,x=b.split("["); e=dict(k.split("=") for k in x[:-1].split(","))
    q=b.replace("waxed_",""); base=q.replace("_stairs","")
    base={"deepslate_tile":"deepslate_tiles","polished_blackstone_brick":"polished_blackstone_bricks","quartz":"quartz_block_side"}.get(base,base)
    pares={"smooth_quartz":"quartz_block_bottom","iron_chain":"iron_chain","light":"glass"}
    base=pares.get(base,base)
    lado=lee(base+"_side") if lee(base+"_side") is not None and "pillar" not in base else lee(base)
    top=lee(base+"_top"); 
    if lado is None: lado=lee(base+"_side")
    if lado is None: print("sin textura",n); lado=np.full((16,16,4),(255,0,255,255),np.uint8)
    top=lado if top is None else top
    tex[i,0]=lado; tex[i,1]=top; tex[i,2]=top
    forma=255
    if "stairs" in q:
        # bits: x + 2*z + 4*y
        f=e["facing"]; arriba=e["half"]=="top"; forma=0
        for k in range(8):
            x,z,y=k&1,k>>1&1,k>>2&1
            alto={"east":x==1,"west":x==0,"south":z==1,"north":z==0}[f]
            if (y==(1 if arriba else 0)) or alto: forma|=1<<k
    fino=b in("end_rod","lightning_rod","iron_chain","lantern","pointed_dripstone")
    info[i]=(forma, 1 if "glass" in q else 0, LUZ.get(q,0), 2 if b=="light" else 1 if fino else 0)
if __name__=="__main__":
    tex.tofile("tex.bin"); info.tofile("info.bin")
