package com.axeliscocktails.bar;

import com.axeliscocktails.registry.ModRegistry;
import com.axeliscore.block.CoreBlockEntity;
import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.Ser;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** Lo que está puesto encima de una mesa (una botella o una copa) y hacia dónde mira. */
public class PuestoBE extends CoreBlockEntity {
    public ItemStack objeto = ItemStack.EMPTY;
    public float giro;

    public PuestoBE(BlockPos pos, BlockState state) {
        super(ModRegistry.PUESTO_BE.get(), pos, state);
    }

    @Override
    protected void writeData(CompoundTag tag) {
        if (!objeto.isEmpty()) {
            tag.put("objeto", Ser.item(objeto));
        }
        tag.putFloat("giro", giro);
    }

    @Override
    protected void readData(CompoundTag tag) {
        objeto = tag.contains("objeto") ? Ser.item(tag.get("objeto")) : ItemStack.EMPTY;
        giro = Nbt.f(tag, "giro");
    }
}
