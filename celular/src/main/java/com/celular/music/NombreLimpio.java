package com.celular.music;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Limpia nombres "feos" de canciones para buscar su letra: quita "(Official Video)", "[HD]", "(Letra)", números de pista, páginas de
 * descarga, "feat. X", y separa artista y título aunque vengan con otros guiones. Con eso arma varias formas de buscar, de la más exacta
 * a la más suelta. Sin nada de Minecraft (lo prueba {@code tests/LetrasTest}).
 */
public final class NombreLimpio {
    private NombreLimpio() {
    }

    /** Palabras que delatan un paréntesis o corchete de "basura" (se quita entero). */
    private static final String[] BASURA = {"official", "oficial", "video", "vídeo", "videoclip", "clip", "audio", "lyric", "lyrics", "letra",
            "letras", "hd", "hq", "4k", "8k", "1080", "720", "480", "320", "256", "128", "kbps", "mp3", "visualizer", "visualiser", "explicit",
            "explícito", "clean", "remaster", "remasterizado", "remastered", "full", "completa", "subtitulado", "subtitulada", "sub", "subs",
            "español", "english", "traducida", "traducción", "en vivo", "live session", "prod", "prod.", "produced", "music", "musica", "música",
            "y2mate", "yt1s", "ytmp3", "savefrom", "free download", "download", "descargar", "www", ".com", "topic", "vevo", "tiktok",
            "sped up", "slowed", "reverb", "nightcore", "8d", "bass boosted", "con letra", "with lyrics", "estreno", "premiere"};

