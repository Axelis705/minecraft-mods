package com.axelismon.client;

import com.axelismon.Aviso;
import com.axelismon.DuenoPayload;
import com.axelismon.EquipoPayload;
import com.axelismon.RespuestaPayload;
import com.axelismon.SenalPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Lo que se marca: el marcador que cada quien pone en el mapa (se ve en la pantalla con su distancia hasta llegar), lo que se señala con la rueda del ratón
 * (dura unos segundos) y de quién es cada Pokémon raro. Del equipo también se ven los suyos, cada quien con su color.
 */
public final class Marcas {
    private Marcas() {
    }

    private record Senal(Vec3 donde, int entidad, long desde) {
    }

    private static final int[] COLORES = {0xF2C14E, 0x6FC3E8, 0x7BD66A, 0xB58CF0, 0xFF8B6B, 0xF58FB9, 0x5ED6C0, 0xE8E4DC};
    private static final int LLEGA = 6;
    private static final long DURA = 10_000;

    static EquipoPayload equipo;
    private static final Map<UUID, Senal> SENALES = new HashMap<>();
    private static final Map<Integer, DuenoPayload> DUENOS = new HashMap<>();
    private static final Matrix4f VISTA = new Matrix4f();
    private static Vec3 camara = Vec3.ZERO;
    private static long ultima;

