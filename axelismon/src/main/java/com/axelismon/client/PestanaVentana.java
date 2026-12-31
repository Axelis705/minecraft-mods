package com.axelismon.client;

import com.axelismon.Axelismon;
import com.axelismon.client.mixin.ContenedorAccesor;
import com.axelismon.client.mixin.PantallaAccesor;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;

import java.util.function.Predicate;

/**
 * Las pestañas de arriba del inventario (Inventario, Misiones y, si se pide en la config, Facciones), con el estilo de la ventana. Sustituyen a
 * las tres grises de CustomNPCs y abren sus mismas pantallas; si CustomNPCs no está, no aparece ninguna.
 */
public final class PestanaVentana extends AbstractButton {
    private static final String DE_CNPC = "noppes.npcs.client.gui.player.tabs.";
    static final int ANCHO = 28;
    private static final int ALTO = 25;

    public enum Tipo {
        INVENTARIO("Inventario", "ic_mochila", null),
        MISIONES("Misiones", "ic_misiones", "noppes.npcs.client.gui.player.GuiQuestLog"),
        FACCIONES("Facciones", "ic_facciones", "noppes.npcs.client.gui.player.GuiFaction");

        final String nombre;
        final ResourceLocation icono;
        final String pantalla;

        Tipo(String nombre, String icono, String pantalla) {
            this.nombre = nombre;
            this.icono = ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "textures/gui/" + icono + ".png");
            this.pantalla = pantalla;
        }
    }

    private final Tipo tipo;
    private final Screen pantalla;
    private final int lugar;
    private final boolean elegida;

    private PestanaVentana(Screen pantalla, Tipo tipo, int lugar) {
        super(0, 0, ANCHO, ALTO, Component.literal(tipo.nombre));
        this.tipo = tipo;
        this.pantalla = pantalla;
        this.lugar = lugar;
        this.elegida = tipo.pantalla == null ? pantalla instanceof InventoryScreen : pantalla.getClass().getName().equals(tipo.pantalla);
        setTooltip(Tooltip.create(getMessage()));
        acomodar();
    }

    /** ¿Es una pantalla de jugador de CustomNPCs (misiones, facciones)? */
    static boolean deCnpc(Screen s) {
        return s.getClass().getName().startsWith("noppes.npcs.client.gui.player.");
    }

    /** Cambia las pestañas de CustomNPCs por las nuestras. Se llama cada vez que la pantalla se arma. */
    static void cambiar(Screen s) {
        PantallaAccesor a = (PantallaAccesor) s;
        Predicate<Object> suya = o -> o.getClass().getName().startsWith(DE_CNPC);
        boolean habia = a.axelismon$dibujables().removeIf(suya);
        habia |= a.axelismon$hijos().removeIf(suya);
        a.axelismon$narrables().removeIf(suya);
        if (!habia) {
            return;
        }
        // si la pantalla se volvió a armar sola, las nuestras de antes sobran
        Predicate<Object> nuestra = o -> o instanceof PestanaVentana;
        a.axelismon$dibujables().removeIf(nuestra);
        a.axelismon$hijos().removeIf(nuestra);
        a.axelismon$narrables().removeIf(nuestra);
        int i = 0;
        for (Tipo t : Tipo.values()) {
            if (t != Tipo.FACCIONES || com.axelismon.Config.actual.pestanaFacciones || s.getClass().getName().equals(t.pantalla)) {
                a.axelismon$agregar(new PestanaVentana(s, t, i++));
            }
        }
    }

    /** Hasta dónde llegan las pestañas, contando desde la izquierda de la ventana (0 = no hay). */
    static int ocupan(Screen s) {
        int n = 0;
        for (Object o : s.children()) {
            if (o instanceof PestanaVentana p) {
                n = Math.max(n, p.lugar + 1);
            }
        }
        return n == 0 ? 0 : 4 + n * (ANCHO + 2);
    }

    /** Se pega a la ventana aunque esta se mueva (al abrir el libro de recetas se recorre). */
    private void acomodar() {
        int x = (pantalla.width - 176) / 2;
        int y = (pantalla.height - 180) / 2;
        if (pantalla instanceof ContenedorAccesor c) {
            x = c.axelismon$izquierda();
            y = c.axelismon$arriba();
        } else {
            x = (pantalla.width - 280) / 2;
        }
        setX(x + 4 + lugar * (ANCHO + 2));
        setY(y - ALTO + 3);
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
        acomodar();
        int[] c = Temas.coloresArriba();
        boolean sobre = isHovered() && !elegida;
        // la elegida se funde con la ventana; las otras quedan más bajas y oscuras, detrás
        int y = getY() + (elegida ? 0 : sobre ? 2 : 4);
        int abajo = getY() + ALTO + (elegida ? 1 : -3);
        int fondo = elegida ? c[0] : FastColor.ARGB32.lerp(sobre ? 0.18f : 0.38f, c[0], c[1]);
        int luz = elegida ? c[2] : FastColor.ARGB32.lerp(0.45f, c[2], c[1]);
        int sombra = elegida ? c[3] : FastColor.ARGB32.lerp(0.55f, c[3], c[1]);
        Estilo.pestana(g, getX(), y, ANCHO, abajo, fondo, c[1], luz, sombra);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        float k = elegida || sobre ? 1f : 0.8f;
        g.setColor(k, k, k, 1f);
        g.blit(tipo.icono, getX() + 6, getY() + (elegida ? 4 : 6), 0, 0, 16, 16, 16, 16);
        g.setColor(1f, 1f, 1f, 1f);
    }

    @Override
    public void playDownSound(SoundManager s) {
        if (!elegida) {
            Sonidos.tocar("clic", 1.15f, 0.5f);
        }
    }

    @Override
    public void onPress() {
        Minecraft mc = Minecraft.getInstance();
        if (elegida || mc.player == null) {
            return;
        }
        if (tipo.pantalla == null) {
            mc.setScreen(new InventoryScreen(mc.player));
            return;
        }
        try {
            // GuiQuestLog pide al jugador; GuiFaction no pide nada
            var con = Class.forName(tipo.pantalla).getConstructors()[0];
            mc.setScreen((Screen) (con.getParameterCount() == 0 ? con.newInstance() : con.newInstance(mc.player)));
        } catch (ReflectiveOperationException | RuntimeException e) {
            Axelismon.LOG.warn("[Axelismon] No se pudo abrir {}", tipo.pantalla, e);
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput n) {
        defaultButtonNarrationText(n);
    }
}
