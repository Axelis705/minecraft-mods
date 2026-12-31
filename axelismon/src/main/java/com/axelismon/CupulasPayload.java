package com.axelismon;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** Servidor → cliente: las zonas cerradas para ese jugador, para que choque con ellas sin tirones. */
public record CupulasPayload(List<Muro> cerradas) implements CustomPacketPayload {
    public static final Type<CupulasPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "cupulas"));

    public static final StreamCodec<FriendlyByteBuf, CupulasPayload> CODEC = StreamCodec.of(
            (b, p) -> b.writeCollection(p.cerradas, (o, m) -> {
                o.writeInt(m.x0());
                o.writeInt(m.z0());
                o.writeInt(m.x1());
                o.writeInt(m.z1());
            }),
            b -> new CupulasPayload(b.readList(o -> new Muro(o.readInt(), o.readInt(), o.readInt(), o.readInt()))));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
