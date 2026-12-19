package com.celular.tienda;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Polygon;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Random;
import java.util.UUID;

/**
 * Tiendas de ejemplo para Shopcraft ({@code /celular tiendas ejemplo}): sirven para ver la app sin amigos conectados y para la prueba
 * automática. Las fotos se dibujan aquí mismo (degradados y dibujitos de píxeles): no usan texturas de Minecraft.
 */
final class Ejemplos {
    record Demo(UUID owner, String ownerName, String title, String slogan, String desc, String guide, int cat, int color, boolean open,
                int dx, int dz, String[][] products, String[][] reviews) {
    }

    private static UUID id(String n) {
        return UUID.nameUUIDFromBytes(("shopcraft-demo-" + n).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    static final Demo[] DEMOS = {
            new Demo(id("herreria"), "Odette", "Herrería del Yunque", "Armas y herramientas forjadas a mano",
                    "Forjo cada pieza en mi yunque. Si traes tus materiales te hago descuento.\n\nTambién reparo herramientas viejas.",
                    "Sigue el camino de piedra hacia el norte desde el spawn. Es la casa con chimenea de ladrillo.\nAbierto de día.", 3, 1, true, 40, -25,
                    new String[][]{{"minecraft:iron_sword", "1", "minecraft:emerald", "4"}, {"minecraft:iron_pickaxe", "1", "minecraft:emerald", "5"},
                            {"minecraft:shield", "1", "minecraft:emerald", "3", "Con escudo de armas"},
                            {"minecraft:diamond_sword", "1", "minecraft:diamond", "3", "Solo bajo pedido"},
                            {"minecraft:bow", "1", "minecraft:string", "12"}, {"minecraft:arrow", "32", "minecraft:feather", "16"},
                            {"minecraft:anvil", "1", "minecraft:emerald", "12", "", "agotado"}, {"minecraft:shears", "1", "minecraft:wheat", "20"}},
                    new String[][]{{"Leo_Mine", "5", "La espada me duró un montón. Muy recomendada."}, {"Kira", "4", "Buenos precios, a veces tarda."},
                            {"Toño", "5", "Me reparó el pico gratis!"}}),
            new Demo(id("panaderia"), "PanchoBread", "Panadería La Espiga", "Pan recién horneado todos los días",
                    "Pan, pasteles y galletas hechos con trigo de mi granja. Pedidos grandes para fiestas.",
                    "Junto al río, en la aldea del este. Busca el letrero con una espiga.", 2, 2, true, -30, 18,
                    new String[][]{{"minecraft:bread", "8", "minecraft:emerald", "1"}, {"minecraft:cake", "1", "minecraft:emerald", "3", "Para cumpleaños"},
                            {"minecraft:cookie", "16", "minecraft:emerald", "1"}, {"minecraft:pumpkin_pie", "4", "minecraft:emerald", "2"},
                            {"minecraft:golden_carrot", "8", "minecraft:gold_ingot", "3"}, {"minecraft:wheat", "64", "minecraft:coal", "8"}},
                    new String[][]{{"Odette", "5", "El pastel estaba buenísimo."}, {"Kira", "5", "Siempre tiene pan."}}),
            new Demo(id("mina"), "MineraMax", "Minas del Norte", "Bloques y minerales al mayoreo",
                    "Vendo piedra, madera y minerales por montones. Si necesitas algo raro, pregúntame.",
                    "Cueva grande al pie de la montaña nevada. Hay antorchas en la entrada.", 1, 4, true, 75, 60,
                    new String[][]{{"minecraft:cobblestone", "64", "minecraft:emerald", "1"}, {"minecraft:oak_log", "32", "minecraft:emerald", "2"},
                            {"minecraft:iron_ingot", "16", "minecraft:diamond", "1"}, {"minecraft:coal", "32", "minecraft:emerald", "1"},
                            {"minecraft:deepslate_bricks", "64", "minecraft:emerald", "3"}, {"minecraft:glass", "32", "minecraft:sand", "48"},
                            {"minecraft:obsidian", "8", "minecraft:diamond", "2", "", "agotado"}},
                    new String[][]{{"Toño", "4", "Buen precio por la piedra."}}),
            new Demo(id("encantos"), "Luna_Craft", "Encantos de Luna", "Libros, pociones y magia",
                    "Encantamientos y pociones. Puedo encantar tu armadura si me traes los niveles.",
                    "Torre morada en el bosque oscuro. Cuidado con los creepers en la noche.", 5, 5, false, -60, -50,
                    new String[][]{{"minecraft:experience_bottle", "8", "minecraft:diamond", "1"},
                            {"minecraft:enchanted_book", "1", "minecraft:emerald", "10", "Protección IV"},
                            {"minecraft:golden_apple", "1", "minecraft:gold_ingot", "8"}, {"minecraft:ender_pearl", "4", "minecraft:emerald", "6"},
                            {"minecraft:glowstone_dust", "16", "minecraft:emerald", "2"}},
                    new String[][]{{"Leo_Mine", "3", "Cierra muy seguido."}, {"Odette", "5", "Mi armadura quedó brutal."}}),
            new Demo(id("flores"), "Kira", "Jardín de Kira", "Flores, plantas y decoración",
                    "Todo para que tu casa se vea bonita: flores, macetas, faroles y alfombras.", "En la colina de flores al sur del spawn.", 8, 3, true,
                    12, 85,
                    new String[][]{{"minecraft:poppy", "16", "minecraft:emerald", "1"}, {"minecraft:flower_pot", "4", "minecraft:emerald", "1"},
                            {"minecraft:lantern", "4", "minecraft:emerald", "2"}, {"minecraft:white_carpet", "16", "minecraft:emerald", "1"},
                            {"minecraft:azalea", "2", "minecraft:bone_meal", "16"}},
                    new String[][]{}),
    };

    private Ejemplos() {
    }

    /** Colores de las tiendas (iguales a los de la app). */
    static final int[] COLORS = {0x0A84FF, 0xFF9F0A, 0xE0A458, 0xFF375F, 0x8E8E93, 0xBF5AF2, 0x30D158, 0x64D2FF};

    // ------------------------------------------------------------------ dibujitos de píxeles (12 × 12)

    private static final String[][] ICONS = {
            {       // espada
                    "..........WW", ".........WSW", "........WSW.", ".......WSW..", "..B...WSW...", "...B.WSW....", "....BSW.....", "....BB......",
                    "...H.BB.....", "..H...B.....", ".H..........", "............"},
            {       // pan
                    "............", "............", "...DDDDDD...", "..DLLLLLLD..", ".DLDLLDLLLD.", ".DLLLDLLDLD.", ".DLLLLLLLLD.", "..DDDDDDDD..",
                    "............", "............", "............", "............"},
            {       // pico
                    "............", "..SSSSSS....", ".S......S...", "S....H...S..", ".....H....S.", "......H.....", ".......H....", "........H...",
                    ".........H..", "..........H.", "............", "............"},
            {       // gema
                    "............", "....WWWW....", "...WGGGGW...", "..WGGWGGGW..", ".WGGGGGGGGW.", "..WGGGGGGW..", "...WGGGGW...", "....WGGW....",
                    ".....WW.....", "............", "............", "............"},
            {       // flor
                    "............", "....RR......", "...RYYR.....", "....RR......", ".....G......", ".....G..G...", "...G.G.G....", "....GGG.....",
                    ".....G......", "...DDDDD....", "...DDDDD....", "............"},
    };

    private static Color pix(char c, int theme) {
        return switch (c) {
            case 'W' -> new Color(0xF4F4F8);
            case 'S' -> new Color(0xB8C2CC);
            case 'B' -> new Color(0x8A5A2B);
            case 'H' -> new Color(0x6B4423);
            case 'D' -> new Color(0x8C5A2E);
            case 'L' -> new Color(0xE8B86A);
            case 'G' -> new Color(theme);
            case 'R' -> new Color(0xFF375F);
            case 'Y' -> new Color(0xFFD60A);
            default -> null;
        };
    }

    private static int iconFor(int k) {
        return new int[]{0, 1, 2, 3, 4}[k % 5];
    }

    private static void icon(Graphics2D g, int which, int theme, int x, int y, int px) {
        String[] rows = ICONS[which];
        for (int r = 0; r < rows.length; r++) {
            for (int c = 0; c < rows[r].length(); c++) {
                Color col = pix(rows[r].charAt(c), theme);
                if (col != null) {
                    g.setColor(new Color(0, 0, 0, 60));
                    g.fillRect(x + c * px + px / 3, y + r * px + px / 3, px, px);
                    g.setColor(col);
                    g.fillRect(x + c * px, y + r * px, px, px);
                }
            }
        }
    }

    private static Color shade(int rgb, float f) {
        Color c = new Color(rgb);
        return new Color(Math.min(255, (int) (c.getRed() * f)), Math.min(255, (int) (c.getGreen() * f)), Math.min(255, (int) (c.getBlue() * f)));
    }

    private static BufferedImage canvas() {
        return new BufferedImage(288, 288, BufferedImage.TYPE_INT_RGB);
    }

    private static Graphics2D gfx(BufferedImage img) {
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        return g;
    }

    /** Logo: círculo del color de la tienda con su dibujito. */
    static byte[] logo(int k) {
        int theme = COLORS[DEMOS[k].color()];
        BufferedImage img = canvas();
        Graphics2D g = gfx(img);
        g.setPaint(new GradientPaint(0, 0, shade(theme, 1.15F), 288, 288, shade(theme, 0.55F)));
        g.fillRect(0, 0, 288, 288);
        g.setColor(new Color(255, 255, 255, 40));
        g.fill(new Ellipse2D.Double(24, 24, 240, 240));
        icon(g, iconFor(k), 0xFFFFFF, 48, 48, 16);
        g.dispose();
        return jpeg(img);
    }

    /** Portada: el local de la tienda con su toldo de rayas, de día. */
    static byte[] cover(int k) {
        int theme = COLORS[DEMOS[k].color()];
        BufferedImage img = canvas();
        Graphics2D g = gfx(img);
        g.setPaint(new GradientPaint(0, 0, new Color(0x7EC8F5), 0, 190, new Color(0xD9F0FF)));
        g.fillRect(0, 0, 288, 288);
        Random r = new Random(k * 31L + 7);
        g.setColor(new Color(255, 255, 255, 200));
        for (int i = 0; i < 4; i++) {
            int cx = r.nextInt(288), cy = 20 + r.nextInt(70);
            g.fill(new RoundRectangle2D.Double(cx, cy, 60 + r.nextInt(40), 14, 14, 14));
        }
        // colinas
        g.setColor(new Color(0x6DBF4B));
        // (con Polygon y no con Path2D: el convertidor de versiones cambia los nombres de "mover" de las entidades)
        Polygon hill = new Polygon();
        for (int x = 0; x <= 288; x += 8) {
            hill.addPoint(x, (int) Math.round(190 + 10 * Math.sin(x / 40.0 + k)));
        }
        hill.addPoint(288, 288);
        hill.addPoint(0, 288);
        g.fill(hill);
        g.setColor(new Color(0x5AA63C));
        g.fillRect(0, 238, 288, 50);
        // el local
        g.setColor(new Color(0xC9A27A));
        g.fillRect(60, 110, 168, 120);
        g.setColor(new Color(0x9B7653));
        for (int y = 118; y < 230; y += 14) {
            g.fillRect(60, y, 168, 2);
        }
        g.setColor(new Color(0x6B4A2E));
        g.fillRect(124, 165, 40, 65);
        g.setColor(new Color(0xBFE6FF));
        g.fillRect(76, 165, 36, 30);
        g.fillRect(176, 165, 36, 30);
        // toldo de rayas
        for (int i = 0; i < 8; i++) {
            g.setColor(i % 2 == 0 ? new Color(theme) : Color.WHITE);
            Polygon s = new Polygon();
            int a = 52 + i * 23;
            s.addPoint(a, 132);
            s.addPoint(a + 23, 132);
            s.addPoint(a + 23, 152);
            for (int j = 1; j < 8; j++) {
                double t = j / 8.0;
                s.addPoint((int) Math.round(a + 23 - 23 * t), (int) Math.round(152 + 10 * Math.sin(Math.PI * t)));
            }
            s.addPoint(a, 152);
            g.fill(s);
        }
        // letrero con el dibujito
        g.setColor(shade(theme, 0.6F));
        g.fill(new RoundRectangle2D.Double(104, 78, 80, 44, 10, 10));
        icon(g, iconFor(k), 0xFFFFFF, 126, 82, 3);
        g.dispose();
        return jpeg(img);
    }

    /** Fotos de la galería: el producto grande sobre un fondo distinto cada una. */
    static byte[] gallery(int k, int i) {
        int theme = COLORS[DEMOS[k].color()];
        BufferedImage img = canvas();
        Graphics2D g = gfx(img);
        int[] bgs = {0x2B2D42, 0xF2E9E4, 0x1B4332};
        g.setPaint(new GradientPaint(0, 0, new Color(bgs[i % 3]), 288, 288, shade(bgs[i % 3], 0.6F)));
        g.fillRect(0, 0, 288, 288);
        g.setColor(new Color(theme));
        g.fill(new Ellipse2D.Double(40, 40, 208, 208));
        g.setColor(new Color(255, 255, 255, 50));
        g.fill(new Ellipse2D.Double(60, 52, 120, 60));
        icon(g, (iconFor(k) + i) % ICONS.length, 0xFFFFFF, 72, 72, 12);
        g.dispose();
        return jpeg(img);
    }

    static byte[] jpeg(BufferedImage img) {
        try {
            ImageWriter w = ImageIO.getImageWritersByFormatName("jpg").next();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (MemoryCacheImageOutputStream ios = new MemoryCacheImageOutputStream(out)) {
                w.setOutput(ios);
                ImageWriteParam p = w.getDefaultWriteParam();
                p.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                p.setCompressionQuality(0.85F);
                w.write(null, new IIOImage(img, null, null), p);
            }
            w.dispose();
            return out.toByteArray();
        } catch (Exception e) {
            return new byte[0];
        }
    }
}
