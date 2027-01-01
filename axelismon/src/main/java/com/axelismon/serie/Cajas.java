package com.axelismon.serie;

import com.axelismon.Aviso;
import com.axelismon.Axelismon;
import com.axelismon.Banco;
import com.axelismon.CajaPayload;
import com.axelismon.Config;
import com.axelismon.Cosas;
import com.google.gson.Gson;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Las cajas de premios: 4 tipos, cada uno con su llave. Lo que sale se decide y se anota ANTES de que se abra, así que desconectarse no lo cambia ni lo
 * pierde. Los premios están en data/axelismon/cajas.json; un config/axelismon-cajas.json con la misma forma manda sobre ese.
 */
public final class Cajas {
    private Cajas() {
    }

    /**
     * Un premio: dinero, un objeto, un Pokémon ("eevee level=5") o un grupo: al abrir la caja toca uno de los de la lista, todos con la misma
     * suerte (menos los legendarios: mientras más fuerte, más difícil). Si el grupo es de Pokémon, "pokemon" dice cómo salen ("level=20 shiny=yes").
     */
    public static final class Premio {
        public String objeto = "";
        public String pokemon = "";
        public String grupo = "";
        public String nombre = "";
        public int cantidad = 1;
        public long dinero;
        public double peso = 1;
        /** comun, raro, epico o legendario. */
        public String rareza = "comun";

        String clave() {
            return !grupo.isEmpty() ? "grupo" : dinero > 0 ? "moneda" : !pokemon.isEmpty() ? "pokemon:" + pokemon : objeto;
        }

        String texto() {
            if (dinero > 0) {
                return Config.formatear(dinero);
            }
            if (!nombre.isEmpty()) {
                return nombre;
            }
            return pokemon.isEmpty() ? Nombres.objeto(objeto) : Nombres.pokemon(pokemon);
        }

        /** Todos los que pueden tocar, ya con todos sus datos (sin grupo: él mismo). */
        public List<Premio> opciones() {
            List<String> g = grupo.isEmpty() ? null : lista().grupos.get(grupo);
            if (g != null && Lideres.hay && grupo.startsWith("pokemon_")) {
                g = new ArrayList<>(g);
                for (String s : com.axelismon.compat.CobblemonNuevos.de(grupo)) {
                    if (!g.contains(s)) {
                        g.add(s);
                    }
                }
            }
            if (g == null || g.isEmpty()) {
                return List.of(this);
            }
            List<Premio> l = new ArrayList<>();
            for (String s : g) {
                Premio p = new Premio();
                if (s.startsWith("pokemon:")) {
                    p.pokemon = (s.substring(8) + " " + pokemon).trim();
                } else {
                    p.objeto = s;
                }
                p.cantidad = cantidad;
                p.rareza = rareza;
                p.peso = grupo.equals("pokemon_legendaria") && Lideres.hay ? com.axelismon.compat.CobblemonNuevos.suerte(s.substring(8)) : 1;
                l.add(p);
            }
            double total = l.stream().mapToDouble(p -> p.peso).sum();
            l.forEach(p -> p.peso *= peso / total);
            return l;
        }

        Premio uno(RandomSource r) {
            return sortear(opciones(), r);
        }

        boolean bueno() {
            return rareza.equals("epico") || rareza.equals("legendario");
        }
    }

    public static final class Tipo {
        public String nombre = "";
        public String color = "FFFFFF";
        public List<Premio> premios = new ArrayList<>();

        double total() {
            return premios.stream().mapToDouble(x -> Math.max(0, x.peso)).sum();
        }
    }

    private static final class Lugar {
        String tipo = "";
        int zona;
        int x;
        int y;
        int z;
        String mira = "north";
        boolean girada;
    }

    private static final class Lista {
        Map<String, Tipo> cajas = new LinkedHashMap<>();
        Map<String, List<String>> grupos = new HashMap<>();
        List<Lugar> lugares = new ArrayList<>();
        /** Donde había cajas de fábrica en versiones anteriores: se quitan. */
        List<int[]> viejos = new ArrayList<>();
    }

    /** Cuánto dura el espectáculo, en ticks: a los ENTREGA el premio llega al jugador y a los FIN la caja queda libre. */
    private static final int ENTREGA = 104;
    private static final int FIN = 122;
    private static final int TIRA = 26;
    private static final int GANA = 22;
    /** De lo más importante a lo menos. */
    private static final List<String> ORDEN = List.of("legendario", "epico", "raro", "comun");

