package com.axeliscore.combat;

import com.axeliscore.anim.AnimHost;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Un enemigo común que pelea como los jefes (Core 2.0): persigue al jugador y usa {@link Ataque}s con aviso en el suelo (los mismos
 * {@link Moldes}), pero sin barra grande, sin música, sin letrero de jefe y <b>sin marcas en el suelo</b> (se pueden prender:
 * {@link #marcas()} o {@link Ataque#marca}). Lleva la barra de vida chica encima, como cualquier criatura.
 * <pre>
 * public class Acechador extends Enemigo {
 *     static final List&lt;Ataque&gt; ATAQUES = List.of(
 *             Moldes.cono("mordida", "attack", 14, 7, 2.8F, 110, 4F).distancia(0, 2.6F).peso(3).espera(20),
 *             Moldes.salto("brinco", "attack", 22, 2, 12, 2.2F, 5F).distancia(4, 9).peso(2).espera(80));
 *     protected List&lt;Ataque&gt; ataques() { return ATAQUES; }
 * }
 * </pre>
 * La animación ya viene resuelta si el modelo tiene los clips {@code idle}, {@code walk} (y {@code run}, {@code hurt}, {@code death}
 * si quiere): {@link #axAnimate}. Ejemplo completo: {@code character/Acechador}.
 */
public abstract class Enemigo extends Jefe {
    private static final Map<Class<?>, List<Fase>> FASES = new ConcurrentHashMap<>();

    protected Enemigo(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.xpReward = 8;
    }

    /** Sus ataques. Mejor una lista {@code static final}: se pide una sola vez por clase. */
    protected abstract List<Ataque> ataques();

    /**
     * Los enemigos comunes NO marcan sus ataques en el suelo: avisan con su animación, como los mobs de Minecraft (así lo quiere
     * Axelis). Para un mini jefe, devolver true aquí; para un solo ataque fuerte, {@code .marca(true)} en ese {@link Ataque}.
     */
    @Override
    protected boolean marcas() {
        return false;
    }

    /** Qué tan rápido persigue (1 = su velocidad normal). */
    protected float caminar() {
        return 1F;
    }

    @Override
    protected List<Fase> fases() {
        List<Fase> f = FASES.get(getClass());
        if (f == null) {
            Fase una = new Fase(1F).caminar(caminar());
            for (Ataque a : ataques()) {
                una.ataque(a);
            }
            f = List.of(una);
            FASES.put(getClass(), f);
        }
        return f;
    }

    @Override
    public final boolean esJefe() {
        return false;
    }

    /** Quieto, caminar y correr a su velocidad real, los ataques, el respingo al recibir daño y la muerte. */
    @Override
    public void axAnimate(AnimHost h, float pt) {
        if (axDeath(h, "action")) {
            return;
        }
        axActions(h, n -> "action");
        axHurt(h, "action");
        axMove(h, 0.3F, 3.6F, 1.0F, 4.0F);
    }
}
