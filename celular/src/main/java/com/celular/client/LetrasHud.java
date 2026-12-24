package com.celular.client;

import com.celular.music.Letra;
import com.celular.music.Letras;
import com.celular.music.MusicPlayer;
import com.celular.music.Track;
import com.celular.plat.client.G;
import com.celular.radio.SongInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Qué letras suenan ahora (las mías, las de mi PC y las de los demás) y el subtítulo tipo karaoke de abajo. Las letras que aparecen por
 * el mundo las pone {@link LetrasMundo}.
 */
public final class LetrasHud {
    private LetrasHud() {
    }

    /** Para las fotos de la prueba: si es 0 o más, la canción va en ese segundo (y cuenta como sonando). */
    public static volatile double debugSeg = -1;
    /** Para los videos y la prueba corriendo: la canción avanza sola desde este momento (System.nanoTime(); 0 = no). */
    static volatile long debugDesde;

    /** El segundo de prueba (-1 = no hay). */
    static double prueba() {
        return debugDesde != 0 ? (System.nanoTime() - debugDesde) / 1e9 : debugSeg;
    }

    /** Para la prueba: alguien "de mentira" cantando alrededor (como si fuera el altavoz de otro). */
    public static Entity debugOtro;
    public static Letra debugLetraOtro;
    public static double debugSegOtro;
    /** Para los videos de prueba: esta letra en lugar de la de mi canción. */
    static Letra debugMia;
    /** Lo que se dibujó en el último cuadro (para la prueba). */
    public static int palabras;
    public static String linea = "";

    private static final double MAX_LINEA = 7.0;

    static {
        Letras.cache = net.minecraftforge.fml.loading.FMLPaths.GAMEDIR.get().resolve("celular").resolve("letras");
    }

    /** Una fuente de letra: quién canta, en qué segundo va y su letra. */
    static final class Fuente {
        Letra letra;
        double seg;
        Entity entity;
        Vec3 fijo;
        boolean mia;
        String quien = "";
        double oir = 99;
        int hue;
        String clave;
    }

    // ------------------------------------------------------------------ cámara

    private static Vec3 camPos(Minecraft mc) {
        //#if MC >= 26.1
        //$$ return mc.gameRenderer.mainCamera().position();
        //#else
        return mc.gameRenderer.getMainCamera().getPosition();
        //#endif
    }

    private static Quaternionf camRot(Minecraft mc) {
        //#if MC >= 26.1
        //$$ return mc.gameRenderer.mainCamera().rotation();
        //#else
        return mc.gameRenderer.getMainCamera().rotation();
        //#endif
    }

    /** Hacia dónde mira la cámara en su propio giro (en 1.21 Minecraft le dio media vuelta al giro de la cámara). */
    //#if MC >= 1.21
    //$$ private static final float FWD = -1F;
    //#else
    private static final float FWD = 1F;
    //#endif

    static Vec3 cam = Vec3.ZERO;
    static Vector3f fwd, up, left;
    private static float focal;
    private static int cx, cy;

    /** Toma la cámara de este cuadro. */
    static void vista(Minecraft mc) {
        vista(mc, 427, 240);
    }

    private static void vista(Minecraft mc, int sw, int sh) {
        cam = camPos(mc);
        Quaternionf q = camRot(mc);
        fwd = new Vector3f(0, 0, FWD).rotate(q);
        up = new Vector3f(0, 1, 0).rotate(q);
        left = new Vector3f(FWD, 0, 0).rotate(q);
        double fov = Math.toRadians(mc.options.fov().get());
        focal = (float) ((sh / 2.0) / Math.tan(fov / 2.0));
        cx = sw / 2;
        cy = sh / 2;
    }

    /** Punto del mundo → {x, y, profundidad} en la pantalla (en unidades del HUD); null si queda detrás de la cámara. */
    public static float[] proyectar(Vec3 p) {
        float dx = (float) (p.x - cam.x), dy = (float) (p.y - cam.y), dz = (float) (p.z - cam.z);
        float z = dx * fwd.x + dy * fwd.y + dz * fwd.z;
        if (z < 0.25F) {
            return null;
        }
        float x = dx * left.x + dy * left.y + dz * left.z;
        float y = dx * up.x + dy * up.y + dz * up.z;
        return new float[]{cx - x / z * focal, cy - y / z * focal, z};
    }

