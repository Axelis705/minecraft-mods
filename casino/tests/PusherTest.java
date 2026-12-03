import com.casino.game.PusherSim;

/** Empuja-monedas: no se traba, no se sale de la mesa, y paga entre 80 % y 98 % de lo que se echa (en fichas). */
public class PusherTest {
    public static void main(String[] a) {
        double worst = 9, best = 0, sum = 0;
        int runs = 6;
        for (int run = 0; run < runs; run++) {
            PusherSim s = new PusherSim();
            s.fill(38, run * 77L);
            // calentar: la mesa se acomoda sin que cuente
            for (int t = 0; t < 400; t++) {
                s.step();
            }
            java.util.Random r = new java.util.Random(run);
            long coins = 0, tickets = 0, side = 0, front = 0, caps = 0;
            int sinceCap = 0;
            for (int t = 0; t < 150_000; t++) {
                if (t % 25 == 0) {
                    s.drop(run % 2 == 0 ? r.nextFloat() : 0.3F + 0.4F * r.nextFloat());   // pares: al azar; nones: al centro
                    coins++;
                    if (++sinceCap >= PusherSim.CAPSULE_EVERY && s.capsules() < 2) {
                        s.addCapsule();
                        sinceCap = 0;
                    }
                }
                PusherSim.Fall f = s.step();
                tickets += f.tickets();
                side += f.sideCoins;
                front += f.frontCoins;
                caps += f.frontCapsules;
                for (int i = 0; i < s.n; i++) {
                    if (!(s.x[i] >= 0 && s.x[i] <= 1 && s.z[i] >= 0 && s.z[i] <= 1.05)) {
                        throw new AssertionError("ficha fuera de la mesa: " + s.x[i] + "," + s.z[i]);
                    }
                }
            }
            double rtp = tickets / (coins * 5.0);
            sum += rtp;
            worst = Math.min(worst, rtp);
            best = Math.max(best, rtp);
            System.out.printf("corrida %d: %d monedas, frente %d, lados %d, capsulas %d, en mesa %d, retorno %.1f%%%n", run, coins, front, side, caps, s.n, rtp * 100);
            // guardar y leer
            PusherSim c = new PusherSim();
            c.unpack(s.pack());
            if (c.n != s.n || Math.abs(c.x[0] - s.x[0]) > 0.001 || c.tick != s.tick) {
                throw new AssertionError("pack/unpack");
            }
        }
        double avg = sum / runs;
        System.out.printf("retorno promedio %.1f%% (de %.1f%% a %.1f%%)%n", avg * 100, worst * 100, best * 100);
        if (avg < 0.80 || avg > 0.98) {
            throw new AssertionError("retorno fuera de rango");
        }
        System.out.println("PusherTest OK");
    }
}
