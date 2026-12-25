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
        Vec3 uno = new Vec3(c * 56 - s * 15, 0, s * 56 + c * 15), dos = new Vec3(yo.x / r * 31, 0, yo.z / r * 31);
        Vec3 p1 = uno.add(0, piso(mc, uno.x, uno.z) + 9, 0), p2 = dos.add(0, piso(mc, dos.x, dos.z) + 8, 0);
        float[] tarde = {0};
        CamaraCine.tomar(new CamaraCine.Toma() {
            private Vec3 mira;

            @Override
            public Vec3 donde(float t) {
                float k = Ui.ease(Mth.clamp((t - CAMBIA) / 2.4F, 0, 1));
                // de una a otra por encima, para no atravesar el piso ni las torres bajas
                return p1.lerp(p2, k).add(0, Math.sin(k * Math.PI) * 12, 0);
            }

            @Override
            public Vec3 mira(float t) {
                Vec3 q = g.getPosition(mc.getFrameTime()).add(0, 5.5, 0);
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
