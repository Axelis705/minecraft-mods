package com.celular.fit;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;

/**
 * La app de Actividad (como las de ejercicio): lo que hiciste cada día (pasos, distancia, bloques rotos, monstruos...), tus metas
 * (los tres anillos) y tus logros. Los números salen de las estadísticas de Minecraft: el celular las pide al servidor de vez en
 * cuando y aquí se suma lo que cambió desde la última vez. Se guarda en {@code .minecraft/celular/actividad.properties}. Sin nada de
 * Minecraft (lo prueba {@code tests/ActividadTest}).
 */
public final class Diario {
    /** Lo que se cuenta cada día (distancias en centímetros, "activo" en ticks). */
    public static final int PIE = 0, CORRE = 1, NADA = 2, ESCALA = 3, VUELA = 4, MONTA = 5, SALTOS = 6, BLOQUES = 7, MONSTRUOS = 8,
            PESCA = 9, ACTIVO = 10, N = 11;
    /** Los que vienen de las estadísticas (todos menos "activo", que lo mide el celular). */
    public static final int STATS = 10;
    /** Centímetros por paso (un paso normal de una persona). */
    public static final int CM_PASO = 75;

    /** Un día: la fecha (aaaa-mm-dd) y lo que se hizo. */
    public static final class Dia {
        public final String fecha;
        public final long[] v = new long[N];

        Dia(String fecha) {
            this.fecha = fecha;
        }

        public long pasos() {
            return v[PIE] / CM_PASO;
        }

        public int minutos() {
            return (int) (v[ACTIVO] / 1200);
        }

        public long bloques() {
            return v[BLOQUES];
        }

        /** Metros recorridos de todas las formas (a pie, nadando, escalando, volando y montado). */
        public long metros() {
            return (v[PIE] + v[NADA] + v[ESCALA] + v[VUELA] + v[MONTA]) / 100;
        }

        /** Energía de juego (no son calorías de verdad: es para divertirse). */
        public int calorias() {
            double k = v[PIE] / 100.0 * 0.05 + v[CORRE] / 100.0 * 0.03 + v[NADA] / 100.0 * 0.10 + v[ESCALA] / 100.0 * 0.40
                    + v[SALTOS] * 0.15 + v[BLOQUES] * 0.25 + v[MONSTRUOS] * 1.5 + v[ACTIVO] / 1200.0;
            return (int) Math.round(k);
        }
    }

    /** Los logros: id, campo que miran, si es "en un día" (true) o "en total" (false), y cuánto hace falta (en la unidad del campo). */
    public static final String[] LOGROS = {"pasos_1k", "pasos_10k", "maraton", "minero", "minero_total", "cazador", "nadador", "piloto",
            "jinete", "saltarin", "escalador", "pescador", "anillos", "racha3", "racha7"};
    private static final int[] L_CAMPO = {PIE, PIE, PIE, BLOQUES, BLOQUES, MONSTRUOS, NADA, VUELA, MONTA, SALTOS, ESCALA, PESCA, -1, -2, -3};
    private static final boolean[] L_DIA = {true, true, false, true, false, true, false, false, false, true, false, false, true, true, true};
    private static final long[] L_META = {1000L * CM_PASO, 10000L * CM_PASO, 42_195_00L, 500, 10_000, 50, 1000_00L, 10_000_00L, 5000_00L, 1000,
            200_00L, 20, 1, 3, 7};

    public final TreeMap<String, Dia> dias = new TreeMap<>();
    public final long[] total = new long[N];
    /** Metas: pasos, bloques y minutos activos por día. */
    public int metaPasos = 5000, metaBloques = 100, metaMinutos = 30;
    /** Logros conseguidos: id → fecha. */
    public final Map<String, String> logros = new LinkedHashMap<>();

    /** Lo último que dijeron las estadísticas en esta partida (null = aún no llegan). */
    private long[] ultimo;
    private boolean cambio;

    // ------------------------------------------------------------------ sumar

    public Dia dia(LocalDate f) {
        return dias.computeIfAbsent(f.toString(), Dia::new);
    }

    /** Se entró a otro mundo o servidor: las estadísticas vuelven a empezar (la primera vez solo se toman de referencia). */
    public void nuevaPartida() {
        ultimo = null;
    }

    public boolean listo() {
        return ultimo != null;
    }

    /**
     * Llegaron las estadísticas (los totales de siempre, uno por campo hasta {@link #STATS}). La primera vez de cada partida solo se
     * guardan; después se suma lo que subió. Si algo bajó (otro jugador, o se borraron), se toma de nuevo como referencia.
     *
     * @return lo que pasó: "anillo:pasos", "anillo:bloques", "anillo:minutos", "logro:id"
     */
    public List<String> stats(long[] totales, LocalDate hoy) {
        List<String> ev = new ArrayList<>();
        if (ultimo == null) {
            ultimo = totales.clone();
            return ev;
        }
        Dia d = dia(hoy);
        boolean[] antes = anillos(d);
        for (int i = 0; i < STATS && i < totales.length; i++) {
            long delta = totales[i] - ultimo[i];
            ultimo[i] = totales[i];
            if (delta <= 0) {
                continue;
            }
            d.v[i] += delta;
            total[i] += delta;
            cambio = true;
        }
        eventos(d, antes, ev);
        return ev;
    }

    /** El celular vio que te moviste o rompiste algo durante {@code ticks} ticks. */
    public List<String> activo(int ticks, LocalDate hoy) {
        List<String> ev = new ArrayList<>();
        if (ticks <= 0) {
            return ev;
        }
        Dia d = dia(hoy);
        boolean[] antes = anillos(d);
        d.v[ACTIVO] += ticks;
        total[ACTIVO] += ticks;
        cambio = true;
        eventos(d, antes, ev);
        return ev;
    }

