import com.axeliscore.anim.Geo;
import com.axeliscore.anim.GeoLoader;
import com.axeliscore.anim.Pose;
import com.axeliscore.anim.client.GeoRenderer;
import com.axeliscore.plat.client.VB;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;

/**
 * Vista previa de un objeto con modelo 3D del Core fuera del juego, puesto como lo pone Minecraft según el "display" de su json: en primera
 * persona, en la mano de un muñeco (tercera persona), en el inventario (al tamaño real, ampliado) y en el suelo. Así se acomoda sin abrir
 * el juego.
 *
 * java VisorObjeto modelo.geo.json objeto_3d.json textura.png brillo.png|- salida.png ["x,y,z,gx,gy,gz" ...]
 * Con poses al final dibuja solo esas, en primera persona (para armar los movimientos de CoreItem.empunar).
 */
public class VisorObjeto {
    static BufferedImage tex, brillo;
    static float[] mano;
    static Geo geo;

    public static void main(String[] a) throws Exception {
        geo = GeoLoader.parse(Files.readString(new File(a[0]).toPath()));
        JsonObject d = JsonParser.parseString(Files.readString(new File(a[1]).toPath())).getAsJsonObject().getAsJsonObject("display");
        tex = ImageIO.read(new File(a[2]));
        brillo = a[3].equals("-") ? null : ImageIO.read(new File(a[3]));
        if (a.length > 5) {
            // poses de la mano (Empunadura): "x,y,z,gx,gy,gz" ... una casilla por cada una
            int c = 4, n = a.length - 5;
            BufferedImage hoja = new BufferedImage(c * 430, (n + c - 1) / c * 242, BufferedImage.TYPE_INT_RGB);
            for (int i = 0; i < n; i++) {
                String[] q = a[i + 5].split(",");
                mano = new float[6];
                for (int k = 0; k < 6; k++) {
                    mano[k] = Float.parseFloat(q[k]);
                }
                hoja.getGraphics().drawImage(primera(d, 427, 240, false), i % c * 430, i / c * 242, null);
            }
            ImageIO.write(hoja, "png", new File(a[4]));
            return;
        }
        BufferedImage out = new BufferedImage(1500, 860, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        // primera persona: 854x480 con el campo de visión de la mano (70°)
        g.drawImage(primera(d, 854, 480, false), 0, 0, null);
        g.drawImage(primera(d, 640, 360, true), 854, 0, null);
        // inventario: 48 px (escala 3) ampliado 6 veces
        BufferedImage gui = plano(d.getAsJsonObject("gui"), 48, 16 / 16F * 48);
        g.drawImage(gui, 0, 490, 336, 336, null);
        g.drawImage(tercera(d, 380, 360, 205, 12), 350, 490, null);
        g.drawImage(tercera(d, 380, 360, 90, 5), 735, 490, null);
        g.drawImage(tercera(d, 380, 360, 325, 12), 1120, 490, null);
        ImageIO.write(out, "png", new File(a[4]));
    }

    static Matrix4f display(JsonObject t) {
        Matrix4f m = new Matrix4f();
        if (t != null) {
            float[] r = tres(t, "rotation", 0), p = tres(t, "translation", 0), s = tres(t, "scale", 1);
            m.translate(p[0] / 16, p[1] / 16, p[2] / 16)
                    .rotate(new Quaternionf().rotationXYZ((float) Math.toRadians(r[0]), (float) Math.toRadians(r[1]), (float) Math.toRadians(r[2])))
                    .scale(s[0], s[1], s[2]);
        }
        return m.translate(-0.5F, -0.5F, -0.5F);
    }

    static float[] tres(JsonObject t, String k, float def) {
        JsonArray r = t.getAsJsonArray(k);
        return r == null ? new float[] {def, def, def} : new float[] {r.get(0).getAsFloat(), r.get(1).getAsFloat(), r.get(2).getAsFloat()};
    }

    /** Los vértices del objeto ya en el espacio que da {@code m} (x, y, z, u, v, luz por cuadro). */
    static float[][] vertices(Matrix4f m) {
        PoseStack ps = new PoseStack();
        ps.translate(0.5F, 0F, 0.5F);
        ps.scale(-1F, -1F, 1F);
        ps.translate(0F, -1.501F, 0F);
        Pose pose = new Pose(geo.bones.length);
        pose.reset();
        GeoRenderer.Frame f = new GeoRenderer.Frame(geo);
        GeoRenderer.compute(geo, pose, ps, f);
        VB vb = VB.recorder();
        GeoRenderer.draw(geo, pose, f, vb, GeoRenderer.Pass.ALL, 0xF000F0, 0, 0xFFFFFFFF);
        int n = vb.size() / 4 * 4;
        float[][] r = new float[n][];
        float[] v = new float[8];
        int[] e = new int[3];
        Vector3f l0 = new Vector3f(0.2F, 1F, -0.7F).normalize(), l1 = new Vector3f(-0.2F, 1F, 0.7F).normalize();
        for (int i = 0; i < n; i++) {
            vb.read(i, v, e);
            Vector4f p = new Vector4f(v[0], v[1], v[2], 1).mul(m);
            Vector3f no = new Vector3f(v[5], v[6], v[7]);
            m.transformDirection(no).normalize();
            float l = 0.4F + 0.6F * Math.min(1F, Math.max(0F, no.dot(l0)) * 0.6F + Math.max(0F, no.dot(l1)) * 0.6F);
            r[i] = new float[] {p.x, p.y, p.z, v[3], v[4], l};
        }
        return r;
    }

    static BufferedImage lienzo(int w, int h, float[] zb, Color c) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(c);
        g.fillRect(0, 0, w, h);
        Arrays.fill(zb, Float.NEGATIVE_INFINITY);
        return img;
    }

