package com.endupdate;

import com.axeliscore.plat.Plat;
import com.endupdate.dragon.Guardian;
import com.endupdate.dragon.Pelea;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.RegisterCommandsEvent;

/** Comandos de prueba (operadores): {@code /end_update dragon [brasa|escarcha|tormenta]} lo hace aparecer; {@code /end_update estado flota} lo pone en un momento de la pelea. */
public final class Comandos {
    private Comandos() {
    }

    public static void registrar(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal(EndUpdate.MODID).requires(Plat::isOp)
                .then(Commands.literal("dragon").executes(c -> dragon(c.getSource(), "")).then(Commands.argument("variante", StringArgumentType.word())
                        .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(new String[] {"brasa", "escarcha", "tormenta"}, b))
                        .executes(c -> dragon(c.getSource(), StringArgumentType.getString(c, "variante")))))
                .then(Commands.literal("estado").then(Commands.argument("cual", StringArgumentType.word())
                        .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(Guardian.NOMBRES, b))
                        .executes(c -> estado(c.getSource(), StringArgumentType.getString(c, "cual"))))));
    }

    private static int dragon(CommandSourceStack s, String variante) {
        ServerLevel l = s.getServer().getLevel(Level.END);
        Guardian g = l == null ? null : Pelea.vivo(l);
        if (g == null && l != null) {
            g = Pelea.aparecer(l, com.endupdate.dragon.Variante.de(variante));
        }
        if (g == null) {
            return 0;
        }
        String d = g.resumen();
        s.sendSuccess(() -> Component.literal(d), false);
        return 1;
    }

    private static int estado(CommandSourceStack s, String cual) {
        ServerLevel l = s.getServer().getLevel(Level.END);
        Guardian g = l == null ? null : Pelea.vivo(l);
        if (g == null || !g.forzar(cual)) {
            s.sendFailure(Component.literal("No hay dragón en el End, o ese momento no existe: " + String.join(", ", Guardian.NOMBRES)));
            return 0;
        }
        s.sendSuccess(() -> Component.literal("El dragón: " + cual), false);
        return 1;
    }
}
