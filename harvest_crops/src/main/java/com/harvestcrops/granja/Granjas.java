package com.harvestcrops.granja;

import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.Plat;
import com.axeliscore.data.Config;
import com.axeliscore.data.WorldStore;
import com.axeliscore.fx.Fx;
import com.harvestcrops.HarvestCrops;
import com.harvestcrops.economia.Dinero;
import com.harvestcrops.net.MsgGranja;
import com.harvestcrops.oleada.Oleadas;
import com.harvestcrops.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * (Servidor) Todas las granjas del mundo: las guarda, las cuenta y hace avanzar cada una (calma → aviso → oleada → resumen). Las
 * oleadas solo cuentan a la gente y los cultivos de su zona: cada grupo juega su granja.
 */
public final class Granjas {
    private static final String M = HarvestCrops.MODID;
    private static final List<Granja> LISTA = new ArrayList<>();
    private static MinecraftServer cargadas;
    private static int reloj;
    /** Opciones (config/harvest_crops.json). */
    public static final Config CFG = Config.of(M);

    private Granjas() {
    }

    // ------------------------------------------------------------------ guardar y buscar

    private static void cargar(MinecraftServer s) {
        if (cargadas == s) {
            return;
        }
        cargadas = s;
        LISTA.clear();
        LISTA.addAll(Granja.deLista(WorldStore.get(s, M).global()));
    }

    public static void guardar(MinecraftServer s) {
        WorldStore w = WorldStore.get(s, M);
        w.global().put("granjas", Granja.lista(LISTA));
        w.dirty();
    }

    public static List<Granja> todas(MinecraftServer s) {
        cargar(s);
        return LISTA;
    }

    public static String dim(Level l) {
        return l.dimension().toString();
    }

    public static ServerLevel mundo(MinecraftServer s, Granja g) {
        for (ServerLevel l : s.getAllLevels()) {
            if (dim(l).equals(g.dim)) {
                return l;
            }
        }
        return null;
    }

    public static Granja porId(MinecraftServer s, UUID id) {
        if (id == null) {
            return null;
        }
        for (Granja g : todas(s)) {
            if (g.id.equals(id)) {
                return g;
            }
        }
        return null;
    }

    public static Granja deCampana(Level l, BlockPos pos) {
        MinecraftServer s = l.getServer();
        if (s == null) {
            return null;
        }
        for (Granja g : todas(s)) {
            if (g.pos.equals(pos) && g.dim.equals(dim(l))) {
                return g;
            }
        }
        return null;
    }

    /** La granja en cuya zona está ese punto (o null). */
    public static Granja en(Level l, double x, double y, double z, double extra) {
        MinecraftServer s = l.getServer();
        if (s == null) {
            return null;
        }
        String d = dim(l);
        for (Granja g : todas(s)) {
            if (g.dim.equals(d) && g.dentro(x, y, z, extra)) {
                return g;
            }
        }
        return null;
    }

    /** Cultivos juntos que hacen falta para que nazca una granja. */
    public static final int MINIMO = 5;
    /** El radio más chico y el más grande de una zona. */
    public static final int RADIO_MIN = 10, RADIO_MAX = 40;

    /** Nace una granja en {@code centro} (la de quien sembró). */
    public static Granja nueva(ServerLevel l, BlockPos centro, int radio, ServerPlayer quien) {
        Granja g = new Granja();
        g.dim = dim(l);
        g.pos = centro.immutable();
        g.radio = Math.max(RADIO_MIN, Math.min(radio, RADIO_MAX));
        if (quien != null) {
            g.dueno = quien.getUUID();
            g.duenoNombre = quien.getGameProfile().getName();
            g.miembros.add(quien.getUUID());
        }
        LISTA.add(g);
        contar(l, g);
        guardar(l.getServer());
        HarvestCrops.LOGGER.info("HARVEST_GRANJA nueva en {} radio {} de {}", g.pos, g.radio, g.duenoNombre);
        com.harvestcrops.odelin.Historia.granjaNueva(l, g, quien);
        com.harvestcrops.tienda.Tiendas.granjaNueva(l, g);
        return g;
    }

