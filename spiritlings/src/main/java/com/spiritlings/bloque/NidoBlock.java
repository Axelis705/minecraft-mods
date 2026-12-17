package com.spiritlings.bloque;

import com.axeliscore.block.CoreBlock;
import com.spiritlings.espiritu.Espiritus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * El nido de espíritus: una cama redonda de 3x3 bloques, el hogar de tus espiritines (como el farol, pero grande). Se pone como un
 * solo bloque y ocupa 9 partes: la del centro ({@code parte=4}) dibuja el nido entero y las otras 8 solo son sólidas. Romper
 * cualquiera rompe todo y suelta un solo nido. Los que no te acompañan caminan a su alrededor de día y de noche duermen en él
 * ({@link com.spiritlings.espiritu.Espiritin}).
 */
public class NidoBlock extends CoreBlock {
    /** 0..8: (dx + 1) + (dz + 1) * 3; el centro es 4. */
    public static final IntegerProperty PARTE = IntegerProperty.create("parte", 0, 8);
    public static final int CENTRO = 4;
    /** El cojín (en medio) es bajito; la orilla de mimbre, más alta (se sube sin saltar). */
    private static final VoxelShape COJIN = Block.box(0, 0, 0, 16, 5, 16), ORILLA = Block.box(0, 0, 0, 16, 9, 16);

    public NidoBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(PARTE, CENTRO));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(PARTE);
    }

    public static int dx(BlockState st) {
        return st.getValue(PARTE) % 3 - 1;
    }

    public static int dz(BlockState st) {
        return st.getValue(PARTE) / 3 - 1;
    }

    /** Dónde está el centro del nido del que es parte ese bloque. */
    public static BlockPos centro(BlockPos pos, BlockState st) {
        return pos.offset(-dx(st), 0, -dz(st));
    }

    /** ¿Ese lugar es el centro de un nido? */
    public static boolean esCentro(BlockGetter level, BlockPos pos) {
        BlockState st = level.getBlockState(pos);
        return st.getBlock() instanceof NidoBlock && st.getValue(PARTE) == CENTRO;
    }

    @Override
    public VoxelShape getShape(BlockState st, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return st.getValue(PARTE) == CENTRO ? COJIN : ORILLA;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        // se pone donde apuntas como centro: necesita los 9 lugares libres (y suelo debajo del centro)
        Level l = ctx.getLevel();
        BlockPos c = ctx.getClickedPos();
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                BlockPos q = c.offset(dx, 0, dz);
                if (!(dx == 0 && dz == 0) && !l.getBlockState(q).canBeReplaced(ctx)) {
                    if (ctx.getPlayer() instanceof ServerPlayer p) {
                        com.axeliscore.plat.Plat.msg(p, net.minecraft.network.chat.Component.translatable("spiritlings.nido.sitio"), true);
                    }
                    return null;
                }
            }
        }
        return defaultBlockState().setValue(PARTE, CENTRO);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState st, LivingEntity quien, ItemStack stack) {
        super.setPlacedBy(level, pos, st, quien, stack);
        if (level.isClientSide()) {
            return;
        }
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                if (dx != 0 || dz != 0) {
                    level.setBlock(pos.offset(dx, 0, dz), defaultBlockState().setValue(PARTE, (dx + 1) + (dz + 1) * 3), 3);
                }
            }
        }
        if (quien instanceof ServerPlayer p) {
            Espiritus.hogar(p, pos);
        }
    }

    @Override
    protected void onPlayerBreak(Level level, BlockPos pos, BlockState st, Player quien) {
        if (level.isClientSide()) {
            return;
        }
        // se rompe todo el nido; suelta uno solo (el del centro), aunque le hayas pegado a la orilla
        BlockPos c = centro(pos, st);
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                BlockPos q = c.offset(dx, 0, dz);
                if (q.equals(pos) || !(level.getBlockState(q).getBlock() instanceof NidoBlock)) {
                    continue;
                }
                if (q.equals(c)) {
                    level.destroyBlock(q, !quien.isCreative());
                } else {
                    level.setBlock(q, Blocks.AIR.defaultBlockState(), 35);
                }
            }
        }
    }

    @Override
    protected BlockState onNeighbor(BlockState st, Direction dir, BlockState vecino, BlockGetter level, BlockPos pos, BlockPos donde) {
        // una parte que ya no tiene a su lado la parte que la une con el centro se va (así nunca queda un pedazo suelto)
        int dx = dx(st), dz = dz(st);
        if (dx == 0 && dz == 0) {
            return st;
        }
        BlockPos hacia = dx != 0 ? pos.offset(-dx, 0, 0) : pos.offset(0, 0, -dz);
        if (donde.equals(hacia)) {
            BlockState v = level.getBlockState(hacia);
            int esperado = (dx != 0 ? 0 : dx) + 1 + ((dx != 0 ? dz : 0) + 1) * 3;
            if (!(v.getBlock() instanceof NidoBlock) || v.getValue(PARTE) != esperado) {
                return Blocks.AIR.defaultBlockState();
            }
        }
        return st;
    }
}
