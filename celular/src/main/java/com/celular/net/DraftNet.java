package com.celular.net;

import net.minecraft.network.FriendlyByteBuf;

import java.nio.charset.StandardCharsets;

/** Mensajes de red de Draft! (la subasta para armar tu equipo). */
public final class DraftNet {
    private DraftNet() {
    }

    /** Del cliente al servidor: qué hace, un número (sala, cuánto da, cuántos bots, modo o qué carta pone) y un texto (la temática). */
    public static final class Pide {
        public static final int LIST = 0, CREATE = 1, JOIN = 2, LEAVE = 3, ADD_BOT = 4, KICK_BOT = 5, START = 6, THEME = 7, BID = 8, PASS = 9, STATE = 10,
                MODE = 11, CARD = 12;
        public final int what;
        public final long n;
        public final String s;

        public Pide(int what, long n, String s) {
            this.what = what;
            this.n = n;
            this.s = s == null ? "" : s;
        }

        public void write(FriendlyByteBuf b) {
            b.writeVarInt(what);
            b.writeLong(n);
            b.writeUtf(s.length() > 64 ? s.substring(0, 64) : s, 64);
        }

        public static Pide read(FriendlyByteBuf b) {
            return new Pide(b.readVarInt(), b.readLong(), b.readUtf(64));
        }
    }

    /** Del servidor al cliente: la sala como la ve este jugador, la lista de salas y temáticas ("list": true), o "{}" si no está en ninguna. */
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
