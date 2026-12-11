package com.divinepacts.pacto;

import net.minecraft.server.level.ServerPlayer;

/**
 * Un dios con el que se puede hacer un pacto. Todos tienen el mismo "presupuesto": un don (siempre activo), un poder (con tecla y
 * espera), una carga (su desventaja) y una marca en el cuerpo que crece con el favor (tres niveles).
 * Textos: {@code divine_pacts.dios.<id>} (nombre), {@code .titulo}, {@code .don}, {@code .poder}, {@code .poder.desc},
 * {@code .carga}, {@code .agrada}, {@code .ofende}, {@code .marca}.
 */
public final class Dios {
    /** Lo que hace cada segundo: don, carga y favor. {@code nivel} va de 1 a 3. */
    public interface Cada {
        void segundo(ServerPlayer p, int nivel, Estado e);
    }

    /** Su poder. Devuelve false si no se pudo usar (no gasta la espera). */
    public interface Poder {
        boolean usar(ServerPlayer p, int nivel);
    }

    public final String id;
    /** Color del dios (RGB): barra de favor, letrero, partículas. */
    public final int color;
    /** Objeto de Minecraft que sirve de emblema en la interfaz. */
    public final String emblema;
    /** Segundos de espera del poder. */
    public final int espera;
    /** Texto del medidor propio del dios (humedad de Poseidón...) o "" si no tiene. */
    public final String medidor;
    final Cada cada;
    final Poder poder;
    /** Vida máxima con este pacto (20 = los 10 corazones de siempre). Para dioses frágiles (Hermes) o resistentes. */
    public int vida = 20;

    Dios vida(int puntos) {
        this.vida = puntos;
        return this;
    }

    Dios(String id, int color, String emblema, int espera, String medidor, Cada cada, Poder poder) {
        this.id = id;
        this.color = color;
        this.emblema = emblema;
        this.espera = espera;
        this.medidor = medidor;
        this.cada = cada;
        this.poder = poder;
    }

    public String clave() {
        return "divine_pacts.dios." + id;
    }
}
