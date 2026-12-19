package com.celular.client;

import com.celular.mobdex.Mobdex;
import com.celular.net.MobdexNet;
import com.celular.plat.Net;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;

/** Lo que el celular sabe de la Mobdex: qué criaturas ya fotografié, a cuál apunta la cámara y dónde guardo las fotos. */
public final class MobdexDex {
    static JsonObject data;
    static int version;

    private MobdexDex() {
    }

    public static void received(MobdexNet.Datos m) {
        try {
            data = JsonParser.parseString(m.json).getAsJsonObject();
        } catch (Exception e) {
            data = new JsonObject();
        }
        version++;
    }

    static void ask() {
        Net.toServer(new MobdexNet.Pide(MobdexNet.Pide.STATE, "", 0));
    }

    static boolean caught(String type) {
        JsonObject c = Tiendas.obj(data, "caught");
        return c != null && c.has(type);
    }

    static int count() {
        JsonObject c = Tiendas.obj(data, "caught");
        return c == null ? 0 : c.size();
    }

    static String typeId(Entity e) {
        var k = ForgeRegistries.ENTITY_TYPES.getKey(e.getType());
        return k == null ? "" : k.toString();
    }

    static EntityType<?> type(String id) {
        try {
            String[] p = id.split(":", 2);
            return ForgeRegistries.ENTITY_TYPES.getValue(com.celular.plat.Ids.rl(p[0], p[1]));
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * La criatura a la que apunta la cámara: la más cercana al centro de la imagen (dentro de lo que se ve con el zoom), hasta 48
     * bloques, que esté en la Mobdex.
     */
    static Entity target(float zoom) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return null;
        }
        Vec3 eye = mc.player.getEyePosition(1F);
        Vec3 look = mc.player.getViewVector(1F);
        double half = Math.toRadians(mc.options.fov().get() / Math.max(1F, zoom) / 2.0) * 0.8;
        Entity best = null;
        double bestAng = half;
        AABB box = new AABB(eye.x - 48, eye.y - 48, eye.z - 48, eye.x + 48, eye.y + 48, eye.z + 48);
        for (Entity e : mc.level.getEntities(mc.player, box)) {
            if (e.isInvisible() || Mobdex.number(typeId(e)) <= 0) {
                continue;
            }
            Vec3 c = e.getBoundingBox().getCenter().subtract(eye);
            double d = c.length();
            if (d < 0.5 || d > 48) {
                continue;
            }
            double ang = Math.acos(Math.max(-1, Math.min(1, c.normalize().dot(look))));
            // las criaturas grandes se aceptan un poquito más lejos del centro
            double size = Math.atan2(Math.max(e.getBbWidth(), e.getBbHeight()) / 2, d);
            if (ang - size < bestAng) {
                bestAng = Math.max(0, ang - size);
                best = e;
            }
        }
        return best;
    }

    static Path dir() {
        String k = CompassApp.worldKey().replaceAll("[^A-Za-z0-9._-]", "_");
        return FMLPaths.GAMEDIR.get().resolve("celular").resolve("mobdex").resolve(k);
    }

    static Path photo(String type) {
        return dir().resolve(type.replace(':', '_') + ".jpg");
    }

    /** Se tomó una foto con la cámara: si sale una criatura, se registra (y la foto queda como su retrato si es la primera). */
    static void shot(Entity e, BufferedImage img) {
        if (e == null || img == null) {
            return;
        }
        String type = typeId(e);
        try {
            Path p = photo(type);
            if (!Files.exists(p) || !caught(type)) {
                Files.createDirectories(p.getParent());
                byte[] jpg = Photos.jpeg(img, 0.85F);
                if (jpg != null) {
                    Files.write(p, jpg);
                }
            }
        } catch (Exception ex) {
            com.celular.Celular.LOGGER.warn("No se pudo guardar la foto de la Mobdex", ex);
        }
        Net.toServer(new MobdexNet.Pide(MobdexNet.Pide.CAPTURE, type, e.getId()));
    }

    public static void reset() {
        data = null;
    }
}
