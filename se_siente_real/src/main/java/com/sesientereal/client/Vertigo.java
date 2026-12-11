package com.sesientereal.client;

import com.sesientereal.Config;
import com.sesientereal.Registro;
import com.sesientereal.SeSienteReal;
import com.sesientereal.plat.Ids;
import com.sesientereal.plat.Plat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.event.ViewportEvent;

/**
 * (Cliente) Vértigo: al asomarte a un precipicio de más de 8 bloques y mirar hacia abajo, la vista se estira como en las películas (el
 * campo de visión se cierra y respira), la cámara se mece un poquito, los bordes se oscurecen, el corazón late cada vez más rápido y
 * sopla el viento. Entre más alto y más hacia abajo mires, más fuerte. Solo se ve y se oye: no cambia nada del juego.
 */
public final class Vertigo {
    static final ResourceLocation VINETA = Ids.rl(SeSienteReal.MODID, "textures/misc/vineta.png");
    private static float nivel;
    private static int ticks, ultimoLatido, ultimoViento;
    /** Para la prueba con fotos: el último nivel calculado. */
    static float objetivo;

    private Vertigo() {
    }

    public static float nivel() {
        return nivel;
    }

    static void tick() {
        ticks++;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        objetivo = p == null || !Config.vertigo ? 0 : calcular(p);
        nivel += (objetivo - nivel) * (objetivo > nivel ? 0.06F : 0.05F);
        if (nivel < 0.003F) {
            nivel = 0;
        }
        if (p == null || nivel < 0.12F) {
            return;
        }
        // el corazón: de 70 a 140 latidos por minuto
        int cada = (int) (20 * 60 / (70 + 70 * nivel));
        if (ticks - ultimoLatido >= cada) {
            ultimoLatido = ticks;
            p.level().playLocalSound(p.getX(), p.getEyeY(), p.getZ(), Registro.LATIDO.get(), SoundSource.PLAYERS, 0.25F + 0.55F * nivel, 1.0F, false);
        }
        if (nivel > 0.3F && ticks - ultimoViento >= 70) {
            ultimoViento = ticks;
            p.level().playLocalSound(p.getX(), p.getEyeY(), p.getZ(), Registro.VIENTO.get(), SoundSource.AMBIENT, 0.15F + 0.35F * nivel,
                    0.9F + p.getRandom().nextFloat() * 0.2F, false);
        }
    }

    /** Qué tan fuerte debería ser ahora (0..1): altura del precipicio de enfrente y qué tanto miras hacia abajo. */
    static float calcular(LocalPlayer p) {
        if (!p.onGround() || p.isPassenger() || p.isInWater() || p.getAbilities().flying || p.isSpectator()) {
            return 0;
        }
        float pitch = p.getXRot();
        if (pitch < 22) {
            return 0;
        }
        Level l = p.level();
        double yaw = Math.toRadians(p.getYRot());
        double dx = -Math.sin(yaw), dz = Math.cos(yaw);
        int max = 0;
        for (double dist : new double[]{0.45, 0.8, 1.3, 1.9}) {
            BlockPos col = BlockPos.containing(p.getX() + dx * dist, p.getY() - 0.5, p.getZ() + dz * dist);
            if (lleno(l, col)) {
                continue; // ahí hay piso: todavía no es la orilla
            }
            int hondo = 0;
            for (int k = 0; k < 80; k++) {
                BlockPos q = col.below(k);
                if (q.getY() < Plat.minY(l)) {
                    hondo = 80;
                    break;
                }
                if (lleno(l, q) || !l.getFluidState(q).isEmpty()) {
                    break;
                }
                hondo = k + 1;
            }
            max = Math.max(max, hondo);
        }
        float alto = Math.max(0, Math.min(1, (max - 8) / 30F));
        float mira = Math.max(0, Math.min(1, (pitch - 22) / 43F));
        return alto * mira * Config.fuerzaVertigo;
    }

    private static boolean lleno(Level l, BlockPos q) {
        BlockState st = l.getBlockState(q);
        return !st.getCollisionShape(l, q).isEmpty();
    }

    private static double seg() {
        return (System.currentTimeMillis() % 3_600_000L) / 1000.0;
    }

    static void camara(ViewportEvent.ComputeCameraAngles e) {
        if (nivel < 0.01F) {
            return;
        }
        double t = seg();
        float roll = (float) (Math.sin(t * 0.8) * 2.4 + Math.sin(t * 1.9 + 1) * 0.6) * nivel;
        e.setRoll(e.getRoll() + roll);
        e.setPitch(e.getPitch() + (float) Math.sin(t * 0.55) * 0.9F * nivel);
    }

    /** El "efecto vértigo" de las películas: la vista se cierra y respira. */
    static void fov(ViewportEvent.ComputeFov e) {
        if (nivel > 0.01F && e.usedConfiguredFov()) {
            double t = seg();
            double f = 1 - 0.17 * nivel + 0.045 * nivel * Math.sin(t * 1.3);
            e.setFOV((float) (e.getFOV() * f));
        }
    }

    /** Los bordes oscuros. */
    static void pantalla(G g, int w, int h) {
        if (nivel > 0.02F) {
            int a = (int) (Math.min(1F, nivel) * 200);
            g.blitTint(VINETA, 0, 0, w, h, 0, 0, 256, 256, 256, 256, (a << 24));
        }
    }
}
