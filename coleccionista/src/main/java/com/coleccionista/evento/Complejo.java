package com.coleccionista.evento;

import com.axeliscore.AxelisCore;
import com.axeliscore.data.WorldStore;
import com.axeliscore.plat.Nbt;
import com.coleccionista.Coleccionista;
import com.coleccionista.mapa.AlaCeldas;
import com.coleccionista.mapa.Cloacas;
import com.coleccionista.mapa.Plano;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Clearable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * El mapa del evento en el overworld: dónde se construyó (el origen) y las marcas de los planos (celdas, pantallas, puertas...). El
 * mapa tiene varias zonas, cada una con su plano y su lugar respecto al origen: el Ala de celdas (en el origen) y las Cloacas de
 * "Encadenados" (al este, pegadas al portón de salida del Ala). La construcción se hace por partes (unos miles de bloques por tick)
 * para que el servidor no se trabe.
 */
public final class Complejo {
    private static final String MOD = Coleccionista.MODID;
    private static final int POR_TICK = 6000;
    private static final long SEMILLA = 1234L;
    private static Plano celdas;
    private static List<Zona> zonas;
    private static final Map<String, BlockState> CACHE = new HashMap<>();
    private static final Deque<Trabajo> COLA = new ArrayDeque<>();

    private record Trabajo(ServerLevel level, BlockPos origen, List<long[]> pasos, Plano plano, int[] hecho, Runnable fin) {
    }

    /**
     * Una zona del mapa: su plano y dónde queda respecto al origen. {@code margen}: cuánto se limpia alrededor antes de construir (0 si
     * está pegada a otra zona, para no borrarle la pared).
     */
    public record Zona(String id, Plano plano, int dx, int dy, int dz, int margen) {
    }

    private Complejo() {
    }

    public static void init() {
        AxelisCore.onServerTick(Complejo::tick);
    }

    /** Dónde empieza (respecto al origen) el circuito K de los sentidos. */
    public static final int CIRCUITO_Z = 400;

    public static int circuitoX(int k) {
        return 70 * (k - 1);
    }

    /** El plano del Ala de celdas (siempre el mismo: la semilla es fija). */
    public static Plano planoCeldas() {
        if (celdas == null) {
            celdas = AlaCeldas.crear(SEMILLA);
        }
        return celdas;
    }

