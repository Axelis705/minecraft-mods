package com.celular;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * Marca invisible que solo existe en cada cliente (nunca en el servidor): está junto a la cámara y su renderizador dibuja el haz de
 * luz de todas las linternas que se ven (el cono, el círculo de luz sobre los bloques, el polvito y el brillo del celular). Se usa una
 * entidad porque así se dibuja dentro del mundo (con profundidad) igual en todas las versiones.
 */
public class HazEntity extends Entity {
    /** Lo que hace en cada tick del cliente (lo pone {@code client/Haz}; en el servidor no hay nada). */
    public static Runnable tickCliente;

    public HazEntity(EntityType<? extends HazEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        setNoGravity(true);
    }

    @Override
    public void tick() {
        if (!level().isClientSide()) {
            discard();                                     // por si alguna vez llega al servidor
            return;
        }
        Runnable r = tickCliente;
        if (r != null) {
            r.run();
        }
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return true;
    }

    //#if MC >= 1.20.5
    //$$ @Override
    //$$ protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder b) {
    //$$ }
    //#else
    @Override
    protected void defineSynchedData() {
    }
    //#endif

    //#if MC >= 1.21.2
    //$$ @Override
    //$$ public boolean hurtServer(net.minecraft.server.level.ServerLevel level, net.minecraft.world.damagesource.DamageSource src, float amount) {
    //$$     return false;
    //$$ }
    //#endif

    //#if MC >= 1.21.6
    //$$ @Override
    //$$ protected void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput in) {
    //$$ }
    //$$
    //$$ @Override
    //$$ protected void addAdditionalSaveData(net.minecraft.world.level.storage.ValueOutput out) {
    //$$ }
    //#else
    @Override
    protected void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
    }
    //#endif
}
