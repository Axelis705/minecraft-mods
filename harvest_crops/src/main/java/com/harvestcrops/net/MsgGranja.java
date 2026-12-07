package com.harvestcrops.net;

import com.harvestcrops.HarvestCrops;
import com.harvestcrops.granja.Granja;
import com.harvestcrops.granja.Granjas;
import com.harvestcrops.oleada.Oleadas;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Servidor → jugadores cerca de una granja (cada medio segundo): cómo va, para el panel de la derecha y el borde de la zona.
 */
public record MsgGranja(String dueno, int estado, int falta, int oleada, int temporadas, int record, int vivos, int porSalir, int total,
                        int cultivos, int inicio, int maduros, int jugadores, float vida, int radio, int x, int y, int z, int resultado, int premio,
                        boolean dentro, boolean jefe) {

    public void write(FriendlyByteBuf b) {
        b.writeUtf(dueno);
        b.writeVarInt(estado);
        b.writeVarInt(falta);
        b.writeVarInt(oleada);
        b.writeVarInt(temporadas);
        b.writeVarInt(record);
        b.writeVarInt(vivos);
        b.writeVarInt(porSalir);
        b.writeVarInt(total);
        b.writeVarInt(cultivos);
        b.writeVarInt(inicio);
        b.writeVarInt(maduros);
        b.writeVarInt(jugadores);
        b.writeFloat(vida);
        b.writeVarInt(radio);
        b.writeInt(x);
        b.writeInt(y);
        b.writeInt(z);
        b.writeVarInt(resultado);
        b.writeVarInt(premio);
        b.writeBoolean(dentro);
        b.writeBoolean(jefe);
    }

    public static MsgGranja read(FriendlyByteBuf b) {
        return new MsgGranja(b.readUtf(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(),
                b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readFloat(), b.readVarInt(), b.readInt(), b.readInt(),
                b.readInt(), b.readVarInt(), b.readVarInt(), b.readBoolean(), b.readBoolean());
    }

    /** A los que están cerca de la granja (a 32 bloques del borde). */
    public static void mandar(ServerLevel l, Granja g) {
        for (ServerPlayer p : l.players()) {
            if (!g.dentro(p.getX(), p.getY(), p.getZ(), 32)) {
                continue;
            }
            boolean dentro = g.dentro(p.getX(), p.getY(), p.getZ(), 0);
            HarvestCrops.NET.toPlayer(p, new MsgGranja(g.duenoNombre, g.estado.ordinal(), g.falta, g.oleada, g.temporadas, g.record, g.enemigos.size(),
                    g.porSalir, g.totalOleada, g.cultivos.size(), g.cultivosInicio, g.maduros, g.jugadoresAhora, Oleadas.multVida(g), g.radio,
                    g.pos.getX(), g.pos.getY(), g.pos.getZ(), g.resultado, g.premio, dentro, Oleadas.esJefe(g.oleada)));
        }
    }

    /** (Cliente) Lo recibe el panel. */
    public static void recibir(MsgGranja m) {
        com.harvestcrops.client.HudGranja.recibir(m);
    }

    static boolean valido(ServerPlayer p) {
        return Granjas.valido(p);
    }
}
