package com.campanero.client;

import com.axeliscore.anim.client.Huesos;
import com.axeliscore.combat.Combate;
import com.campanero.Campanero;
import net.minecraft.client.Minecraft;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Chispas propias (todas salen en un solo dibujo): brasas de la campana, polvo de las campanadas, esquirlas. */
public final class Chispas {
    static final class Una {
        double x, y, z, vx, vy, vz;
        float tam, edad, vida, cae, freno, r, g, b;
    }

    static final List<Una> VIVAS = new ArrayList<>();
    private static final int MAX = 1400;
    private static final RandomSource R = RandomSource.create();

    private Chispas() {
    }

    /** n chispas desde un punto. {@code v}: qué tan rápido salen; {@code arriba}: empujón hacia el cielo; {@code cae}: gravedad. */
    static void soltar(Vec3 p, int n, double regado, double v, double arriba, float cae, float vida, float tam, int rgb) {
        for (int i = 0; i < n && VIVAS.size() < MAX; i++) {
            Una u = new Una();
            double a = R.nextDouble() * Math.PI * 2, c = R.nextDouble() * 2 - 1, s = Math.sqrt(1 - c * c), q = v * (0.35 + 0.65 * R.nextDouble());
            u.vx = Math.cos(a) * s * q;
            u.vy = c * q + arriba * R.nextDouble();
            u.vz = Math.sin(a) * s * q;
            u.x = p.x + R.nextGaussian() * regado;
            u.y = p.y + R.nextGaussian() * regado;
            u.z = p.z + R.nextGaussian() * regado;
            u.cae = cae;
            u.freno = 0.94F;
            u.vida = vida * (0.5F + R.nextFloat() * 0.8F);
            u.tam = tam * (0.4F + R.nextFloat() * R.nextFloat() * 1.6F);
            u.r = (rgb >> 16 & 255) / 255F;
            u.g = (rgb >> 8 & 255) / 255F;
            u.b = (rgb & 255) / 255F;
            VIVAS.add(u);
        }
    }

    /** Un anillo de polvo de luz pegado al piso. */
    static void anillo(Vec3 c, double r, int n, double afuera, double arriba, float vida, float tam, int rgb) {
        for (int i = 0; i < n && VIVAS.size() < MAX; i++) {
            double a = R.nextDouble() * Math.PI * 2;
            int antes = VIVAS.size();
            soltar(new Vec3(c.x + Math.cos(a) * r, c.y + 0.1, c.z + Math.sin(a) * r), 1, 0.05, 0.02, arriba, 0.012F, vida, tam, rgb);
            if (VIVAS.size() > antes) {
                Una u = VIVAS.get(antes);
                u.vx += Math.cos(a) * afuera;
                u.vz += Math.sin(a) * afuera;
            }
        }
    }

    /** Avanza {@code dt} ticks. */
    static void mover(float dt) {
        if (dt <= 0) {
            return;
        }
        VIVAS.removeIf(u -> {
            u.edad += dt;
            float f = (float) Math.pow(u.freno, dt);
            u.vx *= f;
            u.vz *= f;
            u.vy = u.vy * f - u.cae * dt;
            u.x += u.vx * dt;
            u.y += u.vy * dt;
            u.z += u.vz * dt;
            return u.edad >= u.vida;
        });
    }

    private static Vec3 hueso(Campanero j, String h, Vec3 si) {
        Vec3 p = Huesos.posicion(j, h, 1F);
        return p == null ? si : p;
    }

