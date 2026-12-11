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
import java.util.List;

/**
 * Pollitos en fila: el pollito que nace (de un huevo o de dos gallinas) cree que el jugador más cercano es su mamá y lo sigue; los
 * demás siguen al de adelante, así que van en fila. También se adopta uno dándole semillas. Al crecer ya hacen su vida.
 */
public final class Pollitos {
    static final String MAMA = AnimalesVivos.MODID + "_mama", DESDE = AnimalesVivos.MODID + "_desde";
    /** Cuántos pollitos se adoptaron (para las pruebas). */
    public static int adoptados;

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
        // los que ya crecieron se sueltan (ya son gallinas grandes)
        fila.removeIf(m -> {
            if (!m.isBaby()) {
                m.getPersistentData().remove(MAMA);
                m.getPersistentData().remove(DESDE);
                return true;
            }
            return false;
        });
        fila.sort(Comparator.<Mob>comparingLong(m -> Nbt.l(m.getPersistentData(), DESDE)).thenComparingInt(Entity::getId));
        Entity guia = p;
        for (Mob m : fila) {
            seguir(m, guia);
            guia = m;
        }
    }

    private static void seguir(Mob m, Entity guia) {
        double d = m.distanceTo(guia);
        m.getLookControl().setLookAt(guia, 30F, 30F);
        if (d > 1.6) {
            Plat.walkTo(m, guia, d > 6 ? 1.6 : 1.2);
        } else if (d < 1.0) {
            m.getNavigation().stop();
        }
    }
}
