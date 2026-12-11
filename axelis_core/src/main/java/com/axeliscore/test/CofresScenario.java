package com.axeliscore.test;

import com.axeliscore.cofre.client.CofresCliente;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Prueba con cliente de las mejoras de cofres: un cofre revuelto que se ordena, guardar lo que el cofre ya tiene (con un espacio
 * bloqueado que no se va), el buscador, guardar en los cofres cercanos desde el inventario y sacar todo.
 */
final class CofresScenario {
    private static final int Y = -60, Z = 38;

    private CofresScenario() {
    }

    private static Minecraft mc() {
        return Minecraft.getInstance();
    }

    /** El servidor le abre al jugador el contenedor de ese bloque (como si le hubiera hecho clic). */
    private static void abrir(int x) {
        IntegratedServer s = mc().getSingleplayerServer();
        s.execute(() -> {
            ServerPlayer sp = s.getPlayerList().getPlayers().get(0);
            BlockPos pos = new BlockPos(x, Y, Z);
            ServerLevel l = (ServerLevel) sp.level();
            if (l.getBlockState(pos).getBlock() instanceof com.axeliscore.cofre.CofreReforzadoBlock) {
                com.axeliscore.cofre.CofreReforzadoBlock.abrir(sp, l, pos);
                return;
            }
            var prov = l.getBlockState(pos).getMenuProvider(l, pos);
            if (prov != null) {
                sp.openMenu(prov);
            }
        });
    }

    /** Una casilla del contenedor abierto (las primeras son las del cofre). */
    private static ItemStack casilla(int i) {
        return mc().player.containerMenu.slots.get(i).getItem();
    }

    private static ItemStack mio(int i) {
        return mc().player.getInventory().getItem(i);
    }

    private static int total(int desde, int hasta) {
        int n = 0;
        for (int i = desde; i < hasta; i++) {
            n += casilla(i).getCount();
        }
        return n;
    }

    private static int ocupadas(int desde, int hasta) {
        int n = 0;
        for (int i = desde; i < hasta; i++) {
            n += casilla(i).isEmpty() ? 0 : 1;
        }
        return n;
    }

    /** Quita los avisos de logros y recetas de la esquina (tapan los botones en las fotos). */
    private static void sinAvisos() {
        //#if MC >= 1.21.2
        //$$ // en las versiones nuevas el encargado de los avisos cambió de lugar y de nombre: se busca (es solo para las fotos)
        //$$ try {
        //$$     for (Object dueno : new Object[] {mc(), mc().gui}) {
        //$$         for (Class<?> c = dueno == null ? null : dueno.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
        //$$             for (java.lang.reflect.Field f : c.getDeclaredFields()) {
        //$$                 if (f.getType().getSimpleName().contains("Toast")) {
        //$$                     f.setAccessible(true);
        //$$                     Object avisos = f.get(dueno);
        //$$                     avisos.getClass().getMethod("clear").invoke(avisos);
        //$$                     return;
        //$$                 }
        //$$             }
        //$$         }
        //$$     }
        //$$ } catch (ReflectiveOperationException | RuntimeException e) {
        //$$     // sin limpiar: las fotos salen con los avisos
        //$$ }
        //#else
        mc().getToasts().clear();
        //#endif
    }

    /** Pone el mouse de mentira encima de un botón (o lo quita con null). */
    private static void sobre(String que) {
        sinAvisos();
        CofresCliente.raton = null;
        Screen s = com.axeliscore.plat.client.Screens.current();
        if (que == null || !(s instanceof AbstractContainerScreen<?> acs)) {
            return;
        }
        for (CofresCliente.Boton b : CofresCliente.botones()) {
            if (b.que().equals(que)) {
                CofresCliente.raton = new int[] {acs.getGuiLeft() + CofresCliente.equis(b, acs) + b.w() / 2, acs.getGuiTop() + b.y() + b.h() / 2};
            }
        }
    }

