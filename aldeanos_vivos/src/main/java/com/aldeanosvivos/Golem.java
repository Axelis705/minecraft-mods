package com.aldeanosvivos;

import com.aldeanosvivos.plat.Plat;
import com.aldeanosvivos.plat.Tipos;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
//#if MC >= 26.1
//$$ import net.minecraft.world.entity.animal.golem.IronGolem;
//#else
import net.minecraft.world.entity.animal.IronGolem;
//#endif

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * El golem de hierro con más corazón: a ratos juega con los niños como con un bebé: agarra a uno, lo levanta, lo avienta hacia arriba y
 * lo cacha (varias veces; el niño se ríe), y luego lo baja con cuidado; los demás esperan su turno. Y regala flores: después de que lo
 * reparas con un lingote, o de vez en cuando si te quedas cerca, te ofrece una amapola (clic derecho para tomarla). Si nadie la toma, se
 * la lleva un niño, que la presume en las manos un rato.
 */
public final class Golem {
    private static final class Juego {
        final List<UUID> ninos = new ArrayList<>();
        final long hasta;
        long sig;

        Juego(long hasta, long sig) {
            this.hasta = hasta;
            this.sig = sig;
        }
    }

    private record Oferta(UUID jugador, long desde, long hasta) {
    }

    /** Un niño en brazos del golem: lo levanta (0), lo sostiene (1), lo avienta y lo cacha (2) y al final lo baja (3). */
    private static final class Carga {
        final UUID nino;
        final float yaw;
        final double x0, y0, z0;
        final int total;
        int fase, t, vueltas, sostener;

        Carga(UUID nino, float yaw, double x0, double y0, double z0, int total) {
            this.nino = nino;
            this.yaw = yaw;
            this.x0 = x0;
            this.y0 = y0;
            this.z0 = z0;
            this.total = total;
        }
    }

    /** Marca del niño en brazos (si el mundo se guarda en ese momento, al volver a cargarlo se le quita lo de flotar). */
    static final String CARGADO = AldeanosVivos.MODID + "_cargado";
    /** Ticks de cada parte: levantarlo, aventarlo (subir y bajar) y bajarlo. */
    static final int LEVANTAR = 12, VUELO = 18, BAJAR = 14;

    private static final Map<UUID, Juego> JUEGOS = new HashMap<>();
    private static final Map<UUID, Oferta> OFERTAS = new HashMap<>();
    private static final Map<UUID, Long> CON_FLOR = new HashMap<>();
    /** Golem → el niño que trae en brazos. */
    private static final Map<UUID, Carga> CARGAS = new HashMap<>();
    /** Para las pruebas. */
    public static int lanzados, flores, floresNinos, cargados, bajados;

    private Golem() {
    }

    static void limpiar() {
        JUEGOS.clear();
        OFERTAS.clear();
        CON_FLOR.clear();
        CARGAS.clear();
    }

    /** ¿Este niño está en brazos de un golem? */
    public static boolean enBrazos(Entity nino) {
        for (Carga c : CARGAS.values()) {
            if (c.nino.equals(nino.getUUID())) {
                return true;
            }
        }
        return false;
    }

    /** Para la prueba con fotos: ¿algún niño va subiendo en el aire (recién aventado)? */
    public static boolean enElAire(int desde, int hasta) {
        for (Carga c : CARGAS.values()) {
            if (c.fase == 2 && c.t >= desde && c.t <= hasta) {
                return true;
            }
        }
        return false;
    }

    /** Para la prueba con fotos: ¿algún golem tiene a un niño en las manos, ya después de aventarlo una vez? */
    public static boolean sosteniendo() {
        for (Carga c : CARGAS.values()) {
            if (c.fase == 1 && c.vueltas >= 1 && c.t <= 2) {
                return true;
            }
        }
        return false;
    }

    /** Un niño que se guardó en brazos del golem (se cerró el mundo en ese momento): que vuelva a pisar el suelo. */
    static void cargado(Entity e, boolean deDisco) {
        if (deDisco && e instanceof Mob m && m.getPersistentData().contains(CARGADO)) {
            m.getPersistentData().remove(CARGADO);
            m.setNoGravity(false);
        }
    }

    public static boolean jugando(Entity nino) {
        for (Juego j : JUEGOS.values()) {
            if (j.ninos.contains(nino.getUUID())) {
                return true;
            }
        }
        return false;
    }

    private static boolean libre(Mob m) {
        return Escondidas.esNino(m) && !Escondidas.jugando(m) && !Horizonte.ocupado(m) && !jugando(m) && !enBrazos(m) && !m.isPassenger()
                && !m.isSleeping();
    }

