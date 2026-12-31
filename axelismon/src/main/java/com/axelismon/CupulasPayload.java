package com.axelismon;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** Servidor → cliente: las zonas cerradas para ese jugador, para que choque con ellas sin tirones. */
public record CupulasPayload(List<Cerrada> cerradas) implements CustomPacketPayload {
    public static final Type<CupulasPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "cupulas"));

    public static final StreamCodec<FriendlyByteBuf, CupulasPayload> CODEC = StreamCodec.of(
            (b, p) -> b.writeCollection(p.cerradas, (o, c) -> c.escribir(o)),
            b -> new CupulasPayload(b.readList(Cerrada::leer)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
