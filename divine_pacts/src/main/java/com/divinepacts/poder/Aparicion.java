package com.divinepacts.poder;

import com.axeliscore.anim.AnimHost;
import com.axeliscore.anim.Animated;
import com.divinepacts.registry.ModRegistry;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Lo que un poder hace aparecer en el mundo: un modelo animado (la ola de Poseidón, el martillo de Thor, las púas de Lithara...). No
 * choca, no se guarda y se va solo cuando termina su animación. El modelo es {@code geo/poder/<tipo>.geo.json}, con su animación
 * "aparecer" en {@code animations/poder/<tipo>.animation.json} y su textura {@code textures/poder/<tipo>.png}; los hace
 * {@code herramientas/poderes.py}.
 */
public class Aparicion extends Entity implements Animated {
    private static final EntityDataAccessor<String> TIPO = SynchedEntityData.defineId(Aparicion.class, EntityDataSerializers.STRING);
    private final AnimHost anim = new AnimHost();
    /** (Servidor) Cuántos ticks vive y a quién sigue (null = se queda donde apareció). */
    private int vida = 40;
    private Entity sigue;

    public Aparicion(EntityType<? extends Aparicion> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
    }

    /**
     * Hace aparecer un modelo.
     *
     * @param giro  hacia dónde mira (grados, como el giro de un jugador)
     * @param vida  ticks que dura (lo que dura su animación)
     * @param sigue si no es null, la aparición se mueve y gira con esa entidad (alas, auras)
     */
    public static Aparicion poner(ServerLevel l, String tipo, Vec3 pos, float giro, int vida, Entity sigue) {
        Aparicion a = new Aparicion(ModRegistry.APARICION.get(), l);
        a.entityData.set(TIPO, tipo);
        a.vida = vida;
        a.sigue = sigue;
        a.setPos(pos.x, pos.y, pos.z);
        a.setYRot(giro);
        a.yRotO = giro;
        l.addFreshEntity(a);
        return a;
    }

    public String tipo() {
        return entityData.get(TIPO);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            return;
        }
        if (sigue != null && sigue.isAlive()) {
            setPos(sigue.getX(), sigue.getY(), sigue.getZ());
            setYRot(sigue.getYRot());
        }
        if (tickCount >= vida) {
            discard();
        }
    }

    @Override
    public AnimHost axHost() {
        return anim;
    }

    @Override
    public void axAnimate(AnimHost h, float partial) {
        h.play("base", "aparecer", 0F);
    }

    // ------------------------------------------------------------------ lo de siempre de una entidad

    //#if MC >= 1.20.5
    //$$ @Override
    //$$ protected void defineSynchedData(SynchedEntityData.Builder b) {
    //$$     b.define(TIPO, "");
    //$$ }
    //#else
    @Override
    protected void defineSynchedData() {
        this.entityData.define(TIPO, "");
    }
    //#endif

    //#if MC >= 1.21.6
    //$$ @Override
    //$$ protected void addAdditionalSaveData(net.minecraft.world.level.storage.ValueOutput out) {
    //$$ }
    //$$
    //$$ @Override
    //$$ protected void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput in) {
    //$$ }
    //#else
    @Override
    protected void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
    }

    @Override
    protected void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
    }
    //#endif

    //#if MC >= 1.21.2
    //$$ @Override
    //$$ public boolean hurtServer(ServerLevel level, net.minecraft.world.damagesource.DamageSource source, float amount) {
    //$$     return false;
    //$$ }
    //#endif

    //#if MC < 1.20.5
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket() {
        return new net.minecraft.network.protocol.game.ClientboundAddEntityPacket(this);
    }
    //#endif

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }
}
