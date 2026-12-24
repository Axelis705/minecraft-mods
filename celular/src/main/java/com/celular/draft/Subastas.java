package com.celular.draft;

import com.celular.net.CelularNet;
import com.celular.net.DraftNet;
import com.celular.plat.Net;
import com.celular.plat.Plat;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Draft! en el servidor: todos empiezan con $20 y cinco lugares en su equipo. Sale una carta y, por turnos, cada quien da más o pasa; el
 * último que quede se la lleva. Con el equipo completo hay dos formas de decidir quién gana:
 * <ul>
 *   <li><b>Duelo</b> (la normal): cinco rondas con preguntas sorpresa ("¿Quién es más fuerte?"). Todos ponen una carta boca abajo, se voltean
 *       juntas y la mejor respuesta se lleva el punto. Cada carta se usa una sola vez;</li>
 *   <li><b>Clásico</b>: una sola pregunta, que se sabe desde el principio, y se suma todo el equipo.</li>
 * </ul>
 * Juegan de 2 a 6 (con bots si faltan). No se guarda nada en el mundo.
 */
public final class Subastas {
    public static final int MAX = 6, DINERO = 20, LUGARES = 5;
    static final long TURNO = 15_000, VENDIDA = 2600, SIN_VENDER = 1700, BOT = 850, LEER = 4600, PONER_CARTA = 25_000, LISTOS = 700;
    static final int SALA = 0, OFERTAS = 1, GOLPE = 2, FIN = 3, PREGUNTA = 4, PONER = 5, VER = 6;
    private static final String[] BOTS = {"Creeper", "Zombi", "Aldeano", "Enderman", "Esqueleto", "Ajolote", "Abeja", "Golem"};

    static final class Jugador {
        UUID id;
        String name;
        boolean bot, paso;
        int dinero, victorias;
        final List<Temas.Carta> cartas = new ArrayList<>();
        final List<Integer> pago = new ArrayList<>();
        /** Bots: hasta cuánto quiere dar por la carta de ahora. */
        int tope;
        /** Duelo: qué carta puso en esta ronda (-1: ninguna), en qué ronda usó cada una (-1: todavía la tiene) y cuántas rondas ganó. */
        int puesta = -1, puntos;
        final int[] usada = new int[LUGARES];
        long piensa;

        /** Todo lo que valieron sus cartas en las rondas (para desempatar). */
        int jugado(Sala t) {
            int n = 0;
            for (int i = 0; i < cartas.size(); i++) {
                n += usada[i] >= 0 && usada[i] < t.preguntas.size() ? cartas.get(i).puntos(t.preguntas.get(usada[i])) : 0;
            }
            return n;
        }

        boolean lleno() {
            return cartas.size() >= LUGARES;
        }

        /** Lo más que puede dar: siempre tiene que quedarle $1 para cada lugar vacío. */
        int maximo() {
            return lleno() ? 0 : dinero - (LUGARES - cartas.size() - 1);
        }

        int total(int pregunta) {
            return cartas.stream().mapToInt(c -> c.puntos(pregunta)).sum();
        }
    }

    static final class Sala {
        int id, fase = SALA, turno = -1, inicia, oferta, lider = -1, numero, seguidas, partida, pregunta;
        String name, tema = "mobs", ganador = "";
        boolean clasico;
        /** Duelo: las preguntas de la partida (nadie las sabe hasta que salen) y en cuál va. */
        final List<Integer> preguntas = new ArrayList<>();
        int ronda;
        UUID host;
        final List<Jugador> js = new ArrayList<>();
        List<Temas.Carta> mazo = new ArrayList<>();
        final List<Temas.Carta> sobras = new ArrayList<>();
        Temas.Carta carta;
        /** Las preguntas que ya salieron en esta sala ("tema:número"): no se repiten hasta que salgan todas. */
        final java.util.Set<String> yaSalieron = new java.util.HashSet<>();
        long hasta, piensa;
        final List<String> log = new ArrayList<>();
        int logs;
        final Random r = new Random();

        boolean jugando() {
            return fase != SALA && fase != FIN;
        }

        void anota(String s) {
            log.add(s);
            logs++;
            if (log.size() > 12) {
                log.remove(0);
            }
        }
    }

