package com.endupdate.dragon;

import com.endupdate.EndUpdate;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;

import java.util.List;

/**
 * Une al dragón nuevo con la pelea de Minecraft. Minecraft crea su dragón (la primera vez, o al revivirlo con cristales) y aquí se cambia
 * por el {@link Guardian}; mientras vive se le avisa a la pelea que "su" dragón sigue ahí, y al morir se le avisa que murió: así salen el
 * portal, el huevo y la pasarela de siempre, y revivirlo funciona igual.
 */
public final class Pelea {
    private Pelea() {
    }

    /** Un dragón de Minecraft va a entrar al End: entra el nuevo en su lugar. */
    public static void alEntrar(EntityJoinLevelEvent e) {
        if (!(e.getEntity() instanceof EnderDragon) || !(e.getLevel() instanceof ServerLevel l) || l.dimension() != Level.END || l.getDragonFight() == null
                || !EndUpdate.dragonNuevo()) {
            return;
        }
        e.setCanceled(true);
        l.getServer().execute(() -> {
            if (vivo(l) == null) {
                aparecer(l);
            }
        });
    }

    public static Guardian vivo(ServerLevel l) {
        List<? extends Guardian> g = l.getEntities(EndUpdate.GUARDIAN.get(), x -> x.isAlive());
        return g.isEmpty() ? null : g.get(0);
    }

    public static Guardian aparecer(ServerLevel l) {
        Guardian g = EndUpdate.GUARDIAN.get().create(l);
        if (g == null) {
            return null;
        }
        double a = l.random.nextDouble() * Math.PI * 2;
        g.moveTo(Math.cos(a) * 70, 112, Math.sin(a) * 70, 0, 0);
        g.nacer();
        l.addFreshEntity(g);
        EndUpdate.LOGGER.info("END_UPDATE dragón nuevo en el End, vida {}", g.getMaxHealth());
        return g;
    }

    /** El dragón de Minecraft que se le enseña a la pelea: nunca entra al mundo. */
    private static EnderDragon doble(ServerLevel l, EndDragonFight f) {
        if (f == null || f.getDragonUUID() == null) {
            return null;
        }
        EnderDragon d = EntityType.ENDER_DRAGON.create(l);
        if (d != null) {
            d.setUUID(f.getDragonUUID());
        }
        return d;
    }

    /** "Sigue vivo" (si no, a los 60 segundos Minecraft crea otro). */
    static void sigue(Guardian g, ServerLevel l) {
        EnderDragon d = doble(l, l.getDragonFight());
        if (d != null) {
            d.setHealth(Math.max(1F, d.getMaxHealth() * g.getHealth() / g.getMaxHealth()));
            l.getDragonFight().updateDragon(d);
        }
    }

    /** Murió: el portal, el huevo, la pasarela y el logro. */
    static void murio(Guardian g, ServerLevel l) {
        EndDragonFight f = l.getDragonFight();
        EnderDragon d = doble(l, f);
        if (d == null) {
            return;
        }
        boolean primera = !f.hasPreviouslyKilledDragon();
        for (ServerPlayer p : l.players()) {
            if (p.distanceToSqr(0, p.getY(), 0) < 200 * 200) {
                CriteriaTriggers.PLAYER_KILLED_ENTITY.trigger(p, d, l.damageSources().playerAttack(p));
            }
        }
        net.minecraft.world.entity.ExperienceOrb.award(l, g.position().add(0, 2, 0), primera ? 12000 : 500);
        f.setDragonKilled(d);
        EndUpdate.LOGGER.info("END_UPDATE el dragón murió (primera vez: {})", primera);
    }
}
