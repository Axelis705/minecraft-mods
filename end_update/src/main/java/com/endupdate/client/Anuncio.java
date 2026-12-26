package com.endupdate.client;

import com.axeliscore.combat.client.Proyeccion;
import com.axeliscore.plat.Ids;
import com.axeliscore.plat.client.G;
import com.axeliscore.ui.Axelis;
import com.axeliscore.ui.Ui;
import com.endupdate.EndUpdate;
import com.endupdate.dragon.Cadena;
import com.endupdate.dragon.Efecto;
import com.endupdate.dragon.Guardian;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * El letrero grande de la pelea: sale de golpe arriba a la derecha (cerca del centro) y dice qué hacer ahora mismo. Solo hay uno a la vez: el
 * más urgente. Y las señales que se ven en el mundo: el «!» sobre la cadena suelta y las marcas de los cristales que curan al dragón.
 */
final class Anuncio {
    private static final int VERDE = 0xFF7CF0A8, ROJO = 0xFFFF5A6E, MORADO = 0xFFD08CFF;
    /** Dibujos de 11 x 11: '#' el color, '+' claro. */
    private static final String[] ALERTA = {"....+++....", "...+###+...", "...+###+...", "...+###+...", "...+###+...", "....+#+....", "....+#+....", "...........", "...+##+....", "...+##+....", "..........."},
            ESCUDO = {"+++++++++++", "+####+####+", "+####+####+", "+####+####+", "+####+####+", "+####+####+", ".+###+###+.", ".+###+###+.", "..+##+##+..", "...+#+#+...", ".....+....."},
            CRISTAL = {".....+.....", "....+#+....", "...+###+...", "..+##+##+..", ".+##+####+.", ".+##+####+.", ".+##+####+.", "..+#+###+..", "...+###+...", "....+#+....", ".....+....."},
            ESPADA = {".........++", "........+#+", ".......+#+.", "......+#+..", ".....+#+...", "#+..+#+....", ".#++#+.....", "..##+......", "..###......", ".#..#+.....", "#....#....."};

    /** Lo que hay que decir: {@code parte}, cuánto le queda a su carril (0..1; menos de 0: sin carril). */
    private record Aviso(String id, Component titulo, String abajo, String numero, int color, String[] dibujo, float parte, boolean suena) {
    }

    private static final SoundEvent SONIDO = SoundEvent.createVariableRangeEvent(Ids.rl(EndUpdate.MODID, "aviso"));
    private static Aviso ultimo;
    private static float sale, golpe;
    /** Desde cuándo está (en segundos de pantalla), para los que se quitan solos. */
    private static float desde;
    private static int rebotes = -1, rebota;
    private static List<Efecto> curas = List.of();
    private static int total;

    private Anuncio() {
    }

    static void tick(Minecraft mc, Guardian d) {
        if (d == null || mc.player == null) {
            curas = List.of();
            rebotes = -1;
            return;
        }
        if (rebota > 0) {
            rebota--;
        }
        if (rebotes >= 0 && d.rebotes() > rebotes && d.rebotes() % 4 == 2) {
            rebota = 90;
        }
        rebotes = d.rebotes();
        if (d.momento() == Guardian.CURA) {
            if (mc.player.tickCount % 4 == 0) {
                List<Efecto> l = new ArrayList<>();
                for (Efecto e : mc.level.getEntitiesOfClass(Efecto.class, d.getBoundingBox().inflate(90))) {
                    if (e.tipo() == Efecto.CURA && e.isAlive()) {
                        l.add(e);
                    }
                }
                curas = l;
                total = Math.max(total, l.size());
            }
        } else {
            curas = List.of();
            total = 0;
        }
        // sus cristales laten: por ahí le duele
        int t = mc.player.tickCount;
        sangra(mc, d, t);
        if (d.leDuele() && t % 3 == 0 && d.distanceTo(mc.player) < 90) {
            boolean caido = d.momento() == Guardian.DERRIBADO || d.momento() == Guardian.AGOTADO;
            for (int i = (t / 3) % 2; i < Guardian.cristales(); i += 2) {
                Vec3 p = d.cristalCliente(i, 1);
                if (p != null) {
                    com.axeliscore.fx.client.Brillos.add(com.axeliscore.fx.client.Brillos.LUZ, p.x, p.y, p.z, 0, 0.01, 0, 0xFFFFFF, 0xFF000000 | com.endupdate.dragon.Variante.NORMAL.claro, caido ? 1.5F : 0.95F, 0.1F, caido ? 12 : 9, 0F, 1F, 0.6F);
                }
            }
        }
    }

