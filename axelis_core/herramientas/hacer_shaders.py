# arma los .json de los shaders (los mismos uniformes en todos) — se corre a mano al cambiar algo
import json,os
A='src/main/resources/assets/axelis_core/shaders/'
I=[1.0,0,0,0,0,1.0,0,0,0,0,1.0,0,0,0,0,1.0]
def u(n,v,t='float'):
    v=v if isinstance(v,list) else [v]
    return {"name":n,"type":"matrix4x4" if len(v)==16 else t,"count":len(v),"values":v}
base=[u("ModelViewMat",I),u("ProjMat",I),u("ChunkOffset",[0.0]*3),u("ColorModulator",[1.0]*4),u("FogStart",0.0),u("FogEnd",1.0),u("FogColor",[0.0,0.0,0.0,0.0]),u("FogShape",[0],"int")]
luz=[u("SombraMat",I),u("SolDir",[0.0,1.0,0.0]),u("SolColor",[1.0]*3),u("AmbColor",[1.0]*3),u("BloqueColor",[1.0]*3),u("SombraFuerza",0.0),u("Camara",[0.0]*3),u("Tiempo",0.0),u("Lluvia",0.0),u("Ondas",1.0),u("Pixel",0.0005),u("Modo",1.0),u("Escala",0.0057)]
def sin(l,*n): return [x for x in l if x["name"] not in n]
B={"func":"add","srcrgb":"srcalpha","dstrgb":"1-srcalpha"}
def core(n,vs,fs,samplers,uni,at=("Position","Color","UV0","UV2","Normal")):
    json.dump({"blend":B,"vertex":"axelis_core:"+vs,"fragment":"axelis_core:"+fs,"attributes":list(at),"samplers":[{"name":s} for s in samplers],"uniforms":uni},open(A+'core/'+n+'.json','w'),indent=1)
S=["Sampler0","Sampler2","MapaSombra","MapaLejos","Mascara"]
core('ax_solido','ax_terreno','ax_terreno',S,base+luz+[u("Corte",0.0),u("Planta",0.0)])
core('ax_recorte_mip','ax_terreno','ax_terreno',S,base+luz+[u("Corte",0.5),u("Planta",0.35)])
core('ax_recorte','ax_terreno','ax_terreno',S,base+luz+[u("Corte",0.1),u("Planta",0.7)])
core('ax_agua','ax_terreno','ax_agua',S+["Escena","Fondo"],base+luz+[u("Pantalla",[1.0,1.0]),u("InvMat",I),u("CieloColor",[0.5,0.7,1.0]),u("EnAgua",0.0),u("AguaTinte",[1.0,1.0,1.0]),u("Reflejos",1.0)])
E=("Position","Color","UV0","UV1","UV2","Normal")
for n,corte,golpe in (('ax_cosa_solida',0.0,1.0),('ax_cosa_recorte',0.1,1.0),('ax_cosa_armadura',0.1,0.0)):
    core(n,'ax_criatura','ax_criatura',["Sampler0","Sampler1","Sampler2","MapaSombra","MapaLejos"],sin(base+luz,"ChunkOffset","Camara","Tiempo","Lluvia","Ondas")+[u("Corte",corte),u("ConGolpe",golpe),u("VistaInv",I),u("EnSombra",0.0)],E)
core('ax_sombra','ax_sombra','ax_sombra',["Sampler0"],[u("ModelViewMat",I),u("ProjMat",I),u("ChunkOffset",[0.0]*3)])
def prog(n,samplers,uni):
    json.dump({"blend":B,"vertex":"axelis_core:ax_pantalla","fragment":"axelis_core:"+n,"attributes":["Position"],"samplers":[{"name":s} for s in ["DiffuseSampler"]+samplers],"uniforms":[u("ProjMat",I),u("InSize",[1.0,1.0]),u("OutSize",[1.0,1.0])]+uni},open(A+'program/'+n+'.json','w'),indent=1)
