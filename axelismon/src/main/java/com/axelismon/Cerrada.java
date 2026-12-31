package com.axelismon;

import net.minecraft.network.FriendlyByteBuf;

/** Una cúpula cerrada para un jugador: dónde está, a qué altura queda el suelo, su color y lo que se escribe en la pared. */
public record Cerrada(Muro muro, int suelo, int color, String zona, String motivo) {
    void escribir(FriendlyByteBuf b) {
        b.writeInt(muro.x0());
        b.writeInt(muro.z0());
        b.writeInt(muro.x1());
        b.writeInt(muro.z1());
        b.writeInt(suelo);
        b.writeInt(color);
        b.writeUtf(zona);
        b.writeUtf(motivo);
    }

    static Cerrada leer(FriendlyByteBuf b) {
        return new Cerrada(new Muro(b.readInt(), b.readInt(), b.readInt(), b.readInt()), b.readInt(), b.readInt(), b.readUtf(), b.readUtf());
    }
}
