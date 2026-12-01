package com.axeliscocktails.cultivo;

import com.axeliscocktails.Cocktails;
import com.axeliscocktails.bebida.Calidad;
import com.axeliscocktails.item.SemillaItem;
import com.axeliscocktails.registry.ModRegistry;
import com.axeliscocktails.registry.ModSounds;
import com.axeliscore.block.CoreBlock;
import com.axeliscore.data.PlayerStore;
import com.axeliscore.plat.Plat;
import com.axeliscore.ui.InfoBlock;
import com.axeliscore.ui.InfoCard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Vid (o lúpulo) en su espaldera. Crece de 0 a 7 (brote, hojas, flor, uva verde, madura). Si encima hay otra espaldera, al crecer sube
 * (hasta 3 de alto).
 * <ul>
 *     <li>Podarla con tijeras cuando ya tiene hojas (edad 3 a 6) mejora la uva (+1 de calidad).</li>
 *     <li>El polvo de hueso la apura, pero la uva sale peor (-1).</li>
 *     <li>Madura: clic derecho = vendimia con minijuego (la calidad depende de cortar en su punto). Con Shift se cosecha rápido (calidad
 *     baja). Después de cosechar regresa a la uva verde.</li>
 * </ul>
 */
public class VidBlock extends CoreBlock implements InfoBlock {
    public static final IntegerProperty EDAD = BlockStateProperties.AGE_7;
    public static final BooleanProperty PODADA = BooleanProperty.create("podada");
    public static final BooleanProperty FORZADA = BooleanProperty.create("forzada");
    public static final String KEY_VENDIMIA = Cocktails.MODID + ":vendimia";
    public final Cultivo cultivo;

    public VidBlock(Properties props, Cultivo cultivo) {
        super(props);
        this.cultivo = cultivo;
        registerDefaultState(stateDefinition.any().setValue(EDAD, 0).setValue(PODADA, false).setValue(FORZADA, false)
                .setValue(EspalderaBlock.EJE, Direction.Axis.X));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(EDAD, PODADA, FORZADA, EspalderaBlock.EJE);
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
        return s.getValue(EspalderaBlock.EJE) == Direction.Axis.X ? EspalderaBlock.FORMA_X : EspalderaBlock.FORMA_Z;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
        return Shapes.empty();
    }

    @Override
    public boolean canSurvive(BlockState s, LevelReader l, BlockPos p) {
        BlockState abajo = l.getBlockState(p.below());
        return abajo.getBlock() == this || SemillaItem.sueloVid(abajo);
    }

    /** Si se queda sin suelo (o sin la vid de abajo), vuelve a ser espaldera vacía. */
    @Override
    protected BlockState onNeighbor(BlockState state, Direction dir, BlockState neighbor, BlockGetter level, BlockPos pos, BlockPos neighborPos) {
        if (dir == Direction.DOWN && level instanceof LevelReader lr && !canSurvive(state, lr, pos)) {
            return ModRegistry.ESPALDERA.get().defaultBlockState().setValue(EspalderaBlock.EJE, state.getValue(EspalderaBlock.EJE));
        }
        return state;
    }

    @Override
    public boolean isRandomlyTicking(BlockState s) {
        return true;
    }

    @Override
    public void randomTick(BlockState s, ServerLevel level, BlockPos pos, RandomSource r) {
        int edad = s.getValue(EDAD);
        if (level.getRawBrightness(pos.above(), 0) < 9) {
            return;
        }
        if (edad < 7 && r.nextFloat() < cultivo.rapidez) {
            level.setBlock(pos, s.setValue(EDAD, edad + 1), 2);
        }
        // sube a la espaldera de arriba
        if (edad >= 4 && r.nextFloat() < 0.35F && level.getBlockState(pos.above()).getBlock() instanceof EspalderaBlock && altura(level, pos) < 3) {
            BlockState arriba = level.getBlockState(pos.above());
            level.setBlock(pos.above(), defaultBlockState().setValue(EspalderaBlock.EJE, arriba.getValue(EspalderaBlock.EJE)), 3);
        }
    }

    private int altura(Level l, BlockPos pos) {
        int n = 1;
        BlockPos p = pos.below();
        while (l.getBlockState(p).getBlock() == this && n < 8) {
            n++;
            p = p.below();
        }
        return n;
    }

