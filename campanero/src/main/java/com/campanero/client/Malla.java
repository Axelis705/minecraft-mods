package com.campanero.client;

import com.campanero.CampaneroMod;
import com.google.common.collect.ImmutableMap;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.RegisterShadersEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.FloatBuffer;
import java.util.Map;

/**
 * Una escultura hecha en Blender ({@code campanero/blender}): sus puntos, de qué huesos cuelga cada uno y su textura. Se sube una sola vez a
 * la tarjeta de video y se dibuja con el shader {@code bronce}; si hay un paquete de shaders de otro mod (Oculus), se dibuja por el camino
 * normal de Minecraft para que lo alumbre ese paquete.
 */
public final class Malla {
    /** Banderas de cada cara. */
    public static final int ENCENDIDA = 1, TELA = 2, CON_BRILLO = 4;
    private static final Map<String, Malla> TODAS = new java.util.concurrent.ConcurrentHashMap<>();
    private static ShaderInstance bronce;
    private static final int POR_PUNTO = 16;

    public final String[] huesos;
    final int puntos;
    final float[] pos, nor, peso;
    final int[] hueso;
    /** Por cara: 4 puntos con su lugar en la textura. */
    final int[] cara;
    final float[] uv;
    final byte[] primero, banderas;
    private int vao = -1, vbo = -1, vertices;
    /** La bola que la encierra (para no dibujar lo que no se ve). */
    final Vector3f medio = new Vector3f();
    float radio;
    /** Mientras se dibuja por el camino de Minecraft. */
    private float[] tp, tn;

    private Malla(DataInputStream in) throws IOException {
        if (in.readInt() != 0x4D414C4C) {
            throw new IOException("no es una malla");
        }
        huesos = new String[in.readUnsignedShort()];
        for (int i = 0; i < huesos.length; i++) {
            huesos[i] = new String(in.readNBytes(in.readUnsignedByte()));
        }
        puntos = in.readInt();
        pos = new float[puntos * 3];
        nor = new float[puntos * 3];
        hueso = new int[puntos * 4];
        peso = new float[puntos * 4];
        for (int i = 0; i < puntos; i++) {
            for (int k = 0; k < 3; k++) {
                pos[i * 3 + k] = in.readFloat();
            }
            for (int k = 0; k < 3; k++) {
                nor[i * 3 + k] = in.readFloat();
            }
            int n = in.readUnsignedByte();
            for (int k = 0; k < n; k++) {
                hueso[i * 4 + k] = in.readUnsignedByte();
                peso[i * 4 + k] = in.readFloat();
            }
        }
        int n = in.readInt();
        cara = new int[n * 4];
        uv = new float[n * 8];
        primero = new byte[n];
        banderas = new byte[n];
        for (int i = 0; i < n; i++) {
            for (int k = 0; k < 4; k++) {
                cara[i * 4 + k] = in.readInt();
                uv[i * 8 + k * 2] = in.readFloat();
                uv[i * 8 + k * 2 + 1] = in.readFloat();
            }
            primero[i] = in.readByte();
            banderas[i] = in.readByte();
        }
        Vector3f a = new Vector3f(Float.MAX_VALUE), b = new Vector3f(-Float.MAX_VALUE), q = new Vector3f();
        for (int i = 0; i < puntos; i++) {
            q.set(pos[i * 3], pos[i * 3 + 1], pos[i * 3 + 2]);
            a.min(q);
            b.max(q);
        }
        a.add(b, medio).mul(0.5F);
        radio = b.sub(a, q).length() * 0.5F;
    }

    /** La malla, si ya se leyó y ya está en la tarjeta de video. */
    static Malla siEsta(String nombre) {
        Malla m = TODAS.get(nombre);
        return m == null || m.vao < 0 ? null : m;
    }

    /** La sube a la tarjeta de video si ya se terminó de leer (una por vez, para que no se sienta). */
    static boolean subirSiEsta(String nombre) {
        Malla m = TODAS.get(nombre);
        if (m == null) {
            return false;
        }
        if (m.vao < 0) {
            m.subir();
        }
        return true;
    }

    public static Malla de(String nombre) {
        return TODAS.computeIfAbsent(nombre, k -> {
            try (DataInputStream in = new DataInputStream(new BufferedInputStream(Minecraft.getInstance().getResourceManager()
                    .open(new ResourceLocation(CampaneroMod.MODID, "mallas/" + k + ".malla"))))) {
                return new Malla(in);
            } catch (IOException e) {
                throw new IllegalStateException("No se pudo leer la malla " + k, e);
            }
        });
    }

