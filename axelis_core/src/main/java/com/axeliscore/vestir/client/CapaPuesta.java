package com.axeliscore.vestir.client;

import com.axeliscore.plat.client.Draw;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
//#if MC >= 26.1
//$$ import net.minecraft.client.renderer.SubmitNodeCollector;
//$$ import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
//#else
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
//#endif

/**
 * (Cliente) Lo que {@link com.axeliscore.vestir.SeViste se viste}, en quien no es jugador: los soportes para armadura y los monstruos con
 * forma de persona que se lo hayan puesto.
 */
//#if MC >= 26.1
//$$ public class CapaPuesta<S extends HumanoidRenderState, M extends HumanoidModel<S>> extends RenderLayer<S, M> {
//$$     private static final java.util.UUID NADIE = new java.util.UUID(0, 0);
//$$
//$$     public CapaPuesta(RenderLayerParent<S, M> p) {
//$$         super(p);
//$$     }
//$$
//$$     @Override
//$$     public void submit(PoseStack ps, SubmitNodeCollector out, int light, S s, float yRot, float xRot) {
//$$         ItemStack[] q = {s.headEquipment, s.chestEquipment, s.legsEquipment, s.feetEquipment};
//$$         if (!VestuarioCliente.algo(q)) {
//$$             return;
//$$         }
//$$         HumanoidModel<S> m = getParentModel();
//$$         Draw d = new Draw(out);
//$$         VestuarioCliente.dibujarPuesto(NADIE, null, q, new ModelPart[] {m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg}, ps, d, light, LivingEntityRenderer.getOverlayCoords(s, 0F));
//$$         d.flush();
//$$     }
//$$
//$$     /**
//$$      * A los soportes para armadura y a los monstruos con forma de persona. (Aquí y no junto al evento: en 26.x, una clase con
//$$      * {@code @SubscribeEvent} no puede tener otros métodos estáticos que reciban un evento.)
//$$      */
//$$     @SuppressWarnings({"unchecked", "rawtypes"})
//$$     public static void enSusDuenos(net.minecraftforge.client.event.EntityRenderersEvent.AddLayers e) {
//$$         for (String t : new String[] {"armor_stand", "zombie", "husk", "drowned", "skeleton", "stray", "wither_skeleton"}) {
//$$             net.minecraft.world.entity.EntityType tipo = com.axeliscore.plat.Plat.tipo("minecraft:" + t);
//$$             Object r = e.getEntityRenderer(tipo);
//$$             if (r instanceof LivingEntityRenderer l && l.getModel() instanceof HumanoidModel) {
//$$                 l.addLayer(new CapaPuesta(l));
//$$             }
//$$         }
//$$     }
//$$ }
//#else
public class CapaPuesta<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
    public CapaPuesta(RenderLayerParent<T, M> p) {
        super(p);
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buf, int light, T e, float limb, float limbAmount, float pt, float age, float yaw, float pitch) {
        ItemStack[] q = {e.getItemBySlot(EquipmentSlot.HEAD), e.getItemBySlot(EquipmentSlot.CHEST), e.getItemBySlot(EquipmentSlot.LEGS), e.getItemBySlot(EquipmentSlot.FEET)};
        if (!VestuarioCliente.algo(q)) {
            return;
        }
        HumanoidModel<T> m = getParentModel();
        Draw d = new Draw(buf);
        VestuarioCliente.dibujarPuesto(e.getUUID(), e, q, new ModelPart[] {m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg}, ps, d, light, LivingEntityRenderer.getOverlayCoords(e, 0F));
        d.flush();
    }

    /**
     * A los soportes para armadura y a los monstruos con forma de persona. (Aquí y no junto al evento: en 26.x, una clase con
     * {@code @SubscribeEvent} no puede tener otros métodos estáticos que reciban un evento.)
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void enSusDuenos(net.minecraftforge.client.event.EntityRenderersEvent.AddLayers e) {
        for (String t : new String[] {"armor_stand", "zombie", "husk", "drowned", "skeleton", "stray", "wither_skeleton"}) {
            net.minecraft.world.entity.EntityType tipo = com.axeliscore.plat.Plat.tipo("minecraft:" + t);
            //#if MC >= 1.20.2
            //$$ Object r = e.getEntityRenderer(tipo);
            //#else
            Object r = e.getRenderer(tipo);
            //#endif
            if (r instanceof LivingEntityRenderer l && l.getModel() instanceof HumanoidModel) {
                l.addLayer(new CapaPuesta(l));
            }
        }
    }
}
//#endif
