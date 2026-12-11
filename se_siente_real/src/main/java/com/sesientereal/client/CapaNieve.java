package com.sesientereal.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.sesientereal.SeSienteReal;
import com.sesientereal.plat.Ids;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
//#if MC >= 26.1
//$$ import net.minecraft.client.Minecraft;
//$$ import net.minecraft.client.model.player.PlayerModel;
//$$ import net.minecraft.client.renderer.SubmitNodeCollector;
//$$ import net.minecraft.client.renderer.entity.state.AvatarRenderState;
//$$ import net.minecraft.world.entity.Entity;
//#else
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
//#endif

/**
 * (Cliente) La capa de nieve encima de cada jugador: una caja un poquito más grande que cada parte del cuerpo, con nieve arriba y
 * escurriendo por los lados. Hay 4 texturas (poca nieve → cubierto) y la de cada momento sale de {@link Nieve#de}.
 */
//#if MC >= 26.1
//$$ public class CapaNieve extends RenderLayer<AvatarRenderState, PlayerModel> {
//$$     public CapaNieve(RenderLayerParent<AvatarRenderState, PlayerModel> p) {
//$$         super(p);
//$$     }
//$$
//$$     @Override
//$$     public void submit(PoseStack ps, SubmitNodeCollector out, int light, AvatarRenderState s, float yRot, float xRot) {
//$$         Minecraft mc = Minecraft.getInstance();
//$$         Entity e = mc.level == null ? null : mc.level.getEntity(s.id);
//$$         if (e == null || s.isInvisible || s.isSpectator) {
//$$             return;
//$$         }
//$$         float n = Nieve.de(e.getUUID());
//$$         if (n < 0.06F) {
//$$             return;
//$$         }
//$$         PlayerModel m = getParentModel();
//$$         boolean delgado = s.skin != null && s.skin.model() == net.minecraft.world.entity.player.PlayerModelType.SLIM;
//$$         Draw d = new Draw(out);
//$$         dibujar(new ModelPart[] {m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg}, ps, d, light, n, delgado);
//$$         d.flush();
//$$     }
//#else
public class CapaNieve extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public CapaNieve(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> p) {
        super(p);
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer e, float limb, float limbAmount, float pt, float age,
            float yaw, float pitch) {
        float n = Nieve.de(e.getUUID());
        if (n < 0.06F || e.isInvisible() || e.isSpectator()) {
            return;
        }
        PlayerModel<AbstractClientPlayer> m = getParentModel();
        Draw d = new Draw(buf);
        dibujar(new ModelPart[] {m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg}, ps, d, light, n, "slim".equals(e.getModelName()));
        d.flush();
    }
//#endif

    static final ResourceLocation[] TEX = {Ids.rl(SeSienteReal.MODID, "textures/entity/nieve_1.png"),
            Ids.rl(SeSienteReal.MODID, "textures/entity/nieve_2.png"), Ids.rl(SeSienteReal.MODID, "textures/entity/nieve_3.png"),
            Ids.rl(SeSienteReal.MODID, "textures/entity/nieve_4.png")};
    /** Cada parte: x, y, z, ancho, alto, fondo (como en el modelo de Minecraft) y dónde está en la textura (u, v, de 64x64). */
    static final float[][] CAJAS = {{-4, -8, -4, 8, 8, 8, 0, 0}, {-4, 0, -2, 8, 12, 4, 16, 16}, {-3, -2, -2, 4, 12, 4, 40, 16},
            {-1, -2, -2, 4, 12, 4, 32, 48}, {-2, 0, -2, 4, 12, 4, 0, 16}, {-2, 0, -2, 4, 12, 4, 16, 48}};
    static final float[][] BRAZOS_DELGADOS = {{-2, -2, -2, 3, 12, 4, 40, 16}, {-1, -2, -2, 3, 12, 4, 32, 48}};

    static void dibujar(ModelPart[] partes, PoseStack ps, Draw d, int luz, float n, boolean delgado) {
        int nivel = n < 0.3F ? 0 : n < 0.55F ? 1 : n < 0.8F ? 2 : 3;
        int alfa = (int) (255 * Math.min(1F, n * 3F));
        VB vb = d.translucent(TEX[nivel]);
        for (int i = 0; i < 6; i++) {
            ModelPart parte = partes[i];
            if (parte == null || !parte.visible) {
                continue;
            }
            float[] c = delgado && (i == 2 || i == 3) ? BRAZOS_DELGADOS[i - 2] : CAJAS[i];
            ps.pushPose();
            parte.translateAndRotate(ps);
            caja(vb, ps.last(), c, i == 0 ? 0.75F : 0.6F, luz, alfa);
            ps.popPose();
        }
    }

    private static void caja(VB vb, PoseStack.Pose p, float[] c, float inf, int luz, int a) {
        float x0 = (c[0] - inf) / 16, y0 = (c[1] - inf) / 16, z0 = (c[2] - inf) / 16;
        float x1 = (c[0] + c[3] + inf) / 16, y1 = (c[1] + c[4] + inf) / 16, z1 = (c[2] + c[5] + inf) / 16;
        float w = c[3], h = c[4], dd = c[5], u = c[6], v = c[7];
        // arriba del cuerpo (en el modelo, "y" crece hacia abajo): la cara de y mínimo
        cara(vb, p, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, u + dd, v, u + dd + w, v + dd, 0, -1, 0, luz, a);
        // frente, atrás y lados: la parte de arriba de cada uno es la orilla con nieve
        cara(vb, p, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, u + dd, v + dd, u + dd + w, v + dd + h, 0, 0, -1, luz, a);
        cara(vb, p, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, u + 2 * dd + w, v + dd, u + 2 * dd + 2 * w, v + dd + h, 0, 0, 1, luz, a);
        cara(vb, p, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, u, v + dd, u + dd, v + dd + h, -1, 0, 0, luz, a);
        cara(vb, p, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, u + dd + w, v + dd, u + 2 * dd + w, v + dd + h, 1, 0, 0, luz, a);
    }

    private static void cara(VB vb, PoseStack.Pose p, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz,
            float dx, float dy, float dz, float u0, float v0, float u1, float v1, float nx, float ny, float nz, int luz, int a) {
        int o = OverlayTexture.NO_OVERLAY;
        vb.v(p, ax, ay, az, 255, 255, 255, a, u0 / 64F, v0 / 64F, o, luz, nx, ny, nz);
        vb.v(p, bx, by, bz, 255, 255, 255, a, u1 / 64F, v0 / 64F, o, luz, nx, ny, nz);
        vb.v(p, cx, cy, cz, 255, 255, 255, a, u1 / 64F, v1 / 64F, o, luz, nx, ny, nz);
        vb.v(p, dx, dy, dz, 255, 255, 255, a, u0 / 64F, v1 / 64F, o, luz, nx, ny, nz);
    }
//#if MC < 26.1
}
//#else
//$$ }
//#endif
