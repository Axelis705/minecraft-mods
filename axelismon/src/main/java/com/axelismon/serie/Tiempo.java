package com.axelismon.serie;

import com.axelismon.Config;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.UUID;

/** Horas de juego por día. Solo cuenta cuando la serie ya empezó; al dueño de un mundo de un jugador y a los exentos nunca los saca. */
public final class Tiempo {
    private Tiempo() {
    }

    private static final int[] AVISOS = {3600, 1800, 600, 300, 60, 10};

    static void registrar() {
        ServerPlayConnectionEvents.JOIN.register((h, sender, s) -> {
            ServerPlayer p = h.getPlayer();
            if (Datos.jugador(p.getUUID()).pendiente != null) {
                // 3 segundos después: ya cargó su saldo
                PENDIENTES.put(p.getUUID(), 3);
            }
            s.execute(() -> mandar(s, p));
            if (!activo() || exento(s, p)) {
                return;
            }
            long q = queda(p.getUUID());
            if (q <= 0) {
                s.execute(() -> sacar(p));
            } else {
                com.axelismon.Aviso.mandar(p, "tiempo", com.axelismon.Aviso.Icono.RELOJ, com.axelismon.Aviso.AZUL, "Tiempo de hoy", "Te quedan " + texto(q), "aviso");
            }
        });
    }

    static boolean activo() {
        return Config.actual.limitarTiempo && Serie.empezo();
    }

    private static boolean exento(MinecraftServer s, ServerPlayer p) {
        return s.isSingleplayerOwner(p.getGameProfile()) || Config.actual.adminsSinLimite && p.hasPermissions(2);
    }

    private static Datos.Jugador dato(UUID id) {
        Datos.Jugador j = Datos.jugador(id);
        String hoy = Serie.hoy().toString();
        if (!hoy.equals(j.fecha)) {
            j.fecha = hoy;
            j.segundos = 0;
            j.extra = 0;
        }
        return j;
    }

    public static long queda(UUID id) {
        Datos.Jugador j = dato(id);
        return (long) (Config.actual.horasDiarias * 3600) + j.extra - j.segundos;
    }

    private static final java.util.Map<UUID, Integer> PENDIENTES = new java.util.HashMap<>();

    static void segundo(MinecraftServer s) {
        PENDIENTES.replaceAll((k, v) -> v - 1);
        PENDIENTES.entrySet().removeIf(e -> {
            if (e.getValue() > 0) {
                return false;
            }
            ServerPlayer p = s.getPlayerList().getPlayer(e.getKey());
            if (p != null) {
                Ruleta.entregar(p);
            }
            return true;
        });
        boolean toca = ++reloj % 5 == 0;
        if (toca) {
            s.getPlayerList().getPlayers().forEach(p -> mandar(s, p));
        }
        if (!activo()) {
            return;
        }
        for (ServerPlayer p : List.copyOf(s.getPlayerList().getPlayers())) {
            Datos.Jugador j = dato(p.getUUID());
            j.nombre = p.getGameProfile().getName();
            j.segundos++;
            Datos.cambio();
            if (exento(s, p)) {
                continue; // se le cuenta, para que lo vea, pero nunca se le acaba
            }
            long q = queda(p.getUUID());
            if (q <= 0) {
                sacar(p);
                continue;
            }
            for (int a : AVISOS) {
                if (q == a) {
                    com.axelismon.Aviso.mandar(p, "tiempo", com.axelismon.Aviso.Icono.RELOJ, com.axelismon.Aviso.ORO, "Tiempo de hoy", "Te quedan " + texto(q), "aviso");
                }
            }
        }
    }

    private static int reloj;

    /** Para el reloj del inventario. */
    private static void mandar(MinecraftServer s, ServerPlayer p) {
        if (ServerPlayNetworking.canSend(p, com.axelismon.TiempoPayload.TYPE)) {
            Datos.Jugador j = dato(p.getUUID());
            int limite = activo() ? (int) Math.max(1, Config.actual.horasDiarias * 3600 + j.extra) : 0;
            ServerPlayNetworking.send(p, new com.axelismon.TiempoPayload((int) j.segundos, limite, exento(s, p), renueva()));
        }
    }

    /** "hoy a las 12:00 p. m." o "mañana a las 12:00 p. m." */
    static String renueva() {
        java.time.ZoneId z;
        try {
            z = java.time.ZoneId.of(Config.actual.zonaHoraria);
        } catch (Exception e) {
            z = java.time.ZoneId.systemDefault();
        }
        int h = Config.actual.horaCambio;
        return (java.time.ZonedDateTime.now(z).getHour() < h ? "hoy" : "mañana") + (h % 12 == 1 ? " a la " : " a las ") + (h % 12 == 0 ? 12 : h % 12) + ":00 " + (h % 24 < 12 ? "a. m." : "p. m.");
    }

    private static void sacar(ServerPlayer p) {
        p.connection.disconnect(Component.literal("Se acabó tu tiempo de hoy.\n\nVuelve mañana desde las " + Config.actual.horaCambio
                + ":00. ¡Gracias por jugar!\n\nAxelis Studio").withStyle(ChatFormatting.GOLD));
    }

    static String texto(long seg) {
        long h = seg / 3600;
        long m = seg % 3600 / 60;
        return h > 0 ? h + " h " + m + " min" : m > 0 ? m + " min" : seg + " s";
    }

    static void comandos(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("tiempo").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    String t = !activo() ? "Ahorita no hay límite de tiempo." : "Hoy te quedan " + texto(Math.max(0, queda(p.getUUID()))) + ".";
                    c.getSource().sendSuccess(() -> Component.literal(t).withStyle(ChatFormatting.YELLOW), false);
                    return (int) Math.max(0, queda(p.getUUID()) / 60);
                })
                .then(cambia("dar", 1)).then(cambia("quitar", -1))
                .then(Commands.literal("ver").requires(x -> x.hasPermission(2))
                        .then(Commands.argument("jugadores", GameProfileArgument.gameProfile()).executes(c -> informe(c))))
                .then(Commands.literal("reiniciar").requires(x -> x.hasPermission(2))
                        .then(Commands.argument("jugadores", GameProfileArgument.gameProfile()).executes(c -> {
                            for (GameProfile g : GameProfileArgument.getGameProfiles(c, "jugadores")) {
                                Datos.Jugador j = dato(g.getId());
                                j.segundos = 0;
                                j.extra = 0;
                            }
                            Datos.cambio();
                            return informe(c);
                        }))));
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> cambia(String nombre, int signo) {
        return Commands.literal(nombre).requires(x -> x.hasPermission(2))
                .then(Commands.argument("jugadores", GameProfileArgument.gameProfile())
                        .then(Commands.argument("minutos", IntegerArgumentType.integer(1, 10000)).executes(c -> {
                            long seg = signo * 60L * IntegerArgumentType.getInteger(c, "minutos");
                            for (GameProfile g : GameProfileArgument.getGameProfiles(c, "jugadores")) {
                                dato(g.getId()).extra += seg;
                            }
                            Datos.cambio();
                            return informe(c);
                        })));
    }

    private static int informe(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        long ultimo = 0;
        for (GameProfile g : GameProfileArgument.getGameProfiles(c, "jugadores")) {
            long q = ultimo = Math.max(0, queda(g.getId()));
            c.getSource().sendSuccess(() -> Component.literal("A " + g.getName() + " le quedan " + texto(q) + " hoy.")
                    .withStyle(ChatFormatting.YELLOW), false);
        }
        return (int) (ultimo / 60);
    }
}
