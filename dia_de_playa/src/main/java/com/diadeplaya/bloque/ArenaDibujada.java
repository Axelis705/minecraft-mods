package com.diadeplaya.bloque;

import com.diadeplaya.Registro;
import com.diadeplaya.plat.UseBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * Arena con un dibujo: la misma arena de siempre, pero su cara de arriba se dibuja pixel por pixel y las rayas del palo quedan hundidas
 * (un surco de verdad en la arena). Cuando ya no le queda ningún trazo, vuelve a ser arena normal. Si le quitan lo de abajo o le cae
 * algo encima, también (y la arena se cae como siempre).
 */
public class ArenaDibujada extends UseBlock implements EntityBlock {
    public static final BooleanProperty ROJA = BooleanProperty.create("roja");

    public ArenaDibujada(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(ROJA, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(ROJA);
    }

    /** La arena normal que era (la de siempre, o la roja). */
    public static BlockState arena(BlockState st) {
        return st.getBlock() instanceof ArenaDibujada && st.getValue(ROJA) ? Blocks.RED_SAND.defaultBlockState() : Blocks.SAND.defaultBlockState();
    }

    /** Al romperla da la arena que era (sin tabla de botín: así es igual en todas las versiones). */
    @Override
    public java.util.List<net.minecraft.world.item.ItemStack> getDrops(BlockState st, net.minecraft.world.level.storage.loot.LootParams.Builder b) {
        return java.util.List.of(new net.minecraft.world.item.ItemStack(st.getValue(ROJA) ? net.minecraft.world.item.Items.RED_SAND
                : net.minecraft.world.item.Items.SAND));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState st) {
        return new DibujoBE(pos, st);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState st, BlockEntityType<T> type) {
        if (level.isClientSide() || type != Registro.DIBUJO_BE.get()) {
            return null;
        }
        return (l, p, s, be) -> DibujoBE.tick(l, p, s, (DibujoBE) be);
    }

    @Override
    protected BlockState onNeighbor(BlockState st, Direction dir, BlockState neighbor, BlockGetter level, BlockPos pos, BlockPos neighborPos) {
        // algo encima (un bloque, el agua) o nada abajo: vuelve a ser arena (y se cae si tiene que caerse)
        if (dir == Direction.UP && (!neighbor.isAir() || !neighbor.getFluidState().isEmpty())
                || dir == Direction.DOWN && neighbor.getCollisionShape(level, neighborPos).isEmpty()) {
            return arena(st);
        }
        return st;
    }
}
