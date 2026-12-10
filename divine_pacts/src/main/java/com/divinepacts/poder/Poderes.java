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

    private record Escena(int lugar, int ticks) {
    }

    private static final ResourceLocation GESTOS = Ids.rl(DivinePacts.MODID, "animations/jugador.animation.json");
    private static final Map<String, Escena> ESCENAS = new HashMap<>();

    static {
        ESCENAS.put("poseidon", new Escena(PIES, 32));
        ESCENAS.put("thor", new Escena(PUNTO, 32));
        ESCENAS.put("anubis", new Escena(PUNTO, 40));
        ESCENAS.put("quetzalcoatl", new Escena(SIGUE, 32));
        ESCENAS.put("lithara", new Escena(PIES, 34));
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
        PosesJugador.tocar(p, GESTOS, dios);
    }
}
