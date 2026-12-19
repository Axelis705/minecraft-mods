package com.celular.net;

import net.minecraft.network.FriendlyByteBuf;

import java.nio.charset.StandardCharsets;

/** Mensajes de red de Shopcraft (la app de tiendas). Los datos van en JSON para no tener un mensaje por cada cosa. */
public final class TiendaNet {
    private TiendaNet() {
    }

    /** Texto largo como bytes UTF-8 (writeUtf se queda corto para la lista de todas las tiendas). */
    private static void big(FriendlyByteBuf b, String s, int max) {
        byte[] d = s.getBytes(StandardCharsets.UTF_8);
        if (d.length > max) {
            d = "{}".getBytes(StandardCharsets.UTF_8);
        }
        b.writeByteArray(d);
    }

    private static String big(FriendlyByteBuf b, int max) {
        return new String(b.readByteArray(max), StandardCharsets.UTF_8);
    }

    /** Del cliente al servidor: qué quiere ({@code what}), un texto (JSON o el dueño de una tienda) y un número. */
    public static final class Pide {
        public static final int LIST = 0, OPEN = 1, MINE = 2, SAVE = 3, HERE = 4, DELETE = 5, REVIEW = 6, DEL_PHOTO = 7, UNREVIEW = 8;
        public static final int MAX = 24_000;
        public final int what;
        public final String text;
        public final long n;

        public Pide(int what, String text, long n) {
            this.what = what;
            this.text = text == null ? "" : text;
            this.n = n;
        }

        public Pide(int what) {
            this(what, "", 0);
        }

        public void write(FriendlyByteBuf b) {
            b.writeVarInt(what);
            big(b, text, MAX);
            b.writeLong(n);
        }

        public static Pide read(FriendlyByteBuf b) {
            return new Pide(b.readVarInt(), big(b, MAX), b.readLong());
        }
    }

    /** Del servidor al cliente: la lista de tiendas, una tienda, la mía, o que ya no existe. */
    public static final class Datos {
        public static final int LIST = 0, SHOP = 1, MINE = 2, GONE = 3;
        public static final int MAX = 900_000;
        public final int what;
        public final String json;

        public Datos(int what, String json) {
            this.what = what;
            this.json = json == null ? "{}" : json;
        }

        public void write(FriendlyByteBuf b) {
            b.writeVarInt(what);
            big(b, json, MAX);
        }

        public static Datos read(FriendlyByteBuf b) {
            return new Datos(b.readVarInt(), big(b, MAX));
        }
    }

    /** Un pedazo de una foto de la tienda: logo (0), portada (1) o una más para la galería (2). */
    public static final class Subir {
        public final int session, index, total, slot;
        public final byte[] data;

        public Subir(int session, int index, int total, int slot, byte[] data) {
            this.session = session;
            this.index = index;
            this.total = total;
            this.slot = slot;
            this.data = data;
        }

        public void write(FriendlyByteBuf b) {
            b.writeVarInt(session);
            b.writeVarInt(index);
            b.writeVarInt(total);
            b.writeVarInt(slot);
            b.writeByteArray(data);
        }

        public static Subir read(FriendlyByteBuf b) {
            return new Subir(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readByteArray(CelularNet.CHUNK + 64));
        }
    }
}
