package com.harvestcrops.enemigo;

import com.harvestcrops.granja.Granja;

import java.util.UUID;

/**
 * Lo que tiene cualquier enemigo de la granja (los de siempre, {@link Plaga}, y los jefes, que son {@link com.axeliscore.combat.Jefe}):
 * de qué granja es, cuánta vida trae según los jugadores de la zona y cómo se va cuando se acaba la oleada. Las armas del mod solo
 * dañan a los que implementan esto.
 */
public interface Enemigo {
    /** La granja a la que vino (null si no es de ninguna). */
    UUID granja();

    /** (Servidor) Se une a una granja con este multiplicador de vida. */
    void unirse(Granja g, float multVida);

    /** (Servidor) Cambia la vida máxima (conserva la parte de vida que le queda). */
    void escalar(float k);

    /** (Servidor) Se va (se acabó la oleada o se rompió la campana). */
    void irse();
}
