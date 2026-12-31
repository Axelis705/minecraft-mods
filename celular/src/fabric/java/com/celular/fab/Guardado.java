package com.celular.fab;

import com.celular.plat.Ids;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

/** Lo que el mod guarda con cada jugador (el celular del bolsillo). No se pierde al morir. */
public final class Guardado {
    private static final AttachmentType<CompoundTag> TIPO = AttachmentRegistry.<CompoundTag>builder().persistent(CompoundTag.CODEC).copyOnDeath()
            .buildAndRegister(Ids.mod("jugador"));

    private Guardado() {
    }

    public static void registrar() {
    }

    public static CompoundTag de(ServerPlayer p) {
        CompoundTag t = p.getAttached(TIPO);
        if (t == null) {
            t = new CompoundTag();
            p.setAttached(TIPO, t);
        }
        return t;
    }
}
