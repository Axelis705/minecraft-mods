package com.axeliscocktails.proceso;

import com.axeliscocktails.registry.ModRegistry;
import com.axeliscore.block.CoreBlockEntity;
import com.axeliscore.plat.Nbt;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;

/** La tina de pisar: qué fruta tiene y cuánta, o el mosto que ya salió (en botellas por sacar). */
public class TinaBE extends CoreBlockEntity {
    public static final int MAXIMO = 16;
    /** uva_roja, uva_blanca, uva_mezcla, manzana, cana, agave_cocido o agave_ahumado ("" = vacía). */
    public String fruta = "";
    public int cantidad;
    public int sumaCalidad;
    /** Mosto listo para sacar con botellas. */
    public String mosto = "";
    public int unidades;
    public int calidad;
    public long pisadaEn = -100;

    public TinaBE(BlockPos pos, BlockState state) {
        super(ModRegistry.TINA_BE.get(), pos, state);
    }

    @Override
    protected void writeData(CompoundTag t) {
        t.putString("fruta", fruta);
        t.putInt("cantidad", cantidad);
        t.putInt("suma", sumaCalidad);
        t.putString("mosto", mosto);
        t.putInt("unidades", unidades);
        t.putInt("calidad", calidad);
        t.putLong("pisada", pisadaEn);
    }

    @Override
    protected void readData(CompoundTag t) {
        fruta = Nbt.s(t, "fruta");
        cantidad = Nbt.i(t, "cantidad");
        sumaCalidad = Nbt.i(t, "suma");
        mosto = Nbt.s(t, "mosto");
        unidades = Nbt.i(t, "unidades");
        calidad = Nbt.i(t, "calidad");
        pisadaEn = Nbt.l(t, "pisada");
    }
}
