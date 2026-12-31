package prueba.axelismon;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.DispenserMenu;
import net.minecraft.world.inventory.FurnaceMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/** El juego de verdad con Cobblemon: fotos del menú y de cada ventana en los tres estilos. */
final class Estilos {
    private Estilos() {
    }

    private static int ticks;
    private static int paso = -1;
    private static int espera;
    private static final List<Runnable> PASOS = new ArrayList<>();
    private static final List<String> FOTOS = new ArrayList<>();

    static void registrar() {
        // sin avisos encima, para que las fotos muestren la ventana completa
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(c -> c.getToasts().clear());
        // como CustomNPCs: agrega sus tres pestañas a mano después de armar el inventario
        net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((c, s, w, h) -> {
            if (s instanceof InventoryScreen) {
                var l = net.fabricmc.fabric.api.client.screen.v1.Screens.getButtons(s);
                l.add(new noppes.npcs.client.gui.player.tabs.InventoryTabVanilla(s));
                l.add(new noppes.npcs.client.gui.player.tabs.InventoryTabFactions(s));
                l.add(new noppes.npcs.client.gui.player.tabs.InventoryTabQuests(s));
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.getOverlay() != null) {
                return;
            }
            if (mc.level == null) {
                if (paso >= 0 || mc.screen == null || ticks < 390 && !mc.screen.getClass().getSimpleName().equals("PantallaInicio")) {
                    return;
                }
                ticks++;
                switch (ticks) {
                    case 60, 66, 70, 74, 78, 82, 86, 89, 91, 93, 95, 97, 100, 104, 130, 260, 312, 320, 330, 380 -> foto(mc, "pk_menu_" + (100 + ticks));
                    case 300 -> {
                        try {
                            Class<?> f = Class.forName("com.axelismon.client.Fondo");
                            for (int i = 0; i < 2; i++) {
                                System.out.println("[PRUEBA] clic en el Pokémon: " + f.getMethod("clic", double.class, double.class)
                                        .invoke(null, mc.getWindow().getGuiScaledWidth() * 0.7, mc.getWindow().getGuiScaledHeight() * 0.6));
                            }
                        } catch (Exception e) {
                            System.out.println("[PRUEBA] FALLA clic: " + e);
                        }
                    }
                    case 390 -> mc.setScreen(new net.minecraft.client.gui.screens.options.OptionsScreen(mc.screen, mc.options));
                    case 420 -> foto(mc, "pk_opciones");
                    case 430 -> {
                        System.out.println("[PRUEBA] abre el mundo");
                        mc.createWorldOpenFlows().openWorld("prueba", () -> System.out.println("[PRUEBA] FALLA: no abrió el mundo"));
                    }
                    case 700 -> foto(mc, "pk_no_abre");
                    case 1600 -> mc.stop();
                    default -> {
                    }
                }
                return;
            }
            if (mc.player == null) {
                return;
            }
            if (PASOS.isEmpty()) {
                preparar(mc);
                espera = 120;
                mc.setScreen(null);
                return;
            }
            if (espera-- > 0) {
                return;
            }
            if (paso >= 0) {
                foto(mc, FOTOS.get(paso));
            }
            paso++;
            if (paso >= PASOS.size()) {
                System.out.println("[PRUEBA] estilos terminado");
                mc.stop();
                return;
            }
            PASOS.get(paso).run();
            espera = 24;
        });
    }

    private static void paso(String foto, Runnable r) {
        FOTOS.add(foto);
        PASOS.add(r);
    }