    private static final Map<Integer, Sala> SALAS = new LinkedHashMap<>();
    private static final Map<UUID, Integer> SALA_DE = new HashMap<>();
    private static int nextId = 1, ticks;

    private Subastas() {
    }

    // ================================================================== pedidos

    public static void handle(DraftNet.Pide m, ServerPlayer p) {
        MinecraftServer s = p == null ? null : Plat.server(p);
        if (s == null) {
            return;
        }
        Sala t = salaDe(p.getUUID());
        boolean manda = t != null && p.getUUID().equals(t.host) && (t.fase == SALA || t.fase == FIN);
        switch (m.what) {
            case DraftNet.Pide.LIST -> lista(p);
            case DraftNet.Pide.CREATE -> {
                if (t != null) {
                    leave(s, p.getUUID());
                }
                t = new Sala();
                t.id = nextId++;
                t.host = p.getUUID();
                t.name = p.getScoreboardName();
                t.tema = Temas.tema(m.s).id();
                SALAS.put(t.id, t);
                entrar(t, p);
                for (int i = 0; i < Math.min(MAX - 1, m.n); i++) {
                    bot(t);
                }
                mandar(s, t);
            }
            case DraftNet.Pide.JOIN -> {
                Sala o = SALAS.get((int) m.n);
                if (o == null || o.jugando() || o.js.size() >= MAX) {
                    Net.toPlayer(p, new CelularNet.Notify(CelularNet.Notify.DRAFT, "", "celular.doodle.cant_join"));
                    lista(p);
                    return;
                }
                if (t != null && t != o) {
                    leave(s, p.getUUID());
                }
                entrar(o, p);
                mandar(s, o);
            }
            case DraftNet.Pide.LEAVE -> {
                leave(s, p.getUUID());
                Net.toPlayer(p, new DraftNet.Datos("{}"));
            }
            case DraftNet.Pide.ADD_BOT -> {
                if (manda && t.js.size() < MAX) {
                    bot(t);
                    mandar(s, t);
                }
            }
            case DraftNet.Pide.KICK_BOT -> {
                if (manda) {
                    for (int i = t.js.size() - 1; i >= 0; i--) {
                        if (t.js.get(i).bot) {
                            t.js.remove(i);
                            break;
                        }
                    }
                    mandar(s, t);
                }
            }
            case DraftNet.Pide.THEME -> {
                if (manda) {
                    t.tema = Temas.tema(m.s).id();
                    mandar(s, t);
                }
            }
            case DraftNet.Pide.START -> {
                if (manda && t.js.size() >= 2) {
                    empezar(t);
                    mandar(s, t);
                }
            }
            case DraftNet.Pide.BID, DraftNet.Pide.PASS -> {
                if (t != null && t.fase == OFERTAS && t.turno >= 0 && t.js.get(t.turno).id.equals(p.getUUID())) {
                    if (m.what == DraftNet.Pide.BID ? ofrecer(t, (int) Math.max(0, Math.min(99, m.n))) : pasar(t)) {
                        mandar(s, t);
                    }
                }
            }
            case DraftNet.Pide.MODE -> {
                if (manda) {
                    t.clasico = m.n == 1;
                    mandar(s, t);
                }
            }
            case DraftNet.Pide.CARD -> {
                if (t != null && t.fase == PONER) {
                    for (Jugador j : t.js) {
                        if (j.id.equals(p.getUUID()) && poner(t, j, (int) Math.max(-1, Math.min(LUGARES, m.n)))) {
                            mandar(s, t);
                        }
                    }
                }
            }
            case DraftNet.Pide.STATE -> Net.toPlayer(p, new DraftNet.Datos(t == null ? "{}" : vista(t, p.getUUID()).toString()));
            default -> {
            }
        }
    }

    private static Sala salaDe(UUID id) {
        Integer k = SALA_DE.get(id);
        return k == null ? null : SALAS.get(k);
    }

    private static void entrar(Sala t, ServerPlayer p) {
        if (t.js.stream().noneMatch(j -> j.id.equals(p.getUUID()))) {
            Jugador j = new Jugador();
            j.id = p.getUUID();
            j.name = p.getScoreboardName();
            t.js.add(j);
        }
        SALA_DE.put(p.getUUID(), t.id);
    }

