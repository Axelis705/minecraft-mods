package com.axeliscore.test;

import com.axeliscore.vida.Vida;
import com.axeliscore.vida.client.VidaCliente;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.function.Consumer;

/**
 * Prueba con cliente de la calidad de vida: la mano se rellena al gastar lo último (un bloque y una herramienta que se rompe), el
 * aviso de herramienta, el mensaje de dónde moriste, el acercamiento con tecla y la ventana de ajustes.
 */
final class VidaScenario {
    private VidaScenario() {
    }

    private static Minecraft mc() {
        return Minecraft.getInstance();
    }

    /** Hace algo con el jugador en el servidor. */
    private static void servidor(Consumer<ServerPlayer> que) {
        IntegratedServer s = mc().getSingleplayerServer();
        s.execute(() -> que.accept(s.getPlayerList().getPlayers().get(0)));
    }

    private static ItemStack mano() {
        return mc().player.getMainHandItem();
    }

    /** Cuántas hojas quedan en el árbol de la prueba. */
    private static int hojasDelArbol() {
        int n = 0;
        for (net.minecraft.core.BlockPos q : net.minecraft.core.BlockPos.betweenClosed(2, -58, 33, 8, -55, 39)) {
            if (mc().level.getBlockState(q).getBlock() instanceof net.minecraft.world.level.block.LeavesBlock) {
                n++;
            }
        }
        return n;
    }