    /** Pasos, bloques y minutos: ¿se cumplió la meta? */
    public boolean[] anillos(Dia d) {
        return new boolean[]{d.pasos() >= metaPasos, d.bloques() >= metaBloques, d.minutos() >= metaMinutos};
    }

    /** Cuánto lleva de cada meta (0..; 1 = cumplida). */
    public float[] avance(Dia d) {
        return new float[]{d.pasos() / (float) Math.max(1, metaPasos), d.bloques() / (float) Math.max(1, metaBloques),
                d.v[ACTIVO] / 1200F / Math.max(1, metaMinutos)};
    }

    private void eventos(Dia d, boolean[] antes, List<String> ev) {
        boolean[] ahora = anillos(d);
        String[] nombres = {"pasos", "bloques", "minutos"};
        for (int i = 0; i < 3; i++) {
            if (ahora[i] && !antes[i]) {
                ev.add("anillo:" + nombres[i]);
            }
        }
        for (int i = 0; i < LOGROS.length; i++) {
            if (!logros.containsKey(LOGROS[i]) && cumple(i, d)) {
                logros.put(LOGROS[i], d.fecha);
                ev.add("logro:" + LOGROS[i]);
                cambio = true;
            }
        }
    }

    private boolean cumple(int i, Dia d) {
        int c = L_CAMPO[i];
        if (c >= 0) {
            return (L_DIA[i] ? d.v[c] : total[c]) >= L_META[i];
        }
        // los de anillos: hoy los tres, y las rachas de días seguidos
        return racha(d) >= L_META[i];
    }

    /** Cuántos días seguidos (terminando en este) se cerraron los tres anillos. */
    public int racha(Dia d) {
        int n = 0;
        LocalDate f = LocalDate.parse(d.fecha);
        while (true) {
            Dia x = dias.get(f.toString());
            if (x == null) {
                return n;
            }
            boolean[] a = anillos(x);
            if (!(a[0] && a[1] && a[2])) {
                return n;
            }
            n++;
            f = f.minusDays(1);
        }
    }

    /** Lo que lleva de un logro, de 0 a 1 (para la barrita). */
    public float progreso(String id, Dia hoy) {
        for (int i = 0; i < LOGROS.length; i++) {
            if (LOGROS[i].equals(id)) {
                if (logros.containsKey(id)) {
                    return 1F;
                }
                int c = L_CAMPO[i];
                double v = c >= 0 ? (L_DIA[i] ? hoy.v[c] : total[c]) : racha(hoy);
                return (float) Math.min(1, v / L_META[i]);
            }
        }
        return 0F;
    }

    /** Los últimos {@code n} días (del más viejo a hoy; los que no jugaste salen en cero). */
    public List<Dia> ultimos(int n, LocalDate hoy) {
        List<Dia> out = new ArrayList<>();
        for (int i = n - 1; i >= 0; i--) {
            String f = hoy.minusDays(i).toString();
            Dia d = dias.get(f);
            out.add(d != null ? d : new Dia(f));
        }
        return out;
    }

    public boolean cambio() {
        return cambio;
    }

    // ------------------------------------------------------------------ guardar

    public void guardar(Path f) throws IOException {
        Properties p = new Properties();
        p.setProperty("metas", metaPasos + "," + metaBloques + "," + metaMinutos);
        p.setProperty("total", junta(total));
        // se guardan los últimos 400 días
        int skip = Math.max(0, dias.size() - 400);
        for (Dia d : dias.values()) {
            if (skip-- > 0) {
                continue;
            }
            p.setProperty("dia." + d.fecha, junta(d.v));
        }
        for (Map.Entry<String, String> e : logros.entrySet()) {
            p.setProperty("logro." + e.getKey(), e.getValue());
        }
        Files.createDirectories(f.getParent());
        Path tmp = f.resolveSibling(f.getFileName() + ".tmp");
        try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
            p.store(w, "Celular: app de Actividad");
        }
        Files.move(tmp, f, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        cambio = false;
    }

    public static Diario cargar(Path f) {
        Diario d = new Diario();
        if (f == null || !Files.isRegularFile(f)) {
            return d;
        }
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
            p.load(r);
        } catch (IOException | IllegalArgumentException e) {
            return d;
        }
        long[] m = parte(p.getProperty("metas", ""), 3);
        if (m[0] > 0) {
            d.metaPasos = (int) m[0];
        }
        if (m[1] > 0) {
            d.metaBloques = (int) m[1];
        }
        if (m[2] > 0) {
            d.metaMinutos = (int) m[2];
        }
        System.arraycopy(parte(p.getProperty("total", ""), N), 0, d.total, 0, N);
        for (String k : p.stringPropertyNames()) {
            if (k.startsWith("dia.")) {
                String fecha = k.substring(4);
                try {
                    LocalDate.parse(fecha);
                } catch (RuntimeException e) {
                    continue;
                }
                Dia x = new Dia(fecha);
                System.arraycopy(parte(p.getProperty(k), N), 0, x.v, 0, N);
                d.dias.put(fecha, x);
            } else if (k.startsWith("logro.")) {
                d.logros.put(k.substring(6), p.getProperty(k));
            }
        }
        return d;
    }

    private static String junta(long[] v) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < v.length; i++) {
            if (i > 0) {
                b.append(',');
            }
            b.append(v[i]);
        }
        return b.toString();
    }

    private static long[] parte(String s, int n) {
        long[] out = new long[n];
        String[] a = s.split(",");
        for (int i = 0; i < n && i < a.length; i++) {
            try {
                out[i] = Math.max(0, Long.parseLong(a[i].trim()));
            } catch (NumberFormatException ignored) {
            }
        }
        return out;
    }
}