    static BufferedImage primera(JsonObject d, int w, int h, boolean izquierda) {
        float[] zb = new float[w * h];
        BufferedImage img = lienzo(w, h, zb, new Color(96, 120, 140));
        Matrix4f m = new Matrix4f().translate(izquierda ? -0.56F : 0.56F, -0.52F, -0.72F);
        if (mano != null) {
            m.translate(mano[0] + 0.16F, mano[1] - 0.03F, mano[2] - 0.14F)
                    .rotate(new Quaternionf().rotationYXZ((float) Math.toRadians(mano[4]), (float) Math.toRadians(mano[3]), (float) Math.toRadians(mano[5]))).translate(-0.16F, 0.03F, 0.14F);
        }
        if (Boolean.getBoolean("lanza")) {
            // como el tridente cuando se prepara (-Dlanza=true)
            float s = izquierda ? -1 : 1;
            m.translate(s * -0.5F, 0.7F, 0.1F).rotateX((float) Math.toRadians(-55)).rotateY((float) Math.toRadians(s * 35.3)).rotateZ((float) Math.toRadians(s * -9.785)).translate(0, 0, 0.2F).scale(1, 1, 1.2F)
                    .rotateY((float) Math.toRadians(s * -45));
        }
        m.mul(izq(display(d.getAsJsonObject(izquierda ? "firstperson_lefthand" : "firstperson_righthand")), d, izquierda));
        float foco = (h / 2F) / (float) Math.tan(Math.toRadians(35));
        float[][] v = vertices(m);
        for (int q = 0; q < v.length; q += 4) {
            float[][] s = new float[4][];
            boolean ok = true;
            for (int k = 0; k < 4; k++) {
                float[] p = v[q + k];
                float z = -p[2];
                ok &= z > 0.05F;
                s[k] = new float[] {w / 2F + p[0] / z * foco, h / 2F - p[1] / z * foco, 1 / z, p[3] / z, p[4] / z};
            }
            if (ok) {
                tri(img, zb, s[0], s[1], s[2], v[q][5], true, 0);
                tri(img, zb, s[0], s[2], s[3], v[q][5], true, 0);
            }
        }
        Graphics2D g = img.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(w / 2 - 6, h / 2, 13, 1);
        g.fillRect(w / 2, h / 2 - 6, 1, 13);
        return img;
    }