    static void vida(ClientTest.Script t) {
        int[] antes = new int[14];
        t.add("vida: preparar", 2500, () -> {
            t.hud(true);
            t.cmd("gamemode survival @a");
            t.cmd("difficulty peaceful");
            t.cmd("time set noon");
            t.cmd("kill @e[type=!player]");
            t.cmd("clear @a");
            t.cmd("gamerule keepInventory true");
            t.cmd("tp @a 0.5 -60 41.5 180 10");
            t.cmd("item replace entity @a weapon.mainhand with cobblestone 1");
            t.cmd("item replace entity @a container.9 with cobblestone 32");
            t.cmd("item replace entity @a container.10 with iron_pickaxe 1");
            antes[0] = Vida.rellenos;
            antes[1] = Vida.avisos;
            antes[2] = Vida.muertes;
            antes[3] = Vida.llenos;
            antes[4] = Vida.brujulas;
            antes[5] = Vida.puertas;
            antes[6] = Vida.hojas;
            antes[7] = Vida.sentadas;
            antes[8] = Vida.cosechas;
            antes[9] = Vida.protegidas;
            antes[10] = Vida.guardadas;
            antes[11] = Vida.losas;
            antes[12] = Vida.poses;
            antes[13] = Vida.pisadas;
            // dos puertas juntas (mirando al sur: la de bisagra derecha al oeste, la de bisagra izquierda al este)
            t.cmd("fill -3 -60 37 3 -58 39 air");
            t.cmd("setblock 0 -60 38 oak_door[half=lower,facing=south,hinge=right]");
            t.cmd("setblock 0 -59 38 oak_door[half=upper,facing=south,hinge=right]");
            t.cmd("setblock 1 -60 38 oak_door[half=lower,facing=south,hinge=left]");
            t.cmd("setblock 1 -59 38 oak_door[half=upper,facing=south,hinge=left]");
        });
        // se gasta el último bloque de la mano: llega la pila del inventario
        t.add("vida: gastar el bloque", 0, () -> servidor(p -> p.getMainHandItem().shrink(1)));
        t.waitFor("la mano se rellena con la piedra del inventario", 6000, () -> mano().is(Items.COBBLESTONE) && mano().getCount() == 32
                && mc().player.getInventory().getItem(9).isEmpty() && Vida.rellenos == antes[0] + 1);
        // una pila completa que se va de la mano (guardarla, tirarla) no jala nada
        t.add("vida: quitar la pila completa", 1200, () -> t.cmd("item replace entity @a weapon.mainhand with air"));
        t.add("vida: la mano se queda vacía", 0, () -> t.check(mano().isEmpty() && Vida.rellenos == antes[0] + 1, "quitar una pila completa no rellena la mano"));
        // herramienta: aviso cuando le queda poco, y al romperse llega la otra
        t.add("vida: un pico", 1200, () -> t.cmd("item replace entity @a weapon.mainhand with iron_pickaxe 1"));
        t.add("vida: gastar el pico", 0, () -> servidor(p -> p.getMainHandItem().setDamageValue(p.getMainHandItem().getMaxDamage() - 10)));
        t.waitFor("avisa que el pico está por romperse", 6000, () -> Vida.avisos == antes[1] + 1);
        t.photo("60_aviso_herramienta", 300, () -> {
        });
        t.add("vida: casi roto", 800, () -> servidor(p -> p.getMainHandItem().setDamageValue(p.getMainHandItem().getMaxDamage() - 1)));
        t.add("vida: romper el pico", 0, () -> servidor(p -> p.getMainHandItem().shrink(1)));
        t.waitFor("al romperse el pico llega el otro del inventario", 6000, () -> mano().is(Items.IRON_PICKAXE) && mano().getDamageValue() == 0
                && mc().player.getInventory().getItem(10).isEmpty() && Vida.rellenos == antes[0] + 2);
        // mover a mano lo último de la mano a otro espacio no es gastarlo: no se rellena
        t.add("vida: uno en la mano y más guardado", 1200, () -> {
            t.cmd("item replace entity @a weapon.mainhand with torch 1");
            t.cmd("item replace entity @a container.12 with torch 16");
        });
        t.add("vida: moverlo a otro espacio", 1200, () -> servidor(p -> {
            ItemStack st = p.getMainHandItem().copy();
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            p.getInventory().setItem(20, st);
        }));
        t.add("vida: la mano sigue vacía", 0, () -> t.check(mano().isEmpty() && Vida.rellenos == antes[0] + 2, "moverlo a otro espacio no rellena la mano"));
        // puertas dobles: se abre una y la otra la sigue
        t.add("vida: abrir una puerta", 0, () -> {
            t.cmd("item replace entity @a weapon.mainhand with air");
            servidor(p -> p.gameMode.useItemOn(p, p.level(), ItemStack.EMPTY, net.minecraft.world.InteractionHand.MAIN_HAND,
                    new net.minecraft.world.phys.BlockHitResult(new net.minecraft.world.phys.Vec3(0.5, -59.5, 38.9), net.minecraft.core.Direction.SOUTH,
                            new net.minecraft.core.BlockPos(0, -60, 38), false)));
        });
        t.waitFor("la puerta de al lado se abre también", 6000, () -> Vida.puertas == antes[5] + 1
                && mc().level.getBlockState(new net.minecraft.core.BlockPos(0, -60, 38)).getValue(net.minecraft.world.level.block.DoorBlock.OPEN)
                && mc().level.getBlockState(new net.minecraft.core.BlockPos(1, -60, 38)).getValue(net.minecraft.world.level.block.DoorBlock.OPEN)
                && mc().level.getBlockState(new net.minecraft.core.BlockPos(1, -59, 38)).getValue(net.minecraft.world.level.block.DoorBlock.OPEN));
        t.photo("65_puertas_dobles", 600, () -> t.cmd("tp @a 0.5 -60 42.5 180 5"));
        // sentarse en una escalera con las manos vacías
        t.add("vida: una escalera", 1200, () -> {
            t.cmd("setblock 0 -60 40 oak_stairs[facing=north,half=bottom]");
            t.cmd("tp @a 0.5 -60 41.5 180 30");
        });
        t.add("vida: sentarse", 0, () -> servidor(p -> p.gameMode.useItemOn(p, p.level(), ItemStack.EMPTY, net.minecraft.world.InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(new net.minecraft.world.phys.Vec3(0.5, -59.5, 40.5), net.minecraft.core.Direction.UP,
                        new net.minecraft.core.BlockPos(0, -60, 40), false))));
        t.waitFor("se sienta en la escalera", 6000, () -> mc().player.isPassenger() && Vida.sentadas == antes[7] + 1);
        t.photo("68_sentado", 900, () -> mc().options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
        t.add("vida: levantarse", 900, () -> {
            mc().options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            servidor(ServerPlayer::stopRiding);
            t.cmd("setblock 0 -60 40 air");
        });
        // talar un árbol: las hojas se deshacen pronto
        t.add("vida: un árbol", 3000, () -> {
            t.cmd("fill 3 -57 34 7 -56 38 oak_leaves");
            t.cmd("fill 5 -60 36 5 -57 36 oak_log");
            t.cmd("tp @a 5.5 -60 42.5 180 -15");
        });
        t.add("vida: el árbol aguanta", 0, () -> t.check(hojasDelArbol() >= 40, "con el tronco puesto las hojas se quedan (" + hojasDelArbol() + ")"));
        t.add("vida: talar", 1600, () -> servidor(p -> {
            for (int y = -60; y <= -57; y++) {
                p.gameMode.destroyBlock(new net.minecraft.core.BlockPos(5, y, 36));
            }
        }));
        t.add("vida: hojas cayendo (foto)", 300, () -> t.shot("69_hojas_cayendo"));
        t.waitFor("las hojas se deshacen en segundos", 14000, () -> hojasDelArbol() == 0 && Vida.hojas > antes[6]);
        t.add("vida: recoger", 600, () -> {
            t.cmd("kill @e[type=item]");
            t.cmd("clear @a");
            t.cmd("tp @a 0.5 -60 42.5 180 5");
        });
        // cosechar con clic derecho: el trigo maduro suelta su cosecha y queda resembrado
        t.add("vida: un cultivo", 1200, () -> {
            t.cmd("setblock 3 -61 40 farmland[moisture=7]");
            t.cmd("setblock 3 -60 40 wheat[age=7]");
            t.cmd("tp @a 3.5 -60 42.5 180 40");
        });
        t.add("vida: cosechar", 0, () -> servidor(p -> p.gameMode.useItemOn(p, p.level(), ItemStack.EMPTY, net.minecraft.world.InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(new net.minecraft.world.phys.Vec3(3.5, -59.8, 40.5), net.minecraft.core.Direction.UP,
                        new net.minecraft.core.BlockPos(3, -60, 40), false))));
        t.waitFor("el trigo se cosecha y queda resembrado", 6000, () -> {
            var st = mc().level.getBlockState(new net.minecraft.core.BlockPos(3, -60, 40));
            return Vida.cosechas == antes[8] + 1 && st.getBlock() instanceof net.minecraft.world.level.block.CropBlock c && c.getAge(st) == 0;
        });
        t.photo("70_cosechado", 500, () -> {
        });
        t.add("vida: quitar el cultivo", 600, () -> {
            t.cmd("setblock 3 -60 40 air");
            t.cmd("setblock 3 -61 40 grass_block");
            t.cmd("kill @e[type=item]");
            t.cmd("clear @a");
        });
        // media losa: de una losa doble solo se rompe una mitad
        t.add("vida: una losa doble", 1000, () -> {
            t.cmd("setblock 3 -60 40 oak_slab[type=double]");
            t.cmd("tp @a 3.5 -60 42.5 180 30");
        });
        t.add("vida: romper la losa", 0, () -> servidor(p -> p.gameMode.destroyBlock(new net.minecraft.core.BlockPos(3, -60, 40))));
        t.waitFor("de la losa doble queda media", 5000, () -> {
            var st = mc().level.getBlockState(new net.minecraft.core.BlockPos(3, -60, 40));
            return Vida.losas == antes[11] + 1 && st.getBlock() instanceof net.minecraft.world.level.block.SlabBlock
                    && st.getValue(net.minecraft.world.level.block.SlabBlock.TYPE) == net.minecraft.world.level.block.state.properties.SlabType.BOTTOM;
        });
        t.photo("73_media_losa", 500, () -> {
        });
        // y elige bien la mitad: mirando la de abajo, la que queda es la de arriba
        t.add("vida: otra losa doble", 1000, () -> {
            t.cmd("setblock 3 -60 40 oak_slab[type=double]");
            t.cmd("kill @e[type=item]");
            t.cmd("tp @a 3.5 -60 42.5 180 45");
        });
        t.add("vida: romper la mitad de abajo", 0, () -> servidor(p -> p.gameMode.destroyBlock(new net.minecraft.core.BlockPos(3, -60, 40))));
        t.waitFor("mirando la mitad de abajo de la losa doble, queda la de arriba", 5000, () -> {
            var st = mc().level.getBlockState(new net.minecraft.core.BlockPos(3, -60, 40));
            return Vida.losas == antes[11] + 2 && st.getBlock() instanceof net.minecraft.world.level.block.SlabBlock
                    && st.getValue(net.minecraft.world.level.block.SlabBlock.TYPE) == net.minecraft.world.level.block.state.properties.SlabType.TOP;
        });
        // soportes con poses: agachado y con la mano vacía, cada clic cambia la pose
        t.add("vida: un soporte", 1200, () -> {
            t.cmd("setblock 3 -60 40 air");
            t.cmd("kill @e[type=item]");
            // (la mano vacía: pudo recoger la losa que soltó la prueba de antes)
            t.cmd("clear @a");
            t.cmd("summon minecraft:armor_stand 3.5 -60 40.5 {Rotation:[0f,0f]}");
            t.cmd("tp @a 3.5 -60 43.5 180 5");
        });
        for (int k = 1; k <= 3; k++) {
            int pose = k;
            t.add("vida: posar " + k, 500, () -> servidor(p -> {
                p.setShiftKeyDown(true);
                for (var a : p.level().getEntitiesOfClass(net.minecraft.world.entity.decoration.ArmorStand.class, p.getBoundingBox().inflate(6))) {
                    Vida.posar(p, a, net.minecraft.world.InteractionHand.MAIN_HAND);
                }
                p.setShiftKeyDown(false);
            }));
            if (pose == 2) {
                t.photo("74_soporte_saludando", 400, () -> {
                });
            }
        }
        t.photo("75_soporte_brazos_arriba", 400, () -> t.check(Vida.poses == antes[12] + 3, "el soporte cambia de pose con cada clic (" + (Vida.poses - antes[12]) + ")"));
        // lo mismo con el clic de verdad (agachado con la tecla y clic derecho al soporte): se anota, no cuenta como fallo,
        // porque mantener la tecla desde una prueba no siempre se puede
        int[] posesAntes = {0};
        t.add("vida: agacharse de verdad", 600, () -> {
            servidor(p -> p.setShiftKeyDown(false));
            t.cmd("clear @a");
            mc().options.keyShift.setDown(true);
        });
        t.add("vida: clic de verdad al soporte", 700, () -> {
            posesAntes[0] = Vida.poses;
            net.minecraft.world.entity.Entity cual = null;
            for (net.minecraft.world.entity.Entity e : mc().level.entitiesForRendering()) {
                if (e instanceof net.minecraft.world.entity.decoration.ArmorStand && (cual == null || e.distanceToSqr(mc().player) < cual.distanceToSqr(mc().player))) {
                    cual = e;
                }
            }
            if (cual != null) {
                //#if MC >= 26.1
                //$$ mc().gameMode.interact(mc().player, cual, new net.minecraft.world.phys.EntityHitResult(cual), net.minecraft.world.InteractionHand.MAIN_HAND);
                //#else
                mc().gameMode.interactAt(mc().player, cual, new net.minecraft.world.phys.EntityHitResult(cual), net.minecraft.world.InteractionHand.MAIN_HAND);
                //#endif
            }
        });
        t.add("vida: levantarse", 300, () -> {
            mc().options.keyShift.setDown(false);
            com.axeliscore.AxelisCore.LOGGER.info("AXCORE_AUTOTEST nota: pose con clic de verdad = {}", Vida.poses > posesAntes[0] ? "SI" : "NO");
        });
        t.add("vida: quitar el soporte", 400, () -> t.cmd("kill @e[type=minecraft:armor_stand]"));
        // a través de letreros y marcos: el clic de verdad en el letrero (o el marco) de un cofre abre el cofre
        int[] atr = {0, 0};
        t.add("vida: cofre con letrero y cofre con marco", 1200, () -> {
            t.cmd("setblock 3 -60 40 minecraft:chest[facing=south]");
            t.cmd("setblock 3 -60 41 minecraft:oak_wall_sign[facing=south]");
            t.cmd("setblock 6 -60 40 minecraft:barrel");
            t.cmd("summon minecraft:item_frame 6.5 -59.5 41.03 {Facing:3b}");
            t.cmd("clear @a");
            t.cmd("tp @a 4.5 -60 43.5 180 10");
            atr[0] = Vida.atravesados;
        });
        t.add("vida: clic de verdad al letrero", 0, () -> mc().gameMode.useItemOn(mc().player, net.minecraft.world.InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(new net.minecraft.world.phys.Vec3(3.5, -59.5, 41.1), net.minecraft.core.Direction.SOUTH,
                        new net.minecraft.core.BlockPos(3, -60, 41), false)));
        t.waitFor("el clic en el letrero de un cofre abre el cofre", 5000, () -> Vida.atravesados == atr[0] + 1
                && com.axeliscore.plat.client.Screens.current() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>);
        t.add("vida: cerrar el cofre", 700, () -> {
            mc().player.closeContainer();
            t.cmd("item replace entity @a weapon.mainhand with minecraft:diamond");
        });
        // el marco vacío recibe su objeto como siempre; ya con objeto, el clic abre el barril y el objeto no se gira
        for (int k = 0; k < 2; k++) {
            int vez = k;
            t.add("vida: clic de verdad al marco " + k, 900, () -> {
                net.minecraft.world.entity.Entity cual = null;
                for (net.minecraft.world.entity.Entity e : mc().level.entitiesForRendering()) {
                    if (e instanceof net.minecraft.world.entity.decoration.ItemFrame) {
                        cual = e;
                    }
                }
                if (cual != null) {
                    if (vez == 1) {
                        atr[1] = ((net.minecraft.world.entity.decoration.ItemFrame) cual).getItem().isEmpty() ? 0 : 1;
                    }
                    //#if MC >= 26.1
                    //$$ mc().gameMode.interact(mc().player, cual, new net.minecraft.world.phys.EntityHitResult(cual), net.minecraft.world.InteractionHand.MAIN_HAND);
                    //#else
                    mc().gameMode.interact(mc().player, cual, net.minecraft.world.InteractionHand.MAIN_HAND);
                    //#endif
                }
            });
        }
        t.add("vida: a través del marco", 500, () -> {
            boolean abierto = com.axeliscore.plat.client.Screens.current() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>;
            int giro = 0;
            for (net.minecraft.world.entity.Entity e : mc().level.entitiesForRendering()) {
                if (e instanceof net.minecraft.world.entity.decoration.ItemFrame f) {
                    giro = f.getRotation();
                }
            }
            mc().player.closeContainer();
            t.cmd("kill @e[type=minecraft:item_frame]");
            t.cmd("kill @e[type=item]");
            t.cmd("setblock 3 -60 41 air");
            t.cmd("setblock 3 -60 40 air");
            t.cmd("setblock 6 -60 40 air");
            t.cmd("clear @a");
            t.check(atr[1] == 1, "el marco vacío recibe su objeto como siempre");
            t.check(Vida.atravesados == atr[0] + 2 && abierto, "el clic en el marco de un barril abre el barril (" + (Vida.atravesados - atr[0]) + ")");
            t.check(giro == 0, "y el objeto del marco no se gira (" + giro + ")");
        });
        // no pisotear: caer sobre tierra de cultivo no la estropea
        t.add("vida: tierra de cultivo", 800, () -> {
            t.cmd("setblock 3 -61 40 farmland[moisture=7]");
            t.cmd("setblock 3 -60 40 wheat[age=3]");
        });
        t.add("vida: caerle encima", 600, () -> servidor(p -> {
            net.minecraft.core.BlockPos pos = new net.minecraft.core.BlockPos(3, -61, 40);
            net.minecraft.world.level.block.state.BlockState st = p.level().getBlockState(pos);
            st.getBlock().fallOn(p.level(), st, pos, p, 3F);
        }));
        t.add("vida: sigue sembrado", 300, () -> {
            var st = mc().level.getBlockState(new net.minecraft.core.BlockPos(3, -61, 40));
            t.check("farmland".equals(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath()) && Vida.pisadas > antes[13],
                    "caer sobre el cultivo no lo estropea");
            t.cmd("setblock 3 -60 40 air");
            t.cmd("setblock 3 -61 40 grass_block");
            t.cmd("kill @e[type=item]");
        });
        // ver la shulker: sus 27 espacios junto al cursor, sin ponerla
        int[] vistas = new int[1];
        t.add("vida: una shulker con cosas", 1500, () -> {
            t.cmd("setblock 3 -60 40 minecraft:purple_shulker_box");
            t.cmd("item replace block 3 -60 40 container.0 with minecraft:diamond 12");
            t.cmd("item replace block 3 -60 40 container.4 with minecraft:golden_apple 3");
            t.cmd("item replace block 3 -60 40 container.13 with minecraft:ender_pearl 16");
            t.cmd("item replace block 3 -60 40 container.26 with minecraft:netherite_ingot 2");
            t.cmd("clear @a");
            t.cmd("loot give @a mine 3 -60 40 minecraft:diamond_pickaxe");
        });
        t.add("vida: abrir el inventario", 1200, () -> {
            vistas[0] = com.axeliscore.vida.client.VistaShulker.vistas;
            com.axeliscore.vida.client.VistaShulker.forzada = mc().player.getInventory().getItem(0).copy();
            com.axeliscore.plat.client.Screens.open(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc().player));
        });
        t.photo("76_ver_la_shulker", 600, () -> {
            ItemStack caja = com.axeliscore.vida.client.VistaShulker.forzada;
            t.check(caja != null && com.axeliscore.vida.client.VistaShulker.contenido(caja) != null, "la caja de shulker trae lo que se le guardó");
            t.check(com.axeliscore.vida.client.VistaShulker.vistas > vistas[0], "se dibuja lo que guarda la shulker");
        });
        t.add("vida: cerrar el inventario", 500, () -> {
            com.axeliscore.vida.client.VistaShulker.forzada = null;
            com.axeliscore.plat.client.Screens.close();
            t.cmd("setblock 3 -60 40 air");
            t.cmd("clear @a");
        });
        // mascotas a salvo: el golpe del dueño no le hace nada a su lobo
        t.add("vida: un lobo mío", 1000, () -> servidor(p -> {
            var lobo = (net.minecraft.world.entity.TamableAnimal) com.axeliscore.plat.Plat.create(com.axeliscore.plat.Plat.tipo("minecraft:wolf"), p.level());
            lobo.setPos(p.getX() + 1.5, p.getY(), p.getZ() - 1.5);
            lobo.tame(p);
            p.level().addFreshEntity(lobo);
        }));
        t.add("vida: pegarle", 800, () -> servidor(p -> {
            for (var lobo : p.level().getEntitiesOfClass(net.minecraft.world.entity.TamableAnimal.class, p.getBoundingBox().inflate(6))) {
                p.attack(lobo);
            }
        }));
        t.add("vida: el lobo está bien", 300, () -> {
            t.check(Vida.protegidas == antes[9] + 1, "el golpe a mi mascota no pasa (" + (Vida.protegidas - antes[9]) + ")");
            t.cmd("kill @e[type=wolf]");
        });
        // encantamientos explicados
        t.add("vida: encantamientos", 0, () -> {
            java.util.List<net.minecraft.network.chat.Component> l = new java.util.ArrayList<>();
            l.add(net.minecraft.network.chat.Component.literal("Espada"));
            l.add(net.minecraft.network.chat.Component.translatable("enchantment.minecraft.sharpness"));
            l.add(net.minecraft.network.chat.Component.translatable("enchantment.minecraft.unbreaking"));
            t.check(VidaCliente.explicar(l) == 2 && l.size() == 5, "cada encantamiento lleva debajo qué hace (" + l.size() + ")");
        });
        // lo que dicen los objetos al pasarles el mouse
        t.add("vida: datos de los objetos", 0, () -> {
            t.check(VidaCliente.datos(new ItemStack(Items.IRON_PICKAXE), false).size() == 1, "una herramienta dice cuántos usos le quedan");
            t.check(VidaCliente.datos(new ItemStack(Items.IRON_PICKAXE), true).isEmpty(), "con la ayuda avanzada no se repite");
            t.check(VidaCliente.datos(new ItemStack(Items.BREAD), false).size() == 1, "la comida dice cuánto llena");
            t.check(VidaCliente.datos(new ItemStack(Items.COBBLESTONE), false).isEmpty(), "un bloque cualquiera no dice nada de más");
        });
        // brújula y reloj en las manos: coordenadas, día y hora arriba de la barra
        t.add("vida: brújula y reloj", 1500, () -> {
            t.cmd("item replace entity @a weapon.mainhand with compass 1");
            t.cmd("item replace entity @a weapon.offhand with clock 1");
        });
        t.photo("66_brujula_y_reloj", 300, () -> t.check(Vida.brujulas > antes[4], "con brújula y reloj se ven las coordenadas y la hora"));
        // inventario lleno
        t.add("vida: llenar el inventario", 1300, () -> {
            for (int i = 0; i < 9; i++) {
                t.cmd("item replace entity @a hotbar." + i + " with dirt 1");
            }
            for (int i = 9; i < 36; i++) {
                t.cmd("item replace entity @a container." + i + " with dirt 1");
            }
            t.cmd("item replace entity @a weapon.offhand with air");
        });
        t.photo("67_inventario_lleno", 200, () -> t.check(Vida.llenos == antes[3] + 1, "avisa cuando el inventario se llena (" + (Vida.llenos - antes[3]) + ")"));
        t.add("vida: vaciar", 800, () -> {
            t.cmd("clear @a");
            t.cmd("fill -3 -60 37 3 -58 39 air");
            t.cmd("item replace entity @a weapon.mainhand with iron_pickaxe 1");
        });
        // acercar la vista
        t.photo("61_vista_normal", 600, () -> t.cmd("tp @a 0.5 -60 41.5 180 0"));
        t.add("vida: acercar", 900, () -> VidaCliente.prueba = true);
        t.photo("62_vista_acercada", 300, () -> t.check(VidaCliente.nivel() > 0.95F, "la vista se acerca (" + VidaCliente.nivel() + ")"));
        t.add("vida: soltar", 900, () -> VidaCliente.prueba = false);
        t.add("vida: vista normal", 0, () -> t.check(VidaCliente.nivel() < 0.05F, "la vista vuelve a lo normal (" + VidaCliente.nivel() + ")"));
        // los ajustes
        t.photo("63_ajustes", 900, () -> {
            com.axeliscore.ui.AjustesScreen.pestana = 0;
            com.axeliscore.ui.ScreenRegistry.open(com.axeliscore.ui.AjustesScreen.ID);
        });
        t.photo("63_ajustes_comodidades", 900, () -> {
            com.axeliscore.ui.AjustesScreen.pestana = 1;
            com.axeliscore.ui.ScreenRegistry.open(com.axeliscore.ui.AjustesScreen.ID);
        });
        t.add("vida: cerrar ajustes", 500, () -> {
            com.axeliscore.ui.AjustesScreen.pestana = 0;
            com.axeliscore.plat.client.Screens.close();
        });
        // morir: el chat dice dónde
        t.add("vida: algo que soltar", 800, () -> {
            t.cmd("gamerule keepInventory false");
            t.cmd("item replace entity @a container.9 with diamond 3");
        });
        t.add("vida: morir", 1500, () -> t.cmd("kill @a"));
        t.add("vida: revivir", 1500, () -> mc().player.respawn());
        t.photo("64_donde_moriste", 800, () -> {
            com.axeliscore.plat.client.Screens.close();
            t.check(Vida.muertes == antes[2] + 1, "al morir avisa dónde fue (" + (Vida.muertes - antes[2]) + ")");
            t.check(Vida.guardadas > antes[10], "lo que solté al morir queda a salvo (" + (Vida.guardadas - antes[10]) + ")");
        });
        t.add("vida: limpiar", 800, () -> {
            t.cmd("clear @a");
            t.cmd("gamerule keepInventory false");
            t.cmd("gamemode creative @a");
        });
    }
}
