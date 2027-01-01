package com.axelismon;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Servidor → cliente: cuánto lleva jugado hoy y cuánto le toca, en segundos (limite 0 = no hay límite en el servidor); cuándo se renueva. */
public record TiempoPayload(int usado, int limite, boolean exento, String renueva) implements CustomPacketPayload {
    public static final Type<TiempoPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "tiempo"));

    public static final StreamCodec<FriendlyByteBuf, TiempoPayload> CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeVarInt(p.usado);
                b.writeVarInt(p.limite);
                b.writeBoolean(p.exento);
                b.writeUtf(p.renueva);
            },
            b -> new TiempoPayload(b.readVarInt(), b.readVarInt(), b.readBoolean(), b.readUtf()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
