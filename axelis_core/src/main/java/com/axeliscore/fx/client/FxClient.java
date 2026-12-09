package com.axeliscore.fx.client;

import com.axeliscore.fx.Fx;
import com.axeliscore.plat.client.G;
import com.axeliscore.ui.Toasts;
import com.axeliscore.ui.Ui;
import net.minecraft.network.chat.Component;

/** Lo que se ve de los efectos del Core en el cliente: temblor (lo aplica la cámara), destello, viñeta, título grande y avisos. */
public final class FxClient {
    private static float shake;
    private static long shakeStart, shakeEnd;
    private static int flashColor, vigColor, titleColor;
    private static long flashStart, flashEnd, vigStart, vigEnd, titleStart, titleEnd;
    private static Component title = Component.empty(), sub = Component.empty();

    private static final net.minecraft.resources.ResourceLocation VINETA = com.axeliscore.plat.Ids.core("textures/fx/vineta.png");
    private static final net.minecraft.resources.ResourceLocation DESTELLO = com.axeliscore.plat.Ids.core("textures/fx/destello_pantalla.png");
    private static final net.minecraft.resources.ResourceLocation RAYOS = com.axeliscore.plat.Ids.core("textures/fx/rayos.png");
    private static final net.minecraft.resources.ResourceLocation BRILLO = com.axeliscore.plat.Ids.core("textures/fx/brillo_pantalla.png");

    /** Rayos de luz que salen de un punto del mundo. */
    private static final class Rayo {
        double x, y, z;
        int color;
        long start, end;
        float vis = -1;
    }

    private static final java.util.List<Rayo> RAYITOS = new java.util.ArrayList<>();
    /** Para las pruebas: rayos que se dibujaron en el último cuadro. */
    public static int rayosVistos;

    private FxClient() {
    }

    /** Rayos de luz desde un punto del mundo (el sol de un jefe, un portal, un tesoro): se ven cuando el punto está a la vista. */
    public static void rayos(double x, double y, double z, int argb, int ticks) {
        Rayo r = new Rayo();
        r.x = x;
        r.y = y;
        r.z = z;
        r.color = argb;
        r.start = com.axeliscore.plat.Reloj.ms();
        r.end = r.start + ticks * 50L;
        RAYITOS.add(r);
        if (RAYITOS.size() > 8) {
            RAYITOS.remove(0);
        }
    }

