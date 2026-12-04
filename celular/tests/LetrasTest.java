import com.celular.music.Letra;
import com.celular.music.Letras;
import com.celular.music.NombreLimpio;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Letras de las canciones: leer LRC (varias marcas, offset, palabras con tiempo), letra sin tiempos, buscar un .lrc junto a la
 * canción, la letra guardada dentro de un MP3 (USLT y SYLT) y la respuesta de LRCLIB (sin internet: se prueba el JSON). Las letras
 * de prueba son inventadas.
 */
public class LetrasTest {
    static void check(boolean ok, String what) {
        if (!ok) {
            throw new AssertionError(what);
        }
        System.out.println("  ok: " + what);
    }

    static boolean near(double a, double b) {
        return Math.abs(a - b) < 0.011;
    }

    public static void main(String[] a) throws Exception {
        System.out.println("LetrasTest");
        String lrc = "[ti:Prueba]\n[ar:Celular]\n[offset:+200]\n"
                + "[00:01.50]Hola desde el celular\n"
                + "[00:04.00][00:20.00]Esta línea se repite\n"
                + "[00:08.25]<00:08.25>Cada <00:08.75>palabra <00:09.10>con <00:09.60>tiempo\n"
                + "\n[00:12.00]Última línea\n";
        Letra l = Letra.lrc(lrc);
        check(l != null && l.sincronizada, "lee el LRC");
        check(l.lineas.size() == 5, "5 líneas (una repetida dos veces): " + l.lineas.size());
        check(near(l.lineas.get(0).t, 1.3), "offset +200 ms adelanta la línea (" + l.lineas.get(0).t + ")");
        check(l.lineas.get(0).texto.equals("Hola desde el celular"), "texto de la línea");
        check(near(l.lineas.get(4).t, 19.8) && l.lineas.get(4).texto.equals("Esta línea se repite"), "la línea repetida va al final");
        Letra.Linea w = l.lineas.get(2);
        check(w.texto.equals("Cada palabra con tiempo") && w.tPalabras != null && near(w.tPalabras[1], 8.55), "palabras con tiempo");
        check(l.linea(0.5) == -1 && l.linea(1.3) == 0 && l.linea(5) == 1 && l.linea(100) == 4, "en qué línea vamos");
        double[] ts = l.tiempos(0, 6);
        check(ts.length == 4 && near(ts[0], 1.3) && ts[1] > ts[0] && ts[3] < l.fin(0, 6), "palabras repartidas en la línea");
        check(near(l.fin(3, 6), 17.8), "una línea dura como mucho 6 s (" + l.fin(3, 6) + ")");
        Letra back = Letra.lrc(l.aLrc());
        check(back != null && back.lineas.size() == 5 && near(back.lineas.get(1).t, 3.8), "se guarda y se vuelve a leer");

        Letra p = Letra.plana("Primera\n\nSegunda\nTercera\n", 100);
        check(p != null && !p.sincronizada && p.lineas.size() == 3 && near(p.lineas.get(0).t, 7) && p.lineas.get(2).t < 93, "letra sin tiempos repartida");
        check(Letra.de("[00:01.00]Con tiempo", 10).sincronizada && !Letra.de("Sin tiempo", 10).sincronizada, "elige LRC o texto");
        check(Letra.lrc("solo texto sin marcas") == null, "un texto sin marcas no es LRC");

        // .lrc junto a la canción y la caché
        Path dir = Files.createTempDirectory("letras");
        Path song = dir.resolve("Artista - Cancion.mp3");
        Files.write(song, new byte[64]);
        Files.writeString(dir.resolve("Artista - Cancion.lrc"), "﻿[00:02.00]Desde el archivo\n");
        Letras.internet = false;
        Letras.cache = dir.resolve("cache");
        Letra f = Letras.buscar(new Letras.Pedido("x1", song, "mp3", "Cancion", "Artista", 60));
        check(f != null && f.origen.equals("archivo") && f.lineas.get(0).texto.equals("Desde el archivo"), "lee el .lrc de al lado (con BOM)");
        Files.createDirectories(Letras.cache);
        Files.writeString(Letras.cache.resolve("x2.lrc"), "[00:03.00]De la caché\n");
        Letra c = Letras.buscar(new Letras.Pedido("x2", dir.resolve("otra.mp3"), "mp3", "Otra", "", 60));
        check(c != null && c.origen.equals("cache"), "lee la caché");
        check(Letras.buscar(new Letras.Pedido("x3", null, "", "Nada", "", 60)) == null, "sin internet y sin archivo: no hay letra");

        // letra dentro del MP3: USLT (texto con tiempos) y SYLT (tiempos en ms)
        Path m1 = dir.resolve("uslt.mp3");
        Files.write(m1, mp3(frame("USLT", uslt("[00:05.00]Letra guardada en el MP3"))));
        Letra u = Letras.buscar(new Letras.Pedido("u", m1, "mp3", "", "", 60));
        check(u != null && u.origen.equals("mp3") && near(u.lineas.get(0).t, 5) && u.lineas.get(0).texto.equals("Letra guardada en el MP3"), "USLT del MP3");
        Path m2 = dir.resolve("sylt.mp3");
        Files.write(m2, mp3(frame("SYLT", sylt(new String[]{"Primera ", "línea", "\nSegunda ", "línea"}, new int[]{1000, 1500, 4000, 4600}))));
        Letra s = Letras.buscar(new Letras.Pedido("s", m2, "mp3", "", "", 60));
        check(s != null && s.lineas.size() == 2 && near(s.lineas.get(1).t, 4) && s.lineas.get(1).texto.equals("Segunda línea"), "SYLT del MP3");

        // respuestas de LRCLIB
        String json = "[{\"id\":1,\"trackName\":\"Cancion\",\"duration\":215.0,\"instrumental\":false,\"plainLyrics\":\"A\\nB\",\"syncedLyrics\":null},"
                + "{\"id\":2,\"trackName\":\"Cancion\",\"duration\":181.0,\"instrumental\":false,\"plainLyrics\":\"x\",\"syncedLyrics\":\"[00:01.00]Con \\u00e1cento\\n[00:02.00]y \\\"comillas\\\"\"},"
                + "{\"id\":3,\"trackName\":\"Cancion\",\"duration\":180.0,\"instrumental\":true,\"plainLyrics\":null,\"syncedLyrics\":null}]";
        String[] best = mejorDe(json, 180);
        check(best != null && best[0] != null && best[0].contains("Con ácento") && best[0].contains("\"comillas\""), "elige la versión con tiempos y la duración que cuadra");
        check(mejorDe(json, 0) != null, "sin duración también elige");
        check(mejorDe("[]", 100) == null, "sin resultados");
        nombresFeos();
        servidorFalso();
        // internet (opcional: si LRCLIB no responde no es un fallo). Una canción de dominio público.
        if (a.length > 0 && a[0].equals("--internet")) {
            Letras.internet = true;
            Letras.cache = null;
            try {
                Letra net = Letras.buscar(new Letras.Pedido("net", null, "", "Amazing Grace", "", 0));
                System.out.println("  internet: " + (net == null ? "sin letra" : net.lineas.size() + " líneas, con tiempos: " + net.sincronizada));
            } catch (Exception e) {
                System.out.println("  internet: no respondió (" + e + ")");
            }
        }
        System.out.println("LetrasTest OK");
    }

