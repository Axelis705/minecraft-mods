package com.spiritlings.bloque;

import com.axeliscore.block.CoreBlock;
import com.axeliscore.combat.Combate;
import com.axeliscore.fx.Efectos;
import com.axeliscore.plat.Plat;
import com.spiritlings.Spiritlings;
import com.spiritlings.espiritu.Elemento;
import com.spiritlings.espiritu.Espiritus;
import com.spiritlings.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * La maceta de espíritu: aquí se <b>cultiva</b> al espiritín. Se le planta una semilla de espíritu y <b>la semilla decide al azar
 * quién será</b> (uno que su dueño todavía no tenga; el secreto sale poco). Desde el principio pide con su globito lo que
 * necesita (lava y cosas de fuego para Brasa, agua para Gota, polvo de hueso para Brote, hielo o nieve para Soplo, polvo de piedra
 * luminosa para Lucero) y hay que regarla tres veces con eso. Cada riego la hace crecer una etapa: brote,
 * capullo chico, capullo grande y, al final, abre los ojos: con un clic nace y se va contigo.
 * <p>Todo se guarda en el estado del bloque ({@link #ETAPA}, {@link #ELEMENTO}, {@link #SED}, {@link #FACING}); el tiempo de cada
 * etapa lo lleva un tick programado. Cuando tiene sed le sale encima un globito con el dibujo de lo que pide.
 */
public class MacetaBlock extends CoreBlock {
    /** 0 vacía · 1 brote · 2 capullo chico · 3 capullo grande · 4 listo para nacer. */
    public static final IntegerProperty ETAPA = IntegerProperty.create("etapa", 0, 4);
    /** 0 todavía no se sabe · 1 a 6 el elemento (su número de {@link Elemento} más uno). */
    public static final IntegerProperty ELEMENTO = IntegerProperty.create("elemento", 0, 6);
    /** ¿Está pidiendo que la rieguen? (si no, está creciendo sola, o vacía, o lista) */
    public static final BooleanProperty SED = BooleanProperty.create("sed");
    public static final Property<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

    private static final VoxelShape VACIA = Shapes.or(Block.box(4, 0, 4, 12, 6, 12), Block.box(3, 6, 3, 13, 8, 13));
    private static final VoxelShape CHICA = Shapes.or(VACIA, Block.box(5.5, 8, 5.5, 10.5, 13.5, 10.5));
    private static final VoxelShape GRANDE = Shapes.or(VACIA, Block.box(4.5, 8, 4.5, 11.5, 15, 11.5));

    /** (Para las pruebas) Cuántas veces se plantó, se regó, creció una etapa y nació alguien de una maceta. */
    public static int plantadas, riegos, crecidas, nacidos;
    /** (Pruebas: /spiritlings maceta forzar) Lo que saldrá en la siguiente semilla que se plante, en vez del azar. */
    public static Elemento forzar;
    /** Macetas que se están abriendo ahora mismo (alguien está naciendo: no se les puede volver a dar clic). */
    public static final java.util.Set<BlockPos> ABRIENDO = new java.util.HashSet<>();

    public MacetaBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(ETAPA, 0).setValue(ELEMENTO, 0).setValue(SED, false).setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(ETAPA, ELEMENTO, SED, FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        // la carita mira a quien la puso
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState st, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        int e = st.getValue(ETAPA);
        return e >= 3 ? GRANDE : e == 2 ? CHICA : VACIA;
    }

    /** El elemento de lo que crece ahí (null si está vacía o todavía no se sabe). */
    public static Elemento elemento(BlockState st) {
        int n = st.getValue(ELEMENTO);
        return n <= 0 ? null : Elemento.values()[n - 1];
    }

    /** La luz que da: nada vacía, un poquito creciendo, bastante cuando ya está lista. */
    public static int luz(BlockState st) {
        int e = st.getValue(ETAPA);
        return e == 4 ? 12 : e >= 2 && st.getValue(ELEMENTO) > 0 ? 3 + e : 0;
    }

    @Override
    protected InteractionResult onUse(BlockState st, Level level, BlockPos pos, Player quien, InteractionHand mano, BlockHitResult hit) {
        if (mano != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (!(quien instanceof ServerPlayer p) || !(level instanceof ServerLevel sl)) {
            return Plat.ok(true);
        }
        ItemStack enMano = p.getItemInHand(mano);
        int etapa = st.getValue(ETAPA);
        Elemento e = elemento(st);
        Vec3 arriba = Vec3.atCenterOf(pos).add(0, 0.35, 0);
        if (etapa == 0) {
            // vacía: se le planta la semilla
            if (enMano.getItem() == ModRegistry.SEMILLA.get()) {
                // la semilla decide quién será (uno que todavía no tengas)
                Elemento sale = forzar != null ? forzar : Espiritus.azar(p, sl.getRandom());
                forzar = null;
                if (sale == null) {
                    Plat.msg(p, Component.translatable("spiritlings.maceta.todos"), true);
                    return Plat.ok(false);
                }
                if (!p.isCreative()) {
                    enMano.shrink(1);
                }
                sl.setBlock(pos, st.setValue(ETAPA, 1).setValue(ELEMENTO, sale.ordinal() + 1).setValue(SED, true), 3);
                Combate.sonido(sl, arriba, "minecraft:item.crop.plant", 1F, 1.1F);
                Combate.sonido(sl, arriba, "minecraft:block.amethyst_block.chime", 0.7F, 1.4F);
                Efectos.lanzar(sl, Spiritlings.MODID + ":nivel", arriba, new Vec3(0, 1, 0), 0.5F);
                plantadas++;
                Espiritus.logro(p, "maceta");
                Plat.msg(p, Component.translatable("spiritlings.maceta.plantada", Component.translatable("spiritlings.maceta.pide." + sale.id)), true);
            } else {
                Plat.msg(p, Component.translatable("spiritlings.maceta.vacia"), true);
            }
            return Plat.ok(false);
        }
        if (etapa == 4) {
            // lista: nace y se va con quien la toca (puede ser otro de un elemento que ya tienes)
            if (e == null) {
                return Plat.ok(false);
            }
            if (Espiritus.lista(p).size() >= Espiritus.MAX) {
                Plat.msg(p, Component.translatable("spiritlings.maceta.todos"), true);
                return Plat.ok(false);
            }
            if (ABRIENDO.contains(pos)) {
                return Plat.ok(false);
            }
            com.spiritlings.espiritu.Espiritin fuera = Espiritus.afuera(p);
            if (fuera != null && fuera.naciendo()) {
                // otro está saliendo ahora mismo de su maceta: primero que termine de nacer
                Plat.msg(p, Component.translatable("spiritlings.maceta.espera"), true);
                return Plat.ok(false);
            }
            // nace en dos tiempos: la maceta se carga de luz y luego se abre (la vacía el espiritín cuando sale)
            if (Espiritus.nacer(p, e, arriba.add(0, 0.25, 0), pos.immutable())) {
                ABRIENDO.add(pos.immutable());
                nacidos++;
            }
            return Plat.ok(false);
        }
        if (!st.getValue(SED)) {
            // está creciendo: una caricia y a esperar
            Plat.msg(p, Component.translatable("spiritlings.maceta.creciendo"), true);
            if (e != null) {
                Efectos.lanzar(sl, Spiritlings.MODID + ":aura_" + e.id, arriba, new Vec3(0, 1, 0), 0.8F);
            }
            Combate.sonido(sl, arriba, Spiritlings.MODID + ":voz", 0.5F, 1.6F);
            return Plat.ok(false);
        }
        // tiene sed: ¿lo que traes le sirve?
        Elemento de = Elemento.deRiego(Plat.itemId(enMano.getItem()));
        if (enMano.isEmpty() || de == null) {
            Plat.msg(p, Component.translatable(e == null ? "spiritlings.maceta.pide.nada" : "spiritlings.maceta.pide." + e.id), true);
            return Plat.ok(false);
        }
        if (e != null && de != e) {
            // no es lo suyo: dice que no
            Plat.msg(p, Component.translatable("spiritlings.maceta.pide." + e.id), true);
            Combate.sonido(sl, arriba, "minecraft:entity.villager.no", 0.5F, 1.8F);
            return Plat.ok(false);
        }
        gastar(p, mano, enMano);
        regar(sl, pos, st, de);
        return Plat.ok(false);
    }

    /** Gasta lo que se usó para regar (una cubeta llena deja la cubeta vacía). En creativo no se gasta nada. */
    private static void gastar(ServerPlayer p, InteractionHand mano, ItemStack enMano) {
        if (p.isCreative()) {
            return;
        }
        boolean cubeta = Plat.itemId(enMano.getItem()).endsWith("_bucket");
        enMano.shrink(1);
        if (cubeta) {
            ItemStack vacia = new ItemStack(Plat.item("minecraft:bucket"));
            if (enMano.isEmpty()) {
                p.setItemInHand(mano, vacia);
            } else {
                Plat.give(p, vacia);
            }
        }
    }

    /** La riegan con lo de ese elemento: deja de tener sed y empieza a crecer (un tick programado la pasa a la etapa que sigue). */
    public static void regar(ServerLevel sl, BlockPos pos, BlockState st, Elemento e) {
        sl.setBlock(pos, st.setValue(ELEMENTO, e.ordinal() + 1).setValue(SED, false), 3);
        sl.scheduleTick(pos, st.getBlock(), Espiritus.ticksPorEtapa());
        Vec3 arriba = Vec3.atCenterOf(pos).add(0, 0.35, 0);
        Efectos.lanzar(sl, Spiritlings.MODID + ":llamar_" + e.id, arriba, new Vec3(0, 1, 0), 0.9F);
        Combate.sonido(sl, arriba, switch (e) {
            case FUEGO -> "minecraft:item.bucket.empty_lava";
            case AGUA -> "minecraft:item.bucket.empty";
            case TIERRA -> "minecraft:item.bone_meal.use";
            case AIRE -> "minecraft:block.snow.place";
            case LUZ -> "minecraft:block.amethyst_block.chime";
            default -> "minecraft:block.sculk.place";
        }, 1F, 1F);
        Combate.sonido(sl, arriba, Spiritlings.MODID + ":voz", 0.7F, 1.5F);
        riegos++;
    }

    /** Terminó de crecer esta etapa: pasa a la que sigue (y vuelve a tener sed, salvo que ya esté lista). */
    public static void crecer(ServerLevel sl, BlockPos pos, BlockState st) {
        int etapa = st.getValue(ETAPA);
        Elemento e = elemento(st);
        if (etapa < 1 || etapa > 3 || e == null || st.getValue(SED)) {
            return;
        }
        boolean lista = etapa + 1 == 4;
        sl.setBlock(pos, st.setValue(ETAPA, etapa + 1).setValue(SED, !lista), 3);
        Vec3 arriba = Vec3.atCenterOf(pos).add(0, 0.5, 0);
        Efectos.lanzar(sl, Spiritlings.MODID + (lista ? ":nacer_" : ":llamar_") + e.id, arriba, new Vec3(0, 1, 0), lista ? 0.6F : 1.1F);
        Combate.sonido(sl, arriba, "minecraft:block.amethyst_cluster.place", 1F, 0.8F + etapa * 0.2F);
        if (lista) {
            Combate.sonido(sl, arriba, Spiritlings.MODID + ":nivel", 1F, 1F);
        }
        crecidas++;
    }

    @Override
    public void tick(BlockState st, ServerLevel level, BlockPos pos, RandomSource random) {
        crecer(level, pos, st);
    }

    @Override
    public void randomTick(BlockState st, ServerLevel level, BlockPos pos, RandomSource random) {
        // la lluvia riega sola a la de agua
        if (st.getValue(SED) && elemento(st) == Elemento.AGUA && level.isRainingAt(pos.above())) {
            regar(level, pos, st, Elemento.AGUA);
        }
    }

    @Override
    protected void onPlayerBreak(Level level, BlockPos pos, BlockState st, Player quien) {
        // si tenía algo creciendo, la semilla no se pierde
        if (!level.isClientSide() && st.getValue(ETAPA) >= 1 && !quien.isCreative()) {
            Block.popResource(level, pos, new ItemStack(ModRegistry.SEMILLA.get()));
        }
    }

    /** (Cliente) Lo que crece tiene vida: chispitas de su elemento mientras crece, más cuando ya está lista. */
    @Override
    public void animateTick(BlockState st, Level level, BlockPos pos, RandomSource r) {
        int etapa = st.getValue(ETAPA);
        Elemento e = elemento(st);
        if (etapa == 0 || e == null) {
            return;
        }
        boolean sed = st.getValue(SED);
        if (r.nextInt(sed ? 6 : etapa == 4 ? 1 : 3) != 0) {
            return;
        }
        ParticleOptions p = switch (e) {
            case FUEGO -> ParticleTypes.FLAME;
            case AGUA -> ParticleTypes.SPLASH;
            case TIERRA -> ParticleTypes.HAPPY_VILLAGER;
            case AIRE -> ParticleTypes.SNOWFLAKE;
            case LUZ -> ParticleTypes.END_ROD;
            default -> ParticleTypes.PORTAL;
        };
        double alto = etapa >= 3 ? 0.95 : etapa == 2 ? 0.85 : 0.75;
        level.addParticle(p, pos.getX() + 0.5 + (r.nextDouble() - 0.5) * 0.5, pos.getY() + alto + r.nextDouble() * 0.2,
                pos.getZ() + 0.5 + (r.nextDouble() - 0.5) * 0.5, 0, e == Elemento.SOMBRA ? -0.2 : 0.02, 0);
    }
}
