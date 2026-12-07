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

    /** Se puso una campana: nace una granja (si no choca con otra). Devuelve null si choca. */
    public static Granja crear(ServerLevel l, BlockPos pos, ServerPlayer quien) {
        Granja g = new Granja();
        g.dim = dim(l);
        g.pos = pos.immutable();
        g.radio = CFG.num("radio_inicial", 16, 6, 32, "Radio de la zona de una granja nueva (bloques)");
        BlockState st = l.getBlockState(pos);
        if (st.getBlock() instanceof CampanaBlock) {
            g.dir = st.getValue(CampanaBlock.FRENTE).get2DDataValue();
        }
        BlockPos c = g.centro();
        for (Granja o : todas(l.getServer())) {
            if (o.dim.equals(dim(l)) && o.centro().distSqr(c) < (double) (o.radio + g.radio + 2) * (o.radio + g.radio + 2)) {
                return null;
            }
        }
        if (quien != null) {
            g.dueno = quien.getUUID();
            g.duenoNombre = quien.getGameProfile().getName();
            g.miembros.add(quien.getUUID());
        }
        LISTA.add(g);
        contar(l, g);
        guardar(l.getServer());
        HarvestCrops.LOGGER.info("HARVEST_GRANJA nueva en {} de {}", pos, g.duenoNombre);
        com.harvestcrops.odelin.Historia.granjaNueva(l, g, quien);
        return g;
    }

    /** Se quitó la campana: la granja desaparece (y sus enemigos se van). */
    public static void quitar(ServerLevel l, BlockPos pos) {
        Granja g = deCampana(l, pos);
        if (g == null) {
            return;
        }
        despedir(l, g);
        forzar(l, g, false);
        LISTA.remove(g);
        guardar(l.getServer());
        HarvestCrops.LOGGER.info("HARVEST_GRANJA quitada en {}", pos);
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

    /** Cuenta los cultivos de la zona (y cuántos están maduros). */
    public static void contar(ServerLevel l, Granja g) {
        g.cultivos.clear();
        g.maduros = 0;
        int r = g.radio;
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
            if (i < 5 && com.harvestcrops.defensa.Defensas.cuidado(l, g, p)) {
                continue; // lo cuida un espantapájaros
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
            if (!(l.getBlockState(g.pos).getBlock() instanceof CampanaBlock)) {
                // la campana ya no está (la quitaron sin romperla, por ejemplo con comandos)
                despedir(l, g);
                forzar(l, g, false);
                LISTA.remove(g);
                cambio = true;
                continue;
            }
            if (reloj % 40 == (Math.abs(g.id.hashCode()) % 40)) {
                contar(l, g);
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
        int min = HarvestCrops.PRUEBA ? 1 : CFG.num("calma_minutos", 20, 1, 240, "Minutos entre oleadas (cada granja puede elegir otro en su campana)");
        int seg = g.calmaMin > 0 ? g.calmaMin * 60 : min * 60;
        return Math.max(10, prueba > 0 ? prueba : seg) * 20;
    }

    /** Lo que se puede elegir en la campana (minutos entre oleadas). */
    public static final int[] INTERVALOS = HarvestCrops.PRUEBA ? new int[] {1, 2, 5, 20} : new int[] {10, 20, 30, 60};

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
            g.premio = Math.round((15 + 10 * g.oleada) * (0.4F + 0.6F * k) * (1 + 0.25F * g.temporadas));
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
            Dinero.sumar(quien, monedas, "enemigo");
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
