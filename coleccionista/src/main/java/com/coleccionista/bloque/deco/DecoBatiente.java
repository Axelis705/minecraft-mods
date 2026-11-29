package com.coleccionista.bloque.deco;

import com.coleccionista.registry.ModRegistry;
import net.minecraft.world.level.Level;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * La puerta de los cuartos del hotel (29-nov-2026): una puerta de madera de dos bloques que se abre con la mano como cualquier puerta de
 * Minecraft (misma forma, mismo choque), pero se ve como las nuestras: la hoja gira despacito sobre su bisagra (la dibuja
 * {@code BatienteRenderer}) y suena suave (la perilla, el pestillo y el golpe del marco; nada de rechinidos).
 */
public class DecoBatiente extends DoorBlock implements EntityBlock {
    /** Madera, se abre con la mano, y los sonidos nuevos de las puertas de los cuartos. */
    public static final BlockSetType CUARTO = BlockSetType.register(new BlockSetType("coleccionista_cuarto", true, SoundType.WOOD,
            ModRegistry.CUARTO_CIERRA, ModRegistry.CUARTO_ABRE, ModRegistry.CUARTO_CIERRA, ModRegistry.CUARTO_ABRE,
            net.minecraft.sounds.SoundEvents.WOODEN_PRESSURE_PLATE_CLICK_OFF, net.minecraft.sounds.SoundEvents.WOODEN_PRESSURE_PLATE_CLICK_ON,
            net.minecraft.sounds.SoundEvents.WOODEN_BUTTON_CLICK_OFF, net.minecraft.sounds.SoundEvents.WOODEN_BUTTON_CLICK_ON));

    public DecoBatiente(BlockBehaviour.Properties p) {
        super(p, CUARTO);
    }

    /** La mitad de abajo la dibuja su animación (las dos mitades juntas); la de arriba no se dibuja sola. */
    @Override
    @SuppressWarnings("deprecation")
    public RenderShape getRenderShape(BlockState s) {
        return s.getValue(HALF) == DoubleBlockHalf.LOWER ? RenderShape.ENTITYBLOCK_ANIMATED : RenderShape.INVISIBLE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
        return s.getValue(HALF) == DoubleBlockHalf.LOWER ? new BatienteBE(p, s) : null;
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
        return l.isClientSide && t == Deco.BATIENTE_BE ? (lv, p, st, be) -> ((BatienteBE) be).tickCliente(st) : null;
    }
}