    /** Las zonas del mapa, en el orden en que se construyen. */
    public static List<Zona> zonas() {
        if (zonas == null) {
            List<Zona> l = new ArrayList<>();
            l.add(new Zona("celdas", planoCeldas(), 0, 0, 0, 1));
            // capítulo 1: la sala grande (pegada al portón del patio, en x 54), los circuitos de los sentidos (uno por equipo, en fila al
            // sur, a 70 bloques uno de otro: no se ven ni se oyen) y la galería de la vitrina
            l.add(new Zona("sala", com.coleccionista.mapa.SalaGrande.crear(SEMILLA), 55, 0, 0, 0));
            // antes de los equipos: el hotel abandonado (veinte pisos, lejos al noreste) y su sala de espera con el tobogán de colores
            l.add(new Zona("hotel", com.coleccionista.mapa.Hotel.crear(SEMILLA), 300, 0, -130, 1));
            l.add(new Zona("hotel_espera", com.coleccionista.mapa.Hotel.espera(SEMILLA), 372, 0, -118, 1));
            // después del hotel: la sala de los equipos (con los diez ascensores de equipo), al norte del hotel
            l.add(new Zona("equipos", com.coleccionista.mapa.SalaEquipos.crear(SEMILLA), 300, 0, -200, 1));
            for (int k = 1; k <= com.coleccionista.mapa.Circuito.CIRCUITOS; k++) {
                l.add(new Zona("circ_" + k, com.coleccionista.mapa.Circuito.crear(SEMILLA, k), circuitoX(k), 0, CIRCUITO_Z, 1));
            }
            l.add(new Zona("vitrina", com.coleccionista.mapa.SalaVitrina.crear(SEMILLA), -80, 0, 400, 1));
            // capítulo 2: la casa del Coleccionista (La mascota), al este del último circuito
            l.add(new Zona("mansion", com.coleccionista.mapa.Mansion.crear(SEMILLA), 720, 0, 400, 1));
            // capítulo 3: la caja de música (el carrusel de las góndolas), al este de la casa
            l.add(new Zona("caja", com.coleccionista.mapa.CajaMusica.crear(SEMILLA), 790, 0, 400, 1));
            // capítulo 4: la caja sorpresa (el teatrito de Resortes), al este de la caja de música
            l.add(new Zona("sorpresa", com.coleccionista.mapa.SalaSorpresa.crear(SEMILLA), 870, 0, 400, 1));
            // capítulo 5: el salón de baile del piano gigante (la bailarina y los cuatro pianos de piso); 30-nov-2026, antes que el té
            l.add(new Zona("piano", com.coleccionista.mapa.SalaPiano.crear(SEMILLA), 950, 0, 400, 1));
            // capítulo 6: el salón de té (las parejas, las jaulas colgadas y los cálices)
            l.add(new Zona("te", com.coleccionista.mapa.SalaTe.crear(SEMILLA), 1030, 0, 400, 1));
            // (2-dic-2026) los cuartitos del té: uno por pareja, todos los duelos a la vez (al sur del salón de té)
            l.add(new Zona("te_cuartos", com.coleccionista.mapa.SalaTeCuartos.crear(SEMILLA), 1030, 0, 470, 1));
            l.add(new Zona("veintiuno", com.coleccionista.mapa.SalaVeintiuno.crear(SEMILLA), 1110, 0, 400, 1));
            // el desenlace: el pasillo largo hacia la luz, pegado al este de la mesa de juego (sin margen: lo limpia la de junto)
            l.add(new Zona("salida_final", com.coleccionista.mapa.SalidaFinal.crear(SEMILLA), 1160, 0, 400, 0));
            // las Cloacas (el Encadenados de antes) quedaron lejos, al sur de las antesalas
            l.add(new Zona("cloacas", Cloacas.crear(SEMILLA), 56, 0, 230, 0));
            // el Salón de las mesas, pegado al este de las Cloacas (su pared oeste junto al Refugio)
            l.add(new Zona("salon", com.coleccionista.mapa.Salon.crear(SEMILLA), 170, 0, -10, 0));
            // la Sala de las puertas, al norte del Ala de celdas (elevada: su piso queda 6 bloques arriba)
            l.add(new Zona("puertas", com.coleccionista.mapa.Puertas.crear(SEMILLA), 2, 0, -50, 0));
            // la Cámara final (Las copas), al norte de la Sala de las puertas
            l.add(new Zona("final", com.coleccionista.mapa.Final.crear(SEMILLA), 7, 0, -84, 0));
            // la Capilla (El sacrificio), al sur del Ala de celdas
            l.add(new Zona("capilla", com.coleccionista.mapa.Capilla.crear(SEMILLA), -10, 0, 40, 0));
            // el Archivo (El traidor), al sur de la Capilla
            l.add(new Zona("archivo", com.coleccionista.mapa.Archivo.crear(SEMILLA), -10, 0, 66, 0));
            // los Laberintos (A ciegas), al oeste del Ala de celdas (seis laberintos de 19 x 19 con su vestíbulo: llega hasta x -12, z 28)
            l.add(new Zona("laberintos", com.coleccionista.mapa.Laberintos.crear(SEMILLA), -156, 0, 0, 0));
            // la Galería de los postes (Encadenados de tres), al sur de los Laberintos
            l.add(new Zona("galeria", com.coleccionista.mapa.Galeria.crear(SEMILLA), -96, 0, 30, 0));
            // las antesalas (sala de llegada con sus puertas de equipo y sala de espera con el elevador a la siguiente prueba)
            // (en fila al sur de todo: cada una mide 57 x 23)
            int[][] ante = new int[8][];
            for (int i = 0; i < ante.length; i++) {
                ante[i] = new int[] {-100 + 62 * i, 160};
            }
            for (int i = 0; i < com.coleccionista.mapa.Antesala.ZONAS.length; i++) {
                String z = com.coleccionista.mapa.Antesala.ZONAS[i];
                l.add(new Zona("ante_" + z, com.coleccionista.mapa.Antesala.crear(SEMILLA, z), ante[i][0], 0, ante[i][1], 1));
            }
            // los pasillos hacia adelante: de la puerta de salida de cada sala a la puerta de atrás del pasillo de la siguiente (van al
            // final: si se vuelve a construir una sala, después se vuelve a construir su pasillo, ver dependientes)
            for (String[] ps : com.coleccionista.mapa.Pasos.PASOS) {
                l.add(new Zona("paso_" + ps[0], com.coleccionista.mapa.Pasos.crear(SEMILLA, ps[0]), Integer.parseInt(ps[2]), 0, 400, 0));
            }
            zonas = l;
        }
        return zonas;
    }

