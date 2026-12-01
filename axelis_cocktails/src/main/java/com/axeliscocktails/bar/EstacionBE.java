package com.axeliscocktails.bar;

import com.axeliscocktails.registry.ModRegistry;
import com.axeliscore.block.CoreBlockEntity;
import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.Ser;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * La barra de coctelería: lo que se va echando a la coctelera (por clave: cantidad y suma de calidades), la copa puesta y la bebida ya
 * servida. Recuerda cuándo se sirvió por última vez (para la animación del chorro) y de qué color.
 */
public class EstacionBE extends CoreBlockEntity {
    /** Lo más que cabe en la coctelera (medidas y cosas juntas). */
    public static final int MAXIMO = 10;
    public final Map<String, int[]> ingredientes = new LinkedHashMap<>();
    public ItemStack vaso = ItemStack.EMPTY;
    public ItemStack servido = ItemStack.EMPTY;
    public long servidoEn = -100;
    public int colorChorro = 0xFFFFFFFF;
    /** Momento en que se agitó (para que la coctelera tiemble en la barra). */
    public long agitadoEn = -100;

    public EstacionBE(BlockPos pos, BlockState state) {
        super(ModRegistry.ESTACION_BE.get(), pos, state);
    }

    public int total() {
        int n = 0;
        for (int[] v : ingredientes.values()) {
            n += v[0];
        }
        return n;
    }

    public Map<String, Integer> cantidades() {
        Map<String, Integer> m = new LinkedHashMap<>();
        ingredientes.forEach((k, v) -> m.put(k, v[0]));
        return m;
    }

    public void agregar(String clave, int calidad) {
        int[] v = ingredientes.computeIfAbsent(clave, k -> new int[2]);
        v[0]++;
        v[1] += calidad;
    }

    @Override
    protected void writeData(CompoundTag tag) {
        CompoundTag ing = new CompoundTag();
        ingredientes.forEach((k, v) -> ing.putIntArray(k, v));
        tag.put("ing", ing);
        // el orden importa para dibujarlos en el orden en que se echaron
        StringBuilder orden = new StringBuilder();
        for (String k : ingredientes.keySet()) {
            orden.append(k).append(',');
        }
        tag.putString("orden", orden.toString());
        if (!vaso.isEmpty()) {
            tag.put("vaso", Ser.item(vaso));
        }
        if (!servido.isEmpty()) {
            tag.put("servido", Ser.item(servido));
        }
        tag.putLong("servidoEn", servidoEn);
        tag.putInt("chorro", colorChorro);
        tag.putLong("agitadoEn", agitadoEn);
    }

    @Override
    protected void readData(CompoundTag tag) {
        ingredientes.clear();
        CompoundTag ing = Nbt.c(tag, "ing");
        for (String k : Nbt.s(tag, "orden").split(",")) {
            if (!k.isEmpty() && Nbt.has(ing, k)) {
                int[] v = Nbt.ia(ing, k);
                if (v.length >= 2) {
                    ingredientes.put(k, new int[] {v[0], v[1]});
                }
            }
        }
        vaso = tag.contains("vaso") ? Ser.item(tag.get("vaso")) : ItemStack.EMPTY;
        servido = tag.contains("servido") ? Ser.item(tag.get("servido")) : ItemStack.EMPTY;
        servidoEn = Nbt.l(tag, "servidoEn");
        colorChorro = Nbt.i(tag, "chorro");
        agitadoEn = Nbt.l(tag, "agitadoEn");
    }
}