    static void cofres(ClientTest.Script t) {
        t.add("cofres: preparar", 2500, () -> {
            t.hud(true);
            t.cmd("gamemode survival @a");
            t.cmd("difficulty peaceful");
            t.cmd("time set noon");
            t.cmd("kill @e[type=!player]");
            t.cmd("clear @a");
            t.cmd("tp @a 0.5 -60 41.5 180 25");
            t.cmd("fill -3 -60 37 3 -58 39 air");
            t.cmd("setblock 0 -60 38 chest[facing=south]");
            t.cmd("setblock 2 -60 38 barrel[facing=up]");
            t.cmd("setblock -2 -60 38 chest[facing=south]");
        });
        t.add("cofres: llenar", 1500, () -> {
            String a = "item replace block 0 -60 38 container.";
            t.cmd(a + "0 with cobblestone 20");
            t.cmd(a + "2 with torch 7");
            t.cmd(a + "5 with cobblestone 30");
            t.cmd(a + "9 with oak_planks 10");
            t.cmd(a + "13 with iron_ingot 5");
            t.cmd(a + "20 with cobblestone 40");
            t.cmd(a + "22 with diamond 3");
            t.cmd(a + "26 with iron_ingot 12");
            t.cmd("item replace block 2 -60 38 container.0 with wheat 3");
            t.cmd("item replace block -2 -60 38 container.0 with redstone 1");
            t.cmd("item replace block -2 -60 38 container.1 with bread 2");
            String m = "item replace entity @a ";
            t.cmd(m + "container.9 with cobblestone 64");
            t.cmd(m + "container.10 with iron_ingot 9");
            t.cmd(m + "container.11 with wheat 20");
            t.cmd(m + "container.12 with diamond_pickaxe 1");
            // el espacio 13 se queda vacío: ahí cae el mouse de verdad en las pruebas y su ayuda taparía las fotos
            t.cmd(m + "container.16 with redstone 15");
            t.cmd(m + "container.14 with dirt 11");
            t.cmd(m + "container.15 with bread 4");
            t.cmd(m + "hotbar.0 with cobblestone 5");
        });
        t.add("cofres: abrir", 0, () -> abrir(0));
        t.waitFor("se abre el cofre", 8000, () -> com.axeliscore.plat.client.Screens.current() instanceof AbstractContainerScreen<?>
                && !(com.axeliscore.plat.client.Screens.current() instanceof InventoryScreen));
        t.photo("40_cofre_revuelto", 700, () -> {
            sinAvisos();
            t.check(CofresCliente.botones().size() == 5, "el cofre lleva sus 5 botones (" + CofresCliente.botones().size() + ")");
        });
        t.photo("41_ayuda_ordenar", 500, () -> sobre("ordenar"));
        t.add("cofres: ordenar", 0, () -> {
            sobre(null);
            t.check(total(0, 27) == 127, "el cofre empieza con 127 objetos (" + total(0, 27) + ")");
            CofresCliente.pulsar("ordenar", false);
        });
        t.waitFor("el cofre queda ordenado", 6000, () -> casilla(0).is(Items.COBBLESTONE) && casilla(0).getCount() == 64
                && casilla(1).is(Items.COBBLESTONE) && casilla(1).getCount() == 26 && ocupadas(0, 27) == 6 && ocupadas(0, 6) == 6);
        t.photo("42_cofre_ordenado", 500, () -> {
            sinAvisos();
            t.check(total(0, 27) == 127, "ordenar no crea ni pierde nada (" + total(0, 27) + ")");
        });
        // guardar lo que el cofre ya tiene: el hierro está en un espacio bloqueado y se queda
        t.add("cofres: candado y guardar", 0, () -> {
            CofresCliente.candado(10);
            CofresCliente.pulsar("guardar", false);
        });
        t.waitFor("la piedra se guarda", 6000, () -> mio(9).isEmpty() && total(0, 27) == 127 + 64);
        t.photo("43_guardado_con_candado", 600, () -> {
            sinAvisos();
            t.check(CofresCliente.bloqueado(10), "el espacio 10 quedó bloqueado");
            t.check(mio(10).is(Items.IRON_INGOT) && mio(10).getCount() == 9, "el hierro del espacio bloqueado no se fue");
            t.check(mio(0).is(Items.COBBLESTONE) && mio(0).getCount() == 5, "la barra de abajo no se toca");
            t.check(mio(12).is(Items.DIAMOND_PICKAXE), "el pico se queda (las herramientas no se guardan solas)");
        });
        t.photo("44_buscar", 600, () -> {
            sinAvisos();
            CofresCliente.buscar("iron");
            t.check(CofresCliente.coincide(new ItemStack(Items.IRON_INGOT), CofresCliente.limpio("IRON")), "buscar encuentra el hierro");
            t.check(!CofresCliente.coincide(new ItemStack(Items.COBBLESTONE), CofresCliente.limpio("iron")), "buscar no confunde la piedra");
            t.check(CofresCliente.coincide(new ItemStack(Items.IRON_INGOT), "@minecraft ingot"), "buscar por mod con @");
        });
        // desde el inventario: cada cosa a su cofre cercano
        t.add("cofres: cerrar", 800, () -> {
            CofresCliente.buscar("");
            CofresCliente.candado(10);
            mc().player.closeContainer();
        });
        t.add("cofres: inventario", 800, () -> com.axeliscore.plat.client.Screens.open(new InventoryScreen(mc().player)));
        t.photo("45_inventario", 500, () -> {
            sinAvisos();
            t.check(CofresCliente.botones().size() == 2, "el inventario lleva sus 2 botones (" + CofresCliente.botones().size() + ")");
        });
        t.photo("46_ayuda_cercanos", 500, () -> sobre("cercanos"));
        t.add("cofres: cercanos", 0, () -> {
            sobre(null);
            CofresCliente.pulsar("cercanos", false);
        });
        t.waitFor("lo que llevo se reparte en los cofres cercanos", 6000, () -> mio(10).isEmpty() && mio(11).isEmpty() && mio(16).isEmpty() && mio(15).isEmpty());
        t.add("cofres: lo que se queda", 0, () -> {
            t.check(mio(12).is(Items.DIAMOND_PICKAXE), "el pico sigue conmigo");
            t.check(mio(14).is(Items.DIRT) && mio(14).getCount() == 11, "la tierra se queda: ningún cofre cercano tiene");
            t.check(mio(0).getCount() == 5, "la barra de abajo sigue igual");
            mc().player.closeContainer();
        });
        t.add("cofres: los cofres se abren un momento (foto)", 600, () -> t.shot("47_cofres_cercanos"));
        // sacar todo del primer cofre y ordenar el inventario
        t.add("cofres: abrir otra vez", 0, () -> abrir(0));
        t.waitFor("se abre el cofre otra vez", 8000, () -> com.axeliscore.plat.client.Screens.current() instanceof AbstractContainerScreen<?>
                && !(com.axeliscore.plat.client.Screens.current() instanceof InventoryScreen));
        t.add("cofres: esperar el contenido", 500, () -> {
        });
        t.add("cofres: sacar", 300, () -> {
            t.check(total(0, 27) == 127 + 64 + 9, "el hierro llegó a este cofre (" + total(0, 27) + ")");
            CofresCliente.pulsar("sacar", false);
        });
        t.waitFor("el cofre queda vacío", 6000, () -> total(0, 27) == 0);
        t.add("cofres: ordenar inventario", 0, () -> CofresCliente.pulsar("ordenar_inv", false));
        // en el orden del juego la tierra va antes que la piedra; al sacar, la piedra de la barra se completó (5 + 59)
        t.waitFor("el inventario queda ordenado", 6000, () -> mio(9).is(Items.DIRT) && mio(10).is(Items.COBBLESTONE) && mio(10).getCount() == 64);
        t.photo("48_sacado_y_ordenado", 500, () -> {
            sinAvisos();
            t.check(mio(0).is(Items.COBBLESTONE) && mio(0).getCount() == 64, "ordenar el inventario no mueve la barra");
        });
        t.add("cofres: limpiar", 800, () -> {
            mc().player.closeContainer();
            t.cmd("fill -3 -60 37 3 -58 39 air");
            t.cmd("kill @e[type=item]");
            t.cmd("clear @a");
            t.cmd("gamemode creative @a");
        });
    }

