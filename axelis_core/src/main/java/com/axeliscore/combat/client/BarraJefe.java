package com.axeliscore.combat.client;

import com.axeliscore.combat.Fase;
import com.axeliscore.combat.Jefe;
import com.axeliscore.fx.client.Hud;
import com.axeliscore.plat.Reloj;
import com.axeliscore.plat.client.G;
import com.axeliscore.ui.Axelis;
import com.axeliscore.ui.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.BossEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * (Cliente) La barra de los jefes con el estilo Axelis (los que devuelven true en {@link Jefe#barraAxelis}): el nombre en letra Negra,
 * la barra con un diamante en cada punta y una marca donde cambia cada fase, y debajo un diamante por fase con "FASE 2 · nombre".
 * Se llena al aparecer, el pedazo recién perdido se queda un momento en blanco antes de bajar, parpadea mientras el jefe entra a una
 * fase (no recibe daño) y se desvanece cuando muere. No usa la barra de Minecraft: se dibuja con los datos del jefe que ya llegan al
 * cliente, así que es igual en todas las versiones. Se ven hasta dos jefes, uno debajo del otro.
 */
public final class BarraJefe {
    private BarraJefe() {
    }

    /** Lo que se recuerda de cada jefe para animar su barra. */
    private static final class Est {
        float visto = -1, rezago, espera, edad, muerte, pop;
        float ultima = -1;
        int fase = -1;
    }

    private static final Map<Integer, Est> EST = new HashMap<>();
    private static long antes;

    public static void init() {
        Hud.add(BarraJefe::render);
    }

    /** El color del estilo que corresponde a un color de barra de Minecraft. */
    public static int color(BossEvent.BossBarColor c) {
        return switch (c) {
            case PINK -> Axelis.ROSA;
            case BLUE -> Axelis.AZUL;
            case GREEN -> Axelis.VERDE;
            case YELLOW -> Axelis.ORO;
            case PURPLE -> Axelis.MORADO;
            case WHITE -> Axelis.BLANCO;
            default -> Axelis.ROJO;
        };
    }

    static void render(G g, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }
        long now = Reloj.ms();
        float dt = Math.max(0F, Math.min(0.1F, (now - antes) / 1000F));
        antes = now;
        List<Jefe> jefes = new ArrayList<>();
        for (Jefe j : mc.level.getEntitiesOfClass(Jefe.class, mc.player.getBoundingBox().inflate(200))) {
            double v = j.alcanceBarra();
            if (j.esJefe() && j.barraAxelis() && !j.barraPropia() && !j.dormido() && j.getBoundingBox().intersects(mc.player.getBoundingBox().inflate(v))) {
                jefes.add(j);
            }
        }
        if (jefes.isEmpty()) {
            EST.clear();
            return;
        }
        jefes.sort(Comparator.comparingDouble(j -> j.distanceToSqr(mc.player)));
        Set<Integer> vivos = new HashSet<>();
        int y = 12;
        for (int i = 0; i < jefes.size() && i < 2; i++) {
            Jefe j = jefes.get(i);
            vivos.add(j.getId());
            y = dibujar(g, w, y, j, EST.computeIfAbsent(j.getId(), k -> new Est()), dt);
        }
        EST.keySet().retainAll(vivos);
    }

    private static int dibujar(G g, int w, int y, Jefe j, Est e, float dt) {
        float vida = j.getMaxHealth() > 0 ? Math.max(0F, Math.min(1F, j.getHealth() / j.getMaxHealth())) : 0F;
        if (e.visto < 0) {
            // recién aparece: la barra se llena desde cero
            e.visto = 0;
            e.rezago = 0;
            e.ultima = vida;
            e.fase = j.fase();
        }
        e.edad += dt;
        float a = Ui.ease(Math.min(1F, e.edad / 0.35F));
        if (j.deathTime > 0 || !j.isAlive()) {
            e.muerte += dt;
            a *= 1F - Math.min(1F, e.muerte / 1.2F);
        }
        if (a <= 0.01F) {
            return y;
        }
        // lo que se ve persigue a la vida real; lo recién perdido (en blanco) espera un momento y baja despacio
        e.visto += (vida - e.visto) * Math.min(1F, dt * (e.edad < 1.2F ? 3.5F : 14F));
        if (vida < e.ultima - 0.0005F) {
            e.espera = 0.45F;
        }
        e.ultima = vida;
        if (e.rezago < e.visto || e.edad < 1.2F) {
            e.rezago = e.visto;
        } else if (e.espera > 0) {
            e.espera -= dt;
        } else {
            e.rezago += (e.visto - e.rezago) * Math.min(1F, dt * 3F);
        }
        if (j.fase() != e.fase) {
            e.fase = j.fase();
            e.pop = 0.6F;
        }
        e.pop = Math.max(0F, e.pop - dt);

        List<Fase> fases = j.listaFases();
        int nf = fases.size(), fase = Math.max(0, Math.min(nf - 1, j.fase()));
        int color = color(fases.get(fase).color());
        if (j.entrando()) {
            // entrando a una fase no recibe daño: la barra late hacia el blanco
            color = Ui.mix(color, 0xFFFFFFFF, 0.35F + 0.35F * (float) Math.sin(Ui.tiempo() * 14F));
        }
        Component nombre = Axelis.negra(j.getDisplayName().getString());
        Axelis.contorno(g, nombre, (w - Ui.font().width(nombre)) / 2, y, Axelis.BLANCO, a);
        int bw = Math.min(236, w * 2 / 5), bx = (w - bw) / 2, by = y + 17;
        g.fill(bx - 1, by - 1, bx + bw + 1, by + 6, Ui.alpha(Axelis.NEGRO, 0.85F * a));
        Axelis.barra(g, bx, by, bw, 5, e.visto, color, Math.max(0F, e.rezago - e.visto), a);
        for (int i = 1; i < nf; i++) {
            int mx = bx + Math.round(bw * fases.get(i).desde);
            g.fill(mx, by, mx + 1, by + 5, Ui.alpha(Axelis.NEGRO, 0.85F * a));
        }
        Axelis.diamante(g, bx - 2, by + 2, 4, Axelis.ORO, a);
        Axelis.diamante(g, bx + bw + 1, by + 2, 4, Axelis.ORO, a);
        if (nf <= 1) {
            return by + 16;
        }
        // un diamante por fase (llenos los de las fases a las que ya llegó) y el rótulo de la fase
        String s = Component.translatable("axelis_core.jefe.fase", fase + 1).getString();
        Component nom = fases.get(fase).nombre();
        if (nom != null) {
            s += " · " + nom.getString();
        }
        int ancho = nf * 7 + 4 + Axelis.anchoEtiqueta(s, 2);
        int sx = (w - ancho) / 2, sy = by + 12;
        for (int i = 0; i < nf; i++) {
            int cx = sx + 3 + i * 7;
            if (i <= fase) {
                Axelis.diamante(g, cx, sy + 3, i == fase && e.pop > 0.3F ? 2 : 1, i == fase ? color(fases.get(fase).color()) : Axelis.ORO, a);
            } else {
                Axelis.diamanteHueco(g, cx, sy + 3, 1, Axelis.GRIS, a);
            }
        }
        Axelis.etiquetaContorno(g, s, sx + nf * 7 + 4, sy, Axelis.ORO_CLARO, 2, a);
        return by + 28;
    }
}