    /** Nombres "feos" de archivo: se limpian y se separan bien. */
    static void nombresFeos() {
        String[] r = NombreLimpio.partir("01 - Bad Bunny - Tití Me Preguntó (Official Video) [HD].mp3");
        check(r[0].equals("Tití Me Preguntó") && r[1].equals("Bad Bunny"), "número de pista, (Official Video) y [HD]: " + r[0] + " / " + r[1]);
        r = NombreLimpio.partir("Artista_-_Cancion_(Letra)");
        check(r[0].equals("Cancion") && r[1].equals("Artista"), "guiones bajos y (Letra): " + r[0] + " / " + r[1]);
        r = NombreLimpio.partir("y2mate.com - Grupo Ejemplo - Mi Canción (Video Oficial)");
        check(r[0].equals("Mi Canción") && r[1].equals("Grupo Ejemplo"), "página de descarga: " + r[0] + " / " + r[1]);
        r = NombreLimpio.partir("Cantante – Tema Bonito | Official Lyric Video");
        check(r[0].equals("Tema Bonito") && r[1].equals("Cantante"), "raya larga y 'Official Lyric Video' suelto: " + r[0] + " / " + r[1]);
        check(NombreLimpio.limpiar("Canción (Remix)", false).equals("Canción (Remix)"), "un (Remix) no es basura");
        check(NombreLimpio.limpiar("Canción (Remix)", true).equals("Canción"), "suelto: quita todos los paréntesis");
        check(NombreLimpio.sinFeat("Canción (feat. Otro Cantante)", false).equals("Canción"), "quita (feat. X)");
        check(NombreLimpio.sinFeat("Canción ft. Otro", false).equals("Canción"), "quita ft. X");
        check(NombreLimpio.sinFeat("Con Calma", true).equals("Con Calma"), "no quita 'Con' al principio");
        check(NombreLimpio.sinFeat("Bailando con Alguien", false).equals("Bailando con Alguien"), "estricto: deja 'con'");
        check(NombreLimpio.principal("Artista Uno, Artista Dos & Tres").equals("Artista Uno"), "primer artista");
        check(NombreLimpio.principal("Uno x Dos").equals("Uno"), "primer artista (x)");
        java.util.List<String[]> v = NombreLimpio.variantes("Mi Canción (Official Video)", "Artista - Topic", "Artista - Mi Canción.mp3");
        boolean limpia = false;
        for (String[] x : v) {
            limpia |= x[0].equals("Mi Canción") && x[1].equals("Artista");
        }
        check(limpia && v.size() >= 3, "variantes: incluye la limpia (" + v.size() + " formas)");
        java.util.List<String[]> w = NombreLimpio.variantes("Grupo - Tema", "", "pista7.mp3");
        check(w.size() >= 2 && w.get(1)[0].equals("Tema") && w.get(1)[1].equals("Grupo"), "título con 'Artista - Título' adentro y sin artista");
        check(NombreLimpio.consulta("Y Ahora", "Vangan", null).equals("Vangan Y Ahora"), "caja: artista y título ya limpios no se voltean ("
                + NombreLimpio.consulta("Y Ahora", "Vangan", null) + ")");
        check(NombreLimpio.consulta("", "", "05 - Grupo - Tema (Audio).mp3").equals("Grupo Tema"), "caja: sin etiquetas, del nombre del archivo");
        check(NombreLimpio.consulta("Tema (feat. Otro) [HD]", "Grupo, Otro", null).equals("Grupo Tema"), "texto para la caja de búsqueda: "
                + NombreLimpio.consulta("Tema (feat. Otro) [HD]", "Grupo, Otro", null));
    }

