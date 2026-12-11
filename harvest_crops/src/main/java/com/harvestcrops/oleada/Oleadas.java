package com.harvestcrops.oleada;

import com.axeliscore.plat.Plat;
import com.harvestcrops.enemigo.Cuervo;
import com.harvestcrops.enemigo.Enemigo;
import com.harvestcrops.enemigo.Plaga;
import com.harvestcrops.granja.Granja;
import com.harvestcrops.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

/**
 * Qué trae cada oleada: cuántos enemigos (más con más jugadores en la zona y en cada temporada), de qué tipos (aparecen nuevos conforme
 * avanza la temporada) y cada cuánto salen. Las rondas 5 y 10 son de jefe.
 */
public final class Oleadas {
    public static final int RONDAS = 10;
    /** Qué tan lejos de la orilla de la zona salen los cuervos (bloques). */
    public static final int LEJOS = 14;
    /** Tipos (posiciones en la cola). REY: jefe de la oleada 5; ESPANTAJO: jefe de la 10 (sale de la tierra en el centro). */
    public static final int COMUN = 0, CUERVITO = 1, LADRON = 2, BLINDADO = 3, REY = 4, ESPANTAJO = 5;

    private Oleadas() {
    }

    public static boolean esJefe(int oleada) {
        return oleada == 5 || oleada == 10;
    }

    /** Tiempo máximo de una oleada (ticks): después los que queden se van. */
    public static int limite(Granja g) {
        return (150 + 22 * g.oleada + (esJefe(g.oleada) ? 240 : 0)) * 20;
    }

    /** Cuántos pueden estar volando a la vez (los demás esperan su turno): más en las oleadas de más adelante. */
    public static int alMismoTiempo(Granja g) {
        return Math.min(40, 14 + 2 * g.oleada + 4 * (Math.max(1, g.jugadoresAhora) - 1));
    }

    /** Cuánta vida más traen (por jugadores en la zona, por la ronda y por las temporadas terminadas). */
    public static float multVida(Granja g) {
        int n = Math.max(1, g.jugadoresAhora);
        return (1 + 0.6F * (n - 1)) * (1 + 0.2F * (g.oleada - 1)) * (1 + 0.3F * g.temporadas);
    }

    /** Arma la cola de la oleada. */
    public static void preparar(ServerLevel l, Granja g) {
        g.cola.clear();
        int n = Math.max(1, g.jugadoresAhora);
        int o = g.oleada;
        float k = (1 + 0.45F * (n - 1)) * (1 + 0.2F * g.temporadas);
        // cada oleada trae bastantes más que la anterior: 10, 14, 19, 24, ..., 58 en la 9 (jugando solo)
        int total = Math.round((10 + 4 * (o - 1) + 0.25F * (o - 1) * (o - 1)) * k);
        // reparto por tipo según la ronda
        float[] pct = switch (Math.min(o, 9)) {
            case 1 -> new float[] {1F, 0, 0, 0};
            case 2 -> new float[] {0.7F, 0.3F, 0, 0};
            case 3 -> new float[] {0.6F, 0.2F, 0.2F, 0};
            case 4 -> new float[] {0.5F, 0.2F, 0.15F, 0.15F};
            case 5 -> new float[] {0.45F, 0.3F, 0.1F, 0.15F};
            default -> new float[] {0.35F, 0.25F, 0.2F, 0.2F};
        };
        int puestos = 0;
        int[] cuantos = new int[4];
        for (int t = 1; t < 4; t++) {
            cuantos[t] = Math.round(total * pct[t]);
            puestos += cuantos[t];
        }
        cuantos[COMUN] = Math.max(1, total - puestos);
        if (esJefe(o)) {
            // oleada de jefe: menos cuervos sueltos (el jefe invoca los suyos)
            for (int t = 0; t < 4; t++) {
                cuantos[t] = Math.max(t == COMUN ? 2 : 0, cuantos[t] / 2);
            }
        }
        // la cola mezclada: grupos chicos de un tipo
        RandomSource r = l.getRandom();
        int quedan = 0;
        for (int c : cuantos) {
            quedan += c;
        }
        while (quedan > 0) {
            int t;
            do {
                t = r.nextInt(4);
            } while (cuantos[t] <= 0);
            // grupos más grandes conforme avanza la temporada
            int grupo = Math.min(cuantos[t], t == CUERVITO ? 3 + r.nextInt(2) : 1 + r.nextInt(2 + Math.min(2, o / 3)));
            g.cola.add(new int[] {t, grupo});
            cuantos[t] -= grupo;
            quedan -= grupo;
        }
        if (esJefe(o)) {
            // el jefe llega primero: el Rey Cuervo en la 5, el Espantapájaros Maldito en la 10
            g.cola.add(0, new int[] {o >= RONDAS ? ESPANTAJO : REY, 1});
        }
        g.porSalir = 0;
        for (int[] c : g.cola) {
            g.porSalir += c[1];
        }
        g.totalOleada = g.porSalir;
        g.siguienteSalida = 20;
    }