    static void registrar() {
        ClientPlayNetworking.registerGlobalReceiver(EquipoPayload.TYPE, (p, c) -> equipo = p);
        ClientPlayNetworking.registerGlobalReceiver(SenalPayload.TYPE, (p, c) -> {
            SENALES.put(p.quien(), new Senal(new Vec3(p.x(), p.y(), p.z()), p.entidad(), Util.getMillis()));
            Sonidos.tocar("clic", 1.6f, 0.7f);
        });
        ClientPlayNetworking.registerGlobalReceiver(DuenoPayload.TYPE, (p, c) -> DUENOS.put(p.entidad(), p));
        ClientEntityEvents.ENTITY_UNLOAD.register((e, w) -> DUENOS.remove(e.getId()));
        ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> c.execute(() -> {
            equipo = null;
            SENALES.clear();
            DUENOS.clear();
        }));
        ClientTickEvents.END_CLIENT_TICK.register(Marcas::tick);
        WorldRenderEvents.LAST.register(c -> {
            if (c.projectionMatrix() != null && c.positionMatrix() != null) {
                VISTA.set(c.projectionMatrix()).mul(c.positionMatrix());
                camara = c.camera().getPosition();
            }
        });
        HudRenderCallback.EVENT.register((g, dt) -> dibujar(g, dt.getGameTimeDeltaPartialTick(false)));
    }

    // ------------------------------------------------------------------ poner y quitar

    static int color(int i) {
        return 0xFF000000 | COLORES[Math.floorMod(i, COLORES.length)];
    }

    static int lugar(UUID u) {
        if (equipo != null) {
            for (int i = 0; i < equipo.miembros().size(); i++) {
                if (equipo.miembros().get(i).id().equals(u)) {
                    return i;
                }
            }
        }
        return -1;
    }

    static EquipoPayload.Miembro mio() {
        Minecraft mc = Minecraft.getInstance();
        int i = mc.player == null ? -1 : lugar(mc.player.getUUID());
        return i < 0 ? null : equipo.miembros().get(i);
    }

    static void pedir(String que) {
        if (ClientPlayNetworking.canSend(RespuestaPayload.TYPE)) {
            ClientPlayNetworking.send(new RespuestaPayload("equipo", que));
        }
    }

    static void poner(int x, int z) {
        pedir("marca|" + x + "|" + z);
        Sonidos.tocar("clic", 1.3f, 0.7f);
    }

    static void quitar() {
        pedir("sinmarca");
        Sonidos.tocar("clic", 0.8f, 0.5f);
    }

    private static void tick(Minecraft mc) {
        if (mc.player == null) {
            return;
        }
        EquipoPayload.Miembro m = mio();
        if (m != null && m.marca() && mc.player.tickCount % 10 == 0 && Math.hypot(mc.player.getX() - m.mx() - 0.5, mc.player.getZ() - m.mz() - 0.5) < LLEGA) {
            pedir("sinmarca");
            Avisos.poner(Aviso.Icono.PALOMITA, Aviso.VERDE, "¡Llegaste!", "Este era tu marcador", "aviso");
        }
        SENALES.values().removeIf(s -> Util.getMillis() - s.desde > DURA);
    }

    /** La rueda del ratón: señala lo que se está viendo. Devuelve true si no hay que hacer lo de siempre (buscar ese bloque en la barra). */
    public static boolean senalar() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.screen != null || mc.player.isSpectator() || equipo == null) {
            return false;
        }
        long ya = Util.getMillis();
        if (ya - ultima < 450) {
            return !mc.player.isCreative();
        }
        Vec3 ojo = mc.player.getEyePosition();
        HitResult h = mc.player.pick(200, 1, false);
        Vec3 fin = h.getType() == HitResult.Type.MISS ? ojo.add(mc.player.getViewVector(1).scale(200)) : h.getLocation();
        var e = ProjectileUtil.getEntityHitResult(mc.player, ojo, fin, mc.player.getBoundingBox().expandTowards(fin.subtract(ojo)).inflate(1), x -> !x.isSpectator() && x instanceof LivingEntity && x.isPickable(),
                ojo.distanceToSqr(fin));
        if (e == null && h.getType() == HitResult.Type.MISS) {
            return false;
        }
        ultima = ya;
        Vec3 p = e != null ? e.getEntity().position() : fin;
        int id = e != null ? e.getEntity().getId() : -1;
        SENALES.put(mc.player.getUUID(), new Senal(p, id, ya));
        pedir(String.format(Locale.ROOT, "senal|%.1f|%.1f|%.1f|%d", p.x, p.y, p.z, id));
        Sonidos.tocar("clic", 1.6f, 0.7f);
        // en creativo se sigue tomando el bloque, como siempre
        return !mc.player.isCreative();
    }

    // ------------------------------------------------------------------ en la pantalla

    /** Dónde cae ese punto del mundo en la pantalla: x, y, y 1 si se ve (0 = está detrás o fuera, y va pegado a la orilla). */
    private static float[] pantalla(Vec3 p, int w, int h) {
        Vec3 d = p.subtract(camara);
        Vector4f v = VISTA.transform(new Vector4f((float) d.x, (float) d.y, (float) d.z, 1));
        boolean detras = v.w <= 0.05f;
        float q = Math.max(0.05f, Math.abs(v.w));
        float x = v.x / q;
        float y = v.y / q;
        if (detras) {
            float l = Math.max(0.001f, Math.max(Math.abs(x), Math.abs(y)));
            x = x / l * 2;
            y = y / l * 2;
        }
        float px = (x * 0.5f + 0.5f) * w;
        float py = (0.5f - y * 0.5f) * h;
        float a = Mth.clamp(px, 26, w - 26);
        float b = Mth.clamp(py, 30, h - 64);
        return new float[]{a, b, !detras && Math.abs(a - px) < 1 && Math.abs(b - py) < 1 ? 1 : 0};
    }

    private static void dibujar(GuiGraphics g, float pt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui || EnBatalla.si() || mc.getDebugOverlay().showDebugScreen()) {
            return;
        }
        int w = g.guiWidth();
        int h = g.guiHeight();
        duenos(g, mc, w, h, pt);
        if (equipo == null) {
            return;
        }
        for (int i = 0; i < equipo.miembros().size(); i++) {
            EquipoPayload.Miembro m = equipo.miembros().get(i);
            if (m.marca()) {
                double y = mc.level.hasChunk(m.mx() >> 4, m.mz() >> 4) ? mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, m.mx(), m.mz()) + 2 : Math.max(mc.player.getEyeY(), 72);
                Vec3 p = new Vec3(m.mx() + 0.5, y, m.mz() + 0.5);
                float[] q = pantalla(p, w, h);
                pin(g, q[0], q[1], 1, color(i), q[2] > 0 ? 1 : 0.75f);
                metros(g, mc, (int) Math.hypot(mc.player.getX() - p.x, mc.player.getZ() - p.z), m.id().equals(mc.player.getUUID()) ? null : m.nombre(), q, color(i));
            }
            Senal s = SENALES.get(m.id());
            if (s != null) {
                float vida = (Util.getMillis() - s.desde) / 1000f;
                float a = Mth.clamp((DURA / 1000f - vida) * 2, 0, 1);
                Entity e = s.entidad < 0 ? null : mc.level.getEntity(s.entidad);
                Vec3 p = e == null ? s.donde : e.getPosition(pt).add(0, e.getBbHeight() + 0.5, 0);
                float[] q = pantalla(p, w, h);
                float pulso = vida % 1.2f / 1.2f;
                if (vida < 3.6f) {
                    rombo(g, q[0], q[1], 5 + 12 * pulso, color(i), a * (1 - pulso) * 0.6f);
                }
                rombo(g, q[0], q[1], 6.5f, 0xFF15131C, a);
                rombo(g, q[0], q[1], 5, color(i), a);
                rombo(g, q[0], q[1], 1.8f, 0xFFFFFFFF, a);
                String de = m.id().equals(mc.player.getUUID()) ? null : m.nombre();
                metros(g, mc, (int) Math.sqrt(mc.player.distanceToSqr(p)), e != null ? (de == null ? "" : de + ": ") + e.getDisplayName().getString() : de, q, color(i));
            }
        }
    }

    private static void metros(GuiGraphics g, Minecraft mc, int m, String quien, float[] q, int color) {
        Component c = Pincel.fina((quien == null ? "" : quien + "  ") + m + " m");
        texto(g, mc, c, q[0], q[1] + 9, color, 1);
    }

    private static void texto(GuiGraphics g, Minecraft mc, Component c, float x, float y, int color, float a) {
        int an = mc.font.width(c);
        g.pose().pushPose();
        g.pose().translate(Mth.clamp(x - an / 2f, 3, g.guiWidth() - an - 3), y, 0);
        for (int i = 0; i < 4; i++) {
            g.drawString(mc.font, c, i == 0 ? -1 : i == 1 ? 1 : 0, i == 2 ? -1 : i == 3 ? 1 : 0, Pincel.alfa(0xFF15131C, 0.85f * a), false);
        }
        g.drawString(mc.font, c, 0, 0, Pincel.alfa(color, a), false);
        g.pose().popPose();
    }

    private static void duenos(GuiGraphics g, Minecraft mc, int w, int h, float pt) {
        for (DuenoPayload d : DUENOS.values()) {
            Entity e = mc.level.getEntity(d.entidad());
            if (e == null || e.isInvisible() || e.distanceToSqr(mc.player) > 30 * 30 || !mc.player.hasLineOfSight(e)) {
                continue;
            }
            float[] q = pantalla(e.getPosition(pt).add(0, e.getBbHeight() + 0.9, 0), w, h);
            if (q[2] > 0) {
                texto(g, mc, Pincel.fina(d.mio() ? "★ Te salió a ti" : "Es de " + d.nombre()), q[0], q[1] - 12, d.mio() ? 0xFFF2C14E : 0xFFFF8B6B, 1);
            }
        }
    }

    // ------------------------------------------------------------------ los dibujos

    private static final String[] PIN = {"  #####  ", " #ooooo# ", "#ooooooo#", "#oowwwoo#", "#oowwwoo#", "#oowwwoo#", "#ooooooo#", " #ooooo# ", "  #ooo#  ", "  #ooo#  ", "   #o#   ", "    #    "};

    /** Un pin con la punta en ese lugar. */
    static void pin(GuiGraphics g, double x, double y, float k, int color, float a) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(k, k, 1);
        for (int j = 0; j < PIN.length; j++) {
            for (int i = 0; i < 9; i++) {
                char c = PIN[j].charAt(i);
                if (c != ' ') {
                    g.fill(i - 4, j - 12, i - 3, j - 11, Pincel.alfa(c == '#' ? 0xFF15131C : c == 'w' ? 0xFFFFFFFF : color, a));
                }
            }
        }
        g.pose().popPose();
    }

    private static void rombo(GuiGraphics g, float x, float y, float r, int color, float a) {
        if (a < 0.03f) {
            return;
        }
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(45));
        g.pose().scale(r / 8, r / 8, 1);
        g.fill(-6, -6, 6, 6, Pincel.alfa(color, a));
        g.pose().popPose();
    }
}
