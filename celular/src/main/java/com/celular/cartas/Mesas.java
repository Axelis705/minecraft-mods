package com.celular.cartas;

import com.celular.net.BoomNet;
import com.celular.net.CelularNet;
import com.celular.plat.Net;
import com.celular.plat.Plat;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Las mesas de Boom! en el servidor. Una mesa tiene de 2 a 6 jugadores (personas o bots). El servidor reparte, decide de quién es el
 * turno y revisa cada jugada; a cada jugador le manda solo su mano y cuántas cartas tienen los demás. No se guarda nada en el mundo:
 * si el servidor se apaga, las partidas se acaban.
 */
public final class Mesas {
    public static final int MAX_PLAYERS = 6;
    static final long TURN_MS = 30_000, BOT_MS = 1300;
    private static final String[] BOT_NAMES = {"Creeper", "Zombi", "Aldeano", "Enderman", "Esqueleto", "Ajolote", "Abeja", "Golem"};

    static final class Jugador {
        UUID id;
        String name;
        boolean bot;
        final List<Integer> hand = new ArrayList<>();
        boolean saidBoom;
        int wins;
    }

    static final class Mesa {
        int id;
        String name;
        UUID host;
        final List<Jugador> players = new ArrayList<>();
        List<Integer> deck = new ArrayList<>();
        final List<Integer> discard = new ArrayList<>();
        boolean started, over;
        int turn, dir = 1, color;
        boolean drew;
        long turnAt;
        String winner = "";
        final List<String> log = new ArrayList<>();
        final Random r = new Random();
        long lastSeen = System.currentTimeMillis();
        /** Cuántas partidas se han repartido en esta mesa. */
        int partida;
    }

    private static final Map<Integer, Mesa> MESAS = new LinkedHashMap<>();
    private static final Map<UUID, Integer> MESA_OF = new HashMap<>();
    private static int nextId = 1;

    private Mesas() {
    }

    // ================================================================== pedidos

    public static void handle(BoomNet.Pide m, ServerPlayer p) {
        MinecraftServer s = Plat.server(p);
        if (p == null || s == null) {
            return;
        }
        Mesa t = mesaOf(p.getUUID());
        switch (m.what) {
            case BoomNet.Pide.LIST -> sendList(p);
            case BoomNet.Pide.CREATE -> {
                if (t != null) {
                    leave(s, p.getUUID());
                }
                t = new Mesa();
                t.id = nextId++;
                t.host = p.getUUID();
                t.name = p.getScoreboardName();
                MESAS.put(t.id, t);
                join(t, p);
                if (m.n > 0) {
                    for (int i = 0; i < Math.min(5, m.n); i++) {
                        addBot(t);
                    }
                }
                sendAll(s, t);
            }
            case BoomNet.Pide.JOIN -> {
                Mesa other = MESAS.get((int) m.n);
                if (other == null || other.started || other.players.size() >= MAX_PLAYERS) {
                    toast(p, "celular.boom.cant_join");
                    sendList(p);
                    return;
                }
                if (t != null && t != other) {
                    leave(s, p.getUUID());
                }
                join(other, p);
                other.log.add("join|" + p.getScoreboardName());
                sendAll(s, other);
            }
            case BoomNet.Pide.LEAVE -> {
                leave(s, p.getUUID());
                Net.toPlayer(p, new BoomNet.Datos("{}"));
            }
            case BoomNet.Pide.ADD_BOT -> {
                if (t != null && !t.started && p.getUUID().equals(t.host) && t.players.size() < MAX_PLAYERS) {
                    addBot(t);
                    sendAll(s, t);
                }
            }
            case BoomNet.Pide.KICK_BOT -> {
                if (t != null && !t.started && p.getUUID().equals(t.host)) {
                    for (int i = t.players.size() - 1; i >= 0; i--) {
                        if (t.players.get(i).bot) {
                            t.players.remove(i);
                            break;
                        }
                    }
                    sendAll(s, t);
                }
            }
            case BoomNet.Pide.START -> {
                if (t != null && p.getUUID().equals(t.host) && (!t.started || t.over) && t.players.size() >= 2) {
                    start(t);
                    sendAll(s, t);
                }
            }
            case BoomNet.Pide.PLAY -> {
                if (t != null) {
                    play(s, t, p.getUUID(), (int) m.n, m.color);
                }
            }
            case BoomNet.Pide.DRAW -> {
                if (t != null) {
                    draw(s, t, p.getUUID());
                }
            }
            case BoomNet.Pide.PASS -> {
                if (t != null) {
                    pass(s, t, p.getUUID());
                }
            }
            case BoomNet.Pide.BOOM -> {
                if (t != null) {
                    Jugador j = player(t, p.getUUID());
                    if (j != null && j.hand.size() <= 2 && !j.saidBoom) {
                        j.saidBoom = true;
                        t.log.add("boom|" + j.name);
                        sendAll(s, t);
                    }
                }
            }
            case BoomNet.Pide.STATE -> {
                if (t != null) {
                    send(s, t, p);
                } else {
                    Net.toPlayer(p, new BoomNet.Datos("{}"));
                }
            }
            default -> {
            }
        }
    }