    /** Suelta el siguiente grupo cuando le toca. */
    public static void soltar(ServerLevel l, Granja g) {
        if (g.cola.isEmpty() || g.ticksOleada < g.siguienteSalida || g.enemigos.size() >= alMismoTiempo(g)) {
            return;
        }
        int[] c = g.cola.remove(0);
        RandomSource r = l.getRandom();
        if (c[0] == ESPANTAJO) {
            espantajo(l, g);
            g.porSalir--;
            g.siguienteSalida = g.ticksOleada + 160;
            return;
        }
        double ang = r.nextDouble() * Math.PI * 2;
        for (int i = 0; i < c[1]; i++) {
            double a = ang + (r.nextDouble() - 0.5) * 0.5;
            BlockPos cen = g.centro();
            double d = c[0] == REY ? g.radio + 6 : g.radio + LEJOS - 4 + r.nextDouble() * 4;
            double x = cen.getX() + 0.5 + Math.cos(a) * d, z = cen.getZ() + 0.5 + Math.sin(a) * d;
            double y = g.pos.getY() + 10 + r.nextDouble() * 6;
            BlockPos bp = BlockPos.containing(x, y, z);
            int tope = 0;
            while (!l.isEmptyBlock(bp) && tope++ < 24) {
                bp = bp.above();
            }
            Entity p = Plat.create(tipo(c[0]), l);
            if (!(p instanceof Enemigo en)) {
                continue;
            }
            p.moveTo(x, bp.getY() + 0.1, z, (float) Math.toDegrees(Math.atan2(-(cen.getX() - x), cen.getZ() - z)), 0);
            // desde la oleada 3 salen furiosos (cada vez más): más grandes, rojizos y bravos
            if (p instanceof Cuervo cu && cu.tipo != Cuervo.Tipo.CUERVITO && g.oleada >= 3
                    && r.nextFloat() < Math.min(0.35F, 0.03F * g.oleada + 0.06F * g.temporadas)) {
                cu.hacerFurioso();
            }
            en.unirse(g, multVida(g));
            l.addFreshEntity(p);
            g.enemigos.add(p.getUUID());
            g.porSalir--;
            if (c[0] == REY) {
                com.harvestcrops.HarvestCrops.LOGGER.info("HARVEST_JEFE rey_cuervo llega a {}", g.pos);
            }
        }
        // salen más seguido en las oleadas de más adelante
        int espera = Math.max(5, 12 - o(g)) + r.nextInt(Math.max(6, 18 - o(g)));
        g.siguienteSalida = g.ticksOleada + espera + (c[0] == BLINDADO ? 8 : 0) + (c[0] == REY ? 120 : 0);
    }

    /** El Espantapájaros Maldito: enterrado (dormido) en el centro de la granja; sale cuando llega alguien. */
    public static com.harvestcrops.enemigo.Espantajo espantajo(ServerLevel l, Granja g) {
        com.harvestcrops.enemigo.Espantajo e = Plat.create(ModRegistry.ESPANTAJO.get(), l);
        if (e == null) {
            return null;
        }
        BlockPos cen = g.centro();
        net.minecraft.world.phys.Vec3 p = com.axeliscore.combat.Combate.alSuelo(l, new net.minecraft.world.phys.Vec3(cen.getX() + 0.5, g.pos.getY() + 3,
                cen.getZ() + 0.5));
        e.moveTo(p.x, p.y, p.z, l.getRandom().nextFloat() * 360F, 0);
        e.unirse(g, multVida(g));
        l.addFreshEntity(e);
        g.enemigos.add(e.getUUID());
        com.harvestcrops.HarvestCrops.LOGGER.info("HARVEST_JEFE espantajo llega a {}", g.pos);
        return e;
    }

    private static int o(Granja g) {
        return g.oleada;
    }

    private static EntityType<?> tipo(int t) {
        return switch (t) {
            case REY -> ModRegistry.REY_CUERVO.get();
            case ESPANTAJO -> ModRegistry.ESPANTAJO.get();
            case CUERVITO -> ModRegistry.CUERVITO.get();
            case LADRON -> ModRegistry.CUERVO_LADRON.get();
            case BLINDADO -> ModRegistry.CUERVO_BLINDADO.get();
            default -> ModRegistry.CUERVO.get();
        };
    }

    /** Para pruebas: suelta un enemigo de un tipo en la granja. */
    public static Plaga uno(ServerLevel l, Granja g, Cuervo.Tipo t, double x, double y, double z) {
        EntityType<? extends Plaga> et = switch (t) {
            case CUERVITO -> ModRegistry.CUERVITO.get();
            case LADRON -> ModRegistry.CUERVO_LADRON.get();
            case BLINDADO -> ModRegistry.CUERVO_BLINDADO.get();
            default -> ModRegistry.CUERVO.get();
        };
        Plaga p = Plat.create(et, l);
        p.moveTo(x, y, z, 0, 0);
        if (g != null) {
            p.unirse(g, multVida(g));
            g.enemigos.add(p.getUUID());
        }
        l.addFreshEntity(p);
        return p;
    }
}
