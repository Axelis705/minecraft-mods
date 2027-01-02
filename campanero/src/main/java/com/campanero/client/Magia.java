package com.campanero.client;

import com.axeliscore.anim.client.Huesos;
import com.axeliscore.combat.Combate;
import com.campanero.Campanero;
import com.campanero.CampaneroMod;
import com.campanero.Eco;
import com.campanero.Suceso;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Dibuja todos los efectos con un solo shader ({@code shaders/core/magia}): cada {@link Suceso} es uno o varios cuadros en el mundo y el
 * shader pinta lo demás. También la estela de la manecilla (sale de donde de verdad pasa la hoja), las chispas y el tiempo detenido.
 */
public final class Magia {
    private static final int CARATULA = 0, ONDA = 1, MANECILLA = 2, CORTINA = 3, MARCA = 4, TAJO = 5, DESTELLO = 6, COLUMNA = 7, LANZA = 8, GRIETA = 9, MOTA = 10, CARRIL = 11, DIANA = 12, SECTOR = 13, OLA = 14, CRATER = 15, HILO = 16, BARRERA = 17;
    /** (Grabaciones) Qué tan fuertes van los destellos: 1 = como en el juego. */
    static float tenue = 1, chispas = 1;
    private static ShaderInstance magia, congelado;
    private static RenderTarget copia;
    private static final Matrix4f INVERSA = new Matrix4f();
    private static BufferBuilder bb;
    private static Vec3 cam = Vec3.ZERO;
    private static Vec3 derecha = new Vec3(1, 0, 0), arriba = new Vec3(0, 1, 0);
    private static double antes = -1;
    private static final RandomSource R = RandomSource.create();

    private record Filo(Vec3 mano, Vec3 punta, double t, float fuerza) {
    }

    private static final Map<Campanero, ArrayDeque<Filo>> ESTELAS = new WeakHashMap<>();

    private Magia() {
    }

    static void registrar(RegisterShadersEvent e) throws IOException {
        e.registerShader(new ShaderInstance(e.getResourceProvider(), new ResourceLocation(CampaneroMod.MODID, "magia"), DefaultVertexFormat.POSITION_TEX_COLOR),
                s -> magia = s);
        e.registerShader(new ShaderInstance(e.getResourceProvider(), new ResourceLocation(CampaneroMod.MODID, "congelado"), DefaultVertexFormat.POSITION),
                s -> congelado = s);
    }

    // ------------------------------------------------------------------ pinceles

    private static void empezar() {
        bb = Tesselator.getInstance().getBuilder();
        bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
    }

    private static void v(Vec3 p, float u, float w, float r, float g, float b, float a) {
        bb.vertex(p.x - cam.x, p.y - cam.y, p.z - cam.z).uv(u, w).color(Mth.clamp(r, 0, 1), Mth.clamp(g, 0, 1), Mth.clamp(b, 0, 1), Mth.clamp(a, 0, 1)).endVertex();
    }

    private static void v(Vec3 p, float u, float w) {
        v(p, u, w, 1, 1, 1, 1);
    }

    private static void terminar(int modo, float t, float a, float b, float c, float d, float e) {
        magia.safeGetUniform("Modo").set((float) modo);
        magia.safeGetUniform("Tiempo").set(t);
        magia.safeGetUniform("A").set(a, b, c, d);
        magia.safeGetUniform("B").set(e, 0F, 0F, 0F);
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ZERO,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        RenderSystem.setShader(() -> magia);
        float q = tenue >= 1 ? 1 : modo == DESTELLO ? tenue * 0.5F : modo == COLUMNA ? tenue * 0.35F : modo == TAJO ? tenue : modo == MOTA ? (0.5F + 0.5F * tenue) * chispas : modo == CRATER ? 0.5F + 0.5F * tenue : modo == OLA || modo == ONDA || modo == CORTINA ? 0.4F + 0.6F * tenue : 1;
        float[] k = RenderSystem.getShaderColor().clone();
        if (q < 1) {
            RenderSystem.setShaderColor(k[0] * q, k[1] * q, k[2] * q, k[3] * q);
        }
        BufferUploader.drawWithShader(bb.end());
        if (q < 1) {
            RenderSystem.setShaderColor(k[0], k[1], k[2], k[3]);
        }
    }

    /** Un cuadro acostado (uv de -1 a 1; el norte arriba). {@code volteado}: para verlo bien desde abajo. */
    private static void plano(Vec3 c, double r, boolean volteado) {
        float s = volteado ? -1 : 1;
        v(c.add(-r, 0, r), -s, -1);
        v(c.add(r, 0, r), s, -1);
        v(c.add(r, 0, -r), s, 1);
        v(c.add(-r, 0, -r), -s, 1);
    }

    /** Un cuadro que mira a la cámara. */
    private static void frente(Vec3 c, double r) {
        Vec3 x = derecha.scale(r), y = arriba.scale(r);
        v(c.subtract(x).subtract(y), -1, -1);
        v(c.add(x).subtract(y), 1, -1);
        v(c.add(x).add(y), 1, 1);
        v(c.subtract(x).add(y), -1, 1);
    }

    /** Un cuadro parado que gira sobre sí mismo para dar la cara (uv.x de -1 a 1, uv.y de 0 abajo a 1). */
    private static void parado(Vec3 pie, double ancho, double alto) {
        Vec3 n = new Vec3(cam.x - pie.x, 0, cam.z - pie.z);
        n = n.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : n.normalize();
        Vec3 x = new Vec3(n.z, 0, -n.x).scale(ancho);
        v(pie.subtract(x), -1, 0);
        v(pie.add(x), 1, 0);
        v(pie.add(x).add(0, alto, 0), 1, 1);
        v(pie.subtract(x).add(0, alto, 0), -1, 1);
    }

    /** Una tira acostada en el piso desde {@code o} hacia {@code f}. */
    private static void tira(Vec3 o, Vec3 f, double largo, double ancho) {
        Vec3 s = new Vec3(-f.z, 0, f.x).scale(ancho), p = o.add(f.scale(largo));
        v(o.subtract(s), 0, -1);
        v(o.add(s), 0, 1);
        v(p.add(s), 1, 1);
        v(p.subtract(s), 1, -1);
    }

