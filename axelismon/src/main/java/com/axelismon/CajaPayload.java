package com.axelismon;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * Servidor → cliente. gana &lt; 0: mostrar lo que trae la caja (premios ordenados, con su porcentaje) y cuántas llaves tiene. gana ≥ 0: alguien la está
 * abriendo; premios es la tira que va saliendo y gana es en cuál se detiene. Cada premio: "objeto|cantidad|nombre|rareza|porcentaje|los del grupo (con ~porcentaje), con comas".
 */
public record CajaPayload(BlockPos pos, String tipo, String nombre, int color, int llaves, int seguro, int gana, int quien, String jugador,
                          List<String> premios) implements CustomPacketPayload {
    public static final Type<CajaPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "caja"));

    public static final StreamCodec<FriendlyByteBuf, CajaPayload> CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeBlockPos(p.pos);
                b.writeUtf(p.tipo);
                b.writeUtf(p.nombre);
                b.writeInt(p.color);
                b.writeVarInt(p.llaves);
                b.writeVarInt(p.seguro);
                b.writeInt(p.gana);
                b.writeVarInt(p.quien);
                b.writeUtf(p.jugador);
                b.writeCollection(p.premios, FriendlyByteBuf::writeUtf);
            },
            b -> new CajaPayload(b.readBlockPos(), b.readUtf(), b.readUtf(), b.readInt(), b.readVarInt(), b.readVarInt(), b.readInt(), b.readVarInt(), b.readUtf(),
                    b.readList(FriendlyByteBuf::readUtf)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
