package com.harvestcrops.economia;

import com.axeliscore.arma.ArmaDef;
import com.axeliscore.arma.Armas;
import com.axeliscore.plat.Nbt;
import com.harvestcrops.HarvestCrops;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

/**
 * Las mejoras de cada jugador. Solo cuentan dentro del minijuego: más daño contra los enemigos de la granja (no contra zombis ni
 * creepers), cargador más grande y recarga más rápida para cada arma. Nada de velocidad ni de daño en general.
 */
public final class Mejoras {
    /** Mejoras de cada arma (niveles 0..5): daño, cargador y recarga. */
    public static final String[] DE_ARMA = {"dano", "cargador", "recarga"};
    public static final int MAX = 5;

    private Mejoras() {
    }

    /** (Al arrancar) Las armas leen las mejoras de quien las usa. */
    public static void init() {
        Armas.mejora((p, d, que, v) -> {
            if (!d.id.getNamespace().equals(HarvestCrops.MODID)) {
                return v;
            }
            switch (que) {
                case Armas.DANO -> {
                    return v * (1 + 0.15F * nivel(p, d, "dano"));
                }
                case Armas.CARGADOR -> {
                    int n = nivel(p, d, "cargador");
                    return d.cargador <= 2 ? v + (n >= 3 ? 1 : 0) : v * (1 + 0.2F * n);
                }
                case Armas.RECARGA -> {
                    return v * (1 - 0.1F * nivel(p, d, "recarga"));
                }
                default -> {
                    return v;
                }
            }
        });
    }

    public static int nivel(ServerPlayer p, ArmaDef d, String que) {
        return Nbt.i(Nbt.c(Nbt.c(Dinero.datos(p), "mejoras"), d.id.getPath()), que);
    }

    /** Cuánto cuesta el siguiente nivel de una mejora de un arma. */
    public static int precio(int indiceArma, int nivelActual) {
        return Math.round((40 + indiceArma * 35) * (float) Math.pow(1.55, nivelActual));
    }

    public static void subir(ServerPlayer p, ArmaDef d, String que) {
        CompoundTag all = Dinero.datos(p);
        CompoundTag m = Nbt.c(all, "mejoras");
        CompoundTag a = Nbt.c(m, d.id.getPath());
        a.putInt(que, Nbt.i(a, que) + 1);
        m.put(d.id.getPath(), a);
        all.put("mejoras", m);
    }

    /** Multiplicador de daño contra los enemigos de la granja (de cualquier arma o golpe del jugador). */
    public static float danoContraPlagas(ServerPlayer p) {
        return 1 + 0.08F * Nbt.i(Dinero.datos(p), "fuerza_granja");
    }
}