    /** Una cortina de luz en círculo. */
    private static void rueda(Vec3 c, double r, double alto) {
        int n = 56;
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n, b = Math.PI * 2 * (i + 1) / n;
            // ida y vuelta de la textura, para que no se vea dónde cierra
            float u = 0.1F + 0.8F * Math.abs(1 - 2F * i / n), w = 0.1F + 0.8F * Math.abs(1 - 2F * (i + 1) / n);
            Vec3 p = c.add(Math.cos(a) * r, 0, Math.sin(a) * r), q = c.add(Math.cos(b) * r, 0, Math.sin(b) * r);
            v(p, u, 0);
            v(q, w, 0);
            v(q.add(0, alto, 0), w, 1);
            v(p.add(0, alto, 0), u, 1);
        }
    }

    // ------------------------------------------------------------------ cada cuadro

    static void dibujar(RenderLevelStageEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER || magia == null || mc.level == null) {
            return;
        }
        Medidor.empieza(Medidor.MAGIA);
        float pt = e.getPartialTick();
        double ahora = mc.level.getGameTime() + (double) pt;
        float dt = antes < 0 ? 0 : (float) Mth.clamp(ahora - antes, 0, 3);
        antes = ahora;
        cam = e.getCamera().getPosition();
        Vector3f iz = e.getCamera().getLeftVector(), ar = e.getCamera().getUpVector();
        derecha = new Vec3(-iz.x(), -iz.y(), -iz.z());
        arriba = new Vec3(ar.x(), ar.y(), ar.z());
        Matrix4f vista = new Matrix4f(e.getPoseStack().last().pose());
        INVERSA.set(e.getProjectionMatrix()).mul(vista).invert();

        // siempre en la imagen principal (con gráficos "fabulosos" aquí está puesta la de la lluvia, que tira lo que no tapa)
        int lienzo = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        mc.getMainRenderTarget().bindWrite(false);
        PoseStack mv = RenderSystem.getModelViewStack();
        mv.pushPose();
        mv.setIdentity();
        mv.mulPoseMatrix(vista);
        RenderSystem.applyModelViewMatrix();
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enablePolygonOffset();
        RenderSystem.polygonOffset(-1F, -4F);
        float t = (float) (ahora % 72000) / 20F;
        try {
            for (Entity x : mc.level.entitiesForRendering()) {
                if (x instanceof Suceso s) {
                    suceso(s, pt, t, dt);
                } else if (x instanceof Campanero j) {
                    jefe(j, pt, ahora, t, dt);
                } else if (x instanceof Eco c && dt > 0 && R.nextFloat() < dt) {
                    Chispas.soltar(c.position().add(0, 0.9, 0), 1, 0.3, 0.01, 0.03, -0.002F, 22, 0.1F, 0xFFB43A);
                }
            }
            Chispas.mover(dt);
            chispas(t);
            barrera(mc, t);
        } finally {
            Medidor.acaba(Medidor.MAGIA);
            RenderSystem.polygonOffset(0F, 0F);
            RenderSystem.disablePolygonOffset();
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            Malla.mezclaDeSiempre();
            mv.popPose();
            RenderSystem.applyModelViewMatrix();
            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, lienzo);
        }
    }

    /** El borde del reloj: una pared de luz que solo se ve cuando te acercas. */
    private static void barrera(Minecraft mc, float t) {
        Campanero j = Mundo.quien;
        Vec3 c = j == null ? null : j.centroReloj();
        if (c == null || j.dormido() || j.deathTime > 0 || j.despiertoHace < Campanero.CAMPANADA_ENTRADA || mc.player == null) {
            return;
        }
        double dx = mc.player.getX() - c.x, dz = mc.player.getZ() - c.z, d = Math.sqrt(dx * dx + dz * dz), r = 23.4;
        float f = suave(16.5F, 21.5F, (float) d);
        if (f <= 0.01F || d > 29) {
            return;
        }
        double a0 = Math.atan2(dz, dx);
        int n = 20;
        empezar();
        for (int i = 0; i < n; i++) {
            double a = a0 + (i / (double) n - 0.5) * 1.5, b = a0 + ((i + 1) / (double) n - 0.5) * 1.5;
            float u = (float) (a * r), w = (float) (b * r), x = Math.abs(i / (float) n - 0.5F) * 2, y = Math.abs((i + 1) / (float) n - 0.5F) * 2;
            Vec3 p = c.add(Math.cos(a) * r, 0, Math.sin(a) * r), q = c.add(Math.cos(b) * r, 0, Math.sin(b) * r);
            v(p, u, 0, 1, 1, 1, 1 - x * x);
            v(q, w, 0, 1, 1, 1, 1 - y * y);
            v(q.add(0, 7, 0), w, 7, 1, 1, 1, 1 - y * y);
            v(p.add(0, 7, 0), u, 7, 1, 1, 1, 1 - x * x);
        }
        terminar(BARRERA, t, f, (float) (Math.atan2(dz, dx) * r), (float) (mc.player.getY() + 1 - c.y), 0, 0);
    }

    private static float suave(float a, float b, float x) {
        float k = Mth.clamp((x - a) / (b - a), 0, 1);
        return k * k * (3 - 2 * k);
    }

    private static void suceso(Suceso s, float pt, float t, float dt) {
        float e = s.tickCount + pt, dura = Math.max(1, s.dura()), k = Mth.clamp(e / dura, 0, 1);
        Vec3 p = s.getPosition(pt);
        switch (s.tipo()) {
            case Suceso.CARATULA -> {
                Campanero j = s.jefe();
                int h = j == null ? 0 : j.hora();
                float br = j == null ? 0 : j.brillo;
                float muere = j == null || Trucos.muerte(j, pt) <= 0 ? 1 : 1 - suave(226, 256, Trucos.muerte(j, pt));
                empezar();
                plano(p.add(0, 0.045, 0), s.a(), false);
                terminar(CARATULA, t, h, suave(0, 50, e) * muere, h >= 12 ? 1 : 0.28F * (j == null ? 0 : j.fase()), Mth.clamp(br, 0, 1), 0);
            }
            case Suceso.ONDA -> {
                double r = Suceso.radioOnda(e), max = Suceso.radioOnda(dura) + 2;
                float f = 1 - suave(0.7F, 1, k);
                empezar();
                plano(p.add(0, 0.06, 0), max, false);
                terminar(ONDA, t, (float) (r / max), (float) (1.5 / max), 1.15F * f, 0, 0);
                empezar();
                rueda(p.add(0, 0.02, 0), r, 1.0);
                terminar(CORTINA, t, (float) (r * 1.6), 0.95F * f, 0, 0, 0);
                if (dt > 0 && R.nextFloat() < dt * 1.4F) {
                    Chispas.anillo(p, r, 5, 0.12, 0.16, 16, 0.11F, 0xFFD890);
                }
            }
            case Suceso.MANECILLAS -> {
                float f = suave(0, Suceso.AVISO_MANECILLAS, e) * (1 - suave(dura - 10, dura, e));
                for (int m = 0; m < 2; m++) {
                    boolean h = m == 1;
                    double largo = h ? Suceso.LARGO_HORA : Suceso.LARGO_MIN, ancho = h ? 2.3 : 1.8;
                    float crece = h ? 1 : 1;
                    for (int c = 3; c >= 0; c--) {
                        Vec3 d = Combate.adelante(s.angulo(h, e - c * 0.9F));
                        float q = f * (c == 0 ? 1 : 0.24F / c) * crece;
                        empezar();
                        tira(p.add(0, 0.07 + 0.01 * c, 0), d, largo, ancho);
                        terminar(MANECILLA, t, (float) (largo / ancho), q, m, 0, 0);
                        empezar();
                        Vec3 o = p.add(d.scale(0.8)), fin = p.add(d.scale(largo));
                        double alto = h ? Suceso.ALTO_HORA : Suceso.ALTO_MIN;
                        v(o, 0, 0);
                        v(fin, 1, 0);
                        v(fin.add(0, alto, 0), 1, 1);
                        v(o.add(0, alto, 0), 0, 1);
                        terminar(CORTINA, t, (float) largo, q * 1.15F, m, 0, 0);
                    }
                    if (dt > 0 && e > Suceso.AVISO_MANECILLAS) {
                        Vec3 d = Combate.adelante(s.angulo(h, e));
                        for (int i = 0; i < 2; i++) {
                            Chispas.soltar(p.add(d.scale(2 + R.nextDouble() * (largo - 2))).add(0, 0.2, 0), R.nextFloat() < dt ? 1 : 0, 0.1, 0.03, 0.12, 0.004F, 20, 0.11F,
                                    h ? 0x9DB4FF : 0xFFC25A);
                        }
                    }
                }
                empezar();
                frente(p.add(0, 0.8, 0), 3.2);
                terminar(DESTELLO, t, 0.45F * f, t * 0.4F, 0, 0, 0);
            }
            case Suceso.MARCA -> {
                empezar();
                plano(p.add(0, 0.08, 0), s.a(), false);
                terminar(MARCA, t, k, suave(0, 6, e) * (1 - suave(0.96F, 1, k)), 0, 0, 0);
                empezar();
                parado(p, 0.55, 3.2);
                terminar(COLUMNA, t, 6, 0.28F * suave(0, 6, e), 0.12F, 0, 0);
            }
            case Suceso.DESTELLO -> {
                float f = (1 - k) * (1 - k) * 1.5F;
                empezar();
                frente(p, s.a() * (0.55 + 0.45 * Math.sqrt(k)));
                terminar(DESTELLO, t, f, s.getId() * 0.7F + t * 0.3F, 0, 0, 0);
            }
            case Suceso.COLUMNA -> {
                float f = suave(0, 3, e) * (1 - suave(0.55F, 1, k));
                empezar();
                parado(p, s.b(), s.a());
                terminar(COLUMNA, t, s.a() / s.b(), 1.3F * f, 0.36F * (1 - 0.7F * suave(0.3F, 1, k)), 0, 0);
            }
            case Suceso.LANZA -> {
                float baja = Mth.clamp((e - 13) / 6F, 0, 1), y = (1 - baja * baja) * 11;
                float f = suave(0, 6, e) * (1 - suave(24, dura, e));
                empezar();
                parado(p.add(0, y - 0.3, 0), 0.62, 4.8);
                terminar(LANZA, t, 7.7F, f, 0, s.getId() % 7, 0);
                if (baja >= 1 && e < 30) {
                    empezar();
                    frente(p.add(0, 0.3, 0), 2.6);
                    terminar(DESTELLO, t, 1 - (e - 19) / 11F, s.getId(), 0, 0, 0);
                    if (s.estadoVisto == 0) {
                        s.estadoVisto = -1;
                        Destrozo.circulo(p, 2.2, 0.8F);
                        Chispas.soltar(p.add(0, 0.2, 0), 26, 0.1, 0.28, 0.4, 0.03F, 20, 0.12F, 0xFFC25A);
                    }
                }
            }
            case Suceso.GRIETA -> {
                if (s.estadoVisto == 0) {
                    s.estadoVisto = -1;
                    Escombros.linea(p, Combate.adelante(s.giro()), s.a());
                }
                empezar();
                tira(p.add(0, 0.06, 0), Combate.adelante(s.giro()), s.a(), 2.1);
                terminar(GRIETA, t, suave(0, 5, e) * 1.02F, (Mundo.vestida() ? 0.75F : 1.2F) * (1 - suave(0.45F, 1, k)), s.a() / 2.1F, 0, s.b());
            }
            case Suceso.CIELO -> cielo(s, p, e, pt, t);
            case Suceso.PENDULO -> pendulo(s, p, e, dura, t, dt);
            case Suceso.GRAN_CAMPANA -> {
                float cae = Mth.clamp(e / Suceso.CAMPANA_CAE, 0, 1), fuera = 1 - suave(dura - 26, dura, e);
                empezar();
                plano(p.add(0, 0.07, 0), Suceso.CAMPANA_RADIO * s.a() * 1.12, false);
                terminar(DIANA, t, cae, suave(0, 8, e) * fuera, e > Suceso.CAMPANA_CAE ? 1 : 0, 0, 0);
                empezar();
                plano(p.add(0, 33, 0), 21 * s.a(), true);
                terminar(CARATULA, t, 12, suave(0, 18, e) * (1 - suave(56, 84, e)), 1, 0.5F, 1);
                if (e < Suceso.CAMPANA_CAE) {
                    empezar();
                    parado(p, 3.0 * s.a(), 34);
                    terminar(COLUMNA, t, 13, 0.30F * suave(6, 20, e), 0.10F, 0, 0);
                }
            }
            case Suceso.SECTORES -> sectores(s, p, e, dura, t, dt);
            case Suceso.ENGRANE -> {
                float aviso = suave(0, 6, e) * (1 - suave(Suceso.ENGRANE_SALE + 46, Suceso.ENGRANE_SALE + 58, e));
                Vec3 f = Combate.adelante(s.giro());
                empezar();
                tira(p.add(0, 0.065, 0), f, 40, 1.75);
                terminar(CARRIL, t, 40 / 1.75F, 0.9F * aviso, suave(6, Suceso.ENGRANE_SALE + 4, e), 0, 0);
                Vec3 c = p.add(f.scale(Suceso.rodado(e)));
                if (e < Suceso.ENGRANE_SALE + 2) {
                    empezar();
                    plano(c.add(0, 0.08, 0), 5, false);
                    terminar(CRATER, t, suave(0, 12, e), 1.1F * suave(0, 4, e) * (1 - suave(Suceso.ENGRANE_SALE - 2, Suceso.ENGRANE_SALE + 2, e)), s.getId() % 13, 0, 0);
                } else if (dt > 0 && e < dura - 10) {
                    // va dejando su huella
                    if (s.estadoVisto > -1 - s.tickCount / 2) {
                        s.estadoVisto = -1 - s.tickCount / 2;
                        Destrozo.circulo(c.add(f.scale(-1)), 1.9, 0.75F);
                        Escombros.linea(c.add(f.scale(-1.5)), f, 2.5F);
                    }
                    Chispas.soltar(c.add(0, 0.15, 0), R.nextFloat() < dt * 4 ? 5 : 0, 0.25, 0.26, 0.42, 0.035F, 18, 0.12F, 0xFFC25A);
                }
            }
            case Suceso.CRISTAL -> cristal(s, p, e, pt, t, dt);
            case Suceso.SEGUNDERO -> {
                float f = suave(0, 24, e) * (1 - suave(dura - 10, dura, e));
                for (int c = 3; c >= 0; c--) {
                    Vec3 d = Combate.adelante(s.anguloSegundero(e - c * 0.8F));
                    float q = f * (c == 0 ? 1 : 0.22F / c);
                    empezar();
                    tira(p.add(0, 0.07 + 0.01 * c, 0), d, Suceso.SEGUNDERO_LARGO, 1.1);
                    terminar(MANECILLA, t, Suceso.SEGUNDERO_LARGO / 1.1F, q, 1, 0, 0);
                    empezar();
                    Vec3 o = p.add(d.scale(2)), fin = p.add(d.scale(Suceso.SEGUNDERO_LARGO));
                    v(o, 0, 0);
                    v(fin, 1, 0);
                    v(fin.add(0, Suceso.SEGUNDERO_ALTO + 0.1, 0), 1, 1);
                    v(o.add(0, Suceso.SEGUNDERO_ALTO + 0.1, 0), 0, 1);
                    terminar(CORTINA, t, Suceso.SEGUNDERO_LARGO, q * 1.1F, 1, 0, 0);
                }
            }
            case Suceso.SENTENCIA -> sentencia(s, p, e, t, dt);
            case Suceso.OLA_CIELO -> {
                double alto = s.b() > 1.5F ? 44 : 33;
                empezar();
                plano(p.add(0, alto, 0), 92, true);
                terminar(OLA, t, k, s.a() * (s.b() > 0.5F ? 1.25F : 0.95F), s.getId() % 17 + 0.3F, s.b(), 0);
            }
            case Suceso.GOLPE -> {
                empezar();
                plano(p.add(0, 0.075, 0), s.a(), false);
                terminar(CRATER, t, suave(0, 5, e) * 1.1F, (Mundo.vestida() ? 0.7F : 1.25F) * (1 - suave(0.4F, 1, k)), s.getId() % 23 + 0.4F, 0, 0);
                if (s.estadoVisto == 0) {
                    s.estadoVisto = -1;
                    Escombros.circulo(p, s.a());
                    Chispas.soltar(p.add(0, 0.2, 0), (int) (14 * s.a()), s.a() * 0.15, 0.4, 0.5, 0.03F, 26, 0.13F, 0xFFB43A);
                    Chispas.anillo(p, s.a() * 0.4, (int) (12 * s.a()), 0.42, 0.1, 26, 0.13F, 0xFFE0A0);
                }
            }
            default -> {
            }
        }
    }

    /** La manecilla del mundo: el carril por donde va a caer, el golpe de orilla a orilla y la herida, que se calienta hasta reventar. */
    private static void sentencia(Suceso s, Vec3 p, float e, float t, float dt) {
        Vec3 f = Combate.adelante(s.giro());
        float largo = Suceso.SENTENCIA_LARGO, cae = Suceso.SENTENCIA_CAE, q = e - cae, rev = Suceso.SENTENCIA_REVIENTA;
        if (q < 2) {
            empezar();
            tira(p.add(0, 0.065, 0), f, largo, Suceso.SENTENCIA_ANCHO * 1.1);
            terminar(CARRIL, t, largo / (Suceso.SENTENCIA_ANCHO * 1.1F), suave(0, 7, e) * 1.05F, suave(0, cae, e), 0, 0);
            empezar();
            plano(p.add(0, 0.08, 0), 5, false);
            terminar(CRATER, t, suave(0, 12, e), 1.1F * suave(0, 4, e), s.getId() % 13, 0, 0);
            return;
        }
        if (s.estadoVisto == 0) {
            s.estadoVisto = -1;
            Escombros.partir(p, f, largo);
            Destrozo.linea(p, f, largo, 4.6, 1);
            for (int i = 3; i < largo; i += 5) {
                Destrozo.circulo(p.add(f.scale(i + R.nextDouble() * 2)), 2 + R.nextDouble() * 1.6, 0.9F);
                Chispas.soltar(p.add(f.scale(i)).add(0, 0.3, 0), 26, 1.6, 0.34, 0.5, 0.03F, 30, 0.15F, 0xFFC25A);
            }
        }
        // el golpe levanta una cortina de luz a los dos lados
        float g = (float) Math.exp(-q * 0.20F);
        if (g > 0.03F) {
            Vec3 l = new Vec3(-f.z, 0, f.x);
            for (int i = -1; i <= 1; i += 2) {
                Vec3 o = p.add(l.scale(i * (Suceso.SENTENCIA_ANCHO + q * 0.42))), x = o.add(f.scale(largo));
                double alto = 1.2 + 4.5 * g;
                empezar();
                v(o, 0, 0);
                v(x, 1, 0);
                v(x.add(0, alto, 0), 1, 1);
                v(o.add(0, alto, 0), 0, 1);
                terminar(CORTINA, t, largo, 1.5F * g, 0, 0, 0);
            }
            for (int i = 0; i < 5; i++) {
                empezar();
                frente(p.add(f.scale(6 + i * 9.5)).add(0, 0.8, 0), 7 + 3 * g);
                terminar(DESTELLO, t, 1.1F * g, i * 1.3F + t, 0, 0, 0);
            }
        }
        float h = e - rev, ca = h < 0 ? 0.35F + 0.95F * suave(cae + 6, rev, e) : 1.3F * (1 - suave(4, 20, h));
        empezar();
        tira(p.add(0, 0.066, 0), f, largo, Suceso.SENTENCIA_HERIDA * 1.35);
        terminar(GRIETA, t, 1.02F, ca, largo / (Suceso.SENTENCIA_HERIDA * 1.35F), 0, s.getId() % 50);
        if (h >= 0 && h < 20) {
            for (int i = 0; i < 10; i++) {
                float w = h - i * 0.5F, a = w < 0 ? 0 : 1 - suave(3, 15, w);
                if (a <= 0.01F) {
                    continue;
                }
                empezar();
                parado(p.add(f.scale(2.5 + i * 5)), 1.9, 10 + 5 * ((i * 7) % 3));
                terminar(COLUMNA, t + i, 6, 1.1F * a, 0.34F * a, 0, 0);
            }
            if (s.estadoVisto == -1) {
                s.estadoVisto = -2;
                Escombros.linea(p, f, largo);
                for (int i = 2; i < largo; i += 4) {
                    Chispas.soltar(p.add(f.scale(i)).add(0, 0.3, 0), 14, 0.7, 0.2, 0.85, 0.03F, 32, 0.15F, 0xFFC25A);
                }
            }
        }
    }

    /** El péndulo: el reloj de donde cuelga, el carril que va a cortar y la estela de su hoja (la pieza la dibuja SucesoRenderer). */
    private static void pendulo(Suceso s, Vec3 p, float e, float dura, float t, float dt) {
        float fin = Suceso.PENDULO_BAJA + Suceso.PENDULO_PASO * Suceso.PENDULO_PASES, f = suave(0, 16, e) * (1 - suave(fin + 2, dura, e));
        empezar();
        plano(p.add(0, Suceso.EJE + 1.5, 0), 25, true);
        terminar(CARATULA, t, 12, f, 1, 0.4F, 1);
        int n = Suceso.pasePendulo(e);
        float k = (e - Suceso.PENDULO_BAJA) / Suceso.PENDULO_PASO - n;
        for (int q = n; q <= n + 1 && q < Suceso.PENDULO_PASES; q++) {
            // el corte de ahora, y desde que pasa la hoja, el que sigue
            float a = q == n ? (q == 0 ? suave(4, 14, e) : 1) * (1 - suave(0.56F, 0.70F, k)) : suave(0.58F, 0.72F, k);
            if (a <= 0.01F) {
                continue;
            }
            Vec3 d = Combate.adelante(s.planoPendulo(q));
            empezar();
            tira(p.add(d.scale(Suceso.CARRIL + 0.3)).add(0, 0.065, 0), d.scale(-1), Suceso.CARRIL * 2 + 0.6, 1.75);
            terminar(CARRIL, t, (Suceso.CARRIL * 2 + 0.6F) / 1.75F, 0.95F * a * f, q == n ? suave(-0.7F, 0.40F, k) : 0, 0, 0);
        }
        if (k > 0.02F && e < fin) {
            empezar();
            int m = 22;
            for (int i = 0; i < m; i++) {
                float ta = e - i * 0.42F, tb = e - (i + 1) * 0.42F;
                if (tb < Suceso.PENDULO_BAJA) {
                    break;
                }
                float xa = 1 - i / (float) m, xb = 1 - (i + 1) / (float) m;
                float va = Math.min(1, Math.abs(Mth.sin(Mth.clamp((ta - Suceso.PENDULO_BAJA) / Suceso.PENDULO_PASO - Suceso.pasePendulo(ta), 0, 1) * Mth.PI)) * 1.25F);
                v(hoja(s, p, ta, Suceso.BRAZO - 10.5), xa, 0, 1, 1, 1, va);
                v(hoja(s, p, ta, Suceso.BRAZO + 0.1), xa, 1, 1, 1, 1, va);
                v(hoja(s, p, tb, Suceso.BRAZO + 0.1), xb, 1, 1, 1, 1, va);
                v(hoja(s, p, tb, Suceso.BRAZO - 10.5), xb, 0, 1, 1, 1, va);
            }
            terminar(TAJO, t, 1, 1.5F, 0, 0, 0);
            if (dt > 0 && Math.abs(Suceso.anguloPendulo(e)) < 17) {
                Chispas.soltar(hoja(s, p, e, Suceso.BRAZO), 7, 0.5, 0.35, 0.5, 0.03F, 24, 0.14F, 0xFFC25A);
            }
        }
    }

    private static Vec3 hoja(Suceso s, Vec3 p, float t, double largo) {
        double a = Math.toRadians(Suceso.anguloPendulo(t));
        Vec3 f = Combate.adelante(s.planoPendulo(t));
        return p.add(f.x * Math.sin(a) * largo, Suceso.EJE - Math.cos(a) * largo, f.z * Math.sin(a) * largo);
    }

    /** Las horas del piso: cada rebanada avisa, se llena y revienta. */
    private static void sectores(Suceso s, Vec3 p, float e, float dura, float t, float dt) {
        float f = suave(0, 10, e) * (1 - suave(dura - 16, dura, e));
        empezar();
        plano(p.add(0, 25, 0), 30, true);
        terminar(CARATULA, t, 12, f, 1, 0.5F, 1);
        for (int k = 0; k < Suceso.SECTOR_EN.length; k++) {
            float en = Suceso.SECTOR_EN[k], a = Mth.clamp((e - en + Suceso.SECTOR_AVISO) / Suceso.SECTOR_AVISO, 0, 1), q = e - en;
            if (a <= 0 || q > 22) {
                continue;
            }
            float es = q < 0 ? 0 : 1 - suave(2, 20, q), av = q < 0 ? suave(0, 0.15F, a) : 1 - suave(0, 6, q);
            for (int h = 0; h < 12; h++) {
                if (!s.sector(k, h)) {
                    continue;
                }
                empezar();
                double r = Suceso.RADIO;
                int n = 5;
                for (int i = 0; i < n; i++) {
                    float u = -1 + 2F * i / n, w = -1 + 2F * (i + 1) / n;
                    double b = Math.toRadians(h * 30 + 15 * u), c = Math.toRadians(h * 30 + 15 * w);
                    Vec3 y = p.add(Math.sin(b) * 0.5, 0.07, -Math.cos(b) * 0.5), z = p.add(Math.sin(c) * 0.5, 0.07, -Math.cos(c) * 0.5);
                    v(y, u, 0.028F);
                    v(z, w, 0.028F);
                    v(p.add(Math.sin(c) * r, 0.07, -Math.cos(c) * r), w, 1);
                    v(p.add(Math.sin(b) * r, 0.07, -Math.cos(b) * r), u, 1);
                }
                terminar(SECTOR, t, a, es, av, 0, 0);
                if (q >= 0) {
                    double m = Math.toRadians(h * 30);
                    for (int i = 0; i < 3; i++) {
                        double rr = 5 + i * 6.3;
                        float g = 1 - suave(3 + i * 1.5F, 15 + i * 1.5F, q);
                        if (g <= 0.01F || q < i * 1.2F) {
                            continue;
                        }
                        empezar();
                        parado(p.add(Math.sin(m) * rr, 0, -Math.cos(m) * rr), 1.3 + i * 0.55, 9 + 3 * i);
                        terminar(COLUMNA, t + i, 5.5F, 1.15F * g, 0.34F * g, 0, 0);
                    }
                    if (q < 1.5F && dt > 0) {
                        for (int i = 0; i < 3; i++) {
                            Chispas.soltar(p.add(Math.sin(m) * (4 + i * 6), 0.3, -Math.cos(m) * (4 + i * 6)), 12, 1.0, 0.2, 0.8, 0.03F, 30, 0.15F, 0xFFC25A);
                        }
                        if (s.estadoVisto != -10 - k) {
                            s.estadoVisto = -10 - k;
                            for (int z = 0; z < 12; z++) {
                                if (s.sector(k, z)) {
                                    double y = Math.toRadians(z * 30);
                                    Escombros.linea(p.add(Math.sin(y) * 3, 0, -Math.cos(y) * 3), new Vec3(Math.sin(y), 0, -Math.cos(y)), 16);
                                    Destrozo.circulo(p.add(Math.sin(y) * 15.5, 0, -Math.cos(y) * 15.5), 4.4, 0.9F);
                                    Destrozo.circulo(p.add(Math.sin(y) * 8, 0, -Math.cos(y) * 8), 2.6, 0.9F);
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    /** La última campanada: un reloj enorme en el cielo y las manecillas colgadas sobre la arena. */
    private static void cielo(Suceso s, Vec3 p, float e, float pt, float t) {
        int est = s.estado();
        float u = est == Suceso.CUELGAN ? 0 : s.desdeEstado + pt;
        float f = est == Suceso.CUELGAN ? 1 : 1 - suave(est == Suceso.CAEN ? 14 : 4, 34, u);
        Vec3 c = p.add(0, 30, 0);
        empezar();
        plano(c, 46, true);
        terminar(CARATULA, t, 12, suave(0, 40, e) * f, 1, 0.5F + 0.5F * Mth.sin(t * 3), 1);
        float falta = Mth.clamp(e / Math.max(1, s.dura()), 0, 1);
        for (int m = 0; m < 2; m++) {
            // las dos manecillas del cielo llegan juntas a las doce
            float a = (1 - falta) * (m == 0 ? -330 : -60) + 180;
            empezar();
            tira(c.add(0, -0.4 - 0.2 * m, 0), Combate.adelante(a), m == 0 ? 36 : 25, m == 0 ? 3.6 : 4.2);
            terminar(MANECILLA, t, m == 0 ? 10 : 6, 0.95F * suave(10, 40, e) * f, m, 0, 0);
        }
        int n = 44;
        for (int i = 0; i < n; i++) {
            float sale = suave(4 + i * 0.7F, 16 + i * 0.7F, e);
            if (sale <= 0) {
                continue;
            }
            double a = i * 2.39996 + s.b(), r = 2.5 + 18.5 * Math.sqrt((i + 0.5) / n), az = Mth.frac(Math.sin(i * 12.9898) * 43758.5453);
            double y = 7.5 + az * 5 + Math.sin(t * 0.8 + i) * 0.12 + (1 - sale) * 6;
            float fu = sale, rojo = suave(0.55F, 1, falta) * (0.6F + 0.4F * Mth.sin(t * 14 + i));
            if (est == Suceso.CAEN) {
                float q = Mth.clamp((u - (float) az * 2.5F) / 4F, 0, 1);
                y = y * (1 - q * q) - 0.3 * q;
                fu = 1 - suave(12, 34, u);
            } else if (est == Suceso.ROTAS) {
                y += u * u * 0.012;
                fu = 1 - suave(2 + (float) az * 10, 14 + (float) az * 14, u);
                rojo = 0;
            }
            if (fu <= 0.01F) {
                continue;
            }
            Vec3 q = p.add(Math.cos(a) * r, y, Math.sin(a) * r);
            if (est == Suceso.CAEN && u > 5 && s.estadoVisto == Suceso.CAEN && (s.cuando[i / 32] >> i % 32 & 1) != 0 && y < 1.5) {
                s.cuando[i / 32] &= ~(1 << i % 32);                            // cada lanza, un solo hoyo
                Destrozo.circulo(new Vec3(q.x, p.y, q.z), 2.4 + az * 1.6, 0.95F);
            }
            empezar();
            parado(q, 0.62, 4.8);
            terminar(LANZA, t, 7.7F, fu, rojo, i % 7, 0);
            if (est == Suceso.CAEN && u > 4 && u < 18) {
                empezar();
                frente(new Vec3(q.x, p.y + 0.4, q.z), 3.4);
                terminar(DESTELLO, t, 1.2F * (1 - (u - 4) / 14F), i, 0, 0, 0);
            }
        }
    }

    /** Lo que rodea a una campana de cristal: su aro en el piso y, en la que toca, una columna para verla de lejos y el hilo que lo protege a él. */
    private static void cristal(Suceso s, Vec3 p, float e, float pt, float t, float dt) {
        boolean fuera = (s.estado() & (Suceso.ROTO | Suceso.APAGADO)) != 0, lista = !fuera && (s.estado() & Suceso.PRENDIDO) != 0;
        double y = SucesoRenderer.flota(s, e);
        for (int i = 0; i < 3; i++) {
            if (s.cuando[i] == s.tickCount && s.estadoVisto <= i) {
                s.estadoVisto = i + 1;
                Chispas.soltar(p.add(0, y + 1.3, 0), i == 2 ? 60 : 24, 0.7, 0.30, 0.20, 0.022F, 26, 0.12F, 0xBFE8FF);
            }
        }
        if (fuera) {
            return;
        }
        float f = suave(18 + s.a() * 2.5F, 30 + s.a() * 2.5F, e), k = lista ? suave(0, 8, e - s.prendio) : 0;
        empezar();
        plano(p.add(0, 0.075, 0), lista ? 2.6 : 2.0, false);
        terminar(MARCA, t, lista ? 0.25F + 0.25F * Mth.sin(t * 6) : 0.1F, f * (0.25F + 0.95F * k), lista ? 1 : 0, 0, 0);
        if (!lista) {
            return;
        }
        empezar();
        parado(p, 1.3, 30);
        terminar(COLUMNA, t, 23, 0.55F * k * (0.85F + 0.15F * Mth.sin(t * 9)), 0.14F, 0, 0);
        empezar();
        frente(p.add(0, y + 1.3, 0), 4.4);
        terminar(DESTELLO, t, 0.55F * k, t * 0.3F, 0, 0, 0);
        Campanero j = s.jefe();
        Vec3 a = p.add(0, y + 1.2, 0), b = j == null ? null : Huesos.posicion(j, "luz", pt);
        if (b != null) {
            // el hilo de luz: una tira que da la cara, con un poco de panza
            Vec3 an = a;
            int n = 14;
            empezar();
            for (int i = 1; i <= n; i++) {
                float u = i / (float) n;
                Vec3 q = a.lerp(b, u).add(0, -Mth.sin(u * Mth.PI) * 0.9 + Math.sin(u * 9 - t * 7) * 0.12, 0);
                Vec3 l = q.subtract(an).cross(an.subtract(cam)).normalize().scale(0.34);
                v(an.subtract(l), (i - 1) / (float) n, -1);
                v(an.add(l), (i - 1) / (float) n, 1);
                v(q.add(l), u, 1);
                v(q.subtract(l), u, -1);
                an = q;
            }
            terminar(HILO, t, (float) a.distanceTo(b), k, 0, 0, 0);
        }
        if (dt > 0 && R.nextFloat() < dt * 0.8F) {
            Chispas.soltar(p.add(0, y + 1.3, 0), 1, 1.3, 0.02, 0.05, -0.002F, 30, 0.10F, 0xBFE8FF);
        }
    }

    private static void jefe(Campanero j, float pt, double ahora, float t, float dt) {
        if (j.isInvisible()) {
            return;
        }
        if (j.dormido() || j.deathTime <= 0 && j.despiertoHace + pt < 24) {
            // bajo sus pies, el reloj parado: apenas se ve, y deja claro que cuelga en el aire
            float q = j.dormido() ? 0.42F : 0.42F * (1 - suave(0, 24, j.despiertoHace + pt));
            RenderSystem.setShaderColor(q, q, q, q);
            empezar();
            plano(j.getPosition(pt).add(0, 0.07, 0), 5.2, false);
            terminar(CARATULA, 0, 0, 1, 0, 0, 0);
            RenderSystem.setShaderColor(1, 1, 1, 1);
        }
        if (j.dormido()) {
            return;
        }
        Vec3 luz = Huesos.posicion(j, "luz", pt), mano = Huesos.posicion(j, "arma", pt), punta = Huesos.posicion(j, "punta", pt);
        float muere = Trucos.muerte(j, pt), vive = muere <= 0 ? 1 : 1 - suave(139, 141, muere);
        if (luz != null && vive > 0) {
            float base = j.dormido() ? 0 : 0.20F + 0.05F * Mth.sin(t * 2.3F) + 0.07F * j.fase() + (j.detenido() ? 0.5F + 0.25F * Mth.sin(t * 9) : 0);
            // en su última escena, sin encandilar: lo que importa es verlo a él
            float f = (base + j.brillo) * vive * (muere > 0 ? 0.38F : 1);
            if (f > 0.01F) {
                RenderSystem.disableDepthTest();                                // el resplandor no se corta con la propia campana
                boolean tapado = tapado(j, luz);
                if (tapado) {
                    RenderSystem.enableDepthTest();
                }
                empezar();
                frente(luz, 2.6 + 2.2 * Math.min(1.6, j.brillo) + (j.detenido() ? 1.6 : 0));
                terminar(DESTELLO, t, f, t * 0.25F, 0, 0, 0);
                RenderSystem.enableDepthTest();
            }
            if (!j.dormido() && dt > 0 && R.nextFloat() < dt * (0.45F + 0.35F * j.fase() + (j.detenido() ? 2 : 0))) {
                Chispas.soltar(luz, 1, 0.25, 0.025, 0.05, j.detenido() ? -0.001F : -0.0025F, 46, 0.11F, 0xFFB43A);
            }
        }
        if (mano == null || punta == null) {
            return;
        }
        ArrayDeque<Filo> d = ESTELAS.computeIfAbsent(j, k -> new ArrayDeque<>());
        Filo u = d.peekLast();
        if (u == null || ahora - u.t > 0.05) {
            double v = u == null ? 0 : punta.distanceTo(u.punta) / Math.max(0.05, ahora - u.t) * 20;
            // solo deja estela cuando corta de verdad (se mide la velocidad de la punta)
            float fu = u == null || punta.distanceTo(u.punta) > 9 ? 0 : (float) Mth.clamp((v - 16) / 34, 0, 1);
            d.addLast(new Filo(mano, punta, ahora, u == null ? fu : Math.max(fu, u.fuerza * 0.55F)));
        }
        while (!d.isEmpty() && ahora - d.peekFirst().t > 7) {
            d.removeFirst();
        }
        float mas = 0;
        for (Filo f : d) {
            mas = Math.max(mas, f.fuerza);
        }
        if (d.size() < 3 || mas < 0.02F || vive <= 0) {
            return;
        }
        empezar();
        Filo a = null;
        for (Iterator<Filo> it = d.iterator(); it.hasNext();) {
            Filo b = it.next();
            if (a != null) {
                // entre dos cuadros, ocho pasos girando: aunque vaya a pocos FPS la estela sale redonda
                for (int i = 0; i < 8; i++) {
                    Filo p = medio(a, b, i / 8F), q = medio(a, b, (i + 1) / 8F);
                    float x = (float) (1 - (ahora - p.t) / 7), y = (float) (1 - (ahora - q.t) / 7);
                    v(p.mano, x, 0, 1, 1, 1, p.fuerza);
                    v(p.punta, x, 1, 1, 1, 1, p.fuerza);
                    v(q.punta, y, 1, 1, 1, 1, q.fuerza);
                    v(q.mano, y, 0, 1, 1, 1, q.fuerza);
                }
            }
            a = b;
        }
        terminar(TAJO, t, 1, 1.25F, 0, 0, 0);
    }

    private static Filo medio(Filo a, Filo b, float k) {
        Vec3 m = a.mano.lerp(b.mano, k), da = a.punta.subtract(a.mano), db = b.punta.subtract(b.mano), u = da.normalize(), w = db.normalize();
        // gira la hoja por el camino más corto (un arco de verdad, no una recta entre las dos puntas)
        double l = Mth.lerp(k, da.length(), db.length()), g = Math.acos(Mth.clamp(u.dot(w), -1, 1)), s = Math.sin(g);
        Vec3 d = s < 1.0E-3 ? w : u.scale(Math.sin((1 - k) * g) / s).add(w.scale(Math.sin(k * g) / s));
        return new Filo(m, m.add(d.scale(l)), Mth.lerp(k, a.t, b.t), Mth.lerp(k, a.fuerza, b.fuerza));
    }

    /** ¿Hay pared entre la cámara y ese punto? */
    private static boolean tapado(Entity e, Vec3 p) {
        return e.level().clip(new net.minecraft.world.level.ClipContext(cam, p, net.minecraft.world.level.ClipContext.Block.VISUAL,
                net.minecraft.world.level.ClipContext.Fluid.NONE, e)).getType() != net.minecraft.world.phys.HitResult.Type.MISS;
    }

    private static void chispas(float t) {
        if (Chispas.VIVAS.isEmpty()) {
            return;
        }
        empezar();
        for (Chispas.Una u : Chispas.VIVAS) {
            float k = u.edad / u.vida, a = Math.min(1, k * 8) * (1 - k * k);
            Vec3 c = new Vec3(u.x, u.y, u.z), m = new Vec3(u.vx, u.vy, u.vz);
            // se estiran hacia donde van
            double largo = Math.min(5, 1 + m.length() * 9);
            Vec3 y = arriba;
            if (m.lengthSqr() > 1.0E-4) {
                Vec3 q = derecha.scale(m.dot(derecha)).add(arriba.scale(m.dot(arriba)));
                y = q.lengthSqr() < 1.0E-6 ? arriba : q.normalize();
            }
            Vec3 x = y.cross(c.subtract(cam)).normalize().scale(u.tam * 2), z = y.scale(u.tam * 2 * largo);
            v(c.subtract(x).subtract(z), -1, -1, u.r, u.g, u.b, a);
            v(c.add(x).subtract(z), 1, -1, u.r, u.g, u.b, a);
            v(c.add(x).add(z), 1, 1, u.r, u.g, u.b, a);
            v(c.subtract(x).add(z), -1, 1, u.r, u.g, u.b, a);
        }
        terminar(MOTA, t, 0, 0, 0, 0, 0);
    }

    // ------------------------------------------------------------------ el tiempo detenido

    static void congelar(RenderLevelStageEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || congelado == null || mc.level == null) {
            return;
        }
        Campanero j = null;
        for (Entity x : mc.level.entitiesForRendering()) {
            if (x instanceof Campanero c && c.desdeDetenido >= 0) {
                j = c;
            }
        }
        if (j == null) {
            return;
        }
        float pt = e.getPartialTick(), q = j.desdeDetenido + pt;
        float radio = q > 40 ? 600 : (float) (2 + 1.1 * Math.pow(q, 1.9) * 0.35 + q * 1.2);
        float fuerza = j.detenido() ? suave(0, 2, q) : 1 - suave(0, 12, j.desdeSuelto + pt);
        if (fuerza <= 0.001F) {
            return;
        }
        Medidor.empieza(Medidor.CONGELADO);
        RenderTarget m = mc.getMainRenderTarget();
        if (copia == null || copia.width != m.width || copia.height != m.height) {
            if (copia != null) {
                copia.destroyBuffers();
            }
            copia = new TextureTarget(m.width, m.height, true, Minecraft.ON_OSX);
        }
        copia.copyDepthFrom(m);
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, m.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, copia.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, m.width, m.height, 0, 0, copia.width, copia.height, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
        m.bindWrite(false);
        Vec3 c = j.centroDetenido.subtract(e.getCamera().getPosition());
        congelado.setSampler("Escena", copia.getColorTextureId());
        congelado.setSampler("Profundo", copia.getDepthTextureId());
        congelado.safeGetUniform("Inversa").set(INVERSA);
        congelado.safeGetUniform("Centro").set((float) c.x, (float) c.y, (float) c.z);
        congelado.safeGetUniform("Radio").set(radio);
        congelado.safeGetUniform("Fuerza").set(fuerza);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.disableBlend();
        RenderSystem.setShader(() -> congelado);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        b.vertex(0, 0, 0).endVertex();
        b.vertex(1, 0, 0).endVertex();
        b.vertex(1, 1, 0).endVertex();
        b.vertex(0, 1, 0).endVertex();
        BufferUploader.drawWithShader(b.end());
        Malla.mezclaDeSiempre();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
        Medidor.acaba(Medidor.CONGELADO);
    }
}
