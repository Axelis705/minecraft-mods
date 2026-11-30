package com.coleccionista.hotel;

import com.coleccionista.Coleccionista;
import com.coleccionista.evento.Complejo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Las trampas que quitan vida pero no matan (30-nov-2026, Axelis: "que vayas pasando y algo se te caiga; que dé tiempo de reaccionar e
 * irte para atrás, pero no hacia adelante"). Cada una ocupa un tramo de pasillo de 4 de largo por 3 de ancho; se dispara cuando alguien
 * lo pisa (una vez por partida):
 * <ul>
 *     <li><b>El techo que se viene abajo</b> (pisos nones; el plafón se ve agrietado): cruje y suelta polvo un instante, y se desploma todo
 *     el tramo de una vez. Hasta 6 de daño (tres corazones), lentitud un rato, y quedan escombros y el hoyo en el techo.</li>
 *     <li><b>La tubería que revienta</b> (pisos pares; un tubo corre por el techo del tramo): silba y escupe un chorrito, y luego todo el
 *     tramo se llena de vapor hirviendo dos segundos y medio: 2 de daño cada medio segundo a quien esté adentro.</li>
 * </ul>
 * Nunca dejan a nadie con menos de medio corazón. Al pisar la orilla del tramo, un paso atrás salva; cruzarlo, no.
 */
public final class Trampas {
    private static final Random R = new Random();
    /** Ticks de aviso antes de que caiga el techo y antes de que reviente el vapor; cuánto dura el vapor. */
    public static int AVISO_TECHO = 9, AVISO_VAPOR = 10, DURA_VAPOR = 50;
    public static float DANIO_TECHO = 6F, DANIO_VAPOR = 2F;

    private record Zona(String clave, boolean techo, BlockPos a, BlockPos b) {
        AABB caja() {
            return new AABB(a.getX(), a.getY(), a.getZ(), b.getX() + 1, a.getY() + 3, b.getZ() + 1);
        }
    }

    private static List<Zona> zonas;
    private static final Map<String, Long> disparo = new HashMap<>();
    private static final Set<String> hechas = new HashSet<>();
    /** Lo que cambiaron (el techo que cayó, los escombros) para dejarlo igual al reiniciar. */
    private static final Map<BlockPos, BlockState> cambiados = new LinkedHashMap<>();
    /** Dónde (para dejarlo igual si se apaga el servidor a media partida). */
    private static ServerLevel donde;
    /** Cuántas se dispararon (para la prueba). */
    public static int hechos;

    private Trampas() {
    }

    private static List<Zona> zonas(MinecraftServer s) {
        if (zonas == null) {
            List<Zona> l = new ArrayList<>();
            for (String tipo : new String[] {"techo", "vapor"}) {
                for (int k = 0; k < 64; k++) {
                    String c = "hotel." + tipo + "." + k;
                    BlockPos a = Complejo.pos(s, c), b = Complejo.pos(s, c + ".b");
                    if (a == null || b == null) {
                        break;
                    }
                    l.add(new Zona(c, tipo.equals("techo"), a, b));
                }
            }
            zonas = l;
        }
        return zonas;
    }

    /** Cada tick del juego del hotel, con los que siguen adentro. */
    static void tick(MinecraftServer s, ServerLevel l, long now, List<Entity> adentro) {
        donde = l;
        for (Zona z : zonas(s)) {
            if (hechas.contains(z.clave())) {
                continue;
            }
            Long t0 = disparo.get(z.clave());
            AABB caja = z.caja();
            if (t0 == null) {
                for (Entity e : adentro) {
                    if (e.getBoundingBox().intersects(caja)) {
                        disparo.put(z.clave(), now);
                        avisar(l, z);
                        Coleccionista.LOGGER.info("COLECCIONISTA_HOTEL trampa {} pisa {}", z.clave(), e.getName().getString());
                        break;
                    }
                }
                // la tubería, de vez en cuando, suelta un hilito de vapor (para el que se fija)
                if (!z.techo() && now % 70 == 0) {
                    BlockPos c = BlockPos.containing(caja.getCenter());
                    l.sendParticles(ParticleTypes.POOF, c.getX() + 0.5, z.a().getY() + 2.8, c.getZ() + 0.5, 2, 0.4, 0.05, 0.4, 0.01);
                }
                continue;
            }
            long dt = now - t0;
            if (z.techo()) {
                techo(l, z, caja, dt);
            } else {
                vapor(l, z, caja, dt);
            }
        }
    }

    private static void avisar(ServerLevel l, Zona z) {
        BlockPos c = BlockPos.containing(z.caja().getCenter());
        if (z.techo()) {
            l.playSound(null, c.above(2), SoundEvents.SCAFFOLDING_BREAK, SoundSource.BLOCKS, 1.6F, 0.5F);
            l.playSound(null, c.above(2), SoundEvents.GRAVEL_BREAK, SoundSource.BLOCKS, 1.4F, 0.6F);
        } else {
            l.playSound(null, c.above(2), SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1.4F, 1.6F);
            l.playSound(null, c.above(2), SoundEvents.CHAIN_HIT, SoundSource.BLOCKS, 1F, 0.5F);
        }
    }

    private static void techo(ServerLevel l, Zona z, AABB caja, long dt) {
        int y0 = z.a().getY() - 1;
        if (dt < AVISO_TECHO) {
            // el polvo que se cuela por las grietas
            if (dt % 2 == 0) {
                BlockParticleOption polvo = new BlockParticleOption(ParticleTypes.FALLING_DUST, net.minecraft.world.level.block.Blocks.GRAVEL.defaultBlockState());
                l.sendParticles(polvo, caja.getCenter().x, y0 + 4.9, caja.getCenter().z, 14, 1.4, 0.05, 1.4, 0);
            }
            return;
        }
        if (dt == AVISO_TECHO) {
            // se desploma todo el tramo: cada pedazo del plafón cae (rápido) y no se queda puesto (se deshace al pegar)
            for (int x = z.a().getX(); x <= z.b().getX(); x++) {
                for (int zz = z.a().getZ(); zz <= z.b().getZ(); zz++) {
                    BlockPos q = new BlockPos(x, y0 + 5, zz);
                    BlockState st = l.getBlockState(q);
                    if (st.isAir()) {
                        continue;
                    }
                    cambiados.putIfAbsent(q, st);
                    FallingBlockEntity f = FallingBlockEntity.fall(l, q, Complejo.estado(Coleccionista.MODID + ":yeso"));
                    f.disableDrop();
                    f.dropItem = false;
                    f.setDeltaMovement(0, -0.9 - R.nextFloat() * 0.2, 0);
                }
            }
            l.playSound(null, BlockPos.containing(caja.getCenter()).above(2), SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 1.6F, 0.5F);
            return;
        }
        if (dt == AVISO_TECHO + 4) {
            hechas.add(z.clave());
            hechos++;
            BlockPos c = BlockPos.containing(caja.getCenter());
            l.playSound(null, c, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.7F, 0.55F);
            l.playSound(null, c, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 1.6F, 0.6F);
            l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Complejo.estado(Coleccionista.MODID + ":yeso")), caja.getCenter().x,
                    y0 + 1.3, caja.getCenter().z, 80, 1.4, 0.3, 1.4, 0.1);
            l.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, caja.getCenter().x, y0 + 1.5, caja.getCenter().z, 12, 1.2, 0.4, 1.2, 0.01);
            for (Entity e : l.getEntities((Entity) null, caja, x -> x instanceof LivingEntity)) {
                pegar(e, l.damageSources().fallingBlock(null), DANIO_TECHO);
                if (e instanceof LivingEntity le) {
                    le.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 1, false, false));
                }
            }
            // los escombros: losas de tablón tiradas en algunas casillas (se pasa por encima)
            for (int i = 0; i < 4; i++) {
                BlockPos q = new BlockPos(z.a().getX() + R.nextInt(z.b().getX() - z.a().getX() + 1), y0 + 1,
                        z.a().getZ() + R.nextInt(z.b().getZ() - z.a().getZ() + 1));
                if (l.getBlockState(q).isAir()) {
                    cambiados.putIfAbsent(q, l.getBlockState(q));
                    l.setBlock(q, Complejo.estado(Coleccionista.MODID + ":losa_tablon[type=bottom]"), 2);
                }
            }
        }
    }

    private static void vapor(ServerLevel l, Zona z, AABB caja, long dt) {
        int y0 = z.a().getY() - 1;
        double cx = caja.getCenter().x, cz = caja.getCenter().z;
        double ax = (caja.getXsize() - 1) / 2, az = (caja.getZsize() - 1) / 2;
        if (dt < AVISO_VAPOR) {
            if (dt % 3 == 0) {
                l.sendParticles(ParticleTypes.CLOUD, cx, y0 + 4.2, cz, 3, 0.2, 0.05, 0.2, 0.02);
            }
            return;
        }
        if (dt == AVISO_VAPOR) {
            l.playSound(null, BlockPos.containing(caja.getCenter()), SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 1.8F, 0.7F);
            l.playSound(null, BlockPos.containing(caja.getCenter()), SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.5F, 0.5F);
        }
        if (dt < AVISO_VAPOR + DURA_VAPOR) {
            l.sendParticles(ParticleTypes.CLOUD, cx, y0 + 2.2, cz, 22, ax, 1.0, az, 0.06);
            if (dt % 4 == 0) {
                l.sendParticles(ParticleTypes.POOF, cx, y0 + 1.5, cz, 10, ax, 0.6, az, 0.03);
            }
            if ((dt - AVISO_VAPOR) % 10 == 0) {
                l.playSound(null, BlockPos.containing(caja.getCenter()), SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1.2F, 0.8F + R.nextFloat() * 0.3F);
                for (Entity e : l.getEntities((Entity) null, caja, x -> x instanceof LivingEntity)) {
                    pegar(e, l.damageSources().hotFloor(), DANIO_VAPOR);
                }
            }
            return;
        }
        hechas.add(z.clave());
        hechos++;
    }

    /** Le quita vida sin matarlo (deja al menos medio corazón). */
    private static void pegar(Entity e, DamageSource src, float cuanto) {
        if (!(e instanceof LivingEntity le) || e instanceof Botones || e instanceof Rata) {
            return;
        }
        float d = Math.min(cuanto, le.getHealth() - 1F);
        if (d > 0) {
            le.hurt(src, d);
        }
    }

    /** Al preparar o limpiar el hotel: el techo y el piso como estaban, y todas listas otra vez. */
    static void reiniciar(ServerLevel l) {
        for (Map.Entry<BlockPos, BlockState> e : cambiados.entrySet()) {
            l.setBlock(e.getKey(), e.getValue(), 2);
        }
        cambiados.clear();
        disparo.clear();
        hechas.clear();
        zonas = null;
    }

    /** Si se apaga el servidor a media partida, que no se guarden los hoyos del techo. */
    public static void alApagar() {
        if (donde != null) {
            reiniciar(donde);
            donde = null;
        }
    }
}
