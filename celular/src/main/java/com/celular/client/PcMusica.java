package com.celular.client;

import com.celular.Celular;
import com.celular.music.Letras;
import com.celular.music.MusicPlayer;
import com.celular.net.PcNet;
import com.celular.plat.Ids;
import com.celular.plat.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fml.loading.FMLPaths;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * La música de tu PC (Spotify u otro reproductor de Windows) dentro del celular. Un programita de PowerShell que viene en el mod
 * lee los "controles multimedia" de Windows (los mismos de las teclas de música del teclado): qué canción suena, el artista, la
 * portada y en qué segundo va; y manda pausa, siguiente y anterior. No usa cuentas ni internet, sirve con Spotify gratis o Premium.
 * El audio sale de la PC como siempre; los demás jugadores solo ven qué escuchas (y su letra) si lo compartes.
 */
public final class PcMusica {
    private PcMusica() {
    }

    /** Lo que suena en la PC. */
    public static final class Ahora {
        public String app = "", title = "", artist = "", album = "";
        /** 4 = sonando, 5 = en pausa (los de Windows). */
        public int status;
        public long pos, dur, upd;
        public int cover;
        public boolean has;
        long recibido;
        /** Desde cuándo se cuenta la posición (ver {@link PcMusica#base}). */
        long base;
    }

    /** Lo que escucha otro jugador en su PC. */
    public static final class Otro {
        public PcNet.State st;
        long recibido;

        /** En qué segundo va (calculado desde que llegó). */
        public double segundos() {
            double s = st.now.posMs / 1000.0;
            if (st.now.playing) {
                s += (System.currentTimeMillis() - recibido) / 1000.0;
            }
            return st.now.durMs > 0 ? Math.min(s, st.now.durMs / 1000.0) : s;
        }
    }

    public static volatile Ahora ahora;
    /** Para la prueba automática: como si fuera Windows y ya hubiera una canción (sin PowerShell). */
    static boolean prueba;
    /** "" bien; "nowin" no es Windows; "winrt"/"manager" Windows no dejó leer; "arranque" no arrancó PowerShell. */
    public static volatile String error = "";
    public static final Map<UUID, Otro> OTROS = new HashMap<>();
    static final ResourceLocation COVER = Ids.mod("dynamic/pc_portada");

    private static Process proc;
    private static long startedAt, lastTry;
    private static int nOrden = (int) (System.currentTimeMillis() % 100000);
    private static int coverHecha = -1;
    private static boolean hayPortada, hook;

