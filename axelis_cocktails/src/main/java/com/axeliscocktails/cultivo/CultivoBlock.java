package com.axeliscocktails.cultivo;

import com.axeliscocktails.registry.ModRegistry;
import com.axeliscore.block.CoreBlock;
import com.axeliscore.plat.Plat;
import com.axeliscore.ui.InfoBlock;
import com.axeliscore.ui.InfoCard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Cultivo en la tierra (piña, menta, chile), arbusto (limonero, naranjo, cafeto) o agave. Crece de 0 a 4; maduro, con clic derecho se
 * cosecha y vuelve a crecer (el agave se arranca entero y deja hijuelos). El polvo de hueso lo apura.
 */
public class CultivoBlock extends CoreBlock implements InfoBlock {
    public static final IntegerProperty EDAD = BlockStateProperties.AGE_4;
    private static final VoxelShape[] FORMAS = {Block.box(4, 0, 4, 12, 4, 12), Block.box(3, 0, 3, 13, 7, 13), Block.box(2, 0, 2, 14, 10, 14),
            Block.box(1, 0, 1, 15, 13, 15), Block.box(1, 0, 1, 15, 15, 15)};
    public final Cultivo cultivo;

    public CultivoBlock(Properties props, Cultivo cultivo) {
        super(props);
        this.cultivo = cultivo;
        registerDefaultState(stateDefinition.any().setValue(EDAD, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(EDAD);
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
        return FORMAS[s.getValue(EDAD)];
    }

    @Override
    public boolean canSurvive(BlockState s, LevelReader l, BlockPos p) {
        BlockState abajo = l.getBlockState(p.below());
        return switch (cultivo.tipo) {
            case HUERTO -> abajo.is(net.minecraft.world.level.block.Blocks.FARMLAND);
            case ARBUSTO -> abajo.is(net.minecraft.world.level.block.Blocks.FARMLAND) || abajo.is(BlockTags.DIRT);
            default -> abajo.is(BlockTags.SAND) || abajo.is(BlockTags.DIRT);
        };
    }

    @Override
    protected BlockState onNeighbor(BlockState state, Direction dir, BlockState neighbor, BlockGetter level, BlockPos pos, BlockPos neighborPos) {
        if (dir == Direction.DOWN && level instanceof LevelReader lr && !canSurvive(state, lr, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return state;
    }

    @Override
    public boolean isRandomlyTicking(BlockState s) {
        return s.getValue(EDAD) < 4;
    }

    @Override
    public void randomTick(BlockState s, ServerLevel level, BlockPos pos, RandomSource r) {
        int edad = s.getValue(EDAD);
        if (edad >= 4 || level.getRawBrightness(pos, 0) < 9) {
            return;
        }
        float f = cultivo.rapidez;
        // en tierra arada mojada crece más rápido
        BlockState abajo = level.getBlockState(pos.below());
        if (abajo.is(net.minecraft.world.level.block.Blocks.FARMLAND) && abajo.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.MOISTURE) > 0) {
            f *= 1.4F;
        }
        if (r.nextFloat() < f) {
            level.setBlock(pos, s.setValue(EDAD, edad + 1), 2);
        }
    }

    @Override
    protected InteractionResult onUse(BlockState s, Level level, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
        ItemStack st = p.getItemInHand(hand);
        int edad = s.getValue(EDAD);
        if (st.is(Items.BONE_MEAL) && edad < 4) {
            if (!level.isClientSide()) {
                level.setBlock(pos, s.setValue(EDAD, Math.min(4, edad + 1 + level.getRandom().nextInt(2))), 3);
                level.levelEvent(1505, pos, 0);
                com.axeliscocktails.util.Util.gastarUno(p, st);
            }
            return Plat.ok(level.isClientSide());
        }
        if (edad < 4) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            int n = 2 + level.getRandom().nextInt(2);
            ItemStack fruto = ModRegistry.stack(cultivo.fruto);
            fruto.setCount(cultivo == Cultivo.AGAVE ? 1 : n);
            Block.popResource(level, pos, fruto);
            if (cultivo.despues() < 0) {
                // el agave se arranca entero y deja hijuelos
                ItemStack h = ModRegistry.stack(cultivo.semilla);
                h.setCount(1 + level.getRandom().nextInt(2));
                Block.popResource(level, pos, h);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            } else {
                level.setBlock(pos, s.setValue(EDAD, cultivo.despues()), 3);
                if (level.getRandom().nextFloat() < 0.15F) {
                    Block.popResource(level, pos, ModRegistry.stack(cultivo.semilla));
                }
            }
            level.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 1F, 0.9F + level.getRandom().nextFloat() * 0.2F);
            ((ServerLevel) level).sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5, 5, 0.3, 0.2, 0.3, 0);
        }
        return Plat.ok(level.isClientSide());
    }

    @Override
    public void axInfo(Level level, BlockPos pos, BlockState s, InfoCard card, boolean detail) {
        int edad = s.getValue(EDAD);
        card.icon(ModRegistry.stack(cultivo.fruto));
        card.bar(Component.translatable("axelis_cocktails.info.crecimiento"), edad / 4F, 0xFF7FD36A, edad >= 4
                ? Component.translatable("axelis_cocktails.info.madura").getString() : edad * 25 + "%");
        if (edad >= 4) {
            card.hint(Component.translatable(cultivo.despues() < 0 ? "axelis_cocktails.info.arrancar" : "axelis_cocktails.info.cosechar"));
        } else if (level.getRawBrightness(pos, 0) < 9) {
            card.text(Component.translatable("axelis_cocktails.info.poca_luz"), 0xFFE0A060);
        }
    }
}
