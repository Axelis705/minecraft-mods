# arma los .json de los shaders (los mismos uniformes en todos) — se corre a mano al cambiar algo
import json,os
A='src/main/resources/assets/axelis_core/shaders/'
I=[1.0,0,0,0,0,1.0,0,0,0,0,1.0,0,0,0,0,1.0]
def u(n,v,t='float'):
    v=v if isinstance(v,list) else [v]
    return {"name":n,"type":"matrix4x4" if len(v)==16 else t,"count":len(v),"values":v}
base=[u("ModelViewMat",I),u("ProjMat",I),u("ChunkOffset",[0.0]*3),u("ColorModulator",[1.0]*4),u("FogStart",0.0),u("FogEnd",1.0),u("FogColor",[0.0,0.0,0.0,0.0]),u("FogShape",[0],"int")]
luz=[u("SombraMat",I),u("SolDir",[0.0,1.0,0.0]),u("SolColor",[1.0]*3),u("AmbColor",[1.0]*3),u("BloqueColor",[1.0]*3),u("SombraFuerza",0.0),u("Camara",[0.0]*3),u("Tiempo",0.0),u("Lluvia",0.0),u("Ondas",1.0),u("Pixel",0.0005)]
B={"func":"add","srcrgb":"srcalpha","dstrgb":"1-srcalpha"}
def core(n,vs,fs,samplers,uni,at=("Position","Color","UV0","UV2","Normal")):
    json.dump({"blend":B,"vertex":"axelis_core:"+vs,"fragment":"axelis_core:"+fs,"attributes":list(at),"samplers":[{"name":s} for s in samplers],"uniforms":uni},open(A+'core/'+n+'.json','w'),indent=1)
S=["Sampler0","Sampler2","MapaSombra","Mascara"]
core('ax_solido','ax_terreno','ax_terreno',S,base+luz+[u("Corte",0.0),u("Planta",0.0)])
core('ax_recorte_mip','ax_terreno','ax_terreno',S,base+luz+[u("Corte",0.5),u("Planta",0.35)])
core('ax_recorte','ax_terreno','ax_terreno',S,base+luz+[u("Corte",0.1),u("Planta",0.7)])
core('ax_agua','ax_terreno','ax_agua',S+["Escena","Fondo"],base+luz+[u("Corte",0.0),u("Planta",0.0),u("Pantalla",[1.0,1.0]),u("InvMat",I),u("CieloColor",[0.5,0.7,1.0]),u("EnAgua",0.0),u("AguaTinte",[1.0,1.0,1.0]),u("Reflejos",1.0)])
E=("Position","Color","UV0","UV1","UV2","Normal")
for n,corte,golpe in (('ax_cosa_solida',0.0,1.0),('ax_cosa_recorte',0.1,1.0),('ax_cosa_armadura',0.1,0.0)):
    core(n,'ax_criatura','ax_criatura',["Sampler0","Sampler1","Sampler2","MapaSombra"],base+luz+[u("Corte",corte),u("ConGolpe",golpe),u("VistaInv",I),u("EnSombra",0.0)],E)
core('ax_sombra','ax_sombra','ax_sombra',["Sampler0"],[u("ModelViewMat",I),u("ProjMat",I),u("ChunkOffset",[0.0]*3)])
def prog(n,samplers,uni):
    json.dump({"blend":B,"vertex":"axelis_core:ax_pantalla","fragment":"axelis_core:"+n,"attributes":["Position"],"samplers":[{"name":s} for s in ["DiffuseSampler"]+samplers],"uniforms":[u("ProjMat",I),u("InSize",[1.0,1.0]),u("OutSize",[1.0,1.0])]+uni},open(A+'program/'+n+'.json','w'),indent=1)
prog('ax_oclusion',["Fondo"],[u("InvMat",I),u("Fuerza",1.0)])
prog('ax_suave',[],[u("Lado",[1.0,0.0])])
prog('ax_brillo',["Fondo"],[u("Umbral",0.8),u("DeBloques",1.0)])
prog('ax_baja',[],[])
prog('ax_sube',["Grande"],[u("Mezcla",0.6)])
prog('ax_rayos',["Fondo"],[u("SolPantalla",[0.5,0.5,0.0])])
prog('ax_escena',["Fondo","Oclusion","Rayos"],[u("InvMat",I),u("SolDir",[0.0,1.0,0.0]),u("SolBrillo",[1.0]*3),u("NeblinaColor",[0.7,0.8,1.0]),u("Neblina",0.0),u("RayosFuerza",0.0),u("OclusionFuerza",1.0),u("Lejos",128.0),u("DeDia",0.0),u("BajoAgua",0.0)])
prog('ax_final',["Brillo"],[u("BrilloFuerza",0.5),u("Exposicion",1.0),u("Saturacion",1.0),u("Contraste",1.0),u("Sombras",[1.0]*3),u("Luces",[1.0]*3),u("Vineta",0.0),u("Tiempo",0.0)])
