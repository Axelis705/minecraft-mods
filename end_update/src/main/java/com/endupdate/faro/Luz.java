package com.endupdate.faro;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** La luz que gira arriba de El Faro (y la negra que gira al revés, abajo). Solo se ve: vive en la linterna y se guarda con el mundo. */
public class Luz extends Entity {
    /** Donde está la linterna de arriba, y qué tan rápido gira (radianes por tick). */
    public static final int ALTURA = Plano.MAR + 107;
    public static final double GIRA = 0.011;

    public Luz(EntityType<? extends Luz> t, Level l) {
        super(t, l);
        noPhysics = true;
        //#if MC < 1.21.2
        noCulling = true;
        //#endif
        setNoGravity(true);
    }

    /** Hacia dónde apunta el haz en ese momento. Solo depende de la hora del mundo: todos lo ven igual. */
    public static double angulo(Level l, float pt) {
        return (l.getGameTime() % 1000000L + pt) * GIRA;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return true;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    //#if MC >= 1.21.2
    //$$ @Override
    //$$ public boolean hurtServer(net.minecraft.server.level.ServerLevel l, net.minecraft.world.damagesource.DamageSource s, float n) {
    //$$     return false;
    //$$ }
    //#else
    @Override
    public boolean hurt(net.minecraft.world.damagesource.DamageSource s, float n) {
        return false;
    }
    //#endif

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
    //$$ protected void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput t) {
    //$$ }
    //$$
    //$$ @Override
    //$$ protected void addAdditionalSaveData(net.minecraft.world.level.storage.ValueOutput t) {
    //$$ }
    //#else
    @Override
    protected void readAdditionalSaveData(CompoundTag t) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag t) {
    }
    //#endif

    //#if MC < 1.20.5
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket() {
        return new net.minecraft.network.protocol.game.ClientboundAddEntityPacket(this);
    }
    //#endif
}