    private static Mesa mesaOf(UUID id) {
        Integer k = MESA_OF.get(id);
        return k == null ? null : MESAS.get(k);
    }

    private static Jugador player(Mesa t, UUID id) {
        for (Jugador j : t.players) {
            if (!j.bot && j.id.equals(id)) {
                return j;
            }
        }
        return null;
    }

    private static void join(Mesa t, ServerPlayer p) {
        if (player(t, p.getUUID()) != null) {
            return;
        }
        Jugador j = new Jugador();
        j.id = p.getUUID();
        j.name = p.getScoreboardName();
        t.players.add(j);
        MESA_OF.put(p.getUUID(), t.id);
    }

    private static void addBot(Mesa t) {
        Jugador j = new Jugador();
        j.bot = true;
        j.id = UUID.randomUUID();
        List<String> free = new ArrayList<>(List.of(BOT_NAMES));
        for (Jugador o : t.players) {
            free.remove(o.name);
        }
        j.name = free.isEmpty() ? "Bot" : free.get(t.r.nextInt(free.size()));
        t.players.add(j);
    }

    public static void leave(MinecraftServer s, UUID id) {
        Mesa t = mesaOf(id);
        MESA_OF.remove(id);
        if (t == null) {
            return;
        }
        int idx = -1;
        for (int i = 0; i < t.players.size(); i++) {
            if (!t.players.get(i).bot && t.players.get(i).id.equals(id)) {
                idx = i;
            }
        }
        if (idx < 0) {
            return;
        }
        Jugador gone = t.players.remove(idx);
        // sus cartas regresan al mazo
        t.deck.addAll(gone.hand);
        boolean humans = false;
        for (Jugador j : t.players) {
            humans |= !j.bot;
        }
        if (!humans) {
            MESAS.remove(t.id);
            return;
        }
        if (id.equals(t.host)) {
            for (Jugador j : t.players) {
                if (!j.bot) {
                    t.host = j.id;
                    t.name = j.name;
                    break;
                }
            }
        }
        t.log.add("left|" + gone.name);
        if (t.started && !t.over) {
            if (t.players.size() < 2) {
                t.over = true;
                t.winner = t.players.isEmpty() ? "" : t.players.get(0).name;
            } else {
                if (idx < t.turn || t.turn >= t.players.size()) {
                    t.turn = Math.floorMod(t.turn - (idx < t.turn ? 1 : 0), t.players.size());
                }
                t.turnAt = System.currentTimeMillis();
                t.drew = false;
            }
        }
        sendAll(s, t);
    }

    // ================================================================== el juego