    @Override
    protected InteractionResult onUse(BlockState s, Level level, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
        ItemStack st = p.getItemInHand(hand);
        int edad = s.getValue(EDAD);
        // podar
        if (st.is(Items.SHEARS) && edad >= 3 && edad < 7) {
            if (s.getValue(PODADA)) {
                if (!level.isClientSide()) {
                    Plat.msg(p, Component.translatable("axelis_cocktails.vid.ya_podada"), true);
                }
                return Plat.ok(level.isClientSide());
            }
            if (!level.isClientSide()) {
                level.setBlock(pos, s.setValue(PODADA, true), 3);
                level.playSound(null, pos, ModSounds.TIJERAS.get(), SoundSource.BLOCKS, 1F, 1F);
                ((ServerLevel) level).sendParticles(ParticleTypes.COMPOSTER, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 10, 0.3, 0.3, 0.3, 0.02);
                Plat.msg(p, Component.translatable("axelis_cocktails.vid.podada"), true);
                com.axeliscocktails.util.Util.gastar(st, p, hand);
            }
            return Plat.ok(level.isClientSide());
        }
        // polvo de hueso: crece, pero la uva sale peor
        if (st.is(Items.BONE_MEAL) && edad < 7) {
            if (!level.isClientSide()) {
                level.setBlock(pos, s.setValue(EDAD, Math.min(7, edad + 1 + level.getRandom().nextInt(2))).setValue(FORZADA, true), 3);
                level.levelEvent(1505, pos, 0);
                if (!p.getAbilities().instabuild) {
                    st.shrink(1);
                }
            }
            return Plat.ok(level.isClientSide());
        }
        if (edad < 7) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide() && p instanceof ServerPlayer sp) {
            if (sp.isShiftKeyDown() || !cultivo.conCalidad()) {
                cosechar(sp, (ServerLevel) level, pos, s, cultivo.conCalidad() ? 1 : 3, false);
            } else {
                // vendimia: el minijuego en el cliente; la zona es más ancha si se podó
                CompoundTag t = new CompoundTag();
                t.putInt("x", pos.getX());
                t.putInt("y", pos.getY());
                t.putInt("z", pos.getZ());
                t.putFloat("bien", s.getValue(PODADA) ? 0.24F : 0.18F);
                t.putFloat("perfecta", s.getValue(PODADA) ? 0.07F : 0.05F);
                t.putFloat("vel", s.getValue(FORZADA) ? 1.35F : 1.1F);
                t.putString("fruto", cultivo.fruto);
                t.putLong("n", level.getGameTime());
                PlayerStore.Sync.toPlayer(sp, KEY_VENDIMIA, t);
            }
        }
        return Plat.ok(level.isClientSide());
    }

    /** Cosecha: racimos con su calidad (las estrellas del minijuego, más 1 si se podó, menos 1 si se forzó) y regresa a uva verde. */
    public static void cosechar(ServerPlayer p, ServerLevel level, BlockPos pos, BlockState s, int estrellas, boolean juego) {
        if (!(s.getBlock() instanceof VidBlock v) || s.getValue(EDAD) < 7) {
            return;
        }
        int cal = estrellas + (s.getValue(PODADA) ? 1 : 0) - (s.getValue(FORZADA) ? 1 : 0);
        int n = 2 + level.getRandom().nextInt(2) + (juego && estrellas >= 4 ? 1 : 0);
        ItemStack fruto = ModRegistry.stack(v.cultivo.fruto);
        fruto.setCount(n);
        if (v.cultivo.conCalidad()) {
            Calidad.poner(fruto, Calidad.limitar(cal));
        }
        Block.popResource(level, pos, fruto);
        if (level.getRandom().nextFloat() < 0.25F) {
            Block.popResource(level, pos, ModRegistry.stack(v.cultivo.semilla));
        }
        level.setBlock(pos, s.setValue(EDAD, 5).setValue(PODADA, false).setValue(FORZADA, false), 3);
        level.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 1F, 0.9F + level.getRandom().nextFloat() * 0.2F);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0);
        com.axeliscocktails.Logros.evento(p, "vendimia");
    }

    @Override
    public void axInfo(Level level, BlockPos pos, BlockState s, InfoCard card, boolean detail) {
        int edad = s.getValue(EDAD);
        card.icon(ModRegistry.stack(cultivo.fruto));
        card.bar(Component.translatable("axelis_cocktails.info.crecimiento"), edad / 7F, 0xFF7FD36A, edad >= 7
                ? Component.translatable("axelis_cocktails.info.madura").getString() : Math.round(edad / 7F * 100) + "%");
        card.text(Component.translatable("axelis_cocktails.vid.etapa." + Math.min(edad, 7)));
        if (cultivo.conCalidad()) {
            if (s.getValue(PODADA)) {
                card.text(Component.translatable("axelis_cocktails.vid.podada_info"), 0xFF8EE08A);
            } else if (edad >= 3 && edad < 7) {
                card.hint(Component.translatable("axelis_cocktails.vid.podar_pista"));
            }
            if (s.getValue(FORZADA)) {
                card.text(Component.translatable("axelis_cocktails.vid.forzada_info"), 0xFFE0A060);
            }
            if (edad >= 7) {
                card.hint(Component.translatable("axelis_cocktails.vid.vendimia_pista"));
            }
        } else if (edad >= 7) {
            card.hint(Component.translatable("axelis_cocktails.info.cosechar"));
        }
    }
}
