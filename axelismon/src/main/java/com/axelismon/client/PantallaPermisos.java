package com.axelismon.client;

import com.axelismon.RespuestaPayload;
import com.axelismon.serie.Permisos;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** La ventanilla del ayuntamiento: los tres permisos para montar en los Pokémon propios, con su precio. */
final class PantallaPermisos extends Screen {
    private static final ItemStack[] ICONOS = {new ItemStack(Items.SADDLE), new ItemStack(Items.NAUTILUS_SHELL), new ItemStack(Items.FEATHER)};
    private static final int[] COLORES = {0xFFD79A5B, 0xFF4FB4FF, 0xFFF2C14E};
    private static final String[] PARA = {"Para montar Pokémon que corren", "Para montar Pokémon que nadan", "Para montar Pokémon que vuelan"};
    private static final int ANCHO = 306;
    private static final int CARTA = 37;

    private final long nace = Util.getMillis();
    private final int[][] boton = new int[3][4];
    private int[] cerrar = new int[4];
    /** Al que le dio clic una vez: con otro clic lo compra (-1 = ninguno). */
    private int seguro = -1;

    PantallaPermisos() {
        super(Component.literal("Permisos"));
        Sonidos.tocar("abre", 1f, 0.5f);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float dt) {
        g.fillGradient(0, 0, width, height, 0x5507070B, 0x8807070B);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float dt) {
        renderBackground(g, mx, my, dt);
        var d = VueloCliente.dato;
        if (d == null) {
            return;
        }
        float a = Mth.clamp((Util.getMillis() - nace) / 220f, 0, 1);
        a = 1 - (1 - a) * (1 - a);
        int alto = 40 + 3 * (CARTA + 4) + 26;
        int x = (width - ANCHO) / 2;
        int y = (height - alto) / 2 + Math.round((1 - a) * 14);
        Pincel.panel(g, x, y, ANCHO, alto, a);
        for (int i = 0; i < 36; i++) {
            g.fill(x + 1, y + 1 + i, x + ANCHO - 1, y + 2 + i, Pincel.alfa(0xFF7BD66A, 0.15f * a * (1 - i / 36f)));
        }
        g.drawString(font, Pincel.negra("Ayuntamiento"), x + 12, y + 8, Pincel.alfa(0xFF7BD66A, a), false);
        g.drawString(font, Pincel.fina("Permisos para montar en tus Pokémon"), x + 12, y + 22, Pincel.alfa(Pincel.BLANCO, 0.75f * a), false);
        for (Permisos p : Permisos.values()) {
            int i = p.ordinal();
            int cy = y + 38 + i * (CARTA + 4);
            boolean tiene = (d.permisos() & p.bit()) != 0;
            g.fill(x + 10, cy, x + ANCHO - 10, cy + CARTA, Pincel.alfa(Pincel.BLANCO, 0.07f * a));
            g.fill(x + 10, cy, x + 12, cy + CARTA, Pincel.alfa(COLORES[i], a));
            g.renderItem(ICONOS[i], x + 18, cy + 10);
            g.drawString(font, Pincel.negra(p.nombre), x + 40, cy + 4, Pincel.alfa(COLORES[i], a), false);
            g.drawString(font, Pincel.fina(PARA[i]), x + 40, cy + 15, Pincel.alfa(Pincel.BLANCO, 0.7f * a), false);
            boton[i] = new int[4];
            if (tiene || (d.pide() & p.bit()) == 0) {
                g.drawString(font, Pincel.fina(tiene ? "Ya lo tienes" : "Aquí no hace falta"), x + 40, cy + 26, Pincel.alfa(tiene ? 0xFF7BD66A : Pincel.BLANCO, a), false);
            } else {
                boton[i] = new int[]{x + ANCHO - 104, cy + (CARTA - 17) / 2, 88, 17};
                boolean si = PanelViaje.alcanza(d.precios()[i]);
                PanelViaje.boton(g, font, boton[i], seguro == i ? "¿Comprarlo?" : PanelViaje.dinero(d.precios()[i]), si, COLORES[i], mx, my);
                if (!si) {
                    g.drawString(font, Pincel.fina("Te faltan monedas"), x + 40, cy + 26, Pincel.alfa(0xFFF0574F, 0.9f * a), false);
                }
            }
        }
        cerrar = new int[]{x + ANCHO - 96, y + alto - 23, 86, 17};
        PanelViaje.boton(g, font, cerrar, "Cerrar", true, 0xFF7BD66A, mx, my);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        var d = VueloCliente.dato;
        if (d == null || PanelViaje.dentro(cerrar, mx, my)) {
            Sonidos.tocar("cierra", 1f, 0.5f);
            onClose();
            return true;
        }
        for (Permisos p : Permisos.values()) {
            int i = p.ordinal();
            if (PanelViaje.dentro(boton[i], mx, my) && PanelViaje.alcanza(d.precios()[i])) {
                if (seguro == i) {
                    ClientPlayNetworking.send(new RespuestaPayload("permiso", p.clave));
                }
                Sonidos.tocar("clic", 1f, 0.5f);
                seguro = seguro == i ? -1 : i;
                return true;
            }
        }
        seguro = -1;
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