    /**
     * Las zonas que hay que volver a construir después de {@code id} (los pasillos que tocan su muro): al limpiar su caja, una sala se lleva
     * el pedacito del pasillo que queda en su orilla.
     */
    public static List<Zona> dependientes(String id) {
        List<Zona> l = new ArrayList<>();
        // la mesa de juego limpia (con su margen) la primera columna del pasillo de la salida: si se vuelve a construir, él también
        if ("veintiuno".equals(id) && zona("salida_final") != null) {
            l.add(zona("salida_final"));
        }
        for (String[] ps : com.coleccionista.mapa.Pasos.PASOS) {
            if (ps[0].equals(id) || ps[1].equals(id)) {
                Zona z = zona("paso_" + ps[0]);
                if (z != null) {
                    l.add(z);
                }
            }
        }
        return l;
    }

    public static Zona zona(String id) {
        for (Zona z : zonas()) {
            if (z.id().equals(id)) {
                return z;
            }
        }
        return null;
    }

    private static CompoundTag datos(MinecraftServer s) {
        CompoundTag g = WorldStore.get(s, MOD).global();
        if (!g.contains("complejo")) {
            g.put("complejo", new CompoundTag());
        }
        return g.getCompound("complejo");
    }

    public static boolean construido(MinecraftServer s) {
        return datos(s).getBoolean("celdas");
    }

    /** ¿Ya se construyó esa zona? */
    public static boolean construido(MinecraftServer s, String zona) {
        return datos(s).getBoolean(zona);
    }

    /** Dónde empieza una zona en el mundo (null si no se construyó). */
    public static BlockPos origen(MinecraftServer s, String zona) {
        Zona z = zona(zona);
        if (z == null || !construido(s, zona)) {
            return null;
        }
        return origen(s).offset(z.dx(), z.dy(), z.dz());
    }

    public static BlockPos origen(MinecraftServer s) {
        CompoundTag d = datos(s);
        return new BlockPos(Nbt.i(d, "ox"), Nbt.i(d, "oy"), Nbt.i(d, "oz"));
    }

    /** Una marca de cualquier zona en el mundo (null si no existe o esa zona no se construyó). */
    public static BlockPos pos(MinecraftServer s, String marca) {
        for (Zona z : zonas()) {
            Plano.Marca m = z.plano().marcas.get(marca);
            if (m != null) {
                if (!construido(s, z.id())) {
                    return null;
                }
                return origen(s).offset(z.dx() + m.x(), z.dy() + m.y(), z.dz() + m.z());
            }
        }
        return null;
    }

    public static float yaw(String marca) {
        for (Zona z : zonas()) {
            Plano.Marca m = z.plano().marcas.get(marca);
            if (m != null) {
                return m.yaw();
            }
        }
        return 0;
    }

    // ------------------------------------------------------------------ construir

