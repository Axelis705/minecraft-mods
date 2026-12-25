package com.endupdate.client;

import com.axeliscore.combat.Fase;
import com.axeliscore.combat.client.BarraJefe;
import com.axeliscore.fx.client.Hud;
import com.axeliscore.plat.Ids;
import com.axeliscore.plat.Reloj;
import com.axeliscore.plat.client.G;
import com.axeliscore.ui.Axelis;
import com.axeliscore.ui.Ui;
import com.endupdate.EndUpdate;
import com.endupdate.dragon.Guardian;
import com.endupdate.dragon.Variante;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * La barra del dragón: su cabeza mirando al jugador, un marco de bronce con garras, y la vida como una corriente encendida. Entra armándose
 * (cae la cabeza, el marco se abre, la vida lo llena), tiembla y suelta astillas con cada golpe, se escarcha cuando no se le puede hacer
 * daño, se pone dorada cuando está derribado, y en cada marca de fase tiene una gema que se rompe al pasarla.
 */
public final class BarraDragon {
    private static final ResourceLocation VIDA = Ids.rl(EndUpdate.MODID, "textures/gui/barra_vida.png");
    private static final ResourceLocation[] MARCOS = new ResourceLocation[Variante.values().length];

    static {
        for (Variante v : Variante.values()) {
            MARCOS[v.ordinal()] = Ids.rl(EndUpdate.MODID, "textures/gui/barra_marco" + v.sufijo() + ".png");
        }
    }

    /** El marco del dragón que se está peleando (la cabeza y las gemas son del color de su variante). */
    private static ResourceLocation marco = MARCOS[0];
    private static final int CABEZA = 47, ALTO_CABEZA = 30, ALTO = 18;

    private static final class Astilla {
        float x, y, vx, vy, vida, tam;
        int color;
    }

    private static final Random AZAR = new Random();
    private static final List<Astilla> ASTILLAS = new ArrayList<>();
    private static final float[] ROTA = new float[4];
    private static int quien = -1, fase;
    private static float visto, rezago, espera, ultima, edad, muerte, tiembla, destello, dorado, escarcha, aire;
    private static float letrero = 1;
    private static long antes;

    private BarraDragon() {
    }

    static void init() {
        Hud.add(BarraDragon::render);
    }

