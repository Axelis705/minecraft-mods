package com.axelismon;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;

/**
 * La configuración, en {@code config/axelismon.json}. Se puede cambiar sin recompilar: el servidor la vuelve a leer con
 * {@code /monedas recargar} (y al reiniciar). Lo de la moneda lo decide el servidor; lo de la pantalla, cada jugador.
 */
public final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    // ---- la moneda (servidor)
    public String nombre = "Axelis Coin";
    public String simbolo = "Ⓐ";
    /** Cómo se escribe una cantidad: {cantidad}, {simbolo} y {nombre}. */
    public String formato = "{cantidad} {simbolo}";
    /** Separador de miles ("," ".", " " o "" para ninguno). */
    public String separadorMiles = ",";
    public long saldoInicial = 100;
    /** Cuántos salen en el top. */
    public int tamanoTop = 10;
    /** Si CobbleDollars está instalado, usar su mismo saldo (una sola moneda para sus tiendas, los NPCs y los comandos). */
    public boolean usarCobbleDollars = true;
    /** Prioridad en CNPC Cobblemon Trainers (su moneda por objetos usa 0: gana la más alta). */
    public int prioridadCnpc = 100;

    // ---- la pantalla (cliente)
    public boolean mostrarEnPantalla = true;
    /** arriba_izquierda, arriba_derecha, abajo_izquierda o abajo_derecha. */
    public String posicion = "arriba_derecha";
    /** Distancia a la orilla, en píxeles de la interfaz. */
    public int margenX = 6;
    public int margenY = 6;
    /** Color del texto en hexadecimal (RRGGBB). */
    public String colorTexto = "FFD54A";
    public boolean fondo = true;
    /** Ventanas (inventario, cofres, hornos): entrada suave y brillo en la casilla bajo el mouse. */
    public boolean animaciones = true;
    /** El logo y las letras de Axelis Studio debajo de las ventanas. */
    public boolean logoEnVentanas = true;
    /** Pantalla de inicio de Axelis Studio en lugar de la de Minecraft. */
    public boolean menuPropio = true;
    /** Servidor al que entra el botón Jugar (vacío = abre Multijugador). Ejemplo: "play.miserver.net" o "123.45.67.89:25565". */
    public String servidorDireccion = "";
    public String servidorNombre = "Servidor de Axelis";
    /** Texto chiquito debajo de las letras grandes del menú. */
    public String subtitulo = "Servidor de Cobblemon";
    /** La pestaña con tu dinero arriba a la derecha del inventario. */
    public boolean pestanaDinero = true;

    public static Config actual = new Config();

    public static Path archivo() {
        return FabricLoader.getInstance().getConfigDir().resolve("axelismon.json");
    }

    /** Lee el archivo (y lo crea o completa con lo que falte). */
    public static synchronized void cargar() {
        Path f = archivo();
        Config c = new Config();
        try {
            if (Files.exists(f)) {
                JsonObject j = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();
                Config leido = GSON.fromJson(j, Config.class);
                if (leido != null) {
                    c = leido;
                }
            }
        } catch (Exception e) {
            Axelismon.LOG.error("[Axelismon] No se pudo leer {}: se usan los valores de fábrica ({})", f, e.toString());
        }
        c.arreglar();
        actual = c;
        guardar();
    }

    public static synchronized void guardar() {
        Path f = archivo();
        try {
            Files.createDirectories(f.getParent());
            Path tmp = f.resolveSibling("axelismon.json.tmp");
            Files.writeString(tmp, GSON.toJson(actual), StandardCharsets.UTF_8);
            Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            Axelismon.LOG.error("[Axelismon] No se pudo guardar {}: {}", f, e.toString());
        }
    }

    private void arreglar() {
        if (nombre == null || nombre.isBlank()) {
            nombre = "Axelis Coin";
        }
        if (simbolo == null) {
            simbolo = "";
        }
        if (formato == null || !formato.contains("{cantidad}")) {
            formato = "{cantidad} {simbolo}";
        }
        if (separadorMiles == null) {
            separadorMiles = "";
        }
        saldoInicial = Math.max(0, saldoInicial);
        tamanoTop = Math.max(1, Math.min(100, tamanoTop));
        if (posicion == null) {
            posicion = "arriba_derecha";
        }
        posicion = posicion.toLowerCase(Locale.ROOT).trim();
        if (colorTexto == null || !colorTexto.matches("#?[0-9a-fA-F]{6}")) {
            colorTexto = "FFD54A";
        }
    }

    public int color() {
        return 0xFF000000 | Integer.parseInt(colorTexto.replace("#", ""), 16);
    }

    /** Una cantidad escrita con el símbolo: "1,250 Ⓐ". */
    public static String formatear(long cantidad, String nombre, String simbolo, String formato, String miles) {
        String n = Long.toString(Math.abs(cantidad));
        if (!miles.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < n.length(); i++) {
                if (i > 0 && (n.length() - i) % 3 == 0) {
                    sb.append(miles);
                }
                sb.append(n.charAt(i));
            }
            n = sb.toString();
        }
        if (cantidad < 0) {
            n = "-" + n;
        }
        return formato.replace("{cantidad}", n).replace("{simbolo}", simbolo).replace("{nombre}", nombre).trim();
    }

    public static String formatear(long cantidad) {
        Config c = actual;
        return formatear(cantidad, c.nombre, c.simbolo, c.formato, c.separadorMiles);
    }
}
