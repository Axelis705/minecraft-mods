package com.celular.mobdex;

import com.celular.Celular;
import com.celular.net.CelularNet;
import com.celular.net.MobdexNet;
import com.celular.plat.Ids;
import com.celular.plat.Net;
import com.celular.plat.Plat;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * La Mobdex: cada criatura que fotografías con la cámara del celular queda registrada con su número (también las de otros mods). Cada
 * 10 % de la Mobdex se abre un regalo. Se guarda por jugador en {@code world/celular/mobdex.json}.
 */
public final class Mobdex {
    /** Criaturas "misceláneas" de Minecraft que sí cuentan (las demás de esa categoría son flechas, barcos, etc.). */
    private static final Set<String> EXTRA = Set.of("minecraft:villager", "minecraft:iron_golem", "minecraft:snow_golem", "minecraft:wandering_trader");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static MinecraftServer loadedFor;
    private static JsonObject data = new JsonObject();
    private static List<String> dex;

    private Mobdex() {
    }

    /**
     * La lista numerada (igual en el servidor y en el celular): primero las de Minecraft en el orden del juego, luego las de cada mod
     * (por nombre del mod).
     */
    public static List<String> dex() {
        if (dex != null) {
            return dex;
        }
        List<String> vanilla = new ArrayList<>(), mods = new ArrayList<>();
        for (EntityType<?> t : ForgeRegistries.ENTITY_TYPES.getValues()) {
            ResourceLocation k = ForgeRegistries.ENTITY_TYPES.getKey(t);
            if (k == null) {
                continue;
            }
            String id = k.toString();
            if (id.equals("minecraft:player") || t.getCategory() == MobCategory.MISC && !EXTRA.contains(id)) {
                continue;
            }
            (k.getNamespace().equals("minecraft") ? vanilla : mods).add(id);
        }
        mods.sort(Comparator.comparing((String s) -> s.substring(0, s.indexOf(':'))));
        List<String> all = new ArrayList<>(vanilla);
        all.addAll(mods);
        dex = all;
        return dex;
    }

    public static int number(String id) {
        return dex().indexOf(id) + 1;
    }

    // ================================================================== archivos

    private static Path file(MinecraftServer s) {
        return s.getWorldPath(LevelResource.ROOT).resolve("celular").resolve("mobdex.json");
    }

    private static void ensure(MinecraftServer s) {
        if (loadedFor == s) {
            return;
        }
        loadedFor = s;
        data = new JsonObject();
        try {
            if (Files.exists(file(s))) {
                data = JsonParser.parseString(Files.readString(file(s), StandardCharsets.UTF_8)).getAsJsonObject();
            }
        } catch (Exception e) {
            Celular.LOGGER.error("No se pudo leer la Mobdex", e);
        }
    }

