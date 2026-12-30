package prueba.axelismon;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;

/** Prueba de la pantalla (solo en GitHub Actions): entra al mundo, toma fotos del saldo en la esquina y cierra el juego. */
public final class PruebaCliente implements ClientModInitializer {
    private int ticks;

    @Override
    public void onInitializeClient() {
        String fase = System.getProperty("prueba.fase");
        if ("clientecd".equals(fase)) {
            ClientTickEvents.END_CLIENT_TICK.register(mc -> {
                if (mc.level == null || mc.player == null) {
                    return;
                }
                ticks++;
                switch (ticks) {
                    case 60 -> foto(mc, "cd_1_al_entrar.png");
                    case 100 -> foto(mc, "cd_2_npc_paga_250.png");
                    case 182 -> foto(mc, "cd_3_compra_en_tienda_cobbledollars.png");
                    case 200 -> {
                        System.out.println("[PRUEBA] cliente terminado");
                        mc.stop();
                    }
                    default -> {
                    }
                }
            });
            return;
        }
        if (!"cliente".equals(fase)) {
            return;
        }
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.level == null || mc.player == null) {
                return;
            }
            ticks++;
            switch (ticks) {
                case 60 -> foto(mc, "1_arriba_derecha.png");
                case 92 -> foto(mc, "2_al_ganar_250.png");
                case 110 -> mc.player.connection.sendCommand("hudsaldo posicion abajo_izquierda");
                case 125 -> foto(mc, "3_abajo_izquierda.png");
                case 130 -> mc.player.connection.sendCommand("hudsaldo posicion arriba_izquierda");
                case 145 -> foto(mc, "4_arriba_izquierda.png");
                case 150 -> mc.player.connection.sendCommand("hudsaldo ocultar");
                case 165 -> foto(mc, "5_oculto.png");
                case 175 -> {
                    System.out.println("[PRUEBA] cliente terminado");
                    mc.stop();
                }
                default -> {
                }
            }
        });
    }

    private static void foto(Minecraft mc, String nombre) {
        Screenshot.grab(mc.gameDirectory, nombre, mc.getMainRenderTarget(), c -> System.out.println("[PRUEBA] foto " + nombre + ": " + c.getString()));
    }
}
