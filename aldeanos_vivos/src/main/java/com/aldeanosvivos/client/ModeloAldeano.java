package com.aldeanosvivos.client;

import net.minecraft.client.model.geom.ModelPart;
//#if MC >= 26.1
//$$ import net.minecraft.client.renderer.entity.state.VillagerRenderState;
//#else
import net.minecraft.world.entity.Entity;
//#endif

/** (Cliente) El modelo del aldeano de Minecraft, que además se sienta de verdad (ver {@link Poses}). */
//#if MC >= 26.1
//$$ public class ModeloAldeano extends net.minecraft.client.model.npc.VillagerModel {
//#else
public class ModeloAldeano extends net.minecraft.client.model.VillagerModel<Entity> {
//#endif
    private final ModelPart der, izq, saco;

    public ModeloAldeano(ModelPart raiz) {
        super(raiz);
        der = Poses.parte(raiz, "right_leg");
        izq = Poses.parte(raiz, "left_leg");
        saco = Poses.parte(raiz, "jacket");
    }

    //#if MC >= 26.1
    //$$ @Override
    //$$ public void setupAnim(VillagerRenderState s) {
    //$$     super.setupAnim(s);
    //$$     Poses.piernas(der, izq, saco, Poses.sentadoEn(s.x, s.y, s.z), s.ageInTicks);
    //$$ }
    //#else
    @Override
    public void setupAnim(Entity e, float limb, float limbAmount, float age, float yaw, float pitch) {
        super.setupAnim(e, limb, limbAmount, age, yaw, pitch);
        Poses.piernas(der, izq, saco, Poses.sentado(e), age);
    }
    //#endif
}
