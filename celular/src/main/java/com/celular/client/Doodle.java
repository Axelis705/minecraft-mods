package com.celular.client;

import com.celular.dibujo.Palabras;
import com.celular.dibujo.Trazo;
import com.celular.net.DoodleNet;
import com.celular.plat.Net;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Lo que el celular sabe de Doodle!: la sala donde estoy, la lista de salas, el lienzo de la partida y el del dibujo libre. */
public final class Doodle {
    static JsonObject sala, lista;
    static long receivedAt;
    static final Lienzo LIENZO = new Lienzo(), LIBRE = new Lienzo();
    private static final List<Trazo> POR_MANDAR = new ArrayList<>();
    private static long mandado;

    private Doodle() {
    }

    public static void received(DoodleNet.Datos m) {
        JsonObject o;
        try {
            o = JsonParser.parseString(m.json).getAsJsonObject();
        } catch (Exception e) {
            return;
        }
        if (Tiendas.bool(o, "list", false)) {
            lista = o;
            return;
        }
        int antes = sala == null ? -1 : fase();
        sala = o.has("id") ? o : null;
        receivedAt = System.currentTimeMillis();
        // empezó la partida y yo andaba en otra app del celular (si la cerré a la mitad, no se vuelve a abrir sola)
        if (sala != null && fase() == 1 && (antes == 0 || antes == 4) && ClientHooks.screen() instanceof PhoneScreen) {
            ClientHooks.open(new DoodleScreen(false));
        }
    }

    public static void trazos(DoodleNet.Trazos m) {
        if (m.nuevo) {
            LIENZO.vaciar();
            POR_MANDAR.clear();
        }
        for (Trazo t : Trazo.leer(m.data)) {
            LIENZO.aplicar(t);
        }
    }

    public static void reset() {
        sala = null;
        lista = null;
        LIENZO.vaciar();
        POR_MANDAR.clear();
    }

    static void send(int what, long n, String s) {
        Net.toServer(new DoodleNet.Pide(what, n, s));
    }

    static void send(int what) {
        send(what, 0, "");
    }

    static int fase() {
        return sala == null ? 0 : Tiendas.num(sala, "phase", 0);
    }

    static long falta() {
        return sala == null ? 0 : Math.max(0, Tiendas.lng(sala, "left") - (System.currentTimeMillis() - receivedAt));
    }

    /** La palabra de este turno (-1 si no hay). */
    static int palabra() {
        if (sala == null || !sala.has("w")) {
            return -1;
        }
        int k = Tiendas.num(sala, "w", 0) - Tiendas.num(sala, "seed", 0);
        return k >= 0 && k % 7 == 0 && k / 7 < Palabras.total() ? k / 7 : -1;
    }

    static String nombre(int palabra) {
        return palabra < 0 ? "" : Component.translatable(Palabras.clave(palabra)).getString();
    }

    /** Las rayitas de la palabra; conforme pasa el tiempo se destapan letras (hasta dos). */
    static String pista() {
        int w = palabra();
        String n = nombre(w);
        long total = Math.max(1, Tiendas.lng(sala, "total"));
        float k = 1 - falta() / (float) total;
        int letras = 0;
        for (char c : n.toCharArray()) {
            letras += Character.isLetterOrDigit(c) ? 1 : 0;
        }
        int destapar = letras < 4 ? 0 : k > 0.75F && letras >= 5 ? 2 : k > 0.5F ? 1 : 0;
        List<Integer> orden = new ArrayList<>();
        for (int i = 0; i < n.length(); i++) {
            if (Character.isLetterOrDigit(n.charAt(i))) {
                orden.add(i);
            }
        }
        java.util.Collections.shuffle(orden, new java.util.Random(Tiendas.num(sala, "seed", 0)));
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < n.length(); i++) {
            char c = n.charAt(i);
            b.append(!Character.isLetterOrDigit(c) || orden.indexOf(i) < destapar ? c : '_');
        }
        return b.toString();
    }

    /** Manda lo que escribí. 2 = le atiné, 1 = casi, 0 = no. */
    static int adivinar(String texto) {
        int w = palabra();
        String a = Palabras.limpiar(texto), b = Palabras.limpiar(nombre(w));
        if (w < 0 || fase() != 2 || a.isEmpty() || b.isEmpty()) {
            send(DoodleNet.Pide.GUESS, -1, texto);
            return 0;
        }
        int d = Palabras.distancia(a, b), deja = b.length() >= 9 ? 2 : b.length() >= 5 ? 1 : 0;
        boolean si = d <= deja;
        send(DoodleNet.Pide.GUESS, si ? w : -1, texto);
        return si ? 2 : d <= Math.max(1, b.length() / 3) ? 1 : 0;
    }

    // ------------------------------------------------------------------ mis trazos

    /** Pinta en mi lienzo de una vez y lo junta para mandarlo. */
    static void trazar(Trazo t) {
        LIENZO.aplicar(t);
        POR_MANDAR.add(t);
        if (t.tipo != Trazo.LINEA) {
            mandar(true);
        }
    }

    /** Manda lo pendiente unas 12 veces por segundo. */
    static void mandar(boolean ya) {
        long now = System.currentTimeMillis();
        if (POR_MANDAR.isEmpty() || !ya && now - mandado < 80) {
            return;
        }
        mandado = now;
        Net.toServer(new DoodleNet.Trazos(false, Trazo.escribir(POR_MANDAR)));
        POR_MANDAR.clear();
    }
}
