package com.renacer.cliente;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.systems.RenderSystem;
import com.renacer.datos.Alma;
import com.renacer.red.MsgAlmas;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.player.ClientPlayerEntity;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.vector.Matrix4f;
import net.minecraft.util.text.TranslationTextComponent;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/**
 * (Cliente) El rastreador de la misión, arriba a la izquierda: a quién hay que rescatar, dónde está su reliquia (su cuerpo, quién la trae o
 * en qué altar), a cuántos metros y una flecha hacia allá. Al alma le dice dónde quedó su reliquia y a quién le tocó rescatarla.
 */
public final class HudMision {
    private HudMision() {
    }

    public static void dibujar(MatrixStack ms, int ancho, int alto, float parcial) {
        Minecraft mc = Minecraft.getInstance();
        ClientPlayerEntity yo = mc.player;
        if (yo == null || mc.options.hideGui || mc.options.renderDebug || mc.screen != null && !(mc.screen instanceof net.minecraft.client.gui.screen.ChatScreen)) {
            return;
        }
        List<MsgAlmas.Entrada> l = DatosCliente.almas();
        if (l.isEmpty()) {
            return;
        }
        FontRenderer f = mc.font;
        MsgAlmas.Entrada mia = DatosCliente.de(yo.getUUID());
        int y = 6;
        if (mia != null) {
            y = panelAlma(ms, f, yo, mia, y, parcial);
        }
        int n = 0;
        for (MsgAlmas.Entrada e : l) {
            if (!e.mia || n >= 3) {
                continue;
            }
            y = panelMision(ms, f, yo, e, y, parcial) + 4;
            n++;
        }
    }

    /** Más allá de esto (o en otra dimensión) se le sugiere comprar el alma en un altar. */
    private static final double LEJOS = 400;

    private static int panelAlma(MatrixStack ms, FontRenderer f, ClientPlayerEntity yo, MsgAlmas.Entrada e, int y, float parcial) {
        List<String> lineas = new ArrayList<>();
        lineas.add(new TranslationTextComponent("renacer.hud.alma").getString());
        lineas.add(donde(e, true));
        String quien = e.todos ? new TranslationTextComponent("renacer.hud.mision_todos").getString()
                : e.asignados.isEmpty() ? new TranslationTextComponent("renacer.hud.mision_nadie", e.nombre).getString()
                        : new TranslationTextComponent("renacer.hud.mision_de", e.asignados).getString();
        lineas.add(quien);
        // también le pueden comprar el alma (si quedó muy lejos)
        String extra = null;
        if (DatosCliente.comprar && (e.estado == Alma.CUERPO || e.estado == Alma.LLEVADA && e.portador.isEmpty())) {
            extra = new TranslationTextComponent("renacer.hud.te_compran",
                    com.renacer.Muerte.precio(DatosCliente.precioTotems, DatosCliente.precioNiveles).getString()).getString();
        }
        return panel(ms, f, yo, e, lineas, extra, y, 0xFF6FE3FF, 0xFFBFF6FF, parcial);
    }

    private static int panelMision(MatrixStack ms, FontRenderer f, ClientPlayerEntity yo, MsgAlmas.Entrada e, int y, float parcial) {
        List<String> lineas = new ArrayList<>();
        lineas.add(new TranslationTextComponent("renacer.hud.mision").getString());
        lineas.add(new TranslationTextComponent("renacer.hud.rescata", e.nombre).getString());
        lineas.add(donde(e, false));
        // ¿muy lejos (o en otra dimensión)? se puede comprar su alma en un altar
        String extra = null;
        boolean libre = e.estado == Alma.CUERPO || e.estado == Alma.LLEVADA && e.portador.isEmpty();
        boolean lejos = !yo.level.dimension().location().toString().equals(e.dim) || yo.distanceToSqr(e.x, e.y, e.z) > LEJOS * LEJOS;
        if (DatosCliente.comprar && libre && lejos) {
            extra = new TranslationTextComponent("renacer.hud.comprar",
                    com.renacer.Muerte.precio(DatosCliente.precioTotems, DatosCliente.precioNiveles).getString()).getString();
        }
        return panel(ms, f, yo, e, lineas, extra, y, 0xFFFFD25A, 0xFFFFF1C2, parcial);
    }

    static String donde(MsgAlmas.Entrada e, boolean soyYo) {
        String yo = Minecraft.getInstance().player.getScoreboardName();
        switch (e.estado) {
            case Alma.CUERPO:
                return new TranslationTextComponent(soyYo ? "renacer.hud.tu_cuerpo" : "renacer.hud.en_cuerpo").getString();
            case Alma.LLEVADA:
                if (e.portador.isEmpty()) {
                    return new TranslationTextComponent("renacer.hud.en_suelo").getString();
                }
                if (e.portador.equals(yo)) {
                    return new TranslationTextComponent("renacer.hud.la_traes").getString();
                }
                return new TranslationTextComponent("renacer.hud.la_trae", e.portador).getString();
            case Alma.RITUAL:
                return new TranslationTextComponent(soyYo ? "renacer.hud.tu_ritual" : "renacer.hud.ritual").getString();
            default:
                return "";
        }
    }

