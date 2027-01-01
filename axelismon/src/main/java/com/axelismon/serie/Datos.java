package com.axelismon.serie;

import com.axelismon.Axelismon;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Lo que recuerda la serie, en {@code <mundo>/axelismon/serie.json}: el día, el tiempo jugado, las minas y los giros de la ruleta. */
public final class Datos {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    /** Fecha (AAAA-MM-DD) del día 1; vacío = la serie no ha empezado. */
    public String inicio = "";
    /** Días que se sumaron o restaron a mano. */
    public int ajuste;
    /** Si no es 0, la serie está en pausa en ese día. */
    public int pausadaEn;
    public Map<String, Jugador> jugadores = new HashMap<>();
    public Map<String, Zona> minas = new HashMap<>();
    public Map<String, Parcela> parcelas = new java.util.LinkedHashMap<>();
    public Map<String, Lugar> lugares = new java.util.LinkedHashMap<>();
    public Map<String, Cupula> cupulas = new java.util.LinkedHashMap<>();
    /** Dónde está parado cada líder o ayudante. */
    public Map<String, Puesto> lideres = new java.util.LinkedHashMap<>();
    /** Las cajas de fábrica que ya se pusieron en la isla. */
    public java.util.Set<String> cajasPuestas = new java.util.HashSet<>();
    public boolean islaProtegida;
    /** Las construcciones que trae la isla no se pueden romper (ver Proteccion). */
    public boolean estructuras = true;
    /** Ya se quitaron las algas con las que se señaló el banco. */
    public boolean sinAlgas;
    /** Sin carteles: se quitan de cada pedazo de la isla la primera vez que se carga. */
    public boolean sinCarteles;
    /** Qué pedazos ya se limpiaron. */
    public java.util.Set<Long> limpios = new java.util.HashSet<>();
    /** Qué pedazos ya tienen arreglado lo que flotaba (ver Arreglos). */
    public java.util.Set<Long> arreglados = new java.util.HashSet<>();
    /** Qué pedazos del centro comercial ya tienen el diseño nuevo. */
    public java.util.Set<Long> mercado = new java.util.HashSet<>();
    /** Las torres de la 1.11.0, que estaban adentro de las ciudades: qué pedazos las tienen todavía. */
    public java.util.Set<Long> torres = new java.util.HashSet<>();
    public java.util.Set<Long> arboles = new java.util.HashSet<>();
    /** Las de la 1.12.0, que estaban junto al camino: igual, lo que falta quitar. */
    public java.util.Set<Long> torresAfuera = new java.util.HashSet<>();
    public java.util.Set<Long> claros = new java.util.HashSet<>();
    /** Qué pedazos ya tienen su torre de las de ahora (lejos, con campamento y sendero), y cuáles quedaron sin los árboles que la tapaban. */
    public java.util.Set<Long> torresLejos = new java.util.HashSet<>();
    public java.util.Set<Long> clarosLejos = new java.util.HashSet<>();
    /** Las paradas de la 1.13.0: qué pedazos las tienen todavía. */
    public java.util.Set<Long> paradas = new java.util.HashSet<>();
    /** Qué pedazos ya tienen su parada del viaje rápido de las de ahora. */
    public java.util.Set<Long> paradasNuevas = new java.util.HashSet<>();
    /** Qué pedazos ya tienen su campamento o su ruina (ver Lugares). */
    public java.util.Set<Long> campamentos = new java.util.HashSet<>();
    /** Qué pedazos ya se repasaron (cercas unidas, árboles completos, retoños: ver Repaso). */
    public java.util.Set<Long> repasados = new java.util.HashSet<>();
    /** Sube cuando cambian los nombres o las reglas de la isla, para poner al día los mundos ya preparados. */
    public int version;
    public java.util.List<Equipos.Equipo> equipos = new java.util.ArrayList<>();

    public static final class Jugador {
        public String nombre = "";
        /** A qué día pertenecen los segundos usados. */
        public String fecha = "";
        public long segundos;
        /** Segundos regalados (o quitados) para ese día. */
        public long extra;
        public String ultimoGiro = "";
        public int girosExtra;
        /** Premio ya ganado que falta entregar (si se desconectó a medio giro). */
        public Ruleta.Premio pendiente;
        public java.util.Set<String> descubiertos = new java.util.LinkedHashSet<>();
        public String fechaMisiones = "";
        public Map<String, Integer> misiones = new java.util.LinkedHashMap<>();
        /** Entrenadores vencidos → qué día dieron premio por última vez. */
        public Map<String, String> vencidos = new java.util.LinkedHashMap<>();
        public boolean pokeBalls;
        /** Qué paradas del viaje rápido ya reclamó. */
        public java.util.Set<Integer> paradas = new java.util.TreeSet<>();
        /** Ya compró el permiso para volar en sus propios Pokémon. */
        public boolean permisoVuelo;
        public boolean permisoTierra;
        public boolean permisoAgua;
        /** De qué zonas ya tiene el mapa. */
        public java.util.Set<Integer> mapas = new java.util.TreeSet<>();
        /** Premios de cajas ya ganados que faltan entregar (la caja todavía se está abriendo, o se desconectó). */
        public java.util.List<Cajas.Premio> porEntregar = new java.util.ArrayList<>();
        /** Cuántas cajas de cada tipo lleva sin un premio épico o mejor. */
        public Map<String, Integer> sinSuerte = new java.util.LinkedHashMap<>();
    }

