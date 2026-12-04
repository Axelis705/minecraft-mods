package com.celular.net;

import net.minecraft.network.FriendlyByteBuf;

import java.util.UUID;

/**
 * "Lo que escucho en mi PC" (Spotify u otro reproductor de la computadora): el celular le dice al servidor qué canción suena y el
 * servidor se lo pasa a los demás, que ven la canción y su letra flotando y pueden ponerla en su propio Spotify. El audio no viaja.
 */
public final class PcNet {
    private PcNet() {
    }

    /** Del cliente al servidor: lo que suena ahora en mi PC ({@code on} = false: dejé de compartir). */
    public static final class Now {
        public final boolean on, playing;
        public final String title, artist, app;
        public final int durMs, posMs;

        public Now(boolean on, String title, String artist, String app, int durMs, int posMs, boolean playing) {
            this.on = on;
            this.title = cut(title, 120);
            this.artist = cut(artist, 120);
            this.app = cut(app, 40);
            this.durMs = durMs;
            this.posMs = posMs;
            this.playing = playing;
        }

        public void write(FriendlyByteBuf b) {
            b.writeBoolean(on);
            b.writeUtf(title, 120);
            b.writeUtf(artist, 120);
            b.writeUtf(app, 40);
            b.writeVarInt(Math.max(0, durMs));
            b.writeVarInt(Math.max(0, posMs));
            b.writeBoolean(playing);
        }

        public static Now read(FriendlyByteBuf b) {
            return new Now(b.readBoolean(), b.readUtf(120), b.readUtf(120), b.readUtf(40), b.readVarInt(), b.readVarInt(), b.readBoolean());
        }
    }

    /** Del servidor a los clientes: lo que escucha un jugador en su PC. */
    public static final class State {
        public final UUID owner;
        public final String name;
        public final Now now;

        public State(UUID owner, String name, Now now) {
            this.owner = owner;
            this.name = cut(name, 40);
            this.now = now;
        }

        public void write(FriendlyByteBuf b) {
            b.writeUUID(owner);
            b.writeUtf(name, 40);
            now.write(b);
        }

        public static State read(FriendlyByteBuf b) {
            return new State(b.readUUID(), b.readUtf(40), Now.read(b));
        }
    }

    static String cut(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() > max ? s.substring(0, max) : s;
    }
}