    private static void bot(Sala t) {
        List<String> libres = new ArrayList<>(List.of(BOTS));
        t.js.forEach(o -> libres.remove(o.name));
        Jugador j = new Jugador();
        j.bot = true;
        j.id = UUID.randomUUID();
        j.name = libres.isEmpty() ? "Bot" : libres.get(t.r.nextInt(libres.size()));
        t.js.add(j);
    }

    public static void leave(MinecraftServer s, UUID id) {
        Sala t = salaDe(id);
        SALA_DE.remove(id);
        if (t == null) {
            return;
        }
        int i = -1;
        for (int k = 0; k < t.js.size(); k++) {
            i = t.js.get(k).id.equals(id) ? k : i;
        }
        if (i < 0) {
            return;
        }
        Jugador j = t.js.get(i);
        if (t.js.stream().noneMatch(o -> !o.bot && o != j)) {
            SALAS.remove(t.id);
            return;
        }
        if (t.jugando()) {
            // a media partida, un bot toma su lugar (con su dinero y su equipo): así nadie se queda sin juego
            List<String> libres = new ArrayList<>(List.of(BOTS));
            t.js.forEach(o -> libres.remove(o.name));
            t.anota("left|" + j.name);
            j.bot = true;
            j.id = UUID.randomUUID();
            j.name = libres.isEmpty() ? "Bot" : libres.get(t.r.nextInt(libres.size()));
            j.victorias = 0;
            if (t.carta != null) {
                j.tope = tope(t, j);
            }
            t.piensa = j.piensa = System.currentTimeMillis() + BOT;
        } else {
            t.js.remove(i);
        }
        if (id.equals(t.host)) {
            for (Jugador o : t.js) {
                if (!o.bot) {
                    t.host = o.id;
                    t.name = o.name;
                    break;
                }
            }
        }
        mandar(s, t);
    }

    // ================================================================== el juego

    static void empezar(Sala t) {
        for (Jugador j : t.js) {
            j.dinero = DINERO;
            j.cartas.clear();
            j.pago.clear();
            j.puntos = 0;
            j.puesta = -1;
            java.util.Arrays.fill(j.usada, -1);
        }
        Temas.Tema tema = Temas.tema(t.tema);
        t.mazo = new ArrayList<>(tema.cartas());
        Collections.shuffle(t.mazo, t.r);
        t.sobras.clear();
        t.numero = t.seguidas = 0;
        t.partida++;
        t.ganador = "";
        t.log.clear();
        t.inicia = t.r.nextInt(t.js.size());
        t.carta = null;
        t.oferta = 0;
        t.lider = t.turno = -1;
        t.preguntas.clear();
        t.ronda = 0;
        if (t.clasico) {
            // la pregunta de esta partida; se lee un momento antes de la primera carta
            t.pregunta = otra(t, tema);
            t.fase = PREGUNTA;
            t.hasta = System.currentTimeMillis() + LEER;
        } else {
            // cinco al azar: nadie las sabe hasta que salen a la mesa
            for (int i = 0; i < LUGARES; i++) {
                t.preguntas.add(otra(t, tema));
            }
            t.pregunta = t.preguntas.get(0);
            sacar(t);
        }
    }

    /** Una pregunta al azar que no haya salido en esta sala (cuando ya salieron todas, vuelven a contar). */
    private static int otra(Sala t, Temas.Tema tema) {
        List<Integer> qs = new ArrayList<>();
        for (int vuelta = 0; vuelta < 2 && qs.isEmpty(); vuelta++) {
            for (int i = 0; i < tema.preguntas().size(); i++) {
                // en la misma partida no se repite ninguna, salvo que la temática tenga muy pocas
                if (!t.yaSalieron.contains(t.tema + ":" + i) && (tema.preguntas().size() < LUGARES || !t.preguntas.contains(i))) {
                    qs.add(i);
                }
            }
            if (qs.isEmpty()) {
                t.yaSalieron.removeIf(q -> q.startsWith(t.tema + ":"));
            }
        }
        int q = qs.isEmpty() ? 0 : qs.get(t.r.nextInt(qs.size()));
        t.yaSalieron.add(t.tema + ":" + q);
        return q;
    }

