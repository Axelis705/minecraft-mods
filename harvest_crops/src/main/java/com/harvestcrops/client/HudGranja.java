package com.harvestcrops.client;

import com.axeliscore.data.client.ClientData;
import com.axeliscore.fx.client.Brillos;
import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.client.G;
import com.axeliscore.ui.Ui;
import com.harvestcrops.HarvestCrops;
import com.harvestcrops.net.MsgGranja;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * (Cliente) El panel de la granja, a media altura a la derecha: cuánto falta para que lleguen los cuervos (o cómo va la oleada), los
 * cultivos que quedan, cuántos defienden la zona (y cuánta vida de más traen los enemigos por eso) y el dinero propio, con el número que
 * sube cuando ganas monedas. Afuera de la zona se ve chiquito. El borde de la zona se marca con lucecitas cuando estás cerca.
 */
public final class HudGranja {
    private static final String M = HarvestCrops.MODID;
    /** Estados (mismo orden que Granja.Estado). */
    private static final int QUIETA = 0, CALMA = 1, OLEADA = 2, RESUMEN = 3;
    private static MsgGranja ultimo;
    private static long recibido, cambioEstado;
    private static int estadoAntes = -1;
    /** Lo que se ve (se acerca suave a lo real). */
    private static float verCultivos = -1, verEnemigos = -1, aparece;
    private static long anim = System.currentTimeMillis();
    /** El número de dinero que sube y el "+12" que flota. */
    private static float verDinero = -1;
    private static long cuandoVisto = Long.MIN_VALUE;
    private static int flota;
    private static long flotaDesde;

    private HudGranja() {
    }

