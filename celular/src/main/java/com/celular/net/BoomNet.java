package com.celular.net;

import net.minecraft.network.FriendlyByteBuf;

import java.nio.charset.StandardCharsets;

/** Mensajes de red de Boom! (el juego de cartas con mobs). */
public final class BoomNet {
    private BoomNet() {
    }

    /** Del cliente al servidor: qué hace, un número (mesa, carta o cuántos bots) y el color elegido para un comodín. */
    public static final class Pide {
        public static final int LIST = 0, CREATE = 1, JOIN = 2, LEAVE = 3, ADD_BOT = 4, KICK_BOT = 5, START = 6, PLAY = 7, DRAW = 8, PASS = 9,
                BOOM = 10, STATE = 11;
        public final int what;
        public final long n;
        public final int color;

        public Pide(int what, long n, int color) {
            this.what = what;
            this.n = n;
            this.color = color;
        }

        public Pide(int what) {
            this(what, 0, -1);
        }

        public void write(FriendlyByteBuf b) {
            b.writeVarInt(what);
            b.writeLong(n);
            b.writeVarInt(color + 1);
        }

        public static Pide read(FriendlyByteBuf b) {
            return new Pide(b.readVarInt(), b.readLong(), b.readVarInt() - 1);
        }
    }

    /** Del servidor al cliente: la mesa como la ve este jugador, o la lista de mesas ("list": true), o "{}" si no está en ninguna. */
    public static final class Datos {
        public static final int MAX = 60_000;
        public final String json;

        public Datos(String json) {
            this.json = json == null ? "{}" : json;
        }

        public void write(FriendlyByteBuf b) {
            byte[] d = json.getBytes(StandardCharsets.UTF_8);
            b.writeByteArray(d.length > MAX ? "{}".getBytes(StandardCharsets.UTF_8) : d);
        }

        public static Datos read(FriendlyByteBuf b) {
            return new Datos(new String(b.readByteArray(MAX), StandardCharsets.UTF_8));
        }
    }
}
