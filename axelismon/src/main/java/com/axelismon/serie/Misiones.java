package com.axelismon.serie;

import com.axelismon.Banco;
import com.axelismon.Config;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Misiones del día: cada jugador recibe unas pocas al azar de la lista de la config; se cumplen solas y pagan al instante. */
public final class Misiones {
    private Misiones() {
    }

    /** tipo: capturar, vencer, entrenador, minar o explorar. que: "" = cualquiera; si no, un tipo de Pokémon (fire), una especie (pikachu) o un mineral (diamond_ore). */
    public static final class Mision {
        public String id = "";
        public String texto = "";
        public String tipo = "";
        public String que = "";
        public int cantidad = 1;
        public long dinero;
        /** Giros de ruleta extra de premio. */
        public int giros;
        /** Desde qué día de la serie puede tocar. */
        public int desdeDia = 1;

        public Mision() {
        }

        public Mision(String id, String texto, String tipo, String que, int cantidad, long dinero, int giros, int desdeDia) {
            this.id = id;
            this.texto = texto;
            this.tipo = tipo;
            this.que = que;
            this.cantidad = cantidad;
            this.dinero = dinero;
            this.giros = giros;
            this.desdeDia = desdeDia;
        }
    }

    private static final int HECHA = -1;

    private static Mision buscar(String id) {
        for (Mision m : Config.actual.misiones) {
            if (m.id.equals(id)) {
                return m;
            }
        }
        return null;
    }

    /** Las de hoy: id → cuánto lleva (−1 = cumplida). Se sortean la primera vez que hacen falta en el día. */
    public static Map<String, Integer> deHoy(ServerPlayer p) {
        Datos.Jugador j = Datos.jugador(p.getUUID());
        String hoy = Serie.hoy().toString();
        if (hoy.equals(j.fechaMisiones)) {
            return j.misiones;
        }
        List<Mision> l = new ArrayList<>();
        int dia = Math.max(1, Serie.dia());
        for (Mision m : Config.actual.misiones) {
            boolean quedan = !m.tipo.equals("explorar") || Datos.get().lugares.size() - j.descubiertos.size() >= m.cantidad;
            if (m.desdeDia <= dia && quedan && (!m.tipo.equals("minar") || !Datos.get().minas.isEmpty())) {
                l.add(m);
            }
        }
        Collections.shuffle(l, new Random(hoy.hashCode() * 31L + p.getUUID().hashCode()));
        j.fechaMisiones = hoy;
        j.misiones = new LinkedHashMap<>();
        for (Mision m : l.subList(0, Math.min(l.size(), Math.max(0, Config.actual.misionesPorDia)))) {
            j.misiones.put(m.id, 0);
        }
        Datos.cambio();
        return j.misiones;
    }

    /** Algo pasó: suma a las misiones que lo pidan. {@code que} son las palabras que lo describen, separadas por espacios (especie y tipos). */
    public static void avance(ServerPlayer p, String tipo, String que, int n) {
        if (!Serie.empezo()) {
            return;
        }
        List<String> palabras = List.of(que.toLowerCase(java.util.Locale.ROOT).split(" "));
        Map<String, Integer> hoy = deHoy(p);
        for (Map.Entry<String, Integer> e : hoy.entrySet()) {
            Mision m = buscar(e.getKey());
            if (m == null || e.getValue() == HECHA || !m.tipo.equals(tipo) || !m.que.isEmpty() && !palabras.contains(m.que)) {
                continue;
            }
            int va = e.getValue() + n;
            Datos.cambio();
            if (va < m.cantidad) {
                e.setValue(va);
                p.displayClientMessage(Component.literal(m.texto + "  " + va + "/" + m.cantidad).withStyle(ChatFormatting.AQUA), true);
                continue;
            }
            e.setValue(HECHA);
            if (m.dinero > 0) {
                Banco.depositar(p.getUUID(), m.dinero);
            }
            Datos.jugador(p.getUUID()).girosExtra += m.giros;
            p.sendSystemMessage(Component.literal("¡Misión cumplida! ").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD)
                    .append(Component.literal(m.texto + "  +" + premio(m)).withStyle(st -> st.withColor(ChatFormatting.YELLOW).withBold(false))));
            p.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.MASTER, 0.7f, 1.3f);
        }
    }

    private static String premio(Mision m) {
        String g = m.giros > 0 ? m.giros + (m.giros == 1 ? " giro de ruleta" : " giros de ruleta") : "";
        return m.dinero > 0 ? Config.formatear(m.dinero) + (g.isEmpty() ? "" : " y " + g) : g;
    }

    static void comandos(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("misiones").executes(c -> {
            ServerPlayer p = c.getSource().getPlayerOrException();
            if (!Serie.empezo()) {
                return Parcelas.di(c.getSource(), "Las misiones empiezan junto con la serie.", 0);
            }
            c.getSource().sendSuccess(() -> Component.literal("Tus misiones de hoy").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), false);
            int hechas = 0;
            for (Map.Entry<String, Integer> e : deHoy(p).entrySet()) {
                Mision m = buscar(e.getKey());
                if (m == null) {
                    continue;
                }
                boolean si = e.getValue() == HECHA;
                hechas += si ? 1 : 0;
                String t = si ? "★ " + m.texto : "☆ " + m.texto + "  " + e.getValue() + "/" + m.cantidad + "  → " + premio(m);
                c.getSource().sendSuccess(() -> Component.literal(t).withStyle(si ? ChatFormatting.GREEN : ChatFormatting.WHITE), false);
            }
            return hechas;
        }).then(Commands.literal("cambiar").requires(x -> x.hasPermission(2)).then(Commands.argument("jugadores", EntityArgument.players()).executes(c -> {
            var l = EntityArgument.getPlayers(c, "jugadores");
            for (ServerPlayer p : l) {
                Datos.jugador(p.getUUID()).fechaMisiones = "";
            }
            return Parcelas.di(c.getSource(), "Se sortean de nuevo.", l.size());
        }))));
    }
}
