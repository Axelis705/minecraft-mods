package com.celular.net;

import net.minecraft.network.FriendlyByteBuf;

import java.nio.charset.StandardCharsets;

/** Mensajes de red de Xcraft (los posts cortos del mundo y las noticias). */
public final class XcraftNet {
    private XcraftNet() {
    }

    /**
     * Del cliente al servidor. FEED: el muro ({@code n} = 0 para ti, 1 siguiendo, 2 noticias; {@code text} = un #tema para filtrar).
     * PROFILE: el perfil de un jugador ({@code text} = su UUID, o "news"). THREAD: un post con sus respuestas. POST: publicar
     * ({@code n} = el post al que responde, o 0). LIKE / REPOST / DELETE: sobre el post {@code n}. FOLLOW: seguir o dejar de seguir.
     */
    public static final class Pide {
        public static final int FEED = 0, PROFILE = 1, THREAD = 2, POST = 3, LIKE = 4, REPOST = 5, DELETE = 6, FOLLOW = 7;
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
            b.writeUtf(text, 600);
            b.writeLong(n);
        }

        public static Pide read(FriendlyByteBuf b) {
            return new Pide(b.readVarInt(), b.readUtf(600), b.readLong());
        }
    }

    /** Del servidor al cliente: lo que se pidió (un muro, un perfil o un hilo) en JSON. */
    public static final class Datos {
        public static final int MAX = 600_000;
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
