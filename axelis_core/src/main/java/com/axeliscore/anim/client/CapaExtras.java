package com.axeliscore.anim.client;

import com.axeliscore.plat.client.Draw;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
//#if MC >= 26.1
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
 * (Cliente) Capa de los jugadores para lo que los mods quieren dibujar pegado al cuerpo ({@link PosesJugadorCliente#extra}): en el
 * espacio del modelo y con las partes ya acomodadas en este cuadro.
 */
//#if MC >= 26.1
//$$ public class CapaExtras extends RenderLayer<AvatarRenderState, PlayerModel> {
//$$     public CapaExtras(RenderLayerParent<AvatarRenderState, PlayerModel> p) {
//$$         super(p);
//$$     }
//$$
//$$     @Override
//$$     public void submit(PoseStack ps, SubmitNodeCollector out, int light, AvatarRenderState s, float yRot, float xRot) {
//$$         if (!PosesJugadorCliente.hayExtras() || s.isSpectator || s.isInvisible) {
//$$             return;
//$$         }
//$$         Minecraft mc = Minecraft.getInstance();
//$$         Entity e = mc.level == null ? null : mc.level.getEntity(s.id);
//$$         if (e == null) {
//$$             return;
//$$         }
//$$         PlayerModel m = getParentModel();
//$$         Draw d = new Draw(out);
//$$         PosesJugadorCliente.dibujarExtras(e, new ModelPart[] {m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg}, ps, d, light);
//$$         d.flush();
//$$     }
//$$ }
//#else
public class CapaExtras extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public CapaExtras(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> p) {
        super(p);
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer e, float limb, float limbAmount, float pt, float age,
            float yaw, float pitch) {
        if (!PosesJugadorCliente.hayExtras() || e.isSpectator() || e.isInvisible()) {
            return;
        }
        PlayerModel<AbstractClientPlayer> m = getParentModel();
        Draw d = new Draw(buf);
        PosesJugadorCliente.dibujarExtras(e, new ModelPart[] {m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg}, ps, d, light);
        d.flush();
    }
}
//#endif
