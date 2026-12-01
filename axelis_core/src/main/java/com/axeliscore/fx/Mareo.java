package com.axeliscore.fx;

import com.axeliscore.AxelisCore;
import com.axeliscore.data.PlayerStore;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

/**
 * Mareo (servidor): la pantalla de un jugador se mece de lado a lado, la vista se le va sola, camina chueco, a veces los controles se le
 * invierten y, con mucho, ve doble. Va de 0 (nada) a 1 (lo más fuerte) y cambia suave. Solo lo ve ese jugador.
 * <pre>
 * Mareo.poner(jugador, 0.6F);     // mareado
 * Mareo.hipo(jugador);            // un brinco de la cámara
 * Mareo.desmayo(jugador, 120);    // se va a negro 6 segundos (cayendo de lado)
 * Mareo.poner(jugador, 0);        // se le pasa
 * </pre>
 * Cada jugador lo puede apagar en {@code config/axelis_core.json} ({@code mareo_pantalla}: sin el efecto de ver doble;
 * {@code mareo_controles}: sin controles al revés).
 */
public final class Mareo {
    public static final String KEY = AxelisCore.MODID + ":mareo";

    private Mareo() {
    }

    /** Qué tan mareado está (0 a 1). */
    public static void poner(ServerPlayer p, float nivel) {
        CompoundTag t = new CompoundTag();
        t.putString("tipo", "nivel");
        t.putFloat("n", Math.max(0, Math.min(1, nivel)));
        PlayerStore.Sync.toPlayer(p, KEY, t);
    }

    /** Un hipo: la cámara da un brinquito. */
    public static void hipo(ServerPlayer p) {
        CompoundTag t = new CompoundTag();
        t.putString("tipo", "hipo");
        PlayerStore.Sync.toPlayer(p, KEY, t);
    }

    /** Se desmaya: la vista cae de lado y se va a negro por esos ticks (no se puede mover mientras). */
    public static void desmayo(ServerPlayer p, int ticks) {
        CompoundTag t = new CompoundTag();
        t.putString("tipo", "desmayo");
        t.putInt("t", Math.max(20, ticks));
        PlayerStore.Sync.toPlayer(p, KEY, t);
    }
}
