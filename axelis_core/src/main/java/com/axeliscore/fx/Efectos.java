package com.axeliscore.fx;

import com.axeliscore.net.CoreNet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * (Servidor) Efectos de partículas armados por capas (anillos, esferas, espirales, conos, chispas...), definidos en
 * {@code assets/<mod>/efectos/<nombre>.json} (o en la carpeta del estudio como {@code nombre.efecto.json}, que se recarga sola). El
 * servidor manda un solo mensaje y cada cliente arma las partículas.
 * <pre>
 *     Efectos.lanzar(level, "axelis_core:explosion_magica", pos);
 *     Efectos.enEntidad(jefe, "axelis_core:chispas", "right_hand");   // sale del hueso (si es del Core) o del centro
 * </pre>
 * Muestras del Core: chispas, explosion_magica, curacion, aparecer, fuego_circulo, hojas, nevada, subir_nivel, golpe, portal (desde 1.8
 * con partículas que brillan y luz de verdad: ver {@link #luz}).
 * En Blockbench: un cuadro de partícula con el efecto "axelis_core:chispas" y el localizador (hueso) sale ahí al animar.
 */
public final class Efectos {
    private Efectos() {
    }

    /** Luz de verdad que da cada efecto al lanzarse: id → {fuerza, ticks} (ver {@link #luz}). */
    private static final java.util.Map<String, int[]> LUCES = new java.util.concurrent.ConcurrentHashMap<>(java.util.Map.of(
            "axelis_core:explosion_magica", new int[] {15, 8}, "axelis_core:fuego_circulo", new int[] {13, 44},
            "axelis_core:aparecer", new int[] {12, 14}, "axelis_core:subir_nivel", new int[] {13, 22}, "axelis_core:portal", new int[] {11, 40},
            "axelis_core:chispas", new int[] {9, 4}, "axelis_core:golpe", new int[] {8, 3}, "axelis_core:curacion", new int[] {10, 18}));

    /**
     * Este efecto alumbra de verdad el lugar al lanzarse (con las {@link com.axeliscore.luz.Luces luces dinámicas}): fuerza 1-15 y cuántos
     * ticks. Los del Core ya traen la suya (la explosión mágica, el círculo de fuego...).
     */
    public static void luz(String id, int fuerza, int ticks) {
        if (fuerza <= 0 || ticks <= 0) {
            LUCES.remove(id);
        } else {
            LUCES.put(id, new int[] {Math.min(15, fuerza), ticks});
        }
    }

    private static void alumbrar(ServerLevel l, String id, Vec3 pos, float escala) {
        int[] lz = LUCES.get(id.contains(":") ? id : "axelis_core:" + id);
        if (lz != null) {
            com.axeliscore.luz.Luces.punto(l, pos, lz[0], Math.max(1, Math.round(lz[1] * Math.max(0.5F, Math.min(2F, escala)))));
        }
    }

    public static void lanzar(ServerLevel l, String id, Vec3 pos) {
        lanzar(l, id, pos, Vec3.ZERO, 1F);
    }

    /** Con dirección (para conos, líneas y chorros) y tamaño (1 = normal). */
    public static void lanzar(ServerLevel l, String id, Vec3 pos, Vec3 dir, float escala) {
        alumbrar(l, id, pos, escala);
        CoreNet.EfectoMsg m = new CoreNet.EfectoMsg(id, pos.x, pos.y, pos.z, (float) dir.x, (float) dir.y, (float) dir.z, escala, -1, "");
        for (ServerPlayer p : l.players()) {
            if (p.distanceToSqr(pos) < 64 * 64) {
                CoreNet.NET.toPlayer(p, m);
            }
        }
    }

    /** Sale de un hueso de la entidad (si se dibuja con el Core) o de su centro; la dirección es hacia donde mira. */
    public static void enEntidad(Entity e, String id, String hueso) {
        if (!(e.level() instanceof ServerLevel l)) {
            return;
        }
        Vec3 dir = e.getLookAngle();
        alumbrar(l, id, e.position().add(0, e.getBbHeight() * 0.5, 0), 1F);
        CoreNet.EfectoMsg m = new CoreNet.EfectoMsg(id, e.getX(), e.getY() + e.getBbHeight() * 0.5, e.getZ(), (float) dir.x, (float) dir.y,
                (float) dir.z, 1F, e.getId(), hueso == null ? "" : hueso);
        CoreNet.NET.toNear(e, 64, m);
    }
}
