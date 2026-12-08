package com.harvestcrops.defensa;

import com.axeliscore.combat.ProyectilTipo;
import com.harvestcrops.HarvestCrops;
import com.harvestcrops.arma.ArmasGranja;

/**
 * Las defensas que se compran en la campana y se ponen dentro de la granja. Solo trabajan durante una oleada y solo contra la plaga.
 * <ul>
 *     <li>Espantapájaros: no dispara; los cuervos no se atreven a bajar a 4 bloques de él y los que comen cerca salen volando.</li>
 *     <li>Torreta de resortera: piedras, lenta pero barata.</li>
 *     <li>Torreta de ballesta: virotes que pegan fuerte y llegan lejos.</li>
 *     <li>Torreta de ametralladora: ráfagas rapidísimas.</li>
 *     <li>Mortero de papas: papas en arco que revientan en área.</li>
 * </ul>
 */
public enum Defensa {
    ESPANTAPAJAROS("espantapajaros", 90, 4.5F, 0, 0, null, ""),
    RESORTERA("torreta_resortera", 160, 12, 26, 4, "piedra", "arma.tirachinas"),
    BALLESTA("torreta_ballesta", 420, 18, 22, 9, "virote", "arma.ballesta"),
    AMETRALLADORA("torreta_ametralladora", 1100, 16, 4, 2.2F, "bala", "arma.subfusil"),
    MORTERO("mortero_papas", 1700, 22, 46, 9, "papa", "arma.lanzapapas");

    /** El nombre del bloque (y del modelo). */
    public final String id;
    public final int precio, cadencia;
    public final float alcance, dano;
    private final String proyectil;
    public final String sonido;

    Defensa(String id, int precio, float alcance, int cadencia, float dano, String proyectil, String sonido) {
        this.id = id;
        this.precio = precio;
        this.alcance = alcance;
        this.cadencia = cadencia;
        this.dano = dano;
        this.proyectil = proyectil;
        this.sonido = sonido;
    }

    public boolean dispara() {
        return proyectil != null;
    }

    /** La bala de la torreta de ametralladora: una chispa amarilla rápida y recta. */
    public static final ProyectilTipo BALA = ProyectilTipo.registrar(new ProyectilTipo(HarvestCrops.MODID, "bala").modelo(ArmasGranja.geo("bala"), ArmasGranja.tex("bala"), 1.0F)
            .gravedad(0F).arrastre(1F).vida(24).dano(2).empuje(0.1F).impacto("minecraft:entity.arrow.hit", "crit"));

    public ProyectilTipo tipoProyectil() {
        return switch (this) {
            case RESORTERA -> ArmasGranja.PIEDRA;
            case BALLESTA -> ArmasGranja.VIROTE;
            case AMETRALLADORA -> BALA;
            case MORTERO -> ArmasGranja.PAPA;
            default -> null;
        };
    }

    /** Rapidez del proyectil (bloques por tick). */
    public float rapidez() {
        return switch (this) {
            case RESORTERA -> 1.6F;
            case BALLESTA -> 2.8F;
            case AMETRALLADORA -> 3.2F;
            case MORTERO -> 1.0F;
            default -> 1F;
        };
    }

    public static Defensa porId(String id) {
        for (Defensa d : values()) {
            if (d.id.equals(id)) {
                return d;
            }
        }
        return null;
    }

    /** Cuántas defensas caben en una granja. */
    public static final int MAX_POR_GRANJA = 8;
}