    private record Abriendo(BlockPos pos, ResourceLocation mundo, java.util.UUID quien, Tipo tipo, Premio premio, int desde, boolean[] dado) {
    }

    private static final List<Abriendo> ABRIENDO = new ArrayList<>();
    private static Lista lista;
    private static int ahora;

    private static Lista lista() {
        if (lista == null) {
            lista = leer();
        }
        return lista;
    }

    private static Lista leer() {
        Gson g = new Gson();
        Lista l = new Lista();
        try (Reader r = new InputStreamReader(Cajas.class.getResourceAsStream("/data/axelismon/cajas.json"), StandardCharsets.UTF_8)) {
            l = g.fromJson(r, Lista.class);
        } catch (Exception e) {
            Axelismon.LOG.error("[Axelismon] No se pudieron leer las cajas", e);
        }
        Path p = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("axelismon-cajas.json");
        if (Files.exists(p)) {
            try (Reader r = Files.newBufferedReader(p)) {
                Lista m = g.fromJson(r, Lista.class);
                l.cajas.putAll(m.cajas);
                l.grupos.putAll(m.grupos);
            } catch (Exception e) {
                Axelismon.LOG.error("[Axelismon] config/axelismon-cajas.json está mal escrito; uso las cajas del mod", e);
            }
        }
        return l;
    }

    public static Map<String, Tipo> tipos() {
        return lista().cajas;
    }

    // ------------------------------------------------------------------ clic en la caja

    static void registrar() {
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTED.register(s -> {
            if (Lideres.hay) {
                com.axelismon.compat.CobblemonNuevos.olvidar();
            }
        });
        // con su llave en la mano se abre; sin ella (o con el clic izquierdo) enseña lo que trae
        UseBlockCallback.EVENT.register((p, w, mano, hit) -> {
            if (p.isSpectator() || !(w.getBlockState(hit.getBlockPos()).getBlock() instanceof Cosas.Caja c)) {
                return InteractionResult.PASS;
            }
            if (p instanceof ServerPlayer sp && mano == InteractionHand.MAIN_HAND) {
                if (sp.getMainHandItem().is(Cosas.LLAVE.get(c.tipo))) {
                    abrir(sp, hit.getBlockPos());
                } else {
                    ver(sp, hit.getBlockPos());
                }
            }
            return InteractionResult.SUCCESS;
        });
        AttackBlockCallback.EVENT.register((p, w, mano, pos, lado) -> {
            if (p.isCreative() || p.isSpectator() || !(w.getBlockState(pos).getBlock() instanceof Cosas.Caja)) {
                return InteractionResult.PASS;
            }
            if (p instanceof ServerPlayer sp) {
                ver(sp, pos);
            }
            return InteractionResult.SUCCESS;
        });
        ServerPlayConnectionEvents.JOIN.register((h, s, server) -> server.execute(() -> entregarTodo(h.getPlayer())));
    }

    private static int llaves(ServerPlayer p, String tipo) {
        int n = 0;
        for (ItemStack s : p.getInventory().items) {
            n += s.is(Cosas.LLAVE.get(tipo)) ? s.getCount() : 0;
        }
        return n + (p.getOffhandItem().is(Cosas.LLAVE.get(tipo)) ? p.getOffhandItem().getCount() : 0);
    }

    static void ver(ServerPlayer p, BlockPos pos) {
        if (!(p.level().getBlockState(pos).getBlock() instanceof Cosas.Caja c) || !tipos().containsKey(c.tipo)) {
            return;
        }
        Tipo t = tipos().get(c.tipo);
        double total = t.total();
        List<String> l = t.premios.stream().sorted(Comparator.comparingInt((Premio x) -> ORDEN.indexOf(x.rareza)).thenComparingDouble(x -> x.peso)).map(x -> escribir(x, x.peso * 100 / total) + "|" + juntos(x, total)).toList();
        int seguro = Config.actual.cajaSegura <= 0 ? 0 : Math.max(1, Config.actual.cajaSegura - Datos.jugador(p.getUUID()).sinSuerte.getOrDefault(c.tipo, 0));
        mandar(p, new CajaPayload(pos, c.tipo, t.nombre, color(t), llaves(p, c.tipo), seguro, -1, 0, "", l));
    }