    private static void rayos(G g, int w, int h, long now) {
        RAYITOS.removeIf(r -> now >= r.end);
        int n = 0;
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        for (Rayo r : RAYITOS) {
            float[] p = com.axeliscore.combat.client.Proyeccion.aPantalla(r.x, r.y, r.z, w, h);
            // ¿se ve el punto? (si algo lo tapa, los rayos se apagan suave)
            boolean ve = p != null && p[0] > -w * 0.3F && p[0] < w * 1.3F && p[1] > -h * 0.3F && p[1] < h * 1.3F;
            if (ve && mc.level != null && mc.player != null) {
                net.minecraft.world.phys.Vec3 cam = com.axeliscore.plat.client.Draw.camPos(), to = new net.minecraft.world.phys.Vec3(r.x, r.y, r.z);
                var hit = mc.level.clip(new net.minecraft.world.level.ClipContext(cam, to, net.minecraft.world.level.ClipContext.Block.VISUAL,
                        net.minecraft.world.level.ClipContext.Fluid.NONE, mc.player));
                ve = hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK || hit.getLocation().distanceToSqr(to) < 1.5;
            }
            float quiere = ve ? 1F : 0F;
            r.vis = r.vis < 0 ? quiere : r.vis + (quiere - r.vis) * 0.12F;
            if (p == null || r.vis < 0.01F) {
                continue;
            }
            float t = (now - r.start) / (float) Math.max(1, r.end - r.start);
            float vida = Math.min(1F, (now - r.start) / 350F) * (1 - suave(0.7F, 1F, t));
            // más fuerte cuando el punto está cerca del centro de la pantalla
            float dx = (p[0] - w / 2F) / (w / 2F), dy = (p[1] - h / 2F) / (h / 2F);
            float centro = 1 - Math.min(1F, (float) Math.sqrt(dx * dx + dy * dy) * 0.55F);
            float a0 = (r.color >>> 24) == 0 ? 0.6F : (r.color >>> 24) / 255F;
            float a = a0 * vida * r.vis * (0.45F + 0.55F * centro);
            int size = (int) (Math.max(w, h) * 1.25F);
            float giro = (float) ((now % 120_000L) / 1000.0 * 0.05);
            g.push();
            g.translate(p[0], p[1], 0);
            g.rotate(giro);
            g.blitTint(RAYOS, -size / 2, -size / 2, size, size, 0, 0, 256, 256, 256, 256, Ui.alpha(r.color | 0xFF000000, a * 0.75F));
            g.rotate(-giro * 2.3F);
            int s2 = (int) (size * 0.7F);
            g.blitTint(RAYOS, -s2 / 2, -s2 / 2, s2, s2, 0, 0, 256, 256, 256, 256, Ui.alpha(r.color | 0xFF000000, a * 0.45F));
            g.pop();
            int s3 = (int) (Math.min(w, h) * 0.45F);
            g.blitTint(BRILLO, (int) p[0] - s3 / 2, (int) p[1] - s3 / 2, s3, s3, 0, 0, 128, 128, 128, 128, Ui.alpha(0xFFFFFFFF, a * 0.8F));
            n++;
        }
        rayosVistos = n;
    }

    private static float suave(float a, float b, float x) {
        float k = Math.max(0F, Math.min(1F, (x - a) / (b - a)));
        return k * k * (3 - 2 * k);
    }

    /** Mientras sea true no hay destellos de pantalla (lo usa la grabadora de videos: tomas sin fogonazos blancos). */
    public static volatile boolean sinDestellos;

    public static void fx(int kind, int color, float strength, int ticks) {
        long now = com.axeliscore.plat.Reloj.ms();
        long end = now + ticks * 50L;
        switch (kind) {
            case Fx.SHAKE -> {
                // si ya tiembla, se queda con lo más fuerte
                if (now > shakeEnd || strength >= currentShake()) {
                    shake = strength;
                    shakeStart = now;
                    shakeEnd = end;
                }
            }
            case Fx.FLASH -> {
                if (sinDestellos) {
                    return;
                }
                flashColor = color;
                flashStart = now;
                flashEnd = end;
            }
            case Fx.VIGNETTE -> {
                vigColor = color;
                vigStart = now;
                vigEnd = end;
            }
            default -> {
            }
        }
    }

    /** El título que se ve ahora va con el estilo Axelis. */
    private static boolean titleAxelis;

