package com.axeliscore.cofre;

import com.axeliscore.AxelisCore;
import com.axeliscore.block.CoreBlock;
import com.axeliscore.plat.Plat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * El cofre reforzado (Core 2.0, API 20): un cofre normal al que se le puso una placa ({@link PlacaItem}). Guarda más según el metal
 * de la placa, se abre aunque tenga un bloque encima y, si es doble, sus dos mitades se abren como un solo cofre. No tiene objeto
 * propio: nace de un cofre normal y, al romperlo, suelta lo que guarda, el cofre y la placa.
 */
public class CofreReforzadoBlock extends CoreBlock implements EntityBlock {
    //#if MC >= 1.21.2
    //$$ public static final EnumProperty<Direction> FRENTE = BlockStateProperties.HORIZONTAL_FACING;
    //#else
    public static final DirectionProperty FRENTE = BlockStateProperties.HORIZONTAL_FACING;
    //#endif
    public static final EnumProperty<ChestType> TIPO = BlockStateProperties.CHEST_TYPE;
    public static final BooleanProperty CON_AGUA = BlockStateProperties.WATERLOGGED;
    /** El metal de la placa: 1 hierro, 2 oro, 3 diamante, 4 netherita. */
    public static final IntegerProperty NIVEL = IntegerProperty.create("nivel", 1, 4);
    public static final int NIVELES = 4;
    /** Filas de 9 espacios de cada mitad según su placa (un cofre normal tiene 3). */
    private static final int[] FILAS = {3, 4, 5, 6, 8};
    /** Las filas que caben en la ventana de cofres de Minecraft. */
    public static final int FILAS_VENTANA = 6;
    private static final VoxelShape FORMA = Block.box(1, 0, 1, 15, 14, 15);

