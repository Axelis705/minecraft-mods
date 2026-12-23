package com.celular.xcraft;

import com.celular.Celular;
import com.celular.net.CelularNet;
import com.celular.net.XcraftNet;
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
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Xcraft en el servidor: posts cortos (hasta 280 letras) de los jugadores, respuestas, me gusta, reposts, seguir, #temas del momento y
 * la cuenta automática @NoticiasDelMundo, que publica lo que pasa en el mundo (quién llegó, quién murió, logros, jefes, la primera
 * vez en el Nether, tormentas...). Todo se guarda en world/celular/xcraft.json.
 */
public final class Xcraft {
    public static final String NEWS = "news";
    public static final int MAX_LEN = 280;
    private static final int MAX_POSTS = 600;
    private static final int FEED_SIZE = 80;
    private static final long COOLDOWN_MS = 4_000;
    private static final Pattern TAG = Pattern.compile("#([\\p{L}\\p{N}_]{2,24})");
    private static final Pattern MENTION = Pattern.compile("@([A-Za-z0-9_]{1,16})");
    private static final Gson GSON = new GsonBuilder().create();

    private static JsonObject data = new JsonObject();
    private static MinecraftServer loadedFor;
    private static final Map<UUID, Long> lastPost = new HashMap<>();
    private static boolean dirty;

    private Xcraft() {
    }

    // ================================================================== guardar y leer

    private static Path file(MinecraftServer s) {
        return s.getWorldPath(LevelResource.ROOT).resolve("celular").resolve("xcraft.json");
    }

    static void ensure(MinecraftServer s) {
        if (loadedFor == s) {
            return;
        }
        loadedFor = s;
        data = new JsonObject();
        lastPost.clear();
        try {
            if (Files.exists(file(s))) {
                data = JsonParser.parseString(Files.readString(file(s), StandardCharsets.UTF_8)).getAsJsonObject();
            }
        } catch (Exception e) {
            Celular.LOGGER.error("No se pudo leer Xcraft", e);
        }
        for (String k : new String[] {"posts"}) {
            if (!data.has(k)) {
                data.add(k, new JsonArray());
            }
        }
        for (String k : new String[] {"follow", "names", "flags", "world"}) {
            if (!data.has(k)) {
                data.add(k, new JsonObject());
            }
        }
        if (!data.has("next")) {
            data.addProperty("next", 1L);
        }
    }

