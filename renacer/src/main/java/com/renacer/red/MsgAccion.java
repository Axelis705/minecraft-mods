package com.renacer.red;

import com.renacer.Muerte;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * Del Registro de almas al servidor: tomar la misión de un alma, darla a todos, (el alma misma) pedir ayuda, o comprar un alma en el altar
 * {@link #altar} con tótems.
 */
public class MsgAccion {
    public static final int TOMAR = 0, TODOS = 1, AYUDA = 2, COMPRAR = 3;
    public final int accion;
    public final UUID alma;
    /** Para comprar: en qué altar. */
    public final BlockPos altar;

    public MsgAccion(int accion, UUID alma) {
        this(accion, alma, BlockPos.ZERO);
    }

    public MsgAccion(int accion, UUID alma, BlockPos altar) {
        this.accion = accion;
        this.alma = alma;
        this.altar = altar;
    }

    public static void escribir(MsgAccion m, PacketBuffer b) {
        b.writeVarInt(m.accion);
        b.writeUUID(m.alma);
        b.writeBlockPos(m.altar);
    }

    public static MsgAccion leer(PacketBuffer b) {
        return new MsgAccion(b.readVarInt(), b.readUUID(), b.readBlockPos());
    }

    public static void manejar(MsgAccion m, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayerEntity p = ctx.get().getSender();
        if (p != null) {
            ctx.get().enqueueWork(() -> {
                if (m.accion == COMPRAR) {
                    Muerte.comprar(p, m.alma, m.altar);
                } else {
                    Muerte.accion(p, m.accion, m.alma);
                }
            });
        }
        ctx.get().setPacketHandled(true);
    }
}
