package com.axeliscocktails.bar;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;

/** Barra de bar (roble, roble oscuro o mármol): mueble alto con cubierta que sobresale; encima se ponen botellas y copas. */
public class BarraBlock extends Orientado {
    public BarraBlock(Properties props) {
        super(props, Shapes.or(Block.box(0, 0, 2, 16, 14, 16), Block.box(0, 14, 0, 16, 16, 16)));
    }
}
