package com.celular.plat.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
//#if MC >= 26.1
//$$ import net.minecraft.client.renderer.SubmitNodeCollector;
//$$ import net.minecraft.client.renderer.rendertype.RenderType;
//$$ import java.util.ArrayList;
//$$ import java.util.List;
//#else
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
//#endif

/**
 * Dónde se dibuja algo en el mundo (el haz de la linterna): pinceles con textura. Esconde que hasta 1.21.x se dibuja directo y en 26.x
 * se "entrega" todo al final del cuadro. (Copiado del casino, solo lo que usa el celular.)
 */
public final class Draw {
    //#if MC >= 26.1
    //$$ private final SubmitNodeCollector out;
    //$$ private final List<Object[]> batches = new ArrayList<>();
    //$$
    //$$ public Draw(SubmitNodeCollector out) {
    //$$     this.out = out;
    //$$ }
    //$$
    //$$ private VB rec(RenderType t) {
    //$$     VB vb = new VB(null);
    //$$     batches.add(new Object[] {t, vb});
    //$$     return vb;
    //$$ }
    //$$
    //$$ /** Manda todo lo grabado (lo llama la base del renderizador al terminar). */
    //$$ public void flush() {
    //$$     PoseStack id = new PoseStack();
    //$$     for (Object[] b : batches) {
    //$$         VB vb = (VB) b[1];
    //$$         if (vb.n > 0) {
    //$$             out.submitCustomGeometry(id, (RenderType) b[0], (pose, vc) -> vb.replay(vc));
    //$$         }
    //$$     }
    //$$     batches.clear();
    //$$ }
    //$$
    //$$ /** Luz que se suma (brilla en la oscuridad) sin escribir profundidad ({@link LuzTipo}). */
    //$$ public VB glow(ResourceLocation tex) {
    //$$     return rec(LuzTipo.get(tex));
    //$$ }
    //$$
    //$$ /** Las letras de las canciones ({@link LetraTipo}); {@code encima}: nada del mundo las tapa. */
    //$$ public VB texto(ResourceLocation tex, boolean encima, boolean neon) {
    //$$     return rec(LetraTipo.get(tex, encima, neon));
    //$$ }
    //$$
    //$$ /** Pedazos sólidos con la imagen de un bloque y la luz del mundo, de los dos lados. */
    //$$ public VB pieza(ResourceLocation tex) {
    //$$     return rec(net.minecraft.client.renderer.rendertype.RenderTypes.entityCutout(tex));
    //$$ }
    //#else
    private final MultiBufferSource buf;

    public Draw(MultiBufferSource buf) {
        this.buf = buf;
    }

    public void flush() {
    }

    /**
     * Luz que se suma (brilla en la oscuridad) y no tapa lo de atrás. Hasta 1.21.1 con los "ojos"; desde 1.21.2 los ojos ya no suman (se
     * veía negro) y el brillo del creeper escribe profundidad: se usa {@link LuzTipo}. OJO: pedir el pincel justo antes de usarlo
     * (Minecraft termina el anterior).
     */
    public VB glow(ResourceLocation tex) {
        //#if MC >= 1.21.2
        //$$ return new VB(buf.getBuffer(LuzTipo.get(tex)));
        //#else
        return new VB(buf.getBuffer(RenderType.eyes(tex)));
        //#endif
    }

    /** Las letras de las canciones ({@link LetraTipo}); {@code encima}: nada del mundo las tapa. */
    public VB texto(ResourceLocation tex, boolean encima, boolean neon) {
        return new VB(buf.getBuffer(LetraTipo.get(tex, encima, neon)));
    }

    /** Pedazos sólidos con la imagen de un bloque y la luz del mundo, de los dos lados. */
    public VB pieza(ResourceLocation tex) {
        return new VB(buf.getBuffer(RenderType.entityCutoutNoCull(tex)));
    }
    //#endif

    /** Esta textura de letras ya no existe. */
    public static void olvidar(ResourceLocation tex) {
        LetraTipo.olvidar(tex);
    }

    /** ¿El pincel de luz dibuja las dos caras? (desde 1.21.2, {@link LuzTipo} sí: entonces no hay que repetir cada cuadrito al revés). */
    public static final boolean LUZ_DOS_CARAS =
            //#if MC >= 1.21.2
            //$$ true;
            //#else
            false;
            //#endif

    /** Giro de la cámara (para cosas que siempre miran al jugador). */
    public static org.joml.Quaternionf camRot() {
        //#if MC >= 26.1
        //$$ return Minecraft.getInstance().gameRenderer.mainCamera().rotation();
        //#else
        return Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation();
        //#endif
    }

    /** Posición de la cámara en el mundo. */
    public static net.minecraft.world.phys.Vec3 camPos() {
        //#if MC >= 26.1
        //$$ return Minecraft.getInstance().gameRenderer.mainCamera().position();
        //#else
        return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        //#endif
    }
}
