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
 *   <li><b>contigo</b>: en un arco delante de donde estabas al empezar la línea;</li>
 *   <li><b>anillo</b>: una cinta que te rodea y va girando para dejar enfrente la palabra que se canta;</li>
 *   <li><b>cielo</b>: enormes, al fondo;</li>
 *   <li><b>criaturas</b>: arriba de los animales, monstruos y jugadores que tienes enfrente (y se mueven con ellos);</li>
 *   <li><b>cerro</b>: brotan de lo más alto que se vea a lo lejos (la punta de un cerro, la copa de un árbol, un techo);</li>
 *   <li><b>camino</b>: pintadas en el piso, un poco adelante;</li>
 *   <li><b>terreno</b>: según lo que haya: el suelo se agrieta y brotan, el tronco de un árbol se abre y salen de adentro, la piedra de una
 *       pared se rompe y quedan talladas, o salen de la lava y del agua escurriendo (ver {@link LetrasFx});</li>
 *   <li><b>pared</b>: pintadas en la pared que miras (casas y cuevas).</li>
 * </ul>
 * Toda la línea se ve desde el principio, apagada, y se va llenando de izquierda a derecha al ritmo de lo que se canta.
 * Son para jugar mientras suena la música, no para taparte la vista: van chicas ({@link #LETRA}), a un lado (el centro de la pantalla
 * queda libre, ver {@link #aUnLado}) y lejos, puestas sobre los árboles, los cerros y las casas de enfrente siempre que se pueda.
 * Cada línea se queda quieta donde salió: si caminas o volteas, se queda atrás (solo las de las criaturas se mueven, con ellas). Donde no
 * hay dónde ponerlas (volando, en el mar) quedan flotando en el aire, también quietas. Solo si se apaga «Letras por todo el mundo» van en
 * un arco que te acompaña. A las mías no las tapa nada del mundo (árboles, animales, nubes). Las de los
 * demás (y las mías vistas desde fuera) van en una corona detrás de quien canta. La marca invisible de {@link Haz} las dibuja.
 */
final class LetrasMundo {
    private LetrasMundo() {
    }

    static final int CONTIGO = 0, CIELO = 1, CRIATURAS = 2, CERRO = 3, CAMINO = 4, PARED = 5, CORONA = 6, ANILLO = 7, TERRENO = 8;
    /** De qué está hecho el lugar donde sale una línea ({@link Escena#estilo}). */
    static final int NADA = 0, SUELO = 1, LAVA = 2, AGUA = 3, TALLADA = 4, PINTADA = 5, MADERA = 6;
    /** Para la prueba: el estilo de la última línea en el terreno. */
    static int ultimoEstilo;
    /** Para la prueba: siempre este lugar (-1 = el que toque). */
    static int forzar = -1;
    /** Para los videos: qué tan a un lado salen (1 = lo normal, 0 = justo enfrente). */
    static double juntas = 1;
    /** Para la prueba: en qué lugar salió la última línea. */
    static int ultimo = -1;
    /** Para la prueba: cuántas líneas tuvieron que volar hacia mí, y si la palabra que se canta quedó dentro de la pantalla. */
    static int cuadros, fuera;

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
        /** Neón: el resplandor de cada palabra y su puro relleno, sin orilla (igual que {@link #p}). */
        float[][] luz, relleno;
        float alto, altoLuz;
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
        LetrasFx.olvidar();
        andar = null;
        HOJAS.clear();
        ESCENAS.clear();
        SUAVE.clear();
        estiloAntes = -1;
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
        // debajo, para el neón: el relleno sin orilla (en el mismo acomodo) y el resplandor (con más aire alrededor)
        int fila = cy + alto, aire = 46, altoLuz = (int) Math.ceil(sube + baja) + aire * 2, lx = 0, ly = fila * 2;
        int[] gx = new int[n], gy = new int[n], gw = new int[n];
        for (int i = 0; i < n && !pastilla; i++) {
            gw[i] = (int) Math.ceil(t[i].getAdvance()) + aire * 2;
            if (lx > 0 && lx + gw[i] > 1024) {
                lx = 0;
                ly += altoLuz;
            }
            gx[i] = lx;
            gy[i] = ly;
            lx += gw[i] + 2;
            ancho = Math.max(ancho, lx);
        }
        int total = pastilla ? fila : ly + altoLuz;
        BufferedImage bi = new BufferedImage(ancho, total, BufferedImage.TYPE_INT_ARGB);
        Graphics2D d = bi.createGraphics();
        d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        d.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        float[][] p = new float[n][], luz = new float[n][], relleno = new float[n][];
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
            if (!pastilla) {
                float cf = fila / (float) total;
                relleno[i] = p[i].clone();
                relleno[i][1] += cf;
                relleno[i][3] += cf;
                d.fill(AffineTransform.getTranslateInstance(0, fila).createTransformedShape(s));
                Shape g = t[i].getOutline(AffineTransform.getTranslateInstance(gx[i] + aire, gy[i] + aire + sube));
                for (int k = 10; k >= 1; k--) {                // muchas pasadas muy tenues: se juntan en un resplandor parejo
                    d.setColor(new java.awt.Color(255, 255, 255, k == 10 ? 27 : 24 + (10 - k) * 3));
                    d.setStroke(new BasicStroke(k * 8.4F, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    d.draw(g);
                }
                luz[i] = new float[]{gx[i] / (float) ancho, gy[i] / (float) total, (gx[i] + gw[i]) / (float) ancho, (gy[i] + altoLuz) / (float) total, gw[i] / PX,
                        t[i].getAdvance() / PX};
            }
        }
        d.dispose();
        h.luz = pastilla ? null : luz;
        h.relleno = relleno;
        h.altoLuz = altoLuz / PX;
        // lo transparente también lleva color (si no, al achicar la textura salen puntitos negros)
        h.p = p;
        h.alto = alto / PX;
        return bi;
    }

    // ================================================================== lo que se dibuja en este cuadro

    /** Cuadritos con la misma textura: x, y, z, u, v y color ARGB por esquina. */
    static final class Lote {
        ResourceLocation tex;
        double lejos;
        /** Nada del mundo la tapa. */
        boolean encima;
        float[] v = new float[20 * 36];
        /** Un color por esquina (abajo izquierda, abajo derecha, arriba derecha, arriba izquierda). */
        int[] c = new int[4 * 36];
        /** Hacia dónde mira cada cuadrito (solo importa en los pedazos, que llevan la luz del mundo). */
        float[] nor = new float[3 * 36];
        /** 0 = letras, 1 = pedazos sólidos con la luz del mundo ({@link #luz}), 2 = con luz propia (lava, agua, grietas), 3 = luz que se suma (aros), 4 = neón. */
        int tipo, luz;
        int n;

        /** Que quepa uno más. */
        void crece() {
            if (n * 4 == c.length) {
                c = java.util.Arrays.copyOf(c, c.length * 2);
                v = java.util.Arrays.copyOf(v, v.length * 2);
                nor = java.util.Arrays.copyOf(nor, nor.length * 2);
            }
        }
    }

    /** Los colores de una palabra: apagada (sin cantar) y cantada, abajo y arriba. */
    private static final class Tinta {
        int offAbajo, offArriba, abajo, arriba;
        float alfaOff = 0.5F;
        /** El color del tubo, si las letras son de neón. */
        int neon;
    }

    private static void poner(Lote l, Hoja h, int i, Vec3 base, Vec3 p, Vec3 r, Vec3 u, double tam, double estira, int color, float alfa) {
        Tinta t = new Tinta();
        t.abajo = t.arriba = color;
        poner(l, h, i, base, p, r, u, tam, estira, t, alfa, 1, -1e9);
    }

    /**
     * Pone una palabra: centro, hacia dónde es su derecha y su arriba, y su tamaño (altura de letra en bloques). {@code va}: qué parte ya
     * se cantó (0..1): de ahí a la izquierda va encendida y a la derecha apagada, con una orilla suave. {@code piso}: a qué altura se corta
     * por abajo (lo que todavía no sale de la tierra o de la lava).
     */
    private static void poner(Lote l, Hoja h, int i, Vec3 base, Vec3 p, Vec3 r, Vec3 u, double tam, double estira, Tinta t, float alfa, double va, double piso) {
        pon(l, h.p[i], h.alto, base, p, r, u, tam, estira, t, alfa, va, piso);
    }

    /**
     * El neón de lo que ya se cantó, encima de la palabra: su resplandor y el tubo casi blanco. Al prenderse parpadea tantito y luego late
     * despacio. {@code hace}: segundos desde que empezó a cantarse.
     */
    private static void neon(Lote l, Hoja h, int i, Vec3 base, Sitio q, Tinta t, float alfa, double va, double piso, double hace) {
        if (h.luz == null || va <= 0) {
            return;
        }
        float k = hace < 0.22 ? (int) (hace * 28) % 2 == 0 ? 1F : 0.45F : 0.9F + 0.1F * (float) Math.sin(hace * 4.2 + i);
        // un pelito hacia la cámara, para que no se empalme con la palabra de atrás
        Vec3 cerca = LetrasHud.cam.subtract(q.p).normalize().scale(0.006 + 0.01 * q.s);
        Tinta g = new Tinta(), c = new Tinta();
        // con shaders el resplandor ya brilla solo: más oscuro, para que la letra se lea adentro
        g.abajo = g.arriba = g.offAbajo = g.offArriba = com.celular.plat.client.Shaders.enUso() ? D.mix(t.neon, 0xFF000000, 0.45F) : t.neon;
        c.abajo = c.offAbajo = D.mix(t.neon, 0xFFFFFFFF, 0.55F);
        c.arriba = c.offArriba = D.mix(t.neon, 0xFFFFFFFF, 0.9F);
        g.alfaOff = c.alfaOff = 0;
        pon(l, h.luz[i], h.altoLuz, base, q.p.add(cerca), q.r, q.u, q.s, q.estira, g, alfa * k, va, piso);
        pon(l, h.relleno[i], h.alto, base, q.p.add(cerca.scale(2)), q.r, q.u, q.s, q.estira, c, alfa * (0.6F + 0.4F * k), va, piso);
    }

    private static void pon(Lote l, float[] q, double alto, Vec3 base, Vec3 p, Vec3 r, Vec3 u, double tam, double estira, Tinta t, float alfa, double va, double piso) {
        if (alfa < 0.02F || tam <= 0.001) {
            return;
        }
        double a = q[4] * tam / 2, b = alto * tam * estira / 2, corte = 0;
        if (piso > -1e8 && u.y > 0.3) {
            corte = Mth.clamp((piso - (p.y - u.y * b)) / (2 * b * u.y), 0, 1);
            if (corte >= 1) {
                return;
            }
        }
        // la orilla transparente de la imagen no cuenta para el relleno
        double orilla = (q[4] - q[5]) / 2 / q[4], x = va <= 0 ? 0 : va >= 1 ? 1 : orilla + va * (1 - 2 * orilla), suave = va <= 0 || va >= 1 ? 0 : Math.min(0.12, 0.22 / q[4]);
        double x0 = Math.max(0, x - suave), x1 = Math.min(1, x + suave);
        if (x0 > 0) {
            trozo(l, q, base, p, r, u, a, b, 0, x0, corte, t.abajo, t.arriba, t.abajo, t.arriba, alfa, alfa);
        }
        if (x1 > x0) {
            trozo(l, q, base, p, r, u, a, b, x0, x1, corte, t.abajo, t.arriba, t.offAbajo, t.offArriba, alfa, alfa * t.alfaOff);
        }
        if (x1 < 1 && t.alfaOff > 0) {
            trozo(l, q, base, p, r, u, a, b, x1, 1, corte, t.offAbajo, t.offArriba, t.offAbajo, t.offArriba, alfa * t.alfaOff, alfa * t.alfaOff);
        }
        l.lejos = Math.max(l.lejos, p.distanceToSqr(LetrasHud.cam));
    }

    /** Un pedazo de la palabra, de {@code x0} a {@code x1} (0..1 de su ancho) y de {@code corte} para arriba. */
    private static void trozo(Lote l, float[] q, Vec3 base, Vec3 p, Vec3 r, Vec3 u, double a, double b, double x0, double x1, double corte, int izqAbajo, int izqArriba,
                              int derAbajo, int derArriba, float alfaIzq, float alfaDer) {
        l.crece();
        l.nor[l.n * 3 + 1] = 1;
        int o = l.n * 20;
        for (int k = 0; k < 4; k++) {
            boolean izq = k == 0 || k == 3, abajo = k < 2;
            double fx = izq ? x0 : x1, fy = abajo ? corte : 1, sx = (fx * 2 - 1) * a, sy = (fy * 2 - 1) * b;
            l.v[o++] = (float) (p.x - base.x + r.x * sx + u.x * sy);
            l.v[o++] = (float) (p.y - base.y + r.y * sx + u.y * sy);
            l.v[o++] = (float) (p.z - base.z + r.z * sx + u.z * sy);
            l.v[o++] = (float) Mth.lerp(fx, q[0], q[2]);
            l.v[o++] = (float) Mth.lerp(fy, q[3], q[1]);
            int c = izq ? abajo ? izqAbajo : izqArriba : abajo ? derAbajo : derArriba;
            l.c[l.n * 4 + k] = Math.round(Mth.clamp(izq ? alfaIzq : alfaDer, 0F, 1F) * 255) << 24 | c & 0xFFFFFF;
        }
        l.n++;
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
        LetrasFx.ultimos = 0;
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
        out.sort((a, b) -> a.encima != b.encima ? Boolean.compare(a.encima, b.encima) : (a.tipo == 1) != (b.tipo == 1) ? a.tipo == 1 ? -1 : 1 : Double.compare(b.lejos, a.lejos));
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

    static Vec3 derecha() {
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
    static final class Escena {
        int tipo;
        Vec3[] pos;
        Vec3[] r;
        Vec3 u;
        double tam, estira = 1;
        /** Criaturas: arriba de quién va cada palabra y cuánto se corre a un lado y hacia arriba. */
        LivingEntity[] quien;
        double[] dx, dy;
        /** Las que flotan en el aire: su curva, que se queda donde salió. */
        Arco quieta;
        /** De qué lado de la pantalla va: 1 = derecha, -1 = izquierda. */
        int signo = -1;
        /** Terreno: de qué es, el color del bloque, el bloque (para lo que salta al brotar), la altura del suelo y hacia afuera de la pared. */
        int estilo, tinte = 0x8A8A8A;
        net.minecraft.world.level.block.state.BlockState bloque;
        double piso = -1e9, alto;
        Vec3 nor;
        /** Madera: el centro de la puerta del tronco. {@code plano}: el suelo está parejo (cabe la grieta). */
        Vec3 hueco;
        boolean plano;
        int luz, semilla;
        /** Para que el vaivén en la lava y el agua no empiece siempre igual. */
        double fase, nace;
        long chispa;
        /** Hasta qué palabra ya soltó su puñito de tierra, piedra o chispas. */
        int soltadas = -1;
        long uso;

        boolean fija() {
            return tipo == CRIATURAS || tipo == CERRO || tipo == CAMINO || tipo == PARED || tipo == TERRENO;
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
    private static final double SALE = 0.34;

    private static void lineas(Minecraft mc, LetrasHud.Fuente f, Vec3 ancla, double dist, Vec3 base, float pt, List<Lote> out) {
        Letra l = f.letra;
        double t = reloj(f.clave, f.seg);
        int i = l.linea(t);
        if (i + 1 < l.lineas.size() && l.lineas.get(i + 1).t - t < 3) {
            preparar(f, i + 1);                               // la que sigue se va haciendo desde antes
        }
        float lejos = f.mia ? 1F : (float) Mth.clamp((f.oir - dist) / 6.0, 0.0, 1.0);
        boolean yo = f.mia && f.fijo == null && f.entity == mc.player;
        for (int k = Math.max(0, i - 1); k <= Math.min(l.lineas.size() - 1, i + 1); k++) {
            // la que sigue: un poquito antes de que empiece, el lugar de donde va a salir ya se está abriendo
            if (k > i && (!yo || l.lineas.get(k).t - t > LetrasFx.ANTES)) {
                break;
            }
            double fin = l.fin(k, MAX_LINEA);
            if (k + 1 < l.lineas.size() && l.lineas.get(k + 1).t - fin < 0.2) {
                // la que sigue entra enseguida: esta se despide un poquito antes, para que no se encimen
                fin = Math.max(l.lineas.get(k).t + 0.3, fin - 0.24);
            }
            float salida = (float) Mth.clamp(1.0 - (t - fin) / SALE, 0.0, 1.0);
            Letra.Linea ln = l.lineas.get(k);
            String clave = f.clave + ":" + k + ":" + ln.texto.hashCode();
            Escena e = ESCENAS.get(clave);
            if (ln.palabras.length == 0 || salida <= 0F && (e == null || !yo || t - fin > LetrasFx.DESPUES)) {
                continue;
            }
            Hoja h = preparar(f, k);
            if (h == null) {
                continue;
            }
            if (e == null) {
                e = elegir(mc, f, k, h, yo, Math.max(0.5, fin - t));
                e.semilla = clave.hashCode();
                e.nace = ln.t;
                e.fase = azar(k, 5) * 6;
                ESCENAS.put(clave, e);
                if (f.mia) {
                    ultimo = e.tipo;
                    ultimoEstilo = e.estilo;
                }
            }
            e.uso = System.currentTimeMillis();
            Lote lote = new Lote();
            lote.tex = h.rl;
            lote.encima = yo && e.tipo != CORONA;
            Lote tubo = new Lote();
            tubo.tex = h.rl;
            tubo.encima = lote.encima;
            tubo.tipo = 4;
            double[] ts = l.tiempos(k, MAX_LINEA);
            int n = ln.palabras.length, canta = 0;
            while (canta + 1 < n && t >= ts[canta + 1]) {
                canta++;
            }
            if (yo && (e.tipo == TERRENO || e.tipo == CERRO)) {
                double[] an = new double[n];
                for (int j = 0; j < n; j++) {
                    an[j] = h.p[j][5];
                }
                LetrasFx.dibujar(e, an, t - ln.t, t - fin, f.hue + k * 40, base, out);
            }
            if (salida <= 0F || t < ln.t) {
                continue;
            }
            Arco arco = e.quieta;
            if (arco == null) {
                arco = e.tipo == CONTIGO || e.tipo == CORONA || e.tipo == CIELO ? arco(mc, f, e.tipo, ancla, h, e.signo) : e.tipo == ANILLO ? anillo(mc, h, ts, t, clave, e.signo) : null;
                if (yo && Prefs.lyricsWorld && (e.tipo == CONTIGO || e.tipo == CIELO)) {
                    if (e.tipo == CONTIGO) {
                        arco.yaw = yawVista() + e.signo * aUnLado(mc);        // justo hacia donde miro ahora
                    }
                    e.quieta = arco;
                }
            }
            if (yo && t < fin) {
                salpicar(mc, e, h, canta, t - ln.t, t);
            }
            for (int j = 0; j < n; j++) {
                // la línea entera aparece de una vez (apagada, de izquierda a derecha en un momentito) y se va llenando con lo que se canta
                double edad = t - ln.t - Math.min(0.05, 0.35 / n) * j - LetrasFx.tarda(e);
                if (edad < 0) {
                    continue;
                }
                double acaba = j + 1 < n ? Math.min(ts[j + 1], ts[j] + 1.6) : Math.min(fin - 0.05, ts[j] + 0.25 + 0.07 * ln.palabras[j].length());
                double va = Mth.clamp((t - ts[j]) / Math.max(0.08, acaba - ts[j]), 0, 1);
                boolean cantando = j == canta && t < fin;
                float pop = (float) Mth.clamp(edad / 0.22, 0, 1);
                float alfa = Mth.clamp(pop * 1.7F, 0F, 1F) * salida * lejos * (yo ? 0.95F : 1F);
                double brinca = 1 + 0.05 * campana((t - ts[j]) / 0.35), sale = Math.max(0, t - fin);
                Tinta tinta = tinta(e, f.hue + j * 13 + k * 40, t, j);
                Sitio q = arco != null ? enArco(arco, j, k, edad, sale, pop, brinca) : enElMundo(e, j, k, t, edad, sale, pop, brinca, pt);
                if (q == null) {
                    continue;
                }
                if (cantando && yo && e.tipo != CORONA && t - ln.t < 0.9) {
                    cuadros++;                                 // al empezar la línea se tiene que ver; después se puede quedar atrás
                    fuera += seVe(mc, q.p, 0) && !tapa(mc, q.p) ? 0 : 1;
                }
                double piso = e.tipo == TERRENO || e.tipo == CERRO ? e.piso : -1e9;
                if (e.estilo == TALLADA) {
                    // el hueco de la piedra: sombra por arriba y luz por abajo
                    float ak = alfa;
                    Tinta sombra = new Tinta(), luz = new Tinta();
                    sombra.abajo = sombra.arriba = 0x0A0808;
                    luz.abajo = luz.arriba = D.mix(0xFF000000 | e.tinte, 0xFFFFFFFF, 0.55F);
                    poner(lote, h, j, base, q.p.add(q.u.scale(-q.s * 0.045)).add(q.r.scale(q.s * 0.03)), q.r, q.u, q.s, 1, luz, ak * 0.5F, 1, piso);
                    poner(lote, h, j, base, q.p.add(q.u.scale(q.s * 0.05)).add(q.r.scale(-q.s * 0.03)), q.r, q.u, q.s, 1, sombra, ak * 0.8F, 1, piso);
                }
                poner(lote, h, j, base, q.p, q.r, q.u, q.s, q.estira, tinta, alfa * q.alfa, va, piso);
                if (Prefs.lyricsNeon) {
                    neon(tubo, h, j, base, q, tinta, alfa * q.alfa, va, piso, t - ts[j]);
                }
            }
            if (lote.n > 0) {
                LetrasHud.palabras += lote.n;
                out.add(lote);
                if (tubo.n > 0) {
                    tubo.lejos = lote.lejos;                   // siempre justo después de su línea
                    out.add(tubo);
                }
            }
        }
    }

    /** De qué color va cada palabra según de qué está hecho el lugar. */
    private static Tinta tinta(Escena e, int hue, double t, int j) {
        Tinta q = new Tinta();
        int tono = D.hsv(hue, 0.34F, 1F), piedra = 0xFF000000 | e.tinte;
        q.offAbajo = q.offArriba = 0xFFD9D4E2;
        q.alfaOff = 0.5F;
        q.abajo = tono;
        q.arriba = D.mix(tono, 0xFFFFFFFF, 0.75F);
        q.neon = D.hsv(hue, 0.82F, 1F);
        switch (e.estilo) {
            case SUELO -> {
                q.offAbajo = D.mix(piedra, 0xFF000000, 0.35F);
                q.offArriba = D.mix(piedra, 0xFFFFFFFF, 0.25F);
                q.alfaOff = 0.92F;
                q.abajo = D.mix(D.mix(piedra, 0xFFFFFFFF, 0.45F), tono, 0.35F);
                q.arriba = 0xFFFFFFFF;
            }
            case LAVA -> {
                // costra oscura que se pone al rojo vivo, con el brillo latiendo como la lava
                float late = (float) (0.5 + 0.5 * Math.sin(t * 5 + j * 1.3));
                q.offAbajo = D.mix(0xFF7A2A10, 0xFFB8400F, late * 0.5F);
                q.offArriba = 0xFF3A221C;
                q.neon = D.mix(0xFFFF3C00, 0xFFFF7A10, late);
                q.alfaOff = 0.95F;
                q.abajo = D.mix(0xFFFF4A0A, 0xFFFF7A14, late);
                q.arriba = D.mix(0xFFFFD648, 0xFFFFF3A8, late);
            }
            case MADERA -> {
                // madera oscura que se enciende como la luz de adentro del tronco
                q.offAbajo = 0xFF6E4526;
                q.offArriba = 0xFFA9763F;
                q.neon = 0xFFFF9A1E;
                q.alfaOff = 0.92F;
                q.abajo = D.mix(0xFFFFB347, tono, 0.3F);
                q.arriba = 0xFFFFF4D6;
            }
            case AGUA -> {
                q.offAbajo = 0xFF1F4F86;
                q.offArriba = 0xFF5C93C4;
                q.neon = 0xFF17A8FF;
                q.alfaOff = 0.8F;
                q.abajo = 0xFF4FC8FF;
                q.arriba = 0xFFFFFFFF;
            }
            case TALLADA -> {
                q.offAbajo = D.mix(piedra, 0xFF000000, 0.5F);
                q.offArriba = D.mix(piedra, 0xFF000000, 0.66F);
                q.alfaOff = 1F;
                q.abajo = D.hsv(hue, 0.55F, 1F);
                q.arriba = D.mix(q.abajo, 0xFFFFFFFF, 0.65F);
            }
            default -> {
            }
        }
        return q;
    }

    /** Lo que salta del terreno: tierra o piedra al brotar y en cada palabra, chispas en la lava, gotas en el agua, polvo donde caen. */
    private static void salpicar(Minecraft mc, Escena e, Hoja h, int canta, double edad, double t) {
        if (e.tipo != TERRENO && e.tipo != CERRO || mc.isPaused()) {
            return;
        }
        ClientLevel l = mc.level;
        java.util.concurrent.ThreadLocalRandom z = java.util.concurrent.ThreadLocalRandom.current();
        int n = e.pos.length;
        long now = System.currentTimeMillis();
        // al salir, a lo largo de toda la línea
        if (now - e.chispa > 60 && edad > -0.1 && edad < 0.5 && (e.tipo == CERRO || e.estilo != MADERA)) {
            e.chispa = now;
            for (int j = 0; j < n; j++) {
                salta(l, e, e.pos[j].add(e.r[j].scale(z.nextDouble(-0.5, 0.5) * h.p[j][5] * e.tam)), e.piso > -1e8 ? e.piso : e.pos[j].y - e.tam * 0.4, 1, z);
            }
        }
        // cada palabra, cuando le toca
        if (canta > e.soltadas && t > 0) {
            e.soltadas = canta;
            Vec3 p = e.pos[canta];
            for (int k = 0; k < 5; k++) {
                salta(l, e, p.add(e.r[canta].scale(z.nextDouble(-0.5, 0.5) * h.p[canta][5] * e.tam)).add(e.nor == null ? Vec3.ZERO : e.nor.scale(0.1)),
                        e.piso > -1e8 ? e.piso : p.y - e.tam * 0.4, 1, z);
            }
        }
        // la lava nunca se está quieta
        if (e.estilo == LAVA && now - e.chispa > 160) {
            e.chispa = now;
            int j = z.nextInt(n);
            salta(l, e, e.pos[j].add(e.r[j].scale(z.nextDouble(-0.5, 0.5) * h.p[j][5] * e.tam)), e.piso, 1, z);
        }
    }

    private static void salta(ClientLevel l, Escena e, Vec3 p, double y, int cuantas, java.util.concurrent.ThreadLocalRandom z) {
        for (int i = 0; i < cuantas; i++) {
            double vx = z.nextDouble(-0.08, 0.08), vz = z.nextDouble(-0.08, 0.08);
            if (e.estilo == LAVA) {
                l.addParticle(z.nextInt(3) == 0 ? net.minecraft.core.particles.ParticleTypes.LAVA : net.minecraft.core.particles.ParticleTypes.FLAME, p.x, y + 0.1, p.z, vx * 0.5,
                        z.nextDouble(0.03, 0.12), vz * 0.5);
            } else if (e.estilo == AGUA) {
                l.addParticle(z.nextInt(3) == 0 ? net.minecraft.core.particles.ParticleTypes.BUBBLE_POP : net.minecraft.core.particles.ParticleTypes.SPLASH, p.x, y + 0.1, p.z, vx,
                        z.nextDouble(0.05, 0.2), vz);
            } else if (e.bloque != null && !e.bloque.isAir()) {
                l.addParticle(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, e.bloque), p.x, y + 0.1, p.z, vx * 2,
                        z.nextDouble(0.1, 0.3), vz * 2);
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
                // brota de la punta (cortada al ras mientras sale) y se queda un poquito chueca
                double sube = backOut((float) Mth.clamp(edad / 0.5, 0, 1)) - suave(sale / SALE), chueca = (azar(k, j) - 0.5) * 0.14 * suave(edad * 2);
                q.r = e.r[j].scale(Math.cos(chueca)).add(0, Math.sin(chueca), 0);
                q.u = new Vec3(0, Math.cos(chueca), 0).add(e.r[j].scale(-Math.sin(chueca)));
                q.p = e.pos[j].add(0, (sube - 1) * e.alto, 0);
            }
            case CRIATURAS -> {
                LivingEntity c = e.quien[j];
                if (c.isRemoved()) {
                    return null;
                }
                q.r = derecha().multiply(1, 0, 1).normalize();
                q.u = arriba();
                double salto = edad < 0.3 ? Math.sin(edad / 0.3 * Math.PI) * 0.25 : 0;
                q.p = c.getPosition(pt).add(0, c.getBbHeight() + 0.3 + e.dy[j] + salto + sale * 0.8 + 0.04 * Math.sin(t * 2.2 + j), 0).add(q.r.scale(e.dx[j]));
                q.s = e.tam * (0.4 + 0.6 * backOut(pop)) * brinca;
            }
            case TERRENO -> {
                q.p = e.pos[j];
                if (e.estilo == TALLADA || e.estilo == PINTADA) {
                    q.s = e.tam * (1.12 - 0.12 * suave(edad / 0.2)) * (0.5 + brinca * 0.5);
                } else if (e.estilo == MADERA) {
                    // sale de adentro del tronco, chiquita, y vuela en curva a su lugar; al final se vuelve a meter
                    double va = Mth.clamp(edad / 0.62, 0, 1), k1 = (1 - Math.pow(1 - va, 3)) * (1 - suave(sale / SALE));
                    Vec3 de = e.hueco.add(e.nor.scale(0.1)), a = e.pos[j];
                    q.p = de.lerp(a, k1).add(e.nor.scale(1.1 * Math.sin(k1 * Math.PI))).add(0, 0.05 * e.tam * Math.sin(t * 2 + j), 0);
                    q.s = e.tam * (0.12 + 0.88 * k1) * (0.5 + brinca * 0.5);
                    double la = (1 - k1) * (j % 2 == 0 ? 0.9 : -0.9);
                    q.r = e.r[j].scale(Math.cos(la)).add(0, Math.sin(la), 0);
                    q.u = new Vec3(0, Math.cos(la), 0).add(e.r[j].scale(-Math.sin(la)));
                } else if (e.estilo == SUELO) {
                    // brota (sale completa desde abajo; lo que falta queda cortado al ras del suelo) y al irse se vuelve a hundir
                    q.p = e.pos[j].add(0, (backOut((float) Mth.clamp(edad / 0.5, 0, 1)) - suave(sale / SALE) - 1) * e.alto, 0);
                    q.s = e.tam * (0.5 + brinca * 0.5);
                } else {
                    q.p = flota(e, j, t0(e, t), edad, sale);
                    double la = (e.estilo == LAVA ? 0.02 : 0.05) * Math.sin(t0(e, t) * 1.9 + j * 1.4);
                    q.r = e.r[j].scale(Math.cos(la)).add(0, Math.sin(la), 0);
                    q.u = new Vec3(0, Math.cos(la), 0).add(e.r[j].scale(-Math.sin(la)));
                    q.s = e.tam * (0.5 + brinca * 0.5);
                }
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

    /** El vaivén de la lava y el agua va con la línea (así las letras y lo que escurre de ellas se mueven juntos). */
    private static double t0(Escena e, double t) {
        return t - e.nace + e.fase;
    }

    /** Dónde va esta palabra mientras sale de la lava o del agua, flota un poco arriba y al final se vuelve a hundir. */
    static Vec3 flota(Escena e, int j, double t, double edad, double sale) {
        double sube = backOut((float) Mth.clamp(edad / (e.estilo == LAVA ? 0.75 : 0.55), 0, 1)) - suave(Math.max(0, sale) / SALE);
        return e.pos[j].add(0, (sube - 1) * e.alto + (e.estilo == LAVA ? 0.05 : 0.09) * e.tam * Math.sin(t * 2.4 + j * 0.9), 0);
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

    // CAMINO y PARED no se escogen solos: TERRENO hace lo mismo según lo que haya enfrente
    private static final int[][] QUIETO = {{TERRENO, CERRO}, {CERRO, TERRENO}, {TERRENO, CRIATURAS, CERRO}, {TERRENO, CERRO, CIELO}, {TERRENO, CERRO}, {CRIATURAS, TERRENO, CERRO},
            {TERRENO, CERRO}};
    /** Caminando o corriendo: en el paisaje, un poco adelante, para pasarlas a un lado y dejarlas atrás. */
    private static final int[][] ANDANDO = {{TERRENO, CERRO}, {CERRO, TERRENO}, {TERRENO, CERRO}, {CRIATURAS, TERRENO, CERRO}, {TERRENO, CERRO, CIELO}};

    private static Escena elegir(Minecraft mc, LetrasHud.Fuente f, int k, Hoja h, boolean yo, double dura) {
        boolean primera = mc.options.getCameraType().isFirstPerson();
        // de qué lado: el contrario al celular que llevas en la mano; si no, cambia cada tres líneas (no en cada una: cansa la vista)
        int signo = mano(mc) != 0 ? -mano(mc) : Math.floorMod(k / 3 + f.hue, 2) == 0 ? -1 : 1;
        if (yo && (Prefs.lyricsWorld || forzar >= 0)) {
            int[][] tabla = rapidez > 1.2 ? ANDANDO : QUIETO;
            int[] orden = forzar >= 0 ? new int[]{forzar} : tabla[Math.floorMod(k * 2 + f.clave.hashCode() + f.hue, tabla.length)];
            for (int vuelta = 0; vuelta < 2; vuelta++) {
                for (int tipo : orden) {
                    if (vuelta == 0 && tipo == tipoAntes && tipo != CERRO && tipo != TERRENO && forzar < 0 || !primera && (tipo == CONTIGO || tipo == ANILLO) && forzar < 0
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
        e.tipo = yo && (primera || Prefs.lyricsWorld) ? CONTIGO : CORONA;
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
        // caminando salen más al frente: conforme avanzas se van abriendo hacia ese lado y alcanzas a leerlas completas
        double yaw = yawVista(), alt = altVista(), hacia = yaw + signo * aUnLado(mc) * juntas * Mth.clampedLerp(1, 0.45, (rapidez - 1.2) / 2);
        boolean alAire = mc.level.canSeeSky(net.minecraft.core.BlockPos.containing(cam));
        double avance = Math.max(0, vel.dot(dir(yaw, 0))) * Math.min(dura, 3.4);        // que me alcance para leerla antes de pasarla
        return switch (tipo) {
            case CONTIGO, ANILLO -> nueva(tipo, 0);
            case CIELO -> alAire && alt > -22 ? nueva(CIELO, 0) : null;
            case CERRO -> alAire && alt > -26 && alt < 30 ? cerro(mc, h, cam, hacia, alt, avance) : null;
            case CRIATURAS -> criaturas(mc, h, cam, mira, avance);
            case TERRENO -> terreno(mc, h, cam, yaw, hacia, alt, avance);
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
        // de qué es el suelo donde caen (levantan polvo de ese bloque)
        net.minecraft.core.BlockPos bp = net.minecraft.core.BlockPos.containing(c.x, my - 0.5, c.z);
        e.bloque = l.getBlockState(bp);
        e.tinte = tinte(l, bp);
        e.luz = LetrasFx.luz(new Vec3(c.x, piso + 0.5, c.z));
        e.piso = piso;
        e.alto = (y[0] - abajo + 1.15) * 1.14 * tam;
        return e;
    }

    // ------------------------------------------------------------------ terreno: según de qué esté hecho lo que hay enfrente

    private static int estiloAntes = -1;

    private static boolean es(ClientLevel l, net.minecraft.core.BlockPos p, boolean lava) {
        return l.getFluidState(p).is(lava ? net.minecraft.tags.FluidTags.LAVA : net.minecraft.tags.FluidTags.WATER);
    }

    /** Mira hacia ese lado (varios rayos, más arriba y más abajo) y usa lo más interesante que encuentre: lava, agua, una pared o el suelo. */
    private static Escena terreno(Minecraft mc, Hoja h, Vec3 cam, double yaw, double hacia, double alt, double avance) {
        ClientLevel l = mc.level;
        Escena mejor = null;
        double nota = -1e9;
        for (int g = -8; g <= 8; g += 8) {
            for (double a : new double[]{12, 6, 1, -3, -6, -10, -15, -21}) {
                double aa = Mth.clamp(alt * 0.7, -25, 25) + a;
                if (Math.abs(aa - alt) > 25) {
                    continue;
                }
                Vec3 hasta = cam.add(dir(hacia + g, aa).scale(32));
                BlockHitResult q = l.clip(new ClipContext(cam, hasta, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, mc.player));
                if (q.getType() != HitResult.Type.BLOCK || q.getDirection() == Direction.DOWN) {
                    continue;
                }
                double d = q.getLocation().distanceTo(cam);
                boolean arriba = q.getDirection() == Direction.UP, lava = es(l, q.getBlockPos(), true), agua = es(l, q.getBlockPos(), false);
                if (!arriba && (lava || agua) || d < (arriba ? 7 : 3) + avance) {
                    continue;
                }
                int estilo = lava ? LAVA : agua ? AGUA : arriba ? SUELO : TALLADA;
                double v = (lava ? 9 : agua ? 5 : arriba ? 3 : 5.5) - Math.abs(d - avance - (arriba ? 13 : 10)) * 0.09 - Math.abs(g) * 0.05 - (estilo == estiloAntes ? 2.5 : 0);
                if (v <= nota) {
                    continue;
                }
                Escena e = arriba ? brotan(mc, h, cam, yaw, q, d, estilo) : enPared(mc, h, cam, q, d);
                if (e != null) {
                    nota = v;
                    mejor = e;
                }
            }
        }
        Escena arbol = madera(mc, h, cam, hacia, alt, avance);
        if (arbol != null && 7.5 - (estiloAntes == MADERA ? 2.5 : 0) > nota) {
            mejor = arbol;
        }
        if (mejor != null) {
            estiloAntes = mejor.estilo == PINTADA ? TALLADA : mejor.estilo;
        }
        return mejor;
    }

    private static boolean tronco(ClientLevel l, net.minecraft.core.BlockPos p) {
        return l.getBlockState(p).is(net.minecraft.tags.BlockTags.LOGS);
    }

    /** Un tronco de pie de ese lado, con dos bloques libres enfrente: se abre y las palabras salen de adentro. */
    private static Escena madera(Minecraft mc, Hoja h, Vec3 cam, double hacia, double alt, double avance) {
        ClientLevel l = mc.level;
        for (double d = 5 + avance; d <= Math.min(26, 20 + avance); d += 0.8) {
            for (int g = 0; g <= 24; g++) {
                double gg = (g % 2 == 0 ? 1 : -1) * ((g + 1) / 2) * 1.2;
                Vec3 v = cam.add(dir(hacia + gg, 0).scale(d));
                net.minecraft.core.BlockPos p = net.minecraft.core.BlockPos.containing(v.x, cam.y - 0.4, v.z);
                if (!tronco(l, p)) {
                    continue;
                }
                // la parte de abajo del tronco (la puerta va pegada al suelo, si se puede)
                for (int b = 0; b < 4 && tronco(l, p.below()); b++) {
                    p = p.below();
                }
                if (Math.abs(p.getY() + 1 - cam.y) > 6 || !tronco(l, p.above())) {
                    continue;
                }
                double dx = cam.x - p.getX() - 0.5, dz = cam.z - p.getZ() - 0.5;
                Direction cara = Math.abs(dx) > Math.abs(dz) ? dx > 0 ? Direction.EAST : Direction.WEST : dz > 0 ? Direction.SOUTH : Direction.NORTH;
                if (!l.getBlockState(p.relative(cara)).getCollisionShape(l, p.relative(cara)).isEmpty() || !l.getBlockState(p.above().relative(cara)).getCollisionShape(l, p.above().relative(cara)).isEmpty()) {
                    continue;
                }
                Vec3 nor = new Vec3(cara.getStepX(), 0, cara.getStepZ()), hueco = new Vec3(p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5).add(nor.scale(0.5));
                if (!libre(mc, cam, hueco.add(nor.scale(0.1))) || !seVe(mc, hueco, 0.05) || tapa(mc, hueco)) {
                    continue;
                }
                int n = h.p.length;
                double[] x = new double[n], y = new double[n];
                double lejos = hueco.distanceTo(cam), ancho = renglones(h, 8.5, x, y), tam = lejos * Math.min(LETRA, cabe(mc) / ancho);
                Escena e = nueva(TERRENO, n);
                e.estilo = MADERA;
                e.tam = tam;
                e.nor = nor;
                e.hueco = hueco;
                e.bloque = l.getBlockState(p);
                e.tinte = tinte(l, p);
                e.luz = LetrasFx.luz(hueco.add(nor.scale(0.5)));
                // arriba de la puerta, un poco hacia mí, de frente
                Vec3 a = hueco.subtract(cam), r = lado(Math.toDegrees(Math.atan2(-a.x, a.z))), c = hueco.subtract(a.multiply(1, 0, 1).normalize().scale(0.9)).add(0, 1.25 + tam * (0.5 - y[n - 1]), 0);
                for (int j = 0; j < n; j++) {
                    e.pos[j] = c.add(r.scale(x[j] * tam)).add(0, y[j] * tam, 0);
                    e.r[j] = r;
                }
                return e;
            }
        }
        return null;
    }

    private static int tinte(ClientLevel l, net.minecraft.core.BlockPos p) {
        int c = l.getBlockState(p).getMapColor(l, p).col;
        return c == 0 ? 0x8A8A8A : c;
    }

    /** Paradas sobre el suelo, la lava o el agua: brotan de abajo. */
    private static Escena brotan(Minecraft mc, Hoja h, Vec3 cam, double yaw, BlockHitResult q, double d, int estilo) {
        ClientLevel l = mc.level;
        int n = h.p.length;
        double[] x = new double[n], y = new double[n];
        double ancho = renglones(h, 8.5, x, y), tam = d * Math.min(LETRA, cabe(mc) / ancho), piso = q.getLocation().y;
        Vec3 c = q.getLocation(), al = c.subtract(cam), r = lado(Math.toDegrees(Math.atan2(-al.x, al.z)) * 0.5 + cerca(yaw, Math.toDegrees(Math.atan2(-al.x, al.z))) * 0.5);
        // a todo lo ancho tiene que haber de lo mismo, casi a la misma altura y a la vista
        double hondo = estilo == SUELO ? 0 : estilo == LAVA ? 0.75 : 0.6, alto = (y[0] - y[n - 1] + 1.1 + hondo) * tam, max = piso, min = piso;
        for (int i = -2; i <= 2; i++) {
            Vec3 p = c.add(r.scale(i * ancho * tam / 4));
            BlockHitResult z = l.clip(new ClipContext(p.add(0, tam * 0.8 + 0.6, 0), p.add(0, -tam * 0.8 - 0.6, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, mc.player));
            if (z.getType() != HitResult.Type.BLOCK || z.getDirection() != Direction.UP || z.isInside()
                    || estilo == LAVA != es(l, z.getBlockPos(), true) || estilo == AGUA != es(l, z.getBlockPos(), false)
                    || !libre(mc, cam, z.getLocation().add(0, Math.max(0.3, alto * 0.6), 0))) {
                return null;
            }
            max = Math.max(max, z.getLocation().y);
            min = Math.min(min, z.getLocation().y);
        }
        Vec3 ve = c.add(0, alto / 2, 0).subtract(cam).normalize();
        double cerca = d + 1;
        if (tapa(mc, c.add(0, alto / 2, 0)) || !l.getEntitiesOfClass(LivingEntity.class, mc.player.getBoundingBox().inflate(cerca), z -> z != mc.player && !z.isInvisible()
                && z.distanceTo(mc.player) < cerca && z.position().add(0, z.getBbHeight() / 2, 0).subtract(cam).normalize().dot(ve) > 0.965).isEmpty()) {
            return null;                                       // detrás del celular o de un animal, no
        }
        Escena e = nueva(TERRENO, n);
        e.estilo = estilo;
        e.tam = tam;
        e.piso = max + 0.01;
        e.alto = alto;
        e.plano = max - min < 0.1;
        e.luz = LetrasFx.luz(new Vec3(c.x, max + 0.5, c.z));
        e.bloque = l.getBlockState(q.getBlockPos());
        e.tinte = tinte(l, q.getBlockPos());
        double abajo = y[n - 1];
        for (int j = 0; j < n; j++) {
            e.pos[j] = c.add(r.scale(x[j] * tam)).add(0, max - piso + tam * (0.52 + hondo + y[j] - abajo), 0);
            e.r[j] = r;
        }
        return e;
    }

    /** El ángulo {@code yaw} escrito cerca de {@code otro} (para promediarlos sin dar la vuelta). */
    private static double cerca(double yaw, double otro) {
        return otro + Mth.wrapDegrees(yaw - otro);
    }

    /** En una pared: talladas si está pareja; si es una cueva o un risco disparejo, pegadas a lo que más sobresale. */
    private static Escena enPared(Minecraft mc, Hoja h, Vec3 cam, BlockHitResult q, double d) {
        ClientLevel l = mc.level;
        Vec3 nor = new Vec3(q.getDirection().getStepX(), 0, q.getDirection().getStepZ()), c = q.getLocation(), u = new Vec3(0, 1, 0), r = nor.scale(-1).cross(u);
        double frente = c.subtract(cam).normalize().dot(nor.scale(-1));
        if (frente < 0.5) {
            return null;                                       // muy de lado no se lee
        }
        int n = h.p.length;
        double[] x = new double[n], y = new double[n];
        double ancho = renglones(h, 8.5, x, y), tam = d * Math.min(LETRA * 1.05, cabe(mc) / ancho) / Math.sqrt(frente), mx = ancho * tam / 2, my = (Math.abs(y[0]) + 0.55) * tam;
        double sale = 0, entra = 0;
        for (int a = -2; a <= 2; a++) {
            for (int b = -1; b <= 1; b++) {
                Vec3 p = c.add(r.scale(a * mx / 2)).add(u.scale(b * my));
                BlockHitResult z = l.clip(new ClipContext(p.add(nor.scale(1.4)), p.subtract(nor.scale(1.4)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
                if (z.getType() != HitResult.Type.BLOCK || z.isInside()) {
                    return null;
                }
                double s = z.getLocation().subtract(c).dot(nor);
                sale = Math.max(sale, s);
                entra = Math.min(entra, s);
            }
        }
        if (tapa(mc, c) || !libre(mc, cam, c.add(nor.scale(sale + 0.1)).add(r.scale(mx))) || !libre(mc, cam, c.add(nor.scale(sale + 0.1)).add(r.scale(-mx)))) {
            return null;
        }
        Escena e = nueva(TERRENO, n);
        e.estilo = sale - entra < 0.08 ? TALLADA : PINTADA;
        e.tam = tam;
        e.nor = nor;
        e.luz = LetrasFx.luz(c.add(nor.scale(0.5)));
        e.bloque = l.getBlockState(q.getBlockPos());
        e.tinte = tinte(l, q.getBlockPos());
        for (int j = 0; j < n; j++) {
            e.pos[j] = c.add(r.scale(x[j] * tam)).add(u.scale(y[j] * tam)).add(nor.scale(sale + 0.03 + 0.002 * j));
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
