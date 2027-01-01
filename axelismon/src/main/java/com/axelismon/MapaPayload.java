package com.axelismon;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Servidor → cliente, el mapa de la isla. zona 0: cómo va ("descubiertas|a las que puede entrar|la que acaba de descubrir", con comas).
 * zona 1 a 9: un trozo del dibujo de esa zona (parte de partes), o partes = 0 si todavía se está dibujando.
 */
public record MapaPayload(int zona, String texto, int parte, int partes, byte[] datos) implements CustomPacketPayload {
    public static final Type<MapaPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "mapa"));

    public static final StreamCodec<FriendlyByteBuf, MapaPayload> CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeVarInt(p.zona);
                b.writeUtf(p.texto);
                b.writeVarInt(p.parte);
                b.writeVarInt(p.partes);
                b.writeByteArray(p.datos);
            },
            b -> new MapaPayload(b.readVarInt(), b.readUtf(), b.readVarInt(), b.readVarInt(), b.readByteArray(1 << 20)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