    static void start(Mesa t) {
        t.deck = Reglas.deck(t.r);
        t.discard.clear();
        t.log.clear();
        for (Jugador j : t.players) {
            j.hand.clear();
            j.saidBoom = false;
            for (int i = 0; i < Reglas.HAND; i++) {
                j.hand.add(t.deck.remove(t.deck.size() - 1));
            }
        }
        // la primera carta del montón es un número
        int first;
        do {
            first = t.deck.remove(t.deck.size() - 1);
            if (Reglas.wild(first) || Reglas.value(first) >= Reglas.SKIP) {
                t.deck.add(0, first);
                first = -1;
            }
        } while (first < 0);
        t.discard.add(first);
        t.color = Reglas.color(first);
        t.partida++;
        t.started = true;
        t.over = false;
        t.winner = "";
        t.dir = 1;
        t.turn = t.r.nextInt(t.players.size());
        t.drew = false;
        t.turnAt = System.currentTimeMillis();
        t.log.add("start|");
    }

    private static int top(Mesa t) {
        return t.discard.get(t.discard.size() - 1);
    }

    private static int next(Mesa t, int from, int steps) {
        return Math.floorMod(from + t.dir * steps, t.players.size());
    }

    private static int takeCard(Mesa t) {
        if (t.deck.isEmpty()) {
            int top = t.discard.remove(t.discard.size() - 1);
            t.deck.addAll(t.discard);
            t.discard.clear();
            t.discard.add(top);
            java.util.Collections.shuffle(t.deck, t.r);
        }
        return t.deck.isEmpty() ? -1 : t.deck.remove(t.deck.size() - 1);
    }

    private static void give(Mesa t, Jugador j, int n) {
        for (int i = 0; i < n; i++) {
            int c = takeCard(t);
            if (c >= 0) {
                j.hand.add(c);
            }
        }
        if (j.hand.size() > 1) {
            j.saidBoom = false;
        }
    }

    private static boolean myTurn(Mesa t, UUID id) {
        return t.started && !t.over && !t.players.isEmpty() && !t.players.get(t.turn).bot && t.players.get(t.turn).id.equals(id);
    }

    static void play(MinecraftServer s, Mesa t, UUID id, int index, int chosen) {
        if (!myTurn(t, id)) {
            return;
        }
        doPlay(s, t, index, chosen);
    }

    /** Tira la carta {@code index} de quien tiene el turno. */
    static void doPlay(MinecraftServer s, Mesa t, int index, int chosen) {
        Jugador j = t.players.get(t.turn);
        if (index < 0 || index >= j.hand.size()) {
            return;
        }
        int c = j.hand.get(index);
        if (!Reglas.playable(c, top(t), t.color)) {
            return;
        }
        j.hand.remove(index);
        t.discard.add(c);
        t.color = Reglas.wild(c) ? (chosen >= 0 && chosen < Reglas.NUM_COLORS ? chosen : Reglas.bestColor(j.hand, t.r)) : Reglas.color(c);
        t.log.add("play|" + j.name + "|" + c + "|" + t.color);
        // se quedó con una sin gritar "¡Boom!": roba 2
        if (j.hand.size() == 1 && !j.saidBoom) {
            give(t, j, 2);
            t.log.add("noboom|" + j.name);
        }
        if (j.hand.isEmpty()) {
            t.over = true;
            t.winner = j.name;
            j.wins++;
            t.log.add("win|" + j.name);
            if (s != null) {
                notifyHumans(s, t, "celular.boom.won", j.name);
                if (!j.bot) {
                    com.celular.xcraft.Xcraft.news(s, "minecraft:tnt", false, "celular.xcraft.n.boom", j.name, String.valueOf(t.players.size()));
                }
            }
            sendAll(s, t);
            return;
        }
        int v = Reglas.value(c);
        int steps = 1;
        if (v == Reglas.REVERSE) {
            t.dir = -t.dir;
            if (t.players.size() == 2) {
                steps = 2;
            }
        } else if (v == Reglas.SKIP) {
            steps = 2;
        } else if (v == Reglas.DRAW2 || v == Reglas.WITHER) {
            Jugador victim = t.players.get(next(t, t.turn, 1));
            give(t, victim, v == Reglas.DRAW2 ? 2 : 4);
            steps = 2;
        }
        t.turn = next(t, t.turn, steps);
        t.drew = false;
        t.turnAt = System.currentTimeMillis();
        sendAll(s, t);
    }

