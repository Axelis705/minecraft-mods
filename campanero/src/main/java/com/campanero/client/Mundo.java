package com.campanero.client;

import com.axeliscore.combat.Combate;
import com.campanero.Campanero;
import com.campanero.CampaneroMod;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.Util;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * (Cliente) Las épocas de la pelea, como en una pantalla verde: todo lo que queda fuera de la arena se cambia por otro lugar. Solo se ve: los
 * bloques de verdad siguen ahí. 1 = el pasado (fase 1), 2 = el futuro (fase 2), 3 = la caída entre las épocas (fase 3), 0 = el mundo normal.
 * Lo que hay en cada una y cómo se mueve está en {@code assets/campanero/epocas/*.json} (lo acomoda {@code herramientas/escenarios.py}).
 */
public final class Mundo {
    /** (Pruebas) Sin escenarios. */
    static boolean apagado;
    private static final String[] NOMBRES = {null, "pasado", "futuro", "caida"};
    /** Cuántos ticks tarda en llegar cada una. */
    private static final float[] TARDA = {70, 84, 84, 50};
    /** Radio de la arena que se queda. */
    static final float RADIO = 24.5F;
    private static ShaderInstance cielo, epoca;
    private static RenderTarget copia;
    private static boolean hecho;
    private static CloudStatus nubes;

    static Campanero quien;
    private static int actual, anterior, pendiente, espera;
    /** Ticks desde que empezó el último cambio. */
    private static float desde = 999;
    private static Vec3 centro = Vec3.ZERO;
    private static float rumbo;
    /** El reloj de la época (en segundos): se para cuando se para el tiempo. */
    private static double reloj, enEpoca;
    private static double antes = -1;
    private static float anda = 1, rayo;
    private static final Matrix4f VISTA = new Matrix4f(), INVERSA = new Matrix4f();
    private static final Vector3f SOL = new Vector3f(0, 1, 0);

    private Mundo() {
    }

    // ------------------------------------------------------------------ lo que hay en cada época

    private static final class Pieza {
        String m, t;
        float az, d, y, s, giro, vel, desde, tarda, br, orbita, ladea, incl, tumba, rueda, sube, eje, azar;
        float[] mece, tramo, corte, crece;
        boolean cuelga;
    }

    private static final List<List<Pieza>> PIEZAS = new ArrayList<>(List.of(List.of(), List.of(), List.of(), List.of()));
    private static boolean leidas;
    private static final ArrayDeque<String> POR_SUBIR = new ArrayDeque<>();

    private static float f(JsonObject o, String k, float si) {
        return o.has(k) ? o.get(k).getAsFloat() : si;
    }

    private static float[] v(JsonObject o, String k) {
        if (!o.has(k)) {
            return null;
        }
        JsonArray a = o.getAsJsonArray(k);
        float[] r = new float[a.size()];
        for (int i = 0; i < r.length; i++) {
            r[i] = a.get(i).getAsFloat();
        }
        return r;
    }

    static ResourceLocation textura(String t, boolean luz) {
        return new ResourceLocation(CampaneroMod.MODID, "textures/" + (t.equals("enseres") ? "entity/enseres" : "epocas/" + t) + (luz ? "_luz" : "") + ".png");
    }

    /** Lee los escenarios y va cargando sus piezas desde que se ve al jefe (dormido), para que nada se trabe a media pelea. */
    private static void leer() {
        if (leidas) {
            return;
        }
        leidas = true;
        Minecraft mc = Minecraft.getInstance();
        for (int e = 1; e < NOMBRES.length; e++) {
            List<Pieza> l = new ArrayList<>();
            try (InputStreamReader in = new InputStreamReader(mc.getResourceManager().open(new ResourceLocation(CampaneroMod.MODID, "epocas/" + NOMBRES[e] + ".json")))) {
                for (JsonElement x : JsonParser.parseReader(in).getAsJsonArray()) {
                    JsonObject o = x.getAsJsonObject();
                    Pieza p = new Pieza();
                    p.m = o.get("m").getAsString();
                    p.t = o.get("t").getAsString();
                    p.az = f(o, "az", 0);
                    p.d = f(o, "d", 0);
                    p.y = f(o, "y", 0);
                    p.s = f(o, "s", 1);
                    p.giro = f(o, "giro", 0);
                    p.vel = f(o, "vel", 0);
                    p.desde = f(o, "desde", 100);
                    p.tarda = f(o, "tarda", 0);
                    p.br = f(o, "br", 1.2F);
                    p.orbita = f(o, "orbita", 0);
                    p.ladea = f(o, "ladea", 0);
                    p.incl = f(o, "incl", 0);
                    p.tumba = f(o, "tumba", 0);
                    p.rueda = f(o, "rueda", 0);
                    p.sube = f(o, "sube", 0);
                    p.eje = f(o, "eje", 0);
                    p.mece = v(o, "mece");
                    p.tramo = v(o, "tramo");
                    p.corte = v(o, "corte");
                    p.crece = v(o, "crece");
                    p.cuelga = o.has("cuelga");
                    p.azar = l.size() * 1.7F;
                    l.add(p);
                    if (!POR_SUBIR.contains(p.m)) {
                        POR_SUBIR.add(p.m);
                    }
                }
            } catch (IOException | RuntimeException ex) {
                CampaneroMod.LOGGER.error("No se pudo leer la época {}", NOMBRES[e], ex);
            }
            PIEZAS.set(e, l);
        }
        List<String> todas = List.copyOf(POR_SUBIR);
        CompletableFuture.runAsync(() -> todas.forEach(Malla::de), Util.backgroundExecutor()).exceptionally(ex -> {
            CampaneroMod.LOGGER.error("No se pudieron cargar las piezas de las épocas", ex);
            return null;
        });
        for (String t : new String[] {"pasado", "futuro", "caida"}) {
            for (boolean b : new boolean[] {false, true}) {
                mc.getTextureManager().preload(textura(t, b), Util.backgroundExecutor());
            }
        }
    }

    static void registrar(RegisterShadersEvent e) throws IOException {
        leidas = false;
        POR_SUBIR.clear();
        e.registerShader(new ShaderInstance(e.getResourceProvider(), new ResourceLocation(CampaneroMod.MODID, "cielo"), DefaultVertexFormat.POSITION), s -> cielo = s);
        e.registerShader(new ShaderInstance(e.getResourceProvider(), new ResourceLocation(CampaneroMod.MODID, "epoca"), Malla.formato()), s -> epoca = s);
    }

    // ------------------------------------------------------------------ cuál toca

    /** La época que se ve (para las pruebas): 0 = el mundo normal. */
    public static int epocaActual() {
        return actual;
    }

    /** Qué tanto ya llegó (0..1). */
    private static float llego(float pt) {
        return Mth.clamp((desde + pt) / TARDA[actual], 0, 1);
    }

    private static int quiere(Campanero j) {
        if (j == null || j.dormido() || j.deathTime >= 140 || j.centroReloj() == null) {          // sin saber dónde está su reloj, nada
            return 0;
        }
        if (j.deathTime == 0 && j.despiertoHace < Campanero.CAMPANADA_ENTRADA) {
            return 0;
        }
        return Mth.clamp(j.fase(), 0, 2) + 1;
    }

    static void tick(TickEvent.ClientTickEvent ev) {
        if (ev.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (nubes != null) {
            devolverNubes(mc);
        }
        if (mc.level == null || mc.player == null) {
            actual = anterior = pendiente = 0;
            desde = 999;
            quien = null;
            antes = -1;
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        Campanero j = null;
        for (Entity x : mc.level.entitiesForRendering()) {
            if (x instanceof Campanero c && c.distanceToSqr(mc.player) < 64 * 64 && (j == null || c.distanceToSqr(mc.player) < j.distanceToSqr(mc.player))) {
                j = c;
            }
        }
        quien = j;
        desde++;
        if (j != null) {
            leer();
            if (!POR_SUBIR.isEmpty() && mc.level.getGameTime() % 2 == 0 && Malla.subirSiEsta(POR_SUBIR.peekFirst())) {
                POR_SUBIR.removeFirst();
            }
        }
        int q = quiere(j);
        if (q != pendiente) {
            // al cambiar de fase, espera a que le reviente la grieta
            espera = q > 1 && pendiente > 0 && pendiente < q && actual != 0 ? Campanero.ESTALLA_FASE - 2 : 0;
            pendiente = q;
        }
        if (pendiente != actual && espera-- <= 0) {
            anterior = desde < TARDA[actual] * 0.4F ? anterior : actual;
            actual = pendiente;
            desde = 0;
            enEpoca = 0;
            if (j != null && j.centroReloj() != null) {
                centro = j.centroReloj();
                rumbo = j.rumboReloj();
            }
            Ambiente.cambio(anterior, actual);
        }
        if (j != null && actual > 0 && pendiente == actual && j.centroReloj() != null) {
            centro = j.centroReloj();
            rumbo = j.rumboReloj();
        }
        rayo *= 0.80F;
        if (actual == 3 && anda > 0.5F && mc.level.random.nextInt(75) == 0) {
            rayo = 1;
        } else if (rayo > 0.3F && mc.level.random.nextInt(4) == 0) {
            rayo = 1;
        }
        Ambiente.tick(j, actual, anda);
        if (actual == 3 && anda > 0.5F) {
            // el aire que pasa volando hacia arriba
            for (int i = 0; i < 3; i++) {
                double a = mc.level.random.nextDouble() * Math.PI * 2, r = 6 + mc.level.random.nextDouble() * 20;
                Chispas.soltar(centro.add(Math.cos(a) * r, -2 + mc.level.random.nextDouble() * 4, Math.sin(a) * r), 1, 0.2, 0.02, 1.2, 0F, 16, 0.055F, mc.level.random.nextBoolean() ? 0xFFC27A : 0xA9BCFF);
            }
        }
    }

    private static void devolverNubes(Minecraft mc) {
        CloudStatus n = nubes;
        nubes = null;
        mc.options.cloudStatus().set(n);
    }

    // ------------------------------------------------------------------ dibujar

    /** ¿Hay algo de otra época que ver? */
    private static boolean hay(float pt) {
        return !apagado && cielo != null && epoca != null && (actual > 0 || anterior > 0 && llego(pt) < 1) && !com.axeliscore.rendimiento.client.ShadersAjenos.enUso();
    }

    static void dibujar(RenderLevelStageEvent e) {
        RenderLevelStageEvent.Stage s = e.getStage();
        Minecraft mc = Minecraft.getInstance();
        if (s == RenderLevelStageEvent.Stage.AFTER_SKY) {
            hecho = false;
            if (hay(e.getPartialTick()) && nubes == null && mc.options.cloudStatus().get() != CloudStatus.OFF) {
                nubes = mc.options.cloudStatus().get();                       // las nubes de Minecraft pasarían por en medio
                mc.options.cloudStatus().set(CloudStatus.OFF);
                mc.getMainRenderTarget().bindWrite(false);
            }
            return;
        }
        if (s == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            if (nubes != null) {
                devolverNubes(mc);
                mc.getMainRenderTarget().bindWrite(false);
            }
            return;
        }
        // después de los bloques y antes de las entidades; si otro mod dibuja los bloques a su manera y no avisa, después de las entidades
        if (hecho || s != RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS && s != RenderLevelStageEvent.Stage.AFTER_ENTITIES || mc.level == null) {
            return;
        }
        hecho = true;
        float pt = e.getPartialTick();
        double ahora = mc.level.getGameTime() + (double) pt;
        float dt = antes < 0 ? 0 : (float) Mth.clamp(ahora - antes, 0, 3) / 20F;
        antes = ahora;
        boolean quieto = quien != null && quien.detenido();
        anda += ((quieto ? 0 : 1) - anda) * Math.min(1, dt * (quieto ? 9 : 2.5F));
        reloj += dt * anda;
        enEpoca += dt * anda;
        VISTA.set(e.getPoseStack().last().pose());
        Vec3 dir = direccionSol();
        VISTA.transformDirection(SOL.set((float) dir.x, (float) dir.y, (float) dir.z));
        if (!hay(pt)) {
            return;
        }
        medir();
        fondo(mc, e, pt, dir);
        edificios(mc, e, pt);
    }

    /** Si la computadora no alcanza (menos de 40 cuadros por segundo varios segundos seguidos), deja de dibujar lo que está más lejos. */
    private static void medir() {
        long n = System.nanoTime();
        float ms = (n - cuadro) / 1.0E6F;
        cuadro = n;
        if (ms > 400) {
            return;
        }
        promedio += (ms - promedio) * 0.02F;
        lentos = promedio > 25 ? lentos + 1 : 0;
        if (lentos > 120 && !ligero) {
            ligero = true;
            CampaneroMod.LOGGER.info("CAMPANERO_EPOCAS ligero: {} ms por cuadro", Math.round(promedio));
        }
    }

    private static long cuadro;
    private static float promedio = 12;
    private static int lentos;
    private static boolean ligero;

    private static Vec3 direccionSol() {
        Vec3 h = Combate.adelante(rumbo + 194);
        double a = Math.toRadians(9);
        return new Vec3(h.x * Math.cos(a), Math.sin(a), h.z * Math.cos(a));
    }

    private static void fondo(Minecraft mc, RenderLevelStageEvent e, float pt, Vec3 sol) {
        RenderTarget m = mc.getMainRenderTarget();
        if (copia == null || copia.width != m.width || copia.height != m.height) {
            if (copia != null) {
                copia.destroyBuffers();
            }
            copia = new TextureTarget(m.width, m.height, true, Minecraft.ON_OSX);
        }
        int lienzo = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        copia.copyDepthFrom(m);
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, m.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, copia.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, m.width, m.height, 0, 0, copia.width, copia.height, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, lienzo);
        Vec3 cam = e.getCamera().getPosition(), c = cam.subtract(centro);
        Vec3 h = new Vec3(-c.x, 0, -c.z);
        h = h.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : h.normalize();
        INVERSA.set(e.getProjectionMatrix()).mul(VISTA).invert();
        cielo.setSampler("Escena", copia.getColorTextureId());
        cielo.setSampler("Profundo", copia.getDepthTextureId());
        cielo.safeGetUniform("Inversa").set(INVERSA);
        cielo.safeGetUniform("Camara").set((float) c.x, (float) c.y, (float) c.z, RADIO);
        cielo.safeGetUniform("Epoca").set((float) actual, (float) anterior, llego(pt), (float) (reloj % 4000));
        cielo.safeGetUniform("Sol").set((float) sol.x, (float) sol.y, (float) sol.z, com.axeliscore.fx.client.Brillos.oscuridad(mc.level, BlockPos.containing(centro).above(3)));
        cielo.safeGetUniform("Hacia").set((float) h.x, (float) h.y, (float) h.z, rayo);
        BufferUploader.reset();
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_ALWAYS);
        RenderSystem.depthMask(true);
        RenderSystem.disableCull();
        RenderSystem.disableBlend();
        RenderSystem.setShader(() -> cielo);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        b.vertex(0, 0, 0).endVertex();
        b.vertex(1, 0, 0).endVertex();
        b.vertex(1, 1, 0).endVertex();
        b.vertex(0, 1, 0).endVertex();
        BufferUploader.drawWithShader(b.end());
        Malla.mezclaDeSiempre();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.enableCull();
    }

    private static void edificios(Minecraft mc, RenderLevelStageEvent e, float pt) {
        float k = llego(pt);
        Vec3 o = centro.subtract(e.getCamera().getPosition());
        Malla.empezarEpoca(epoca, e.getProjectionMatrix());
        try {
            if (k < 1 && anterior > 0) {
                grupo(e, o, anterior, 1, k, reloj);
            }
            if (actual > 0) {
                grupo(e, o, actual, k, 0, enEpoca);
            }
        } finally {
            Malla.terminarEpoca(epoca);
        }
    }

    private static final Matrix4f M = new Matrix4f();
    private static final Vector3f ARRIBA = new Vector3f(), C = new Vector3f();

    private static void grupo(RenderLevelStageEvent e, Vec3 o, int cual, float entra, float sale, double t) {
        VISTA.transformDirection(ARRIBA.set(0, 1, 0));
        epoca.safeGetUniform("Sol").set(SOL.x, SOL.y, SOL.z, (float) cual);
        epoca.safeGetUniform("Arriba").set(ARRIBA.x, ARRIBA.y, ARRIBA.z, (float) (t % 4000));
        Matrix4f pr = e.getProjectionMatrix();
        float px = pr.m00(), py = pr.m11(), hx = (float) Math.sqrt(px * px + 1), hy = (float) Math.sqrt(py * py + 1);
        String tex = null;
        for (Pieza p : PIEZAS.get(cual)) {
            Malla a = Malla.siEsta(p.m);
            if (a == null || ligero && p.d > 92) {
                continue;
            }
            matriz(p, t, entra, sale, o, M);
            M.transformPosition(C.set(a.medio));
            float r = a.radio * p.s;
            if (C.z > r || (Math.abs(C.x) * px + C.z) / hx > r || (Math.abs(C.y) * py + C.z) / hy > r) {
                continue;
            }
            if (!p.t.equals(tex)) {
                tex = p.t;
                Malla.texturaEpoca(epoca, textura(tex, false), textura(tex, true));
            }
            if (p.corte == null) {
                epoca.safeGetUniform("Corte").set(-999F, 999F, 0F, 0F);
            } else {
                float arriba = p.crece == null ? p.corte[1] : Mth.lerp((float) Math.min(1, t / p.crece[2]), p.crece[0], p.crece[1]);
                epoca.safeGetUniform("Corte").set(p.corte[0], arriba, p.corte[2], p.corte[3]);
            }
            epoca.safeGetUniform("Ajuste").set(p.br, sale <= 0 ? 0 : actual == 3 ? 0 : Mth.clamp(sale * 1.5F - p.tarda * 0.4F, 0, 1), 1F, p.azar);
            a.dibujarEpoca(epoca, M);
        }
    }

    /** Dónde está una pieza en ese momento (las mismas cuentas que {@code herramientas/mirador.py}). */
    private static void matriz(Pieza p, double t, float entra, float sale, Vec3 o, Matrix4f m) {
        double az = rumbo + p.az + p.orbita * t, y = p.y;
        if (p.tramo != null) {
            y = p.tramo[0] + Mth.positiveModulo(p.y - p.tramo[0] + p.sube * t, p.tramo[1]);
        }
        if (entra < 1) {
            float k = 1 - Mth.clamp((entra - p.tarda) / Math.max(0.05F, 1 - p.tarda), 0, 1);
            y -= k * k * k * p.desde;
        }
        if (sale > 0) {
            // al caer, lo de antes se va volando hacia arriba; si no, se hunde mientras se deshace
            y += actual == 3 ? sale * sale * 420 * (1.25 - p.tarda) : -sale * sale * 26;
        }
        Vec3 f = Combate.adelante((float) az).scale(p.d);
        m.set(VISTA).translate((float) (o.x + f.x), (float) (o.y + y), (float) (o.z + f.z)).rotateY(rad(-az + p.giro + p.vel * t));
        if (p.cuelga) {
            float c = 26 * p.s / 16;
            m.translate(0, c, 0).rotateX(rad(p.mece[0] * Math.sin(t / p.mece[1] * Math.PI * 2))).translate(0, -c, 0);
        } else if (p.mece != null) {
            m.rotateY(rad(p.mece[0] * Math.sin(t / p.mece[1] * Math.PI * 2)));
        }
        if (p.ladea != 0) {
            m.rotateZ(rad(p.ladea));
        }
        if (p.incl != 0 || p.tumba != 0) {
            m.rotateX(rad(p.incl + p.tumba * t));
        }
        if (p.rueda != 0) {
            m.rotateZ(rad(p.rueda * t));
        }
        m.scale(-p.s, -p.s, p.s).translate(0, -1.5F + p.eje, 0);
    }

    private static float rad(double g) {
        return (float) Math.toRadians(g % 360);
    }

    // ------------------------------------------------------------------ su luz sobre él y sobre lo gigante

    /** Hacia dónde está la luz de la época (en la vista) y su color: {x, y, z, fuerza, r, g, b, ambiente}. */
    static void alumbrar(ShaderInstance s) {
        float k = llego(0);
        float[] a = LUCES[anterior], b = LUCES[actual];
        float x = k >= 1 ? 1 : Mth.clamp(k * 2.2F, 0, 1);
        s.safeGetUniform("Sol").set(SOL.x, SOL.y, SOL.z, Mth.lerp(x, a[0], b[0]) + (actual == 3 ? rayo * 0.8F : 0));
        s.safeGetUniform("SolC").set(Mth.lerp(x, a[1], b[1]), Mth.lerp(x, a[2], b[2]), Mth.lerp(x, a[3], b[3]), Mth.lerp(x, a[4], b[4]));
    }

    private static final float[][] LUCES = {{0, 1, 1, 1, 0}, {1.0F, 1.0F, 0.66F, 0.36F, 0.34F}, {0.85F, 0.95F, 0.42F, 0.92F, 0.26F}, {0.8F, 0.74F, 0.72F, 1.0F, 0.30F}};
}