    static void registrar(RegisterShadersEvent e) throws IOException {
        e.registerShader(new ShaderInstance(e.getResourceProvider(), new ResourceLocation(CampaneroMod.MODID, "bronce"), formato()), s -> bronce = s);
    }

    static VertexFormat formato() {
        return new VertexFormat(ImmutableMap.<String, VertexFormatElement>builder().put("Position", DefaultVertexFormat.ELEMENT_POSITION)
                .put("UV0", DefaultVertexFormat.ELEMENT_UV0).put("Normal", DefaultVertexFormat.ELEMENT_NORMAL)
                .put("Hueso", new VertexFormatElement(0, VertexFormatElement.Type.FLOAT, VertexFormatElement.Usage.GENERIC, 4))
                .put("Peso", new VertexFormatElement(0, VertexFormatElement.Type.FLOAT, VertexFormatElement.Usage.GENERIC, 4)).build());
    }

    // ------------------------------------------------------------------ en la tarjeta de video

    private static void atributos() {
        int s = POR_PUNTO * 4, o = 0;
        int[] n = {3, 2, 3, 4, 4};
        for (int i = 0; i < n.length; i++) {
            GL20.glEnableVertexAttribArray(i);
            GL20.glVertexAttribPointer(i, n[i], GL11.GL_FLOAT, false, s, o);
            o += n[i] * 4;
        }
    }

