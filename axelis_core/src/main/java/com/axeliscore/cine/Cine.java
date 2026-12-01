package com.axeliscore.cine;

import com.axeliscore.AxelisCore;
import com.axeliscore.data.PlayerStore;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Cámara de cine (servidor): mueve la vista de un jugador sin mover al jugador (se ve a sí mismo). Tres tomas listas:
 * <ul>
 *     <li>{@link #orbitar}: da vueltas alrededor de alguien mirándolo (presentaciones, shows, trucos).</li>
 *     <li>{@link #fija}: quieta en un punto mirando a otro.</li>
 *     <li>{@link #viaje}: de un punto a otro mirando a un lugar.</li>
 * </ul>
 * Al terminar vuelve sola a los ojos del jugador; {@link #soltar} la regresa antes. En el cliente: {@code CamaraCine} (también se puede
 * usar directo sin servidor).
 */
public final class Cine {
    public static final String KEY = AxelisCore.MODID + ":cine";

    private Cine() {
    }

    /** Vueltas alrededor de una entidad: radio y altura (sobre sus pies) en bloques, grados por segundo, desde qué ángulo, cuánto dura. */
    public static void orbitar(ServerPlayer quien, Entity centro, float radio, float altura, float gradosPorSeg, float desde, float segundos) {
        CompoundTag t = new CompoundTag();
        t.putString("tipo", "orbitar");
        t.putInt("e", centro.getId());
        t.putFloat("r", radio);
        t.putFloat("h", altura);
        t.putFloat("v", gradosPorSeg);
        t.putFloat("a", desde);
        t.putFloat("s", segundos);
        PlayerStore.Sync.toPlayer(quien, KEY, t);
    }

    public static void fija(ServerPlayer quien, Vec3 donde, Vec3 mira, float segundos) {
        viaje(quien, donde, donde, mira, segundos);
    }

    public static void viaje(ServerPlayer quien, Vec3 desde, Vec3 hasta, Vec3 mira, float segundos) {
        CompoundTag t = new CompoundTag();
        t.putString("tipo", "viaje");
        poner(t, "a", desde);
        poner(t, "b", hasta);
        poner(t, "m", mira);
        t.putFloat("s", segundos);
        PlayerStore.Sync.toPlayer(quien, KEY, t);
    }

    public static void soltar(ServerPlayer quien) {
        CompoundTag t = new CompoundTag();
        t.putString("tipo", "soltar");
        PlayerStore.Sync.toPlayer(quien, KEY, t);
    }

    private static void poner(CompoundTag t, String k, Vec3 v) {
        t.putDouble(k + "x", v.x);
        t.putDouble(k + "y", v.y);
        t.putDouble(k + "z", v.z);
    }
}
