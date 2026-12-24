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
 * Las letras de la canción puestas en el mundo, como en los videos musicales. Cada línea sale en un lugar distinto según lo que haya
 * alrededor y según qué tan rápido vas:
 * <ul>
 *   <li><b>contigo</b>: en un arco delante de ti, que te acompaña;</li>
 *   <li><b>anillo</b>: una cinta que te rodea y va girando para dejar enfrente la palabra que se canta;</li>
 *   <li><b>cielo</b>: enormes, al fondo;</li>
 *   <li><b>criaturas</b>: arriba de los animales, monstruos y jugadores que tienes enfrente (y se mueven con ellos);</li>
 *   <li><b>cerro</b>: caen del cielo y rebotan sobre el terreno, en lo más alto que se vea;</li>
 *   <li><b>camino</b>: pintadas en el piso, un poco adelante;</li>
 *   <li><b>pared</b>: pintadas en la pared que miras (casas y cuevas).</li>
 * </ul>
 * Son para jugar mientras suena la música, no para taparte la vista: van chicas ({@link #LETRA}), a un lado (el centro de la pantalla
 * queda libre, ver {@link #aUnLado}) y lejos, puestas sobre los árboles, los cerros y las casas de enfrente siempre que se pueda.
 * Las que van contigo (arco, anillo y cielo) se calculan desde la cámara, así que no se traban ni brincan aunque corras. Las que están
 * fijas en un lugar solo salen si no las vas a alcanzar antes de que termine la línea; y si aun así te acercas, las dejas atrás o volteas,
 * vuelan hacia ti y siguen contigo ({@link Escena#junto}). A las mías no las tapa nada del mundo (árboles, animales, nubes). Las de los
 * demás (y las mías vistas desde fuera) van en una corona detrás de quien canta. La marca invisible de {@link Haz} las dibuja.
 */
final class LetrasMundo {
    private LetrasMundo() {
    }

    static final int CONTIGO = 0, CIELO = 1, CRIATURAS = 2, CERRO = 3, CAMINO = 4, PARED = 5, CORONA = 6, ANILLO = 7;
    /** Para la prueba: siempre este lugar (-1 = el que toque). */
    static int forzar = -1;
    /** Para la prueba: en qué lugar salió la última línea. */
    static int ultimo = -1;
    /** Para la prueba: cuántas líneas tuvieron que volar hacia mí, y si la palabra que se canta quedó dentro de la pantalla. */
    static int volaron, cuadros, fuera, enmedio;

    private static final double MAX_LINEA = 7.0;
    /** Espacio entre palabras, en alturas de letra (la orilla oscura se come un poco). */
    private static final double AIRE = 0.44;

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
                soltar(h);
                it.remove();
            }
        }
        ESCENAS.values().removeIf(e -> now - e.uso > 4000);
        SUAVE.values().removeIf(s -> now - s.uso > 4000);
        RELOJES.values().removeIf(s -> now - s.uso > 4000);
    }

    private static void soltar(Hoja h) {
        if (h.rl != null) {
            Draw.olvidar(h.rl);
            Tex.release(h.rl);
        }
    }

    static void reset() {
        HOJAS.values().forEach(LetrasMundo::soltar);
        RELOJES.clear();
        andar = null;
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
        /** Nada del mundo la tapa. */
        boolean encima;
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
        caminar(mc, pt);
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
        out.sort((a, b) -> a.encima != b.encima ? Boolean.compare(a.encima, b.encima) : Double.compare(b.lejos, a.lejos));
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

    /** Dónde quedó cada palabra de una línea (se decide cuando empieza la línea). */
    private static final class Escena {
        int tipo;
        Vec3[] pos;
        Vec3[] r;
        Vec3 u;
        double tam, estira = 1;
        /** Criaturas: arriba de quién va cada palabra y cuánto se corre a un lado y hacia arriba. */
        LivingEntity[] quien;
        double[] dx, dy;
        /** 0 = en su lugar del mundo; 1 = ya voló hacia mí y me acompaña. {@code mal}: cuántos segundos lleva sin poderse leer. */
        double junto, mal;
        /** De qué lado de la pantalla va: 1 = derecha, -1 = izquierda. */
        int signo = -1;
        boolean vuela;
        long uso, antes;

        boolean fija() {
            return tipo == CRIATURAS || tipo == CERRO || tipo == CAMINO || tipo == PARED;
        }
    }

    /** Una palabra ya acomodada: centro, derecha, arriba y tamaño. */
    private static final class Sitio {
        Vec3 p, r, u;
        double s, estira = 1;
        float alfa = 1;
    }

    private static final Map<String, Escena> ESCENAS = new LinkedHashMap<>();
    private static int tipoAntes = -1;

    private static float backOut(float x) {
        float c1 = 1.70158F, c3 = c1 + 1F, u = x - 1F;
        return 1F + c3 * u * u * u + c1 * u * u;
    }

    /** Las líneas se van rápido (así la de antes no se encima con la que sigue). */
    private static final double SALE = 0.3;

    private static void lineas(Minecraft mc, LetrasHud.Fuente f, Vec3 ancla, double dist, Vec3 base, float pt, List<Lote> out) {
        Letra l = f.letra;
        double t = reloj(f.clave, f.seg);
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
            if (k + 1 < l.lineas.size() && l.lineas.get(k + 1).t - fin < 0.2) {
                // la que sigue entra enseguida: esta se despide un poquito antes, para que no se encimen
                fin = Math.max(l.lineas.get(k).t + 0.3, fin - 0.24);
            }
            float salida = (float) Mth.clamp(1.0 - (t - fin) / SALE, 0.0, 1.0);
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
                e = elegir(mc, f, k, h, yo, Math.max(0.5, fin - t));
                ESCENAS.put(clave, e);
                if (f.mia) {
                    ultimo = e.tipo;
                }
            }
            e.uso = System.currentTimeMillis();
            Lote lote = new Lote();
            lote.tex = h.rl;
            lote.encima = yo && e.tipo != CORONA && (mc.options.getCameraType().isFirstPerson() || e.tipo != CAMINO && e.tipo != PARED || e.vuela);
            double[] ts = l.tiempos(k, MAX_LINEA);
            int n = ln.palabras.length, canta = 0;
            while (canta + 1 < n && t >= ts[canta + 1]) {
                canta++;
            }
            Arco arco = e.tipo == CONTIGO || e.tipo == CORONA || e.tipo == CIELO ? arco(mc, f, e.tipo, ancla, h, e.signo) : e.tipo == ANILLO ? anillo(mc, h, ts, t, clave, e.signo) : null;
            if (yo && e.fija()) {
                seguirme(mc, e, canta, t < fin, pt);
            }
            Arco mio = e.junto > 0 ? arco(mc, f, CONTIGO, ancla, h, e.signo) : null;
            for (int j = 0; j < n; j++) {
                double edad = t - ts[j];
                if (edad < 0) {
                    continue;
                }
                boolean cantando = j == canta && t < fin;
                float pop = (float) Mth.clamp(edad / 0.22, 0, 1);
                float alfa = Mth.clamp(pop * 1.7F, 0F, 1F) * salida * lejos * (yo ? 0.93F : 1F);
                double brinca = 1 + 0.06 * campana(edad / 0.35), sale = Math.max(0, t - fin);
                int hue = f.hue + j * 17 + k * 40;
                int color = D.mix(D.hsv(hue, 0.38F, 1F), 0xFFFFFFFF, cantando ? 0.94F : (float) Mth.clamp(1 - (edad - 0.4) * 1.4, 0.12, 0.94));
                Sitio q = arco != null ? enArco(arco, j, k, edad, sale, pop, brinca) : enElMundo(e, j, k, t, edad, sale, pop, brinca, pt);
                if (q == null) {
                    continue;
                }
                if (mio != null) {
                    q = mezcla(q, enArco(mio, j, k, edad, sale, pop, brinca), suave(e.junto));
                }
                if (cantando && edad > 0.5 && yo && e.tipo != CORONA) {
                    cuadros++;
                    fuera += seVe(mc, q.p, 0) && !tapa(mc, q.p) ? 0 : 1;
                    enmedio += Math.toDegrees(Math.acos(Mth.clamp(q.p.subtract(LetrasHud.cam).normalize().dot(v(LetrasHud.fwd)), -1, 1))) < 7 ? 1 : 0;
                }
                poner(lote, h, j, base, q.p, q.r, q.u, q.s, q.estira, color, alfa * q.alfa);
            }
            if (lote.n > 0) {
                LetrasHud.palabras += lote.n;
                out.add(lote);
            }
        }
    }

    /** Sube y baja una vez entre 0 y 1. */
    private static double campana(double x) {
        return x <= 0 || x >= 1 ? 0 : Math.sin(x * Math.PI);
    }

    /** Una palabra que va contigo (arco, anillo o cielo) o en la corona de quien canta. */
    private static Sitio enArco(Arco a, int j, int k, double edad, double sale, float pop, double brinca) {
        Sitio q = new Sitio();
        double x = a.x[j];
        q.s = a.tam * (0.45 + 0.55 * backOut(pop)) * brinca;
        double sube = a.y[j] + a.ola * a.tam * Math.sin(j * 1.9 + k) + a.tam * (Math.min(0.4, edad * 0.1) + suave(sale / SALE) * 0.8);
        // una curva que te rodea, inclinada según hacia dónde miras (así los renglones se ven derechos también mirando hacia arriba)
        double ang = x / a.radio, co = Math.cos(ang), si = Math.sin(ang);
        Vec3 c = dir(a.yaw, a.alt), l = lado(a.yaw), u = l.cross(c);
        if (u.y < 0) {
            u = u.scale(-1);
        }
        Vec3 d = c.scale(co).add(l.scale(si)), r = l.scale(co).subtract(c.scale(si));
        q.p = a.centro.add(d.scale(a.radio)).add(u.scale(sube));
        q.r = r;
        q.u = u;
        if (a.signo != 0) {
            // la cinta: solo se ve de su lado; se apaga antes de llegar al centro de la pantalla y por atrás
            double g = Mth.wrapDegrees(a.yaw + Math.toDegrees(ang) - a.mira) * a.signo;
            q.alfa = (float) (Mth.clamp((g - 8) / 7, 0, 1) * Mth.clamp((80 - g) / 16, 0, 1));
        }
        return q.alfa <= 0F ? null : q;
    }

    /** Una palabra en su lugar del mundo (null si ya no está, por ejemplo si la criatura se fue). */
    private static Sitio enElMundo(Escena e, int j, int k, double t, double edad, double sale, float pop, double brinca, float pt) {
        Sitio q = new Sitio();
        q.u = e.u;
        q.r = e.r[j];
        q.s = e.tam * brinca;
        switch (e.tipo) {
            case CERRO -> {
                // cae, rebota y se queda un poquito chueca
                double cima = -1e9;
                for (Vec3 z : e.pos) {
                    cima = Math.max(cima, z.y);
                }
                // solo el renglón de arriba cae de lo alto; los de abajo dan un saltito (si no, atravesaban al de arriba)
                double alto = e.tam * (e.pos[j].y > cima - e.tam * 0.5 ? 7 : 0.8), c = edad / 0.42, y;
                if (c < 1) {
                    y = alto * (1 - c * c);
                } else {
                    double b1 = (edad - 0.42) / 0.3, b2 = (edad - 0.72) / 0.18;
                    y = b1 < 1 ? alto * 0.09 * 4 * b1 * (1 - b1) : b2 < 1 ? alto * 0.02 * 4 * b2 * (1 - b2) : 0;
                }
                double chueca = (azar(k, j) - 0.5) * 0.2 * Mth.clamp((edad - 0.3) * 4, 0, 1);
                double golpe = c >= 1 && c < 1.35 ? 1 - 0.22 * Math.sin((c - 1) / 0.35 * Math.PI) : 1;
                q.r = e.r[j].scale(Math.cos(chueca)).add(0, Math.sin(chueca), 0);
                q.u = new Vec3(0, Math.cos(chueca), 0).add(e.r[j].scale(-Math.sin(chueca)));
                q.p = e.pos[j].add(0, y - e.tam * 0.5 * (1 - golpe), 0);
                q.estira = golpe;
            }
            case CRIATURAS -> {
                LivingEntity c = e.quien[j];
                if (c.isRemoved() && e.junto <= 0) {
                    return null;
                }
                q.r = derecha().multiply(1, 0, 1).normalize();
                q.u = arriba();
                double salto = edad < 0.3 ? Math.sin(edad / 0.3 * Math.PI) * 0.25 : 0;
                q.p = c.getPosition(pt).add(0, c.getBbHeight() + 0.3 + e.dy[j] + salto + sale * 0.8 + 0.04 * Math.sin(t * 2.2 + j), 0).add(q.r.scale(e.dx[j]));
                q.s = e.tam * (0.4 + 0.6 * backOut(pop)) * brinca;
            }
            default -> {
                q.p = e.pos[j];
                q.s = e.tam * (1.35 - 0.35 * suave(edad / 0.25));
                q.estira = e.estira;
                q.alfa = 0.97F;
            }
        }
        return q;
    }

    /** A medio camino entre dos lugares, visto desde la cámara: la palabra vuela en curva alrededor de ti y no te atraviesa. */
    private static Sitio mezcla(Sitio a, Sitio b, double k) {
        if (b == null || k <= 0) {
            return a;
        }
        if (k >= 1) {
            return b;
        }
        Vec3 cam = LetrasHud.cam, pa = a.p.subtract(cam), pb = b.p.subtract(cam);
        double da = Math.max(0.5, pa.length()), db = pb.length(), d = Math.exp(Mth.lerp(k, Math.log(da), Math.log(db)));
        Sitio q = new Sitio();
        Vec3 dir = pa.scale(1 / da).lerp(pb.scale(1 / db), k);
        q.p = cam.add((dir.lengthSqr() < 1e-4 ? pb.scale(1 / db) : dir.normalize()).scale(d));
        q.r = gira(a.r, b.r, k);
        q.u = gira(a.u, b.u, k);
        q.s = Mth.lerp(k, a.s / da, b.s / db) * d;
        q.estira = Mth.lerp(k, a.estira, b.estira);
        q.alfa = (float) Mth.lerp(k, a.alfa, b.alfa);
        return q;
    }

    private static Vec3 gira(Vec3 a, Vec3 b, double k) {
        Vec3 v = a.lerp(b, k);
        return v.lengthSqr() < 1e-3 ? b : v.normalize();
    }

    /** ¿Ese punto cae dentro de la pantalla? ({@code margen}: qué parte de la orilla no cuenta). */
    private static boolean seVe(Minecraft mc, Vec3 p, double margen) {
        double an = 240.0 * mc.getWindow().getWidth() / Math.max(1, mc.getWindow().getHeight());
        float[] q = LetrasHud.proyectar(p);
        // la pantalla de cuentas mide 427 x 240, con el centro en 213, 120
        return q != null && Math.abs(q[0] - 213) < an / 2 * (1 - margen) && Math.abs(q[1] - 120) < 120 * (1 - margen);
    }

    /** De qué lado de la pantalla está el celular que tengo en la mano: 1 = derecha, -1 = izquierda, 0 = no lo veo (no está o no es primera persona). */
    private static int mano(Minecraft mc) {
        if (!mc.options.getCameraType().isFirstPerson()) {
            return 0;
        }
        int der = mc.player.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? 1 : -1;
        return mc.player.getMainHandItem().getItem() instanceof com.celular.PhoneItem ? der : mc.player.getOffhandItem().getItem() instanceof com.celular.PhoneItem ? -der : 0;
    }

    /** ¿Ese punto queda detrás del celular que tengo en la mano? */
    private static boolean tapa(Minecraft mc, Vec3 p) {
        int m = mano(mc);
        float[] q = m == 0 ? null : LetrasHud.proyectar(p);
        return q != null && q[1] > 118 && (q[0] - 213) * m > 44 && (q[0] - 213) * m < 135;
    }

    /** Alto de una letra visto desde la cámara (en radianes): del tamaño de un subtítulo, no de un cartel. */
    private static final double LETRA = 0.06;

    /** Media pantalla a lo ancho, en grados. */
    private static double media(Minecraft mc) {
        double an = mc.getWindow().getWidth() / (double) Math.max(1, mc.getWindow().getHeight());
        return Math.toDegrees(Math.atan(an * Math.tan(Math.toRadians(mc.options.fov().get()) / 2)));
    }

    /** A cuántos grados del centro va el texto (a media distancia entre el centro y la orilla). */
    private static double aUnLado(Minecraft mc) {
        return Mth.clamp(media(mc) * 0.54, 13, 30);
    }

    /** Lo más ancho que puede ser (en radianes) para no llegar ni al centro ni a la orilla. */
    private static double cabe(Minecraft mc) {
        double o = aUnLado(mc);
        return Math.toRadians(Mth.clamp(2 * Math.min(o - 9, media(mc) - o - 3), 10, 32));
    }

    /** Si la línea que se canta ya no se alcanza a leer (te acercaste, la pasaste o volteaste), que vuele hacia ti. */
    private static void seguirme(Minecraft mc, Escena e, int canta, boolean sigue, float pt) {
        long now = System.nanoTime();
        double dt = e.antes == 0 ? 0 : Math.min(0.1, (now - e.antes) / 1e9);
        e.antes = now;
        if (!e.vuela && sigue) {
            Vec3 p = e.tipo == CRIATURAS ? e.quien[canta].getPosition(pt).add(0, e.quien[canta].getBbHeight() + 0.5, 0) : e.pos[canta];
            Vec3 d = p.subtract(LetrasHud.cam);
            boolean encimaDeMi = Math.hypot(d.x, d.z) < (e.tipo == CAMINO ? 4.5 : e.tipo == PARED ? 1.6 : 6) + rapidez * 0.4;
            boolean mal = encimaDeMi || !seVe(mc, p, 0.02) || tapa(mc, p) || e.tipo == CRIATURAS && !e.quien[canta].isAlive();
            // voltear un momento (pelear, minar) no la mueve; si de verdad quedó fuera, te alcanza
            e.mal = mal ? e.mal + dt * (encimaDeMi ? 4 : 1) : 0;
            if (e.mal > 0.55) {
                e.vuela = true;
                e.signo = mano(mc) != 0 ? -mano(mc) : d.dot(derecha()) >= 0 ? 1 : -1;       // por el lado donde estaba
                volaron++;
            }
        }
        if (e.vuela) {
            e.junto = Math.min(1, e.junto + dt / 0.7);
        }
    }

    // ================================================================== el reloj de la canción y qué tan rápido voy

    private static final class Reloj {
        double seg;
        long t, uso;
    }

    private static final Map<String, Reloj> RELOJES = new HashMap<>();

    /** El segundo de la canción, parejo: la tarjeta de sonido lo da a saltitos y las palabras se movían a tirones. */
    private static double reloj(String clave, double seg) {
        long now = System.nanoTime();
        Reloj r = RELOJES.computeIfAbsent(clave, k -> new Reloj());
        double dt = (now - r.t) / 1e9, cree = r.seg + dt, error = seg - cree;
        if (LetrasHud.prueba() >= 0 || r.t == 0 || dt > 0.5 || Math.abs(error) > 0.3) {
            r.seg = seg;                                       // empezó, se adelantó o cambió de canción
        } else {
            r.seg = Math.max(r.seg, cree + error * Math.min(1, dt * 2.5));
        }
        r.t = now;
        r.uso = System.currentTimeMillis();
        return r.seg;
    }

    /** Hacia dónde y qué tan rápido voy (bloques por segundo, sin subir ni bajar), suavizado. */
    private static Vec3 vel = Vec3.ZERO, andar;
    static double rapidez;
    private static long andarAt;

    private static void caminar(Minecraft mc, float pt) {
        Vec3 p = mc.player.getPosition(pt);
        long now = System.nanoTime();
        double dt = (now - andarAt) / 1e9;
        if (andar == null || dt > 0.5 || p.distanceToSqr(andar) > 100) {
            vel = Vec3.ZERO;
        } else if (dt < 0.004) {
            return;                                            // el mismo cuadro (sombras de un shader)
        } else {
            vel = vel.lerp(new Vec3((p.x - andar.x) / dt, 0, (p.z - andar.z) / dt), 1 - Math.exp(-dt / 0.2));
        }
        andar = p;
        andarAt = now;
        rapidez = vel.length();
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
        double yaw, alt, radio, tam, ola = 0.18;
        /** La cinta: de qué lado va (0 = no es la cinta) y hacia dónde miro. */
        int signo;
        double mira;
        double[] x, y;
    }

    /** Lo que gira detrás de tu mirada con suavidad (llega frenando, sin tirones). */
    private static final class Suave {
        double yaw, alt, vy, va;
        long t, uso;
    }

    private static final Map<String, Suave> SUAVE = new HashMap<>();

    /** {@code libre}: cuántos grados puedes voltear sin que se mueva; {@code max}: lo más que se puede quedar atrás. */
    private static Suave seguir(String clave, double yaw, double alt, double tarda, double libre, double max) {
        long now = System.nanoTime();
        Suave s = SUAVE.get(clave);
        double dt = s == null ? 1 : (now - s.t) / 1e9;
        if (s == null || dt > 0.6) {
            s = new Suave();
            s.yaw = yaw;
            s.alt = alt;
            SUAVE.put(clave, s);
        } else {
            double falta = Mth.wrapDegrees(yaw - s.yaw), va = alt - s.alt;
            falta = Math.signum(falta) * Math.max(0, Math.abs(falta) - libre);
            va = Math.signum(va) * Math.max(0, Math.abs(va) - libre * 0.6);
            // resorte que no se pasa de largo (en pasitos, para que sea igual con pocos o muchos cuadros)
            double w = 2 / tarda;
            for (double q = Math.min(dt, 0.25); q > 1e-6; q -= 0.008) {
                double h = Math.min(q, 0.008);
                s.vy += (falta * w * w - s.vy * 2 * w) * h;
                s.va += (va * w * w - s.va * 2 * w) * h;
                s.yaw += s.vy * h;
                s.alt += s.va * h;
                falta -= s.vy * h;
                va -= s.va * h;
            }
            double lejos = Mth.wrapDegrees(yaw - s.yaw);
            if (Math.abs(lejos) > max) {
                s.yaw = yaw - Math.signum(lejos) * max;
            }
            s.alt = Mth.clamp(s.alt, alt - max, alt + max);
        }
        s.t = now;
        s.uso = System.currentTimeMillis();
        return s;
    }

    private static double yawVista() {
        return Math.toDegrees(Math.atan2(-LetrasHud.fwd.x, LetrasHud.fwd.z));
    }

    private static double altVista() {
        return Math.toDegrees(Math.asin(Mth.clamp(LetrasHud.fwd.y, -1, 1)));
    }

    /** Reparte las palabras en renglones de {@code max} alturas de letra; x: centro de cada una, y: renglón (hacia abajo negativo). */
    private static double renglones(Hoja h, double max, double[] x, double[] y) {
        int n = h.p.length, desde = 0, fila = 0;
        double total = 0, ancho = 0;
        for (int j = 0; j < n; j++) {
            total += h.p[j][5] + AIRE;
        }
        // renglones parejos y los menos posibles
        int filas = (int) Math.ceil((total - AIRE) / max);
        double meta = filas <= 1 ? max : total / filas;
        while (filas > 1 && cuantos(h, meta) > filas && meta < max * 1.3) {
            meta += 0.25;
        }
        double w = 0;
        for (int j = 0; j <= n; j++) {
            double q = j < n ? h.p[j][5] : 0;
            if (j == n || w > 0 && w + q > meta) {
                double a = -(w - AIRE) / 2;
                ancho = Math.max(ancho, w - AIRE);
                for (int i = desde; i < j; i++) {
                    x[i] = a + h.p[i][5] / 2;
                    y[i] = -fila * 1.18;
                    a += h.p[i][5] + AIRE;
                }
                desde = j;
                fila++;
                w = 0;
            }
            w += q + AIRE;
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
            w += p[5] + AIRE;
        }
        return f;
    }

    /** A qué distancia van las que te acompañan: lejos, así el balanceo de la cámara al correr casi no las mueve. */
    private static final double RADIO = 30, CIELO_RADIO = 60;

    /** Bajo el agua no se ve tan lejos. */
    private static double radio(Minecraft mc) {
        return mc.player.isUnderWater() ? 8 : RADIO;
    }

    private static Arco arco(Minecraft mc, LetrasHud.Fuente f, int tipo, Vec3 ancla, Hoja h, int signo) {
        Arco a = new Arco();
        int n = h.p.length;
        a.x = new double[n];
        a.y = new double[n];
        a.centro = LetrasHud.cam;
        if (tipo == CONTIGO) {
            double ancho = renglones(h, 8.5, a.x, a.y);
            // te sigue con calma: puedes mirar alrededor sin que se mueva
            Suave s = seguir(f.clave + ":arco", yawVista(), altVista(), 0.55, 6, 12);
            a.yaw = s.yaw + signo * aUnLado(mc);
            a.alt = Mth.clamp(s.alt * 0.85 + 7, -55, 60);
            a.radio = radio(mc);
            a.tam = Math.min(LETRA, cabe(mc) / ancho) * a.radio;
            a.ola = 0.1;
        } else if (tipo == CIELO) {
            double ancho = renglones(h, 9, a.x, a.y);
            Suave s = seguir(f.clave + ":cielo", yawVista(), altVista(), 0.8, 9, 14);
            a.radio = CIELO_RADIO;
            a.tam = Math.min(LETRA * 1.25, cabe(mc) * 1.1 / ancho) * CIELO_RADIO;
            // que quepa entero en la pantalla y no baje del horizonte
            double medio = Math.toDegrees(Math.atan((a.y[0] + 0.7) * a.tam / CIELO_RADIO));
            a.yaw = s.yaw + signo * aUnLado(mc) * 0.95;
            a.alt = Mth.clamp(s.alt + Math.min(18, 31 - medio), 9 + medio, 60);
            a.ola = 0;
        } else {
            Vec3 cam = LetrasHud.cam;
            renglones(h, 9, a.x, a.y);
            double alto = f.fijo != null ? 0.95 : (f.entity == null ? 2.3 : f.entity.getBbHeight() + (f.mia ? 0.6 : f.clave.startsWith("pc:") || !PcMusica.OTROS.isEmpty() ? 1.75 : 1.35));
            a.tam = 0.34;
            a.radio = f.fijo != null ? 1.7 : 1.9;
            a.centro = ancla.add(0, alto, 0);
            a.yaw = seguir(f.clave + ":corona", Math.toDegrees(Math.atan2(-(cam.x - ancla.x), cam.z - ancla.z)) + 180, 0, 0.35, 0, 60).yaw;
        }
        for (int j = 0; j < n; j++) {
            a.x[j] *= a.tam;
            a.y[j] *= a.tam;
        }
        return a;
    }

    /** La cinta que te rodea: un solo renglón que pasa por un lado, con la palabra que se canta a media distancia entre el centro y la orilla. */
    private static Arco anillo(Minecraft mc, Hoja h, double[] ts, double t, String clave, int signo) {
        Arco a = new Arco();
        int n = h.p.length;
        a.x = new double[n];
        a.y = new double[n];
        a.centro = LetrasHud.cam;
        a.radio = radio(mc);
        double letra = LETRA * 1.08;
        a.tam = letra * a.radio;
        a.ola = 0.08;
        double w = 0;
        for (int j = 0; j < n; j++) {
            a.x[j] = w + h.p[j][5] / 2;
            w += h.p[j][5] + AIRE;
        }
        w -= AIRE;
        // cuánto cabe de ese lado (en alturas de letra): si cabe toda, va quieta
        double cabe = cabe(mc) / letra, foco = w / 2;
        if (w > cabe) {
            int c = 0;
            while (c + 1 < n && t >= ts[c + 1]) {
                c++;
            }
            // se va deslizando durante cada palabra, hacia donde va a estar la que sigue
            double sig = c + 1 < n ? a.x[c + 1] : a.x[c], dura = c + 1 < n ? Math.max(0.15, ts[c + 1] - ts[c]) : 1;
            foco = resbala(clave, Mth.lerp(Mth.clamp((t - ts[c]) / dura, 0, 1), a.x[c], sig));
        }
        Suave s = seguir("anillo", yawVista(), altVista(), 0.5, 5, 12);
        a.signo = signo;
        a.mira = yawVista();
        a.yaw = s.yaw + signo * aUnLado(mc);
        a.alt = Mth.clamp(s.alt * 0.85 + 9, -50, 60);
        for (int j = 0; j < n; j++) {
            double x = a.x[j] - foco;
            a.x[j] = x * a.tam;
            a.y[j] = a.tam * 0.004 * x * x;                    // las orillas suben un poquito
        }
        return a;
    }

    /** El foco de la cinta, sin tirones entre una palabra larga y una corta. */
    private static double resbala(String clave, double meta) {
        long now = System.nanoTime();
        Suave s = SUAVE.get("foco:" + clave);
        if (s == null) {
            s = new Suave();
            s.yaw = meta;
            SUAVE.put("foco:" + clave, s);
        } else {
            s.yaw += (meta - s.yaw) * (1 - Math.exp(-Math.min(0.25, (now - s.t) / 1e9) / 0.16));
        }
        s.t = now;
        s.uso = System.currentTimeMillis();
        return s.yaw;
    }

    // ================================================================== el director: dónde sale cada línea

    // CAMINO no se usa: en el piso y a lo lejos casi no se leen (queda para la prueba)
    private static final int[][] QUIETO = {{CERRO, CRIATURAS, CIELO}, {CRIATURAS, CERRO, PARED}, {CIELO, CERRO, PARED}, {CERRO, PARED, ANILLO}, {CERRO, CIELO, PARED},
            {ANILLO, CERRO}, {PARED, CERRO, CIELO}, {CERRO, CIELO}, {CRIATURAS, CIELO, PARED}};
    /** Caminando o corriendo: en el paisaje, tan lejos que no las alcanzas antes de que termine la línea, o a tu lado. */
    private static final int[][] ANDANDO = {{CERRO, CIELO, CONTIGO}, {CIELO, CERRO, ANILLO}, {CERRO, ANILLO}, {ANILLO, CERRO}, {CERRO, CONTIGO}, {CONTIGO, CIELO},
            {CRIATURAS, CERRO, CONTIGO}};

    private static Escena elegir(Minecraft mc, LetrasHud.Fuente f, int k, Hoja h, boolean yo, double dura) {
        boolean primera = mc.options.getCameraType().isFirstPerson();
        // de qué lado: el contrario al celular que llevas en la mano; si no, cambia cada tres líneas (no en cada una: cansa la vista)
        int signo = mano(mc) != 0 ? -mano(mc) : Math.floorMod(k / 3 + f.hue, 2) == 0 ? -1 : 1;
        if (yo && (Prefs.lyricsWorld || forzar >= 0)) {
            int[][] tabla = rapidez > 1.2 ? ANDANDO : QUIETO;
            int[] orden = forzar >= 0 ? new int[]{forzar} : tabla[Math.floorMod(k * 2 + f.clave.hashCode() + f.hue, tabla.length)];
            for (int vuelta = 0; vuelta < 2; vuelta++) {
                for (int tipo : orden) {
                    if (vuelta == 0 && tipo == tipoAntes && tipo != CERRO && forzar < 0 || !primera && (tipo == CONTIGO || tipo == ANILLO) && forzar < 0
                            || rapidez > 5 && tipo == CRIATURAS && forzar < 0 || rapidez > 9 && tipo == CERRO && forzar < 0) {
                        continue;                              // dos seguidas en el mismo lugar, no (si hay de dónde escoger)
                    }
                    Escena e = armar(mc, tipo, h, dura, signo);
                    if (e != null) {
                        tipoAntes = tipo;
                        return e;
                    }
                }
            }
        }
        Escena e = new Escena();
        e.tipo = yo && primera ? CONTIGO : CORONA;
        e.signo = signo;
        if (yo) {
            tipoAntes = CONTIGO;
        }
        return e;
    }

    /** {@code dura}: cuántos segundos le quedan a la línea (para no ponerla donde la vas a alcanzar). */
    private static Escena armar(Minecraft mc, int tipo, Hoja h, double dura, int signo) {
        // si de ese lado no hay dónde, del otro (salvo que ahí esté el celular)
        for (int v = 0; v < 2; v++) {
            int q = v == 0 ? signo : -signo;
            if (v == 1 && (mano(mc) != 0 || tipo == CRIATURAS)) {
                return null;
            }
            Escena e = armarDe(mc, tipo, h, dura, q);
            if (e != null) {
                if (tipo != CRIATURAS) {
                    e.signo = q;
                }
                return e;
            }
        }
        return null;
    }

    private static Escena armarDe(Minecraft mc, int tipo, Hoja h, double dura, int signo) {
        Vec3 mira = v(LetrasHud.fwd), cam = LetrasHud.cam;
        double yaw = yawVista(), alt = altVista(), hacia = yaw + signo * aUnLado(mc);
        boolean alAire = mc.level.canSeeSky(net.minecraft.core.BlockPos.containing(cam));
        double avance = Math.max(0, vel.dot(dir(yaw, 0))) * dura;
        return switch (tipo) {
            case CONTIGO, ANILLO -> nueva(tipo, 0);
            case CIELO -> alAire && alt > -22 ? nueva(CIELO, 0) : null;
            case CERRO -> alAire && alt > -26 && alt < 30 ? cerro(mc, h, cam, hacia, alt, avance) : null;
            case CRIATURAS -> criaturas(mc, h, cam, mira, avance);
            case CAMINO -> alt < 12 && alt > -40 ? camino(mc, h, hacia, avance) : null;
            case PARED -> pared(mc, h, cam, dir(hacia, Mth.clamp(alt + 5, -20, 40)), avance);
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

    private static double suelo(ClientLevel l, double x, double z) {
        return l.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
    }

    /** A lo lejos, de ese lado: caen sobre lo más alto que se vea (un cerro, unos árboles, el techo de una casa) o sobre el pasto. */
    private static Escena cerro(Minecraft mc, Hoja h, Vec3 cam, double yaw, double alt, double avance) {
        ClientLevel l = mc.level;
        double lejos = Math.min(66, vistaBloques(mc) * 0.62), mejor = -1e9, md = 0, my = 0, mg = 0;
        for (double d = 22 + avance; d <= lejos; d += 2) {
            for (int g = -6; g <= 6; g += 6) {
                Vec3 p = cam.add(dir(yaw + g, 0).scale(d));
                double s = suelo(l, p.x, p.z), a = Math.toDegrees(Math.atan2(s + d * 0.05 - cam.y, d));
                if (a < -12 || a > 26 || a - alt > 24 || a - alt < -14) {
                    continue;
                }
                double nota = a * 1.3 - Math.abs(d - avance - 34) * 0.12 - Math.abs(g) * 0.3;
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
        double ancho = renglones(h, 8.5, x, y), tam = md * Math.min(LETRA * 1.05, cabe(mc) / ancho);
        Escena e = nueva(CERRO, n);
        e.tam = tam;
        Vec3 frente = dir(yaw + mg, 0), r = lado(yaw + mg), c = cam.add(frente.scale(md));
        // el renglón de abajo se apoya en el terreno y el otro queda encima, a la misma distancia (así se leen parejos)
        double abajo = y[n - 1], piso = my;
        for (int j = 0; j < n; j++) {
            Vec3 p = c.add(r.scale(x[j] * tam));
            piso = Math.max(piso, Math.min(my + tam * 0.8, suelo(l, p.x, p.z)));
        }
        for (int j = 0; j < n; j++) {
            Vec3 p = c.add(r.scale(x[j] * tam));
            e.pos[j] = new Vec3(p.x, piso + tam * (0.5 + (y[j] - abajo) * 1.14), p.z);
            e.r[j] = r;
        }
        return e;
    }

    /** Arriba de las criaturas que se ven a lo lejos (no la que tienes justo enfrente), de izquierda a derecha, y se mueven con ellas. */
    private static Escena criaturas(Minecraft mc, Hoja h, Vec3 cam, Vec3 mira, double avance) {
        List<LivingEntity> l = new ArrayList<>();
        for (Entity q : mc.level.entitiesForRendering()) {
            if (q instanceof LivingEntity le && q != mc.player && le.isAlive() && !le.isInvisible() && !(q instanceof ArmorStand)) {
                Vec3 to = q.position().add(0, q.getBbHeight() * 0.8, 0).subtract(cam);
                double d = to.length();
                if (d > 8 + avance && d < 32 && to.dot(mira) / d < 0.988 && seVe(mc, cam.add(to), 0.22) && !tapa(mc, cam.add(to)) && mc.player.hasLineOfSight(le)) {
                    l.add(le);
                }
            }
        }
        int n = h.p.length;
        // las que estén más enfrente; una línea corta va entera sobre una sola (saltar de una a otra no se alcanzaba a leer)
        l.sort((a, b) -> Double.compare(b.position().subtract(cam).normalize().dot(mira), a.position().subtract(cam).normalize().dot(mira)));
        l = new ArrayList<>(l.subList(0, Math.min(n <= 5 ? 1 : 2, l.size())));
        if (l.isEmpty() || n > l.size() * 6) {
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
        e.tam = LETRA * 0.95 * lejos;
        e.signo = l.get(0).position().subtract(cam).dot(r) >= 0 ? 1 : -1;
        int m = l.size();
        if (!sobre(e, h, l, m) && m == 2) {
            // están muy juntas y se encimarían: toda la línea sobre la que esté más enfrente
            LivingEntity q = l.get(0).position().subtract(cam).normalize().dot(mira) >= l.get(1).position().subtract(cam).normalize().dot(mira) ? l.get(0) : l.get(1);
            sobre(e, h, List.of(q), 1);
        }
        return e;
    }

    /** Reparte las palabras sobre esas criaturas (de izquierda a derecha); dice si caben sin encimarse. */
    private static boolean sobre(Escena e, Hoja h, List<LivingEntity> l, int m) {
        int n = h.p.length, j = 0;
        double[] medio = new double[m];
        for (int i = 0; i < m; i++) {
            int hasta = Math.round((i + 1) * n / (float) m), por = hasta - j > 4 ? 3 : 2, filas = (hasta - j + por - 1) / por;
            for (int f = 0; f < filas; f++) {
                int a = j + f * por, b = Math.min(hasta, a + por);
                double w = -AIRE;
                for (int k = a; k < b; k++) {
                    w += h.p[k][5] + AIRE;
                }
                double x = -w / 2;
                medio[i] = Math.max(medio[i], w / 2 * e.tam);
                for (int k = a; k < b; k++) {
                    e.quien[k] = l.get(i);
                    e.dx[k] = (x + h.p[k][5] / 2) * e.tam;
                    e.dy[k] = (0.5 + (filas - 1 - f) * 1.2) * e.tam;
                    x += h.p[k][5] + AIRE;
                }
            }
            j = hasta;
        }
        return m < 2 || l.get(1).position().subtract(l.get(0).position()).dot(derecha()) > medio[0] + medio[1] + e.tam * 0.5;
    }

    /** Pintadas en el piso, más adelante y a un lado (estiradas, como las letras de una carretera, para que se lean de lejos). */
    private static Escena camino(Minecraft mc, Hoja h, double yaw, double avance) {
        int n = h.p.length;
        double[] x = new double[n], y = new double[n];
        // un poco adelante (si vas caminando, más): así la lees antes de pisarla
        double lejos = 9 + avance;
        if (lejos > 15) {
            return null;
        }
        double ancho = renglones(h, 8.5, x, y), tam = lejos * Math.min(LETRA * 1.15, cabe(mc) / ancho);
        Vec3 pie = mc.player.position(), ojo = mc.player.getEyePosition(), frente = dir(yawVista(), 0), r = lado(yawVista());
        // derechas hacia donde miro (no hacia el lado donde van): si no, se veían inclinadas
        Vec3 centro = pie.add(dir(yaw, 0).scale(lejos));
        Escena e = nueva(CAMINO, n);
        e.tam = tam;
        e.estira = Mth.clamp(LETRA * 0.8 * lejos * lejos / 1.62 / tam, 2, 5);
        e.u = frente;
        double abajo = y[n - 1];
        // si hay un animal ahí o en medio, mejor en otro lado
        double largo = (y[0] - abajo + 1) * tam * e.estira;
        Vec3 medio = centro.add(frente.scale(largo / 2)), va = medio.subtract(LetrasHud.cam).normalize();
        double cerca = medio.distanceTo(pie) + largo;
        if (!mc.level.getEntitiesOfClass(LivingEntity.class, mc.player.getBoundingBox().inflate(cerca), z -> z != mc.player && !z.isInvisible() && z.distanceTo(mc.player) < cerca
                && z.position().add(0, z.getBbHeight() / 2, 0).subtract(LetrasHud.cam).normalize().dot(va) > 0.93).isEmpty()) {
            return null;
        }
        for (int j = 0; j < n; j++) {
            double d = (y[j] - abajo) * tam * e.estira;
            Vec3 p = new Vec3(centro.x, ojo.y, centro.z).add(frente.scale(d)).add(r.scale(x[j] * tam));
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
    private static Escena pared(Minecraft mc, Hoja h, Vec3 cam, Vec3 mira, double avance) {
        BlockHitResult q = mc.level.clip(new ClipContext(cam, cam.add(mira.scale(34)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
        if (q.getType() != HitResult.Type.BLOCK || q.getDirection().getAxis() == Direction.Axis.Y) {
            return null;
        }
        Vec3 nor = new Vec3(q.getDirection().getStepX(), 0, q.getDirection().getStepZ());
        double d = q.getLocation().subtract(cam).dot(nor.scale(-1));
        if (d < 2.4 + avance) {
            return null;
        }
        int n = h.p.length;
        double[] x = new double[n], y = new double[n];
        double ancho = renglones(h, 8.5, x, y), tam = q.getLocation().distanceTo(cam) * Math.min(LETRA, cabe(mc) / ancho);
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
