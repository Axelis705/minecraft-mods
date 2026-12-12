package com.animalesvivos.client;

import com.animalesvivos.AnimalesVivos;
import com.animalesvivos.Config;
import com.animalesvivos.plat.Ids;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
//#if MC >= 26.1
//$$ import net.minecraft.client.renderer.SubmitNodeCollector;
//$$ import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
//#else
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
//#endif

/**
 * (Cliente) La sonrisa de las mascotas cuando te reciben: se vuelve a dibujar el modelo con una textura transparente que solo trae la
 * boca (como el collar), así sigue a la cabeza aunque la mueva, esté sentada o brinque. Solo en las grandes (las crías tienen otro
 * modelo en 26.x).
 */
//#if MC >= 26.1
//$$ public class CapaSonrisa<S extends LivingEntityRenderState, M extends EntityModel<? super S>> extends RenderLayer<S, M> {
//#else
public class CapaSonrisa<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
//#endif
    static final ResourceLocation LOBO = Ids.rl(AnimalesVivos.MODID, "textures/entity/sonrisa_lobo.png");
    static final ResourceLocation GATO = Ids.rl(AnimalesVivos.MODID, "textures/entity/sonrisa_gato.png");
    private final ResourceLocation tex;

    //#if MC >= 26.1
    //$$ public CapaSonrisa(RenderLayerParent<S, M> p, ResourceLocation tex) {
    //$$     super(p);
    //$$     this.tex = tex;
    //$$ }
    //$$
    //$$ @Override
    //$$ public void submit(PoseStack ps, SubmitNodeCollector out, int light, S s, float yRot, float xRot) {
    //$$     if (!Config.sonrisa || s.isInvisible || s.isBaby || !Sonrisas.sonrieEn(s.x, s.y, s.z, s.entityType)) {
    //$$         return;
    //$$     }
    //$$     renderColoredCutoutModel(getParentModel(), tex, ps, out, light, s, -1, 1);
    //$$ }
    //#else
    public CapaSonrisa(RenderLayerParent<T, M> p, ResourceLocation tex) {
        super(p);
        this.tex = tex;
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buf, int light, T e, float limb, float limbAmount, float pt, float age, float yaw,
            float pitch) {
        if (!Config.sonrisa || e.isInvisible() || e.isBaby() || !Sonrisas.sonrie(e.getId())) {
            return;
        }
        renderColoredCutoutModel(getParentModel(), tex, ps, buf, light, e, 1F, 1F, 1F);
    }
    //#endif
}
