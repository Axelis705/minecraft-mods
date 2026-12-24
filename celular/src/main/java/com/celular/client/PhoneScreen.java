package com.celular.client;

import com.celular.CelularReg;
import com.celular.net.CelularNet.CallState;
import com.celular.plat.client.BaseScreen;
import com.celular.plat.client.G;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;

/**
 * El celular en la mano: la pantalla de inicio (reloj, fecha y apps) y las apps. Sube desde abajo al abrirse; las apps se abren con
 * una animación desde su icono. Esc o la barrita de abajo regresan; en el inicio, Esc guarda el celular.
 */
public class PhoneScreen extends BaseScreen {
    /** Colores de la carcasa (mismo orden que CelularReg.COLORS): base y brillo. */
    static final int[][] CASE = {
            {0xFF1C1D21, 0xFF3A3C44}, {0xFFE8E8EC, 0xFFFFFFFF}, {0xFFF2A7C3, 0xFFFFD3E4}, {0xFF2F6FD6, 0xFF6FA2FF},
            {0xFF2E9E62, 0xFF6BD99C}, {0xFF7B4FD1, 0xFFB08CFF}, {0xFFD4AF37, 0xFFFFE08A}, {0xFFD03A3A, 0xFFFF7A7A}};

    final int color;
    private final String startApp;
    // marco del celular y su pantalla
    int px, py, pw, ph;
    int dx0, dy0, dx1, dy1;
    /** Contenido: debajo de la barra de estado y encima de la barrita de inicio. */
    int cy0, cy1;

    final App[] apps;
    App app;
    /** Animación al abrir/cerrar una app. */
    private App animApp;
    private long animAt;
    private boolean animOpening;
    private int animIx, animIy, animIs;
    private long openedAt;
    private EditBox box;
    /** Pantalla de bloqueo: activa y cuándo empezó a quitarse. */
    private boolean locked;
    private long unlockAt;

    public PhoneScreen(int color, String startApp) {
        super(Component.translatable("item.celular.phone"));
        this.color = Math.max(0, Math.min(CASE.length - 1, color));
        this.startApp = startApp;
        Prefs.load();
        apps = new App[]{new InstaApp(this), new CameraApp(this), new GalleryApp(this), new PhoneApp(this), new PatreonApp(this),
                new SettingsApp(this), new MusicApp(this), new WeatherApp(this), new CompassApp(this), new CalcApp(this), new FlashApp(this),
                new MessagesApp(this), new NotesApp(this), new MapApp(this), new WalletApp(this), new ActivityApp(this), new ShopApp(this), new PetApp(this), new BoomApp(this), new SleepApp(this), new MobdexApp(this), new XcraftApp(this), new FundasApp(this), new AppcraftApp(this), new DoodleApp(this), new DraftApp(this)};
        Music.init();
    }

    /** Tamaño del celular en la pantalla (con funda de Navidad, un poco más chico para que quepan los adornos). */
    void medidas() {
        int f = FundasApp.actual()[0];
        ph = Math.max(190, Math.min(height - (f > 0 && f <= com.celular.Fundas.NAVIDAD ? 24 : 14), 300));
        pw = Math.round(ph * 0.49F);
        px = width / 2 - pw / 2 + Math.round(desvio * Math.max(0, width / 2 - pw / 2 - 16));
        py = height / 2 - ph / 2;
        dx0 = px + 5;
        dy0 = py + 5;
        dx1 = px + pw - 5;
        dy1 = py + ph - 5;
        cy0 = dy0 + 13;
        cy1 = dy1 - 9;
    }

    /** 0 = al centro; 1 = a la derecha (al caminar, para ver por dónde vas). */
    private float desvio;
    private boolean aUnLado;

    /** Dónde se quedó al guardarlo: si se saca otra vez en menos de un minuto, sigue ahí y sin bloqueo. */
    private static String ultimaApp;
    private static long guardadoAt;
    static boolean recuerda = true;

