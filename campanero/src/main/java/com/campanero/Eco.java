package com.campanero;

import com.axeliscore.combat.Combate;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

import java.util.Optional;
import java.util.UUID;

/** Tu eco: camina exactamente por donde tú pasaste hace cinco segundos. Si lo tocas (a ti o a un amigo), duele. */
public class Eco extends Entity {
    private static final EntityDataAccessor<Optional<UUID>> DE = SynchedEntityData.defineId(Eco.class, EntityDataSerializers.OPTIONAL_UUID);
    public static final int DURA = 200;
    private Campanero jefe;
    private int espera;
    /** (Cliente) el paso, para mover brazos y piernas. */
    public float paso, pasoAntes, rapidez, rapidezAntes;

    public Eco(EntityType<? extends Eco> t, Level l) {
        super(t, l);
        noPhysics = true;
    }

    static void soltar(Campanero j, ServerPlayer p) {
        double[] q = j.pasado(p.getUUID());
        if (q == null) {
            return;
        }
        Eco e = new Eco(CampaneroMod.ECO.get(), j.level());
        e.jefe = j;
        e.entityData.set(DE, Optional.of(p.getUUID()));
        e.moveTo(q[0], q[1], q[2], (float) q[3], 0);
        j.level().addFreshEntity(e);
    }

    public UUID de() {
        return entityData.get(DE).orElse(null);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            double dx = getX() - xo, dz = getZ() - zo;
            float v = (float) Math.min(1, Math.sqrt(dx * dx + dz * dz) * 4);
            rapidezAntes = rapidez;
            rapidez += (v - rapidez) * 0.4F;
            pasoAntes = paso;
            paso += rapidez;
            return;
        }
        double[] q = jefe == null || !jefe.isAlive() ? null : jefe.pasado(de());
        if (q == null || tickCount > DURA) {
            Suceso.poner(level(), Suceso.DESTELLO, position().add(0, 1, 0), 0, 14, 1.6F, 0, 0);
            discard();
            return;
        }
        moveTo(q[0], q[1], q[2], (float) q[3], 0);
        if (--espera <= 0 && tickCount > 15) {
            for (ServerPlayer p : level().getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(0.25))) {
                if (Combate.blanco(jefe, p) && Combate.danar(p, Combate.fuente(level(), jefe), jefe.dano(8))) {
                    Combate.empujarDesde(p, position(), 0.7, 0.3);
                    Suceso.poner(level(), Suceso.DESTELLO, position().add(0, 1, 0), 0, 12, 2.2F, 0, 0);
                    espera = 20;
                }
            }
        }
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(DE, Optional.empty());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag t) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag t) {
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return new ClientboundAddEntityPacket(this);
    }
}
