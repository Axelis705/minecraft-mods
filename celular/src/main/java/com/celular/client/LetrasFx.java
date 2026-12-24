package com.celular.client;

import com.celular.plat.Ids;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lo que le pasa al mundo cuando sale una línea ({@link LetrasMundo}): el piso se agrieta y saltan terrones, el tronco se abre como una
 * puerta, la piedra se rompe en pedazos y de las letras escurren lava o agua. Nada de esto cambia el mundo ni guarda partículas: cada
 * cuadro se calcula con el segundo de la canción, así que se ve igual con pocos o muchos cuadros por segundo.
 */
final class LetrasFx {
    /** Cuánto antes de la línea empieza a abrirse el lugar, y cuánto tarda en cerrarse después. */
    static final double ANTES = 0.75, DESPUES = 1.15;
    private static final ResourceLocation GRIETA = tex("grieta"), GRIETA_LUZ = tex("grieta_luz"), HUECO = tex("hueco"), LAVA = tex("colada_lava"), AGUA = tex("colada_agua"),
            GOTA = tex("gota"), ARO = tex("aro"), HOJA = tex("hoja");
    private static final Vec3 Y = new Vec3(0, 1, 0);
    /** Para la prueba: cuántos cuadritos se dibujaron en el último cuadro. */
    static int ultimos;

    private LetrasFx() {
    }

    private static ResourceLocation tex(String n) {
        return Ids.mod("textures/misc/letras/" + n + ".png");
    }

    // ================================================================== de qué se ve el bloque

    private static final Map<BlockState, ResourceLocation> TEX = new HashMap<>();

    static void olvidar() {
        TEX.clear();
    }

    /** La imagen del bloque (la de su lado, si tiene varias); si no se encuentra, tierra o piedra. */
    static ResourceLocation textura(BlockState b) {
        return TEX.computeIfAbsent(b, k -> {
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(k.getBlock());
            String p = id.getPath();
            switch (p) {
                case "grass_block", "podzol", "mycelium", "dirt_path", "farmland" -> {
                    return Ids.rl("minecraft", "textures/block/dirt.png");
                }
                case "snow_block" -> p = "snow";
                default -> {
                }
            }
            String s = p.replace("_slab", "").replace("_stairs", "").replace("_wall", "").replace("_wood", "_log").replace("_hyphae", "_stem");
            for (String q : new String[]{p, s, s + "s", s + "_planks", p + "_side", s + "_side", p + "_top", s + "_top"}) {
                ResourceLocation rl = Ids.rl(id.getNamespace(), "textures/block/" + q + ".png");
                var rm = Minecraft.getInstance().getResourceManager();
                // las animadas (magma...) traen todos sus cuadros en una sola imagen: no sirven
                if (rm.getResource(rl).isPresent() && rm.getResource(Ids.rl(id.getNamespace(), rl.getPath() + ".mcmeta")).isEmpty()) {
                    return rl;
                }
            }
            return Ids.rl("minecraft", "textures/block/" + (k.is(net.minecraft.tags.BlockTags.LOGS) ? "oak_log" : k.is(net.minecraft.tags.BlockTags.DIRT) ? "dirt" : "stone") + ".png");
        });
    }

    /** La luz del mundo en ese punto, como la usan los modelos (bloque y cielo). */
    static int luz(Vec3 p) {
        BlockPos b = BlockPos.containing(p);
        var l = Minecraft.getInstance().level;
        return l == null ? 0xF000F0 : l.getBrightness(LightLayer.BLOCK, b) << 4 | l.getBrightness(LightLayer.SKY, b) << 20;
    }

    // ================================================================== poner cuadritos

    private static LetrasMundo.Lote lote(List<LetrasMundo.Lote> out, ResourceLocation t, int tipo, int luz) {
        for (LetrasMundo.Lote l : out) {
            if (l.tex.equals(t) && l.tipo == tipo && l.luz == luz && !l.encima) {
                return l;
            }
        }
        LetrasMundo.Lote l = new LetrasMundo.Lote();
        l.tex = t;
        l.tipo = tipo;
        l.luz = luz;
        out.add(l);
        return l;
    }

