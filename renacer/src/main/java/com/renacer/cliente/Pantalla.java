package com.renacer.cliente;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.renacer.altar.Ritual;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.gui.widget.Widget;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.GameType;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.event.TickEvent;

/**
 * (Cliente) Efectos de pantalla: el destello al renacer (y el azul al quedar como alma), el temblor y la luz cuando estás cerca de un
 * ritual, y la pantalla de muerte con su aviso ("Continuar como alma").
 */
public final class Pantalla {
    private Pantalla() {
    }

    private static int destello, destelloMax, color;
    /** Lo que pide el ritual más cercano en este cuadro: temblor y luz. */
    private static float temblor, luzRitual;
    private static long cuadroRitual;
    private static float reloj;

    public static void destello(int ticks, int argb) {
        destello = ticks;
        destelloMax = Math.max(1, ticks);
        color = argb;
    }

    /** Lo llama el altar mientras dibuja su ritual: cerca del altar tiembla al bajar el rayo y al renacer, y se ilumina al renacer. */
    public static void cercaDeRitual(BlockPos pos, float t) {
        Minecraft mc = Minecraft.getInstance();
        Vector3d c = mc.gameRenderer.getMainCamera().getPosition();
        double d = Math.sqrt(c.distanceToSqr(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5));
        float cerca = (float) MathHelper.clamp(1 - d / 28.0, 0, 1);
        float tiembla = Ritual.entre(t, Ritual.RAYO + 14, Ritual.RAYO + 20) * (1 - Ritual.entre(t, Ritual.RAYO + 24, Ritual.RAYO + 50)) * 0.6F
                // el aire se parte
                + Ritual.entre(t, Ritual.GRIETA, Ritual.GRIETA + 3) * (1 - Ritual.entre(t, Ritual.GRIETA + 6, Ritual.GRIETA + 22)) * 0.85F
                // la grieta abierta retumba
                + 0.22F * Grieta.abierta(t)
                // el alma entra
                + Ritual.entre(t, Ritual.ABSORBE_FIN - 2, Ritual.ABSORBE_FIN) * (1 - Ritual.entre(t, Ritual.ABSORBE_FIN + 2, Ritual.ABSORBE_FIN + 16)) * 0.5F
                // se cierra de golpe y renace
                + Ritual.entre(t, Ritual.RENACE - 2, Ritual.RENACE) * (1 - Ritual.entre(t, Ritual.RENACE + 4, Ritual.RENACE + 30));
        float luz = (1 - Ritual.lineal(t, Ritual.RENACE, Ritual.RENACE + 16)) * (t >= Ritual.RENACE ? 1 : 0);
        temblor = Math.max(temblor, tiembla * cerca);
        luzRitual = Math.max(luzRitual, luz * cerca * 0.85F);
        cuadroRitual = System.nanoTime();
    }

    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) {
            return;
        }
        if (destello > 0) {
            destello--;
        }
        reloj += 1;
        if (Minecraft.getInstance().level == null) {
            DatosCliente.olvidar();
        }
    }

    public static void camara(EntityViewRenderEvent.CameraSetup e) {
        CamaraRitual.camara(e);
        if (System.nanoTime() - cuadroRitual > 200_000_000L) {
            temblor = 0;
            luzRitual = 0;
            return;
        }
        if (temblor > 0.01F) {
            float t = reloj + (float) e.getRenderPartialTicks();
            float k = temblor * 1.6F;
            e.setPitch(e.getPitch() + (MathHelper.sin(t * 2.3F) * 0.6F + MathHelper.sin(t * 5.1F) * 0.4F) * k);
            e.setYaw(e.getYaw() + (MathHelper.sin(t * 1.7F + 1) * 0.5F + MathHelper.sin(t * 4.3F) * 0.3F) * k);
            e.setRoll(e.getRoll() + MathHelper.sin(t * 3.1F + 2) * 0.8F * k);
        }
        temblor *= 0.6F;
    }

    public static void hud(RenderGameOverlayEvent.Post e) {
        if (e.getType() != RenderGameOverlayEvent.ElementType.ALL) {
            return;
        }
        MatrixStack ms = e.getMatrixStack();
        int w = e.getWindow().getGuiScaledWidth(), h = e.getWindow().getGuiScaledHeight();
        HudMision.dibujar(ms, w, h, e.getPartialTicks());
        Avisos.dibujar(ms, w, h, e.getPartialTicks());
        if (destello > 0) {
            float f = (destello - e.getPartialTicks()) / destelloMax;
            int a = (int) (MathHelper.clamp(f * f, 0, 1) * ((color >>> 24) & 255));
            AbstractGui.fill(ms, 0, 0, w, h, (a << 24) | (color & 0xFFFFFF));
        }
        if (luzRitual > 0.01F && System.nanoTime() - cuadroRitual < 200_000_000L) {
            int a = (int) (MathHelper.clamp(luzRitual, 0, 1) * 235);
            AbstractGui.fill(ms, 0, 0, w, h, (a << 24) | 0xFFF6E0);
        }
        // el altar la vuelve a pedir en el siguiente cuadro (si no, se quedaba prendida)
        luzRitual = 0;
    }

    // ------------------------------------------------------------------ pantalla de muerte

    private static boolean mueroComoAlma() {
        Minecraft mc = Minecraft.getInstance();
        return DatosCliente.conMod && mc.gameMode != null && (mc.gameMode.getPlayerMode() == GameType.SURVIVAL
                || mc.gameMode.getPlayerMode() == GameType.ADVENTURE);
    }

    /** Cuando mueres como alma, la pantalla de muerte de siempre se cambia por la del Renacer. */
    public static void abrirPantalla(GuiOpenEvent e) {
        if (e.getGui() instanceof DeathScreen && mueroComoAlma()) {
            e.setGui(new PantallaMuerte(PantallaMuerte.causa((DeathScreen) e.getGui())));
        }
    }

    public static void muerteInit(GuiScreenEvent.InitGuiEvent.Post e) {
        if (!(e.getGui() instanceof DeathScreen) || !mueroComoAlma()) {
            return;
        }
        for (Widget w : e.getWidgetList()) {
            if (w instanceof Button) {
                w.setMessage(new TranslationTextComponent("renacer.muerte.boton"));
                break;
            }
        }
    }

    public static void muerteDibujo(GuiScreenEvent.DrawScreenEvent.Post e) {
        if (!(e.getGui() instanceof DeathScreen) || !mueroComoAlma()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        int w = e.getGui().width;
        int y = e.getGui().height / 4 + 150;
        AbstractGui.drawCenteredString(e.getMatrixStack(), mc.font, new TranslationTextComponent("renacer.muerte.linea1").withStyle(TextFormatting.AQUA), w / 2,
                y, 0xFFFFFF);
        AbstractGui.drawCenteredString(e.getMatrixStack(), mc.font, new TranslationTextComponent("renacer.muerte.linea2").withStyle(TextFormatting.GRAY), w / 2,
                y + 12, 0xFFFFFF);
    }
}
