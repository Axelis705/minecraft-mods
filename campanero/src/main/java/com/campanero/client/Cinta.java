package com.campanero.client;

import com.axeliscore.cine.client.CamaraCine;
import com.axeliscore.combat.Combate;
import com.axeliscore.plat.client.G;
import com.axeliscore.ui.Axelis;
import com.axeliscore.ui.Ui;
import com.axeliscore.video.client.Grabadora;
import com.campanero.Campanero;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;

/** (Cliente) La entrada y la muerte como en el cine: la cámara se suelta unos segundos. Agacharse la salta. */
public final class Cinta {
    /** Un punto de la toma: segundo, dónde (en giro respecto a su frente, distancia, altura) y a qué altura mira. corte = salta ahí sin viajar. */
    private record Punto(float t, float giro, float lejos, float alto, float mira, boolean corte) {
    }

    private static final Punto[] ENTRADA = {
            new Punto(0.0F, 28, 5.2F, 1.0F, 2.2F, true), new Punto(3.2F, 12, 4.4F, 1.4F, 2.6F, false),
            new Punto(3.2F, -62, 7.5F, 0.7F, 3.6F, true), new Punto(6.0F, -36, 8.4F, 1.0F, 5.4F, false),
            new Punto(6.0F, 18, 12.5F, 2.2F, 5.0F, true), new Punto(7.3F, 8, 11.0F, 2.0F, 5.4F, false), new Punto(9.2F, 2, 17.5F, 4.6F, 6.4F, false)};
    private static final Punto[] SALIDA = {
            new Punto(0.0F, -34, 10.5F, 2.4F, 4.4F, true), new Punto(3.0F, -14, 9.0F, 1.6F, 3.8F, false),
            new Punto(3.0F, 24, 7.0F, 1.2F, 3.4F, true), new Punto(6.7F, 6, 5.6F, 1.0F, 4.6F, false), new Punto(7.0F, 5, 6.2F, 1.1F, 4.8F, false),
            new Punto(7.06F, -18, 14.5F, 2.6F, 4.6F, true), new Punto(10.2F, 10, 16.5F, 3.4F, 6.0F, false), new Punto(12.9F, 24, 19.0F, 2.6F, 8.5F, false)};
    private static boolean nuestra;
    private static float sale;
    private static long antes;
    private static Campanero quien;

    private Cinta() {
    }

    static boolean activa() {
        return nuestra;
    }

    public static void entrada(Campanero j) {
        rodar(j, ENTRADA, 9.0F, 40);
    }

    public static void salida(Campanero j) {
        rodar(j, SALIDA, 12.7F, 56);
    }

    private static void rodar(Campanero j, Punto[] ps, float dura, double lejos) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.distanceTo(j) > lejos || mc.player.isSpectator() || Grabadora.ocupada() || !mc.player.isAlive()) {
            return;
        }
        nuestra = true;
        quien = j;
        float frente = j.yBodyRot;
        Vec3 pie = j.position();
        CamaraCine.tomar(new CamaraCine.Toma() {
            private Vec3 punto(float t, boolean mira) {
                int i = 0;
                while (i + 1 < ps.length && ps[i + 1].t <= t) {
                    i++;
                }
                Punto a = ps[i], b = i + 1 < ps.length && !ps[i + 1].corte ? ps[i + 1] : a;
                float k = b == a ? 0 : Mth.clamp((t - a.t) / (b.t - a.t), 0, 1);
                k = k * k * (3 - 2 * k);
                if (mira) {
                    return pie.add(0, Mth.lerp(k, a.mira, b.mira) * 1.0, 0).add(Combate.adelante(frente).scale(0.8));
                }
                Vec3 f = Combate.adelante(frente + Mth.lerp(k, a.giro, b.giro));
                double d = Mth.lerp(k, a.lejos, b.lejos), y = Mth.lerp(k, a.alto, b.alto);
                // un pulso de mano, y nunca detrás de una pared
                y += Mth.sin(t * 1.7F) * 0.05;
                Vec3 ojo = pie.add(f.x * d + Mth.sin(t * 1.3F) * 0.06, y, f.z * d), ve = pie.add(0, 3, 0);
                var c = j.level().clip(new ClipContext(ve, ojo, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, j));
                return c.getType() == HitResult.Type.MISS ? ojo : c.getLocation().add(ve.subtract(ojo).normalize().scale(0.5));
            }

            @Override
            public Vec3 donde(float t) {
                return punto(t, false);
            }

            @Override
            public Vec3 mira(float t) {
                return punto(t, true);
            }
        }, dura);
    }

    static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !nuestra) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (!CamaraCine.activa() || mc.player == null) {
            nuestra = false;
            return;
        }
        if (CamaraCine.tiempo() > 0.7F && mc.options.keyShift.isDown() || quien == null || quien.isRemoved() || !mc.player.isAlive()) {
            CamaraCine.soltar();
            nuestra = false;
        }
    }

    /** Las franjas negras de arriba y abajo, y cómo saltarla. */
    static void franjas(G g, int w, int h) {
        long ahora = System.nanoTime();
        float dt = Mth.clamp((ahora - antes) / 1.0E9F, 0, 0.1F);
        antes = ahora;
        sale = Mth.clamp(sale + (nuestra ? dt * 2.2F : -dt * 2.6F), 0, 1);
        if (sale <= 0.001F) {
            return;
        }
        int f = Math.round(h * 0.11F * Ui.ease(sale));
        g.fill(0, 0, w, f, 0xFF000000);
        g.fill(0, h - f, w, h, 0xFF000000);
        if (nuestra && CamaraCine.tiempo() > 0.8F && CamaraCine.tiempo() < 4.5F) {
            Axelis.textoDer(g, Component.translatable("campanero.saltar").getString(), w - 10, h - f / 2 - 4, Ui.alpha(0xFFB4AFC0, 0.8F * sale));
        }
    }
}
