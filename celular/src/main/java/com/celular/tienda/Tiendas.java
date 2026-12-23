package com.celular.tienda;

import com.celular.Celular;
import com.celular.net.CelularNet;
import com.celular.net.TiendaNet;
import com.celular.plat.Ids;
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
import net.minecraftforge.registries.ForgeRegistries;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Shopcraft en el servidor: el catálogo de tiendas de los jugadores. Cada jugador puede tener una tienda con nombre, frase, descripción,
 * guía, categoría, color, ubicación, logo, portada, fotos, productos con su precio en trueque (una cosa por otra) y reseñas con
 * estrellas. Aquí no se compra nada: la app solo muestra las tiendas y cómo llegar; la compra se hace en persona.
 * <p>
 * Se guarda en {@code world/celular/tiendas/tiendas.json} y una foto {@code <número>.jpg} por imagen. Los números de las fotos de las
 * tiendas son negativos para no chocar con los de Instacraft (el cliente las pide con el mismo mensaje).
 */
public final class Tiendas {
    public static final int MAX_SHOPS = 300;
    public static final int MAX_PRODUCTS = 36;
    public static final int MAX_GALLERY = 8;
    public static final int MAX_REVIEWS = 60;
    public static final int CATEGORIES = 10;
    public static final int COLORS = 8;
    /** Ranuras de foto al subir: logo, portada o una más en la galería. */
    public static final int SLOT_LOGO = 0, SLOT_COVER = 1, SLOT_GALLERY = 2;
    /** Largo máximo de cada texto. */
    public static final int L_TITLE = 32, L_SLOGAN = 60, L_DESC = 500, L_GUIDE = 500, L_NOTE = 40, L_REVIEW = 160;
    private static final long SAVE_COOLDOWN_MS = 1500;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static MinecraftServer loadedFor;
    /** Las tiendas, por el UUID del dueño (en el orden en que se crearon). */
    private static Map<String, JsonObject> shops = new LinkedHashMap<>();
    private static final Map<UUID, Upload> UPLOADS = new HashMap<>();
    private static final Map<UUID, Long> LAST_SAVE = new HashMap<>();
    private static long lastPhotoId;

    private static final class Upload {
        int session, total, next, slot;
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    }

    private Tiendas() {
    }

    // ================================================================== archivos

    private static Path dir(MinecraftServer s) {
        return s.getWorldPath(LevelResource.ROOT).resolve("celular").resolve("tiendas");
    }

    private static void ensure(MinecraftServer s) {
        if (loadedFor == s) {
            return;
        }
        loadedFor = s;
        shops = new LinkedHashMap<>();
        UPLOADS.clear();
        LAST_SAVE.clear();
        Path f = dir(s).resolve("tiendas.json");
        if (Files.exists(f)) {
            try {
                JsonArray arr = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonArray();
                for (JsonElement el : arr) {
                    JsonObject o = el.getAsJsonObject();
                    if (o.has("owner")) {
                        shops.put(o.get("owner").getAsString(), o);
                    }
                }
            } catch (Exception ex) {
                Celular.LOGGER.error("No se pudieron leer las tiendas", ex);
            }
        }
    }