    /** Un panel con barra de color a la izquierda; la última línea lleva la distancia y la flecha; {@code extra}, una pista abajo (dorada). */
    private static int panel(MatrixStack ms, FontRenderer f, ClientPlayerEntity yo, MsgAlmas.Entrada e, List<String> lineas, String extra, int y, int acento,
            int claro, float parcial) {
        String dim = yo.level.dimension().location().toString();
        boolean aqui = dim.equals(e.dim);
        boolean laTraigo = e.estado == Alma.LLEVADA && e.portador.equals(yo.getScoreboardName());
        String dist;
        if (laTraigo) {
            dist = "";
        } else if (aqui) {
            double d = Math.sqrt(yo.distanceToSqr(e.x, e.y, e.z));
            dist = d < 4 ? new TranslationTextComponent("renacer.hud.aqui").getString() : (int) d + " m";
        } else {
            dist = new TranslationTextComponent("renacer.hud.en_dim", new TranslationTextComponent("renacer.dim." + e.dim.replace(':', '.')).getString()).getString();
        }
        int w = 0;
        for (String s : lineas) {
            w = Math.max(w, f.width(s));
        }
        boolean flecha = aqui && !laTraigo && !dist.isEmpty();
        int wd = f.width(dist) + (flecha ? 14 : 0);
        w = Math.max(w, f.width(lineas.get(lineas.size() - 1)) + 8 + wd);
        if (extra != null) {
            w = Math.max(w, f.width(extra));
        }
        int x = 6, h = (lineas.size() + (extra != null ? 1 : 0)) * 11 + 6;
        AbstractGui.fill(ms, x, y, x + w + 14, y + h, 0xA0101018);
        AbstractGui.fill(ms, x, y, x + 2, y + h, acento);
        float vida = 0.75F + 0.25F * MathHelper.sin((yo.tickCount + parcial) * 0.15F);
        int a = (int) (255 * vida);
        f.drawShadow(ms, lineas.get(0), x + 7, y + 4, (a << 24) | (acento & 0xFFFFFF));
        for (int i = 1; i < lineas.size(); i++) {
            f.drawShadow(ms, lineas.get(i), x + 7, y + 4 + i * 11, i == 1 ? claro : 0xFFD8D8E0);
        }
        if (!dist.isEmpty()) {
            int ly = y + 4 + (lineas.size() - 1) * 11;
            int dx = x + w + 10 - wd;
            f.drawShadow(ms, dist, dx + (flecha ? 14 : 0), ly, 0xFFFFFFFF);
            if (flecha) {
                double ang = Math.atan2(e.z - yo.getZ(), e.x - yo.getX()) - Math.toRadians(yo.yRot + 90);
                flecha(ms, dx + 5, ly + 4, (float) ang, acento);
            }
        }
        if (extra != null) {
            f.drawShadow(ms, extra, x + 7, y + 4 + lineas.size() * 11, 0xFFE8B850);
        }
        return y + h;
    }

    /** Una flechita que apunta hacia el objetivo (arriba = de frente). */
    static void flecha(MatrixStack ms, float cx, float cy, float ang, int argb) {
        ms.pushPose();
        ms.translate(cx, cy, 0);
        ms.mulPose(net.minecraft.util.math.vector.Vector3f.ZP.rotation(ang));
        Matrix4f m = ms.last().pose();
        float r = ((argb >> 16) & 255) / 255F, g = ((argb >> 8) & 255) / 255F, b = (argb & 255) / 255F;
        RenderSystem.enableBlend();
        RenderSystem.disableTexture();
        RenderSystem.defaultBlendFunc();
        BufferBuilder bb = Tessellator.getInstance().getBuilder();
        bb.begin(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION_COLOR);
        bb.vertex(m, 0, -5, 0).color(r, g, b, 1F).endVertex();
        bb.vertex(m, -4, 4, 0).color(r, g, b, 1F).endVertex();
        bb.vertex(m, 0, 2, 0).color(r * 0.7F, g * 0.7F, b * 0.7F, 1F).endVertex();
        bb.vertex(m, 0, -5, 0).color(r, g, b, 1F).endVertex();
        bb.vertex(m, 0, 2, 0).color(r * 0.7F, g * 0.7F, b * 0.7F, 1F).endVertex();
        bb.vertex(m, 4, 4, 0).color(r, g, b, 1F).endVertex();
        Tessellator.getInstance().end();
        RenderSystem.enableTexture();
        RenderSystem.disableBlend();
        ms.popPose();
    }
}
