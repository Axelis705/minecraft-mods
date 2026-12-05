//#if MC < 1.20.5
package com.axeliscore.video.client;

import com.axeliscore.anim.client.PosesJugadorCliente;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * (Cliente; para grabar, 1.20.1) Lo que hace alguien en una toma, paso por paso, como un guion: caminar, correr, saltar, mirar, gestos,
 * comer, golpear... Lo usan el jugador propio ({@link Protagonista}) y los {@link Actor}es. Los pasos se hacen en orden: los que tardan
 * (caminar, correr, saltar, esperar, comer) esperan a terminar; los demás (mirar, gesto, golpear, sostener, agacharse) son al instante,
 * así se puede saludar mientras camina:
 * <pre>
 * actor.caminar(lugar).gesto(Gestos.SALUDAR).esperar(1.5F).saltar(2).mirarCamara();
 * </pre>
 * También se pueden dar órdenes en un momento exacto de la toma con {@code Toma.en(seg, () -> actor.saltar())}.
 */
public abstract class Papel<T extends Papel<T>> {
    /** Velocidad al caminar y al correr, en bloques por segundo (como un jugador de verdad). */
    public static final float CAMINAR = 4.317F, CORRER = 5.612F;

    /** Un paso del guion: {@code tick} da true cuando ya terminó. */
    protected interface Paso {
        boolean tick(Papel<?> p);
    }

    private final Deque<Paso> pasos = new ArrayDeque<>();
    // lo que quiere hacer ahora
    Vec3 destino;
    float velocidad = CAMINAR;
    int saltosPendientes;
    boolean saltarAhora, agachado;
    Vec3 mirarPunto;
    Supplier<? extends Entity> mirarEntidad;
    boolean mirarCamara;
    /** Qué tan rápido voltea (grados por tick). */
    float giro = 14F;

    /** La entidad (el jugador o el actor). */
    public abstract Entity entidad();

    /**
     * Lo pone en un lugar de golpe (sin caminar), viendo hacia {@code mirando} (giro de Minecraft: 0 = sur, 180 = norte). Deja de ir a
     * donde iba, pero lo demás de su guion sigue.
     */
    public abstract T ponerEn(Vec3 donde, float mirando);

    @SuppressWarnings("unchecked")
    protected final T yo() {
        return (T) this;
    }

    /** ¿Está en el piso? */
    protected boolean enSuelo() {
        Entity e = entidad();
        return e != null && e.onGround();
    }

    // ------------------------------------------------------------------ pasos que tardan

    /** Camina hasta ese lugar (sin contar la altura). */
    public T caminar(Vec3 a) {
        return ir(a, CAMINAR);
    }

    /** Corre hasta ese lugar. */
    public T correr(Vec3 a) {
        return ir(a, CORRER);
    }

    /** Va a ese lugar a tantos bloques por segundo. */
    public T ir(Vec3 a, float bloquesPorSeg) {
        int[] t = {0};
        pasos.add(p -> {
            if (t[0]++ == 0) {
                p.destino = a;
                p.velocidad = bloquesPorSeg;
            }
            // llegó (lo marca quien lo mueve) o se atoró (más del doble de lo que debía tardar)
            Entity e = p.entidad();
            double falta = e == null ? 0 : Math.hypot(a.x - e.getX(), a.z - e.getZ());
            if (p.destino == null || t[0] > 40 + falta / bloquesPorSeg * 40) {
                p.destino = null;
                return true;
            }
            return false;
        });
        return yo();
    }

    /** Salta una vez (espera a caer). */
    public T saltar() {
        return saltar(1);
    }

    /** Salta {@code veces} seguidas (de emoción). Si va caminando, salta hacia adelante. */
    public T saltar(int veces) {
        int[] t = {0};
        pasos.add(p -> {
            if (t[0]++ == 0) {
                p.saltosPendientes = veces;
            }
            return p.saltosPendientes <= 0 && p.enSuelo() && t[0] > 3;
        });
        return yo();
    }

    /** Camina hasta un lugar saltando ahí mismo al llegar (por ejemplo, para atrapar algo en el aire): corre y salta en el camino. */
    public T correrYSaltar(Vec3 a, float saltarALos) {
        int[] t = {0};
        pasos.add(p -> {
            if (t[0] == 0) {
                p.destino = a;
                p.velocidad = CORRER;
            }
            if (t[0] == Math.round(saltarALos * 20)) {
                p.saltosPendientes = 1;
            }
            t[0]++;
            return p.destino == null && p.saltosPendientes <= 0 && p.enSuelo() && t[0] > 3 || t[0] > 200;
        });
        return yo();
    }