    /** Minecraft refleja la x del display para la mano izquierda. */
    static Matrix4f izq(Matrix4f m, JsonObject d, boolean izquierda) {
        if (!izquierda) {
            return m;
        }
        JsonObject t = d.getAsJsonObject("firstperson_lefthand");
        float[] r = tres(t, "rotation", 0), p = tres(t, "translation", 0), s = tres(t, "scale", 1);
        return new Matrix4f().translate(-p[0] / 16, p[1] / 16, p[2] / 16)
                .rotate(new Quaternionf().rotationXYZ((float) Math.toRadians(r[0]), (float) Math.toRadians(-r[1]), (float) Math.toRadians(-r[2])))
                .scale(s[0], s[1], s[2]).translate(-0.5F, -0.5F, -0.5F);
    }

    static BufferedImage plano(JsonObject t, int px, float escala) {
        float[] zb = new float[px * px];
        BufferedImage img = lienzo(px, px, zb, new Color(139, 139, 139));
        orto(img, zb, vertices(display(t)), new Matrix4f(), px / 2F, px / 2F, escala);
        return img;
    }

    static void orto(BufferedImage img, float[] zb, float[][] v, Matrix4f cam, float cx, float cy, float escala) {
        for (int q = 0; q < v.length; q += 4) {
            float[][] s = new float[4][];
            for (int k = 0; k < 4; k++) {
                Vector4f p = new Vector4f(v[q + k][0], v[q + k][1], v[q + k][2], 1).mul(cam);
                s[k] = new float[] {cx + p.x * escala, cy - p.y * escala, p.z, v[q + k][3], v[q + k][4]};
            }
            tri(img, zb, s[0], s[1], s[2], v[q][5], false, 0);
            tri(img, zb, s[0], s[2], s[3], v[q][5], false, 0);
        }
    }

    static BufferedImage tercera(JsonObject d, int w, int h, float giro, float alto) {
        float[] zb = new float[w * h];
        BufferedImage img = lienzo(w, h, zb, new Color(70, 84, 100));
        Matrix4f cam = new Matrix4f().rotateX((float) Math.toRadians(alto)).rotateY((float) Math.toRadians(giro));
        // el muñeco mira hacia -z (cuerpo a 180° menos lo que gira la cámara)
        Matrix4f cuerpo = new Matrix4f().scale(-1F, -1F, 1F).translate(0F, -1.501F, 0F);
        float e = 105;
        float cx = w / 2F, cy = h * 0.72F;
        float[][] cajas = {{-4, -8, -4, 8, 8, 8, 0xC69C7B}, {-4, 0, -2, 8, 12, 4, 0x4E7A8A}, {-8 + 12, 0, -2, 4, 12, 4, 0x4E7A8A}, {-4, 12, -2, 4, 12, 4, 0x3A3550}, {0, 12, -2, 4, 12, 4, 0x443F5C}};
        for (float[] c : cajas) {
            caja(img, zb, new Matrix4f(cam).mul(cuerpo), c, cx, cy, e);
        }
        Matrix4f brazo = new Matrix4f(cuerpo).translate(-5 / 16F, 2 / 16F, 0).rotateX((float) (-Math.PI / 10));
        caja(img, zb, new Matrix4f(cam).mul(brazo), new float[] {-3, -2, -2, 4, 12, 4, 0x5B8C9C}, cx, cy, e);
        Matrix4f mano = new Matrix4f(brazo).rotateX((float) (-Math.PI / 2)).rotateY((float) Math.PI).translate(1 / 16F, 0.125F, -0.625F).mul(display(d.getAsJsonObject("thirdperson_righthand")));
        orto(img, zb, vertices(mano), cam, cx, cy, e);
        return img;
    }