    /**
     * Alguien sembró: si cae en una granja, ahora es de ella; si no, y ya hay unos cuantos cultivos juntos, nace una granja nueva con
     * esos cultivos en medio (sin campana: la zona es del tamaño de lo sembrado y crece con ello).
     */
    public static Granja sembro(ServerLevel l, BlockPos pos, ServerPlayer p) {
        Granja g = en(l, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 6);
        if (g != null) {
            if (p != null && g.miembros.add(p.getUUID())) {
                guardar(l.getServer());
            }
            return g;
        }
        List<BlockPos> juntos = new ArrayList<>();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                for (int dy = -3; dy <= 3; dy++) {
                    m.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
                    if (esCultivo(l.getBlockState(m))) {
                        juntos.add(m.immutable());
                    }
                }
            }
        }
        if (juntos.size() < MINIMO) {
            return null;
        }
        int[] ajuste = ajuste(juntos);
        return nueva(l, new BlockPos(ajuste[0], ajuste[1], ajuste[2]), ajuste[3] + orilla(juntos.size()), p);
    }

    /** Cuánta orilla de más lleva la zona alrededor de lo sembrado: más cultivos, más espacio. */
    public static int orilla(int cultivos) {
        return (int) Math.round(4 + Math.sqrt(Math.max(0, cultivos)) * 0.8);
    }

    /** El centro (x, y, z) y el radio que abarcan estos cultivos (con un poquito de orilla). */
    static int[] ajuste(List<BlockPos> cs) {
        int x0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z0 = Integer.MAX_VALUE, z1 = Integer.MIN_VALUE;
        List<Integer> ys = new ArrayList<>();
        for (BlockPos c : cs) {
            x0 = Math.min(x0, c.getX());
            x1 = Math.max(x1, c.getX());
            z0 = Math.min(z0, c.getZ());
            z1 = Math.max(z1, c.getZ());
            ys.add(c.getY());
        }
        java.util.Collections.sort(ys);
        int cx = Math.floorDiv(x0 + x1, 2), cz = Math.floorDiv(z0 + z1, 2), cy = ys.get(ys.size() / 2);
        double r = 0;
        for (BlockPos c : cs) {
            r = Math.max(r, Math.sqrt((c.getX() - cx) * (c.getX() - cx) + (c.getZ() - cz) * (c.getZ() - cz)));
        }
        return new int[] {cx, cy, cz, (int) Math.ceil(r + 2.5)};
    }

    /** La granja ya no tiene cultivos desde hace rato: desaparece (y sus enemigos se van). */
    public static void quitar(ServerLevel l, Granja g) {
        despedir(l, g);
        forzar(l, g, false);
        LISTA.remove(g);
        guardar(l.getServer());
        com.harvestcrops.tienda.Tiendas.granjaQuitada(l, g);
        HarvestCrops.LOGGER.info("HARVEST_GRANJA quitada en {}", g.pos);
    }

    // ------------------------------------------------------------------ cultivos

    /** ¿Es una planta que defender? (los cultivos de Minecraft y los de cualquier mod que crezcan por edad). */
    public static boolean esCultivo(BlockState st) {
        if (st.getBlock() instanceof CropBlock || st.getBlock() instanceof StemBlock || st.getBlock() instanceof AttachedStemBlock
                || st.getBlock() instanceof SweetBerryBushBlock) {
            return true;
        }
        return st.is(com.harvestcrops.registry.ModTags.CULTIVOS);
    }

    private static IntegerProperty edad(BlockState st) {
        for (Property<?> p : st.getProperties()) {
            if (p instanceof IntegerProperty ip && p.getName().equals("age")) {
                return ip;
            }
        }
        return null;
    }

    /** ¿Ya está listo para cosechar? */
    public static boolean maduro(BlockState st) {
        if (st.getBlock() instanceof AttachedStemBlock) {
            return true;
        }
        IntegerProperty a = edad(st);
        if (a == null) {
            return true;
        }
        int max = 0;
        for (Integer v : a.getPossibleValues()) {
            max = Math.max(max, v);
        }
        return st.getValue(a) >= max;
    }

    /**
     * Cuenta los cultivos de la zona (y cuántos están maduros). Busca un poco más allá de la orilla: si sembraron más, la zona crece
     * (y si cosecharon, se encoge), salvo en plena oleada.
     */
    public static void contar(ServerLevel l, Granja g) {
        g.cultivos.clear();
        g.maduros = 0;
        boolean ajustar = g.estado != Granja.Estado.OLEADA && g.estado != Granja.Estado.RESUMEN;
        int r = Math.min(RADIO_MAX + 6, g.radio + (ajustar ? 4 : 0));
        BlockPos c = g.centro();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dz * dz > (r + 0.5) * (r + 0.5)) {
                    continue;
                }
                for (int dy = -5; dy <= 8; dy++) {
                    m.set(c.getX() + dx, g.pos.getY() + dy, c.getZ() + dz);
                    if (!l.isLoaded(m)) {
                        continue;
                    }
                    BlockState st = l.getBlockState(m);
                    if (esCultivo(st)) {
                        g.cultivos.add(m.immutable());
                        if (maduro(st)) {
                            g.maduros++;
                        }
                    }
                }
            }
        }
        if (ajustar && !g.cultivos.isEmpty()) {
            int[] a = ajuste(g.cultivos);
            BlockPos nuevo = new BlockPos(a[0], a[1], a[2]);
            // la zona es más grande que lo sembrado (para moverse, apuntar y alejarse sin salirse) y crece con los cultivos
            int radio = Math.max(RADIO_MIN, Math.min(a[3] + orilla(g.cultivos.size()), RADIO_MAX));
            if (nuevo.distSqr(g.pos) > 2.5 || radio != g.radio) {
                g.pos = nuevo;
                g.radio = radio;
            }
            // lo que quedó afuera de la zona ya no es de esta granja
            g.cultivos.removeIf(p -> !g.dentro(p));
        }
    }

    /**
     * Un enemigo se come un cultivo: le quita {@code fuerza} etapas de crecimiento; si ya estaba chiquito, se lo acaba (se pierde).
     * Devuelve true si se perdió del todo.
     */
    public static boolean comer(ServerLevel l, Granja g, BlockPos pos, int fuerza) {
        if (g.espera) {
            return false;
        }
        BlockState st = l.getBlockState(pos);
        if (!esCultivo(st)) {
            return false;
        }
        IntegerProperty a = edad(st);
        if (a != null && st.getValue(a) > 0 && !(st.getBlock() instanceof AttachedStemBlock)) {
            int nueva = Math.max(0, st.getValue(a) - fuerza);
            l.setBlock(pos, st.setValue(a, nueva), 3);
            l.levelEvent(2001, pos, net.minecraft.world.level.block.Block.getId(st));
            return false;
        }
        perder(l, g, pos);
        return true;
    }

    /** El cultivo se pierde del todo (comido o robado). */
    public static void perder(ServerLevel l, Granja g, BlockPos pos) {
        BlockState st = l.getBlockState(pos);
        if (esCultivo(st)) {
            l.destroyBlock(pos, false);
            if (g != null) {
                g.perdidos++;
                g.cultivos.remove(pos);
            }
        }
    }

    /** Un cultivo de la zona al azar para ir a comérselo (de los más cercanos a {@code cerca}); {@code maduros}: solo los listos. */
    public static BlockPos cultivoAl(Granja g, net.minecraft.util.RandomSource r, Entity cerca, boolean maduros, ServerLevel l) {
        if (g.cultivos.isEmpty()) {
            return null;
        }
        BlockPos mejor = null;
        double md = Double.MAX_VALUE;
        for (int i = 0; i < 6; i++) {
            BlockPos p = g.cultivos.get(r.nextInt(g.cultivos.size()));
            if (maduros && !maduro(l.getBlockState(p))) {
                continue;
            }
            double d = cerca.distanceToSqr(p.getX() + 0.5, p.getY(), p.getZ() + 0.5) * (0.6 + r.nextFloat() * 0.8);
            if (d < md) {
                md = d;
                mejor = p;
            }
        }
        return mejor != null ? mejor : maduros ? cultivoAl(g, r, cerca, false, l) : g.cultivos.get(r.nextInt(g.cultivos.size()));
    }

    // ------------------------------------------------------------------ jugadores

    /** ¿Cuenta para la granja? (vivo, en supervivencia o aventura: en creativo o espectador no cuenta ni puede dañar). */
    public static boolean valido(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && !p.isCreative();
    }

    public static List<ServerPlayer> enZona(ServerLevel l, Granja g, double extra) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : l.players()) {
            if (valido(p) && g.dentro(p.getX(), p.getY(), p.getZ(), extra)) {
                out.add(p);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ cada tick

    public static void tick(MinecraftServer s) {
        cargar(s);
        reloj++;
        boolean cambio = false;
        for (Granja g : new ArrayList<>(LISTA)) {
            ServerLevel l = mundo(s, g);
            if (l == null) {
                continue;
            }
            // con la temporada andando y alguien de la granja conectado, la granja sigue cargada aunque estén lejos (en una mina...)
            boolean conectado = conectado(s, g);
            boolean activa = g.estado != Granja.Estado.QUIETA && conectado;
            forzar(l, g, activa && CFG.bool("cargar_granja", true, "Mantener cargada la granja durante la temporada (los cuervos llegan aunque no estés)"));
            if (!l.isLoaded(g.pos)) {
                if (reloj % 10 == 0) {
                    MsgGranja.mandar(l, g);
                }
                continue;
            }
            if (reloj % 40 == (Math.abs(g.id.hashCode()) % 40)) {
                contar(l, g);
                // sin cultivos por 5 minutos (y sin oleada): la abandonaron
                g.vacia = g.cultivos.isEmpty() && g.estado != Granja.Estado.OLEADA ? g.vacia + 1 : 0;
                if (g.vacia > 150) {
                    quitar(l, g);
                    cambio = true;
                    continue;
                }
                // la temporada empieza sola en cuanto hay cultivos (si no la pausaron)
                if (g.estado == Granja.Estado.QUIETA && !g.pausada && !g.cultivos.isEmpty() && conectado) {
                    empezarTemporada(l, g);
                    cambio = true;
                }
            }
            cambio |= avanzar(l, g);
            if (reloj % 10 == 0) {
                MsgGranja.mandar(l, g);
            }
        }
        if (cambio || reloj % 1200 == 0) {
            guardar(s);
        }
    }

    /** Un tick de una granja. Devuelve true si cambió algo que se guarda. */
    private static boolean avanzar(ServerLevel l, Granja g) {
        List<ServerPlayer> zona = enZona(l, g, 6);
        int n = Math.max(1, zona.size());
        if (n != g.jugadoresAhora) {
            int antes = g.jugadoresAhora;
            g.jugadoresAhora = n;
            if (g.estado == Granja.Estado.OLEADA) {
                reescalar(l, g);
                if (n > antes) {
                    avisar(l, g, Component.translatable(M + ".aviso.refuerzo", n), 0xFFE0A0);
                }
            }
        }
        switch (g.estado) {
            case CALMA -> {
                boolean alguien = conectado(l.getServer(), g) || !enZona(l, g, 24).isEmpty();
                if (!alguien) {
                    return false;
                }
                g.falta--;
                if (g.falta == 60 * 20) {
                    avisarMiembros(l, g, Component.translatable(M + ".aviso.1min"), false);
                } else if (g.falta == 30 * 20) {
                    avisar(l, g, Component.translatable(M + ".aviso.30s"), 0xFFB060);
                    sonar(l, g, ModSounds.BANDADA_LEJOS.get(), 1.6F, 1F);
                    avisarMiembros(l, g, Component.translatable(M + ".aviso.30s_lejos"), false);
                } else if (g.falta > 0 && g.falta <= 10 * 20 && g.falta % 20 == 0) {
                    sonar(l, g, ModSounds.CUENTA.get(), 1F, g.falta <= 3 * 20 ? 1.3F : 1F);
                }
                if (g.falta <= 0) {
                    if (g.cultivos.isEmpty()) {
                        g.falta = 10 * 20;
                        avisar(l, g, Component.translatable(M + ".aviso.sin_cultivos"), 0xFF8080);
                    } else {
                        empezarOleada(l, g);
                    }
                }
                return false;
            }
            case OLEADA -> {
                g.espera = !conectado(l.getServer(), g) && enZona(l, g, 24).isEmpty();
                if (g.espera) {
                    return false; // los de la granja se desconectaron: la oleada espera a que vuelvan (y nadie come)
                }
                g.ticksOleada++;
                com.harvestcrops.defensa.Defensas.tick(l, g);
                for (ServerPlayer p : zona) {
                    g.participantes.add(p.getUUID());
                }
                Oleadas.soltar(l, g);
                g.enemigos.removeIf(id -> {
                    Entity e = l.getEntity(id);
                    return e == null || !e.isAlive();
                });
                if (g.cultivosInicio > 0 && g.cultivos.isEmpty()) {
                    contar(l, g);
                    if (g.cultivos.isEmpty()) {
                        terminar(l, g, false);
                        return true;
                    }
                }
                if (g.porSalir <= 0 && g.enemigos.isEmpty()) {
                    terminar(l, g, true);
                    return true;
                }
                if (g.ticksOleada > Oleadas.limite(g)) {
                    // se acabó el tiempo: los que quedan se van (lo que se comieron, se lo comieron)
                    despedir(l, g);
                    g.porSalir = 0;
                    terminar(l, g, true);
                    return true;
                }
                return false;
            }
            case RESUMEN -> {
                if (--g.ticksResumen <= 0) {
                    g.estado = Granja.Estado.CALMA;
                    g.falta = com.harvestcrops.odelin.Historia.calmaPrimera(g, calma(g));
                    if (Oleadas.esJefe(g.oleada)) {
                        com.harvestcrops.odelin.Historia.antesDelJefe(l, g);
                    }
                    return true;
                }
                return false;
            }
            default -> {
                return false;
            }
        }
    }

    /** Cuánto dura la calma antes de la siguiente oleada (ticks). */
    public static int calma(Granja g) {
        int min = HarvestCrops.PRUEBA ? 3 : CFG.num("calma_minutos", 20, 1, 240, "Minutos entre oleadas (cada granja puede elegir otro en su campana)");
        int seg = g.calmaMin > 0 ? g.calmaMin * 60 : min * 60;
        return Math.max(10, prueba > 0 ? prueba : seg) * 20;
    }

    /** Lo que se puede elegir en la campana (minutos entre oleadas). */
    public static final int[] INTERVALOS = HarvestCrops.PRUEBA ? new int[] {3, 5, 10, 20} : new int[] {10, 20, 30, 60};

    /** ¿Hay alguien de la granja conectado (donde sea)? */
    public static boolean conectado(MinecraftServer s, Granja g) {
        if (g.miembros.isEmpty()) {
            return true; // una granja hecha con comandos (sin nadie): siempre cuenta
        }
        for (UUID u : g.miembros) {
            if (s.getPlayerList().getPlayer(u) != null) {
                return true;
            }
        }
        return false;
    }

    /** Los de la granja que están conectados. */
    public static List<ServerPlayer> miembros(MinecraftServer s, Granja g) {
        List<ServerPlayer> out = new ArrayList<>();
        for (UUID u : g.miembros) {
            ServerPlayer p = s.getPlayerList().getPlayer(u);
            if (p != null) {
                out.add(p);
            }
        }
        return out;
    }

    /** ¿A este jugador le llegan los avisos de su granja cuando está lejos? (se apaga en la campana) */
    public static boolean avisos(ServerPlayer p) {
        return !Nbt.b(Dinero.datos(p), "sin_avisos");
    }

    /** Avisa a los de la granja que están lejos (en una mina, en otro mundo...): arriba de la barra o en grande, con la campana. */
    public static void avisarMiembros(ServerLevel l, Granja g, Component c, boolean grande) {
        for (ServerPlayer p : miembros(l.getServer(), g)) {
            if (!avisos(p) || p.level() == l && g.dentro(p.getX(), p.getY(), p.getZ(), 32)) {
                continue;
            }
            if (grande) {
                Fx.title(p, c, Component.translatable(M + ".aviso.donde", g.centro().getX(), g.centro().getZ()), 0xFF7050);
            } else {
                Plat.msg(p, c, true);
            }
            // la campana suena donde estés (en tu mina, en tu casa...)
            p.level().playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.CAMPANA.get(), SoundSource.PLAYERS, grande ? 0.9F : 0.6F, 1.1F);
        }
    }

    /** Mantiene cargados (o suelta) los chunks de la granja y de alrededor (donde salen los cuervos). */
    public static void forzar(ServerLevel l, Granja g, boolean si) {
        if (!si) {
            if (!g.forzados.isEmpty()) {
                for (long c : g.forzados) {
                    l.setChunkForced((int) c, (int) (c >>> 32), false);
                }
                g.forzados.clear();
            }
            return;
        }
        if (!g.forzados.isEmpty()) {
            return;
        }
        BlockPos c = g.centro();
        int r = g.radio + Oleadas.LEJOS + 4;
        int x0 = (c.getX() - r) >> 4, x1 = (c.getX() + r) >> 4, z0 = (c.getZ() - r) >> 4, z1 = (c.getZ() + r) >> 4;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                l.setChunkForced(x, z, true);
                g.forzados.add((x & 0xFFFFFFFFL) | (long) z << 32); // (x, z) del chunk en un long
            }
        }
    }

    /** Para las pruebas: segundos de calma (0 = lo de la configuración). */
    public static int prueba;

    /** Empieza la temporada (desde la campana). */
    public static void empezarTemporada(ServerLevel l, Granja g) {
        if (g.estado != Granja.Estado.QUIETA) {
            return;
        }
        g.pausada = false;
        g.estado = Granja.Estado.CALMA;
        g.falta = com.harvestcrops.odelin.Historia.calmaPrimera(g, calma(g));
        contar(l, g);
        avisar(l, g, Component.translatable(M + ".aviso.temporada", g.oleada), 0xA0FF90);
        sonar(l, g, ModSounds.CAMPANA.get(), 2F, 1F);
        tocar(l, g, 1);
        guardar(l.getServer());
    }

    /** Pausa la temporada (vuelve a quieta; la oleada que venía se queda). */
    public static void pausar(ServerLevel l, Granja g) {
        if (g.estado == Granja.Estado.OLEADA) {
            return;
        }
        g.estado = Granja.Estado.QUIETA;
        g.pausada = true;
        guardar(l.getServer());
    }

    public static void empezarOleada(ServerLevel l, Granja g) {
        contar(l, g);
        g.estado = Granja.Estado.OLEADA;
        g.ticksOleada = 0;
        g.perdidos = 0;
        g.derrotados = 0;
        g.cultivosInicio = g.cultivos.size();
        g.participantes.clear();
        g.enemigos.clear();
        for (ServerPlayer p : enZona(l, g, 6)) {
            g.participantes.add(p.getUUID());
            com.axeliscore.arma.Armas.llenar(p);
        }
        g.jugadoresAhora = Math.max(1, g.participantes.size());
        Oleadas.preparar(l, g);
        boolean jefe = Oleadas.esJefe(g.oleada);
        avisar(l, g, Component.translatable(jefe ? M + ".aviso.jefe" : M + ".aviso.oleada", g.oleada), jefe ? 0xFF5050 : 0xFFD060);
        avisarMiembros(l, g, Component.translatable(M + ".aviso.atacan"), true);
        sonar(l, g, ModSounds.CAMPANA.get(), 2.5F, 0.8F);
        sonar(l, g, ModSounds.BANDADA.get(), 2.2F, 1F);
        tocar(l, g, 2);
        for (ServerPlayer p : enZona(l, g, 24)) {
            Fx.shake(p, 0.25F, 14);
        }
        HarvestCrops.LOGGER.info("HARVEST_OLEADA empieza {} en {} jugadores={} enemigos={} cultivos={}", g.oleada, g.pos, g.jugadoresAhora,
                g.porSalir, g.cultivosInicio);
        com.harvestcrops.odelin.Historia.oleadaEmpieza(l, g);
    }

    /** La campana se mueve (1 normal, 2 fuerte). */
    public static void tocar(ServerLevel l, Granja g, int fuerza) {
        if (l.getBlockEntity(g.pos) instanceof CampanaBE be) {
            be.tocar(fuerza);
        }
    }

    /** Se acabó la oleada: ganada (se salvó algo) o perdida (se comieron todo). */
    public static void terminar(ServerLevel l, Granja g, boolean ganada) {
        int cual = g.oleada;
        boolean completa = ganada && g.oleada >= Oleadas.RONDAS;
        terminar0(l, g, ganada);
        com.harvestcrops.odelin.Historia.oleadaTermina(l, g, ganada, completa, cual);
    }

    private static void terminar0(ServerLevel l, Granja g, boolean ganada) {
        com.harvestcrops.defensa.Defensas.finOleada(l, g);
        contar(l, g);
        tocar(l, g, 1);
        g.estado = Granja.Estado.RESUMEN;
        g.ticksResumen = 8 * 20;
        g.resultado = ganada ? 1 : 2;
        HarvestCrops.LOGGER.info("HARVEST_FIN ganada={} oleada={} cultivos={}/{} participantes={}", ganada, g.oleada, g.cultivos.size(), g.cultivosInicio,
                g.participantes.size());
        int salvados = Math.max(0, g.cultivosInicio - g.perdidos);
        float k = g.cultivosInicio <= 0 ? 1F : salvados / (float) g.cultivosInicio;
        if (ganada) {
            g.premio = Math.round((25 + 15 * g.oleada) * (0.4F + 0.6F * k) * (1 + 0.25F * g.temporadas));
            for (UUID u : g.participantes) {
                ServerPlayer p = l.getServer().getPlayerList().getPlayer(u);
                if (p != null) {
                    Dinero.sumar(p, g.premio, "oleada");
                    Fx.title(p, Component.translatable(M + ".titulo.ganada", g.oleada), Component.translatable(M + ".titulo.ganada_sub",
                            Math.round(k * 100), g.premio), 0x9CFF7A);
                }
            }
            sonar(l, g, ModSounds.VICTORIA.get(), 1.6F, 1F);
            g.record = Math.max(g.record, g.oleada);
            if (g.oleada >= Oleadas.RONDAS) {
                // temporada completa: premio grande y vuelve a empezar (más difícil)
                for (UUID u : g.participantes) {
                    ServerPlayer p = l.getServer().getPlayerList().getPlayer(u);
                    if (p != null) {
                        int bono = 250 + 100 * g.temporadas;
                        Dinero.sumar(p, bono, "temporada");
                        Fx.title(p, Component.translatable(M + ".titulo.temporada"), Component.translatable(M + ".titulo.temporada_sub", bono),
                                0xFFD84A);
                    }
                }
                g.temporadas++;
                g.oleada = 1;
            } else {
                g.oleada++;
            }
        } else {
            // se comieron todo: cada uno pierde dinero según la oleada y la temporada vuelve a empezar
            // una buena mordida (más en oleadas altas), pero nunca todo: es más tranquilo que un roguelike
            g.premio = -(40 * g.oleada);
            for (UUID u : g.participantes) {
                ServerPlayer p = l.getServer().getPlayerList().getPlayer(u);
                if (p != null) {
                    int quita = Math.min(Dinero.de(p), 40 * g.oleada + Dinero.de(p) / 4);
                    Dinero.sumar(p, -quita, "derrota");
                    Fx.title(p, Component.translatable(M + ".titulo.perdida"), Component.translatable(M + ".titulo.perdida_sub", quita), 0xFF6060);
                    Fx.vignette(p, 0xA0FF2020, 40);
                }
            }
            sonar(l, g, ModSounds.DERROTA.get(), 1.6F, 1F);
            despedir(l, g);
            g.oleada = 1;
        }
        HarvestCrops.LOGGER.info("HARVEST_OLEADA termina ganada={} salvados={}/{} premio={} siguiente={}", ganada, salvados, g.cultivosInicio, g.premio,
                g.oleada);
    }

    /** Los enemigos de la granja se van volando (y desaparecen). */
    public static void despedir(ServerLevel l, Granja g) {
        for (UUID id : new ArrayList<>(g.enemigos)) {
            Entity e = l.getEntity(id);
            if (e instanceof com.harvestcrops.enemigo.Enemigo p) {
                p.irse();
            } else if (e != null) {
                e.discard();
            }
        }
        g.enemigos.clear();
        g.cola.clear();
        g.porSalir = 0;
    }

    /** Llegó o se fue alguien a media oleada: la vida de los enemigos se ajusta (los que ya están heridos conservan su parte). */
    private static void reescalar(ServerLevel l, Granja g) {
        float k = Oleadas.multVida(g);
        for (UUID id : g.enemigos) {
            if (l.getEntity(id) instanceof com.harvestcrops.enemigo.Enemigo p) {
                p.escalar(k);
            }
        }
    }

    // ------------------------------------------------------------------ avisos

    public static void avisar(ServerLevel l, Granja g, Component c, int color) {
        for (ServerPlayer p : enZona(l, g, 32)) {
            Fx.title(p, c, Component.empty(), color);
        }
        for (ServerPlayer p : l.players()) {
            if (!Granjas.valido(p) && g.dentro(p.getX(), p.getY(), p.getZ(), 32)) {
                Fx.title(p, c, Component.empty(), color);
            }
        }
    }

    public static void sonar(ServerLevel l, Granja g, net.minecraft.sounds.SoundEvent s, float vol, float pitch) {
        l.playSound(null, g.pos.getX() + 0.5, g.pos.getY() + 1, g.pos.getZ() + 0.5, s, SoundSource.HOSTILE, vol, pitch);
    }

    /** Un enemigo de la granja murió: cuenta y le paga al que lo derrotó. */
    public static void derrotado(ServerLevel l, Entity e, ServerPlayer quien, int monedas) {
        Granja g = e instanceof com.harvestcrops.enemigo.Enemigo en ? porId(l.getServer(), en.granja()) : null;
        if (g != null) {
            g.enemigos.remove(e.getUUID());
            g.derrotados++;
        }
        if (quien != null && valido(quien)) {
            Dinero.sumar(quien, Math.round(monedas * 1.5F), "enemigo");   // (más dinero: que las mejoras sean opción)
        }
    }

    /** Para pruebas: la granja más cercana a un jugador. */
    public static Granja cercana(ServerPlayer p) {
        Granja mejor = null;
        double md = Double.MAX_VALUE;
        for (Granja g : todas(com.axeliscore.plat.Plat.server(p))) {
            if (!g.dim.equals(dim(p.level()))) {
                continue;
            }
            double d = p.distanceToSqr(g.pos.getX() + 0.5, g.pos.getY(), g.pos.getZ() + 0.5);
            if (d < md) {
                md = d;
                mejor = g;
            }
        }
        return mejor;
    }
}
