package com.renacer.cliente;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import com.mojang.authlib.properties.Property;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.play.ClientPlayNetHandler;
import net.minecraft.client.network.play.NetworkPlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.util.ResourceLocation;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * (Cliente) La piel de alguien por su UUID: la de la lista de jugadores si está conectado; si no, la que guardó el servidor al morir
 * (la propiedad "textures" de su perfil, se baja una vez); y si no hay, la de Steve/Alex.
 */
public final class Pieles {
    private Pieles() {
    }

    private static final Map<UUID, ResourceLocation> GUARDADAS = new HashMap<>();
    private static final Map<UUID, Boolean> DELGADA = new HashMap<>();
    private static final Map<UUID, Boolean> PEDIDAS = new HashMap<>();

    public static ResourceLocation piel(UUID id, String nombre, String textures) {
        if (id == null) {
            return DefaultPlayerSkin.getDefaultSkin();
        }
        ClientPlayNetHandler c = Minecraft.getInstance().getConnection();
        NetworkPlayerInfo i = c == null ? null : c.getPlayerInfo(id);
        if (i != null) {
            return i.getSkinLocation();
        }
        ResourceLocation r = GUARDADAS.get(id);
        if (r != null) {
            return r;
        }
        pedir(id, nombre, textures);
        return DefaultPlayerSkin.getDefaultSkin(id);
    }

    public static boolean delgada(UUID id) {
        if (id == null) {
            return false;
        }
        ClientPlayNetHandler c = Minecraft.getInstance().getConnection();
        NetworkPlayerInfo i = c == null ? null : c.getPlayerInfo(id);
        if (i != null) {
            return "slim".equals(i.getModelName());
        }
        Boolean d = DELGADA.get(id);
        return d != null ? d : "slim".equals(DefaultPlayerSkin.getSkinModelName(id));
    }

    private static void pedir(UUID id, String nombre, String textures) {
        if (textures == null || textures.isEmpty() || PEDIDAS.containsKey(id)) {
            return;
        }
        PEDIDAS.put(id, true);
        GameProfile g = new GameProfile(id, nombre == null || nombre.isEmpty() ? "x" : nombre);
        g.getProperties().put("textures", new Property("textures", textures));
        try {
            Minecraft.getInstance().getSkinManager().registerSkins(g, (tipo, ubic, tex) -> {
                if (tipo == MinecraftProfileTexture.Type.SKIN) {
                    GUARDADAS.put(id, ubic);
                    DELGADA.put(id, "slim".equals(tex.getMetadata("model")));
                }
            }, false);
        } catch (RuntimeException ex) {
            // sin piel: se queda la de Steve/Alex
        }
    }
}
