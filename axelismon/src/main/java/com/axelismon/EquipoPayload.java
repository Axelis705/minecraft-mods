package com.axelismon;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.UUID;

/** Servidor → cliente: el equipo del jugador (él incluido), dónde anda cada quien, sus marcadores y quién lo invita. */
public record EquipoPayload(boolean tiene, int maximo, List<Miembro> miembros, List<String> invitan) implements CustomPacketPayload {
    /** "aqui": se sabe dónde está (conectado y en el mismo mundo). */
    public record Miembro(UUID id, String nombre, boolean conectado, boolean aqui, int x, int z, boolean marca, int mx, int mz) {
    }

    public static final Type<EquipoPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "equipo"));

    public static final StreamCodec<FriendlyByteBuf, EquipoPayload> CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeBoolean(p.tiene);
                b.writeVarInt(p.maximo);
                b.writeCollection(p.miembros, (q, m) -> {
                    q.writeUUID(m.id);
                    q.writeUtf(m.nombre);
                    q.writeBoolean(m.conectado);
                    q.writeBoolean(m.aqui);
                    q.writeVarInt(m.x);
                    q.writeVarInt(m.z);
                    q.writeBoolean(m.marca);
                    q.writeVarInt(m.mx);
                    q.writeVarInt(m.mz);
                });
                b.writeCollection(p.invitan, FriendlyByteBuf::writeUtf);
            },
            b -> new EquipoPayload(b.readBoolean(), b.readVarInt(),
                    b.readList(q -> new Miembro(q.readUUID(), q.readUtf(), q.readBoolean(), q.readBoolean(), q.readVarInt(), q.readVarInt(), q.readBoolean(), q.readVarInt(), q.readVarInt())),
                    b.readList(FriendlyByteBuf::readUtf)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
