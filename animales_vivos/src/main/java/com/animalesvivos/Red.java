package com.animalesvivos;

import com.animalesvivos.plat.Net;
import net.minecraft.network.FriendlyByteBuf;

/** Los mensajes del servidor al cliente: «esta mascota está contenta» (para dibujarle la sonrisa). */
public final class Red {
    public static final Net NET = new Net(AnimalesVivos.MODID, "main", 1);

    private Red() {
    }

    /** Servidor → cliente: la mascota con este número de entidad sonríe durante {@code ticks}. */
    public record Sonrisa(int id, int ticks) {
        void escribir(FriendlyByteBuf b) {
            b.writeVarInt(id);
            b.writeVarInt(ticks);
        }

        static Sonrisa leer(FriendlyByteBuf b) {
            return new Sonrisa(b.readVarInt(), b.readVarInt());
        }
    }

    static void registrar() {
        NET.register(Sonrisa.class, Sonrisa::escribir, Sonrisa::leer, (m, quien) -> {
            if (quien == null) {
                com.animalesvivos.client.Sonrisas.poner(m.id(), m.ticks());
            }
        });
        NET.done();
    }
}
