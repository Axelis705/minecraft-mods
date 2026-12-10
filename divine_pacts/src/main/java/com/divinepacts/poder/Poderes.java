package com.divinepacts.poder;

import com.axeliscore.anim.mc.PosesJugador;
import com.axeliscore.plat.Ids;
import com.divinepacts.DivinePacts;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/**
 * La puesta en escena de cada poder: el modelo animado que aparece ({@link Aparicion}) y el gesto que hace el jugador. Los hace
 * {@code herramientas/poderes.py}; aquí solo se dice dónde aparece cada uno y cuánto dura.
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
        ESCENAS.put("poseidon", new Escena(PIES, 32, 0.5F));
        ESCENAS.put("thor", new Escena(PUNTO, 32, 0.9F));
        ESCENAS.put("anubis", new Escena(PUNTO, 40, 0.5F));
        ESCENAS.put("quetzalcoatl", new Escena(SIGUE, 32, 0F));
        ESCENAS.put("lithara", new Escena(PIES, 34, 0.7F));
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
    }

    private Poderes() {
    }

    /** ¿Ese dios ya tiene su modelo animado? (Se van haciendo de cinco en cinco.) */
    public static boolean tiene(String dios) {
        return ESCENAS.containsKey(dios);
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
