package com.diadeplaya;

import com.diadeplaya.plat.Net;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

/** Los mensajes del cliente al servidor: los trazos del palo, las paladas de arena y lo que se dibujó en la libreta. */
public final class Red {
    public static final Net NET = new Net(DiaDePlaya.MODID, "main", 2);

    private Red() {
    }

    /** Un tramo de raya en la arena, en pixeles del mundo (x y z por 16), sobre la arena de la altura y. */
    public record Trazo(int y, int ax, int az, int bx, int bz) {
        void escribir(FriendlyByteBuf b) {
            b.writeVarInt(y);
            b.writeInt(ax);
            b.writeInt(az);
            b.writeInt(bx);
            b.writeInt(bz);
        }

        static Trazo leer(FriendlyByteBuf b) {
            return new Trazo(b.readVarInt(), b.readInt(), b.readInt(), b.readInt(), b.readInt());
        }
    }

    /** Una palada buena (para que todos vean la arena que salta) o, con {@code lleno}, la cubeta ya está llena. */
    public record Palada(BlockPos pos, boolean lleno) {
        void escribir(FriendlyByteBuf b) {
            b.writeBlockPos(pos);
            b.writeBoolean(lleno);
        }

        static Palada leer(FriendlyByteBuf b) {
            return new Palada(b.readBlockPos(), b.readBoolean());
        }
    }

    /** Se terminó un dibujo de la libreta: hacer esa figura sobre esa cara del bloque, mirando hacia {@code frente}. */
    public record Crear(BlockPos pos, int cara, int frente, int boceto) {
        void escribir(FriendlyByteBuf b) {
            b.writeBlockPos(pos);
            b.writeByte(cara);
            b.writeByte(frente);
            b.writeByte(boceto);
        }

        static Crear leer(FriendlyByteBuf b) {
            return new Crear(b.readBlockPos(), b.readByte(), b.readByte(), b.readByte());
        }
    }

    static void registrar() {
        NET.register(Trazo.class, Trazo::escribir, Trazo::leer, (m, quien) -> {
            if (quien != null) {
                Dibujo.tramo(quien, m.y(), m.ax(), m.az(), m.bx(), m.bz());
            }
        });
        NET.register(Palada.class, Palada::escribir, Palada::leer, (m, quien) -> {
            if (quien != null) {
                Playa.palada(quien, m.pos(), m.lleno());
            }
        });
        NET.register(Crear.class, Crear::escribir, Crear::leer, (m, quien) -> {
            if (quien != null) {
                Playa.crear(quien, m.pos(), m.cara(), m.frente(), m.boceto());
            }
        });
        NET.done();
    }
}