    private void subir() {
        FloatBuffer b = BufferUtils.createFloatBuffer(primero.length * 6 * POR_PUNTO);
        int[] tri = {0, 1, 2, 0, 2, 3};
        vertices = 0;
        for (int i = 0; i < primero.length; i++) {
            if ((banderas[i] & TELA) != 0) {
                continue;
            }
            boolean t = cara[i * 4 + 3] == cara[i * 4 + 2];
            for (int k = 0; k < (t ? 3 : 6); k++) {
                int q = tri[k], p = cara[i * 4 + q];
                b.put(pos[p * 3]).put(pos[p * 3 + 1]).put(pos[p * 3 + 2]).put(uv[i * 8 + q * 2]).put(uv[i * 8 + q * 2 + 1]).put(nor[p * 3]).put(nor[p * 3 + 1]).put(nor[p * 3 + 2]);
                for (int j = 0; j < 4; j++) {
                    b.put(hueso[p * 4 + j]);
                }
                for (int j = 0; j < 4; j++) {
                    b.put(peso[p * 4 + j]);
                }
                vertices++;
            }
        }
        b.flip();
        vao = GL30.glGenVertexArrays();
        vbo = GL15.glGenBuffers();
        GlStateManager._glBindVertexArray(vao);
        GlStateManager._glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, b, GL15.GL_STATIC_DRAW);
        atributos();
        GlStateManager._glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        GlStateManager._glBindVertexArray(0);
    }

    /** Cómo se alumbra lo que se dibuja. */
    public static final class Luces {
        public int luz = 0xF000F0;
        public float golpe, deshecho, fuego = 1, r = 1, g = 1, b = 1, farol;
        public Vector3f sitioFarol = new Vector3f();
        /** Hacia arriba, visto desde la cámara. */
        public Vector3f arriba = new Vector3f(0, 1, 0);
        public ResourceLocation color, brillo;
    }

    private static final FloatBuffer HUESOS = BufferUtils.createFloatBuffer(228 * 4);
    private static final FloatBuffer SUELTOS = BufferUtils.createFloatBuffer(4096 * POR_PUNTO);
    private static int vaoS = -1, vboS;

    private static void preparar(Luces l) {
        Minecraft mc = Minecraft.getInstance();
        BufferUploader.reset();
        mc.gameRenderer.lightTexture().turnOnLightLayer();
        FogRenderer.levelFogColor();
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
        RenderSystem.disableCull();
        ShaderInstance s = bronce;
        var tc = mc.getTextureManager().getTexture(l.color);
        var tb = mc.getTextureManager().getTexture(l.brillo);
        tc.setFilter(true, false);
        tb.setFilter(true, false);
        s.setSampler("Sampler0", tc.getId());
        s.setSampler("Brillo", tb.getId());
        s.setSampler("Sampler2", RenderSystem.getShaderTexture(2));
        if (s.MODEL_VIEW_MATRIX != null) {
            s.MODEL_VIEW_MATRIX.set(RenderSystem.getModelViewMatrix());
        }
        if (s.PROJECTION_MATRIX != null) {
            s.PROJECTION_MATRIX.set(RenderSystem.getProjectionMatrix());
        }
        if (s.FOG_START != null) {
            s.FOG_START.set(RenderSystem.getShaderFogStart());
        }
        if (s.FOG_END != null) {
            s.FOG_END.set(RenderSystem.getShaderFogEnd());
        }
        if (s.FOG_COLOR != null) {
            s.FOG_COLOR.set(RenderSystem.getShaderFogColor());
        }
        RenderSystem.setupShaderLights(s);
        s.safeGetUniform("Luz").set((l.luz & 0xFFFF) / 16F, (l.luz >> 16 & 0xFFFF) / 16F, l.golpe, l.deshecho);
        s.safeGetUniform("Fuego").set(l.r, l.g, l.b, l.fuego);
        s.safeGetUniform("Arriba").set(l.arriba.x, l.arriba.y, l.arriba.z, (float) ((System.nanoTime() / 1000000L) % 1000000L) / 1000F);
        Mundo.alumbrar(s);
        s.safeGetUniform("Farol").set(l.sitioFarol.x, l.sitioFarol.y, l.sitioFarol.z, l.farol);
        s.apply();
    }

    private static void huesos(Matrix4f[] m, int n) {
        HUESOS.clear();
        for (int i = 0; i < n; i++) {
            Matrix4f q = m[i];
            HUESOS.put(q.m00()).put(q.m10()).put(q.m20()).put(q.m30()).put(q.m01()).put(q.m11()).put(q.m21()).put(q.m31()).put(q.m02()).put(q.m12()).put(q.m22()).put(q.m32());
        }
        HUESOS.flip();
        int u = GL20.glGetUniformLocation(bronce.getId(), "Huesos");
        GL20.glUniform4fv(u, HUESOS);
    }

    /**
     * Minecraft recuerda la mezcla del último shader y solo la cambia si la del siguiente es otra: si un shader nuestro deja una distinta, el
     * resplandor que se dibuje después (faroles, luces del piso) sale como un cuadro negro. Aquí se le deja la que traen los suyos.
     */
    static void mezclaDeSiempre() {
        new com.mojang.blaze3d.shaders.BlendMode(770, 771, 32774).apply();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    private static void terminar() {
        GlStateManager._glBindVertexArray(0);
        bronce.clear();
        mezclaDeSiempre();
        RenderSystem.enableCull();
        Minecraft.getInstance().gameRenderer.lightTexture().turnOffLightLayer();
    }

    /** @param m una matriz por hueso: del modelo (en bloques, como viene de Blender) a la vista de la cámara */
    public void dibujar(Matrix4f[] m, Luces l, MultiBufferSource buf) {
        if (com.axeliscore.rendimiento.client.ShadersAjenos.enUso() || bronce == null) {
            aMano(m, l, buf, 0xFF);
            return;
        }
        if (vao < 0) {
            subir();
        }
        preparar(l);
        huesos(m, Math.min(m.length, 76));
        GlStateManager._glBindVertexArray(vao);
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, vertices);
        terminar();
    }

    /** Una tela suelta: cuadros con sus puntos ya en la vista de la cámara. Cada punto: x y z u v nx ny nz. */
    static void suelta(float[] q, int cuantos, Luces l, MultiBufferSource buf) {
        if (com.axeliscore.rendimiento.client.ShadersAjenos.enUso() || bronce == null) {
            VertexConsumer vc = buf.getBuffer(RenderType.entityCutoutNoCull(l.color));
            for (int i = 0; i < cuantos; i++) {
                int o = i * 8;
                vc.vertex(q[o], q[o + 1], q[o + 2], 1, 1, 1, 1, q[o + 3], q[o + 4], OverlayTexture.NO_OVERLAY, l.luz, q[o + 5], q[o + 6], q[o + 7]);
            }
            return;
        }
        if (vaoS < 0) {
            vaoS = GL30.glGenVertexArrays();
            vboS = GL15.glGenBuffers();
            GlStateManager._glBindVertexArray(vaoS);
            GlStateManager._glBindBuffer(GL15.GL_ARRAY_BUFFER, vboS);
            GL15.glBufferData(GL15.GL_ARRAY_BUFFER, (long) SUELTOS.capacity() * 4, GL15.GL_STREAM_DRAW);
            atributos();
            GlStateManager._glBindVertexArray(0);
        }
        SUELTOS.clear();
        int[] tri = {0, 1, 2, 0, 2, 3};
        int n = 0;
        for (int i = 0; i + 3 < cuantos; i += 4) {
            for (int k : tri) {
                int o = (i + k) * 8;
                for (int j = 0; j < 8; j++) {
                    SUELTOS.put(q[o + j]);
                }
                SUELTOS.put(0).put(0).put(0).put(0).put(1).put(0).put(0).put(0);
                n++;
            }
        }
        SUELTOS.flip();
        preparar(l);
        huesos(new Matrix4f[] {new Matrix4f()}, 1);
        GlStateManager._glBindVertexArray(vaoS);
        GlStateManager._glBindBuffer(GL15.GL_ARRAY_BUFFER, vboS);
        GL15.glBufferSubData(GL15.GL_ARRAY_BUFFER, 0, SUELTOS);
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, n);
        GlStateManager._glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        terminar();
    }

    // ------------------------------------------------------------------ los edificios de las épocas

    private static final java.util.Set<Integer> SUAVIZADAS = new java.util.HashSet<>();

    static void empezarEpoca(ShaderInstance s, Matrix4f proyeccion) {
        BufferUploader.reset();
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
        RenderSystem.disableCull();
        s.safeGetUniform("ProjMat").set(proyeccion);
    }

    /** Las texturas de las que siguen (con sus versiones chicas: de lejos, las ventanas no parpadean). */
    static void texturaEpoca(ShaderInstance s, ResourceLocation color, ResourceLocation brillo) {
        var tm = Minecraft.getInstance().getTextureManager();
        for (ResourceLocation r : new ResourceLocation[] {color, brillo}) {
            var t = tm.getTexture(r);
            int id = t.getId();
            RenderSystem.bindTexture(id);
            if (SUAVIZADAS.add(id)) {
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, org.lwjgl.opengl.GL12.GL_TEXTURE_MAX_LEVEL, 3);
                GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
            }
            t.setFilter(true, true);
            s.setSampler(r == color ? "Sampler0" : "Brillo", id);
        }
    }

    void dibujarEpoca(ShaderInstance s, Matrix4f pieza) {
        s.safeGetUniform("Pieza").set(pieza);
        s.apply();
        RenderSystem.disableBlend();
        GlStateManager._glBindVertexArray(vao);
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, vertices);
    }

    static void terminarEpoca(ShaderInstance s) {
        GlStateManager._glBindVertexArray(0);
        s.clear();
        mezclaDeSiempre();
        RenderSystem.enableCull();
    }

    // ------------------------------------------------------------------ por el camino de Minecraft (con shaders de otro mod)

    private void aMano(Matrix4f[] m, Luces l, MultiBufferSource buf, int alfa) {
        if (tp == null) {
            tp = new float[pos.length];
            tn = new float[nor.length];
        }
        for (int i = 0; i < puntos; i++) {
            float x = pos[i * 3], y = pos[i * 3 + 1], z = pos[i * 3 + 2], a = nor[i * 3], b = nor[i * 3 + 1], c = nor[i * 3 + 2];
            float px = 0, py = 0, pz = 0, nx = 0, ny = 0, nz = 0;
            for (int k = 0; k < 4; k++) {
                float w = peso[i * 4 + k];
                if (w <= 0) {
                    continue;
                }
                Matrix4f q = m[hueso[i * 4 + k]];
                px += w * (q.m00() * x + q.m10() * y + q.m20() * z + q.m30());
                py += w * (q.m01() * x + q.m11() * y + q.m21() * z + q.m31());
                pz += w * (q.m02() * x + q.m12() * y + q.m22() * z + q.m32());
                nx += w * (q.m00() * a + q.m10() * b + q.m20() * c);
                ny += w * (q.m01() * a + q.m11() * b + q.m21() * c);
                nz += w * (q.m02() * a + q.m12() * b + q.m22() * c);
            }
            float s = (float) (1 / Math.sqrt(nx * nx + ny * ny + nz * nz + 1.0E-9));
            tp[i * 3] = px;
            tp[i * 3 + 1] = py;
            tp[i * 3 + 2] = pz;
            tn[i * 3] = nx * s;
            tn[i * 3 + 1] = ny * s;
            tn[i * 3 + 2] = nz * s;
        }
        for (int pase = 0; pase < 2; pase++) {
            VertexConsumer vc = buf.getBuffer(pase == 0 ? RenderType.entityCutoutNoCull(l.color) : RenderType.eyes(l.brillo));
            float f = pase == 0 ? 1 : Math.min(1, l.fuego);
            for (int i = 0; i < primero.length; i++) {
                if ((banderas[i] & TELA) != 0 || pase == 1 && (banderas[i] & CON_BRILLO) == 0) {
                    continue;
                }
                int luz = pase == 1 || (banderas[i] & ENCENDIDA) != 0 ? 0xF000F0 : l.luz;
                for (int k = 0; k < 4; k++) {
                    int p = cara[i * 4 + k] * 3;
                    vc.vertex(tp[p], tp[p + 1], tp[p + 2], f, f, f, 1, uv[i * 8 + k * 2], uv[i * 8 + k * 2 + 1], OverlayTexture.NO_OVERLAY, luz, tn[p], tn[p + 1], tn[p + 2]);
                }
            }
        }
    }
}