    public CofreReforzadoBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FRENTE, Direction.NORTH).setValue(TIPO, ChestType.SINGLE).setValue(CON_AGUA, false)
                .setValue(NIVEL, 1));
    }

    /** Filas de una mitad con una placa de ese nivel (0 = cofre normal). */
    public static int filas(int nivel) {
        return FILAS[Math.max(0, Math.min(NIVELES, nivel))];
    }

    public static int filas(BlockState st) {
        return filas(st.hasProperty(NIVEL) ? st.getValue(NIVEL) : 0);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FRENTE, TIPO, CON_AGUA, NIVEL);
    }

    @Override
    public VoxelShape getShape(BlockState st, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return FORMA;
    }

    @Override
    public FluidState getFluidState(BlockState st) {
        return st.getValue(CON_AGUA) ? Fluids.WATER.getSource(false) : super.getFluidState(st);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState st) {
        return new CofreReforzadoBE(pos, st);
    }

    /** Hacia dónde está la otra mitad de un cofre doble (igual que en los cofres de Minecraft). */
    public static Direction haciaLaOtra(BlockState st) {
        Direction f = st.getValue(FRENTE);
        return st.getValue(TIPO) == ChestType.LEFT ? f.getClockWise() : f.getCounterClockWise();
    }

    /** La otra mitad, si este es un cofre doble bien formado; si no, null. */
    public static BlockPos otra(BlockGetter level, BlockPos pos, BlockState st) {
        if (!(st.getBlock() instanceof CofreReforzadoBlock) || st.getValue(TIPO) == ChestType.SINGLE) {
            return null;
        }
        BlockPos q = pos.relative(haciaLaOtra(st));
        BlockState o = level.getBlockState(q);
        boolean pareja = o.getBlock() == st.getBlock() && o.getValue(FRENTE) == st.getValue(FRENTE) && o.getValue(NIVEL).equals(st.getValue(NIVEL))
                && o.getValue(TIPO) == st.getValue(TIPO).getOpposite();
        return pareja ? q : null;
    }

    /** El contenedor completo de este cofre: el suyo, o el de las dos mitades si es doble (primero la mitad derecha, como en Minecraft). */
    public static Contenedor contenedor(BlockGetter level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof CofreReforzadoBE yo)) {
            return null;
        }
        BlockState st = yo.getBlockState();
        BlockPos q = otra(level, pos, st);
        if (q != null && level.getBlockEntity(q) instanceof CofreReforzadoBE ella) {
            return st.getValue(TIPO) == ChestType.RIGHT ? new Doble(yo, ella) : new Doble(ella, yo);
        }
        return yo;
    }

    @Override
    protected InteractionResult onUse(BlockState st, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp) {
            abrir(sp, level, pos);
        }
        return Plat.ok(level.isClientSide());
    }

    /** Le abre el cofre a un jugador con la ventana de cofres de Minecraft (si tiene más filas de las que caben, recorrible). */
    public static void abrir(ServerPlayer p, Level level, BlockPos pos) {
        Contenedor base = contenedor(level, pos);
        if (base == null) {
            return;
        }
        int total = base.getContainerSize() / 9, vista = Math.max(1, Math.min(FILAS_VENTANA, total));
        Ventana v = new Ventana(base, vista);
        MenuType<ChestMenu> tipo = switch (vista) {
            case 1 -> MenuType.GENERIC_9x1;
            case 2 -> MenuType.GENERIC_9x2;
            case 3 -> MenuType.GENERIC_9x3;
            case 4 -> MenuType.GENERIC_9x4;
            case 5 -> MenuType.GENERIC_9x5;
            default -> MenuType.GENERIC_9x6;
        };
        p.openMenu(new SimpleMenuProvider((id, inv, q) -> new ChestMenu(tipo, id, inv, v, vista), titulo(level, pos, base instanceof Doble)));
        Cofres.avisarVentana(p);
    }

    private static Component titulo(Level level, BlockPos pos, boolean doble) {
        if (level.getBlockEntity(pos) instanceof CofreReforzadoBE be) {
            if (be.nombre != null) {
                return be.nombre;
            }
            int n = be.getBlockState().getValue(NIVEL);
            return Component.translatable("block." + AxelisCore.MODID + ".cofre_reforzado." + n + (doble ? ".doble" : ""));
        }
        return Component.translatable("block." + AxelisCore.MODID + ".cofre_reforzado");
    }

    /** Si la otra mitad ya no está (la rompieron), esta vuelve a ser un cofre sencillo. */
    @Override
    protected BlockState onNeighbor(BlockState st, Direction dir, BlockState vecino, BlockGetter level, BlockPos pos, BlockPos posVecino) {
        if (st.getValue(TIPO) != ChestType.SINGLE && dir == haciaLaOtra(st)) {
            boolean pareja = vecino.getBlock() == this && vecino.getValue(FRENTE) == st.getValue(FRENTE) && vecino.getValue(NIVEL).equals(st.getValue(NIVEL))
                    && vecino.getValue(TIPO) == st.getValue(TIPO).getOpposite();
            if (!pareja) {
                return st.setValue(TIPO, ChestType.SINGLE);
            }
        }
        return st;
    }

    /** En creativo no cae ni el cofre ni la placa (lo que guarda, sí). */
    @Override
    protected void onPlayerBreak(Level level, BlockPos pos, BlockState st, Player player) {
        if (player.getAbilities().instabuild && level.getBlockEntity(pos) instanceof CofreReforzadoBE be) {
            be.sinPiezas = true;
        }
    }

    //#if MC < 1.21.5
    /** Al quitar el bloque (romperlo, una explosión...): cae lo que guarda, el cofre y la placa. Desde 1.21.5 lo avisa {@link CofreReforzadoBE}. */
    @Override
    public void onRemove(BlockState st, Level level, BlockPos pos, BlockState nuevo, boolean moviendo) {
        if (!st.is(nuevo.getBlock()) && level.getBlockEntity(pos) instanceof CofreReforzadoBE be) {
            be.soltar(level, pos, st);
        }
        super.onRemove(st, level, pos, nuevo, moviendo);
    }
    //#endif
}