    /** Un LRCLIB de mentira en esta PC: la primera forma no encuentra nada y la limpia sí. También elegir otra letra y "Sin letra". */
    static void servidorFalso() throws Exception {
        com.sun.net.httpserver.HttpServer srv = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        java.util.List<String> pedidos = java.util.Collections.synchronizedList(new java.util.ArrayList<>());
        String bueno = "{\"id\":7,\"trackName\":\"Mi Cancion\",\"artistName\":\"Artista\",\"albumName\":\"Disco\",\"duration\":200.0,"
                + "\"instrumental\":false,\"plainLyrics\":\"Linea uno\\nLinea dos\",\"syncedLyrics\":\"[00:01.00]Linea uno\\n[00:03.00]Linea dos\"}";
        String otro = "{\"id\":8,\"trackName\":\"Mi Cancion (en vivo)\",\"artistName\":\"Artista\",\"albumName\":\"\",\"duration\":260.0,"
                + "\"instrumental\":false,\"plainLyrics\":\"Otra version\",\"syncedLyrics\":null}";
        srv.createContext("/api/", ex -> {
            String q = java.net.URLDecoder.decode(ex.getRequestURI().getRawQuery() == null ? "" : ex.getRequestURI().getRawQuery(), StandardCharsets.UTF_8);
            String path = ex.getRequestURI().getPath();
            pedidos.add(path + "?" + q);
            String body;
            int code = 200;
            boolean limpio = q.contains("track_name=Mi Canción") && !q.contains("Official") || q.contains("q=") && q.contains("Mi Canción");
            if (path.equals("/api/get")) {
                code = limpio && q.contains("artist_name=Artista&") ? 200 : 404;
                body = code == 200 ? bueno : "{\"code\":404}";
            } else {
                body = limpio ? "[" + bueno + "," + otro + "]" : "[]";
            }
            byte[] b = body.getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(code, b.length);
            ex.getResponseBody().write(b);
            ex.close();
        });
        srv.start();
        String antes = Letras.servidor;
        Path dir = Files.createTempDirectory("letras-cache");
        try {
            Letras.servidor = "http://127.0.0.1:" + srv.getAddress().getPort();
            Letras.internet = true;
            Letras.cache = dir;
            Letras.Pedido p = new Letras.Pedido("feo1", null, "mp3", "Mi Canción (Official Video) [HD]", "Artista - Topic", 200,
                    "03 - Artista - Mi Canción (Official Video).mp3");
            Letra l = Letras.buscar(p);
            check(l != null && l.sincronizada && l.lineas.size() == 2, "nombre feo: la encuentra probando otra forma (" + pedidos.size() + " pedidos)");
            check(pedidos.size() >= 2 && pedidos.size() <= 10, "no pregunta de más: " + pedidos.size());
            java.util.List<Letras.Opcion> ops = Letras.opciones(p, null);
            check(ops.size() == 2 && ops.get(0).sincronizada() && ops.get(0).segundos == 200, "opciones: primero la de tiempos y misma duración");
            Letra e = Letras.elegir(p, ops.get(1));
            check(e != null && !e.sincronizada && Letras.eleccion(p).equals("letra"), "elegir otra letra (sin tiempos)");
            Letra again = Letras.buscar(p);
            check(again != null && again.origen.equals("elegida") && again.lineas.get(0).texto.equals("Otra version"), "la elegida gana después");
            Letras.quitar(p);
            check(Letras.buscar(p) == null && Letras.eleccion(p).equals("ninguna") && Letras.estado(p.clave).equals("ninguna"), "Sin letra");
            Letras.reiniciar(p);
            check(Letras.eleccion(p).isEmpty() && Letras.estado(p.clave).isEmpty(), "Automática: olvida lo elegido");
            check(Letras.buscar(p) != null, "y la vuelve a encontrar sola");
            pedidos.clear();
            Letras.Pedido nada = new Letras.Pedido("feo2", null, "mp3", "Nada Que Ver", "Nadie", 100);
            check(Letras.buscar(nada) == null, "si no existe: sin letra");
            check(new java.io.File(dir.toFile(), "feo2.none").exists(), "se recuerda que no hay (para no preguntar cada vez)");
            check(Letras.opciones(p, "Mi Canción").size() == 2, "buscar con lo que escribió el jugador");
        } finally {
            Letras.servidor = antes;
            Letras.cache = null;
            srv.stop(0);
        }
    }

