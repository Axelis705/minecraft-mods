package com.celular.dibujo;

import com.celular.net.CelularNet;
import com.celular.net.DoodleNet;
import com.celular.plat.Net;
import com.celular.plat.Plat;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Las salas de Doodle! en el servidor. Uno dibuja y los demás adivinan; quien juega solo adivina lo que pinta un robot. El servidor lleva
 * los turnos, el reloj, los puntos y la historia del dibujo (para quien entra a la mitad). No se guarda nada en el mundo.
 */
public final class Salas {
    public static final int MAX = 8, RONDAS = 2, RONDAS_SOLO = 5;
    static final long ELEGIR = 12_000, DIBUJAR = 80_000, DIBUJAR_SOLO = 45_000, VER = 6_000;
    static final int SALA = 0, ELIGE = 1, DIBUJA = 2, MUESTRA = 3, FIN = 4;

    static final class Jugador {
        UUID id;
        String name;
        int puntos, gano, ultima, victorias;
        boolean adivino;
        long guessAt;
    }

    static final class Sala {
        int id;
        String name;
        UUID host;
        boolean solo;
        final List<Jugador> js = new ArrayList<>();
        int fase = SALA, ronda, turno, palabra = -1, semilla;
        int[] opciones = new int[0];
        long hasta, total;
        final Set<Integer> usadas = new HashSet<>();
        final List<Trazo> dibujo = new ArrayList<>();
        int peso;
        final List<String> chat = new ArrayList<>();
        final Random r = new Random();
    }

    private static final Map<Integer, Sala> SALAS = new LinkedHashMap<>();
    private static final Map<UUID, Integer> SALA_DE = new HashMap<>();
    private static int nextId = 1, ticks;

    private Salas() {
    }

    // ================================================================== pedidos

    public static void handle(DoodleNet.Pide m, ServerPlayer p) {
        MinecraftServer s = p == null ? null : Plat.server(p);
        if (s == null) {
            return;
        }
        Sala t = salaDe(p.getUUID());
        switch (m.what) {
            case DoodleNet.Pide.LIST -> lista(p);
            case DoodleNet.Pide.CREATE -> {
                if (t != null) {
                    leave(s, p.getUUID());
                }
                t = new Sala();
                t.id = nextId++;
                t.host = p.getUUID();
                t.name = p.getScoreboardName();
                t.solo = m.n == 1;
                SALAS.put(t.id, t);
                entrar(t, p);
                if (t.solo) {
                    empezar(s, t);
                }
                mandar(s, t);
            }
            case DoodleNet.Pide.JOIN -> {
                Sala o = SALAS.get((int) m.n);
                if (o == null || o.solo || o.js.size() >= MAX) {
                    Net.toPlayer(p, new CelularNet.Notify(CelularNet.Notify.DOODLE, "", "celular.doodle.cant_join"));
                    lista(p);
                    return;
                }
                if (t != null && t != o) {
                    leave(s, p.getUUID());
                }
                entrar(o, p);
                o.chat.add("join|" + p.getScoreboardName());
                mandar(s, o);
                if (!o.dibujo.isEmpty()) {
                    historia(p, o);
                }
            }
            case DoodleNet.Pide.LEAVE -> {
                leave(s, p.getUUID());
                Net.toPlayer(p, new DoodleNet.Datos("{}"));
            }
            case DoodleNet.Pide.START -> {
                if (t != null && p.getUUID().equals(t.host) && (t.fase == SALA || t.fase == FIN) && (t.solo || t.js.size() >= 2)) {
                    empezar(s, t);
                    mandar(s, t);
                }
            }
            case DoodleNet.Pide.CHOOSE -> {
                if (t != null && t.fase == ELIGE && dibuja(t, p.getUUID()) && m.n >= 0 && m.n < t.opciones.length) {
                    aDibujar(s, t, t.opciones[(int) m.n]);
                    mandar(s, t);
                }
            }
            case DoodleNet.Pide.GUESS -> {
                if (t != null) {
                    adivinar(s, t, p.getUUID(), (int) m.n, m.s);
                }
            }
            case DoodleNet.Pide.SKIP -> {
                // jugando solo: me rindo
                if (t != null && t.solo && t.fase == DIBUJA) {
                    mostrar(s, t);
                    mandar(s, t);
                }
            }
            case DoodleNet.Pide.STATE -> {
                if (t != null) {
                    Net.toPlayer(p, new DoodleNet.Datos(vista(t, p.getUUID()).toString()));
                    historia(p, t);
                } else {
                    Net.toPlayer(p, new DoodleNet.Datos("{}"));
                }
            }
            default -> {
            }
        }
    }

