package com.cajitamusical.client;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Un bloque que cambia: cuándo, cómo se ve mientras cambia y qué queda. */
final class Pieza {
    /** Cómo cambia. */
    static final int BRINCO = 0, BROTE = 1, HOJA = 2, AGUA = 3, CAMINO = 4, TRONCO = 5, QUITA = 6, VUELA = 7;
    /** Con qué reloj: segundos desde que se abrió; desde que el camino llegó ahí; o desde cada recuerdo. */
    static final int R_OLA = 0, R_AVANCE = 1, R_RECUERDO = 2;

    final BlockPos pos;
    final BlockState antes, despues;
    final int tipo, reloj;
    /** Segundo en que empieza (R_AVANCE: bloque del camino en que empieza, más {@code espera} segundos). */
    final float t0, espera, dura;
    final float azar;
    /** De dónde viene volando (VUELA). */
    net.minecraft.world.phys.Vec3 desde;
    /** Cuándo empezó (R_AVANCE). */
    float empezo = Float.NaN;
    /** 0 nada, 1 el bloque ya se puso en el cliente, 2 ya no hay que dibujarla. */
    int estado;
    float puestoEn;

    Pieza(BlockPos pos, BlockState antes, BlockState despues, int tipo, int reloj, float t0, float espera, float dura, float azar) {
        this.pos = pos;
        this.antes = antes;
        this.despues = despues;
        this.tipo = tipo;
        this.reloj = reloj;
        this.t0 = t0;
        this.espera = espera;
        this.dura = dura;
        this.azar = azar;
    }
}