    static String[] mejorDe(String json, int segundos) throws Exception {
        java.lang.reflect.Method parse = Class.forName("com.celular.music.Letras$Json").getDeclaredMethod("parse", String.class);
        parse.setAccessible(true);
        java.lang.reflect.Method mejor = Letras.class.getDeclaredMethod("mejor", Object.class, int.class);
        mejor.setAccessible(true);
        return (String[]) mejor.invoke(null, parse.invoke(null, json), segundos);
    }

    // ---- MP3 de mentira: una etiqueta ID3v2.3 con un marco y unos bytes después

    static byte[] frame(String id, byte[] body) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        o.writeBytes(id.getBytes(StandardCharsets.ISO_8859_1));
        int n = body.length;
        o.write(n >>> 24);
        o.write(n >>> 16);
        o.write(n >>> 8);
        o.write(n);
        o.write(0);
        o.write(0);
        o.writeBytes(body);
        return o.toByteArray();
    }

    static byte[] mp3(byte[] frames) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        o.writeBytes(new byte[]{'I', 'D', '3', 3, 0, 0});
        int n = frames.length;
        o.write((n >> 21) & 0x7F);
        o.write((n >> 14) & 0x7F);
        o.write((n >> 7) & 0x7F);
        o.write(n & 0x7F);
        o.writeBytes(frames);
        o.writeBytes(new byte[32]);
        return o.toByteArray();
    }

    static byte[] uslt(String text) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        o.write(3);                                   // UTF-8
        o.writeBytes("spa".getBytes(StandardCharsets.ISO_8859_1));
        o.write(0);                                   // descripción vacía
        o.writeBytes(text.getBytes(StandardCharsets.UTF_8));
        return o.toByteArray();
    }

    static byte[] sylt(String[] parts, int[] ms) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        o.write(3);
        o.writeBytes("spa".getBytes(StandardCharsets.ISO_8859_1));
        o.write(2);                                   // milisegundos
        o.write(1);                                   // letra
        o.write(0);                                   // descripción vacía
        for (int i = 0; i < parts.length; i++) {
            o.writeBytes(parts[i].getBytes(StandardCharsets.UTF_8));
            o.write(0);
            o.write(ms[i] >>> 24);
            o.write(ms[i] >>> 16);
            o.write(ms[i] >>> 8);
            o.write(ms[i]);
        }
        return o.toByteArray();
    }
}
