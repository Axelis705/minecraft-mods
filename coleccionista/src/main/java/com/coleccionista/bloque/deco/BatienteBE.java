package com.coleccionista.bloque.deco;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Lo que lleva la puerta de cuarto para girar: qué tan abierta va (solo en el cliente, no se guarda). El estado del bloque lo cambia quien
 * la abre (o el juego); aquí la hoja lo alcanza en un tercio de segundo, más rápido al principio y frenando al final.
 */
public class BatienteBE extends BlockEntity {
    /** Lo que avanza por tick (1 = abierta del todo). */
    public static final float VEL = 1F / 7F;
    float prog, antes;
    private boolean listo;

    public BatienteBE(BlockPos p, BlockState s) {
        super(Deco.BATIENTE_BE, p, s);
    }

    /** 0 cerrada, 1 abierta (sin suavizar). */
    public float avance(float pt) {
        return antes + (prog - antes) * pt;
    }

    void tickCliente(BlockState s) {
        float meta = s.getValue(DoorBlock.OPEN) ? 1F : 0F;
        antes = prog;
        if (!listo) {
            // recién cargada: ya está donde debe (sin animación)
            prog = antes = meta;
            listo = true;
            return;
        }
        prog = meta > prog ? Math.min(meta, prog + VEL) : Math.max(meta, prog - VEL);
    }

    /** Dos bloques de alto; al girar, la hoja pasa por el bloque de al lado. */
    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition.offset(-1, 0, -1), worldPosition.offset(2, 2, 2));
    }
}
