package com.axelismon.serie;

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
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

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
            Datos.Jugador j = Datos.jugador(p.getUUID());
            if (!j.descubiertos.add(e.getKey())) {
                p.displayClientMessage(Component.literal(bonito(e.getKey())).withStyle(ChatFormatting.GOLD), true);
                return false;
            }
            Datos.cambio();
            Datos.Lugar l = e.getValue();
            if (l.premio > 0) {
                Banco.depositar(p.getUUID(), l.premio);
            }
            p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 20));
            p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal((l.secreto ? "¡Zona secreta descubierta!" : "Lugar nuevo")
                    + (l.premio > 0 ? "  +" + Config.formatear(l.premio) : "")).withStyle(ChatFormatting.YELLOW)));
            p.connection.send(new ClientboundSetTitleTextPacket(Component.literal(bonito(e.getKey())).withStyle(l.secreto ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GOLD)));
            p.playNotifySound(l.secreto ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.PLAYER_LEVELUP, SoundSource.MASTER, 0.7f, 1f);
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
                    c.getSource().sendSuccess(() -> Component.literal("★ " + bonito(n)).withStyle(ChatFormatting.GOLD), false);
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
                .then(Commands.literal("lista").executes(c -> {
                    Datos.get().lugares.forEach((n, l) -> c.getSource().sendSuccess(() -> Component.literal(n + (l.secreto ? " (secreto)" : "") + ": "
                            + java.util.Arrays.toString(l.min) + " a " + java.util.Arrays.toString(l.max) + ", premio " + Config.formatear(l.premio)), false));
                    return Datos.get().lugares.size();
                })));
    }
}
