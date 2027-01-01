package com.axelismon.serie;

import com.axelismon.Aviso;
import com.axelismon.Config;
import com.axelismon.EquipoPayload;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Los equipos de jugadores: se ven en el mapa, comparten el marcador que pone cada quien y lo que señalan con la rueda del ratón. Se guardan con el mundo.
 * Aquí también pasan los marcadores de quien juega solo (nadie más los recibe).
 */
public final class Equipos {
    private Equipos() {
    }

    public static final class Equipo {
        public List<String> miembros = new ArrayList<>();
    }

    /** A quién lo invitaron y quién. */
    private static final Map<UUID, Set<UUID>> INVITADOS = new HashMap<>();
    /** El marcador de cada quien: x, z. */
    private static final Map<UUID, int[]> MARCAS = new HashMap<>();
    private static final Map<UUID, Long> SENALES = new HashMap<>();

    static void registrar() {
        ServerPlayConnectionEvents.JOIN.register((h, s, server) -> server.execute(() -> {
            Datos.jugador(h.getPlayer().getUUID()).nombre = h.getPlayer().getGameProfile().getName();
            avisarA(server, h.getPlayer().getUUID());
        }));
        ServerPlayConnectionEvents.DISCONNECT.register((h, server) -> {
            UUID u = h.getPlayer().getUUID();
            INVITADOS.remove(u);
            INVITADOS.values().forEach(x -> x.remove(u));
            MARCAS.remove(u);
            SENALES.remove(u);
        });
    }

    public static Equipo de(UUID u) {
        return Datos.get().equipos.stream().filter(e -> e.miembros.contains(u.toString())).findFirst().orElse(null);
    }

    /** Los que están conectados de su equipo, con él incluido; si no tiene, solo él. */
    private static List<ServerPlayer> conectados(MinecraftServer s, UUID u) {
        Equipo e = de(u);
        List<String> l = e == null ? List.of(u.toString()) : e.miembros;
        return l.stream().map(x -> s.getPlayerList().getPlayer(UUID.fromString(x))).filter(java.util.Objects::nonNull).toList();
    }

    private static String nombre(String u) {
        String n = Datos.jugador(UUID.fromString(u)).nombre;
        return n == null || n.isEmpty() ? "?" : n;
    }

    // ------------------------------------------------------------------ lo que ve cada quien

    static void segundo(MinecraftServer s) {
        for (Equipo e : Datos.get().equipos) {
            for (String m : e.miembros) {
                ServerPlayer p = s.getPlayerList().getPlayer(UUID.fromString(m));
                if (p != null) {
                    mandar(p);
                }
            }
        }
    }

    private static void avisarA(MinecraftServer s, UUID u) {
        conectados(s, u).forEach(Equipos::mandar);
    }

    static void mandar(ServerPlayer p) {
        if (p.connection == null || !ServerPlayNetworking.canSend(p, EquipoPayload.TYPE)) {
            return;
        }
        List<EquipoPayload.Miembro> l = new ArrayList<>();
        Equipo e = de(p.getUUID());
        for (String m : e == null ? List.of(p.getStringUUID()) : e.miembros) {
            UUID u = UUID.fromString(m);
            ServerPlayer q = p.server.getPlayerList().getPlayer(u);
            int[] marca = MARCAS.get(u);
            boolean aqui = q != null && q.level() == p.level() && !q.isSpectator();
            l.add(new EquipoPayload.Miembro(u, nombre(m), q != null, aqui, aqui ? q.getBlockX() : 0, aqui ? q.getBlockZ() : 0, marca != null, marca == null ? 0 : marca[0], marca == null ? 0 : marca[1]));
        }
        List<String> invita = INVITADOS.getOrDefault(p.getUUID(), Set.of()).stream().map(u -> nombre(u.toString())).toList();
        ServerPlayNetworking.send(p, new EquipoPayload(e != null, Config.actual.equipoMaximo, l, invita));
    }

    // ------------------------------------------------------------------ lo que pide cada quien (llega de la red: se revisa todo)

