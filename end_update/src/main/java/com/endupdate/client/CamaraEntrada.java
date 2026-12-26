package com.endupdate.client;

import com.axeliscore.cine.client.CamaraCine;
import com.axeliscore.plat.Plat;
import com.axeliscore.ui.Ui;
import com.endupdate.dragon.Guardian;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * La entrada del dragón: la cámara mira la grieta que se abre en el cielo, lo sigue mientras rodea las torres y lo recibe de frente cuando
 * se deja caer al centro y ruge. Agacharse o saltar la corta.
 */
public final class CamaraEntrada {
    private static final float DURA = Guardian.T_ENTRA / 20F - 0.5F;
    private static int visto = -1;
    private static boolean mia;

    private CamaraEntrada() {
    }

    static void init() {
        VerCliente.cadaTick(CamaraEntrada::tick);
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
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
        for (Guardian g : Pantalla.dragones(mc)) {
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
        double a = g.anguloDeEntrada(), piso = piso(mc, Math.cos(a) * 28, Math.sin(a) * 28);
        float[] tarde = {0};
        CamaraCine.tomar(new CamaraCine.Toma() {
            private Vec3 mira;

            @Override
            public Vec3 donde(float t) {
                // casi quieta, por dentro del círculo de torres: ninguna queda entre ella y él. Baja un poco mientras él se deja caer
                float k = Ui.ease(Mth.clamp((t - 1.2F) / 6F, 0, 1));
                double g1 = a - Math.toRadians(20 * (1 - k)), rr = Mth.lerp(k, 24, 30);
                return new Vec3(Math.cos(g1) * rr, piso + Mth.lerp(k, 9, 5.5), Math.sin(g1) * rr);
            }

            @Override
            public Vec3 mira(float t) {
                Vec3 q = g.getPosition(VerCliente.parcial(mc)).add(0, g.oculto() ? 0 : 5.5, 0);
                float dt = Math.max(0, t - tarde[0]);
                tarde[0] = t;
                // lo sigue con un poco de retraso, como quien voltea la cabeza
                mira = mira == null ? q : mira.lerp(q, 1 - Math.exp(-dt * 8));
                return mira;
            }
        }, DURA);
        mia = true;
        Plat.msg(mc.player, Component.translatable("end_update.dragon.saltar", mc.options.keyShift.getTranslatedKeyMessage()), true);
    }
}