    // ------------------------------------------------------------------ cada 5 segundos: ¿se pone a jugar o a regalar flores?

    static void empezar(ServerLevel l) {
        if (Pruebas.activa || !Hora.deDia(l) || l.isRaining()) {
            return;
        }
        RandomSource r = l.getRandom();
        for (Entity e : l.getEntities(Tipos.IRON_GOLEM, Entity::isAlive)) {
            if (!(e instanceof IronGolem g) || JUEGOS.containsKey(g.getUUID()) || OFERTAS.containsKey(g.getUUID()) || g.getTarget() != null) {
                continue;
            }
            if (Config.golemJuega && r.nextInt(14) == 0) {
                List<Mob> ninos = l.getEntitiesOfClass(Mob.class, g.getBoundingBox().inflate(10, 3, 10), Golem::libre);
                if (!ninos.isEmpty()) {
                    jugar(g, ninos);
                    continue;
                }
            }
            if (Config.golemFlores && g.getOfferFlowerTick() == 0 && r.nextInt(50) == 0) {
                Player p = l.getNearestPlayer(g, 5);
                if (p instanceof ServerPlayer sp && !sp.isSpectator()) {
                    ofrecer(g, sp);
                }
            }
        }
    }

    /** Empieza a jugar con estos niños (hasta 3) un ratito. */
    public static void jugar(IronGolem g, List<Mob> ninos) {
        long ahora = g.level().getGameTime();
        Juego j = new Juego(ahora + 700, ahora + 40);
        for (Mob m : ninos) {
            if (j.ninos.size() < 3) {
                j.ninos.add(m.getUUID());
                Cerebro.ir(m, g, 0.7F, 1);
            }
        }
        JUEGOS.put(g.getUUID(), j);
    }

    // ------------------------------------------------------------------ cada 5 ticks

