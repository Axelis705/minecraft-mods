package com.aldeanosvivos;

import com.aldeanosvivos.plat.Tipos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Mirar el horizonte: de vez en cuando (y sobre todo al atardecer) un aldeano busca una orilla con vista (un barranco, el borde de una
 * pared, la orilla de un río o del pozo), camina hasta ahí y se sienta en el borde con las piernas colgando hacia afuera, mirando lejos.
 * Si cerca no hay orillas (una aldea en el llano), al atardecer se sienta en el pasto con las piernas estiradas, de frente al sol que se
 * pone. Si hay otro aldeano sentado cerca, prefiere sentarse junto a él. Se levanta cuando se hace de noche, llueve o lo lastiman.
 */
public final class Horizonte {
    /**
     * Un lugar para sentarse: dónde se para (el aire encima del borde, o el pasto) y hacia dónde mira (donde está la caída, o el sol).
     * {@code suelo}: en el piso, con las piernas estiradas (no en una orilla).
     */
    public record Lugar(BlockPos pie, Direction dir, boolean suelo) {
        public Lugar(BlockPos pie, Direction dir) {
            this(pie, dir, false);
        }
    }

    /** El rato de la tarde en que se sientan a ver el atardecer (ticks del día): desde que el sol baja hasta que se pone. */
    static final long DESDE = 10500, HASTA = 12200;

    private record Ida(Lugar lugar, long hasta, long sentarHasta) {
    }

    private static final Map<UUID, Ida> CAMINANDO = new HashMap<>();
    /** Para las pruebas: cuántos se han sentado y cuántos se han levantado. */
    public static int sentados, levantados;

    private Horizonte() {
    }

    static void limpiar() {
        CAMINANDO.clear();
    }

    /** ¿Está sentado mirando el horizonte (o yendo a sentarse)? */
    public static boolean ocupado(Entity e) {
        return e.getVehicle() instanceof Asiento || CAMINANDO.containsKey(e.getUUID());
    }

    /** Cada segundo: algunos aldeanos deciden ir a sentarse; los que van caminando, si ya llegaron, se sientan. */
    static void tick(ServerLevel l) {
        caminantes(l);
        if (Pruebas.activa || !Config.horizonte || l.isRaining()) {
            return;
        }
        long t = Hora.delDia(l);
        boolean tarde = t >= DESDE && t < HASTA;
        boolean dia = t >= 1000 && t < DESDE;
        if (!tarde && !dia) {
            return;
        }
        RandomSource r = l.getRandom();
        for (Entity e : l.getEntities(Tipos.VILLAGER, Entity::isAlive)) {
            if (!(e instanceof Mob v) || !libre(v)) {
                continue;
            }
            float prob = tarde ? 0.06F : 0.0015F;
            if (v.isBaby()) {
                prob *= 0.35F;
            }
            if (r.nextFloat() >= prob) {
                continue;
            }
            Lugar lugar = buscar(l, v, tarde);
            if (lugar == null || lugar.suelo() && (!tarde || r.nextInt(3) == 0)) {
                continue; // (en el pasto solo al atardecer, y no todos: unos se van a su casa)
            }
            long ahora = l.getGameTime();
            long fin = tarde ? ahora + (Hora.NOCHE - t) : ahora + 900 + r.nextInt(900);
            ir(v, lugar, fin);
        }
    }

    /** ¿Puede ir a sentarse? (no está ocupado en otra cosa) */
    static boolean libre(Mob v) {
        return !v.isPassenger() && !v.isVehicle() && !v.isSleeping() && v.onGround() && !v.isInWater() && v.hurtTime == 0
                && !CAMINANDO.containsKey(v.getUUID()) && !Escondidas.jugando(v) && !Golem.jugando(v)
                && !(v instanceof net.minecraft.world.item.trading.Merchant m && m.getTradingPlayer() != null);
    }

    public static void ir(Mob v, Lugar lugar, long sentarHasta) {
        CAMINANDO.put(v.getUUID(), new Ida(lugar, v.level().getGameTime() + 600, sentarHasta));
        Cerebro.ir(v, lugar.pie(), 0.5F, 0);
    }