    /** Para la prueba: dónde cae en la pantalla un punto que está justo delante de la cámara. */
    public static float[] probarCentro(Minecraft mc, int sw, int sh) {
        vista(mc, sw, sh);
        Vec3 ahead = cam.add(fwd.x * 6.0, fwd.y * 6.0, fwd.z * 6.0);
        Vec3 look = mc.player.getViewVector(1.0F);
        Vec3 viewAhead = cam.add(look.scale(6.0));
        float[] a = proyectar(ahead), b = proyectar(viewAhead);
        return a == null || b == null ? null : new float[]{a[0], a[1], b[0], b[1]};
    }

    // ------------------------------------------------------------------ quién canta

    private static Letras.Pedido pedido(Track t) {
        String clave = !t.hash.isEmpty() ? "h" + t.hash : "p" + t.path.toAbsolutePath() + ":" + t.modified;
        return new Letras.Pedido(clave, t.path, t.ext, t.title, t.artist, t.seconds);
    }

    private static Letras.Pedido pedido(SongInfo i) {
        // el archivo de la caché se llama como su SHA-1: no sirve para adivinar el nombre
        return new Letras.Pedido("h" + i.hash, Radio.cacheFile(i), i.ext, i.title, i.artist, i.seconds, null);
    }

    /** El pedido de letra de lo que suena en mi celular (para "Buscar otra letra"); null si no suena nada. */
    public static Letras.Pedido pedidoMio() {
        Track t = MusicPlayer.current;
        return t == null ? null : pedido(t);
    }

    /** La letra de lo que suena en mi celular (null si no hay o aún se busca). También la usa la app de Música. */
    public static Letra mia() {
        Track t = MusicPlayer.current;
        if (t == null) {
            return null;
        }
        Letras.internet = Prefs.lyricsNet;
        return Letras.get(pedido(t));
    }

    /** "lista", "buscando", "ninguna" para lo que suena en mi celular. */
    public static String estadoMia() {
        Track t = MusicPlayer.current;
        return t == null ? "" : Letras.estado(pedido(t).clave);
    }

    private static List<Fuente> ahora = List.of();
    private static long ahoraAt;

    /** Quién canta en este momento (se junta una vez por cuadro). */
    static List<Fuente> fuentes(Minecraft mc) {
        long now = System.nanoTime();
        if (now - ahoraAt > 3_000_000L) {
            ahoraAt = now;
            ahora = mc.player == null || mc.level == null ? List.of() : juntar(mc);
        }
        return ahora;
    }

