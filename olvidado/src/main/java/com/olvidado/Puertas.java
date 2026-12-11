package com.olvidado;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Puertas dobles: al abrir o cerrar una puerta, la de al lado (su pareja) hace lo mismo; igual con las rejas en fila y las trampillas
 * juntas. Agachado se mueve solo una, como siempre. Y con la mano vacía, el clic izquierdo en una puerta la toca (toc, toc).
 */
public final class Puertas {
    private Puertas() {
    }

    /** Clic derecho del jugador en un bloque (en el servidor, antes de que Minecraft lo use). */
    static void clic(Player p, Level level, BlockPos pos) {
        if (!Config.puertasDobles || !(level instanceof ServerLevel sl) || p.isShiftKeyDown() || p.isSpectator()) {
            return;
        }
        BlockState antes = level.getBlockState(pos);
        if (!seAbreConLaMano(antes)) {
            return;
        }
        BlockPos fijo = pos.immutable();
        // al final del tick: Minecraft ya la abrió (o no, si algo lo impidió); entonces se iguala la pareja
        Tareas.en(1, () -> igualar(sl, fijo, antes));
    }

    static boolean seAbreConLaMano(BlockState st) {
        if (st.getBlock() instanceof DoorBlock d) {
            return d.type().canOpenByHand();
        }
        if (st.getBlock() instanceof TrapDoorBlock) {
            return !st.is(Blocks.IRON_TRAPDOOR);
        }
        return st.getBlock() instanceof FenceGateBlock;
    }

    private static void igualar(ServerLevel level, BlockPos pos, BlockState antes) {
        BlockState ahora = level.getBlockState(pos);
        if (ahora.getBlock() != antes.getBlock()) {
            return;
        }
        if (ahora.getBlock() instanceof DoorBlock door) {
            boolean abierta = ahora.getValue(DoorBlock.OPEN);
            if (abierta == antes.getValue(DoorBlock.OPEN)) {
                return;
            }
            BlockPos otra = parejaPuerta(level, pos, ahora);
            if (otra != null) {
                BlockState os = level.getBlockState(otra);
                if (os.getBlock() instanceof DoorBlock od && od.type().canOpenByHand() && os.getValue(DoorBlock.OPEN) != abierta) {
                    od.setOpen(null, level, os, otra, abierta);
                }
            }
        } else if (ahora.getBlock() instanceof FenceGateBlock) {
            boolean abierta = ahora.getValue(FenceGateBlock.OPEN);
            if (abierta == antes.getValue(FenceGateBlock.OPEN)) {
                return;
            }
            Direction f = ahora.getValue(FenceGateBlock.FACING);
            for (Direction lado : new Direction[]{f.getClockWise(), f.getCounterClockWise()}) {
                BlockPos q = pos;
                for (int i = 0; i < 3; i++) { // rejas anchas: hasta 3 más de cada lado
                    q = q.relative(lado);
                    BlockState gs = level.getBlockState(q);
                    if (!(gs.getBlock() instanceof FenceGateBlock) || gs.getValue(FenceGateBlock.FACING).getAxis() != f.getAxis()) {
                        break;
                    }
                    if (gs.getValue(FenceGateBlock.OPEN) != abierta) {
                        level.setBlock(q, gs.setValue(FenceGateBlock.OPEN, abierta).setValue(FenceGateBlock.FACING, f), 10);
                    }
                }
            }
        } else if (ahora.getBlock() instanceof TrapDoorBlock) {
            boolean abierta = ahora.getValue(TrapDoorBlock.OPEN);
            if (abierta == antes.getValue(TrapDoorBlock.OPEN)) {
                return;
            }
            Direction f = ahora.getValue(TrapDoorBlock.FACING);
            // de lado (misma dirección) o de frente (dirección contraria, una junto a la otra)
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos q = pos.relative(d);
                BlockState ts = level.getBlockState(q);
                if (!(ts.getBlock() instanceof TrapDoorBlock) || ts.is(Blocks.IRON_TRAPDOOR)
                        || ts.getValue(TrapDoorBlock.HALF) != ahora.getValue(TrapDoorBlock.HALF) || ts.getValue(TrapDoorBlock.OPEN) == abierta) {
                    continue;
                }
                Direction tf = ts.getValue(TrapDoorBlock.FACING);
                boolean deLado = tf == f && d.getAxis() != f.getAxis();
                boolean deFrente = tf == f.getOpposite() && d.getAxis() == f.getAxis();
                if (deLado || deFrente) {
                    level.setBlock(q, ts.setValue(TrapDoorBlock.OPEN, abierta), 10);
                }
            }
        }
    }

    /**
     * La pareja de una puerta: misma dirección, bisagra contraria y justo al lado (la de bisagra izquierda tiene su pareja a la
     * derecha, como las pone Minecraft al colocarlas juntas). Devuelve la mitad de abajo, o null.
     */
    static BlockPos parejaPuerta(Level level, BlockPos pos, BlockState st) {
        if (st.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER) {
            pos = pos.below();
            st = level.getBlockState(pos);
            if (!(st.getBlock() instanceof DoorBlock)) {
                return null;
            }
        }
        Direction f = st.getValue(DoorBlock.FACING);
        DoorHingeSide h = st.getValue(DoorBlock.HINGE);
        BlockPos q = pos.relative(h == DoorHingeSide.LEFT ? f.getClockWise() : f.getCounterClockWise());
        BlockState qs = level.getBlockState(q);
        if (qs.getBlock() instanceof DoorBlock && qs.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER && qs.getValue(DoorBlock.FACING) == f
                && qs.getValue(DoorBlock.HINGE) != h) {
            return q;
        }
        return null;
    }

    // ------------------------------------------------------------------------------------------------ tocar la puerta

    private static final Map<UUID, Long> ULTIMO_TOQUE = new HashMap<>();

    /** Clic izquierdo con la mano vacía en una puerta: suena "toc" y no se empieza a romper. Devuelve true si la tocó. */
    static boolean tocar(Player p, Level level, BlockPos pos) {
        if (!Config.tocarPuertas || p.isCreative() || p.isSpectator() || p.isShiftKeyDown() || !p.getMainHandItem().isEmpty()) {
            return false;
        }
        BlockState st = level.getBlockState(pos);
        if (!(st.getBlock() instanceof DoorBlock) && !(st.is(BlockTags.TRAPDOORS))) {
            return false;
        }
        if (!level.isClientSide()) {
            long ahora = System.currentTimeMillis();
            Long antes = ULTIMO_TOQUE.get(p.getUUID());
            if (antes == null || ahora - antes > 180) {
                ULTIMO_TOQUE.put(p.getUUID(), ahora);
                boolean metal = st.is(Blocks.IRON_DOOR) || st.is(Blocks.IRON_TRAPDOOR);
                level.playSound(null, pos, metal ? Registro.TOC_METAL.get() : Registro.TOC.get(), SoundSource.BLOCKS, 1.0F,
                        0.92F + level.getRandom().nextFloat() * 0.16F);
            }
        }
        return true;
    }

    static void salio(UUID u) {
        ULTIMO_TOQUE.remove(u);
    }
}
