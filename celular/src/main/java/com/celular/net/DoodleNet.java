package com.celular.net;

import net.minecraft.network.FriendlyByteBuf;

import java.nio.charset.StandardCharsets;

/** Mensajes de red de Doodle! (adivina el dibujo). */
public final class DoodleNet {
    private DoodleNet() {
    }

    /** Del cliente al servidor: qué hace, un número (sala, opción, palabra adivinada) y un texto (lo que escribió). */
    public static final class Pide {
        public static final int LIST = 0, CREATE = 1, JOIN = 2, LEAVE = 3, START = 4, CHOOSE = 5, GUESS = 6, STATE = 7, SKIP = 8;
        public final int what;
        public final long n;
        public final String s;

        public Pide(int what, long n, String s) {
            this.what = what;
            this.n = n;
            this.s = s;
        }

        public void write(FriendlyByteBuf b) {
            b.writeVarInt(what);
            b.writeLong(n);
            b.writeUtf(s.length() > 60 ? s.substring(0, 60) : s, 60);
        }

        public static Pide read(FriendlyByteBuf b) {
            return new Pide(b.readVarInt(), b.readLong(), b.readUtf(60));
        }
    }

    /** Del servidor al cliente: la sala como la ve este jugador, la lista de salas ("list": true) o "{}". */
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

    /** Trazos del dibujo (los dos sentidos): ver {@link com.celular.dibujo.Trazo}. {@code nuevo}: antes hay que borrar el lienzo. */
    public static final class Trazos {
        public static final int MAX = 24_000;
        public final boolean nuevo;
        public final byte[] data;

        public Trazos(boolean nuevo, byte[] data) {
            this.nuevo = nuevo;
            this.data = data;
        }

        public void write(FriendlyByteBuf b) {
            b.writeBoolean(nuevo);
            b.writeByteArray(data);
        }

        public static Trazos read(FriendlyByteBuf b) {
            return new Trazos(b.readBoolean(), b.readByteArray(MAX));
        }
    }
}