    private static final Pattern PAREN = Pattern.compile("[\\(\\[\\{【「『〔][^\\)\\]\\}】」』〕]*[\\)\\]\\}】」』〕]");
    private static final Pattern PISTA = Pattern.compile("^(?:track\\s*)?\\d{1,3}\\s*(?:[-._)]\\s*|\\s+)(?=\\D)", Pattern.CASE_INSENSITIVE);
    /** Suelto: también "con X" / "with X", pero nunca al principio (para no romper "Con Calma"). */
    private static final Pattern FEAT = Pattern.compile("(?<=\\S)(?:\\s+|\\s*[\\(\\[]\\s*)(?:feat\\.?|ft\\.?|featuring|con|with|w/)\\s+[^\\)\\]]*[\\)\\]]?",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern FEAT_ESTRICTO = Pattern.compile("\\s*[\\(\\[]?\\s*(?:\\bfeat\\.?|\\bft\\.?|\\bfeaturing)\\s+[^\\)\\]]*[\\)\\]]?",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern SITIO = Pattern.compile("(?:www\\.)?[a-z0-9-]+\\.(?:com|net|org|io|me|cc|to|mx)\\b", Pattern.CASE_INSENSITIVE);
    private static final String[] SEPARADORES = {" - ", " – ", " — ", " ~ ", " | ", " -- ", " _ ", " // "};

    /** ¿Este pedacito entre paréntesis es basura? */
    static boolean basura(String dentro) {
        String d = dentro.toLowerCase(Locale.ROOT);
        for (String b : BASURA) {
            if (d.contains(b)) {
                return true;
            }
        }
        return d.matches("[\\s\\d.,:/-]*");   // solo números o fechas
    }

    /** Quita lo que estorba de un nombre (sin separar artista y título). {@code todo} = quita también paréntesis que no son basura. */
    public static String limpiar(String s, boolean todo) {
        if (s == null) {
            return "";
        }
        String t = s.replace('_', ' ').replace(' ', ' ').trim();
        // extensión que se haya colado
        t = t.replaceAll("(?i)\\.(mp3|ogg|wav|m4a|flac|lrc)$", "");
        // paréntesis y corchetes de basura (o todos)
        Matcher m = PAREN.matcher(t);
        StringBuilder b = new StringBuilder();
        while (m.find()) {
            String in = m.group();
            m.appendReplacement(b, todo || basura(in.substring(1, in.length() - 1)) ? " " : Matcher.quoteReplacement(in));
        }
        m.appendTail(b);
        t = b.toString();
        // páginas de descarga sueltas ("y2mate.com - ...")
        t = SITIO.matcher(t).replaceAll(" ");
        // número de pista al principio ("01 - ", "03. ", "Track 7 ")
        t = PISTA.matcher(t.trim()).replaceFirst("");
        // "Official Video" sin paréntesis al final
        t = t.replaceAll("(?i)\\s*[-|]?\\s*(official|oficial)\\s+(music\\s+)?(video|audio|lyric video|visualizer)\\s*$", "");
        t = t.replaceAll("(?i)\\s*[-|]?\\s*(video oficial|audio oficial|con letra|lyrics?|letra)\\s*$", "");
        // espacios, comillas y guiones sobrantes
        t = t.replaceAll("[\"“”«»]", "").replaceAll("\\s{2,}", " ").trim();
        t = t.replaceAll("^[-–—|~:.\\s]+|[-–—|~:\\s]+$", "").trim();
        return t;
    }

    /** {título, artista} a partir de un texto como "Artista - Título" (si no hay separador, artista = ""). */
    public static String[] partir(String s) {
        String t = limpiar(s, false);
        for (String sep : SEPARADORES) {
            int i = t.indexOf(sep);
            if (i > 0 && i + sep.length() < t.length()) {
                return new String[]{t.substring(i + sep.length()).trim(), t.substring(0, i).trim()};
            }
        }
        // "Artista-Título" sin espacios, solo si hay exactamente un guion entre letras
        int i = t.indexOf('-');
        if (i > 0 && i == t.lastIndexOf('-') && i < t.length() - 1 && Character.isLetter(t.charAt(i - 1)) && Character.isLetter(t.charAt(i + 1))
                && t.contains(" ")) {
            return new String[]{t.substring(i + 1).trim(), t.substring(0, i).trim()};
        }
        return new String[]{t, ""};
    }

    /** El título sin "feat. X" (y sin "con X" / "with X" si {@code suelto}). */
    public static String sinFeat(String s, boolean suelto) {
        return (suelto ? FEAT : FEAT_ESTRICTO).matcher(s == null ? "" : s).replaceAll("").replaceAll("\\s{2,}", " ").trim();
    }

    /** El primer artista de "A, B & C", "A x B", "A feat. B", "A y B". */
    public static String principal(String a) {
        if (a == null) {
            return "";
        }
        String t = sinFeat(a, false);
        String[] cortes = {",", " & ", " x ", " X ", " y ", " and ", " + ", " / ", ";"};
        for (String c : cortes) {
            int i = t.indexOf(c);
            if (i > 0) {
                t = t.substring(0, i);
            }
        }
        return t.trim();
    }

    /**
     * Las formas de buscar la canción, de la más exacta a la más suelta: {título, artista}. {@code archivo} es el nombre del archivo
     * (puede ser null).
     */
    public static List<String[]> variantes(String titulo, String artista, String archivo) {
        Set<String> vistos = new LinkedHashSet<>();
        List<String[]> out = new ArrayList<>();
        String ti = titulo == null ? "" : titulo.trim(), ar = artista == null ? "" : artista.trim();
        agregar(out, vistos, ti, ar);
        // el título trae "Artista - Título" adentro (el artista vacío o repetido)
        String[] pt = partir(ti);
        if (!pt[1].isEmpty() && (ar.isEmpty() || pt[1].equalsIgnoreCase(ar) || ar.toLowerCase(Locale.ROOT).contains("topic"))) {
            agregar(out, vistos, pt[0], pt[1]);
        }
        String cti = limpiar(pt[1].isEmpty() ? ti : pt[0], false);
        String car = limpiar(ar.isEmpty() || ar.toLowerCase(Locale.ROOT).endsWith("topic") ? pt[1] : ar, false)
                .replaceAll("(?i)\\s*-\\s*topic$|vevo$", "").trim();
        agregar(out, vistos, cti, car);
        agregar(out, vistos, sinFeat(cti, false), principal(car));
        agregar(out, vistos, limpiar(sinFeat(cti, true), true), principal(car));
        // del nombre del archivo
        if (archivo != null && !archivo.isBlank()) {
            String[] pa = partir(archivo);
            agregar(out, vistos, pa[0], pa[1]);
            agregar(out, vistos, limpiar(sinFeat(pa[0], true), true), principal(pa[1]));
            // al revés ("Título - Artista")
            if (!pa[1].isEmpty()) {
                agregar(out, vistos, pa[1], pa[0]);
            }
        }
        // al revés con las etiquetas
        if (!car.isEmpty()) {
            agregar(out, vistos, car, cti);
        }
        return out;
    }

    private static void agregar(List<String[]> out, Set<String> vistos, String t, String a) {
        t = t == null ? "" : t.trim();
        a = a == null ? "" : a.trim();
        if (t.isEmpty()) {
            return;
        }
        String k = t.toLowerCase(Locale.ROOT) + "\u0000" + a.toLowerCase(Locale.ROOT);
        if (vistos.add(k)) {
            out.add(new String[]{t, a});
        }
    }

    /** Texto para buscar todo junto (lo que se pone en la caja de "Buscar otra letra"): "artista título", ya limpios. */
    public static String consulta(String titulo, String artista, String archivo) {
        String ti = titulo == null ? "" : titulo.trim(), ar = artista == null ? "" : artista.trim();
        String[] pt = partir(ti);
        boolean dentro = !pt[1].isEmpty() && (ar.isEmpty() || pt[1].equalsIgnoreCase(ar) || ar.toLowerCase(Locale.ROOT).contains("topic"));
        String cti = limpiar(dentro ? pt[0] : ti, false);
        String car = limpiar(ar.isEmpty() || ar.toLowerCase(Locale.ROOT).endsWith("topic") ? pt[1] : ar, false)
                .replaceAll("(?i)\\s*-\\s*topic$|vevo$", "").trim();
        if (cti.isEmpty() && archivo != null) {
            String[] pa = partir(archivo);
            cti = pa[0];
            car = pa[1];
        }
        return (principal(car) + " " + sinFeat(cti, false)).trim();
    }
}