    static void draw(MinecraftServer s, Mesa t, UUID id) {
        if (!myTurn(t, id) || t.drew) {
            return;
        }
        doDraw(s, t);
    }

    private static void doDraw(MinecraftServer s, Mesa t) {
        Jugador j = t.players.get(t.turn);
        give(t, j, 1);
        t.drew = true;
        t.log.add("draw|" + j.name);
        // si lo que robó no se puede tirar, pasa solo
        int last = j.hand.isEmpty() ? -1 : j.hand.get(j.hand.size() - 1);
        if (last < 0 || !Reglas.playable(last, top(t), t.color)) {
            doPass(s, t);
        } else {
            sendAll(s, t);
        }
    }

    static void pass(MinecraftServer s, Mesa t, UUID id) {
        if (myTurn(t, id) && t.drew) {
            doPass(s, t);
        }
    }

    private static void doPass(MinecraftServer s, Mesa t) {
        t.turn = next(t, t.turn, 1);
        t.drew = false;
        t.turnAt = System.currentTimeMillis();
        sendAll(s, t);
    }

    private static int ticks;

    /** Cada tick del servidor (cada medio segundo revisa las mesas). */
    public static void everyTick(MinecraftServer s) {
        if (++ticks % 10 == 0 && !MESAS.isEmpty()) {
            tick(s);
        }
    }

    /** Juegan los bots y a quien se tarda mucho se le pasa el turno. */
    public static void tick(MinecraftServer s) {
        long now = System.currentTimeMillis();
        for (Mesa t : new ArrayList<>(MESAS.values())) {
            if (!t.started || t.over || t.players.size() < 2) {
                continue;
            }
            Jugador j = t.players.get(t.turn);
            if (j.bot && now - t.turnAt >= BOT_MS) {
                botMove(s, t, j);
            } else if (!j.bot && now - t.turnAt >= TURN_MS) {
                if (!t.drew) {
                    doDraw(s, t);
                }
                if (t.players.get(t.turn) == j) {
                    doPass(s, t);
                }
            }
        }
    }

    private static void botMove(MinecraftServer s, Mesa t, Jugador j) {
        int nextCount = t.players.get(next(t, t.turn, 1)).hand.size();
        if (j.hand.size() == 2) {
            j.saidBoom = t.r.nextInt(10) > 0;   // casi siempre se acuerda
        }
        int i = Reglas.botChoice(j.hand, top(t), t.color, nextCount);
        if (i >= 0) {
            doPlay(s, t, i, Reglas.bestColor(j.hand, t.r));
        } else if (!t.drew) {
            doDraw(s, t);
            t.turnAt = System.currentTimeMillis() - BOT_MS / 2;
        } else {
            doPass(s, t);
        }
    }

    // ================================================================== mandar

    private static JsonObject view(Mesa t, UUID me) {
        JsonObject o = new JsonObject();
        o.addProperty("id", t.id);
        o.addProperty("name", t.name);
        o.addProperty("host", t.host.equals(me));
        o.addProperty("started", t.started);
        o.addProperty("over", t.over);
        o.addProperty("winner", t.winner);
        o.addProperty("dir", t.dir);
        o.addProperty("color", t.color);
        o.addProperty("deck", t.deck.size());
        o.addProperty("top", t.discard.isEmpty() ? -1 : top(t));
        o.addProperty("drew", t.drew);
        o.addProperty("turnLeft", Math.max(0, TURN_MS - (System.currentTimeMillis() - t.turnAt)));
        JsonArray ps = new JsonArray();
        for (int i = 0; i < t.players.size(); i++) {
            Jugador j = t.players.get(i);
            JsonObject pj = new JsonObject();
            pj.addProperty("name", j.name);
            pj.addProperty("id", j.bot ? "" : j.id.toString());
            pj.addProperty("bot", j.bot);
            pj.addProperty("count", j.hand.size());
            pj.addProperty("turn", t.started && !t.over && i == t.turn);
            pj.addProperty("boom", j.saidBoom);
            pj.addProperty("wins", j.wins);
            pj.addProperty("me", !j.bot && j.id.equals(me));
            if (!j.bot && j.id.equals(me)) {
                JsonArray hand = new JsonArray();
                for (int c : j.hand) {
                    hand.add(c);
                }
                o.add("hand", hand);
                o.addProperty("myTurn", t.started && !t.over && i == t.turn);
                o.addProperty("seat", i);
            }
            if (t.over) {
                pj.addProperty("points", Reglas.points(j.hand));
            }
            ps.add(pj);
        }
        o.add("players", ps);
        JsonArray log = new JsonArray();
        for (int i = Math.max(0, t.log.size() - 6); i < t.log.size(); i++) {
            log.add(t.log.get(i));
        }
        o.add("log", log);
        o.addProperty("round", t.partida);
        return o;
    }