    /** Un cuadrito: centro, medio ancho y medio alto (como vectores), qué parte de la imagen y su color. */
    private static void cuadro(LetrasMundo.Lote l, Vec3 base, Vec3 c, Vec3 r, Vec3 u, Vec3 nor, float u0, float v0, float u1, float v1, int color, double alfa) {
        if (alfa < 0.03) {
            return;
        }
        l.crece();
        int o = l.n * 20, q = Math.round((float) Mth.clamp(alfa, 0, 1) * 255) << 24 | color & 0xFFFFFF;
        for (int k = 0; k < 4; k++) {
            double a = k == 0 || k == 3 ? -1 : 1, b = k < 2 ? -1 : 1;
            l.v[o++] = (float) (c.x - base.x + r.x * a + u.x * b);
            l.v[o++] = (float) (c.y - base.y + r.y * a + u.y * b);
            l.v[o++] = (float) (c.z - base.z + r.z * a + u.z * b);
            l.v[o++] = a < 0 ? u0 : u1;
            l.v[o++] = b < 0 ? v1 : v0;
            l.c[l.n * 4 + k] = q;
        }
        l.nor[l.n * 3] = (float) nor.x;
        l.nor[l.n * 3 + 1] = (float) nor.y;
        l.nor[l.n * 3 + 2] = (float) nor.z;
        l.n++;
        l.lejos = Math.max(l.lejos, c.distanceToSqr(LetrasHud.cam));
        ultimos++;
    }

    /** Una caja (r, u, f: medio ancho, medio alto y medio fondo). La orilla usa una tirita de la misma imagen. */
    private static void caja(LetrasMundo.Lote l, Vec3 base, Vec3 c, Vec3 r, Vec3 u, Vec3 f, float u0, float v0, float u1, float v1, int color) {
        Vec3 nr = r.normalize(), nu = u.normalize(), nf = f.normalize();
        float fino = (float) Math.min(1, f.length() / Math.max(1e-4, r.length())) * (u1 - u0), finv = (float) Math.min(1, f.length() / Math.max(1e-4, u.length())) * (v1 - v0);
        cuadro(l, base, c.add(f), r, u, nf, u0, v0, u1, v1, color, 1);
        cuadro(l, base, c.subtract(f), r.scale(-1), u, nf.scale(-1), u0, v0, u1, v1, color, 1);
        cuadro(l, base, c.add(r), f.scale(-1), u, nr, u0, v0, u0 + fino, v1, color, 1);
        cuadro(l, base, c.subtract(r), f, u, nr.scale(-1), u0, v0, u0 + fino, v1, color, 1);
        cuadro(l, base, c.add(u), r, f.scale(-1), nu, u0, v0, u1, v0 + finv, color, 1);
        cuadro(l, base, c.subtract(u), r, f, nu.scale(-1), u0, v0, u1, v0 + finv, color, 1);
    }

    /** Los aros son luz que se suma (sin tapar el agua, que se dibuja después): lo tenue va en el color. */
    private static int fuerza(int color, double k) {
        k = Mth.clamp(k, 0, 1);
        return (int) ((color >> 16 & 255) * k) << 16 | (int) ((color >> 8 & 255) * k) << 8 | (int) ((color & 255) * k);
    }

    /** Un número entre 0 y 1 que siempre es el mismo para la misma semilla. */
    private static double az(int s, int k) {
        int h = s * 374761393 + k * 668265263;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65535.0;
    }

