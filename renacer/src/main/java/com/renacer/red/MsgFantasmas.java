package com.renacer.red;

import net.minecraft.network.PacketBuffer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Dónde anda cada alma cerca de quien lo recibe (10 veces por segundo). Minecraft no le manda a los vivos los jugadores que están en
 * espectador, así que sin esto los vivos nunca verían a los fantasmas.
 */
public class MsgFantasmas {
    public static class Entrada {
        public UUID id;
        /** De quién es la piel (el mismo id, salvo en el fantasma de prueba, que usa la de quien lo pidió). */
        public UUID piel;
        public String nombre;
        public float x, y, z, giro, mira;
    }

    public final List<Entrada> lista;

    public MsgFantasmas(List<Entrada> lista) {
        this.lista = lista;
    }

    public static void escribir(MsgFantasmas m, PacketBuffer b) {
        b.writeVarInt(m.lista.size());
        for (Entrada e : m.lista) {
            b.writeUUID(e.id);
            b.writeUUID(e.piel);
            b.writeUtf(e.nombre, 64);
            b.writeFloat(e.x);
            b.writeFloat(e.y);
            b.writeFloat(e.z);
            b.writeFloat(e.giro);
            b.writeFloat(e.mira);
        }
    }

    public static MsgFantasmas leer(PacketBuffer b) {
        int n = Math.min(b.readVarInt(), 256);
        List<Entrada> l = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            Entrada e = new Entrada();
            e.id = b.readUUID();
            e.piel = b.readUUID();
            e.nombre = b.readUtf(64);
            e.x = b.readFloat();
            e.y = b.readFloat();
            e.z = b.readFloat();
            e.giro = b.readFloat();
            e.mira = b.readFloat();
            l.add(e);
        }
        return new MsgFantasmas(l);
    }

    public static void manejar(MsgFantasmas m, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.renacer.cliente.Fantasmas.recibir(m)));
        ctx.get().setPacketHandled(true);
    }
}