    /** El título con el estilo Axelis: una banda de cristal entre dos guías, el diamante arriba, la letra Negra al doble. */
    /**
     * El letrero del estilo Axelis (cambio de fase, despertar de un jefe): una franja CHICA arriba, pegada debajo de la barra del
     * jefe, para no tapar la pelea. El nombre en la letra Negra a su tamaño normal y el lema en etiqueta debajo.
     */
    private static void tituloAxelis(G g, int w, int h, long now) {
        float age = (now - titleStart) / 1000F, left = (titleEnd - now) / 1000F;
        float a = Math.min(1, Math.min(age / 0.2F, left / 0.6F));
        float k = Ui.ease(Math.min(1, age / 0.45F));
        String ts = title.getString(), ss = sub.getString();
        int tw = com.axeliscore.ui.Axelis.anchoNegra(ts);
        int sw = ss.isEmpty() ? 0 : com.axeliscore.ui.Axelis.anchoEtiqueta(ss, 1);
        int half = Math.round((Math.max(Math.max(tw, sw), 70) / 2 + 14) * k);
        int top = 60, bot = top + (ss.isEmpty() ? 19 : 31);
        g.fill(w / 2 - half, top, w / 2 + half, bot, Ui.alpha(com.axeliscore.ui.Axelis.TINTA, 0.5F * a));
        com.axeliscore.ui.Axelis.guia(g, w / 2 - half, w / 2 + half, top, a * 2.2F, true);
        com.axeliscore.ui.Axelis.guia(g, w / 2 - half, w / 2 + half, bot, a * 2.2F, true);
        com.axeliscore.ui.Axelis.diamante(g, w / 2, top, 2, titleColor, a);
        Component c = com.axeliscore.ui.Axelis.negra(ts);
        com.axeliscore.ui.Axelis.contorno(g, c, w / 2 - Ui.font().width(c) / 2, top + 5, 0xFFF4F0E8, a * Math.min(1, age / 0.3F));
        if (!ss.isEmpty()) {
            com.axeliscore.ui.Axelis.etiquetaCentro(g, ss, w / 2, top + 19, Ui.alpha(Ui.mix(titleColor, 0xFFFFFFFF, 0.45F), a), 1);
        }
    }

    public static void title(Component t, Component s, int rgb, int ticks) {
        title = t;
        sub = s;
        titleAxelis = (rgb >>> 24) == com.axeliscore.ui.Toasts.AXELIS;
        titleColor = rgb | 0xFF000000;
        titleStart = com.axeliscore.plat.Reloj.ms();
        titleEnd = titleStart + ticks * 50L;
    }

    private static float currentShake() {
        long now = com.axeliscore.plat.Reloj.ms();
        if (now >= shakeEnd) {
            return 0;
        }
        float k = (shakeEnd - now) / (float) Math.max(1, shakeEnd - shakeStart);
        return shake * k * k;
    }

    /**
     * Giro extra de la cámara {yaw, pitch, roll} en grados (lo pide el evento de la cámara cada cuadro). Es un temblor "de cine": ruido
     * suave (no un zigzag), un golpe más fuerte al empezar y que se calma poco a poco; los temblores largos son más lentos (retumban) y
     * los cortos más rápidos (golpe).
     */
    public static float[] cameraShake() {
        float s = currentShake();
        if (s <= 0.001F) {
            return null;
        }
        long now = com.axeliscore.plat.Reloj.ms();
        double t = (now - shakeStart) / 1000.0;
        double largo = Math.max(0.05, (shakeEnd - shakeStart) / 1000.0);
        double vel = 1.0 + 1.4 * Math.max(0, 1 - largo / 2.0);          // 1 (retumbo) .. 2.4 (golpe)
        double golpe = 1 + 0.8 * Math.exp(-t * 14);                    // el primer instante pega más
        double k = s * golpe;
        return new float[] {(float) (ruido(t * vel, 0) * 2.3 * k), (float) (ruido(t * vel, 1) * 1.9 * k), (float) (ruido(t * vel, 2) * 1.5 * k)};
    }

    /** Ruido suave entre -1 y 1 (suma de ondas que no se repiten). */
    private static double ruido(double t, int canal) {
        double a = canal * 1.7 + shakeStart % 997 * 0.01;
        return (Math.sin(t * 9.3 + a) * 0.5 + Math.sin(t * 17.1 + a * 2.3) * 0.3 + Math.sin(t * 31.7 + a * 3.1) * 0.2);
    }

