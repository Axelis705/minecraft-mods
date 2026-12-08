package com.harvestcrops.tienda;

import com.axeliscore.data.PlayerStore;
import com.axeliscore.plat.Ids;
import com.axeliscore.plat.Plat;
import com.axeliscore.ui.CoreScreens;
import com.harvestcrops.HarvestCrops;
import com.harvestcrops.granja.CampanaBlock;
import com.harvestcrops.granja.Granja;
import com.harvestcrops.granja.Granjas;
import com.harvestcrops.net.MsgGranja;
import com.harvestcrops.net.MsgGrito;
import com.harvestcrops.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * La tienda de "???": cuando nace una granja, al ratito llega la camioneta, busca un lugar plano junto a los cultivos, se estaciona de
 * reversa (la compuerta hacia la zona) y abre su puesto. Ahí se compran armas, mejoras y defensas, y se ve la granja.
 */
public final class Tiendas {
    private static final String M = HarvestCrops.MODID;
    public static final ResourceLocation PIEL = Ids.rl(M, "textures/entity/vendedor.png");
    /** Cuánto tarda en llegar la camioneta después de que nace la granja (ticks). */
    private static final int TARDA = 80 * 20;   // (con calma: que dé tiempo de platicar con Odelín y leer)
    private static int reloj;

    private Tiendas() {
    }

    /** Nació una granja: al ratito llega la camioneta. */
    public static void granjaNueva(ServerLevel l, Granja g) {
        g.llegaTienda = l.getGameTime() + TARDA;
    }

    /** Se acabó la granja: la camioneta cierra y se va. */
    public static void granjaQuitada(ServerLevel l, Granja g) {
        Camioneta c = camioneta(l, g);
        if (c != null) {
            c.irse();
        }
    }

    public static Camioneta camioneta(ServerLevel l, Granja g) {
        return g.camioneta != null && l.getEntity(g.camioneta) instanceof Camioneta c && c.isAlive() ? c : null;
    }

    /** Cada tanto: las granjas sin camioneta la llaman (si alguien de la granja anda cerca para verla llegar). */
    public static void tick(MinecraftServer s) {
        if (++reloj % 40 != 0) {
            return;
        }
        for (Granja g : Granjas.todas(s)) {
            ServerLevel l = Granjas.mundo(s, g);
            if (l == null || !l.isLoaded(g.pos) || g.cultivos.size() < Granjas.MINIMO) {
                continue;
            }
            if (g.llegaTienda == 0) {
                g.llegaTienda = l.getGameTime() + TARDA;
            }
            if (l.getGameTime() < g.llegaTienda || camioneta(l, g) != null) {
                continue;
            }
            if (g.tienda != null && !l.isLoaded(g.tienda)) {
                continue;
            }
            if (Granjas.enZona(l, g, 40).isEmpty()) {
                continue;
            }
            traer(l, g, g.tienda != null);
        }
    }

