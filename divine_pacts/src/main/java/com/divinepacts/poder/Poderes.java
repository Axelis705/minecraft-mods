package com.divinepacts.poder;

import com.axeliscore.anim.mc.PosesJugador;
import com.axeliscore.plat.Ids;
import com.divinepacts.DivinePacts;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * La puesta en escena de los poderes.
 *
 * <p>Los poderes hechos "a tiempo" (los de {@link Actos}) son una pequeña obra: cada cosa (el modelo, el golpe, el sonido, el
 * temblor) pasa en su tick con {@link #en}, para que el daño ocurra justo donde y cuando se ve. Los demás todavía usan la forma
 * vieja ({@link #mostrar}: un modelo y un gesto encima de un efecto instantáneo) hasta que se rehagan.
 */
public final class Poderes {
    /** A los pies del jugador, mirando hacia donde mira. */
    public static final int PIES = 0;
    /** Sobre a quien miraba (o el punto que miraba, si no había nadie). */
    public static final int PUNTO = 1;
    /** En el jugador, y va con él mientras dura (alas, auras). */
    public static final int SIGUE = 2;

    /** Dónde aparece, cuántos ticks dura y qué tan fuerte tiembla la pantalla de los que están cerca (0 = nada). */
    private record Escena(int lugar, int ticks, float temblor, String extra) {
        Escena(int lugar, int ticks, float temblor) {
            this(lugar, ticks, temblor, null);
        }
    }

    private static final ResourceLocation GESTOS = Ids.rl(DivinePacts.MODID, "animations/jugador.animation.json");
    private static final Map<String, Escena> ESCENAS = new HashMap<>();

    static {
        ESCENAS.put("zeus", new Escena(PIES, 46, 0.9F));
        ESCENAS.put("hades", new Escena(PIES, 40, 0.6F));
        ESCENAS.put("odin", new Escena(PIES, 46, 0.3F));
        ESCENAS.put("ra", new Escena(PIES, 46, 0.6F));
        ESCENAS.put("nivara", new Escena(PIES, 40, 0.7F));
        ESCENAS.put("atenea", new Escena(PIES, 40, 0.7F));
        ESCENAS.put("ares", new Escena(PIES, 40, 0.8F));
        // "extra": un segundo modelo que se queda donde él estaba (los aros de la salida de Hermes, el círculo de runas de Loki)
        ESCENAS.put("hermes", new Escena(SIGUE, 26, 0F, "hermes_aros"));
        ESCENAS.put("loki", new Escena(PUNTO, 38, 0.3F, "loki_aro"));
        ESCENAS.put("hela", new Escena(PIES, 38, 0.6F));
        ESCENAS.put("morvek", new Escena(PIES, 40, 0.5F));
        ESCENAS.put("zumbra", new Escena(PUNTO, 38, 0.3F));
        ESCENAS.put("oor", new Escena(PUNTO, 42, 0.7F));
        ESCENAS.put("resonna", new Escena(PIES, 40, 0.8F));
        // el reloj aparece en los dos extremos del Retorno: de donde se fue y a donde volvió
        ESCENAS.put("aevum", new Escena(SIGUE, 38, 0.3F, "aevum"));
    }

    /** Los poderes que ya son una obra a tiempo: {@link Actos} pone sus modelos, sonidos y golpes; aquí no se les añade nada. */
    private static final Set<String> A_TIEMPO = Set.of("poseidon", "thor", "anubis", "quetzalcoatl", "lithara");

    private Poderes() {
    }

    /** ¿El poder de ese dios lo dirige {@link Actos} (y no hay que ponerle el sonido ni los efectos de siempre)? */
    public static boolean aTiempo(String dios) {
        return A_TIEMPO.contains(dios);
    }

    // ------------------------------------------------------------------ cosas que pasan más tarde

    private record Tarea(long cuando, UUID quien, boolean siempre, Runnable que) {
    }

    private static final List<Tarea> TAREAS = new ArrayList<>();
    private static long ahora;

    /** Dentro de {@code ticks}, si el jugador sigue vivo y en el mundo. */
    public static void en(ServerPlayer p, int ticks, Runnable que) {
        TAREAS.add(new Tarea(ahora + Math.max(1, ticks), p.getUUID(), false, que));
    }

    /** Dentro de {@code ticks}, pase lo que pase con el jugador (para deshacer algo: quitarle el vuelo). */
    public static void alFinal(ServerPlayer p, int ticks, Runnable que) {
        TAREAS.add(new Tarea(ahora + Math.max(1, ticks), p.getUUID(), true, que));
    }

    /** (Mod) Cada tick del servidor. */
    public static void tick(net.minecraft.server.MinecraftServer s) {
        ahora++;
        if (TAREAS.isEmpty()) {
            return;
        }
        List<Tarea> toca = new ArrayList<>();
        for (java.util.Iterator<Tarea> it = TAREAS.iterator(); it.hasNext();) {
            Tarea t = it.next();
            if (t.cuando() <= ahora) {
                it.remove();
                toca.add(t);
            }
        }
        for (Tarea t : toca) {
            ServerPlayer p = s.getPlayerList().getPlayer(t.quien());
            if (t.siempre() || p != null && p.isAlive()) {
                try {
                    t.que().run();
                } catch (RuntimeException ex) {
                    DivinePacts.LOGGER.error("Divine Pacts: falló un paso de un poder", ex);
                }
            }
        }
    }

    /** ¿Ese dios ya tiene su modelo animado? (Se van haciendo de cinco en cinco.) */
    public static boolean tiene(String dios) {
        return ESCENAS.containsKey(dios) || A_TIEMPO.contains(dios);
    }

    /**
     * Al usarse el poder: aparece su modelo y el jugador hace su gesto.
     *
     * @param antes dónde estaba el jugador al usarlo
     * @param punto a quién (o qué punto) miraba
     */
    public static void mostrar(ServerPlayer p, String dios, Vec3 antes, Vec3 punto) {
        Escena e = ESCENAS.get(dios);
        if (e == null || !(p.level() instanceof ServerLevel l)) {
            return;
        }
        Aparicion.poner(l, dios, e.lugar() == PUNTO ? punto : e.lugar() == SIGUE ? p.position() : antes, p.getYRot(), e.ticks(),
                e.lugar() == SIGUE ? p : null);
        if (e.extra() != null) {
            Aparicion.poner(l, e.extra(), antes, p.getYRot(), e.ticks(), null);
        }
        PosesJugador.tocar(p, GESTOS, dios);
        if (e.temblor() > 0) {
            com.axeliscore.fx.Fx.shakeNear(p, 24, e.temblor(), 14);
        }
    }
}