    /**
     * Construye todo el mapa con el piso del Ala de celdas en {@code origen} (la esquina oeste). Llama a {@code fin} al terminar.
     */
    public static void construir(ServerLevel level, BlockPos origen, Runnable fin) {
        CompoundTag d = datos(level.getServer());
        d.putInt("ox", origen.getX());
        d.putInt("oy", origen.getY());
        d.putInt("oz", origen.getZ());
        List<Zona> zs = zonas();
        for (int i = 0; i < zs.size(); i++) {
            Zona z = zs.get(i);
            d.putBoolean(z.id(), false);
            boolean ultima = i == zs.size() - 1;
            encolar(level, origen.offset(z.dx(), z.dy(), z.dz()), z, ultima ? fin : null);
        }
        WorldStore.get(level.getServer(), MOD).dirty();
    }

    /** Vuelve a construir una sola zona (con el origen que ya tiene el mapa). */
    public static boolean reconstruir(ServerLevel level, String id, Runnable fin) {
        Zona z = zona(id);
        if (z == null || !construido(level.getServer())) {
            return false;
        }
        datos(level.getServer()).putBoolean(id, false);
        List<Zona> dep = dependientes(id);
        encolar(level, origen(level.getServer()).offset(z.dx(), z.dy(), z.dz()), z, dep.isEmpty() ? fin : null);
        for (int i = 0; i < dep.size(); i++) {
            Zona d = dep.get(i);
            encolar(level, origen(level.getServer()).offset(d.dx(), d.dy(), d.dz()), d, i == dep.size() - 1 ? fin : null);
        }
        return true;
    }

    private static void encolar(ServerLevel level, BlockPos base, Zona z, Runnable fin) {
        Plano p = z.plano();
        int mg = z.margen();
        List<long[]> pasos = new ArrayList<>();
        // primero se vacía la caja (con su margen) y luego se ponen los bloques
        for (int x = p.x0 - mg; x <= p.x1 + mg; x++) {
            for (int zz = p.z0 - mg; zz <= p.z1 + mg; zz++) {
                for (int y = p.y0; y <= p.y1 + 3; y++) {
                    pasos.add(new long[] {x, y, zz, 0});
                }
            }
        }
        List<long[]> uniones = new ArrayList<>();
        for (long k : p.m.keySet()) {
            pasos.add(new long[] {Plano.kx(k), Plano.ky(k), Plano.kz(k), 1});
            BlockState st = estado(p.m.get(k));
            if (st != null && (st.getBlock() instanceof CrossCollisionBlock || st.getBlock() instanceof WallBlock
                    || st.getBlock() instanceof net.minecraft.world.level.block.StairBlock)) {
                uniones.add(new long[] {Plano.kx(k), Plano.ky(k), Plano.kz(k), 2});
            }
        }
        // al final, los barrotes, rejas, cercas y muros se unen con lo que tienen al lado, y las escaleras hacen sus esquinas (se pusieron
        // sin avisar a los vecinos)
        pasos.addAll(uniones);
        COLA.add(new Trabajo(level, base, pasos, p, new int[] {0}, () -> {
            datos(level.getServer()).putBoolean(z.id(), true);
            datos(level.getServer()).putInt("huella." + z.id(), huella(p));
            WorldStore.get(level.getServer(), MOD).dirty();
            Coleccionista.LOGGER.info("COLECCIONISTA_CONSTRUIDO {} bloques={}", z.id(), p.m.size());
            try {
                revisar(level, base, z);
            } catch (LinkageError e) {
                // (si Forge cargó un Axelis Core viejo de otro mod, la revisión no existe: que no tumbe el juego)
                Coleccionista.LOGGER.warn("COLECCIONISTA_REVISION {} no se pudo: el Axelis Core cargado es viejo ({})", z.id(), e.toString());
            }
            Proteccion.alConstruir(level);
            if (fin != null) {
                fin.run();
            }
        }));
    }

