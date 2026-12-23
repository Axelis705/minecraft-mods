//#if MC < 1.20.5
package com.axeliscore.video.client;

import com.axeliscore.AxelisCore;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.phys.Vec3;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * (Cliente; para grabar, 1.20.1) Otro "jugador" en la toma: se ve igual que un jugador de verdad (modelo, animación de caminar, lo que
 * trae en la mano, ropa del Vestuario) con la skin que se le dé, pero solo existe en esta computadora y hace lo que diga su guion
 * ({@link Papel}): caminar, correr, saltar, mirar a la cámara, gestos, comer... No lo ven los demás ni el servidor (los mobs no lo
 * atacan).
 * <pre>
 * Actor p2 = Actor.crear("Odette", "Odette", new Vec3(3.5, -60, 2.5), 180F);
 * p2.caminar(new Vec3(0.5, -60, 0.5)).mirarCamara().gesto(Gestos.SALUDAR);
 * ...
 * Actor.quitarTodos();
 * </pre>
 */
public class Actor extends Papel<Actor> {
    private static final List<Actor> TODOS = new CopyOnWriteArrayList<>();
    private static int siguienteId = -42420;

    private final Cuerpo cuerpo;
    private final String nombre;

    private Actor(Cuerpo c, String nombre) {
        super(nombre);
        this.cuerpo = c;
        this.nombre = nombre;
        c.papel = this;
    }

