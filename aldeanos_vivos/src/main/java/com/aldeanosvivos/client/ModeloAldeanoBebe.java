package com.aldeanosvivos.client;

//#if MC >= 26.1
//$$ import net.minecraft.client.model.geom.ModelPart;
//$$ import net.minecraft.client.renderer.entity.state.VillagerRenderState;
//$$
//$$ /** (Cliente, 26.x) El modelo del aldeano bebé (desde 26.x tiene el suyo), que además se sienta de verdad (ver {@link Poses}). */
//$$ public class ModeloAldeanoBebe extends net.minecraft.client.model.npc.BabyVillagerModel {
//$$     private final ModelPart der, izq, saco;
//$$
//$$     public ModeloAldeanoBebe(ModelPart raiz) {
//$$         super(raiz);
//$$         der = Poses.parte(raiz, "right_leg");
//$$         izq = Poses.parte(raiz, "left_leg");
//$$         saco = Poses.parte(raiz, "jacket");
//$$     }
//$$
//$$     @Override
//$$     public void setupAnim(VillagerRenderState s) {
//$$         super.setupAnim(s);
//$$         Poses.piernas(der, izq, saco, Poses.sentadoEn(s.x, s.y, s.z), s.ageInTicks);
//$$     }
//$$ }
//#else
/** (En 1.20.1 el bebé usa el mismo modelo que el grande: ver {@link ModeloAldeano}.) */
final class ModeloAldeanoBebe {
    private ModeloAldeanoBebe() {
    }
}
//#endif
