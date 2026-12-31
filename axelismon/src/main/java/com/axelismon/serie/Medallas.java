package com.axelismon.serie;

import com.axelismon.Aviso;
import com.axelismon.Config;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Medallas: cada una sube el tope de nivel del jugador. Pone las etiquetas "medalla_N" (para diálogos, misiones y puertas) y "cap_NIVEL",
 * que es la que lee CobbleLvlCap.
 */
public final class Medallas {
    private Medallas() {
    }

    /** Qué medalla le toca ganar ahora: la primera que no tiene. */
    static int siguiente(ServerPlayer p) {
        int n = 1;
        while (n <= total() && p.getTags().contains("medalla_" + n)) {
            n++;
        }
        return n;
    }

    /** El líder de esa medalla. Los que van después del que le toca vencer salen como "???", para no arruinar la sorpresa. */
    static String nombre(ServerPlayer p, int n) {
        return n > siguiente(p) ? "???" : n <= total() ? Config.actual.medallasNombres[n - 1] : "el gimnasio " + n;
    }

    static int cambiar(ServerPlayer p, int n, boolean dar) {
        int tope = Config.actual.medallasTope[n - 1];
        String nombre = Config.actual.medallasNombres[n - 1];
        if (!dar) {
            p.removeTag("medalla_" + n);
            p.removeTag("cap_" + tope);
            return 1;
        }
        if (!p.addTag("medalla_" + n)) {
            return 0;
        }
        p.addTag("cap_" + tope);
        for (ServerPlayer q : p.server.getPlayerList().getPlayers()) {
            if (q != p) {
                Aviso.mandar(q, "", Aviso.Icono.ESPADA, Aviso.ORO, "Medalla " + n, p.getGameProfile().getName() + (n > siguiente(q) ? " ganó su medalla " + n : " venció a " + nombre), "aviso");
            }
        }
        Aviso.mandar(p, "", Aviso.Icono.ESTRELLA, Aviso.ORO, "¡Medalla " + n + "!", "Venciste a " + nombre + ": ahora hasta nivel " + tope, "medalla");
        return 1;
    }

    static void comandos(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("medallas").executes(c -> {
            ServerPlayer p = c.getSource().getPlayerOrException();
            int tiene = 0;
            for (int i = 1; i <= total(); i++) {
                boolean si = p.getTags().contains("medalla_" + i);
                tiene += si ? 1 : 0;
                String t = (si ? "★ " : "☆ ") + i + ". " + (si ? Config.actual.medallasNombres[i - 1] : nombre(p, i)) + " (hasta nivel " + Config.actual.medallasTope[i - 1] + ")";
                c.getSource().sendSuccess(() -> Component.literal(t).withStyle(si ? ChatFormatting.GOLD : ChatFormatting.GRAY), false);
            }
            return tiene;
        }));
        d.register(Commands.literal("medalla").requires(x -> x.hasPermission(2)).then(rama("dar", true)).then(rama("quitar", false)));
    }

    private static int total() {
        return Math.min(Config.actual.medallasNombres.length, Config.actual.medallasTope.length);
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> rama(String nombre, boolean dar) {
        return Commands.literal(nombre).then(Commands.argument("jugadores", EntityArgument.players())
                .then(Commands.argument("numero", IntegerArgumentType.integer(1)).executes(c -> {
                    int n = IntegerArgumentType.getInteger(c, "numero");
                    if (n > total()) {
                        return Parcelas.di(c.getSource(), "Solo hay " + total() + " medallas.", 0);
                    }
                    int r = 0;
                    for (ServerPlayer p : EntityArgument.getPlayers(c, "jugadores")) {
                        r += cambiar(p, n, dar);
                    }
                    return r;
                })));
    }
}
