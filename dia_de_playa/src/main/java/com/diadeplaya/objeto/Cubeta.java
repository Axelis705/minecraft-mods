package com.diadeplaya.objeto;

import com.diadeplaya.Playa;
import com.diadeplaya.Registro;
import com.diadeplaya.plat.Plat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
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
 * La cubeta de playa. Vacía: clic en la arena y a llenarla a paladas (un juego chiquito: clic cuando la pala pasa por lo verde); clic al
 * agua y se llena de agua. Con arena: clic en el suelo y se abre la libreta de dibujos (lo que dibujes sale de arena). Con agua: se
 * avienta como una ola (deshace castillos y borra dibujos).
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
                if (!Playa.arena(st) || p == null) {
                    return InteractionResult.PASS;
                }
                if (cliente) {
                    com.diadeplaya.plat.Net.onClient(() -> com.diadeplaya.client.Cliente.paladas(pos));
                }
                return Plat.ok(cliente);
            }
            case AGUA -> {
                if (!cliente) {
                    verter(level, p, ctx.getHand(), pos);
                }
                return Plat.ok(cliente);
            }
            default -> {
                if (ctx.getClickedFace() == Direction.DOWN || p == null) {
                    return InteractionResult.PASS;
                }
                if (cliente) {
                    Direction cara = ctx.getClickedFace(), frente = p.getDirection().getOpposite();
                    com.diadeplaya.plat.Net.onClient(() -> com.diadeplaya.client.Cliente.libreta(pos, cara, frente));
                }
                return Plat.ok(cliente);
            }
        }
    }

    /** Avienta el agua: una ola chiquita donde cae. */
    private static void verter(Level level, Player p, InteractionHand hand, BlockPos donde) {
        cambiar(p, hand, Registro.CUBETA.get());
        level.playSound(null, donde, SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 0.8F, 1.2F);
        if (level instanceof ServerLevel sl) {
            Playa.ola(sl, donde);
        }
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
                BlockHitResult h = getPlayerPOVHitResult(level, p, ClipContext.Fluid.NONE);
                if (h.getType() == HitResult.Type.BLOCK) {
                    verter(level, p, hand, h.getBlockPos());
                    return true;
                }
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
