package com.axelismon.client;

import com.axelismon.EquipoPayload;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/** El equipo: quiénes están, quién invita y a quién se puede invitar. Se abre desde el mapa. */
final class PantallaEquipo extends Screen {
    private record Boton(int[] r, String texto, int color, Runnable hace) {
    }

    private static final int ANCHO = 330;
    private static final int FILA = 19;
    private static final int VISIBLES = 7;

    private final Screen antes;
    private final long nace = Util.getMillis();
    private final List<Boton> botones = new ArrayList<>();
    private int baja;
    /** Al darle a salir o sacar se pregunta una vez. */
    private String seguro = "";

    PantallaEquipo(Screen antes) {
        super(Component.literal("Equipo"));
        this.antes = antes;
        Sonidos.tocar("abre", 1f, 0.5f);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float dt) {
        g.fillGradient(0, 0, width, height, 0x8807070B, 0xBB07070B);
    }

    private void boton(GuiGraphics g, int x, int y, int w, String t, int color, int mx, int my, Runnable r) {
        int[] q = {x, y, w, 15};
        PanelViaje.boton(g, font, q, t, true, color, mx, my);
        botones.add(new Boton(q, t, color, r));
    }

    private void cara(GuiGraphics g, java.util.UUID id, int x, int y, int color) {
        g.fill(x - 1, y - 1, x + 13, y + 13, color);
        PlayerInfo i = minecraft.getConnection() == null ? null : minecraft.getConnection().getPlayerInfo(id);
        PlayerFaceRenderer.draw(g, i != null ? i.getSkin() : net.minecraft.client.resources.DefaultPlayerSkin.get(id), x, y, 12);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float dt) {
        renderBackground(g, mx, my, dt);
        botones.clear();
        EquipoPayload e = Marcas.equipo;
        if (e == null || minecraft.player == null) {
            return;
        }
        float a = Mth.clamp((Util.getMillis() - nace) / 220f, 0, 1);
        a = 1 - (1 - a) * (1 - a);
        int alto = 46 + VISIBLES * FILA + 32;
        int x = (width - ANCHO) / 2;
        int y = (height - alto) / 2 + Math.round((1 - a) * 14);
        int mitad = ANCHO / 2;
        Pincel.panel(g, x, y, ANCHO, alto, a);
        for (int i = 0; i < 30; i++) {
            g.fill(x + 1, y + 1 + i, x + ANCHO - 1, y + 2 + i, Pincel.alfa(0xFF6FC3E8, 0.15f * a * (1 - i / 30f)));
        }
        g.drawString(font, Pincel.negra("Equipo"), x + 12, y + 9, Pincel.alfa(0xFF6FC3E8, a), false);
        g.fill(x + mitad, y + 28, x + mitad + 1, y + alto - 30, Pincel.alfa(Pincel.BLANCO, 0.15f * a));

        // a la izquierda, el equipo
        int n = e.miembros().size();
        g.drawString(font, Pincel.fina(e.tiene() ? "Tu equipo, " + n + " de " + e.maximo() : "Todavía no tienes equipo"), x + 12, y + 28, Pincel.alfa(Pincel.BLANCO, 0.75f * a), false);
        boolean jefe = e.tiene() && e.miembros().get(0).id().equals(minecraft.player.getUUID());
        int fy = y + 44;
        for (int i = 0; i < n; i++) {
            EquipoPayload.Miembro m = e.miembros().get(i);
            boolean yo = m.id().equals(minecraft.player.getUUID());
            cara(g, m.id(), x + 13, fy + 1, Marcas.color(i));
            g.drawString(font, Pincel.fina(m.nombre()), x + 32, fy + 3, Pincel.alfa(m.conectado() ? Marcas.color(i) : 0xFF8A8A92, a), false);
            if (jefe && !yo) {
                String q = "echar|" + m.nombre();
                boton(g, x + mitad - 52, fy, 44, seguro.equals(q) ? "¿Sacar?" : "Sacar", 0xFFFF8B6B, mx, my, () -> confirmar(q));
            }
            fy += FILA;
        }
        if (e.tiene()) {
            boton(g, x + 12, y + alto - 24, 88, seguro.equals("salir") ? "¿De verdad?" : "Salir del equipo", 0xFFFF8B6B, mx, my, () -> confirmar("salir"));
        }

        // a la derecha, quién invita y a quién invitar
        int dx = x + mitad + 10;
        int an = mitad - 20;
        fy = y + 44;
        if (!e.invitan().isEmpty() && !e.tiene()) {
            g.drawString(font, Pincel.fina("Te invitan"), dx, y + 28, Pincel.alfa(0xFF7BD66A, a), false);
            for (String s : e.invitan().subList(0, Math.min(VISIBLES, e.invitan().size()))) {
                g.drawString(font, Pincel.fina(s), dx, fy + 3, Pincel.alfa(Pincel.BLANCO, a), false);
                boton(g, dx + an - 74, fy, 48, "Aceptar", 0xFF7BD66A, mx, my, () -> Marcas.pedir("aceptar|" + s));
                boton(g, dx + an - 22, fy, 22, "No", 0xFFFF8B6B, mx, my, () -> Marcas.pedir("rechazar|" + s));
                fy += FILA;
            }
        } else {
            g.drawString(font, Pincel.fina("Invitar a alguien"), dx, y + 28, Pincel.alfa(Pincel.BLANCO, 0.75f * a), false);
            List<PlayerInfo> otros = minecraft.getConnection() == null ? List.of() : minecraft.getConnection().getOnlinePlayers().stream()
                    .filter(q -> Marcas.lugar(q.getProfile().getId()) < 0 && !q.getProfile().getId().equals(minecraft.player.getUUID()))
                    .sorted(java.util.Comparator.comparing(q -> q.getProfile().getName(), String.CASE_INSENSITIVE_ORDER)).toList();
            baja = Mth.clamp(baja, 0, Math.max(0, otros.size() - VISIBLES));
            if (otros.isEmpty()) {
                g.drawString(font, Pincel.fina("No hay nadie más conectado"), dx, fy + 3, Pincel.alfa(Pincel.BLANCO, 0.5f * a), false);
            }
            for (PlayerInfo q : otros.subList(baja, Math.min(otros.size(), baja + VISIBLES))) {
                String s = q.getProfile().getName();
                PlayerFaceRenderer.draw(g, q.getSkin(), dx, fy + 1, 12);
                g.drawString(font, Pincel.fina(s), dx + 18, fy + 3, Pincel.alfa(Pincel.BLANCO, a), false);
                if (n < e.maximo()) {
                    boton(g, dx + an - 46, fy, 46, "Invitar", 0xFF6FC3E8, mx, my, () -> Marcas.pedir("invitar|" + s));
                }
                fy += FILA;
            }
        }
        boton(g, x + ANCHO - 82, y + alto - 24, 72, antes == null ? "Cerrar" : "Volver", 0xFF7BD66A, mx, my, this::onClose);
    }

    private void confirmar(String q) {
        if (seguro.equals(q)) {
            Marcas.pedir(q);
            seguro = "";
        } else {
            seguro = q;
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        for (Boton q : List.copyOf(botones)) {
            if (PanelViaje.dentro(q.r, mx, my)) {
                Sonidos.tocar("clic", 1f, 0.5f);
                String s = seguro;
                q.hace.run();
                if (s.equals(seguro)) {
                    seguro = "";
                }
                return true;
            }
        }
        seguro = "";
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        baja -= (int) Math.signum(dy);
        return true;
    }

    @Override
    public void onClose() {
        minecraft.setScreen(antes);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