    /** Mientras más herido, más luz se le va escurriendo por los cortes. */
    private static void sangra(Minecraft mc, Guardian d, int t) {
        if (d.herida() < 1 || d.deathTime > 0 || t % (5 - d.herida()) != 0 || d.distanceTo(mc.player) > 80) {
            return;
        }
        var z = mc.level.getRandom();
        Vec3 a = d.cristalCliente(z.nextInt(Guardian.cristales()), 1), b = d.cristalCliente(z.nextInt(Guardian.cristales()), 1);
        if (a == null || b == null) {
            return;
        }
        Vec3 p = a.lerp(b, 0.2 + 0.6 * z.nextDouble());
        com.axeliscore.fx.client.Brillos.add(com.axeliscore.fx.client.Brillos.LUZ, p.x, p.y - 0.6, p.z, (z.nextDouble() - 0.5) * 0.03, -0.05, (z.nextDouble() - 0.5) * 0.03, 0xFFFFFF, 0xFF000000 | com.endupdate.dragon.Variante.NORMAL.peligro, 0.34F, 0.10F, 34, 0.02F, 0.99F, 0.9F);
    }

    private static String s(String k, Object... a) {
        return Component.translatable("end_update.anuncio." + k, a).getString();
    }

    private static Aviso de(String id, int color, String[] dibujo, String numero, float parte, boolean suena, Object... a) {
        return new Aviso(id, Axelis.negra(s(id)), s(id + ".abajo", a), numero, color, dibujo, parte, suena);
    }

    /** Lo más urgente en este momento, o null. */
    private static Aviso elegir(Minecraft mc, Guardian d, boolean cubierto) {
        int m = d.momento();
        if (d.cuenta() > 0) {
            String n = String.format(java.util.Locale.ROOT, "%.1f", d.cuenta() / 20F);
            float k = Mth.clamp(d.cuenta() / (float) Guardian.T_NOVA[Math.min(3, d.fase())], 0, 1);
            return cubierto ? de("cubierto", VERDE, ESCUDO, n, k, false) : de("cubrete", ROJO, ESCUDO, n, k, true);
        }
        if (m == Guardian.CURA && !curas.isEmpty()) {
            return de("cura", VERDE, CRISTAL, curas.size() + "/" + total, curas.size() / (float) Math.max(1, total), true);
        }
        Cadena c = d.cadena();
        if (m == Guardian.FLOTA && c != null && c.portador() == null) {
            return de("cadena", Axelis.ORO, ALERTA, "", -1, true);
        }
        if (c != null && c.portador() != null && c.portador() != mc.player) {
            return de("protege", Axelis.ORO, ESCUDO, "", -1, false, c.portador().getName().getString());
        }
        if (m == Guardian.DERRIBADO || m == Guardian.AGOTADO) {
            return de("pega", MORADO, ESPADA, "", -1, false);
        }
        if (m == Guardian.PICADO && d.etapa() == 1) {
            return de("picada", ROJO, ALERTA, "", -1, true);
        }
        if (m == Guardian.RAYO && d.etapa() == 1) {
            return de("rayo", ROJO, ALERTA, "", -1, true);
        }
        return rebota > 0 ? de("placas", MORADO, CRISTAL, "", -1, false) : null;
    }

