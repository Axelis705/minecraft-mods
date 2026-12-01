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

/** El alambique: lo que se va a destilar (botellas y hierbas), lo que salió y cuándo se está destilando (para el humo y el goteo). */
public class AlambiqueBE extends CoreBlockEntity {
    public static final int LUGARES = 6;
    public final List<ItemStack> carga = new ArrayList<>();
    public String producto = "";
    public int unidades;
    public int calidad;
    /** Hasta cuándo se está destilando (tiempo del mundo). */
    public long destilandoHasta = -1;

    public AlambiqueBE(BlockPos pos, BlockState state) {
        super(ModRegistry.ALAMBIQUE_BE.get(), pos, state);
    }

    @Override
    protected void writeData(CompoundTag t) {
        ListTag l = new ListTag();
        for (ItemStack st : carga) {
            CompoundTag c = new CompoundTag();
            c.put("i", Ser.item(st));
            l.add(c);
        }
        t.put("carga", l);
        t.putString("producto", producto);
        t.putInt("unidades", unidades);
        t.putInt("calidad", calidad);
        t.putLong("hasta", destilandoHasta);
    }

    @Override
    protected void readData(CompoundTag t) {
        carga.clear();
        ListTag l = Nbt.list(t, "carga");
        for (int i = 0; i < l.size(); i++) {
            CompoundTag c = Nbt.at(l, i);
            if (c.contains("i")) {
                ItemStack st = Ser.item(c.get("i"));
                if (!st.isEmpty()) {
                    carga.add(st);
                }
            }
        }
        producto = Nbt.s(t, "producto");
        unidades = Nbt.i(t, "unidades");
        calidad = Nbt.i(t, "calidad");
        destilandoHasta = Nbt.l(t, "hasta");
    }
}