    static void caja(BufferedImage img, float[] zb, Matrix4f m, float[] c, float cx, float cy, float e) {
        float[][] p = new float[8][];
        for (int i = 0; i < 8; i++) {
            Vector4f q = new Vector4f((c[0] + ((i & 1) != 0 ? c[3] : 0)) / 16F, (c[1] + ((i & 2) != 0 ? c[4] : 0)) / 16F, (c[2] + ((i & 4) != 0 ? c[5] : 0)) / 16F, 1).mul(m);
            p[i] = new float[] {cx + q.x * e, cy - q.y * e, q.z, 0, 0};
        }
        int[][] caras = {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}};
        float[] luz = {0.8F, 0.8F, 1F, 0.5F, 0.65F, 0.65F};
        for (int i = 0; i < 6; i++) {
            int[] q = caras[i];
            tri(img, zb, p[q[0]], p[q[1]], p[q[2]], luz[i], false, (int) c[6] | 0xFF000000);
            tri(img, zb, p[q[0]], p[q[2]], p[q[3]], luz[i], false, (int) c[6] | 0xFF000000);
        }
    }

    static void tri(BufferedImage img, float[] zb, float[] a, float[] b, float[] c, float light, boolean persp, int liso) {
        int w = img.getWidth(), h = img.getHeight();
        int minX = (int) Math.max(0, Math.floor(Math.min(a[0], Math.min(b[0], c[0])))), maxX = (int) Math.min(w - 1, Math.ceil(Math.max(a[0], Math.max(b[0], c[0]))));
        int minY = (int) Math.max(0, Math.floor(Math.min(a[1], Math.min(b[1], c[1])))), maxY = (int) Math.min(h - 1, Math.ceil(Math.max(a[1], Math.max(b[1], c[1]))));
        float area = (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]);
        if (Math.abs(area) < 1e-6) {
            return;
        }
        int tw = tex.getWidth(), th = tex.getHeight();
        for (int y = minY; y <= maxY; y++) {
            for (int x = minX; x <= maxX; x++) {
                float px = x + 0.5F, py = y + 0.5F;
                float w0 = ((b[0] - px) * (c[1] - py) - (b[1] - py) * (c[0] - px)) / area, w1 = ((c[0] - px) * (a[1] - py) - (c[1] - py) * (a[0] - px)) / area, w2 = 1 - w0 - w1;
                if (w0 < -1e-4 || w1 < -1e-4 || w2 < -1e-4) {
                    continue;
                }
                float z = a[2] * w0 + b[2] * w1 + c[2] * w2;
                if (z <= zb[y * w + x]) {
                    continue;
                }
                int col = liso;
                int tx = 0, ty = 0;
                if (liso == 0) {
                    float u = a[3] * w0 + b[3] * w1 + c[3] * w2, v = a[4] * w0 + b[4] * w1 + c[4] * w2;
                    if (persp) {
                        u /= z;
                        v /= z;
                    }
                    tx = Math.min(tw - 1, Math.max(0, (int) Math.floor(u * tw)));
                    ty = Math.min(th - 1, Math.max(0, (int) Math.floor(v * th)));
                    col = tex.getRGB(tx, ty);
                    if (((col >>> 24) & 255) < 26) {
                        continue;
                    }
                }
                zb[y * w + x] = z;
                int r = (int) (((col >> 16) & 255) * light), g = (int) (((col >> 8) & 255) * light), bb = (int) ((col & 255) * light);
                if (brillo != null && liso == 0) {
                    int q = brillo.getRGB(tx, ty);
                    if ((q >>> 24) > 20) {
                        r = Math.max(r, (q >> 16) & 255);
                        g = Math.max(g, (q >> 8) & 255);
                        bb = Math.max(bb, q & 255);
                    }
                }
                img.setRGB(x, y, 0xFF000000 | r << 16 | g << 8 | bb);
            }
        }
    }
}
