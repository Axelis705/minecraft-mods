package com.sesientereal;

import com.mojang.brigadier.CommandDispatcher;
import com.sesientereal.plat.JugadorPrueba;
import com.sesientereal.plat.Plat;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.List;

/** /se_siente_real prueba (operadores): prueba el eco de las cuevas; escribe "PRUEBA_REAL ..." en el registro para el CI. */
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

    static void correr(ServerLevel level, BlockPos sp) {
        MinecraftServer s = level.getServer();
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withLevel(level).withSuppressedOutput(),
                String.format(java.util.Locale.ROOT, "forceload add %d %d %d %d", sp.getX() - 16, sp.getZ() - 16, sp.getX() + 48, sp.getZ() + 48));
        Tareas.en(20, () -> correrYa(level, sp));
    }

    private static void caja(ServerLevel l, BlockPos a, int w, int h, int d) {
        for (int x = 0; x < w; x++) {
            for (int y = 0; y < h; y++) {
                for (int z = 0; z < d; z++) {
                    boolean borde = x == 0 || y == 0 || z == 0 || x == w - 1 || y == h - 1 || z == d - 1;
                    l.setBlock(a.offset(x, y, z), borde ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
    }

    static void correrYa(ServerLevel level, BlockPos sp) {
        int x0 = sp.getX() + 6, z0 = sp.getZ() + 6;
        BlockPos b = new BlockPos(x0, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0, z0), z0);
        SeSienteReal.LOGGER.info("PRUEBA_REAL inicio en {}", b);
        // el texto del eco
        List<String> e = Eco.ecos("¡hola amigos!", 3);
        si(e.size() == 3 && e.get(0).trim().equals("...amigos...") && e.get(1).trim().equals("...migos...") && e.get(2).trim().equals("...igos..."),
                "texto_eco", e);
        // una cueva grande (caja de piedra cerrada) y un túnel chiquito
        caja(level, b.offset(0, 0, 0), 21, 11, 21);
        caja(level, b.offset(26, 0, 0), 3, 4, 9);
        BlockPos grande = b.offset(10, 2, 10), tunel = b.offset(27, 1, 4), afuera = b.offset(-6, 1, -6);
        Tareas.en(40, () -> {
            double ag = Eco.amplitud(level, grande), at = Eco.amplitud(level, tunel), af = Eco.amplitud(level, afuera);
            si(ag >= 8, "cueva_grande", String.format("%.1f", ag));
            si(at >= 0 && at < 4.5, "tunel_sin_eco", String.format("%.1f", at));
            si(af < 0, "afuera_sin_eco", String.format("%.1f", af));
            // hablar dentro de la cueva: suenan los ecos
            ServerPlayer f = JugadorPrueba.de(level);
            f.moveTo(grande.getX() + 0.5, grande.getY() - 1, grande.getZ() + 0.5, 0, 0);
            int antes = Eco.ecos;
            Eco.hablo(f, "hola cueva");
            Tareas.en(120, () -> {
                si(Eco.ecos - antes >= 2, "eco_suena", "ecos=" + (Eco.ecos - antes));
                // afuera no
                f.moveTo(afuera.getX() + 0.5, afuera.getY(), afuera.getZ() + 0.5, 0, 0);
                int antes2 = Eco.ecos;
                Eco.hablo(f, "hola afuera");
                Tareas.en(100, () -> {
                    si(Eco.ecos == antes2, "afuera_no_suena", "ecos=" + (Eco.ecos - antes2));
                    SeSienteReal.LOGGER.info("PRUEBA_REAL fin");
                });
            });
        });
    }
}