    public static void init() {
        com.axeliscore.fx.client.Hud.add(HudGranja::dibujar);
        // el aviso de arriba también encima de las pantallas (cofres, inventario...)
        //#if MC >= 26.1
        //$$ net.minecraftforge.client.event.ScreenEvent.Render.Post.BUS.addListener(e ->
        //$$         sobrePantalla(new G(e.getGuiGraphics()), e.getScreen(), e.getScreen().width));
        //#else
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.client.event.ScreenEvent.Render.Post e) ->
                sobrePantalla(new G(e.getGuiGraphics()), e.getScreen(), e.getScreen().width));
        //#endif
        //#if MC >= 26.1
        //$$ net.minecraftforge.event.TickEvent.ClientTickEvent.Post.BUS.addListener(e -> tick());
        //#else
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.TickEvent.ClientTickEvent e) -> {
            if (e.phase == net.minecraftforge.event.TickEvent.Phase.END) {
                tick();
            }
        });
        //#endif
    }

    /**
     * Encima de cualquier pantalla abierta (un cofre, el inventario, un horno...): un aviso chiquito arriba si los cuervos están por
     * llegar o ya están en tu granja, para que no te tome por sorpresa mientras acomodas cosas.
     */
    static void sobrePantalla(G g, net.minecraft.client.gui.screens.Screen pantalla, int w) {
        MsgGranja m = actual();
        if (m == null || pantalla instanceof CampanaScreen || pantalla instanceof net.minecraft.client.gui.screens.ChatScreen) {
            return;
        }
        int seg = Math.max(0, (m.falta() + 19) / 20);
        boolean llegan = m.estado() == CALMA && seg <= 60, atacan = m.estado() == OLEADA;
        if (!llegan && !atacan) {
            return;
        }
        long now = System.currentTimeMillis();
        Font f = Ui.font();
        String s = atacan ? Component.translatable(M + ".hud.banner_atacan", m.oleada()).getString()
                : Component.translatable(M + ".hud.banner_llegan", String.format("%d:%02d", seg / 60, seg % 60)).getString();
        int bw = f.width(s) + 26, bh = 16, x = (w - bw) / 2, y = 3;
        int borde = atacan ? Ui.mix(0xFFE04848, 0xFFFFB070, 0.5F + 0.5F * (float) Math.sin(now / 140.0)) : 0xFFE8B84A;
        Ui.round(g, x - 1, y - 1, bw + 2, bh + 2, borde);
        g.fillGradient(x, y, x + bw, y + bh, 0xF0302216, 0xF01A120B);
        // una campanita que se mece
        float mece = (float) Math.sin(now / (atacan ? 70.0 : 160.0)) * 1.5F;
        int cx = x + 9 + Math.round(mece);
        g.fill(cx - 3, y + 4, cx + 3, y + 10, 0xFFE8B84A);
        g.fill(cx - 4, y + 10, cx + 4, y + 11, 0xFFC89A3A);
        g.fill(cx - 1, y + 11, cx + 1, y + 13, 0xFF6A4A2A);
        g.drawString(f, s, x + 18, y + 4, atacan ? 0xFFFFC8A8 : 0xFFFFE7A0, true);
    }

    /** (Cliente) Llega cómo va la granja cercana. */
    public static void recibir(MsgGranja m) {
        // si estás junto a una granja, manda esa; la tuya lejana solo se ve cuando no hay otra cerca
        if (m.lejos() && ultimo != null && !ultimo.lejos() && System.currentTimeMillis() - recibido < 2500) {
            return;
        }
        if (ultimo == null || m.estado() != ultimo.estado()) {
            cambioEstado = System.currentTimeMillis();
        }
        ultimo = m;
        recibido = System.currentTimeMillis();
    }

    /** La granja de la que llegó algo hace poco (o null). */
    public static MsgGranja actual() {
        return ultimo != null && System.currentTimeMillis() - recibido < 2500 ? ultimo : null;
    }

    private static CompoundTag datos() {
        return ClientData.player(M);
    }

    // ------------------------------------------------------------------ cada tick: el borde de la zona

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        MsgGranja m = actual();
        if (m == null || m.lejos() || mc.player == null || mc.level == null || mc.isPaused()) {
            return;
        }
        // lucecitas en el borde (alrededor del centro de la zona, enfrente de la campana), solo la parte cercana al jugador
        double cx = m.cx() + 0.5, cz = m.cz() + 0.5;
        double ang = Math.atan2(mc.player.getZ() - cz, mc.player.getX() - cx);
        double dist = Math.sqrt(mc.player.distanceToSqr(cx, mc.player.getY(), cz));
        if (Math.abs(dist - m.radio()) > 14) {
            return;
        }
        int color = m.estado() == OLEADA ? 0xFF5A3A : m.estado() == CALMA ? 0xFFD27A : 0x9BE08A;
        float paso = 1.6F / Math.max(4, m.radio());
        for (int i = -3; i <= 3; i++) {
            if (mc.level.getRandom().nextFloat() > 0.22F) {
                continue;
            }
            double a = ang + i * paso * 2 + (mc.level.getRandom().nextFloat() - 0.5) * paso;
            double x = cx + Math.cos(a) * (m.radio() + 0.5), z = cz + Math.sin(a) * (m.radio() + 0.5);
            int y = mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z));
            if (Math.abs(y - m.y()) > 10) {
                y = m.y();
            }
            Brillos.add(Brillos.LUZ, x, y + 0.15, z, 0, 0.012, 0, color, color, 0.16F, 0.02F, 34, 0, 0.98F, 0.9F);
        }
    }

    // ------------------------------------------------------------------ el panel

    private static void dibujar(G g, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (com.axeliscore.fx.client.Hud.oculto() || mc.player == null) {
            return;
        }
        long now = System.currentTimeMillis();
        float dt = Math.min(0.1F, (now - anim) / 1000F);
        anim = now;
        MsgGranja m = actual();
        aparece = Mth.clamp(aparece + (m != null ? dt * 4F : -dt * 4F), 0, 1);
        if (aparece <= 0 || ultimo == null) {
            return;
        }
        m = ultimo;
        if (m.estado() != estadoAntes) {
            estadoAntes = m.estado();
        }
        Font f = Ui.font();
        float a = Ui.ease(aparece);
        boolean grande = m.dentro() && !m.lejos();
        int pw = grande ? 132 : m.lejos() ? 132 : 104;
        int x = w - pw - 6 + Math.round((1 - a) * (pw + 10));
        int y = h / 2 - (grande ? 62 : 26);
        // fondo: madera oscura con borde de color según cómo va
        int acento = switch (m.estado()) {
            case CALMA -> 0xFFE8B84A;
            case OLEADA -> m.jefe() ? 0xFFE04848 : 0xFFE07A3A;
            case RESUMEN -> m.resultado() == 1 ? 0xFF8AD86A : 0xFFE05A5A;
            default -> 0xFF9BE08A;
        };
        int alto = grande ? 124 : m.lejos() && m.estado() == CALMA ? 60 : 52;
        Ui.round(g, x - 1, y - 1, pw + 2, alto + 2, Ui.alpha(0xFF000000, 0.55F * a));
        g.fillGradient(x, y, x + pw, y + alto, Ui.alpha(0xF0302216, 0.92F * a), Ui.alpha(0xF01A120B, 0.92F * a));
        g.fill(x, y, x + 2, y + alto, Ui.alpha(acento, a));
        // título: la granja de quién
        String titulo = Component.translatable(M + ".hud.granja", m.dueno().isEmpty() ? "?" : m.dueno()).getString();
        if (HarvestCrops.PRUEBA) {
            // la versión de prueba se nota
            String pr = Component.translatable(M + ".prueba.tag").getString();
            g.drawString(f, pr, x + pw - 5 - f.width(pr), y + 4, Ui.alpha(0xFFFF9A3A, a), true);
            titulo = Ui.fit(titulo, pw - 14 - f.width(pr));
        }
        g.drawString(f, Ui.fit(titulo, pw - 10), x + 6, y + 4, Ui.alpha(0xFFF0E2C8, a), true);
        int yy = y + 16;
        // lo principal: el contador o la oleada
        switch (m.estado()) {
            case QUIETA -> {
                yy = texto(g, f, Component.translatable(M + ".hud.quieta").getString(), x + 6, yy, pw - 12, Ui.alpha(0xFFCFC2A8, a));
            }
            case CALMA -> {
                g.drawString(f, Component.translatable(M + ".hud.llegan").getString(), x + 6, yy, Ui.alpha(0xFFE8D8B8, a), true);
                yy += 11;
                int seg = Math.max(0, (m.falta() + 19) / 20);
                String reloj = String.format("%d:%02d", seg / 60, seg % 60);
                boolean urge = seg <= 10;
                float pulso = urge ? 1F + 0.08F * (float) Math.sin(now / 90.0) : 1F;
                int col = urge ? 0xFFFF7A5A : 0xFFFFE7A0;
                g.push();
                g.translate(x + 6, yy, 0);
                g.scale(2F * pulso, 2F * pulso, 1);
                g.drawString(f, reloj, 0, 0, Ui.alpha(col, a), true);
                g.pop();
                String ol = Component.translatable(m.jefe() ? M + ".hud.oleada_jefe" : M + ".hud.oleada", m.oleada()).getString();
                g.drawString(f, ol, x + pw - 6 - f.width(ol), yy + 5, Ui.alpha(m.jefe() ? 0xFFFF6A6A : 0xFFE8B84A, a), true);
                yy += 21;
            }
            case OLEADA -> {
                String ol = Component.translatable(m.jefe() ? M + ".hud.oleada_jefe" : M + ".hud.oleada", m.oleada()).getString();
                float sacude = (now - cambioEstado) < 1200 ? (float) Math.sin(now / 30.0) * (1 - (now - cambioEstado) / 1200F) * 2 : 0;
                g.push();
                g.translate(x + 6 + sacude, yy, 0);
                g.scale(1.5F, 1.5F, 1);
                g.drawString(f, ol, 0, 0, Ui.alpha(m.jefe() ? 0xFFFF5A5A : 0xFFFFB070, a), true);
                g.pop();
                yy += 15;
                int quedan = m.vivos() + m.porSalir();
                float frac = m.total() <= 0 ? 0 : quedan / (float) m.total();
                verEnemigos = verEnemigos < 0 ? frac : verEnemigos + (frac - verEnemigos) * Math.min(1, dt * 6);
                String s = Component.translatable(M + ".hud.enemigos", quedan, m.total()).getString();
                g.drawString(f, s, x + 6, yy, Ui.alpha(0xFFE8D8B8, a), true);
                yy += 10;
                Ui.bar(g, x + 6, yy, pw - 12, 5, verEnemigos, 0xFFB0302A, 0xFFE0703A, (now % 100000) / 1000F);
                yy += 9;
            }
            default -> {
                boolean gano = m.resultado() == 1;
                String r = Component.translatable(gano ? M + ".hud.ganada" : M + ".hud.perdida").getString();
                g.drawString(f, r, x + 6, yy, Ui.alpha(gano ? 0xFF9BE08A : 0xFFFF7070, a), true);
                yy += 11;
                if (m.premio() != 0) {
                    String p = Component.translatable(M + ".hud.premio", (m.premio() > 0 ? "+" : "") + m.premio()).getString();
                    g.drawString(f, Ui.fit(p, pw - 12), x + 6, yy, Ui.alpha(m.premio() > 0 ? 0xFFFFD866 : 0xFFFF7070, a), true);
                    yy += 11;
                }
            }
        }
        if (!grande) {
            String fuera = Component.translatable(M + ".hud.fuera").getString();
            int colFuera = 0xFF9A8E78;
            if (m.lejos()) {
                // lejos de tu granja: te dice dónde está y, si ya llegan, que regreses
                int seg = (m.falta() + 19) / 20;
                boolean urge = m.estado() == OLEADA || m.estado() == CALMA && seg <= 60;
                fuera = urge ? Component.translatable(m.estado() == OLEADA ? M + ".hud.lejos_atacan" : M + ".hud.lejos_regresa").getString()
                        : Component.translatable(M + ".hud.lejos", m.cx(), m.cz()).getString();
                colFuera = urge ? Ui.mix(0xFFFF6A4A, 0xFFFFD27A, 0.5F + 0.5F * (float) Math.sin(now / 160.0)) : 0xFFB8A888;
            }
            g.drawString(f, Ui.fit(fuera, pw - 10), x + 6, y + alto - 11, Ui.alpha(colFuera, a), true);
            dinero(g, f, x, y + alto + 4, pw, a, now);
            return;
        }
        // cultivos
        yy = Math.max(yy, y + 58);
        float fc = m.inicio() > 0 && m.estado() == OLEADA ? m.cultivos() / (float) Math.max(1, m.inicio()) : 1F;
        verCultivos = verCultivos < 0 ? fc : verCultivos + (fc - verCultivos) * Math.min(1, dt * 5);
        String cs = Component.translatable(M + ".hud.cultivos", m.cultivos(), m.maduros()).getString();
        g.drawString(f, Ui.fit(cs, pw - 12), x + 6, yy, Ui.alpha(0xFFD8E8C0, a), true);
        yy += 10;
        int verde = verCultivos > 0.5F ? 0xFF6AC04A : verCultivos > 0.25F ? 0xFFD8B03A : 0xFFD8503A;
        Ui.bar(g, x + 6, yy, pw - 12, 5, verCultivos, Ui.mix(verde, 0xFF000000, 0.35F), verde, (now % 100000) / 1000F);
        yy += 10;
        // los que defienden y cuánta vida de más traen
        String js = Component.translatable(M + ".hud.jugadores", m.jugadores()).getString();
        g.drawString(f, js, x + 6, yy, Ui.alpha(0xFFC8D8F0, a), true);
        String vs = String.format(java.util.Locale.ROOT, "♥×%.1f", m.vida());
        g.drawString(f, vs, x + pw - 6 - f.width(vs), yy, Ui.alpha(0xFFFF8A8A, a), true);
        yy += 11;
        // récord y temporadas
        String rs = Component.translatable(M + ".hud.record", m.record(), m.temporadas()).getString();
        g.drawString(f, Ui.fit(rs, pw - 12), x + 6, yy, Ui.alpha(0xFF9A8E78, a), true);
        dinero(g, f, x, y + alto + 4, pw, a, now);
    }

    /** El dinero propio, con el número que sube y el "+N" que flota al ganar. */
    private static void dinero(G g, Font f, int x, int y, int pw, float a, long now) {
        CompoundTag d = datos();
        int real = Nbt.i(d, "dinero");
        long cuando = Nbt.l(d, "cuando");
        if (cuandoVisto == Long.MIN_VALUE) {
            cuandoVisto = cuando;
        } else if (cuando != cuandoVisto) {
            cuandoVisto = cuando;
            flota = Nbt.i(d, "ultimo");
            flotaDesde = now;
        }
        if (verDinero < 0) {
            verDinero = real;
        }
        verDinero += (real - verDinero) * 0.12F;
        if (Math.abs(real - verDinero) < 0.6F) {
            verDinero = real;
        }
        int alto = 16;
        Ui.round(g, x - 1, y - 1, pw + 2, alto + 2, Ui.alpha(0xFF000000, 0.55F * a));
        g.fillGradient(x, y, x + pw, y + alto, Ui.alpha(0xF03A2C10, 0.92F * a), Ui.alpha(0xF0241A08, 0.92F * a));
        moneda(g, x + 5, y + 3, a, now);
        String s = String.valueOf(Math.round(verDinero));
        g.drawString(f, s, x + 20, y + 4, Ui.alpha(0xFFFFE08A, a), true);
        float t = (now - flotaDesde) / 1400F;
        if (flota != 0 && t < 1) {
            String fs = (flota > 0 ? "+" : "") + flota;
            int col = flota > 0 ? 0xFF9BFF7A : 0xFFFF6A6A;
            float al = a * (t < 0.7F ? 1 : 1 - (t - 0.7F) / 0.3F);
            g.drawString(f, fs, x + 24 + f.width(s), y + 4 - Math.round(t * 10), Ui.alpha(col, al), true);
        }
    }

    /** Una moneda que gira (dibujada con rectángulos). */
    private static void moneda(G g, int x, int y, float a, long now) {
        float giro = Math.abs((float) Math.cos(now / 420.0));
        int ancho = Math.max(1, Math.round(10 * giro));
        int x0 = x + (10 - ancho) / 2;
        g.fill(x0, y + 1, x0 + ancho, y + 9, Ui.alpha(0xFFE8A82A, a));
        g.fill(x0 + (ancho > 3 ? 1 : 0), y, x0 + ancho - (ancho > 3 ? 1 : 0), y + 10, Ui.alpha(0xFFE8A82A, a));
        if (ancho > 4) {
            g.fill(x0 + 2, y + 2, x0 + ancho - 2, y + 8, Ui.alpha(0xFFFFD866, a));
            g.fill(x0 + ancho / 2, y + 3, x0 + ancho / 2 + 1, y + 7, Ui.alpha(0xFFB8781A, a));
        }
    }

    /** Escribe en varias líneas; devuelve la y de abajo. */
    private static int texto(G g, Font f, String s, int x, int y, int ancho, int col) {
        for (String l : Ui.wrap(s, ancho)) {
            g.drawString(f, l, x, y, col, true);
            y += 10;
        }
        return y;
    }
}
