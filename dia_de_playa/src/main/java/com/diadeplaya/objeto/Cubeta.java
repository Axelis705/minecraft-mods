package com.diadeplaya.objeto;

import com.diadeplaya.Arena;
import com.diadeplaya.DiaDePlaya;
import com.diadeplaya.Registro;
import com.diadeplaya.bloque.Muralla;
import com.diadeplaya.bloque.Torre;
import com.diadeplaya.plat.Plat;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * La cubeta de playa. Vacía: se llena de agua (en el agua) o de arena (en arena mojada). Con agua: moja la arena para que sirva. Con
 * arena: al voltearla sale una torre (sobre otra torre, la hace más alta); agachado sale un trozo de muralla.
 */
public class Cubeta extends Item {
    public enum Estado {VACIA, AGUA, ARENA}

    private final Estado estado;

    public Cubeta(Properties p, Estado estado) {
        super(p);
        this.estado = estado;
    }

    public Estado estado() {
        return estado;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        Player p = ctx.getPlayer();
        BlockState st = level.getBlockState(pos);
        boolean cliente = level.isClientSide();
        switch (estado) {
            case VACIA -> {
                if (!Arena.es(st)) {
                    return InteractionResult.PASS;
                }
                if (!Arena.mojada(level, pos)) {
                    if (!cliente && p != null) {
                        Plat.msg(p, Component.translatable(DiaDePlaya.MODID + ".seca").withStyle(ChatFormatting.GOLD), true);
                    }
                    return InteractionResult.FAIL;
                }
                if (!cliente) {
                    cambiar(p, ctx.getHand(), Registro.CUBETA_ARENA.get());
                    level.playSound(null, pos, Registro.ESCARBAR.get(), SoundSource.PLAYERS, 0.9F, 0.9F + level.getRandom().nextFloat() * 0.2F);
                    polvo(level, Vec3.atCenterOf(pos).add(0, 0.55, 0), st, 10);
                }
                return Plat.ok(cliente);
            }
            case AGUA -> {
                if (!Arena.es(st)) {
                    return InteractionResult.PASS;
                }
                if (!cliente) {
                    Arena.mojar(level, pos);
                    for (Direction d : Direction.Plane.HORIZONTAL) {
                        Arena.mojar(level, pos.relative(d));
                    }
                    cambiar(p, ctx.getHand(), Registro.CUBETA.get());
                    level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 0.7F, 1.3F);
                    if (level instanceof ServerLevel sl) {
                        sl.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 30, 0.7, 0.05, 0.7, 0.1);
                    }
                }
                return Plat.ok(cliente);
            }
            default -> {
                return voltear(ctx, level, pos, st, p, cliente);
            }
        }
    }

    /** Voltear la cubeta con arena: torre, torre más alta o muralla (agachado). */
    private InteractionResult voltear(UseOnContext ctx, Level level, BlockPos pos, BlockState st, Player p, boolean cliente) {
        boolean muralla = p != null && p.isShiftKeyDown();
        BlockPos donde;
        BlockState nuevo;
        if (st.getBlock() instanceof Torre && !muralla) {
            BlockPos tope = Torre.tope(level, pos);
            if (Torre.altura(level, tope) >= Torre.ALTURA_MAX) {
                if (!cliente && p != null) {
                    Plat.msg(p, Component.translatable(DiaDePlaya.MODID + ".muy_alta").withStyle(ChatFormatting.GOLD), true);
                }
                return InteractionResult.FAIL;
            }
            donde = tope.above();
            nuevo = Registro.TORRE.get().defaultBlockState();
        } else {
            if (ctx.getClickedFace() == Direction.DOWN) {
                return InteractionResult.PASS;
            }
            donde = pos.relative(ctx.getClickedFace());
            nuevo = muralla ? ((Muralla) Registro.MURALLA.get()).conVecinos(level, donde) : Registro.TORRE.get().defaultBlockState();
        }
        if (!level.getBlockState(donde).canBeReplaced() || !level.getFluidState(donde).isEmpty() || !nuevo.canSurvive(level, donde)) {
            return InteractionResult.FAIL;
        }
        if (!cliente) {
            level.setBlock(donde, nuevo, 3);
            cambiar(p, ctx.getHand(), Registro.CUBETA.get());
            level.playSound(null, donde, Registro.PLOP.get(), SoundSource.BLOCKS, 1.0F, 0.9F + level.getRandom().nextFloat() * 0.2F);
            polvo(level, Vec3.atBottomCenterOf(donde).add(0, 0.3, 0), net.minecraft.world.level.block.Blocks.SAND.defaultBlockState(), 16);
        }
        return Plat.ok(cliente);
    }

    //#if MC >= 1.21.2
    //$$ @Override
    //$$ public InteractionResult use(Level level, Player p, InteractionHand hand) {
    //$$     return usar(level, p, hand) ? InteractionResult.SUCCESS : InteractionResult.PASS;
    //$$ }
    //#else
    @Override
    public net.minecraft.world.InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack it = p.getItemInHand(hand);
        return usar(level, p, hand) ? net.minecraft.world.InteractionResultHolder.sidedSuccess(it, level.isClientSide())
                : net.minecraft.world.InteractionResultHolder.pass(it);
    }
    //#endif

    /** Clic al aire: la vacía se llena en el agua; la de agua se vacía. */
    private boolean usar(Level level, Player p, InteractionHand hand) {
        if (estado == Estado.VACIA) {
            BlockHitResult h = getPlayerPOVHitResult(level, p, ClipContext.Fluid.SOURCE_ONLY);
            if (h.getType() == HitResult.Type.BLOCK && level.getFluidState(h.getBlockPos()).is(FluidTags.WATER)) {
                if (!level.isClientSide()) {
                    cambiar(p, hand, Registro.CUBETA_AGUA.get());
                    level.playSound(null, h.getBlockPos(), SoundEvents.BUCKET_FILL, SoundSource.PLAYERS, 0.8F, 1.35F);
                }
                return true;
            }
        } else if (estado == Estado.AGUA) {
            if (!level.isClientSide()) {
                cambiar(p, hand, Registro.CUBETA.get());
                level.playSound(null, p.blockPosition(), SoundEvents.BUCKET_EMPTY, SoundSource.PLAYERS, 0.7F, 1.35F);
                if (level instanceof ServerLevel sl) {
                    Vec3 f = p.getEyePosition().add(p.getLookAngle().scale(1.2));
                    sl.sendParticles(ParticleTypes.SPLASH, f.x, f.y - 0.4, f.z, 25, 0.25, 0.1, 0.25, 0.1);
                }
            }
            return true;
        }
        return false;
    }

    private static void cambiar(Player p, InteractionHand hand, Item nuevo) {
        if (p != null) {
            p.setItemInHand(hand, new ItemStack(nuevo));
        }
    }

    static void polvo(Level level, Vec3 v, BlockState st, int n) {
        if (level instanceof ServerLevel sl) {
            sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, st), v.x, v.y, v.z, n, 0.25, 0.15, 0.25, 0.05);
        }
    }
}