    /** Dibuja destello, viñeta, título y avisos encima de todo. */
    public static void render(G g, int w, int h) {
        com.axeliscore.ui.Axelis.reiniciar();
        com.axeliscore.ui.client.LookInfo.render(g, w, h);
        Hud.renderAll(g, w, h);
        long now = com.axeliscore.plat.Reloj.ms();
        rayos(g, w, h, now);
        if (now < vigEnd) {
            // orillas con degradado suave del color (entra rápido, late un poquito y se va despacio)
            float t = (now - vigStart) / (float) Math.max(1, vigEnd - vigStart);
            float entra = Math.min(1F, (now - vigStart) / 150F);
            float k = entra * (1 - suave(0.55F, 1F, t)) * (1 + 0.06F * (float) Math.sin(t * 7.5F));
            float a0 = (vigColor >>> 24) == 0 ? 0.75F : (vigColor >>> 24) / 255F;
            int c = Ui.alpha(vigColor | 0xFF000000, Math.min(1F, a0 * k));
            int mx = w / 16, my = h / 16;
            g.blitTint(VINETA, -mx, -my, w + mx * 2, h + my * 2, 0, 0, 128, 128, 128, 128, c);
        }
        if (now < flashEnd) {
            // destello: sube en un instante y se apaga como una luz de verdad (rápido al principio, lento al final); el centro más fuerte
            float t = (now - flashStart) / (float) Math.max(1, flashEnd - flashStart);
            float sube = Math.min(1F, (now - flashStart) / 45F);
            float k = sube * (float) Math.exp(-t * 3.6) * (1 - t * t);
            float a0 = (flashColor >>> 24) == 0 ? 0.85F : (flashColor >>> 24) / 255F;
            g.blitTint(DESTELLO, 0, 0, w, h, 0, 0, 128, 128, 128, 128, Ui.alpha(flashColor | 0xFF000000, Math.min(1F, a0 * k * 1.1F)));
            // resplandor que se queda un poquito más
            float k2 = sube * (float) Math.exp(-t * 1.6) * (1 - t);
            g.fill(0, 0, w, h, Ui.alpha(flashColor | 0xFF000000, a0 * k2 * 0.18F));
        }
        if (now < titleEnd && titleAxelis) {
            tituloAxelis(g, w, h, now);
        } else if (now < titleEnd) {
            float age = (now - titleStart) / 1000F;
            float left = (titleEnd - now) / 1000F;
            float a = Math.min(1, Math.min(age / 0.25F, left / 0.6F));
            float pop = Ui.pop(Math.min(1, age / 0.35F));
            String ts = title.getString(), ss = sub.getString();
            // franja de cine detrás del texto: oscura al centro y transparente hacia los lados, con dos líneas del color del título
            int cy = (int) (h * 0.32F), top = cy - 24, bot = cy + (ss.isEmpty() ? 20 : 42), half = w / 2;
            float reach = half * (0.55F + 0.45F * pop);
            for (int x = 0; x < w; x += 4) {
                float d = Math.abs(x + 2 - half) / reach;
                if (d >= 1) {
                    continue;
                }
                float k = (1 - d * d) * a;
                int c = Ui.alpha(0xFF000000, k * 0.5F);
                int mid = (top + bot) / 2;
                g.fillGradient(x, top, x + 4, mid, c & 0x00FFFFFF, c);
                g.fillGradient(x, mid, x + 4, bot, c, c & 0x00FFFFFF);
                int line = Ui.alpha(titleColor, (1 - d) * a * 0.85F);
                g.fill(x, top + 2, x + 4, top + 3, line);
                g.fill(x, bot - 3, x + 4, bot - 2, line);
            }
            g.push();
            g.translate(w / 2F, h * 0.32F, 0);
            float sc = 2.6F * (0.7F + 0.3F * pop);
            g.scale(sc, sc, 1);
            int tw = Ui.font().width(ts);
            g.drawString(Ui.font(), ts, -tw / 2, -4, Ui.alpha(titleColor, a), true);
            g.pop();
            if (!ss.isEmpty()) {
                g.push();
                g.translate(w / 2F, h * 0.32F + 22, 0);
                g.scale(1.3F, 1.3F, 1);
                int sw = Ui.font().width(ss);
                g.drawString(Ui.font(), ss, -sw / 2, 0, Ui.alpha(0xFFFFFFFF, a * 0.9F), true);
                g.pop();
            }
        }
        Toasts.render(g, w, h);
    }
}
