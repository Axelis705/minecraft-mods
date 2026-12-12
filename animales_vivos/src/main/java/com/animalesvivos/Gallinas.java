package com.animalesvivos;

import com.animalesvivos.plat.Plat;
import com.animalesvivos.plat.Tipos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Gallinas protectoras: si recoges un huevo cerca de una gallina, se enoja y te persigue a picotazos un ratito (medio corazón cada
 * uno, con un empujoncito). Se le pasa sola.
 */
public final class Gallinas {
    private static final class Enojo {
        ServerLevel level;
        UUID gallina;
        Player jugador;
        long hasta, siguiente;
        int picotazos;
    }

    private static final Map<UUID, Enojo> ENOJADAS = new HashMap<>();
    /** Cuántos picotazos se dieron (para las pruebas). */
    public static int picotazosTotal;

    private Gallinas() {
    }

    /** Recogió algo: si es un huevo y hay una gallina cerca, se enoja. */
    static void recogio(Player p, ItemStack st) {
        if (!Config.gallinas || st.isEmpty() || !st.is(Items.EGG) || !(p.level() instanceof ServerLevel l) || p.isCreative() || p.isSpectator()) {
            return;
        }
        l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(6, 3, 6), m -> m.getType() == Tipos.CHICKEN && m.isAlive() && !m.isBaby())
                .stream().min(Comparator.comparingDouble(m -> m.distanceToSqr(p))).ifPresent(g -> enojar(l, g, p));
    }

    public static void enojar(ServerLevel l, Mob g, Player p) {
        Enojo e = ENOJADAS.computeIfAbsent(g.getUUID(), u -> new Enojo());
        long ahora = l.getGameTime();
        e.level = l;
        e.gallina = g.getUUID();
        e.jugador = p;
        e.hasta = ahora + 200;
        e.siguiente = ahora + 12;
        e.picotazos = 0;
        l.playSound(null, g.blockPosition(), Registro.CACAREO.get(), SoundSource.NEUTRAL, 1.0F, 1.0F + l.getRandom().nextFloat() * 0.2F);
        l.sendParticles(ParticleTypes.ANGRY_VILLAGER, g.getX(), nube(g), g.getZ(), 3, 0.2, 0.1, 0.2, 0.0);
    }

    /** Altura para la nubecita de enojo: el juego la dibuja medio bloque más arriba, así queda justo sobre la cabeza. */
    private static double nube(Mob g) {
        return g.getY() + g.getBbHeight() - 0.25;
    }

    /** Cada tick: las enojadas persiguen y pican. */
    static void tick() {
        if (!ENOJADAS.isEmpty()) {
            ENOJADAS.values().removeIf(e -> !paso(e));
        }
    }

    private static boolean paso(Enojo e) {
        Entity ge = e.level.getEntity(e.gallina);
        Player p = e.jugador;
        long ahora = e.level.getGameTime();
        if (!(ge instanceof Mob g) || !g.isAlive() || p == null || !p.isAlive() || p.isRemoved() || p.level() != g.level() || ahora > e.hasta
                || e.picotazos >= 4 || g.distanceTo(p) > 16 || p.isCreative() || p.isSpectator()) {
            return false;
        }
        g.getLookControl().setLookAt(p, 40F, 40F);
        if (ahora % 6 == 0) { // (corre rápido: así la nubecita no se le queda muy atrás)
            e.level.sendParticles(ParticleTypes.ANGRY_VILLAGER, g.getX(), nube(g), g.getZ(), 1, 0.12, 0.05, 0.12, 0.0);
        }
        if (g.distanceTo(p) > 1.5) {
            if (ahora % 5 == 0) {
                Plat.walkTo(g, p, 1.5);
            }
            // si no encuentra camino, se lanza aleteando hacia ti
            if (ahora % 12 == 0 && g.onGround() && g.getNavigation().isDone()) {
                double dx = p.getX() - g.getX(), dz = p.getZ() - g.getZ(), n = Math.max(0.01, Math.hypot(dx, dz));
                g.setDeltaMovement(dx / n * 0.35, 0.32, dz / n * 0.35);
            }
        } else if (ahora >= e.siguiente) {
            picar(g, p);
            e.picotazos++;
            e.siguiente = ahora + 16;
        }
        return true;
    }

    private static void picar(Mob g, Player p) {
        g.getNavigation().stop();
        if (g.onGround()) {
            g.setDeltaMovement(g.getDeltaMovement().add(0, 0.28, 0)); // el saltito del picotazo
        }
        Plat.hurt(p, g.damageSources().mobAttack(g), 1.0F);
        double dx = p.getX() - g.getX(), dz = p.getZ() - g.getZ(), n = Math.max(0.01, Math.hypot(dx, dz));
        Plat.push(p, dx / n * 0.22, 0.1, dz / n * 0.22);
        g.level().playSound(null, g.blockPosition(), Registro.PICOTAZO.get(), SoundSource.NEUTRAL, 1.0F, 0.9F + g.getRandom().nextFloat() * 0.3F);
        if (g.level() instanceof ServerLevel l) {
            l.sendParticles(ParticleTypes.CRIT, p.getX(), p.getY() + 0.4, p.getZ(), 4, 0.2, 0.2, 0.2, 0.05);
        }
        picotazosTotal++;
    }
}
