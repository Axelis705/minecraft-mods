package com.axeliscore.vestir.client;

import com.axeliscore.anim.Geo;
import com.axeliscore.anim.Pose;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * (Cliente) Tela que se mueve sola: los faldones de una prenda ({@link Prenda#faldon}, o los huesos de un modelo que se llamen
 * {@code faldon_frente/faldon_atras/faldon_der/faldon_izq}, también con {@code tela_} en vez de {@code faldon_}). Cada uno cuelga de su
 * borde de arriba como un resorte con peso: el muslo que va adelante empuja el de enfrente y el que va atrás el de atrás (al compás de
 * los pasos), el aire levanta el de atrás al correr y todos al caer, al frenar el de enfrente se va hacia adelante, al arrancar el de atrás
 * se queda atrás, al dar vuelta se abren los de los lados, y todo rebota un poco antes de quedarse quieto.
 */
public final class TelaCliente {
    private TelaCliente() {
    }

    private static volatile boolean activa = true;

    /** Prende o apaga el movimiento de la tela (apagada, los faldones cuelgan quietos). Prendida por defecto. */
    public static void activar(boolean si) {
        activa = si;
    }

    /** ¿Se mueve la tela? */
    public static boolean activa() {
        return activa;
    }

    /** Lado de cada faldón: 0 enfrente, 1 atrás, 2 derecho, 3 izquierdo. */
    private static final String[] LADOS = {"frente", "atras", "der", "izq"};
    private static final float K = 140F, C = 12F;
    private static final float[] MIN = {-0.05F, -0.05F, -0.05F, -0.05F}, MAX = {1.1F, 1.1F, 0.8F, 0.8F};

    /** Los huesos de tela de cada modelo (-1 = no tiene ese lado); null = no tiene tela. */
    private static final Map<Geo, int[]> HUESOS = new IdentityHashMap<>();

    private static final class Estado {
        long ultimo = -1;
        final float[] ang = new float[4], vel = new float[4];
        float vf, vl, giro;
        boolean listo;
    }

    private static final Map<Integer, Estado> ESTADOS = new ConcurrentHashMap<>();

    /** Los huesos de tela de ese modelo (o null si no tiene). */
    static int[] huesos(Geo geo) {
        return HUESOS.computeIfAbsent(geo, g -> {
            int[] r = {-1, -1, -1, -1};
            boolean alguno = false;
            for (int i = 0; i < g.bones.length; i++) {
                String n = g.bones[i].name.toLowerCase(java.util.Locale.ROOT);
                String resto = n.startsWith("faldon_") ? n.substring(7) : n.startsWith("tela_") ? n.substring(5) : null;
                if (resto == null) {
                    continue;
                }
                for (int k = 0; k < 4; k++) {
                    if (resto.equals(LADOS[k]) || k == 1 && resto.equals("atrás") || k == 2 && resto.equals("derecho")
                            || k == 3 && resto.equals("izquierdo")) {
                        r[k] = i;
                        alguno = true;
                    }
                }
            }
            return alguno ? r : null;
        });
    }

    /**
     * Mueve los faldones de esa prenda (ya con la pose en cero). {@code piernas}: el giro hacia adelante/atrás de la pierna derecha e
     * izquierda en este cuadro (radianes, como Minecraft: negativo = adelante), o null si no se sabe.
     */
    static void aplicar(Geo geo, Pose pose, Entity e, float[] piernas) {
        int[] h = huesos(geo);
        if (h == null || e == null || !activa) {
            return;
        }
        if (HUESOS.size() > 64) {
            HUESOS.clear();
        }
        Estado st = ESTADOS.computeIfAbsent(e.getId(), k -> new Estado());
        if (ESTADOS.size() > 256) {
            ESTADOS.keySet().removeIf(id -> e.level().getEntity(id) == null);
        }
        long ahora = com.axeliscore.plat.Reloj.ms();
        float dt = st.ultimo < 0 ? 0F : Math.min(0.1F, Math.max(0F, (ahora - st.ultimo) / 1000F));
        st.ultimo = ahora;
        // cómo se mueve el cuerpo (bloques por segundo), hacia donde ve y hacia su derecha
        float yawCuerpo = e instanceof LivingEntity le ? le.yBodyRot : e.getYRot();
        float yawAntes = e instanceof LivingEntity le ? le.yBodyRotO : e.yRotO;
        double yaw = Math.toRadians(yawCuerpo);
        double fx = -Math.sin(yaw), fz = Math.cos(yaw);
        double dx = (e.getX() - e.xo) * 20, dz = (e.getZ() - e.zo) * 20;
        float vy = (float) (e.getY() - e.yo);
        float vf = (float) (dx * fx + dz * fz), vl = (float) (dx * -fz + dz * fx);
        float giro = Mth.wrapDegrees(yawCuerpo - yawAntes);
        if (!st.listo || dt <= 0F) {
            st.vf = vf;
            st.vl = vl;
            st.giro = giro;
            st.listo = true;
            poner(pose, h, st);
            return;
        }
        // suavizado (los ticks llegan a saltos) y de ahí qué tanto acelera
        float a = 1F - (float) Math.exp(-dt / 0.08F);
        float vfN = st.vf + (vf - st.vf) * a, vlN = st.vl + (vl - st.vl) * a;
        float af = (vfN - st.vf) / dt, al = (vlN - st.vl) / dt;
        st.vf = vfN;
        st.vl = vlN;
        st.giro += (giro - st.giro) * a;
        // a dónde quiere ir cada faldón (radianes hacia afuera)
        float adelante = 0, atras = 0;
        if (piernas != null) {
            adelante = Math.max(0F, -Math.min(piernas[0], piernas[1]));
            atras = Math.max(0F, Math.max(piernas[0], piernas[1]));
        }
        float cae = Mth.clamp(-vy * 0.7F, 0F, 0.6F);
        float aire = Math.max(0F, st.vf);
        float vuelta = Math.min(0.35F, Math.abs(st.giro) * 0.015F);
        float t = ahora / 1000F;
        float aleteo = Math.min(1F, aire / 5.6F) * 0.06F;
        float[] meta = {
                0.22F * adelante - 0.02F * aire + cae + aleteo * (float) Math.sin(t * 17.3F),
                0.012F * aire * aire + 0.15F * atras + cae + aleteo * (float) Math.sin(t * 15.1F + 1F),
                vuelta + 0.05F * Math.max(0F, -st.vl) + 0.6F * cae + 0.06F * Math.abs(piernas == null ? 0F : piernas[0])
                        + aleteo * 0.6F * (float) Math.sin(t * 13.7F + 2F),
                vuelta + 0.05F * Math.max(0F, st.vl) + 0.6F * cae + 0.06F * Math.abs(piernas == null ? 0F : piernas[1])
                        + aleteo * 0.6F * (float) Math.sin(t * 14.3F + 3F)};
        // lo que lo empuja por quedarse atrás: al frenar se va hacia adelante el de enfrente, al arrancar se abre el de atrás
        float[] inercia = {-af * 2F, af * 2F, -al * 2F, al * 2F};
        // pasos chiquitos para que el resorte no se vuelva loco si un cuadro tarda
        int n = Math.max(1, (int) Math.ceil(dt / 0.01F));
        float h2 = dt / n;
        for (int k = 0; k < 4; k++) {
            if (h[k] < 0) {
                continue;
            }
            float m = Mth.clamp(meta[k], MIN[k], MAX[k]);
            for (int i = 0; i < n; i++) {
                float acc = K * (m - st.ang[k]) - C * st.vel[k] + inercia[k];
                st.vel[k] += acc * h2;
                st.ang[k] += st.vel[k] * h2;
                if (st.ang[k] < MIN[k] || st.ang[k] > MAX[k]) {
                    // la tela no atraviesa el cuerpo ni se voltea: ahí se queda (sin rebotar)
                    st.ang[k] = Mth.clamp(st.ang[k], MIN[k], MAX[k]);
                    st.vel[k] = 0;
                }
            }
        }
        poner(pose, h, st);
    }

    /** Pasa los ángulos a la pose (hacia afuera: enfrente = x negativo, atrás = x positivo, derecho = z positivo, izquierdo = z negativo). */
    private static void poner(Pose pose, int[] h, Estado st) {
        if (h[0] >= 0) {
            pose.rot[h[0] * 3] -= st.ang[0];
        }
        if (h[1] >= 0) {
            pose.rot[h[1] * 3] += st.ang[1];
        }
        if (h[2] >= 0) {
            pose.rot[h[2] * 3 + 2] += st.ang[2];
        }
        if (h[3] >= 0) {
            pose.rot[h[3] * 3 + 2] -= st.ang[3];
        }
    }
}