    /** El dragón que ve el jugador (null: no hay, o todavía no ruge). */
    static Guardian actual(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            return null;
        }
        for (Guardian g : mc.level.getEntitiesOfClass(Guardian.class, mc.player.getBoundingBox().inflate(240))) {
            if (g.listo() && !g.showcasing()) {
                return g;
            }
        }
        return null;
    }

    private static void astillas(float x, float y, int n, int color, float fuerza) {
        for (int i = 0; i < n && ASTILLAS.size() < 90; i++) {
            Astilla a = new Astilla();
            a.x = x + (AZAR.nextFloat() - 0.5F) * 6;
            a.y = y + AZAR.nextFloat() * 6;
            a.vx = (AZAR.nextFloat() - 0.4F) * 70 * fuerza;
            a.vy = -(10 + AZAR.nextFloat() * 55) * fuerza;
            a.vida = 0.5F + AZAR.nextFloat() * 0.5F;
            a.tam = AZAR.nextInt(3) == 0 ? 2 : 1;
            a.color = color;
            ASTILLAS.add(a);
        }
    }

    private static void render(G g, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        long now = Reloj.ms();
        float dt = Mth.clamp((now - antes) / 1000F, 0, 0.1F);
        antes = now;
        Guardian j = actual(mc);
        if (j == null) {
            quien = -1;
            ASTILLAS.clear();
            return;
        }
        float vida = Mth.clamp(j.getHealth() / j.getMaxHealth(), 0, 1);
        List<Fase> fases = j.listaFases();
        if (quien != j.getId()) {
            quien = j.getId();
            visto = 0;
            rezago = 0;
            ultima = vida;
            edad = 0;
            muerte = 0;
            fase = j.fase();
            for (int i = 0; i < ROTA.length; i++) {
                ROTA[i] = i <= fase && i > 0 ? 9 : 0;
            }
        }
        edad += dt;
        float a = 1;
        if (!j.isAlive()) {
            muerte += dt;
            a = 1 - Mth.clamp((muerte - 2.4F) / 1.6F, 0, 1);
            vida = 0;
        }
        if (a <= 0.01F) {
            return;
        }
        int m = j.momento(), color = color(j, fases.get(Math.min(fases.size() - 1, j.fase())).color());
        marco = MARCOS[j.variante().ordinal()];
        boolean caido = m == Guardian.DERRIBADO || m == Guardian.AGOTADO, duro = j.isAlive() && (m == Guardian.NOVA || m == Guardian.LEVANTA || j.entrando() || j.enLaMarca());
        dorado += ((caido ? 1 : 0) - dorado) * Math.min(1, dt * 7);
        escarcha += ((duro ? 1 : 0) - escarcha) * Math.min(1, dt * 6);
        aire += ((!caido && !duro && j.enElAire() ? 1 : 0) - aire) * Math.min(1, dt * 5);

        // ---- cómo entra
        float cae = Mth.clamp(edad / 0.42F, 0, 1), abre = Ui.ease(Mth.clamp((edad - 0.30F) / 0.65F, 0, 1)), llena = Mth.clamp((edad - 0.85F) / 1.0F, 0, 1);
        visto += (vida * Ui.ease(llena) - visto) * Math.min(1, dt * (llena < 1 ? 30 : 13));
        int bw = ancho(w), cx = w / 2, largo = Math.round((bw / 2F) * abre), by = 26;
        if (vida < ultima - 0.0004F) {
            float cuanto = ultima - vida;
            espera = 0.5F;
            tiembla = Math.min(1, tiembla + 0.35F + cuanto * 14);
            destello = 1;
            astillas(cx - bw / 2F + bw * vida, by + 6, 5 + (int) Math.min(24, cuanto * 700), color, 1);
        }
        ultima = vida;
        if (rezago < visto || llena < 1) {
            rezago = visto;
        } else if (espera > 0) {
            espera -= dt;
        } else {
            rezago += (visto - rezago) * Math.min(1, dt * 2.6F);
        }
        tiembla = Math.max(0, tiembla - dt * 2.6F);
        destello = Math.max(0, destello - dt * 5);
        if (j.fase() > fase) {
            for (int i = fase + 1; i <= j.fase() && i < ROTA.length; i++) {
                ROTA[i] = 0.001F;
                astillas(cx - bw / 2F + bw * fases.get(i).desde, by - 1, 26, color, 1.5F);
            }
            fase = j.fase();
            tiembla = 1;
        }
        for (int i = 0; i < ROTA.length; i++) {
            if (ROTA[i] > 0) {
                ROTA[i] += dt;
            }
        }
        float t = now / 1000F, sx = tiembla * 3F * Mth.sin(t * 71), sy = tiembla * 2F * Mth.sin(t * 57 + 1);
        g.push();
        g.translate(Math.round(sx), Math.round(sy), 0);

        // ---- el hueco y la vida
        int x0 = cx - largo, x1 = cx + largo, y = by;
        if (largo > 2) {
            for (int x = x0; x < x1; x += 16) {
                int n = Math.min(16, x1 - x);
                pieza(g, x, y, 80, 0, n, ALTO, a);
            }
            int lleno = Math.round(bw * visto), tope = Math.min(lleno, x1 - (cx - bw / 2)), vx = cx - bw / 2, vy = y + 7;
            int des = Math.min(Math.round(bw * rezago), x1 - vx);
            if (des > tope) {
                // lo que acaba de perder: se queda blanco y luego se va
                g.fill(vx + Math.max(0, tope), vy, vx + des, vy + 4, Ui.alpha(Ui.mix(0xFFFFFFFF, color, 0.25F), 0.9F * a));
            }
            int base = Ui.mix(Ui.mix(color, 0xFFFFC34A, dorado * (0.75F + 0.25F * Mth.sin(t * 9))), 0xFFFFFFFF, destello * 0.55F);
            base = Ui.mix(base, 0xFF000000, aire * 0.28F);
            corriente(g, vx, vy, x0, tope, 0, t * (9 + 6 * j.fase()), Ui.alpha(base, a));
            corriente(g, vx, vy, x0, tope, 8, -t * (17 + 8 * j.fase()), Ui.alpha(0xFFFFFFFF, a * (0.55F - 0.3F * aire)));
            if (dorado > 0.02F) {
                corriente(g, vx, vy, x0, tope, 24, t * 26, Ui.alpha(0xFFFFF2C0, a * dorado));
            }
            if (escarcha > 0.02F) {
                corriente(g, vx, vy, x0, tope, 16, 0, Ui.alpha(0xFFDCEBFF, a * escarcha * 0.88F));
            }
            if (tope > 2) {
                // la punta va encendida
                float p = 0.6F + 0.4F * Mth.sin(t * 11);
                g.fill(vx + tope - 1, vy - 1, vx + tope + 1, vy + 5, Ui.alpha(0xFFFFFFFF, a * (0.55F + 0.45F * p)));
                g.fill(vx + tope - 4, vy, vx + tope - 1, vy + 4, Ui.alpha(0xFFFFFFFF, a * 0.28F * p));
            }
        }
        // ---- el marco: garras en las puntas y un clavo con su gema en cada marca
        pieza(g, x0 - 24, y, 48, 0, 30, ALTO, a);
        pieza(g, x1 - 6, y, 48, 20, 30, ALTO, a);
        for (int i = 1; i < fases.size(); i++) {
            int gx = cx - bw / 2 + Math.round(bw * fases.get(i).desde);
            if (Math.abs(gx - cx) > largo - 3) {
                continue;
            }
            pieza(g, gx - 3, y, 98, 0, 7, 17, a);
            if (Math.abs(gx - cx) < 26) {
                gema(g, gx, y + 15, i, fases, a, t);      // la de en medio, abajo: arriba está la cabeza
            } else {
                gema(g, gx, y - 1, i, fases, a, t);
            }
        }

        // ---- la cabeza
        float golpe = cae < 1 ? 0 : (float) Math.exp(-(edad - 0.42F) * 9) * Mth.sin((edad - 0.42F) * 34) * 4;
        int hx = cx - CABEZA / 2, hy = Math.round(1 - (1 - cae * cae) * 60 + golpe);
        pieza(g, hx, hy, 0, 0, CABEZA, ALTO_CABEZA, a);
        float ojos = 0.75F + 0.25F * Mth.sin(t * (2.4F + 2 * j.fase()));
        int fuego = Ui.mix(Ui.mix(color, 0xFFFFFFFF, 0.35F + 0.6F * destello), 0xFFFFD56A, dorado);
        g.blitTint(marco, hx, hy, CABEZA, ALTO_CABEZA, 0, 60, CABEZA, ALTO_CABEZA, 128, 96, Ui.alpha(fuego, a * ojos));
        if (j.fase() >= 2) {
            // lágrimas de fuego que le salen de los ojos
            for (int i = 0; i < 8; i++) {
                float k = (t * 0.9F + i * 0.37F) % 1F;
                int lado = i % 2 == 0 ? 11 : 35;
                g.fill(hx + lado + Math.round(Mth.sin(t * 3 + i) * 1.5F), hy + 18 - Math.round(k * 11), hx + lado + 1 + Math.round(Mth.sin(t * 3 + i) * 1.5F), hy + 19 - Math.round(k * 11),
                        Ui.alpha(fuego, a * (1 - k) * 0.9F));
            }
        }
        // ---- el nombre y la fase
        float sale = Ui.ease(Mth.clamp((edad - 0.9F) / 0.5F, 0, 1)) * a;
        if (sale > 0.02F) {
            Component nombre = Axelis.negra(j.getDisplayName().getString());
            Axelis.contorno(g, nombre, (w - Ui.font().width(nombre)) / 2, y + ALTO + 2, Axelis.BLANCO, sale);
            // mientras ruge sale el nombre de la fase en grande: aquí se quita para que no se encimen
            letrero += ((j.entrando() ? 0 : 1) - letrero) * Math.min(1, dt * 6);
            Component n = fases.get(Math.min(fases.size() - 1, j.fase())).nombre();
            String s = Component.translatable("axelis_core.jefe.fase", j.fase() + 1).getString() + (n == null ? "" : " · " + n.getString());
            Axelis.etiquetaContorno(g, s, (w - Axelis.anchoEtiqueta(s, 2)) / 2, y + ALTO + 15, Ui.mix(Axelis.ORO_CLARO, color, 0.35F), 2, sale * letrero);
        }
        // ---- las astillas
        for (int i = ASTILLAS.size() - 1; i >= 0; i--) {
            Astilla q = ASTILLAS.get(i);
            q.vida -= dt;
            if (q.vida <= 0) {
                ASTILLAS.remove(i);
                continue;
            }
            q.vy += 190 * dt;
            q.x += q.vx * dt;
            q.y += q.vy * dt;
            int px = Math.round(q.x), py = Math.round(q.y), z = (int) q.tam;
            g.fill(px, py, px + z, py + z, Ui.alpha(Ui.mix(q.color, 0xFFFFFFFF, 0.45F), a * Math.min(1, q.vida * 3)));
        }
        g.pop();
    }

    /** El color de la fase; en las variantes, siempre el suyo. */
    private static int color(Guardian j, net.minecraft.world.BossEvent.BossBarColor c) {
        return j.variante() == Variante.NORMAL ? BarraJefe.color(c) : 0xFF000000 | Ui.mix(0xFF000000 | j.variante().fuerte, 0xFFFFFFFF, 0.12F);
    }

    private static int ancho(int w) {
        return Mth.clamp(w * 46 / 100, 150, 250);
    }

    /** Cuánto ocupa la barra desde el centro de la pantalla, con sus garras (para no encimarle nada). */
    static int mitad(int w) {
        return ancho(w) / 2 + 26;
    }

    private static void pieza(G g, int x, int y, int u, int v, int w, int h, float a) {
        g.blitTint(marco, x, y, w, h, u, v, w, h, 128, 96, Ui.alpha(0xFFFFFFFF, a));
    }

    private static void gema(G g, int x, int y, int i, List<Fase> fases, float a, float t) {
        float r = ROTA[i];
        int color = marco == MARCOS[0] ? BarraJefe.color(fases.get(i).color()) : 0xFFFFFFFF;
        if (r > 0) {
            // al romperse salta y se apaga
            int salta = r < 0.25F ? Math.round(Mth.sin(r / 0.25F * 3.14F) * 4) : 0;
            pieza(g, x - 4, y - 4 - salta, 20, 34, 9, 9, a);
            if (r < 0.35F) {
                g.fill(x - 6, y - 1 - salta, x + 7, y + 1 - salta, Ui.alpha(0xFFFFFFFF, a * (1 - r / 0.35F)));
                g.fill(x - 1, y - 6 - salta, x + 1, y + 6 - salta, Ui.alpha(0xFFFFFFFF, a * (1 - r / 0.35F)));
            }
            return;
        }
        float late = 0.82F + 0.18F * Mth.sin(t * 2.2F + i);
        g.blitTint(marco, x - 4, y - 4, 9, 9, 0, 34, 9, 9, 128, 96, Ui.alpha(Ui.mix(0xFFFFFFFF, color, 0.35F), a));
        g.fill(x - 1, y - 2, x, y - 1, Ui.alpha(0xFFFFFFFF, a * late));
    }

    /** Un renglón de 4 pixeles que se desliza sin cortes, desde {@code vx} y solo hasta {@code ancho}. */
    private static void corriente(G g, int vx, int vy, int desde, int ancho, int fila, float corre, int argb) {
        int o = Math.floorMod((int) Math.floor(corre), 64), x = Math.max(0, desde - vx);
        while (x < ancho) {
            int u = Math.floorMod(x + o, 64), n = Math.min(64 - u, ancho - x);
            g.blitTint(VIDA, vx + x, vy, n, 4, u, fila + 2, n, 4, 64, 32, argb);
            x += n;
        }
    }
}
