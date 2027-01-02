package com.axeliscore.combat;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A quién ataca un jefe cuando hay varios jugadores. La IA de Minecraft se queda con el primero que ve (o con el último que le pegó) y no lo suelta;
 * aquí el jefe se acuerda de cuánto lleva cada quien sin que le toque, de quién le está pegando más, de quién está lejos y de a quién no alcanza, y va
 * cambiando: al terminar un ataque, si su objetivo murió o se fue, o si lleva rato persiguiéndolo sin alcanzarlo o sin verlo.
 * <p>
 * Todos los {@link Jefe} lo traen prendido ({@link Jefe#reparte()}). Un ataque puede además ir contra varios a la vez:
 * <pre>
 * .alEmpezar((j, o) -&gt; j.turnos().para(o, 3, 30))            // hasta tres, empezando por el objetivo
 * .mientras((j, o, t) -&gt; { if (t == 20) golpear(j.turnos().turno(1, o)); })     // el segundo de la lista (o el mismo, si está solo)
 * </pre>
 * Solo en el servidor.
 */
public final class Turnos {
    /** Ticks persiguiendo a alguien sin atacar, o sin verlo, antes de irse contra otro. */
    private static final int PERSIGUE = 90, SIN_VER = 60;
    /** Lo más que cuenta la espera: con esto siempre acaba ganando el que lleva más tiempo olvidado. */
    private static final int MEMORIA = 600;

    private final Jefe jefe;
    private final Map<UUID, Integer> atendido = new HashMap<>(), veces = new HashMap<>();
    /** Qué tanto le ha pegado cada quien hace poco (en vida; se va olvidando). */
    private final Map<UUID, Float> amenaza = new HashMap<>();
    private final List<ServerPlayer> lista = new ArrayList<>();
    private ServerPlayer elegido;
    private boolean atacaba;
    private int sinVer;

    Turnos(Jefe jefe) {
        this.jefe = jefe;
    }

    // ------------------------------------------------------------------ lo que pueden usar los ataques

    /** Los jugadores con los que puede pelear (ni en creativo ni de espectador) a esa distancia. */
    public List<ServerPlayer> rivales(double lejos) {
        List<ServerPlayer> l = new ArrayList<>();
        for (Player p : jefe.level().players()) {
            if (p instanceof ServerPlayer sp && sp.distanceTo(jefe) < lejos && Combate.blanco(jefe, sp)) {
                l.add(sp);
            }
        }
        return l;
    }

    /** El que sigue (o null si no hay nadie más): pesa sobre todo cuánto lleva esperando, y también quién le pega más y quién está cerca. */
    public ServerPlayer leToca(double lejos, Collection<? extends LivingEntity> menos) {
        ServerPlayer mejor = null;
        double m = 0;
        for (ServerPlayer p : rivales(lejos)) {
            if (menos.contains(p)) {
                continue;
            }
            double v = esperando(p) + Math.min(70, amenaza.getOrDefault(p.getUUID(), 0F) / Math.max(1, jefe.getMaxHealth()) * 1400)
                    - p.distanceTo(jefe) * 2.5 + jefe.getRandom().nextDouble() * 20;
            if (mejor == null || v > m) {
                mejor = p;
                m = v;
            }
        }
        return mejor;
    }

    /** Arma la lista de este ataque: {@code primero} (si es un jugador) y, hasta juntar {@code n}, los que llevan más tiempo esperando. */
    public List<ServerPlayer> para(LivingEntity primero, int n, double lejos) {
        lista.clear();
        if (primero instanceof ServerPlayer p && Combate.blanco(jefe, p)) {
            lista.add(p);
        }
        while (lista.size() < n) {
            ServerPlayer p = leToca(lejos, lista);
            if (p == null) {
                break;
            }
            lista.add(p);
        }
        for (ServerPlayer p : lista) {
            atendido.put(p.getUUID(), jefe.tickCount);
            if (p != primero) {
                veces.merge(p.getUUID(), 1, Integer::sum);                     // al objetivo lo cuenta el Core al empezar el ataque
            }
        }
        return List.copyOf(lista);
    }

    /** El número {@code i} de la lista (da la vuelta, y se salta a los que ya murieron); si no hay lista, {@code si}. */
    public LivingEntity turno(int i, LivingEntity si) {
        lista.removeIf(p -> !p.isAlive() || p.isRemoved());
        return lista.isEmpty() ? si : lista.get(i % lista.size());
    }

    /** Los de la lista de ahora. */
    public List<ServerPlayer> lista() {
        return List.copyOf(lista);
    }

    /** A cuántos ataques le ha tocado a ese jugador. */
    public int veces(UUID u) {
        return veces.getOrDefault(u, 0);
    }

    /** Se olvida de todo (al volver a dormir o empezar otra pelea). */
    public void olvidar() {
        atendido.clear();
        veces.clear();
        amenaza.clear();
        lista.clear();
        elegido = null;
    }

    // ------------------------------------------------------------------ lo que mueve el Core

    private int esperando(Player p) {
        return Math.min(MEMORIA, jefe.tickCount - atendido.getOrDefault(p.getUUID(), jefe.tickCount - MEMORIA));
    }

    private boolean sirve(ServerPlayer p) {
        return p != null && !p.isRemoved() && p.level() == jefe.level() && Combate.blanco(jefe, p) && p.distanceTo(jefe) < jefe.alcanceTurnos() * 1.25 + 4;
    }

    private void elegir(ServerPlayer p) {
        elegido = p;
        sinVer = 0;
        atendido.put(p.getUUID(), jefe.tickCount);
        if (jefe.getTarget() != p) {
            jefe.setTarget(p);
        }
    }

    /** Antes de que piense la IA de Minecraft: ¿toca cambiar? */
    void antes() {
        boolean ataca = jefe.ataqueActual() != null;
        LivingEntity t = jefe.getTarget();
        if (jefe.tickCount % 20 == 0) {
            amenaza.replaceAll((u, v) -> v * 0.88F);
        }
        if (t == null && !(elegido != null && !sirve(elegido))) {
            elegido = null;                                                    // no está peleando: que lo encuentre la IA de siempre
        } else if (!ataca) {
            ServerPlayer p = t instanceof ServerPlayer x ? x : null;
            sinVer = p == null || jefe.hasLineOfSight(p) ? 0 : sinVer + 1;
            boolean nuevo = elegido == null;                                   // lo acaba de ver: no siempre se va contra el más cercano
            if (p != null && p != elegido && !nuevo && sirve(p)) {
                elegir(p);                                                     // lo escogió el propio jefe (un ataque suyo): se respeta
            } else if (nuevo || !sirve(p) || atacaba || esperando(p) > PERSIGUE || sinVer > SIN_VER) {
                ServerPlayer q = leToca(jefe.alcanceTurnos(), List.of());
                if (q != null) {
                    elegir(q);
                } else if (!sirve(p)) {
                    elegido = null;
                }
            }
        }
        atacaba = ataca;
    }

    /** Después: si la IA de Minecraft se lo cambió por su cuenta, lo regresa. */
    void despues() {
        if (elegido != null && jefe.getTarget() != elegido && sirve(elegido)) {
            jefe.setTarget(elegido);
        }
    }

    void empezo(LivingEntity t) {
        if (t instanceof ServerPlayer) {
            atendido.put(t.getUUID(), jefe.tickCount);
            veces.merge(t.getUUID(), 1, Integer::sum);
        }
    }

    /** (Core) Alguien le pegó. */
    public void recibio(net.minecraft.world.entity.Entity de, float cuanto) {
        if (de instanceof ServerPlayer && cuanto > 0) {
            amenaza.merge(de.getUUID(), cuanto, Float::sum);
        }
    }
}
