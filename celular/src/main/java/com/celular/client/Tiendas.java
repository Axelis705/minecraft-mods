package com.celular.client;

import com.celular.net.TiendaNet;
import com.celular.plat.Ids;
import com.celular.plat.Net;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Lo que el celular sabe de Shopcraft: la lista de tiendas, la que está abierta y la mía (llegan del servidor en JSON). */
public final class Tiendas {
    static List<JsonObject> list = new ArrayList<>();
    static boolean listLoaded;
    /** La tienda que se está viendo (null mientras llega). */
    static JsonObject shop;
    static String shopOwner = "";
    static boolean shopGone;
    /** Mi tienda (objeto vacío = no tengo). */
    static JsonObject mine;
    static boolean mineLoaded;
    /** Cuántas veces llegó mi tienda (para saber que se guardó o que llegó una foto). */
    static int mineVersion;

    private Tiendas() {
    }

    /** Llegó algo del servidor. */
    public static void received(TiendaNet.Datos m) {
        JsonElement el;
        try {
            el = JsonParser.parseString(m.json);
        } catch (Exception e) {
            return;
        }
        switch (m.what) {
            case TiendaNet.Datos.LIST -> {
                List<JsonObject> l = new ArrayList<>();
                if (el.isJsonArray()) {
                    for (JsonElement e : el.getAsJsonArray()) {
                        if (e.isJsonObject()) {
                            l.add(e.getAsJsonObject());
                        }
                    }
                }
                list = l;
                listLoaded = true;
            }
            case TiendaNet.Datos.SHOP -> {
                if (el.isJsonObject()) {
                    JsonObject o = el.getAsJsonObject();
                    if (str(o, "owner").equals(shopOwner) || shopOwner.isEmpty()) {
                        shop = o;
                        shopGone = false;
                    }
                }
            }
            case TiendaNet.Datos.MINE -> {
                mine = el.isJsonObject() ? el.getAsJsonObject() : new JsonObject();
                mineLoaded = true;
                mineVersion++;
                if (mine.has("owner") && str(mine, "owner").equals(shopOwner)) {
                    shop = mine;
                }
            }
            case TiendaNet.Datos.GONE -> {
                shop = null;
                shopGone = true;
            }
            default -> {
            }
        }
    }

    static void askList() {
        Net.toServer(new TiendaNet.Pide(TiendaNet.Pide.LIST));
    }

    static void askMine() {
        Net.toServer(new TiendaNet.Pide(TiendaNet.Pide.MINE));
    }

    static void open(String owner) {
        shopOwner = owner;
        shop = null;
        shopGone = false;
        Net.toServer(new TiendaNet.Pide(TiendaNet.Pide.OPEN, owner, 0));
    }

    static boolean hasMine() {
        return mine != null && mine.has("owner");
    }

    /** Al salir de un mundo. */
    public static void reset() {
        list = new ArrayList<>();
        listLoaded = false;
        shop = null;
        shopOwner = "";
        mine = null;
        mineLoaded = false;
        ICONS.clear();
    }

    // ------------------------------------------------------------------ ayudas

    static String str(JsonObject o, String k) {
        return o != null && o.has(k) && o.get(k).isJsonPrimitive() ? o.get(k).getAsString() : "";
    }

    static int num(JsonObject o, String k, int def) {
        try {
            return o != null && o.has(k) && o.get(k).isJsonPrimitive() ? o.get(k).getAsInt() : def;
        } catch (Exception e) {
            return def;
        }
    }

    static long lng(JsonObject o, String k) {
        try {
            return o != null && o.has(k) && o.get(k).isJsonPrimitive() ? o.get(k).getAsLong() : 0;
        } catch (Exception e) {
            return 0;
        }
    }

    static float flt(JsonObject o, String k) {
        try {
            return o != null && o.has(k) && o.get(k).isJsonPrimitive() ? o.get(k).getAsFloat() : 0;
        } catch (Exception e) {
            return 0;
        }
    }

    static boolean bool(JsonObject o, String k, boolean def) {
        try {
            return o != null && o.has(k) && o.get(k).isJsonPrimitive() ? o.get(k).getAsBoolean() : def;
        } catch (Exception e) {
            return def;
        }
    }

    static JsonArray arr(JsonObject o, String k) {
        return o != null && o.has(k) && o.get(k).isJsonArray() ? o.getAsJsonArray(k) : new JsonArray();
    }

    static JsonObject obj(JsonObject o, String k) {
        return o != null && o.has(k) && o.get(k).isJsonObject() ? o.getAsJsonObject(k) : null;
    }

    private static final Map<String, ItemStack> ICONS = new HashMap<>();

    /** El objeto con ese nombre ("minecraft:diamond") para dibujarlo; una barrera si no existe en este juego. */
    static ItemStack stack(String id) {
        return ICONS.computeIfAbsent(id, k -> {
            try {
                String[] p = k.split(":", 2);
                Item it = p.length == 2 ? ForgeRegistries.ITEMS.getValue(Ids.rl(p[0], p[1])) : null;
                return it == null || it == Items.AIR ? new ItemStack(Items.BARRIER) : new ItemStack(it);
            } catch (Exception e) {
                return new ItemStack(Items.BARRIER);
            }
        });
    }

    static String itemId(Item it) {
        var k = ForgeRegistries.ITEMS.getKey(it);
        return k == null ? "" : k.toString();
    }

    /** Distancia en bloques hasta la tienda (-1 si no tiene lugar o está en otra dimensión). */
    static int distance(JsonObject shop) {
        JsonObject loc = obj(shop, "loc");
        Minecraft mc = Minecraft.getInstance();
        if (loc == null || mc.player == null || !str(loc, "dim").equals(CompassApp.currentDim())) {
            return -1;
        }
        double dx = num(loc, "x", 0) + 0.5 - mc.player.getX(), dz = num(loc, "z", 0) + 0.5 - mc.player.getZ();
        return (int) Math.round(Math.sqrt(dx * dx + dz * dz));
    }
}
