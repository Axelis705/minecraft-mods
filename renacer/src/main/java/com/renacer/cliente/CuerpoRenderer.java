package com.renacer.cliente;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import com.renacer.cuerpo.CuerpoEntity;
import com.renacer.reliquia.ReliquiaItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.culling.ClippingHelper;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererManager;
import net.minecraft.client.renderer.model.ItemCameraTransforms;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.vector.Matrix4f;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.vector.Vector3f;
import net.minecraft.util.text.TranslationTextComponent;

/**
 * (Cliente) El cuerpo tendido con la piel de su dueño, un poco pálido; encima, la reliquia girando con su halo y un rayo de luz que sube al
 * cielo (para encontrarlo de lejos). Al deshacerse se vuelve luz y desaparece.
 */
public class CuerpoRenderer extends EntityRenderer<CuerpoEntity> {
    private ItemStack reliquia;

    public CuerpoRenderer(EntityRendererManager m) {
        super(m);
        shadowRadius = 0.6F;
        shadowStrength = 0.6F;
    }

    @Override
    public boolean shouldRender(CuerpoEntity e, ClippingHelper c, double x, double y, double z) {
        // el rayo de luz se ve desde lejos aunque el cuerpo no esté a la vista
        return e.conReliquia() || super.shouldRender(e, c, x, y, z);
    }

    @Override
    public void render(CuerpoEntity e, float giro, float parcial, MatrixStack ms, IRenderTypeBuffer buf, int luz) {
        float t = e.tickCount + parcial;
        int d = e.deshacer();
        float queda = d < 0 ? 1F : Math.max(0F, (d - parcial) / CuerpoEntity.TIEMPO_DESHACER);
        ResourceLocation piel = Pieles.piel(e.dueno(), e.nombre(), e.piel());
        boolean slim = Pieles.delgada(e.dueno());
        ms.pushPose();
        ms.mulPose(Vector3f.YP.rotationDegrees(180F - e.yRot));
        ms.translate(0, 0.13, -0.95);
        ms.mulPose(Vector3f.XP.rotationDegrees(90F));
        // pálido; al deshacerse se aclara y se vuelve luz
        float brillo = d < 0 ? (e.conReliquia() ? 0.10F + 0.05F * MathHelper.sin(t * 0.08F) : 0F) : (1 - queda) * 0.9F + 0.1F;
        ModeloJugador.dibujar(ms, buf, piel, slim, ModeloJugador.Postura.TENDIDO, t, 0, 0, 0, luz, 0.78F, 0.8F, 0.86F, queda, 1F, brillo * queda + (d >= 0 ? 0.3F * queda : 0),
                0.55F, 0.9F, 1.0F);
        ms.popPose();
        if (e.conReliquia() && d < 0) {
            reliquia(e, t, ms, buf);
        }
        // el nombre
        if (queda > 0.5F && e.distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()) < 24 * 24) {
            ms.pushPose();
            ms.translate(0, e.conReliquia() ? 1.75 : 0.75, 0);
            ms.mulPose(entityRenderDispatcher.cameraOrientation());
            ms.scale(-0.022F, -0.022F, 0.022F);
            Matrix4f m = ms.last().pose();
            String n = new TranslationTextComponent("renacer.cuerpo.de", e.nombre()).getString();
            float x = -getFont().width(n) / 2F;
            getFont().drawInBatch(n, x, 0, 0x2088E0F0, false, m, buf, true, 0x40000000, luz);
            getFont().drawInBatch(n, x, 0, 0xFFA8F4FF, false, m, buf, false, 0, Pincel.LUZ);
            ms.popPose();
        }
        super.render(e, giro, parcial, ms, buf, luz);
    }

    private void reliquia(CuerpoEntity e, float t, MatrixStack ms, IRenderTypeBuffer buf) {
        if (reliquia == null) {
            reliquia = ReliquiaItem.crear(java.util.UUID.randomUUID(), "");
        }
        float y = 1.05F + MathHelper.sin(t * 0.1F) * 0.08F;
        Quaternion cam = entityRenderDispatcher.cameraOrientation();
        // halo
        IVertexBuilder halo = Pincel.luz(buf, Pincel.HALO);
        float late = 0.75F + 0.25F * MathHelper.sin(t * 0.15F);
        Pincel.cartel(ms, halo, cam, 0, y, 0, 1.4F * late, 0, 0.18F * late, 0.55F * late, 0.65F * late);
        Pincel.cartel(ms, halo, cam, 0, y, 0, 0.55F, 0, 0.5F, 0.9F, 1F);
        // el rayo que sube
        Vector3d c = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double dx = c.x - e.getX(), dz = c.z - e.getZ();
        float lejos = (float) Math.min(1.0, Math.sqrt(dx * dx + dz * dz) / 40.0);
        IVertexBuilder rayo = Pincel.luz(buf, Pincel.RAYO);
        Pincel.columna(ms, rayo, 0.2F, 90F, 0.5F + 0.9F * lejos, dx, dz, t * 0.02F, 0.10F, 0.42F, 0.5F);
        Pincel.columna(ms, rayo, 0.2F, 90F, 0.18F + 0.3F * lejos, dx, dz, t * 0.035F, 0.25F, 0.6F, 0.7F);
        // la reliquia girando
        ms.pushPose();
        ms.translate(0, y - 0.1, 0);
        ms.mulPose(Vector3f.YP.rotationDegrees(t * 3F));
        ms.scale(0.8F, 0.8F, 0.8F);
        Minecraft.getInstance().getItemRenderer().renderStatic(reliquia, ItemCameraTransforms.TransformType.GROUND, Pincel.LUZ, OverlayTexture.NO_OVERLAY, ms,
                buf);
        ms.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(CuerpoEntity e) {
        return Pieles.piel(e.dueno(), e.nombre(), e.piel());
    }
}
