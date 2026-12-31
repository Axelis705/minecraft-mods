package com.axelismon;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Cliente → servidor: qué botón eligió al hablar con un personaje. El servidor vuelve a revisar todo. */
public record RespuestaPayload(String id, String opcion) implements CustomPacketPayload {
    public static final Type<RespuestaPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "respuesta"));

    public static final StreamCodec<FriendlyByteBuf, RespuestaPayload> CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeUtf(p.id, 64);
                b.writeUtf(p.opcion, 64);
            },
            b -> new RespuestaPayload(b.readUtf(64), b.readUtf(64)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
