package com.axelismon.serie;

import com.axelismon.Aviso;
import com.axelismon.Axelismon;
import com.axelismon.Banco;
import com.axelismon.CharlaPayload;
import com.axelismon.Config;
import com.axelismon.RespuestaPayload;
import com.axelismon.compat.CobblemonLideres;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Los líderes de gimnasio y sus ayudantes: los mantiene parados en su lugar, hablan, pelean (con los NPC propios de Cobblemon) y pagan. La primera
 * victoria da la medalla y el premio grande; después se puede pelear las veces que sea, pero solo hay premio (chico) una vez al día.
 */
public final class Lideres {
    private Lideres() {
    }

    /** Si está Cobblemon; sin él no hay personajes. */
    static boolean hay;
    private static final String MARCA = "axelismon_lider_";
    private static final double ALCANCE = 9;

    /** Lo que alguien va a decir al terminar la batalla. */
    private record Pendiente(int cuando, String id, String que, List<String> premios) {
    }

    private static final Map<UUID, Pendiente> PENDIENTES = new HashMap<>();
    private static int ahora;

    static void registrar() {
        UseEntityCallback.EVENT.register((p, w, mano, e, golpe) -> {
            if (!hay || !(p instanceof ServerPlayer sp)) {
                return InteractionResult.PASS;
            }
            Entrenador t = de(e);
            if (t == null) {
                return InteractionResult.PASS;
            }
            if (mano == InteractionHand.MAIN_HAND && !sp.isSpectator()) {
                hablar(sp, e, t);
            }
            return InteractionResult.SUCCESS;
        });
        ServerPlayNetworking.registerGlobalReceiver(RespuestaPayload.TYPE, (r, c) -> {
            if (hay && "pelear".equals(r.opcion())) {
                pelear(c.player(), r.id());
            } else if ("permisos".equals(r.opcion())) {
                Permisos.ventanilla(c.player());
            } else if (r.id().equals("permiso")) {
                Permisos.comprar(c.player(), Permisos.de(r.opcion()));
            } else if (r.id().equals("equipo")) {
                Equipos.pide(c.player(), r.opcion());
            } else if (r.id().equals("mapa")) {
                Torres.pide(c.player(), r.opcion());
            } else if (r.id().equals("vuelo")) {
                Vuelos.pide(c.player(), r.opcion());
            } else if ("abrir".equals(r.opcion()) && r.id().startsWith("caja:")) {
                try {
                    Cajas.abrir(c.player(), BlockPos.of(Long.parseLong(r.id().substring(5))));
                } catch (NumberFormatException e) {
                    Axelismon.LOG.debug("Caja sin posición: {}", r.id());
                }
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> PENDIENTES.remove(h.getPlayer().getUUID()));
    }

    /** Qué entrenador es ese personaje, o null. */
    public static Entrenador de(Entity e) {
        for (String m : e.getTags()) {
            if (m.startsWith(MARCA)) {
                return Entrenador.todos().get(m.substring(MARCA.length()));
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ que estén en su lugar

    /** Los lugares de fábrica en Meridian Vale, sin mover a los que ya tengan uno. */
    static void colocar(Datos d) {
        for (Entrenador e : Entrenador.todos().values()) {
            if (!d.lideres.containsKey(e.id)) {
                Datos.Puesto q = new Datos.Puesto();
                q.x = e.puesto[0];
                q.y = e.puesto[1];
                q.z = e.puesto[2];
                q.giro = (float) e.puesto[3];
                d.lideres.put(e.id, q);
            }
        }
    }

    static void segundo(MinecraftServer s) {
        if (!hay) {
            return;
        }
        Datos.get().lideres.forEach((id, q) -> {
            Entrenador t = Entrenador.todos().get(id);
            ServerLevel w = mundo(s, q);
            if (t == null || w == null) {
                return;
            }
            BlockPos b = BlockPos.containing(q.x, q.y, q.z);
            if (!w.isLoaded(b) || !w.areEntitiesLoaded(ChunkPos.asLong(b))) {
                return;
            }
            revisar(w, t, q);
        });
    }

    private static ServerLevel mundo(MinecraftServer s, Datos.Puesto q) {
        ResourceLocation r = ResourceLocation.tryParse(q.mundo);
        return r == null ? null : s.getLevel(ResourceKey.create(Registries.DIMENSION, r));
    }

    private static Entity actual(ServerLevel w, Datos.Puesto q) {
        try {
            Entity e = q.quien.isEmpty() ? null : w.getEntity(UUID.fromString(q.quien));
            return e == null || e.isRemoved() ? null : e;
        } catch (IllegalArgumentException x) {
            return null;
        }
    }

    /** Uno solo, en su lugar y con su ficha al día. */
    public static Entity revisar(ServerLevel w, Entrenador t, Datos.Puesto q) {
        Entity e = actual(w, q);
        for (Entity o : w.getEntities((Entity) null, AABB.ofSize(new Vec3(q.x, q.y + 1, q.z), 12, 8, 12), x -> x.getTags().contains(MARCA + t.id))) {
            if (e == null) {
                e = o;
            } else if (o != e) {
                o.discard();
            }
        }
        boolean peleando = e != null && CobblemonLideres.peleando(e);
        if (e != null && !peleando && !e.getTags().contains(t.huella)) {
            e.discard();
            e = null;
        }
        if (e == null) {
            e = CobblemonLideres.crear(w, t, q.x, q.y, q.z, q.giro);
            if (e == null) {
                return null;
            }
            e.addTag(MARCA + t.id);
            e.addTag(t.huella);
            w.addFreshEntity(e);
        } else if (!peleando && e.position().distanceToSqr(q.x, q.y, q.z) > 0.04) {
            e.moveTo(q.x, q.y, q.z, q.giro, 0);
            e.setDeltaMovement(Vec3.ZERO);
        }
        if (!e.getStringUUID().equals(q.quien)) {
            q.quien = e.getStringUUID();
            Datos.cambio();
        }
        return e;
    }

    // ------------------------------------------------------------------ hablar

    /** Qué le diría ahora: la clave de sus textos. Las que permiten pelear son hola, otra y practica. */
    public static String estado(ServerPlayer p, Entrenador t) {
        if (!t.torre && !t.campamento && Serie.empezo() && Serie.dia() < t.gimnasio && !p.isCreative()) {
            return "cerrado";
        }
        Map<String, String> v = Datos.jugador(p.getUUID()).vencidos;
        if (!v.containsKey(t.id)) {
            return v.keySet().containsAll(t.necesita) ? "hola" : "falta";
        }
        return t.diario != null && v.get(t.id).equals(Serie.hoy().toString()) && t.textos.containsKey("practica") ? "practica" : "otra";
    }

    public static void hablar(ServerPlayer p, Entity e, Entrenador t) {
        if (CobblemonLideres.enBatalla(p)) {
            return;
        }
        PENDIENTES.remove(p.getUUID());
        if (!t.oficio.isEmpty()) {
            decir(p, e, t, "hola", t.textos.getOrDefault("hola", List.of("...")), List.of(t.oficio + "|Ver los " + t.oficio, "no|Hasta luego"), List.of());
            return;
        }
        String q = estado(p, t);
        boolean puede = q.equals("hola") || q.equals("otra") || q.equals("practica");
        if (puede) {
            int vivos = CobblemonLideres.vivos(p);
            if (vivos <= 0) {
                decir(p, e, t, "", List.of(vivos < 0 ? "¿Y tus Pokémon? No pensarás pelear tú, ¿o sí?"
                        : "Tus Pokémon ya no se mantienen de pie. Cúralos y regresa, aquí te espero."), List.of("no|Está bien"), List.of());
                return;
            }
        }
        decir(p, e, t, q, t.textos.getOrDefault(q, List.of("...")), puede ? List.of("pelear|¡A luchar!", "no|Todavía no") : List.of("no|Entendido"), List.of());
    }

    private static void decir(ServerPlayer p, Entity e, Entrenador t, String voz, List<String> lineas, List<String> botones, List<String> premios) {
        Map<String, String> v = Datos.jugador(p.getUUID()).vencidos;
        List<String> faltan = t.necesita.stream().filter(n -> !v.containsKey(n)).map(n -> Entrenador.todos().get(n).nombre).toList();
        Datos.Cupula z = Datos.get().cupulas.get("zona" + (t.gimnasio + 1));
        String[] nombres = Config.actual.medallasNombres;
        List<String> l = lineas.stream().map(x -> x.replace("{faltan}", String.join(" y a ", faltan)).replace("{dia}", String.valueOf(t.gimnasio))
                .replace("{jugador}", p.getGameProfile().getName()).replace("{zona}", z == null || z.titulo.isEmpty() ? "la siguiente ciudad" : z.titulo)
                .replace("{siguiente}", t.gimnasio < nombres.length ? nombres[t.gimnasio] : "todos")).toList();
        if (p.connection != null && ServerPlayNetworking.canSend(p, CharlaPayload.TYPE)) {
            ServerPlayNetworking.send(p, new CharlaPayload(e.getId(), t.id, t.nombre, t.rango, t.color(), t.tono, voz.isEmpty() ? "" : t.id + "." + voz, l, botones, premios));
        }
    }

    /** ¿Está frente a alguien que atiende eso? */
    static boolean frente(ServerPlayer p, String oficio) {
        return Entrenador.todos().values().stream().filter(t -> t.oficio.equals(oficio)).map(t -> Datos.get().lideres.get(t.id))
                .anyMatch(q -> q != null && p.level().dimension().location().toString().equals(q.mundo) && p.distanceToSqr(q.x, q.y, q.z) < ALCANCE * ALCANCE);
    }

    /** Eligió pelear: se vuelve a revisar todo, porque el cliente puede mandar lo que quiera. */
    public static boolean pelear(ServerPlayer p, String id) {
        Entrenador t = Entrenador.todos().get(id);
        Datos.Puesto q = Datos.get().lideres.get(id);
        if (t == null || q == null || !hay || !t.oficio.isEmpty()) {
            return false;
        }
        Entity e = actual(p.serverLevel(), q);
        String que = estado(p, t);
        if (e == null || e.distanceTo(p) > ALCANCE || que.equals("cerrado") || que.equals("falta") || CobblemonLideres.enBatalla(p)) {
            return false;
        }
        String error = CobblemonLideres.retar(p, e, t);
        if (error != null) {
            Aviso.no(p, "lider", "Ahora no", error);
        }
        return error == null;
    }

    // ------------------------------------------------------------------ al terminar

    /** Terminó la batalla contra ese entrenador. */
    public static void termino(ServerPlayer p, String id, boolean gano) {
        Entrenador t = Entrenador.todos().get(id);
        if (t == null) {
            return;
        }
        if (!gano) {
            PENDIENTES.put(p.getUUID(), new Pendiente(ahora + 50, id, "gana", List.of()));
            return;
        }
        Datos.Jugador j = Datos.jugador(p.getUUID());
        String hoy = Serie.hoy().toString();
        String antes = j.vencidos.get(id);
        List<String> dados = new ArrayList<>();
        String que;
        if (antes == null) {
            que = "pierde";
            j.vencidos.put(id, hoy);
            if (t.lider) {
                medalla(p, t);
            }
            dar(p, t.premio, dados);
            confeti(p);
            if (t.torre) {
                Torres.descubrir(p, t.gimnasio);
            }
        } else if (t.diario != null && !hoy.equals(antes)) {
            que = "pierde_otra";
            j.vencidos.put(id, hoy);
            dar(p, t.diario, dados);
        } else {
            que = t.diario != null && t.textos.containsKey("pierde_practica") ? "pierde_practica" : "pierde_otra";
        }
        Datos.cambio();
        Datos.guardar(false);
        Axelismon.LOG.info("[Axelismon] {} venció a {} ({}): {}", p.getGameProfile().getName(), t.nombre, que, dados);
        PENDIENTES.put(p.getUUID(), new Pendiente(ahora + 50, id, que, dados));
    }

    private static void medalla(ServerPlayer p, Entrenador t) {
        Medallas.cambiar(p, t.gimnasio, true);
        Datos.Cupula z = Datos.get().cupulas.get("zona" + (t.gimnasio + 1));
        anunciar(p, t, z);
        if (z != null && Cupulas.falta(p, z) == null) {
            Aviso.mandar(p, "pase", Aviso.Icono.BROTE, Aviso.VERDE, "Camino abierto", "Ya puedes entrar a " + (z.titulo.isEmpty() ? "la zona " + (t.gimnasio + 1) : z.titulo), "");
        }
    }

    /** A todos, en el chat: quién lo venció, hasta qué nivel puede entrenar ahora y a dónde puede ir. */
    private static void anunciar(ServerPlayer p, Entrenador t, Datos.Cupula z) {
        int n = t.gimnasio;
        int[] tope = Config.actual.medallasTope;
        var gris = net.minecraft.ChatFormatting.GRAY;
        var oro = net.minecraft.ChatFormatting.GOLD;
        var m = net.minecraft.network.chat.Component.literal("★ ").withStyle(oro)
                .append(net.minecraft.network.chat.Component.literal(p.getGameProfile().getName()).withStyle(net.minecraft.ChatFormatting.WHITE, net.minecraft.ChatFormatting.BOLD))
                .append(net.minecraft.network.chat.Component.literal(" venció a ").withStyle(gris)).append(net.minecraft.network.chat.Component.literal(t.nombre).withStyle(oro))
                .append(net.minecraft.network.chat.Component.literal(" y ganó la medalla " + n + ". ¡Felicidades!").withStyle(gris));
        p.server.getPlayerList().broadcastSystemMessage(m, false);
        if (n <= tope.length) {
            p.server.getPlayerList().broadcastSystemMessage(net.minecraft.network.chat.Component.literal("   Sus Pokémon ya pueden llegar al nivel " + tope[n - 1]
                    + (z != null && !z.titulo.isEmpty() ? " y su próximo destino es " + z.titulo + "." : ".")).withStyle(gris), false);
        }
    }

    private static void dar(ServerPlayer p, Entrenador.Premio x, List<String> dados) {
        if (x.dinero > 0) {
            Banco.depositar(p.getUUID(), x.dinero);
            dados.add("moneda|" + x.dinero + "|" + Config.formatear(x.dinero));
        }
        Map<String, Integer> o = new java.util.LinkedHashMap<>(x.objetos);
        if (x.llave > 0 && p.getRandom().nextDouble() < x.llave) {
            o.merge("axelismon:llave_comun", 1, Integer::sum);
        }
        o.forEach((n, c) -> objeto(p, n, c, dados));
    }

    /** Al inventario; lo que no quepa cae a sus pies. */
    static void objeto(ServerPlayer p, String n, int c, List<String> dados) {
        var item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(n)).orElse(null);
        if (item == null) {
            Axelismon.LOG.warn("[Axelismon] No existe el premio {}", n);
            return;
        }
        for (int q = c; q > 0; ) {
            ItemStack s = new ItemStack(item, Math.min(q, new ItemStack(item).getMaxStackSize()));
            q -= s.getCount();
            if (!p.getInventory().add(s) || !s.isEmpty()) {
                p.drop(s, false);
            }
        }
        if (dados != null) {
            dados.add(n + "|" + c + "|");
        }
    }

    private static void confeti(ServerPlayer p) {
        p.serverLevel().sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 0.3, p.getZ(), 14, 1.6, 0.2, 1.6, 0.05);
        p.serverLevel().sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY() + 0.8, p.getZ(), 18, 1.6, 0.6, 1.6, 0);
    }

    static void tick(MinecraftServer s) {
        ahora++;
        if (PENDIENTES.isEmpty()) {
            return;
        }
        for (UUID u : List.copyOf(PENDIENTES.keySet())) {
            Pendiente x = PENDIENTES.get(u);
            ServerPlayer p = s.getPlayerList().getPlayer(u);
            if (x.cuando > ahora || p != null && CobblemonLideres.enBatalla(p)) {
                continue;
            }
            PENDIENTES.remove(u);
            Entrenador t = Entrenador.todos().get(x.id);
            Datos.Puesto q = Datos.get().lideres.get(x.id);
            Entity e = p == null || q == null ? null : actual(p.serverLevel(), q);
            if (e != null && e.distanceTo(p) < 24) {
                decir(p, e, t, x.que, t.textos.getOrDefault(x.que, List.of("...")), List.of("no|Adiós"), x.premios);
            }
        }
    }

    /** Las primeras Poké Balls, al elegir el inicial. */
    public static void primerasPokeBalls(ServerPlayer p) {
        Datos.Jugador j = Datos.jugador(p.getUUID());
        int n = Config.actual.pokeBallsIniciales;
        if (j.pokeBalls || n <= 0) {
            return;
        }
        j.pokeBalls = true;
        Datos.cambio();
        objeto(p, "cobblemon:poke_ball", n, null);
        Aviso.mandar(p, "", Aviso.Icono.BROTE, Aviso.VERDE, "Para empezar", "Tienes " + n + " Poké Balls: cuídalas", "mision");
    }

    // ------------------------------------------------------------------ comandos

    private static RequiredArgumentBuilder<CommandSourceStack, String> cual() {
        return Commands.argument("cual", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(Entrenador.todos().keySet(), b));
    }

    static void comandos(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("lider").requires(x -> x.hasPermission(2))
                .then(Commands.literal("lista").executes(c -> {
                    for (Entrenador e : Entrenador.todos().values()) {
                        Datos.Puesto q = Datos.get().lideres.get(e.id);
                        Parcelas.di(c.getSource(), e.id + ": " + e.nombre + ", " + e.rango + (q == null ? " (sin lugar)" : " en " + (int) q.x + " " + (int) q.y + " " + (int) q.z), 1);
                    }
                    return Datos.get().lideres.size();
                }))
                .then(Commands.literal("poner").then(cual().executes(c -> poner(c, c.getSource().getPosition(), c.getSource().getRotation().y))
                        .then(Commands.argument("donde", Vec3Argument.vec3(false)).then(Commands.argument("giro", DoubleArgumentType.doubleArg(-360, 360))
                                .executes(c -> poner(c, Vec3Argument.getVec3(c, "donde"), (float) DoubleArgumentType.getDouble(c, "giro")))))))
                .then(Commands.literal("quitar").then(cual().executes(c -> {
                    String id = StringArgumentType.getString(c, "cual");
                    if (!sacar(c.getSource().getServer(), id)) {
                        return Parcelas.di(c.getSource(), "No está puesto.", 0);
                    }
                    return Parcelas.di(c.getSource(), "Listo, ya no está.", 1);
                })))
                .then(Commands.literal("ganar").then(cual().then(Commands.argument("jugador", EntityArgument.player()).executes(c -> {
                    termino(EntityArgument.getPlayer(c, "jugador"), StringArgumentType.getString(c, "cual"), true);
                    return Parcelas.di(c.getSource(), "Cuenta como victoria.", 1);
                }))))
                .then(Commands.literal("olvidar").then(Commands.argument("jugador", EntityArgument.player()).executes(c -> {
                    Datos.jugador(EntityArgument.getPlayer(c, "jugador").getUUID()).vencidos.clear();
                    Datos.cambio();
                    return Parcelas.di(c.getSource(), "Nadie recuerda haber perdido contra él (las medallas se quitan con /medalla quitar).", 1);
                }))));
    }

    private static int poner(CommandContext<CommandSourceStack> c, Vec3 v, float giro) {
        String id = StringArgumentType.getString(c, "cual");
        Entrenador t = Entrenador.todos().get(id);
        if (t == null) {
            return Parcelas.di(c.getSource(), "Solo existen: " + String.join(", ", Entrenador.todos().keySet()), 0);
        }
        sacar(c.getSource().getServer(), id);
        Datos.Puesto q = new Datos.Puesto();
        q.mundo = c.getSource().getLevel().dimension().location().toString();
        q.x = v.x;
        q.y = v.y;
        q.z = v.z;
        q.giro = giro;
        Datos.get().lideres.put(id, q);
        Datos.cambio();
        return Parcelas.di(c.getSource(), t.nombre + " se queda aquí.", 1);
    }

    private static boolean sacar(MinecraftServer s, String id) {
        Datos.Puesto q = Datos.get().lideres.remove(id);
        if (q == null) {
            return false;
        }
        ServerLevel w = mundo(s, q);
        Entity e = w == null ? null : actual(w, q);
        if (e != null) {
            e.discard();
        }
        Datos.cambio();
        return true;
    }
}
