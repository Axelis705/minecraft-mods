package com.casino.arcade;

import java.util.Collections;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Una máquina que se juega "en persona" (como la canasta o el topo): tu personaje camina hasta ella, la vista queda en primera persona y
 * sus brazos van a donde la máquina dice. Medidas en coordenadas de la máquina (x a la derecha del jugador, z hacia el jugador).
 */
public interface Seat {
    /** Las máquinas de este tipo cargadas en el cliente (se agregan solas en su tick de cliente). */
    Set<Seat> CLIENT = Collections.newSetFromMap(new WeakHashMap<>());

    ArcadeBE machine();

    /** ¿La está jugando este jugador ahora? */
    boolean seatedBy(UUID id);

    /** Dónde se para el jugador (z). */
    float standZ();

    /** Dónde va la mano derecha o izquierda. */
    float[] hand(boolean right, float pt);

    /** Hacia dónde mira la cámara. */
    float[] look(float pt);

    /** Cuánto se adelanta la cámara de tus ojos (para no ver tu propio torso). */
    default float camAhead() {
        return 0.10F;
    }
}
