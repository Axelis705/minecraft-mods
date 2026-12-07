package com.renacer.red;

import net.minecraft.network.PacketBuffer;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.network.NetworkEvent;

import java.util.function.Supplier;

/** Al alma que va a renacer: en qué altar y cuándo empezó el ritual (su cámara da vueltas alrededor hasta que renace). */
public class MsgRitual {
    public final BlockPos altar;
    public final long inicio;

    public MsgRitual(BlockPos altar, long inicio) {
        this.altar = altar;
        this.inicio = inicio;
    }

    public static void escribir(MsgRitual m, PacketBuffer b) {
        b.writeBlockPos(m.altar);
        b.writeLong(m.inicio);
    }

    public static MsgRitual leer(PacketBuffer b) {
        return new MsgRitual(b.readBlockPos(), b.readLong());
    }

    public static void manejar(MsgRitual m, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.renacer.cliente.CamaraRitual.empezar(m.altar, m.inicio)));
        ctx.get().setPacketHandled(true);
    }
}