    static void save(MinecraftServer s) {
        try {
            Files.createDirectories(file(s).getParent());
            Path tmp = file(s).resolveSibling("xcraft.json.tmp");
            Files.writeString(tmp, GSON.toJson(data), StandardCharsets.UTF_8);
            Files.move(tmp, file(s), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            dirty = false;
        } catch (IOException e) {
            Celular.LOGGER.error("No se pudo guardar Xcraft", e);
        }
    }

    public static void stopping(MinecraftServer s) {
        if (loadedFor == s && dirty) {
            save(s);
        }
        loadedFor = null;
    }

    private static JsonArray posts() {
        return data.getAsJsonArray("posts");
    }

    private static JsonObject find(long id) {
        for (JsonElement e : posts()) {
            if (e.getAsJsonObject().get("id").getAsLong() == id) {
                return e.getAsJsonObject();
            }
        }
        return null;
    }

    private static long nextId() {
        long id = data.get("next").getAsLong();
        data.addProperty("next", id + 1);
        return id;
    }

    private static void add(MinecraftServer s, JsonObject post) {
        JsonArray ps = posts();
        ps.add(post);
        while (ps.size() > MAX_POSTS) {
            ps.remove(0);
        }
        save(s);
    }

    static void rememberName(ServerPlayer p) {
        data.getAsJsonObject("names").addProperty(p.getUUID().toString(), p.getScoreboardName());
    }

    private static String nameOf(String id) {
        if (NEWS.equals(id)) {
            return "NoticiasDelMundo";
        }
        JsonElement e = data.getAsJsonObject("names").get(id);
        return e == null ? "?" : e.getAsString();
    }

    private static Set<String> following(String id) {
        Set<String> out = new LinkedHashSet<>();
        JsonElement e = data.getAsJsonObject("follow").get(id);
        if (e != null) {
            for (JsonElement f : e.getAsJsonArray()) {
                out.add(f.getAsString());
            }
        }
        return out;
    }

    private static int followers(String id) {
        int n = 0;
        for (Map.Entry<String, JsonElement> e : data.getAsJsonObject("follow").entrySet()) {
            for (JsonElement f : e.getValue().getAsJsonArray()) {
                if (f.getAsString().equals(id)) {
                    n++;
                }
            }
        }
        return n;
    }

    // ================================================================== texto

    /** Quita colores y saltos de línea, junta espacios y recorta a 280 letras. */
    public static String clean(String t) {
        String c = t == null ? "" : t.replaceAll("§.?", "").replaceAll("[\\r\\n\\t]+", " ").replaceAll(" {2,}", " ").trim();
        return c.length() > MAX_LEN ? c.substring(0, MAX_LEN) : c;
    }

    public static List<String> tags(String t) {
        List<String> out = new ArrayList<>();
        Matcher m = TAG.matcher(t == null ? "" : t);
        while (m.find()) {
            String k = m.group(1).toLowerCase(Locale.ROOT);
            if (!out.contains(k)) {
                out.add(k);
            }
        }
        return out;
    }

    public static List<String> mentions(String t) {
        List<String> out = new ArrayList<>();
        Matcher m = MENTION.matcher(t == null ? "" : t);
        while (m.find()) {
            if (!out.contains(m.group(1))) {
                out.add(m.group(1));
            }
        }
        return out;
    }

    // ================================================================== peticiones

    public static void handle(XcraftNet.Pide m, ServerPlayer p) {
        MinecraftServer s = Plat.server(p);
        ensure(s);
        rememberName(p);
        String me = p.getUUID().toString();
        switch (m.what) {
            case XcraftNet.Pide.FEED -> sendFeed(p, (int) m.n, m.text);
            case XcraftNet.Pide.PROFILE -> sendProfile(p, m.text.isEmpty() ? me : m.text);
            case XcraftNet.Pide.THREAD -> sendThread(p, m.n);
            case XcraftNet.Pide.POST -> post(s, p, m.text, m.n);
            case XcraftNet.Pide.LIKE -> toggle(s, p, m.n, "l");
            case XcraftNet.Pide.REPOST -> toggle(s, p, m.n, "r");
            case XcraftNet.Pide.DELETE -> delete(s, p, m.n);
            case XcraftNet.Pide.FOLLOW -> follow(s, p, m.text);
            default -> {
            }
        }
    }

    private static void error(ServerPlayer p, String key) {
        JsonObject o = new JsonObject();
        o.addProperty("error", key);
        Net.toPlayer(p, new XcraftNet.Datos(o.toString()));
    }

    private static void post(MinecraftServer s, ServerPlayer p, String raw, long parent) {
        String text = clean(raw);
        if (text.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        Long last = lastPost.get(p.getUUID());
        if (last != null && now - last < COOLDOWN_MS && !Plat.isOp(p)) {
            error(p, "celular.xcraft.wait");
            return;
        }
        JsonObject par = parent > 0 ? find(parent) : null;
        if (parent > 0 && par == null) {
            error(p, "celular.xcraft.gone");
            return;
        }
        lastPost.put(p.getUUID(), now);
        JsonObject o = new JsonObject();
        o.addProperty("id", nextId());
        o.addProperty("a", p.getUUID().toString());
        o.addProperty("n", p.getScoreboardName());
        o.addProperty("x", text);
        o.addProperty("t", now);
        o.add("l", new JsonArray());
        o.add("r", new JsonArray());
        o.addProperty("p", par == null ? 0 : parent);
        add(s, o);
        // avisos: al autor del post respondido y a los que se mencionan con @
        Set<UUID> told = new java.util.HashSet<>();
        told.add(p.getUUID());
        if (par != null && !NEWS.equals(str(par, "a"))) {
            try {
                UUID to = UUID.fromString(str(par, "a"));
                ServerPlayer t = s.getPlayerList().getPlayer(to);
                if (t != null && told.add(to)) {
                    Net.toPlayer(t, new CelularNet.Notify(CelularNet.Notify.XCRAFT, p.getScoreboardName(), "celular.xcraft.t.reply"));
                }
            } catch (IllegalArgumentException ignored) {
            }
        }
        for (String name : mentions(text)) {
            ServerPlayer t = s.getPlayerList().getPlayerByName(name);
            if (t != null && told.add(t.getUUID())) {
                Net.toPlayer(t, new CelularNet.Notify(CelularNet.Notify.XCRAFT, p.getScoreboardName(), "celular.xcraft.t.mention"));
            }
        }
    }

    /** Me gusta ("l") o repost ("r"): si ya estaba, se quita. Los reposts guardan cuándo (para el muro de "Siguiendo"). */
    private static void toggle(MinecraftServer s, ServerPlayer p, long id, String field) {
        JsonObject o = find(id);
        if (o == null) {
            return;
        }
        String me = p.getUUID().toString();
        JsonArray a = o.getAsJsonArray(field);
        for (int i = 0; i < a.size(); i++) {
            JsonElement e = a.get(i);
            String who = e.isJsonObject() ? e.getAsJsonObject().get("u").getAsString() : e.getAsString();
            if (who.equals(me)) {
                a.remove(i);
                dirty = true;
                save(s);
                return;
            }
        }
        if (field.equals("r")) {
            JsonObject r = new JsonObject();
            r.addProperty("u", me);
            r.addProperty("t", System.currentTimeMillis());
            a.add(r);
        } else {
            a.add(me);
        }
        save(s);
    }

    private static void delete(MinecraftServer s, ServerPlayer p, long id) {
        JsonObject o = find(id);
        if (o == null || !(str(o, "a").equals(p.getUUID().toString()) || Plat.isOp(p))) {
            return;
        }
        // se borra el post y sus respuestas
        JsonArray ps = posts();
        for (int i = ps.size() - 1; i >= 0; i--) {
            JsonObject q = ps.get(i).getAsJsonObject();
            if (q.get("id").getAsLong() == id || q.get("p").getAsLong() == id) {
                ps.remove(i);
            }
        }
        save(s);
    }

    private static void follow(MinecraftServer s, ServerPlayer p, String who) {
        String me = p.getUUID().toString();
        if (who.isEmpty() || who.equals(me)) {
            return;
        }
        JsonObject f = data.getAsJsonObject("follow");
        if (!f.has(me)) {
            f.add(me, new JsonArray());
        }
        JsonArray a = f.getAsJsonArray(me);
        for (int i = 0; i < a.size(); i++) {
            if (a.get(i).getAsString().equals(who)) {
                a.remove(i);
                save(s);
                return;
            }
        }
        a.add(who);
        save(s);
        if (!NEWS.equals(who)) {
            try {
                ServerPlayer t = s.getPlayerList().getPlayer(UUID.fromString(who));
                if (t != null) {
                    Net.toPlayer(t, new CelularNet.Notify(CelularNet.Notify.XCRAFT, p.getScoreboardName(), "celular.xcraft.t.follow"));
                }
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    // ================================================================== lo que se manda al celular

    private static String str(JsonObject o, String k) {
        JsonElement e = o.get(k);
        return e == null || e.isJsonNull() ? "" : e.getAsString();
    }

    private static boolean has(JsonArray a, String me) {
        for (JsonElement e : a) {
            String who = e.isJsonObject() ? e.getAsJsonObject().get("u").getAsString() : e.getAsString();
            if (who.equals(me)) {
                return true;
            }
        }
        return false;
    }

    private static Map<Long, Integer> replyCounts() {
        Map<Long, Integer> m = new HashMap<>();
        for (JsonElement e : posts()) {
            long p = e.getAsJsonObject().get("p").getAsLong();
            if (p > 0) {
                m.merge(p, 1, Integer::sum);
            }
        }
        return m;
    }

    /** Un post como lo ve este jugador (cuántos me gusta, si ya le dio, cuántas respuestas...). */
    private static JsonObject view(JsonObject o, String me, Map<Long, Integer> replies) {
        JsonObject v = new JsonObject();
        long id = o.get("id").getAsLong();
        v.addProperty("id", id);
        v.addProperty("a", str(o, "a"));
        v.addProperty("n", NEWS.equals(str(o, "a")) ? "NoticiasDelMundo" : str(o, "n"));
        for (String k : new String[] {"x", "k", "i"}) {
            if (o.has(k)) {
                v.add(k, o.get(k));
            }
        }
        if (o.has("g")) {
            v.add("g", o.get("g"));
        }
        v.addProperty("t", o.get("t").getAsLong());
        v.addProperty("lc", o.getAsJsonArray("l").size());
        v.addProperty("liked", has(o.getAsJsonArray("l"), me));
        v.addProperty("rc", o.getAsJsonArray("r").size());
        v.addProperty("reposted", has(o.getAsJsonArray("r"), me));
        v.addProperty("cc", replies.getOrDefault(id, 0));
        long p = o.get("p").getAsLong();
        v.addProperty("p", p);
        if (p > 0) {
            JsonObject par = find(p);
            v.addProperty("pn", par == null ? "" : NEWS.equals(str(par, "a")) ? "NoticiasDelMundo" : str(par, "n"));
        }
        return v;
    }

    private static JsonObject base(String viewName, ServerPlayer p) {
        JsonObject out = new JsonObject();
        out.addProperty("view", viewName);
        out.addProperty("now", System.currentTimeMillis());
        out.addProperty("me", p.getUUID().toString());
        return out;
    }

    private static void sendFeed(ServerPlayer p, int tab, String tag) {
        String me = p.getUUID().toString();
        Map<Long, Integer> replies = replyCounts();
        JsonObject out = base("feed", p);
        out.addProperty("tab", tab);
        out.addProperty("tag", tag);
        String want = tag.toLowerCase(Locale.ROOT).replace("#", "");
        Set<String> fol = following(me);
        // entradas: el post y, en "Siguiendo", también los reposts de la gente que sigo (con quién y cuándo)
        record Entry(JsonObject post, long time, String by) {
        }
        List<Entry> list = new ArrayList<>();
        for (JsonElement e : posts()) {
            JsonObject o = e.getAsJsonObject();
            String a = str(o, "a");
            boolean news = NEWS.equals(a);
            boolean top = o.get("p").getAsLong() == 0;
            long t = o.get("t").getAsLong();
            if (!want.isEmpty()) {
                if (tags(str(o, "x")).contains(want)) {
                    list.add(new Entry(o, t, ""));
                }
                continue;
            }
            if (tab == 2) {
                if (news) {
                    list.add(new Entry(o, t, ""));
                }
            } else if (tab == 1) {
                if (top && (fol.contains(a) || a.equals(me))) {
                    list.add(new Entry(o, t, ""));
                }
                for (JsonElement r : o.getAsJsonArray("r")) {
                    if (r.isJsonObject()) {
                        String u = r.getAsJsonObject().get("u").getAsString();
                        if (fol.contains(u) && !u.equals(a)) {
                            list.add(new Entry(o, r.getAsJsonObject().get("t").getAsLong(), nameOf(u)));
                        }
                    }
                }
            } else if (top) {
                list.add(new Entry(o, t, ""));
            }
        }
        list.sort((x, y) -> Long.compare(y.time(), x.time()));
        JsonArray arr = new JsonArray();
        Set<Long> seen = new java.util.HashSet<>();
        for (Entry en : list) {
            if (arr.size() >= FEED_SIZE) {
                break;
            }
            long id = en.post().get("id").getAsLong();
            if (!seen.add(id)) {
                continue;
            }
            JsonObject v = view(en.post(), me, replies);
            if (!en.by().isEmpty()) {
                v.addProperty("rb", en.by());
            }
            arr.add(v);
        }
        out.add("posts", arr);
        out.add("trends", trends());
        out.addProperty("followsNews", fol.contains(NEWS));
        Net.toPlayer(p, new XcraftNet.Datos(out.toString()));
    }

    /** Los #temas más usados en los últimos 3 días. */
    static JsonArray trends() {
        long since = System.currentTimeMillis() - 3L * 24 * 3600 * 1000;
        Map<String, Integer> count = new HashMap<>();
        for (JsonElement e : posts()) {
            JsonObject o = e.getAsJsonObject();
            if (o.get("t").getAsLong() >= since) {
                for (String t : tags(str(o, "x"))) {
                    count.merge(t, 1, Integer::sum);
                }
            }
        }
        List<Map.Entry<String, Integer>> l = new ArrayList<>(count.entrySet());
        l.sort((a, b) -> b.getValue() != a.getValue().intValue() ? b.getValue() - a.getValue() : a.getKey().compareTo(b.getKey()));
        JsonArray out = new JsonArray();
        for (int i = 0; i < Math.min(6, l.size()); i++) {
            JsonObject o = new JsonObject();
            o.addProperty("tag", l.get(i).getKey());
            o.addProperty("n", l.get(i).getValue());
            out.add(o);
        }
        return out;
    }

    private static void sendProfile(ServerPlayer p, String who) {
        String me = p.getUUID().toString();
        Map<Long, Integer> replies = replyCounts();
        JsonObject out = base("profile", p);
        JsonObject info = new JsonObject();
        info.addProperty("id", who);
        info.addProperty("name", nameOf(who));
        info.addProperty("news", NEWS.equals(who));
        info.addProperty("following", following(who).size());
        info.addProperty("followers", followers(who));
        info.addProperty("iFollow", following(me).contains(who));
        out.add("info", info);
        List<JsonObject> mine = new ArrayList<>();
        int count = 0;
        for (JsonElement e : posts()) {
            JsonObject o = e.getAsJsonObject();
            if (str(o, "a").equals(who)) {
                count++;
                mine.add(o);
            }
        }
        info.addProperty("posts", count);
        JsonArray arr = new JsonArray();
        for (int i = mine.size() - 1; i >= 0 && arr.size() < 60; i--) {
            arr.add(view(mine.get(i), me, replies));
        }
        out.add("posts", arr);
        Net.toPlayer(p, new XcraftNet.Datos(out.toString()));
    }

    private static void sendThread(ServerPlayer p, long id) {
        String me = p.getUUID().toString();
        JsonObject o = find(id);
        if (o == null) {
            error(p, "celular.xcraft.gone");
            return;
        }
        Map<Long, Integer> replies = replyCounts();
        JsonObject out = base("thread", p);
        out.add("post", view(o, me, replies));
        long par = o.get("p").getAsLong();
        JsonObject parent = par > 0 ? find(par) : null;
        if (parent != null) {
            out.add("parent", view(parent, me, replies));
        }
        JsonArray arr = new JsonArray();
        for (JsonElement e : posts()) {
            JsonObject q = e.getAsJsonObject();
            if (q.get("p").getAsLong() == id) {
                arr.add(view(q, me, replies));
            }
        }
        out.add("replies", arr);
        Net.toPlayer(p, new XcraftNet.Datos(out.toString()));
    }

    // ================================================================== @NoticiasDelMundo

    /** Un texto traducible: cada celular lo muestra en su idioma. */
    public record Key(String key) {
    }

    /**
     * Publica una noticia. {@code args}: textos tal cual o {@link Key} (claves de traducción, como el nombre de un logro o de un mob).
     * Si {@code loud}, a todos los que están conectados les llega el aviso.
     */
    public static void news(MinecraftServer s, String icon, boolean loud, String key, Object... args) {
        ensure(s);
        JsonObject o = new JsonObject();
        o.addProperty("id", nextId());
        o.addProperty("a", NEWS);
        o.addProperty("n", "NoticiasDelMundo");
        o.addProperty("k", key);
        JsonArray g = new JsonArray();
        for (Object a : args) {
            JsonObject x = new JsonObject();
            if (a instanceof Key k) {
                x.addProperty("t", k.key());
            } else {
                x.addProperty("s", String.valueOf(a));
            }
            g.add(x);
        }
        o.add("g", g);
        o.addProperty("i", icon);
        o.addProperty("t", System.currentTimeMillis());
        o.add("l", new JsonArray());
        o.add("r", new JsonArray());
        o.addProperty("p", 0L);
        add(s, o);
        if (loud) {
            JsonObject toast = new JsonObject();
            toast.addProperty("k", key);
            toast.add("g", g);
            for (ServerPlayer p : s.getPlayerList().getPlayers()) {
                Net.toPlayer(p, new CelularNet.Notify(CelularNet.Notify.XCRAFT, toast.toString(), "celular.xcraft.t.news"));
            }
        }
    }

    /** Marca algo que a un jugador le pasa una sola vez ("nether", "diamond"...). Devuelve true si es la primera vez. */
    static boolean first(MinecraftServer s, UUID id, String flag) {
        ensure(s);
        JsonObject f = data.getAsJsonObject("flags");
        String k = id.toString();
        if (!f.has(k)) {
            f.add(k, new JsonArray());
        }
        JsonArray a = f.getAsJsonArray(k);
        for (JsonElement e : a) {
            if (e.getAsString().equals(flag)) {
                return false;
            }
        }
        a.add(flag);
        dirty = true;
        return true;
    }

    static JsonObject world() {
        return data.getAsJsonObject("world");
    }

    // ================================================================== comandos y prueba

    /** Posts de ejemplo (para la prueba y para ver cómo se ve). */
    public static int examples(MinecraftServer s, ServerPlayer p) {
        ensure(s);
        rememberName(p);
        String[][] demo = {
            {"Steve", "¡Por fin terminé mi casa en el árbol! Pasen a verla, está junto al río 🌳 #construcción"},
            {"Alex", "Alguien me vendió 3 diamantes por 64 de trigo en Shopcraft. Mejor trato de la semana #trueque"},
            {"Steve", "Cuidado de noche cerca del pantano, hay MUCHAS brujas #aviso"},
            {"Alex", "¿Quién quiere jugar Boom! esta noche? Abro mesa a las 9 #boom"},
        };
        long now = System.currentTimeMillis();
        long firstId = -1;
        for (int i = 0; i < demo.length; i++) {
            JsonObject o = new JsonObject();
            long id = nextId();
            if (firstId < 0) {
                firstId = id;
            }
            String fake = UUID.nameUUIDFromBytes(("xcraft:" + demo[i][0]).getBytes(StandardCharsets.UTF_8)).toString();
            data.getAsJsonObject("names").addProperty(fake, demo[i][0]);
            o.addProperty("id", id);
            o.addProperty("a", fake);
            o.addProperty("n", demo[i][0]);
            o.addProperty("x", demo[i][1]);
            o.addProperty("t", now - (demo.length - i) * 7L * 60_000);
            JsonArray likes = new JsonArray();
            for (int k = 0; k < (i * 5 + 3) % 9; k++) {
                likes.add(UUID.nameUUIDFromBytes(("like" + i + k).getBytes(StandardCharsets.UTF_8)).toString());
            }
            o.add("l", likes);
            o.add("r", new JsonArray());
            o.addProperty("p", 0L);
            posts().add(o);
        }
        // una respuesta al primero
        JsonObject r = new JsonObject();
        r.addProperty("id", nextId());
        String alex = UUID.nameUUIDFromBytes("xcraft:Alex".getBytes(StandardCharsets.UTF_8)).toString();
        r.addProperty("a", alex);
        r.addProperty("n", "Alex");
        r.addProperty("x", "@Steve ¡quedó increíble! ¿Me ayudas con la mía?");
        r.addProperty("t", now - 60_000);
        r.add("l", new JsonArray());
        r.add("r", new JsonArray());
        r.addProperty("p", firstId);
        posts().add(r);
        save(s);
        return demo.length + 1;
    }

    public static int total(MinecraftServer s) {
        ensure(s);
        return posts().size();
    }

    public static void clear(MinecraftServer s) {
        ensure(s);
        data = new JsonObject();
        loadedFor = null;
        try {
            Files.deleteIfExists(file(s));
        } catch (IOException ignored) {
        }
        ensure(s);
    }

    /** Pruebas sin juego: limpiar texto, #temas y @menciones. */
    public static List<String> selfTest() {
        List<String> fails = new ArrayList<>();
        if (!clean("§ahola\n  mundo ").equals("hola mundo")) {
            fails.add("xcraft_limpiar: " + clean("§ahola\n  mundo "));
        }
        if (clean("a".repeat(400)).length() != MAX_LEN) {
            fails.add("xcraft_largo");
        }
        if (!tags("Hola #Minecraft y #minecraft #ñandú #a").equals(List.of("minecraft", "ñandú"))) {
            fails.add("xcraft_temas: " + tags("Hola #Minecraft y #minecraft #ñandú #a"));
        }
        if (!mentions("@Steve hola @Alex_2 y @Steve").equals(List.of("Steve", "Alex_2"))) {
            fails.add("xcraft_menciones: " + mentions("@Steve hola @Alex_2 y @Steve"));
        }
        return fails;
    }
}
