package com.axeliscocktails.proceso;

import com.axeliscocktails.registry.ModRegistry;
import com.axeliscore.block.CoreBlockEntity;
import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.Ser;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * El barril: lo que tiene adentro (botellas e ingredientes), si tiene agua, si está cerrado (desde cuándo y haciendo qué) y lo que salió
 * (para sacar con botellas vacías).
 */
public class BarrilBE extends CoreBlockEntity {
    public static final int LUGARES = 9;
    public final List<ItemStack> dentro = new ArrayList<>();
    public boolean agua;
    public boolean cerrado;
    public long desde;
    public String proceso = "";
    public String producto = "";
    public int unidades;
    public int calidad;

    public BarrilBE(BlockPos pos, BlockState state) {
        super(ModRegistry.BARRIL_BE.get(), pos, state);
    }

    @Override
    protected void writeData(CompoundTag t) {
        ListTag l = new ListTag();
        for (ItemStack st : dentro) {
            if (!st.isEmpty()) {
                CompoundTag c = new CompoundTag();
                c.put("i", Ser.item(st));
                l.add(c);
            }
        }
        t.put("dentro", l);
        t.putBoolean("agua", agua);
        t.putBoolean("cerrado", cerrado);
        t.putLong("desde", desde);
        t.putString("proceso", proceso);
        t.putString("producto", producto);
        t.putInt("unidades", unidades);
        t.putInt("calidad", calidad);
    }

    @Override
    protected void readData(CompoundTag t) {
        dentro.clear();
        ListTag l = Nbt.list(t, "dentro");
        for (int i = 0; i < l.size(); i++) {
            CompoundTag c = Nbt.at(l, i);
            if (c.contains("i")) {
                ItemStack st = Ser.item(c.get("i"));
                if (!st.isEmpty()) {
                    dentro.add(st);
                }
            }
        }
        agua = Nbt.b(t, "agua");
        cerrado = Nbt.b(t, "cerrado");
        desde = Nbt.l(t, "desde");
        proceso = Nbt.s(t, "proceso");
        producto = Nbt.s(t, "producto");
        unidades = Nbt.i(t, "unidades");
        calidad = Nbt.i(t, "calidad");
    }
}