    /** Espera (sin hacer nada nuevo) tantos segundos. */
    public T esperar(float seg) {
        int n = Math.max(1, Math.round(seg * 20));
        int[] t = {0};
        pasos.add(p -> ++t[0] >= n);
        return yo();
    }

    /** Espera hasta que algo pase (como mucho {@code maxSeg}). */
    public T esperarA(BooleanSupplier cond, float maxSeg) {
        int n = Math.max(1, Math.round(maxSeg * 20));
        int[] t = {0};
        pasos.add(p -> cond.getAsBoolean() || ++t[0] >= n);
        return yo();
    }

    /**
     * Come algo (gesto de comer con migajas y su sonido) durante {@code seg} segundos y al final eructa. Lo que come se le pone en la
     * mano mientras come y luego se le quita.
     */
    public T comer(ItemStack comida, float seg) {
        int n = Math.max(10, Math.round(seg * 20));
        int[] t = {0};
        ItemStack[] antes = {ItemStack.EMPTY};
        pasos.add(p -> {
            Entity e = p.entidad();
            if (!(e instanceof LivingEntity le)) {
                return true;
            }
            if (t[0] == 0) {
                antes[0] = le.getItemBySlot(EquipmentSlot.MAINHAND).copy();
                le.setItemSlot(EquipmentSlot.MAINHAND, comida.copy());
                PosesJugadorCliente.tocar(e.getId(), Gestos.ARCHIVO, Gestos.COMER, 1F);
            }
            t[0]++;
            var l = Minecraft.getInstance().level;
            if (l != null && t[0] % 4 == 0 && t[0] < n - 4) {
                Vec3 boca = e.getEyePosition().add(e.getLookAngle().scale(0.32)).add(0, -0.18, 0);
                for (int i = 0; i < 5; i++) {
                    Vec3 v = new Vec3((l.random.nextDouble() - 0.5) * 0.08, l.random.nextDouble() * 0.1 + 0.05, (l.random.nextDouble() - 0.5) * 0.08);
                    l.addParticle(new ItemParticleOption(ParticleTypes.ITEM, comida), boca.x, boca.y, boca.z, v.x, v.y, v.z);
                }
                l.playLocalSound(e.getX(), e.getY(), e.getZ(), SoundEvents.GENERIC_EAT, SoundSource.PLAYERS,
                        0.5F + 0.5F * l.random.nextInt(2), (l.random.nextFloat() - l.random.nextFloat()) * 0.2F + 1F, false);
            }
            if (t[0] >= n) {
                PosesJugadorCliente.parar(e.getId());
                le.setItemSlot(EquipmentSlot.MAINHAND, antes[0]);
                if (l != null) {
                    l.playLocalSound(e.getX(), e.getY(), e.getZ(), SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 0.5F,
                            l.random.nextFloat() * 0.1F + 0.9F, false);
                }
                return true;
            }
            return false;
        });
        return yo();
    }

    // ------------------------------------------------------------------ pasos al instante

    /** Hace algo propio en este punto del guion. */
    public T hacer(Runnable r) {
        pasos.add(p -> {
            r.run();
            return true;
        });
        return yo();
    }

    /** Voltea a ver un lugar (y se queda viéndolo). */
    public T mirar(Vec3 punto) {
        return hacer(() -> {
            mirarPunto = punto;
            mirarEntidad = null;
            mirarCamara = false;
        });
    }

    /** Voltea a ver a alguien (y lo sigue con la mirada). */
    public T mirar(Supplier<? extends Entity> quien) {
        return hacer(() -> {
            mirarPunto = null;
            mirarEntidad = quien;
            mirarCamara = false;
        });
    }

    /** Voltea a ver la cámara de la toma. */
    public T mirarCamara() {
        return hacer(() -> {
            mirarPunto = null;
            mirarEntidad = null;
            mirarCamara = true;
        });
    }

    /** Deja de ver algo en especial (ve hacia donde camina). */
    public T mirarAdelante() {
        return hacer(() -> {
            mirarPunto = null;
            mirarEntidad = null;
            mirarCamara = false;
        });
    }

    /** Qué tan rápido voltea (grados por segundo; normal 280). */
    public T volteo(float gradosPorSeg) {
        return hacer(() -> giro = gradosPorSeg / 20F);
    }

    /** Un gesto de {@link Gestos} (saludar, aplaudir, festejar...). */
    public T gesto(String nombre) {
        return gesto(Gestos.ARCHIVO, nombre, 1F);
    }

    /** Un gesto de otro archivo de animaciones (de un mod), a esa velocidad. */
    public T gesto(ResourceLocation archivo, String nombre, float vel) {
        return hacer(() -> {
            Entity e = entidad();
            if (e != null) {
                PosesJugadorCliente.tocar(e.getId(), archivo, nombre, vel);
            }
        });
    }