    /** Lo que pasa en sus animaciones (los nombres están en herramientas/animar.py). */
    public static void evento(Campanero j, String que) {
        if (Minecraft.getInstance().level == null) {
            return;
        }
        Vec3 c = hueso(j, "luz", j.position().add(0, 5, 0)), p = j.position();
        switch (que) {
            case "campanada" -> {
                soltar(c, 90, 0.3, 0.55, 0.15, 0.012F, 34, 0.16F, 0xFFC25A);
                anillo(p, 1.5, 70, 0.5, 0.14, 30, 0.14F, 0xFFD890);
            }
            case "congela" -> {
                soltar(c, 220, 0.4, 0.9, 0.1, 0F, 120, 0.15F, 0xFFD27A);
                anillo(p, 2, 90, 0.7, 0.2, 50, 0.16F, 0xFFE6B0);
            }
            case "fase" -> {
                soltar(c, 200, 0.3, 0.9, 0.3, 0.02F, 46, 0.2F, 0xFF9A3C);
                anillo(p, 1.5, 90, 0.65, 0.3, 36, 0.16F, 0xFFC25A);
            }
            case "mandoble", "clavar", "cae", "rodillas" -> {
                Vec3 q = que.equals("mandoble") || que.equals("clavar") ? hueso(j, "punta", p) : p;
                if (que.equals("mandoble") || q.distanceTo(p) > 9) {
                    q = p.add(Combate.adelante(j.yBodyRot).scale(6));              // el hueso todavía trae el cuadro anterior
                }
                q = new Vec3(q.x, p.y + 0.1, q.z);
                soltar(q, 70, 0.3, 0.42, 0.5, 0.035F, 26, 0.13F, 0xFFB43A);
                anillo(q, 0.8, 50, 0.38, 0.1, 22, 0.12F, 0xFFE0A0);
            }
            case "estocada" -> {
                Vec3 f = Combate.adelante(j.yBodyRot);
                for (int i = 0; i < 14; i++) {
                    soltar(p.add(f.scale(-i)).add(0, 1 + R.nextDouble() * 3, 0), 7, 0.5, 0.08, 0.05, 0.004F, 24, 0.12F, 0xFFC25A);
                }
            }
            case "tajo1", "tajo2" -> soltar(hueso(j, "punta", p), 24, 0.3, 0.3, 0.05, 0.02F, 18, 0.11F, 0xFFC25A);
            case "toque" -> soltar(c, 26, 0.2, 0.1, 0.02, 0.004F, 40, 0.1F, 0xFFC25A);
            case "eco", "robo" -> soltar(hueso(j, "dedos_l", c), 60, 0.2, 0.3, 0.05, 0F, 26, 0.13F, 0x7EA0FF);
            case "caida" -> {
                for (int i = 0; i < 9; i++) {
                    anillo(p, i * 2, 40, 0.3, 0.5, 34, 0.17F, 0xFFC25A);
                }
            }
            case "estalla" -> {
                soltar(p.add(0, 4.5, 0), 460, 0.5, 1.0, 0.25, 0.008F, 70, 0.2F, 0xFFD890);
                soltar(p.add(0, 3, 0), 200, 1.3, 0.2, 0.45, -0.010F, 110, 0.18F, 0xFFC25A);
                anillo(p, 2, 120, 0.9, 0.25, 50, 0.17F, 0xFFE6B0);
            }
            case "cruje", "golpe", "sector" -> soltar(c, 90, 0.35, 0.5, 0.1, 0.014F, 34, 0.15F, 0xFFC25A);
            case "abre" -> soltar(c, 40, 0.2, 0.12, 0.02, -0.002F, 60, 0.11F, 0xFFC25A);
            case "respira" -> soltar(c, 60, 0.3, 0.05, 0.10, -0.004F, 70, 0.10F, 0xFFB43A);
            case "arranca", "pisa", "arranca_piso" -> {
                Vec3 q = p.add(Combate.adelante(j.yBodyRot).scale(4)).add(0, 0.2, 0);
                soltar(q, 110, 0.5, 0.34, 0.7, 0.035F, 34, 0.14F, 0xFFB43A);
                anillo(q, 0.6, 60, 0.4, 0.14, 26, 0.13F, 0xFFE0A0);
            }
            case "jala", "llama" -> soltar(hueso(j, "dedos_l", c), 90, 0.25, 0.3, 0.5, -0.004F, 40, 0.14F, 0xFFD27A);
            case "desploma" -> anillo(p, 1.2, 60, 0.18, 0.08, 40, 0.15F, 0xFFD890);
            default -> {
            }
        }
    }
}
