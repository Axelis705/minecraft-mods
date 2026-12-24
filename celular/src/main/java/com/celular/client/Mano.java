package com.celular.client;

import com.celular.Bolsillo;
import com.celular.PhoneUse;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * Con la K, tus cosas no se mueven: el celular se queda donde está (en la mochila, la barra o el bolsillo). Mientras lo usas, solo se
 * dibuja en tu mano: en la izquierda si está libre (lo que traes en la derecha se queda ahí) o, si las dos están ocupadas, en la derecha.
 * Es nada más un dibujo en este juego: al cerrar el celular se regresa lo que había. A los demás se lo enseña el servidor (PhoneUse).
 */
final class Mano {
    private static Inventory inv;
    private static int lugar = -1;
    private static ItemStack antes = ItemStack.EMPTY, dibujo = ItemStack.EMPTY;

    private Mano() {
    }

    /** Cada cuadro; {@code pantalla}: lo que se ve en el celular; {@code abierto}: ¿lo estoy usando? */
    static void cuadro(Minecraft mc, int pantalla, boolean abierto) {
        if (mc.player == null) {
            inv = null;
            lugar = -1;
            return;
        }
        Inventory i = mc.player.getInventory();
        if (i != inv) {
            inv = i;                                   // otro mundo o revivió: el inventario es otro
            lugar = -1;
        }
        if (!abierto || lugar >= 0 && lugar != 40 && lugar != ClientHooks.selected(i)) {
            soltar();
            if (!abierto) {
                return;
            }
        }
        if (lugar < 0) {
            if (Flash.inHand(mc)) {
                return;
            }
            ItemStack c = celular(mc);
            if (c.isEmpty()) {
                return;
            }
            lugar = !mc.player.getMainHandItem().isEmpty() && mc.player.getOffhandItem().isEmpty() ? 40 : ClientHooks.selected(i);
            dibujo = c.copy();
            antes = i.getItem(lugar);
        } else if (i.getItem(lugar) != dibujo) {
            antes = i.getItem(lugar);                  // el servidor cambió lo que había ahí
        }
        PhoneUse.put(dibujo, pantalla);
        i.setItem(lugar, dibujo);
    }

    /** Regresa a la mano lo que había. */
    static void soltar() {
        if (lugar >= 0 && inv != null) {
            if (inv.getItem(lugar) == dibujo) {
                inv.setItem(lugar, antes);
            }
            lugar = -1;
            antes = dibujo = ItemStack.EMPTY;
        }
    }

    /** El celular que traigo aunque no esté en la mano. */
    private static ItemStack celular(Minecraft mc) {
        if (!Bolsillo.mio.isEmpty()) {
            return Bolsillo.mio;
        }
        for (int k = 0; k < 36; k++) {
            ItemStack s = mc.player.getInventory().getItem(k);
            if (Bolsillo.celular(s)) {
                return s;
            }
        }
        return ItemStack.EMPTY;
    }

    /** ¿Lo que hay en esta mano es solo el dibujo? */
    static boolean dibujado() {
        return lugar >= 0;
    }
}
