package com.coleccionista.evento;

import com.axeliscore.AxelisCore;
import com.axeliscore.data.PlayerStore;
import com.axeliscore.plat.Plat;
import com.coleccionista.Coleccionista;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.ArrayList;
import java.util.List;

/**
 * La decisión del organizador después de cada muerte (30-nov-2026, Axelis: "después de cada muerte, que me digas: ¿quieres continuar a
 * que caiga otro, o paramos y seguimos?"). La usan los juegos donde caen varios uno por uno: la caja sorpresa (Resortes), el piano y la
 * hora del té. Cuando alguien cae, el juego se detiene un momento y a quien organiza le sale una ventana con dos botones (y en el chat, los
 * mismos dos botones para darles clic); si nadie contesta en {@link #segundos} o no hay organizador conectado, decide solo: sigue hasta
 * que caigan {@link #objetivoAuto(int)} (3 si empezaron 16 o más, 2 si 8 o más, 1 si menos).
 */
public final class Decision {
    private static final String MOD = Coleccionista.MODID;
    public static final String KEY = MOD + ":decision";
    /** Cuánto se espera la respuesta del organizador. */
    public static int segundos = 25;

    private static String juego;
    private static Runnable seguir, parar;
    private static long hasta;
    private static int n, muertos, objetivo;

    private Decision() {
    }

    public static void init() {
        AxelisCore.onServerTick(Decision::tick);
        AxelisCore.onLogin(p -> PlayerStore.Sync.toPlayer(p, KEY, estado()));
    }

    /** Cuántos caen si decide el juego solo (según cuántos empezaron esa prueba). */
    public static int objetivoAuto(int alEmpezar) {
        return alEmpezar >= 16 ? 3 : alEmpezar >= 8 ? 2 : 1;
    }

    public static boolean pendiente() {
        return juego != null;
    }

    public static boolean pendiente(String j) {
        return j.equals(juego);
    }

    /** Quienes pueden decidir: los que organizan (o el dueño de la partida) y están conectados. */
    private static List<ServerPlayer> organizadores(MinecraftServer s) {
        List<ServerPlayer> l = new ArrayList<>();
        Evento ev = Evento.get(s);
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (Plat.isOp(p) || Plat.isHost(p) || ev.esOrganizador(p.getUUID())) {
                l.add(p);
            }
        }
        return l;
    }

    /**
     * Acaba de caer alguien en el juego {@code j}: ¿sigue (que caiga otro) o se para? {@code cayo}: quién; {@code muertos}: cuántos van en
     * esta prueba; {@code vivos}: cuántos siguen jugando; {@code objetivo}: cuántos caerían si decide solo. Si quedan menos de dos, se para
     * sin preguntar.
     */
    public static void tras(MinecraftServer s, String j, String cayo, int muertos, int vivos, int objetivo, Runnable seguir, Runnable parar) {
        List<ServerPlayer> orgs = organizadores(s);
        if (vivos <= 1) {
            parar.run();
            return;
        }
        if (orgs.isEmpty() || segundos <= 0) {
            boolean sigue = muertos < objetivo;
            Coleccionista.LOGGER.info("COLECCIONISTA_DECISION {} sola muertos={} objetivo={} {}", j, muertos, objetivo, sigue ? "sigue" : "para");
            (sigue ? seguir : parar).run();
            return;
        }
        juego = j;
        Decision.seguir = seguir;
        Decision.parar = parar;
        Decision.muertos = muertos;
        Decision.objetivo = objetivo;
        hasta = s.overworld().getGameTime() + segundos * 20L;
        n++;
        CompoundTag t = estado();
        t.putString("cayo", cayo);
        t.putInt("vivos", vivos);
        for (ServerPlayer p : orgs) {
            PlayerStore.Sync.toPlayer(p, KEY, t);
            p.playNotifySound(SoundEvents.NOTE_BLOCK_BELL.get(), SoundSource.MASTER, 1F, 0.8F);
            Component si = Component.translatable(MOD + ".decision.otro").withStyle(Style.EMPTY.withColor(ChatFormatting.RED).withBold(true)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/evento decidir otro"))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable(MOD + ".decision.otro_ayuda"))));
            Component no = Component.translatable(MOD + ".decision.seguimos").withStyle(Style.EMPTY.withColor(ChatFormatting.GREEN).withBold(true)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/evento decidir seguimos"))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable(MOD + ".decision.seguimos_ayuda"))));
            Plat.msg(p, Component.literal("[Organizador] ").withStyle(ChatFormatting.DARK_GRAY)
                    .append(Component.translatable(MOD + ".decision.pregunta", cayo, muertos, vivos).withStyle(ChatFormatting.GOLD))
                    .append(" ").append(si).append("  ").append(no), false);
        }
        Coleccionista.LOGGER.info("COLECCIONISTA_DECISION {} pregunta cayo={} muertos={} vivos={} objetivo={}", j, cayo, muertos, vivos, objetivo);
    }

    /** La respuesta: {@code otro} = que caiga otro; si no, se para y se sigue con lo que viene. */
    public static boolean responder(MinecraftServer s, boolean otro, String quien) {
        if (juego == null) {
            return false;
        }
        String j = juego;
        Runnable r = otro ? seguir : parar;
        limpiar(s);
        Coleccionista.LOGGER.info("COLECCIONISTA_DECISION {} {} ({})", j, otro ? "otro" : "seguimos", quien);
        Anuncio.organizadores(s, Component.translatable(MOD + (otro ? ".decision.dijo_otro" : ".decision.dijo_seguimos"), quien));
        r.run();
        return true;
    }

    private static void tick(MinecraftServer s) {
        if (juego != null && s.overworld().getGameTime() >= hasta) {
            boolean sigue = muertos < objetivo;
            String j = juego;
            Runnable r = sigue ? seguir : parar;
            limpiar(s);
            Coleccionista.LOGGER.info("COLECCIONISTA_DECISION {} sin_respuesta {}", j, sigue ? "sigue" : "para");
            Anuncio.organizadores(s, Component.translatable(MOD + (sigue ? ".decision.solo_otro" : ".decision.solo_seguimos")));
            r.run();
        }
    }

    private static void limpiar(MinecraftServer s) {
        juego = null;
        seguir = parar = null;
        PlayerStore.Sync.toAll(s, KEY, estado());
    }

    /** Al reiniciar el evento o una prueba: nada pendiente. */
    public static void reiniciar(MinecraftServer s) {
        if (juego != null) {
            limpiar(s);
        }
    }

    public static CompoundTag estado() {
        CompoundTag t = new CompoundTag();
        if (juego != null) {
            t.putString("juego", juego);
            t.putInt("n", n);
            t.putInt("muertos", muertos);
            t.putInt("objetivo", objetivo);
            t.putLong("hasta", hasta);
        }
        return t;
    }
}