    private static void save(MinecraftServer s) {
        try {
            Files.createDirectories(file(s).getParent());
            Path tmp = file(s).resolveSibling("mobdex.json.tmp");
            Files.writeString(tmp, GSON.toJson(data), StandardCharsets.UTF_8);
            Files.move(tmp, file(s), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            Celular.LOGGER.error("No se pudo guardar la Mobdex", e);
        }
    }

    private static JsonObject of(UUID id) {
        String k = id.toString();
        if (!data.has(k)) {
            JsonObject o = new JsonObject();
            o.add("caught", new JsonObject());
            o.add("gifts", new JsonArray());
            data.add(k, o);
        }
        return data.getAsJsonObject(k);
    }

    // ================================================================== regalos

    /** Cuántas criaturas hacen falta para el regalo {@code k} (1 a 10: cada 10 %). */
    public static int threshold(int k, int total) {
        return Math.max(1, (int) Math.ceil(total * k / 10.0));
    }

    /** Lo que trae cada regalo (cada vez mejor). */
    public static List<ItemStack> giftItems(int k) {
        return gift(k);
    }

    static List<ItemStack> gift(int k) {
        List<ItemStack> l = new ArrayList<>();
        switch (k) {
            case 1 -> {
                add(l, "minecraft:emerald", 8);
                add(l, "minecraft:bread", 8);
            }
            case 2 -> {
                add(l, "minecraft:emerald", 16);
                add(l, "minecraft:spyglass", 1);
            }
            case 3 -> {
                add(l, "minecraft:diamond", 3);
                add(l, "minecraft:name_tag", 2);
            }
            case 4 -> {
                add(l, "minecraft:golden_apple", 3);
                add(l, "minecraft:saddle", 1);
            }
            case 5 -> {
                add(l, "minecraft:diamond", 6);
                add(l, "minecraft:lead", 4);
            }
            case 6 -> {
                add(l, "minecraft:experience_bottle", 24);
                add(l, "minecraft:name_tag", 3);
            }
            case 7 -> {
                add(l, "minecraft:diamond", 10);
                add(l, "minecraft:golden_carrot", 16);
            }
            case 8 -> {
                add(l, "minecraft:enchanted_golden_apple", 1);
                add(l, "minecraft:emerald_block", 4);
            }
            case 9 -> {
                add(l, "minecraft:totem_of_undying", 1);
                add(l, "minecraft:diamond_block", 2);
            }
            default -> {
                add(l, "minecraft:nether_star", 1);
                add(l, "minecraft:enchanted_golden_apple", 2);
                add(l, "minecraft:netherite_ingot", 1);
            }
        }
        return l;
    }

    private static void add(List<ItemStack> l, String id, int n) {
        String[] p = id.split(":");
        Item it = ForgeRegistries.ITEMS.getValue(Ids.rl(p[0], p[1]));
        if (it != null) {
            l.add(new ItemStack(it, n));
        }
    }

    // ================================================================== pedidos

    public static void handle(MobdexNet.Pide m, ServerPlayer p) {
        MinecraftServer s = Plat.server(p);
        if (p == null || s == null) {
            return;
        }
        ensure(s);
        switch (m.what) {
            case MobdexNet.Pide.CAPTURE -> capture(s, p, m.text, (int) m.n);
            case MobdexNet.Pide.GIFT -> openGift(s, p, (int) m.n);
            default -> {
            }
        }
        send(p);
    }

    private static void capture(MinecraftServer s, ServerPlayer p, String type, int entityId) {
        if (number(type) <= 0) {
            return;
        }
        Entity e = p.level().getEntity(entityId);
        // de verdad está ahí: el mismo tipo, cerca y a la vista
        if (e == null || !type.equals(String.valueOf(ForgeRegistries.ENTITY_TYPES.getKey(e.getType()))) || e.distanceTo(p) > 64
                || e instanceof LivingEntity le && !p.hasLineOfSight(le) && e.distanceTo(p) > 6) {
            return;
        }
        JsonObject me = of(p.getUUID());
        JsonObject caught = me.getAsJsonObject("caught");
        if (caught.has(type)) {
            return;
        }
        caught.addProperty(type, System.currentTimeMillis());
        save(s);
        Net.toPlayer(p, new CelularNet.Notify(CelularNet.Notify.MOBDEX, String.format("%03d", number(type)) + "|" + type, "celular.mobdex.new"));
        int n = caught.size(), total = dex().size();
        for (int k = 1; k <= 10; k++) {
            if (n == threshold(k, total)) {
                Net.toPlayer(p, new CelularNet.Notify(CelularNet.Notify.MOBDEX, String.valueOf(k * 10), "celular.mobdex.gift_ready"));
            }
        }
    }

    private static void openGift(MinecraftServer s, ServerPlayer p, int k) {
        JsonObject me = of(p.getUUID());
        JsonArray gifts = me.getAsJsonArray("gifts");
        for (JsonElement e : gifts) {
            if (e.getAsInt() == k) {
                return;
            }
        }
        if (k < 1 || k > 10 || me.getAsJsonObject("caught").size() < threshold(k, dex().size())) {
            return;
        }
        gifts.add(k);
        save(s);
        for (ItemStack st : gift(k)) {
            if (!p.getInventory().add(st)) {
                net.minecraft.world.entity.item.ItemEntity it = new net.minecraft.world.entity.item.ItemEntity(p.level(), p.getX(), p.getY() + 0.5,
                        p.getZ(), st);
                p.level().addFreshEntity(it);
            }
        }
        Net.toPlayer(p, new CelularNet.Notify(CelularNet.Notify.MOBDEX, String.valueOf(k * 10), "celular.mobdex.gift_opened"));
    }

    public static void send(ServerPlayer p) {
        MinecraftServer s = Plat.server(p);
        ensure(s);
        JsonObject me = of(p.getUUID()).deepCopy();
        me.addProperty("total", dex().size());
        Net.toPlayer(p, new MobdexNet.Datos(me.toString()));
    }

    /** Para la prueba automática: registra una criatura sin foto. */
    public static void forceCapture(ServerPlayer p, String type) {
        MinecraftServer s = Plat.server(p);
        ensure(s);
        of(p.getUUID()).getAsJsonObject("caught").addProperty(type, System.currentTimeMillis());
        save(s);
        send(p);
    }

    public static Map<String, Integer> numbers() {
        Map<String, Integer> m = new HashMap<>();
        List<String> d = dex();
        for (int i = 0; i < d.size(); i++) {
            m.put(d.get(i), i + 1);
        }
        return m;
    }
}
