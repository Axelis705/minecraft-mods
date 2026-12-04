import com.casino.game.HoopPhysics;

import java.util.Random;

/**
 * Canasta: el tiro justo entra; muy fuerte o muy suave no; y un buen jugador recupera entre 70 % y 105 % de lo que paga (en fichas),
 * uno regular bastante menos; uno casi perfecto (como una máquina) no más de 125 %.
 */
public class HoopTest {
    static double[] play(double powErr, double aimErr, long seed, boolean print) {
        Random r = new Random(seed);
        long cost = 0, won = 0;
        int games = 400;
        double pts = 0, made = 0, shots = 0;
        for (int g = 0; g < games; g++) {
            cost += 5;
            int points = 0;
            for (long t = 0; t < HoopPhysics.GAME_TICKS; t += HoopPhysics.RELOAD_TICKS + 6 + r.nextInt(6)) {
                // en el último tramo el jugador apunta a donde va a estar el aro (con más error)
                float target = HoopPhysics.hoopX(t + HoopPhysics.T_IDEAL) / 0.336F;
                double extra = t >= HoopPhysics.GAME_TICKS - HoopPhysics.FINAL_TICKS ? 1.6 : 1.0;
                float aim = (float) (target + r.nextGaussian() * aimErr * extra);
                float pow = (float) (0.5 + r.nextGaussian() * powErr);
                HoopPhysics.Path p = HoopPhysics.simulate(aim, Math.max(0, Math.min(1, pow)), r.nextLong(), t);
                shots++;
                if (p.scored()) {
                    points += HoopPhysics.points(t);
                    made++;
                }
            }
            pts += points;
            won += HoopPhysics.tickets(points);
        }
        double rtp = won / (double) cost;
        if (print) {
            System.out.printf("error fuerza %.2f, puntería %.2f: acierta %.0f%%, %.1f puntos por juego, retorno %.1f%%%n", powErr, aimErr,
                    made * 100 / shots, pts / games, rtp * 100);
        }
        return new double[]{rtp, made / shots};
    }

    public static void main(String[] a) {
        HoopPhysics.Path ideal = HoopPhysics.simulate(0, 0.5F, 1, 0);
        if (!ideal.scored()) {
            throw new AssertionError("el tiro justo no entra");
        }
        if (HoopPhysics.simulate(0, 1F, 1, 0).scored() || HoopPhysics.simulate(0, 0F, 1, 0).scored()) {
            throw new AssertionError("entra con cualquier fuerza");
        }
        if (HoopPhysics.simulate(1F, 0.5F, 1, 0).scored()) {
            throw new AssertionError("entra apuntando a un lado");
        }
        // ventana de fuerza que entra (con puntería perfecta)
        int in = 0;
        for (int i = 0; i <= 100; i++) {
            if (HoopPhysics.simulate(0, i / 100F, 7, 0).scored()) {
                in++;
            }
        }
        System.out.println("fuerzas que entran (de 101): " + in);
        double best = play(0.015, 0.03, 1, true)[0];
        double good = play(0.035, 0.07, 2, true)[0];
        double ok = play(0.06, 0.12, 3, true)[0];
        double bad = play(0.12, 0.25, 4, true)[0];
        if (good < 0.6 || good > 1.0 || best > 1.25 || bad > good || ok > good) {
            throw new AssertionError("retorno fuera de rango");
        }
        System.out.println("HoopTest OK");
    }
}
