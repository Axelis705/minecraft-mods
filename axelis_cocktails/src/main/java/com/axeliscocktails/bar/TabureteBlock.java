package com.axeliscocktails.bar;

import com.axeliscore.block.CoreBlock;
import com.axeliscore.mundo.Asientos;
import com.axeliscore.plat.Plat;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Taburete de barra con cojín de color: clic derecho para sentarse (Shift para pararse). */
public class TabureteBlock extends CoreBlock {
    private static final VoxelShape FORMA = Shapes.or(Block.box(3, 9, 3, 13, 12, 13), Block.box(6.5, 0, 6.5, 9.5, 9, 9.5),
            Block.box(4, 0, 4, 12, 1, 12));

    public TabureteBlock(Properties props) {
        super(props);
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
        return FORMA;
    }

    @Override
    protected InteractionResult onUse(BlockState s, Level level, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
        if (!p.getItemInHand(hand).isEmpty() && !p.getItemInHand(hand).is(net.minecraft.world.item.Items.AIR)) {
            // con algo en la mano también se sienta (para tomar sentado), menos si va a poner un bloque
            if (p.getItemInHand(hand).getItem() instanceof net.minecraft.world.item.BlockItem) {
                return InteractionResult.PASS;
            }
        }
        if (!level.isClientSide() && p instanceof ServerPlayer sp && !sp.isShiftKeyDown()) {
            Asientos.sentar(sp, pos, 12 / 16.0);
        }
        return Plat.ok(level.isClientSide());
    }
}
