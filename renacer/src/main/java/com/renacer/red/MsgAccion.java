package com.renacer.red;

import com.renacer.Muerte;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.fml.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

/** Del Registro de almas al servidor: tomar la misión de un alma, darla a todos, o (el alma misma) pedir ayuda. */
public class MsgAccion {
    public static final int TOMAR = 0, TODOS = 1, AYUDA = 2;
    public final int accion;
    public final UUID alma;

    public MsgAccion(int accion, UUID alma) {
        this.accion = accion;
        this.alma = alma;
    }

    public static void escribir(MsgAccion m, PacketBuffer b) {
        b.writeVarInt(m.accion);
        b.writeUUID(m.alma);
    }

    public static MsgAccion leer(PacketBuffer b) {
        return new MsgAccion(b.readVarInt(), b.readUUID());
    }

    public static void manejar(MsgAccion m, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayerEntity p = ctx.get().getSender();
        if (p != null) {
            ctx.get().enqueueWork(() -> Muerte.accion(p, m.accion, m.alma));
        }
        ctx.get().setPacketHandled(true);
    }
}
