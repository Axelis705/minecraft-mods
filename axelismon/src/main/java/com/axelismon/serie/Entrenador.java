package com.axelismon.serie;

import com.axelismon.Axelismon;
import com.google.gson.Gson;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Un líder o ayudante, como está escrito en data/axelismon/entrenadores.json (dentro del mod). Su equipo lo lee Cobblemon de data/axelismon/npcs. */
public final class Entrenador {
    public String id = "";
    public String nombre = "";
    public String rango = "";
    public String color = "FFFFFF";
    /** De qué gimnasio es: solo pelea desde ese día de la serie. */
    public int gimnasio = 1;
    /** El líder da la medalla; los ayudantes no. */
    public boolean lider;
    public boolean delgado;
    /** Es el vigía de la torre de su zona: al vencerlo se descubre esa parte del mapa. */
    public boolean torre;
    /** Vive en un campamento: se puede pelear desde el primer día y paga una vez al día. */
    public boolean campamento;
    /** No pelea, atiende algo: "permisos" (la ventanilla del ayuntamiento). */
    public String oficio = "";
    public float tono = 1;
    /** A quiénes hay que vencer antes. */
    public List<String> necesita = List.of();
    public List<String> equipo = List.of();
    /** x y z y hacia dónde mira. */
    public double[] puesto = new double[4];
    public Map<String, List<String>> textos = Map.of();
    /** La primera vez que se le gana. */
    public Premio premio = new Premio();
    /** Las siguientes, una vez al día (null = nada). */
    public Premio diario;

    /** Cambia cuando cambia su ficha o su skin, para volver a crear al personaje que ya está en el mundo. */
    transient String huella = "";
    transient byte[] skin = new byte[0];

    public static final class Premio {
        public long dinero;
        public Map<String, Integer> objetos = Map.of();
        /** Probabilidad (0 a 1) de que además salga una llave. */
        public double llave;
    }

    public int color() {
        return Integer.parseInt(color, 16);
    }

    public byte[] skin() {
        return skin;
    }

    private static final Map<String, Entrenador> TODOS = new LinkedHashMap<>();

    public static Map<String, Entrenador> todos() {
        if (TODOS.isEmpty()) {
            try (InputStream in = Entrenador.class.getResourceAsStream("/data/axelismon/entrenadores.json")) {
                Gson g = new Gson();
                for (Entrenador e : g.fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), Entrenador[].class)) {
                    try (InputStream s = Entrenador.class.getResourceAsStream("/assets/axelismon/lideres/" + e.id + ".png")) {
                        e.skin = s.readAllBytes();
                    }
                    e.huella = "axelismon_v" + Integer.toHexString(g.toJson(e).hashCode() * 31 + java.util.Arrays.hashCode(e.skin));
                    TODOS.put(e.id, e);
                }
            } catch (Exception x) {
                Axelismon.LOG.error("[Axelismon] No se pudieron leer los líderes", x);
            }
        }
        return TODOS;
    }
}
