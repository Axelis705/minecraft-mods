package com.celular.mascota;

import com.celular.Celular;
import com.celular.net.CelularNet;
import com.celular.net.MascotaNet;
import com.celular.plat.Net;
import com.celular.plat.Plat;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Petcraft en el servidor: la mascota de bolsillo que cuida un equipo. Cada equipo tiene un código (K7P-2QX) para que otros se unan,
 * una mascota (huevo, bebé, niño y adulto), monedas, misiones diarias que se cuentan solas con lo que hacen en el juego, la comida del
 * refri, la ropa y los fondos que compraron. La mascota tiene hambre, alegría y energía que bajan poco a poco solo mientras alguien del
 * equipo está conectado; si la descuidan se pone triste, pero nunca se muere.
 * <p>
 * Se guarda en {@code world/celular/mascotas.json}.
 */
public final class Mascotas {
    public static final int MAX_MEMBERS = 8;
    public static final int HATCH_SECONDS = 120;
    public static final int XP_KID = 100, XP_ADULT = 350;
    public static final int L_NAME = 16;
    private static final String CODE_CHARS = "ACDEFGHJKLMNPQRTUVWXY34679";

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static MinecraftServer loadedFor;
    private static Map<String, JsonObject> teams = new LinkedHashMap<>();
    /** Equipo de cada jugador (se arma al cargar). */
    private static final Map<String, String> TEAM_OF = new HashMap<>();
    private static boolean dirty;
    private static int tick;
    private static final Map<UUID, Integer> LAST_WALK = new HashMap<>();
    private static final Map<UUID, Long> LAST_PET = new HashMap<>();

    private Mascotas() {
    }

    // ================================================================== archivos

    private static Path file(MinecraftServer s) {
        return s.getWorldPath(LevelResource.ROOT).resolve("celular").resolve("mascotas.json");
    }

    private static void ensure(MinecraftServer s) {
        if (loadedFor == s) {
            return;
        }
        loadedFor = s;
        teams = new LinkedHashMap<>();
        TEAM_OF.clear();
        LAST_WALK.clear();
        Path f = file(s);
        if (Files.exists(f)) {
            try {
                for (JsonElement e : JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonArray()) {
                    JsonObject t = e.getAsJsonObject();
                    teams.put(str(t, "code"), t);
                }
            } catch (Exception ex) {
                Celular.LOGGER.error("No se pudieron leer las mascotas", ex);
            }
        }
        for (JsonObject t : teams.values()) {
            for (JsonElement m : arr(t, "members")) {
                TEAM_OF.put(str(m.getAsJsonObject(), "id"), str(t, "code"));
            }
        }
    }

    private static void save(MinecraftServer s) {
        try {
            Files.createDirectories(file(s).getParent());
            JsonArray a = new JsonArray();
            for (JsonObject t : teams.values()) {
                a.add(t);
            }
            Path tmp = file(s).resolveSibling("mascotas.json.tmp");
            Files.writeString(tmp, GSON.toJson(a), StandardCharsets.UTF_8);
            Files.move(tmp, file(s), StandardCopyOption.REPLACE_EXISTING);
            dirty = false;
        } catch (IOException ex) {
            Celular.LOGGER.error("No se pudieron guardar las mascotas", ex);
        }
    }

    /** Al apagar el servidor. */
    public static void stopping(MinecraftServer s) {
        if (loadedFor == s && dirty) {
            save(s);
        }
        loadedFor = null;
    }

    // ================================================================== ayudas de JSON

    static String str(JsonObject o, String k) {
        return o != null && o.has(k) && o.get(k).isJsonPrimitive() ? o.get(k).getAsString() : "";
    }

    static double dbl(JsonObject o, String k, double def) {
        try {
            return o != null && o.has(k) && o.get(k).isJsonPrimitive() ? o.get(k).getAsDouble() : def;
        } catch (Exception e) {
            return def;
        }
    }

    static int num(JsonObject o, String k, int def) {
        return (int) dbl(o, k, def);
    }

