package com.axelismon.client;

import com.axelismon.Axelismon;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** La moneda con el logo. Hay un dibujo por cada escala de interfaz: así cada píxel cae en su lugar y se ve limpia y centrada. */
public final class Logo {
    private Logo() {
    }

    /** Lo que mide la moneda chica, en píxeles de interfaz. */
    public static final int CHICA = 12;
    private static final int GRANDE = 48;
    private static final ResourceLocation[] CHICAS = new ResourceLocation[6];
    private static final ResourceLocation[] GRANDES = new ResourceLocation[6];

    static {
        for (int i = 0; i < 6; i++) {
            CHICAS[i] = ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "textures/gui/moneda_" + (i + 1) + ".png");
            GRANDES[i] = ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "textures/gui/logo_" + (i + 1) + ".png");
        }
    }

    static int escala() {
        return Mth.clamp((int) Math.round(Minecraft.getInstance().getWindow().getGuiScale()), 1, 6);
    }

    public static void chica(GuiGraphics g, int x, int y) {
        poner(g, CHICAS[escala() - 1], x, y, CHICA, CHICA * escala());
    }

    /** El logo más fino, suavizado, para dibujarlo en el mundo. */
    static ResourceLocation textura() {
        Minecraft.getInstance().getTextureManager().getTexture(GRANDES[5]).setFilter(true, false);
        return GRANDES[5];
    }

    /** Centrada en (0, 0) de la pila: se usa girando y creciendo, por eso va suavizada. */
    static void grande(GuiGraphics g) {
        ResourceLocation r = GRANDES[escala() - 1];
        Minecraft.getInstance().getTextureManager().getTexture(r).setFilter(true, false);
        poner(g, r, -GRANDE / 2, -GRANDE / 2, GRANDE, GRANDE * escala());
    }

    /** Las orillas son medio transparentes: sin prender la mezcla se ven como un borde sucio. */
    static void poner(GuiGraphics g, ResourceLocation r, int x, int y, int lado, int textura) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.blit(r, x, y, lado, lado, 0, 0, textura, textura, textura, textura);
    }
}
