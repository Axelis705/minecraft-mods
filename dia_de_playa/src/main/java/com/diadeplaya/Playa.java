package com.diadeplaya;

import com.diadeplaya.bloque.ArenaDibujada;
import com.diadeplaya.bloque.Banderita;
import com.diadeplaya.bloque.Figura;
import com.diadeplaya.bloque.Muralla;
import com.diadeplaya.bloque.Pieza;
import com.diadeplaya.bloque.Porton;
import com.diadeplaya.bloque.Torre;
import com.diadeplaya.plat.Plat;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

/**
 * Lo que pasa en el servidor con la cubeta: las paladas para llenarla de arena (el juego de la pala es del cliente), las figuras que
 * salen al terminar un dibujo de la libreta y el agua que se avienta (deshace castillos y borra dibujos, como una ola).
 */
public final class Playa {
    /** Para las pruebas. */
    public static int paladas, llenadas, creadas;

    private Playa() {
    }

    /** ¿Es arena (de cualquier tipo)? */
    public static boolean arena(BlockState st) {
        return st.is(Blocks.SAND) || st.is(Blocks.RED_SAND) || st.getBlock() instanceof ArenaDibujada || st.is(Registro.ARENA_MOJADA.get())
                || st.is(Registro.ARENA_ROJA_MOJADA.get());
    }

    /** La mano que tiene ese objeto (o null). */
    static InteractionHand mano(ServerPlayer p, Item it) {
        if (p.getMainHandItem().is(it)) {
            return InteractionHand.MAIN_HAND;
        }
        return p.getOffhandItem().is(it) ? InteractionHand.OFF_HAND : null;
    }

    static boolean cerca(ServerPlayer p, BlockPos pos) {
        return p.getEyePosition().distanceToSqr(Vec3.atCenterOf(pos)) < 8.0 * 8.0;
    }

