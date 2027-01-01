package prueba.axelismon;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Prueba de la pantalla (solo en GitHub Actions): entra al mundo, toma fotos del saldo en la esquina y cierra el juego. */
public final class PruebaCliente implements ClientModInitializer {
    private int ticks;

    @Override
    public void onInitializeClient() {
        String fase = System.getProperty("prueba.fase");
        if ("paisajes".equals(fase)) {
            Paisajes.registrar();
            return;
        }
        if ("estilos".equals(fase)) {
            Estilos.registrar();
            return;
        }
        if ("pokes".equals(fase)) {
            PruebaPokes.registrar();
            return;
        }
        if ("viaje".equals(fase)) {
            PruebaViaje.registrar();
            return;
        }
        if ("mapa".equals(fase)) {
            PruebaMapa.registrar();
            return;
        }
        if ("mercado".equals(fase)) {
            PruebaMercado.registrar();
            return;
        }
        if ("cajas".equals(fase)) {
            PruebaCajas.registrar();
            return;
        }
        if ("lider".equals(fase)) {
            PruebaLider.registrar();
            return;
        }
        if ("mano".equals(fase)) {
            PruebaMano.registrar();
            return;
        }
        if ("menu".equals(fase)) {
            // la pantalla de inicio: fotos de la entrada, contando desde que se quita la pantalla de carga
            ClientTickEvents.END_CLIENT_TICK.register(mc -> {
                if (mc.screen == null || mc.getOverlay() != null || ticks < 140 && !mc.screen.getClass().getSimpleName().equals("PantallaInicio")) {
                    return;
                }
                ticks++;
                switch (ticks) {
                    case 14, 26, 34, 44, 54, 68, 82, 92, 130 -> foto(mc, "menu_" + (100 + ticks) + ".png");
                    case 140 -> {
                        System.out.println("[PRUEBA] la tienda sale de: " + mc.getResourceManager().getResource(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("cobbledollars", "textures/gui/shop/shop_base.png")).map(r -> r.sourcePackId()).orElse("nada"));
                        mc.setScreen(new net.minecraft.client.gui.screens.options.OptionsScreen(mc.screen, mc.options));
                    }
                    case 160 -> {
                        foto(mc, "menu_300_opciones.png");
                        mc.setScreen(new net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen(mc.screen));
                    }
                    case 180 -> {
                        foto(mc, "menu_310_servidores.png");
                        // la imagen propia: se pone un dibujo de prueba en config/axelismon/fondo.png
                        try {
                            var img = new java.awt.image.BufferedImage(800, 600, java.awt.image.BufferedImage.TYPE_INT_RGB);
                            for (int i = 0; i < 800 * 600; i++) {
                                img.setRGB(i % 800, i / 800, (i % 800 / 50 + i / 800 / 50) % 2 == 0 ? 0x2E8B57 : 0x87CEEB);
                            }
                            var dir = mc.gameDirectory.toPath().resolve("config/axelismon");
                            java.nio.file.Files.createDirectories(dir);
                            javax.imageio.ImageIO.write(img, "png", dir.resolve("fondo.png").toFile());
                            Class<?> cfg = Class.forName("com.axelismon.Config");
                            cfg.getField("fondoMenu").set(cfg.getField("actual").get(null), "imagen");
                            mc.setScreen((net.minecraft.client.gui.screens.Screen) Class.forName("com.axelismon.client.PantallaInicio").getConstructor().newInstance());
                        } catch (Exception e) {
                            System.out.println("[PRUEBA] FALLA imagen propia: " + e);
                        }
                    }
                    case 250 -> foto(mc, "menu_320_imagen.png");
                    case 260 -> {
                        System.out.println("[PRUEBA] menú terminado");
                        mc.stop();
                    }
                    default -> {
                    }
                }
            });
            return;
        }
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
                case 168 -> {
                    mc.player.connection.sendCommand("hudsaldo mostrar");
                    mc.player.connection.sendCommand("hudsaldo posicion arriba_derecha");
                }
                case 175 -> mc.setScreen(new InventoryScreen(mc.player));
                case 177 -> foto(mc, "6_inventario_entrando.png");
                case 186 -> raton(mc, 9);
                case 192 -> foto(mc, "7_inventario.png");
                case 196 -> mc.setScreen(null);
                case 200 -> usar(mc, 2, 0, 0);
                case 212 -> {
                    raton(mc, 0);
                    foto(mc, "8_cofre.png");
                }
                case 216 -> mc.player.closeContainer();
                case 222 -> usar(mc, -2, 0, 0);
                case 236 -> foto(mc, "9_horno.png");
                case 240 -> mc.player.closeContainer();
                case 246 -> usar(mc, 0, 0, 2);
                case 258 -> foto(mc, "10_mesa.png");
                case 262 -> mc.player.closeContainer();
                case 270 -> {
                    System.out.println("[PRUEBA] cliente terminado");
                    mc.stop();
                }
                default -> {
                }
            }
        });
    }

    /** Hace clic derecho en el bloque que está a (dx, dy, dz) del jugador. */
    private static void usar(Minecraft mc, int dx, int dy, int dz) {
        BlockPos pos = mc.player.blockPosition().offset(dx, dy, dz);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        InteractionResult r = mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
        System.out.println("[PRUEBA] usar " + mc.level.getBlockState(pos) + " → " + r);
    }

    /** Pone el ratón encima de la casilla número {@code n} de la ventana abierta (para ver el brillo). */
    private static void raton(Minecraft mc, int n) {
        if (!(mc.screen instanceof AbstractContainerScreen<?> s)) {
            return;
        }
        try {
            java.lang.reflect.Field fl = AbstractContainerScreen.class.getDeclaredField("leftPos");
            java.lang.reflect.Field ft = AbstractContainerScreen.class.getDeclaredField("topPos");
            fl.setAccessible(true);
            ft.setAccessible(true);
            Slot slot = s.getMenu().slots.get(n);
            double esc = mc.getWindow().getGuiScale();
            double x = (fl.getInt(s) + slot.x + 8) * esc;
            double y = (ft.getInt(s) + slot.y + 8) * esc;
            java.lang.reflect.Field fx = MouseHandler.class.getDeclaredField("xpos");
            java.lang.reflect.Field fy = MouseHandler.class.getDeclaredField("ypos");
            fx.setAccessible(true);
            fy.setAccessible(true);
            fx.setDouble(mc.mouseHandler, x);
            fy.setDouble(mc.mouseHandler, y);
            System.out.println("[PRUEBA] ratón en la casilla " + n + " (" + x + ", " + y + ")");
        } catch (Exception e) {
            System.out.println("[PRUEBA] no se pudo mover el ratón: " + e);
        }
    }

    private static void foto(Minecraft mc, String nombre) {
        Screenshot.grab(mc.gameDirectory, nombre, mc.getMainRenderTarget(), c -> System.out.println("[PRUEBA] foto " + nombre + ": " + c.getString()));
    }
}
