package com.cajitamusical.client;

import com.cajitamusical.CajitaMusical;
import com.cajitamusical.Escenario;
import com.cajitamusical.Ilusion;
import com.cajitamusical.Regalo;
import com.cajitamusical.Tiempos;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static com.cajitamusical.client.Malla.*;

/** Los tres recuerdos del camino: la banca bajo su árbol, la mascota, el marco con la foto o una construcción guardada en un .nbt. */
final class Recuerdos {
    /** A qué lado del camino queda cada uno (derecha positivo) y qué tan lejos. */
    static final float[] LADO = {4.7F, 0, -4.6F};
    private final Cuento c;
    private final Ilusion[] seres = new Ilusion[3];
    final Perro perro = Perro.de(Regalo.mascota());
    private final String[] que = new String[3];
    private final boolean[] sono = new boolean[3];
    /** Dónde anda la mascota; {@code perroGuion} la mueve en los videos (si no, se mueve sola hacia el jugador). */
    Vec3 perroEn = Vec3.ZERO;
    float perroGiro;
    Runnable perroGuion;
    private float perroAntes = -1;

    Recuerdos(Cuento c) {
        this.c = c;
        for (int i = 0; i < 3; i++) {
            que[i] = Regalo.recuerdo(i);
        }
    }

    boolean ocupa(double s, double w) {
        for (int i = 0; i < 3; i++) {
            if (!que[i].equals("mascota")) {
                double ds = s - Tiempos.RECUERDO[i], dw = w - lado(i) * 1.12;
                if (que[i].endsWith(".nbt") ? Math.abs(ds) < 4 && dw * Math.signum(lado(i)) > -1.5 && Math.abs(dw) < 9 : Math.abs(ds) < 1.9 && Math.abs(dw) < 1.6) {
                    return true;
                }
            }
        }
        return false;
    }

    boolean esMascota(int i) {
        return que[i].equals("mascota");
    }

    private float lado(int i) {
        return LADO[i] == 0 ? 4.6F : LADO[i];
    }

    // ------------------------------------------------------------------ los bloques que llegan volando

    void planear(List<Pieza> l, Random a) {
        for (int i = 0; i < 3; i++) {
            float s = Tiempos.RECUERDO[i], w = lado(i);
            if (que[i].equals("banca")) {
                Vec3 v = c.en(s + 1.2, w + Math.signum(w) * 2.6, 0);
                BlockPos pie = BlockPos.containing(v.x, c.piso(v.x, v.z), v.z);
                List<Escenario.Leno> ls = Escenario.arbol(pie, 6, 77);
                Map<BlockPos, Integer> lejos = new HashMap<>();
                List<BlockPos> ps = new ArrayList<>();
                int n = 0;
                for (Escenario.Leno x : ls) {
                    vuela(l, x.p(), x.estado(true, false), i, 0.2F + n * 0.055F, a);
                    lejos.put(x.p(), n / 3);
                    ps.add(x.p());
                    n++;
                }
                c.florecer(ps, lejos, 1.6F, Pieza.R_RECUERDO + i, l, a, false);
            } else if (que[i].endsWith(".nbt")) {
                construccion(l, que[i], i, s, w, a);
            }
        }
    }

    private void vuela(List<Pieza> l, BlockPos p, BlockState st, int i, float t0, Random a) {
        BlockState hoy = c.nivel.getBlockState(p);
        if (!hoy.isAir() && !hoy.canBeReplaced()) {
            return;
        }
        Pieza x = new Pieza(p, hoy, st, Pieza.VUELA, Pieza.R_RECUERDO + i, t0, 0, 1.15F, a.nextFloat());
        double g = a.nextDouble() * 6.28, d = 4 + a.nextDouble() * 5;
        x.desde = Vec3.atLowerCornerOf(p).add(Math.cos(g) * d, 1.5 + a.nextDouble() * 5, Math.sin(g) * d);
        l.add(x);
    }