    private static int color(Tipo t) {
        return Integer.parseInt(t.color, 16);
    }

    private static String escribir(Premio x, double pct) {
        return x.clave() + "|" + x.cantidad + "|" + x.nombre + (x.dinero > 0 ? Config.formatear(x.dinero) : "") + "|" + x.rareza + "|" + numero(pct);
    }

    /** Dos decimales; las cosas muy difíciles, con tres, para que no digan 0. */
    private static String numero(double pct) {
        return String.format(java.util.Locale.ROOT, pct < 0.1 ? "%.3f" : "%.2f", pct).replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    /** Los de un grupo con su porcentaje, como "clave~pct,clave~pct,...": primero los más difíciles. */
    private static String juntos(Premio x, double total) {
        return x.grupo.isEmpty() ? "" : String.join(",", x.opciones().stream().sorted(Comparator.comparingDouble(q -> q.peso)).map(q -> q.clave() + "~" + numero(q.peso * 100 / total)).toList());
    }

    private static void mandar(ServerPlayer p, CajaPayload m) {
        if (p.connection != null && ServerPlayNetworking.canSend(p, CajaPayload.TYPE)) {
            ServerPlayNetworking.send(p, m);
        }
    }

    // ------------------------------------------------------------------ abrir

    static Premio azar(Tipo t, RandomSource r, boolean soloBuenos) {
        List<Premio> l = soloBuenos && t.premios.stream().anyMatch(Premio::bueno) ? t.premios.stream().filter(Premio::bueno).toList() : t.premios;
        return sortear(l, r);
    }

    private static Premio sortear(List<Premio> l, RandomSource r) {
        double x = r.nextDouble() * l.stream().mapToDouble(q -> Math.max(0, q.peso)).sum();
        for (Premio q : l) {
            x -= Math.max(0, q.peso);
            if (x < 0) {
                return q;
            }
        }
        return l.get(l.size() - 1);
    }

    /** Decide el premio (con la garantía, si está encendida) y lleva la cuenta. */
    public static Premio decidir(ServerPlayer p, String tipo) {
        Tipo t = tipos().get(tipo);
        Map<String, Integer> m = Datos.jugador(p.getUUID()).sinSuerte;
        int van = m.getOrDefault(tipo, 0);
        Premio x = azar(t, p.getRandom(), Config.actual.cajaSegura > 0 && van + 1 >= Config.actual.cajaSegura);
        m.put(tipo, x.bueno() ? 0 : van + 1);
        return x.uno(p.getRandom());
    }

    /** La abre si trae su llave, está cerca y nadie más la está abriendo. */
    public static boolean abrir(ServerPlayer p, BlockPos pos) {
        if (!(p.level().getBlockState(pos).getBlock() instanceof Cosas.Caja c) || p.distanceToSqr(pos.getCenter()) > 64 || !tipos().containsKey(c.tipo)) {
            return false;
        }
        Tipo t = tipos().get(c.tipo);
        ResourceLocation mundo = p.level().dimension().location();
        for (Abriendo a : ABRIENDO) {
            if (a.pos.equals(pos) && a.mundo.equals(mundo)) {
                Aviso.no(p, "caja", t.nombre, a.quien.equals(p.getUUID()) ? "Espera a que se cierre" : "La está abriendo alguien más");
                return false;
            }
        }
        if (!quitarLlave(p, c.tipo)) {
            Aviso.no(p, "caja", t.nombre, "Te falta su llave");
            return false;
        }
        Premio x = decidir(p, c.tipo);
        Datos.jugador(p.getUUID()).porEntregar.add(x);
        Datos.cambio();
        Datos.guardar(true);
        ABRIENDO.add(new Abriendo(pos.immutable(), mundo, p.getUUID(), t, x, ahora, new boolean[1]));
        List<String> tira = new ArrayList<>();
        for (int i = 0; i < TIRA; i++) {
            tira.add(escribir(i == GANA ? x : azar(t, p.getRandom(), false).uno(p.getRandom()), 0));
        }
        CajaPayload m = new CajaPayload(pos, c.tipo, t.nombre, color(t), 0, 0, GANA, p.getId(), p.getGameProfile().getName(), tira);
        for (ServerPlayer q : PlayerLookup.around(p.serverLevel(), pos, 64)) {
            mandar(q, m);
        }
        return true;
    }

    private static boolean quitarLlave(ServerPlayer p, String tipo) {
        Item k = Cosas.LLAVE.get(tipo);
        if (p.getMainHandItem().is(k)) {
            p.getMainHandItem().shrink(1);
            return true;
        }
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            if (p.getInventory().getItem(i).is(k)) {
                p.getInventory().getItem(i).shrink(1);
                return true;
            }
        }
        return false;
    }