    // ------------------------------------------------------------------------------------------------ placas de refuerzo

    /** El jugador (en el servidor) usa lo que tiene en la mano sobre ese bloque, como con clic derecho. */
    private static void usarPlaca(int x, int nivel) {
        IntegratedServer s = mc().getSingleplayerServer();
        s.execute(() -> {
            ServerPlayer sp = s.getPlayerList().getPlayers().get(0);
            com.axeliscore.cofre.Refuerzo.usar(sp, sp.level(), new BlockPos(x, Y, Z), sp.getMainHandItem(), nivel);
        });
    }

    /** El nivel de la placa del cofre de ahí (0 = no es un cofre reforzado). */
    private static int nivel(int x) {
        var st = mc().level.getBlockState(new BlockPos(x, Y, Z));
        return st.getBlock() instanceof com.axeliscore.cofre.CofreReforzadoBlock ? st.getValue(com.axeliscore.cofre.CofreReforzadoBlock.NIVEL) : 0;
    }

    private static int enMano() {
        return mc().player.getMainHandItem().getCount();
    }

    /** Abre o cierra a mano la tapa de un cofre reforzado (para la foto). */
    private static void tapa(int x, int cuanto) {
        IntegratedServer s = mc().getSingleplayerServer();
        s.execute(() -> {
            ServerPlayer sp = s.getPlayerList().getPlayers().get(0);
            if (sp.level().getBlockEntity(new BlockPos(x, Y, Z)) instanceof com.axeliscore.cofre.CofreReforzadoBE be) {
                be.asomar(cuanto);
            }
        });
    }

