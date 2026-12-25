package com.endupdate.dragon;

import com.axeliscore.plat.Plat;
import com.endupdate.EndUpdate;
import com.endupdate.Ver;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Une al dragón nuevo con la pelea de Minecraft. Minecraft crea su dragón (la primera vez, o al revivirlo con cristales) y aquí se cambia
 * por el {@link Guardian}; mientras vive se le avisa a la pelea que "su" dragón sigue ahí, y al morir se le avisa que murió: así salen el
 * portal, el huevo y la pasarela de siempre, y revivirlo funciona igual.
 */
public final class Pelea {
    private Pelea() {
    }

    /** Una barra que nadie ve: toma el lugar de la de Minecraft, porque el dragón nuevo trae la suya. */
    private static final class Muda extends net.minecraft.server.level.ServerBossEvent {
        Muda(net.minecraft.server.level.ServerBossEvent de) {
            //#if MC >= 26.1
            //$$ super(java.util.UUID.randomUUID(), de.getName(), de.getColor(), de.getOverlay());
            //#else
            super(de.getName(), de.getColor(), de.getOverlay());
            //#endif
        }

        @Override
        public void addPlayer(ServerPlayer p) {
        }
    }

    private static java.lang.reflect.Field campoBarra;

    /**
     * (Cada tick del servidor) Calla la barra de Minecraft. Se hace aquí y no escondiéndola en la pantalla porque en Forge 26.3, si un mod
     * cancela el dibujo de una barra de jefe, el juego se cierra.
     */
    public static void callarBarra(net.minecraft.server.MinecraftServer s) {
        ServerLevel l = s.getLevel(Level.END);
        var f = l == null ? null : l.getDragonFight();
        if (f == null || !EndUpdate.dragonNuevo()) {
            return;
        }
        try {
            if (campoBarra == null) {
                for (var c : f.getClass().getDeclaredFields()) {
                    if (c.getType() == net.minecraft.server.level.ServerBossEvent.class) {
                        c.setAccessible(true);
                        campoBarra = c;
                    }
                }
            }
            if (campoBarra != null && campoBarra.get(f) instanceof net.minecraft.server.level.ServerBossEvent b && !(b instanceof Muda)) {
                Muda m = new Muda(b);
                b.removeAllPlayers();
                campoBarra.set(f, m);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            EndUpdate.LOGGER.warn("END_UPDATE no se pudo callar la barra de Minecraft", e);
        }
    }

    /** Un dragón de Minecraft va a entrar al End: entra el nuevo en su lugar (true: el de Minecraft ya no entra). */
    public static boolean alEntrar(Entity quien, Level donde) {
        if (!(quien instanceof EnderDragon) || !(donde instanceof ServerLevel l) || l.dimension() != Level.END || l.getDragonFight() == null
                || !EndUpdate.dragonNuevo()) {
            return false;
        }
        l.getServer().execute(() -> {
            if (vivo(l) == null) {
                aparecer(l);
            }
        });
        return true;
    }

    public static Guardian vivo(ServerLevel l) {
        List<? extends Guardian> g = l.getEntities(EndUpdate.GUARDIAN.get(), x -> x.isAlive());
        return g.isEmpty() ? null : g.get(0);
    }

    public static Guardian aparecer(ServerLevel l) {
        Guardian g = Plat.create(EndUpdate.GUARDIAN.get(), l);
        if (g == null) {
            return null;
        }
        double a = l.getRandom().nextDouble() * Math.PI * 2;
        g.moveTo(Math.cos(a) * 70, 112, Math.sin(a) * 70, 0, 0);
        g.nacer();
        l.addFreshEntity(g);
        EndUpdate.LOGGER.info("END_UPDATE dragón nuevo en el End, vida {}", g.getMaxHealth());
        return g;
    }

    /** El dragón de Minecraft que se le enseña a la pelea: nunca entra al mundo. */
    private static EnderDragon doble(ServerLevel l) {
        java.util.UUID u = Ver.dragonDe(l);
        EnderDragon d = u == null ? null : Ver.dragonSuelto(l);
        if (d != null) {
            d.setUUID(u);
        }
        return d;
    }

    /** "Sigue vivo" (si no, a los 60 segundos Minecraft crea otro). */
    static void sigue(Guardian g, ServerLevel l) {
        EnderDragon d = doble(l);
        if (d != null) {
            d.setHealth(Math.max(1F, d.getMaxHealth() * g.getHealth() / g.getMaxHealth()));
            l.getDragonFight().updateDragon(d);
        }
    }

    /** Murió: el portal, el huevo, la pasarela y el logro. */
    static void murio(Guardian g, ServerLevel l) {
        EnderDragon d = doble(l);
        if (d == null) {
            return;
        }
        boolean primera = !l.getDragonFight().hasPreviouslyKilledDragon();
        for (ServerPlayer p : l.players()) {
            if (p.distanceToSqr(0, p.getY(), 0) < 200 * 200) {
                Ver.logro(p, d);
            }
        }
        net.minecraft.world.entity.ExperienceOrb.award(l, g.position().add(0, 2, 0), primera ? 12000 : 500);
        l.getDragonFight().setDragonKilled(d);
        EndUpdate.LOGGER.info("END_UPDATE el dragón murió (primera vez: {})", primera);
    }
}