    private static void save(MinecraftServer s) {
        try {
            Files.createDirectories(dir(s));
            JsonArray arr = new JsonArray();
            for (JsonObject o : shops.values()) {
                arr.add(o);
            }
            Path tmp = dir(s).resolve("tiendas.json.tmp");
            Files.writeString(tmp, GSON.toJson(arr), StandardCharsets.UTF_8);
            Files.move(tmp, dir(s).resolve("tiendas.json"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            Celular.LOGGER.error("No se pudieron guardar las tiendas", ex);
        }
    }

    private static Path photo(MinecraftServer s, long id) {
        return dir(s).resolve(Math.abs(id) + ".jpg");
    }

    private static long newPhotoId() {
        long id = -Math.max(System.currentTimeMillis(), lastPhotoId + 1);
        lastPhotoId = -id;
        return id;
    }

    // ================================================================== ayudas de JSON

    private static String str(JsonObject o, String k, String def) {
        return o != null && o.has(k) && o.get(k).isJsonPrimitive() ? o.get(k).getAsString() : def;
    }

    private static int num(JsonObject o, String k, int def) {
        try {
            return o != null && o.has(k) && o.get(k).isJsonPrimitive() ? o.get(k).getAsInt() : def;
        } catch (Exception e) {
            return def;
        }
    }

    private static long lng(JsonObject o, String k, long def) {
        try {
            return o != null && o.has(k) && o.get(k).isJsonPrimitive() ? o.get(k).getAsLong() : def;
        } catch (Exception e) {
            return def;
        }
    }

    private static boolean bool(JsonObject o, String k, boolean def) {
        try {
            return o != null && o.has(k) && o.get(k).isJsonPrimitive() ? o.get(k).getAsBoolean() : def;
        } catch (Exception e) {
            return def;
        }
    }

    private static JsonArray arr(JsonObject o, String k) {
        return o != null && o.has(k) && o.get(k).isJsonArray() ? o.getAsJsonArray(k) : new JsonArray();
    }

    /** Texto limpio: sin códigos de color, sin tabuladores; respeta saltos de línea solo si {@code lines}. */
    public static String clean(String t, int max, boolean lines) {
        if (t == null) {
            return "";
        }
        String c = t.replaceAll("§.?", "").replace("\t", " ").replace("\r", "");
        if (!lines) {
            c = c.replace("\n", " ");
        } else {
            c = c.replaceAll("\n{3,}", "\n\n");
        }
        c = c.replaceAll(" {2,}", " ").trim();
        return c.length() > max ? c.substring(0, max).trim() : c;
    }

    /** ¿Existe ese objeto en el juego? (los de otros mods también cuentan). */
    public static boolean itemExists(String id) {
        if (id == null || id.isEmpty() || !id.contains(":") || id.length() > 100) {
            return false;
        }
        try {
            String[] p = id.split(":", 2);
            return ForgeRegistries.ITEMS.containsKey(Ids.rl(p[0], p[1])) && !"minecraft:air".equals(id);
        } catch (Exception e) {
            return false;
        }
    }

    private static String dimOf(ServerPlayer p) {
        String k = p.level().dimension().toString();
        int a = k.lastIndexOf(" / "), b = k.lastIndexOf(']');
        return a >= 0 && b > a ? k.substring(a + 3, b) : k;
    }

    private static float stars(JsonObject shop) {
        JsonArray r = arr(shop, "reviews");
        if (r.isEmpty()) {
            return 0;
        }
        float t = 0;
        for (JsonElement e : r) {
            t += num(e.getAsJsonObject(), "stars", 0);
        }
        return t / r.size();
    }

    // ================================================================== lo que se manda al cliente

    /** Resumen para la lista (sin descripción, guía ni reseñas). */
    private static JsonObject summary(JsonObject s) {
        JsonObject o = new JsonObject();
        for (String k : new String[]{"owner", "ownerName", "title", "slogan"}) {
            o.addProperty(k, str(s, k, ""));
        }
        o.addProperty("cat", num(s, "cat", 0));
        o.addProperty("color", num(s, "color", 0));
        o.addProperty("open", bool(s, "open", true));
        o.addProperty("logo", lng(s, "logo", 0));
        o.addProperty("cover", lng(s, "cover", 0));
        o.addProperty("stars", stars(s));
        o.addProperty("reviews", arr(s, "reviews").size());
        o.addProperty("views", num(s, "views", 0));
        o.addProperty("updated", lng(s, "updated", 0));
        o.addProperty("created", lng(s, "created", 0));
        if (s.has("loc")) {
            o.add("loc", s.get("loc"));
        }
        JsonArray prods = arr(s, "products");
        o.addProperty("productCount", prods.size());
        JsonArray items = new JsonArray();
        StringBuilder search = new StringBuilder();
        for (JsonElement e : prods) {
            JsonObject p = e.getAsJsonObject();
            if (items.size() < 5) {
                items.add(str(p, "item", ""));
            }
            search.append(' ').append(str(p, "item", "")).append(' ').append(str(p, "note", ""));
        }
        o.add("items", items);
        o.addProperty("search", search.toString().toLowerCase(java.util.Locale.ROOT));
        return o;
    }

    /** Todo de una tienda (para la página de la tienda o para editar la propia). */
    private static JsonObject full(JsonObject s, ServerPlayer viewer) {
        JsonObject o = summary(s);
        o.addProperty("desc", str(s, "desc", ""));
        o.addProperty("guide", str(s, "guide", ""));
        o.add("gallery", arr(s, "gallery"));
        o.add("products", arr(s, "products"));
        JsonArray reviews = arr(s, "reviews");
        JsonArray last = new JsonArray();
        for (int i = reviews.size() - 1; i >= 0 && last.size() < 30; i--) {
            last.add(reviews.get(i));
        }
        o.add("reviewList", last);
        String me = viewer.getUUID().toString();
        o.addProperty("mine", me.equals(str(s, "owner", "")));
        o.addProperty("canDelete", me.equals(str(s, "owner", "")) || Plat.isOp(viewer));
        for (JsonElement e : reviews) {
            if (me.equals(str(e.getAsJsonObject(), "who", ""))) {
                o.add("myReview", e);
            }
        }
        return o;
    }

    private static void send(ServerPlayer p, int what, JsonElement json) {
        Net.toPlayer(p, new TiendaNet.Datos(what, json == null ? "{}" : json.toString()));
    }

    private static void toast(ServerPlayer p, String key, String who) {
        Net.toPlayer(p, new CelularNet.Notify(CelularNet.Notify.SHOP, who == null ? "" : who, key));
    }

    // ================================================================== pedidos del cliente

    public static void handle(TiendaNet.Pide m, ServerPlayer p) {
        MinecraftServer s = Plat.server(p);
        if (p == null || s == null) {
            return;
        }
        ensure(s);
        switch (m.what) {
            case TiendaNet.Pide.LIST -> sendList(p);
            case TiendaNet.Pide.OPEN -> open(p, m.text);
            case TiendaNet.Pide.MINE -> sendMine(p);
            case TiendaNet.Pide.SAVE -> saveMine(s, p, m.text);
            case TiendaNet.Pide.HERE -> here(s, p);
            case TiendaNet.Pide.DELETE -> delete(s, p, m.text);
            case TiendaNet.Pide.REVIEW -> review(s, p, m.text, (int) m.n);
            case TiendaNet.Pide.DEL_PHOTO -> deletePhoto(s, p, m.n);
            case TiendaNet.Pide.UNREVIEW -> unreview(s, p, m.text);
            default -> {
            }
        }
    }

    public static void sendList(ServerPlayer p) {
        JsonArray out = new JsonArray();
        for (JsonObject o : shops.values()) {
            out.add(summary(o));
        }
        send(p, TiendaNet.Datos.LIST, out);
    }

    private static void open(ServerPlayer p, String owner) {
        JsonObject s = shops.get(owner);
        if (s == null) {
            send(p, TiendaNet.Datos.GONE, null);
            return;
        }
        if (!p.getUUID().toString().equals(owner)) {
            s.addProperty("views", num(s, "views", 0) + 1);
        }
        send(p, TiendaNet.Datos.SHOP, full(s, p));
    }

    private static void sendMine(ServerPlayer p) {
        JsonObject s = shops.get(p.getUUID().toString());
        send(p, TiendaNet.Datos.MINE, s == null ? new JsonObject() : full(s, p));
    }

    /** Crea o cambia la tienda del jugador con lo que mandó (se limpia todo: nada se guarda tal cual llega). */
    static String saveMine(MinecraftServer srv, ServerPlayer p, String json) {
        UUID me = p.getUUID();
        Long last = LAST_SAVE.get(me);
        long now = System.currentTimeMillis();
        if (last != null && now - last < SAVE_COOLDOWN_MS) {
            toast(p, "celular.shop.wait", "");
            return "espera";
        }
        JsonObject in;
        try {
            in = JsonParser.parseString(json).getAsJsonObject();
        } catch (Exception e) {
            return "json";
        }
        String id = me.toString();
        JsonObject s = shops.get(id);
        if (s == null) {
            if (shops.size() >= MAX_SHOPS) {
                toast(p, "celular.shop.full", "");
                return "lleno";
            }
            s = new JsonObject();
            s.addProperty("owner", id);
            s.addProperty("created", now);
            s.addProperty("open", true);
        }
        String title = clean(str(in, "title", ""), L_TITLE, false);
        if (title.isEmpty()) {
            toast(p, "celular.shop.need_name", "");
            return "nombre";
        }
        s.addProperty("ownerName", p.getScoreboardName());
        s.addProperty("title", title);
        s.addProperty("slogan", clean(str(in, "slogan", ""), L_SLOGAN, false));
        s.addProperty("desc", clean(str(in, "desc", ""), L_DESC, true));
        s.addProperty("guide", clean(str(in, "guide", ""), L_GUIDE, true));
        s.addProperty("cat", Math.floorMod(num(in, "cat", 0), CATEGORIES));
        s.addProperty("color", Math.floorMod(num(in, "color", 0), COLORS));
        s.addProperty("open", bool(in, "open", true));
        JsonArray prods = new JsonArray();
        for (JsonElement e : arr(in, "products")) {
            if (prods.size() >= MAX_PRODUCTS || !e.isJsonObject()) {
                break;
            }
            JsonObject q = e.getAsJsonObject();
            String item = str(q, "item", ""), price = str(q, "price", "");
            if (!itemExists(item) || !itemExists(price)) {
                continue;
            }
            JsonObject r = new JsonObject();
            r.addProperty("item", item);
            r.addProperty("n", Math.max(1, Math.min(9999, num(q, "n", 1))));
            r.addProperty("price", price);
            r.addProperty("pn", Math.max(1, Math.min(9999, num(q, "pn", 1))));
            r.addProperty("note", clean(str(q, "note", ""), L_NOTE, false));
            r.addProperty("out", bool(q, "out", false));
            prods.add(r);
        }
        s.add("products", prods);
        s.addProperty("updated", now);
        boolean isNew = !shops.containsKey(id);
        shops.put(id, s);
        save(srv);
        LAST_SAVE.put(me, now);
        toast(p, isNew ? "celular.shop.created" : "celular.shop.saved", title);
        sendMine(p);
        if (isNew) {
            com.celular.xcraft.Xcraft.news(srv, "minecraft:emerald", false, "celular.xcraft.n.shop", p.getScoreboardName(), title);
            for (ServerPlayer o : srv.getPlayerList().getPlayers()) {
                if (o != p) {
                    toast(o, "celular.shop.new_shop", p.getScoreboardName() + "|" + title);
                }
            }
        }
        return "ok";
    }

    /** La tienda queda donde está parado su dueño. */
    private static void here(MinecraftServer srv, ServerPlayer p) {
        JsonObject s = shops.get(p.getUUID().toString());
        if (s == null) {
            toast(p, "celular.shop.need_shop", "");
            return;
        }
        JsonObject loc = new JsonObject();
        loc.addProperty("dim", dimOf(p));
        loc.addProperty("x", (int) Math.floor(p.getX()));
        loc.addProperty("y", (int) Math.floor(p.getY()));
        loc.addProperty("z", (int) Math.floor(p.getZ()));
        s.add("loc", loc);
        save(srv);
        toast(p, "celular.shop.located", "");
        sendMine(p);
    }

    private static void delete(MinecraftServer srv, ServerPlayer p, String owner) {
        String id = owner == null || owner.isEmpty() ? p.getUUID().toString() : owner;
        if (!id.equals(p.getUUID().toString()) && !Plat.isOp(p)) {
            return;
        }
        JsonObject s = shops.remove(id);
        if (s == null) {
            return;
        }
        deletePhotos(srv, s);
        save(srv);
        toast(p, "celular.shop.deleted", str(s, "title", ""));
        sendMine(p);
        sendList(p);
    }

    private static void deletePhotos(MinecraftServer srv, JsonObject s) {
        List<Long> ids = new ArrayList<>();
        ids.add(lng(s, "logo", 0));
        ids.add(lng(s, "cover", 0));
        for (JsonElement e : arr(s, "gallery")) {
            ids.add(e.getAsLong());
        }
        for (long id : ids) {
            if (id != 0) {
                try {
                    Files.deleteIfExists(photo(srv, id));
                } catch (IOException ignored) {
                }
            }
        }
    }

    private static void review(MinecraftServer srv, ServerPlayer p, String json, int unused) {
        JsonObject in;
        try {
            in = JsonParser.parseString(json).getAsJsonObject();
        } catch (Exception e) {
            return;
        }
        String owner = str(in, "owner", "");
        JsonObject s = shops.get(owner);
        String me = p.getUUID().toString();
        if (s == null || owner.equals(me)) {
            return;
        }
        int stars = Math.max(1, Math.min(5, num(in, "stars", 5)));
        JsonArray reviews = arr(s, "reviews");
        JsonArray kept = new JsonArray();
        boolean had = false;
        for (JsonElement e : reviews) {
            if (me.equals(str(e.getAsJsonObject(), "who", ""))) {
                had = true;
            } else {
                kept.add(e);
            }
        }
        JsonObject r = new JsonObject();
        r.addProperty("who", me);
        r.addProperty("name", p.getScoreboardName());
        r.addProperty("stars", stars);
        r.addProperty("text", clean(str(in, "text", ""), L_REVIEW, false));
        r.addProperty("time", System.currentTimeMillis());
        kept.add(r);
        while (kept.size() > MAX_REVIEWS) {
            kept.remove(0);
        }
        s.add("reviews", kept);
        save(srv);
        toast(p, "celular.shop.reviewed", "");
        send(p, TiendaNet.Datos.SHOP, full(s, p));
        if (!had) {
            ServerPlayer o = srv.getPlayerList().getPlayer(UUID.fromString(owner));
            if (o != null) {
                toast(o, "celular.shop.got_review", p.getScoreboardName() + "|" + stars);
            }
        }
    }

    private static void unreview(MinecraftServer srv, ServerPlayer p, String owner) {
        JsonObject s = shops.get(owner);
        if (s == null) {
            return;
        }
        String me = p.getUUID().toString();
        JsonArray kept = new JsonArray();
        for (JsonElement e : arr(s, "reviews")) {
            if (!me.equals(str(e.getAsJsonObject(), "who", ""))) {
                kept.add(e);
            }
        }
        s.add("reviews", kept);
        save(srv);
        send(p, TiendaNet.Datos.SHOP, full(s, p));
    }

    private static void deletePhoto(MinecraftServer srv, ServerPlayer p, long id) {
        JsonObject s = shops.get(p.getUUID().toString());
        if (s == null || id == 0) {
            return;
        }
        boolean found = false;
        if (lng(s, "logo", 0) == id) {
            s.remove("logo");
            found = true;
        }
        if (lng(s, "cover", 0) == id) {
            s.remove("cover");
            found = true;
        }
        JsonArray g = new JsonArray();
        for (JsonElement e : arr(s, "gallery")) {
            if (e.getAsLong() == id) {
                found = true;
            } else {
                g.add(e);
            }
        }
        s.add("gallery", g);
        if (found) {
            try {
                Files.deleteIfExists(photo(srv, id));
            } catch (IOException ignored) {
            }
            save(srv);
        }
        sendMine(p);
    }

    // ================================================================== fotos

    public static void upload(ServerPlayer p, TiendaNet.Subir m) {
        MinecraftServer srv = Plat.server(p);
        if (p == null || srv == null) {
            return;
        }
        ensure(srv);
        UUID me = p.getUUID();
        JsonObject s = shops.get(me.toString());
        if (s == null) {
            toast(p, "celular.shop.need_shop", "");
            return;
        }
        if (m.index == 0) {
            if (m.total < 1 || m.total > CelularNet.MAX_PHOTO / CelularNet.CHUNK + 1 || m.slot < 0 || m.slot > SLOT_GALLERY) {
                return;
            }
            if (m.slot == SLOT_GALLERY && arr(s, "gallery").size() >= MAX_GALLERY) {
                toast(p, "celular.shop.gallery_full", "");
                return;
            }
            Upload u = new Upload();
            u.session = m.session;
            u.total = m.total;
            u.slot = m.slot;
            UPLOADS.put(me, u);
        }
        Upload u = UPLOADS.get(me);
        if (u == null || u.session != m.session || u.next != m.index) {
            return;
        }
        u.bytes.write(m.data, 0, m.data.length);
        u.next++;
        if (u.bytes.size() > CelularNet.MAX_PHOTO) {
            UPLOADS.remove(me);
            toast(p, "celular.insta.too_big", "");
            return;
        }
        if (u.next < u.total) {
            return;
        }
        UPLOADS.remove(me);
        byte[] img = u.bytes.toByteArray();
        if (img.length < 4 || (img[0] & 255) != 0xFF || (img[1] & 255) != 0xD8) {
            toast(p, "celular.insta.bad_photo", "");
            return;
        }
        if (!putPhoto(srv, s, u.slot, img)) {
            toast(p, "celular.insta.bad_photo", "");
            return;
        }
        save(srv);
        toast(p, "celular.shop.photo_ok", "");
        sendMine(p);
    }

    /** Guarda la foto en su ranura (la vieja del logo o la portada se borra). */
    private static boolean putPhoto(MinecraftServer srv, JsonObject s, int slot, byte[] img) {
        long id = newPhotoId();
        try {
            Files.createDirectories(dir(srv));
            Files.write(photo(srv, id), img);
        } catch (IOException ex) {
            Celular.LOGGER.error("No se pudo guardar la foto de la tienda", ex);
            return false;
        }
        if (slot == SLOT_GALLERY) {
            JsonArray g = arr(s, "gallery");
            g.add(id);
            s.add("gallery", g);
        } else {
            String k = slot == SLOT_LOGO ? "logo" : "cover";
            long old = lng(s, k, 0);
            if (old != 0) {
                try {
                    Files.deleteIfExists(photo(srv, old));
                } catch (IOException ignored) {
                }
            }
            s.addProperty(k, id);
        }
        return true;
    }

    /** Manda una foto de una tienda (las de Instacraft tienen números positivos; las de las tiendas, negativos). */
    public static void sendImage(ServerPlayer p, long id) {
        MinecraftServer srv = Plat.server(p);
        if (p == null || srv == null || id >= 0) {
            return;
        }
        ensure(srv);
        try {
            Path f = photo(srv, id);
            if (Files.exists(f) && Files.size(f) <= CelularNet.MAX_PHOTO) {
                Net.toPlayer(p, new CelularNet.Img(id, Files.readAllBytes(f)));
            }
        } catch (IOException ex) {
            Celular.LOGGER.warn("No se pudo leer la foto de tienda {}", id, ex);
        }
    }

    public static void logout(UUID id) {
        UPLOADS.remove(id);
    }

    // ================================================================== comandos

    public static int count(MinecraftServer s) {
        ensure(s);
        return shops.size();
    }

    public static int clearOwner(MinecraftServer s, String name) {
        ensure(s);
        int n = 0;
        for (String k : new ArrayList<>(shops.keySet())) {
            JsonObject o = shops.get(k);
            if (str(o, "ownerName", "").equalsIgnoreCase(name)) {
                deletePhotos(s, o);
                shops.remove(k);
                n++;
            }
        }
        if (n > 0) {
            save(s);
        }
        return n;
    }

    /**
     * Tiendas de ejemplo (para ver la app sin amigos y para la prueba automática). Sus dueños son jugadores de mentira; si ya existen,
     * se reemplazan. Devuelve cuántas puso.
     */
    public static int examples(MinecraftServer srv, double x, double y, double z, String dim) {
        ensure(srv);
        int k = 0;
        for (Ejemplos.Demo d : Ejemplos.DEMOS) {
            String id = d.owner().toString();
            JsonObject old = shops.remove(id);
            if (old != null) {
                deletePhotos(srv, old);
            }
            JsonObject s = new JsonObject();
            s.addProperty("owner", id);
            s.addProperty("ownerName", d.ownerName());
            s.addProperty("title", d.title());
            s.addProperty("slogan", d.slogan());
            s.addProperty("desc", d.desc());
            s.addProperty("guide", d.guide());
            s.addProperty("cat", d.cat());
            s.addProperty("color", d.color());
            s.addProperty("open", d.open());
            long now = System.currentTimeMillis();
            s.addProperty("created", now - (k + 1) * 3_600_000L);
            s.addProperty("updated", now - k * 600_000L);
            s.addProperty("views", 12 + k * 17);
            JsonObject loc = new JsonObject();
            loc.addProperty("dim", dim);
            loc.addProperty("x", (int) x + d.dx());
            loc.addProperty("y", (int) y);
            loc.addProperty("z", (int) z + d.dz());
            s.add("loc", loc);
            JsonArray prods = new JsonArray();
            for (String[] pr : d.products()) {
                JsonObject r = new JsonObject();
                r.addProperty("item", pr[0]);
                r.addProperty("n", Integer.parseInt(pr[1]));
                r.addProperty("price", pr[2]);
                r.addProperty("pn", Integer.parseInt(pr[3]));
                r.addProperty("note", pr.length > 4 ? pr[4] : "");
                r.addProperty("out", pr.length > 5 && "agotado".equals(pr[5]));
                if (itemExists(pr[0]) && itemExists(pr[2])) {
                    prods.add(r);
                }
            }
            s.add("products", prods);
            JsonArray revs = new JsonArray();
            for (int i = 0; i < d.reviews().length; i++) {
                String[] rv = d.reviews()[i];
                JsonObject r = new JsonObject();
                r.addProperty("who", UUID.nameUUIDFromBytes(("rev" + k + i).getBytes(StandardCharsets.UTF_8)).toString());
                r.addProperty("name", rv[0]);
                r.addProperty("stars", Integer.parseInt(rv[1]));
                r.addProperty("text", rv[2]);
                r.addProperty("time", now - (i + 1) * 5_400_000L);
                revs.add(r);
            }
            s.add("reviews", revs);
            putPhoto(srv, s, SLOT_LOGO, Ejemplos.logo(k));
            putPhoto(srv, s, SLOT_COVER, Ejemplos.cover(k));
            for (int i = 0; i < 3; i++) {
                putPhoto(srv, s, SLOT_GALLERY, Ejemplos.gallery(k, i));
            }
            shops.put(id, s);
            k++;
        }
        save(srv);
        return k;
    }

    /** Comprobaciones del servidor (las corre "/celular prueba"). Devuelve cuántas fallaron. */
    public static int selfTest(java.util.function.Consumer<String> log) {
        int bad = 0;
        bad += check(log, "tienda_limpiar", clean("  Hola§c   mundo\n\nlargo ", 32, false).equals("Hola mundo largo"));
        bad += check(log, "tienda_limite", clean("x".repeat(80), L_TITLE, false).length() == L_TITLE);
        bad += check(log, "tienda_lineas", clean("a\n\n\n\nb", 50, true).equals("a\n\nb"));
        bad += check(log, "tienda_objetos", itemExists("minecraft:diamond") && !itemExists("minecraft:no_existe") && !itemExists("minecraft:air")
                && !itemExists("nada"));
        return bad;
    }

    private static int check(java.util.function.Consumer<String> log, String name, boolean ok) {
        log.accept(name + (ok ? " OK" : " FALLO"));
        return ok ? 0 : 1;
    }
}
