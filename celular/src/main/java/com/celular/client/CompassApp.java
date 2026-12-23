package com.celular.client;

import com.celular.plat.client.G;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Brújula y GPS: rosa de los vientos que gira contigo, tus coordenadas, y lugares guardados (tu casa, una mina...) con la distancia y
 * una flecha que apunta hacia ellos. También recuerda dónde moriste por última vez. Los lugares se guardan en la computadora, por
 * mundo o servidor ({@code .minecraft/celular/lugares.properties}).
 */
final class CompassApp extends App {
    static final class Place {
        String name;
        double x, y, z;
        String dim;

        Place(String name, double x, double y, double z, String dim) {
            this.name = name;
            this.x = x;
            this.y = y;
            this.z = z;
            this.dim = dim;
        }
    }

    private static final List<Place> places = new ArrayList<>();
    private static String loadedFor = "";
    private static Place death;
    private static boolean wasDead;
    /** Lugar al que apunta la flecha grande (null = solo norte). */
    private static Place target;
    private final Scroll scroll = new Scroll();
    private boolean naming;
    private Place confirmDelete;

    CompassApp(PhoneScreen s) {
        super(s, D.APP_COMPASS, "compass");
    }

    @Override
    int bg() {
        return 0xFF131110;
    }

    @Override
    boolean lightStatus() {
        return false;
    }

    // ------------------------------------------------------------------ guardar

    static String worldKey() {
        Minecraft mc = Minecraft.getInstance();
        try {
            if (mc.getSingleplayerServer() != null) {
                return "un:" + mc.getSingleplayerServer().getWorldData().getLevelName();
            }
            if (mc.getCurrentServer() != null) {
                return "sv:" + mc.getCurrentServer().ip;
            }
        } catch (Exception ignored) {
        }
        return "otro";
    }

    private static Path file() {
        return FMLPaths.GAMEDIR.get().resolve("celular").resolve("lugares.properties");
    }

