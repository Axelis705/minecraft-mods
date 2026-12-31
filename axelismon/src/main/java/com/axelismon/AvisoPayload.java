package com.axelismon;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Servidor → cliente: un aviso chico en la orilla. Si llega otro con la misma clave, se actualiza en su lugar en vez de amontonarse. */
public record AvisoPayload(String clave, int icono, int color, String titulo, String texto, String sonido) implements CustomPacketPayload {
    public static final Type<AvisoPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "aviso"));

    public static final StreamCodec<FriendlyByteBuf, AvisoPayload> CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeUtf(p.clave);
                b.writeByte(p.icono);
                b.writeInt(p.color);
                b.writeUtf(p.titulo);
                b.writeUtf(p.texto);
                b.writeUtf(p.sonido);
            },
            b -> new AvisoPayload(b.readUtf(), b.readByte(), b.readInt(), b.readUtf(), b.readUtf(), b.readUtf()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
