package com.axelismon.client;

import com.axelismon.Axelismon;
import com.axelismon.CajaPayload;
import com.axelismon.Cosas;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.model.loading.v1.FabricBakedModelManager;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Las cajas en el mundo: la tapa que se abre y el espectáculo del premio. Todo pasa arriba de la caja, a la vista de cualquiera que esté cerca:
 * entra la llave, tiembla, se abre con un chorro de luz, van saliendo premios cada vez más lento y el último se queda flotando y vuela a su dueño.
 */
public final class CajaCliente implements BlockEntityRenderer<Cosas.CajaEntidad> {
    /** Del color de cada ciudad; el 0 (sin ciudad) usa el de la caja. */
    static final int[] ZONAS = {0, 0x6FBF5A, 0xF58FB9, 0xD9824A, 0x3FA9E0, 0xCDEBF7, 0x7A6AC9, 0xE8502E, 0xA6D94A, 0xF2C230};
    private static final Map<String, Integer> PROPIO = Map.of("comun", 0xE08A4A, "rara", 0x4FA3FF, "epica", 0xB05CFF, "evento", 0xFFD257, "legendaria", 0x3DF0D0);

    // los tiempos, en segundos (el servidor entrega a los 5.2 y la libera a los 6.1)
    private static final float LLAVE = 0.75f;
    private static final float ABRE = 1.15f;
    private static final float PARA = 4.1f;
    private static final float VUELA = 5.0f;
    private static final float CIERRA = 5.35f;
    private static final float TOTAL = 6f;

    private static final class Show {
        CajaPayload p;
        List<IconoPremio> tira;
        int nace;
        int paso = -1;
        int parte;
    }

    private static final Map<BlockPos, Show> SHOWS = new HashMap<>();
    /** En ticks, y se detiene con el juego en pausa: así va siempre igual que el servidor. */
    private static int reloj;

