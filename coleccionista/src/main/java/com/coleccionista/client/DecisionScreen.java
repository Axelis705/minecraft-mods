package com.coleccionista.client;

import com.axeliscore.data.client.ClientData;
import com.axeliscore.plat.Nbt;
import com.coleccionista.Coleccionista;
import com.coleccionista.evento.Decision;
import com.coleccionista.evento.Panel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;

/**
 * (Cliente, organizador) La ventana de "¿que caiga otro?" (30-nov-2026): sale sola cuando alguien cae en la caja sorpresa, el piano o el té
 * (si no hay otra ventana abierta; si la hay, en cuanto se cierre). Dos botones grandes y lo que pasa si no contesta a tiempo.
 */
public class DecisionScreen extends Screen {
    private static final String MOD = Coleccionista.MODID;
    private static int vista = -1;

    private DecisionScreen() {
        super(Component.translatable(MOD + ".decision.titulo"));
    }

    public static void registrar() {
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> {
            if (e.phase != TickEvent.Phase.END) {
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            CompoundTag t = ClientData.get(Decision.KEY);
            if (mc.player == null || t == null || !t.contains("juego")) {
                if (mc.screen instanceof DecisionScreen) {
                    mc.setScreen(null);
                }
                return;
            }
            int n = Nbt.i(t, "n");
            if (n != vista && mc.screen == null) {
                vista = n;
                mc.setScreen(new DecisionScreen());
            }
        });
    }

    private static CompoundTag datos() {
        CompoundTag t = ClientData.get(Decision.KEY);
        return t == null ? new CompoundTag() : t;
    }

    @Override
    protected void init() {
        int w = 150, cx = width / 2, y = height / 2 + 18;
        addRenderableWidget(Button.builder(Component.translatable(MOD + ".decision.boton_otro"), b -> responder(true))
                .bounds(cx - w - 6, y, w, 22).build());
        addRenderableWidget(Button.builder(Component.translatable(MOD + ".decision.boton_seguimos"), b -> responder(false))
                .bounds(cx + 6, y, w, 22).build());
    }

    private void responder(boolean otro) {
        CompoundTag t = Panel.pedido("decidir", null);
        t.putBoolean("otro", otro);
        ClientData.send(Panel.ACCION, t);
        onClose();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        CompoundTag t = datos();
        int cx = width / 2, y = height / 2 - 52;
        g.drawCenteredString(font, Component.translatable(MOD + ".decision.juego." + Nbt.s(t, "juego")), cx, y, 0xFFB0A090);
        g.pose().pushPose();
        g.pose().translate(cx, y + 14, 0);
        g.pose().scale(2F, 2F, 1F);
        g.drawCenteredString(font, title, 0, 0, 0xFFE8C060);
        g.pose().popPose();
        g.drawCenteredString(font, Component.translatable(MOD + ".decision.cayo", Nbt.s(t, "cayo")), cx, y + 40, 0xFFE8E2D8);
        g.drawCenteredString(font, Component.translatable(MOD + ".decision.van", Nbt.i(t, "muertos"), Nbt.i(t, "vivos")), cx, y + 52, 0xFFB0A090);
        long falta = Minecraft.getInstance().level == null ? 0 : Math.max(0, (Nbt.l(t, "hasta") - Minecraft.getInstance().level.getGameTime()) / 20);
        int muertos = Nbt.i(t, "muertos"), objetivo = Nbt.i(t, "objetivo");
        Component auto = muertos < objetivo ? Component.translatable(MOD + ".decision.auto_otro", objetivo)
                : Component.translatable(MOD + ".decision.auto_seguimos", muertos);
        g.drawCenteredString(font, Component.translatable(MOD + ".decision.auto", falta, auto), cx, height / 2 + 50, 0xFF8A8078);
        super.render(g, mx, my, pt);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
