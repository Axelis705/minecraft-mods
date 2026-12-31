package com.axelismon;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * Servidor → cliente: un personaje habla. voz = "rafa.hola": si algún día existe el sonido axelismon:voz.rafa.hola.1 (2, 3...) se escucha con cada línea.
 * botones = "clave|Texto"; premios = "objeto|cantidad|Nombre" ("moneda" es el dinero).
 */
public record CharlaPayload(int entidad, String id, String nombre, String rango, int color, float tono, String voz, List<String> lineas, List<String> botones,
                            List<String> premios) implements CustomPacketPayload {
    public static final Type<CharlaPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "charla"));

    public static final StreamCodec<FriendlyByteBuf, CharlaPayload> CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeVarInt(p.entidad);
                b.writeUtf(p.id);
                b.writeUtf(p.nombre);
                b.writeUtf(p.rango);
                b.writeInt(p.color);
                b.writeFloat(p.tono);
                b.writeUtf(p.voz);
                b.writeCollection(p.lineas, FriendlyByteBuf::writeUtf);
                b.writeCollection(p.botones, FriendlyByteBuf::writeUtf);
                b.writeCollection(p.premios, FriendlyByteBuf::writeUtf);
            },
            b -> new CharlaPayload(b.readVarInt(), b.readUtf(), b.readUtf(), b.readUtf(), b.readInt(), b.readFloat(), b.readUtf(), b.readList(FriendlyByteBuf::readUtf),
                    b.readList(FriendlyByteBuf::readUtf), b.readList(FriendlyByteBuf::readUtf)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
