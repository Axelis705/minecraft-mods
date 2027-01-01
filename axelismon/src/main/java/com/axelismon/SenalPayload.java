package com.axelismon;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

/** Servidor → cliente: alguien del equipo señaló ese punto (o a esa criatura: su número de entidad, -1 si no) con la rueda del ratón. */
public record SenalPayload(UUID quien, double x, double y, double z, int entidad) implements CustomPacketPayload {
    public static final Type<SenalPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "senal"));

    public static final StreamCodec<FriendlyByteBuf, SenalPayload> CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeUUID(p.quien);
                b.writeDouble(p.x);
                b.writeDouble(p.y);
                b.writeDouble(p.z);
                b.writeVarInt(p.entidad);
            },
            b -> new SenalPayload(b.readUUID(), b.readDouble(), b.readDouble(), b.readDouble(), b.readVarInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