    static void registrar() {
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (!mc.isPaused()) {
                reloj++;
            }
        });
        ModelLoadingPlugin.register(c -> Cosas.CAJAS.forEach(t -> c.addModels(tapa(t), base(t))));
        BlockEntityRenderers.register(Cosas.cajaEntidad, c -> new CajaCliente());
        Block[] b = Cosas.CAJA.values().toArray(new Block[0]);
        for (Block x : b) {
            BlockRenderLayerMap.INSTANCE.putBlock(x, RenderType.cutout());
        }
        ColorProviderRegistry.BLOCK.register((s, w, p, i) -> color(s), b);
        ColorProviderRegistry.ITEM.register((s, i) -> 0xFF000000 | color(Block.byItem(s.getItem()).defaultBlockState()), b);
        ClientPlayNetworking.registerGlobalReceiver(CajaPayload.TYPE, (p, c) -> {
            if (p.gana() < 0) {
                c.client().setScreen(new PantallaCaja(p));
                return;
            }
            Show s = new Show();
            s.p = p;
            s.tira = p.premios().stream().map(IconoPremio::leer).toList();
            s.nace = reloj;
            SHOWS.put(p.pos(), s);
        });
        ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> SHOWS.clear());
    }

    private static ResourceLocation tapa(String t) {
        return ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "block/caja_" + t + "_tapa");
    }

    private static ResourceLocation base(String t) {
        return ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "block/caja_" + t);
    }

    private static void pieza(Minecraft mc, ResourceLocation cual, BlockState st, PoseStack ps, MultiBufferSource buf, int luz) {
        BakedModel m = ((FabricBakedModelManager) mc.getModelManager()).getModel(cual);
        if (m != null) {
            int k = color(st);
            mc.getBlockRenderer().getModelRenderer().renderModel(ps.last(), buf.getBuffer(RenderType.cutout()), st, m, (k >> 16 & 255) / 255f, (k >> 8 & 255) / 255f, (k & 255) / 255f, luz, OverlayTexture.NO_OVERLAY);
        }
    }

    static int color(BlockState s) {
        int z = s.getValue(Cosas.Caja.ZONA);
        return z > 0 ? ZONAS[z] : PROPIO.get(((Cosas.Caja) s.getBlock()).tipo);
    }

    @Override
    public int getViewDistance() {
        return 72;
    }

    @Override
    public boolean shouldRenderOffScreen(Cosas.CajaEntidad e) {
        return true;
    }

    private static float suave(float a, float b, float t) {
        float k = Mth.clamp((t - a) / (b - a), 0, 1);
        return k * k * (3 - 2 * k);
    }

    @Override
    public void render(Cosas.CajaEntidad e, float pt, PoseStack ps, MultiBufferSource buf, int luz, int capa) {
        BlockState st = e.getBlockState();
        if (!(st.getBlock() instanceof Cosas.Caja c)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Show s = SHOWS.get(e.getBlockPos());
        float t = s == null ? -1 : (reloj - s.nace + (mc.isPaused() ? 0 : pt)) / 20f;
        if (s != null && t > TOTAL) {
            SHOWS.remove(e.getBlockPos());
            s = null;
            t = -1;
        }
        float giro = switch (st.getValue(HorizontalDirectionalBlock.FACING)) {
            case EAST -> -90;
            case SOUTH -> 180;
            case WEST -> 90;
            default -> 0;
        } - (st.getValue(Cosas.Caja.GIRADA) ? 45 : 0);
        // sin nadie abriéndola: si traes su llave en la mano se asoma la luz
        boolean tienta = s == null && mc.player != null && mc.player.getMainHandItem().is(Cosas.LLAVE.get(c.tipo)) && mc.player.distanceToSqr(e.getBlockPos().getCenter()) < 36;
        float hora = (Util.getMillis() % 100000L) / 1000f;
        float abierta = tienta ? 7 + 3 * Mth.sin(hora * 5) : 0;
        float tiembla = 0;
        if (s != null) {
            tiembla = t < ABRE - 0.15f && t > 0.35f ? (t - 0.35f) * 3.2f : 0;
            float golpe = t > ABRE - 0.15f ? 1 - (float) Math.exp(-(t - ABRE + 0.15f) * 9) * Mth.cos((t - ABRE + 0.15f) * 16) : 0;
            abierta = 108 * golpe * (1 - suave(CIERRA, CIERRA + 0.35f, t));
            sucesos(s, t, e.getBlockPos());
        }
        int colorCaja = 0xFF000000 | (s != null ? s.p.color() : PROPIO.get(c.tipo));

        ps.pushPose();
        ps.translate(0.5, 0, 0.5);
        ps.mulPose(Axis.YP.rotationDegrees(giro));
        ps.translate(-0.5, 0, -0.5);
        if (st.getValue(Cosas.Caja.GIRADA)) {
            pieza(mc, base(c.tipo), st, ps, buf, luz);
        }
        // la tapa, que gira en su bisagra de atrás
        ps.pushPose();
        float mueve = tiembla * Mth.sin(t * 62);
        ps.translate(0.5, 9 / 16f, 15 / 16f);
        ps.mulPose(Axis.ZP.rotationDegrees(mueve));
        ps.mulPose(Axis.XP.rotationDegrees(abierta + Math.abs(mueve) * 0.8f));
        ps.translate(-0.5, -9 / 16f, -15 / 16f);
        pieza(mc, tapa(c.tipo), st, ps, buf, luz);
        ps.popPose();
        // la llave entra en la cerradura y gira
        if (s != null && t < ABRE) {
            float entra = suave(0, 0.4f, t);
            ps.pushPose();
            ps.translate(0.5, 0.62, -0.9 + 0.78 * entra);
            ps.mulPose(Axis.ZP.rotationDegrees(45 + 90 * suave(0.45f, LLAVE, t)));
            float k = 0.5f * suave(0, 0.2f, t);
            ps.scale(k, k, k);
            mc.getItemRenderer().renderStatic(new ItemStack(Cosas.LLAVE.get(c.tipo)), ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, ps, buf, mc.level, 0);
            ps.popPose();
        }
        ps.popPose();

        if (s != null && t > ABRE - 0.15f) {
            espectaculo(mc, s, t, ps, buf, colorCaja, e.getBlockPos(), pt);
        }
        letrero(mc, s, t, c, ps, buf, colorCaja, e.getBlockPos());
    }

    // ------------------------------------------------------------------ lo que sale

    /** En qué punto de la tira va: rápido al principio y casi detenido al final. */
    private static float avance(float t, int gana) {
        float k = Mth.clamp((t - ABRE) / (PARA - ABRE), 0, 1);
        float r = 1 - k;
        return gana * (1 - r * r * r);
    }

    private static void espectaculo(Minecraft mc, Show s, float t, PoseStack ps, MultiBufferSource buf, int color, BlockPos pos, float pt) {
        IconoPremio g = s.tira.get(s.p.gana());
        float fuera = 1 - suave(CIERRA, CIERRA + 0.3f, t);
        float gano = suave(PARA, PARA + 0.25f, t);
        int c = gano > 0 ? mezcla(color, g.color(), gano) : color;
        // chorro de luz que sale de la caja: abanico que gira despacio
        VertexConsumer v = buf.getBuffer(RenderType.dragonRays());
        float nace = suave(ABRE - 0.15f, ABRE + 0.25f, t) * fuera;
        for (int i = 0; i < 7; i++) {
            ps.pushPose();
            ps.translate(0.5, 0.52, 0.5);
            ps.mulPose(Axis.YP.rotationDegrees(i * 360f / 7 + t * 24));
            float alto = (1.1f + 0.35f * Mth.sin(t * 3 + i * 1.7f) + gano * 0.9f) * nace;
            rayo(v, ps.last().pose(), 0.05f, 0.30f + 0.08f * (i % 3), alto, 0.32f, c, 0.30f * nace);
            ps.popPose();
        }
        // cuando ya se sabe qué salió, una columna de su color; los legendarios llegan hasta el cielo
        if (gano > 0) {
            float alto = switch (g.rareza()) {
                case "legendario" -> 40;
                case "epico" -> 9;
                case "raro" -> 4;
                default -> 2;
            };
            for (int i = 0; i < 4; i++) {
                ps.pushPose();
                ps.translate(0.5, 0.55, 0.5);
                ps.mulPose(Axis.YP.rotationDegrees(i * 45 + t * 40));
                rayo(v, ps.last().pose(), 0.13f, 0.13f, alto * gano * fuera, 0, g.color(), 0.24f * gano * fuera);
                ps.popPose();
            }
        }
        // los premios suben en fila; el que está a media altura es el que "va ganando"
        float va = avance(t, s.p.gana());
        int cerca = Math.round(va);
        for (int i = Math.max(0, cerca - 1); i <= Math.min(s.tira.size() - 1, cerca + 1); i++) {
            float d = va - i;
            float k = Math.max(0, 1 - Math.abs(d) * 0.62f) * suave(ABRE - 0.1f, ABRE + 0.15f, t);
            if (i != s.p.gana() || t < PARA) {
                k *= 1 - gano;
            }
            if (k <= 0.02f) {
                continue;
            }
            Vec3 donde = new Vec3(0.5, 1.72 + d * 0.72, 0.5);
            float tam = 0.95f * k;
            if (i == s.p.gana() && gano > 0) {
                float salto = suave(PARA, PARA + 0.18f, t) - 0.5f * suave(PARA + 0.18f, PARA + 0.4f, t);
                tam = 0.95f + 0.5f * salto;
                donde = donde.add(0, 0.06 * Mth.sin(t * 4), 0);
                float vuela = suave(VUELA, VUELA + 0.4f, t);
                Entity q = mc.level == null ? null : mc.level.getEntity(s.p.quien());
                if (vuela > 0) {
                    Vec3 a = q == null ? donde.add(0, 1, 0) : q.getPosition(pt).add(0, q.getBbHeight() * 0.6, 0).subtract(Vec3.atLowerCornerOf(pos));
                    donde = donde.lerp(a, vuela).add(0, Math.sin(vuela * Math.PI) * 0.5, 0);
                    tam *= 1 - vuela * 0.9f;
                }
            }
            if (t < VUELA + 0.4f) {
                cosa(mc, s.tira.get(i), donde, tam, t, ps, buf);
            }
        }
        if (gano > 0 && t < VUELA) {
            float a = gano * (1 - suave(VUELA - 0.2f, VUELA, t));
            texto(mc, Pincel.fina(g.completo()), 0.5, 2.55, 0.5, 0.019f, 0xFFFFFFFF, a, ps, buf);
            texto(mc, Pincel.negra(g.comoRareza()), 0.5, 2.80, 0.5, 0.015f, g.color(), a, ps, buf);
        }
    }

    private static void cosa(Minecraft mc, IconoPremio p, Vec3 q, float tam, float t, PoseStack ps, MultiBufferSource buf) {
        ps.pushPose();
        ps.translate(q.x, q.y, q.z);
        if (p.moneda()) {
            // la moneda de Axelis dando vueltas, por los dos lados
            ps.mulPose(Axis.YP.rotationDegrees(t * 260));
            ps.scale(tam, tam, tam);
            VertexConsumer v = buf.getBuffer(RenderType.entityCutoutNoCull(Logo.textura()));
            PoseStack.Pose l = ps.last();
            float r = 0.42f;
            for (int lado = -1; lado <= 1; lado += 2) {
                for (int i = 0; i < 4; i++) {
                    float x = i == 0 || i == 3 ? -r : r;
                    float y = i < 2 ? -r : r;
                    v.addVertex(l, x * lado, y, 0.02f * lado).setColor(-1).setUv(x > 0 ? 1 : 0, y > 0 ? 0 : 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT)
                            .setNormal(l, 0, 0, lado);
                }
            }
        } else {
            // de frente a quien lo mira (de canto no se distinguen), meciéndose un poco
            ps.mulPose(Axis.YP.rotationDegrees(-mc.gameRenderer.getMainCamera().getYRot() + 28 * Mth.sin(t * 2.4f)));
            ps.scale(tam, tam, tam);
            mc.getItemRenderer().renderStatic(p.cosa(), ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, ps, buf, mc.level, 0);
        }
        ps.popPose();
    }

    private static int mezcla(int a, int b, float k) {
        int r = Math.round(Mth.lerp(k, a >> 16 & 255, b >> 16 & 255));
        int g = Math.round(Mth.lerp(k, a >> 8 & 255, b >> 8 & 255));
        int z = Math.round(Mth.lerp(k, a & 255, b & 255));
        return 0xFF000000 | r << 16 | g << 8 | z;
    }

    /** Un rayo plano: ancho abajo y arriba, hacia afuera, y se desvanece arriba. Por los dos lados. */
    private static void rayo(VertexConsumer v, Matrix4f m, float abajo, float arriba, float alto, float afuera, int c, float a) {
        int r = c >> 16 & 255;
        int g = c >> 8 & 255;
        int b = c & 255;
        int q = Math.round(255 * Mth.clamp(a, 0, 1));
        // de a triángulos: este dibujo suma luz pero no tapa a los premios ni a las letras
        for (int l = 0; l < 2; l++) {
            float s = l == 0 ? 1 : -1;
            v.addVertex(m, -abajo * s, 0, 0).setColor(r, g, b, q);
            v.addVertex(m, abajo * s, 0, 0).setColor(r, g, b, q);
            v.addVertex(m, arriba * s, alto, afuera).setColor(r, g, b, 0);
            v.addVertex(m, -abajo * s, 0, 0).setColor(r, g, b, q);
            v.addVertex(m, arriba * s, alto, afuera).setColor(r, g, b, 0);
            v.addVertex(m, -arriba * s, alto, afuera).setColor(r, g, b, 0);
        }
    }

    // ------------------------------------------------------------------ letras flotando

    private static void letrero(Minecraft mc, Show s, float t, Cosas.Caja c, PoseStack ps, MultiBufferSource buf, int color, BlockPos pos) {
        if (mc.player == null || mc.options.hideGui) {
            return;
        }
        double lejos = Math.sqrt(mc.player.distanceToSqr(pos.getCenter()));
        float a = 1 - suave(9, 13, (float) lejos);
        if (a <= 0.03f) {
            return;
        }
        if (s == null) {
            texto(mc, Pincel.negra(c.getName().getString()), 0.5, 1.32, 0.5, 0.017f, color, a, ps, buf);
        } else if (t < ABRE) {
            texto(mc, Pincel.fina(s.p.jugador()), 0.5, 1.32, 0.5, 0.016f, 0xFFFFFFFF, a, ps, buf);
        }
    }

    private static void texto(Minecraft mc, Component c, double x, double y, double z, float k, int color, float a, PoseStack ps, MultiBufferSource buf) {
        ps.pushPose();
        ps.translate(x, y, z);
        ps.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        ps.translate(0, 0, 0.45); // delante de la luz
        ps.scale(k, -k, k);
        Font f = mc.font;
        float w = f.width(c);
        // una sombra propia para que se lea sobre cualquier fondo
        int negro = Pincel.alfa(0xFF0B0C12, 0.85f * a);
        for (int i = 0; i < 4; i++) {
            ps.pushPose();
            ps.translate(i == 0 ? 1 : i == 1 ? -1 : 0, i == 2 ? 1 : i == 3 ? -1 : 0, -0.03);
            f.drawInBatch(c, -w / 2, 0, negro, false, ps.last().pose(), buf, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
            ps.popPose();
        }
        f.drawInBatch(c, -w / 2, 0, Pincel.alfa(color, a), false, ps.last().pose(), buf, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        ps.popPose();
    }

    // ------------------------------------------------------------------ sonidos y chispas, cada uno una vez

    private static void suena(BlockPos p, String que, float tono, float fuerza) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && com.axelismon.Config.actual.sonidos) {
            ResourceLocation r = que.contains(":") ? ResourceLocation.parse(que) : ResourceLocation.fromNamespaceAndPath(Axelismon.ID, que);
            mc.level.playLocalSound(p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5, SoundEvent.createVariableRangeEvent(r), SoundSource.BLOCKS, fuerza, tono, false);
        }
    }

    private static void chispas(BlockPos p, int color, int n, double fuerza, double y) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        Vector3f c = new Vector3f((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f);
        for (int i = 0; i < n; i++) {
            double a = mc.level.random.nextDouble() * Math.PI * 2;
            double r = 0.25 + mc.level.random.nextDouble() * 0.5 * fuerza;
            mc.level.addParticle(new DustParticleOptions(c, 0.7f + mc.level.random.nextFloat() * 0.6f), p.getX() + 0.5 + Math.cos(a) * r, p.getY() + y + mc.level.random.nextDouble() * 0.7 * fuerza,
                    p.getZ() + 0.5 + Math.sin(a) * r, 0, 0, 0);
        }
    }

    private static void sucesos(Show s, float t, BlockPos p) {
        IconoPremio g = s.tira.get(s.p.gana());
        if (s.parte == 0 && t > 0.42f) {
            s.parte = 1;
            suena(p, "clic", 0.7f, 1f);
        }
        if (s.parte == 1 && t > ABRE - 0.15f) {
            s.parte = 2;
            suena(p, "portal", 1.5f, 0.8f);
            suena(p, "abre", 0.8f, 1f);
            chispas(p, s.p.color(), 26, 1.2, 0.7);
        }
        if (s.parte == 2 && t > ABRE) {
            int i = Math.round(avance(t, s.p.gana()));
            if (i != s.paso) {
                s.paso = i;
                suena(p, "ruleta_tic", 0.8f + 0.7f * i / Math.max(1, s.p.gana()), 0.9f);
            }
        }
        if (s.parte == 2 && t > PARA) {
            s.parte = 3;
            boolean leg = g.rareza().equals("legendario");
            suena(p, leg || g.rareza().equals("epico") ? "medalla" : "ruleta_gana", 1f, 1.1f);
            if (leg) {
                suena(p, "final", 1f, 1f);
            }
            chispas(p, g.color() & 0xFFFFFF, leg ? 55 : g.rareza().equals("epico") ? 55 : 22, leg ? 3 : 1.4, 1.1);
        }
        if (s.parte == 3 && t > CIERRA + 0.2f) {
            s.parte = 4;
            suena(p, "cierra", 0.8f, 1f);
        }
    }
}
