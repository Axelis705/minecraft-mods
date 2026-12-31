package com.axelismon;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * Servidor → cliente: sale la mano de la isla.
 *
 * @param x,y,z    donde brota del suelo
 * @param dx,dz    hacia dónde está el portal (una unidad)
 * @param lado     de qué lado mira la palma (1 o -1)
 * @param escala   qué tan grande
 * @param baja     cuánto se agacha para pegarle a algo bajito
 * @param bloques  el marco que va a salir volando
 */
public record ManoPayload(double x, double y, double z, float dx, float dz, int lado, float escala, float baja, List<BlockPos> bloques)
        implements CustomPacketPayload {
    public static final Type<ManoPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "mano"));

    public static final StreamCodec<FriendlyByteBuf, ManoPayload> CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeDouble(p.x);
                b.writeDouble(p.y);
                b.writeDouble(p.z);
                b.writeFloat(p.dx);
                b.writeFloat(p.dz);
                b.writeByte(p.lado);
                b.writeFloat(p.escala);
                b.writeFloat(p.baja);
                b.writeCollection(p.bloques, (o, v) -> o.writeBlockPos(v));
            },
            b -> new ManoPayload(b.readDouble(), b.readDouble(), b.readDouble(), b.readFloat(), b.readFloat(), b.readByte(), b.readFloat(), b.readFloat(),
                    b.readList(o -> o.readBlockPos())));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