prog('ax_oclusion',["Fondo"],[u("InvMat",I),u("Fuerza",1.0)])
prog('ax_suave',[],[u("Lado",[1.0,0.0])])
prog('ax_brillo',["Fondo"],[u("Umbral",0.8),u("DeBloques",1.0)])
prog('ax_baja',[],[])
prog('ax_sube',["Grande"],[u("Mezcla",0.6)])
prog('ax_rayos',["Fondo"],[u("SolPantalla",[0.5,0.5,0.0])])
prog('ax_volumen',["Fondo","MapaSombra"],[u("InvMat",I),u("SombraMat",I),u("SolDir",[0.0,1.0,0.0])])
prog('ax_escena',["Fondo","Oclusion","Rayos","Volumen"],[u("VolumenFuerza",0.0),u("InvMat",I),u("SolDir",[0.0,1.0,0.0]),u("SolBrillo",[1.0]*3),u("NeblinaColor",[0.7,0.8,1.0]),u("Neblina",0.0),u("RayosFuerza",0.0),u("OclusionFuerza",1.0),u("Lejos",128.0),u("DeDia",0.0),u("CieloHondo",1.0),u("BajoAgua",0.0)])
prog('ax_final',["Brillo"],[u("BrilloFuerza",0.5),u("Exposicion",1.0),u("Saturacion",1.0),u("Contraste",1.0),u("Sombras",[1.0]*3),u("Luces",[1.0]*3),u("Vineta",0.0),u("Tiempo",0.0)])

# ---- 26.x: ahí los efectos de pantalla son archivos (assets/axelis_core/post_effect). No reciben la hora del mundo, así que cada calidad
# tiene 6 versiones, de día (0) a noche (5), y el Core pide la que toca (ver shaders/client/Pantalla26.java)
P='src/main/resources/assets/axelis_core/post_effect/'
os.makedirs(P,exist_ok=True)
EST={'patata':(0.45,1.01,1.10,1.05,(0.98,0.98,1.04),(1.03,1.0,0.95),0.12),'media':(0.74,1.02,1.13,1.07,(0.98,0.98,1.045),(1.035,1.0,0.95),0.20),'ultra':(0.90,1.03,1.16,1.08,(0.97,0.98,1.06),(1.05,1.0,0.94),0.22)}
def f(n,v): return {"name":n,"type":"float","value":v}
def v3(n,v): return {"name":n,"type":"vec3","value":list(v)}
def paso(fs,ent,sal,uni=None):
    d={"vertex_shader":"minecraft:core/screenquad","fragment_shader":fs,"inputs":[{"sampler_name":n,"target":t,"bilinear":True} for n,t in ent],"output":sal}
    if uni: d["uniforms"]=uni
    return d
for e,(bri,expo,sat,con,som,luc,vin) in EST.items():
    for k in range(6):
        noche=k/5
        M="minecraft:main"
        ps=[paso("axelis_core:post/ax_brillo",[("In",M)],"b1",{"BrilloConfig":[f("Umbral",round(0.90-0.38*noche,3))]})]
        for a,b in (("b1","b2"),("b2","b3"),("b3","b4")): ps.append(paso("axelis_core:post/ax_baja",[("In",a)],b))
        for a,g,s in (("b4","b3","c3"),("c3","b2","c2"),("c2","b1","c1")): ps.append(paso("axelis_core:post/ax_sube",[("In",a),("Grande",g)],s))
        ps.append(paso("axelis_core:post/ax_final",[("In",M),("Brillo","c1")],"junto",{"FinalConfig":[v3("Sombras",som),f("BrilloFuerza",round(bri*(0.45+2.0*noche),3)),v3("Luces",luc),f("Exposicion",expo),f("Saturacion",sat),f("Contraste",con),f("Vineta",vin)]}))
        ps.append(paso("minecraft:post/blit",[("In","junto")],M,{"BlitConfig":[{"name":"ColorModulate","type":"vec4","value":[1.0,1.0,1.0,1.0]}]}))
        t={"junto":{}}
        for n,w,h in (("b1",480,270),("b2",240,135),("b3",120,68),("b4",60,34),("c1",480,270),("c2",240,135),("c3",120,68)): t[n]={"width":w,"height":h}
        json.dump({"targets":t,"passes":ps},open(P+f'{e}_{k}.json','w'),indent=1)