    /** "invitar|nombre", "aceptar|nombre", "rechazar|nombre", "echar|nombre", "salir", "marca|x|z", "sinmarca", "senal|x|y|z|entidad". */
    public static boolean pide(ServerPlayer p, String que) {
        String[] q = que.split("\\|", -1);
        try {
            return switch (q[0]) {
                case "invitar" -> invitar(p, p.server.getPlayerList().getPlayerByName(q[1]));
                case "aceptar" -> aceptar(p, q[1]);
                case "rechazar" -> rechazar(p, q[1]);
                case "echar" -> echar(p, q[1]);
                case "salir" -> salir(p.server, p.getUUID());
                case "marca" -> marcar(p, Math.clamp(Integer.parseInt(q[1]), -4000, 4000), Math.clamp(Integer.parseInt(q[2]), -4000, 4000));
                case "sinmarca" -> {
                    MARCAS.remove(p.getUUID());
                    avisarA(p.server, p.getUUID());
                    yield true;
                }
                case "senal" -> senal(p, Double.parseDouble(q[1]), Double.parseDouble(q[2]), Double.parseDouble(q[3]), Integer.parseInt(q[4]));
                default -> false;
            };
        } catch (NumberFormatException | ArrayIndexOutOfBoundsException e) {
            return false;
        }
    }

    private static boolean marcar(ServerPlayer p, int x, int z) {
        MARCAS.put(p.getUUID(), new int[]{x, z});
        avisarA(p.server, p.getUUID());
        return true;
    }

    private static boolean senal(ServerPlayer p, double x, double y, double z, int entidad) {
        long ya = System.currentTimeMillis();
        if (ya - SENALES.getOrDefault(p.getUUID(), 0L) < 400 || !(p.distanceToSqr(x, y, z) < 260 * 260)) {
            return false;
        }
        SENALES.put(p.getUUID(), ya);
        for (ServerPlayer q : conectados(p.server, p.getUUID())) {
            if (q != p && q.level() == p.level() && ServerPlayNetworking.canSend(q, com.axelismon.SenalPayload.TYPE)) {
                ServerPlayNetworking.send(q, new com.axelismon.SenalPayload(p.getUUID(), x, y, z, entidad));
            }
        }
        return true;
    }

    public static boolean invitar(ServerPlayer p, ServerPlayer a) {
        Equipo e = de(p.getUUID());
        if (a == null || a == p) {
            return no(p, "Esa persona no está conectada");
        }
        if (de(a.getUUID()) != null) {
            return no(p, a.getGameProfile().getName() + " ya tiene equipo");
        }
        if (e != null && e.miembros.size() >= Config.actual.equipoMaximo) {
            return no(p, "Tu equipo ya está lleno: caben " + Config.actual.equipoMaximo);
        }
        String yo = p.getGameProfile().getName();
        if (INVITADOS.computeIfAbsent(a.getUUID(), k -> new HashSet<>()).add(p.getUUID())) {
            Aviso.mandar(a, "equipo", Aviso.Icono.ESCUDO, Aviso.AZUL, yo + " te invita a su equipo", "Acepta en el mapa (M) o en el chat", "aviso");
            a.sendSystemMessage(Component.literal(yo + " te invita a su equipo. ").withStyle(ChatFormatting.GRAY)
                    .append(boton("[Aceptar]", "/equipo aceptar " + yo, ChatFormatting.GREEN)).append(" ").append(boton("[No, gracias]", "/equipo rechazar " + yo, ChatFormatting.RED)));
            mandar(a);
        }
        Aviso.mandar(p, "equipo", Aviso.Icono.PALOMITA, Aviso.VERDE, "Invitación enviada", "Falta que " + a.getGameProfile().getName() + " acepte", "");
        return true;
    }