    @Override
    protected void init() {
        medidas();
        Caminar.empezar();

        if (openedAt == 0) {
            openedAt = System.currentTimeMillis();
            boolean sigue = recuerda && startApp == null && openedAt - guardadoAt < 60_000;
            locked = Prefs.lockScreen && startApp == null && !sigue && ClientHooks.call.state == CallState.IDLE;
            if (!locked && !"home".equals(startApp)) {
                ClientHooks.play(CelularReg.UNLOCK.get(), 1.0F, 0.4F);
            }
            if (ClientHooks.call.state != CallState.IDLE) {
                app = apps[3];
                app.enter();
            } else if (startApp != null || sigue && ultimaApp != null) {
                String k = startApp != null ? startApp : ultimaApp;
                for (App a : apps) {
                    if (a.key.equals(k) && Apps.instalada(a.icon)) {
                        app = a;
                        app.enter();
                    }
                }
            }
        } else if (app != null) {
            // cambió el tamaño de la ventana: la app vuelve a poner sus cajas de texto
            removeBox();
            app.enter();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void removed() {
        if (llevo >= 0) {
            llevo = -1;
            Prefs.save();                       // se guardó el celular con una app en la mano: se queda donde iba
        }
        Mano.soltar();
        guardadoAt = locked ? 0 : System.currentTimeMillis();
        ultimaApp = app == null || app instanceof CameraApp ? null : app.key;
        if (app != null) {
            app.leave();
        }
        Caminar.terminar();
        super.removed();
    }

    /** Qué pantalla ven los demás en mi celular (ver PhoneUse). */
    int useScreen() {
        if (locked || app == null) {
            return com.celular.PhoneUse.HOME;
        }
        return switch (app.key) {
            case "insta" -> com.celular.PhoneUse.INSTA;
            case "camera" -> com.celular.PhoneUse.CAMERA;
            case "gallery" -> com.celular.PhoneUse.GALLERY;
            case "phone" -> com.celular.PhoneUse.CALL;
            case "patreon" -> com.celular.PhoneUse.PATREON;
            case "settings" -> com.celular.PhoneUse.SETTINGS;
            case "music" -> Radio.inJam() ? com.celular.PhoneUse.JAM : com.celular.PhoneUse.MUSIC;
            case "weather" -> com.celular.PhoneUse.WEATHER;
            case "compass" -> com.celular.PhoneUse.COMPASS;
            case "calc" -> com.celular.PhoneUse.CALC;
            case "flash" -> Flash.on ? com.celular.PhoneUse.FLASH : com.celular.PhoneUse.HOME;
            case "messages" -> com.celular.PhoneUse.MESSAGES;
            case "notes" -> com.celular.PhoneUse.NOTES;
            case "map" -> com.celular.PhoneUse.MAP;
            case "wallet" -> com.celular.PhoneUse.WALLET;
            case "activity" -> com.celular.PhoneUse.ACTIVITY;
            case "shop" -> com.celular.PhoneUse.SHOP;
            case "pet" -> com.celular.PhoneUse.PET;
            case "boom", "doodle", "draft" -> com.celular.PhoneUse.GAME;
            case "store" -> com.celular.PhoneUse.SHOP;
            case "sleep" -> com.celular.PhoneUse.WEATHER;
            case "cases" -> com.celular.PhoneUse.SETTINGS;
            case "mobdex" -> com.celular.PhoneUse.GALLERY;
            case "xcraft" -> com.celular.PhoneUse.INSTA;
            default -> com.celular.PhoneUse.HOME;
        };
    }

    // ------------------------------------------------------------------ colores del tema

    int bg() {
        return Prefs.dark ? 0xFF131110 : 0xFFF6F2EC;
    }

    int card() {
        return Prefs.dark ? 0xFF211F1C : 0xFFFFFFFF;
    }

    int fg() {
        return Prefs.dark ? 0xFFF8F5F1 : 0xFF1D1B19;
    }

    int sub() {
        return Prefs.dark ? 0xFF9F988F : 0xFF857F77;
    }

    int line() {
        return Prefs.dark ? 0xFF34302C : 0xFFE6E0D8;
    }

    int accent() {
        return 0xFF0A7AFF;
    }

    boolean in(double x, double y, double x0, double y0, double x1, double y1) {
        return x >= x0 && x < x1 && y >= y0 && y < y1;
    }

    int dw() {
        return dx1 - dx0;
    }

    // ------------------------------------------------------------------ cajas de texto de las apps

    EditBox box(int x, int y, int w, int h, String hintKey, int max) {
        removeBox();
        box = new EditBox(Letra.get(), x, y, w, h, Component.translatable(hintKey));
        box.setMaxLength(max);
        box.setBordered(false);
        box.setTextColor(fg());
        boxAyuda = hintKey;
        boxDesde = 0;
        addWidget(box);           // solo recibe las teclas; el texto lo dibuja drawBox con la letra del celular
        setFocused(box);
        box.setFocused(true);
        Caminar.soltar();
        return box;
    }

    private String boxAyuda = "";
    private int boxDesde;

    /** El texto de la caja con la letra del celular, su cursor y, vacía, la ayuda en gris. */
    private void drawBox(G g) {
        if (box == null || box.getX() < -1000) {
            return;
        }
        Font f = Letra.get();
        int x = box.getX(), y = box.getY(), w = box.getWidth(), cur = box.getCursorPosition();
        String v = box.getValue();
        boxDesde = Math.max(0, Math.min(boxDesde, Math.min(cur, v.length())));
        while (boxDesde < cur && f.width(v.substring(boxDesde, cur)) > w - 2) {
            boxDesde++;
        }
        int col = app instanceof MusicApp || app instanceof CompassApp ? 0xFFFFFFFF : fg();
        if (v.isEmpty()) {
            D.fit(g, f, Component.translatable(boxAyuda).getString(), x, y, 0.92F, 0.6F, w, D.alpha(col, 0.42F), false, false);
        } else {
            g.drawString(f, f.plainSubstrByWidth(v.substring(boxDesde), w), x, y, col, false);
        }
        if (box.isFocused() && System.currentTimeMillis() / 530 % 2 == 0) {
            float cx = x + f.width(v.substring(boxDesde, cur));
            D.rr(g, cx, y - 1.5F, cx + 0.9F, y + 8.5F, 0.4F, accent());
        }
    }

    String boxValue() {
        return box == null ? "" : box.getValue();
    }

    void removeBox() {
        if (box != null) {
            removeWidget(box);
            box = null;
        }
    }

    // ------------------------------------------------------------------ navegación

    void openApp(App a, int ix, int iy, int is) {
        if (animApp != null) {
            return;
        }
        ClientHooks.tap();
        animApp = a;
        animOpening = true;
        animAt = System.currentTimeMillis();
        animIx = ix;
        animIy = iy;
        animIs = is;
        if (a instanceof CameraApp) {
            return; // la cámara abre su propia pantalla al terminar la animación
        }
        Apps.abierta(a.icon);
        app = a;
        a.enter();
        hojitaAt = 0;
    }

    /** La ficha de una app en Appcraft (para bajarla, ver cómo se usa o quitarla). */
    void ficha(String key) {
        AppcraftApp t = (AppcraftApp) apps[Apps.STORE];
        if (app != t) {
            switchTo("store");
        }
        t.abrir(key);
    }

    void openApp(String key) {
        Apps.Info f = Apps.info(key);
        if (f != null && !Apps.instalada(f.id())) {
            ficha(key);
            return;
        }
        for (int i = 0; i < apps.length; i++) {
            if (apps[i].key.equals(key)) {
                if (app != null) {
                    switchTo(key);          // desde otra app: directo, sin animación
                    return;
                }
                int[] r = iconRect(i);
                openApp(apps[i], r[0], r[1], r[2]);
                return;
            }
        }
    }

    /** Cambia a otra app sin animación (por ejemplo de la galería a publicar en Instacraft). */
    App switchTo(String key) {
        Apps.Info f = Apps.info(key);
        if (f != null && !Apps.instalada(f.id())) {
            ficha(key);                     // no la tiene: se le enseña en la tienda (devuelve null)
            return null;
        }
        for (App a : apps) {
            if (a.key.equals(key)) {
                if (app != null) {
                    app.leave();
                }
                removeBox();
                app = a;
                a.enter();
                Apps.abierta(a.icon);
                hojitaAt = 0;
                return a;
            }
        }
        return null;
    }

    void goHome() {
        if (app == null) {
            return;
        }
        app.leave();
        removeBox();
        int idx = java.util.Arrays.asList(apps).indexOf(app);
        irAPagina(idx);
        int[] r = iconRect(Math.max(0, idx));
        animApp = app;
        animOpening = false;
        animAt = System.currentTimeMillis();
        animIx = r[0];
        animIy = r[1];
        animIs = r[2];
        app = null;
        ClientHooks.tap();
    }

    /** Llegó una llamada con el celular abierto: se va directo a la llamada. */
    void openCall() {
        if (app != apps[3]) {
            switchTo("phone");
        }
    }

    // ------------------------------------------------------------------ inicio

    /** Las apps de abajo (el "dock"): Teléfono, Mensajes, Cámara y Música. Las demás van en la cuadrícula, en el orden en que se bajaron. */
    private static final int[] DOCK = {3, 11, 1, 6};

    java.util.List<Integer> dock() {
        java.util.List<Integer> l = new java.util.ArrayList<>();
        for (int i : DOCK) {
            if (Apps.instalada(i)) {
                l.add(i);
            }
        }
        return l;
    }

    private java.util.List<Integer> grid() {
        java.util.List<Integer> l = new java.util.ArrayList<>(Apps.instaladas());
        l.removeAll(dock());
        return l;
    }

    /** Páginas del inicio: en cuál está y la posición que se va deslizando hacia ella. */
    private int pagina;
    private float paginaPos;

    private int filasMax() {
        return Math.max(3, Math.min(5, (dockTop() - 14 - cy0) / (iconSize() + 11)));
    }

    private int paginas() {
        int n = grid().size(), p = filasMax() * cols();
        return Math.max(1, (n + p - 1) / p);
    }

    private int filas() {
        return paginas() > 1 ? filasMax() : Math.max(1, (grid().size() + cols() - 1) / cols());
    }

    private void irAPagina(int app) {
        int k = grid().indexOf(app);
        if (k >= 0) {
            pagina = k / (filasMax() * cols());
            paginaPos = pagina;
        }
    }

    private void pasarPagina(int d) {
        int p = Math.max(0, Math.min(paginas() - 1, pagina + d));
        if (p != pagina) {
            pagina = p;
            ClientHooks.tap();
        }
    }

    private int cols() {
        return 4;
    }

    private int iconSize() {
        return Math.max(19, Math.min(28, dw() / 4 - 7));
    }

    /** x, y, tamaño del icono de la app i en el inicio (si no está instalada, el centro de la pantalla). */
    int[] iconRect(int i) {
        int is = iconSize(), cols = cols();
        int cell = (dw() - 4) / cols;
        java.util.List<Integer> dk = dock();
        int d = dk.indexOf(i);
        if (d >= 0) {
            int c = (dw() - 9) / cols;
            int x = Math.round((dx0 + dx1) / 2F + (d - (dk.size() - 1) / 2F) * c - is / 2F);
            return new int[]{x, dockTop() + (dockH() - is) / 2, is};
        }
        int g = grid().indexOf(i);
        if (g < 0) {
            return new int[]{(dx0 + dx1) / 2 - 6, (dy0 + dy1) / 2 - 6, 12};
        }
        int por = filasMax() * cols, pg = g / por;
        g %= por;
        int col = g % cols, row = g / cols;
        int x = Math.round((dx0 + dx1) / 2F + (col - (cols - 1) / 2F) * cell - is / 2F) + Math.round((pg - paginaPos) * dw());
        int y = gridTop() + row * rowH();
        return new int[]{x, y, is};
    }

    private int dockH() {
        return iconSize() + 12;
    }

    private int dockTop() {
        return cy1 - dockH() - 4;
    }

    /** Alto de cada fila de apps: se aprieta un poco si no caben todas arriba del dock (con muchas apps y la pantalla chica). */
    private int rowH() {
        int rows = filas();
        int room = dockTop() - 8 - (cy0 + 14);
        return Math.max(Math.min(iconSize() + 9, (dockTop() - 13 - cy0) / rows), Math.min(iconSize() + 16, room / rows));
    }

    private int gridTop() {
        return dockTop() - (paginas() > 1 ? 12 : 8) - filas() * rowH();
    }

    /**
     * Qué cabe arriba de las apps según el alto de la pantalla: 3 = reloj grande y widget, 2 = reloj mediano y widget, 1 = una sola
     * cosa (el widget si suena música; si no, el reloj mediano), 0 = nada. Con 15 apps y la pantalla más chica del juego (240 de
     * alto) antes no se veía el widget nunca.
     */
    private int header() {
        int room = gridTop() - cy0;
        return room >= 92 ? 3 : room >= 63 ? 2 : room >= 34 ? 1 : 0;
    }

    /** Lo que suena para el widget, el bloqueo y la isla: mis canciones o, si no suenan, la música de la PC (Spotify). */
    static final class Suena {
        String title = "", artist = "";
        int hue;
        boolean playing, pc;

        void toggle() {
            if (pc) {
                PcMusica.orden("pausa");
                PcMusica.avisarYa();
            } else {
                Radio.toggle();
            }
        }

        void next() {
            if (pc) {
                PcMusica.orden("siguiente");
                PcMusica.avisarYa();
            } else {
                Radio.next();
            }
        }

        void cover(G g, int x, int y, int size, int round) {
            if (pc && PcMusica.hayPortada()) {
                g.blit(PcMusica.COVER, x, y, size, size, 0, 0, 1, 1, 1, 1);
            } else {
                D.cover(g, hue, x, y, size, round);
            }
        }
    }

    static Suena suena() {
        com.celular.music.Track tr = com.celular.music.MusicPlayer.current;
        PcMusica.Ahora a = PcMusica.actual();
        if (tr != null && (com.celular.music.MusicPlayer.playing || a == null || a.status != 4)) {
            Suena x = new Suena();
            x.title = tr.title;
            x.artist = tr.artist;
            x.hue = tr.hue();
            x.playing = com.celular.music.MusicPlayer.playing;
            return x;
        }
        if (a != null) {
            Suena x = new Suena();
            x.title = a.title;
            x.artist = a.artist;
            x.hue = Math.floorMod(a.title.hashCode(), 360);
            x.playing = a.status == 4;
            x.pc = true;
            return x;
        }
        return null;
    }

    /** Recuadro del widget (música o clima) entre el reloj y las apps (alto 0 = no se muestra). */
    private int[] widgetRect() {
        int h = header(), gt = gridTop();
        int y0 = h == 3 ? cy0 + 58 : h == 2 ? cy0 + 31 : cy0 + 3;
        int y1 = Math.min(y0 + 40, gt - (h == 3 ? 8 : 6));
        if (h == 0 || h == 1 && suena() == null) {
            y1 = y0;
        }
        return new int[]{dx0 + 7, y0, dx1 - 7, y1};
    }

    /** Reloj mediano con la fecha abajo (cuando no cabe el grande). */
    private void midClock(G g, Font font, int cx, int y, String time, Component date) {
        D.fit(g, font, time, cx, y, 2F, 1.5F, dw() - 10, 0xFFFFFFFF, true, true);
        D.fit(g, font, date.getString(), cx, y + 18, 0.75F, 0.55F, dw() - 8, 0xE0FFFFFF, true, true);
    }

    private void drawWallpaper(G g) {
        long t = System.currentTimeMillis();
        int w = dw(), h = dy1 - dy0;
        boolean drawn = false;
        if (Prefs.wallpaper == -1 && !Prefs.wallpaperPhoto.isEmpty()) {
            Path p = Paths.get(Prefs.wallpaperPhoto);
            if (Files.exists(p)) {
                ResourceLocation tex = Photos.local(p);
                if (tex != null) {
                    // la foto es cuadrada: se recorta al centro para llenar la pantalla
                    int uw = Math.round(Photos.SIZE * (w / (float) h));
                    g.blit(tex, dx0, dy0, w, h, (Photos.SIZE - uw) / 2F, 0, uw, Photos.SIZE, Photos.SIZE, Photos.SIZE);
                    g.fillGradient(dx0, dy0, dx1, dy0 + h / 3, 0x60000000, 0x00000000);
                    drawn = true;
                }
            }
        }
        if (!drawn) {
            D.wall(g, Math.floorMod(Prefs.wallpaper, D.WALL_COUNT), dx0, dy0, w, h);
            // brillos que suben despacio
            for (int i = 0; i < 9; i++) {
                double ph = (t / 9000.0 + i * 0.137) % 1.0;
                int x = dx0 + (int) ((Math.sin(i * 12.9898) * 0.5 + 0.5) * w);
                int y = dy1 - (int) (ph * h);
                float a = (float) Math.sin(ph * Math.PI) * 0.35F;
                D.circle(g, x, y, 0.5F + 0.4F * (i % 3), D.alpha(0xFFFFFFFF, a));
            }
        }
    }

    // ------------------------------------------------------------------ mover y quitar apps (mantener el clic sobre una)

    /** Cuánto hay que mantener el clic para levantar una app. */
    private static final long LEVANTAR = 380;
    /** La app que se está apretando (-1 = ninguna) y la que ya se levantó y sigue al mouse. */
    private int apretada = -1, llevo = -1;
    private long apretadaAt, llevoAt, orillaAt;
    private double ratonX, ratonY, apretoX, apretoY;
    /** La que se acaba de quitar: se encoge dentro del bote de basura; después, el avisito para volver a bajarla. */
    private int tirada = -1;
    private long tiradaAt;
    /** Cuánto le falta a cada icono para llegar a su lugar nuevo (se deslizan al acomodarse). */
    private final java.util.Map<Integer, float[]> corridas = new java.util.HashMap<>();
    private long corridasAt;

    private void levantar(int i) {
        llevo = i;
        llevoAt = System.currentTimeMillis();
        orillaAt = 0;
        apretada = -1;
        ClientHooks.play(CelularReg.TAP.get(), 0.7F, 0.6F);
    }

    /** ¿El mouse está en el bote de basura (la orilla de arriba)? */
    private boolean enBasura() {
        return llevo >= 0 && in(ratonX, ratonY, dx0 - 6, 0, dx1 + 6, cy0 + 9);
    }

    /** Cambia las apps y hace que los iconos se deslicen desde donde estaban. */
    private void acomodar(Runnable cambio) {
        java.util.Map<Integer, int[]> antes = new java.util.HashMap<>();
        for (int i : Apps.instaladas()) {
            antes.put(i, iconRect(i));
        }
        cambio.run();
        for (int i : Apps.instaladas()) {
            int[] a = antes.get(i), b = iconRect(i);
            if (a != null && (a[0] != b[0] || a[1] != b[1])) {
                float[] c = corridas.computeIfAbsent(i, k -> new float[2]);
                c[0] += a[0] - b[0];
                c[1] += a[1] - b[1];
            }
        }
    }

    /** Cada cuadro: levanta la app si ya se mantuvo el clic, le hace lugar donde está el mouse y cambia de página en las orillas. */
    private void mover(long now) {
        float k = (float) Math.exp(-Math.min(100, now - corridasAt) / 70.0);
        corridasAt = now;
        corridas.values().removeIf(c -> Math.abs(c[0] *= k) < 0.3F & Math.abs(c[1] *= k) < 0.3F);
        if (apretada >= 0 && now - apretadaAt > LEVANTAR) {
            levantar(apretada);
        }
        if (llevo < 0 || enBasura() || dock().contains(llevo)) {
            orillaAt = 0;
            return;
        }
        int lado = ratonX < dx0 + 7 ? -1 : ratonX > dx1 - 7 ? 1 : 0;
        if (lado == 0 || pagina + lado < 0 || pagina + lado >= paginas()) {
            orillaAt = 0;
        } else if (orillaAt == 0) {
            orillaAt = now;
        } else if (now - orillaAt > 550) {
            pasarPagina(lado);
            orillaAt = 0;
        }
        if (Math.abs(pagina - paginaPos) > 0.05F || lado != 0 || ratonY < gridTop() - 6 || ratonY > dockTop()) {
            return;
        }
        int cell = (dw() - 4) / cols(), por = filasMax() * cols();
        int col = Math.max(0, Math.min(cols() - 1, (int) Math.floor((ratonX - (dx0 + dx1) / 2.0) / cell + cols() / 2.0)));
        int fila = Math.max(0, Math.min(filas() - 1, (int) ((ratonY - gridTop()) / rowH())));
        java.util.List<Integer> l = grid();
        int va = Math.min(l.size() - 1, pagina * por + fila * cols() + col);
        if (l.indexOf(llevo) != va) {
            l.remove((Integer) llevo);
            l.add(va, llevo);
            l.addAll(0, dock());
            acomodar(() -> Apps.ordenar(l));
        }
    }

    /** Se soltó el clic (o se canceló: {@code quitar} = false). */
    private void soltar(boolean quitar) {
        int i = llevo;
        boolean fuera = quitar && enBasura() && !Apps.basica(i);
        if (fuera) {
            tirada = i;
            tiradaAt = System.currentTimeMillis();
            llevo = -1;
            acomodar(() -> Apps.quitar(i));
            ClientHooks.play(CelularReg.HANGUP.get(), 1.5F, 0.4F);
        } else {
            // regresa a su lugar deslizándose desde el mouse
            int[] r = iconRect(i);
            corridas.put(i, new float[]{(float) ratonX - r[0] - r[2] / 2F, (float) ratonY - r[1] - r[2] / 2F});
            llevo = -1;
            Prefs.save();
        }
    }

    int[] avisoRect() {
        int y = dockTop() - 27;
        return new int[]{dx0 + 6, y, dx1 - 6, y + 23};
    }

    private boolean hayAviso() {
        return tirada >= 0 && !Apps.instalada(tirada) && llevo < 0 && System.currentTimeMillis() - tiradaAt < 5000;
    }

    /** El bote de basura de arriba, la app que sigue al mouse y el avisito de la que se quitó. */
    private void drawMover(G g, long now) {
        Font font = Letra.get();
        if (llevo >= 0) {
            float k = D.easeOut((now - llevoAt) / 180F);
            boolean fija = Apps.basica(llevo), sobre = enBasura();
            float y1 = dy0 + (cy0 + 7 - dy0) * k;
            g.scissor(dx0, dy0, dx1, Math.max(dy0 + 1, Math.round(y1)));
            g.fill(dx0, dy0, dx1, cy0 + 7, fija ? 0xF0504B46 : sobre ? 0xFFE5302F : 0xF0B3292B);
            String t = Component.translatable(fija ? "celular.home.fixed" : "celular.home.remove").getString();
            float sc = Math.min(0.85F, (dw() - 38F) / Math.max(1, font.width(t))), w = font.width(t) * sc + 14, x = (dx0 + dx1) / 2F - w / 2, cy = (dy0 + cy0 + 7) / 2F + 1;
            float gr = sobre && !fija ? 12.5F : 10;
            D.icon(g, fija ? D.LOCK : D.TRASH, Math.round(x + 5 - gr / 2), Math.round(cy - gr / 2), Math.round(gr), 0xFFFFFFFF);
            D.fit(g, font, t, x + 14, cy - 4 * sc, sc, sc, dw(), 0xFFFFFFFF, false, false);
            g.noScissor();
            float s = iconSize() * (sobre && !fija ? 0.78F : 1 + 0.18F * k), ix = (float) ratonX - s / 2, iy = (float) ratonY - s / 2;
            D.shadow(g, ix, iy + 3, ix + s, iy + s + 3, s / 3.6F, 5, 0x60000000);
            D.app(g, apps[llevo].icon, Math.round(ix), Math.round(iy), Math.round(s));
        } else if (tirada >= 0 && now - tiradaAt < 220) {
            float k = (now - tiradaAt) / 220F, s = iconSize() * 0.78F * (1 - k * k);
            g.scissor(dx0, dy0, dx1, dy1);
            g.fill(dx0, dy0, dx1, cy0 + 7, D.alpha(0xFFE5302F, 1 - k));
            D.app(g, apps[tirada].icon, Math.round((float) ratonX - s / 2), Math.round((float) ratonY - s / 2), Math.max(1, Math.round(s)));
            g.noScissor();
        }
        if (hayAviso()) {
            long d = now - tiradaAt;
            float a = Math.max(0, Math.min(1, Math.min((d - 150) / 200F, (5000 - d) / 300F)));
            if (a > 0.05F) {
                int[] r = avisoRect();
                D.rr(g, r[0], r[1], r[2], r[3], 9, D.alpha(0xF0241E1B, a));
                D.app(g, apps[tirada].icon, r[0] + 4, r[1] + 4, 15);
                int tx = r[0] + 23, tw = r[2] - tx - 5;
                D.fit(g, font, Component.translatable("celular.home.removed", Component.translatable("celular.app." + apps[tirada].key)).getString(), tx, r[1] + 5, 0.7F, 0.45F, tw,
                        D.alpha(0xFFFFFFFF, a), false, false);
                D.fit(g, font, Component.translatable("celular.home.again").getString(), tx, r[1] + 13.5F, 0.6F, 0.4F, tw, D.alpha(0xFF6CB4FF, a), false, false);
            }
        }
    }

    /** Para la prueba automática: el centro de esa app en la pantalla, y si ahora se lleva alguna. */
    int[] centro(int i) {
        int[] r = iconRect(i);
        return new int[]{r[0] + r[2] / 2, r[1] + r[2] / 2};
    }

    int llevando() {
        return llevo;
    }

    int[] basura() {
        return new int[]{(dx0 + dx1) / 2, dy0 + 10};
    }

    private int badge(int i) {
        return i == 0 ? ClientHooks.badgeInsta : i == 3 ? ClientHooks.badgeCalls : i == 11 ? Chats.badge : i == D.APP_XCRAFT ? ClientHooks.badgeXcraft
                : i == Apps.STORE && !Apps.tiendaVista ? 1 : 0;
    }

    private void drawHome(G g, int mx, int my, boolean interactive) {
        drawWallpaper(g);
        Font font = Letra.get();
        LocalDateTime now = LocalDateTime.now();
        // reloj grande
        String time = String.format(java.util.Locale.ROOT, "%d:%02d", now.getHour(), now.getMinute());
        Component date = Component.translatable("celular.date", Component.translatable("celular.day." + now.getDayOfWeek().getValue()),
                now.getDayOfMonth(), Component.translatable("celular.month." + now.getMonthValue()));
        int cx = (dx0 + dx1) / 2;
        int hd = header();
        if (hd == 3) {
            D.fit(g, font, date.getString(), cx, cy0 + 8, 1F, 0.6F, dw() - 8, 0xFFFFFFFF, true, true);
            D.fit(g, font, time, cx, cy0 + 20, 3F, 2F, dw() - 10, 0xFFFFFFFF, true, true);
        } else if (hd == 2) {
            midClock(g, font, cx, cy0 + 2, time, date);
        } else if (hd == 1 && suena() == null) {
            midClock(g, font, cx, cy0 + 6, time, date);
        }
        drawWidget(g, mx, my, interactive);
        // dock con fondo de vidrio
        int dt = dockTop();
        D.rr(g, dx0 + 3, dt, dx1 - 3, dt + dockH(), 11, 0x5CFFFFFF);
        long t = System.currentTimeMillis();
        int pgs = paginas();
        pagina = Math.max(0, Math.min(pgs - 1, pagina));
        paginaPos += (pagina - paginaPos) * 0.3F;
        if (Math.abs(pagina - paginaPos) < 0.004F) {
            paginaPos = pagina;
        }
        for (int i = 0; pgs > 1 && i < pgs; i++) {
            D.circle(g, cx + (i - (pgs - 1) / 2F) * 7, dt - 5, 1.6F, i == pagina ? 0xFFFFFFFF : 0x70FFFFFF);
        }
        g.scissor(dx0, dy0, dx1, dy1);
        mover(t);
        for (int i : Apps.instaladas()) {
            int[] r = iconRect(i);
            float[] co = corridas.get(i);
            if (co != null) {
                r[0] += Math.round(co[0]);
                r[1] += Math.round(co[1]);
            }
            if (r[0] > dx1 || r[0] + r[2] < dx0 || i == llevo) {
                continue;
            }
            boolean tiembla = llevo >= 0;
            if (tiembla) {
                // todas tiemblan un poquito mientras se acomodan
                g.push();
                g.translate(r[0] + r[2] / 2F, r[1] + r[2] / 2F, 0);
                g.rotate((float) Math.toRadians(1.7 * Math.sin(t / 55.0 + i * 1.9)));
                g.translate(-r[0] - r[2] / 2F, -r[1] - r[2] / 2F, 0);
            } else if (i == apretada && t - apretadaAt > 90) {
                float ap = 1 - 0.1F * Math.min(1, (t - apretadaAt - 90) / 200F);        // se hunde mientras se mantiene el clic
                g.push();
                g.translate(r[0] + r[2] / 2F, r[1] + r[2] / 2F, 0);
                g.scale(ap, ap, 1);
                g.translate(-r[0] - r[2] / 2F, -r[1] - r[2] / 2F, 0);
                tiembla = true;
            }
            boolean hov = interactive && llevo < 0 && in(mx, my, r[0], r[1], r[0] + r[2], r[1] + r[2]);
            if (animApp == apps[i] && animOpening) {
                continue; // está saliendo de aquí
            }
            int lift = hov ? 1 : 0;
            if (hov) {
                D.rr(g, r[0] - 2, r[1] - 2 - lift, r[0] + r[2] + 2, r[1] + r[2] + 2 - lift, r[2] / 3.4F + 2, 0x30FFFFFF);
            }
            D.shadow(g, r[0], r[1] + 1.2F, r[0] + r[2], r[1] + r[2] + 1.2F, r[2] / 3.6F, 2.2F, 0x38000000);
            D.app(g, apps[i].icon, r[0], r[1] - lift, r[2]);
            // la app de música "late" mientras suena
            if (i == 6 && com.celular.music.MusicPlayer.playing) {
                float p = (float) (0.5 + 0.5 * Math.sin(t / 220.0));
                D.circle(g, r[0] + r[2] - 1, r[1] + 1, 2.6F, D.mix(0xFFFF2D55, 0xFFFFFFFF, p * 0.4F));
            }
            int bdg = badge(i);
            if (bdg > 0) {
                String b = bdg > 9 ? "9+" : Integer.toString(bdg);
                float bw = Math.max(9, font.width(b) * 0.8F + 5), bx = r[0] + r[2] + 3 - bw;
                D.rr(g, bx, r[1] - 3, bx + bw, r[1] + 6, 4.5F, 0xFFFF3B30);
                D.fit(g, font, b, bx + bw / 2, r[1] - 1.4F, 0.8F, 0.8F, 20, 0xFFFFFFFF, false, true);
            }
            boolean nueva = Apps.nueva(i);
            if (dock().contains(i)) {
                if (nueva) {
                    D.circle(g, r[0] + r[2] / 2F, r[1] + r[2] + 3, 1.3F, 0xFF3EA0FF);
                }
            } else {
                // el nombre entero si cabe (se achica un poco en celulares chicos antes de cortarlo)
                String label = Component.translatable("celular.app." + apps[i].key).getString();
                D.fit(g, font, label, r[0] + r[2] / 2F, r[1] + r[2] + 2.5F, 0.6F, 0.45F, (dw() - 4) / cols() + 3, 0xFFFFFFFF, true, true);
                if (nueva) {
                    D.circle(g, r[0] + r[2] - 0.5F, r[1] + 0.5F - lift, 3F, 0xFFFFFFFF);      // recién bajada
                    D.circle(g, r[0] + r[2] - 0.5F, r[1] + 0.5F - lift, 2.2F, 0xFF0A7AFF);
                }
            }
            if (tiembla) {
                g.pop();
            }
        }
        g.noScissor();
    }

    /** Widget del inicio: la canción que suena (con botones) o el clima y la hora de Minecraft. */
    private void drawWidget(G g, int mx, int my, boolean interactive) {
        int[] w = widgetRect();
        if (w[3] - w[1] < 26) {
            return;
        }
        Font font = Letra.get();
        boolean hov = interactive && in(mx, my, w[0], w[1], w[2], w[3]);
        D.rr(g, w[0], w[1], w[2], w[3], 11, hov ? 0x5C2A1A14 : 0x482A1A14);
        int h = w[3] - w[1];
        Suena tr = suena();
        if (tr != null) {
            // en celulares chicos la portada se achica para dejarle lugar al título
            int cs = Math.min(h - 10, Math.max(14, (w[2] - w[0]) / 5));
            tr.cover(g, w[0] + 5, w[1] + (h - cs) / 2, cs, 4);
            int tx = w[0] + cs + 10, tw = w[2] - tx - 34;
            D.fit(g, font, tr.title, tx, w[1] + h / 2 - 9, 1F, 0.7F, tw, 0xFFFFFFFF, false, false);
            g.push();
            g.translate(tx, w[1] + h / 2 + 2, 0);
            g.scale(0.7F, 0.7F, 1);
            g.drawString(font, D.cut(font, tr.artist.isEmpty() ? "♪" : tr.artist, (int) (tw / 0.7F)), 0, 0, 0xC0FFFFFF, false);
            g.pop();
            boolean hp = interactive && in(mx, my, w[2] - 32, w[1], w[2] - 17, w[3]), hn = interactive && in(mx, my, w[2] - 17, w[1], w[2], w[3]);
            D.icon(g, tr.playing ? D.PAUSE : D.PLAY, w[2] - 30, w[1] + h / 2 - 6, 12, hp ? 0xFFFF2D55 : 0xFFFFFFFF);
            D.icon(g, D.SKIP, w[2] - 15, w[1] + h / 2 - 6, 12, hn ? 0xFFFF2D55 : 0xFFFFFFFF);
            return;
        }
        WeatherApp.Info info = WeatherApp.info();
        if (info == null) {
            return;
        }
        int is = Math.min(22, h - 10);
        D.icon(g, info.icon, w[0] + 7, w[1] + (h - is) / 2, is, info.iconColor);
        int tx = w[0] + is + 14;
        g.drawString(font, info.time, tx, w[1] + h / 2 - 9, 0xFFFFFFFF, false);
        g.push();
        g.translate(tx, w[1] + h / 2 + 2, 0);
        g.scale(0.7F, 0.7F, 1);
        g.drawString(font, D.cut(font, info.line.getString(), (int) ((w[2] - tx - 6) / 0.7F)), 0, 0, 0xC0FFFFFF, false);
        g.pop();
    }

    /** Pantalla de bloqueo: reloj grande, fecha, avisos y la canción; se quita con un clic o deslizando hacia arriba. */
    private void drawLock(G g, int mx, int my, long now) {
        float k = unlockAt == 0 ? 0 : D.easeOut((now - unlockAt) / 260F);
        if (k >= 1) {
            locked = false;
            return;
        }
        int lift = (int) (k * (dy1 - dy0));
        g.scissor(dx0, dy0, dx1, dy1 - lift);
        g.push();
        // más adelante (z) que el inicio de abajo: si no, los textos del inicio se veían a través del bloqueo
        g.translate(0, -lift, 120);
        drawWallpaper(g);
        g.fillGradient(dx0, dy0, dx1, dy1, 0x30000000, 0x90000000);
        Font font = Letra.get();
        int cx = (dx0 + dx1) / 2;
        D.icon(g, D.LOCK, cx - 5, cy0 + 2, 10, 0xFFFFFFFF);
        LocalDateTime t = LocalDateTime.now();
        Component date = Component.translatable("celular.date", Component.translatable("celular.day." + t.getDayOfWeek().getValue()),
                t.getDayOfMonth(), Component.translatable("celular.month." + t.getMonthValue()));
        D.fit(g, font, date.getString(), cx, cy0 + 18, 1F, 0.6F, dw() - 8, 0xE0FFFFFF, true, true);
        String time = String.format(java.util.Locale.ROOT, "%d:%02d", t.getHour(), t.getMinute());
        D.fit(g, font, time, cx, cy0 + 30, 4F, 2F, dw() - 10, 0xFFFFFFFF, true, true);
        // avisos pendientes
        int y = cy0 + 74;
        if (ClientHooks.badgeCalls > 0) {
            y = lockCard(g, font, y, D.APP_PHONE, Component.translatable("celular.lock.missed", ClientHooks.badgeCalls));
        }
        if (ClientHooks.badgeInsta > 0) {
            y = lockCard(g, font, y, D.APP_INSTA, Component.translatable("celular.lock.likes", ClientHooks.badgeInsta));
        }
        if (Chats.badge > 0) {
            y = lockCard(g, font, y, D.APP_MESSAGES, Component.translatable("celular.lock.messages", Chats.badge));
        }
        if (Notes.timerEnd > now) {
            long left = (Notes.timerEnd - now + 999) / 1000;
            y = lockCard(g, font, y, D.APP_NOTES, Component.translatable("celular.lock.timer", String.format(java.util.Locale.ROOT, "%d:%02d", left / 60, left % 60)));
        }
        Suena tr = suena();
        if (tr != null) {
            int x0 = dx0 + 7, x1 = dx1 - 7, y1 = y + 30;
            D.rr(g, x0, y, x1, y1, 8, 0x70000000);
            tr.cover(g, x0 + 4, y + 4, 22, 4);
            g.drawString(font, D.cut(font, tr.title, x1 - x0 - 64), x0 + 30, y + 6, 0xFFFFFFFF, false);
            g.push();
            g.translate(x0 + 30, y + 17, 0);
            g.scale(0.7F, 0.7F, 1);
            g.drawString(font, D.cut(font, tr.artist, (int) ((x1 - x0 - 64) / 0.7F)), 0, 0, 0xC0FFFFFF, false);
            g.pop();
            boolean hp = in(mx, my, x1 - 32, y, x1 - 17, y1), hn = in(mx, my, x1 - 17, y, x1, y1);
            D.icon(g, tr.playing ? D.PAUSE : D.PLAY, x1 - 30, y + 9, 12, hp ? 0xFFFF2D55 : 0xFFFFFFFF);
            D.icon(g, D.SKIP, x1 - 15, y + 9, 12, hn ? 0xFFFF2D55 : 0xFFFFFFFF);
        }
        // "desliza para abrir" que sube y baja
        float bob = (float) Math.sin(now / 300.0) * 2;
        Component hint = Component.translatable("celular.lock.hint");
        D.fit(g, font, hint.getString(), cx, cy1 - 18 + bob, 0.72F, 0.5F, dw() - 16, 0xD0FFFFFF, true, true);
        g.pop();
        g.noScissor();
    }

    private int lockCard(G g, Font font, int y, int app, Component text) {
        int x0 = dx0 + 7, x1 = dx1 - 7;
        D.rr(g, x0, y, x1, y + 20, 8, 0x60281C18);
        D.app(g, app, x0 + 4, y + 3, 14);
        g.push();
        g.translate(x0 + 22, y + 7, 0);
        g.scale(0.75F, 0.75F, 1);
        g.drawString(font, D.cut(font, text.getString(), (int) ((x1 - x0 - 26) / 0.75F)), 0, 0, 0xFFFFFFFF, false);
        g.pop();
        return y + 24;
    }

    void unlock() {
        if (locked && unlockAt == 0) {
            unlockAt = System.currentTimeMillis();
            ClientHooks.play(CelularReg.UNLOCK.get(), 1.0F, 0.4F);
        }
    }

    /** ¿El clic en la pantalla de bloqueo fue en los botones de la música? (no desbloquea) */
    private boolean lockMusicClick(double x, double y) {
        Suena sn = suena();
        if (sn == null) {
            return false;
        }
        int yy = cy0 + 74 + (ClientHooks.badgeCalls > 0 ? 24 : 0) + (ClientHooks.badgeInsta > 0 ? 24 : 0) + (Chats.badge > 0 ? 24 : 0)
                + (Notes.timerEnd > System.currentTimeMillis() ? 24 : 0);
        int x1 = dx1 - 7;
        if (in(x, y, x1 - 32, yy, x1 - 17, yy + 30)) {
            sn.toggle();
            ClientHooks.tap();
            return true;
        }
        if (in(x, y, x1 - 17, yy, x1, yy + 30)) {
            sn.next();
            ClientHooks.tap();
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ dibujo

    @Override
    protected void draw(G g, int mx, int my, float pt) {
        long now = System.currentTimeMillis();
        Font font = Letra.get();
        float open = D.easeOut((now - openedAt) / 320F);
        if (closingAt != 0) {
            float c = (now - closingAt) / 190F;
            if (c >= 1F) {
                closingAt = 0;
                super.onClose();
                return;
            }
            open = Math.min(open, 1F - c * c);
        }
        Apps.frame();
        // al caminar, el celular se hace a un lado y el fondo se aclara para ver el camino
        if (Caminar.caminando() || !net.minecraft.client.Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
            aUnLado = true;
        }
        float d0 = desvio;
        desvio = Anim.ease(this, aUnLado ? 1F : 0F, 9F);
        if (desvio != d0) {
            int xx = dx0;
            medidas();
            if (box != null) {
                box.setX(box.getX() + dx0 - xx);
            }
        }
        int slide = Math.round((1 - open) * (height - py + 10));
        float osc = open * (1 - 0.9F * desvio);
        g.fillGradient(0, 0, width, height, D.alpha(0x70000000, osc), D.alpha(0xA0000000, osc));
        g.push();
        g.translate(0, slide, 0);
        boolean hoja = hojita();
        boolean interactive = slide == 0 && animApp == null && !hoja;
        int mxx = interactive ? mx : -999, myy = interactive ? my : -999;
        drawBody(g);
        // pantalla
        g.fill(dx0, dy0, dx1, dy1, 0xFF000000);
        Music.frame();
        if (app != null && animApp == null) {
            app.draw(g, mxx, myy, pt);
            app.drawPress(g);
        } else {
            drawHome(g, locked ? -999 : mxx, locked ? -999 : myy, interactive && !locked);
            if (animApp != null) {
                drawAppAnim(g, now, mxx, myy, pt);
            }
        }
        boolean lockLayer = locked || animApp != null;
        if (locked) {
            drawLock(g, mxx, myy, now);
        }
        if (lockLayer) {
            g.push();
            g.translate(0, 0, 130);     // la barra de estado y las esquinas, encima del bloqueo / la app que se abre (van más adelante)
        }
        drawStatusBar(g, font, now);
        // barrita de inicio
        int hb = app != null ? (app.lightStatus() ? 0xFF111111 : 0xFFFFFFFF) : 0xFFFFFFFF;
        boolean hovBar = interactive && app != null && in(mx, my, (dx0 + dx1) / 2 - 24, dy1 - 9, (dx0 + dx1) / 2 + 24, dy1);
        D.rr(g, (dx0 + dx1) / 2 - (hovBar ? 22 : 18), dy1 - 6, (dx0 + dx1) / 2 + (hovBar ? 22 : 18), dy1 - 3, 2, D.alpha(hb, 0.85F));
        if (app == null && !locked && animApp == null) {
            g.push();
            g.translate(0, 0, 90);          // encima de los nombres de las apps
            drawMover(g, now);
            g.pop();
        }
        drawCorners(g);
        if (lockLayer) {
            g.pop();
        }
        g.pop();
        if (app != null && animApp == null && slide == 0) {
            drawBox(g);
            if (hoja) {
                if (hojitaAt == 0) {
                    hojitaAt = now;
                }
                g.push();
                g.translate(0, 0, 140);
                g.scissor(dx0, dy0, dx1, dy1);
                ((AppcraftApp) apps[Apps.STORE]).hojita(g, Apps.info(app.icon), D.easeOut((now - hojitaAt) / 300F), mx, my);
                g.noScissor();
                drawCorners(g);
                g.pop();
            }
        }
        Peligro.draw(g, width, height);
    }

    /** ¿Toca enseñar la hojita de "cómo se usa" de esta app? (solo la primera vez que se abre) */
    private boolean hojita() {
        if (app == null || animApp != null || locked || app.icon == D.APP_CALC || app.icon == D.APP_PATREON || Apps.basica(app.icon)) {
            return false;
        }
        return !Apps.vista(app.icon);
    }

    private long hojitaAt;

    private void drawAppAnim(G g, long now, int mx, int my, float pt) {
        float t = (now - animAt) / (animOpening ? 260F : 200F);
        if (t >= 1) {
            App done = animApp;
            animApp = null;
            if (animOpening && done instanceof CameraApp) {
                ClientHooks.open(new CameraScreen(color));
            }
            return;
        }
        float k = animOpening ? D.easeOut(t) : 1 - D.easeOut(t);
        int x0 = (int) (animIx + (dx0 - animIx) * k), y0 = (int) (animIy + (dy0 - animIy) * k);
        int x1 = (int) (animIx + animIs + (dx1 - animIx - animIs) * k), y1 = (int) (animIy + animIs + (dy1 - animIy - animIs) * k);
        g.push();
        g.translate(0, 0, 60);          // encima de los nombres de las apps (que tienen sombra y quedan un poquito más adelante)
        D.rr(g, x0, y0, x1, y1, animIs / 3.6F + (12 - animIs / 3.6F) * k, animApp.bg());
        int is = (int) (animIs + 10 * k);
        D.app(g, animApp.icon, (x0 + x1) / 2 - is / 2, (y0 + y1) / 2 - is / 2, is);
        g.pop();
    }

    /** Las fundas de Navidad que traen su propio marco alrededor del celular abierto (610 × 1120; el celular mide 490 × 1000). */
    private void drawBody(G g) {
        int[] c = CASE[color];
        int[] fu = FundasApp.actual();
        int f = fu[0];
        if (f > 0 && f <= com.celular.Fundas.NAVIDAD) {
            nevar(g);
        }
        // sombra suave
        D.shadow(g, px, py + 5, px + pw, py + ph + 5, 18, 9, 0x78000000);
        // botones de los lados
        int bt = f == 0 ? c[1] : D.mix(FundasApp.borde(f, fu[1]), 0xFF000000, 0.15F);
        float bo = f == 0 ? 1.4F : 3.4F;
        D.rr(g, px - bo, py + 46, px + 2, py + 60, 1, bt);
        D.rr(g, px - bo, py + 66, px + 2, py + 86, 1, bt);
        D.rr(g, px + pw - 2, py + 58, px + pw + bo, py + 82, 1, bt);
        if (f > com.celular.Fundas.NAVIDAD) {
            int q = FundasApp.borde(f, fu[1]);
            D.rr(g, px - 2.6F, py - 2.6F, px + pw + 2.6F, py + ph + 2.6F, 19.5F, D.mix(q, 0xFF000000, 0.16F));
            D.rr(g, px - 2, py - 2, px + pw + 2, py + ph + 2, 19, q);
            D.rrLine(g, px - 0.6F, py - 0.6F, px + pw + 0.6F, py + ph + 0.6F, 17.8F, 0.6F,
                    com.celular.Fundas.propia(f) && f != com.celular.Fundas.PROPIAS ? fu[2] : 0x50FFFFFF);
        }
        // aro de metal y marco negro de la pantalla
        D.rr(g, px, py, px + pw, py + ph, 17, D.mix(c[0], 0xFF000000, 0.25F));
        D.rr(g, px + 0.4F, py + 0.4F, px + pw - 0.4F, py + ph - 0.4F, 16.6F, c[1]);
        D.rr(g, px + 1.3F, py + 1.3F, px + pw - 1.3F, py + ph - 1.3F, 15.7F, c[0]);
        D.rr(g, px + 1.9F, py + 1.9F, px + pw - 1.9F, py + ph - 1.9F, 15.2F, 0xFF050505);
    }

    /** Nieve despacito detrás del celular (con funda de Navidad). */
    private void nevar(G g) {
        double t = System.currentTimeMillis() / 1000.0;
        for (int i = 0; i < 46; i++) {
            double v = 9 + i * 7 % 13, x = (i * 97.3 + Math.sin(t * 0.5 + i) * 9) % (width + 20) - 10, y = (i * 61.7 + t * v) % (height + 12) - 6;
            D.circle(g, (float) x, (float) y, 0.7F + i % 3 * 0.45F, D.alpha(0xFFFFFFFF, 0.35F + i % 4 * 0.12F));
        }
    }

    /** Esquinas redondeadas de la pantalla (se pintan del color del marco encima de todo). */
    private void drawCorners(G g) {
        D.round(g, dx0, dy0, dx1, dy1, 12.5F, 0xFF050505);
        // el aro de metal otra vez (las esquinas negras lo tapan un poquito) y, encima de todo, los adornos de la funda
        int[] c = CASE[color];
        D.rrLine(g, px, py, px + pw, py + ph, 17, 1.9F, c[0]);
        D.rrLine(g, px + 0.4F, py + 0.4F, px + pw - 0.4F, py + ph - 0.4F, 16.6F, 0.9F, c[1]);
        int f = FundasApp.actual()[0];
        if (f > 0 && f <= com.celular.Fundas.NAVIDAD) {
            float k = pw / 490F;
            Nitido.imagen(g, com.celular.plat.Ids.mod("textures/gui/fundas/marco_" + com.celular.Fundas.CLAVES[f] + ".png"), 0, 0, 610, 1120,
                    px - 60 * k, py - 60 * k, 610 * k, 1120 * k, 0, 0xFFFFFFFF);
        }
    }

    private void drawStatusBar(G g, Font font, long now) {
        boolean dark = app != null && animApp == null && app.lightStatus();
        int col = dark ? 0xFF111111 : 0xFFFFFFFF;
        LocalDateTime t = LocalDateTime.now();
        String time = String.format(java.util.Locale.ROOT, "%d:%02d", t.getHour(), t.getMinute());
        g.push();
        g.translate(dx0 + 10, dy0 + 4, 0);
        g.scale(0.75F, 0.75F, 1);
        g.drawString(font, time, 0, 0, col, false);
        g.pop();
        D.icon(g, D.SIGNAL, dx1 - 33, dy0 + 3, 8, col);
        D.icon(g, D.WIFI, dx1 - 24, dy0 + 3, 8, col);
        D.icon(g, D.BATTERY, dx1 - 15, dy0 + 2, 10, col);
        // la "isla" del centro: crece y muestra la llamada en curso
        CallState st = ClientHooks.call;
        int cx = (dx0 + dx1) / 2;
        if (st.state == CallState.ACTIVE || st.state == CallState.DIALING) {
            String s = st.state == CallState.ACTIVE ? D.clock(ClientHooks.callSeconds()) : "…";
            int w = 30 + (int) (font.width(s) * 0.75F);
            D.rr(g, cx - w / 2, dy0 + 2, cx + w / 2, dy0 + 11, 4, 0xFF000000);
            D.icon(g, D.CALL, cx - w / 2 + 3, dy0 + 3, 7, 0xFF30D158);
            g.push();
            g.translate(cx - w / 2 + 13, dy0 + 4, 0);
            g.scale(0.75F, 0.75F, 1);
            g.drawString(font, s, 0, 0, 0xFF30D158, false);
            g.pop();
        } else if (suena() != null && suena().playing) {
            // la isla muestra la canción: portada a la izquierda y barritas a la derecha (las de la PC se mueven solas)
            Suena tr = suena();
            D.rr(g, cx - 22, dy0 + 2, cx + 22, dy0 + 11, 4, 0xFF000000);
            if (tr.pc && PcMusica.hayPortada()) {
                g.blit(PcMusica.COVER, cx - 20, dy0 + 3, 7, 7, 0, 0, 1, 1, 1, 1);
            } else {
                D.rr(g, cx - 20, dy0 + 3, cx - 13, dy0 + 10, 2, D.hsv(tr.hue, 0.65F, 0.95F));
            }
            float[] lv = tr.pc ? null : com.celular.music.MusicPlayer.levels();
            double tt = System.currentTimeMillis() / 1000.0;
            for (int i = 0; i < 4; i++) {
                float v = lv != null ? Math.max(0.2F, lv[2 + i * 3])
                        : tr.pc ? (float) (0.45 + 0.35 * Math.sin(tt * (5.1 + i * 1.7) + i * 1.3)) : 0.2F;
                int bh = 1 + (int) (v * 6);
                g.fill(cx + 10 + i * 3, dy0 + 10 - bh, cx + 12 + i * 3, dy0 + 10, tr.pc ? 0xFF1DB954 : 0xFFFF2D55);
            }
        } else if (Notes.timerEnd > System.currentTimeMillis()) {
            // la isla muestra el temporizador
            long left = (Notes.timerEnd - System.currentTimeMillis() + 999) / 1000;
            String s = String.format(java.util.Locale.ROOT, "%d:%02d", left / 60, left % 60);
            int w = 30 + (int) (font.width(s) * 0.75F);
            D.rr(g, cx - w / 2, dy0 + 2, cx + w / 2, dy0 + 11, 4, 0xFF000000);
            D.icon(g, D.STOPWATCH, cx - w / 2 + 3, dy0 + 3, 7, 0xFFFF9F0A);
            g.push();
            g.translate(cx - w / 2 + 13, dy0 + 4, 0);
            g.scale(0.75F, 0.75F, 1);
            g.drawString(font, s, 0, 0, 0xFFFF9F0A, false);
            g.pop();
        } else {
            D.rr(g, cx - 13, dy0 + 2.5F, cx + 13, dy0 + 10.5F, 4, 0xFF000000);
            if (Flash.on) {
                D.circle(g, cx + 9, dy0 + 6, 2, 0xFFFFE066);     // puntito: la linterna está encendida
            }
        }
    }

    // ------------------------------------------------------------------ entrada

    private boolean busy() {
        return animApp != null || closingAt != 0 || System.currentTimeMillis() - openedAt < 320;
    }

    /** Al cerrar, el celular baja (como al abrir, pero al revés) y luego se cierra de verdad. */
    private long closingAt;

    @Override
    public void onClose() {
        if (closingAt == 0) {
            closingAt = System.currentTimeMillis();
        }
    }

    @Override
    protected boolean onClick(double x, double y, int b) {
        if (busy()) {
            return true;
        }
        if (hojita()) {
            if (System.currentTimeMillis() - hojitaAt > 350) {
                ClientHooks.tap();
                Apps.marcarVista(app.icon);
            }
            return true;
        }
        if (box != null && box.isMouseOver(x, y)) {
            Caminar.soltar();
            return superClick(x, y, b);
        }
        if (box != null) {
            box.setFocused(false);
        }
        if (locked) {
            if (in(x, y, px, py, px + pw, py + ph)) {
                if (!lockMusicClick(x, y)) {
                    unlock();
                }
            } else {
                onClose();
            }
            return true;
        }
        // barrita de inicio
        if (app != null && in(x, y, (dx0 + dx1) / 2 - 24, dy1 - 9, (dx0 + dx1) / 2 + 24, dy1)) {
            goHome();
            return true;
        }
        if (app != null) {
            if (in(x, y, dx0, dy0, dx1, dy1)) {
                app.click(x, y, b);
            }
            return true;
        }
        if (llevo >= 0) {
            return true;
        }
        if (hayAviso()) {
            int[] r = avisoRect();
            if (in(x, y, r[0], r[1], r[2], r[3])) {
                ClientHooks.tap();
                String k = apps[tirada].key;
                tirada = -1;
                ficha(k);                       // para volver a bajarla
                return true;
            }
        }
        for (int i : Apps.instaladas()) {
            int[] r = iconRect(i);
            if (in(x, y, r[0], r[1], r[0] + r[2], r[1] + r[2])) {
                if (b == 1 && i != Apps.STORE) {
                    ClientHooks.tap();
                    ficha(apps[i].key);         // clic derecho: su ficha (cómo se usa, quitarla)
                    return true;
                }
                // se abre al soltar; si se mantiene el clic, se levanta para moverla o quitarla
                apretada = i;
                apretadaAt = System.currentTimeMillis();
                ratonX = apretoX = x;
                ratonY = apretoY = y;
                return true;
            }
        }
        int[] w = widgetRect();
        if (w[3] - w[1] >= 26 && in(x, y, w[0], w[1], w[2], w[3])) {
            Suena sn = suena();
            if (sn != null) {
                if (in(x, y, w[2] - 32, w[1], w[2] - 17, w[3])) {
                    sn.toggle();
                    ClientHooks.tap();
                } else if (in(x, y, w[2] - 17, w[1], w[2], w[3])) {
                    sn.next();
                    ClientHooks.tap();
                } else {
                    if (sn.pc) {
                        MusicApp.tab = 3;          // la pestaña PC
                    }
                    openApp("music");
                }
            } else {
                openApp("weather");
            }
            return true;
        }
        if (!in(x, y, px, py, px + pw, py + ph)) {
            onClose();
        }
        return true;
    }

    @Override
    protected boolean onRelease(double x, double y, int b) {
        arrastre = 0;
        if (llevo >= 0) {
            ratonX = x;
            ratonY = y;
            soltar(true);
            return true;
        }
        if (apretada >= 0) {
            int i = apretada;
            apretada = -1;
            if (app == null && !locked && !busy() && Apps.instalada(i)) {
                int[] r = iconRect(i);
                openApp(apps[i], r[0], r[1], r[2]);
            }
            return true;
        }
        if (app != null && !busy()) {
            app.release(x, y, b);
        }
        return superRelease(x, y, b);
    }

    @Override
    protected boolean onDrag(double x, double y, int b, double dx, double dy) {
        if (locked) {
            if (dy < -2) {
                unlock();
            }
            return true;
        }
        // deslizar hacia arriba desde la barrita: al inicio
        if (app != null && dy < -1.5 && y > dy1 - 16 && in(x, y, (dx0 + dx1) / 2 - 30, dy1 - 40, (dx0 + dx1) / 2 + 30, dy1 + 10) && !busy()) {
            goHome();
            return true;
        }
        if (app != null && !busy() && !hojita()) {
            return app.drag(x, y, dx, dy);
        }
        ratonX = x;
        ratonY = y;
        if (llevo >= 0) {
            return true;
        }
        if (apretada >= 0) {
            double mx = Math.abs(x - apretoX), my = Math.abs(y - apretoY);
            if (mx + my < 4) {
                return true;
            }
            if (my >= mx || paginas() < 2) {
                levantar(apretada);             // la jaló de una vez, sin esperar
                return true;
            }
            apretada = -1;                      // hacia un lado: está cambiando de página
        }
        if (app == null && !busy() && in(x, y, dx0, dy0, dx1, dy1)) {
            // deslizar a los lados: otra página de apps
            arrastre += dx;
            if (Math.abs(arrastre) > 26) {
                pasarPagina(arrastre < 0 ? 1 : -1);
                arrastre = 0;
            }
        }
        return true;
    }

    private double arrastre;

    @Override
    protected boolean onKeyUp(int key, int scan) {
        return Caminar.tecla(k -> esTecla(k, key, scan), false);
    }

    @Override
    protected boolean onScroll(double x, double y, double d) {
        if (app == null && !busy() && !locked) {
            apretada = -1;
            pasarPagina(d < 0 ? 1 : -1);
            return true;
        }
        if (hojita()) {
            return true;
        }
        return app != null && !busy() && app.scroll(x, y, d);
    }

    @Override
    protected boolean onKey(int key, int scan, int mods) {
        if (locked && key != 256) {
            if (!Caminar.tecla(k -> esTecla(k, key, scan), true)) {
                unlock();
            }
            return true;
        }
        if (key == 256 && Peligro.reciente()) { // te están pegando: se guarda de una vez
            onClose();
            return true;
        }
        if (hojita()) {
            if (!Caminar.tecla(k -> esTecla(k, key, scan), true) && System.currentTimeMillis() - hojitaAt > 350) {
                Apps.marcarVista(app.icon);
            }
            return true;
        }
        if (key == 256 && llevo >= 0) {     // soltarla donde estaba
            soltar(false);
            return true;
        }
        if (key == 256) { // escape
            if (box != null && box.isFocused()) {
                box.setFocused(false);
                return true;
            }
            if (app != null) {
                if (!app.back()) {
                    goHome();
                }
                return true;
            }
            onClose();
            return true;
        }
        if (box != null && box.isFocused()) {
            if (app != null && app.key(key)) {
                return true;
            }
            return superKey(key, scan, mods);
        }
        if (app != null && app.key(key)) {
            return true;
        }
        if (Caminar.tecla(k -> esTecla(k, key, scan), true)) {
            return true;
        }
        if (esTecla(net.minecraft.client.Minecraft.getInstance().options.keyTogglePerspective, key, scan)) {
            var o = net.minecraft.client.Minecraft.getInstance().options;      // F5: verte a ti mismo con el celular en la mano
            o.setCameraType(o.getCameraType().cycle());
            return true;
        }
        if (key == 259 && app != null) { // borrar = atrás
            if (!app.back()) {
                goHome();
            }
            return true;
        }
        //#if MC < 26.1
        // la tecla del celular lo guarda
        if (PhoneHud.OPEN.matches(key, scan)) {
            onClose();
            return true;
        }
        //#endif
        return superKey(key, scan, mods);
    }
}
