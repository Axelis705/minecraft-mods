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
 * pared, la orilla de un río o del pozo), camina hasta ahí y se sienta con las piernas colgando hacia afuera, mirando lejos. Si hay
 * otro aldeano sentado cerca, prefiere sentarse junto a él. Se levanta cuando se hace de noche, llueve o lo lastiman.
 */
public final class Horizonte {
    /** Una orilla: dónde se para (el aire encima del borde) y hacia dónde mira (donde está la caída). */
    public record Lugar(BlockPos pie, Direction dir) {
    }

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
        boolean tarde = t >= Hora.TARDE && t < Hora.NOCHE - 400;
        boolean dia = t >= 1000 && t < Hora.TARDE;
        if (!tarde && !dia) {
            return;
        }
        RandomSource r = l.getRandom();
        for (Entity e : l.getEntities(Tipos.VILLAGER, Entity::isAlive)) {
            if (!(e instanceof Mob v) || !libre(v)) {
                continue;
            }
            float prob = tarde ? 0.05F : 0.0015F;
            if (v.isBaby()) {
                prob *= 0.35F;
            }
            if (r.nextFloat() >= prob) {
                continue;
            }
            Lugar lugar = buscar(l, v, tarde);
            if (lugar == null) {
                continue;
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
        Lugar mejor = null;
        double mejorP = 3.0;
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
                        if (pts <= mejorP) {
                            continue;
                        }
                        pts -= Math.sqrt(dx * dx + dz * dz) * 0.12 + Math.abs(dy) * 0.2 + l.getRandom().nextDouble() * 0.5;
                        Lugar lu = new Lugar(p.immutable(), d);
                        if (pts > mejorP && libreSitio(l, lu)) {
                            mejorP = pts;
                            mejor = lu;
                        }
                    }
                }
            }
        }
        if (mejor == null) {
            return null;
        }
        if (!v.onGround()) {
            return mejor; // (sin piso no se puede calcular el camino; se intenta igual)
        }
        Path path = v.getNavigation().createPath(mejor.pie(), 0);
        return path != null && path.canReach() ? mejor : null;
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
        // el aldeano mide 0.9375 de su modelo: la cadera queda a 12 de 16 px sobre los pies (el bebé, a la mitad)
        double cadera = 0.75 * 0.9375 * (v.isBaby() ? 0.5 : 1.0);
        double borde = v.isBaby() ? 0.09 : 0.15;
        double x = lugar.pie().getX() + 0.5 + d.getStepX() * (0.5 + borde);
        double z = lugar.pie().getZ() + 0.5 + d.getStepZ() * (0.5 + borde);
        double y = lugar.pie().getY() - cadera + 0.03;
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
        if (ahora >= a.hasta() || l.isRaining() || v.hurtTime > 0 || noche || !piso(l, a.sitio().below())) {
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