    private static List<Fuente> juntar(Minecraft mc) {
        List<Fuente> out = new ArrayList<>();
        Track t = MusicPlayer.current;
        if (Prefs.lyricsMine && t != null && (MusicPlayer.playing || prueba() >= 0)) {
            Letra l = debugMia != null ? debugMia : mia();
            if (l != null) {
                Fuente f = new Fuente();
                f.letra = l;
                f.seg = prueba() >= 0 ? prueba() : MusicPlayer.position();
                f.mia = true;
                f.hue = t.hue();
                f.clave = "mia";
                Vec3 bocina = Radio.mySpeakerPos(mc);
                if (bocina != null) {
                    f.fijo = bocina;
                } else {
                    Entity src = mc.level.getEntity(Music.speakerSource(mc));
                    f.entity = src != null ? src : mc.player;
                }
                out.add(f);
            }
        }
        // lo que suena en mi PC (Spotify u otro reproductor), si no estoy oyendo mis canciones del celular
        if (Prefs.lyricsMine && !MusicPlayer.playing && PcMusica.sonando()) {
            Letras.Pedido pp = PcMusica.pedido();
            Letras.internet = Prefs.lyricsNet;
            Letra l = pp == null ? null : Letras.get(pp);
            if (l != null) {
                Fuente f = new Fuente();
                f.letra = l;
                f.seg = PcMusica.segundos();
                f.mia = true;
                f.hue = Math.floorMod(pp.titulo.hashCode(), 360);
                f.clave = "mia-pc";
                f.entity = mc.player;
                out.add(f);
            }
        }
        if (Prefs.lyricsOthers) {
            Letras.internet = Prefs.lyricsNet;
            // lo que escuchan los demás en su PC (si lo comparten)
            for (PcMusica.Otro o : PcMusica.OTROS.values()) {
                if (!o.st.now.playing) {
                    continue;
                }
                Entity who = mc.level.getPlayerByUUID(o.st.owner);
                if (who == null || who.distanceTo(mc.player) > 24) {
                    continue;
                }
                Letra l = Letras.get(PcMusica.pedido(o.st.now.title, o.st.now.artist, o.st.now.durMs / 1000));
                if (l == null) {
                    continue;
                }
                Fuente f = new Fuente();
                f.letra = l;
                f.seg = o.segundos();
                f.entity = who;
                f.quien = o.st.name;
                f.oir = 24;
                f.hue = Math.floorMod(o.st.now.title.hashCode(), 360);
                f.clave = "pc:" + o.st.name;
                out.add(f);
            }
            for (Radio.Oido o : Radio.oidos(mc)) {
                Letra l = Letras.get(pedido(o.song));
                if (l == null) {
                    continue;
                }
                Fuente f = new Fuente();
                f.letra = l;
                f.seg = o.seg;
                f.entity = o.entity;
                f.fijo = o.block;
                f.quien = o.name;
                f.oir = o.hear;
                f.hue = Math.floorMod(o.song.title.hashCode(), 360);
                f.clave = "otro:" + o.name;
                out.add(f);
            }
            if (debugOtro != null && debugLetraOtro != null) {
                Fuente f = new Fuente();
                f.letra = debugLetraOtro;
                f.seg = debugSegOtro;
                f.entity = debugOtro;
                f.quien = debugOtro.getName().getString();
                f.oir = 24;
                f.hue = 300;
                f.clave = "prueba";
                out.add(f);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ dibujar (aquí solo el subtítulo: las letras van en LetrasMundo)

    public static void render(G g, int sw, int sh) {
        Minecraft mc = Minecraft.getInstance();
        linea = "";
        if (mc.player == null || mc.level == null || !Prefs.lyricsSubs) {
            return;
        }
        Fuente principal = null;
        double mejor = Double.MAX_VALUE;
        for (Fuente f : fuentes(mc)) {
            Vec3 ancla = f.fijo != null ? f.fijo : f.entity != null ? f.entity.position() : null;
            double dist = ancla == null ? 1e9 : ancla.distanceTo(mc.player.position());
            double prio = f.mia ? -1 : dist;
            if (prio < mejor && (f.mia || dist <= f.oir)) {
                mejor = prio;
                principal = f;
            }
        }
        if (principal != null) {
            subtitulo(g, mc.font, sw, sh, principal);
        }
    }

    // ------------------------------------------------------------------ subtítulo (karaoke)

    private static void subtitulo(G g, Font font, int sw, int sh, Fuente f) {
        Letra l = f.letra;
        double t = f.seg;
        int i = l.linea(t);
        if (i < 0 || t > l.fin(i, MAX_LINEA) + 0.6) {
            return;
        }
        Letra.Linea ln = l.lineas.get(i);
        linea = ln.texto;
        double[] ts = l.tiempos(i, MAX_LINEA);
        Font fo = com.celular.client.Letra.get();
        String pre = f.mia ? "♪ " : "♪ " + f.quien + ": ";
        float ent = (float) Math.min(1, Math.max(0, (t - l.lineas.get(i).t) / 0.2)), sale = (float) Math.min(1, Math.max(0, 1 - (t - l.fin(i, MAX_LINEA)) / 0.5));
        float a = Math.min(ent + 0.35F, 1F) * sale;
        if (a < 0.05F) {
            return;
        }
        // en la esquina de abajo, junto a la barra de objetos (del lado que queda libre), en renglones cortos: no tapa el centro
        boolean zurdo = Minecraft.getInstance().player.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT;
        float sc = 0.72F, cabe = Math.max(60, Math.min(170, sw / 2F - 91 - (zurdo ? 44 : 30))) / sc;
        int n = ln.palabras.length, filas = 1;
        int[] fila = new int[n];
        float[] px = new float[n];
        float x = fo.width(pre), ancho = x;
        for (int j = 0; j < n; j++) {
            float w = fo.width(ln.palabras[j]);
            if (x > 0 && x + w > cabe && j > 0) {
                filas++;
                x = 0;
            }
            fila[j] = filas - 1;
            px[j] = x;
            x += w;
            ancho = Math.max(ancho, x);
            x += fo.width(" ");
        }
        if (ancho > cabe) {
            sc *= cabe / ancho;
        }
        float alto = filas * 10 * sc, x0 = sw - 8 - ancho * sc, y0 = sh - 7 - alto;
        D.rr(g, x0 - 5, y0 - 3, sw - 3, sh - 4, 5.5F, D.alpha(0x6A141018, a));
        g.push();
        g.translate(x0, y0, 0);
        g.scale(sc, sc, 1F);
        g.drawString(fo, pre, 0, 0, D.alpha(D.hsv(f.hue, 0.5F, 1F), a), false);
        for (int j = 0; j < n; j++) {
            g.push();
            g.translate(px[j], fila[j] * 10, 0);
            g.drawString(fo, ln.palabras[j], 0, 0, D.alpha(t >= ts[j] ? 0xFFFFFFFF : 0xFF9A96A2, a), false);
            g.pop();
        }
        g.pop();
    }
}