    /** Llegaron trazos de quien dibuja: se guardan y se les mandan a los demás. */
    public static void trazos(DoodleNet.Trazos m, ServerPlayer p) {
        Sala t = p == null ? null : salaDe(p.getUUID());
        if (t == null || t.fase != DIBUJA || !dibuja(t, p.getUUID())) {
            return;
        }
        List<Trazo> buenos = new ArrayList<>();
        for (Trazo z : Trazo.leer(m.data)) {
            if (t.peso > 400_000 && z.tipo != Trazo.BORRAR && z.tipo != Trazo.DESHACER) {
                continue;                      // dibujo larguísimo: ya no crece
            }
            t.peso = z.tipo == Trazo.BORRAR ? 0 : t.peso + 3 + z.p.length * 2;
            Trazo.aplicar(t.dibujo, z);
            buenos.add(z);
        }
        if (buenos.isEmpty()) {
            return;
        }
        DoodleNet.Trazos out = new DoodleNet.Trazos(false, Trazo.escribir(buenos));
        MinecraftServer s = Plat.server(p);
        for (Jugador j : t.js) {
            if (!j.id.equals(p.getUUID())) {
                ServerPlayer o = s.getPlayerList().getPlayer(j.id);
                if (o != null) {
                    Net.toPlayer(o, out);
                }
            }
        }
    }

    /** Le manda a uno el dibujo completo, en pedazos. */
    private static void historia(ServerPlayer p, Sala t) {
        List<Trazo> l = new ArrayList<>();
        int n = 0;
        boolean primero = true;
        for (Trazo z : t.dibujo) {
            int q = 3 + z.p.length * 2;
            if (n + q > DoodleNet.Trazos.MAX - 100) {
                Net.toPlayer(p, new DoodleNet.Trazos(primero, Trazo.escribir(l)));
                primero = false;
                l.clear();
                n = 0;
            }
            l.add(z);
            n += q;
        }
        Net.toPlayer(p, new DoodleNet.Trazos(primero, Trazo.escribir(l)));
    }

    private static Sala salaDe(UUID id) {
        Integer k = SALA_DE.get(id);
        return k == null ? null : SALAS.get(k);
    }

    private static Jugador jugador(Sala t, UUID id) {
        for (Jugador j : t.js) {
            if (j.id.equals(id)) {
                return j;
            }
        }
        return null;
    }

    private static boolean dibuja(Sala t, UUID id) {
        return !t.solo && t.turno >= 0 && (t.fase == ELIGE || t.fase == DIBUJA || t.fase == MUESTRA) && t.turno < t.js.size() && t.js.get(t.turno).id.equals(id);
    }

    private static void entrar(Sala t, ServerPlayer p) {
        if (jugador(t, p.getUUID()) == null) {
            Jugador j = new Jugador();
            j.id = p.getUUID();
            j.name = p.getScoreboardName();
            t.js.add(j);
        }
        SALA_DE.put(p.getUUID(), t.id);
    }

    public static void leave(MinecraftServer s, UUID id) {
        Sala t = salaDe(id);
        SALA_DE.remove(id);
        if (t == null) {
            return;
        }
        Jugador j = jugador(t, id);
        int idx = t.js.indexOf(j);
        if (idx < 0) {
            return;
        }
        boolean dibujaba = dibuja(t, id);
        t.js.remove(idx);
        if (t.js.isEmpty()) {
            SALAS.remove(t.id);
            return;
        }
        if (id.equals(t.host)) {
            t.host = t.js.get(0).id;
            t.name = t.js.get(0).name;
        }
        t.chat.add("left|" + j.name);
        if (t.fase != SALA && t.fase != FIN) {
            if (t.js.size() < 2) {
                t.fase = SALA;                 // se quedó uno solo: de vuelta a la sala de espera
            } else if (dibujaba) {
                t.turno = idx - 1;             // le toca al que seguía
                if (t.fase == DIBUJA) {
                    mostrar(s, t);
                } else {
                    siguiente(s, t);
                }
            } else {
                if (idx < t.turno) {
                    t.turno--;
                }
                revisarTodos(s, t);
            }
        }
        mandar(s, t);
    }