    // ------------------------------------------------------------------ el duelo

    /** Sale la pregunta de esta ronda: cada quien escoge una de las cartas que le quedan. */
    private static void ronda(Sala t) {
        long now = System.currentTimeMillis();
        if (t.ronda >= t.preguntas.size() || t.js.stream().anyMatch(j -> libres(j).isEmpty())) {
            terminar(t);
            return;
        }
        t.pregunta = t.preguntas.get(t.ronda);
        t.fase = PONER;
        t.turno = t.lider = -1;
        t.carta = null;
        t.oferta = 0;
        t.hasta = now + PONER_CARTA;
        for (Jugador j : t.js) {
            j.puesta = -1;
            j.piensa = now + 2200 + t.r.nextInt(3200);
        }
    }

    private static List<Integer> libres(Jugador j) {
        List<Integer> l = new ArrayList<>();
        for (int i = 0; i < Math.min(LUGARES, j.cartas.size()); i++) {
            if (j.usada[i] < 0) {
                l.add(i);
            }
        }
        return l;
    }

    /** Pone (o cambia, mientras falte alguien) su carta. */
    static boolean poner(Sala t, Jugador j, int i) {
        if (i < 0 || !libres(j).contains(i) || t.js.stream().allMatch(o -> o.puesta >= 0)) {
            return false;
        }
        j.puesta = i;
        if (t.js.stream().allMatch(o -> o.puesta >= 0)) {
            t.hasta = System.currentTimeMillis() + LISTOS;
        }
        return true;
    }

    /** La que pondría un bot (o quien no escogió a tiempo): la que mejor responde, sin gastar una muy buena si otra casi igual le alcanza. */
    private static int escoge(Sala t, Jugador j) {
        Temas.Tema tema = Temas.tema(t.tema);
        int mejor = -1;
        double nota = -1e9;
        for (int i : libres(j)) {
            Temas.Carta c = j.cartas.get(i);
            double otras = 0;
            for (int q = 0; q < tema.preguntas().size(); q++) {
                otras += c.puntos(q);
            }
            double v = c.puntos(t.pregunta) - 0.35 * otras / Math.max(1, tema.preguntas().size()) + t.r.nextGaussian() * 900;
            if (v > nota) {
                nota = v;
                mejor = i;
            }
        }
        return mejor;
    }

    /** Se voltean las cartas: la mejor respuesta se lleva el punto (si de verdad empatan, un punto para cada quien). */
    private static void voltear(Sala t) {
        int mejor = t.js.stream().mapToInt(j -> j.cartas.get(j.puesta).puntos(t.pregunta)).max().orElse(0);
        for (Jugador j : t.js) {
            j.usada[j.puesta] = t.ronda;
            j.puntos += j.cartas.get(j.puesta).puntos(t.pregunta) == mejor ? 1 : 0;
        }
        t.fase = VER;
        t.hasta = System.currentTimeMillis() + 3600 + 650L * t.js.size();
    }

    private static boolean puede(Sala t, int i) {
        Jugador j = t.js.get(i);
        return !j.paso && i != t.lider && j.maximo() > t.oferta;
    }

    /** Sale otra carta (o se acaba el juego si todos llenaron su equipo). */
    static void sacar(Sala t) {
        long now = System.currentTimeMillis();
        if (t.js.stream().allMatch(Jugador::lleno)) {
            lista(t);
            return;
        }
        if (t.mazo.isEmpty()) {
            t.mazo.addAll(t.sobras);
            t.sobras.clear();
            Collections.shuffle(t.mazo, t.r);
        }
        if (t.mazo.isEmpty()) {
            lista(t);                              // temática con muy pocas cartas
            return;
        }
        t.carta = t.mazo.remove(t.mazo.size() - 1);
        t.numero++;
        t.oferta = 0;
        t.lider = -1;
        t.fase = OFERTAS;
        for (Jugador j : t.js) {
            j.paso = j.lleno();
            j.tope = j.bot ? tope(t, j) : 0;
        }
        t.anota("card|" + t.numero);
        // nadie quiso las tres anteriores: esta es para quien tenga menos equipo, por $1
        if (t.seguidas >= 3) {
            int i = 0;
            for (int k = 1; k < t.js.size(); k++) {
                i = t.js.get(k).cartas.size() < t.js.get(i).cartas.size() ? k : i;
            }
            t.oferta = 1;
            t.lider = i;
            vender(t);
            return;
        }
        t.turno = t.inicia - 1;
        avanzar(t);
        t.inicia = (t.inicia + 1) % t.js.size();
    }

