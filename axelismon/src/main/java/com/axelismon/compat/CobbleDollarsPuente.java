package com.axelismon.compat;

import com.axelismon.Axelismon;
import com.axelismon.Banco;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.harmex.cobbledollars.common.utils.extensions.PlayerExtensionKt;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.io.File;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Usa el saldo de CobbleDollars como el único saldo (sus tiendas, los NPCs de CNPC, los comandos y la pantalla ven el mismo número).
 * Solo usa funciones públicas de CobbleDollars ({@code PlayerExtensionKt}); no cambia nada de su código.
 *
 * <ul>
 * <li>Jugador conectado: su saldo está en el propio jugador → {@code getCobbleDollars} / {@code setCobbleDollars}.</li>
 * <li>Jugador desconectado: CobbleDollars guarda en {@code cobbledollarsplayerdata/<uuid>.json} su saldo al salir
 * ({@code cobbledollars}) y lo que ganó mientras no estaba ({@code offline_earnings}, que se le suma al entrar). Su saldo es la suma de
 * los dos, y para cambiarlo se usa {@code addOfflineCobbleDollars} (lo mismo que usa CobbleDollars).</li>
 * </ul>
 *
 * <p>Esta clase solo se carga si CobbleDollars está instalado.
 */
public final class CobbleDollarsPuente implements Banco.Puente {
    private static final BigInteger MAXIMO = BigInteger.valueOf(Long.MAX_VALUE);

    private final MinecraftServer server;

    private CobbleDollarsPuente(MinecraftServer server) {
        this.server = server;
    }

    public static CobbleDollarsPuente crear(MinecraftServer server) {
        CobbleDollarsPuente p = new CobbleDollarsPuente(server);
        // se prueba la conexión ya, para que un cambio de versión de CobbleDollars se note al arrancar y no a media partida
        PlayerExtensionKt.getAccountFile(new UUID(0, 0), server);
        return p;
    }

    private static long aLong(BigInteger b) {
        if (b == null || b.signum() <= 0) {
            return 0;
        }
        return b.compareTo(MAXIMO) > 0 ? Long.MAX_VALUE : b.longValue();
    }

    private ServerPlayer conectado(UUID id) {
        // mientras el servidor arranca todavía no hay lista de jugadores: nadie está conectado
        var lista = server.getPlayerList();
        return lista == null ? null : lista.getPlayer(id);
    }

    private BigInteger desconectado(UUID id) {
        BigInteger guardado = BigInteger.ZERO;
        BigInteger pendiente = BigInteger.ZERO;
        File f = PlayerExtensionKt.getAccountFile(id, server);
        if (f.exists()) {
            try {
                JsonObject j = JsonParser.parseString(Files.readString(f.toPath(), StandardCharsets.UTF_8)).getAsJsonObject();
                if (j.has("cobbledollars")) {
                    guardado = j.get("cobbledollars").getAsBigInteger();
                }
                if (j.has("offline_earnings")) {
                    pendiente = j.get("offline_earnings").getAsBigInteger();
                }
            } catch (Exception e) {
                Axelismon.LOG.warn("[Axelismon] No se pudo leer la cuenta de CobbleDollars de {}: {}", id, e.toString());
            }
        }
        return guardado.add(pendiente);
    }

    @Override
    public long saldo(UUID id) {
        ServerPlayer p = conectado(id);
        return aLong(p != null ? PlayerExtensionKt.getCobbleDollars(p) : desconectado(id));
    }

    @Override
    public void fijar(UUID id, long cantidad) {
        BigInteger nuevo = BigInteger.valueOf(Math.max(0, cantidad));
        ServerPlayer p = conectado(id);
        if (p != null) {
            PlayerExtensionKt.setCobbleDollars(p, nuevo);
            return;
        }
        BigInteger diferencia = nuevo.subtract(desconectado(id));
        if (diferencia.signum() != 0 && !PlayerExtensionKt.addOfflineCobbleDollars(id, server, diferencia)) {
            Axelismon.LOG.error("[Axelismon] CobbleDollars no pudo guardar el saldo de {} (desconectado)", id);
        }
    }

    @Override
    public Map<UUID, String> cuentasExistentes() {
        Map<UUID, String> m = new HashMap<>();
        File carpeta = PlayerExtensionKt.getAccountFile(new UUID(0, 0), server).getParentFile();
        File[] archivos = carpeta == null ? null : carpeta.listFiles((d, n) -> n.endsWith(".json"));
        if (archivos == null) {
            return m;
        }
        for (File f : archivos) {
            try {
                UUID id = UUID.fromString(f.getName().substring(0, f.getName().length() - 5));
                String nombre = null;
                try {
                    JsonObject j = JsonParser.parseString(Files.readString(f.toPath(), StandardCharsets.UTF_8)).getAsJsonObject();
                    if (j.has("name")) {
                        nombre = j.get("name").getAsString();
                    }
                } catch (Exception ignored) {
                }
                m.put(id, nombre);
            } catch (IllegalArgumentException noEsUuid) {
                // otro archivo en la carpeta
            }
        }
        return m;
    }
}
