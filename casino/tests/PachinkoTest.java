import com.casino.game.PachinkoBoard;

/** Pachinko: toda bolita termina dentro del tablero; con la mejor fuerza paga entre 75 % y 98 %; ninguna fuerza pasa de 100 %. */
public class PachinkoTest {
    public static void main(String[] a) {
        double best = 0, bestP = 0, sumAll = 0;
        int nP = 0;
        long totalTicks = 0, balls = 0;
        for (float power = 0; power <= 1.0001F; power += 0.05F) {
            long tickets = 0, n = 30_000;
            int fever = 0;
            int[] hits = new int[4];
            for (int i = 0; i < n; i++) {
                PachinkoBoard.Path p = PachinkoBoard.simulate(i * 7919L + (long) (power * 1000), power, fever > 0);
                if (fever > 0) {
                    fever--;
                }
                for (int t = 0; t <= p.ticks; t++) {
                    if (!(p.x[t] >= 0 && p.x[t] <= 1 && p.y[t] >= 0 && p.y[t] <= PachinkoBoard.H)) {
                        throw new AssertionError("bolita fuera: " + p.x[t] + "," + p.y[t]);
                    }
                }
                hits[p.pocket]++;
                tickets += p.tickets();
                if (p.jackpot()) {
                    fever = PachinkoBoard.FEVER_BALLS;
                }
                totalTicks += p.ticks;
                balls++;
            }
            double rtp = tickets / (n * 0.5);
            System.out.printf("fuerza %.2f: centro %.1f%%, tulipas %.1f%%, grande %.1f%%, retorno %.1f%%%n", power, hits[1] * 100.0 / n,
                    hits[2] * 100.0 / n, hits[3] * 100.0 / n, rtp * 100);
            if (rtp > best) {
                best = rtp;
                bestP = power;
            }
            sumAll += rtp;
            nP++;
        }
        System.out.printf("mejor fuerza %.2f: %.1f%%; promedio de todas: %.1f%%; dura %.1f s por bolita%n", bestP, best * 100, sumAll / nP * 100,
                totalTicks / (double) balls / 20);
        if (best < 0.75 || best > 0.98) {
            throw new AssertionError("retorno fuera de rango");
        }
        System.out.println("PachinkoTest OK");
    }
}
