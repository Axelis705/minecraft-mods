package com.axeliscore.combat;

import net.minecraft.network.chat.Component;

/**
 * Cómo despierta un jefe que empieza dormido (ver {@link Jefe#despertar()}): mientras duerme es una estatua (no camina, no ataca, no
 * recibe daño y no tiene barra); cuando un jugador se acerca o le pega, hace su animación de despertar, sale su nombre en pantalla y
 * aparece la barra llenándose.
 *
 * <pre>{@code
 * private static final Despertar DESPERTAR = new Despertar("sleep", "awaken", 64).distancia(9)
 *         .titulo(Component.translatable("entity.mimod.mijefe"), Component.translatable("mimod.mijefe.lema"), 0x8FE3FF);
 *
 * protected Despertar despertar() { return DESPERTAR; }
 * }</pre>
 */
public final class Despertar {
    /** La animación que repite dormido y la de despertar (nombres de clip). */
    public final String clipDormido, clip;
    /** Lo que dura la animación de despertar, en ticks (mientras tanto no ataca ni recibe daño). */
    public final int ticks;
    public float distancia = 8F;
    public Component titulo, subtitulo;
    public int color = 0xFFFFFF;
    public String sonido = "";

    public Despertar(String clipDormido, String clip, int ticks) {
        this.clipDormido = clipDormido;
        this.clip = clip;
        this.ticks = Math.max(1, ticks);
    }

    /** A cuántos bloques tiene que acercarse un jugador para que despierte (8 si no se dice). */
    public Despertar distancia(float bloques) {
        this.distancia = bloques;
        return this;
    }

    /** El letrero que sale al despertar (nombre grande, lema chico y color). Sin esto no sale letrero. */
    public Despertar titulo(Component titulo, Component subtitulo, int rgb) {
        this.titulo = titulo;
        this.subtitulo = subtitulo;
        this.color = rgb;
        return this;
    }

    /** Un sonido extra al despertar (los de la animación ya suenan solos). */
    public Despertar sonido(String id) {
        this.sonido = id == null ? "" : id;
        return this;
    }
}
