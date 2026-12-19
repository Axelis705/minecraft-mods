package com.celular.net;

import net.minecraft.network.FriendlyByteBuf;

import java.nio.charset.StandardCharsets;

/** Mensajes de red de Petcraft (la mascota de bolsillo). El equipo viaja en JSON. */
public final class MascotaNet {
    private MascotaNet() {
    }

    /** Del cliente al servidor: qué quiere hacer, un texto (nombre, código, comida...) y un número. */
    public static final class Pide {
        public static final int STATE = 0, CREATE = 1, JOIN = 2, LEAVE = 3, FEED = 4, PLAY = 5, PET = 6, SLEEP = 7, BUY = 8, EQUIP = 9, RENAME = 10;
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
            b.writeUtf(text, 400);
            b.writeLong(n);
        }

        public static Pide read(FriendlyByteBuf b) {
            return new Pide(b.readVarInt(), b.readUtf(400), b.readLong());
        }
    }

    /** Del servidor al cliente: mi equipo con su mascota ("{}" = no tengo). */
    public static final class Datos {
        public static final int MAX = 200_000;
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
