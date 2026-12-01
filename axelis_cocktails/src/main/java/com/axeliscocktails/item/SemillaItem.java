package com.axeliscocktails.item;

import com.axeliscocktails.cultivo.Cultivo;
import com.axeliscocktails.cultivo.EspalderaBlock;
import com.axeliscocktails.registry.ModRegistry;
import com.axeliscore.item.CoreItem;
import com.axeliscore.plat.Plat;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.Consumer;

/**
 * Semilla, sarmiento, hijuelo o corona: se planta según su cultivo (las de espaldera, en una espaldera puesta; las de huerto, en tierra
 * arada; los arbustos, en tierra o pasto; el agave, en arena o tierra).
 */
public class SemillaItem extends CoreItem {
    public final Cultivo cultivo;

    public SemillaItem(Properties props, Cultivo cultivo) {
        super(props);
        this.cultivo = cultivo;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockState st = level.getBlockState(pos);
        Player p = ctx.getPlayer();
        BlockPos donde = null;
        if (cultivo.tipo == Cultivo.Tipo.ESPALDERA) {
            // en una espaldera vacía que esté sobre tierra
            if (st.getBlock() instanceof EspalderaBlock && sueloVid(level.getBlockState(pos.below()))) {
                donde = pos;
            }
        } else if (ctx.getClickedFace() == Direction.UP && level.getBlockState(pos.above()).isAir() && suelo(st)) {
            donde = pos.above();
        }
        if (donde == null) {
            if (p != null && !level.isClientSide()) {
                Plat.msg(p, Component.translatable("axelis_cocktails.plantar." + cultivo.tipo.name().toLowerCase(java.util.Locale.ROOT)), true);
            }
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide()) {
            level.setBlock(donde, ModRegistry.CULTIVOS.get(cultivo).get().defaultBlockState(), 3);
            level.playSound(null, donde, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 1F, 1F);
            if (p == null || !p.getAbilities().instabuild) {
                ctx.getItemInHand().shrink(1);
            }
        }
        return Plat.ok(level.isClientSide());
    }

    private boolean suelo(BlockState s) {
        return switch (cultivo.tipo) {
            case HUERTO -> s.is(net.minecraft.world.level.block.Blocks.FARMLAND);
            case ARBUSTO -> s.is(net.minecraft.world.level.block.Blocks.FARMLAND) || s.is(BlockTags.DIRT);
            case DESIERTO -> s.is(BlockTags.SAND) || s.is(BlockTags.DIRT);
            default -> false;
        };
    }

    /** ¿Sirve de suelo para la primera espaldera de una vid? */
    public static boolean sueloVid(BlockState s) {
        return s.is(net.minecraft.world.level.block.Blocks.FARMLAND) || s.is(BlockTags.DIRT);
    }

    @Override
    protected void tooltip(ItemStack stack, Consumer<Component> add) {
        add.accept(Component.translatable("axelis_cocktails.plantar." + cultivo.tipo.name().toLowerCase(java.util.Locale.ROOT))
                .withStyle(ChatFormatting.GRAY));
    }
}
