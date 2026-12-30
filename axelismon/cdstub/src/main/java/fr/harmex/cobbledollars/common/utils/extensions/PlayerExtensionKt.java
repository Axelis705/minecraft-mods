package fr.harmex.cobbledollars.common.utils.extensions;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.LevelResource;

import java.io.File;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Imitación de prueba (no se entrega) de las funciones públicas de CobbleDollars 2.0.0+Beta-6.1 que usa Axelismon, con los mismos
 * nombres y firmas que el jar real (revisado con javap). El saldo de los conectados vive en memoria (en el real, en el jugador) y el de
 * los desconectados en cobbledollarsplayerdata/&lt;uuid&gt;.json con "cobbledollars" y "offline_earnings", como el real.
 */
public final class PlayerExtensionKt implements ModInitializer {
    private static final Map<UUID, BigInteger> EN_LINEA = new HashMap<>();

    @Override
    public void onInitialize() {
        // como el real: al entrar se le suma lo ganado sin conexión; al salir se guarda su saldo en el archivo
        ServerPlayConnectionEvents.JOIN.register((h, s, server) -> {
            // en el real el saldo ya viene cargado en el jugador (su NBT); aquí se toma del archivo si no estaba en memoria
            ServerPlayer p = h.getPlayer();
            File f = getAccountFile(p.getUUID(), server);
            JsonObject j = cargar(f);
            EN_LINEA.putIfAbsent(p.getUUID(), num(j, "cobbledollars"));
            EN_LINEA.put(p.getUUID(), EN_LINEA.get(p.getUUID()).add(num(j, "offline_earnings")));
            guardarCuenta(p, server);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((h, server) -> {
            guardarCuenta(h.getPlayer(), server);
            EN_LINEA.remove(h.getPlayer().getUUID());
        });
    }

    private static BigInteger num(JsonObject j, String k) {
        return j.has(k) ? j.get(k).getAsBigInteger() : BigInteger.ZERO;
    }

    private static JsonObject cargar(File f) {
        try {
            return f.exists() ? JsonParser.parseString(Files.readString(f.toPath(), StandardCharsets.UTF_8)).getAsJsonObject() : new JsonObject();
        } catch (Exception e) {
            return new JsonObject();
        }
    }

    private static void guardar(File f, JsonObject j) {
        try {
            f.getParentFile().mkdirs();
            Files.writeString(f.toPath(), j.toString(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static void guardarCuenta(ServerPlayer p, MinecraftServer server) {
        JsonObject j = new JsonObject();
        j.addProperty("name", p.getGameProfile().getName());
        j.addProperty("cobbledollars", getCobbleDollars(p));
        guardar(getAccountFile(p.getUUID(), server), j);
    }

    public static BigInteger getCobbleDollars(Player p) {
        return EN_LINEA.getOrDefault(p.getUUID(), BigInteger.ZERO);
    }

    public static void setCobbleDollars(Player p, BigInteger v) {
        EN_LINEA.put(p.getUUID(), v);
    }

    public static File getAccountFile(UUID id, MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve("cobbledollarsplayerdata/" + id + ".json").toFile();
    }

    public static BigInteger getOfflineCobbleDollars(UUID id, MinecraftServer server) {
        return num(cargar(getAccountFile(id, server)), "offline_earnings");
    }

    public static boolean addOfflineCobbleDollars(UUID id, MinecraftServer server, BigInteger amount) {
        File f = getAccountFile(id, server);
        JsonObject j = cargar(f);
        j.addProperty("offline_earnings", num(j, "offline_earnings").add(amount));
        guardar(f, j);
        return true;
    }
}
