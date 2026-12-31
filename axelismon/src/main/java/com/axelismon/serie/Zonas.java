package com.axelismon.serie;

import com.axelismon.Aviso;
import com.axelismon.Axelismon;
import com.axelismon.Banco;
import com.axelismon.Config;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Lugares por descubrir: la primera vez que un jugador entra sale su nombre en grande y gana un premio. Los secretos no se anuncian en la lista. */
public final class Zonas {
    private Zonas() {
    }

    /** En qué lugar estaba cada quien, para mostrar el nombre solo al entrar. */
    private static final Map<UUID, String> DONDE = new HashMap<>();

    public static String bonito(String nombre) {
        return nombre.replace('_', ' ');
    }

    static String nombre(String clave, Datos.Lugar l) {
        return l.titulo.isEmpty() ? bonito(clave) : l.titulo;
    }

    static void segundo(MinecraftServer s) {
        if (Datos.get().lugares.isEmpty()) {
            return;
        }
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (!p.isSpectator()) {
                revisar(p);
            }
        }
    }

    /** Devuelve true si acaba de descubrir un lugar. */
    public static boolean revisar(ServerPlayer p) {
        for (Map.Entry<String, Datos.Lugar> e : Datos.get().lugares.entrySet()) {
            if (!e.getValue().contiene(p.level(), p.blockPosition())) {
                continue;
            }
            if (e.getKey().equals(DONDE.put(p.getUUID(), e.getKey()))) {
                return false;
            }
            if (!Datos.jugador(p.getUUID()).descubiertos.add(e.getKey())) {
                return false;
            }
            Datos.cambio();
            Datos.Lugar l = e.getValue();
            if (l.premio > 0) {
                Banco.depositar(p.getUUID(), l.premio);
            }
            Aviso.mandar(p, "lugar", l.secreto ? Aviso.Icono.ESTRELLA : Aviso.Icono.PLUMA, l.secreto ? Aviso.MORADO : Aviso.ORO,
                    l.secreto ? "Lugar secreto" : "Lugar nuevo", nombre(e.getKey(), l), "zona");
            Axelismon.LOG.info("[Axelismon] {} descubrió {}", p.getGameProfile().getName(), e.getKey());
            Misiones.avance(p, "explorar", e.getKey(), 1);
            return true;
        }
        DONDE.remove(p.getUUID());
        return false;
    }

    static void comandos(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("lugares").executes(c -> {
            ServerPlayer p = c.getSource().getPlayerOrException();
            Datos.Jugador j = Datos.jugador(p.getUUID());
            int tiene = 0;
            for (String n : Datos.get().lugares.keySet()) {
                if (j.descubiertos.contains(n)) {
                    tiene++;
                    c.getSource().sendSuccess(() -> Component.literal("★ " + nombre(n, Datos.get().lugares.get(n))).withStyle(ChatFormatting.GOLD), false);
                }
            }
            int t = tiene;
            c.getSource().sendSuccess(() -> Component.literal("Has descubierto " + t + " de " + Datos.get().lugares.size() + " lugares.").withStyle(ChatFormatting.YELLOW), false);
            return tiene;
        }));
        d.register(Commands.literal("lugar").requires(x -> x.hasPermission(2))
                .then(Commands.literal("crear").then(Commands.argument("nombre", StringArgumentType.word())
                        .then(Commands.argument("desde", BlockPosArgument.blockPos()).then(Commands.argument("hasta", BlockPosArgument.blockPos())
                                .then(Commands.argument("premio", LongArgumentType.longArg(0)).then(Commands.argument("secreto", BoolArgumentType.bool()).executes(c -> {
                                    Datos.Lugar l = new Datos.Lugar();
                                    l.poner(c.getSource().getLevel(), BlockPosArgument.getBlockPos(c, "desde"), BlockPosArgument.getBlockPos(c, "hasta"));
                                    l.premio = LongArgumentType.getLong(c, "premio");
                                    l.secreto = BoolArgumentType.getBool(c, "secreto");
                                    String n = StringArgumentType.getString(c, "nombre");
                                    Datos.get().lugares.put(n, l);
                                    return Parcelas.di(c.getSource(), "Lugar \"" + bonito(n) + "\" listo.", 1);
                                })))))))
                .then(Commands.literal("borrar").then(Commands.argument("nombre", StringArgumentType.word()).executes(c -> {
                    String n = StringArgumentType.getString(c, "nombre");
                    if (Datos.get().lugares.remove(n) == null) {
                        return Parcelas.di(c.getSource(), "No existe ese lugar.", 0);
                    }
                    Datos.get().jugadores.values().forEach(j -> j.descubiertos.remove(n));
                    return Parcelas.di(c.getSource(), "Lugar borrado.", 1);
                })))
                .then(Commands.literal("nombre").then(Commands.argument("clave", StringArgumentType.word())
                        .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(Datos.get().lugares.keySet(), b))
                        .then(Commands.argument("nombre", StringArgumentType.greedyString()).executes(c -> {
                            // el lugar y su cúpula se llaman igual
                            String k = StringArgumentType.getString(c, "clave");
                            String n = StringArgumentType.getString(c, "nombre");
                            Datos.Lugar l = Datos.get().lugares.get(k);
                            Datos.Cupula q = Datos.get().cupulas.get(k);
                            if (l != null) {
                                l.titulo = n;
                            }
                            if (q != null) {
                                q.titulo = n;
                            }
                            return Parcelas.di(c.getSource(), l == null && q == null ? "No existe ese lugar." : "Ahora se llama " + n + ".", l == null && q == null ? 0 : 1);
                        }))))
                .then(Commands.literal("lista").executes(c -> {
                    Datos.get().lugares.forEach((n, l) -> c.getSource().sendSuccess(() -> Component.literal(n + (l.titulo.isEmpty() ? "" : " · " + l.titulo) + (l.secreto ? " (secreto)" : "") + ": "
                            + java.util.Arrays.toString(l.min) + " a " + java.util.Arrays.toString(l.max) + ", premio " + Config.formatear(l.premio)), false));
                    return Datos.get().lugares.size();
                })));
    }
}
