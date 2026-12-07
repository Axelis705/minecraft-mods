package com.renacer.cliente;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.systems.RenderSystem;
import com.renacer.datos.Alma;
import com.renacer.red.MsgAccion;
import com.renacer.red.MsgAlmas;
import com.renacer.red.Red;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.player.ClientPlayerEntity;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;

import java.util.List;

/**
 * (Cliente) El Registro de almas (tecla K, o clic derecho con la mano vacía en un Altar del Renacer): todas las almas que vagan, con su
 * cara, dónde está su reliquia, a cuántos bloques y hacia dónde, y quién tiene su misión. Puedes tomar una misión, darla a todos y, si
 * eres un alma, pedir ayuda a los vivos.
 */
public class RegistroAlmas extends Screen {
    private static final int FILA = 38;
    private int desde;
    private String firma = "";
    private int ticks;

    public RegistroAlmas() {
        super(new TranslationTextComponent("renacer.registro.titulo"));
    }

    public static void abrir() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.screen == null) {
            mc.setScreen(new RegistroAlmas());
        }
    }

    private int ancho() {
        return Math.min(340, width - 20);
    }

    private int izq() {
        return (width - ancho()) / 2;
    }

    private int arriba() {
        return 46;
    }

    private int caben() {
        return Math.max(1, (height - arriba() - 40) / FILA);
    }

    /** Lo que cambia la lista (si cambia, se rehacen los botones). */
    private static String firma(List<MsgAlmas.Entrada> l) {
        StringBuilder b = new StringBuilder();
        for (MsgAlmas.Entrada e : l) {
            b.append(e.id).append(e.estado).append(e.mia).append(e.todos).append(e.asignados).append(e.portador).append(';');
        }
        return b.toString();
    }

    @Override
    protected void init() {
        List<MsgAlmas.Entrada> l = DatosCliente.almas();
        firma = firma(l);
        desde = MathHelper.clamp(desde, 0, Math.max(0, l.size() - caben()));
        ClientPlayerEntity yo = minecraft.player;
        int x1 = izq() + ancho() - 8;
        for (int i = 0; i < caben() && desde + i < l.size(); i++) {
            MsgAlmas.Entrada e = l.get(desde + i);
            int y = arriba() + i * FILA;
            boolean soyYo = yo != null && e.id.equals(yo.getUUID());
            if (e.estado == Alma.PENDIENTE) {
                continue;
            }
            if (soyYo) {
                addButton(new Button(x1 - 90, y + 9, 90, 20, new TranslationTextComponent("renacer.registro.ayuda"),
                        b -> Red.CANAL.sendToServer(new MsgAccion(MsgAccion.AYUDA, e.id))));
            } else {
                Button tomar = addButton(new Button(x1 - 90, y + 9, 90, 20,
                        new TranslationTextComponent(e.mia ? "renacer.registro.tuya" : "renacer.registro.tomar"),
                        b -> Red.CANAL.sendToServer(new MsgAccion(MsgAccion.TOMAR, e.id))));
                tomar.active = !e.mia;
                if (!e.todos) {
                    addButton(new Button(x1 - 90 - 70, y + 9, 66, 20, new TranslationTextComponent("renacer.registro.todos"),
                            b -> Red.CANAL.sendToServer(new MsgAccion(MsgAccion.TODOS, e.id))));
                }
            }
        }
        addButton(new Button(width / 2 - 50, height - 28, 100, 20, new TranslationTextComponent("gui.done"), b -> onClose()));
    }

    @Override
    public void tick() {
        ticks++;
        if (!firma(DatosCliente.almas()).equals(firma)) {
            init(minecraft, width, height);
        }
    }

    @Override
    public boolean mouseScrolled(double x, double y, double d) {
        int antes = desde;
        desde = MathHelper.clamp(desde - (int) Math.signum(d), 0, Math.max(0, DatosCliente.almas().size() - caben()));
        if (antes != desde) {
            init(minecraft, width, height);
        }
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(MatrixStack ms, int mx, int my, float parcial) {
        renderBackground(ms);
        float t = ticks + parcial;
        int x0 = izq(), x1 = x0 + ancho();
        // marco
        int y0 = 10, y1 = height - 34;
        fill(ms, x0 - 4, y0, x1 + 4, y1, 0xD0080A14);
        fillGradient(ms, x0 - 4, y0, x1 + 4, y0 + 30, 0x6040C8FF, 0x00000000);
        fill(ms, x0 - 4, y0, x1 + 4, y0 + 1, 0xFF6FE3FF);
        fill(ms, x0 - 4, y1 - 1, x1 + 4, y1, 0xFF2A6A80);
        // título con brillo que late
        float late = 0.8F + 0.2F * MathHelper.sin(t * 0.12F);
        ms.pushPose();
        ms.translate(width / 2F, y0 + 7, 0);
        ms.scale(1.5F, 1.5F, 1.5F);
        drawCenteredString(ms, font, new TranslationTextComponent("renacer.registro.titulo").withStyle(TextFormatting.BOLD), 0, 0,
                ((int) (late * 255) << 24) | 0x9FE8FF);
        ms.popPose();
        String modo = new TranslationTextComponent("renacer.registro.modo." + DatosCliente.modo).getString();
        drawCenteredString(ms, font, new TranslationTextComponent("renacer.registro.modo", modo), width / 2, y0 + 23, 0xFF9AA8B8);
        List<MsgAlmas.Entrada> l = DatosCliente.almas();
        ClientPlayerEntity yo = minecraft.player;
        if (l.isEmpty() || yo == null) {
            drawCenteredString(ms, font, new TranslationTextComponent("renacer.registro.vacio"), width / 2, height / 2 - 10, 0xFFBFF6FF);
            drawCenteredString(ms, font, new TranslationTextComponent("renacer.registro.pista").withStyle(TextFormatting.ITALIC), width / 2, height / 2 + 4,
                    0xFF808890);
        } else {
            for (int i = 0; i < caben() && desde + i < l.size(); i++) {
                fila(ms, l.get(desde + i), yo, x0, arriba() + i * FILA, x1, t);
            }
            if (l.size() > caben()) {
                String pag = (desde + 1) + "-" + Math.min(l.size(), desde + caben()) + " / " + l.size();
                font.draw(ms, pag, x1 - font.width(pag), y1 - 11, 0xFF708090);
            }
        }
        super.render(ms, mx, my, parcial);
    }

    private void fila(MatrixStack ms, MsgAlmas.Entrada e, ClientPlayerEntity yo, int x0, int y, int x1, float t) {
        boolean soyYo = e.id.equals(yo.getUUID());
        int acento = soyYo ? 0xFF6FE3FF : e.mia ? 0xFFFFD25A : 0xFF8A93A6;
        fill(ms, x0, y, x1, y + FILA - 4, 0x80141A28);
        fill(ms, x0, y, x0 + 2, y + FILA - 4, acento);
        // la cara (pálida y azulada: es un alma)
        ResourceLocation piel = Pieles.piel(e.id, e.nombre, "");
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        minecraft.getTextureManager().bind(piel);
        float late = 0.75F + 0.25F * MathHelper.sin(t * 0.1F + e.nombre.hashCode());
        RenderSystem.color4f(0.65F, 0.9F, 1F, 0.75F + 0.25F * late);
        blit(ms, x0 + 7, y + 5, 24, 24, 8, 8, 8, 8, 64, 64);
        blit(ms, x0 + 7, y + 5, 24, 24, 40, 8, 8, 8, 64, 64);
        RenderSystem.color4f(1, 1, 1, 1);
        RenderSystem.disableBlend();
        int tx = x0 + 38;
        String nombre = e.nombre + (soyYo ? " " + new TranslationTextComponent("renacer.registro.tu").getString() : "");
        font.drawShadow(ms, nombre, tx, y + 4, acento);
        // dónde está la reliquia
        String donde = HudMision.donde(e, soyYo);
        font.draw(ms, donde, tx, y + 15, 0xFFD8D8E0);
        // quién tiene la misión
        String quien = e.todos ? new TranslationTextComponent("renacer.registro.mision_todos").getString()
                : e.asignados.isEmpty() ? new TranslationTextComponent("renacer.registro.mision_nadie").getString()
                        : new TranslationTextComponent("renacer.registro.mision_de", e.asignados).getString();
        int maxW = x1 - 8 - 160 - tx;
        font.draw(ms, recorta(quien, maxW), tx, y + 25, 0xFF8090A0);
        // distancia y flecha (si está en esta dimensión)
        String dim = yo.level.dimension().location().toString();
        String dist;
        boolean flecha = false;
        if (e.estado == Alma.LLEVADA && e.portador.equals(yo.getScoreboardName())) {
            dist = "";
        } else if (dim.equals(e.dim)) {
            double d = Math.sqrt(yo.distanceToSqr(e.x, e.y, e.z));
            dist = d < 4 ? new TranslationTextComponent("renacer.hud.aqui").getString() : (int) d + " m";
            flecha = d >= 4;
        } else {
            dist = new TranslationTextComponent("renacer.dim." + e.dim.replace(':', '.')).getString();
        }
        int w = font.width(dist);
        int dx = x1 - 8 - 160 - w;
        if (!dist.isEmpty() && dx > tx + font.width(donde) + 6) {
            font.drawShadow(ms, dist, dx, y + 15, 0xFFFFFFFF);
            if (flecha) {
                double ang = Math.atan2(e.z - yo.getZ(), e.x - yo.getX()) - Math.toRadians(yo.yRot + 90);
                HudMision.flecha(ms, dx - 8, y + 19, (float) ang, acento);
            }
        }
    }

    private String recorta(String s, int w) {
        if (font.width(s) <= w) {
            return s;
        }
        String r = s;
        while (r.length() > 3 && font.width(r + "…") > w) {
            r = r.substring(0, r.length() - 1);
        }
        return r + "…";
    }
}
