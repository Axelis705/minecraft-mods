package com.spiritlings.bloque;

import com.axeliscore.block.CoreBlock;
import com.spiritlings.espiritu.Espiritus;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * El farol de espíritus: el hogar de tus espiritines. Quien lo pone lo vuelve suyo (uno por jugador: poner otro muda el hogar). Los
 * que no te están acompañando salen a flotar a su alrededor cuando estás cerca, de noche duermen pegaditos a su luz, y mientras
 * descansan ahí su lazo sigue creciendo. Todo lo lleva {@link Espiritus} (el bloque no guarda nada).
 */
public class FarolBlock extends CoreBlock {
    private static final VoxelShape FORMA = Block.box(3, 0, 3, 13, 15, 13);

    public FarolBlock(Properties props) {
        super(props);
    }

    @Override
    public VoxelShape getShape(BlockState st, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return FORMA;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState st, LivingEntity quien, ItemStack stack) {
        super.setPlacedBy(level, pos, st, quien, stack);
        if (quien instanceof ServerPlayer p) {
            Espiritus.hogar(p, pos);
        }
    }
}