    /** Termina el gesto que esté haciendo (suave). */
    public T pararGesto() {
        return hacer(() -> {
            Entity e = entidad();
            if (e != null) {
                PosesJugadorCliente.parar(e.getId());
            }
        });
    }

    /** Mueve el brazo como para golpear o tomar algo. */
    public T golpear() {
        return hacer(() -> {
            if (entidad() instanceof LivingEntity le) {
                le.swing(InteractionHand.MAIN_HAND);
            }
        });
    }

    /** Se agacha (true) o se levanta (false). */
    public T agacharse(boolean si) {
        return hacer(() -> agachado = si);
    }

    /** Le pone algo en la mano (vacío = nada). */
    public T sostener(ItemStack cosa) {
        return hacer(() -> {
            if (entidad() instanceof LivingEntity le) {
                le.setItemSlot(EquipmentSlot.MAINHAND, cosa.copy());
            }
        });
    }

    // ------------------------------------------------------------------ estado

    /** ¿Todavía tiene pasos por hacer? */
    public boolean ocupado() {
        return !pasos.isEmpty() || destino != null || saltosPendientes > 0;
    }

    /** Olvida todo lo que tenía pendiente y se queda quieto. */
    public T cortar() {
        pasos.clear();
        destino = null;
        saltosPendientes = 0;
        saltarAhora = false;
        return yo();
    }

    /** (Cada tick, quien lo mueve) Avanza el guion. */
    protected void tickGuion() {
        // varios pasos instantáneos en el mismo tick; uno que tarda detiene la fila
        for (int i = 0; i < 64 && !pasos.isEmpty(); i++) {
            Paso p = pasos.peek();
            boolean listo;
            try {
                listo = p.tick(this);
            } catch (RuntimeException ex) {
                com.axeliscore.AxelisCore.LOGGER.warn("AXCORE_GRABAR paso del guion: {}", ex.toString());
                listo = true;
            }
            if (!listo) {
                break;
            }
            pasos.poll();
        }
        Entity e = entidad();
        if (e != null && destino != null && Math.hypot(destino.x - e.getX(), destino.z - e.getZ()) < Math.max(0.12, velocidad / 20F * 0.6)) {
            destino = null;
        }
        if (saltosPendientes > 0 && enSuelo() && !saltarAhora) {
            saltarAhora = true;
            saltosPendientes--;
        }
    }

    /** Hacia dónde quiere moverse en este tick (bloques por tick, horizontal) o cero. */
    protected Vec3 quiereIr() {
        Entity e = entidad();
        if (e == null || destino == null) {
            return Vec3.ZERO;
        }
        Vec3 d = new Vec3(destino.x - e.getX(), 0, destino.z - e.getZ());
        double l = d.length();
        if (l < 1e-4) {
            return Vec3.ZERO;
        }
        double v = Math.min(velocidad / 20F, l);
        return d.scale(v / l);
    }

    /** Toma (y borra) las ganas de saltar en este tick. */
    protected boolean tomarSalto() {
        boolean s = saltarAhora;
        saltarAhora = false;
        return s;
    }

    /** A dónde quiere ver ahora (null = a donde camina, o se queda como está). */
    protected Vec3 quiereMirar() {
        if (mirarCamara) {
            return Grabadora.grabando() ? Grabadora.ojo() : Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        }
        if (mirarEntidad != null) {
            Entity o = mirarEntidad.get();
            return o == null ? null : o.getEyePosition();
        }
        return mirarPunto;
    }

    /** Giro y cabeceo para ver un punto desde los ojos. */
    protected static float[] angulos(Entity e, Vec3 punto) {
        Vec3 d = punto.subtract(e.getEyePosition());
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) Math.toDegrees(-Math.atan2(d.y, Math.hypot(d.x, d.z)));
        return new float[]{yaw, Mth.clamp(pitch, -80F, 80F)};
    }

    /** Voltea suave hacia un giro y cabeceo (lo hace quien lo mueve, cada tick). */
    protected float[] voltear(float yaw, float pitch, float quiereYaw, float quierePitch) {
        float dy = Mth.wrapDegrees(quiereYaw - yaw);
        float paso = Math.max(giro * 0.25F, Math.min(giro, Math.abs(dy) * 0.35F));
        yaw += Mth.clamp(dy, -paso, paso);
        float dp = quierePitch - pitch;
        pitch += Mth.clamp(dp * 0.3F, -giro * 0.6F, giro * 0.6F);
        return new float[]{yaw, pitch};
    }
}
//#endif
