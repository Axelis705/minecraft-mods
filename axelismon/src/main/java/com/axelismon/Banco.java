package com.axelismon;

import com.axelismon.compat.CobbleDollarsPuente;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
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
 * Las cuentas de todos los jugadores, por UUID ({@code <mundo>/axelismon/saldos.json}). Nunca hay saldo negativo ni se pasa del
 * máximo de un long.
 *
 * <p>Dos modos:
 * <ul>
 * <li><b>propio</b>: el saldo se guarda aquí.</li>
 * <li><b>cobbledollars</b> (si CobbleDollars está instalado y {@code usarCobbleDollars} es true): el dinero vive dentro de
 * CobbleDollars, así sus tiendas, los NPCs de CNPC, los comandos y la pantalla usan el mismo saldo. Aquí solo se guardan los nombres y
 * una copia del último saldo visto (por si un día se quita CobbleDollars).</li>
 * </ul>
 * Solo se toca desde el hilo del servidor; el archivo se escribe un segundo después de cada cambio (en otro hilo) y al apagar.
 */
public final class Banco {
    private Banco() {
    }

    public record Cuenta(UUID id, String nombre, long saldo) {
    }

    /** Dónde vive el dinero cuando no es aquí. */
    public interface Puente {
        long saldo(UUID id);

        void fijar(UUID id, long cantidad);

        /** Las cuentas que ese mod ya tenía (uuid → nombre). */
        Map<UUID, String> cuentasExistentes();
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    /** Cuentas conocidas; el número es el saldo (modo propio) o la última copia vista (modo cobbledollars). */
    private static final Map<UUID, long[]> SALDOS = new HashMap<>();
    private static final Map<UUID, String> NOMBRES = new HashMap<>();
    private static Path archivo;
    private static Puente puente;
    private static ScheduledExecutorService escritor;
    private static ScheduledFuture<?> pendiente;
    /** Se avisa cuando cambia el saldo de alguien (para la pantalla del jugador). */
    public static Consumer<UUID> alCambiar = id -> {
    };

    // ------------------------------------------------------------------ cargar y guardar