    private static void caminantes(ServerLevel l) {
        long ahora = l.getGameTime();
        for (Iterator<Map.Entry<UUID, Ida>> it = CAMINANDO.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next();
            Entity e = l.getEntity(en.getKey());
            if (e == null) {
                continue; // (puede estar en otra dimensión: se revisa cuando toque la suya)
            }
            Ida ida = en.getValue();
            if (!(e instanceof Mob v) || !e.isAlive() || ahora > ida.hasta || v.hurtTime > 0 || v.isSleeping()) {
                it.remove();
                if (e instanceof Mob v2) {
                    Cerebro.soltar(v2);
                }
                continue;
            }
            if (Cerebro.llego(v, ida.lugar.pie(), 0.75) && v.onGround()) {
                it.remove();
                if (!libreSitio(l, ida.lugar) || !sentar(v, ida.lugar, ida.sentarHasta)) {
                    Cerebro.soltar(v);
                }
            } else {
                Cerebro.ir(v, ida.lugar.pie(), 0.5F, 0);
            }
        }
    }

    // ------------------------------------------------------------------ buscar una orilla

    public static Lugar buscar(ServerLevel l, Mob v, boolean tarde) {
        BlockPos c = v.blockPosition();
        java.util.List<Lugar> lugares = new java.util.ArrayList<>();
        java.util.List<Double> puntajes = new java.util.ArrayList<>();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        // se revisa todo alrededor (10 bloques a la redonda, 5 arriba y abajo): solo pasa cuando un aldeano decide ir a sentarse
        for (int dx = -10; dx <= 10; dx++) {
            for (int dz = -10; dz <= 10; dz++) {
                for (int dy = 5; dy >= -5; dy--) {
                    p.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz);
                    if (!pasable(l, p) || !pasable(l, p.above()) || !piso(l, p.below()) || !l.getFluidState(p).isEmpty()) {
                        continue;
                    }
                    for (Direction d : Direction.Plane.HORIZONTAL) {
                        double pts = puntos(l, p, d, tarde);
                        if (pts <= 3.0) {
                            continue;
                        }
                        pts -= Math.sqrt(dx * dx + dz * dz) * 0.12 + Math.abs(dy) * 0.2 + l.getRandom().nextDouble() * 0.5;
                        Lugar lu = new Lugar(p.immutable(), d);
                        if (pts > 3.0 && libreSitio(l, lu)) {
                            agregar(lugares, puntajes, lu, pts);
                        }
                    }
                }
            }
        }
        // las mejores orillas a las que sí puede llegar caminando (una en lo alto de un barranco puede no tener camino)
        Lugar orilla = elegir(v, lugares);
        return orilla != null ? orilla : pasto(l, v, tarde);
    }

    /** Guarda el lugar entre los 4 mejores (de mayor a menor puntaje). */
    private static void agregar(java.util.List<Lugar> lugares, java.util.List<Double> puntajes, Lugar lu, double pts) {
        int i = 0;
        while (i < puntajes.size() && puntajes.get(i) >= pts) {
            i++;
        }
        if (i >= 4) {
            return;
        }
        lugares.add(i, lu);
        puntajes.add(i, pts);
        if (lugares.size() > 4) {
            lugares.remove(4);
            puntajes.remove(4);
        }
    }

    /** El primero de la lista al que puede llegar caminando. */
    private static Lugar elegir(Mob v, java.util.List<Lugar> lugares) {
        for (Lugar lu : lugares) {
            if (!v.onGround()) {
                return lu; // (sin piso no se puede calcular el camino; se intenta igual)
            }
            if (v.blockPosition().equals(lu.pie())) {
                return lu;
            }
            Path path = v.getNavigation().createPath(lu.pie(), 0);
            if (path != null && path.canReach()) {
                return lu;
            }
        }
        return null;
    }

    /**
     * Sin orillas cerca: un lugar en el pasto, al aire libre y con la vista abierta hacia donde mira (al atardecer, al poniente), con
     * espacio enfrente para estirar las piernas.
     */
    public static Lugar pasto(ServerLevel l, Mob v, boolean tarde) {
        BlockPos c = v.blockPosition();
        java.util.List<Lugar> lugares = new java.util.ArrayList<>();
        java.util.List<Double> puntajes = new java.util.ArrayList<>();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                for (int dy = 2; dy >= -2; dy--) {
                    p.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz);
                    if (!despejado(l, p) || !pasable(l, p.above()) || !piso(l, p.below()) || !l.canSeeSky(p.above())) {
                        continue;
                    }
                    for (Direction d : Direction.Plane.HORIZONTAL) {
                        if (tarde && d != Direction.WEST) {
                            continue;
                        }
                        BlockPos f = p.relative(d);
                        if (!despejado(l, f) || !piso(l, f.below())) {
                            continue; // enfrente, donde van las piernas, tiene que haber piso libre
                        }
                        int vista = 0;
                        for (int k = 1; k <= 10 && pasable(l, p.relative(d, k).above()); k++) {
                            vista++;
                        }
                        if (vista < 7) {
                            continue;
                        }
                        double pts = vista * 0.45 - Math.sqrt(dx * dx + dz * dz) * 0.15 - Math.abs(dy) * 0.3 + l.getRandom().nextDouble() * 0.5;
                        if (!l.getEntitiesOfClass(Asiento.class, new AABB(p).inflate(3, 1, 3)).isEmpty()) {
                            pts += 1.5; // junto a otro que ya está mirando
                        }
                        Lugar lu = new Lugar(p.immutable(), d, true);
                        if (libreSitio(l, lu)) {
                            agregar(lugares, puntajes, lu, pts);
                        }
                    }
                }
            }
        }
        return elegir(v, lugares);
    }

    /** Qué tan buena es la orilla: la caída (o el agua) enfrente, la vista abierta, el cielo, el poniente al atardecer, compañía. */
    static double puntos(Level l, BlockPos p, Direction d, boolean tarde) {
        BlockPos f = p.relative(d);
        if (!pasable(l, f) || !pasable(l, f.above()) || l.getFluidState(f).is(FluidTags.WATER)) {
            return 0;
        }
        BlockPos abajo = f.below();
        if (l.getFluidState(abajo).is(FluidTags.LAVA) || !pasable(l, abajo) && !l.getFluidState(abajo).is(FluidTags.WATER)) {
            return 0; // enfrente, abajo, tiene que haber aire o agua (ahí cuelgan las piernas)
        }
        int caida = 0;
        boolean agua = false;
        for (int k = 1; k <= 8; k++) {
            BlockPos q = f.below(k);
            if (l.getFluidState(q).is(FluidTags.WATER)) {
                agua = true;
                break;
            }
            if (!pasable(l, q) || l.getFluidState(q).is(FluidTags.LAVA)) {
                break;
            }
            caida++;
        }
        if (caida < 1 && !agua) {
            return 0;
        }
        int vista = 0;
        for (int k = 1; k <= 10 && pasable(l, p.relative(d, k).above()); k++) {
            vista++;
        }
        double pts = Math.min(caida, 6) + (agua ? 3 : 0) + vista * 0.45;
        if (!l.canSeeSky(p.above())) {
            pts -= 3;
        }
        if (tarde && d == Direction.WEST) {
            pts += 4; // de frente al sol que se pone
        }
        if (!l.getEntitiesOfClass(Asiento.class, new AABB(p).inflate(3, 1, 3)).isEmpty()) {
            pts += 2; // junto a otro que ya está mirando
        }
        return pts;
    }

    /** Aire o pasto bajito (algo que se quita con solo poner un bloque): ahí se puede sentar. Nunca en un cultivo ni en el agua. */
    static boolean despejado(Level l, BlockPos p) {
        var st = l.getBlockState(p);
        return st.isAir() || st.canBeReplaced() && st.getFluidState().isEmpty();
    }

    static boolean pasable(Level l, BlockPos p) {
        return l.getBlockState(p).getCollisionShape(l, p).isEmpty();
    }

    static boolean piso(Level l, BlockPos p) {
        return l.getBlockState(p).isFaceSturdy(l, p, Direction.UP);
    }

    /** Que no haya nadie sentado ya en ese mismo lugar. */
    private static boolean libreSitio(Level l, Lugar lu) {
        for (Asiento a : l.getEntitiesOfClass(Asiento.class, new AABB(lu.pie()).inflate(1.5))) {
            if (lu.pie().equals(a.sitio())) {
                return false;
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ sentarse y levantarse

    /** Lo sienta en la orilla, con las piernas colgando del lado de la caída. */
    public static boolean sentar(Mob v, Lugar lugar, long hasta) {
        if (!(v.level() instanceof ServerLevel l)) {
            return false;
        }
        Direction d = lugar.dir();
        float yaw = d.toYRot();
        // el aldeano mide 0.9375 de su modelo: la cadera queda a 12 de 16 px sobre los pies (el bebé, a la mitad). En la orilla, la
        // cadera queda justo en el borde (medio cuerpo sobre el bloque) y las piernas cuelgan hacia afuera; en el pasto, las piernas van
        // estiradas sobre el piso (la cadera, a medio grueso de pierna del suelo) y el cuerpo un poquito atrás, para que quepan.
        double esc = 0.9375 * (v.isBaby() ? 0.5 : 1.0);
        double cadera = 0.75 * esc;
        double adelante = lugar.suelo() ? -0.15 : 0.5 + BORDE * esc;
        double x = lugar.pie().getX() + 0.5 + d.getStepX() * adelante;
        double z = lugar.pie().getZ() + 0.5 + d.getStepZ() * adelante;
        double y = lugar.pie().getY() - cadera + (lugar.suelo() ? PIERNA * esc : 0.03);
        Cerebro.quieto(v);
        Asiento a = new Asiento(Registro.ASIENTO.get(), l);
        a.preparar(lugar.pie(), yaw, hasta);
        a.moveTo(x, y, z, yaw, 0);
        l.addFreshEntity(a);
        //#if MC >= 26.1
        //$$ boolean ok = v.startRiding(a, true, true);
        //#else
        boolean ok = v.startRiding(a, true);
        //#endif
        if (!ok) {
            a.discard();
            return false;
        }
        // cada versión monta un poquito distinto: se acomoda el asiento para que el aldeano quede justo donde debe
        a.positionRider(v);
        a.setPos(a.getX() + (x - v.getX()), a.getY() + (y - v.getY()), a.getZ() + (z - v.getZ()));
        a.positionRider(v);
        girar(v, yaw);
        Cerebro.mirar(v, lejos(v, d));
        sentados++;
        return true;
    }

    /** Cuánto queda la cadera más allá del borde, y medio grueso de pierna (en bloques, para un aldeano de tamaño 1). */
    public static final double BORDE = 0.06, PIERNA = 0.125;

    private static Vec3 lejos(Mob v, Direction d) {
        return v.getEyePosition().add(d.getStepX() * 40, 3, d.getStepZ() * 40);
    }

    private static void girar(Mob v, float yaw) {
        v.setYRot(yaw);
        v.setYBodyRot(yaw);
        v.setYHeadRot(yaw);
    }

    /** Cada tick mientras está sentado (desde su asiento). */
    static void sentado(Asiento a, Mob v) {
        ServerLevel l = (ServerLevel) a.level();
        long ahora = l.getGameTime();
        v.setYBodyRot(a.mira());
        if (a.tickCount % 40 == 0) {
            Cerebro.quieto(v);
            Cerebro.mirar(v, lejos(v, Direction.fromYRot(a.mira())));
        }
        boolean noche = !Hora.deDia(l) || Hora.delDia(l) >= Hora.NOCHE;
        if (ahora >= a.hasta() || l.isRaining() || v.hurtTime > 0 || noche || !piso(l, a.sitio().below()) || Golem.enBrazos(v)) {
            levantar(a, v);
            return;
        }
        // de vez en cuando tararea algo (notas) o suspira
        if (a.tickCount % 120 == 60 && l.getRandom().nextInt(3) == 0) {
            if (!v.isBaby()) {
                l.sendParticles(ParticleTypes.NOTE, v.getX(), v.getY() + v.getBbHeight() + 0.3, v.getZ(), 1, 0.2, 0.05, 0.2, l.getRandom().nextFloat());
            }
            l.playSound(null, v.blockPosition(), SoundEvents.VILLAGER_AMBIENT, SoundSource.NEUTRAL, 0.35F, v.isBaby() ? 1.5F : 0.85F);
        }
    }

    /** Se levanta y queda parado en la orilla (no del lado de la caída), mirando hacia tierra. */
    public static void levantar(Asiento a, Mob v) {
        v.stopRiding();
        a.discard();
        BlockPos s = a.sitio();
        if (s != null) {
            v.moveTo(s.getX() + 0.5, s.getY(), s.getZ() + 0.5, a.mira() + 180F, 0);
        }
        Cerebro.soltar(v);
        levantados++;
    }

    /** Para las pruebas: levanta a este aldeano si está sentado. */
    public static void levantar(Mob v) {
        if (v.getVehicle() instanceof Asiento a) {
            levantar(a, v);
        }
    }
}
