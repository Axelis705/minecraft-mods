package com.olvidado.client;

import com.olvidado.Registro;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import static com.olvidado.client.Fotos.check;
import static com.olvidado.client.Fotos.cmd;
import static com.olvidado.client.Fotos.foto;
import static com.olvidado.client.Fotos.fotoSinHud;
import static com.olvidado.client.Fotos.paso;
import static com.olvidado.client.Fotos.srv;

/** Los pasos de la prueba con fotos (mundo plano: el piso está en y = -61). */
final class AutoTest {
    private AutoTest() {
    }

    private static final int Y = -60;

    private static void clic(BlockPos pos, Direction cara) {
        Minecraft mc = Minecraft.getInstance();
        Vec3 v = Vec3.atCenterOf(pos).add(cara.getStepX() * 0.5, cara.getStepY() * 0.5, cara.getStepZ() * 0.5);
        mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(v, cara, pos, false));
    }

    static void pasos() {
        Minecraft mc = Minecraft.getInstance();
        paso("preparar", 2000, () -> {
            Fotos.reglas();
            cmd("gamerule doDaylightCycle false");
            cmd("gamerule doMobSpawning false");
            cmd("gamerule doWeatherCycle false");
            cmd("time set 6000");
            cmd("weather clear");
            cmd("gamemode creative @p");
            cmd("clear @p");
            cmd("kill @e[type=!player]");
        });
        // 1. puertas dobles
        fotoSinHud("01_puertas_cerradas", 2000, () -> {
            cmd("fill -3 " + Y + " -6 4 " + (Y + 3) + " -6 stone_bricks");
            cmd("setblock 0 " + Y + " -6 oak_door[facing=north,hinge=left,half=lower]");
            cmd("setblock 0 " + (Y + 1) + " -6 oak_door[facing=north,hinge=left,half=upper]");
            cmd("setblock 1 " + Y + " -6 oak_door[facing=north,hinge=right,half=lower]");
            cmd("setblock 1 " + (Y + 1) + " -6 oak_door[facing=north,hinge=right,half=upper]");
            cmd("tp @p 1.0 " + Y + " -1.5 180 8");
        });
        paso("abrir", 1200, () -> clic(new BlockPos(0, Y, -6), Direction.SOUTH));
        fotoSinHud("02_puertas_abiertas", 300, () -> {
        });
        paso("revisar puertas", 200, () -> srv((l, p) -> check(l.getBlockState(new BlockPos(1, Y, -6)).getValue(DoorBlock.OPEN),
                "la puerta de al lado se abrió sola")));

        // 2. cosecha con clic
        fotoSinHud("03_trigo_maduro", 1800, () -> {
            cmd("fill -1 " + (Y - 1) + " -12 3 " + (Y - 1) + " -12 farmland");
            cmd("fill -1 " + Y + " -12 3 " + Y + " -12 wheat[age=7]");
            cmd("tp @p 1.5 " + Y + " -9.0 180 35");
        });
        paso("cosechar", 1000, () -> clic(new BlockPos(1, Y, -12), Direction.UP));
        fotoSinHud("04_trigo_cosechado", 300, () -> {
        });
        paso("revisar cosecha", 200, () -> srv((l, p) -> {
            BlockState st = l.getBlockState(new BlockPos(1, Y, -12));
            check(st.getBlock() instanceof CropBlock c && c.getAge(st) == 0, "el trigo se cosechó y se volvió a plantar");
        }));

        // 3. media losa
        fotoSinHud("05_losas_dobles", 1800, () -> {
            cmd("fill -1 " + Y + " -17 3 " + Y + " -17 smooth_stone_slab[type=double]");
            cmd("tp @p 1.5 " + Y + " -14.5 180 25");
        });
        paso("romper la mitad de arriba", 1000, () -> mc.gameMode.startDestroyBlock(new BlockPos(1, Y, -17), Direction.SOUTH));
        fotoSinHud("06_media_losa", 400, () -> {
        });
        paso("revisar losa", 200, () -> srv((l, p) -> {
            BlockState st = l.getBlockState(new BlockPos(1, Y, -17));
            check(st.getBlock() instanceof SlabBlock && st.getValue(SlabBlock.TYPE) == SlabType.BOTTOM, "quedó la mitad de abajo");
        }));

        // 4. hojas que caen rápido
        fotoSinHud("07_arbol", 2500, () -> {
            cmd("place feature minecraft:oak 9 " + Y + " -9");
            cmd("tp @p 6.5 " + Y + " -5.5 225 -15");
        });
        paso("talar", 500, () -> {
            for (int dy = 0; dy < 8; dy++) {
                BlockPos q = new BlockPos(9, Y + dy, -9);
                if (mc.level.getBlockState(q).is(net.minecraft.tags.BlockTags.LOGS)) {
                    mc.gameMode.startDestroyBlock(q, Direction.SOUTH);
                }
            }
        });
        // a media caída (en un par de segundos ya no queda ninguna)
        fotoSinHud("08_hojas_cayendo", 300, () -> {
        });
        // y lo que tiraron, en el suelo
        fotoSinHud("09_hojas_caidas", 6000, () -> mc.player.setXRot(24F));
        paso("revisar hojas", 200, () -> srv((l, p) -> {
            int n = 0;
            for (BlockPos q : BlockPos.betweenClosed(new BlockPos(5, Y, -13), new BlockPos(13, Y + 9, -5))) {
                if (l.getBlockState(q).getBlock() instanceof LeavesBlock) {
                    n++;
                }
            }
            check(n == 0, "no quedaron hojas (" + n + ")");
        }));

        // 5. soportes con brazos y poses
        paso("soportes", 1500, () -> {
            cmd("clear @p");
            cmd("give @p armor_stand 4");
            cmd("tp @p -4.5 " + Y + " -2.0 180 35");
        });
        paso("poner soportes", 1500, () -> {
            //#if MC >= 1.21.5
            //$$ mc.player.getInventory().setSelectedSlot(0);
            //#else
            mc.player.getInventory().selected = 0;
            //#endif
            for (int i = 0; i < 4; i++) {
                clic(new BlockPos(-6 + i, Y - 1, -5), Direction.UP);
            }
        });
        // agacharse de verdad (la tecla): el jugador del cliente lee "agachado" de las teclas, no de setShiftKeyDown
        paso("agacharse", 400, () -> {
            cmd("clear @p");
            mc.options.keyShift.setDown(true);
        });
        paso("posar", 1500, () -> {
            var st = mc.level.getEntitiesOfClass(ArmorStand.class, new AABB(-8, Y - 1, -8, -1, Y + 3, -3));
            st.sort((a, b) -> Double.compare(a.getX(), b.getX()));
            int[] veces = {2, 5, 8, 12};
            for (int i = 0; i < st.size() && i < 4; i++) {
                ArmorStand s = st.get(i);
                for (int k = 0; k < veces[i]; k++) {
                    //#if MC >= 26.1
                    //$$ mc.gameMode.interact(mc.player, s, new EntityHitResult(s, s.position().add(0, 1, 0)), InteractionHand.MAIN_HAND);
                    //#else
                    mc.gameMode.interactAt(mc.player, s, new EntityHitResult(s, s.position().add(0, 1, 0)), InteractionHand.MAIN_HAND);
                    //#endif
                }
            }
        });
        fotoSinHud("10_soportes_poses", 1500, () -> {
            mc.options.keyShift.setDown(false);
            cmd("tp @p -4.0 " + Y + " -1.0 180 5");
        });
        paso("revisar soportes", 200, () -> srv((l, p) -> {
            var st = l.getEntitiesOfClass(ArmorStand.class, new AABB(-8, Y - 1, -8, -1, Y + 3, -3));
            check(st.size() == 4 && st.stream().allMatch(com.olvidado.Soportes::brazos), "los soportes se pusieron con brazos (" + st.size() + ")");
            check(st.stream().map(ArmorStand::getRightArmPose).distinct().count() >= 3, "los soportes tienen poses distintas");
        }));

        // 6. zoom
        fotoSinHud("11_sin_zoom", 1500, () -> cmd("tp @p 0.5 " + Y + " 14.5 180 0"));
        fotoSinHud("12_con_zoom", 1500, () -> Zoom.forzado = true);
        paso("quitar zoom", 800, () -> Zoom.forzado = false);

        // 7. libro con explicaciones y caja de shulker por dentro
        //#if MC >= 26.1
        //$$ // (en 26.x los objetos se arman con comandos: los encantamientos ya son datos del mundo)
        //$$ paso("cosas para ver", 1000, () -> {
        //$$     cmd("clear @p");
        //$$     cmd("item replace entity @p hotbar.0 with enchanted_book[stored_enchantments={\"minecraft:mending\":1,\"minecraft:sharpness\":5,\"minecraft:sweeping_edge\":3}]");
        //$$     cmd("item replace entity @p hotbar.1 with diamond_sword[enchantments={\"minecraft:fire_aspect\":2,\"minecraft:unbreaking\":3}]");
        //$$     mc.player.getInventory().setSelectedSlot(8); // mano vacía detrás de la ventanita
        //$$     cmd("item replace entity @p hotbar.2 with light_blue_shulker_box[container=[{slot:0,item:{id:\"minecraft:diamond\",count:12}},"
        //$$             + "{slot:3,item:{id:\"minecraft:golden_apple\",count:3}},{slot:6,item:{id:\"minecraft:torch\",count:64}},"
        //$$             + "{slot:9,item:{id:\"minecraft:ender_pearl\",count:16}},{slot:12,item:{id:\"minecraft:oak_log\",count:48}},"
        //$$             + "{slot:15,item:{id:\"minecraft:iron_pickaxe\",count:1}},{slot:18,item:{id:\"minecraft:bread\",count:20}},"
        //$$             + "{slot:21,item:{id:\"minecraft:redstone\",count:37}},{slot:24,item:{id:\"minecraft:emerald\",count:9}}]]");
        //$$ });
        //$$ foto("13_libro_explicado", 1500, () -> mc.gui.setScreen(new PruebaTooltip(mc.player.getInventory().getItem(0).copy())));
        //$$ foto("14_espada_shift", 1200, () -> mc.gui.setScreen(new PruebaTooltip(mc.player.getInventory().getItem(1).copy())));
        //$$ foto("15_caja_shulker", 1200, () -> mc.gui.setScreen(new PruebaTooltip(mc.player.getInventory().getItem(2).copy())));
        //$$ paso("cerrar", 500, () -> {
        //$$     mc.gui.setScreen(null);
        //$$     check(VistaShulker.cosas(mc.player.getInventory().getItem(2)) != null, "la caja de shulker trae sus cosas (para verlas en la cuadrícula)");
        //$$ });
        //#else
        foto("13_libro_explicado", 1500, () -> mc.setScreen(new PruebaTooltip(PruebaTooltip.libro())));
        foto("14_espada_shift", 1200, () -> mc.setScreen(new PruebaTooltip(PruebaTooltip.espada())));
        foto("15_caja_shulker", 1200, () -> mc.setScreen(new PruebaTooltip(PruebaTooltip.shulker())));
        paso("cerrar", 500, () -> mc.setScreen(null));
        //#endif

        // 8. tumba
        paso("cosas para morir", 1200, () -> {
            cmd("gamemode survival @p");
            cmd("clear @p");
            cmd("give @p diamond_sword");
            cmd("give @p golden_apple 3");
            cmd("item replace entity @p armor.head with iron_helmet");
            cmd("tp @p 4.5 " + Y + " 4.5 0 20");
        });
        paso("morir", 3000, () -> cmd("kill @p"));
        paso("revivir", 3000, () -> mc.player.respawn());
        foto("16_tumba", 2500, () -> {
            cmd("gamemode creative @p");
            cmd("tp @p 4.5 " + Y + " 1.8 0 30");
        });
        paso("revisar tumba", 300, () -> srv((l, p) -> check(l.getBlockState(new BlockPos(4, Y, 4)).is(Registro.TUMBA.get()),
                "apareció la tumba donde murió")));
        paso("abrir tumba", 1500, () -> clic(new BlockPos(4, Y, 4), Direction.NORTH));
        foto("17_tumba_abierta", 300, () -> {
        });
        paso("revisar inventario", 300, () -> srv((l, p) -> {
            check(p != null && p.getInventory().countItem(Items.DIAMOND_SWORD) == 1, "volvió la espada");
            check(p != null && p.getInventory().getItem(39).is(Items.IRON_HELMET), "el casco volvió a la cabeza");
            check(!l.getBlockState(new BlockPos(4, Y, 4)).is(Registro.TUMBA.get()), "la tumba desapareció al abrirla");
        }));
        Fotos.fin();
    }
}
