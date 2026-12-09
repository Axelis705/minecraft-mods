package com.coleccionista.client;

import com.axeliscore.anim.client.PosesJugadorCliente;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

/**
 * (Cliente) Lo que se ve de cada papel en la prueba de los sentidos, sobre el jugador (lo ven todos):
 * <ul>
 *     <li><b>venda</b>: una tira de tela negra sobre los ojos, con el nudo y las dos puntas colgando atrás;</li>
 *     <li><b>cinta</b>: dos tiras de cinta plateada en cruz sobre la boca;</li>
 *     <li><b>esposas</b>: las manos juntas al frente (pose de los brazos), dos argollas de acero en las muñecas y una cadenita entre ellas.</li>
 * </ul>
 * (9-dic, Axelis: "haz que se vea visualmente cuando alguien se pone la venda, las esposas o la cinta") Antes eran cajitas por dentro de
 * la capa de la piel (el pelo y los accesorios de la piel las tapaban) y los brazos colgaban normal; ahora todo va por fuera de la capa y
 * más grande.
 */
public class RolesCapa extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation BLANCO = com.axeliscore.plat.client.Draw.BLANCO;
    /** La pose de los brazos con esposas (las manos juntas al frente). */
    public static final ResourceLocation POSE = com.axeliscore.plat.Ids.rl(com.coleccionista.Coleccionista.MODID,
            "animations/jugador_roles.animation.json");
    /** A quién le está tocando qué pose (id de la entidad → animación). */
    private static final Map<Integer, String> POSADOS = new HashMap<>();

    public RolesCapa(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> p) {
        super(p);
    }

    /** Se agrega a los dos modelos de jugador (ancho y delgado). */
    public static void capas(EntityRenderersEvent.AddLayers e) {
        for (String skin : e.getSkins()) {
            if (e.getSkin(skin) instanceof PlayerRenderer r) {
                r.addLayer(new RolesCapa(r));
            }
        }
    }

    /**
     * Cada tick, la pose de los brazos: con esposas, las manos juntas al frente (y con la linterna, las manos juntas apuntando al
     * frente); sin esposas pero con la linterna, el brazo derecho apuntando al frente. A quien ya no le toca, normal otra vez.
     */
    public static void init() {
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> {
            if (e.phase != TickEvent.Phase.END) {
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            Map<Integer, String> ahora = new HashMap<>();
            if (mc.level != null) {
                for (Player p : mc.level.players()) {
                    if (p.isSpectator()) {
                        continue;
                    }
                    boolean esposas = "ESPOSAS".equals(SentidosCliente.rolDe(p.getUUID())), luz = conLinterna(p);
                    String anim = esposas ? (luz ? "esposado_linterna" : "esposado")
                            : luz ? (p.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT ? "linterna_izq" : "linterna") : null;
                    if (anim == null) {
                        continue;
                    }
                    ahora.put(p.getId(), anim);
                    if (!anim.equals(POSADOS.get(p.getId())) || !PosesJugadorCliente.animando(p)) {
                        PosesJugadorCliente.tocar(p.getId(), POSE, anim, 1F);
                    }
                }
            }
            for (Integer id : POSADOS.keySet()) {
                if (!ahora.containsKey(id)) {
                    PosesJugadorCliente.parar(id);
                }
            }
            POSADOS.clear();
            POSADOS.putAll(ahora);
        });
    }

    /** ¿Trae la linterna del cuarto de las muñecas en la mano principal? (la de la pose; el haz sale aunque la traiga en la otra) */
    static boolean conLinterna(Player p) {
        return p.getMainHandItem().is(com.coleccionista.registry.ModRegistry.LINTERNA.get());
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buf, int luz, AbstractClientPlayer p, float a, float b, float pt, float c, float d,
            float e) {
        String rol = SentidosCliente.rolDe(p.getUUID());
        if (rol.isEmpty() || "NADA".equals(rol) || p.isInvisible()) {
            return;
        }
        PlayerModel<AbstractClientPlayer> m = getParentModel();
        VertexConsumer vc = buf.getBuffer(RenderType.entityCutoutNoCull(BLANCO));
        switch (rol) {
            case "VENDA" -> {
                // la tira negra a la altura de los ojos, por fuera de la capa de la piel (que llega a 4.5)
                ps.pushPose();
                m.head.translateAndRotate(ps);
                caja(vc, ps, -4.72F, -5.3F, -4.72F, 4.72F, -2.75F, 4.72F, 0xFF161616, luz);
                // el doblez de en medio (un poco más claro) y las orillas
                caja(vc, ps, -4.8F, -4.2F, -4.8F, 4.8F, -3.85F, -4.7F, 0xFF262626, luz);
                caja(vc, ps, -4.78F, -5.35F, -4.78F, 4.78F, -5.15F, -4.7F, 0xFF0C0C0C, luz);
                // el nudo atrás y sus dos puntas colgando (se mecen apenas)
                caja(vc, ps, -1.3F, -5.0F, 4.7F, 1.3F, -3.0F, 5.7F, 0xFF101010, luz);
                float mece = (float) Math.sin((p.tickCount + pt) * 0.12F) * 6F;
                punta(vc, ps, -0.7F, -3.6F, 5.3F, 12F + mece, luz);
                punta(vc, ps, 0.7F, -3.6F, 5.3F, -10F + mece, luz);
                ps.popPose();
            }
            case "CINTA" -> {
                // dos tiras de cinta plateada en cruz sobre la boca
                ps.pushPose();
                m.head.translateAndRotate(ps);
                for (float giro : new float[] {17F, -17F}) {
                    ps.pushPose();
                    ps.translate(0, -1.75F / 16F, -4.66F / 16F);
                    ps.mulPose(Axis.ZP.rotationDegrees(giro));
                    caja(vc, ps, -3.6F, -0.75F, -0.12F, 3.6F, 0.75F, 0.05F, giro > 0 ? 0xFFC2C1BA : 0xFFB2B1AA, luz);
                    // la orilla mordida (más oscura)
                    caja(vc, ps, 3.6F, -0.75F, -0.1F, 3.9F, 0.55F, 0.04F, 0xFF9A9992, luz);
                    ps.popPose();
                }
                ps.popPose();
            }
            case "ESPOSAS" -> {
                // las argollas de acero en las muñecas (por fuera de la manga) y la cadenita entre ellas
                ps.pushPose();
                m.rightArm.translateAndRotate(ps);
                argolla(vc, ps, -1F, luz);
                ps.popPose();
                ps.pushPose();
                m.leftArm.translateAndRotate(ps);
                argolla(vc, ps, 1F, luz);
                ps.popPose();
                float[] der = muneca(ps, m.rightArm, -1F), izq = muneca(ps, m.leftArm, 1F);
                VertexConsumer vk = buf.getBuffer(CadenaRender.tipo());
                PoseStack id = new PoseStack();
                CadenaRender.cadena(vk, id, new net.minecraft.world.phys.Vec3(der[0], der[1], der[2]),
                        new net.minecraft.world.phys.Vec3(izq[0], izq[1], izq[2]), 0.42, -1e9, luz, 0.42);
            }
            default -> {
            }
        }
    }

    /** Una argolla de esposa alrededor de la muñeca ({@code cx}: el centro del brazo, -1 el derecho y 1 el izquierdo). */
    private static void argolla(VertexConsumer vc, PoseStack ps, float cx, int luz) {
        caja(vc, ps, cx - 2.6F, 8.1F, -2.6F, cx + 2.6F, 9.7F, 2.6F, 0xFF9DA2AB, luz);
        // el filo de arriba y abajo más oscuro y la cerradura
        caja(vc, ps, cx - 2.7F, 8.6F, -2.7F, cx + 2.7F, 9.2F, 2.7F, 0xFF6F737C, luz);
        caja(vc, ps, cx - 0.6F, 8.3F, -3.2F, cx + 0.6F, 9.5F, -2.6F, 0xFF5A5E66, luz);
    }

    /** Una punta de la venda colgando del nudo (girada un poco de lado). */
    private static void punta(VertexConsumer vc, PoseStack ps, float x, float y, float z, float giro, int luz) {
        ps.pushPose();
        ps.translate(x / 16F, y / 16F, z / 16F);
        ps.mulPose(Axis.ZP.rotationDegrees(giro));
        ps.mulPose(Axis.XP.rotationDegrees(14F));
        caja(vc, ps, -0.45F, 0F, -0.2F, 0.45F, 3.4F, 0.2F, 0xFF121212, luz);
        ps.popPose();
    }

    /** Dónde queda la muñeca de un brazo (en el espacio de la cámara, para dibujar la cadena con una pila vacía). */
    private static float[] muneca(PoseStack ps, net.minecraft.client.model.geom.ModelPart brazo, float lado) {
        ps.pushPose();
        brazo.translateAndRotate(ps);
        org.joml.Vector4f v = new org.joml.Vector4f(lado * 1F / 16F, 8.9F / 16F, -0.4F / 16F, 1F).mul(ps.last().pose());
        ps.popPose();
        return new float[] {v.x(), v.y(), v.z()};
    }

    /** Una caja de color (medidas en pixeles del modelo, 1/16 de bloque). */
    private static void caja(VertexConsumer vc, PoseStack ps, float x0, float y0, float z0, float x1, float y1, float z1, int argb, int luz) {
        float s = 1 / 16F;
        x0 *= s;
        y0 *= s;
        z0 *= s;
        x1 *= s;
        y1 *= s;
        z1 *= s;
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        int r = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255, a = argb >>> 24;
        // seis caras
        cara(vc, m, n, r, g, b, a, luz, 0, -1, 0, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
        cara(vc, m, n, r, g, b, a, luz, 0, 1, 0, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0);
        cara(vc, m, n, r, g, b, a, luz, 0, 0, -1, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0);
        cara(vc, m, n, r, g, b, a, luz, 0, 0, 1, x1, y0, z1, x1, y1, z1, x0, y1, z1, x0, y0, z1);
        cara(vc, m, n, r, g, b, a, luz, -1, 0, 0, x0, y0, z1, x0, y1, z1, x0, y1, z0, x0, y0, z0);
        cara(vc, m, n, r, g, b, a, luz, 1, 0, 0, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1);
    }

    private static void cara(VertexConsumer vc, Matrix4f m, Matrix3f n, int r, int g, int b, int a, int luz, float nx, float ny, float nz,
            float... p) {
        for (int i = 0; i < 4; i++) {
            vc.vertex(m, p[i * 3], p[i * 3 + 1], p[i * 3 + 2]).color(r, g, b, a).uv(0.5F, 0.5F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(luz)
                    .normal(n, nx, ny, nz).endVertex();
        }
    }
}
