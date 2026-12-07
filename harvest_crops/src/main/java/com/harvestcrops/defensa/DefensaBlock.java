package com.harvestcrops.defensa;

import com.axeliscore.block.CoreBlock;
import com.axeliscore.plat.Plat;
import com.harvestcrops.HarvestCrops;
import com.harvestcrops.granja.Granja;
import com.harvestcrops.granja.Granjas;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Una defensa de la granja (espantapájaros o torreta). Solo se puede poner dentro de la zona de una granja (y hasta
 * {@link Defensa#MAX_POR_GRANJA} por granja); si no, vuelve al inventario. La dibuja {@code DefensaRenderer} (gira hacia la plaga).
 */
public class DefensaBlock extends CoreBlock implements EntityBlock {
    public final Defensa tipo;
    private static final VoxelShape FORMA = Block.box(2, 0, 2, 14, 15, 14);
    private static final VoxelShape FORMA_ALTA = Block.box(4, 0, 4, 12, 16, 12);

    public DefensaBlock(Properties props, Defensa tipo) {
        super(props);
        this.tipo = tipo;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DefensaBE(pos, state);
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return tipo == Defensa.ESPANTAPAJAROS ? FORMA_ALTA : FORMA;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity quien, ItemStack stack) {
        super.setPlacedBy(level, pos, state, quien, stack);
        if (!(level instanceof ServerLevel sl)) {
            return;
        }
        Granja g = Granjas.en(sl, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0);
        String error = g == null ? ".defensa.fuera" : g.defensas.size() >= Defensa.MAX_POR_GRANJA ? ".defensa.llena" : null;
        if (error != null) {
            sl.removeBlock(pos, false);
            if (quien instanceof ServerPlayer sp) {
                if (!sp.isCreative()) {
                    Plat.give(sp, new ItemStack(this.asItem()));
                }
                Plat.msg(sp, Component.translatable(HarvestCrops.MODID + error, Defensa.MAX_POR_GRANJA), true);
            }
            return;
        }
        if (sl.getBlockEntity(pos) instanceof DefensaBE be && quien != null) {
            be.dueno = quien.getUUID();
            be.changed();
        }
        g.defensas.add(pos.immutable());
        Granjas.guardar(sl.getServer());
        HarvestCrops.LOGGER.info("HARVEST_DEFENSA {} en {}", tipo.id, pos);
        if (quien instanceof ServerPlayer sp) {
            com.harvestcrops.odelin.Historia.pusoDefensa(sp);
        }
    }

    @Override
    protected void onPlayerBreak(Level level, BlockPos pos, BlockState state, Player player) {
        if (level instanceof ServerLevel sl) {
            Defensas.quitar(sl, pos);
        }
    }
}
