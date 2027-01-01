package com.axelismon;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Servidor → cliente: ese Pokémon salvaje (por su número de entidad) le salió a ese jugador; "mio" si es el de esta computadora. */
public record DuenoPayload(int entidad, String nombre, boolean mio) implements CustomPacketPayload {
    public static final Type<DuenoPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "dueno"));

    public static final StreamCodec<FriendlyByteBuf, DuenoPayload> CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeVarInt(p.entidad);
                b.writeUtf(p.nombre);
                b.writeBoolean(p.mio);
            },
            b -> new DuenoPayload(b.readVarInt(), b.readUtf(), b.readBoolean()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