    public static boolean windows() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
    }

    static Path dir() {
        return FMLPaths.GAMEDIR.get().resolve("celular").resolve("pc");
    }

    public static synchronized boolean activo() {
        return proc != null && proc.isAlive();
    }

    /** Arranca el lector (si no está). */
    static synchronized void iniciar() {
        if (activo()) {
            return;
        }
        lastTry = System.currentTimeMillis();
        if (!windows()) {
            error = "nowin";
            return;
        }
        try {
            Path d = dir();
            Files.createDirectories(d);
            Path ps1 = d.resolve("musica_pc.ps1");
            Path prueba = d.resolve("musica_pc_prueba.ps1");
            if (Files.isRegularFile(prueba)) {
                ps1 = prueba;                   // para probar cambios del lector sin compilar el mod (si existe, se usa ese)
            } else {
                try (InputStream in = PcMusica.class.getResourceAsStream("/celular/musica_pc.ps1")) {
                    if (in == null) {
                        error = "arranque";
                        return;
                    }
                    Files.copy(in, ps1, StandardCopyOption.REPLACE_EXISTING);
                }
            }
            Files.deleteIfExists(d.resolve("musica_pc_orden.txt"));
            long pid = ProcessHandle.current().pid();
            ProcessBuilder pb = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass",
                    "-WindowStyle", "Hidden", "-File", ps1.toString(), "-Padre", Long.toString(pid), "-Dir", d.toString());
            pb.redirectErrorStream(true);
            Process p = pb.start();
            proc = p;
            if (!hook) {
                hook = true;
                Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                    Process q = proc;
                    if (q != null) {
                        q.destroy();
                    }
                }, "Celular-MusicaPC-Cerrar"));
            }
            startedAt = System.currentTimeMillis();
            error = "";
            Thread t = new Thread(() -> leer(p), "Celular-MusicaPC");
            t.setDaemon(true);
            t.start();
        } catch (Exception e) {
            error = "arranque";
            Celular.LOGGER.warn("Celular: no se pudo leer la música de la PC", e);
        }
    }

    static synchronized void parar() {
        if (proc != null) {
            proc.destroy();
            proc = null;
        }
        ahora = null;
        compartir(false);
    }

    private static void leer(Process p) {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                line = line.trim();
                if (!line.startsWith("{")) {
                    continue;                // PowerShell a veces escribe otras cosas
                }
                Object o = Letras.json(line);
                if (!(o instanceof Map<?, ?> m)) {
                    continue;
                }
                if (num(m.get("ok")) == 0) {
                    error = str(m.get("error")).isEmpty() ? "winrt" : str(m.get("error"));
                    continue;
                }
                Ahora a = new Ahora();
                a.has = num(m.get("has")) == 1;
                a.app = str(m.get("app"));
                a.title = str(m.get("title"));
                a.artist = str(m.get("artist"));
                a.album = str(m.get("album"));
                a.status = (int) num(m.get("status"));
                a.pos = num(m.get("pos"));
                a.dur = num(m.get("dur"));
                a.upd = num(m.get("upd"));
                a.cover = (int) num(m.get("cover"));
                a.recibido = System.currentTimeMillis();
                a.base = base(ahora, a);
                ahora = a;
                error = "";
            }
        } catch (Exception e) {
            Celular.LOGGER.debug("Celular: se cerró el lector de música de la PC", e);
        }
    }

    /**
     * Desde cuándo cuenta la posición. Normalmente la hora que da Windows; pero a veces (al saltar o al cambiar de canción) Spotify
     * cambia la posición sin cambiar esa hora, y la canción parecía irse al final: entonces cuenta desde que llegó el dato.
     */
    static long base(Ahora antes, Ahora a) {
        long now = a.recibido;
        boolean updSana = a.upd > 0 && a.upd <= now + 2000 && now - a.upd < 6L * 3600_000;
        if (antes == null || !antes.title.equals(a.title) || a.upd != antes.upd) {
            if (updSana && (a.status != 4 || a.pos + (now - a.upd) <= (a.dur > 0 ? a.dur + 1000 : Long.MAX_VALUE))) {
                return a.upd;
            }
            return now;
        }
        if (a.pos != antes.pos || a.status != antes.status) {
            return now;
        }
        return antes.base;
    }

    private static long num(Object o) {
        return o instanceof Number n ? n.longValue() : 0;
    }

    private static String str(Object o) {
        return o instanceof String s ? s : "";
    }

    /** Lo que suena (null si nada o si el lector se calló hace rato). */
    public static Ahora actual() {
        Ahora a = ahora;
        if (a == null || !a.has || a.title.isBlank() || !prueba && System.currentTimeMillis() - a.recibido > 8000) {
            return null;
        }
        return a;
    }

    public static boolean sonando() {
        Ahora a = actual();
        return a != null && a.status == 4;
    }

    /** En qué segundo va la canción de la PC. */
    public static double segundos() {
        Ahora a = actual();
        if (a == null) {
            return 0;
        }
        long ms = a.pos;
        if (a.status == 4 && a.base > 0) {
            ms += Math.max(0, System.currentTimeMillis() - a.base);
        }
        if (a.dur > 0) {
            ms = Math.min(ms, a.dur);
        }
        return ms / 1000.0;
    }

    /** "Spotify", "Chrome"... para mostrar de dónde viene. */
    public static String appNombre(String id) {
        String l = id == null ? "" : id.toLowerCase(Locale.ROOT);
        if (l.contains("spotify")) {
            return "Spotify";
        }
        if (l.contains("chrome")) {
            return "Chrome";
        }
        if (l.contains("msedge") || l.contains("edge")) {
            return "Edge";
        }
        if (l.contains("firefox")) {
            return "Firefox";
        }
        if (l.contains("zunemusic") || l.contains("media")) {
            return "Windows";
        }
        String s = id == null ? "" : id;
        int bang = s.lastIndexOf('!');
        if (bang >= 0) {
            s = s.substring(bang + 1);
        }
        return s.replaceAll("(?i)\\.exe$", "");
    }

    /** Las teclas de música van a la PC: no suena (ni está cargada) música del celular, no hay Jam y la PC tiene algo. */
    static boolean manda() {
        return MusicPlayer.current == null && !Radio.inJam() && actual() != null;
    }

    /** Pausa, siguiente, anterior o ir a un segundo (lo hace el lector de PowerShell). */
    public static void orden(String o) {
        try {
            nOrden++;
            Files.writeString(dir().resolve("musica_pc_orden.txt"), nOrden + " " + o, StandardCharsets.UTF_8);
        } catch (Exception e) {
            Celular.LOGGER.debug("Celular: no se pudo mandar la orden a la PC", e);
        }
    }

    /** El pedido de letra de la canción de la PC (o null). */
    public static Letras.Pedido pedido() {
        Ahora a = actual();
        return a == null ? null : pedido(a.title, a.artist, (int) (a.dur / 1000));
    }

    static Letras.Pedido pedido(String title, String artist, int seg) {
        return new Letras.Pedido("pc" + Integer.toHexString((title + "|" + artist).toLowerCase(Locale.ROOT).hashCode()) + "_" + seg / 5,
                null, "", title, artist, seg, null);
    }

    // ------------------------------------------------------------------ cada cuadro

    private static long lastShare, lastOff;
    private static String lastTitle = "";
    private static String lastSig = "";
    private static boolean compartiendo;

    static void frame(Minecraft mc) {
        Prefs.load();
        long now = System.currentTimeMillis();
        if (prueba) {
            // nada que arrancar: la canción la puso la prueba
        } else if (Prefs.pcMusic && !activo() && windows() && now - lastTry > 30_000) {
            iniciar();
        } else if (!Prefs.pcMusic && activo()) {
            parar();
        }
        // la portada: se carga cuando cambia de canción
        Ahora a = actual();
        if (a != null && !prueba) {
            String t = a.title + "|" + a.artist;
            if (!t.equals(lastTitle)) {
                if (!lastTitle.isEmpty() && Prefs.musicToasts && !(ClientHooks.screen() instanceof PhoneScreen)) {
                    PhoneHud.toastQuiet(D.APP_MUSIC, "celular.app.music", net.minecraft.network.chat.Component.translatable("celular.pc.now_playing",
                            a.title, a.artist.isEmpty() ? appNombre(a.app) : a.artist));
                }
                lastTitle = t;
            }
        }
        if (a != null && a.cover != coverHecha) {
            coverHecha = a.cover;
            hayPortada = false;
            try {
                Path f = dir().resolve("musica_pc_portada.img");
                if (Files.isRegularFile(f)) {
                    BufferedImage bi = ImageIO.read(new ByteArrayInputStream(Files.readAllBytes(f)));
                    if (bi != null) {
                        Tex.upload(COVER, Tex.toNative(bi));
                        hayPortada = true;
                    }
                }
            } catch (Exception e) {
                Celular.LOGGER.debug("Celular: no se pudo leer la portada de la PC", e);
            }
        }
        // compartir con los demás
        if (mc.getConnection() == null) {
            return;
        }
        boolean share = Prefs.pcShare && a != null;
        if (share) {
            String sig = a.title + "|" + a.artist + "|" + a.status;
            if (!sig.equals(lastSig) || now - lastShare > 15_000) {
                lastSig = sig;
                lastShare = now;
                compartir(true);
            }
        } else if (compartiendo && now - lastOff > 1000) {
            lastOff = now;
            compartir(false);
        }
        // los que dejaron de mandar (más de 40 s) se olvidan
        OTROS.values().removeIf(o -> now - o.recibido > 40_000 && !o.st.now.playing || now - o.recibido > 120_000);
    }

    /** Se fue un cambio de canción o se hizo pausa/salto: se avisa ya. */
    static void avisarYa() {
        lastSig = "";
    }

    private static void compartir(boolean on) {
        Ahora a = actual();
        if (on && a != null) {
            Net.toServer(new PcNet.Now(true, a.title, a.artist, appNombre(a.app), (int) Math.min(Integer.MAX_VALUE, a.dur),
                    (int) (segundos() * 1000), a.status == 4));
            compartiendo = true;
        } else if (compartiendo) {
            Net.toServer(new PcNet.Now(false, "", "", "", 0, 0, false));
            compartiendo = false;
        }
    }

    static boolean hayPortada() {
        return hayPortada && actual() != null;
    }

    /** Llega lo que escucha otro jugador. */
    public static void otro(PcNet.State st) {
        if (!st.now.on) {
            OTROS.remove(st.owner);
            return;
        }
        Otro o = new Otro();
        o.st = st;
        o.recibido = System.currentTimeMillis();
        OTROS.put(st.owner, o);
    }

    /** Los que comparten, del más cerca al más lejos (los que no están en este mundo van al final). */
    static List<Otro> otros(Minecraft mc) {
        List<Otro> out = new ArrayList<>(OTROS.values());
        if (mc.player != null && mc.level != null) {
            out.sort((x, y) -> Double.compare(dist(mc, x), dist(mc, y)));
        }
        return out;
    }

    static double dist(Minecraft mc, Otro o) {
        Player p = mc.level == null ? null : mc.level.getPlayerByUUID(o.st.owner);
        return p == null || mc.player == null ? 1e9 : p.distanceTo(mc.player);
    }

    static void reset() {
        OTROS.clear();
        compartiendo = false;
        lastSig = "";
    }

    // ------------------------------------------------------------------ "Escuchar también"

    /** Abre la misma canción en el Spotify de esta PC (o en la página de Spotify si no hay app). */
    static void escucharTambien(String title, String artist) {
        String q = (artist + " " + title).trim();
        String enc = URLEncoder.encode(q, StandardCharsets.UTF_8).replace("+", "%20");
        Ahora mia = actual();
        boolean app = mia != null && mia.app.toLowerCase(Locale.ROOT).contains("spotify") || spotifyInstalado();
        abrir(app ? "spotify:search:" + enc : "https://open.spotify.com/search/" + enc);
    }

    /** ¿Hay Spotify de escritorio en esta PC? (el normal o el de la Tienda de Microsoft) */
    static boolean spotifyInstalado() {
        if (!windows()) {
            return false;
        }
        String appdata = System.getenv("APPDATA"), local = System.getenv("LOCALAPPDATA");
        return appdata != null && Files.isRegularFile(Path.of(appdata, "Spotify", "Spotify.exe"))
                || local != null && Files.isRegularFile(Path.of(local, "Microsoft", "WindowsApps", "Spotify.exe"));
    }

    static void abrir(String uri) {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String[] cmd;
        if (os.contains("win")) {
            cmd = new String[]{"rundll32", "url.dll,FileProtocolHandler", uri};
        } else if (os.contains("mac")) {
            cmd = new String[]{"open", uri};
        } else {
            cmd = new String[]{"xdg-open", uri};
        }
        try {
            new ProcessBuilder(cmd).start();
        } catch (Exception e) {
            Celular.LOGGER.warn("Celular: no se pudo abrir {}", uri, e);
        }
    }
}