    /** Los bloques del plano que el juego no conoce (se ponen como aire): para la revisión. */
    private static final java.util.Set<String> DESCONOCIDOS = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /**
     * La revisión del mundo ya construido (28-nov-2026, "que no pueda fallar"): con la revisión del Core ({@link
     * com.axeliscore.mundo.Revision}: mitades solas, camas partidas, lo que el juego dice que no se sostiene) y, además, que CADA bloque del
     * plano haya quedado de verdad en el mundo (si no: bloques que faltan) y que ninguno sea desconocido. Si algo sale mal se escribe como
     * error (la prueba automática falla con cualquier error); si no, "problemas=0".
     */
    private static void revisar(ServerLevel level, BlockPos base, Zona z) {
        Plano p = z.plano();
        com.axeliscore.mundo.Revision.Resultado r = com.axeliscore.mundo.Revision.revisar(level, base.offset(p.x0, p.y0, p.z0),
                base.offset(p.x1, p.y1, p.z1), 10);
        int faltan = 0, desconocidos = 0;
        List<String> ejemplos = new ArrayList<>();
        java.util.Set<String> vistos = new java.util.HashSet<>();
        for (Map.Entry<Long, String> e : p.m.entrySet()) {
            String spec = e.getValue();
            if (DESCONOCIDOS.contains(spec)) {
                if (vistos.add(spec)) {
                    desconocidos++;
                    ejemplos.add("desconocido " + spec);
                }
                continue;
            }
            BlockState quiere = estado(spec);
            long k = e.getKey();
            BlockPos q = base.offset(Plano.kx(k), Plano.ky(k), Plano.kz(k));
            if (quiere == null || !level.isLoaded(q)) {
                continue;
            }
            BlockState hay = level.getBlockState(q);
            if (hay.getBlock() != quiere.getBlock()) {
                // (el agua de los canales corre a las casillas de aire de al lado: eso no es un bloque que falte)
                if (quiere.isAir() && !hay.getFluidState().isEmpty()) {
                    continue;
                }
                faltan++;
                if (ejemplos.size() < 10) {
                    ejemplos.add("falta " + spec + " en " + Plano.kx(k) + " " + Plano.ky(k) + " " + Plano.kz(k) + " (hay "
                            + level.getBlockState(q) + ")");
                }
            }
        }
        int total = r.total() + faltan + desconocidos;
        if (total == 0) {
            Coleccionista.LOGGER.info("COLECCIONISTA_REVISION {} problemas=0 revisados={}", z.id(), r.revisados());
            return;
        }
        for (com.axeliscore.mundo.Revision.Problema q : r.problemas()) {
            ejemplos.add(q.tipo() + " en " + (q.pos().getX() - base.getX()) + " " + (q.pos().getY() - base.getY()) + " "
                    + (q.pos().getZ() - base.getZ()) + ": " + q.bloque());
        }
        Coleccionista.LOGGER.error("COLECCIONISTA_REVISION {} problemas={} (mundo {}, faltan {}, desconocidos {}): {}", z.id(), total,
                r.total(), faltan, desconocidos, String.join(" | ", ejemplos));
    }

    /** La "huella" de un plano: cambia si cambia cualquier bloque o marca (así se sabe qué zonas hay que volver a construir). */
    public static int huella(Plano p) {
        return p.m.hashCode() * 31 + p.nbt.hashCode() * 17 + p.marcas.hashCode();
    }

    private static MinecraftServer revisado;

