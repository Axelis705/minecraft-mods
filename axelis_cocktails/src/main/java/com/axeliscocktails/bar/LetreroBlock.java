package com.axeliscocktails.bar;

import net.minecraft.world.level.block.Block;

/** Letrero de neón "BAR" para la pared (da luz). */
public class LetreroBlock extends Orientado {
    public LetreroBlock(Properties props) {
        super(props, Block.box(0, 3, 14, 16, 13, 16));
    }
}
