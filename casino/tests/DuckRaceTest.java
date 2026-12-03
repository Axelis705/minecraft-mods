import com.casino.game.DuckRace;

/** Carrera de patos: misma semilla = misma carrera; el ganador cruza primero; la casa se queda con ~10 % le apuestes a quien le apuestes. */
public class DuckRaceTest {
    public static void main(String[] a) {
        DuckRace x = DuckRace.of(42), y = DuckRace.of(42);
        for (int i = 0; i < DuckRace.N; i++) {
            if (x.place[i] != y.place[i] || x.mult[i] != y.mult[i]) {
                throw new AssertionError("no es determinista");
            }
        }
        double[] ret = new double[3];   // favorito, al azar, el que paga más
        int races = 200_000;
        for (int s = 0; s < races; s++) {
            DuckRace r = DuckRace.of(s);
            // el que va primero al cruzar la meta es el ganador
            double tw = r.finish[r.winner()];
            for (int i = 0; i < DuckRace.N; i++) {
                if (i != r.winner() && r.progress(i, tw) >= 1.0) {
                    throw new AssertionError("otro pato llegó antes");
                }
                if (r.mult[i] < 2) {
                    throw new AssertionError("multiplicador");
                }
            }
            int fav = 0, big = 0;
            for (int i = 1; i < DuckRace.N; i++) {
                if (r.mult[i] < r.mult[fav]) {
                    fav = i;
                }
                if (r.mult[i] > r.mult[big]) {
                    big = i;
                }
            }
            ret[0] += r.payout(fav, 1);
            ret[1] += r.payout(s % DuckRace.N, 1);
            ret[2] += r.payout(big, 1);
        }
        String[] who = {"al favorito", "a uno al azar", "al que paga más"};
        for (int k = 0; k < 3; k++) {
            double rtp = ret[k] / (races * 5.0);
            System.out.printf("apostando %s: retorno %.1f%%%n", who[k], rtp * 100);
            if (rtp < 0.85 || rtp > 0.95) {
                throw new AssertionError("retorno fuera de rango");
            }
        }
        System.out.println("DuckRaceTest OK");
    }
}