    /**
     * Al abrir el mundo: si el mapa ya estaba construido pero el mod trae zonas nuevas o cambiadas (otra versión del mod), se vuelven a
     * construir solas, con el mismo origen (así Axelis no tiene que hacer nada al actualizar el mod).
     */
    private static void actualizar(MinecraftServer s) {
        if (!construido(s) || construyendo()) {
            return;
        }
        CompoundTag d = datos(s);
        List<Zona> cambian = new ArrayList<>();
        for (Zona z : zonas()) {
            String k = "huella." + z.id();
            if (!d.getBoolean(z.id()) || !d.contains(k) || d.getInt(k) != huella(z.plano())) {
                cambian.add(z);
            }
        }
        if (cambian.isEmpty()) {
            return;
        }
        for (Zona z : new ArrayList<>(cambian)) {
            for (Zona dep : dependientes(z.id())) {
                if (!cambian.contains(dep)) {
                    cambian.add(dep);
                }
            }
        }
        ServerLevel level = s.overworld();
        BlockPos o = origen(s);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cambian.size(); i++) {
            Zona z = cambian.get(i);
            sb.append(i == 0 ? "" : ", ").append(z.id());
            boolean ultima = i == cambian.size() - 1;
            encolar(level, o.offset(z.dx(), z.dy(), z.dz()), z, ultima ? () -> {
                Coleccionista.LOGGER.info("COLECCIONISTA_MAPA_ACTUALIZADO");
                Anuncio.organizadores(s, Component.translatable(MOD + ".cmd.mapa_listo"));
            } : null);
        }
        Coleccionista.LOGGER.info("COLECCIONISTA_MAPA_ACTUALIZA {}", sb);
        Anuncio.organizadores(s, Component.translatable(MOD + ".cmd.mapa_actualiza", cambian.size()));
    }

    private static void tick(MinecraftServer s) {
        if (revisado != s && s.getTickCount() > 60) {
            revisado = s;
            actualizar(s);
        }
        Trabajo t = COLA.peek();
        if (t == null) {
            return;
        }
        int n = 0;
        List<long[]> pasos = t.pasos;
        while (t.hecho[0] < pasos.size() && n < POR_TICK) {
            long[] q = pasos.get(t.hecho[0]++);
            BlockPos p = t.origen.offset((int) q[0], (int) q[1], (int) q[2]);
            if (q[3] == 0) {
                // vaciar sin dejar caer nada (sin actualizar vecinos)
                BlockEntity be = t.level.getBlockEntity(p);
                if (be != null) {
                    Clearable.tryClear(be);
                }
                t.level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
            } else if (q[3] == 2) {
                BlockState st = t.level.getBlockState(p);
                BlockState unido = Block.updateFromNeighbourShapes(st, t.level, p);
                if (unido != st) {
                    t.level.setBlock(p, unido, 2 | 16);
                }
            } else {
                long k = Plano.key((int) q[0], (int) q[1], (int) q[2]);
                BlockState st = estado(t.plano.m.get(k));
                if (st != null) {
                    t.level.setBlock(p, st, 2 | 16);
                    String nbt = t.plano.nbt.get(k);
                    if (nbt != null) {
                        datosBloque(t.level, p, nbt);
                    }
                }
            }
            n++;
        }
        if (t.hecho[0] >= pasos.size()) {
            COLA.poll();
            t.fin.run();
        }
    }

    private static void datosBloque(Level l, BlockPos p, String snbt) {
        BlockEntity be = l.getBlockEntity(p);
        if (be == null) {
            return;
        }
        try {
            CompoundTag t = be.saveWithoutMetadata();
            t.merge(TagParser.parseTag(snbt));
            be.load(t);
            be.setChanged();
            l.sendBlockUpdated(p, be.getBlockState(), be.getBlockState(), 3);
        } catch (Exception e) {
            Coleccionista.LOGGER.warn("datos de bloque mal escritos en {}: {}", p, e.getMessage());
        }
    }

    /** {@code oak_stairs[facing=north]} → el bloque (null si no existe). */
    public static BlockState estado(String spec) {
        if (spec == null) {
            return null;
        }
        return CACHE.computeIfAbsent(spec, k -> {
            String full = k.indexOf(':') >= 0 && k.indexOf(':') < (k.indexOf('[') < 0 ? k.length() : k.indexOf('[')) ? k : "minecraft:" + k;
            try {
                return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), full, false).blockState();
            } catch (Exception e) {
                Coleccionista.LOGGER.warn("bloque desconocido en el plano: {}", k);
                DESCONOCIDOS.add(k);
                return Blocks.AIR.defaultBlockState();
            }
        });
    }

    public static boolean construyendo() {
        return !COLA.isEmpty();
    }

    /** Para el mensaje de avance. */
    public static Component avance() {
        Trabajo t = COLA.peek();
        if (t == null) {
            return Component.empty();
        }
        // el avance de todo lo que falta (todas las zonas en la cola)
        long hecho = 0, total = 0;
        for (Trabajo w : COLA) {
            hecho += w.hecho[0];
            total += w.pasos.size();
        }
        return Component.translatable(MOD + ".cmd.construyendo", (int) (100L * hecho / Math.max(1, total)));
    }
}
