import com.celular.fit.Diario;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

/** La app de Actividad: sumar lo que cambió en las estadísticas, anillos, logros, rachas y guardar. */
public class ActividadTest {
    static void check(boolean ok, String what) {
        if (!ok) {
            throw new AssertionError(what);
        }
        System.out.println("  ok: " + what);
    }

    static long[] stats(long pie, long bloques, long monstruos) {
        long[] t = new long[Diario.STATS];
        t[Diario.PIE] = pie;
        t[Diario.BLOQUES] = bloques;
        t[Diario.MONSTRUOS] = monstruos;
        return t;
    }

    public static void main(String[] a) throws Exception {
        System.out.println("ActividadTest");
        LocalDate hoy = LocalDate.of(2026, 12, 4);
        Diario d = new Diario();
        // la primera vez solo es la referencia (lo de antes no cuenta)
        check(d.stats(stats(9_000_000, 5000, 300), hoy).isEmpty() && d.dia(hoy).pasos() == 0, "la primera vez no suma lo de siempre");
        List<String> ev0 = d.stats(stats(9_000_000 + 75 * 1200, 5000 + 40, 300 + 3), hoy);
        check(ev0.contains("logro:pasos_1k") && !ev0.contains("anillo:pasos"), "logro de 1 000 pasos: " + ev0);
        Diario.Dia h = d.dia(hoy);
        check(h.pasos() == 1200 && h.bloques() == 40 && h.v[Diario.MONSTRUOS] == 3, "suma lo que subió (1200 pasos, 40 bloques, 3 monstruos)");
        List<String> ev = d.stats(stats(9_000_000 + 75 * 5200, 5000 + 40, 300 + 3), hoy);
        check(ev.contains("anillo:pasos") && !ev.contains("logro:pasos_1k"), "cierra el anillo de pasos (el logro no se repite): " + ev);
        // algo bajó (por ejemplo entró con otra cuenta): no resta, se toma de referencia
        d.stats(stats(100, 10, 0), hoy);
        d.stats(stats(100 + 75 * 10, 12, 0), hoy);
        check(d.dia(hoy).pasos() == 5210 && d.dia(hoy).bloques() == 42, "si las estadísticas bajan no se resta nada");
        // otra partida: vuelve a empezar la referencia
        d.nuevaPartida();
        check(!d.listo(), "otra partida: espera la primera referencia");
        d.stats(stats(50_000_000, 1, 1), hoy);
        check(d.dia(hoy).pasos() == 5210, "la referencia de la otra partida tampoco suma");
        // minutos activos y los tres anillos
        d.stats(stats(50_000_000, 1 + 100, 1), hoy);
        ev = d.activo(1200 * 30, hoy);
        check(ev.contains("anillo:minutos") && ev.contains("logro:anillos"), "30 minutos activos: cierra el último anillo y el logro de los tres: " + ev);
        check(d.racha(d.dia(hoy)) == 1, "racha de un día");
        // dos días antes con todo cumplido = racha de 3
        for (int i = 1; i <= 2; i++) {
            Diario.Dia x = d.dia(hoy.minusDays(i));
            x.v[Diario.PIE] = 75L * 6000;
            x.v[Diario.BLOQUES] = 150;
            x.v[Diario.ACTIVO] = 1200L * 40;
        }
        ev = d.activo(20, hoy);
        check(d.racha(d.dia(hoy)) == 3 && ev.contains("logro:racha3"), "racha de 3 días: " + ev);
        check(d.progreso("racha7", d.dia(hoy)) > 0.4F && d.progreso("racha7", d.dia(hoy)) < 0.5F, "progreso de la racha de 7");
        List<Diario.Dia> sem = d.ultimos(7, hoy);
        check(sem.size() == 7 && sem.get(6).fecha.equals(hoy.toString()) && sem.get(0).pasos() == 0, "la semana (con días vacíos)");
        check(d.dia(hoy).calorias() > 0 && d.dia(hoy).metros() > 0, "calorías y metros");
        // guardar y leer
        Path dir = Files.createTempDirectory("actividad");
        Path f = dir.resolve("actividad.properties");
        d.metaPasos = 7500;
        d.guardar(f);
        Diario back = Diario.cargar(f);
        check(back.metaPasos == 7500 && back.dia(hoy).pasos() == d.dia(hoy).pasos() && back.logros.containsKey("racha3")
                && back.total[Diario.PIE] == d.total[Diario.PIE] && back.dias.size() == 3, "se guarda y se vuelve a leer");
        check(!back.listo(), "al leer, la partida empieza sin referencia");
        check(Diario.cargar(dir.resolve("no-existe")).dias.isEmpty(), "sin archivo: vacío");
        Files.writeString(f, "metas=abc\ndia.mal=1,2\ndia.2026-12-01=1,x,3\n");
        Diario raro = Diario.cargar(f);
        check(raro.metaPasos == 5000 && raro.dias.size() == 1 && raro.dias.get("2026-12-01").v[2] == 3, "un archivo con basura no truena");
        System.out.println("ActividadTest OK");
    }
}
