package com.axelismon;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Los saldos de todos los jugadores, por UUID, guardados en el mundo ({@code <mundo>/axelismon/saldos.json}). Solo se tocan desde el
 * hilo del servidor; se escriben a disco un segundo después de cada cambio (en otro hilo, con una copia) y al apagar. Nunca hay saldo
 * negativo ni se pasa del máximo de un long.
 */
public final class Banco {
    private Banco() {
    }

    public record Cuenta(UUID id, String nombre, long saldo) {
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Map<UUID, long[]> SALDOS = new HashMap<>();
    private static final Map<UUID, String> NOMBRES = new HashMap<>();
    private static Path archivo;
    private static ScheduledExecutorService escritor;
    private static ScheduledFuture<?> pendiente;
    /** Se avisa cuando cambia el saldo de alguien (para la pantalla del jugador). */
    public static Consumer<UUID> alCambiar = id -> {
    };

    // ------------------------------------------------------------------ cargar y guardar

    public static synchronized void abrir(MinecraftServer server) {
        SALDOS.clear();
        NOMBRES.clear();
        archivo = server.getWorldPath(LevelResource.ROOT).resolve("axelismon").resolve("saldos.json");
        escritor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "Axelismon-guardar");
            t.setDaemon(true);
            return t;
        });
        Path leer = Files.exists(archivo) ? archivo : archivo.resolveSibling("saldos.json.bak");
        if (!Files.exists(leer)) {
            Axelismon.LOG.info("[Axelismon] Banco nuevo en {}", archivo);
            return;
        }
        try {
            JsonObject raiz = JsonParser.parseString(Files.readString(leer, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject cuentas = raiz.has("cuentas") ? raiz.getAsJsonObject("cuentas") : raiz;
            for (Map.Entry<String, JsonElement> e : cuentas.entrySet()) {
                try {
                    UUID id = UUID.fromString(e.getKey());
                    JsonObject c = e.getValue().getAsJsonObject();
                    SALDOS.put(id, new long[]{Math.max(0, c.get("saldo").getAsLong())});
                    if (c.has("nombre")) {
                        NOMBRES.put(id, c.get("nombre").getAsString());
                    }
                } catch (Exception malo) {
                    Axelismon.LOG.warn("[Axelismon] Cuenta ilegible en saldos.json: {}", e.getKey());
                }
            }
            Axelismon.LOG.info("[Axelismon] {} cuentas cargadas de {}", SALDOS.size(), leer);
        } catch (Exception e) {
            // no se sobreescribe un archivo que no se pudo leer: se aparta para que no se pierda
            Axelismon.LOG.error("[Axelismon] No se pudo leer {} ({}). Se aparta como saldos.json.danado", leer, e.toString());
            try {
                Files.copy(leer, leer.resolveSibling("saldos.json.danado"), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {
            }
        }
    }

    public static synchronized void cerrar() {
        if (archivo == null) {
            return;
        }
        if (pendiente != null) {
            pendiente.cancel(false);
        }
        escribir(copia());
        if (escritor != null) {
            escritor.shutdown();
            try {
                escritor.awaitTermination(5, TimeUnit.SECONDS);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        }
        archivo = null;
    }

    private static JsonObject copia() {
        JsonObject cuentas = new JsonObject();
        for (Map.Entry<UUID, long[]> e : SALDOS.entrySet()) {
            JsonObject c = new JsonObject();
            c.addProperty("nombre", NOMBRES.getOrDefault(e.getKey(), "?"));
            c.addProperty("saldo", e.getValue()[0]);
            cuentas.add(e.getKey().toString(), c);
        }
        JsonObject raiz = new JsonObject();
        raiz.addProperty("version", 1);
        raiz.add("cuentas", cuentas);
        return raiz;
    }

    /** Escribe a un temporal y lo cambia de golpe; la versión anterior queda como .bak. */
    private static synchronized void escribir(JsonObject datos) {
        Path f = archivo;
        if (f == null) {
            return;
        }
        try {
            Files.createDirectories(f.getParent());
            Path tmp = f.resolveSibling("saldos.json.tmp");
            Files.writeString(tmp, GSON.toJson(datos), StandardCharsets.UTF_8);
            if (Files.exists(f)) {
                Files.copy(f, f.resolveSibling("saldos.json.bak"), StandardCopyOption.REPLACE_EXISTING);
            }
            Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            Axelismon.LOG.error("[Axelismon] No se pudieron guardar los saldos: {}", e.toString());
        }
    }

    private static synchronized void cambio(UUID id) {
        if (archivo != null && escritor != null && (pendiente == null || pendiente.isDone())) {
            pendiente = escritor.schedule(() -> {
                JsonObject datos;
                synchronized (Banco.class) {
                    datos = copia();
                }
                escribir(datos);
            }, 1, TimeUnit.SECONDS);
        }
        alCambiar.accept(id);
    }

    // ------------------------------------------------------------------ cuentas

    public static synchronized boolean tieneCuenta(UUID id) {
        return SALDOS.containsKey(id);
    }

    /** Abre la cuenta con el saldo inicial si no la tenía; recuerda su nombre. Devuelve true si es nueva. */
    public static synchronized boolean abrirCuenta(UUID id, String nombre) {
        boolean nueva = !SALDOS.containsKey(id);
        if (nueva) {
            SALDOS.put(id, new long[]{Math.max(0, Config.actual.saldoInicial)});
        }
        if (nombre != null && !nombre.equals(NOMBRES.get(id))) {
            NOMBRES.put(id, nombre);
            cambio(id);
        } else if (nueva) {
            cambio(id);
        }
        return nueva;
    }

    public static synchronized long saldo(UUID id) {
        long[] s = SALDOS.get(id);
        return s == null ? 0 : s[0];
    }

    public static synchronized String nombre(UUID id) {
        return NOMBRES.getOrDefault(id, id.toString().substring(0, 8));
    }

    /** Pone el saldo exacto (nunca menos de 0). */
    public static synchronized void fijar(UUID id, long cantidad) {
        SALDOS.computeIfAbsent(id, k -> new long[1])[0] = Math.max(0, cantidad);
        cambio(id);
    }

    /** Suma; falla si la cantidad no es positiva o si se pasaría del máximo. */
    public static synchronized boolean depositar(UUID id, long cantidad) {
        if (cantidad <= 0) {
            return false;
        }
        long[] s = SALDOS.computeIfAbsent(id, k -> new long[1]);
        if (s[0] > Long.MAX_VALUE - cantidad) {
            return false;
        }
        s[0] += cantidad;
        cambio(id);
        return true;
    }

    /** Resta; falla si la cantidad no es positiva o si no alcanza (el saldo nunca queda negativo). */
    public static synchronized boolean retirar(UUID id, long cantidad) {
        if (cantidad <= 0) {
            return false;
        }
        long[] s = SALDOS.get(id);
        if (s == null || s[0] < cantidad) {
            return false;
        }
        s[0] -= cantidad;
        cambio(id);
        return true;
    }

    /** Quita hasta {@code cantidad} (si no alcanza, lo deja en 0). Devuelve cuánto quitó. */
    public static synchronized long quitarHasta(UUID id, long cantidad) {
        if (cantidad <= 0) {
            return 0;
        }
        long[] s = SALDOS.computeIfAbsent(id, k -> new long[1]);
        long quita = Math.min(s[0], cantidad);
        s[0] -= quita;
        cambio(id);
        return quita;
    }

    /** Pasa dinero de una cuenta a otra, todo o nada. */
    public static synchronized boolean transferir(UUID de, UUID a, long cantidad) {
        if (cantidad <= 0 || de.equals(a)) {
            return false;
        }
        long[] origen = SALDOS.get(de);
        long[] destino = SALDOS.computeIfAbsent(a, k -> new long[1]);
        if (origen == null || origen[0] < cantidad || destino[0] > Long.MAX_VALUE - cantidad) {
            return false;
        }
        origen[0] -= cantidad;
        destino[0] += cantidad;
        cambio(de);
        cambio(a);
        return true;
    }

    /** Los más ricos, de mayor a menor. */
    public static synchronized List<Cuenta> top(int cuantos) {
        List<Cuenta> l = new ArrayList<>();
        for (Map.Entry<UUID, long[]> e : SALDOS.entrySet()) {
            l.add(new Cuenta(e.getKey(), nombre(e.getKey()), e.getValue()[0]));
        }
        l.sort(Comparator.comparingLong(Cuenta::saldo).reversed().thenComparing(Cuenta::nombre));
        return l.size() > cuantos ? new ArrayList<>(l.subList(0, cuantos)) : l;
    }

    /** En qué lugar va (1 = el más rico). */
    public static synchronized int lugar(UUID id) {
        long mio = saldo(id);
        int lugar = 1;
        for (long[] s : SALDOS.values()) {
            if (s[0] > mio) {
                lugar++;
            }
        }
        return lugar;
    }

    public static synchronized int cuentas() {
        return SALDOS.size();
    }
}
