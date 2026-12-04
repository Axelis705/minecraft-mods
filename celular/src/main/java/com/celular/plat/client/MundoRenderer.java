package com.celular.plat.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.Entity;
//#if MC >= 26.1
//$$ import net.minecraft.client.renderer.SubmitNodeCollector;
//$$ import net.minecraft.client.renderer.state.level.CameraRenderState;
//#else
import net.minecraft.client.renderer.MultiBufferSource;
//#endif
//#if MC >= 1.21.2
//$$ import net.minecraft.client.renderer.entity.state.EntityRenderState;
//#endif

/**
 * Renderizador de una entidad que no es un modelo (efectos de luz), igual en todas las versiones: {@link #snap} junta lo necesario
 * para este cuadro (desde 1.21.2 se dibuja después, sin la entidad) y {@link #draw} dibuja con {@link Draw}. Siempre se dibuja, aunque
 * la entidad quede fuera de la vista. (Hasta 1.21.1 se dibuja directo; 1.21.2–1.21.x con estado; 26.x se entrega al final.)
 */
//#if MC >= 1.21.2
//$$ public abstract class MundoRenderer<T extends Entity, S> extends EntityRenderer<T, MundoRenderer.State<S>> {
//$$     public static class State<S> extends EntityRenderState {
//$$         public S snap;
//$$     }
//#else
public abstract class MundoRenderer<T extends Entity, S> extends EntityRenderer<T> {
//#endif

    protected MundoRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0F;
    }

    /** Lo que hace falta para dibujar este cuadro (no guardar la entidad); null = nada. */
    protected abstract S snap(T e, float partial);

    /** Dibuja (la pila ya está en la posición de la entidad). */
    protected abstract void draw(S s, PoseStack ps, Draw d);

    //#if MC >= 26.1
    //$$ @Override
    //$$ public boolean shouldRender(T e, Frustum f, double x, double y, double z, float pt) {
    //$$     return true;
    //$$ }
    //#else
    @Override
    public boolean shouldRender(T e, Frustum f, double x, double y, double z) {
        return true;
    }
    //#endif

    //#if MC >= 1.21.2
    //$$ @Override
    //$$ public State<S> createRenderState() {
    //$$     return new State<>();
    //$$ }
    //$$
    //$$ @Override
    //$$ public void extractRenderState(T e, State<S> s, float pt) {
    //$$     super.extractRenderState(e, s, pt);
    //$$     s.snap = snap(e, pt);
    //$$ }
    //#endif

    //#if MC >= 26.1
    //$$ @Override
    //$$ public void submit(State<S> s, PoseStack ps, SubmitNodeCollector out, CameraRenderState cam) {
    //$$     if (s.snap != null) {
    //$$         Draw d = new Draw(out);
    //$$         draw(s.snap, ps, d);
    //$$         d.flush();
    //$$     }
    //$$ }
    //#elif MC >= 1.21.2
    //$$ @Override
    //$$ public void render(State<S> s, PoseStack ps, MultiBufferSource buf, int light) {
    //$$     if (s.snap != null) {
    //$$         draw(s.snap, ps, new Draw(buf));
    //$$     }
    //$$ }
    //#else
    @Override
    public void render(T e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        S s = snap(e, pt);
        if (s != null) {
            draw(s, ps, new Draw(buf));
        }
    }

    @Override
    public net.minecraft.resources.ResourceLocation getTextureLocation(T e) {
        return com.celular.plat.Ids.mod("textures/misc/linterna_mota.png");
    }
    //#endif
}
