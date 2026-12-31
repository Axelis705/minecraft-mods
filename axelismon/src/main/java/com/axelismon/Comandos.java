package com.axelismon;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;
import java.util.List;

/**
 * Los comandos. Jugadores: /saldo, /pagar, /topmonedas (y lo mismo dentro de /monedas). Admins (nivel 2: operadores, consola,
 * funciones, bloques de comandos y NPCs): /monedas dar|quitar|cobrar|fijar|ver|recargar.
 *
 * <p>Cada comando devuelve un número para {@code execute store result}: el saldo que quedó (o 0 si falló), así una función o un NPC
 * puede saber si se pudo cobrar.
 */
public final class Comandos {
    private Comandos() {
    }

    private static final int ADMIN = 2;

    public static void registrar(CommandDispatcher<CommandSourceStack> d) {
        LiteralArgumentBuilder<CommandSourceStack> raiz = Commands.literal("monedas")
                .executes(Comandos::miSaldo)
                .then(Commands.literal("saldo").executes(Comandos::miSaldo))
                .then(pagar(Commands.literal("pagar")))
                .then(Commands.literal("top").executes(Comandos::top))
                .then(Commands.literal("ayuda").executes(Comandos::ayuda))
                // ---- admins
                .then(Commands.literal("dar").requires(s -> s.hasPermission(ADMIN))
                        .then(Commands.argument("jugadores", GameProfileArgument.gameProfile())
                                .then(Commands.argument("cantidad", LongArgumentType.longArg(1))
                                        .executes(c -> dar(c, LongArgumentType.getLong(c, "cantidad"))))))
                .then(Commands.literal("quitar").requires(s -> s.hasPermission(ADMIN))
                        .then(Commands.argument("jugadores", GameProfileArgument.gameProfile())
                                .then(Commands.argument("cantidad", LongArgumentType.longArg(1))
                                        .executes(c -> quitar(c, LongArgumentType.getLong(c, "cantidad"))))))
                .then(Commands.literal("cobrar").requires(s -> s.hasPermission(ADMIN))
                        .then(Commands.argument("jugadores", GameProfileArgument.gameProfile())
                                .then(Commands.argument("cantidad", LongArgumentType.longArg(1))
                                        .executes(c -> cobrar(c, LongArgumentType.getLong(c, "cantidad"))))))
                .then(Commands.literal("fijar").requires(s -> s.hasPermission(ADMIN))
                        .then(Commands.argument("jugadores", GameProfileArgument.gameProfile())
                                .then(Commands.argument("cantidad", LongArgumentType.longArg(0))
                                        .executes(c -> fijar(c, LongArgumentType.getLong(c, "cantidad"))))))
                .then(Commands.literal("ver").requires(s -> s.hasPermission(ADMIN))
                        .then(Commands.argument("jugadores", GameProfileArgument.gameProfile())
                                .executes(Comandos::ver)))
                .then(Commands.literal("recargar").requires(s -> s.hasPermission(ADMIN))
                        .executes(Comandos::recargar));
        d.register(raiz);

        // atajos cortos para jugadores
        d.register(Commands.literal("saldo").executes(Comandos::miSaldo)
                .then(Commands.argument("jugadores", GameProfileArgument.gameProfile()).requires(s -> s.hasPermission(ADMIN))
                        .executes(Comandos::ver)));
        d.register(pagar(Commands.literal("pagar")));
        d.register(Commands.literal("topmonedas").executes(Comandos::top));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> pagar(LiteralArgumentBuilder<CommandSourceStack> b) {
        return b.then(Commands.argument("jugador", GameProfileArgument.gameProfile())
                .then(Commands.argument("cantidad", LongArgumentType.longArg(1))
                        .executes(Comandos::pagar)));
    }

    // ------------------------------------------------------------------ textos

    private static String m(long cantidad) {
        return Config.formatear(cantidad);
    }

    private static MutableComponent t(String texto) {
        return Component.literal(texto).withStyle(ChatFormatting.GRAY);
    }

    private static MutableComponent dinero(long cantidad) {
        return Component.literal(m(cantidad)).withStyle(ChatFormatting.GOLD);
    }

    private static MutableComponent nombre(String n) {
        return Component.literal(n).withStyle(ChatFormatting.WHITE);
    }

    private static int resultado(long saldo) {
        return (int) Math.min(Integer.MAX_VALUE, Math.max(0, saldo));
    }

    private static void avisar(CommandSourceStack s, GameProfile perfil, Component mensaje) {
        ServerPlayer p = s.getServer().getPlayerList().getPlayer(perfil.getId());
        // no se le repite el aviso a quien escribió el comando
        if (p != null && p != s.getEntity()) {
            Aviso.mandar(p, "", Aviso.Icono.MONEDA, Aviso.ORO, Config.actual.nombre, mensaje.getString(), "aviso_dinero");
        }
    }

    // ------------------------------------------------------------------ jugadores

    private static int miSaldo(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        Banco.abrirCuenta(p.getUUID(), p.getGameProfile().getName());
        long s = Banco.saldo(p.getUUID());
        c.getSource().sendSuccess(() -> t("Tu saldo: ").append(dinero(s))
                .append(t("  (lugar #" + Banco.lugar(p.getUUID()) + " de " + Banco.cuentas() + ")")), false);
        return resultado(s);
    }

    private static int pagar(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        CommandSourceStack src = c.getSource();
        ServerPlayer yo = src.getPlayerOrException();
        Collection<GameProfile> destinos = GameProfileArgument.getGameProfiles(c, "jugador");
        long cantidad = LongArgumentType.getLong(c, "cantidad");
        if (destinos.size() != 1) {
            src.sendFailure(Component.literal("Elige a un solo jugador para pagarle."));
            return 0;
        }
        GameProfile a = destinos.iterator().next();
        if (a.getId().equals(yo.getUUID())) {
            src.sendFailure(Component.literal("No te puedes pagar a ti mismo."));
            return 0;
        }
        Banco.abrirCuenta(yo.getUUID(), yo.getGameProfile().getName());
        Banco.abrirCuenta(a.getId(), a.getName());
        if (Banco.saldo(yo.getUUID()) < cantidad) {
            src.sendFailure(Component.literal("No te alcanza: tienes " + m(Banco.saldo(yo.getUUID())) + " y quieres pagar " + m(cantidad) + "."));
            return 0;
        }
        if (!Banco.transferir(yo.getUUID(), a.getId(), cantidad)) {
            src.sendFailure(Component.literal("No se pudo hacer el pago (el otro jugador ya tiene el máximo)."));
            return 0;
        }
        long queda = Banco.saldo(yo.getUUID());
        Axelismon.LOG.info("[Axelismon] {} pagó {} a {}", yo.getGameProfile().getName(), m(cantidad), a.getName());
        src.sendSuccess(() -> t("Le pagaste ").append(dinero(cantidad)).append(t(" a ")).append(nombre(a.getName()))
                .append(t(". Te queda ")).append(dinero(queda)).append(t(".")), false);
        avisar(src, a, t("").append(nombre(yo.getGameProfile().getName())).append(t(" te pagó ")).append(dinero(cantidad))
                .append(t(". Ahora tienes ")).append(dinero(Banco.saldo(a.getId()))).append(t(".")));
        return resultado(queda);
    }

    private static int top(CommandContext<CommandSourceStack> c) {
        CommandSourceStack src = c.getSource();
        List<Banco.Cuenta> top = Banco.top(Config.actual.tamanoTop);
        if (top.isEmpty()) {
            src.sendSuccess(() -> t("Todavía nadie tiene cuenta."), false);
            return 0;
        }
        src.sendSuccess(() -> Component.literal("— Los más ricos en " + Config.actual.nombre + " —").withStyle(ChatFormatting.YELLOW), false);
        int i = 1;
        for (Banco.Cuenta cuenta : top) {
            int lugar = i++;
            ChatFormatting color = lugar == 1 ? ChatFormatting.GOLD : lugar == 2 ? ChatFormatting.WHITE : lugar == 3 ? ChatFormatting.RED : ChatFormatting.GRAY;
            src.sendSuccess(() -> Component.literal("#" + lugar + " ").withStyle(color).append(nombre(cuenta.nombre()))
                    .append(t(" — ")).append(dinero(cuenta.saldo())), false);
        }
        ServerPlayer yo = src.getPlayer();
        if (yo != null && Banco.tieneCuenta(yo.getUUID())) {
            src.sendSuccess(() -> t("Tú vas en el lugar #" + Banco.lugar(yo.getUUID()) + " con ").append(dinero(Banco.saldo(yo.getUUID()))), false);
        }
        return top.size();
    }

    private static int ayuda(CommandContext<CommandSourceStack> c) {
        CommandSourceStack src = c.getSource();
        String n = Config.actual.nombre;
        src.sendSuccess(() -> Component.literal("— " + n + " —").withStyle(ChatFormatting.YELLOW), false);
        src.sendSuccess(() -> t("/saldo  → ver tu saldo"), false);
        src.sendSuccess(() -> t("/pagar <jugador> <cantidad>  → pagarle a otro jugador"), false);
        src.sendSuccess(() -> t("/topmonedas  → los jugadores con más dinero"), false);
        if (src.hasPermission(ADMIN)) {
            src.sendSuccess(() -> Component.literal("Admins:").withStyle(ChatFormatting.YELLOW), false);
            src.sendSuccess(() -> t("/monedas dar <jugadores> <cantidad>"), false);
            src.sendSuccess(() -> t("/monedas quitar <jugadores> <cantidad>  → quita hasta dejarlo en 0"), false);
            src.sendSuccess(() -> t("/monedas cobrar <jugadores> <cantidad>  → solo si le alcanza (si no, no quita nada)"), false);
            src.sendSuccess(() -> t("/monedas fijar <jugadores> <cantidad>"), false);
            src.sendSuccess(() -> t("/monedas ver <jugadores>"), false);
            src.sendSuccess(() -> t("/monedas recargar  → vuelve a leer config/axelismon.json"), false);
            src.sendSuccess(() -> t(Banco.compartidoConCobbleDollars()
                    ? "El saldo es el mismo de CobbleDollars (sus tiendas, NPCs y estos comandos usan una sola moneda)."
                    : "El saldo se guarda en Axelismon."), false);
        }
        return 1;
    }

    // ------------------------------------------------------------------ admins

    private static int dar(CommandContext<CommandSourceStack> c, long cantidad) throws CommandSyntaxException {
        CommandSourceStack src = c.getSource();
        Collection<GameProfile> perfiles = GameProfileArgument.getGameProfiles(c, "jugadores");
        long ultimo = 0;
        int bien = 0;
        for (GameProfile g : perfiles) {
            Banco.abrirCuenta(g.getId(), g.getName());
            if (!Banco.depositar(g.getId(), cantidad)) {
                src.sendFailure(Component.literal(g.getName() + " ya tiene el máximo posible."));
                continue;
            }
            bien++;
            ultimo = Banco.saldo(g.getId());
            long s = ultimo;
            src.sendSuccess(() -> t("Le diste ").append(dinero(cantidad)).append(t(" a ")).append(nombre(g.getName()))
                    .append(t(" (ahora tiene ")).append(dinero(s)).append(t(")")), true);
            avisar(src, g, t("Recibiste ").append(dinero(cantidad)).append(t(". Ahora tienes ")).append(dinero(s)).append(t(".")));
        }
        return perfiles.size() == 1 ? (bien == 1 ? resultado(ultimo) : 0) : bien;
    }

    private static int quitar(CommandContext<CommandSourceStack> c, long cantidad) throws CommandSyntaxException {
        CommandSourceStack src = c.getSource();
        Collection<GameProfile> perfiles = GameProfileArgument.getGameProfiles(c, "jugadores");
        long ultimo = 0;
        for (GameProfile g : perfiles) {
            Banco.abrirCuenta(g.getId(), g.getName());
            long quitado = Banco.quitarHasta(g.getId(), cantidad);
            ultimo = Banco.saldo(g.getId());
            long s = ultimo;
            src.sendSuccess(() -> t("Le quitaste ").append(dinero(quitado)).append(t(" a ")).append(nombre(g.getName()))
                    .append(t(" (ahora tiene ")).append(dinero(s)).append(t(")")), true);
            if (quitado > 0) {
                avisar(src, g, t("Te quitaron ").append(dinero(quitado)).append(t(". Ahora tienes ")).append(dinero(s)).append(t(".")));
            }
        }
        return perfiles.size() == 1 ? resultado(ultimo) : perfiles.size();
    }

    /** Como quitar, pero todo o nada: si no le alcanza no le quita nada y el comando falla (devuelve 0). */
    private static int cobrar(CommandContext<CommandSourceStack> c, long cantidad) throws CommandSyntaxException {
        CommandSourceStack src = c.getSource();
        Collection<GameProfile> perfiles = GameProfileArgument.getGameProfiles(c, "jugadores");
        int bien = 0;
        for (GameProfile g : perfiles) {
            Banco.abrirCuenta(g.getId(), g.getName());
            if (Banco.retirar(g.getId(), cantidad)) {
                bien++;
                long s = Banco.saldo(g.getId());
                src.sendSuccess(() -> t("Le cobraste ").append(dinero(cantidad)).append(t(" a ")).append(nombre(g.getName()))
                        .append(t(" (le queda ")).append(dinero(s)).append(t(")")), true);
                avisar(src, g, t("Pagaste ").append(dinero(cantidad)).append(t(". Te queda ")).append(dinero(s)).append(t(".")));
            } else {
                src.sendFailure(Component.literal("A " + g.getName() + " no le alcanza: tiene " + m(Banco.saldo(g.getId())) + " y cuesta " + m(cantidad) + "."));
            }
        }
        return bien;
    }

    private static int fijar(CommandContext<CommandSourceStack> c, long cantidad) throws CommandSyntaxException {
        CommandSourceStack src = c.getSource();
        Collection<GameProfile> perfiles = GameProfileArgument.getGameProfiles(c, "jugadores");
        for (GameProfile g : perfiles) {
            Banco.abrirCuenta(g.getId(), g.getName());
            Banco.fijar(g.getId(), cantidad);
            src.sendSuccess(() -> t("El saldo de ").append(nombre(g.getName())).append(t(" ahora es ")).append(dinero(cantidad)), true);
            avisar(src, g, t("Tu saldo ahora es ").append(dinero(cantidad)).append(t(".")));
        }
        return perfiles.size() == 1 ? resultado(cantidad) : perfiles.size();
    }

    private static int ver(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        CommandSourceStack src = c.getSource();
        Collection<GameProfile> perfiles = GameProfileArgument.getGameProfiles(c, "jugadores");
        long ultimo = 0;
        for (GameProfile g : perfiles) {
            boolean tiene = Banco.tieneCuenta(g.getId());
            ultimo = Banco.saldo(g.getId());
            long s = ultimo;
            src.sendSuccess(() -> t("Saldo de ").append(nombre(g.getName())).append(t(": ")).append(dinero(s))
                    .append(t(tiene ? "" : "  (todavía no tiene cuenta)")), false);
        }
        return perfiles.size() == 1 ? resultado(ultimo) : perfiles.size();
    }

    private static int recargar(CommandContext<CommandSourceStack> c) {
        Config.cargar();
        Axelismon.enviarATodos();
        c.getSource().sendSuccess(() -> t("Config recargada: la moneda se llama ").append(nombre(Config.actual.nombre))
                .append(t(" y se escribe así: ")).append(dinero(1234)), true);
        return 1;
    }
}
