package com.axeliscocktails.bar;

import com.axeliscocktails.registry.ModRegistry;
import com.axeliscore.block.CoreBlockEntity;
import com.axeliscore.plat.Ser;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** Las tres botellas del estante (de izquierda a derecha, viéndolo de frente). */
public class EstanteBE extends CoreBlockEntity {
    public final ItemStack[] botellas = {ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY};

    public EstanteBE(BlockPos pos, BlockState state) {
        super(ModRegistry.ESTANTE_BE.get(), pos, state);
    }

    @Override
    protected void writeData(CompoundTag tag) {
        for (int i = 0; i < 3; i++) {
            if (!botellas[i].isEmpty()) {
                tag.put("b" + i, Ser.item(botellas[i]));
            }
        }
    }

    @Override
    protected void readData(CompoundTag tag) {
        for (int i = 0; i < 3; i++) {
            botellas[i] = tag.contains("b" + i) ? Ser.item(tag.get("b" + i)) : ItemStack.EMPTY;
        }
    }
}