    static void render(G g, int w, int h, Minecraft mc, Guardian d, boolean cubierto, float t) {
        senales(g, w, h, mc, d, t);
        Aviso a = elegir(mc, d, cubierto);
        if (a != null && (ultimo == null || !ultimo.id.equals(a.id) || sale < 0.05F)) {
            golpe = 1;
            desde = t;
            if (a.suena) {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SONIDO, a.id.equals("cubrete") ? 0.9F : 1.12F));
            }
        }
        if (a != null) {
            ultimo = a;
        }
        // los que no tienen cuenta se quitan solos: ya se leyeron
        boolean fuera = a == null || a.parte < 0 && !a.id.equals("cadena") && t - desde > 4.5F;
        sale += ((fuera ? 0 : 1) - sale) * 0.16F;
        golpe *= 0.88F;
        if (ultimo == null || sale < 0.02F) {
            return;
        }
        dibujar(g, w, h, ultimo, t);
    }

    private static void dibujar(G g, int w, int h, Aviso a, float t) {
        float late = 0.5F + 0.5F * Mth.sin(t * (a.color == ROJO ? 11 : 6)), k = Ui.ease(Mth.clamp(sale, 0, 1));
        int tit = Ui.font().width(a.titulo), num = a.numero.isEmpty() ? 0 : Ui.font().width(Axelis.negra(a.numero)) + 12, ancho = 40 + Math.max(tit + num, Ui.font().width(a.abajo)) + 10, alto = a.parte >= 0 ? 42 : 36;
        // grande, pero que quepa en pantallas chicas
        float e = Math.min(1.5F, Math.max(1F, w * 0.36F / ancho)) * (1 + 0.16F * golpe * golpe);
        float x = w - (ancho * e + w * 0.055F) * k, y = Math.max(50, h * 0.17F);
        if (w - ancho * e - w * 0.055F < w / 2F + 110) {
            y = Math.max(y, 82);            // en pantallas angostas baja: arriba van el nombre y la fase
        }
        g.push();
        g.translate(x, y, 0);
        g.scale(e, e, 1);
        g.fill(2, 2, ancho + 2, alto + 2, Ui.alpha(Axelis.NEGRO, 0.35F * k));
        Axelis.cristal(g, 0, 0, ancho, alto, Ui.alpha(Axelis.TINTA, 0.88F * k));
        g.fill(0, 1, 32, alto - 1, Ui.alpha(a.color, (0.20F + 0.16F * late) * k));
        Axelis.marco(g, 0, 0, ancho, alto, Ui.alpha(a.color, (0.55F + 0.45F * late) * k));
        g.fill(32, 1, 33, alto - 1, Ui.alpha(a.color, 0.5F * k));
        dibujo(g, a.dibujo, 5, (alto - 22) / 2, 2, a.color, k, late);
        Axelis.contorno(g, a.titulo, 40, 9, Ui.mix(a.color, 0xFFFFFFFF, 0.30F + 0.45F * late), k);
        Axelis.texto(g, a.abajo, 40, 22, Ui.alpha(0xFFE6E2F0, k));
        if (num > 0) {
            Axelis.negraDer(g, a.numero, ancho - 8, 9, Ui.alpha(Axelis.BLANCO, k));
        }
        if (a.parte >= 0) {
            g.fill(40, 34, ancho - 8, 37, Ui.alpha(0xFFFFFFFF, 0.14F * k));
            g.fill(40, 34, 40 + Math.round((ancho - 48) * a.parte), 37, Ui.alpha(a.color, k));
        }
        if (golpe > 0.05F) {
            g.fill(1, 1, ancho - 1, alto - 1, Ui.alpha(0xFFFFFFFF, 0.55F * golpe * golpe));
        }
        g.pop();
    }

    private static void dibujo(G g, String[] f, int x, int y, int tam, int color, float a, float late) {
        int claro = Ui.alpha(Ui.mix(color, 0xFFFFFFFF, 0.75F), a), fuerte = Ui.alpha(Ui.mix(color, 0xFFFFFFFF, late * 0.25F), a);
        for (int j = 0; j < f.length; j++) {
            for (int i = 0; i < f[j].length(); ) {
                char c = f[j].charAt(i);
                int n = i;
                while (n < f[j].length() && f[j].charAt(n) == c) {
                    n++;
                }
                if (c != '.') {
                    g.fill(x + i * tam, y + j * tam, x + n * tam, y + (j + 1) * tam, c == '+' ? claro : fuerte);
                }
                i = n;
            }
        }
    }

    // ------------------------------------------------------------------ señales en el mundo

    private static void senales(G g, int w, int h, Minecraft mc, Guardian d, float t) {
        Cadena c = d.cadena();
        if (d.momento() == Guardian.FLOTA && c != null && c.portador() == null) {
            float pt = Proyeccion.partial();
            Vec3 p = new Vec3(Mth.lerp(pt, c.xo, c.getX()), Mth.lerp(pt, c.yo, c.getY()) + 3.1, Mth.lerp(pt, c.zo, c.getZ()));
            senal(g, w, h, mc, p, Axelis.ORO, true, t);
        }
        for (Efecto e : curas) {
            if (e.isAlive()) {
                senal(g, w, h, mc, e.position().add(0, 5.0, 0), VERDE, false, t);
            }
        }
    }

    /** Una marca sobre un lugar del mundo; si queda fuera de la vista, se va a la orilla y apunta hacia allá. */
    private static void senal(G g, int w, int h, Minecraft mc, Vec3 p, int color, boolean grande, float t) {
        float[] q = Proyeccion.aPantalla(p.x, p.y, p.z, w, h);
        int borde = grande ? 26 : 18;
        boolean seVe = q != null && q[0] > borde && q[0] < w - borde && q[1] > borde && q[1] < h - borde - 30;
        float brinca = Math.abs(Mth.sin(t * 5)) * (grande ? 5 : 2.5F), late = 0.5F + 0.5F * Mth.sin(t * 10);
        int x, y;
        if (seVe) {
            x = Math.round(q[0]);
            y = Math.round(q[1] - brinca);
        } else {
            // hacia qué lado hay que voltear, visto desde arriba (0: al frente)
            double a = Math.atan2(p.z - mc.player.getZ(), p.x - mc.player.getX()) - Math.toRadians(mc.player.getViewYRot(1F) + 90) - Math.PI / 2, ux = Math.cos(a), uy = Math.sin(a);
            double rx = w / 2.0 - borde - 6, ry = h / 2.0 - borde - 26, k = Math.min(rx / Math.max(0.001, Math.abs(ux)), ry / Math.max(0.001, Math.abs(uy)));
            x = (int) (w / 2.0 + ux * Math.min(k, rx));
            y = (int) (h / 2.0 + uy * Math.min(k, ry));
            for (int i = 0; i < 7; i++) {
                for (int j = -i; j <= i; j++) {
                    int X = x + (int) Math.round(ux * (borde * 0.9 + 6 - i + brinca * 0.6) - uy * j * 0.8), Y = y + (int) Math.round(uy * (borde * 0.9 + 6 - i + brinca * 0.6) + ux * j * 0.8);
                    g.fill(X, Y, X + 1, Y + 1, Ui.mix(color, 0xFFFFFFFF, i < 2 ? 0.7F : 0.2F * late));
                }
            }
        }
        if (grande) {
            // el «!» grande, con su orilla oscura
            int tam = 2, mx = x - 11, my = y - 11;
            for (int[] o : new int[][] {{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) {
                sombra(g, ALERTA, mx + o[0], my + o[1], tam);
            }
            dibujo(g, ALERTA, mx, my, tam, color, 1, late);
            if (seVe) {
                String m = Math.round(q[2]) + " m";
                Axelis.contorno(g, Axelis.fina(m), x - Ui.font().width(Axelis.fina(m)) / 2, y + 13, Axelis.BLANCO, 0.9F);
            }
        } else {
            int r = 3 + Math.round(late);
            Axelis.diamante(g, x, y, r + 2, Axelis.NEGRO, 0.6F);
            Axelis.diamante(g, x, y, r, color, 1);
        }
    }

    private static void sombra(G g, String[] f, int x, int y, int tam) {
        for (int j = 0; j < f.length; j++) {
            int a = f[j].indexOf('+'), b = f[j].lastIndexOf('+');
            if (a >= 0) {
                g.fill(x + a * tam, y + j * tam, x + (b + 1) * tam, y + (j + 1) * tam, Ui.alpha(Axelis.NEGRO, 0.9F));
            }
        }
    }
}