    static void tick(MinecraftServer s) {
        ahora++;
        for (Abriendo a : List.copyOf(ABRIENDO)) {
            int van = ahora - a.desde;
            if (van >= ENTREGA && !a.dado[0]) {
                a.dado[0] = true;
                ServerPlayer p = s.getPlayerList().getPlayer(a.quien);
                if (p != null) {
                    List<Premio> l = Datos.jugador(a.quien).porEntregar;
                    // el mismo premio pudo haberse leído de nuevo del disco: se busca por igualdad de datos
                    Premio x = l.contains(a.premio) ? a.premio : l.isEmpty() ? null : l.get(0);
                    if (x != null) {
                        l.remove(x);
                        entregar(p, x, a.tipo);
                    }
                }
            }
            if (van >= FIN) {
                ABRIENDO.remove(a);
            }
        }
    }

    private static void entregarTodo(ServerPlayer p) {
        List<Premio> l = Datos.jugador(p.getUUID()).porEntregar;
        if (l.isEmpty() || ABRIENDO.stream().anyMatch(a -> a.quien.equals(p.getUUID()) && !a.dado[0])) {
            return;
        }
        for (Premio x : List.copyOf(l)) {
            l.remove(x);
            entregar(p, x, null);
        }
    }

    /** Hasta qué nivel puede llegar hoy ese jugador: un premio nunca llega más arriba, o no lo podría usar. */
    public static int tope(ServerPlayer p) {
        int n = Config.actual.nivelInicial > 0 ? Config.actual.nivelInicial : 5;
        for (String s : p.getTags()) {
            if (s.matches("cap_\\d{1,3}")) {
                n = Math.max(n, Integer.parseInt(s.substring(4)));
            }
        }
        return n;
    }

    private static final Map<String, Integer> COLORES = Map.of("comun", 0xD5DAE3, "raro", 0x4FA3FF, "epico", 0xB05CFF, "legendario", 0xFFC02E);

    static void entregar(ServerPlayer p, Premio x, Tipo t) {
        String que = x.texto() + (x.cantidad > 1 && x.dinero <= 0 ? " ×" + x.cantidad : "");
        if (x.dinero > 0) {
            Banco.depositar(p.getUUID(), x.dinero);
        } else if (!x.pokemon.isEmpty()) {
            if (!Lideres.hay || !com.axelismon.compat.CobblemonLideres.regalar(p, x.pokemon, tope(p))) {
                Axelismon.LOG.error("[Axelismon] No se pudo entregar el Pokémon {}", x.pokemon);
            }
        } else {
            Lideres.objeto(p, x.objeto, x.cantidad, null);
        }
        Datos.cambio();
        Datos.guardar(true);
        String caja = t == null ? "Premio pendiente" : t.nombre;
        Axelismon.LOG.info("[Axelismon] {}: {} ganó {} ({})", caja, p.getGameProfile().getName(), que, x.rareza);
        int color = COLORES.getOrDefault(x.rareza, 0xFFFFFF);
        if (x.rareza.equals("legendario") && p.getServer() != null) {
            Aviso.todos(p.getServer(), "", Aviso.Icono.ESTRELLA, color, "¡Legendario!", p.getGameProfile().getName() + " sacó " + que, "medalla");
        } else {
            Aviso.mandar(p, "", Aviso.Icono.ESTRELLA, color, caja, que, "");
        }
    }

    // ------------------------------------------------------------------ las de la isla

