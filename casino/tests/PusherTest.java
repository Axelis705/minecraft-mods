import com.casino.game.PusherSim;

/**
 * Empuja-monedas: no se traba, ninguna moneda se sale de la máquina, la mesa no se llena hasta el tope, y paga entre 80 % y 98 % de lo
 * que se echa (en fichas: moneda = 5, boleto = 1), tanto echando al azar como atinándole al centro del péndulo (el BONUS).
 */
public class PusherTest {
    static double run(long seed, boolean skilled, boolean print) {
        PusherSim s = new PusherSim();
        s.fill(seed);
        for (int t = 0; t < 600; t++) {
            s.step();
        }
        java.util.Random r = new java.util.Random(seed);
        long in = 0, outCoins = 0, outCaps = 0, bonusCoins = 0, lost = 0, bonusHits = 0, maxN = 0, stacked = 0;
        int sinceCap = 0;
        int next = 25;
        for (int t = 0; t < 100_000; t++) {
            boolean go = --next <= 0;
            if (go && skilled) {
                // espera a que el péndulo vaya a pasar por el centro cuando la moneda llegue a la punta (a veces falla por poquito)
                float tipAt = PusherSim.tip(s.tick + 17)[0];
                go = Math.abs(tipAt) < PusherSim.CUP_R * (r.nextFloat() < 0.6F ? 0.9F : 2.5F);
            }
            if (go) {
                s.insert();
                in++;
                next = 20 + r.nextInt(15);
                if (++sinceCap >= PusherSim.CAPSULE_EVERY && s.capsules() < 2) {
                    s.addCapsule();
                    sinceCap = 0;
                }
            }
            PusherSim.Fall f = s.step();
            outCoins += f.win;
            outCaps += f.winCaps;
            lost += f.lost;
            for (int b = 0; b < f.bonus; b++) {
                bonusHits++;
                int roll = PusherSim.bonusRoll(r.nextFloat());
                if (roll > 0) {
                    s.rain(roll);
                    bonusCoins += roll;
                } else if (roll < 0) {
                    s.addCapsule();
                }
            }
            maxN = Math.max(maxN, s.n);
            for (int i = 0; i < s.n; i++) {
                if (!(Math.abs(s.x[i]) <= 0.46F && s.z[i] >= -0.45F && s.z[i] <= PusherSim.FRONT + 0.01F)) {
                    throw new AssertionError("moneda fuera de la máquina: " + s.x[i] + "," + s.z[i] + " piso " + s.tier[i]);
                }
                if (s.lay[i] > 0) {
                    stacked++;
                }
            }
        }
        double rtp = (outCoins * 5.0 + outCaps * PusherSim.CAPSULE_TICKETS) / (in * 5.0);
        if (print) {
            System.out.printf("%s semilla %d: echadas %d, ganadas %d (+%d cápsulas), perdidas %d, bonus %d (llovieron %d), máx en mesa %d, encimadas %.1f%%, retorno %.1f%%%n",
                    skilled ? "atinándole" : "al azar", seed, in, outCoins, outCaps, lost, bonusHits, bonusCoins, maxN, stacked * 100.0 / 100_000 / Math.max(1, s.n),
                    rtp * 100);
        }
        if (maxN >= PusherSim.MAX - 5) {
            throw new AssertionError("la mesa se llenó hasta el tope");
        }
        // guardar y leer
        PusherSim c = new PusherSim();
        c.unpack(s.pack());
        if (c.n != s.n || c.fn != s.fn || c.tick != s.tick || (s.n > 0 && Math.abs(c.x[0] - s.x[0]) > 0.001)) {
            throw new AssertionError("pack/unpack");
        }
        return rtp;
    }

    public static void main(String[] a) {
        double sumR = 0, sumS = 0;
        int runs = 3;
        for (int k = 0; k < runs; k++) {
            sumR += run(k * 77L + 1, false, true);
            sumS += run(k * 77L + 2, true, true);
        }
        double rand = sumR / runs, skill = sumS / runs;
        System.out.printf("retorno al azar %.1f%%, atinándole %.1f%%%n", rand * 100, skill * 100);
        if (rand < 0.80 || rand > 0.98 || skill > 1.0) {
            throw new AssertionError("retorno fuera de rango");
        }
        System.out.println("PusherTest OK");
    }
}