    static void tick(ServerLevel l) {
        long ahora = l.getGameTime();
        for (Iterator<Map.Entry<UUID, Juego>> it = JUEGOS.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next();
            Entity ge = l.getEntity(en.getKey());
            if (ge == null) {
                continue;
            }
            Juego j = en.getValue();
            if (!(ge instanceof IronGolem g) || !g.isAlive() || ahora > j.hasta || g.getTarget() != null || !Hora.deDia(l)) {
                it.remove();
                soltar(l, j);
                continue;
            }
            g.getNavigation().stop();
            if (CARGAS.containsKey(g.getUUID())) {
                continue; // (trae a uno en brazos: los demás esperan su turno)
            }
            Mob cerca = null;
            for (UUID u : j.ninos) {
                if (l.getEntity(u) instanceof Mob m && m.isAlive() && !enBrazos(m)) {
                    if ((ahora / 5) % 4 == 0) {
                        Cerebro.ir(m, g, 0.7F, 1);
                    }
                    if (m.onGround() && m.distanceToSqr(g) < 2.9 * 2.9 && (cerca == null || m.distanceToSqr(g) < cerca.distanceToSqr(g))) {
                        cerca = m;
                    }
                }
            }
            if (cerca != null) {
                g.getLookControl().setLookAt(cerca, 30F, 30F);
                if (ahora >= j.sig) {
                    if (cargar(g, cerca)) {
                        j.sig = ahora + 20;
                    } else {
                        lanzar(g, cerca); // (no hay espacio para cargarlo: junto a una pared, bajo un techo...)
                        j.sig = ahora + 35 + l.getRandom().nextInt(25);
                    }
                }
            }
        }
        ofertas(l, ahora);
        // los niños que tienen una flor la sueltan después de un rato
        for (Iterator<Map.Entry<UUID, Long>> it = CON_FLOR.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next();
            if (ahora > en.getValue() && l.getEntity(en.getKey()) instanceof Mob m) {
                if (m.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.POPPY)) {
                    m.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                }
                it.remove();
            }
        }
    }

    /** Cada tick: el golem que juega o que ofrece una flor se queda quieto (sus metas de pasear lo harían irse). */
    static void quietos(ServerLevel l) {
        if (!CARGAS.isEmpty()) {
            cargas(l);
        }
        if (JUEGOS.isEmpty() && OFERTAS.isEmpty()) {
            return;
        }
        for (UUID u : JUEGOS.keySet()) {
            if (l.getEntity(u) instanceof IronGolem g) {
                g.getNavigation().stop();
            }
        }
        for (UUID u : OFERTAS.keySet()) {
            if (l.getEntity(u) instanceof IronGolem g) {
                g.getNavigation().stop();
            }
        }
    }

    private static void soltar(ServerLevel l, Juego j) {
        for (UUID u : j.ninos) {
            if (l.getEntity(u) instanceof Mob m) {
                Cerebro.soltar(m);
            }
        }
    }

    // ------------------------------------------------------------------ en brazos, como a un bebé

    /** Dónde quedan los pies del niño cuando el golem lo tiene en las manos (enfrente, a la altura de su cara). */
    static Vec3 manos(IronGolem g, float yaw) {
        double a = Math.toRadians(yaw);
        return g.position().add(-Math.sin(a) * 1.6, 2.05, Math.cos(a) * 1.6);
    }

    /** El golem agarra al niño (si cabe en sus manos y arriba, al aventarlo). Devuelve false si no hay espacio. */
    public static boolean cargar(IronGolem g, Mob nino) {
        if (CARGAS.containsKey(g.getUUID()) || enBrazos(nino) || nino.isPassenger()) {
            return false;
        }
        float yaw = (float) Math.toDegrees(Math.atan2(-(nino.getX() - g.getX()), nino.getZ() - g.getZ()));
        Vec3 h = manos(g, yaw);
        AABB caja = nino.getBoundingBox().move(h.subtract(nino.position())).expandTowards(0, 1.7, 0);
        AABB camino = nino.getBoundingBox().expandTowards(h.subtract(nino.position()));
        if (!g.level().noCollision(caja) || !g.level().noCollision(camino)) {
            return false;
        }
        ServerLevel l = (ServerLevel) g.level();
        Carga c = new Carga(nino.getUUID(), yaw, nino.getX(), nino.getY(), nino.getZ(), 3 + l.getRandom().nextInt(3));
        CARGAS.put(g.getUUID(), c);
        nino.getPersistentData().putBoolean(CARGADO, true);
        nino.setNoGravity(true);
        Cerebro.quieto(nino);
        Cerebro.mirar(nino, g);
        l.playSound(null, nino.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 0.7F, 1.8F);
        cargados++;
        return true;
    }

    private static void cargas(ServerLevel l) {
        for (Iterator<Map.Entry<UUID, Carga>> it = CARGAS.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next();
            Carga c = en.getValue();
            Entity ge = l.getEntity(en.getKey()), ne = l.getEntity(c.nino);
            if (ge == null && ne == null) {
                continue; // (pueden estar en otra dimensión: se revisa cuando toque la suya)
            }
            if (!(ge instanceof IronGolem g) || !g.isAlive() || !(ne instanceof Mob m) || !m.isAlive() || g.getTarget() != null
                    || g.hurtTime > 0 || m.hurtTime > 0) {
                it.remove();
                if (ne instanceof Mob m2) {
                    soltarNino(m2); // (algo pasó: lo suelta donde esté y cae poquito)
                }
                continue;
            }
            if (mover(l, g, m, c)) {
                it.remove();
                soltarNino(m);
                bajados++;
                Juego j = JUEGOS.get(g.getUUID());
                if (j != null) {
                    j.sig = l.getGameTime() + 25 + l.getRandom().nextInt(30);
                }
            }
        }
    }

    private static void soltarNino(Mob m) {
        m.getPersistentData().remove(CARGADO);
        m.setNoGravity(false);
        m.setDeltaMovement(Vec3.ZERO);
        m.resetFallDistance();
        Cerebro.soltar(m);
    }

    private static double suave(double u) {
        u = Math.max(0, Math.min(1, u));
        return u * u * (3 - 2 * u);
    }

    /** Un tick de la carga. Devuelve true cuando ya lo bajó. */
    private static boolean mover(ServerLevel l, IronGolem g, Mob m, Carga c) {
        g.getNavigation().stop();
        g.setYRot(c.yaw);
        g.setYBodyRot(c.yaw);
        g.setYHeadRot(c.yaw);
        g.getLookControl().setLookAt(m, 30F, 30F);
        m.getNavigation().stop();
        m.setNoGravity(true);
        Vec3 h = manos(g, c.yaw), pos;
        c.t++;
        switch (c.fase) {
            case 0 -> { // lo levanta (un arquito, del piso a sus manos)
                double u = suave(c.t / (double) LEVANTAR);
                pos = new Vec3(c.x0 + (h.x - c.x0) * u, c.y0 + (h.y - c.y0) * u + Math.sin(u * Math.PI) * 0.2, c.z0 + (h.z - c.z0) * u);
                if (c.t >= LEVANTAR) {
                    c.fase = 1;
                    c.t = 0;
                    c.sostener = 14;
                    risa(l, m, false);
                }
            }
            case 1 -> { // lo tiene en las manos y lo mece poquito
                pos = h.add(0, Math.sin(c.t * 0.5) * 0.05, 0);
                if (c.t >= c.sostener) {
                    c.t = 0;
                    c.fase = c.vueltas < c.total ? 2 : 3;
                    if (c.fase == 2) {
                        l.playSound(null, m.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 0.75F, 2.0F);
                        l.sendParticles(ParticleTypes.HAPPY_VILLAGER, m.getX(), m.getY() + 0.4, m.getZ(), 4, 0.25, 0.2, 0.25, 0.0);
                    }
                }
            }
            case 2 -> { // ¡arriba! sube y vuelve a caer en sus manos
                double u = c.t / (double) VUELO;
                pos = h.add(0, 4 * 1.35 * u * (1 - u), 0);
                if (c.t >= VUELO) {
                    c.vueltas++;
                    c.fase = 1;
                    c.t = 0;
                    c.sostener = 8 + l.getRandom().nextInt(8);
                    lanzados++;
                    risa(l, m, true);
                }
            }
            default -> { // lo baja con cuidado donde estaba
                double u = suave(c.t / (double) BAJAR);
                pos = new Vec3(h.x + (c.x0 - h.x) * u, h.y + (c.y0 - h.y) * u, h.z + (c.z0 - h.z) * u);
                if (c.t >= BAJAR) {
                    m.setPos(c.x0, c.y0, c.z0);
                    return true;
                }
            }
        }
        float mira = c.yaw + 180F; // de frente al golem
        m.setPos(pos.x, pos.y, pos.z);
        m.setYRot(mira);
        m.setYBodyRot(mira);
        m.setYHeadRot(mira);
        m.setDeltaMovement(Vec3.ZERO);
        m.resetFallDistance();
        return false;
    }

    /** El niño se ríe (más fuerte cuando lo cachan). */
    private static void risa(ServerLevel l, Mob m, boolean cachado) {
        l.playSound(null, m.blockPosition(), cachado ? SoundEvents.VILLAGER_CELEBRATE : SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL,
                cachado ? 0.6F : 0.7F, 1.7F + l.getRandom().nextFloat() * 0.3F);
        if (cachado && l.getRandom().nextInt(2) == 0) {
            l.sendParticles(ParticleTypes.HEART, m.getX(), m.getY() + m.getBbHeight() + 0.2, m.getZ(), 1, 0.15, 0.1, 0.15, 0.0);
        }
    }

    /** ¡Arriba! (cuando no hay espacio para cargarlo) El golem levanta los brazos y el niño sale volando poquito (y se ríe). */
    public static void lanzar(IronGolem g, Mob nino) {
        ServerLevel l = (ServerLevel) g.level();
        l.broadcastEntityEvent(g, (byte) 4); // la animación de los brazos del golem
        double dx = nino.getX() - g.getX(), dz = nino.getZ() - g.getZ(), n = Math.max(0.3, Math.sqrt(dx * dx + dz * dz));
        nino.setDeltaMovement(dx / n * 0.08, 0.62, dz / n * 0.08);
        nino.resetFallDistance();
        l.playSound(null, nino.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 0.8F, 1.75F + l.getRandom().nextFloat() * 0.25F);
        l.sendParticles(ParticleTypes.HAPPY_VILLAGER, nino.getX(), nino.getY() + 0.5, nino.getZ(), 6, 0.3, 0.3, 0.3, 0.0);
        if (l.getRandom().nextInt(3) == 0) {
            l.sendParticles(ParticleTypes.HEART, nino.getX(), nino.getY() + 1.2, nino.getZ(), 1, 0.2, 0.1, 0.2, 0.0);
        }
        lanzados++;
    }

    // ------------------------------------------------------------------ las flores

    /** El golem le ofrece una flor a un jugador (la tiene en la mano ~20 segundos). */
    public static void ofrecer(IronGolem g, ServerPlayer p) {
        if (!Config.golemFlores || g.getTarget() == p) {
            return;
        }
        long ahora = g.level().getGameTime();
        g.offerFlower(true);
        OFERTAS.put(g.getUUID(), new Oferta(p.getUUID(), ahora, ahora + 400));
        g.getNavigation().stop();
        g.getLookControl().setLookAt(p, 30F, 30F);
    }

    private static void ofertas(ServerLevel l, long ahora) {
        for (Iterator<Map.Entry<UUID, Oferta>> it = OFERTAS.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next();
            Entity ge = l.getEntity(en.getKey());
            if (ge == null) {
                continue;
            }
            Oferta o = en.getValue();
            if (!(ge instanceof IronGolem g) || !g.isAlive() || ahora > o.hasta || g.getOfferFlowerTick() == 0) {
                it.remove();
                continue;
            }
            g.getNavigation().stop();
            Player p = l.getPlayerByUUID(o.jugador);
            if (p != null && p.distanceToSqr(g) < 16 * 16) {
                g.getLookControl().setLookAt(p, 30F, 30F);
            }
        }
        // si nadie toma la flor (la de un jugador después de 10 segundos, o la que Minecraft le da a un aldeano), viene un niño por ella
        if ((ahora / 5) % 4 != 0) {
            return;
        }
        for (Entity e : l.getEntities(Tipos.IRON_GOLEM, Entity::isAlive)) {
            if (!(e instanceof IronGolem g) || g.getOfferFlowerTick() <= 0) {
                continue;
            }
            Oferta o = OFERTAS.get(g.getUUID());
            if (o != null && ahora - o.desde < 200) {
                continue;
            }
            Mob nino = null;
            for (Mob m : l.getEntitiesOfClass(Mob.class, g.getBoundingBox().inflate(8, 3, 8), Golem::libre)) {
                if (m.getItemBySlot(EquipmentSlot.MAINHAND).isEmpty() && (nino == null || m.distanceToSqr(g) < nino.distanceToSqr(g))) {
                    nino = m;
                }
            }
            if (nino == null) {
                continue;
            }
            if (nino.distanceToSqr(g) < 2.2 * 2.2) {
                tomarNino(g, nino);
            } else {
                Cerebro.ir(nino, g, 0.6F, 1);
            }
        }
    }

    /** Un niño toma la flor del golem: la trae en las manos un minuto. */
    public static void tomarNino(IronGolem g, Mob nino) {
        ServerLevel l = (ServerLevel) g.level();
        g.offerFlower(false);
        OFERTAS.remove(g.getUUID());
        nino.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.POPPY));
        CON_FLOR.put(nino.getUUID(), l.getGameTime() + 1200);
        Cerebro.soltar(nino);
        l.sendParticles(ParticleTypes.HEART, nino.getX(), nino.getY() + 1.1, nino.getZ(), 3, 0.25, 0.15, 0.25, 0.0);
        l.playSound(null, nino.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 0.7F, 1.9F);
        Globos.decirTal(nino, 40, "♥");
        floresNinos++;
    }

    /** Clic derecho al golem: si está ofreciendo una flor, la tomas. Con un lingote de hierro (si está lastimado), te la ofrece después. */
    static boolean clic(Player p, Entity target, InteractionHand hand) {
        if (!(target instanceof IronGolem g) || hand != InteractionHand.MAIN_HAND) {
            return false;
        }
        if (g.getOfferFlowerTick() > 0 && Config.golemFlores) {
            if (!p.level().isClientSide()) {
                tomar(p, g);
            }
            return true;
        }
        if (!p.level().isClientSide() && p instanceof ServerPlayer sp && p.getMainHandItem().is(Items.IRON_INGOT) && g.getHealth() < g.getMaxHealth()) {
            UUID id = g.getUUID();
            Tareas.en(40, () -> {
                if (((ServerLevel) sp.level()).getEntity(id) instanceof IronGolem g2 && g2.isAlive() && sp.isAlive() && sp.distanceToSqr(g2) < 12 * 12) {
                    ofrecer(g2, sp);
                }
            });
        }
        return false; // (el lingote lo usa Minecraft para repararlo)
    }

    /** El jugador toma la flor que le ofrece el golem. */
    public static void tomar(Player p, IronGolem g) {
        ServerLevel l = (ServerLevel) g.level();
        g.offerFlower(false);
        OFERTAS.remove(g.getUUID());
        Plat.give(p, new ItemStack(Items.POPPY));
        l.sendParticles(ParticleTypes.HEART, g.getX(), g.getY() + g.getBbHeight() * 0.8, g.getZ(), 4, 0.4, 0.2, 0.4, 0.0);
        l.playSound(null, g.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1.0F, 1.2F);
        l.playSound(null, p.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.5F, 1.4F);
        Plat.msg(p, Component.translatable(AldeanosVivos.MODID + ".golem.flor").withStyle(ChatFormatting.LIGHT_PURPLE), true);
        flores++;
    }
}
