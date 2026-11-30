package com.coleccionista.bloque.deco;

import com.coleccionista.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;

/**
 * La puerta de los cuartos del hotel (29-nov-2026): una puerta de madera de dos bloques que se abre con la mano como cualquier puerta de
 * Minecraft (misma forma, mismo choque), pero se ve como las nuestras: la hoja gira despacito sobre su bisagra (la dibuja
 * {@code BatienteRenderer}) y suena suave (la perilla, el pestillo y el golpe del marco; nada de rechinidos).
 * <p>
 * Rendimiento (30-nov-2026, el hotel tiene unas 800): quieta se dibuja como un bloque normal (va en el dibujo del chunk: no cuesta nada
 * por cuadro); solo mientras gira ({@link #ANIMA}, unos 9 ticks) la dibuja su animación.
 */
public class DecoBatiente extends DoorBlock implements EntityBlock {
    /** Madera, se abre con la mano, y los sonidos nuevos de las puertas de los cuartos. */
    public static final BlockSetType CUARTO = BlockSetType.register(new BlockSetType("coleccionista_cuarto", true, SoundType.WOOD,
            ModRegistry.CUARTO_CIERRA, ModRegistry.CUARTO_ABRE, ModRegistry.CUARTO_CIERRA, ModRegistry.CUARTO_ABRE,
            net.minecraft.sounds.SoundEvents.WOODEN_PRESSURE_PLATE_CLICK_OFF, net.minecraft.sounds.SoundEvents.WOODEN_PRESSURE_PLATE_CLICK_ON,
            net.minecraft.sounds.SoundEvents.WOODEN_BUTTON_CLICK_OFF, net.minecraft.sounds.SoundEvents.WOODEN_BUTTON_CLICK_ON));
    /** Está girando: mientras, la dibuja la animación (y no el modelo quieto). */
    public static final BooleanProperty ANIMA = BooleanProperty.create("anima");
    /** Cuánto dura la animación en el servidor (ticks; la hoja tarda 7). */
    public static final int TICKS_ANIMA = 9;

    public DecoBatiente(BlockBehaviour.Properties p) {
        super(p, CUARTO);
        registerDefaultState(defaultBlockState().setValue(ANIMA, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(ANIMA);
    }

    @Override
    @SuppressWarnings("deprecation")
    public RenderShape getRenderShape(BlockState s) {
        if (!s.getValue(ANIMA)) {
            return RenderShape.MODEL;
        }
        return s.getValue(HALF) == DoubleBlockHalf.LOWER ? RenderShape.ENTITYBLOCK_ANIMATED : RenderShape.INVISIBLE;
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult hit) {
        InteractionResult r = super.use(s, l, p, pl, h, hit);
        if (r.consumesAction() && !l.isClientSide) {
            animar(l, p);
        }
        return r;
    }

    @Override
    public void setOpen(Entity e, Level l, BlockState s, BlockPos p, boolean abrir) {
        boolean antes = s.is(this) && s.getValue(OPEN);
        super.setOpen(e, l, s, p, abrir);
        if (!l.isClientSide && antes != abrir) {
            animar(l, p);
        }
    }

    /** Las dos mitades a "girando" y, en unos ticks, de vuelta a quietas (ya en su lugar). */
    private void animar(Level l, BlockPos p) {
        BlockState s = l.getBlockState(p);
        if (!s.is(this)) {
            return;
        }
        BlockPos abajo = s.getValue(HALF) == DoubleBlockHalf.LOWER ? p : p.below();
        for (BlockPos q : new BlockPos[] {abajo, abajo.above()}) {
            BlockState e = l.getBlockState(q);
            if (e.is(this) && !e.getValue(ANIMA)) {
                l.setBlock(q, e.setValue(ANIMA, true), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
        l.scheduleTick(abajo, this, TICKS_ANIMA);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void tick(BlockState s, ServerLevel l, BlockPos p, RandomSource r) {
        for (BlockPos q : new BlockPos[] {p, p.above()}) {
            BlockState e = l.getBlockState(q);
            if (e.is(this) && e.getValue(ANIMA)) {
                l.setBlock(q, e.setValue(ANIMA, false), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
        return s.getValue(HALF) == DoubleBlockHalf.LOWER ? new BatienteBE(p, s) : null;
    }

    /** Solo late (en el cliente) mientras gira: quietas, las 800 puertas no hacen nada. */
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
        return l.isClientSide && s.getValue(ANIMA) && t == Deco.BATIENTE_BE ? (lv, p, st, be) -> ((BatienteBE) be).tickCliente(st) : null;
    }
}
