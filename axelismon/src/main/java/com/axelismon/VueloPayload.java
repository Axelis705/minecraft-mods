package com.axelismon;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Servidor → cliente, el viaje rápido: en qué parada está (0 = ninguna; si no, se abre la ventana), cuáles ya reclamó (un bit por parada), cuánto cuesta
 * y si ya tiene el permiso para volar en sus propios Pokémon.
 */
public record VueloPayload(int aqui, int reclamadas, long precio, long precioPermiso, boolean permiso, boolean pidePermiso) implements CustomPacketPayload {
    public static final Type<VueloPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "vuelo"));

    public static final StreamCodec<FriendlyByteBuf, VueloPayload> CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeVarInt(p.aqui);
                b.writeVarInt(p.reclamadas);
                b.writeVarLong(p.precio);
                b.writeVarLong(p.precioPermiso);
                b.writeBoolean(p.permiso);
                b.writeBoolean(p.pidePermiso);
            },
            b -> new VueloPayload(b.readVarInt(), b.readVarInt(), b.readVarLong(), b.readVarLong(), b.readBoolean(), b.readBoolean()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
