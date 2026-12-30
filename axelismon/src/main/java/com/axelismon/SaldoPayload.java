package com.axelismon;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Servidor → cliente: el saldo del jugador y cómo se escribe la moneda del servidor (para la esquina de la pantalla). */
public record SaldoPayload(long saldo, String nombre, String simbolo, String formato, String miles) implements CustomPacketPayload {
    public static final Type<SaldoPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "saldo"));

    public static final StreamCodec<FriendlyByteBuf, SaldoPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarLong(p.saldo());
                buf.writeUtf(p.nombre());
                buf.writeUtf(p.simbolo());
                buf.writeUtf(p.formato());
                buf.writeUtf(p.miles());
            },
            buf -> new SaldoPayload(buf.readVarLong(), buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readUtf()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
