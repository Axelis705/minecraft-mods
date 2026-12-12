package com.animalesvivos;

import com.animalesvivos.plat.Nbt;
import com.animalesvivos.plat.Plat;
import com.animalesvivos.plat.Tipos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Pollitos en fila: el pollito que nace (de un huevo o de dos gallinas) cree que el jugador más cercano es su mamá y lo sigue; los
 * demás siguen al de adelante, así que van en fila. También se adopta uno dándole semillas. A los 3 minutos se cansan y hacen su vida
 * (con semillas te vuelven a seguir); al crecer, también.
 */
public final class Pollitos {
    static final String MAMA = AnimalesVivos.MODID + "_mama", DESDE = AnimalesVivos.MODID + "_desde";
    /** Cuántos pollitos se adoptaron (para las pruebas). */
    public static int adoptados;
    /** Cuánto te siguen (ticks): 3 minutos. */
    public static int dura = 20 * 60 * 3;
    /**
     * Los que van derechito a su lugar en la fila (sin buscar camino): a dónde y qué tan rápido. Hay que recordárselo cada tick (el
     * control de movimiento solo empuja un tick por cada vez que se le pide).
     */
    private static final Map<Mob, double[]> DERECHO = new WeakHashMap<>();

    private Pollitos() {
    }

    /** Un pollito recién aparecido (no uno que se cargó del disco): su mamá es el jugador más cercano. */
    static void aparecio(Entity e, boolean deDisco) {
        if (!Config.pollitos || deDisco || e.getType() != Tipos.CHICKEN || !(e instanceof Mob m) || !(e.level() instanceof ServerLevel l)) {
            return;
        }
        Tareas.en(2, () -> {
            if (!m.isAlive() || !m.isBaby() || tieneMama(m)) {
                return;
            }
            Player p = l.getNearestPlayer(m, 10);
            if (p != null && !p.isSpectator()) {
                adoptar(m, p);
            }
        });
    }

    /** Darle semillas a un pollito: te adopta. */
    static void alimentar(Player p, Entity e, ItemStack mano) {
        if (Config.pollitos && !p.level().isClientSide() && e.getType() == Tipos.CHICKEN && e instanceof Animal a && a.isBaby() && a.isFood(mano)
                && !esDe(a, p)) {
            adoptar(a, p);
        }
    }

    public static void adoptar(Mob m, Player p) {
        CompoundTag t = m.getPersistentData();
        Nbt.putUuid(t, MAMA, p.getUUID());
        t.putLong(DESDE, m.level().getGameTime());
        if (m.level() instanceof ServerLevel l) {
            l.sendParticles(ParticleTypes.HEART, m.getX(), m.getY() + 0.6, m.getZ(), 2, 0.15, 0.1, 0.15, 0.0);
        }
        m.playAmbientSound();
        adoptados++;
    }

    static boolean tieneMama(Mob m) {
        return Nbt.hasUuid(m.getPersistentData(), MAMA);
    }

    static boolean esDe(Mob m, Player p) {
        CompoundTag t = m.getPersistentData();
        return Nbt.hasUuid(t, MAMA) && p.getUUID().equals(Nbt.uuid(t, MAMA));
    }

    /** Cada 5 ticks: cada jugador lleva su fila de pollitos. */
    static void tick(ServerLevel l) {
        for (ServerPlayer p : l.players()) {
            if (!p.isSpectator()) {
                guiar(l, p);
            }
        }
    }

    /** El primero sigue al jugador y cada uno al de adelante (en el orden en que los adoptó). */
    public static void guiar(ServerLevel l, Player p) {
        List<Mob> fila = l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(24, 8, 24),
                m -> m.getType() == Tipos.CHICKEN && m.isAlive() && esDe(m, p));
        if (fila.isEmpty()) {
            return;
        }
        // los que ya crecieron (ya son gallinas grandes) o ya se cansaron de seguirte se sueltan
        long ahora = l.getGameTime();
        fila.removeIf(m -> {
            if (!m.isBaby() || ahora - Nbt.l(m.getPersistentData(), DESDE) > dura) {
                soltar(m);
                return true;
            }
            return false;
        });
        fila.sort(Comparator.<Mob>comparingLong(m -> Nbt.l(m.getPersistentData(), DESDE)).thenComparingInt(Entity::getId));
        Entity guia = p;
        double espacio = 1.5;
        for (Mob m : fila) {
            seguir(m, guia, espacio);
            guia = m;
            espacio = 0.85;
        }
    }

    /** Cada tick: los que van derechito a su lugar siguen caminando hasta llegar. */
    static void empujar() {
        for (Iterator<Map.Entry<Mob, double[]>> it = DERECHO.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next();
            Mob m = en.getKey();
            double[] o = en.getValue();
            double dx = o[0] - m.getX(), dz = o[2] - m.getZ();
            if (m.isRemoved() || !m.isAlive() || dx * dx + dz * dz < 0.15 * 0.15) {
                it.remove();
                continue;
            }
            m.getMoveControl().setWantedPosition(o[0], o[1], o[2], o[3]);
        }
    }

    /** Ya no te sigue: hace su vida. */
    public static void soltar(Mob m) {
        DERECHO.remove(m);
        m.getPersistentData().remove(MAMA);
        m.getPersistentData().remove(DESDE);
        m.getNavigation().stop();
    }

    /**
     * Como una cuerda: cada uno va al punto que queda a {@code espacio} del de adelante (del lado donde ya está). Así no se empujan entre
     * ellos ni se amontonan cuando son muchos, y paran sin dar tirones.
     */
    private static void seguir(Mob m, Entity guia, double espacio) {
        m.getLookControl().setLookAt(guia, 30F, 30F);
        double dx = m.getX() - guia.getX(), dz = m.getZ() - guia.getZ();
        double d = Math.sqrt(dx * dx + dz * dz);
        if (d <= espacio + 0.3 && Math.abs(m.getY() - guia.getY()) < 1.5) {
            m.getNavigation().stop();
            DERECHO.remove(m);
            return;
        }
        double k = d < 1.0E-3 ? 0 : espacio / d;
        double falta = d - espacio;
        double x = guia.getX() + dx * k, z = guia.getZ() + dz * k, vel = falta > 4 ? 1.6 : falta > 1.5 ? 1.4 : 1.2;
        if (falta > 3 || Math.abs(m.getY() - guia.getY()) > 0.9) {
            DERECHO.remove(m);
            Plat.walkTo(m, x, guia.getY(), z, vel); // lejos o en otro nivel: busca el camino
        } else {
            // cerca: derechito al punto, sin buscar camino (la navegación no se mueve por menos de un bloque, y la fila se atoraba)
            m.getNavigation().stop();
            DERECHO.put(m, new double[]{x, guia.getY(), z, vel});
            m.getMoveControl().setWantedPosition(x, guia.getY(), z, vel);
        }
    }
}
