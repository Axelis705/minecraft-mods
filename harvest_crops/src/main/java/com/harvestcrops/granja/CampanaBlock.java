package com.harvestcrops.granja;

import com.axeliscore.block.CoreBlock;
import com.axeliscore.data.PlayerStore;
import com.axeliscore.plat.Plat;
import com.axeliscore.ui.CoreScreens;
import com.harvestcrops.HarvestCrops;
import com.harvestcrops.net.MsgGranja;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * La campana de la granja: al ponerla nace una granja alrededor (su zona); con clic derecho se abre su pantalla (empezar la temporada,
 * la armería y las mejoras). Si se rompe, la granja desaparece.
 */
public class CampanaBlock extends CoreBlock implements EntityBlock {
    public static final String PANTALLA = HarvestCrops.MODID + ":campana";
    /** Hacia dónde mira: la zona de la granja queda enfrente (la campana va a la orilla del campo). */
    public static final DirectionProperty FRENTE = BlockStateProperties.HORIZONTAL_FACING;
    private static final VoxelShape FORMA = Shapes.or(Block.box(1, 0, 3, 15, 2, 13), Block.box(2, 2, 7, 4, 15, 9), Block.box(12, 2, 7, 14, 15, 9),
            Block.box(0, 13.4, 4, 16, 16, 12), Block.box(4.8, 6, 4.8, 11.2, 13.4, 11.2));
    /** La misma forma girada 90° (mirando al este o al oeste). */
    private static final VoxelShape FORMA_LADO = Shapes.or(Block.box(3, 0, 1, 13, 2, 15), Block.box(7, 2, 2, 9, 15, 4), Block.box(7, 2, 12, 9, 15, 14),
            Block.box(4, 13.4, 0, 12, 16, 16), Block.box(4.8, 6, 4.8, 11.2, 13.4, 11.2));

    public CampanaBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FRENTE, Direction.SOUTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FRENTE);
    }

    /** Mira hacia donde mira el jugador: el campo queda enfrente de él (y de la campana). */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FRENTE, ctx.getHorizontalDirection());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CampanaBE(pos, state);
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return s.getValue(FRENTE).getAxis() == Direction.Axis.X ? FORMA_LADO : FORMA;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity quien, ItemStack stack) {
        super.setPlacedBy(level, pos, state, quien, stack);
        if (level instanceof ServerLevel sl) {
            Granja g = Granjas.crear(sl, pos, quien instanceof ServerPlayer sp ? sp : null);
            if (g == null) {
                // choca con otra granja: no se pone
                sl.destroyBlock(pos, true);
                if (quien instanceof ServerPlayer sp) {
                    Plat.msg(sp, Component.translatable(HarvestCrops.MODID + ".campana.cerca"), true);
                }
            } else if (quien instanceof ServerPlayer sp) {
                Plat.msg(sp, Component.translatable(HarvestCrops.MODID + ".campana.puesta", g.radio), false);
            }
        }
    }

    @Override
    protected InteractionResult onUse(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
            Granja g = Granjas.deCampana(sl, pos);
            if (g == null) {
                g = Granjas.crear(sl, pos, sp);
            }
            if (g != null) {
                // quien usa la campana es de la granja: le corre el contador y le llegan los avisos donde esté
                if (g.miembros.add(sp.getUUID())) {
                    Granjas.guardar(sl.getServer());
                }
                // la pantalla sabe de qué campana es por los datos del jugador
                CompoundTag d = PlayerStore.of(sp, HarvestCrops.MODID);
                d.putInt("cx", pos.getX());
                d.putInt("cy", pos.getY());
                d.putInt("cz", pos.getZ());
                PlayerStore.save(sp, HarvestCrops.MODID);
                MsgGranja.mandar(sl, g);
                if (sl.getBlockEntity(pos) instanceof CampanaBE be && (be.toque < 0 || sl.getGameTime() - be.toque > 60)) {
                    be.tocar(0); // se mece tantito al usarla
                }
                CoreScreens.open(sp, PANTALLA);
            }
        }
        return Plat.ok(level.isClientSide());
    }

    @Override
    protected void onPlayerBreak(Level level, BlockPos pos, BlockState state, Player player) {
        if (level instanceof ServerLevel sl) {
            Granjas.quitar(sl, pos);
        }
    }
}
