package com.celular.client;

import com.celular.music.Letra;
import com.celular.plat.Ids;
import com.celular.plat.client.Draw;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.font.TextLayout;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Las letras de la canción puestas en el mundo, como en los videos musicales. Son de verdad parte del mundo (se dibujan con la misma
 * cámara, así que no tiemblan al caminar y los cerros las tapan). Cada línea sale en un lugar distinto según lo que haya alrededor:
 * <ul>
 *   <li><b>contigo</b>: en un arco delante de ti que te sigue con suavidad;</li>
 *   <li><b>cielo</b>: enormes, al fondo;</li>
 *   <li><b>criaturas</b>: arriba de los animales, monstruos y jugadores que tienes enfrente (y se mueven con ellos);</li>
 *   <li><b>cerro</b>: caen del cielo y rebotan sobre el terreno, en lo más alto que se vea;</li>
 *   <li><b>camino</b>: pintadas en el piso por donde vas;</li>
 *   <li><b>pared</b>: pintadas en la pared que miras (casas y cuevas).</li>
 * </ul>
 * Las de los demás (y las mías vistas desde fuera) también pueden ir en una corona detrás de quien canta. La marca invisible de
 * {@link Haz} las dibuja.
 */
final class LetrasMundo {
    private LetrasMundo() {
    }

    static final int CONTIGO = 0, CIELO = 1, CRIATURAS = 2, CERRO = 3, CAMINO = 4, PARED = 5, CORONA = 6;
    /** Para la prueba: siempre este lugar (-1 = el que toque). */
    static int forzar = -1;
    /** Para la prueba: en qué lugar salió la última línea. */
    static int ultimo = -1;

    private static final double MAX_LINEA = 7.0;

    // ================================================================== las palabras hechas imagen

    /** Todas las palabras de una línea en una textura (blancas con orilla oscura; el color se pone al dibujar). */
    private static final class Hoja {
        CompletableFuture<BufferedImage> lista;
        ResourceLocation rl;
        /** Por palabra: u0, v0, u1, v1, ancho del cuadrito y ancho del texto (en alturas de letra). */
        float[][] p;
        float alto;
        long uso;
        int num;
    }

    private static final Map<String, Hoja> HOJAS = new HashMap<>();
    private static int cuenta;
    private static final float PX = 88F;
    private static final int ORILLA = 15;
    private static final FontRenderContext FRC = new FontRenderContext(new AffineTransform(), true, true);

    private static java.awt.Font fuente(String t) {
        java.awt.Font f = Nitido.gruesa();
        if (f == null || f.canDisplayUpTo(t) >= 0) {
            f = new java.awt.Font("SansSerif", java.awt.Font.BOLD, 1);        // japonés, chino...: la de la computadora
        }
        return f.deriveFont(PX);
    }

    /** La hoja de estas palabras (null mientras se prepara: se hace aparte para que el juego no se trabe). */
    private static Hoja hoja(String clave, String[] palabras, boolean pastilla) {
        Hoja h = HOJAS.get(clave);
        long now = System.currentTimeMillis();
        if (h == null) {
            Hoja n = new Hoja();
            n.num = cuenta++;
            Nitido.gruesa();
            n.lista = CompletableFuture.supplyAsync(() -> pintar(n, palabras, pastilla));
            HOJAS.put(clave, n);
            h = n;
        }
        h.uso = now;
        if (h.rl == null && h.lista != null && h.lista.isDone()) {
            CompletableFuture<BufferedImage> l = h.lista;
            h.lista = null;
            if (!l.isCompletedExceptionally()) {
                BufferedImage bi = l.join();
                int w = bi.getWidth(), a = bi.getHeight();
                int[] px = bi.getRGB(0, 0, w, a, null, 0, w);
                NativeImage im = new NativeImage(w, a, false);
                for (int y = 0; y < a; y++) {
                    for (int x = 0; x < w; x++) {
                        Tex.set(im, x, y, px[y * w + x]);
                    }
                }
                h.rl = Tex.upload(Ids.mod("letras/" + h.num), im);
            }
        }
        return h.rl == null ? null : h;
    }

    private static void limpiar() {
        long now = System.currentTimeMillis();
        for (Iterator<Hoja> it = HOJAS.values().iterator(); it.hasNext(); ) {
            Hoja h = it.next();
            if (now - h.uso > 12_000) {
                if (h.rl != null) {
                    Tex.release(h.rl);
                }
                it.remove();
            }
        }
        ESCENAS.values().removeIf(e -> now - e.uso > 4000);
        SUAVE.values().removeIf(s -> now - s.uso > 4000);
    }

    static void reset() {
        for (Hoja h : HOJAS.values()) {
            if (h.rl != null) {
                Tex.release(h.rl);
            }
        }
        HOJAS.clear();
        ESCENAS.clear();
        SUAVE.clear();
    }