    /** Una construcción guardada con el bloque de estructura: cada bloque llega volando, de abajo hacia arriba. */
    private void construccion(List<Pieza> l, String archivo, int i, float s, float w, Random a) {
        try {
            Path f = Regalo.carpeta().resolve(archivo).normalize();
            CompoundTag t = NbtIo.readCompressed(Files.newInputStream(f));
            var pal = t.getList("palette", Tag.TAG_COMPOUND);
            var bl = t.getList("blocks", Tag.TAG_COMPOUND);
            var tam = t.getList("size", Tag.TAG_INT);
            Vec3 o = c.en(s, w + Math.signum(w) * tam.getInt(2) / 2.0, 0);
            int y = (int) c.piso(o.x, o.z);
            int tope = Math.min(bl.size(), 6000);
            for (int k = 0; k < tope; k++) {
                CompoundTag b = bl.getCompound(k);
                BlockState st = NbtUtils.readBlockState(c.nivel.holderLookup(net.minecraft.core.registries.Registries.BLOCK), pal.getCompound(b.getInt("state")));
                if (st.isAir() || st.is(Blocks.STRUCTURE_VOID)) {
                    continue;
                }
                var q = b.getList("pos", Tag.TAG_INT);
                BlockPos p = BlockPos.containing(o.x, y, o.z).offset(q.getInt(0) - tam.getInt(0) / 2, q.getInt(1), q.getInt(2) - tam.getInt(2) / 2);
                vuela(l, p, st, i, 0.1F + 3.2F * q.getInt(1) / Math.max(1, tam.getInt(1)) + a.nextFloat() * 0.6F, a);
            }
        } catch (Exception e) {
            CajitaMusical.LOG.warn("Cajita musical: no se pudo leer la construcción {}: {}", archivo, e.toString());
        }
    }

    // ------------------------------------------------------------------ cada cuadro