    private static Component boton(String t, String comando, ChatFormatting c) {
        return Component.literal(t).withStyle(s -> s.withColor(c).withBold(true).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, comando))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("Clic aquí"))));
    }

    private static UUID invito(ServerPlayer p, String nombre) {
        return INVITADOS.getOrDefault(p.getUUID(), Set.of()).stream().filter(u -> nombre(u.toString()).equalsIgnoreCase(nombre)).findFirst().orElse(null);
    }

    public static boolean aceptar(ServerPlayer p, String nombre) {
        UUID u = invito(p, nombre);
        if (u == null) {
            return no(p, "Esa invitación ya no está");
        }
        if (de(p.getUUID()) != null) {
            return no(p, "Primero sal del equipo que ya tienes");
        }
        Equipo e = de(u);
        if (e != null && e.miembros.size() >= Config.actual.equipoMaximo) {
            return no(p, "Ese equipo ya se llenó");
        }
        if (e == null) {
            e = new Equipo();
            e.miembros.add(u.toString());
            Datos.get().equipos.add(e);
        }
        e.miembros.add(p.getStringUUID());
        INVITADOS.remove(p.getUUID());
        Datos.cambio();
        for (ServerPlayer q : conectados(p.server, p.getUUID())) {
            Aviso.mandar(q, "equipo", Aviso.Icono.ESCUDO, Aviso.VERDE, q == p ? "Ya tienes equipo" : p.getGameProfile().getName() + " entró al equipo", "Se ven en el mapa y comparten marcas", "medalla");
        }
        avisarA(p.server, p.getUUID());
        return true;
    }

    public static boolean rechazar(ServerPlayer p, String nombre) {
        UUID u = invito(p, nombre);
        if (u != null) {
            INVITADOS.get(p.getUUID()).remove(u);
            mandar(p);
        }
        return u != null;
    }

    /** Solo el primero del equipo (el que lo hizo) puede sacar a alguien. */
    public static boolean echar(ServerPlayer p, String nombre) {
        Equipo e = de(p.getUUID());
        if (e == null || !e.miembros.get(0).equals(p.getStringUUID())) {
            return no(p, "Solo quien hizo el equipo puede sacar a alguien");
        }
        String m = e.miembros.stream().filter(x -> nombre(x).equalsIgnoreCase(nombre) && !x.equals(p.getStringUUID())).findFirst().orElse(null);
        return m != null && salir(p.server, UUID.fromString(m));
    }

    public static boolean salir(MinecraftServer s, UUID u) {
        Equipo e = de(u);
        if (e == null) {
            return false;
        }
        List<ServerPlayer> antes = conectados(s, u);
        e.miembros.remove(u.toString());
        if (e.miembros.size() < 2) {
            Datos.get().equipos.remove(e);
        }
        Datos.cambio();
        for (ServerPlayer q : antes) {
            mandar(q);
            Aviso.mandar(q, "equipo", Aviso.Icono.ESCUDO, Aviso.ROJO, q.getUUID().equals(u) ? "Ya no estás en el equipo" : nombre(u.toString()) + " salió del equipo", "", "aviso");
        }
        return true;
    }

    private static boolean no(ServerPlayer p, String que) {
        Aviso.no(p, "equipo", "Equipo", que);
        return false;
    }

    // ------------------------------------------------------------------ /equipo

    static void comandos(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("equipo")
                .executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    Equipo e = de(p.getUUID());
                    return Parcelas.di(c.getSource(), e == null ? "No tienes equipo. Invita a alguien con /equipo invitar, o desde el mapa (M)." : "Tu equipo: " + String.join(", ", e.miembros.stream().map(Equipos::nombre).toList()),
                            e == null ? 0 : e.miembros.size());
                })
                .then(Commands.literal("invitar").then(Commands.argument("jugador", EntityArgument.player()).executes(c -> si(invitar(c.getSource().getPlayerOrException(), EntityArgument.getPlayer(c, "jugador"))))))
                .then(Commands.literal("aceptar").then(nombre().executes(c -> si(aceptar(c.getSource().getPlayerOrException(), cual(c))))))
                .then(Commands.literal("rechazar").then(nombre().executes(c -> si(rechazar(c.getSource().getPlayerOrException(), cual(c))))))
                .then(Commands.literal("salir").executes(c -> si(salir(c.getSource().getServer(), c.getSource().getPlayerOrException().getUUID())))));
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, String> nombre() {
        return Commands.argument("nombre", com.mojang.brigadier.arguments.StringArgumentType.word());
    }

    private static String cual(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        return com.mojang.brigadier.arguments.StringArgumentType.getString(c, "nombre");
    }

    private static int si(boolean b) {
        return b ? 1 : 0;
    }
}
