package com.celular.radio;

import com.celular.net.PcNet;
import com.celular.plat.Net;
import com.celular.plat.Plat;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Servidor: quién comparte lo que escucha en su PC. Solo pasa el nombre de la canción y en qué segundo va (no hay audio). Se manda a
 * todos los del servidor; cada celular decide si está cerca para mostrar la letra.
 */
public final class PcShare {
    private PcShare() {
    }

    private static final Map<UUID, PcNet.State> ALL = new HashMap<>();
    /** Para que un celular no mande demasiados (máximo unos 4 por segundo). */
    private static final Map<UUID, long[]> RATE = new HashMap<>();

    public static synchronized void now(ServerPlayer p, PcNet.Now m) {
        if (p == null) {
            return;
        }
        long t = System.currentTimeMillis();
        long[] r = RATE.computeIfAbsent(p.getUUID(), k -> new long[]{t, 0});
        if (t - r[0] > 1000) {
            r[0] = t;
            r[1] = 0;
        }
        if (++r[1] > 4) {
            return;
        }
        PcNet.State st = new PcNet.State(p.getUUID(), p.getScoreboardName(), m);
        if (m.on) {
            ALL.put(p.getUUID(), st);
        } else if (ALL.remove(p.getUUID()) == null) {
            return;                       // ya estaba apagado
        }
        send(Plat.server(p), st, p.getUUID());
    }

    private static void send(MinecraftServer s, PcNet.State st, UUID except) {
        if (s == null) {
            return;
        }
        for (ServerPlayer q : s.getPlayerList().getPlayers()) {
            if (!q.getUUID().equals(except)) {
                Net.toPlayer(q, st);
            }
        }
    }

    /** Al entrar: lo que están escuchando los demás. */
    public static synchronized void login(ServerPlayer p) {
        for (PcNet.State st : ALL.values()) {
            if (!st.owner.equals(p.getUUID())) {
                Net.toPlayer(p, st);
            }
        }
    }

    public static synchronized void logout(ServerPlayer p) {
        RATE.remove(p.getUUID());
        PcNet.State st = ALL.remove(p.getUUID());
        if (st != null) {
            send(Plat.server(p), new PcNet.State(st.owner, st.name, new PcNet.Now(false, "", "", "", 0, 0, false)), p.getUUID());
        }
    }

    public static synchronized void clear() {
        ALL.clear();
        RATE.clear();
    }
}
