package com.axeliscocktails.cultivo;

import com.axeliscore.block.CoreBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Espaldera: un enrejado de madera con alambre donde se plantan las vides y el lúpulo. Se pone sobre tierra (o encima de otra espaldera
 * para que la planta suba). Queda a lo largo de donde se mira.
 */
public class EspalderaBlock extends CoreBlock {
    public static final EnumProperty<Direction.Axis> EJE = BlockStateProperties.HORIZONTAL_AXIS;
    static final VoxelShape FORMA_X = Block.box(0, 0, 6, 16, 16, 10);
    static final VoxelShape FORMA_Z = Block.box(6, 0, 0, 10, 16, 16);

    public EspalderaBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(EJE, Direction.Axis.X));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(EJE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        // a lo largo de la vista: mirando al norte o sur, el enrejado va de este a oeste
        Direction d = ctx.getHorizontalDirection();
        BlockState abajo = ctx.getLevel().getBlockState(ctx.getClickedPos().below());
        if (abajo.hasProperty(EJE)) {
            return defaultBlockState().setValue(EJE, abajo.getValue(EJE));
        }
        return defaultBlockState().setValue(EJE, d.getAxis() == Direction.Axis.Z ? Direction.Axis.X : Direction.Axis.Z);
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
        return s.getValue(EJE) == Direction.Axis.X ? FORMA_X : FORMA_Z;
    }
}
