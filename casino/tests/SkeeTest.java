import com.casino.game.SkeePhysics;

import java.util.Random;

/**
 * Skee-Ball: sin fuerza no llega, cada aro se puede alcanzar (también los de 100 apuntando a las esquinas) y un buen jugador recupera
 * entre 60 % y 105 % de lo que paga (en fichas); uno regular bastante menos; uno casi perfecto no más de 130 %.
 */
public class SkeeTest {
    /** El tiro que busca cada aro: fuerza y puntería que lo meten (buscadas con la física). */
    static float[][] target = new float[SkeePhysics.VALUE.length][];

    static void findTargets() {
        for (int h = 0; h < SkeePhysics.VALUE.length; h++) {
            float best = -1, bestA = 0;
            int bestRun = 0;
            for (int ai = -20; ai <= 20; ai++) {
                float aim = ai / 20F;
                int run = 0;
                for (int pi = 0; pi <= 200; pi++) {
                    float p = pi / 200F;
                    if (SkeePhysics.simulate(aim, p, 3).hole == h && SkeePhysics.simulate(aim, p, 3).points == SkeePhysics.VALUE[h]) {
                        run++;
                        if (run > bestRun) {
                            bestRun = run;
                            best = p - (run - 1) / 400F;
                            bestA = aim;
                        }
                    } else {
                        run = 0;
                    }
                }
            }
            target[h] = best < 0 ? null : new float[]{bestA, best, bestRun / 200F};
        }
    }

    /** El jugador apunta a un aro (los buenos al 50 o al 100; los demás al 40) con cierto error de fuerza y puntería. */
    static double play(double powErr, double aimErr, int goal, long seed, boolean print) {
        Random r = new Random(seed);
        int games = 600;
        long cost = 0, won = 0, pts = 0;
        int[] hits = new int[SkeePhysics.VALUE.length];
        for (int g = 0; g < games; g++) {
            cost += 5;
            int score = 0;
            for (int b = 0; b < SkeePhysics.BALLS; b++) {
                float[] t = target[goal];
                float aim = (float) (t[0] + r.nextGaussian() * aimErr), pow = (float) (t[1] + r.nextGaussian() * powErr);
                SkeePhysics.Path p = SkeePhysics.simulate(Math.max(-1, Math.min(1, aim)), Math.max(0, Math.min(1, pow)), r.nextLong());
                score += p.points;
                if (p.hole >= 0) {
                    hits[p.hole]++;
                }
            }
            pts += score;
            won += SkeePhysics.tickets(score);
        }
        double rtp = won / (double) cost;
        if (print) {
            System.out.printf("error fuerza %.3f, puntería %.2f, apunta al %d: %.0f puntos por juego, retorno %.1f%%%n", powErr, aimErr,
                    SkeePhysics.VALUE[goal], pts / (double) games, rtp * 100);
        }
        return rtp;
    }

    public static void main(String[] a) {
        if (SkeePhysics.simulate(0, 0, 1).points != 0 || SkeePhysics.simulate(0, 0.1F, 1).points != 0) {
            throw new AssertionError("sin fuerza no debe llegar");
        }
        findTargets();
        for (int h = 0; h < SkeePhysics.VALUE.length; h++) {
            if (target[h] == null) {
                throw new AssertionError("no se puede meter en el aro de " + SkeePhysics.VALUE[h]);
            }
            System.out.printf("aro %d: puntería %.2f fuerza %.3f (ventana %.3f)%n", SkeePhysics.VALUE[h], target[h][0], target[h][1], target[h][2]);
        }
        double best = Math.max(play(0.012, 0.03, 0, 1, true), play(0.012, 0.03, 2, 1, true));
        double good = Math.max(play(0.03, 0.08, 3, 2, true), play(0.03, 0.08, 2, 2, true));
        double ok = play(0.06, 0.15, 3, 3, true);
        double bad = play(0.12, 0.3, 3, 4, true);
        if (good < 0.6 || good > 1.05 || best > 1.3 || bad > ok || ok > good) {
            throw new AssertionError("retorno fuera de rango");
        }
        System.out.println("SkeeTest OK");
    }
}
