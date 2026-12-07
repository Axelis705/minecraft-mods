package com.renacer.red;

import net.minecraft.network.PacketBuffer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.network.NetworkEvent;

import java.util.function.Supplier;

/** Destello en la pantalla de quien lo recibe (blanco al renacer, azul al morir). */
public class MsgDestello {
    public final int ticks;
    public final int color;

    public MsgDestello(int ticks, int color) {
        this.ticks = ticks;
        this.color = color;
    }

    public static void escribir(MsgDestello m, PacketBuffer b) {
        b.writeVarInt(m.ticks);
        b.writeInt(m.color);
    }

    public static MsgDestello leer(PacketBuffer b) {
        return new MsgDestello(b.readVarInt(), b.readInt());
    }

    public static void manejar(MsgDestello m, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.renacer.cliente.Pantalla.destello(m.ticks, m.color)));
        ctx.get().setPacketHandled(true);
    }
}