    /** Se acabó la subasta: a jugar las cartas o, en Clásico, a contar. */
    private static void lista(Sala t) {
        if (t.clasico) {
            terminar(t);
        } else {
            t.ronda = 0;
            ronda(t);
        }
    }

    /** Pasa el turno al que sigue; si ya nadie puede dar más, se cierra la venta. */
    private static void avanzar(Sala t) {
        for (int k = 1; k <= t.js.size(); k++) {
            int i = Math.floorMod(t.turno + k, t.js.size());
            if (puede(t, i)) {
                t.turno = i;
                long now = System.currentTimeMillis();
                t.hasta = now + TURNO;
                t.piensa = now + BOT + t.r.nextInt(700);
                return;
            }
        }
        if (t.lider >= 0) {
            vender(t);
        } else {
            t.anota("none|");
            t.sobras.add(t.carta);
            t.seguidas++;
            t.fase = GOLPE;
            t.turno = -1;
            t.hasta = System.currentTimeMillis() + SIN_VENDER;
        }
    }

    private static void vender(Sala t) {
        Jugador j = t.js.get(t.lider);
        j.dinero -= t.oferta;
        j.cartas.add(t.carta);
        j.pago.add(t.oferta);
        t.seguidas = 0;
        t.anota("sold|" + j.name + "|" + t.oferta);
        t.fase = GOLPE;
        t.turno = -1;
        t.hasta = System.currentTimeMillis() + VENDIDA;
    }

    static boolean ofrecer(Sala t, int n) {
        Jugador j = t.js.get(t.turno);
        if (n <= t.oferta || n > j.maximo()) {
            return false;
        }
        t.oferta = n;
        t.lider = t.turno;
        t.anota("bid|" + j.name + "|" + n);
        avanzar(t);
        return true;
    }

    static boolean pasar(Sala t) {
        Jugador j = t.js.get(t.turno);
        j.paso = true;
        t.anota("pass|" + j.name);
        avanzar(t);
        return true;
    }

    /** Lo que un bot cree que vale la carta: qué tan buena respuesta es (a veces se equivoca), lo que le queda por lugar y su humor. */
    private static int tope(Sala t, Jugador j) {
        int faltan = LUGARES - j.cartas.size();
        if (faltan <= 0) {
            return 0;
        }
        double justo = j.dinero / (double) faltan, gusto = 0.7 + t.r.nextDouble() * 0.65;
        double nota;
        if (t.clasico) {
            // comparada con las demás para esa pregunta: si casi ninguna sabe nadar, un 7000 es buenísimo
            nota = t.carta.puntos(t.pregunta) * 6 / Math.max(1, Temas.tema(t.tema).promedio(t.pregunta));
        } else {
            // nadie sabe qué va a salir: vale más la que es de las mejores en varias cosas
            Temas.Tema tema = Temas.tema(t.tema);
            double suma = 0;
            for (int q = 0; q < tema.preguntas().size(); q++) {
                suma += Math.pow(t.carta.puntos(q) / (double) Temas.MAXIMO, 2.2);
            }
            nota = 2.5 + 10 * suma / Math.max(1, tema.preguntas().size());
        }
        nota = Math.max(1, Math.min(10, nota + t.r.nextGaussian() * 1.1));
        double v = justo * Math.pow(nota / 6.2, 1.7) * gusto;
        return Math.max(nota >= 4 || faltan >= 4 && t.r.nextInt(3) == 0 ? 1 : 0, Math.min(j.maximo(), (int) Math.round(v)));
    }

    private static void moverBot(Sala t) {
        Jugador j = t.js.get(t.turno);
        int sube = t.oferta + (j.tope - t.oferta >= 4 && t.r.nextInt(3) == 0 ? 2 : 1);
        if (sube <= j.tope && sube <= j.maximo()) {
            ofrecer(t, sube);
        } else {
            pasar(t);
        }
    }