    static void polvo(Level level, Vec3 v, BlockState st, int n) {
        if (level instanceof ServerLevel sl) {
            sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, st), v.x, v.y, v.z, n, 0.25, 0.15, 0.25, 0.05);
        }
    }

    /** Una palada buena (la arena salta); con {@code lleno}, la cubeta vacía pasa a ser cubeta de arena. */
    public static void palada(ServerPlayer p, BlockPos pos, boolean lleno) {
        ServerLevel level = (ServerLevel) p.level();
        InteractionHand mano = mano(p, Registro.CUBETA.get());
        if (mano == null || !cerca(p, pos) || !arena(level.getBlockState(pos))) {
            return;
        }
        BlockState st = level.getBlockState(pos);
        polvo(level, Vec3.atCenterOf(pos).add(0, 0.55, 0), ArenaDibujada.arena(st.getBlock() instanceof ArenaDibujada ? st
                : st.is(Blocks.RED_SAND) || st.is(Registro.ARENA_ROJA_MOJADA.get()) ? Blocks.RED_SAND.defaultBlockState() : Blocks.SAND.defaultBlockState()),
                lleno ? 18 : 8);
        level.playSound(null, pos, Registro.ESCARBAR.get(), SoundSource.PLAYERS, lleno ? 1.0F : 0.7F, 0.9F + level.getRandom().nextFloat() * 0.25F);
        paladas++;
        if (lleno) {
            p.setItemInHand(mano, new ItemStack(Registro.CUBETA_ARENA.get()));
            level.playSound(null, p.blockPosition(), SoundEvents.SAND_PLACE, SoundSource.PLAYERS, 0.8F, 1.3F);
            llenadas++;
        }
    }

    /** Se terminó un dibujo de la libreta: sale esa pieza de arena (y la cubeta queda vacía). */
    public static void crear(ServerPlayer p, BlockPos pos, int caraI, int frenteI, int bocetoI) {
        ServerLevel level = (ServerLevel) p.level();
        Boceto b = Boceto.de(bocetoI);
        InteractionHand mano = mano(p, Registro.CUBETA_ARENA.get());
        if (b == null || mano == null || !cerca(p, pos) || caraI < 0 || caraI > 5 || frenteI < 2 || frenteI > 5) {
            return;
        }
        Direction cara = Direction.from3DDataValue(caraI), frente = Direction.from3DDataValue(frenteI);
        BlockPos donde = hacer(level, p, pos, cara, frente, b);
        if (donde == null) {
            return;
        }
        if (!p.getAbilities().instabuild) {
            p.setItemInHand(mano, new ItemStack(Registro.CUBETA.get()));
        }
        level.playSound(null, donde, Registro.PLOP.get(), SoundSource.BLOCKS, 1.0F, 0.9F + level.getRandom().nextFloat() * 0.2F);
        polvo(level, Vec3.atBottomCenterOf(donde).add(0, 0.3, 0), Blocks.SAND.defaultBlockState(), 16);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, donde.getX() + 0.5, donde.getY() + 0.6, donde.getZ() + 0.5, 5, 0.3, 0.25, 0.3, 0.0);
        creadas++;
    }

    /** Pone la pieza; devuelve dónde quedó (o null si no se pudo, y le dice por qué al jugador). */
    public static BlockPos hacer(ServerLevel level, ServerPlayer p, BlockPos pos, Direction cara, Direction frente, Boceto b) {
        BlockState clic = level.getBlockState(pos);
        // sobre una torre: la torre crece (o lleva su banderita)
        if (clic.getBlock() instanceof Torre && (b == Boceto.TORRE || b == Boceto.BANDERITA)) {
            BlockPos tope = Torre.tope(level, pos);
            BlockState t = level.getBlockState(tope);
            if (b == Boceto.BANDERITA) {
                if (t.getValue(Torre.BANDERA)) {
                    return null;
                }
                level.setBlock(tope, t.setValue(Torre.BANDERA, true), 3);
                return tope;
            }
            if (Torre.altura(level, tope) >= Torre.ALTURA_MAX) {
                if (p != null) {
                    Plat.msg(p, Component.translatable(DiaDePlaya.MODID + ".muy_alta").withStyle(ChatFormatting.GOLD), true);
                }
                return null;
            }
            BlockPos arriba = tope.above();
            if (!libre(level, arriba)) {
                return null;
            }
            level.setBlock(arriba, Torre.conVecinos(level, arriba, Registro.TORRE.get().defaultBlockState()), 3);
            return arriba;
        }
        if (cara == Direction.DOWN) {
            return null;
        }
        BlockPos donde = clic.canBeReplaced() ? pos : pos.relative(cara);
        BlockState nuevo = switch (b) {
            case TORRE -> Torre.conVecinos(level, donde, Registro.TORRE.get().defaultBlockState());
            case MURALLA -> ((Muralla) Registro.MURALLA.get()).conVecinos(level, donde);
            case PORTON -> Registro.PORTON.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, frente);
            case BANDERITA -> Registro.BANDERITA.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, frente);
            default -> Registro.FIGURA.get().defaultBlockState().setValue(Figura.FORMA, b.forma)
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, frente);
        };
        if (!libre(level, donde) || !nuevo.canSurvive(level, donde)) {
            return null;
        }
        level.setBlock(donde, nuevo, 3);
        return donde;
    }

    private static boolean libre(Level level, BlockPos pos) {
        return level.getBlockState(pos).canBeReplaced() && level.getFluidState(pos).isEmpty();
    }

    /** El agua de la cubeta: como una ola, deshace los castillos y borra los dibujos alrededor de donde cae. */
    public static int ola(ServerLevel level, BlockPos centro) {
        int n = 0;
        for (BlockPos q : BlockPos.betweenClosed(centro.offset(-1, -1, -1), centro.offset(1, 2, 1))) {
            BlockState st = level.getBlockState(q);
            if (st.getBlock() instanceof Pieza || st.getBlock() instanceof Banderita || st.getBlock() instanceof Porton) {
                Pieza.derrumbar(level, q.immutable());
                if (level.getBlockState(q).getBlock() instanceof Banderita) {
                    level.destroyBlock(q, false);
                }
                n++;
            } else if (st.getBlock() instanceof ArenaDibujada) {
                level.setBlock(q, ArenaDibujada.arena(st), 3);
                n++;
            }
        }
        level.sendParticles(ParticleTypes.SPLASH, centro.getX() + 0.5, centro.getY() + 1.05, centro.getZ() + 0.5, 40, 0.9, 0.1, 0.9, 0.1);
        return n;
    }
}
