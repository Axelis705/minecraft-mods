package com.axelismon.serie;

import com.axelismon.Axelismon;
import com.axelismon.Cerrada;
import com.axelismon.Config;
import com.axelismon.CupulasPayload;
import com.axelismon.Muro;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.coordinates.ColumnPosArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ColumnPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Cúpulas invisibles: zonas donde no se puede entrar hasta que llegue su día y se tenga la medalla que piden. No se ven; al acercarse sale un aviso.
 * Solo actúan con la serie empezada, y nunca con creativo o espectador. El cliente choca con ellas (ver {@link Muro}); aquí se revisa de verdad y
 * se regresa a quien entre por otro medio (perlas, comandos, trampas).
 */
public final class Cupulas {
    private Cupulas() {
    }

    private static final Map<UUID, List<Cerrada>> ENVIADO = new HashMap<>();
    private static final Map<UUID, Vec3> ULTIMO = new HashMap<>();

    static void registrar() {
        PayloadTypeRegistry.playS2C().register(CupulasPayload.TYPE, CupulasPayload.CODEC);
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> {
            UUID id = h.getPlayer().getUUID();
            ENVIADO.remove(id);
            ULTIMO.remove(id);
        });
    }

    /** Los colores de la imagen guía, por zona. */
    private static final int[] COLORES = {0x3FA34D, 0xF06AAE, 0xF2B02E, 0x2FB4F2, 0xA98BF5, 0xE04BC0, 0xFF6240, 0xD9A066, 0xFFD23F};

    /** Lo que se lee en la pared: por qué no puede entrar, o null si ya puede. */
    public static String falta(ServerPlayer p, Datos.Cupula c) {
        if ("abierta".equals(c.forzada) || Serie.dia() == 0) {
            return null;
        }
        if ("cerrada".equals(c.forzada)) {
            return "Cerrada por ahora";
        }
        if (Serie.dia() < c.dia) {
            return "Abre el día " + c.dia;
        }
        if (c.medalla > 0 && !p.getTags().contains("medalla_" + c.medalla)) {
            return "Primero vence a " + Medallas.nombre(p, c.medalla);
        }
        return null;
    }

    private static boolean libre(ServerPlayer p) {
        return p.isCreative() || p.isSpectator() || p.level().dimension() != Level.OVERWORLD;
    }

    /** Las zonas cerradas para este jugador. */
    public static List<Cerrada> cerradas(ServerPlayer p) {
        List<Cerrada> l = new ArrayList<>();
        if (!libre(p)) {
            Datos.get().cupulas.forEach((n, c) -> {
                String f = falta(p, c);
                if (f != null) {
                    int zona = numero(n, "zona");
                    int gim = numero(n, "gimnasio");
                    int de = Math.max(zona, gim);
                    l.add(new Cerrada(new Muro(c.x0, c.z0, c.x1, c.z1), c.suelo, de > 0 && de <= COLORES.length ? COLORES[de - 1] : 0xB58CF0,
                            zona > 0 ? "Zona " + zona : gim > 0 ? "Gimnasio " + gim : nombre(n, c), f));
                }
            });
        }
        return l;
    }

    /** "zona4" → 4; las demás, 0. */
    private static int numero(String clave, String tipo) {
        return clave.matches(tipo + "[0-9]{1,2}") ? Integer.parseInt(clave.substring(tipo.length())) : 0;
    }

    private static String nombre(String clave, Datos.Cupula c) {
        int g = numero(clave, "gimnasio");
        if (g > 0 && c.titulo.isEmpty() && g <= Config.actual.medallasNombres.length) {
            return "Gimnasio de " + Config.actual.medallasNombres[g - 1];
        }
        return c.titulo.isEmpty() ? Zonas.bonito(clave) : c.titulo;
    }

    static void tick(MinecraftServer s, int reloj) {
        if (Datos.get().cupulas.isEmpty() && ENVIADO.isEmpty()) {
            return;
        }
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            revisar(p, reloj);
        }
    }

    /** Devuelve true si tuvo que sacarlo de una zona cerrada. */
    public static boolean revisar(ServerPlayer p, int reloj) {
        List<Cerrada> l = cerradas(p);
        if (!l.equals(ENVIADO.getOrDefault(p.getUUID(), List.of())) && p.connection != null && ServerPlayNetworking.canSend(p, CupulasPayload.TYPE)) {
            ENVIADO.put(p.getUUID(), l);
            ServerPlayNetworking.send(p, new CupulasPayload(l));
        }
        if (l.isEmpty() || p.isDeadOrDying()) {
            ULTIMO.remove(p.getUUID());
            return false;
        }
        List<Muro> muros = l.stream().map(Cerrada::muro).toList();
        Entity e = p.getRootVehicle();
        Muro cerca = null;
        double menor = 0.5;
        for (Muro m : muros) {
            double d = Math.min(m.distancia(p.getX(), p.getZ()), m.distancia(e.getX(), e.getZ()));
            if (d < menor) {
                menor = d;
                cerca = m;
            }
        }
        if (cerca == null) {
            ULTIMO.put(p.getUUID(), p.position());
            return false;
        }
        if (menor > -0.2) {
            return false;
        }
        sacar(p, cerca, muros);
        return true;
    }

    private static void sacar(ServerPlayer p, Muro m, List<Muro> muros) {
        Vec3 a = ULTIMO.get(p.getUUID());
        if (a == null || a.distanceTo(p.position()) > 400 || muros.stream().anyMatch(x -> x.distancia(a.x, a.z) < 0)) {
            // no se sabe por dónde entró (por ejemplo, se desconectó ahí): a la orilla más cercana, sobre el suelo
            Vec3 n = m.afuera(p.getX(), p.getZ());
            double d = m.distancia(p.getX(), p.getZ());
            double x = p.getX() + n.x * (3 - d);
            double z = p.getZ() + n.z * (3 - d);
            ServerLevel w = p.serverLevel();
            w.getChunk((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4);
            mover(p, new Vec3(x, w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z)), z));
        } else {
            mover(p, a);
        }
        Axelismon.LOG.info("[Axelismon] {} salió de una zona cerrada", p.getGameProfile().getName());
    }

    private static void mover(ServerPlayer p, Vec3 a) {
        p.stopRiding();
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0;
        if (p.connection == null) {
            p.setPos(a);
        } else {
            p.teleportTo(p.serverLevel(), a.x, a.y, a.z, p.getYRot(), p.getXRot());
        }
        ULTIMO.put(p.getUUID(), a);
    }

    /** Las que abren justo ese día, para el anuncio. Los líderes que ese jugador todavía no conoce salen solo con su número. */
    public static List<String> abren(ServerPlayer p, int dia) {
        List<String> l = new ArrayList<>();
        Datos.get().cupulas.forEach((n, c) -> {
            if (c.dia == dia && c.medalla == 0 && c.forzada.isEmpty() && !n.equals("mercado")) {
                int g = numero(n, "gimnasio");
                l.add(g > Medallas.siguiente(p) ? "Gimnasio " + g : nombre(n, c));
            }
        });
        return l;
    }

    static void comandos(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("cupula").requires(x -> x.hasPermission(2))
                .then(Commands.literal("crear").then(Commands.argument("nombre", StringArgumentType.word())
                        .then(Commands.argument("desde", ColumnPosArgument.columnPos()).then(Commands.argument("hasta", ColumnPosArgument.columnPos())
                                .then(Commands.argument("dia", IntegerArgumentType.integer(1, 365)).executes(c -> crear(c, 0, 70))
                                        .then(Commands.argument("medalla", IntegerArgumentType.integer(0, 20))
                                                .executes(c -> crear(c, IntegerArgumentType.getInteger(c, "medalla"), 70))
                                                .then(Commands.argument("suelo", IntegerArgumentType.integer(-64, 320)).executes(c ->
                                                        crear(c, IntegerArgumentType.getInteger(c, "medalla"), IntegerArgumentType.getInteger(c, "suelo"))))))))))
                .then(estado("abrir", "abierta", "abierta para todos"))
                .then(estado("cerrar", "cerrada", "cerrada para todos"))
                .then(estado("auto", "", "otra vez según el día y la medalla"))
                .then(Commands.literal("borrar").then(nombre().executes(c -> {
                    String n = StringArgumentType.getString(c, "nombre");
                    boolean habia = Datos.get().cupulas.remove(n) != null;
                    return Parcelas.di(c.getSource(), habia ? "Cúpula borrada." : "No existe esa cúpula.", habia ? 1 : 0);
                })))
                .then(Commands.literal("lista").executes(c -> {
                    Datos.get().cupulas.forEach((n, x) -> c.getSource().sendSuccess(() -> Component.literal(n + (x.titulo.isEmpty() ? "" : " · " + x.titulo) + ": día " + x.dia
                            + (x.medalla > 0 ? ", medalla " + x.medalla : "") + (x.forzada.isEmpty() ? "" : " (" + x.forzada + ")")
                            + "  [" + x.x0 + ", " + x.z0 + " a " + x.x1 + ", " + x.z1 + "]").withStyle(ChatFormatting.YELLOW), false));
                    return Datos.get().cupulas.size();
                })));
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, String> nombre() {
        return Commands.argument("nombre", StringArgumentType.word())
                .suggests((c, b) -> SharedSuggestionProvider.suggest(Datos.get().cupulas.keySet(), b));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> estado(String orden, String valor, String dice) {
        return Commands.literal(orden).then(nombre().executes(c -> {
            String n = StringArgumentType.getString(c, "nombre");
            Datos.Cupula x = Datos.get().cupulas.get(n);
            if (x == null) {
                return Parcelas.di(c.getSource(), "No existe esa cúpula.", 0);
            }
            x.forzada = valor;
            return Parcelas.di(c.getSource(), Zonas.bonito(n) + ": " + dice + ".", 1);
        }));
    }

    private static int crear(com.mojang.brigadier.context.CommandContext<CommandSourceStack> c, int medalla, int suelo) {
        ColumnPos a = ColumnPosArgument.getColumnPos(c, "desde");
        ColumnPos b = ColumnPosArgument.getColumnPos(c, "hasta");
        Datos.Cupula x = new Datos.Cupula();
        x.x0 = Math.min(a.x(), b.x());
        x.z0 = Math.min(a.z(), b.z());
        x.x1 = Math.max(a.x(), b.x()) + 1;
        x.z1 = Math.max(a.z(), b.z()) + 1;
        x.dia = IntegerArgumentType.getInteger(c, "dia");
        x.medalla = medalla;
        x.suelo = suelo;
        String n = StringArgumentType.getString(c, "nombre");
        Datos.get().cupulas.put(n, x);
        return Parcelas.di(c.getSource(), "Cúpula de " + Zonas.bonito(n) + " lista.", 1);
    }
}
