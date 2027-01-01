package com.axelismon;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Servidor → cliente, el viaje rápido: en qué parada está (0 = ninguna; si no, se abre la ventana; -1 = está en el ayuntamiento y se abren los permisos), cuáles ya reclamó (un bit por parada), cuánto cuesta
 * y los permisos para montar (tierra, agua, vuelo; un bit por cada uno): cuáles tiene, cuáles se piden y qué cuestan.
 */
public record VueloPayload(int aqui, int reclamadas, long precio, int permisos, int pide, long[] precios) implements CustomPacketPayload {
    public static final Type<VueloPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "vuelo"));

    public static final StreamCodec<FriendlyByteBuf, VueloPayload> CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeVarInt(p.aqui);
                b.writeVarInt(p.reclamadas);
                b.writeVarLong(p.precio);
                b.writeVarInt(p.permisos);
                b.writeVarInt(p.pide);
                b.writeLongArray(p.precios);
            },
            b -> new VueloPayload(b.readVarInt(), b.readVarInt(), b.readVarLong(), b.readVarInt(), b.readVarInt(), b.readLongArray()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
