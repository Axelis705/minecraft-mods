import com.casino.game.ClawRules;

import java.util.Random;

/** Máquina de garra: lejos no agarra; un buen jugador recupera entre 60 % y 100 % (en fichas), uno malo mucho menos. */
public class ClawTest {
    static double play(double aimErr, long seed) {
        Random r = new Random(seed);
        int n = ClawRules.FULL;
        int[] kinds = new int[n];
        float[] xs = new float[n], zs = new float[n], rs = new float[n];
        for (int i = 0; i < n; i++) {
            kinds[i] = ClawRules.randomKind(r);
            rs[i] = ClawRules.RADIUS[kinds[i]];
            float[] p = ClawRules.freeSpot(r, rs[i], xs, zs, rs, i);
            xs[i] = p[0];
            zs[i] = p[1];
        }
        long cost = 0, won = 0;
        for (int play = 0; play < 200_000; play++) {
            cost += 5;   // 1 moneda = 5 fichas
            // apunta al premio que más vale entre los que no están pegados a la orilla
            int t = r.nextInt(n);
            float x = ClawRules.clamp((float) (xs[t] + r.nextGaussian() * aimErr));
            float z = ClawRules.clamp((float) (zs[t] + r.nextGaussian() * aimErr));
            int[] res = ClawRules.attempt(r, x, z, kinds, xs, zs, n);
            if (res[0] >= 0) {
                int k = res[0];
                if (res[1] > ClawRules.UP_TICKS) {
                    won += ClawRules.TICKETS[kinds[k]];
                    // se va: entra uno nuevo
                    kinds[k] = ClawRules.randomKind(r);
                } else {
                    // se resbaló: cae cerca
                }
                rs[k] = ClawRules.RADIUS[kinds[k]];
                xs[k] = 99;
                float[] p = ClawRules.freeSpot(r, rs[k], xs, zs, rs, n);
                xs[k] = p[0];
                zs[k] = p[1];
            }
        }
        return won / (double) cost;
    }

    public static void main(String[] a) {
        // lejos de todo: nunca agarra
        if (ClawRules.gripChance(ClawRules.SMALL, ClawRules.REACH + 0.01F) != 0) {
            throw new AssertionError("agarra de lejos");
        }
        if (ClawRules.target(0.29F, -0.29F, new int[]{0}, new float[]{-0.2F}, new float[]{0.2F}, 1) != -1) {
            throw new AssertionError("target lejano");
        }
        if (!ClawRules.inChute(ClawRules.CHUTE_X, ClawRules.CHUTE_Z, 0)) {
            throw new AssertionError("boca");
        }
        double good = play(0.02, 1), ok = play(0.05, 2), bad = play(0.10, 3);
        System.out.printf("retorno: buen pulso %.1f%%, normal %.1f%%, malo %.1f%%%n", good * 100, ok * 100, bad * 100);
        if (good < 0.6 || good > 1.0 || bad > good || ok > good) {
            throw new AssertionError("retorno fuera de rango");
        }
        System.out.println("ClawTest OK");
    }
}
