package com.endupdate.client;

import com.axeliscore.cine.client.CamaraCine;
import com.axeliscore.ui.Ui;
import com.endupdate.dragon.Guardian;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;

/**
 * La entrada del dragón: la cámara lo ve subir del Vacío desde la orilla de la isla, lo sigue al centro y se queda abajo de él mientras
 * ruge. Agacharse o saltar la corta.
 */
public final class CamaraEntrada {
    private static final float DURA = Guardian.T_ENTRA / 20F - 0.5F, CAMBIA = Guardian.T_SUBE / 20F - 0.3F;
    private static int visto = -1;
    private static boolean mia;

    private CamaraEntrada() {
    }

    static void init() {
        MinecraftForge.EVENT_BUS.addListener(CamaraEntrada::tick);
    }

    private static void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || mc.level == null || mc.player == null) {
            return;
        }
        if (mia) {
            if (!CamaraCine.activa()) {
                mia = false;
            } else if (CamaraCine.tiempo() > 0.8F && (mc.options.keyShift.isDown() || mc.options.keyJump.isDown())) {
                CamaraCine.soltar();
                mia = false;
            }
            return;
        }
        for (Guardian g : mc.level.getEntitiesOfClass(Guardian.class, mc.player.getBoundingBox().inflate(230))) {
            if (g.momento() != Guardian.ENTRA && g.getId() == visto) {
                visto = -1;
            }
            if (g.momento() == Guardian.ENTRA && g.getId() != visto && !mc.player.isSpectator() && !CamaraCine.activa()) {
                visto = g.getId();
                empezar(mc, g);
                return;
            }
        }
    }

    private static double piso(Minecraft mc, double x, double z) {
        int h = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
        return h < 40 ? 62 : Math.min(h, 76);
    }

    private static void empezar(Minecraft mc, Guardian g) {
        double a = g.anguloDeEntrada(), c = Math.cos(a), s = Math.sin(a);
        Vec3 yo = mc.player.position();
        double r = Math.max(1, Math.hypot(yo.x, yo.z));
        // primero, afuera del círculo de torres, cerca de la orilla; luego, entre el portal y el jugador, que es hacia donde él mira al rugir
        // siempre alrededor del centro: entra por el mismo hueco entre torres que el dragón y luego da la vuelta por dentro del círculo
        double lado = Mth.wrapDegrees(Math.toDegrees(Math.atan2(yo.z, yo.x) - a)), y1 = piso(mc, c * 57, s * 57) + 7, y2 = piso(mc, yo.x / r * 31, yo.z / r * 31) + 8;
        float[] tarde = {0};
        CamaraCine.tomar(new CamaraCine.Toma() {
            private Vec3 mira;

            @Override
            public Vec3 donde(float t) {
                float k = Mth.clamp((t - CAMBIA) / 3.2F, 0, 1), dentro = Ui.ease(Mth.clamp(k / 0.55F, 0, 1)), vuelta = Ui.ease(Mth.clamp((k - 0.35F) / 0.65F, 0, 1));
                double g1 = a + Math.toRadians((lado > 0 ? 7 : -7) * (1 - dentro) + lado * vuelta), rr = Mth.lerp(dentro, 57, 31);
                return new Vec3(Math.cos(g1) * rr, Mth.lerp(dentro, y1, y2) + Math.sin(dentro * Math.PI) * 5, Math.sin(g1) * rr);
            }

            @Override
            public Vec3 mira(float t) {
                Vec3 q = g.getPosition(mc.getFrameTime()).add(0, 5.5, 0);
                // mientras sigue abajo, se mira la orilla por donde va a salir, no el piso
                q = new Vec3(q.x, Math.max(q.y, y1 - 3), q.z);
                float dt = Math.max(0, t - tarde[0]);
                tarde[0] = t;
                // lo sigue con un poco de retraso, como quien voltea la cabeza
                mira = mira == null ? q : mira.lerp(q, 1 - Math.exp(-dt * 7));
                return mira;
            }
        }, DURA);
        mia = true;
        mc.gui.setOverlayMessage(Component.translatable("end_update.dragon.saltar", mc.options.keyShift.getTranslatedKeyMessage()), false);
    }
}
