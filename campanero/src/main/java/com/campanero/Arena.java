package com.campanero;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;

/** La arena: la carátula de un reloj de torre, redonda, con doce pilares rotos (uno por hora) y campanas viejas colgando. */
public final class Arena {
    public static final int R = 26;
    private static int puestos;

    private Arena() {
    }

    /** @param c el bloque del centro del piso */
    public static int construir(ServerLevel l, BlockPos c) {
        puestos = 0;
        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                double r = Math.sqrt(x * x + z * z);
                if (r > R + 0.3) {
                    continue;
                }
                for (int y = 1; y <= 16; y++) {
                    poner(l, c.offset(x, y, z), Blocks.AIR.defaultBlockState());
                }
                poner(l, c.offset(x, 0, z), piso(x, z, r));
                // por debajo se va haciendo picuda: se ve bien si flota
                int hondo = (int) ((1 - r / R) * 9 + 2 + azar(x, z, 3) * 3);
                for (int y = 1; y <= hondo; y++) {
                    poner(l, c.offset(x, -y, z), (azar(x, z, y) < 0.25 ? Blocks.COBBLED_DEEPSLATE : Blocks.DEEPSLATE).defaultBlockState());
                }
            }
        }
        // brasas entre las losas: una por hora en el aro de afuera y seis en el de adentro
        for (int k = 0; k < 18; k++) {
            double a = Math.toRadians(k < 6 ? 60 * k : 30 * k), r = k < 6 ? 13 : 21.5;
            poner(l, c.offset((int) Math.round(Math.sin(a) * r), 0, (int) Math.round(Math.cos(a) * r)), Blocks.OCHRE_FROGLIGHT.defaultBlockState());
        }
        // luz que no se ve, para que de noche se distingan los jugadores y no solo él (de 9: desde 10, el Core le dibuja un resplandor)
        for (int k = 0; k < 18; k++) {
            double a = Math.toRadians(k < 6 ? 60 * k + 30 : 30 * k), r = k < 6 ? 7 : 16;
            poner(l, c.offset((int) Math.round(Math.sin(a) * r), 3, (int) Math.round(Math.cos(a) * r)), Blocks.LIGHT.defaultBlockState().setValue(net.minecraft.world.level.block.LightBlock.LEVEL, 9));
        }
        for (int h = 1; h <= 12; h++) {
            double a = Math.toRadians(30 * h);
            pilar(l, c.offset((int) Math.round(Math.sin(a) * 24), 0, (int) Math.round(-Math.cos(a) * 24)), h);
        }
        return puestos;
    }

    private static BlockState piso(int x, int z, double r) {
        double a = Math.toDegrees(Math.atan2(x, -z)), q = Mth.positiveModulo(a + 15, 30) - 15;
        if (r > R - 0.9) {
            return Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        }
        if (Math.abs(r - 21.5) < 0.55 || Math.abs(r - 13) < 0.5) {
            return Blocks.WAXED_CUT_COPPER.defaultBlockState();
        }
        if (r > 13.5 && r < 21 && Math.abs(Math.toRadians(q) * r) < 0.6) {
            return Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        }
        if (r < 2.4) {
            return Blocks.POLISHED_BLACKSTONE.defaultBlockState();
        }
        double s = azar(x, z, 1);
        return (s < 0.1 ? Blocks.CRACKED_DEEPSLATE_TILES : s < 0.16 ? Blocks.DEEPSLATE_BRICKS : Blocks.DEEPSLATE_TILES).defaultBlockState();
    }

    private static void pilar(ServerLevel l, BlockPos p, int h) {
        int alto = h % 3 == 0 ? 13 : 5 + (int) (azar(h, 7, 2) * 6);
        for (int y = 1; y <= alto; y++) {
            boolean junta = y == 1 || y == alto && h % 3 == 0 || y == 7;
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    if (!junta && Math.abs(x) + Math.abs(z) == 2 || y > alto - 2 && h % 3 != 0 && azar(x + h, z, y) < 0.45) {
                        continue;
                    }
                    poner(l, p.offset(x, y, z), (junta ? Blocks.POLISHED_BLACKSTONE_BRICKS : azar(x, y, z + h) < 0.18 ? Blocks.CRACKED_DEEPSLATE_BRICKS
                            : Blocks.DEEPSLATE_BRICKS).defaultBlockState());
                }
            }
        }
        if (h % 3 == 0) {
            poner(l, p.offset(0, alto + 1, 0), Blocks.WAXED_COPPER_BLOCK.defaultBlockState());
            poner(l, p.offset(0, alto + 2, 0), Blocks.LIGHTNING_ROD.defaultBlockState());
        }
        // un brazo hacia el centro con una cadena y un farol
        Direction d = Direction.getNearest(-Math.sin(Math.toRadians(30 * h)), 0, Math.cos(Math.toRadians(30 * h)));
        int y = Math.min(alto, 9);
        for (int k = 2; k <= 3; k++) {
            poner(l, p.relative(d, k).above(y), Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
        }
        poner(l, p.relative(d, 3).above(y - 1), Blocks.CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, Direction.Axis.Y));
        poner(l, p.relative(d, 3).above(y - 2), (h % 2 == 0 ? Blocks.LANTERN : Blocks.SOUL_LANTERN).defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    private static void poner(ServerLevel l, BlockPos p, BlockState s) {
        if (!l.getBlockState(p).equals(s)) {
            l.setBlock(p, s, Block.UPDATE_CLIENTS);
            puestos++;
        }
    }

    private static double azar(int x, int y, int s) {
        int n = x * 374761393 + y * 668265263 + s * 1274126177;
        n = (n ^ n >>> 13) * 1274126177;
        return ((n ^ n >>> 16) & 0xFFFF) / 65535.0;
    }
}