    /**
     * Pone un actor en el mundo (en esta computadora). {@code piel}: el nombre de la skin ({@link Pieles#cargar}); si no está, sale con
     * una skin de Minecraft. {@code mirando}: giro de Minecraft (0 = sur, 90 = oeste, 180 = norte, -90 = este).
     */
    public static Actor crear(String nombre, String piel, Vec3 donde, float mirando) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel l = mc.level;
        if (l == null) {
            return null;
        }
        GameProfile perfil = new GameProfile(UUID.nameUUIDFromBytes(("axcore-actor:" + nombre).getBytes(StandardCharsets.UTF_8)), nombre);
        Cuerpo c = new Cuerpo(l, perfil, Pieles.cargar(piel));
        int id = siguienteId--;
        c.setId(id);
        c.moveTo(donde.x, donde.y, donde.z, mirando, 0F);
        c.setYHeadRot(mirando);
        c.yHeadRotO = mirando;
        c.yBodyRot = mirando;
        c.yBodyRotO = mirando;
        l.addPlayer(id, c);
        Actor a = new Actor(c, nombre);
        TODOS.add(a);
        AxelisCore.LOGGER.info("AXCORE_GRABAR actor {} en {} (skin {})", nombre, donde, c.piel == null ? "de Minecraft" : piel);
        return a;
    }

    /** Le pone una capa (textura de 64x32 como las de Minecraft); {@code null} se la quita. */
    public Actor capa(ResourceLocation textura) {
        cuerpo.capa = textura;
        return this;
    }

    /** Lo quita del mundo. */
    public void quitar() {
        TODOS.remove(this);
        ACTIVOS.remove(this);
        ClientLevel l = Minecraft.getInstance().level;
        if (l != null && l.getEntity(cuerpo.getId()) == cuerpo) {
            l.removeEntity(cuerpo.getId(), Entity.RemovalReason.DISCARDED);
        }
    }

    /** Quita a todos los actores. */
    public static void quitarTodos() {
        for (Actor a : new ArrayList<>(TODOS)) {
            a.quitar();
        }
    }

    /** Los actores que hay. */
    public static List<Actor> todos() {
        return List.copyOf(TODOS);
    }

    public String nombre() {
        return nombre;
    }

    @Override
    public Entity entidad() {
        return cuerpo.isRemoved() ? null : cuerpo;
    }

    @Override
    public Actor ponerEn(Vec3 donde, float mirando) {
        reiniciarMovimiento();
        cuerpo.moveTo(donde.x, donde.y, donde.z, mirando, 0F);
        cuerpo.setOldPosAndRot();
        cuerpo.setYHeadRot(mirando);
        cuerpo.yHeadRotO = mirando;
        cuerpo.yBodyRot = mirando;
        cuerpo.yBodyRotO = mirando;
        cuerpo.setDeltaMovement(Vec3.ZERO);
        return this;
    }

    /** Ropa del {@link com.axeliscore.vestir.Vestuario} (la pone el servidor de este mundo con el número del actor). */
    public Actor vestir(ResourceLocation prenda) {
        hacer(() -> {
            var s = Minecraft.getInstance().getSingleplayerServer();
            if (s != null) {
                UUID id = cuerpo.getUUID();
                s.execute(() -> com.axeliscore.vestir.Vestuario.poner(s, id, prenda, new net.minecraft.nbt.CompoundTag()));
            }
        });
        return this;
    }

    /** El cuerpo: un jugador "remoto" que solo existe aquí y que mueve su guion. */
    static final class Cuerpo extends RemotePlayer {
        final Pieles.Piel piel;
        Actor papel;
        private double vx, vz;

        Cuerpo(ClientLevel l, GameProfile perfil, Pieles.Piel piel) {
            super(l, perfil);
            this.piel = piel;
            this.noCulling = true;
        }

        @Override
        public ResourceLocation getSkinTextureLocation() {
            return piel != null ? piel.textura() : super.getSkinTextureLocation();
        }

        @Override
        public String getModelName() {
            return piel != null ? piel.delgada() ? "slim" : "default" : super.getModelName();
        }

        @Override
        public boolean isSkinLoaded() {
            return piel != null || super.isSkinLoaded();
        }

        /** La capa que lleva (una textura de 64x32 como las de Minecraft), o ninguna. */
        ResourceLocation capa;

        @Override
        public boolean isCapeLoaded() {
            return capa != null;
        }

        @Override
        public ResourceLocation getCloakTextureLocation() {
            return capa;
        }

        @Override
        public boolean isModelPartShown(PlayerModelPart parte) {
            return parte != PlayerModelPart.CAPE || capa != null;
        }

        /** Los sonidos de este cuerpo (pasos, caer) suenan aquí (si no, Minecraft espera que los mande el servidor). */
        @Override
        public void playSound(SoundEvent s, float vol, float tono) {
            if (!isSilent()) {
                level().playLocalSound(getX(), getY(), getZ(), s, getSoundSource(), vol, tono, false);
            }
        }

        @Override
        public void aiStep() {
            if (papel == null) {
                return;
            }
            papel.tickGuion();
            setShiftKeyDown(papel.agachado);
            // a dónde ve (vueltas suaves de 0.3 a 0.5 s; el cuerpo lo sigue solo, como en Minecraft)
            Vec3 ir = papel.quiereIr();
            float[] r = papel.mirada(this, getYRot(), getXRot(), ir);
            setYRot(r[0]);
            setXRot(r[1]);
            setYHeadRot(r[0]);
            // moverse como un jugador: arranca y frena rápido, en el aire sigue de largo
            double vy = getDeltaMovement().y;
            if (onGround()) {
                double k = papel.agachado ? 0.3 : 1.0;
                vx += (ir.x * k - vx) * 0.55;
                vz += (ir.z * k - vz) * 0.55;
                vy = 0;
                if (papel.tomarSalto()) {
                    vy = 0.42;
                    if (isSprinting() || ir.lengthSqr() > 0.06) {
                        // el empujón de saltar corriendo
                        float yaw = (float) Math.toRadians(getYRot());
                        vx += -Math.sin(yaw) * 0.2;
                        vz += Math.cos(yaw) * 0.2;
                    }
                }
            } else {
                vx += (ir.x - vx) * 0.05;
                vz += (ir.z - vz) * 0.05;
                vy = (vy - 0.08) * 0.98;
            }
            setSprinting(papel.velocidad > Papel.CAMINAR + 0.1F && ir.lengthSqr() > 1e-6);
            setDeltaMovement(vx, vy, vz);
            move(MoverType.SELF, getDeltaMovement());
            if (onGround() && getDeltaMovement().y < 0) {
                setDeltaMovement(vx, 0, vz);
            }
            updateSwingTime();
        }
    }
}
//#endif
