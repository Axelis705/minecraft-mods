package com.diadeplaya.objeto;

import com.diadeplaya.Arena;
import com.diadeplaya.DiaDePlaya;
import com.diadeplaya.Registro;
import com.diadeplaya.bloque.Figura;
import com.diadeplaya.plat.Plat;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

/** Un molde de playa: se aprieta sobre arena mojada y, al levantarlo, queda la figura (no se gasta). */
public class Molde extends Item {
    private final Figura.Forma forma;

    public Molde(Properties p, Figura.Forma forma) {
        super(p);
        this.forma = forma;
    }

    public Figura.Forma forma() {
        return forma;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        Player p = ctx.getPlayer();
        boolean cliente = level.isClientSide();
        if (ctx.getClickedFace() != Direction.UP || !Arena.es(level.getBlockState(pos))) {
            return InteractionResult.PASS;
        }
        if (!Arena.mojada(level, pos)) {
            if (!cliente && p != null) {
                Plat.msg(p, Component.translatable(DiaDePlaya.MODID + ".seca").withStyle(ChatFormatting.GOLD), true);
            }
            return InteractionResult.FAIL;
        }
        BlockPos arriba = pos.above();
        if (!level.getBlockState(arriba).canBeReplaced() || !level.getFluidState(arriba).isEmpty()) {
            return InteractionResult.FAIL;
        }
        Direction frente = p != null ? p.getDirection().getOpposite() : Direction.NORTH;
        BlockState fig = Registro.FIGURA.get().defaultBlockState().setValue(Figura.FORMA, forma)
                .setValue(BlockStateProperties.HORIZONTAL_FACING, frente);
        if (!cliente) {
            level.setBlock(arriba, fig, 3);
            level.playSound(null, arriba, Registro.PLOP.get(), SoundSource.BLOCKS, 0.8F, 1.25F + level.getRandom().nextFloat() * 0.2F);
            Cubeta.polvo(level, Vec3.atBottomCenterOf(arriba).add(0, 0.15, 0), Blocks.SAND.defaultBlockState(), 10);
        }
        return Plat.ok(cliente);
    }
}