    private static BufferedImage pintar(Hoja h, String[] palabras, boolean pastilla) {
        int n = palabras.length;
        TextLayout[] t = new TextLayout[n];
        float sube = 0, baja = 0;
        for (int i = 0; i < n; i++) {
            String s = palabras[i].isEmpty() ? " " : palabras[i];
            t[i] = new TextLayout(s, fuente(s), FRC);
            sube = Math.max(sube, t[i].getAscent());
            baja = Math.max(baja, t[i].getDescent());
        }
        int lado = pastilla ? 44 : ORILLA, alto = (int) Math.ceil(sube + baja) + ORILLA * 2, ancho = 64;
        int[] x = new int[n], y = new int[n], w = new int[n];
        int cx = 0, cy = 0;
        for (int i = 0; i < n; i++) {
            w[i] = (int) Math.ceil(t[i].getAdvance()) + lado * 2;
            if (cx > 0 && cx + w[i] > 1024) {
                cx = 0;
                cy += alto;
            }
            x[i] = cx;
            y[i] = cy;
            cx += w[i] + 2;
            ancho = Math.max(ancho, cx);
        }
        int total = cy + alto;
        BufferedImage bi = new BufferedImage(ancho, total, BufferedImage.TYPE_INT_ARGB);
        Graphics2D d = bi.createGraphics();
        d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        d.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        float[][] p = new float[n][];
        for (int i = 0; i < n; i++) {
            if (pastilla) {
                d.setColor(new java.awt.Color(0xE0141018, true));
                d.fillRoundRect(x[i], y[i] + 4, w[i], alto - 8, alto - 8, alto - 8);
            }
            Shape s = t[i].getOutline(AffineTransform.getTranslateInstance(x[i] + lado, y[i] + ORILLA + sube));
            if (!pastilla) {
                for (int k = 3; k >= 1; k--) {                 // orilla suave: varias pasadas, cada vez más angostas y oscuras
                    d.setColor(new java.awt.Color(24, 14, 34, k == 3 ? 40 : k == 2 ? 80 : 190));
                    d.setStroke(new BasicStroke(k == 3 ? 26 : k == 2 ? 18 : 10, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    d.draw(s);
                }
            }
            d.setColor(java.awt.Color.WHITE);
            d.fill(s);
            p[i] = new float[]{x[i] / (float) ancho, y[i] / (float) total, (x[i] + w[i]) / (float) ancho, (y[i] + alto) / (float) total, w[i] / PX,
                    t[i].getAdvance() / PX};
        }
        d.dispose();
        // lo transparente también lleva color (si no, al achicar la textura salen puntitos negros)
        h.p = p;
        h.alto = alto / PX;
        return bi;
    }

    // ================================================================== lo que se dibuja en este cuadro

    /** Cuadritos con la misma textura: x, y, z, u, v por esquina y su color ARGB. */
    static final class Lote {
        ResourceLocation tex;
        double lejos;
        float[] v = new float[20 * 12];
        int[] c = new int[12];
        int n;
    }

    /** Pone una palabra: centro, hacia dónde es su derecha y su arriba, y su tamaño (altura de letra en bloques). */
    private static void poner(Lote l, Hoja h, int i, Vec3 base, Vec3 p, Vec3 r, Vec3 u, double tam, double estira, int color, float alfa) {
        if (alfa < 0.02F || tam <= 0.001) {
            return;
        }
        if (l.n == l.c.length) {
            l.c = java.util.Arrays.copyOf(l.c, l.n * 2);
            l.v = java.util.Arrays.copyOf(l.v, l.v.length * 2);
        }
        float[] q = h.p[i];
        double a = q[4] * tam / 2, b = h.alto * tam * estira / 2;
        int o = l.n * 20;
        for (int k = 0; k < 4; k++) {
            double sx = k == 0 || k == 3 ? -a : a, sy = k < 2 ? -b : b;
            l.v[o++] = (float) (p.x - base.x + r.x * sx + u.x * sy);
            l.v[o++] = (float) (p.y - base.y + r.y * sx + u.y * sy);
            l.v[o++] = (float) (p.z - base.z + r.z * sx + u.z * sy);
            l.v[o++] = sx < 0 ? q[0] : q[2];
            l.v[o++] = sy < 0 ? q[3] : q[1];
        }
        l.c[l.n++] = Math.round(Mth.clamp(alfa, 0F, 1F) * 255) << 24 | color & 0xFFFFFF;
        l.lejos = Math.max(l.lejos, p.distanceToSqr(LetrasHud.cam));
    }

    /** ¿Hay algo que cantar o anunciar? (si sí, la marca que dibuja tiene que existir). */
    static boolean hay(Minecraft mc) {
        return !PcMusica.OTROS.isEmpty() || !LetrasHud.fuentes(mc).isEmpty();
    }

    /** Arma todo lo de este cuadro ({@code base}: dónde está la marca; {@code pt}: entre qué ticks vamos, el mismo de todo el mundo). */
    static List<Lote> foto(Minecraft mc, Vec3 base, float pt) {
        List<Lote> out = new ArrayList<>();
        LetrasHud.palabras = 0;
        if (mc.level == null || mc.player == null) {
            return out;
        }
        LetrasHud.vista(mc);
        limpiar();
        chips(mc, base, pt, out);
        for (LetrasHud.Fuente f : LetrasHud.fuentes(mc)) {
            Vec3 ancla = f.fijo != null ? f.fijo : f.entity != null ? f.entity.getPosition(pt) : null;
            if (ancla == null) {
                continue;
            }
            double dist = ancla.distanceTo(LetrasHud.cam);
            if (f.mia || dist <= f.oir) {
                lineas(mc, f, ancla, dist, base, pt, out);
            }
        }
        out.sort((a, b) -> Double.compare(b.lejos, a.lejos));
        return out;
    }

    /** Arriba de la cabeza de quien comparte lo que escucha en su PC: "♪ Canción · Artista". */
    private static void chips(Minecraft mc, Vec3 base, float pt, List<Lote> out) {
        for (PcMusica.Otro o : PcMusica.OTROS.values()) {
            Entity who = mc.level.getPlayerByUUID(o.st.owner);
            if (!(who instanceof LivingEntity le) || who == mc.player) {
                continue;
            }
            double dist = who.distanceTo(mc.player);
            float a = (float) Mth.clamp((32 - dist) / 6.0, 0, 1) * (o.st.now.playing ? 1F : 0.6F);
            if (a < 0.05F || !mc.player.hasLineOfSight(le)) {
                continue;
            }
            String t = o.st.now.title + (o.st.now.artist.isEmpty() ? "" : " · " + o.st.now.artist);
            t = "♪ " + (t.length() > 46 ? t.substring(0, 45) + "…" : t);
            Hoja h = hoja("chip:" + t, new String[]{t}, true);
            if (h == null) {
                continue;
            }
            Lote l = new Lote();
            l.tex = h.rl;
            Vec3 p = who.getPosition(pt).add(0, who.getBbHeight() + 0.78, 0);
            poner(l, h, 0, base, p, derecha(), arriba(), 0.15 * Math.max(1, dist / 7), 1, 0xFFFFFF, a);
            out.add(l);
        }
    }

    private static Vec3 v(Vector3f f) {
        return new Vec3(f.x(), f.y(), f.z());
    }

    private static Vec3 derecha() {
        return v(LetrasHud.left).scale(-1);
    }

    private static Vec3 arriba() {
        return v(LetrasHud.up);
    }

    /** Dirección con ese giro y esa altura (grados; la altura crece hacia arriba). */
    private static Vec3 dir(double yaw, double alt) {
        double y = Math.toRadians(yaw), a = Math.toRadians(alt), c = Math.cos(a);
        return new Vec3(-Math.sin(y) * c, Math.sin(a), Math.cos(y) * c);
    }

    /** La derecha de quien mira con ese giro. */
    private static Vec3 lado(double yaw) {
        double y = Math.toRadians(yaw);
        return new Vec3(-Math.cos(y), 0, -Math.sin(y));
    }

    // ================================================================== cada línea

    /** Dónde quedó cada palabra de una línea (se decide cuando empieza la línea y ya no cambia). */
    private static final class Escena {
        int tipo;
        double yaw;
        Vec3[] pos;
        Vec3[] r;
        Vec3 u;
        double tam, estira = 1;
        /** Criaturas: arriba de quién va cada palabra y cuánto se corre a un lado y hacia arriba. */
        LivingEntity[] quien;
        double[] dx, dy;
        long uso;
    }

    private static final Map<String, Escena> ESCENAS = new LinkedHashMap<>();
    private static int tipoAntes = -1;

    private static float backOut(float x) {
        float c1 = 1.70158F, c3 = c1 + 1F, u = x - 1F;
        return 1F + c3 * u * u * u + c1 * u * u;
    }

    private static void lineas(Minecraft mc, LetrasHud.Fuente f, Vec3 ancla, double dist, Vec3 base, float pt, List<Lote> out) {
        Letra l = f.letra;
        double t = f.seg;
        int i = l.linea(t);
        if (i + 1 < l.lineas.size() && l.lineas.get(i + 1).t - t < 3) {
            preparar(f, i + 1);                               // la que sigue se va haciendo desde antes
        }
        if (i < 0) {
            return;
        }
        float lejos = f.mia ? 1F : (float) Mth.clamp((f.oir - dist) / 6.0, 0.0, 1.0);
        boolean yo = f.mia && f.fijo == null && f.entity == mc.player;
        for (int k = Math.max(0, i - 1); k <= i; k++) {
            double fin = l.fin(k, MAX_LINEA);
            float salida = (float) Mth.clamp(1.0 - (t - fin) / 0.5, 0.0, 1.0);
            Letra.Linea ln = l.lineas.get(k);
            if (salida <= 0F || ln.palabras.length == 0) {
                continue;
            }
            Hoja h = preparar(f, k);
            if (h == null) {
                continue;
            }
            String clave = f.clave + ":" + k + ":" + ln.texto.hashCode();
            Escena e = ESCENAS.get(clave);
            if (e == null) {
                e = elegir(mc, f, k, h, yo);
                ESCENAS.put(clave, e);
                if (f.mia) {
                    ultimo = e.tipo;
                }
            }
            e.uso = System.currentTimeMillis();
            Lote lote = new Lote();
            lote.tex = h.rl;
            double[] ts = l.tiempos(k, MAX_LINEA);
            int n = ln.palabras.length;
            Arco arco = e.tipo == CONTIGO || e.tipo == CORONA ? arco(mc, f, e.tipo, ancla, h, pt) : null;
            for (int j = 0; j < n; j++) {
                double edad = t - ts[j];
                if (edad < 0) {
                    continue;
                }
                boolean cantando = (j + 1 >= n || t < ts[j + 1]) && t < fin;
                float pop = (float) Mth.clamp(edad / 0.22, 0, 1);
                float alfa = Mth.clamp(pop * 1.7F, 0F, 1F) * salida * lejos;
                double brinca = cantando ? 1.05 : 1.0, sale = Math.max(0, t - fin);
                int hue = f.hue + j * 17 + k * 40;
                int color = D.mix(D.hsv(hue, 0.42F, 1F), 0xFFFFFFFF, cantando ? 0.92F : (float) Mth.clamp(1 - (edad - 0.4) * 1.4, 0, 0.92));
                switch (e.tipo) {
                    case CIELO -> {
                        double s = e.tam * (0.9 + 0.1 * backOut(pop)) * brinca;
                        Vec3 p = e.pos[j].add(0, e.tam * (-0.5 * (1 - suave(edad / 0.45)) + 0.03 * edad + sale * 0.5), 0);
                        poner(lote, h, j, base, p, e.r[j], e.u, s, 1, color, alfa);
                    }
                    case CERRO -> {
                        // cae, rebota y se queda un poquito chueca
                        double alto = e.tam * 7, q = edad / 0.42, y;
                        if (q < 1) {
                            y = alto * (1 - q * q);
                        } else {
                            double b1 = (edad - 0.42) / 0.3, b2 = (edad - 0.72) / 0.18;
                            y = b1 < 1 ? alto * 0.09 * 4 * b1 * (1 - b1) : b2 < 1 ? alto * 0.02 * 4 * b2 * (1 - b2) : 0;
                        }
                        double chueca = (azar(k, j) - 0.5) * 0.24 * Mth.clamp((edad - 0.3) * 4, 0, 1);
                        double golpe = q >= 1 && q < 1.35 ? 1 - 0.22 * Math.sin((q - 1) / 0.35 * Math.PI) : 1;
                        Vec3 r = e.r[j].scale(Math.cos(chueca)).add(0, Math.sin(chueca), 0), u = new Vec3(0, Math.cos(chueca), 0).add(e.r[j].scale(-Math.sin(chueca)));
                        poner(lote, h, j, base, e.pos[j].add(0, y - e.tam * 0.5 * (1 - golpe) - sale * e.tam * 0.7, 0), r, u, e.tam * brinca, golpe, color,
                                Mth.clamp((float) edad * 9F, 0F, 1F) * salida * lejos);
                    }
                    case CRIATURAS -> {
                        LivingEntity q = e.quien[j];
                        if (q.isRemoved()) {
                            continue;
                        }
                        Vec3 r = derecha().multiply(1, 0, 1).normalize();
                        double salto = edad < 0.3 ? Math.sin(edad / 0.3 * Math.PI) * 0.25 : 0;
                        Vec3 p = q.getPosition(pt).add(0, q.getBbHeight() + 0.3 + e.dy[j] + salto + sale * 0.8 + 0.05 * Math.sin(t * 2.2 + j), 0).add(r.scale(e.dx[j]));
                        poner(lote, h, j, base, p, r, arriba(), e.tam * (0.4 + 0.6 * backOut(pop)) * brinca, 1, color, alfa);
                    }
                    case CAMINO, PARED -> {
                        double s = e.tam * (1.35 - 0.35 * suave(edad / 0.25));
                        poner(lote, h, j, base, e.pos[j], e.r[j], e.u, s, e.estira, color, alfa * 0.96F);
                    }
                    default -> {
                        double x = arco.x[j], s = arco.tam * (0.45 + 0.55 * backOut(pop)) * brinca;
                        double sube = arco.y[j] + 0.18 * arco.tam * Math.sin(j * 1.9 + k) + arco.tam * (Math.min(0.5, edad * 0.12) + sale * 2.4);
                        double yaw = arco.yaw + Math.toDegrees(x / arco.radio);
                        Vec3 d = dir(yaw, arco.alt), r = lado(yaw), u = r.cross(d).scale(1);
                        if (u.y < 0) {
                            u = u.scale(-1);
                        }
                        poner(lote, h, j, base, arco.centro.add(d.scale(arco.radio)).add(u.scale(sube)), r, u, s, 1, color, alfa);
                    }
                }
            }
            if (lote.n > 0) {
                LetrasHud.palabras += lote.n;
                out.add(lote);
            }
        }
    }

    private static Hoja preparar(LetrasHud.Fuente f, int k) {
        Letra.Linea ln = f.letra.lineas.get(k);
        return ln.palabras.length == 0 ? null : hoja(ln.texto, ln.palabras, false);
    }

    private static double suave(double x) {
        double k = Mth.clamp(x, 0, 1);
        return k * k * (3 - 2 * k);
    }

    private static double azar(int a, int b) {
        double v = Math.sin(a * 12.9898 + b * 78.233 + 4.1) * 43758.5453;
        return v - Math.floor(v);
    }

    // ================================================================== el arco (contigo) y la corona

    private static final class Arco {
        Vec3 centro;
        double yaw, alt, radio, tam;
        double[] x, y;
    }

    /** Lo que sigue a alguien con suavidad: posición, giro, altura y qué tan cerca (por las paredes). */
    private static final class Suave {
        Vec3 p;
        double yaw, alt, cerca = 1;
        long t, uso;
    }

    private static final Map<String, Suave> SUAVE = new HashMap<>();

    private static Suave seguir(String clave, Vec3 p, double yaw, double alt, double cerca, double tp, double tg) {
        long now = System.nanoTime();
        Suave s = SUAVE.get(clave);
        if (s == null || s.p.distanceToSqr(p) > 64) {
            s = new Suave();
            s.p = p;
            s.yaw = yaw;
            s.alt = alt;
            s.cerca = cerca;
            SUAVE.put(clave, s);
        } else {
            double dt = Math.min(0.25, (now - s.t) / 1e9);
            double a = 1 - Math.exp(-dt / tp), b = 1 - Math.exp(-dt / tg);
            s.p = s.p.lerp(p, a);
            s.yaw += Mth.wrapDegrees(yaw - s.yaw) * b;
            s.alt += (alt - s.alt) * b;
            s.cerca += (cerca - s.cerca) * (1 - Math.exp(-dt / 0.15));
        }
        s.t = now;
        s.uso = System.currentTimeMillis();
        return s;
    }

    /** Reparte las palabras en renglones de {@code max} alturas de letra; x: centro de cada una, y: renglón (hacia abajo negativo). */
    private static double renglones(Hoja h, double max, double[] x, double[] y) {
        int n = h.p.length, desde = 0, fila = 0;
        double total = 0, ancho = 0;
        for (int j = 0; j < n; j++) {
            total += h.p[j][5] + 0.32;
        }
        // renglones parejos y los menos posibles
        int filas = (int) Math.ceil((total - 0.32) / max);
        double meta = filas <= 1 ? max : total / filas;
        while (filas > 1 && cuantos(h, meta) > filas && meta < max * 1.3) {
            meta += 0.25;
        }
        double w = 0;
        for (int j = 0; j <= n; j++) {
            double q = j < n ? h.p[j][5] : 0;
            if (j == n || w > 0 && w + q > meta) {
                double a = -(w - 0.32) / 2;
                ancho = Math.max(ancho, w - 0.32);
                for (int i = desde; i < j; i++) {
                    x[i] = a + h.p[i][5] / 2;
                    y[i] = -fila * 1.18;
                    a += h.p[i][5] + 0.32;
                }
                desde = j;
                fila++;
                w = 0;
            }
            w += q + 0.32;
        }
        for (int j = 0; j < n; j++) {
            y[j] += (fila - 1) * 0.59;
        }
        return ancho;
    }

    private static int cuantos(Hoja h, double meta) {
        int f = 1;
        double w = 0;
        for (float[] p : h.p) {
            if (w > 0 && w + p[5] > meta) {
                f++;
                w = 0;
            }
            w += p[5] + 0.32;
        }
        return f;
    }

    private static Arco arco(Minecraft mc, LetrasHud.Fuente f, int tipo, Vec3 ancla, Hoja h, float pt) {
        Arco a = new Arco();
        int n = h.p.length;
        a.x = new double[n];
        a.y = new double[n];
        Vec3 cam = LetrasHud.cam;
        if (tipo == CONTIGO) {
            double ancho = renglones(h, 11, a.x, a.y);
            Vec3 mira = v(LetrasHud.fwd);
            double yaw = Math.toDegrees(Math.atan2(-mira.x, mira.z)), alt = Math.toDegrees(Math.asin(Mth.clamp(mira.y, -1, 1)));
            a.tam = 0.4;
            a.radio = 4.3;
            Vec3 ojo = ancla.add(0, mc.player.getEyeHeight(), 0);
            // si hay una pared enfrente, el arco se acerca (y se achica igual, así se ve del mismo tamaño)
            double cerca = 1;
            for (int q = -1; q <= 1; q++) {
                Vec3 d = dir(yaw + q * 18, alt * 0.75 + 11);
                HitResult hit = mc.level.clip(new ClipContext(ojo, ojo.add(d.scale(a.radio + 0.3)), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
                if (hit.getType() == HitResult.Type.BLOCK) {
                    cerca = Math.min(cerca, Math.max(0.2, (hit.getLocation().distanceTo(ojo) - 0.25) / a.radio));
                }
            }
            Suave s = seguir(f.clave + ":arco", ojo, yaw, alt, cerca, 0.09, 0.32);
            a.centro = s.p;
            a.yaw = s.yaw;
            a.alt = Mth.clamp(s.alt * 0.75 + 11, -50, 60);
            a.radio *= s.cerca;
            a.tam *= s.cerca;
            double max = Math.toRadians(62) * a.radio;
            if (ancho * a.tam > max) {
                a.tam = max / ancho;
            }
        } else {
            renglones(h, 9, a.x, a.y);
            double yaw = Math.toDegrees(Math.atan2(-(cam.x - ancla.x), cam.z - ancla.z)) + 180;
            a.tam = 0.34;
            a.radio = f.fijo != null ? 1.7 : 1.9;
            double alto = f.fijo != null ? 0.95 : (f.entity == null ? 2.3 : f.entity.getBbHeight() + (f.mia ? 0.6 : f.clave.startsWith("pc:") || !PcMusica.OTROS.isEmpty() ? 1.75 : 1.35));
            Suave s = seguir(f.clave + ":corona", ancla.add(0, alto, 0), yaw, 0, 1, 0.09, 0.4);
            a.centro = s.p;
            a.yaw = s.yaw;
        }
        for (int j = 0; j < n; j++) {
            a.x[j] *= a.tam;
            a.y[j] *= a.tam;
        }
        return a;
    }

    // ================================================================== el director: dónde sale cada línea

    private static final int[][] ORDEN = {{CIELO, CRIATURAS, CERRO, CONTIGO}, {CRIATURAS, CAMINO, PARED, CONTIGO}, {CERRO, CIELO, PARED, CONTIGO}, {CONTIGO},
            {CAMINO, PARED, CERRO, CONTIGO}, {PARED, CRIATURAS, CIELO, CONTIGO}, {CERRO, CAMINO, CONTIGO}, {CIELO, PARED, CONTIGO}};

    private static Escena elegir(Minecraft mc, LetrasHud.Fuente f, int k, Hoja h, boolean yo) {
        boolean primera = mc.options.getCameraType().isFirstPerson();
        if (yo && (Prefs.lyricsWorld || forzar >= 0)) {
            int[] orden = forzar >= 0 ? new int[]{forzar} : ORDEN[Math.floorMod(k * 3 + f.clave.hashCode() + f.hue, ORDEN.length)];
            for (int vuelta = 0; vuelta < 2; vuelta++) {
                for (int tipo : orden) {
                    if (vuelta == 0 && tipo == tipoAntes && forzar < 0) {
                        continue;                              // dos seguidas en el mismo lugar, no (si hay de dónde escoger)
                    }
                    Escena e = tipo == CONTIGO || tipo == CORONA ? null : armar(mc, tipo, h);
                    if (e != null) {
                        tipoAntes = tipo;
                        return e;
                    }
                }
            }
        }
        Escena e = new Escena();
        e.tipo = yo && primera ? CONTIGO : CORONA;
        if (yo) {
            tipoAntes = CONTIGO;
        }
        return e;
    }

    private static Escena armar(Minecraft mc, int tipo, Hoja h) {
        Vec3 mira = v(LetrasHud.fwd), cam = LetrasHud.cam;
        double yaw = Math.toDegrees(Math.atan2(-mira.x, mira.z)), alt = Math.toDegrees(Math.asin(Mth.clamp(mira.y, -1, 1)));
        boolean alAire = mc.level.canSeeSky(net.minecraft.core.BlockPos.containing(cam));
        return switch (tipo) {
            case CIELO -> alAire && alt > -38 ? cielo(mc, h, cam, yaw, alt) : null;
            case CERRO -> alAire && alt > -45 && alt < 35 ? cerro(mc, h, cam, yaw) : null;
            case CRIATURAS -> criaturas(mc, h, cam, mira);
            case CAMINO -> alt < 14 ? camino(mc, h, yaw) : null;
            case PARED -> pared(mc, h, cam, mira);
            default -> null;
        };
    }

    private static Escena nueva(int tipo, int n) {
        Escena e = new Escena();
        e.tipo = tipo;
        e.pos = new Vec3[n];
        e.r = new Vec3[n];
        e.u = new Vec3(0, 1, 0);
        return e;
    }

    private static boolean libre(Minecraft mc, Vec3 a, Vec3 b) {
        return mc.level.clip(new ClipContext(a, b, ClipContext.Block.VISUAL, ClipContext.Fluid.ANY, mc.player)).getType() != HitResult.Type.BLOCK;
    }

    private static double vistaBloques(Minecraft mc) {
        return mc.options.getEffectiveRenderDistance() * 16.0;
    }

    /** Enormes, al fondo, en el cielo. */
    private static Escena cielo(Minecraft mc, Hoja h, Vec3 cam, double yaw, double alt) {
        int n = h.p.length;
        double d = Mth.clamp(vistaBloques(mc) * 0.55, 30, 70);
        double[] x = new double[n], y = new double[n];
        double ancho = renglones(h, 12, x, y), tam = Math.min(d * 0.108, d * 1.2 / ancho);
        // que quepa entero en la pantalla: con más renglones, el centro queda un poco más abajo
        double medio = Math.toDegrees(Math.atan((y[0] + 0.7) * tam / d)), sube = Math.max(15 + medio, Math.min(50, alt + Math.min(17, 31 - medio)));
        Vec3 c = dir(yaw, sube), r = lado(yaw), u = r.cross(c);
        if (u.y < 0) {
            u = u.scale(-1);
        }
        Vec3 centro = cam.add(c.scale(d));
        for (int q = -1; q <= 1; q++) {
            if (!libre(mc, cam, centro.add(r.scale(q * ancho * tam * 0.42)))) {
                return null;                                   // lo tapa un cerro o un árbol
            }
        }
        Escena e = nueva(CIELO, n);
        e.tam = tam;
        e.u = u;
        for (int j = 0; j < n; j++) {
            e.pos[j] = centro.add(r.scale(x[j] * tam)).add(u.scale(y[j] * tam));
            e.r[j] = r;
        }
        return e;
    }

    private static double suelo(ClientLevel l, double x, double z) {
        return l.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
    }

    /** Caen sobre lo más alto que se vea enfrente (un cerro, unos árboles, el techo de una casa) o sobre el pasto. */
    private static Escena cerro(Minecraft mc, Hoja h, Vec3 cam, double yaw) {
        ClientLevel l = mc.level;
        double lejos = Math.min(44, vistaBloques(mc) * 0.5), mejor = -1e9, md = 0, my = 0, mg = 0;
        for (double d = 9; d <= lejos; d += 1.5) {
            for (int g = -14; g <= 14; g += 7) {
                Vec3 p = cam.add(dir(yaw + g, 0).scale(d));
                double s = suelo(l, p.x, p.z), a = Math.toDegrees(Math.atan2(s + d * 0.05 - cam.y, d));
                if (a < -20 || a > 27) {
                    continue;
                }
                double nota = a * 1.6 + d * 0.12 - Math.abs(g) * 0.35;
                if (nota > mejor && libre(mc, cam, new Vec3(p.x, s + 0.6, p.z))) {
                    mejor = nota;
                    md = d;
                    my = s;
                    mg = g;
                }
            }
        }
        if (md == 0) {
            return null;
        }
        int n = h.p.length;
        double[] x = new double[n], y = new double[n];
        double ancho = renglones(h, 13, x, y), tam = Math.min(Mth.clamp(md * 0.1, 0.9, 4), md * 1.1 / ancho);
        Escena e = nueva(CERRO, n);
        e.tam = tam;
        double fila0 = y[0];
        Vec3 frente = dir(yaw + mg, 0), r = lado(yaw + mg), c = cam.add(frente.scale(md));
        for (int j = 0; j < n; j++) {
            // el segundo renglón, más cerca de ti (y sobre su propio pedazo de suelo)
            double atras = (fila0 - y[j]) * tam * 2.6;
            Vec3 p = c.add(r.scale(x[j] * tam)).subtract(frente.scale(atras));
            double s = suelo(l, p.x, p.z);
            s = s > my ? Math.min(s, my + tam * 2.5) : my - s > tam * 1.5 && atras == 0 ? my : s;
            // si la orilla del cerro le tapa los pies, sube hasta que se lea
            double alza = 0;
            while (alza < 1.5 && !libre(mc, cam, new Vec3(p.x, s + tam * (0.18 + alza), p.z))) {
                alza += 0.25;
            }
            e.pos[j] = new Vec3(p.x, s + tam * (0.44 + (alza < 1.5 ? alza : 0)), p.z);
            e.r[j] = r;
        }
        return e;
    }

    /** Arriba de las criaturas de enfrente, de izquierda a derecha, y se mueven con ellas. */
    private static Escena criaturas(Minecraft mc, Hoja h, Vec3 cam, Vec3 mira) {
        List<LivingEntity> l = new ArrayList<>();
        for (Entity q : mc.level.entitiesForRendering()) {
            if (q instanceof LivingEntity le && q != mc.player && le.isAlive() && !le.isInvisible() && !(q instanceof ArmorStand)) {
                Vec3 to = q.position().add(0, q.getBbHeight() * 0.8, 0).subtract(cam);
                double d = to.length();
                if (d > 2 && d < 24 && to.dot(mira) / d > 0.80 && mc.player.hasLineOfSight(le)) {
                    l.add(le);
                }
            }
        }
        int n = h.p.length;
        l.sort((a, b) -> Double.compare(a.distanceToSqr(cam.x, cam.y, cam.z), b.distanceToSqr(cam.x, cam.y, cam.z)));
        l = new ArrayList<>(l.subList(0, Math.min(Math.min(5, n), l.size())));
        if (l.isEmpty() || n > l.size() * 4) {
            return null;
        }
        Vec3 r = derecha();
        l.sort((a, b) -> Double.compare(a.position().subtract(cam).dot(r) / Math.max(1, a.position().distanceTo(cam)),
                b.position().subtract(cam).dot(r) / Math.max(1, b.position().distanceTo(cam))));
        Escena e = nueva(CRIATURAS, n);
        e.quien = new LivingEntity[n];
        e.dx = new double[n];
        e.dy = new double[n];
        double lejos = l.stream().mapToDouble(q -> q.position().distanceTo(cam)).average().orElse(6);
        e.tam = 0.4 * Mth.clamp(lejos / 6, 1, 2.6);
        int m = l.size(), j = 0;
        for (int i = 0; i < m; i++) {
            int hasta = Math.round((i + 1) * n / (float) m);
            // de abajo hacia arriba, dos palabras por renglón
            int filas = (hasta - j + 1) / 2;
            for (int a = j; a < hasta; a++) {
                int en = a - j, fila = en / 2;
                boolean par = en % 2 == 1, sola = !par && a + 1 >= hasta;
                double w = h.p[a][5], otra = sola ? 0 : h.p[par ? a - 1 : a + 1][5];
                e.quien[a] = l.get(i);
                e.dx[a] = sola ? 0 : (par ? 1 : -1) * (otra + 0.32) / 2 * e.tam;
                e.dy[a] = (0.5 + (filas - 1 - fila) * 1.12) * e.tam;
            }
            j = hasta;
        }
        return e;
    }

    /** Pintadas en el piso, delante de ti. */
    private static Escena camino(Minecraft mc, Hoja h, double yaw) {
        int n = h.p.length;
        double[] x = new double[n], y = new double[n];
        double ancho = renglones(h, 8, x, y), tam = Math.min(1.05, 7 / ancho);
        Vec3 pie = mc.player.position(), ojo = mc.player.getEyePosition(), frente = dir(yaw, 0), r = lado(yaw);
        Escena e = nueva(CAMINO, n);
        e.tam = tam;
        e.estira = 1.9;
        e.u = frente;
        // si vas caminando, más adelante: así alcanzas a leerlas antes de pisarlas
        double abajo = y[n - 1], lejos = 4.6 + Math.min(7, Math.hypot(mc.player.getX() - mc.player.xo, mc.player.getZ() - mc.player.zo) * 26);
        for (int j = 0; j < n; j++) {
            double d = lejos + (y[j] - abajo) * tam * e.estira;
            Vec3 p = new Vec3(pie.x, ojo.y, pie.z).add(frente.scale(d)).add(r.scale(x[j] * tam));
            if (!libre(mc, ojo, p)) {
                return null;
            }
            BlockHitResult q = mc.level.clip(new ClipContext(p, p.add(0, -4.5, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, mc.player));
            if (q.getType() != HitResult.Type.BLOCK || q.getDirection() != Direction.UP || Math.abs(q.getLocation().y - pie.y) > 1.6) {
                return null;
            }
            e.pos[j] = new Vec3(p.x, q.getLocation().y + 0.04 + 0.003 * j, p.z);
            e.r[j] = r;
        }
        // todas a la misma altura (la más alta): si el piso tiene un escalón, ninguna queda enterrada
        double alto = java.util.Arrays.stream(e.pos).mapToDouble(p -> p.y).max().orElse(0);
        for (int j = 0; j < n; j++) {
            e.pos[j] = new Vec3(e.pos[j].x, alto, e.pos[j].z);
        }
        return e;
    }

    /** Pintadas en la pared que miras. */
    private static Escena pared(Minecraft mc, Hoja h, Vec3 cam, Vec3 mira) {
        BlockHitResult q = mc.level.clip(new ClipContext(cam, cam.add(mira.scale(18)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
        if (q.getType() != HitResult.Type.BLOCK || q.getDirection().getAxis() == Direction.Axis.Y) {
            return null;
        }
        Vec3 nor = new Vec3(q.getDirection().getStepX(), 0, q.getDirection().getStepZ());
        double d = q.getLocation().subtract(cam).dot(nor.scale(-1));
        if (d < 1.6) {
            return null;
        }
        int n = h.p.length;
        double[] x = new double[n], y = new double[n];
        double ancho = renglones(h, 9, x, y), tam = Math.min(Mth.clamp(d * 0.095, 0.25, 1.4), d * 1.1 / ancho);
        Vec3 u = new Vec3(0, 1, 0), r = nor.scale(-1).cross(u);
        double mx = ancho * tam / 2, my = (Math.abs(y[0]) + 0.6) * tam;
        // la pared tiene que estar pareja donde va el texto
        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
                Vec3 p = q.getLocation().add(r.scale(a * mx)).add(u.scale(b * my));
                BlockHitResult z = mc.level.clip(new ClipContext(p.add(nor.scale(0.6)), p.subtract(nor.scale(0.1)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
                if (z.getType() != HitResult.Type.BLOCK || Math.abs(z.getLocation().subtract(q.getLocation()).dot(nor)) > 0.05) {
                    return null;
                }
            }
        }
        Escena e = nueva(PARED, n);
        e.tam = tam;
        for (int j = 0; j < n; j++) {
            e.pos[j] = q.getLocation().add(r.scale(x[j] * tam)).add(u.scale(y[j] * tam)).add(nor.scale(0.03 + 0.002 * j));
            e.r[j] = r;
        }
        return e;
    }
}
