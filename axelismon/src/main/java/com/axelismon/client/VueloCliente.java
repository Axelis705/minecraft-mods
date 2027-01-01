package com.axelismon.client;

import com.axelismon.Vuelo;
import com.axelismon.VueloPayload;
import com.axelismon.serie.Permisos;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** El viaje rápido en el cliente: qué paradas tiene, la cámara desde afuera y las nubes que tapan el cambio de lugar. */
final class VueloCliente {
    private VueloCliente() {
    }

    /** Lo último que dijo el servidor (null si no hay viaje rápido). */
    static VueloPayload dato;
    private static int va;
    private static float nubes;
    private static float antes;
    private static int perdido;
    private static boolean volando;
    private static CameraType camara;

    static boolean tiene(int parada) {
        return dato != null && (dato.reclamadas() >> parada & 1) == 1;
    }

    static void registrar() {
        EntityRendererRegistry.register(Vuelo.tipo, VueloRender::new);
        ClientPlayNetworking.registerGlobalReceiver(VueloPayload.TYPE, (p, c) -> {
            dato = p;
            Permisos.clienteFaltan = p.pide() & ~p.permisos();
            if (p.aqui() < 0) {
                Minecraft.getInstance().setScreen(new PantallaPermisos());
            }
            if (p.aqui() > 0) {
                Minecraft.getInstance().setScreen(new PantallaMapa(p.aqui()));
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> {
            dato = null;
            nubes = antes = 0;
            volando = false;
            Permisos.clienteFaltan = 0;
        });
        ClientTickEvents.END_CLIENT_TICK.register(VueloCliente::tick);
        HudRenderCallback.EVENT.register((g, dt) -> dibujar(g, dt.getGameTimeDeltaPartialTick(false)));
    }

    static void ir(int zona) {
        va = zona;
        ClientPlayNetworking.send(new com.axelismon.RespuestaPayload("vuelo", "ir:" + zona));
    }

    private static void tick(Minecraft mc) {
        antes = nubes;
        if (mc.player == null || mc.level == null) {
            nubes = 0;
            return;
        }
        Vuelo v = mc.player.getVehicle() instanceof Vuelo q ? q : null;
        if (v != null && !volando) {
            volando = true;
            camara = mc.options.getCameraType();
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            Sonidos.grito(v.pokemon());
        }
        if (v != null && v.edad < 8) {
            mc.gui.setOverlayMessage(Component.empty(), false); // "presiona Mayús para desmontarte": aquí no aplica
        }
        float quiere = 0;
        if (v != null) {
            perdido = 0;
            if (v.fase() == Vuelo.DESPEGA) {
                quiere = v.edad > Vuelo.ESPERA + Vuelo.SUBE - 24 ? 1 : 0;
            } else if (v.fase() == Vuelo.ATERRIZA) {
                boolean listo = v.edad > 22 && mc.level.getChunkSource().hasChunk(v.chunkPosition().x, v.chunkPosition().z);
                quiere = listo || v.edad > Vuelo.NUBES + 30 ? 0 : 1;
            }
            if (v.avance(0) > 0.25) {
                for (int i = 0; i < 3; i++) {
                    mc.level.addParticle(ParticleTypes.CLOUD, v.getX() + (mc.level.random.nextDouble() - 0.5) * 16, v.getY() + 1 + (mc.level.random.nextDouble() - 0.3) * 8,
                            v.getZ() + (mc.level.random.nextDouble() - 0.5) * 16, 0, -0.02, 0);
                }
            }
        } else if (volando) {
            // entre una canasta y la otra hay un momento sin ninguna
            quiere = nubes > 0.5f && ++perdido < 100 ? 1 : 0;
            if (quiere == 0) {
                volando = false;
                perdido = 0;
                if (camara != null) {
                    mc.options.setCameraType(camara);
                }
            }
        }
        nubes = Mth.clamp(nubes + (quiere > nubes ? 1 / 16f : -1 / 22f), 0, 1);
        if (Math.abs(quiere - nubes) < 0.01f) {
            nubes = quiere;
        }
    }

    private static void dibujar(GuiGraphics g, float pt) {
        float a = Mth.lerp(pt, antes, nubes);
        if (a <= 0.003f) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        int w = g.guiWidth();
        int h = g.guiHeight();
        a = a * a * (3 - 2 * a);
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        int noche = mc.level == null ? 255 : (int) (255 * Mth.clamp(0.35f + 0.65f * mc.level.getSkyDarken(1), 0.35f, 1));
        g.fill(0, 0, w, h, (int) (a * 255) << 24 | noche << 16 | noche << 8 | Math.min(255, noche + 8));
        // pedazos de nube que pasan, cuadrados como los del juego
        float t = net.minecraft.Util.getMillis() % 1_000_000 / 1000f;
        for (int i = 0; i < 46; i++) {
            float s = (i * 0.618034f) % 1;
            int lado = 18 + (int) (s * 60);
            float v = 30 + 90 * ((i * 0.377f) % 1);
            int x = (int) (((i * 97.3f + t * v) % (w + 200)) - 100);
            int y = (int) ((i * 0.7548f) % 1 * (h + 60)) - 30;
            int gris = (int) (noche * (0.90f + 0.08f * ((i * 0.214f) % 1)));
            g.fill(x, y, x + lado * 2, y + lado / 2, (int) (a * 120) << 24 | gris << 16 | gris << 8 | Math.min(255, gris + 10));
        }
        if (va > 0 && a > 0.5f) {
            float q = (a - 0.5f) * 2;
            Component c1 = Pincel.fina("Volando a");
            Component c2 = Pincel.negra(com.axelismon.Paradas.de(va).nombre());
            g.drawString(mc.font, c1, (w - mc.font.width(c1)) / 2, h / 2 - 26, Pincel.alfa(0xFF2B3550, q), false);
            g.pose().translate(w / 2f, h / 2f - 12, 0);
            g.pose().scale(2, 2, 1);
            g.drawString(mc.font, c2, -mc.font.width(c2) / 2 + 1, 1, Pincel.alfa(0xFF2B3550, q * 0.6f), false);
            g.drawString(mc.font, c2, -mc.font.width(c2) / 2, 0, Pincel.alfa(0xFF000000 | CajaCliente.ZONAS[com.axelismon.Paradas.de(va).color], q), false);
        }
        g.pose().popPose();
    }
}
