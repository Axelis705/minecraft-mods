package com.celular.net;

import net.minecraft.network.FriendlyByteBuf;

import java.nio.charset.StandardCharsets;

/** Mensajes de red de la Mobdex. */
public final class MobdexNet {
    private MobdexNet() {
    }

    /** Del cliente al servidor: pedir mi Mobdex, registrar una foto (tipo de criatura y su número de entidad) o abrir un regalo. */
    public static final class Pide {
        public static final int STATE = 0, CAPTURE = 1, GIFT = 2;
        public final int what;
        public final String text;
        public final long n;

        public Pide(int what, String text, long n) {
            this.what = what;
            this.text = text == null ? "" : text;
            this.n = n;
        }

        public void write(FriendlyByteBuf b) {
            b.writeVarInt(what);
            b.writeUtf(text, 200);
            b.writeLong(n);
        }

        public static Pide read(FriendlyByteBuf b) {
            return new Pide(b.readVarInt(), b.readUtf(200), b.readLong());
        }
    }

    /** Del servidor al cliente: mi Mobdex (qué criaturas tengo y cuándo, y qué regalos ya abrí). */
    public static final class Datos {
        public static final int MAX = 300_000;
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
