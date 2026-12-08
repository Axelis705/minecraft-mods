package com.harvestcrops.net;

import net.minecraft.network.FriendlyByteBuf;

/** Servidor → jugador: Odelín grita algo (sale su cara y el texto abajo de la pantalla unos segundos). */
public record MsgGrito(String clave, String extra) {

    public void write(FriendlyByteBuf b) {
        b.writeUtf(clave);
        b.writeUtf(extra);
    }

    public static MsgGrito read(FriendlyByteBuf b) {
        return new MsgGrito(b.readUtf(), b.readUtf());
    }

    /** (Cliente) */
    public static void recibir(MsgGrito m) {
        com.harvestcrops.client.Gritos.recibir(m.clave(), m.extra());
    }
}
