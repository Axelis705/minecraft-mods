package com.coleccionista.client;

import com.axeliscore.data.client.ClientData;
import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.client.G;
import com.axeliscore.ui.Ui;
import com.coleccionista.Coleccionista;
import com.coleccionista.voz.Voz;
import com.coleccionista.voz.VozPuente;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.common.MinecraftForge;

/**
 * (Cliente) La cinta en la boca: el servidor avisa quién la lleva; a ese jugador su micrófono le manda silencio ({@link VozPuente#yoMudo},
 * ver {@code VozPlugin}) y abajo le sale el aviso de que nadie lo oye (así no se confunde con el foquito de "hablando" del chat de voz).
 */
public final class MudoCliente {
    private MudoCliente() {
    }

    public static void init() {
        ClientData.listen(Voz.KEY_MUDO, t -> VozPuente.yoMudo = Nbt.b(t, "mudo"));
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> VozPuente.yoMudo = false);
        com.axeliscore.fx.client.Hud.add(MudoCliente::hud);
        com.axeliscore.fx.client.Hud.add(MudoCliente::prueba);
    }

    /**
     * La prueba de voz (30-nov-2026): a la derecha, si te oyen o no, cuántos, si tu voz va cambiada y si solo te oye tu grupo. Solo
     * con el eco prendido ({@code /evento voz eco} o el botón del panel).
     */
    private static void prueba(G g, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        net.minecraft.nbt.CompoundTag t = ClientData.get(Voz.KEY_YO);
        if (t == null || !Nbt.b(t, "eco") || mc.player == null || mc.options.hideGui) {
            return;
        }
        String m = Coleccionista.MODID + ".voz.yo.";
        java.util.List<String> l = new java.util.ArrayList<>();
        l.add(Component.translatable(m + "titulo").getString());
        if (!Nbt.b(t, "svc")) {
            l.add(Component.translatable(m + "sin_svc").getString());
        }
        if (Nbt.b(t, "mudo")) {
            l.add(Component.translatable(m + "callado").getString());
        } else {
            l.add(Component.translatable(m + "oyen", Nbt.i(t, "oyen")).getString());
            float tono = t.getFloat("tono");
            l.add(tono != 1F ? Component.translatable(m + "cambiada", String.format("%.2f", tono)).getString()
                    : Component.translatable(m + "normal").getString());
            if (Nbt.b(t, "fantasma")) {
                l.add(Component.translatable(m + "fantasma").getString());
            } else if (Nbt.b(t, "altavoz")) {
                l.add(Component.translatable(m + "altavoz").getString());
            } else if (Nbt.i(t, "grupo") >= 0) {
                l.add(Component.translatable(m + "grupo", Nbt.i(t, "grupo")).getString());
            }
            l.add(Component.translatable(m + "paredes").getString());
        }
        int ancho = 0;
        for (String s : l) {
            ancho = Math.max(ancho, Ui.font().width(s));
        }
        // (2-dic) antes iba arriba a la izquierda, encima de la tarjeta de la pieza: ahora a la derecha, a un tercio de la altura
        int x = w - ancho - 10, y = h / 3;
        g.fill(x - 3, y - 3, x + ancho + 4, y + l.size() * 11 + 1, Ui.alpha(0xC0100406, 1F));
        g.fill(x + ancho + 2, y - 3, x + ancho + 4, y + l.size() * 11 + 1, Nbt.b(t, "mudo") ? EventoHud.ROJO : 0xFF6FBF73);
        for (int i = 0; i < l.size(); i++) {
            g.drawString(Ui.font(), l.get(i), x + 2, y + i * 11, i == 0 ? 0xFFE8C060 : 0xFFE8E2D8, true);
        }
    }

    private static void hud(G g, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (!VozPuente.yoMudo || mc.player == null || mc.options.hideGui) {
            return;
        }
        String s = Component.translatable(Coleccionista.MODID + ".mudo.aviso").getString();
        int tw = Ui.font().width(s), x = w / 2 - tw / 2, y = h - 62;
        float puls = 0.75F + 0.25F * (float) Math.sin(System.currentTimeMillis() / 300.0);
        g.fill(x - 6, y - 4, x + tw + 6, y + 12, Ui.alpha(0xC0100406, 1F));
        g.fill(x - 6, y - 4, x - 4, y + 12, EventoHud.ROJO);
        g.drawString(Ui.font(), s, x, y, Ui.alpha(EventoHud.ROJO_CL, puls), true);
    }
}
