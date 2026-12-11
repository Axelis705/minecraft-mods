package com.calendario;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Las fechas del calendario: las importantes del mundo (y de México solo el Día de Muertos y el Día de las Madres), los cumpleaños de
 * los jugadores y los eventos que pone el servidor. Esta clase la usan el servidor y el cliente (no toca nada de pantallas).
 */
public final class Fechas {
    /** Una fecha importante: día, mes, la clave de su nombre (calendario.fiesta.X) y su dibujito. */
    public record Fiesta(int dia, int mes, String clave, String icono) {
    }

    /** El cumpleaños de un jugador (solo día y mes: el año no se guarda). */
    public record Cumple(UUID id, String nombre, int dia, int mes) {
    }

    /** Un evento del servidor (lo ponen los operadores con /calendario evento). */
    public record Evento(int dia, int mes, String texto) {
    }

    /** Algo que pasa un día: para la lista de "próximas fechas". */
    public record Cosa(LocalDate fecha, int tipo, String texto, String icono) {
        public static final int CUMPLE = 0, FIESTA = 1, EVENTO = 2;
    }

    public static final List<Fiesta> FIESTAS = List.of(
            new Fiesta(1, 1, "ano_nuevo", "fuegos"),
            new Fiesta(14, 2, "san_valentin", "corazon"),
            new Fiesta(8, 3, "mujer", "flor"),
            new Fiesta(22, 3, "agua", "gota"),
            new Fiesta(22, 4, "tierra", "tierra"),
            new Fiesta(23, 4, "libro", "libro"),
            new Fiesta(10, 5, "madres", "ramo"),
            new Fiesta(17, 5, "minecraft", "pico"),
            new Fiesta(5, 6, "medio_ambiente", "hoja"),
            new Fiesta(8, 6, "oceanos", "pez"),
            new Fiesta(21, 6, "musica", "nota"),
            new Fiesta(30, 7, "amistad", "manos"),
            new Fiesta(21, 9, "paz", "paloma"),
            new Fiesta(4, 10, "animales", "huella"),
            new Fiesta(31, 10, "halloween", "calabaza"),
            new Fiesta(1, 11, "muertos", "cempasuchil"),
            new Fiesta(2, 11, "muertos", "cempasuchil"),
            new Fiesta(24, 12, "nochebuena", "estrella"),
            new Fiesta(25, 12, "navidad", "arbol"),
            new Fiesta(31, 12, "fin_de_ano", "fuegos"));

    private Fechas() {
    }

    public static List<Fiesta> fiestasDe(int dia, int mes) {
        List<Fiesta> l = new ArrayList<>();
        for (Fiesta f : FIESTAS) {
            if (f.dia == dia && f.mes == mes) {
                l.add(f);
            }
        }
        return l;
    }

    /** ¿Ese día y mes existen? (el 29 de febrero sí: hay quien nació ese día). */
    public static boolean valida(int dia, int mes) {
        return mes >= 1 && mes <= 12 && dia >= 1 && dia <= YearMonth.of(2024, mes).lengthOfMonth();
    }

    /** El día que toca festejar ese cumpleaños en un año (el 29 de febrero se festeja el 28 cuando no es bisiesto). */
    public static LocalDate enAno(int ano, int dia, int mes) {
        int d = Math.min(dia, YearMonth.of(ano, mes).lengthOfMonth());
        return LocalDate.of(ano, mes, d);
    }

    /** La próxima vez (hoy cuenta) que cae ese día y mes. */
    public static LocalDate proxima(LocalDate hoy, int dia, int mes) {
        LocalDate f = enAno(hoy.getYear(), dia, mes);
        return f.isBefore(hoy) ? enAno(hoy.getYear() + 1, dia, mes) : f;
    }

    public static boolean esHoy(LocalDate hoy, int dia, int mes) {
        return enAno(hoy.getYear(), dia, mes).equals(hoy);
    }

    /** Lo que viene desde hoy, ordenado: cumpleaños, fechas del mundo y eventos (las de varios días seguidos se cuentan una vez). */
    public static List<Cosa> proximas(LocalDate hoy, List<Cumple> cumples, List<Evento> eventos, int cuantas) {
        List<Cosa> l = new ArrayList<>();
        for (Cumple c : cumples) {
            l.add(new Cosa(proxima(hoy, c.dia, c.mes), Cosa.CUMPLE, c.nombre, "pastel"));
        }
        for (Fiesta f : FIESTAS) {
            l.add(new Cosa(proxima(hoy, f.dia, f.mes), Cosa.FIESTA, f.clave, f.icono));
        }
        for (Evento e : eventos) {
            l.add(new Cosa(proxima(hoy, e.dia, e.mes), Cosa.EVENTO, e.texto, "evento"));
        }
        l.sort(Comparator.comparing(Cosa::fecha).thenComparingInt(Cosa::tipo));
        // el Día de Muertos son dos días: en la lista va una sola vez (la más cercana)
        List<Cosa> sin = new ArrayList<>();
        for (Cosa c : l) {
            boolean repetida = false;
            for (Cosa o : sin) {
                if (o.tipo == Cosa.FIESTA && c.tipo == Cosa.FIESTA && o.texto.equals(c.texto)) {
                    repetida = true;
                    break;
                }
            }
            if (!repetida) {
                sin.add(c);
            }
            if (sin.size() >= cuantas) {
                break;
            }
        }
        return sin;
    }
}