    /** Trae la camioneta: manejando por un lado y de reversa al lugar (o ya estacionada, si ya tenía su lugar y se había perdido). */
    public static Camioneta traer(ServerLevel l, Granja g, boolean yaEstacionada) {
        if (g.tienda == null) {
            if (!lugar(l, g)) {
                g.llegaTienda = l.getGameTime() + 20 * 60;   // no hay dónde: lo intenta en un minuto
                return null;
            }
        }
        Camioneta c = Plat.create(ModRegistry.CAMIONETA.get(), l);
        if (c == null) {
            return null;
        }
        Vec3 dst = Vec3.atBottomCenterOf(g.tienda);
        float yaw = g.tiendaDir * 90F;
        Vec3 adelante = Vec3.directionFromRotation(0, yaw);
        Vec3 lado = new Vec3(-adelante.z, 0, adelante.x);
        c.granja = g.id;
        c.destino = dst;
        c.yawFinal = yaw;
        c.previo = dst.add(adelante.scale(6));
        if (yaEstacionada) {
            c.moveTo(dst.x, dst.y, dst.z, yaw, 0);
            c.estado(Camioneta.ABIERTA);
            c.playAction("abrir");
        } else {
            // llega por un lado, de frente hacia el lugar de antes de echarse de reversa
            Vec3 ini = c.previo.add(lado.scale(34));
            double y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(ini.x), (int) Math.floor(ini.z));
            float yIni = (float) Math.toDegrees(Math.atan2(-(c.previo.x - ini.x), c.previo.z - ini.z));
            c.moveTo(ini.x, y, ini.z, yIni, 0);
            c.estado(Camioneta.LLEGA);
        }
        l.addFreshEntity(c);
        g.camioneta = c.getUUID();
        Granjas.guardar(l.getServer());
        HarvestCrops.LOGGER.info("HARVEST_TIENDA camioneta {} a {}", yaEstacionada ? "aparece" : "llega", g.tienda);
        if (yaEstacionada) {
            llego(l, c);
        } else {
            for (ServerPlayer p : Granjas.enZona(l, g, 40)) {
                if (g.miembros.contains(p.getUUID())) {
                    Plat.msg(p, Component.translatable(M + ".camioneta.llega"), true);
                }
            }
        }
        return c;
    }

    /**
     * Busca dónde estacionarse: afuera de la zona, a unos bloques de la orilla, en un lugar plano y seco de unos 6×6 (sin cultivos ni
     * agua). La camioneta queda de espaldas a los cultivos (la compuerta-mostrador hacia la zona).
     */
    static boolean lugar(ServerLevel l, Granja g) {
        double ini = l.getRandom().nextDouble() * Math.PI * 2;
        for (int extra : new int[] {5, 7, 9, 12}) {
            for (int k = 0; k < 24; k++) {
                double a = ini + k * Math.PI * 2 / 24;
                int x = (int) Math.round(g.pos.getX() + 0.5 + Math.cos(a) * (g.radio + extra));
                int z = (int) Math.round(g.pos.getZ() + 0.5 + Math.sin(a) * (g.radio + extra));
                int y = plano(l, x, z, g);
                if (y == Integer.MIN_VALUE) {
                    continue;
                }
                g.tienda = new BlockPos(x, y, z);
                // mira hacia afuera (la parte de atrás hacia los cultivos): la dirección más cercana a la de afuera
                double grados = Math.toDegrees(Math.atan2(-Math.cos(a), Math.sin(a)));
                g.tiendaDir = Math.floorMod(Math.round((float) grados / 90F), 4);
                return true;
            }
        }
        return false;
    }

    /** La altura del suelo si es plano y libre alrededor de (x, z) (o MIN_VALUE). */
    private static int plano(ServerLevel l, int x, int z, Granja g) {
        int y0 = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        if (Math.abs(y0 - g.pos.getY()) > 6) {
            return Integer.MIN_VALUE;
        }
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + dx, z + dz);
                if (Math.abs(y - y0) > 1) {
                    return Integer.MIN_VALUE;
                }
                BlockPos piso = new BlockPos(x + dx, y - 1, z + dz);
                BlockState st = l.getBlockState(piso);
                if (!st.getFluidState().isEmpty() || Granjas.esCultivo(st) || Granjas.esCultivo(l.getBlockState(piso.above()))
                        || g.dentro(piso)) {
                    return Integer.MIN_VALUE;
                }
            }
        }
        return y0;
    }

    /** Ya se estacionó: pone a "???" en la caja, detrás de la compuerta. */
    static void llego(ServerLevel l, Camioneta c) {
        revisar(l, c);
        Granja g = Granjas.porId(l.getServer(), c.granja);
        if (g != null) {
            for (ServerPlayer p : Granjas.enZona(l, g, 40)) {
                grito(p, null, "vendedor.grito.llego");
            }
            com.harvestcrops.odelin.Historia.tiendaLlego(l, g);
        }
    }

    /** Que "???" esté en su lugar (si se perdió, vuelve). */
    static void revisar(ServerLevel l, Camioneta c) {
        Entity v = c.vendedor == null ? null : l.getEntity(c.vendedor);
        // en el suelo, atrás de la camioneta a un lado de la compuerta (mirando hacia los cultivos)
        Vec3 adelante = Vec3.directionFromRotation(0, c.yawFinal);
        Vec3 lado = new Vec3(-adelante.z, 0, adelante.x);
        Vec3 donde = c.position().add(adelante.scale(-3.4)).add(lado.scale(1.6));
        donde = new Vec3(donde.x, l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(donde.x), (int) Math.floor(donde.z)),
                donde.z);
        if (v instanceof Vendedor ve && ve.isAlive()) {
            ve.lugar = donde;
            return;
        }
        Vendedor ve = Plat.create(ModRegistry.VENDEDOR.get(), l);
        if (ve == null) {
            return;
        }
        ve.camioneta = c.getUUID();
        ve.lugar = donde;
        ve.moveTo(donde.x, donde.y, donde.z, c.yawFinal + 180F, 0);
        l.addFreshEntity(ve);
        c.vendedor = ve.getUUID();
    }

    /** "???" o la camioneta: abre la tienda (la pantalla de la granja del jugador). */
    public static void abrir(ServerPlayer p) {
        ServerLevel l = (ServerLevel) p.level();
        Granja g = granjaDe(p);
        if (g == null) {
            grito(p, null, "vendedor.grito.sin_granja");
            return;
        }
        if (g.miembros.add(p.getUUID())) {
            Granjas.guardar(l.getServer());
        }
        PlayerStore.of(p, M).putString("granja", g.id.toString());
        PlayerStore.save(p, M);
        MsgGranja.mandar(l, g);
        CoreScreens.open(p, CampanaBlock.PANTALLA);
    }

    /** La granja de este jugador: en la que está parado, o la más cercana de las suyas. */
    public static Granja granjaDe(ServerPlayer p) {
        ServerLevel l = (ServerLevel) p.level();
        Granja aqui = Granjas.en(l, p.getX(), p.getY(), p.getZ(), 24);
        if (aqui != null) {
            return aqui;
        }
        Granja mejor = null;
        double md = Double.MAX_VALUE;
        for (Granja g : Granjas.todas(l.getServer())) {
            if (!g.miembros.contains(p.getUUID()) || !g.dim.equals(Granjas.dim(l))) {
                continue;
            }
            double d = g.pos.distSqr(p.blockPosition());
            if (d < md) {
                md = d;
                mejor = g;
            }
        }
        return mejor;
    }

    /** "???" dice algo (sale su globo con su capucha). */
    public static void grito(ServerPlayer p, Vendedor v, String clave) {
        HarvestCrops.NET.toPlayer(p, new MsgGrito(M + "." + clave, "vendedor"));
        if (v != null) {
            v.level().playSound(null, v.getX(), v.getY(), v.getZ(), com.harvestcrops.registry.ModSounds.TODOS.get("vendedor.voz").get(),
                    net.minecraft.sounds.SoundSource.NEUTRAL, 1F, 0.9F + v.getRandom().nextFloat() * 0.2F);
        }
    }
}
