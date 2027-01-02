package com.campanero.client;

import com.campanero.CampaneroMod;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RegisterShadersEvent;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * (Cliente) Las heridas del piso: cada golpe deja su huella en un mapa de 64 x 64 bloques (16 puntos por bloque, como los de Minecraft) y el shader
 * {@code cielo} lo usa para hundir y encender la arena. Solo se ve: los bloques siguen en su lugar, así que saltar las ondas no cambia. Cuesta lo mismo
 * con una herida que con cien. Con los segundos el tiempo se arrepiente y el piso se va cerrando solo.
 */
final class Destrozo {
    private static final int LADO = 1024;
    private static final float MITAD = 32;
    private static ShaderInstance huella, cerrar;
    private static TextureTarget mapa;
    private static final List<float[]> COLA = new ArrayList<>();
    private static final RandomSource R = RandomSource.create();
    private static float cura, enfria;
    private static boolean limpiar = true;
    /** (Pruebas) Cuántas huellas ha dejado. */
    static int cuantas;

    private Destrozo() {
    }

    static void registrar(RegisterShadersEvent e) throws IOException {
        e.registerShader(new ShaderInstance(e.getResourceProvider(), new ResourceLocation(CampaneroMod.MODID, "huella"), DefaultVertexFormat.POSITION_TEX_COLOR), s -> huella = s);
        // el mismo dibujo, pero restando (cada uno trae su mezcla en su json: el máximo para golpear, la resta para curar)
        e.registerShader(new ShaderInstance(e.getResourceProvider(), new ResourceLocation(CampaneroMod.MODID, "cura"), DefaultVertexFormat.POSITION_TEX_COLOR), s -> cerrar = s);
    }

    /** Un cráter de ese radio (la taza mide poco más de la mitad; lo demás son sus grietas). */
    static void circulo(Vec3 p, double r, float fuerza) {
        double q = r * 1.5;
        cuadro(p.add(-q, 0, -q), p.add(q, 0, -q), p.add(q, 0, q), p.add(-q, 0, q), -1, -1, 1, 1, 0, fuerza, 0);
    }

    /** Una rajada desde {@code o} hacia {@code f}; {@code ancho}: hasta dónde llegan sus ramas de cada lado. */
    static void linea(Vec3 o, Vec3 f, double largo, double ancho, float fuerza) {
        Vec3 l = new Vec3(-f.z, 0, f.x).scale(ancho), b = o.add(f.scale(largo));
        cuadro(o.subtract(l), b.subtract(l), b.add(l), o.add(l), 0, -1, (float) largo, 1, 0.5F, fuerza, (float) largo / 64F);
    }

    private static void cuadro(Vec3 a, Vec3 b, Vec3 c, Vec3 d, float u0, float v0, float u1, float v1, float que, float fuerza, float extra) {
        cuantas++;
        if (COLA.size() < 200) {
            COLA.add(new float[] {(float) a.x, (float) a.z, (float) b.x, (float) b.z, (float) c.x, (float) c.z, (float) d.x, (float) d.z, u0, v0, u1, v1, que, R.nextFloat(), fuerza, extra});
        }
    }

    /** Al empezar otra pelea, el piso está entero. */
    static void borrar() {
        COLA.clear();
        limpiar = true;
    }

    /** Pone las huellas nuevas y cierra un poquito las de antes. {@code dt}: en ticks (0 si el tiempo está detenido). {@code prisa}: cuántas veces más rápido se cierra. */
    static void alDia(Vec3 centro, float dt, float prisa) {
        if (huella == null || cerrar == null) {
            return;
        }
        if (mapa == null) {
            mapa = new TextureTarget(LADO, LADO, false, Minecraft.ON_OSX);
            mapa.setFilterMode(GL11.GL_NEAREST);
            limpiar = true;
        }
        cura += dt * 0.42F * prisa;
        enfria += dt * 0.85F * prisa;
        int c = (int) cura, e = (int) enfria;
        boolean cierra = e >= 4 || c >= 2;
        if (!limpiar && !cierra && COLA.isEmpty()) {
            return;
        }
        int lienzo = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int[] v = new int[4];
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, v);
        if (limpiar) {
            limpiar = false;
            mapa.setClearColor(0, 0, 0, 0);
            mapa.clear(Minecraft.ON_OSX);
        }
        mapa.bindWrite(true);
        BufferUploader.reset();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        float[] k = RenderSystem.getShaderColor().clone();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        if (cierra) {
            cura -= c;
            enfria -= e;
            b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            int y = Math.min(255, c), g = Math.min(255, e);
            b.vertex(-1, -1, 0).uv(0, 0).color(255, y, g, 255).endVertex();
            b.vertex(1, -1, 0).uv(1, 0).color(255, y, g, 255).endVertex();
            b.vertex(1, 1, 0).uv(1, 1).color(255, y, g, 255).endVertex();
            b.vertex(-1, 1, 0).uv(0, 1).color(255, y, g, 255).endVertex();
            mezcla(GL14.GL_FUNC_REVERSE_SUBTRACT);
            RenderSystem.setShader(() -> cerrar);
            BufferUploader.drawWithShader(b.end());
        }
        if (!COLA.isEmpty()) {
            b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            for (float[] q : COLA) {
                int x = Mth.clamp(Math.round(q[12] * 255), 0, 255), s = Math.round(q[13] * 255), f = Mth.clamp(Math.round(q[14] * 255), 0, 255), l = Mth.clamp(Math.round(q[15] * 255), 0, 255);
                float cx = (float) centro.x, cz = (float) centro.z;
                // la raya lleva su largo en uv.x y su ancho en uv.y
                b.vertex((q[0] - cx) / MITAD, (q[1] - cz) / MITAD, 0).uv(q[8], q[9]).color(x, s, f, l).endVertex();
                b.vertex((q[2] - cx) / MITAD, (q[3] - cz) / MITAD, 0).uv(q[10], q[9]).color(x, s, f, l).endVertex();
                b.vertex((q[4] - cx) / MITAD, (q[5] - cz) / MITAD, 0).uv(q[10], q[11]).color(x, s, f, l).endVertex();
                b.vertex((q[6] - cx) / MITAD, (q[7] - cz) / MITAD, 0).uv(q[8], q[11]).color(x, s, f, l).endVertex();
            }
            COLA.clear();
            mezcla(GL14.GL_MAX);
            RenderSystem.setShader(() -> huella);
            BufferUploader.drawWithShader(b.end());
        }
        RenderSystem.blendEquation(GL14.GL_FUNC_ADD);
        RenderSystem.setShaderColor(k[0], k[1], k[2], k[3]);
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
        Malla.mezclaDeSiempre();
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, lienzo);
        RenderSystem.viewport(v[0], v[1], v[2], v[3]);
    }

    /** La misma mezcla que trae el json: Minecraft se la salta si cree que ya está puesta (aunque alguien la haya cambiado en medio). */
    private static void mezcla(int como) {
        RenderSystem.enableBlend();
        RenderSystem.blendEquation(como);
        RenderSystem.blendFunc(GL11.GL_ONE, GL11.GL_ONE);
    }

    /** La textura del mapa, para el shader. */
    static int textura() {
        return mapa == null ? 0 : mapa.getColorTextureId();
    }
}
