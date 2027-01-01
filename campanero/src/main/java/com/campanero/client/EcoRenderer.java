package com.campanero.client;

import com.campanero.Eco;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** El eco: tu silueta (con tu skin) hecha de noche, con una orilla de oro que late. */
public class EcoRenderer extends EntityRenderer<Eco> {
    private final PlayerModel<AbstractClientPlayer> modelo;

    public EcoRenderer(EntityRendererProvider.Context c) {
        super(c);
        modelo = new PlayerModel<>(c.bakeLayer(ModelLayers.PLAYER), false);
        modelo.young = false;
    }

    @Override
    public void render(Eco e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int luz) {
        float t = e.tickCount + pt, sale = Mth.clamp(t / 12F, 0, 1) * Mth.clamp((Eco.DURA - t) / 12F, 0, 1);
        float v = Mth.lerp(pt, e.rapidezAntes, e.rapidez), q = Mth.lerp(pt, e.pasoAntes, e.paso) * 0.6662F * 1.6F;
        for (ModelPart p : new ModelPart[] {modelo.head, modelo.body, modelo.rightArm, modelo.leftArm, modelo.rightLeg, modelo.leftLeg}) {
            p.xRot = p.yRot = p.zRot = 0;
        }
        modelo.rightLeg.xRot = Mth.cos(q) * 1.25F * v;
        modelo.leftLeg.xRot = -Mth.cos(q) * 1.25F * v;
        modelo.rightArm.xRot = -Mth.cos(q) * 1.1F * v;
        modelo.leftArm.xRot = Mth.cos(q) * 1.1F * v;
        modelo.rightArm.zRot = 0.08F + Mth.sin(t * 0.07F) * 0.03F;
        modelo.leftArm.zRot = -modelo.rightArm.zRot;
        modelo.body.xRot = 0.10F * v;
        modelo.head.xRot = 0.22F;
        modelo.hat.copyFrom(modelo.head);
        modelo.jacket.copyFrom(modelo.body);
        modelo.rightSleeve.copyFrom(modelo.rightArm);
        modelo.leftSleeve.copyFrom(modelo.leftArm);
        modelo.rightPants.copyFrom(modelo.rightLeg);
        modelo.leftPants.copyFrom(modelo.leftLeg);
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(180F - Mth.rotLerp(pt, e.yRotO, e.getYRot())));
        ps.scale(-0.9375F, -0.9375F, 0.9375F);
        ps.translate(0, -1.501F, 0);
        ResourceLocation s = getTextureLocation(e);
        int llena = LightTexture.FULL_BRIGHT, ov = OverlayTexture.NO_OVERLAY;
        modelo.renderToBuffer(ps, buf.getBuffer(RenderType.entityTranslucent(s)), llena, ov, 0.13F, 0.13F, 0.26F, 0.94F * sale);
        float late = (0.24F + 0.10F * Mth.sin(t * 0.35F)) * sale;
        modelo.renderToBuffer(ps, buf.getBuffer(RenderType.eyes(s)), llena, ov, late, late * 0.62F, late * 0.2F, 1F);
        ps.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(Eco e) {
        return e.de() != null && e.level().getPlayerByUUID(e.de()) instanceof AbstractClientPlayer p ? p.getSkinTextureLocation() : DefaultPlayerSkin.getDefaultSkin();
    }
}
