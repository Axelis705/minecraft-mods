package com.aldeanosvivos.client;

import net.minecraft.client.model.geom.ModelPart;
//#if MC >= 26.1
//$$ import net.minecraft.client.renderer.entity.state.IronGolemRenderState;
//#else
import net.minecraft.world.entity.animal.IronGolem;
//#endif

/** (Cliente) El modelo del golem de hierro de Minecraft, que además levanta los brazos cuando carga a un niño (ver {@link Poses}). */
//#if MC >= 26.1
//$$ public class ModeloGolem extends net.minecraft.client.model.animal.golem.IronGolemModel {
//#else
public class ModeloGolem extends net.minecraft.client.model.IronGolemModel<IronGolem> {
//#endif
    private final ModelPart der, izq;

    public ModeloGolem(ModelPart raiz) {
        super(raiz);
        der = Poses.parte(raiz, "right_arm");
        izq = Poses.parte(raiz, "left_arm");
    }

    //#if MC >= 26.1
    //$$ @Override
    //$$ public void setupAnim(IronGolemRenderState s) {
    //$$     super.setupAnim(s);
    //$$     Poses.brazos(der, izq, Poses.nino(net.minecraft.client.Minecraft.getInstance().level, s.x, s.y, s.z, s.bodyRot));
    //$$ }
    //#else
    @Override
    public void setupAnim(IronGolem g, float limb, float limbAmount, float age, float yaw, float pitch) {
        super.setupAnim(g, limb, limbAmount, age, yaw, pitch);
        Poses.brazos(der, izq, Poses.nino(g.level(), g.getX(), g.getY(), g.getZ(), g.yBodyRot));
    }
    //#endif
}
