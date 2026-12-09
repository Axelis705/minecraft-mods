package com.divinepacts.pacto;

import com.axeliscore.AxelisCore;
import com.axeliscore.plat.Plat;
import com.divinepacts.DivinePacts;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Comandos de prueba (solo operadores): {@code /divine_pacts} (dice que funciona), {@code dios <nombre|ninguno>} (cambia el pacto sin
 * costo), {@code favor <0-100>}, {@code poder} (lo usa sin espera) y {@code ver}.
 */
public final class Comandos {
    private Comandos() {
    }

    public static void registrar() {
        AxelisCore.commands(d -> d.register(Commands.literal(DivinePacts.MODID).executes(c -> {
            c.getSource().sendSuccess(() -> Component.translatable(DivinePacts.MODID + ".hola", AxelisCore.version()), false);
            DivinePacts.LOGGER.info("PRUEBA_DIVINE_PACTS_OK {} dioses={}", AxelisCore.version(), Dioses.TODOS.size());
            return 1;
        }).then(Commands.literal("dios").requires(Plat::isOp).then(Commands.argument("nombre", StringArgumentType.word()).executes(c -> {
            ServerPlayer p = jugador(c.getSource());
            String n = StringArgumentType.getString(c, "nombre");
            Dios dios = Dioses.de(n);
            if (p == null || dios == null && !n.equals("ninguno")) {
                c.getSource().sendFailure(Component.literal("Dioses: " + String.join(", ", Dioses.TODOS.stream().map(x -> x.id).toList()) + ", ninguno"));
                return 0;
            }
            Pactos.elegir(p, dios);
            return 1;
        }))).then(Commands.literal("favor").requires(Plat::isOp).then(Commands.argument("n", IntegerArgumentType.integer(0, 100)).executes(c -> {
            ServerPlayer p = jugador(c.getSource());
            if (p == null || Pactos.dios(p) == null) {
                return 0;
            }
            Pactos.favor(p, IntegerArgumentType.getInteger(c, "n") - Pactos.favor(p));
            return 1;
        }))).then(Commands.literal("poder").requires(Plat::isOp).executes(c -> {
            ServerPlayer p = jugador(c.getSource());
            if (p == null) {
                return 0;
            }
            com.axeliscore.data.PlayerStore.of(p, DivinePacts.MODID).putLong("cd", 0);
            Pactos.poder(p);
            return 1;
        })).then(Commands.literal("ver").executes(c -> {
            ServerPlayer p = jugador(c.getSource());
            Dios dios = p == null ? null : Pactos.dios(p);
            String r = "DP_VER dios=" + (dios == null ? "ninguno" : dios.id) + " favor=" + (p == null ? 0 : Math.round(Pactos.favor(p)))
                    + " nivel=" + (p == null ? 0 : Pactos.nivel(Pactos.favor(p)));
            DivinePacts.LOGGER.info(r);
            c.getSource().sendSuccess(() -> Component.literal(r), false);
            return 1;
        }))));
    }

    private static ServerPlayer jugador(CommandSourceStack s) {
        if (s.getEntity() instanceof ServerPlayer sp) {
            return sp;
        }
        // desde la consola (o las pruebas): el primer jugador conectado
        var todos = s.getServer().getPlayerList().getPlayers();
        return todos.isEmpty() ? null : todos.get(0);
    }
}
