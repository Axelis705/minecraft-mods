package com.cajitamusical;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Lo único que lleva la cuenta en el servidor: cuándo se abrió, hasta dónde han caminado y qué recuerdos ya aparecieron. */
public class CajitaBE extends BlockEntity {
    /** Hora del mundo en que pasó cada cosa (-1 = todavía no). */
    public long abre = -1, cierra = -1, fin = -1;
    public final long[] hitos = {-1, -1, -1};
    /** Hasta dónde del camino llegaron (en bloques). */
    public float avance;

    public CajitaBE(BlockPos p, BlockState s) {
        super(CajitaMusical.CAJITA_BE.get(), p, s);
    }

    /** Las que tiene cargadas este cliente. */
    public static final java.util.Set<CajitaBE> EN_CLIENTE = java.util.concurrent.ConcurrentHashMap.newKeySet();

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && level.isClientSide) {
            EN_CLIENTE.removeIf(BlockEntity::isRemoved);
            EN_CLIENTE.add(this);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        EN_CLIENTE.remove(this);
    }

    public boolean abierta() {
        return abre >= 0 && cierra < 0;
    }

    /** Clic: abre o cierra. false = espera a que acabe lo que está haciendo. */
    boolean tocar() {
        long n = level.getGameTime();
        if (abierta()) {
            if (n - abre < 60) {
                return false;
            }
            cierra = n;
        } else {
            if (cierra >= 0 && n - cierra < 80) {
                return false;
            }
            abre = n;
            cierra = fin = -1;
            avance = 0;
            java.util.Arrays.fill(hitos, -1);
        }
        avisar();
        return true;
    }

    private void avisar() {
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    static void tick(Level l, BlockPos p, BlockState s, CajitaBE b) {
        if (!b.abierta() || l.getGameTime() % 4 != 0) {
            return;
        }
        long n = l.getGameTime();
        if (n - b.abre < Tiempos.CAMINO * 20) {
            return;                     // primero termina de pasar la ola
        }
        Direction f = s.getValue(CajitaBlock.FRENTE);
        float a = b.avance;
        for (Player j : l.players()) {
            double x = j.getX() - p.getX() - 0.5, z = j.getZ() - p.getZ() - 0.5, largo = x * f.getStepX() + z * f.getStepZ(), lado = Math.abs(x * f.getStepZ()) + Math.abs(z * f.getStepX());
            if (lado < 9 && largo > 0 && largo < Tiempos.LARGO + 8 && Math.abs(j.getY() - p.getY()) < 12) {
                a = Math.max(a, (float) Math.min(largo, Tiempos.LARGO));
            }
        }
        // de a poquito, aunque alguien corra o vuele: el camino se arma delante de él
        a = Math.min(a, b.avance + 1.3F);
        boolean cambio = a > b.avance + 0.05F;
        b.avance = a;
        for (int i = 0; i < 3; i++) {
            if (b.hitos[i] < 0 && a >= Tiempos.RECUERDO[i] - 7) {
                b.hitos[i] = n;
                cambio = true;
            }
        }
        if (b.fin < 0 && a >= Tiempos.LARGO - 1.5F && n - b.hitos[2] > 60) {
            b.fin = n;
            cambio = true;
        }
        if (cambio) {
            b.avisar();
        }
    }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.putLong("abre", abre);
        t.putLong("cierra", cierra);
        t.putLong("fin", fin);
        t.putLongArray("hitos", hitos);
        t.putFloat("avance", avance);
    }

    @Override
    public void load(CompoundTag t) {
        super.load(t);
        if (!t.contains("abre")) {
            return;
        }
        abre = t.getLong("abre");
        cierra = t.getLong("cierra");
        fin = t.getLong("fin");
        long[] h = t.getLongArray("hitos");
        for (int i = 0; i < 3; i++) {
            hitos[i] = i < h.length ? h[i] : -1;
        }
        avance = t.getFloat("avance");
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(2);
    }
}