    public static class Zona {
        public String mundo = "";
        public int[] min = new int[3];
        public int[] max = new int[3];
        /** Minerales rotos: "x y z" → cuándo vuelven (milisegundos). */
        public Map<String, Long> pendientes = new HashMap<>();

        public boolean contiene(net.minecraft.world.level.Level w, net.minecraft.core.BlockPos p) {
            return p.getX() >= min[0] && p.getX() <= max[0] && p.getY() >= min[1] && p.getY() <= max[1] && p.getZ() >= min[2] && p.getZ() <= max[2]
                    && w.dimension().location().toString().equals(mundo);
        }

        public void poner(net.minecraft.world.level.Level w, net.minecraft.core.BlockPos a, net.minecraft.core.BlockPos b) {
            mundo = w.dimension().location().toString();
            min = new int[]{Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ())};
            max = new int[]{Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ())};
        }

        public boolean choca(Zona o) {
            for (int i = 0; i < 3; i++) {
                if (max[i] < o.min[i] || min[i] > o.max[i]) {
                    return false;
                }
            }
            return mundo.equals(o.mundo);
        }

        public List<String> listos(long ahora) {
            List<String> l = new ArrayList<>();
            pendientes.forEach((k, v) -> {
                if (v <= ahora) {
                    l.add(k);
                }
            });
            return l;
        }
    }

    public static final class Puesto {
        public String mundo = "minecraft:overworld";
        public double x;
        public double y;
        public double z;
        /** Hacia dónde mira: 0 sur, 90 oeste, 180 norte, 270 este. */
        public float giro;
        /** El personaje que está ahí ahora. */
        public String quien = "";
    }

    /** Un lugar por descubrir. */
    public static final class Lugar extends Zona {
        /** Cómo se llama para los jugadores (vacío = la clave). */
        public String titulo = "";
        public long premio;
        public boolean secreto;
    }

    /** Una zona donde no se entra hasta su día y con su medalla. */
    public static final class Cupula {
        public int x0;
        public int z0;
        public int x1;
        public int z1;
        public int dia = 1;
        public int medalla;
        public int suelo = 70;
        public String titulo = "";
        /** "abierta" o "cerrada" a mano; vacío = según el día y la medalla. */
        public String forzada = "";
    }

    public static final class Parcela extends Zona {
        public long precio;
        /** Cada cuántos días se cobra la renta (0 = se compra para siempre). */
        public int dias;
        public String dueno;
        public String nombreDueno;
        public long vence;
        public Map<String, String> amigos = new HashMap<>();

        public boolean esDe(java.util.UUID id) {
            return id.toString().equals(dueno) || dueno != null && amigos.containsKey(id.toString());
        }

        public void soltar() {
            dueno = null;
            nombreDueno = null;
            vence = 0;
            amigos.clear();
        }
    }

    private static Datos actual = new Datos();
    private static Path archivo;
    private static boolean sucio;

    public static Datos get() {
        return actual;
    }

    public static Jugador jugador(java.util.UUID id) {
        return actual.jugadores.computeIfAbsent(id.toString(), k -> new Jugador());
    }

    public static void cambio() {
        sucio = true;
    }

    public static void abrir(MinecraftServer s) {
        archivo = s.getWorldPath(LevelResource.ROOT).resolve("axelismon").resolve("serie.json");
        actual = new Datos();
        if (Files.exists(archivo)) {
            try {
                Datos d = GSON.fromJson(Files.readString(archivo, StandardCharsets.UTF_8), Datos.class);
                if (d != null) {
                    actual = d;
                    Isla.alDia(d);
                }
            } catch (Exception e) {
                Axelismon.LOG.error("[Axelismon] No se pudo leer {}: {}. Se guarda aparte como serie.json.danado", archivo, e.toString());
                try {
                    Files.copy(archivo, archivo.resolveSibling("serie.json.danado"), StandardCopyOption.REPLACE_EXISTING);
                } catch (Exception ignorado) {
                    // ya se avisó arriba
                }
            }
        }
    }

    public static void guardar(boolean siempre) {
        if (archivo == null || !(sucio || siempre)) {
            return;
        }
        sucio = false;
        try {
            Files.createDirectories(archivo.getParent());
            Path tmp = archivo.resolveSibling("serie.json.tmp");
            Files.writeString(tmp, GSON.toJson(actual), StandardCharsets.UTF_8);
            Files.move(tmp, archivo, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            sucio = true;
            Axelismon.LOG.error("[Axelismon] No se pudo guardar {}: {}", archivo, e.toString());
        }
    }
}