    /** Pone las cajas de fábrica en Meridian Vale, una sola vez cada una (si luego la mueven o la quitan, no regresa). */
    static void segundo(MinecraftServer s) {
        Datos d = Datos.get();
        if (!d.cupulas.containsKey("zona2") || !d.cupulas.containsKey("gimnasio1")) {
            return;
        }
        ServerLevel w = s.overworld();
        for (int[] v : lista().viejos) {
            BlockPos p = new BlockPos(v[0], v[1], v[2]);
            if (w.isLoaded(p) && d.cajasPuestas.add("fuera " + p.toShortString())) {
                if (w.getBlockState(p).getBlock() instanceof Cosas.Caja) {
                    w.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
                Datos.cambio();
            }
        }
        for (Lugar q : lista().lugares) {
            BlockPos p = new BlockPos(q.x, q.y, q.z);
            String k = q.tipo + " " + p.toShortString();
            if (d.cajasPuestas.contains(k) || !w.isLoaded(p) || Mercado.falta(p)) {
                continue;
            }
            d.cajasPuestas.add(k);
            Datos.cambio();
            if (w.getBlockState(p).canBeReplaced()) {
                poner(w, p, q.tipo, q.zona, Direction.byName(q.mira));
                if (q.girada) {
                    w.setBlock(p, w.getBlockState(p).setValue(Cosas.Caja.GIRADA, true), Block.UPDATE_ALL);
                }
            } else {
                Axelismon.LOG.warn("[Axelismon] No cupo la caja {} en {}", q.tipo, p.toShortString());
            }
        }
    }

    static void poner(Level w, BlockPos p, String tipo, int zona, Direction mira) {
        w.setBlock(p, Cosas.CAJA.get(tipo).defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, mira == null || mira.getAxis().isVertical() ? Direction.NORTH : mira)
                .setValue(Cosas.Caja.ZONA, Math.max(0, Math.min(9, zona))), Block.UPDATE_ALL);
    }

    // ------------------------------------------------------------------ comandos

    private static RequiredArgumentBuilder<CommandSourceStack, String> cual() {
        return Commands.argument("tipo", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(Cosas.CAJAS, b));
    }

    static void comandos(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("caja").requires(x -> x.hasPermission(2))
                .then(Commands.literal("poner").then(cual().executes(c -> poner(c, 0))
                        .then(Commands.argument("zona", IntegerArgumentType.integer(0, 9)).executes(c -> poner(c, IntegerArgumentType.getInteger(c, "zona"))))))
                .then(Commands.literal("quitar").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    if (p.pick(8, 0, false) instanceof net.minecraft.world.phys.BlockHitResult h && p.level().getBlockState(h.getBlockPos()).getBlock() instanceof Cosas.Caja) {
                        p.level().setBlock(h.getBlockPos(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                        return Parcelas.di(c.getSource(), "Caja quitada.", 1);
                    }
                    return Parcelas.di(c.getSource(), "Mira una caja de cerca.", 0);
                }))
                .then(Commands.literal("llave").then(Commands.argument("jugadores", EntityArgument.players()).then(cual().executes(c -> llave(c, 1))
                        .then(Commands.argument("cantidad", IntegerArgumentType.integer(1, 640)).executes(c -> llave(c, IntegerArgumentType.getInteger(c, "cantidad"))))))));
    }

    private static int poner(CommandContext<CommandSourceStack> c, int zona) {
        String t = StringArgumentType.getString(c, "tipo");
        if (!Cosas.CAJA.containsKey(t)) {
            return Parcelas.di(c.getSource(), "Solo hay: " + String.join(", ", Cosas.CAJAS), 0);
        }
        // mira hacia donde estaba viendo la persona, pero de frente a ella
        poner(c.getSource().getLevel(), BlockPos.containing(c.getSource().getPosition()), t, zona, Direction.fromYRot(c.getSource().getRotation().y).getOpposite());
        return Parcelas.di(c.getSource(), "Caja puesta.", 1);
    }

    private static int llave(CommandContext<CommandSourceStack> c, int n) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        String t = StringArgumentType.getString(c, "tipo");
        if (!Cosas.LLAVE.containsKey(t)) {
            return Parcelas.di(c.getSource(), "Solo hay: " + String.join(", ", Cosas.CAJAS), 0);
        }
        var l = EntityArgument.getPlayers(c, "jugadores");
        for (ServerPlayer p : l) {
            Lideres.objeto(p, "axelismon:llave_" + t, n, null);
        }
        return Parcelas.di(c.getSource(), "Listo.", l.size());
    }
}
