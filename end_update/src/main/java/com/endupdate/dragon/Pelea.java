package com.endupdate.dragon;

import com.axeliscore.combat.Combate;
import com.axeliscore.fx.Fx;
import com.axeliscore.plat.Plat;
import com.endupdate.EndUpdate;
import com.endupdate.Ver;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Une al dragón nuevo con la pelea de Minecraft. La primera vez que alguien entra al End, Minecraft quiere poner su dragón: en su lugar
 * aparece la {@link Campana} y las torres cambian de aspecto ({@link Torres}). Al tocarla sale el {@link Guardian}; mientras vive se le
 * avisa a la pelea que "su" dragón sigue ahí, y al morir se le avisa que murió: así salen el portal, el huevo y la pasarela de siempre.
 * Al revivirlo con cristales entra directo.
 */
public final class Pelea {
    private Pelea() {
    }

    // ------------------------------------------------------------------ la barra de Minecraft

    /**
     * Una barra que nadie ve: toma el lugar de la de Minecraft, porque el dragón nuevo trae la suya. Sí lleva la lista de los jugadores (la
     * pelea se detiene si está vacía), pero no les manda nada.
     */
    private static final class Muda extends net.minecraft.server.level.ServerBossEvent {
        private final Set<ServerPlayer> cerca = new LinkedHashSet<>();

        Muda(net.minecraft.server.level.ServerBossEvent de) {
            //#if MC >= 26.1
            //$$ super(java.util.UUID.randomUUID(), de.getName(), de.getColor(), de.getOverlay());
            //#else
            super(de.getName(), de.getColor(), de.getOverlay());
            //#endif
        }

        @Override
        public void addPlayer(ServerPlayer p) {
            cerca.add(p);
        }

        @Override
        public void removePlayer(ServerPlayer p) {
            cerca.remove(p);
        }

        @Override
        public void removeAllPlayers() {
            cerca.clear();
        }

        @Override
        public Collection<ServerPlayer> getPlayers() {
            return cerca;
        }
    }

    private static java.lang.reflect.Field campoBarra;

    /**
     * Calla la barra de Minecraft. Se hace aquí y no escondiéndola en la pantalla porque en Forge 26.3, si un mod cancela el dibujo de una
     * barra de jefe, el juego se cierra.
     */
    private static void callarBarra(ServerLevel l) {
        var f = l.getDragonFight();
        if (f == null) {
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
                for (ServerPlayer p : new ArrayList<>(b.getPlayers())) {
                    m.addPlayer(p);
                }
                b.removeAllPlayers();
                campoBarra.set(f, m);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            EndUpdate.LOGGER.warn("END_UPDATE no se pudo callar la barra de Minecraft", e);
        }
    }

    // ------------------------------------------------------------------ cada tick del servidor

    public static void tick(net.minecraft.server.MinecraftServer s) {
        premios(s);
        ServerLevel l = s.getLevel(Level.END);
        if (l == null || !EndUpdate.dragonNuevo()) {
            hayPelea = false;
            return;
        }
        callarBarra(l);
        if (l.players().isEmpty()) {
            hayPelea = false;
            return;
        }
        Torres.avanzar(l);
        Campana c = campana(l);
        boolean antes = hayPelea;
        hayPelea = vivo(l) != null || c != null && c.toques() >= Campana.PIDE;
        if (hayPelea && !antes) {
            espantar(l);            // los que ya estaban se van, una sola vez
        }
    }

    /** Mientras dura la pelea los endermans se van: aquí solo estorbaban. */
    private static void espantar(ServerLevel l) {
        //#if MC >= 26.1
        //$$ var clase = net.minecraft.world.entity.monster.Enderman.class;
        //#else
        var clase = net.minecraft.world.entity.monster.EnderMan.class;
        //#endif
        for (var e : l.getEntitiesOfClass(clase, new AABB(-110, 0, -110, 110, 140, 110))) {
            if (!e.hasCustomName()) {
                l.sendParticles(net.minecraft.core.particles.ParticleTypes.REVERSE_PORTAL, e.getX(), e.getY() + 1.4, e.getZ(), 24, 0.3, 0.9, 0.3, 0.05);
                e.discard();
            }
        }
    }

    // ------------------------------------------------------------------ llamarlo

    /** ¿Hay pelea ahora? (se revisa en cada tick: preguntarlo por cada criatura que quiere aparecer saldría caro) */
    private static volatile boolean hayPelea;
    //#if MC >= 26.1
    //$$ private static final EntityType<?> ENDERMAN = net.minecraft.world.entity.EntityTypes.ENDERMAN;
    //#else
    private static final EntityType<?> ENDERMAN = EntityType.ENDERMAN;
    //#endif

    /** Un dragón de Minecraft va a entrar al End: entra el nuevo en su lugar (true: el de Minecraft ya no entra). */
    public static boolean alEntrar(Entity quien, Level donde) {
        if (hayPelea && quien.getType() == ENDERMAN && donde.dimension() == Level.END && !quien.hasCustomName() && Math.hypot(quien.getX(), quien.getZ()) < 170) {
            return true;            // ni siquiera llegan a aparecer: antes salían y se quitaban a cada rato
        }
        if (!(quien instanceof EnderDragon) || !(donde instanceof ServerLevel l) || l.dimension() != Level.END || l.getDragonFight() == null
                || !EndUpdate.dragonNuevo()) {
            return false;
        }
        l.getServer().execute(() -> {
            if (vivo(l) != null) {
                return;
            }
            if (l.getDragonFight().hasPreviouslyKilledDragon()) {
                Torres.vestir(l, false);
                aparecer(l);
            } else if (campana(l) == null) {
                Torres.vestir(l, true);
                ponerCampana(l);
            }
        });
        return true;
    }