    // ================================================================== el juego

    static void empezar(MinecraftServer s, Sala t) {
        for (Jugador j : t.js) {
            j.puntos = j.ultima = 0;
            j.adivino = false;
        }
        t.ronda = 1;
        t.turno = -1;
        t.chat.clear();
        siguiente(s, t);
    }

    /** Pasa al siguiente turno (o ronda, o termina). */
    static void siguiente(MinecraftServer s, Sala t) {
        limpiar(s, t);
        for (Jugador j : t.js) {
            j.adivino = false;
            j.ultima = 0;
        }
        t.palabra = -1;
        long now = System.currentTimeMillis();
        if (t.solo) {
            if (++t.turno > 0) {
                t.ronda++;
            }
            if (t.ronda > RONDAS_SOLO) {
                terminar(s, t);
                return;
            }
            t.turno = 0;
            aDibujar(s, t, Palabras.alAzar(t.r, true, t.usadas));
            return;
        }
        if (++t.turno >= t.js.size()) {
            t.turno = 0;
            t.ronda++;
        }
        if (t.ronda > RONDAS) {
            terminar(s, t);
            return;
        }
        t.opciones = new int[3];
        for (int i = 0; i < 3; i++) {
            t.opciones[i] = Palabras.alAzar(t.r, false, t.usadas);
            t.usadas.add(t.opciones[i]);
        }
        t.fase = ELIGE;
        t.total = ELEGIR;
        t.hasta = now + ELEGIR;
    }

    private static void limpiar(MinecraftServer s, Sala t) {
        t.dibujo.clear();
        t.peso = 0;
        if (s != null) {
            DoodleNet.Trazos b = new DoodleNet.Trazos(true, new byte[0]);
            for (Jugador j : t.js) {
                ServerPlayer p = s.getPlayerList().getPlayer(j.id);
                if (p != null) {
                    Net.toPlayer(p, b);
                }
            }
        }
    }

    static void aDibujar(MinecraftServer s, Sala t, int palabra) {
        t.palabra = palabra;
        t.usadas.add(palabra);
        t.semilla = t.r.nextInt(1 << 20);
        t.fase = DIBUJA;
        t.total = t.solo ? DIBUJAR_SOLO : DIBUJAR;
        t.hasta = System.currentTimeMillis() + t.total;
        t.chat.add(t.solo ? "robot|" : "draws|" + t.js.get(t.turno).name);
    }

    static void adivinar(MinecraftServer s, Sala t, UUID id, int palabra, String texto) {
        Jugador j = jugador(t, id);
        long now = System.currentTimeMillis();
        if (j == null || now - j.guessAt < 250) {
            return;
        }
        j.guessAt = now;
        String limpio = texto.replace('|', ' ').replace('§', ' ').trim();
        if (limpio.isEmpty()) {
            return;
        }
        boolean jugando = t.fase == DIBUJA;
        if (jugando && (dibuja(t, id) || j.adivino)) {
            return;                               // quien ya sabe la palabra no puede decirla
        }
        if (jugando && palabra == t.palabra) {
            float k = Math.max(0, Math.min(1, (t.hasta - now) / (float) t.total));
            j.adivino = true;
            j.ultima = 50 + Math.round(k * 200) + (primero(t, j) ? 50 : 0);
            j.puntos += j.ultima;
            t.chat.add("ok|" + j.name + "|" + j.ultima);
            if (!t.solo) {
                Jugador d = t.js.get(t.turno);
                d.ultima += 60;
                d.puntos += 60;
            }
            revisarTodos(s, t);
        } else {
            t.chat.add("msg|" + j.name + "|" + limpio);
        }
        while (t.chat.size() > 40) {
            t.chat.remove(0);
        }
        mandar(s, t);
    }