    private static void preparar(Minecraft mc) {
        paso("est_primera_vez", () -> {
            mc.setScreen(new InventoryScreen(mc.player));
            try {
                // como si le hubieran pasado la config de otro jugador, que la tenía en normal
                Class<?> k = Class.forName("com.axelismon.Config");
                Object c = k.getField("actual").get(null);
                k.getField("estiloVentanas").set(c, "normal");
                k.getField("estiloDe").set(c, "OtroJugador");
                System.out.println("[PRUEBA] estilo la primera vez: " + Class.forName("com.axelismon.client.Temas").getMethod("actual").invoke(null));
            } catch (Exception x) {
                System.out.println("[PRUEBA] FALLA estilo: " + x);
            }
        });
        for (String e : new String[]{"normal", "morado", "pokemon"}) {
            paso("est_" + e + "_1_inventario", () -> {
                estilo(e);
                mc.setScreen(new InventoryScreen(mc.player));
            });
            paso("est_" + e + "_8_misiones", () -> {
                for (var w : List.copyOf(mc.screen.children())) {
                    if (w instanceof net.minecraft.client.gui.components.AbstractButton b && b.getMessage().getString().equals("Misiones")) {
                        System.out.println("[PRUEBA] pestaña de misiones: clic");
                        b.onPress();
                        break;
                    }
                }
                System.out.println("[PRUEBA] abrió: " + mc.screen.getClass().getSimpleName());
            });
            abrir(mc, e, "2_cofre", "Cofre", (id, inv, pl) -> ChestMenu.threeRows(id, inv, cosas(27)));
            abrir(mc, e, "3_horno", "Horno", (id, inv, pl) -> new FurnaceMenu(id, inv, cosas(3), datos()));
            abrir(mc, e, "4_mesa", "Fabricación", (id, inv, pl) -> new CraftingMenu(id, inv, ContainerLevelAccess.NULL));
            abrir(mc, e, "5_dispensador", "Dispensador", (id, inv, pl) -> new DispenserMenu(id, inv, cosas(9)));
            abrir(mc, e, "6_yunque", "Yunque", (id, inv, pl) -> new AnvilMenu(id, inv));
            abrir(mc, e, "7_pociones", "Pociones", (id, inv, pl) -> new BrewingStandMenu(id, inv, cosas(5), new SimpleContainerData(2)));
        }
        String k = "pokemon";
        abrir(mc, k, "s_shulker", "Caja de shulker", (id, inv, pl) -> new net.minecraft.world.inventory.ShulkerBoxMenu(id, inv, cosas(27)));
        paso("est_pokemon_s_shulker2", () -> {
        });
        paso("est_pokemon_s_shulker3", () -> {
        });
        abrir(mc, k, "a_encantar", "Encantar", (id, inv, pl) -> new net.minecraft.world.inventory.EnchantmentMenu(id, inv));
        abrir(mc, k, "b_afilar", "Afiladora", (id, inv, pl) -> new net.minecraft.world.inventory.GrindstoneMenu(id, inv));
        abrir(mc, k, "c_herreria", "Herrería", (id, inv, pl) -> new net.minecraft.world.inventory.SmithingMenu(id, inv));
        abrir(mc, k, "d_piedra", "Cortapiedras", (id, inv, pl) -> new net.minecraft.world.inventory.StonecutterMenu(id, inv));
        abrir(mc, k, "e_mapas", "Mapas", (id, inv, pl) -> new net.minecraft.world.inventory.CartographyTableMenu(id, inv));
        abrir(mc, k, "f_telar", "Telar", (id, inv, pl) -> new net.minecraft.world.inventory.LoomMenu(id, inv));
        abrir(mc, k, "g_faro", "Faro", (id, inv, pl) -> new net.minecraft.world.inventory.BeaconMenu(id, inv));
        abrir(mc, k, "h_aldeano", "Aldeano", (id, inv, pl) -> new net.minecraft.world.inventory.MerchantMenu(id, inv));
        abrir(mc, k, "i_fabricador", "Fabricador", (id, inv, pl) -> new net.minecraft.world.inventory.CrafterMenu(id, inv));
        paso("est_pagina", () -> {
            mc.setScreen(new InventoryScreen(mc.player));
            mc.screen.render(new net.minecraft.client.gui.GuiGraphics(mc, mc.renderBuffers().bufferSource()), 0, 0, 0);
            boolean si = mc.screen.mouseClicked(mc.screen.width / 2.0, (mc.screen.height + 166) / 2.0 + 6, 0);
            System.out.println("[PRUEBA] clic en Axelis Studio: " + si + " -> " + mc.screen.getClass().getSimpleName());
        });
        paso("est_cofre_grande", () -> servidor(mc, new SimpleMenuProvider((id, inv, pl) -> ChestMenu.sixRows(id, inv, cosas(54)), Component.literal("Cofre grande"))));
        mc.getSingleplayerServer().execute(() -> {
            ServerPlayer sp = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
            sp.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD));
            sp.getInventory().setItem(1, new ItemStack(Items.BREAD, 32));
            sp.getInventory().setItem(12, new ItemStack(Items.EMERALD, 9));
        });
    }

    private static SimpleContainerData datos() {
        SimpleContainerData d = new SimpleContainerData(4);
        d.set(0, 120);
        d.set(1, 200);
        d.set(2, 110);
        d.set(3, 200);
        return d;
    }

    private static SimpleContainer cosas(int n) {
        SimpleContainer c = new SimpleContainer(n);
        c.setItem(0, new ItemStack(Items.RAW_IRON, 12));
        c.setItem(n - 1, new ItemStack(Items.GOLDEN_APPLE, 3));
        return c;
    }

    private static void abrir(Minecraft mc, String estilo, String foto, String titulo, net.minecraft.world.inventory.MenuConstructor m) {
        paso("est_" + estilo + "_" + foto, () -> {
            estilo(estilo);
            servidor(mc, new SimpleMenuProvider(m, Component.literal(titulo)));
        });
    }

    private static void servidor(Minecraft mc, MenuProvider m) {
        mc.getSingleplayerServer().execute(() -> mc.getSingleplayerServer().getPlayerList().getPlayers().get(0).openMenu(m));
    }

    private static void estilo(String e) {
        try {
            Class.forName("com.axelismon.client.Temas").getMethod("poner", String.class).invoke(null, e);
        } catch (Exception x) {
            System.out.println("[PRUEBA] FALLA estilo: " + x);
        }
    }

    private static void foto(Minecraft mc, String nombre) {
        Screenshot.grab(mc.gameDirectory, nombre + ".png", mc.getMainRenderTarget(), c -> System.out.println("[PRUEBA] foto " + nombre));
    }
}
