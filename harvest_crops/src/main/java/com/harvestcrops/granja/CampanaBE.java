package com.harvestcrops.granja;

import com.axeliscore.block.CoreBlockEntity;
import com.axeliscore.plat.Nbt;
import com.harvestcrops.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;

/** La campana por dentro: cuándo la tocaron (para que se mueva) y qué tan fuerte. */
public class CampanaBE extends CoreBlockEntity {
    /** Tiempo del mundo en que la tocaron (-1 = nunca) y la fuerza (0 apenas, 1 normal, 2 fuerte: empieza la oleada). */
    public long toque = -1;
    public int fuerza = 1;

    public CampanaBE(BlockPos pos, BlockState state) {
        super(ModRegistry.CAMPANA_BE.get(), pos, state);
    }

    public void tocar(int f) {
        if (level != null) {
            toque = level.getGameTime();
            fuerza = f;
            changed();
        }
    }

    @Override
    protected void writeData(CompoundTag tag) {
        tag.putLong("toque", toque);
        tag.putInt("fuerza", fuerza);
    }

    @Override
    protected void readData(CompoundTag tag) {
        toque = Nbt.has(tag, "toque") ? Nbt.l(tag, "toque") : -1;
        fuerza = Nbt.i(tag, "fuerza");
    }
}