    void actualizar(float dt) {
        for (int i = 0; i < 3; i++) {
            boolean ver = c.hito[i] >= 0 && c.todo() > 0.01F && !que[i].endsWith(".nbt");
            if (!ver) {
                if (seres[i] != null) {
                    c.nivel.removeEntity(seres[i].getId(), net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
                    seres[i] = null;
                }
                sono[i] = false;
                continue;
            }
            if (seres[i] == null || seres[i].isRemoved()) {
                int k = i;
                seres[i] = Escena.ser(c.nivel, (ps, buf, luz, sombra) -> dibujar(k, ps, buf, luz, sombra));
                seres[i].ancho = 3;
                seres[i].alto = 3;
            }
            if (que[i].equals("mascota")) {
                if (perroGuion != null) {
                    perroGuion.run();
                } else {
                    perroSolo(c.hito[i], dt);
                }
                seres[i].en(perroEn.x, perroEn.y, perroEn.z);
            } else {
                Vec3 v = c.en(Tiempos.RECUERDO[i], lado(i), 0);
                seres[i].en(v.x, c.piso(v.x, v.z), v.z);
            }
        }
    }

    void soltar() {
        for (int i = 0; i < 3; i++) {
            if (seres[i] != null) {
                c.nivel.removeEntity(seres[i].getId(), net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
                seres[i] = null;
            }
        }
        perroAntes = -1;
    }

    /** La mascota en el juego: llega corriendo, da dos vueltas de gusto alrededor del jugador, se sienta y luego lo acompaña. */
    private void perroSolo(float h, float dt) {
        var j = Minecraft.getInstance().player;
        if (j == null) {
            return;
        }
        Vec3 meta = j.position();
        if (perroAntes < 0 || h < perroAntes) {
            Vec3 o = c.en(Tiempos.RECUERDO[1] + 13, -9, 0);
            perroEn = new Vec3(o.x, c.piso(o.x, o.z), o.z);
            perro.sentado = 0;
        }
        perroAntes = h;
        double dx = meta.x - perroEn.x, dz = meta.z - perroEn.z, d = Math.hypot(dx, dz);
        double g, vel;
        if (h < 9 && d < 2.6) {
            // vueltas: de lado al jugador
            double an = Math.atan2(dz, dx) + Math.PI / 2 + (d - 1.7) * -0.9;
            g = an;
            vel = 4.4;
        } else {
            g = Math.atan2(dz, dx);
            vel = d > 2.4 ? Math.min(6.2, 1.6 + d * 1.1) : 0;
            if (h >= 9 && d < 2.6) {
                vel = 0;
            }
        }
        float hacia = (float) Math.toDegrees(g) - 90;
        perroGiro += Mth.wrapDegrees(hacia - perroGiro) * Math.min(1, dt * 7);
        perro.corre += ((float) Math.min(1, vel / 4) - perro.corre) * Math.min(1, dt * 5);
        double an = Math.toRadians(perroGiro + 90), va = vel * Math.min(1, perro.corre * 1.2);
        Vec3 n = perroEn.add(Math.cos(an) * va * dt, 0, Math.sin(an) * va * dt);
        double py = c.piso(n.x, n.z);
        perroEn = new Vec3(n.x, perroEn.y + (py - perroEn.y) * Math.min(1, dt * 10), n.z);
        perro.fase += (float) (va * dt / 1.25);
        perro.sentado += ((vel == 0 ? 1 : 0) - perro.sentado) * Math.min(1, dt * 4);
        perro.t = c.t;
        perro.lengua = 1;
        perro.cabezaX = vel == 0 ? -24 : 0;
        perro.cabezaZ = vel == 0 ? 9 * (float) Math.sin(c.t * 0.9) : 0;
    }

    private void dibujar(int i, PoseStack ps, MultiBufferSource buf, int luz, boolean sombra) {
        float h = c.hito[i], fuera = c.todo();
        ps.pushPose();
        if (que[i].equals("mascota")) {
            ps.mulPose(new Quaternionf().rotationY((float) Math.toRadians(-perroGiro)));
            float e = 1.02F * Tiempos.suave(0, 0.5F, h) * fuera;
            ps.scale(e, e, e);
            perro.dibujar(ps, buf, luz);
        } else {
            // el frente (-Z) mira hacia el camino
            Vec3 fr = new Vec3(c.r.getStepX(), 0, c.r.getStepZ()).scale(-Math.signum(lado(i)));
            ps.mulPose(new Quaternionf().rotationY((float) Math.atan2(-fr.x, -fr.z)));
            ps.scale(fuera, fuera, fuera);
            // un poco de luz propia, para que se aprecien bajo la sombra del árbol
            luz = LightTexture.pack(Math.max(que[i].equals("foto") ? 11 : 7, LightTexture.block(luz)), LightTexture.sky(luz));
            if (que[i].equals("foto")) {
                marco(ps, buf, luz, h);
            } else {
                banca(ps, buf, luz, h);
            }
        }
        ps.popPose();
    }

    /** Pone la pila donde va una parte que llega volando y se acomoda. false = todavía no sale. */
    private boolean llega(PoseStack ps, int n, float cada, float dura, float h, float cx, float cy, float cz) {
        float k = (h - n * cada) / dura;
        if (k <= 0) {
            return false;
        }
        if (k >= 1) {
            return true;
        }
        Random a = new Random(n * 7919L + 13);
        float e = Tiempos.suave(0, 1, k), q = 1 - e;
        double g = a.nextDouble() * 6.28, d = 2.2 + a.nextDouble() * 2.4;
        float gx = (a.nextFloat() - 0.5F) * 6, gy = (a.nextFloat() - 0.5F) * 7, gz = (a.nextFloat() - 0.5F) * 6, tam = Math.min(1, k * 3.2F);
        // un arco: sube, gira y baja a su lugar
        ps.translate(Math.cos(g + q * 1.4) * d * q, (0.5 + a.nextDouble() * 1.6) * q + 1.1 * Math.sin(Math.PI * e), Math.sin(g + q * 1.4) * d * q);
        ps.translate(cx / 16, cy / 16, cz / 16);
        ps.mulPose(new Quaternionf().rotationXYZ(gx * q, gy * q, gz * q));
        ps.scale(tam, tam, tam);
        ps.translate(-cx / 16, -cy / 16, -cz / 16);
        return true;
    }

    private record Parte(int m, float x0, float y0, float z0, float x1, float y1, float z1, float inclina) {
    }

    private static final List<Parte> BANCA = new ArrayList<>(), MARCO = new ArrayList<>();

    private static void par(List<Parte> l, int m, double x0, double y0, double z0, double x1, double y1, double z1, double inc) {
        l.add(new Parte(m, (float) x0, (float) y0, (float) z0, (float) x1, (float) y1, (float) z1, (float) inc));
    }

    static {
        for (int s = -1; s <= 1; s += 2) {
            double x = s * 14.5;
            // patas de hierro con remates
            par(BANCA, HIERRO, x - 0.7, 0, -5.2, x + 0.7, 0.9, 5.6, 0);
            par(BANCA, HIERRO, x - 0.6, 0.9, -4.6, x + 0.6, 7.2, -3.4, 0);
            par(BANCA, HIERRO, x - 0.6, 0.9, 3.4, x + 0.6, 7.2, 4.6, 0);
            par(BANCA, HIERRO, x - 0.6, 6.4, -4.6, x + 0.6, 7.4, 4.6, 0);
            par(BANCA, HIERRO, x - 0.6, 7.2, 4.2, x + 0.6, 18.4, 5.4, 1);
            par(BANCA, HIERRO, x - 0.6, 7.4, -4.6, x + 0.6, 11.2, -3.6, 0);
            par(BANCA, CLARA, x - 1.0, 11.2, -5.2, x + 1.0, 12.2, 5.0, 0);
            par(BANCA, ORO, x - 0.8, 18.4, 4.0, x + 0.8, 19.8, 5.6, 1);
        }
        for (int i = 0; i < 4; i++) {
            par(BANCA, CLARA, -16, 7.4, -4.9 + i * 2.45, 16, 8.3, -2.85 + i * 2.45, 0);
        }
        for (int i = 0; i < 3; i++) {
            par(BANCA, CLARA, -16, 10.0 + i * 2.75, 4.2, 16, 12.2 + i * 2.75, 5.0, 1);
        }
        double W = 17, H = 17, y = 9;
        // el caballete
        par(MARCO, CLARA, -13, 0, 1.2, -11.4, 34, 2.6, 0);
        par(MARCO, CLARA, 11.4, 0, 1.2, 13, 34, 2.6, 0);
        par(MARCO, CLARA, -1, 0, 7.4, 1, 28, 8.8, -1);
        par(MARCO, CLARA, -14.5, 7.2, 0.2, 14.5, 8.8, 2.8, 0);
        // el marco: cuatro lados en dos escalones y esquinas
        par(MARCO, MADERA, -W - 1.6, y, -0.6, W + 1.6, y + 2.4, 1.2, 0);
        par(MARCO, MADERA, -W - 1.6, y + 2 * H - 0.8, -0.6, W + 1.6, y + 2 * H + 1.6, 1.2, 0);
        par(MARCO, MADERA, -W - 1.6, y + 2.4, -0.6, -W + 0.8, y + 2 * H - 0.8, 1.2, 0);
        par(MARCO, MADERA, W - 0.8, y + 2.4, -0.6, W + 1.6, y + 2 * H - 0.8, 1.2, 0);
        par(MARCO, ORO, -W + 0.4, y + 2.0, -1.0, W - 0.4, y + 2.9, 0.4, 0);
        par(MARCO, ORO, -W + 0.4, y + 2 * H - 1.3, -1.0, W - 0.4, y + 2 * H - 0.4, 0.4, 0);
        par(MARCO, ORO, -W + 0.4, y + 2.9, -1.0, -W + 1.3, y + 2 * H - 1.3, 0.4, 0);
        par(MARCO, ORO, W - 1.3, y + 2.9, -1.0, W - 0.4, y + 2 * H - 1.3, 0.4, 0);
        for (int i = 0; i < 4; i++) {
            double a = (i & 1) == 0 ? -W - 0.4 : W + 0.4, b = (i & 2) == 0 ? y + 1.2 : y + 2 * H + 0.4;
            par(MARCO, ORO, a - 1.7, b - 1.7, -1.3, a + 1.7, b + 1.7, 1.5, 0);
        }
        par(MARCO, CREMA, -W + 0.8, y + 2.4, 0.3, W - 0.8, y + 2 * H - 0.8, 0.6, 0);
    }

    private void partes(List<Parte> l, PoseStack ps, MultiBufferSource buf, int luz, float h, float cada, float dura) {
        Malla m = new Malla(buf.getBuffer(tipo()), ps, luz);
        int n = 0;
        for (Parte p : l) {
            ps.pushPose();
            if (llega(ps, n++, cada, dura, h, (p.x0 + p.x1) / 2, (p.y0 + p.y1) / 2, (p.z0 + p.z1) / 2)) {
                if (p.inclina != 0) {
                    // el respaldo (y la pata de atrás del caballete) van un poco recargados
                    float py = p.inclina > 0 ? 7.4F : 28;
                    ps.translate(0, py / 16, p.inclina > 0 ? 4.6F / 16 : 2.0F / 16);
                    ps.mulPose(new Quaternionf().rotationX((float) Math.toRadians(p.inclina > 0 ? 11 : -13)));
                    ps.translate(0, -py / 16, p.inclina > 0 ? -4.6F / 16 : -7.4F / 16);
                }
                m.cubo(p.m, p.x0, p.y0, p.z0, p.x1, p.y1, p.z1);
            }
            ps.popPose();
        }
    }

    void banca(PoseStack ps, MultiBufferSource buf, int luz, float h) {
        partes(BANCA, ps, buf, luz, h - 0.6F, 0.10F, 1.25F);
    }

    /** El marco con la foto: primero se arma y luego la foto aparece en cuadritos que se voltean. */
    void marco(PoseStack ps, MultiBufferSource buf, int luz, float h) {
        Imagenes.Foto fo = Imagenes.foto();
        partes(MARCO, ps, buf, luz, h - 0.2F, 0.10F, 1.25F);
        float d = h - 3.4F;
        if (d <= 0) {
            return;
        }
        var v = buf.getBuffer(RenderType.entityCutoutNoCull(fo.rl()));
        int N = 14;
        float x0 = -15.8F, y0 = 11.8F, an = 31.6F, al = 30.0F;
        // la foto se recorta al centro para llenar el marco
        float pr = an / al, ru = fo.proporcion() > pr ? pr / fo.proporcion() : 1, rv = fo.proporcion() > pr ? 1 : fo.proporcion() / pr;
        for (int i = 0; i < N; i++) {
            for (int j = 0; j < N; j++) {
                float q = (float) Math.hypot(i - N / 2F + 0.5F, j - N / 2F + 0.5F) * 0.13F + (i * 7 + j * 13) % 5 * 0.05F, k = Tiempos.suave(0, 0.7F, d - q);
                if (k <= 0) {
                    continue;
                }
                float cx = x0 + (i + 0.5F) * an / N, cy = y0 + (j + 0.5F) * al / N, hw = an / N / 2 * k, hh = al / N / 2 * k, z = 0.24F - (1 - k) * 1.5F;
                float ua = 0.5F + ((N - 1 - i) / (float) N - 0.5F) * ru, ub = 0.5F + ((N - i) / (float) N - 0.5F) * ru, va = 0.5F + ((N - 1 - j) / (float) N - 0.5F) * rv, vb = 0.5F + ((N - j) / (float) N - 0.5F) * rv;
                float[][] e = {{cx + hw, cy + hh, ua, va}, {cx - hw, cy + hh, ub, va}, {cx - hw, cy - hh, ub, vb}, {cx + hw, cy - hh, ua, vb}};
                for (float[] p : e) {
                    v.vertex(ps.last().pose(), p[0] / 16, p[1] / 16, z / 16).color(1F, 1F, 1F, 1F).uv(p[2], p[3]).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(luz)
                            .normal(ps.last().normal(), 0, 0, -1).endVertex();
                }
            }
        }
    }

    static int luz(Cuento c, Vec3 p) {
        return c.nivel == null ? LightTexture.FULL_BRIGHT : LevelRenderer.getLightColor(c.nivel, BlockPos.containing(p.x, p.y + 0.6, p.z));
    }
}
