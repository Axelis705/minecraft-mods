package com.diadeplaya.bloque;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

import java.util.Locale;

/**
 * La raya que deja el palo en la arena. Nunca se pone en el mundo: solo se dibuja con entidades de bloque muy delgadas encima de la
 * arena (así se ve igual en todas las versiones sin código de dibujo propio).
 */
public class Surco extends Block {
    public enum Tipo implements StringRepresentable {
        ARENA, MOJADA, ROJA, ROJA_MOJADA;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final EnumProperty<Tipo> TIPO = EnumProperty.create("tipo", Tipo.class);

    public Surco(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(TIPO, Tipo.ARENA));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(TIPO);
    }
}