    public static synchronized void abrir(MinecraftServer server) {
        SALDOS.clear();
        NOMBRES.clear();
        puente = null;
        archivo = server.getWorldPath(LevelResource.ROOT).resolve("axelismon").resolve("saldos.json");
        escritor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "Axelismon-guardar");
            t.setDaemon(true);
            return t;
        });
        String modoAnterior = leerArchivo();

        if (Config.actual.usarCobbleDollars && FabricLoader.getInstance().isModLoaded("cobbledollars")) {
            try {
                puente = CobbleDollarsPuente.crear(server);
                Axelismon.LOG.info("[Axelismon] CobbleDollars está instalado: {} usa el mismo saldo que sus tiendas", Config.actual.nombre);
            } catch (Throwable t) {
                puente = null;
                Axelismon.LOG.error("[Axelismon] No se pudo conectar con CobbleDollars ({}). Se usa el saldo propio de Axelismon", t.toString());
            }
        }

        if (puente != null) {
            if (!"cobbledollars".equals(modoAnterior)) {
                // venía de guardar el saldo aquí: se pasa una sola vez a CobbleDollars (se suma a lo que ya tuviera)
                int pasados = 0;
                for (Map.Entry<UUID, long[]> e : SALDOS.entrySet()) {
                    long mio = e.getValue()[0];
                    if (mio > 0) {
                        long allá = puente.saldo(e.getKey());
                        puente.fijar(e.getKey(), sumaSegura(allá, mio));
                        pasados++;
                    }
                }
                if (pasados > 0) {
                    Axelismon.LOG.info("[Axelismon] Se pasaron {} saldos de Axelismon a CobbleDollars", pasados);
                }
            }
            // las cuentas que CobbleDollars ya tenía se conocen desde ya (sin saldo inicial: no son jugadores nuevos)
            int importadas = 0;
            for (Map.Entry<UUID, String> e : puente.cuentasExistentes().entrySet()) {
                if (!SALDOS.containsKey(e.getKey())) {
                    SALDOS.put(e.getKey(), new long[1]);
                    importadas++;
                }
                if (e.getValue() != null && !e.getValue().isBlank()) {
                    NOMBRES.putIfAbsent(e.getKey(), e.getValue());
                }
            }
            for (UUID id : SALDOS.keySet()) {
                SALDOS.get(id)[0] = puente.saldo(id);
            }
            if (importadas > 0) {
                Axelismon.LOG.info("[Axelismon] {} cuentas que ya existían en CobbleDollars", importadas);
            }
            cambio(null);
        } else if ("cobbledollars".equals(modoAnterior)) {
            Axelismon.LOG.warn("[Axelismon] Antes se usaba el saldo de CobbleDollars y ahora no: se sigue con la última copia de cada saldo");
            cambio(null);
        }
    }

    /** Lee saldos.json; devuelve el modo con que se guardó ("propio", "cobbledollars" o null si no había archivo). */
    private static String leerArchivo() {
        Path leer = Files.exists(archivo) ? archivo : archivo.resolveSibling("saldos.json.bak");
        if (!Files.exists(leer)) {
            Axelismon.LOG.info("[Axelismon] Banco nuevo en {}", archivo);
            return null;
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
            return raiz.has("modo") ? raiz.get("modo").getAsString() : "propio";
        } catch (Exception e) {
            // no se sobreescribe un archivo que no se pudo leer: se aparta para que no se pierda
            Axelismon.LOG.error("[Axelismon] No se pudo leer {} ({}). Se aparta como saldos.json.danado", leer, e.toString());
            try {
                Files.copy(leer, leer.resolveSibling("saldos.json.danado"), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {
            }
            return null;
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
        puente = null;
    }

    public static synchronized boolean compartidoConCobbleDollars() {
        return puente != null;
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
        raiz.addProperty("version", 2);
        raiz.addProperty("modo", puente != null ? "cobbledollars" : "propio");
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
        if (id != null) {
            alCambiar.accept(id);
        }
    }

    // ------------------------------------------------------------------ dónde está el dinero

    private static long leer(UUID id) {
        long[] s = SALDOS.get(id);
        if (puente != null) {
            long v = Math.max(0, puente.saldo(id));
            if (s != null) {
                s[0] = v;
            }
            return v;
        }
        return s == null ? 0 : s[0];
    }

    private static void poner(UUID id, long v) {
        v = Math.max(0, v);
        if (puente != null) {
            puente.fijar(id, v);
        }
        SALDOS.computeIfAbsent(id, k -> new long[1])[0] = v;
        cambio(id);
    }

    private static long sumaSegura(long a, long b) {
        return a > Long.MAX_VALUE - b ? Long.MAX_VALUE : a + b;
    }

    // ------------------------------------------------------------------ cuentas

    public static synchronized boolean tieneCuenta(UUID id) {
        return SALDOS.containsKey(id);
    }

    /** Abre la cuenta con el saldo inicial si no la tenía; recuerda su nombre. Devuelve true si es nueva. */
    public static synchronized boolean abrirCuenta(UUID id, String nombre) {
        boolean nueva = !SALDOS.containsKey(id);
        if (nueva) {
            long inicial = Math.max(0, Config.actual.saldoInicial);
            if (puente != null) {
                // en CobbleDollars puede que ya tenga algo: el saldo inicial se suma
                long allá = puente.saldo(id);
                SALDOS.put(id, new long[]{allá});
                if (inicial > 0) {
                    poner(id, sumaSegura(allá, inicial));
                }
            } else {
                SALDOS.put(id, new long[]{inicial});
            }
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
        return leer(id);
    }

    public static synchronized String nombre(UUID id) {
        return NOMBRES.getOrDefault(id, id.toString().substring(0, 8));
    }

    /** Pone el saldo exacto (nunca menos de 0). */
    public static synchronized void fijar(UUID id, long cantidad) {
        poner(id, cantidad);
    }

    /** Suma; falla si la cantidad no es positiva o si se pasaría del máximo. */
    public static synchronized boolean depositar(UUID id, long cantidad) {
        if (cantidad <= 0) {
            return false;
        }
        long s = leer(id);
        if (s > Long.MAX_VALUE - cantidad) {
            return false;
        }
        poner(id, s + cantidad);
        return true;
    }

    /** Resta; falla si la cantidad no es positiva o si no alcanza (el saldo nunca queda negativo). */
    public static synchronized boolean retirar(UUID id, long cantidad) {
        if (cantidad <= 0 || !SALDOS.containsKey(id)) {
            return false;
        }
        long s = leer(id);
        if (s < cantidad) {
            return false;
        }
        poner(id, s - cantidad);
        return true;
    }

    /** Quita hasta {@code cantidad} (si no alcanza, lo deja en 0). Devuelve cuánto quitó. */
    public static synchronized long quitarHasta(UUID id, long cantidad) {
        if (cantidad <= 0) {
            return 0;
        }
        long s = leer(id);
        long quita = Math.min(s, cantidad);
        poner(id, s - quita);
        return quita;
    }

    /** Pasa dinero de una cuenta a otra, todo o nada. */
    public static synchronized boolean transferir(UUID de, UUID a, long cantidad) {
        if (cantidad <= 0 || de.equals(a) || !SALDOS.containsKey(de)) {
            return false;
        }
        long origen = leer(de);
        long destino = leer(a);
        if (origen < cantidad || destino > Long.MAX_VALUE - cantidad) {
            return false;
        }
        poner(de, origen - cantidad);
        poner(a, destino + cantidad);
        return true;
    }

    /** Los más ricos, de mayor a menor. */
    public static synchronized List<Cuenta> top(int cuantos) {
        List<Cuenta> l = new ArrayList<>();
        for (UUID id : new ArrayList<>(SALDOS.keySet())) {
            l.add(new Cuenta(id, nombre(id), leer(id)));
        }
        l.sort(Comparator.comparingLong(Cuenta::saldo).reversed().thenComparing(Cuenta::nombre));
        return l.size() > cuantos ? new ArrayList<>(l.subList(0, cuantos)) : l;
    }

    /** En qué lugar va (1 = el más rico). */
    public static synchronized int lugar(UUID id) {
        long mio = leer(id);
        int lugar = 1;
        for (UUID otro : new ArrayList<>(SALDOS.keySet())) {
            if (!otro.equals(id) && leer(otro) > mio) {
                lugar++;
            }
        }
        return lugar;
    }

    public static synchronized int cuentas() {
        return SALDOS.size();
    }
}