    private static int tirados(net.minecraft.world.item.Item cual) {
        int n = 0;
        for (net.minecraft.world.entity.Entity e : mc().level.entitiesForRendering()) {
            if (e instanceof net.minecraft.world.entity.item.ItemEntity ie && ie.getItem().is(cual)) {
                n += ie.getItem().getCount();
            }
        }
        return n;
    }

    static void placas(ClientTest.Script t) {
        t.add("placas: preparar", 2500, () -> {
            t.hud(true);
            t.cmd("gamemode survival @a");
            t.cmd("difficulty peaceful");
            t.cmd("time set noon");
            t.cmd("kill @e[type=!player]");
            t.cmd("clear @a");
            t.cmd("tp @a 0.5 -60 41.5 180 25");
            t.cmd("fill -3 -60 37 3 -58 39 air");
            // un cofre sencillo y uno doble (mirando al sur, la mitad izquierda queda al este)
            t.cmd("setblock -1 -60 38 chest[facing=south]");
            t.cmd("setblock 2 -60 38 chest[facing=south,type=left]");
            t.cmd("setblock 1 -60 38 chest[facing=south,type=right]");
        });
        t.add("placas: llenar", 1500, () -> {
            t.cmd("item replace block -1 -60 38 container.0 with cobblestone 20");
            t.cmd("item replace block -1 -60 38 container.26 with iron_ingot 12");
            t.cmd("item replace block 1 -60 38 container.0 with oak_planks 7");
            t.cmd("item replace block 2 -60 38 container.26 with diamond 3");
            t.cmd("item replace entity @a weapon.mainhand with axelis_core:placa_hierro 3");
        });
        t.photo("50_cofres_normales", 600, CofresScenario::sinAvisos);
        // hierro al sencillo: gasta una
        t.add("placas: hierro al sencillo", 0, () -> usarPlaca(-1, 1));
        t.waitFor("el cofre sencillo queda de hierro", 6000, () -> nivel(-1) == 1 && enMano() == 2);
        // hierro al doble: gasta dos y cambian las dos mitades
        t.add("placas: hierro al doble", 0, () -> usarPlaca(1, 1));
        t.waitFor("el cofre doble queda de hierro y pide dos placas", 6000, () -> nivel(1) == 1 && nivel(2) == 1 && enMano() == 0);
        // con una sola placa de oro el doble no cambia
        t.add("placas: una de oro", 800, () -> t.cmd("item replace entity @a weapon.mainhand with axelis_core:placa_oro 1"));
        t.add("placas: oro al doble con una sola", 1200, () -> usarPlaca(2, 2));
        t.add("placas: el doble sigue igual", 0, () -> t.check(nivel(1) == 1 && nivel(2) == 1 && enMano() == 1, "una sola placa no alcanza para un cofre doble"));
        // netherita al sencillo: sube de placa y devuelve la de hierro
        t.add("placas: una de netherita", 800, () -> t.cmd("item replace entity @a weapon.mainhand with axelis_core:placa_netherita 1"));
        t.add("placas: netherita al sencillo", 0, () -> usarPlaca(-1, 4));
        t.waitFor("el sencillo queda de netherita y devuelve la placa de hierro", 6000, () -> nivel(-1) == 4
                && mc().player.getInventory().countItem(com.axeliscore.registry.CoreItems.placa(4)) == 0
                && mc().player.getInventory().countItem(com.axeliscore.registry.CoreItems.placa(1)) == 1);
        t.add("placas: etiquetas", 0, () -> {
            var be = mc().level.getBlockEntity(new BlockPos(-1, Y, Z));
            t.check(be instanceof com.axeliscore.cofre.CofreReforzadoBE c && c.etiqueta.is(Items.COBBLESTONE),
                    "el cofre lleva en el frente lo que más guarda (piedra)");
        });
        t.photo("51_cofres_reforzados", 800, () -> {
            // la mano vacía: una placa en la mano tapa media foto
            t.cmd("clear @a");
            sinAvisos();
        });
        t.photo("52_tapas_abiertas", 900, () -> {
            tapa(-1, 1);
            tapa(2, 1);
        });
        t.add("placas: cerrar tapas", 600, () -> {
            tapa(-1, -1);
            tapa(2, -1);
        });
        // el de netherita tiene 8 filas: se ven 6 y se recorre; lo que guardaba sigue ahí
        t.add("placas: abrir el de netherita", 0, () -> abrir(-1));
        t.waitFor("se abre el cofre de netherita", 8000, () -> com.axeliscore.plat.client.Screens.current() instanceof AbstractContainerScreen<?>
                && CofresCliente.vistaAbierta() != null);
        t.photo("53_netherita_abierto", 700, () -> {
            sinAvisos();
            int[] v = CofresCliente.vistaAbierta();
            t.check(v[0] == 8 && v[1] == 6 && v[2] == 0, "el cofre de netherita tiene 8 filas y se ven 6 (" + v[0] + ", " + v[1] + ", " + v[2] + ")");
            t.check(casilla(0).is(Items.COBBLESTONE) && casilla(0).getCount() == 20 && casilla(26).is(Items.IRON_INGOT), "conserva lo que guardaba");
        });
        t.add("placas: recorrer", 0, () -> CofresCliente.irAFila(2));
        t.waitFor("la vista baja dos filas", 6000, () -> CofresCliente.vistaAbierta() != null && CofresCliente.vistaAbierta()[2] == 2
                && casilla(8).is(Items.IRON_INGOT) && casilla(8).getCount() == 12 && casilla(0).isEmpty());
        t.photo("54_netherita_recorrido", 600, CofresScenario::sinAvisos);
        // ordenar cuenta el cofre completo, no solo lo que se ve
        t.add("placas: ordenar", 0, () -> CofresCliente.pulsar("ordenar", false));
        t.add("placas: volver arriba", 600, () -> CofresCliente.irAFila(0));
        t.waitFor("ordenar junta todo al principio del cofre", 6000, () -> CofresCliente.vistaAbierta() != null && CofresCliente.vistaAbierta()[2] == 0
                && casilla(0).is(Items.COBBLESTONE) && casilla(1).is(Items.IRON_INGOT) && casilla(2).isEmpty());
        // el doble de hierro: 8 filas entre las dos mitades, con lo de las dos
        t.add("placas: cerrar", 800, () -> mc().player.closeContainer());
        t.add("placas: abrir el doble", 0, () -> abrir(2));
        t.waitFor("se abre el cofre doble de hierro", 8000, () -> com.axeliscore.plat.client.Screens.current() instanceof AbstractContainerScreen<?>
                && CofresCliente.vistaAbierta() != null);
        t.photo("55_doble_abierto", 700, () -> {
            sinAvisos();
            int[] v = CofresCliente.vistaAbierta();
            t.check(v[0] == 8 && v[1] == 6, "el doble de hierro tiene 8 filas (" + v[0] + ")");
            t.check(casilla(0).is(Items.OAK_PLANKS) && casilla(0).getCount() == 7, "la primera mitad conserva lo suyo");
        });
        // romper el de netherita: suelta lo que guarda, el cofre y la placa
        t.add("placas: romper", 1500, () -> {
            mc().player.closeContainer();
            t.cmd("setblock -1 -60 38 air destroy");
        });
        t.add("placas: lo que suelta", 0, () -> {
            t.check(tirados(Items.COBBLESTONE) + mc().player.getInventory().countItem(Items.COBBLESTONE) == 20, "suelta la piedra que guardaba");
            t.check(tirados(Items.CHEST) + mc().player.getInventory().countItem(Items.CHEST) == 1, "suelta el cofre");
            t.check(tirados(com.axeliscore.registry.CoreItems.placa(4)) + mc().player.getInventory().countItem(com.axeliscore.registry.CoreItems.placa(4)) == 1,
                    "suelta la placa de netherita");
        });
        t.add("placas: limpiar", 800, () -> {
            t.cmd("fill -3 -60 37 3 -58 39 air");
            t.cmd("kill @e[type=item]");
            t.cmd("clear @a");
            t.cmd("gamemode creative @a");
        });
    }
}
