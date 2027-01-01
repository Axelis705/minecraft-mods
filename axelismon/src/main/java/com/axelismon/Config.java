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
    /** Fondo de los menús: "pokemon", "imagen" (la tuya, en config/axelismon/fondo.png; la pone /fondomenu tomar) o "minecraft". */
    public String fondoMenu = "pokemon";
    /** El Pokémon del menú, en inglés y minúsculas ("charizard", "pikachu"...). Vacío = ninguno. */
    public String pokemonDelMenu = "charizard";
    /** Estilo de las ventanas: "normal", "morado" o "pokemon". Se cambia con un clic en la esquina de la ventana o con /ventanas. */
    public String estiloVentanas = "pokemon";
    /** El jugador que eligió ese estilo. Para cualquier otro empieza en "pokemon", aunque le pases tu carpeta config. */
    public String estiloDe = "";
    /** En el estilo pokemon, uno se para arriba de la ventana. */
    public boolean pokemonEnVentanas = true;
    /** La página que se abre al hacer clic en "Axelis Studio". Vacío = no hace nada. */
    public String pagina = "https://axelis705.netlify.app";
    /** Mostrar también la pestaña de Facciones de CustomNPCs. */
    public boolean pestanaFacciones = false;
    /** Sonidos de los menús y las ventanas. */
    public boolean sonidos = true;
    /** Servidor al que entra el botón Jugar (vacío = abre Multijugador). Ejemplo: "play.miserver.net" o "123.45.67.89:25565". */
    public String servidorDireccion = "";
    public String servidorNombre = "Servidor de Axelis";
    /** Texto chiquito debajo de las letras grandes del menú. */
    public String subtitulo = "Servidor de Cobblemon";
    /** La pestaña con tu dinero arriba a la derecha del inventario. */
    public boolean pestanaDinero = true;

    /** Acomodar las teclas la primera vez: una acción por tecla y sin las que nadie usa. Lo que cambies después se respeta. */
    public boolean ordenarTeclas = true;
    /** Las teclas que ya se acomodaron (para no volver a tocarlas). */
    public java.util.List<String> teclasVistas = new java.util.ArrayList<>();

    // ---- la serie (servidor); nada actúa hasta usar /serie iniciar
    /** Nivel máximo de los salvajes en el día 1, 2, 3...; el mínimo siempre es 1. Después del último se queda ese. */
    public int[] nivelesSalvajes = {5, 15, 30, 40, 50, 60, 70, 80, 90, 100};
    /** Qué tanto más comunes son los niveles bajos (0 = todos igual; 1.5 = el nivel 1 es lo normal y el máximo del día es raro). */
    public double nivelesBajosMasComunes = 1.5;
    /** Nivel del Pokémon inicial (Cobblemon los da a nivel 10, que pasaría el tope del día 1). 0 = no se toca. */
    public int nivelInicial = 5;
    /** Si una caja no da nada épico tantas veces seguidas, la siguiente sí (0 = apagado). */
    public int cajaSegura = 0;
    /** Cuántas Poké Balls se regalan al elegir el inicial (una sola vez). */
    public int pokeBallsIniciales = 5;
    /** Recetas que no existen en el servidor. */
    public java.util.List<String> recetasFuera = new java.util.ArrayList<>(java.util.List.of("cobblemon:healing_machine"));
    /** Quitar también las de lo que da demasiado poder o se vende: megas, Z, Tera, Dynamax, fusiones, Master Ball, fósiles, celular... (ver serie/Crafteos). */
    public boolean quitarRecetasFuertes = true;
    /** Las que sí se quieren de esas: por su nombre o por lo que dan ("mega_showdown:mega_bracelet"). */
    public java.util.List<String> recetasPermitidas = new java.util.ArrayList<>();
    /** Un Pokémon raro (alfa, variocolor, legendario, inicial...) es del jugador al que le salió: solo él lo captura o pelea con él. */
    public boolean rarosConDueno = true;
    /** Minutos entre un raro y otro: para el mismo jugador y en todo el servidor (0 = sin freno). Los variocolor no esperan. */
    public double rarosCadaJugador = 20;
    public double rarosCadaServidor = 5;
    /** Minutos entre un legendario salvaje y otro en todo el servidor. */
    public double legendariosCada = 120;
    /** El botón Bank de CobbleDollars: vender objetos a cambio de dinero. */
    public boolean venderObjetos = false;
    /** Lo que cuestan en el Poké Mart de la primera ciudad (0 = no se vende). */
    public java.util.Map<String, Integer> tecnologia = new java.util.LinkedHashMap<>(java.util.Map.of("celular:phone", 2500, "cobblenav:pokenav_item_base", 4000, "cobblenav:pokefinder_item_red", 6000));
    /** Cuántos caben en un equipo de jugadores. */
    public int equipoMaximo = 4;
    /** Los Pokémon solo se curan en las máquinas de las ciudades (y con pociones): ni caminando, ni esperando, ni durmiendo. */
    public boolean curarSoloEnMaquinas = true;
    /** Los legendarios no salen mientras el máximo del día sea menor a esto. */
    public int legendariosDesde = 60;
    /** Hora (0 a 23) en que empieza cada día. */
    public int horaCambio = 12;
    public String zonaHoraria = "America/Mexico_City";
    public boolean limitarTiempo = true;
    public double horasDiarias = 5;
    public boolean adminsSinLimite = true;
    public int parcelasPorJugador = 1;
    /** Lo que cuesta cada viaje rápido: como una Poké Ball normal. */
    public long precioVuelo = 200;
    /** El permiso para volar en los Pokémon propios. */
    public long precioPermisoVuelo = 20000;
    public boolean pedirPermisoVuelo = true;
    /** Lo mismo para montarse en los que corren y en los que nadan. */
    public long precioPermisoTierra = 3000;
    public boolean pedirPermisoTierra = true;
    public long precioPermisoAgua = 8000;
    public boolean pedirPermisoAgua = true;
    /** Ya se bajó de 2 a 1 en las configuraciones de antes. */
    public boolean unaParcela;
    /** Lo que cuesta cada local del centro comercial (se compra una vez). */
    public long precioLocal = 2500;
    /** A qué nivel pueden llegar los Pokémon con cada medalla (CobbleLvlCap lee la etiqueta cap_NIVEL). */
    public int[] medallasTope = {15, 30, 40, 50, 60, 70, 80, 100, 100};
    public String[] medallasNombres = {"Rafa", "Kiro", "Ushio", "Hnamiya", "Marizux", "Scardax", "Chafet", "Pavi223", "Odette"};
    /** Sin Nether ni End: los portales no llevan a ningún lado y la mano de la isla los rompe. */
    public boolean sinNetherNiEnd = true;
    public int minaSegundos = 300;
    /** Qué minerales vuelven y qué tan seguido (número más alto = más seguido). */
    public java.util.Map<String, Integer> minaMinerales = new java.util.LinkedHashMap<>(java.util.Map.of("iron_ore", 50, "gold_ore", 25, "emerald_ore", 15, "diamond_ore", 10));
    public java.util.Map<String, Integer> minaPrecios = new java.util.LinkedHashMap<>(java.util.Map.of("raw_iron", 50, "iron_ingot", 60, "raw_gold", 100, "gold_ingot", 120, "emerald", 250, "diamond", 500));
    public java.util.List<com.axelismon.serie.Ruleta.Premio> ruletaPremios = new java.util.ArrayList<>(java.util.List.of(
            new com.axelismon.serie.Ruleta.Premio("Dinero", "minecraft:gold_nugget", 1, 1000, 30),
            new com.axelismon.serie.Ruleta.Premio("Dinero", "minecraft:gold_ingot", 1, 3000, 15),
            new com.axelismon.serie.Ruleta.Premio("Premio gordo", "minecraft:gold_block", 1, 25000, 1),
            new com.axelismon.serie.Ruleta.Premio("10 Poké Balls", "cobblemon:poke_ball", 10, 0, 22),
            new com.axelismon.serie.Ruleta.Premio("5 Great Balls", "cobblemon:great_ball", 5, 0, 12),
            new com.axelismon.serie.Ruleta.Premio("Master Ball", "cobblemon:master_ball", 1, 0, 1),
            new com.axelismon.serie.Ruleta.Premio("5 pociones", "cobblemon:potion", 5, 0, 15),
            new com.axelismon.serie.Ruleta.Premio("4 diamantes", "minecraft:diamond", 4, 0, 6),
            new com.axelismon.serie.Ruleta.Premio("Rare Candy", "cobblemon:rare_candy", 1, 0, 6)));

    public int misionesPorDia = 3;
    public java.util.List<com.axelismon.serie.Misiones.Mision> misiones = new java.util.ArrayList<>(java.util.List.of(
            new com.axelismon.serie.Misiones.Mision("capturar5", "Captura 5 Pokémon", "capturar", "", 5, 600, 0, 1),
            new com.axelismon.serie.Misiones.Mision("capturar10", "Captura 10 Pokémon", "capturar", "", 10, 1500, 0, 2),
            new com.axelismon.serie.Misiones.Mision("agua", "Captura 3 Pokémon de tipo Agua", "capturar", "water", 3, 700, 0, 1),
            new com.axelismon.serie.Misiones.Mision("planta", "Captura 3 Pokémon de tipo Planta", "capturar", "grass", 3, 700, 0, 1),
            new com.axelismon.serie.Misiones.Mision("bicho", "Captura 3 Pokémon de tipo Bicho", "capturar", "bug", 3, 500, 0, 1),
            new com.axelismon.serie.Misiones.Mision("volador", "Captura 3 Pokémon de tipo Volador", "capturar", "flying", 3, 600, 0, 1),
            new com.axelismon.serie.Misiones.Mision("fuego", "Captura 2 Pokémon de tipo Fuego", "capturar", "fire", 2, 900, 0, 2),
            new com.axelismon.serie.Misiones.Mision("electrico", "Captura 2 Pokémon de tipo Eléctrico", "capturar", "electric", 2, 900, 0, 2),
            new com.axelismon.serie.Misiones.Mision("fantasma", "Captura 1 Pokémon de tipo Fantasma", "capturar", "ghost", 1, 1200, 0, 4),
            new com.axelismon.serie.Misiones.Mision("dragon", "Captura 1 Pokémon de tipo Dragón", "capturar", "dragon", 1, 2500, 1, 6),
            new com.axelismon.serie.Misiones.Mision("vencer8", "Vence a 8 Pokémon salvajes", "vencer", "", 8, 600, 0, 1),
            new com.axelismon.serie.Misiones.Mision("vencer20", "Vence a 20 Pokémon salvajes", "vencer", "", 20, 1800, 0, 2),
            new com.axelismon.serie.Misiones.Mision("roca", "Vence a 5 Pokémon de tipo Roca", "vencer", "rock", 5, 800, 0, 2),
            new com.axelismon.serie.Misiones.Mision("psiquico", "Vence a 4 Pokémon de tipo Psíquico", "vencer", "psychic", 4, 1000, 0, 3),
            new com.axelismon.serie.Misiones.Mision("entrenadores", "Vence a 3 entrenadores", "entrenador", "", 3, 1500, 0, 1),
            new com.axelismon.serie.Misiones.Mision("minar", "Pica 25 minerales en la mina", "minar", "", 25, 800, 0, 1),
            new com.axelismon.serie.Misiones.Mision("diamantes", "Pica 4 minerales de diamante en la mina", "minar", "diamond_ore", 4, 1200, 0, 2),
            new com.axelismon.serie.Misiones.Mision("explorar", "Descubre 2 lugares nuevos", "explorar", "", 2, 250, 1, 1)));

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
        Config base = new Config();
        nivelesSalvajes = nivelesSalvajes == null || java.util.Arrays.equals(nivelesSalvajes, new int[]{5, 15, 30, 30, 30, 40, 40, 40, 50, 50, 50, 60, 60, 60, 70, 70, 70, 80, 80, 80, 90, 90, 90, 100}) ? base.nivelesSalvajes : nivelesSalvajes;
        zonaHoraria = zonaHoraria == null ? base.zonaHoraria : zonaHoraria;
        minaMinerales = minaMinerales == null ? base.minaMinerales : minaMinerales;
        minaPrecios = minaPrecios == null ? base.minaPrecios : minaPrecios;
        ruletaPremios = ruletaPremios == null ? base.ruletaPremios : ruletaPremios;
        if (!unaParcela) {
            unaParcela = true;
            parcelasPorJugador = parcelasPorJugador == 2 ? 1 : parcelasPorJugador;
        }
        medallasTope = medallasTope == null || java.util.Arrays.equals(medallasTope, new int[]{15, 30, 40, 50, 60, 70, 80, 100}) ? base.medallasTope : medallasTope;
        medallasNombres = medallasNombres == null || medallasNombres.length == 8 && "Giovanni".equals(medallasNombres[7]) ? base.medallasNombres : medallasNombres;
        misiones = misiones == null ? base.misiones : misiones;
        for (com.axelismon.serie.Misiones.Mision m : misiones) {
            if ("explorar".equals(m.id) && m.dinero == 1000) {
                m.dinero = 250; // pagaba demasiado por solo pasear
            }
        }
        recetasFuera = recetasFuera == null ? base.recetasFuera : recetasFuera;
        recetasPermitidas = recetasPermitidas == null ? base.recetasPermitidas : recetasPermitidas;
        tecnologia = tecnologia == null ? base.tecnologia : tecnologia;
        equipoMaximo = Math.clamp(equipoMaximo, 2, 8);
        teclasVistas = teclasVistas == null ? base.teclasVistas : teclasVistas;
        horaCambio = Math.floorMod(horaCambio, 24);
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
