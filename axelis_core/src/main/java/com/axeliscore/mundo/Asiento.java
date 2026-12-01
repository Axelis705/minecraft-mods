package com.axeliscore.mundo;

import com.axeliscore.registry.CoreEntities;
import net.minecraft.core.BlockPos;
//#if MC >= 1.20.5
//$$ import net.minecraft.network.syncher.SynchedEntityData;
//#endif
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * Un asiento invisible: el jugador se "monta" en él para quedar sentado en un bloque (taburete, silla, banca). Se quita solo cuando se
 * levanta o cuando el bloque ya no está. También lo usa la cámara de cine como punto de vista (sin estar en el mundo).
 */
public class Asiento extends Entity {
    private BlockPos bloque;

    public Asiento(EntityType<? extends Asiento> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static Asiento crear(Level level) {
        return new Asiento(CoreEntities.ASIENTO.get(), level);
    }

    public Asiento bloque(BlockPos pos) {
        this.bloque = pos == null ? null : pos.immutable();
        return this;
    }

    public BlockPos bloque() {
        return bloque;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && tickCount > 5) {
            boolean sinBloque = bloque != null && level().getBlockState(bloque).isAir();
            if (getPassengers().isEmpty() || sinBloque) {
                ejectPassengers();
                discard();
            }
        }
    }

    // ------------------------------------------------------------------ dónde queda sentado

    //#if MC >= 1.20.5
    //$$ @Override
    //$$ protected net.minecraft.world.phys.Vec3 getPassengerAttachmentPoint(Entity e, net.minecraft.world.entity.EntityDimensions d, float escala) {
    //$$     return net.minecraft.world.phys.Vec3.ZERO;
    //$$ }
    //#else
    @Override
    public double getPassengersRidingOffset() {
        return 0;
    }
    //#endif

    // ------------------------------------------------------------------ lo de siempre de una entidad

    //#if MC >= 1.20.5
    //$$ @Override
    //$$ protected void defineSynchedData(SynchedEntityData.Builder b) {
    //$$ }
    //#else
    @Override
    protected void defineSynchedData() {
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

    @Override
    public boolean isPushable() {
        return false;
    }
}