    private static boolean primero(Sala t, Jugador j) {
        for (Jugador o : t.js) {
            if (o != j && o.adivino) {
                return false;
            }
        }
        return true;
    }

    private static void revisarTodos(MinecraftServer s, Sala t) {
        if (t.fase != DIBUJA) {
            return;
        }
        for (int i = 0; i < t.js.size(); i++) {
            if (!t.js.get(i).adivino && (t.solo || i != t.turno)) {
                return;
            }
        }
        mostrar(s, t);
    }

    static void mostrar(MinecraftServer s, Sala t) {
        t.fase = MUESTRA;
        t.total = VER;
        t.hasta = System.currentTimeMillis() + VER;
    }

    private static void terminar(MinecraftServer s, Sala t) {
        t.fase = FIN;
        t.hasta = 0;
        Jugador g = null;
        for (Jugador j : t.js) {
            if (g == null || j.puntos > g.puntos) {
                g = j;
            }
        }
        if (g != null && g.puntos > 0 && !t.solo) {
            g.victorias++;
            if (s != null) {
                com.celular.xcraft.Xcraft.news(s, "minecraft:painting", false, "celular.xcraft.n.doodle", g.name, String.valueOf(g.puntos));
            }
        }
    }

    /** Cada tick del servidor: los relojes. */
    public static void everyTick(MinecraftServer s) {
        if (++ticks % 5 != 0 || SALAS.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        for (Sala t : new ArrayList<>(SALAS.values())) {
            if (paso(s, t, now)) {
                mandar(s, t);
            }
        }
    }

    /** Si ya se acabó el tiempo de la fase, pasa a la que sigue. */
    static boolean paso(MinecraftServer s, Sala t, long now) {
        if (t.fase == SALA || t.fase == FIN || now < t.hasta) {
            return false;
        }
        switch (t.fase) {
            case ELIGE -> aDibujar(s, t, t.opciones[t.r.nextInt(t.opciones.length)]);
            case DIBUJA -> mostrar(s, t);
            default -> siguiente(s, t);
        }
        return true;
    }

    // ================================================================== lo que ve cada quien

    static JsonObject vista(Sala t, UUID yo) {
        JsonObject o = new JsonObject();
        boolean mio = dibuja(t, yo);
        Jugador me = jugador(t, yo);
        o.addProperty("id", t.id);
        o.addProperty("name", t.name);
        o.addProperty("host", t.host.equals(yo));
        o.addProperty("solo", t.solo);
        o.addProperty("phase", t.fase);
        o.addProperty("round", Math.min(t.ronda, t.solo ? RONDAS_SOLO : RONDAS));
        o.addProperty("rounds", t.solo ? RONDAS_SOLO : RONDAS);
        o.addProperty("left", Math.max(0, t.hasta - System.currentTimeMillis()));
        o.addProperty("total", t.total);
        o.addProperty("mine", mio);
        o.addProperty("seed", t.semilla);
        o.addProperty("guessed", me != null && me.adivino);
        if (t.palabra >= 0 && (t.fase == DIBUJA || t.fase == MUESTRA)) {
            // el celular necesita la palabra para poner las rayitas en su idioma; va revuelta para que no salte a la vista
            o.addProperty("w", t.palabra * 7 + t.semilla);
        }
        if (mio && t.fase == ELIGE) {
            JsonArray a = new JsonArray();
            for (int i : t.opciones) {
                a.add(i);
            }
            o.add("options", a);
        }
        JsonArray ps = new JsonArray();
        for (int i = 0; i < t.js.size(); i++) {
            Jugador j = t.js.get(i);
            JsonObject q = new JsonObject();
            q.addProperty("name", j.name);
            q.addProperty("id", j.id.toString());
            q.addProperty("score", j.puntos);
            q.addProperty("last", j.ultima);
            q.addProperty("ok", j.adivino);
            q.addProperty("draws", dibuja(t, j.id));
            q.addProperty("wins", j.victorias);
            q.addProperty("me", j.id.equals(yo));
            ps.add(q);
        }
        o.add("players", ps);
        JsonArray c = new JsonArray();
        for (int i = Math.max(0, t.chat.size() - 14); i < t.chat.size(); i++) {
            c.add(t.chat.get(i));
        }
        o.add("chat", c);
        o.addProperty("chatN", t.chat.size());
        return o;
    }

    static void mandar(MinecraftServer s, Sala t) {
        if (s == null) {
            return;
        }
        for (Jugador j : t.js) {
            ServerPlayer p = s.getPlayerList().getPlayer(j.id);
            if (p != null) {
                Net.toPlayer(p, new DoodleNet.Datos(vista(t, j.id).toString()));
            }
        }
    }

    private static void lista(ServerPlayer p) {
        JsonObject o = new JsonObject();
        JsonArray l = new JsonArray();
        for (Sala t : SALAS.values()) {
            if (!t.solo) {
                JsonObject m = new JsonObject();
                m.addProperty("id", t.id);
                m.addProperty("name", t.name);
                m.addProperty("players", t.js.size());
                m.addProperty("playing", t.fase != SALA && t.fase != FIN);
                l.add(m);
            }
        }
        o.add("rooms", l);
        o.addProperty("list", true);
        Net.toPlayer(p, new DoodleNet.Datos(o.toString()));
    }

    public static void stopping() {
        SALAS.clear();
        SALA_DE.clear();
    }

    // ================================================================== prueba (la corre "/celular prueba")

    public static int selfTest(java.util.function.Consumer<String> log) {
        int bad = 0;
        bad += check(log, "doodle_texto", Palabras.limpiar("  Espada de DIAMANTE ").equals("espadadediamante") && Palabras.limpiar("Zorro Ártico").equals("zorroartico")
                && Palabras.distancia("creeper", "creper") == 1);
        List<Trazo> l = List.of(new Trazo(Trazo.LINEA, 3, 2, true, new short[]{1, 2, 470, 290}), new Trazo(Trazo.LINEA, 3, 2, false, new short[]{5, 6}),
                new Trazo(Trazo.RELLENO, 15, 0, true, new short[]{9, 9}));
        List<Trazo> v = Trazo.leer(Trazo.escribir(l));
        List<Trazo> h = new ArrayList<>();
        v.forEach(z -> Trazo.aplicar(h, z));
        Trazo.aplicar(h, new Trazo(Trazo.DESHACER, 0, 0, false, new short[0]));
        int tras = h.size();
        Trazo.aplicar(h, new Trazo(Trazo.DESHACER, 0, 0, false, new short[0]));
        bad += check(log, "doodle_trazos", v.size() == 3 && v.get(0).p[2] == 470 && v.get(2).color == 15 && tras == 2 && h.isEmpty());
        // partida de 3: todos adivinan menos uno; 2 rondas × 3 turnos y hay ganador
        Sala t = new Sala();
        t.id = -1;
        for (int i = 0; i < 3; i++) {
            Jugador j = new Jugador();
            j.id = new UUID(7, i);
            j.name = "J" + i;
            t.js.add(j);
        }
        t.host = t.js.get(0).id;
        empezar(null, t);
        int turnos = 0;
        boolean ok = true;
        while (t.fase != FIN && turnos < 30) {
            ok &= t.fase == ELIGE;
            aDibujar(null, t, t.opciones[0]);
            JsonObject de = vista(t, t.js.get(t.turno).id);
            ok &= de.get("mine").getAsBoolean();
            for (Jugador j : t.js) {
                j.guessAt = 0;
                adivinar(null, t, j.id, t.palabra, "x");
            }
            ok &= t.fase == MUESTRA;                 // los dos adivinaron
            siguiente(null, t);
            turnos++;
        }
        int suma = 0;
        for (Jugador j : t.js) {
            suma += j.puntos;
            ok &= j.puntos > 0;
        }
        bad += check(log, "doodle_partida", ok && turnos == RONDAS * 3 && suma > 1000 && t.js.stream().mapToInt(j -> j.victorias).sum() == 1);
        return bad;
    }

    private static int check(java.util.function.Consumer<String> log, String name, boolean ok) {
        log.accept(name + (ok ? " OK" : " FALLO"));
        return ok ? 0 : 1;
    }
}
