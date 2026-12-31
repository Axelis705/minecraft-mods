package com.cajitamusical;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** Algo que solo se dibuja (no se guarda, no choca, no se mueve solo). Vive únicamente en el cliente; {@link #dibujo} dice qué se ve. */
public final class Ilusion extends Entity {
    /** Lo que dibuja (en el cliente es un Dibujo). */
    public Object dibujo;
    public float ancho = 1, alto = 2;

    public Ilusion(EntityType<?> t, Level l) {
        super(t, l);
        noPhysics = true;
        setNoGravity(true);
        noCulling = true;
    }

    /** Exactamente ahí, sin mezclar con dónde estaba antes (nada de temblores entre un tick y otro). */
    public void en(double x, double y, double z) {
        setPos(x, y, z);
        xo = xOld = x;
        yo = yOld = y;
        zo = zOld = z;
    }

    @Override
    public void tick() {
    }

    @Override
    public EntityDimensions getDimensions(Pose p) {
        return EntityDimensions.fixed(ancho, alto);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(3);
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return true;
    }

    @Override
    protected void defineSynchedData() {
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
