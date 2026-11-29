package com.coleccionista.hotel;

import com.axeliscore.anim.AnimHost;
import com.axeliscore.anim.Animated;
import com.axeliscore.anim.Pose;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * La trampa de una puerta de servicio: una escopeta recortada en un tripié, adentro del clóset, a la altura de la cabeza y apuntando a la
 * puerta, con un hilo amarrado a la manija. Al abrir, ¡pum! (la animación "disparo": culatazo, fogonazo y el hilo que se afloja). Mira
 * hacia la puerta. El servidor solo cuenta los disparos; el cliente anima.
 */
public class TrampaEscopeta extends net.minecraft.world.entity.Entity implements Animated {
    private static final EntityDataAccessor<Integer> DISPAROS = SynchedEntityData.defineId(TrampaEscopeta.class, EntityDataSerializers.INT);
    /** Cuántas veces se levantó (al empezar a abrirse la puerta): antes está agachada, con el cañón al piso, escondida en lo oscuro. */
    private static final EntityDataAccessor<Integer> ARMADA = SynchedEntityData.defineId(TrampaEscopeta.class, EntityDataSerializers.INT);
    /** Cuánto tarda en levantarse y apuntar (ticks), y qué tan agachada está antes (grados y pixeles). */
    public static final float TICKS_ARMAR = 12F, AGACHADA_GRADOS = 52F, AGACHADA_PX = 7F;
    private final AnimHost anim = new AnimHost();

    public TrampaEscopeta(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
        this.blocksBuilding = false;
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(DISPAROS, 0);
        entityData.define(ARMADA, 0);
    }

    public int armada() {
        return entityData.get(ARMADA);
    }

    /** Se levanta y apunta a la puerta (la puerta se está abriendo). */
    public void armar() {
        entityData.set(ARMADA, armada() + 1);
    }

    public int disparos() {
        return entityData.get(DISPAROS);
    }

    public void disparar() {
        entityData.set(DISPAROS, disparos() + 1);
    }

    // ------------------------------------------------------------------ cómo se dibuja (cliente)

    @Override
    public AnimHost axHost() {
        return anim;
    }

    @Override
    public void axAnimate(AnimHost h, float pt) {
        Object visto = h.data.get("disparos");
        int d = disparos();
        if (!(visto instanceof Integer v) || v != d) {
            boolean nuevo = visto instanceof Integer;
            h.data.put("disparos", d);
            if (nuevo && h.clip("disparo") != null) {
                h.animator().play("base", h.clip("disparo"), 0.01F, 1F, true);
                h.data.put("disparoEn", tickCount);
                return;
            }
        }
        Object en = h.data.get("disparoEn");
        // el disparo dura 1.2 s; luego se queda quieta (con el hilo flojo ya no importa)
        if (!(en instanceof Integer t) || tickCount - t > 24) {
            h.animator().play("base", h.clip("idle"), 0.2F, 1F, false);
        }
    }

    @Override
    public void axPose(AnimHost h, Pose pose, float pt) {
        // se levanta del piso y apunta: agachada (cañón al piso) hasta que se abre la puerta; luego sube en TICKS_ARMAR con un frenón
        Object va = h.data.get("armada");
        int ar = armada();
        if (!(va instanceof Integer v) || v != ar) {
            h.data.put("armada", ar);
            if (ar == 0) {
                h.data.remove("armaEn");
            } else {
                // si ya estaba levantada cuando llegué (la vi por primera vez), ya está arriba
                h.data.put("armaEn", va instanceof Integer ? tickCount : -9999);
            }
        }
        Object ae = h.data.get("armaEn");
        float k = ae instanceof Integer t0 ? Math.min(1F, (tickCount + pt - t0) / TICKS_ARMAR) : 0F;
        // sube rápido y se pasa tantito (como un resorte), luego se asienta
        float sube = k >= 1F ? 1F : (float) (1 - Math.pow(1 - k, 3) + 0.08 * Math.sin(k * Math.PI));
        float abajo = 1F - sube;
        int arma = h.geo().bone("arma");
        pose.addRot(arma, abajo * AGACHADA_GRADOS * (float) Math.PI / 180F, 0, 0);
        pose.addPos(arma, 0, abajo * AGACHADA_PX, 0);
        // el fogonazo solo un instante, justo al disparar
        Object en = h.data.get("disparoEn");
        float dt = en instanceof Integer t ? tickCount + pt - t : 999F;
        pose.hide(h.geo().bone("fogonazo"), dt > 2.5F);
    }

    // ------------------------------------------------------------------ como entidad

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(1, 1.5, 1).move(0, 1, 0);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 40 * 40;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag t) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag t) {
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return new ClientboundAddEntityPacket(this);
    }
}
