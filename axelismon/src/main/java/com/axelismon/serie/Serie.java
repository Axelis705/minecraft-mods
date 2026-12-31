package com.axelismon.serie;

import com.axelismon.Axelismon;
import com.axelismon.Config;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;

/** Los días de la serie: cada día a la hora de cambio sube el nivel máximo de los salvajes. Nada de esto actúa hasta /serie iniciar. */
public final class Serie {
    private Serie() {
    }

    private static int reloj;
    private static int diaAnunciado = -1;

    public static void registrar() {
        ServerLifecycleEvents.SERVER_STARTING.register(s -> {
            Datos.abrir(s);
            diaAnunciado = -1;
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> Datos.guardar(true));
        ServerTickEvents.END_SERVER_TICK.register(s -> {
            Ruleta.tick(s);
            Cupulas.tick(s, ++reloj);
            if (reloj % 20 == 0) {
                Mina.segundo(s);
                Tiempo.segundo(s);
                Parcelas.segundo(s);
                Zonas.segundo(s);
                revisarDia(s);
            }
            if (reloj % 600 == 0) {
                Datos.guardar(false);
            }
        });
        Mina.registrar();
        Cupulas.registrar();
        ManoIsla.registrar();
        Parcelas.registrar();
        Tiempo.registrar();
        if (FabricLoader.getInstance().isModLoaded("cobblemon")) {
            try {
                com.axelismon.compat.CobblemonNiveles.registrar();
                com.axelismon.compat.CobblemonMisiones.registrar();
            } catch (Throwable t) {
                Axelismon.LOG.error("[Axelismon] No se pudo conectar con Cobblemon: {}", t.toString());
            }
        }
    }

    // ------------------------------------------------------------------ el día

    /** La fecha "de juego": cambia a la hora de cambio, no a medianoche. */
    public static LocalDate hoy() {
        ZoneId zona;
        try {
            zona = ZoneId.of(Config.actual.zonaHoraria);
        } catch (Exception e) {
            zona = ZoneId.systemDefault();
        }
        return ZonedDateTime.now(zona).minusHours(Config.actual.horaCambio).toLocalDate();
    }

    public static boolean empezo() {
        return !Datos.get().inicio.isBlank();
    }

    /** Día de la serie (1 = el primero), o 0 si no ha empezado. */
    public static int dia() {
        Datos d = Datos.get();
        if (!empezo()) {
            return 0;
        }
        if (d.pausadaEn > 0) {
            return d.pausadaEn;
        }
        return (int) Math.max(1, ChronoUnit.DAYS.between(LocalDate.parse(d.inicio), hoy()) + 1 + d.ajuste);
    }

    /** Nivel máximo de los salvajes hoy (0 = no se tocan). */
    public static int maximoSalvaje() {
        int dia = dia();
        int[] n = Config.actual.nivelesSalvajes;
        return dia == 0 || n.length == 0 ? 0 : Math.max(1, Math.min(100, n[Math.min(dia, n.length) - 1]));
    }

    private static void revisarDia(MinecraftServer s) {
        int d = dia();
        if (diaAnunciado != -1 && d != diaAnunciado && d > 0) {
            Component m = Component.literal("¡Empieza el día " + d + "! ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                    .append(Component.literal("Los Pokémon salvajes salen del nivel 1 al " + maximoSalvaje() + ".")
                            .withStyle(st -> st.withColor(ChatFormatting.YELLOW).withBold(false)));
            s.getPlayerList().broadcastSystemMessage(m, false);
            java.util.List<String> abren = Cupulas.abren(d);
            if (!abren.isEmpty()) {
                s.getPlayerList().broadcastSystemMessage(Component.literal("Hoy abre: " + String.join(", ", abren) + ".").withStyle(ChatFormatting.AQUA), false);
            }
            s.getPlayerList().getPlayers().forEach(p -> p.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.MASTER, 0.7f, 1f));
        }
        diaAnunciado = d;
    }

    // ------------------------------------------------------------------ comandos

    public static void comandos(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("serie").executes(c -> estado(c.getSource()))
                .then(Commands.literal("iniciar").requires(x -> x.hasPermission(2)).executes(c -> {
                    Datos x = Datos.get();
                    x.inicio = hoy().toString();
                    x.ajuste = 0;
                    x.pausadaEn = 0;
                    return listo(c.getSource());
                }))
                .then(Commands.literal("dia").requires(x -> x.hasPermission(2))
                        .then(Commands.argument("numero", IntegerArgumentType.integer(1, 365)).executes(c -> {
                            int n = IntegerArgumentType.getInteger(c, "numero");
                            Datos x = Datos.get();
                            if (!empezo()) {
                                x.inicio = hoy().toString();
                            }
                            if (x.pausadaEn > 0) {
                                x.pausadaEn = n;
                            } else {
                                x.ajuste = n - 1 - (int) ChronoUnit.DAYS.between(LocalDate.parse(x.inicio), hoy());
                            }
                            return listo(c.getSource());
                        })))
                .then(Commands.literal("pausar").requires(x -> x.hasPermission(2)).executes(c -> {
                    if (empezo()) {
                        Datos.get().pausadaEn = dia();
                    }
                    return listo(c.getSource());
                }))
                .then(Commands.literal("seguir").requires(x -> x.hasPermission(2)).executes(c -> {
                    Datos x = Datos.get();
                    if (x.pausadaEn > 0) {
                        int n = x.pausadaEn;
                        x.pausadaEn = 0;
                        x.ajuste = n - 1 - (int) ChronoUnit.DAYS.between(LocalDate.parse(x.inicio), hoy());
                    }
                    return listo(c.getSource());
                }))
                .then(Commands.literal("detener").requires(x -> x.hasPermission(2)).executes(c -> {
                    Datos.get().inicio = "";
                    Datos.get().pausadaEn = 0;
                    return listo(c.getSource());
                })));
        Tiempo.comandos(d);
        Mina.comandos(d);
        Ruleta.comandos(d);
        Parcelas.comandos(d);
        Medallas.comandos(d);
        Zonas.comandos(d);
        Cupulas.comandos(d);
        Misiones.comandos(d);
    }

    private static int listo(CommandSourceStack s) {
        Datos.cambio();
        Datos.guardar(true);
        return estado(s);
    }

    private static int estado(CommandSourceStack s) {
        int d = dia();
        String t = d == 0 ? "La serie no ha empezado (un admin usa /serie iniciar)."
                : "Día " + d + (Datos.get().pausadaEn > 0 ? " (en pausa)" : "") + ": salvajes del nivel 1 al " + maximoSalvaje() + ".";
        s.sendSuccess(() -> Component.literal(t).withStyle(ChatFormatting.YELLOW), false);
        return d;
    }
}