    static boolean bool(JsonObject o, String k) {
        try {
            return o != null && o.has(k) && o.get(k).getAsBoolean();
        } catch (Exception e) {
            return false;
        }
    }

    static JsonArray arr(JsonObject o, String k) {
        if (o == null) {
            return new JsonArray();
        }
        if (!o.has(k) || !o.get(k).isJsonArray()) {
            o.add(k, new JsonArray());
        }
        return o.getAsJsonArray(k);
    }

    static JsonObject obj(JsonObject o, String k) {
        if (!o.has(k) || !o.get(k).isJsonObject()) {
            o.add(k, new JsonObject());
        }
        return o.getAsJsonObject(k);
    }

    private static double clamp(double v) {
        return Math.max(0, Math.min(100, v));
    }

    /** Quita colores y saltos de línea; máximo {@code max} letras. */
    public static String clean(String t, int max) {
        String c = t == null ? "" : t.replaceAll("§.?", "").replaceAll("[\\r\\n\\t]", " ").replaceAll(" {2,}", " ").trim();
        return c.length() > max ? c.substring(0, max).trim() : c;
    }

    static String today() {
        return LocalDate.now(ZoneId.systemDefault()).toString();
    }

    /** Un código nuevo como "K7P-2QX" (sin letras que se confundan: ni O ni 0, ni I ni 1). */
    static String newCode(Random r) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 6; i++) {
            if (i == 3) {
                b.append('-');
            }
            b.append(CODE_CHARS.charAt(r.nextInt(CODE_CHARS.length())));
        }
        return b.toString();
    }

    /** Normaliza lo que escribió el jugador: "k7p2qx", "K7P 2QX" → "K7P-2QX". */
    public static String normCode(String in) {
        String c = in == null ? "" : in.toUpperCase(java.util.Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        return c.length() == 6 ? c.substring(0, 3) + "-" + c.substring(3) : c;
    }

    // ================================================================== equipos

    static JsonObject teamOf(ServerPlayer p) {
        String code = TEAM_OF.get(p.getUUID().toString());
        return code == null ? null : teams.get(code);
    }

    private static JsonObject create(ServerPlayer p, String name, int color) {
        Random r = new Random(System.nanoTime() ^ p.getUUID().getMostSignificantBits());
        String code;
        do {
            code = newCode(r);
        } while (teams.containsKey(code));
        JsonObject t = new JsonObject();
        t.addProperty("code", code);
        t.addProperty("created", System.currentTimeMillis());
        t.addProperty("coins", 40);
        JsonObject pet = new JsonObject();
        pet.addProperty("name", name.isEmpty() ? "Bichi" : name);
        pet.addProperty("color", Math.floorMod(color, Catalogo.COLORS));
        pet.addProperty("stage", 0);
        pet.addProperty("age", 0);
        pet.addProperty("xp", 0);
        pet.addProperty("hunger", 80);
        pet.addProperty("happy", 80);
        pet.addProperty("energy", 90);
        pet.addProperty("bg", "cuarto");
        t.add("pet", pet);
        JsonArray owned = new JsonArray();
        owned.add("cuarto");
        t.add("owned", owned);
        JsonObject food = new JsonObject();
        food.addProperty("manzana", 3);
        food.addProperty("galleta", 1);
        t.add("food", food);
        teams.put(code, t);
        join(t, p);
        log(t, p.getScoreboardName() + "|adopt");
        return t;
    }

    private static void join(JsonObject t, ServerPlayer p) {
        JsonArray m = arr(t, "members");
        String id = p.getUUID().toString();
        for (JsonElement e : m) {
            if (str(e.getAsJsonObject(), "id").equals(id)) {
                return;
            }
        }
        JsonObject me = new JsonObject();
        me.addProperty("id", id);
        me.addProperty("name", p.getScoreboardName());
        me.addProperty("since", System.currentTimeMillis());
        m.add(me);
        TEAM_OF.put(id, str(t, "code"));
    }

    private static void leave(MinecraftServer s, ServerPlayer p) {
        JsonObject t = teamOf(p);
        if (t == null) {
            return;
        }
        String id = p.getUUID().toString();
        JsonArray kept = new JsonArray();
        for (JsonElement e : arr(t, "members")) {
            if (!str(e.getAsJsonObject(), "id").equals(id)) {
                kept.add(e);
            }
        }
        t.add("members", kept);
        TEAM_OF.remove(id);
        if (kept.isEmpty()) {
            teams.remove(str(t, "code"));
        } else {
            log(t, p.getScoreboardName() + "|left");
            broadcast(s, t);
        }
        dirty = true;
    }

    private static void log(JsonObject t, String text) {
        JsonArray l = arr(t, "log");
        JsonObject e = new JsonObject();
        e.addProperty("t", System.currentTimeMillis());
        e.addProperty("x", text);
        l.add(e);
        while (l.size() > 20) {
            l.remove(0);
        }
    }

    // ================================================================== misiones

    /** Las misiones de hoy (se arman la primera vez que se piden en el día; dependen del código, así todo el equipo ve las mismas). */
    static JsonObject missions(JsonObject t) {
        JsonObject m = obj(t, "missions");
        String day = today();
        if (!day.equals(str(m, "day"))) {
            m.addProperty("day", day);
            JsonArray list = new JsonArray();
            Random r = new Random((str(t, "code") + day).hashCode());
            List<Catalogo.Tipo> pool = new ArrayList<>(Catalogo.MISIONES);
            int n = Math.max(1, arr(t, "members").size());
            double scale = Math.min(2.5, 1 + 0.5 * (n - 1));
            for (int i = 0; i < 3 && !pool.isEmpty(); i++) {
                Catalogo.Tipo tp = pool.remove(r.nextInt(pool.size()));
                JsonObject q = new JsonObject();
                q.addProperty("type", tp.id());
                q.addProperty("goal", tp.goal() <= 1 ? Math.max(1, n > 2 ? 2 : 1) : (int) Math.round(tp.goal() * scale));
                q.addProperty("prog", 0);
                q.addProperty("coins", tp.coins());
                q.addProperty("done", false);
                list.add(q);
            }
            m.add("list", list);
            m.addProperty("bonus", false);
            dirty = true;
        }
        return m;
    }

    /** Algo que hizo un jugador: cuenta para la mascota de su equipo (misión del día y la marca de estilo). */
    public static void count(ServerPlayer p, String type, int amount) {
        MinecraftServer s = Plat.server(p);
        if (p == null || s == null || amount <= 0) {
            return;
        }
        ensure(s);
        JsonObject t = teamOf(p);
        if (t == null) {
            return;
        }
        JsonObject traits = obj(obj(t, "pet"), "traits");
        traits.addProperty(type, num(traits, type, 0) + amount);
        JsonObject m = missions(t);
        boolean changed = false;
        for (JsonElement e : arr(m, "list")) {
            JsonObject q = e.getAsJsonObject();
            if (!type.equals(str(q, "type")) || bool(q, "done")) {
                continue;
            }
            int goal = num(q, "goal", 1);
            int prog = Math.min(goal, num(q, "prog", 0) + amount);
            q.addProperty("prog", prog);
            changed = true;
            if (prog >= goal) {
                q.addProperty("done", true);
                int coins = num(q, "coins", 20);
                t.addProperty("coins", num(t, "coins", 0) + coins);
                addXp(s, t, 12);
                log(t, p.getScoreboardName() + "|mission|" + str(q, "type") + "|" + coins);
                notifyTeam(s, t, "celular.pet.mission_done", p.getScoreboardName() + "|" + coins);
            }
        }
        // las tres del día: premio extra
        if (changed && !bool(m, "bonus")) {
            boolean all = true;
            for (JsonElement e : arr(m, "list")) {
                all &= bool(e.getAsJsonObject(), "done");
            }
            if (all) {
                m.addProperty("bonus", true);
                t.addProperty("coins", num(t, "coins", 0) + 30);
                addXp(s, t, 20);
                notifyTeam(s, t, "celular.pet.all_done", "30");
            }
        }
        dirty = true;
        if (changed) {
            broadcast(s, t);
        }
    }

    private static void addXp(MinecraftServer s, JsonObject t, double xp) {
        JsonObject pet = obj(t, "pet");
        int stage = num(pet, "stage", 0);
        if (stage == 0) {
            return;
        }
        double v = dbl(pet, "xp", 0) + xp;
        pet.addProperty("xp", v);
        int ns = v >= XP_ADULT ? 3 : v >= XP_KID ? 2 : 1;
        if (ns > stage) {
            pet.addProperty("stage", ns);
            notifyTeam(s, t, ns == 3 ? "celular.pet.grew_adult" : "celular.pet.grew_kid", str(pet, "name"));
            log(t, str(pet, "name") + "|grew|" + ns);
        }
    }

    // ================================================================== el paso del tiempo

    /** Cada tick del servidor: cada segundo revisa caminatas y, cada 30 segundos, baja o sube hambre, alegría y energía. */
    public static void tick(MinecraftServer s) {
        if (++tick % 20 != 0) {
            return;
        }
        ensure(s);
        int sec = tick / 20;
        // ¿qué equipos tienen a alguien conectado?
        Map<String, List<ServerPlayer>> online = new HashMap<>();
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            String code = TEAM_OF.get(p.getUUID().toString());
            if (code != null) {
                online.computeIfAbsent(code, k -> new ArrayList<>()).add(p);
            }
        }
        if (sec % 10 == 0) {
            for (List<ServerPlayer> l : online.values()) {
                for (ServerPlayer p : l) {
                    walk(p);
                }
            }
        }
        if (sec % 30 != 0) {
            return;
        }
        for (Map.Entry<String, List<ServerPlayer>> en : online.entrySet()) {
            JsonObject t = teams.get(en.getKey());
            if (t != null) {
                live(s, t, 30);
            }
        }
        if (dirty && sec % 60 == 0) {
            save(s);
        }
    }

    /** Lo que camina cada jugador (de las estadísticas de Minecraft), para la misión de caminar y la marca de explorador. */
    private static void walk(ServerPlayer p) {
        int cm = p.getStats().getValue(Stats.CUSTOM.get(Stats.WALK_ONE_CM)) + p.getStats().getValue(Stats.CUSTOM.get(Stats.SPRINT_ONE_CM));
        Integer last = LAST_WALK.put(p.getUUID(), cm);
        if (last != null && cm > last) {
            int blocks = (cm - last) / 100;
            if (blocks > 0) {
                LAST_WALK.put(p.getUUID(), last + blocks * 100);
                count(p, "caminar", blocks);
            }
        }
    }

    /** {@code secs} segundos de vida con alguien del equipo conectado. */
    static void live(MinecraftServer s, JsonObject t, int secs) {
        JsonObject pet = obj(t, "pet");
        double min = secs / 60.0;
        int stage = num(pet, "stage", 0);
        pet.addProperty("age", num(pet, "age", 0) + secs);
        if (stage == 0) {
            if (num(pet, "age", 0) >= HATCH_SECONDS) {
                pet.addProperty("stage", 1);
                pet.addProperty("hatched", System.currentTimeMillis());
                notifyTeam(s, t, "celular.pet.hatched", str(pet, "name"));
                log(t, str(pet, "name") + "|hatched");
            }
            dirty = true;
            broadcast(s, t);
            return;
        }
        boolean sleeping = bool(pet, "sleeping");
        double hunger = dbl(pet, "hunger", 50) - 0.55 * min * (sleeping ? 0.5 : 1);
        double energy = dbl(pet, "energy", 50) + (sleeping ? 3.0 : -0.35) * min;
        double happy = dbl(pet, "happy", 50) - (hunger < 20 ? 0.9 : 0.4) * min * (sleeping ? 0.3 : 1);
        if (sleeping && energy >= 100) {
            sleeping = false;
            pet.addProperty("sleeping", false);
            notifyTeam(s, t, "celular.pet.woke", str(pet, "name"));
        }
        boolean wasHungry = dbl(pet, "hunger", 50) < 25;
        pet.addProperty("hunger", clamp(hunger));
        pet.addProperty("energy", clamp(energy));
        pet.addProperty("happy", clamp(happy));
        if (!wasHungry && hunger < 25) {
            notifyTeam(s, t, "celular.pet.hungry", str(pet, "name"));
        }
        dirty = true;
        broadcast(s, t);
    }

    // ================================================================== lo que piden desde el celular

    public static void handle(MascotaNet.Pide m, ServerPlayer p) {
        MinecraftServer s = Plat.server(p);
        if (p == null || s == null) {
            return;
        }
        ensure(s);
        JsonObject t = teamOf(p);
        switch (m.what) {
            case MascotaNet.Pide.STATE -> {
            }
            case MascotaNet.Pide.CREATE -> {
                if (t == null) {
                    String name = "Bichi", txt = m.text;
                    int color = (int) m.n;
                    try {
                        JsonObject in = JsonParser.parseString(txt).getAsJsonObject();
                        name = clean(str(in, "name"), L_NAME);
                        color = num(in, "color", color);
                    } catch (Exception ignored) {
                    }
                    t = create(p, name, color);
                    dirty = true;
                }
            }
            case MascotaNet.Pide.JOIN -> {
                JsonObject other = teams.get(normCode(m.text));
                if (other == null) {
                    toast(p, "celular.pet.bad_code", m.text);
                } else if (other == t) {
                    toast(p, "celular.pet.already", "");
                } else if (arr(other, "members").size() >= MAX_MEMBERS) {
                    toast(p, "celular.pet.team_full", "");
                } else {
                    if (t != null) {
                        leave(s, p);
                    }
                    join(other, p);
                    log(other, p.getScoreboardName() + "|joined");
                    notifyTeam(s, other, "celular.pet.someone_joined", p.getScoreboardName());
                    t = other;
                    dirty = true;
                }
            }
            case MascotaNet.Pide.LEAVE -> {
                leave(s, p);
                t = null;
            }
            default -> {
                if (t != null) {
                    act(s, p, t, m);
                }
            }
        }
        send(p, t);
        if (t != null) {
            broadcast(s, t);
        }
    }

    private static void act(MinecraftServer s, ServerPlayer p, JsonObject t, MascotaNet.Pide m) {
        JsonObject pet = obj(t, "pet");
        boolean egg = num(pet, "stage", 0) == 0;
        boolean sleeping = bool(pet, "sleeping");
        switch (m.what) {
            case MascotaNet.Pide.FEED -> {
                Catalogo.Cosa c = Catalogo.get(m.text);
                JsonObject food = obj(t, "food");
                if (egg || sleeping || c == null || c.kind() != Catalogo.FOOD || num(food, c.id(), 0) <= 0) {
                    return;
                }
                if (dbl(pet, "hunger", 0) >= 98) {
                    toast(p, "celular.pet.full", str(pet, "name"));
                    return;
                }
                food.addProperty(c.id(), num(food, c.id(), 0) - 1);
                pet.addProperty("hunger", clamp(dbl(pet, "hunger", 0) + c.hunger()));
                pet.addProperty("happy", clamp(dbl(pet, "happy", 0) + c.happy()));
                pet.addProperty("energy", clamp(dbl(pet, "energy", 0) + c.energy()));
                pet.addProperty("lastAct", "eat|" + System.currentTimeMillis());
                addXp(s, t, 3);
                count(p, "cuidar", 1);
            }
            case MascotaNet.Pide.PLAY -> {
                if (egg || sleeping) {
                    return;
                }
                if (dbl(pet, "energy", 0) < 12) {
                    toast(p, "celular.pet.tired", str(pet, "name"));
                    return;
                }
                int toys = 0;
                for (JsonElement e : arr(t, "owned")) {
                    Catalogo.Cosa c = Catalogo.get(e.getAsString());
                    toys += c != null && c.kind() == Catalogo.TOY ? 1 : 0;
                }
                pet.addProperty("happy", clamp(dbl(pet, "happy", 0) + 14 + 6 * toys));
                pet.addProperty("energy", clamp(dbl(pet, "energy", 0) - 10));
                pet.addProperty("hunger", clamp(dbl(pet, "hunger", 0) - 4));
                pet.addProperty("lastAct", "play|" + System.currentTimeMillis());
                addXp(s, t, 4);
                count(p, "cuidar", 1);
            }
            case MascotaNet.Pide.PET -> {
                Long last = LAST_PET.get(p.getUUID());
                long now = System.currentTimeMillis();
                if (egg || last != null && now - last < 2500) {
                    return;
                }
                LAST_PET.put(p.getUUID(), now);
                pet.addProperty("happy", clamp(dbl(pet, "happy", 0) + 2));
                pet.addProperty("lastAct", "love|" + now);
                addXp(s, t, 0.5);
            }
            case MascotaNet.Pide.SLEEP -> {
                if (egg) {
                    return;
                }
                pet.addProperty("sleeping", !sleeping);
                pet.addProperty("lastAct", (sleeping ? "wake|" : "sleep|") + System.currentTimeMillis());
            }
            case MascotaNet.Pide.BUY -> {
                Catalogo.Cosa c = Catalogo.get(m.text);
                if (c == null) {
                    return;
                }
                int n = c.kind() == Catalogo.FOOD ? (int) Math.max(1, Math.min(10, m.n)) : 1;
                boolean has = owns(t, c.id());
                if (c.kind() != Catalogo.FOOD && has) {
                    return;
                }
                int cost = c.price() * n;
                if (num(t, "coins", 0) < cost) {
                    toast(p, "celular.pet.no_coins", "");
                    return;
                }
                t.addProperty("coins", num(t, "coins", 0) - cost);
                if (c.kind() == Catalogo.FOOD) {
                    JsonObject food = obj(t, "food");
                    food.addProperty(c.id(), num(food, c.id(), 0) + n);
                } else {
                    arr(t, "owned").add(c.id());
                    if (c.kind() != Catalogo.TOY) {
                        equip(pet, c);
                    }
                }
                log(t, p.getScoreboardName() + "|bought|" + c.id());
            }
            case MascotaNet.Pide.EQUIP -> {
                Catalogo.Cosa c = Catalogo.get(m.text);
                if (c != null && owns(t, c.id())) {
                    String slot = slot(c.kind());
                    if (slot != null && c.id().equals(str(pet, slot)) && c.kind() != Catalogo.BG) {
                        pet.remove(slot);
                    } else {
                        equip(pet, c);
                    }
                }
            }
            case MascotaNet.Pide.RENAME -> {
                String n = clean(m.text, L_NAME);
                if (!n.isEmpty()) {
                    pet.addProperty("name", n);
                }
            }
            default -> {
                return;
            }
        }
        dirty = true;
    }

    private static boolean owns(JsonObject t, String id) {
        for (JsonElement e : arr(t, "owned")) {
            if (e.getAsString().equals(id)) {
                return true;
            }
        }
        return false;
    }

    private static String slot(int kind) {
        return switch (kind) {
            case Catalogo.HAT -> "hat";
            case Catalogo.BODY -> "body";
            case Catalogo.FACE -> "face";
            case Catalogo.BG -> "bg";
            default -> null;
        };
    }

    private static void equip(JsonObject pet, Catalogo.Cosa c) {
        String slot = slot(c.kind());
        if (slot != null) {
            pet.addProperty(slot, c.id());
        }
    }

    // ================================================================== mandar al celular

    private static JsonObject view(MinecraftServer s, JsonObject t) {
        JsonObject o = t.deepCopy();
        missions(t);
        o.add("missions", obj(t, "missions").deepCopy());
        for (JsonElement e : arr(o, "members")) {
            JsonObject m = e.getAsJsonObject();
            m.addProperty("online", s.getPlayerList().getPlayer(UUID.fromString(str(m, "id"))) != null);
        }
        o.addProperty("now", System.currentTimeMillis());
        // la marca de estilo: lo que más hace el equipo
        JsonObject traits = obj(obj(t, "pet"), "traits");
        String best = "";
        int bestN = 30;
        for (String k : Catalogo.ESTILOS) {
            if (num(traits, k, 0) > bestN) {
                bestN = num(traits, k, 0);
                best = k;
            }
        }
        o.getAsJsonObject("pet").addProperty("style", best);
        return o;
    }

    private static void send(ServerPlayer p, JsonObject t) {
        MinecraftServer s = Plat.server(p);
        Net.toPlayer(p, new MascotaNet.Datos(t == null ? "{}" : view(s, t).toString()));
    }

    /** Manda el equipo a todos sus miembros conectados (para que todos vean lo mismo al momento). */
    static void broadcast(MinecraftServer s, JsonObject t) {
        String json = view(s, t).toString();
        for (JsonElement e : arr(t, "members")) {
            ServerPlayer p = s.getPlayerList().getPlayer(UUID.fromString(str(e.getAsJsonObject(), "id")));
            if (p != null) {
                Net.toPlayer(p, new MascotaNet.Datos(json));
            }
        }
    }

    private static void toast(ServerPlayer p, String key, String args) {
        Net.toPlayer(p, new CelularNet.Notify(CelularNet.Notify.PET, args == null ? "" : args, key));
    }

    private static void notifyTeam(MinecraftServer s, JsonObject t, String key, String args) {
        for (JsonElement e : arr(t, "members")) {
            ServerPlayer p = s.getPlayerList().getPlayer(UUID.fromString(str(e.getAsJsonObject(), "id")));
            if (p != null) {
                toast(p, key, args);
            }
        }
    }

    // ================================================================== comandos y pruebas

    public static int count(MinecraftServer s) {
        ensure(s);
        return teams.size();
    }

    /** Hace crecer la mascota del jugador al momento (para probar): etapa 1, 2 o 3. */
    public static boolean grow(ServerPlayer p, int stage) {
        MinecraftServer s = Plat.server(p);
        ensure(s);
        JsonObject t = teamOf(p);
        if (t == null) {
            return false;
        }
        JsonObject pet = obj(t, "pet");
        pet.addProperty("stage", Math.max(0, Math.min(3, stage)));
        pet.addProperty("xp", stage >= 3 ? XP_ADULT : stage == 2 ? XP_KID : 0);
        pet.addProperty("age", Math.max(num(pet, "age", 0), HATCH_SECONDS));
        dirty = true;
        broadcast(s, t);
        return true;
    }

    public static boolean coins(ServerPlayer p, int n) {
        MinecraftServer s = Plat.server(p);
        ensure(s);
        JsonObject t = teamOf(p);
        if (t == null) {
            return false;
        }
        t.addProperty("coins", Math.max(0, num(t, "coins", 0) + n));
        dirty = true;
        broadcast(s, t);
        return true;
    }

    public static int selfTest(java.util.function.Consumer<String> log) {
        int bad = 0;
        Random r = new Random(7);
        String c = newCode(r);
        bad += check(log, "mascota_codigo", c.length() == 7 && c.charAt(3) == '-' && normCode(c.toLowerCase(java.util.Locale.ROOT).replace("-", " "))
                .equals(c));
        bad += check(log, "mascota_nombre", clean("  Bi§cchi\n ", L_NAME).equals("Bichi"));
        JsonObject t = new JsonObject();
        t.addProperty("code", "ABC-DEF");
        JsonArray mem = new JsonArray();
        mem.add(new JsonObject());
        t.add("members", mem);
        JsonObject m = missions(t);
        bad += check(log, "mascota_misiones", arr(m, "list").size() == 3 && str(m, "day").equals(today()));
        return bad;
    }

    private static int check(java.util.function.Consumer<String> log, String name, boolean ok) {
        log.accept(name + (ok ? " OK" : " FALLO"));
        return ok ? 0 : 1;
    }
}