    private static void terminar(Sala t) {
        t.fase = FIN;
        t.turno = -1;
        t.carta = null;
        Jugador g = null;
        for (Jugador j : t.js) {
            // Duelo: más rondas y, si empatan, el que sumó más en ellas. Clásico: más puntos y, si empatan, al que le quedó más dinero
            int d = g == null ? 1 : t.clasico ? Integer.compare(j.total(t.pregunta), g.total(t.pregunta)) : j.puntos != g.puntos ? j.puntos - g.puntos : j.jugado(t) - g.jugado(t);
            if (d > 0 || d == 0 && j.dinero > g.dinero) {
                g = j;
            }
        }
        if (g != null) {
            g.victorias++;
            t.ganador = g.name;
        }
    }

    public static void everyTick(MinecraftServer s) {
        if (++ticks % 4 != 0 || SALAS.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        for (Sala t : new ArrayList<>(SALAS.values())) {
            if (paso(t, now)) {
                mandar(s, t);
                if (t.fase == FIN) {
                    for (Jugador j : t.js) {
                        if (!j.bot && j.name.equals(t.ganador)) {
                            com.celular.xcraft.Xcraft.news(s, "minecraft:gold_ingot", false, t.clasico ? "celular.xcraft.n.draft" : "celular.xcraft.n.duel", j.name,
                                    String.valueOf(t.clasico ? j.total(t.pregunta) : j.puntos));
                        }
                    }
                }
            }
        }
    }

    static boolean paso(Sala t, long now) {
        if (t.fase == OFERTAS && t.turno >= 0) {
            if (t.js.get(t.turno).bot ? now >= t.piensa : now >= t.hasta) {
                if (t.js.get(t.turno).bot) {
                    moverBot(t);
                } else {
                    pasar(t);
                }
                return true;
            }
        } else if ((t.fase == GOLPE || t.fase == PREGUNTA) && now >= t.hasta) {
            sacar(t);
            return true;
        } else if (t.fase == PONER) {
            boolean cambio = false;
            for (Jugador j : t.js) {
                if (j.puesta < 0 && (j.bot && now >= j.piensa || now >= t.hasta)) {
                    cambio |= poner(t, j, escoge(t, j));
                }
            }
            if (!cambio && now >= t.hasta && t.js.stream().allMatch(j -> j.puesta >= 0)) {
                voltear(t);
                return true;
            }
            return cambio;
        } else if (t.fase == VER && now >= t.hasta) {
            t.ronda++;
            ronda(t);
            return true;
        }
        return false;
    }

    // ================================================================== lo que ve cada quien

    private static JsonObject carta(Temas.Carta c, int pregunta) {
        JsonObject o = new JsonObject();
        o.addProperty("k", c.id());
        o.addProperty("n", c.nombre());
        if (!c.objeto().isEmpty()) {
            o.addProperty("i", c.objeto());
        }
        if (pregunta >= 0) {
            o.addProperty("p", c.puntos(pregunta));
        }
        return o;
    }

    static JsonObject vista(Sala t, UUID yo) {
        JsonObject o = new JsonObject();
        o.addProperty("id", t.id);
        o.addProperty("name", t.name);
        o.addProperty("host", t.host.equals(yo));
        o.addProperty("phase", t.fase);
        o.addProperty("theme", t.tema);
        o.addProperty("themeName", Temas.tema(t.tema).nombre());
        o.addProperty("classic", t.clasico);
        o.addProperty("rounds", LUGARES);
        o.addProperty("duel", t.ronda);
        // en el Duelo, la pregunta no se dice hasta que sale a la mesa
        if (t.fase != SALA && (t.clasico || t.fase == PONER || t.fase == VER)) {
            List<String> qs = Temas.tema(t.tema).preguntas();
            o.addProperty("question", qs.get(Math.floorMod(t.pregunta, qs.size())));
        }
        o.addProperty("slots", LUGARES);
        o.addProperty("money", DINERO);
        o.addProperty("left", Math.max(0, t.hasta - System.currentTimeMillis()));
        o.addProperty("total", t.fase == PONER ? PONER_CARTA : TURNO);
        if (!t.clasico && t.fase == FIN) {
            List<String> qs = Temas.tema(t.tema).preguntas();
            JsonArray l = new JsonArray();
            t.preguntas.forEach(q -> l.add(qs.get(Math.floorMod(q, qs.size()))));
            o.add("questions", l);
        }
        o.addProperty("bid", t.oferta);
        o.addProperty("number", t.numero);
        o.addProperty("round", t.partida);
        o.addProperty("winner", t.ganador);
        if (t.carta != null) {
            o.add("card", carta(t.carta, -1));
        }
        JsonArray ps = new JsonArray();
        for (int i = 0; i < t.js.size(); i++) {
            Jugador j = t.js.get(i);
            JsonObject q = new JsonObject();
            q.addProperty("name", j.name);
            q.addProperty("id", j.bot ? "" : j.id.toString());
            q.addProperty("bot", j.bot);
            q.addProperty("me", j.id.equals(yo));
            q.addProperty("money", j.dinero);
            q.addProperty("max", j.maximo());
            q.addProperty("turn", t.fase == OFERTAS && i == t.turno);
            q.addProperty("lead", i == t.lider);
            q.addProperty("passed", j.paso);
            q.addProperty("wins", j.victorias);
            q.addProperty("points", j.puntos);
            q.addProperty("ready", j.puesta >= 0);
            if (t.fase == VER || t.fase == PONER && j.id.equals(yo)) {
                q.addProperty("play", j.puesta);           // la de los demás no se dice hasta que se voltean todas
            }
            JsonArray cs = new JsonArray();
            for (int k = 0; k < j.cartas.size(); k++) {
                // lo que vale solo se dice cuando ya se jugó (o, en Clásico, al final)
                int u = k < LUGARES ? j.usada[k] : -1;
                JsonObject c = carta(j.cartas.get(k), t.clasico ? t.fase == FIN ? t.pregunta : -1 : u >= 0 ? t.preguntas.get(u) : -1);
                if (u >= 0) {
                    c.addProperty("used", u);
                }
                c.addProperty("paid", j.pago.get(k));
                cs.add(c);
            }
            q.add("cards", cs);
            ps.add(q);
        }
        o.add("players", ps);
        JsonArray l = new JsonArray();
        t.log.forEach(l::add);
        o.add("log", l);
        o.addProperty("logN", t.logs);
        return o;
    }

    static void mandar(MinecraftServer s, Sala t) {
        if (s == null) {
            return;
        }
        for (Jugador j : t.js) {
            ServerPlayer p = j.bot ? null : s.getPlayerList().getPlayer(j.id);
            if (p != null) {
                Net.toPlayer(p, new DraftNet.Datos(vista(t, j.id).toString()));
            }
        }
    }

    private static void lista(ServerPlayer p) {
        JsonObject o = new JsonObject();
        JsonArray l = new JsonArray(), k = new JsonArray();
        for (Sala t : SALAS.values()) {
            JsonObject m = new JsonObject();
            m.addProperty("id", t.id);
            m.addProperty("name", t.name);
            m.addProperty("players", t.js.size());
            m.addProperty("playing", t.jugando());
            m.addProperty("classic", t.clasico);
            l.add(m);
        }
        for (Temas.Tema t : Temas.todos().values()) {
            JsonObject m = new JsonObject();
            m.addProperty("id", t.id());
            m.addProperty("name", t.nombre());
            JsonArray c = new JsonArray();              // tres de muestra, para la portada
            t.cartas().stream().limit(3).forEach(q -> c.add(carta(q, -1)));
            m.add("cards", c);
            k.add(m);
        }
        o.add("rooms", l);
        o.add("themes", k);
        o.addProperty("list", true);
        Net.toPlayer(p, new DraftNet.Datos(o.toString()));
    }

    public static void stopping() {
        SALAS.clear();
        SALA_DE.clear();
        Temas.olvidar();
    }

    // ================================================================== prueba (la corre "/celular prueba")

    public static int selfTest(java.util.function.Consumer<String> log) {
        int bad = 0;
        boolean ok = Temas.todos().size() >= 8;
        for (Temas.Tema t : Temas.todos().values()) {
            ok &= t.cartas().stream().allMatch(c -> c.puntos().length == t.preguntas().size() && java.util.Arrays.stream(c.puntos()).allMatch(q -> q >= 0 && q <= Temas.MAXIMO));
            ok &= t.cartas().size() >= 30 && t.cartas().stream().map(Temas.Carta::id).distinct().count() == t.cartas().size();
        }
        bad += check(log, "draft_temas", ok);
        // partidas enteras de 2 a 6 bots: todos llenan su equipo, nadie queda debiendo y el dinero cuadra
        ok = true;
        for (int n = 2; n <= MAX; n++) {
            Sala t = new Sala();
            t.host = UUID.randomUUID();
            t.tema = n % 2 == 0 ? "heroes" : "mobs";
            t.clasico = n >= 5;
            for (int i = 0; i < n; i++) {
                bot(t);
            }
            empezar(t);
            int k = 0;
            while (t.fase != FIN && k++ < 3000) {
                paso(t, Long.MAX_VALUE);
            }
            ok &= t.fase == FIN && !t.ganador.isEmpty();
            for (Jugador j : t.js) {
                ok &= j.lleno() && j.dinero >= 0 && j.dinero + j.pago.stream().mapToInt(q -> q).sum() == DINERO;
                ok &= t.clasico || java.util.Arrays.stream(j.usada).allMatch(q -> q >= 0);          // jugó las cinco
            }
            // un punto por ronda (o más, si alguna empató) y las cinco preguntas distintas
            ok &= t.clasico || t.js.stream().mapToInt(q -> q.puntos).sum() >= LUGARES && t.preguntas.stream().distinct().count() == LUGARES;
        }
        bad += check(log, "draft_partida", ok);
        // la pregunta manda: nadando, el ajolote vale más que el dragón y que el Enderman; peleando, al revés. Y no se repite en la sala
        Temas.Tema m = Temas.tema("mobs");
        java.util.function.ToIntBiFunction<String, Integer> pts = (c, q) -> m.cartas().stream().filter(k -> k.id().equals(c)).findFirst().orElseThrow().puntos(q);
        ok = pts.applyAsInt("axolotl", 5) > pts.applyAsInt("enderman", 5) && pts.applyAsInt("axolotl", 5) > pts.applyAsInt("ender_dragon", 5)
                && pts.applyAsInt("axolotl", 0) < pts.applyAsInt("ender_dragon", 0);
        Temas.Tema a = Temas.tema("anime");
        java.util.function.ToIntBiFunction<String, Integer> pa = (c, q) -> a.cartas().stream().filter(k -> k.id().equals(c)).findFirst().orElseThrow().puntos(q);
        ok &= pa.applyAsInt("l", 1) > pa.applyAsInt("kakashi", 1) && pa.applyAsInt("light_yagami", 1) > pa.applyAsInt("gojo", 1) && pa.applyAsInt("goku", 0) > pa.applyAsInt("l", 0);
        Sala t = new Sala();
        t.host = UUID.randomUUID();
        t.clasico = true;
        bot(t);
        bot(t);
        java.util.Set<Integer> vistas = new java.util.HashSet<>();
        for (int i = 0; i < Temas.PREGUNTAS; i++) {
            empezar(t);
            vistas.add(t.pregunta);
        }
        empezar(t);
        ok &= vistas.size() == Temas.PREGUNTAS && t.fase == PREGUNTA;
        // Duelo: la pregunta no viaja a los jugadores durante la subasta, ni la carta de otro antes de voltearla
        t.clasico = false;
        empezar(t);
        ok &= t.fase == OFERTAS && !vista(t, UUID.randomUUID()).has("question") && !vista(t, UUID.randomUUID()).has("questions");
        for (int k = 0; t.fase != PONER && k < 3000; k++) {
            paso(t, Long.MAX_VALUE);
        }
        ok &= t.fase == PONER && vista(t, UUID.randomUUID()).has("question") && !vista(t, UUID.randomUUID()).toString().contains("\"play\"");
        bad += check(log, "draft_preguntas", ok);
        return bad;
    }

    private static int check(java.util.function.Consumer<String> log, String name, boolean ok) {
        log.accept(name + (ok ? " OK" : " FALLO"));
        return ok ? 0 : 1;
    }
}