    static double suave(double x) {
        x = Mth.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    /** Gira un vector alrededor de otro (unitario). */
    private static Vec3 gira(Vec3 v, Vec3 eje, double a) {
        double c = Math.cos(a), s = Math.sin(a);
        return v.scale(c).add(eje.cross(v).scale(s)).add(eje.scale(eje.dot(v) * (1 - c)));
    }

    // ================================================================== el director

    /**
     * Todo lo de una línea. {@code edad}: segundos desde que empezó (negativo: todavía no); {@code vida}: segundos desde que terminó;
     * {@code ido}: 1 si las letras ya se fueron volando conmigo; {@code anchos}: ancho de cada palabra en alturas de letra.
     */
    static void dibujar(LetrasMundo.Escena e, double[] anchos, double edad, double vida, double ido, int hue, Vec3 base, List<LetrasMundo.Lote> out) {
        int n = e.pos.length;
        if (n == 0 || vida > DESPUES || e.tam <= 0) {
            return;
        }
        double cierra = Math.max(suave((vida - 0.25) / 0.6), suave(ido * 1.4));
        if (e.tipo == LetrasMundo.CERRO) {
            terrones(e, anchos, edad, base, out, e.pos[n - 1].y - e.tam * 0.55, 3);
            return;
        }
        switch (e.estilo) {
            case LetrasMundo.SUELO -> {
                grieta(e, anchos, suave((edad + 0.7) / 0.6) * (1 - cierra), hue, base, out);
                terrones(e, anchos, edad, base, out, e.piso, 4);
            }
            case LetrasMundo.MADERA -> puerta(e, edad, suave((edad + 0.65) / 0.55) * (1 - cierra), hue, base, out);
            case LetrasMundo.TALLADA -> losa(e, anchos, edad, base, out);
            case LetrasMundo.PINTADA -> terrones(e, anchos, edad, base, out, -1e9, 5);
            case LetrasMundo.LAVA, LetrasMundo.AGUA -> escurre(e, anchos, edad, vida, 1 - suave(vida / 0.5), 1 - suave(ido * 2), base, out);
            default -> {
            }
        }
    }

    // ------------------------------------------------------------------ el suelo

    private static void grieta(LetrasMundo.Escena e, double[] anchos, double abre, int hue, Vec3 base, List<LetrasMundo.Lote> out) {
        if (!e.plano || abre < 0.02) {
            return;
        }
        // de la primera a la última palabra del renglón más ancho
        double x0 = 1e9, x1 = -1e9;
        Vec3 r = e.r[0], c0 = e.pos[0];
        for (int j = 0; j < e.pos.length; j++) {
            double x = e.pos[j].subtract(c0).dot(r);
            x0 = Math.min(x0, x - anchos[j] * e.tam / 2);
            x1 = Math.max(x1, x + anchos[j] * e.tam / 2);
        }
        Vec3 f = r.cross(Y), c = c0.add(r.scale((x0 + x1) / 2));
        c = new Vec3(c.x, e.piso + 0.012, c.z);
        Vec3 rr = r.scale(((x1 - x0) / 2 + e.tam * 0.5) * (0.55 + 0.45 * abre)), ff = f.scale(e.tam * 1.35 * abre);
        cuadro(lote(out, GRIETA, 2, 0), base, c, rr, ff, Y, 0, 0, 1, 1, 0x140B08, 0.96);
        cuadro(lote(out, GRIETA_LUZ, 2, 0), base, c.add(0, 0.008, 0), rr, ff, Y, 0, 0, 1, 1, D.mix(D.hsv(hue, 0.6F, 1F), 0xFFFFB04A, 0.8F), 0.85 * abre);
    }

    /** Terrones (o pedazos de piedra) que saltan de donde sale cada palabra, caen, rebotan y se van haciendo chiquitos. En las copas de los árboles, hojas. */
    private static void terrones(LetrasMundo.Escena e, double[] anchos, double edad, Vec3 base, List<LetrasMundo.Lote> out, double piso, int por) {
        if (e.bloque == null || edad < -0.45 || edad > 2.3) {
            return;
        }
        boolean hojas = e.bloque.is(net.minecraft.tags.BlockTags.LEAVES);
        LetrasMundo.Lote l = lote(out, hojas ? HOJA : textura(e.bloque), 1, e.luz);
        double g = 13 * Math.sqrt(e.tam), t = e.tam;
        Vec3 frente = e.nor != null ? e.nor : e.r[0].cross(Y).scale(-1);
        if (e.nor == null && frente.dot(LetrasHud.cam.subtract(e.pos[0])) < 0) {
            frente = frente.scale(-1);
        }
        int total = Math.min(48, e.pos.length * por + 8);
        for (int k = 0; k < total; k++) {
            int s = e.semilla + k * 31, j = k % e.pos.length;
            // los primeros, chiquitos, brincan antes de que se abra; los demás, cuando sale su palabra
            boolean aviso = k >= total - 8;
            double nace = aviso ? -0.45 + 0.4 * az(s, 1) : j * 0.045 + 0.02 + 0.28 * az(s, 1), q = edad - nace, vive = aviso ? 0.7 : hojas ? 1.9 : 1.15 + 0.4 * az(s, 2);
            if (q < 0 || q > vive) {
                continue;
            }
            double lado = (az(s, 3) - 0.5) * anchos[j] * t, sx = (az(s, 4) - 0.5) * 2.6 * t, sf = (e.nor != null ? 0.8 + 1.8 * az(s, 5) : (az(s, 5) - 0.35) * 2.2) * t,
                    vy = (aviso ? 1.6 : e.nor != null ? 1.2 : 3.4 + 2.4 * az(s, 6)) * Math.sqrt(t), tam = t * (aviso ? 0.05 : 0.07 + 0.09 * az(s, 7));
            double y0 = piso > -1e8 ? piso : e.pos[j].y + (az(s, 8) - 0.5) * 0.7 * t;
            Vec3 p;
            double giro = q * (3 + 6 * az(s, 9)), y;
            if (hojas) {
                y = y0 + vy * 0.55 * Math.min(q, 0.45) - Math.max(0, q - 0.45) * 0.75 * t;
                p = new Vec3(e.pos[j].x, y, e.pos[j].z).add(e.r[j].scale(lado + sx * 0.5 * q + 0.22 * t * Math.sin(q * 5 + k))).add(frente.scale(sf * 0.5 * q));
            } else {
                y = y0 + vy * q - g * q * q / 2;
                if (piso > -1e8 && y < piso + tam) {
                    double cae = (vy + Math.sqrt(vy * vy)) / g, b = Math.max(0, q - cae), vb = vy * 0.32;
                    y = piso + tam + Math.max(0, vb * b - g * b * b / 2);     // un rebotito y se queda en el suelo
                    giro = Math.min(giro, cae * (3 + 6 * az(s, 9)));
                    q = Math.min(q, cae + 0.15);
                }
                p = new Vec3(e.pos[j].x, y, e.pos[j].z).add(e.r[j].scale(lado + sx * q)).add(frente.scale(0.05 + sf * q));
            }
            double k2 = tam * (1 - suave((edad - nace - vive + 0.3) / 0.3));
            Vec3 eje = new Vec3(az(s, 10) - 0.5, az(s, 11) - 0.5, az(s, 12) - 0.5).normalize(), a = gira(e.r[j], eje, giro), b = gira(Y, eje, giro);
            if (hojas) {
                cuadro(l, base, p, a.scale(k2 * 1.5), b.scale(k2 * 1.5), a.cross(b), 0, 0, 1, 1, e.tinte, 1);
            } else {
                float u = (float) (az(s, 13) * 0.7), v = (float) (az(s, 14) * 0.7);
                caja(l, base, p, a.scale(k2), b.scale(k2), a.cross(b).scale(k2), u, v, u + 0.3F, v + 0.3F, 0xFFFFFF);
            }
        }
    }

    // ------------------------------------------------------------------ el árbol

    /** La corteza se abre como una puerta de dos hojas y adentro hay luz. */
    private static void puerta(LetrasMundo.Escena e, double edad, double abre, int hue, Vec3 base, List<LetrasMundo.Lote> out) {
        if (abre < 0.01) {
            return;
        }
        Vec3 nor = e.nor, r = Y.cross(nor), c = e.hueco;
        // antes de abrirse, tiembla
        double tiembla = edad < 0 ? 0.012 * Math.sin(edad * 70) * suave((edad + 0.75) / 0.2) : 0;
        cuadro(lote(out, HUECO, 2, 0), base, c.add(nor.scale(0.012)), r.scale(0.4), Y.scale(0.99), nor, 0, 0, 1, 1, 0xFFFFFF, 1);
        LetrasMundo.Lote l = lote(out, textura(e.bloque), 1, e.luz);
        double a = abre * Math.toRadians(118);
        for (int s = -1; s <= 1; s += 2) {
            Vec3 bisagra = c.add(r.scale(s * 0.4 + tiembla)).add(nor.scale(0.035)), va = r.scale(-s * Math.cos(a)).add(nor.scale(Math.sin(a))), afuera = nor.scale(Math.cos(a)).add(r.scale(s * Math.sin(a)));
            for (int y = 0; y < 2; y++) {
                Vec3 m = bisagra.add(va.scale(0.2)).add(0, y - 0.5, 0);
                // la imagen de la corteza queda pareja con la del tronco cuando está cerrada
                float u0 = s < 0 ? 0.1F : 0.9F, u1 = 0.5F;
                caja(l, base, m, va.scale(0.2), Y.scale(0.5), afuera.scale(0.028), u0, 0, u1, 1, 0xFFFFFF);
            }
        }
        // luz que se escapa y astillas
        double brillo = abre * (0.75 + 0.12 * Math.sin(edad * 7));
        cuadro(lote(out, GRIETA_LUZ, 2, 0), base, c.add(nor.scale(0.09)), Y.scale(1.5), r.scale(1.1 * abre), nor, 0, 0, 1, 1, D.mix(0xFFFFB450, D.hsv(hue, 0.5F, 1F), 0.25F), 0.4 * brillo);
        for (int k = 0; k < 14; k++) {
            int s = e.semilla + k * 17;
            double q = edad + 0.6 - 0.35 * az(s, 1), vive = 0.8 + 0.3 * az(s, 2);
            if (q < 0 || q > vive) {
                continue;
            }
            Vec3 p = c.add(r.scale((az(s, 3) - 0.5) * 0.8 + (az(s, 4) - 0.5) * 2.4 * q)).add(nor.scale(0.1 + (0.8 + 1.6 * az(s, 5)) * q))
                    .add(0, (az(s, 6) - 0.5) * 1.6 + (0.8 + 1.4 * az(s, 7)) * q - 5 * q * q, 0);
            Vec3 eje = new Vec3(az(s, 8) - 0.5, az(s, 9) - 0.5, az(s, 10) - 0.5).normalize(), x = gira(r, eje, q * 9), y = gira(Y, eje, q * 9);
            double z = 1 - suave((q - vive + 0.25) / 0.25);
            caja(l, base, p, x.scale(0.028 * z), y.scale((0.08 + 0.09 * az(s, 11)) * z), x.cross(y).scale(0.02 * z), 0.2F, 0.1F, 0.32F, 0.6F, 0xFFFFFF);
        }
    }

    // ------------------------------------------------------------------ la piedra

    /** Delante de cada palabra la pared se cuartea, tiembla y se cae a pedazos. */
    private static void losa(LetrasMundo.Escena e, double[] anchos, double edad, Vec3 base, List<LetrasMundo.Lote> out) {
        if (edad < -0.5 || edad > 2.2) {
            return;
        }
        LetrasMundo.Lote l = lote(out, textura(e.bloque), 1, e.luz);
        Vec3 nor = e.nor;
        double total = 0;
        for (double a : anchos) {
            total += a;
        }
        // que no pasen de unos 90 pedazos
        double q = Math.max(0.34, Math.sqrt(total * 1.05 / 90)), lado = q * e.tam;
        int k = 0;
        for (int j = 0; j < e.pos.length; j++) {
            int nx = Math.max(1, (int) Math.round(anchos[j] / q)), ny = Math.max(2, (int) Math.round(1.05 / q));
            double w = anchos[j] * e.tam / nx, h = 1.05 * e.tam / ny;
            for (int a = 0; a < nx; a++) {
                for (int b = 0; b < ny; b++, k++) {
                    int s = e.semilla + k * 23;
                    double suelta = j * 0.045 + 0.17 * az(s, 1), z = edad - suelta, vive = 0.75 + 0.45 * az(s, 2);
                    if (z > vive) {
                        continue;
                    }
                    Vec3 p = e.pos[j].add(e.r[j].scale((a + 0.5 - nx / 2.0) * w)).add(0, (b + 0.5 - ny / 2.0) * h, 0);
                    Vec3 r = e.r[j], u = Y, f = nor;
                    double gr = 0.05 * Math.sqrt(e.tam) + 0.02, enc = 1;
                    if (z < 0) {
                        double m = suave((edad + 0.5) / 0.5);
                        p = p.add(nor.scale(0.01 + 0.05 * e.tam * m * az(s, 3))).add(r.scale(0.02 * e.tam * m * Math.sin(edad * 60 + k * 2.1))).add(0, 0.015 * e.tam * m * Math.sin(edad * 73 + k), 0);
                        enc = 1 - 0.05 * m;                    // se ven las rajaduras entre pedazo y pedazo
                    } else {
                        double v = Math.sqrt(e.tam);
                        p = p.add(nor.scale(0.05 * e.tam + (0.8 + 2.2 * az(s, 4)) * v * z)).add(r.scale((az(s, 5) - 0.5) * 2 * v * z)).add(0, (0.9 * az(s, 6)) * v * z - 6.5 * v * z * z, 0);
                        Vec3 eje = new Vec3(az(s, 7) - 0.5, az(s, 8) - 0.5, az(s, 9) - 0.5).normalize();
                        double g = z * (2 + 7 * az(s, 10));
                        r = gira(r, eje, g);
                        u = gira(u, eje, g);
                        f = gira(f, eje, g);
                        enc = 0.95 * (1 - suave((z - vive + 0.3) / 0.3));
                    }
                    // el mismo pedazo de imagen que tiene la pared ahí
                    Vec3 o = e.pos[j].add(e.r[j].scale((a + 0.5 - nx / 2.0) * w)).add(0, (b + 0.5 - ny / 2.0) * h, 0);
                    float du = (float) Math.min(1, w), dv = (float) Math.min(1, h), u0 = (float) Math.min(1 - du, Mth.frac(o.dot(e.r[j]) - w / 2)), v0 = (float) Math.min(1 - dv, Mth.frac(-(o.y + h / 2)));
                    caja(l, base, p, r.scale(w / 2 * enc), u.scale(h / 2 * enc), f.scale(gr), u0, v0, u0 + du, v0 + dv, 0xFFFFFF);
                }
            }
        }
    }

    /** ¿Desde qué segundo de la línea se ve esta palabra? (en la piedra, cuando se cayó lo de delante). */
    static double tarda(LetrasMundo.Escena e) {
        return e.tipo == LetrasMundo.TERRENO && e.estilo == LetrasMundo.TALLADA ? 0.1 : 0;
    }

    // ------------------------------------------------------------------ la lava y el agua

    /** Chorros que cuelgan de las letras hasta la superficie, se adelgazan y se cortan; después gotean, y cada gota deja su aro. */
    private static void escurre(LetrasMundo.Escena e, double[] anchos, double edad, double vida, double queda, double conmigo, Vec3 base, List<LetrasMundo.Lote> out) {
        boolean lava = e.estilo == LetrasMundo.LAVA;
        double t = e.tam, abajo = 1e9, g = (lava ? 5.5 : 10) * Math.sqrt(t);
        for (Vec3 p : e.pos) {
            abajo = Math.min(abajo, p.y);
        }
        int color = lava ? 0xFFFFFF : 0xF2FAFF, claro = lava ? 0xFFB040 : 0xD8F2FF;
        for (int j = 0; j < e.pos.length; j++) {
            double q = edad - j * 0.045;
            if (q < 0) {
                // antes de salir, la superficie se inquieta
                if (edad > -0.5 && j % 2 == 0) {
                    aro(e, j, (edad + 0.5) / 0.5, 0.7, claro, 0.7, base, out);
                }
                continue;
            }
            boolean ultimo = e.pos[j].y < abajo + t * 0.3;
            Vec3 aqui = LetrasMundo.flota(e, j, edad + e.fase, q, vida);
            double ancho = anchos[j] * t, fondo = aqui.y - t * 0.33;
            if (q < 0.9) {
                aro(e, j, q / 0.9, 1 + anchos[j] * 0.35, claro, 0.9, base, out);        // la onda de cuando salió
            }
            // salpicadura: gotas que saltan alrededor
            for (int k = 0; k < 6 && q < 1.1; k++) {
                int s = e.semilla + j * 101 + k * 7;
                double z = q - 0.06 - 0.12 * az(s, 1), vy = (2.6 + 2.6 * az(s, 2)) * Math.sqrt(t), y = vy * z - g * z * z / 2;
                if (z > 0 && y > -0.05) {
                    gota(e.pos[j].add(e.r[j].scale((az(s, 3) - 0.5) * ancho + (az(s, 4) - 0.5) * 2.4 * t * z)), e.piso + y, t * (0.09 + 0.07 * az(s, 5)), color, lava, conmigo, base, out);
                }
            }
            // los chorros
            int m = Math.max(2, (int) Math.round(anchos[j] * (ultimo ? 1.7 : 1)));
            double suelo = ultimo ? e.piso : aqui.y - t * 1.05;
            LetrasMundo.Lote l = lote(out, lava ? LAVA : AGUA, 2, 0);
            for (int k = 0; k < m; k++) {
                int s = e.semilla + j * 57 + k * 13;
                double corta = (ultimo ? 0.7 : 0.35) + (lava ? 1.3 : 0.7) * az(s, 1), x = ((k + 0.25 + 0.5 * az(s, 2)) / m - 0.5) * ancho * 0.94, w = t * (0.05 + 0.075 * az(s, 3)), arriba = fondo + t * 0.12, z = q - corta;
                if (z > 0) {
                    arriba -= g * z * z / 2;                  // se cortó: lo que quedaba termina de caer
                }
                w *= 1 - 0.6 * Mth.clamp(q / corta, 0, 1);
                double alto = arriba - suelo;
                if (alto > 0.02 && conmigo > 0.05) {
                    Vec3 c = new Vec3(aqui.x, suelo + alto / 2, aqui.z).add(e.r[j].scale(x));
                    double corre = Mth.frac((lava ? 0.35 : 1.1) * q + az(s, 4)) * 0.5, largo = Math.min(0.5, alto / t * 0.16);
                    cuadro(l, base, c, e.r[j].scale(w), Y.scale(alto / 2), Y, 0, (float) (0.5 - corre), 1, (float) (0.5 - corre + largo), color, (lava ? 1 : 0.85) * conmigo);
                }
            }
            // gotas sueltas mientras la palabra esté afuera
            for (int k = 0; k < Math.max(1, m / 2) && ultimo; k++) {
                int s = e.semilla + j * 77 + k * 19;
                double cada = (lava ? 1.5 : 0.95) + 0.7 * az(s, 1), z = q - 0.8 - cada * az(s, 2);
                if (z < 0 || queda < 0.4) {
                    continue;
                }
                int vuelta = (int) (z / cada);
                z -= vuelta * cada;
                double x = (az(s + vuelta * 3, 3) - 0.5) * ancho * 0.86, cuelga = lava ? 0.5 : 0.3, w = t * (0.075 + 0.04 * az(s, 4)), y = fondo;
                double hasta = Math.sqrt(2 * Math.max(0, fondo - e.piso) / g);
                Vec3 c = aqui.add(e.r[j].scale(x));
                if (z < cuelga) {
                    w *= 0.4 + 0.6 * z / cuelga;              // va engordando colgada de la letra
                } else if (z - cuelga < hasta) {
                    y -= g * (z - cuelga) * (z - cuelga) / 2;
                } else {
                    double d = (z - cuelga - hasta) / 0.45;
                    if (d < 1) {
                        double tam = t * (0.12 + 0.42 * d);
                        cuadro(lote(out, ARO, 3, 0), base, new Vec3(c.x, e.piso + 0.03, c.z), e.r[j].scale(tam), e.r[j].cross(Y).scale(tam), Y, 0, 0, 1, 1, fuerza(claro, (1 - d) * conmigo), 1);
                    }
                    continue;
                }
                gota(c, y, w, color, lava, conmigo, base, out);
            }
        }
    }

    private static void gota(Vec3 p, double y, double w, int color, boolean lava, double alfa, Vec3 base, List<LetrasMundo.Lote> out) {
        Vec3 c = new Vec3(p.x, y, p.z), r = LetrasMundo.derecha();
        cuadro(lote(out, GOTA, 2, 0), base, c, r.scale(w), Y.scale(w * 1.25), Y, 0, 0, 1, 1, lava ? 0xFF8A1E : 0x8FCBFF, alfa);
    }

    private static void aro(LetrasMundo.Escena e, int j, double d, double grande, int color, double alfa, Vec3 base, List<LetrasMundo.Lote> out) {
        double tam = e.tam * (0.25 + grande * suave(d));
        cuadro(lote(out, ARO, 3, 0), base, new Vec3(e.pos[j].x, e.piso + 0.025, e.pos[j].z), e.r[j].scale(tam), e.r[j].cross(Y).scale(tam), Y, 0, 0, 1, 1, fuerza(color, alfa * (1 - d)), 1);
    }
}
