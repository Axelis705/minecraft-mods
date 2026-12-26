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

/**
 * {@code /end_update salir} (cualquiera que esté mirando la pelea) regresa a la vida. Los demás son de operadores: {@code espectador
 * [activar|desactivar]} decide si quien cae mira el resto; {@code faro} lleva al Faro más cercano; {@code dragon} lo hace aparecer; {@code estado flota} lo pone en un momento de la pelea.
 */
public final class Comandos {
    private Comandos() {
    }

    public static void registrar(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal(EndUpdate.MODID)
                .then(Commands.literal("salir").executes(c -> salir(c.getSource())))
                .then(Commands.literal("espectador").requires(Plat::isOp).executes(c -> espectador(c.getSource(), null))
                        .then(Commands.literal("activar").executes(c -> espectador(c.getSource(), true)))
                        .then(Commands.literal("desactivar").executes(c -> espectador(c.getSource(), false))))
                .then(Commands.literal("faro").requires(Plat::isOp).executes(c -> faro(c.getSource())))
                .then(Commands.literal("dragon").requires(Plat::isOp).executes(c -> dragon(c.getSource())))
                .then(Commands.literal("estado").requires(Plat::isOp).then(Commands.argument("cual", StringArgumentType.word())
                        .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(Guardian.NOMBRES, b))
                        .executes(c -> estado(c.getSource(), StringArgumentType.getString(c, "cual"))))));
    }

    private static int salir(CommandSourceStack s) {
        if (s.getEntity() instanceof net.minecraft.server.level.ServerPlayer p && com.endupdate.dragon.Espectador.salir(p)) {
            return 1;
        }
        s.sendFailure(Component.translatable("end_update.mira.no"));
        return 0;
    }

    /** {@code si} null: solo dice cómo está. */
    private static int espectador(CommandSourceStack s, Boolean si) {
        if (si != null) {
            com.endupdate.dragon.Espectador.activar(si);
        }
        boolean ya = com.endupdate.dragon.Espectador.activo();
        s.sendSuccess(() -> Component.translatable(ya ? "end_update.mira.activo" : "end_update.mira.inactivo"), true);
        return ya ? 1 : 0;
    }

    private static int faro(CommandSourceStack s) {
        ServerLevel l = s.getServer().getLevel(Level.END);
        if (!(s.getEntity() instanceof net.minecraft.server.level.ServerPlayer p) || l == null) {
            return 0;
        }
        var c = com.endupdate.faro.Faros.llevar(p, l);
        if (c == null) {
            s.sendFailure(Component.translatable("end_update.faro.no"));
            return 0;
        }
        s.sendSuccess(() -> Component.translatable("end_update.faro.aqui", c.getX(), c.getZ()), false);
        return 1;
    }

    private static int dragon(CommandSourceStack s) {
        ServerLevel l = s.getServer().getLevel(Level.END);
        Guardian g = l == null ? null : Pelea.vivo(l);
        if (g == null && l != null) {
            g = Pelea.aparecer(l);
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
