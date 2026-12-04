import com.casino.game.MolePlan;

import java.util.Random;

/**
 * Golpea al topo: los topos salen bien (agujeros libres, cada vez más rápido) y un buen jugador recupera entre 60 % y 105 % de lo que
 * paga (en fichas); uno lento bastante menos; uno casi perfecto no más de 125 %.
 */
public class MoleTest {
    /** Jugador: tiempo de reacción (ticks), su variación, ticks para mover el mazo de un agujero a otro y qué tanto se equivoca. */
    static double play(double react, double sd, double move, double oops, long seed, boolean print) {
        Random r = new Random(seed);
        long cost = 0, won = 0;
        int games = 500;
        double pts = 0, pops = 0, hits = 0;
        for (int g = 0; g < games; g++) {
            cost += 5;
            MolePlan.Pop[] plan = MolePlan.plan(r.nextLong());
            pops += plan.length;
            boolean[] done = new boolean[plan.length];
            int free = 0;
            int lastHole = 4;
            int score = 0;
            // el jugador va topo por topo, en el orden en que los ve
            double[] seen = new double[plan.length];
            for (int i = 0; i < plan.length; i++) {
                seen[i] = plan[i].start + 1 + Math.max(1, react + r.nextGaussian() * sd);
            }
            while (true) {
                int best = -1;
                for (int i = 0; i < plan.length; i++) {
                    if (done[i] || plan[i].kind == MolePlan.HEDGEHOG && r.nextDouble() > oops) {
                        continue;
                    }
                    double when = Math.max(seen[i], free + move * (plan[i].hole == lastHole ? 0.3 : 1));
                    if (when < plan[i].start + plan[i].dur - 1 && (best < 0 || seen[i] < seen[best])) {
                        best = i;
                    }
                }
                if (best < 0) {
                    break;
                }
                MolePlan.Pop p = plan[best];
                int when = (int) Math.ceil(Math.max(seen[best], free + move * (p.hole == lastHole ? 0.3 : 1)));
                done[best] = true;
                // ya no ve los que se escondieron mientras tanto
                for (int i = 0; i < plan.length; i++) {
                    if (!done[i] && plan[i].start + plan[i].dur - 1 <= when) {
                        done[i] = true;
                    }
                }
                if (p.hittable(when) && when < MolePlan.GAME_TICKS) {
                    score += MolePlan.points(p.kind, MolePlan.frenzy(when));
                    if (p.kind != MolePlan.HEDGEHOG) {
                        hits++;
                    }
                }
                lastHole = p.hole;
                free = when + 3;
            }
            score = Math.max(0, score);
            pts += score;
            won += MolePlan.tickets(score);
        }
        double rtp = won / (double) cost;
        if (print) {
            System.out.printf("reacción %.0f ticks, mover %.0f: %.0f%% de los topos, %.1f puntos por juego, retorno %.1f%%%n", react, move,
                    hits * 100 / pops, pts / games, rtp * 100);
        }
        return rtp;
    }

    public static void main(String[] a) {
        // los topos salen en agujeros libres
        for (long seed = 1; seed < 200; seed++) {
            MolePlan.Pop[] p = MolePlan.plan(seed);
            if (p.length < 40) {
                throw new AssertionError("muy pocos topos: " + p.length);
            }
            for (int i = 0; i < p.length; i++) {
                for (int j = i + 1; j < p.length; j++) {
                    if (p[i].hole == p[j].hole && p[j].start < p[i].end() && p[i].start < p[j].end()) {
                        throw new AssertionError("dos topos en el mismo agujero a la vez");
                    }
                }
            }
        }
        System.out.println("topos por juego: " + MolePlan.plan(7).length);
        double best = play(6, 1.5, 5, 0.03, 1, true);
        double good = play(9, 2, 7, 0.08, 2, true);
        double ok = play(12, 3, 9, 0.15, 3, true);
        double slow = play(16, 4, 11, 0.3, 4, true);
        if (good < 0.6 || good > 1.05 || best > 1.25 || slow > ok || ok > good) {
            throw new AssertionError("retorno fuera de rango");
        }
        System.out.println("MoleTest OK");
    }
}
