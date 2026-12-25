package com.endupdate.dragon;

import com.endupdate.Ver;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.ArrayDeque;

/**
 * Las torres del End con otro aspecto: en vez de un tubo de obsidiana con un cristal encima, son agujas de una catedral en ruinas. Una
 * base de piedra labrada y rota, cuatro costillas que suben por los lados y se cierran arriba como garras, anillos de obsidiana que llora
 * y una lámpara entre las garras. El tubo de Minecraft queda adentro (la pelea lo usa), y los cristales se quitan. Se arma por partes, unas
 * capas por tick, para que no se trabe.
 */
public final class Torres {
    private record Trabajo(Ver.Torre t, int piso, int[] y) {
    }

    private static final ArrayDeque<Trabajo> PENDIENTES = new ArrayDeque<>();
    private static ServerLevel de;

    private Torres() {
    }

    /** Las deja todas enteras y con su aspecto. */
    public static void vestir(ServerLevel l) {
        PENDIENTES.clear();
        de = l;
        for (Ver.Torre t : Ver.torres(l)) {
            int piso = piso(l, t);
            PENDIENTES.add(new Trabajo(t, piso, new int[] {piso - 3}));
        }
    }

    public static boolean listas() {
        return PENDIENTES.isEmpty();
    }

    /** La altura de la isla junto a la torre. */
    private static int piso(ServerLevel l, Ver.Torre t) {
        int suma = 0, n = 0, r = t.radio() + 6;
        for (int i = 0; i < 8; i++) {
            int x = t.x() + (int) Math.round(Math.cos(i * Math.PI / 4) * r), z = t.z() + (int) Math.round(Math.sin(i * Math.PI / 4) * r);
            BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(x, 80, z);
            while (m.getY() > 40 && !l.getBlockState(m).is(Blocks.END_STONE)) {
                m.move(Direction.DOWN);
            }
            if (m.getY() > 40) {
                suma += m.getY() + 1;
                n++;
            }
        }
        return n == 0 ? 62 : Math.round(suma / (float) n);
    }

    static void avanzar(ServerLevel l) {
        Trabajo w = PENDIENTES.peek();
        if (w == null || de != l) {
            return;
        }
        Ver.Torre t = w.t;
        if (w.y[0] == w.piso - 3) {
            for (var c : l.getEntitiesOfClass(net.minecraft.world.entity.boss.enderdragon.EndCrystal.class, t.arriba())) {
                c.discard();
            }
        }
        for (int i = 0; i < 5; i++) {
            if (w.y[0] > t.alto() + 9) {
                PENDIENTES.poll();
                return;
            }
            capa(l, t, w.piso, w.y[0]++);
        }
    }

    private static int azar(int x, int y, int z) {
        int n = x * 73856093 ^ y * 19349663 ^ z * 83492791;
        n = (n ^ n >>> 13) * 1274126177;
        return (n ^ n >>> 16) & 0xFF;
    }

    private static void capa(ServerLevel l, Ver.Torre t, int piso, int y) {
        int r = t.radio(), R = r + 4, sube = y - piso, falta = t.alto() - y;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -R; dx <= R; dx++) {
            for (int dz = -R; dz <= R; dz++) {
                m.set(t.x() + dx, y, t.z() + dz);
                BlockState b = bloque(t, dx, dz, y, r, sube, falta), hay = l.getBlockState(m);
                if (b == null) {
                    // lo que dejó otra versión de la torre (la jaula, el cristal, su lecho de roca) se limpia; la isla no se toca
                    if (falta <= 0 && dx * dx + dz * dz <= (r + 4) * (r + 4) && !hay.isAir()) {
                        l.setBlock(m, Blocks.AIR.defaultBlockState(), 2 | 16);
                    }
                    continue;
                }
                if (hay != b) {
                    l.setBlock(m, b, 2 | 16);
                }
            }
        }
    }

    private static BlockState bloque(Ver.Torre t, int dx, int dz, int y, int r, int sube, int falta) {
        int d2 = dx * dx + dz * dz, ax = Math.abs(dx), az = Math.abs(dz), n = azar(t.x() + dx, y, t.z() + dz);
        boolean tubo = d2 <= r * r + 1;
        // el eje de las costillas: en cruz; "fuera" es cuánto se salen del tubo
        boolean eje = dx == 0 || dz == 0, junto = ax == 1 && az > 1 || az == 1 && ax > 1;
        int fuera = Math.max(ax, az) - r;
        if (falta >= 1) {
            if (tubo) {
                // anillos que lloran, más seguidos cerca de la punta
                int cada = falta < 22 ? 7 : 13;
                if (sube > 3 && Math.floorMod(falta, cada) == 0 && d2 > (r - 1) * (r - 1)) {
                    return Blocks.CRYING_OBSIDIAN.defaultBlockState();
                }
                return Blocks.OBSIDIAN.defaultBlockState();
            }
            // la base: dos escalones de piedra labrada, comidos por el tiempo
            if (sube >= -3 && sube <= 4 && d2 <= (r + 3) * (r + 3) + 1) {
                boolean grande = d2 > (r + 2) * (r + 2);
                int alto = grande ? 0 : sube <= 3 ? 3 : 0;
                if (sube <= (grande ? (n & 3) == 0 ? -1 : 0 : alto - ((n & 7) == 0 ? 2 : (n & 3) == 1 ? 1 : 0)) || eje && fuera <= 3 && sube <= 4 - fuera) {
                    return (n & 15) == 3 ? Blocks.PURPUR_BLOCK.defaultBlockState() : (n & 7) == 5 ? Blocks.END_STONE.defaultBlockState() : Blocks.END_STONE_BRICKS.defaultBlockState();
                }
            }
            if (sube > 0) {
                // las costillas: gruesas abajo, delgadas al subir
                int sale = sube < 7 ? 2 : 1;
                if (eje && fuera >= 1 && fuera <= sale) {
                    return Math.floorMod(falta, 13) == 0 ? Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState()
                            : (n & 7) == 2 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState() : Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
                }
                if (junto && fuera == 1 && (sube < 12 - (n & 3) || falta < 9)) {
                    return Blocks.BLACKSTONE.defaultBlockState();
                }
                // cornisas en cada anillo grande
                if (fuera == 1 && Math.floorMod(falta, 13) == 0 && d2 <= (r + 1) * (r + 1) + 1 && sube > 6 && (n & 7) != 0) {
                    return Blocks.POLISHED_BLACKSTONE.defaultBlockState();
                }
            }
            return null;
        }
        // la punta
        int h = -falta;
        if (h == 0 && tubo) {
            return d2 <= 1 ? Blocks.CRYING_OBSIDIAN.defaultBlockState() : Blocks.POLISHED_BLACKSTONE.defaultBlockState();
        }
        if (dx == 0 && dz == 0) {
            // la lámpara, donde estaba el cristal
            return h == 1 ? Blocks.AMETHYST_BLOCK.defaultBlockState() : h == 2 ? Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState()
                    : h == 3 ? Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP) : null;
        }
        if (eje) {
            // las garras: salen, suben y se cierran
            int k = Math.max(ax, az), quiere = h <= 2 ? r + 1 : h <= 4 ? r + 1 - (h == 4 ? 1 : 0) : r - (h - 4);
            if (h <= 7 && k == Math.max(1, quiere) || h <= 1 && k == r) {
                return h >= 7 ? Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState() : h == 1 ? Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState() : Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
            }
            if (h == 8 && k == Math.max(1, r - 3)) {
                return Blocks.END_ROD.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP);
            }
        }
        return null;
    }
}
