package com.coleccionista.client;

import com.axeliscore.forma.client.FormasCliente;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ToggleKeyMapping;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.common.MinecraftForge;

/**
 * (Cliente) (6-dic, Axelis: "quiero que quites el que puedan correr, solamente caminar") Las piezas vivas solo caminan: ni la tecla de
 * correr ni el doble toque de adelante las hacen correr. El organizador, quien está transformado (Cascabel) y los fantasmas sí corren.
 * Se vuelve a permitir con {@code /evento correr si}.
 * <p>Va en {@link MovementInputUpdateEvent}, que Minecraft lanza dentro del movimiento del jugador justo antes de decidir si corre: ahí se
 * suelta la tecla de correr (también en modo "alternar") y se deja de correr. Con el doble toque de adelante a lo mucho corre un tick.
 */
public final class SoloCaminar {
    private SoloCaminar() {
    }

    public static void init() {
        MinecraftForge.EVENT_BUS.addListener(SoloCaminar::movimiento);
    }

    /** ¿Soy una pieza viva del evento, sin transformar, y no se puede correr? */
    public static boolean aplica() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && EventoCliente.activo() && !EventoCliente.correr() && EventoCliente.vivo(EventoCliente.yo())
                && !FormasCliente.transformado(mc.player);
    }

    private static void movimiento(MovementInputUpdateEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.getEntity() != mc.player || !aplica()) {
            return;
        }
        KeyMapping k = mc.options.keySprint;
        if (k.isDown()) {
            if (k instanceof ToggleKeyMapping && mc.options.toggleSprint().get()) {
                // en modo "alternar", apretar otra vez la apaga
                k.setDown(true);
            } else {
                k.setDown(false);
            }
        }
        if (mc.player.isSprinting()) {
            mc.player.setSprinting(false);
        }
    }
}
