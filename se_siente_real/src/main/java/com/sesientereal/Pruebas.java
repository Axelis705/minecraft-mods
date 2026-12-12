package com.sesientereal;

import com.mojang.brigadier.CommandDispatcher;
import com.sesientereal.plat.Plat;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;


/**
 * /se_siente_real prueba (operadores): prueba lo que decide el clima (frío, nieve, techo) en el servidor; escribe "PRUEBA_REAL ..." en
 * el registro para el CI. Lo que se ve (vértigo, nieve encima, aliento) se prueba en el cliente con fotos.
 */
public final class Pruebas {
    private Pruebas() {
    }

    static void registrar(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal(SeSienteReal.MODID).requires(Plat::isOp)
                .then(Commands.literal("prueba").executes(c -> {
                    correr(c.getSource().getLevel(), BlockPos.containing(c.getSource().getPosition()));
                    return 1;
                })));
    }

    private static void si(boolean b, String que, Object detalle) {
        if (b) {
            SeSienteReal.LOGGER.info("PRUEBA_REAL {} ok", que);
        } else {
            SeSienteReal.LOGGER.info("PRUEBA_REAL_FALLO {} {}", que, detalle);
        }
    }

    private static void cmd(ServerLevel level, String c) {
        MinecraftServer s = level.getServer();
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withLevel(level).withSuppressedOutput(), c);
    }

    static void correr(ServerLevel level, BlockPos sp) {
        cmd(level, String.format(java.util.Locale.ROOT, "forceload add %d %d %d %d", sp.getX() - 32, sp.getZ() - 32, sp.getX() + 48, sp.getZ() + 48));
        Tareas.en(20, () -> correrYa(level, sp));
    }

    static void correrYa(ServerLevel level, BlockPos sp) {
        int x0 = sp.getX() + 6, z0 = sp.getZ() + 6;
        BlockPos b = new BlockPos(x0, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0, z0), z0);
        SeSienteReal.LOGGER.info("PRUEBA_REAL inicio en {}", b);
        // un pedacito de llanura nevada (el mundo de prueba es llanura normal) y que llueva (ahí: que nieve)
        cmd(level, String.format(java.util.Locale.ROOT, "fillbiome %d %d %d %d %d %d minecraft:snowy_plains",
                b.getX(), b.getY() - 4, b.getZ(), b.getX() + 15, b.getY() + 15, b.getZ() + 15));
        cmd(level, "weather rain");
        // una casita con techo de piedra, un "árbol" (solo hojas encima) y un lugar al aire libre
        BlockPos casa = b.offset(4, 0, 4), arbol = b.offset(11, 0, 11), afuera = b.offset(8, 0, 2), lejos = b.offset(-24, 0, -24);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                level.setBlock(casa.offset(dx, 3, dz), Blocks.STONE.defaultBlockState(), 3);
                level.setBlock(arbol.offset(dx, 3, dz), Blocks.OAK_LEAVES.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true), 3);
            }
        }
        // (la lluvia tarda en llegar: el juego la sube poco a poco)
        Tareas.en(80, () -> {
            si(Clima.frio(level, afuera.above()), "frio_en_la_nieve", level.getBiome(afuera.above()));
            si(!Clima.frio(level, lejos.above()), "sin_frio_en_la_llanura", level.getBiome(lejos.above()));
            si(Clima.bajoTecho(level, casa.above()), "techo_en_la_casa", casa);
            si(!Clima.bajoTecho(level, afuera.above()), "sin_techo_afuera", afuera);
            si(!Clima.bajoTecho(level, arbol.above()), "las_hojas_no_son_techo", arbol);
            si(Clima.nieva(level, afuera.above()), "nieva_afuera", level.isRaining());
            si(!Clima.nieva(level, casa.above()), "no_nieva_en_la_casa", casa);
            cmd(level, "weather clear");
            SeSienteReal.LOGGER.info("PRUEBA_REAL fin");
        });
    }
}