    private static String dim() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return "";
        }
        String k = mc.level.dimension().toString();
        int a = k.lastIndexOf(" / "), b = k.lastIndexOf(']');
        return a >= 0 && b > a ? k.substring(a + 3, b) : k;
    }

    private static void load() {
        String key = worldKey();
        if (key.equals(loadedFor)) {
            return;
        }
        loadedFor = key;
        places.clear();
        death = null;
        target = null;
        Properties p = new Properties();
        if (Files.exists(file())) {
            try (Reader r = Files.newBufferedReader(file(), StandardCharsets.UTF_8)) {
                p.load(r);
            } catch (IOException ignored) {
            }
        }
        String prefix = key.replace(' ', '_').replace('=', '_').replace(':', '_') + ".";
        for (int i = 0; i < 200; i++) {
            String v = p.getProperty(prefix + i);
            if (v == null) {
                break;
            }
            Place pl = parse(v);
            if (pl != null) {
                places.add(pl);
            }
        }
        String d = p.getProperty(prefix + "muerte");
        death = d == null ? null : parse(d);
    }

    private static Place parse(String v) {
        String[] a = v.split("\\|", 5);
        if (a.length < 5) {
            return null;
        }
        try {
            return new Place(a[4], Double.parseDouble(a[0]), Double.parseDouble(a[1]), Double.parseDouble(a[2]), a[3]);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String str(Place p) {
        return Math.round(p.x) + "|" + Math.round(p.y) + "|" + Math.round(p.z) + "|" + p.dim + "|" + p.name;
    }

    private static void save() {
        Properties p = new Properties();
        if (Files.exists(file())) {
            try (Reader r = Files.newBufferedReader(file(), StandardCharsets.UTF_8)) {
                p.load(r);
            } catch (IOException ignored) {
            }
        }
        String prefix = loadedFor.replace(' ', '_').replace('=', '_').replace(':', '_') + ".";
        p.keySet().removeIf(k -> k.toString().startsWith(prefix));
        for (int i = 0; i < places.size(); i++) {
            p.setProperty(prefix + i, str(places.get(i)));
        }
        if (death != null) {
            p.setProperty(prefix + "muerte", str(death));
        }
        try {
            Files.createDirectories(file().getParent());
            try (Writer w = Files.newBufferedWriter(file(), StandardCharsets.UTF_8)) {
                p.store(w, "Lugares guardados del celular (por mundo)");
            }
        } catch (IOException ignored) {
        }
    }

    // ------------------------------------------------------------------ para otras apps (Mensajes y Mapa)

    /** La dimensión donde está el jugador (como se guarda en los lugares). */
    static String currentDim() {
        return dim();
    }

    /** Guarda un lugar (por ejemplo una ubicación que te mandaron por Mensajes) y la flecha grande apunta hacia él. */
    static void addPlace(String name, double x, double y, double z, String dimension) {
        load();
        Place p = new Place(name, x, y, z, dimension);
        places.add(p);
        target = p;
        save();
    }

    /** Los lugares guardados de esta dimensión (para dibujarlos en el mapa). */
    static List<Place> placesHere() {
        load();
        String d = dim();
        List<Place> out = new ArrayList<>();
        for (Place p : places) {
            if (p.dim.equals(d)) {
                out.add(p);
            }
        }
        return out;
    }

    /** Cada cuadro: si el jugador murió, recuerda dónde. */
    static void watchDeath() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        boolean dead = mc.player.isDeadOrDying();
        if (dead && !wasDead) {
            load();
            death = new Place("", mc.player.getX(), mc.player.getY(), mc.player.getZ(), dim());
            save();
        }
        wasDead = dead;
    }

    @Override
    void enter() {
        load();
        naming = false;
        confirmDelete = null;
        scroll.reset();
    }

    @Override
    void leave() {
        naming = false;
    }

    // ------------------------------------------------------------------ dibujo

    private static String dir8(float yaw) {
        String[] n = Component.translatable("celular.compass.dirs").getString().split(",");
        int i = Math.floorMod(Math.round(yaw / 45F), 8);
        return n.length == 8 ? n[i] : "?";
    }

    /** Ángulo (grados, 0 = de frente) hacia un lugar, según hacia dónde mira el jugador. */
    private static float bearing(Place p) {
        Minecraft mc = Minecraft.getInstance();
        double dx = p.x - mc.player.getX(), dz = p.z - mc.player.getZ();
        float to = (float) Math.toDegrees(Math.atan2(-dx, dz));
        return net.minecraft.util.Mth.wrapDegrees(to - mc.player.getYRot());
    }

    private static int dist(Place p) {
        Minecraft mc = Minecraft.getInstance();
        return (int) Math.round(Math.sqrt(Math.pow(p.x - mc.player.getX(), 2) + Math.pow(p.z - mc.player.getZ(), 2)));
    }

    private int roseR() {
        return Math.min(s.dw() / 2 - 14, (s.cy1 - s.cy0) / 5);
    }

    @Override
    void draw(G g, int mx, int my, float pt) {
        Font f = font();
        Minecraft mc = Minecraft.getInstance();
        g.fill(s.dx0, s.dy0, s.dx1, s.dy1, 0xFF131110);
        if (mc.player == null) {
            return;
        }
        load();
        int cx = (s.dx0 + s.dx1) / 2;
        float yaw = mc.player.getYRot();
        int r = roseR();
        int cy = s.cy0 + 14 + r;
        // rosa de los vientos (gira al revés de hacia donde miras)
        double rot = Math.toRadians(-yaw + 180);
        int gr = Math.floorMod(Math.round(-yaw + 180), 360);
        D.circle(g, cx, cy, r + 3, 0xFF262320);
        D.circle(g, cx, cy, r + 1.8F, 0xFF171514);
        Nitido.dibujo(g, "rosa:" + gr, cx - r, cy - r, 2 * r, 2 * r, 0xFFFFFFFF, d -> {
            d.translate(r, r);
            d.rotate(Math.toRadians(gr));
            for (int i = 0; i < 72; i++) {
                boolean mayor = i % 18 == 0;
                d.setStroke(new java.awt.BasicStroke(mayor ? 1.3F : 0.55F, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
                d.setColor(new java.awt.Color(i == 0 ? 0xFF453A : mayor ? 0xFFFFFF : i % 6 == 0 ? 0xC9C2B9 : 0x7D766E));
                d.draw(new java.awt.geom.Line2D.Float(0, -r + 1.5F, 0, -r + (mayor ? 7 : i % 6 == 0 ? 5.5F : 4)));
                d.rotate(Math.PI / 36);
            }
        });
        String[] card = Component.translatable("celular.compass.card").getString().split(",");
        for (int i = 0; i < Math.min(4, card.length); i++) {
            double a = rot + i * Math.PI / 2;
            D.fit(g, f, card[i], cx + (float) Math.sin(a) * (r - 13), cy - (float) Math.cos(a) * (r - 13) - 3.2F, 0.92F, 0.6F, 24, i == 0 ? 0xFFFF453A : 0xFFFFFFFF, false, true);
        }
        // flecha hacia el lugar elegido (o la aguja del norte)
        double aim = target != null ? Math.toRadians(bearing(target)) : rot;
        int col = target != null ? 0xFF30D158 : 0xFFFF453A;
        // aguja: la mitad de color apunta al destino y la otra es gris
        int ag = Math.floorMod((int) Math.round(Math.toDegrees(aim)), 360);
        float largo = r - 20;
        Nitido.dibujo(g, "aguja:" + ag + ":" + col, cx - r, cy - r, 2 * r, 2 * r, 0xFFFFFFFF, d -> {
            d.translate(r, r);
            d.rotate(Math.toRadians(ag));
            for (int m = 0; m < 2; m++) {
                java.awt.geom.Path2D.Float p = new java.awt.geom.Path2D.Float();
                p.moveTo(0, m == 0 ? -largo : largo);
                p.lineTo(3.4F, 0);
                p.lineTo(-3.4F, 0);
                p.closePath();
                d.setColor(new java.awt.Color(m == 0 ? col : 0xFFB9B1A8));
                d.fill(p);
            }
        });
        D.circle(g, cx, cy, 2.6F, 0xFFFFFFFF);
        D.circle(g, cx, cy, 1.1F, 0xFF171514);
        // rayita de "al frente"
        D.rr(g, cx - 0.9F, cy - r - 7, cx + 0.9F, cy - r - 1, 0.9F, 0xFFFFFFFF);
        int y = cy + r + 8;
        // hacia dónde miras y coordenadas
        String head = dir8(yaw) + "  " + Math.floorMod(Math.round(yaw + 180), 360) + "°";
        g.drawString(f, Component.literal(head).withStyle(ChatFormatting.BOLD), cx - f.width(head) / 2 - 2, y, 0xFFFFFFFF, false);
        y += 11;
        String xyz = "X " + (int) Math.floor(mc.player.getX()) + "  Y " + (int) Math.floor(mc.player.getY()) + "  Z " + (int) Math.floor(mc.player.getZ());
        small(g, xyz, cx - (int) (f.width(xyz) * 0.75F / 2), y, 0xFFB0B4BE, 0.75F);
        y += 10;
        if (target != null) {
            String t = D.cut(f, (target == death ? Component.translatable("celular.compass.death").getString() : target.name) + " · " + dist(target) + " m", s.dw() - 10);
            small(g, t, cx - (int) (f.width(t) * 0.75F / 2), y, 0xFF30D158, 0.75F);
        }
        y += 12;
        // botón guardar aquí
        int x0 = s.dx0 + 6, x1 = s.dx1 - 6;
        if (!naming) {
            button(g, x0, y, x1, y + 15, Component.translatable("celular.compass.save_here"), 0xFF0A84FF, mx, my);
        } else {
            D.rr(g, x0, y, x1, y + 15, 7, 0xFF2D2A27);
        }
        y += 19;
        // lista de lugares
        List<Place> list = new ArrayList<>();
        if (death != null) {
            list.add(death);
        }
        list.addAll(places);
        int rowH = 20, top = y, bottom = s.cy1 - 2;
        scroll.update(list.size() * rowH, bottom - top);
        g.scissor(s.dx0, top, s.dx1, bottom);
        if (list.isEmpty()) {
            centered(g, Component.translatable("celular.compass.empty"), top + 6, 0xFF9A948C, bottom);
        }
        for (int i = 0; i < list.size(); i++) {
            Place p = list.get(i);
            int ry = top + i * rowH - scroll.off();
            if (ry + rowH < top || ry > bottom) {
                continue;
            }
            boolean sel = p == target;
            D.rr(g, x0, ry, x1, ry + rowH - 2, 6, sel ? 0xFF1F3B2A : 0xFF1F1D1B);
            boolean isDeath = p == death;
            D.icon(g, isDeath ? D.SKULL : D.PIN, x0 + 4, ry + 4, 10, isDeath ? 0xFFFF453A : 0xFF0A84FF);
            String name = isDeath ? Component.translatable("celular.compass.death").getString() : p.name;
            boolean here = p.dim.equals(dim());
            g.drawString(f, D.cut(f, name, x1 - x0 - 50), x0 + 18, ry + 2, 0xFFFFFFFF, false);
            String info = here ? dist(p) + " m · " + Math.round(p.x) + ", " + Math.round(p.z) : Component.translatable("celular.compass.other_dim").getString();
            small(g, D.cut(f, info, (int) ((x1 - x0 - 50) / 0.65F)), x0 + 18, ry + 11, 0xFF9A948C, 0.65F);
            if (here) {
                // flechita hacia el lugar
                double a = Math.toRadians(bearing(p));
                D.arrow(g, x1 - 21, ry + 9, 5, a, sel ? 0xFF30D158 : 0xFFFFFFFF, 0);
            }
            boolean conf = confirmDelete == p;
            D.icon(g, D.TRASH, x1 - 12, ry + 4, 10, conf ? 0xFFFF453A : 0xFF6E6E73);
        }
        g.noScissor();
    }

    // ------------------------------------------------------------------ entrada

    private int saveY() {
        int r = roseR();
        return s.cy0 + 14 + r + r + 8 + 11 + 10 + 12;
    }

    @Override
    boolean click(double x, double y, int b) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return true;
        }
        int x0 = s.dx0 + 6, x1 = s.dx1 - 6;
        int sy = saveY();
        if (!naming && s.in(x, y, x0, sy, x1, sy + 15)) {
            ClientHooks.tap();
            naming = true;
            var box = s.box(x0 + 6, sy + 4, x1 - x0 - 30, 10, "celular.compass.name_hint", 24);
            box.setValue(Component.translatable("celular.compass.default_name", places.size() + 1).getString());
            return true;
        }
        List<Place> list = new ArrayList<>();
        if (death != null) {
            list.add(death);
        }
        list.addAll(places);
        int top = sy + 19, bottom = s.cy1 - 2;
        if (y >= top && y < bottom) {
            int i = (int) ((y - top + scroll.off()) / 20);
            if (i >= 0 && i < list.size()) {
                Place p = list.get(i);
                ClientHooks.tap();
                if (x >= x1 - 14) {
                    if (confirmDelete == p) {
                        if (p == death) {
                            death = null;
                        } else {
                            places.remove(p);
                        }
                        if (target == p) {
                            target = null;
                        }
                        confirmDelete = null;
                        save();
                    } else {
                        confirmDelete = p;
                    }
                } else {
                    target = target == p ? null : p;
                    confirmDelete = null;
                }
            }
        }
        return true;
    }

    @Override
    boolean key(int key) {
        if (naming && (key == 257 || key == 335)) {          // Enter: guardar
            Minecraft mc = Minecraft.getInstance();
            String name = s.boxValue().trim();
            if (name.isEmpty()) {
                name = Component.translatable("celular.compass.default_name", places.size() + 1).getString();
            }
            Place p = new Place(name, mc.player.getX(), mc.player.getY(), mc.player.getZ(), dim());
            places.add(p);
            target = p;
            save();
            naming = false;
            s.removeBox();
            ClientHooks.play(com.celular.CelularReg.LIKE.get(), 1.2F, 0.5F);
            return true;
        }
        return false;
    }

    @Override
    boolean scroll(double x, double y, double d) {
        scroll.wheel(d);
        return true;
    }

    @Override
    boolean drag(double x, double y, double dx, double dy) {
        scroll.drag(dy);
        return true;
    }

    @Override
    boolean back() {
        if (naming) {
            naming = false;
            s.removeBox();
            return true;
        }
        return false;
    }
}
