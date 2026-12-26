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
 * La entrada del dragón: la cámara ve cómo se rompe el cielo y cómo viene desde el fondo del portal, y lo recibe de frente cuando se deja caer al
 * centro y ruge. Agacharse o saltar la corta.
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
                // enfrente del portal, por dentro del círculo de torres. Empieza pegada al piso y se acerca despacio mientras el cielo se rompe;
                // cuando él se deja caer, se hace para atrás para recibirlo entero
                float junto = Ui.ease(Mth.clamp(t / 5.2F, 0, 1)), atras = Ui.ease(Mth.clamp((t - Guardian.T_CAIDA / 20F + 0.3F) / 1.7F, 0, 1));
                double rr = Mth.lerp(atras, 25 - 9 * junto, 30), g1 = a + Math.toRadians(5 * (1 - junto) - 7 * atras);
                return new Vec3(Math.cos(g1) * rr, piso + Mth.lerp(atras, 2.6F + 2.4F * junto, 5.5F), Math.sin(g1) * rr);
            }

            @Override
            public Vec3 mira(float t) {
                float w = Guardian.T_BOCA / 20F;
                Vec3 portal = new Vec3(0, piso, 0).add(Guardian.portal((float) a)), q = g.getPosition(VerCliente.parcial(mc)).add(0, 5.5, 0);
                // mientras viene del fondo, la vista se queda en el portal
                q = t < w ? portal : portal.lerp(q, Mth.clamp((t - w) / 0.8F, 0, 1));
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