    public static Guardian vivo(ServerLevel l) {
        List<? extends Guardian> g = l.getEntities(EndUpdate.GUARDIAN.get(), x -> x.isAlive());
        return g.isEmpty() ? null : g.get(0);
    }

    public static Campana campana(ServerLevel l) {
        List<? extends Campana> g = l.getEntities(EndUpdate.CAMPANA.get(), x -> x.isAlive());
        return g.isEmpty() ? null : g.get(0);
    }

    public static Campana ponerCampana(ServerLevel l) {
        Campana c = Plat.create(EndUpdate.CAMPANA.get(), l);
        if (c == null) {
            return null;
        }
        c.setPos(0.5, 70, 0.5);
        c.acomodar();
        l.addFreshEntity(c);
        EndUpdate.LOGGER.info("END_UPDATE la campana espera en el centro, a la altura {}", c.getY());
        return c;
    }

    static void romperCampana(ServerLevel l) {
        Campana c = campana(l);
        if (c != null) {
            c.romper();
        }
    }

    /** Cuántos pueden pelear, y cuántos de ellos ya están en el centro. */
    static int[] reunidos(ServerLevel l) {
        int todos = 0, listos = 0;
        for (Player p : l.players()) {
            if (p.isAlive() && !p.isSpectator() && Math.hypot(p.getX(), p.getZ()) < 300) {
                todos++;
                if (Math.hypot(p.getX(), p.getZ()) < 26) {
                    listos++;
                }
            }
        }
        return new int[] {listos, todos};
    }

    public static Guardian aparecer(ServerLevel l) {
        Guardian g = Plat.create(EndUpdate.GUARDIAN.get(), l);
        if (g == null) {
            return null;
        }
        // nace allá arriba y no se dibuja hasta que sale de la grieta del cielo: lo primero que hace es su entrada
        double a = l.getRandom().nextDouble() * Math.PI * 2;
        g.moveTo(Math.cos(a) * 84, 170, Math.sin(a) * 84, 0, 0);
        Reglas.empezar();
        g.nacer();
        l.addFreshEntity(g);
        EndUpdate.LOGGER.info("END_UPDATE dragón nuevo en el End, vida {}", g.getMaxHealth());
        return g;
    }

    /** Ya no queda nadie peleando: el dragón se va, las torres se levantan otra vez y la campana vuelve a su lugar. */
    static void reiniciar(Guardian g, ServerLevel l) {
        g.irse();
        Torres.vestir(l, false);
        if (campana(l) == null) {
            ponerCampana(l);
        }
        EndUpdate.LOGGER.info("END_UPDATE nadie quedó en la pelea: vuelve a empezar desde la campana");
    }

    // ------------------------------------------------------------------ lo que se le dice a la pelea de Minecraft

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
    static void sigue(float vida, ServerLevel l) {
        EnderDragon d = doble(l);
        if (d != null) {
            d.setHealth(Math.max(1F, d.getMaxHealth() * vida));
            l.getDragonFight().updateDragon(d);
        }
    }

    /** Murió: el portal, el huevo, la pasarela y el logro. */
    static void murio(Guardian g, ServerLevel l) {
        EnderDragon d = doble(l);
        if (d == null) {
            return;
        }
        Espectador.ganaron(l);
        boolean primera = !l.getDragonFight().hasPreviouslyKilledDragon();
        for (ServerPlayer p : l.players()) {
            if (p.distanceToSqr(0, p.getY(), 0) < 200 * 200) {
                Ver.logro(p, d);
            }
        }
        net.minecraft.world.entity.ExperienceOrb.award(l, g.position().add(0, 2, 0), primera ? 12000 : 2000);
        l.getDragonFight().setDragonKilled(d);
        EndUpdate.LOGGER.info("END_UPDATE el dragón murió (primera vez: {})", primera);
    }

    /** Un premio que todavía no se le anuncia. */
    private record Premio(java.util.UUID quien, net.minecraft.world.item.ItemStack que, int color, long cuando) {
    }

    private static final List<Premio> PREMIOS = new ArrayList<>();

    /** El objeto ya lo tiene; el letrero sale cuando se quitan los de los logros, que lo taparían. */
    static void avisarLuego(ServerPlayer p, net.minecraft.world.item.ItemStack st, int color) {
        long ya = p.level().getServer().getTickCount() + 130L;
        for (Premio q : PREMIOS) {
            if (q.quien.equals(p.getUUID())) {
                ya = Math.max(ya, q.cuando + 22);
            }
        }
        PREMIOS.add(new Premio(p.getUUID(), st, color, ya));
    }

    private static void premios(net.minecraft.server.MinecraftServer s) {
        for (java.util.Iterator<Premio> i = PREMIOS.iterator(); i.hasNext(); ) {
            Premio q = i.next();
            ServerPlayer p = s.getPlayerList().getPlayer(q.quien);
            if (p == null || q.cuando - s.getTickCount() > 1200) {
                i.remove();                     // se fue, o es de otro mundo
            } else if (s.getTickCount() >= q.cuando) {
                Fx.toastAxelis(p, q.que, Component.translatable("end_update.premio"), q.que.getHoverName(), q.color);
                i.remove();
            }
        }
    }

    /** Un letrero para todos los que están en el End. */
    static void avisar(ServerLevel l, Component c) {
        for (Player p : l.players()) {
            Plat.msg(p, c, true);
        }
    }

    static void temblor(ServerLevel l, float fuerza, int ticks) {
        for (ServerPlayer p : l.players()) {
            if (Math.hypot(p.getX(), p.getZ()) < 220) {
                Fx.shake(p, fuerza, ticks);
                Combate.sonido(l, p.position().add(0, -6, 0), "minecraft:entity.warden.heartbeat", 2F, 0.5F);
            }
        }
    }
}