    private static void send(MinecraftServer s, Mesa t, ServerPlayer p) {
        Net.toPlayer(p, new BoomNet.Datos(view(t, p.getUUID()).toString()));
    }

    static void sendAll(MinecraftServer s, Mesa t) {
        if (s == null) {
            return;
        }
        for (Jugador j : t.players) {
            if (!j.bot) {
                ServerPlayer p = s.getPlayerList().getPlayer(j.id);
                if (p != null) {
                    send(s, t, p);
                }
            }
        }
    }

    private static void sendList(ServerPlayer p) {
        JsonObject o = new JsonObject();
        JsonArray l = new JsonArray();
        for (Mesa t : MESAS.values()) {
            JsonObject m = new JsonObject();
            m.addProperty("id", t.id);
            m.addProperty("name", t.name);
            m.addProperty("players", t.players.size());
            m.addProperty("started", t.started && !t.over);
            l.add(m);
        }
        o.add("tables", l);
        o.addProperty("list", true);
        Net.toPlayer(p, new BoomNet.Datos(o.toString()));
    }

    private static void toast(ServerPlayer p, String key) {
        Net.toPlayer(p, new CelularNet.Notify(CelularNet.Notify.BOOM, "", key));
    }

    private static void notifyHumans(MinecraftServer s, Mesa t, String key, String arg) {
        for (Jugador j : t.players) {
            if (!j.bot) {
                ServerPlayer p = s.getPlayerList().getPlayer(j.id);
                if (p != null) {
                    Net.toPlayer(p, new CelularNet.Notify(CelularNet.Notify.BOOM, arg, key));
                }
            }
        }
    }

    public static void stopping() {
        MESAS.clear();
        MESA_OF.clear();
    }

    // ================================================================== prueba de reglas (la corre "/celular prueba")

    public static int selfTest(java.util.function.Consumer<String> log) {
        int bad = 0;
        Random r = new Random(3);
        bad += check(log, "boom_mazo", Reglas.deck(r).size() == 108);
        bad += check(log, "boom_jugable", Reglas.playable(Reglas.card(0, 5), Reglas.card(0, 9), 0) && Reglas.playable(Reglas.card(2, 9), Reglas.card(0, 9), 0)
                && !Reglas.playable(Reglas.card(2, 3), Reglas.card(0, 9), 0) && Reglas.playable(Reglas.card(4, Reglas.WITHER), Reglas.card(1, 2), 1));
        // una partida entera de 4 bots termina con un ganador
        Mesa t = new Mesa();
        t.id = -1;
        t.host = UUID.randomUUID();
        for (int i = 0; i < 4; i++) {
            addBot(t);
        }
        start(t);
        int moves = 0;
        while (!t.over && moves < 5000) {
            Jugador j = t.players.get(t.turn);
            botMove(null, t, j);
            moves++;
        }
        int total = t.deck.size() + t.discard.size();
        for (Jugador j : t.players) {
            total += j.hand.size();
        }
        bad += check(log, "boom_partida", t.over && !t.winner.isEmpty() && total == 108);
        return bad;
    }

    private static int check(java.util.function.Consumer<String> log, String name, boolean ok) {
        log.accept(name + (ok ? " OK" : " FALLO"));
        return ok ? 0 : 1;
    }
}
