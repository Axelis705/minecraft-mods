package com.sesientereal.client;

import com.sesientereal.Clima;
import com.sesientereal.Config;
import com.sesientereal.SeSienteReal;
import com.sesientereal.plat.Ids;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * (Cliente) En el frío, al aire libre, se ve el aliento: cada 6 a 11 segundos (a cada quien a su ritmo) sale una nubecita de la boca.
 * Bajo techo (dentro de una casa o una cueva) no: ahí se está calientito. El tuyo, en primera persona, no es una partícula (pegada a
 * los ojos se veía como cuadros enormes que tapaban todo): es un vaho tenue que sube desde abajo de la pantalla y se desvanece.
 */
public final class Aliento {
    static final ResourceLocation VAHO = Ids.rl(SeSienteReal.MODID, "textures/misc/vaho.png");
    /** Cuánto dura el vaho propio en la pantalla (ms). */
    private static final long DURA = 1400;
    /** Cada cuánto (ticks) respira cada quien: entre MIN y MIN + VARIA. */
    private static final int MIN = 120, VARIA = 100;
    /** Cuándo le toca a cada jugador (número de entidad → tick). */
    private static final java.util.Map<Integer, Integer> TOCA = new java.util.HashMap<>();
    /** Para la prueba con fotos: que los demás echen vaho todo el tiempo (el tuyo en primera persona, solo con {@link #soplar()}). */
    static boolean siempre;
    private static int ticks;
    private static long vahoDesde;

    private Aliento() {
    }

    static void tick() {
        ticks++;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel l = mc.level;
        if (l == null || !Config.aliento || mc.player == null) {
            return;
        }
        if (ticks % 600 == 0) {
            TOCA.keySet().removeIf(id -> l.getEntity(id) == null);
        }
        for (Player p : l.players()) {
            if (p.isSpectator() || p.isInvisible() || p.isUnderWater() || p.distanceToSqr(mc.player) > 32 * 32) {
                continue;
            }
            int toca = TOCA.computeIfAbsent(p.getId(), id -> ticks + l.getRandom().nextInt(MIN));
            // (sale en dos ticks seguidos, pocas y un poco delante de la boca: muchas juntas le tapaban la cara)
            boolean ahora = siempre ? (ticks + p.getId()) % 10 < 2 : ticks == toca || ticks == toca + 1;
            if (!siempre && ticks > toca + 1) {
                TOCA.put(p.getId(), ticks + MIN + l.getRandom().nextInt(VARIA));
            }
            BlockPos ojos = BlockPos.containing(p.getEyePosition());
            if (!ahora || !Clima.frio(l, ojos) || Clima.bajoTecho(l, ojos)) {
                continue;
            }
            if (p == mc.player && mc.options.getCameraType().isFirstPerson()) {
                if (!siempre && ticks == toca) {
                    vahoDesde = System.currentTimeMillis();
                }
                continue;
            }
            Vec3 mira = p.getLookAngle();
            Vec3 boca = p.getEyePosition().add(mira.scale(0.42)).add(0, -0.17, 0);
            l.addParticle(ParticleTypes.POOF, boca.x, boca.y, boca.z, mira.x * 0.045, 0.006, mira.z * 0.045);
        }
    }

    /** Para la prueba con fotos: echar vaho ya. */
    static void soplar() {
        vahoDesde = System.currentTimeMillis();
    }

    /** ¿Hay vaho propio que dibujar? */
    static boolean hay() {
        return vahoDesde != 0 && System.currentTimeMillis() - vahoDesde < DURA;
    }

    /** El vaho propio: una nube suave abajo al centro que crece, sube un poco y se desvanece. */
    static void pantalla(G g, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (!hay() || mc.player == null || !mc.options.getCameraType().isFirstPerson()) {
            return;
        }
        float f = (System.currentTimeMillis() - vahoDesde) / (float) DURA;
        // aparece rápido, se queda un momento y se desvanece mientras sube y se abre (sale de abajo, por encima de la barra)
        float fuerza = f < 0.2F ? f / 0.2F : f < 0.5F ? 1F : 1F - (f - 0.5F) / 0.5F;
        float alfa = fuerza * 0.42F; // (más tenue: que se note sin tapar la vista)
        float esc = 0.6F + 0.6F * f;
        int ancho = (int) (w * 0.42F * esc), alto = ancho / 2;
        int cx = w / 2, cy = (int) (h * (0.8F - 0.28F * f));
        // blanco con un toque azul gris: así también se nota sobre la nieve
        g.blitTint(VAHO, cx - ancho / 2, cy - alto / 2, ancho, alto, 0, 0, 128, 64, 128, 64, ((int) (alfa * 255) << 24) | 0xD2DAE6);
    }
}
