package com.axeliscocktails.bebida;

import com.axeliscore.plat.ItemTag;
import com.axeliscore.plat.Nbt;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Calidad de lo que se cosecha y se prepara: de 1 (corriente) a 5 (legendaria). Se guarda en los datos del objeto ("calidad") y se va
 * pasando: uva → mosto → vino → destilado → cóctel. Las cosas de Minecraft (azúcar, huevo...) cuentan como 3.
 */
public final class Calidad {
    public static final int MIN = 1, MAX = 5;
    private static final int[] COLORES = {0xFFB8B8B8, 0xFFB8B8B8, 0xFF7FD36A, 0xFF5FB8FF, 0xFFC77DFF, 0xFFFFC233};

    private Calidad() {
    }

    /** Calidad del objeto (si no tiene, 0 = "sin calidad": cosas de Minecraft o que no la usan). */
    public static int de(ItemStack st) {
        if (st == null || st.isEmpty()) {
            return 0;
        }
        return Math.max(0, Math.min(MAX, Nbt.i(ItemTag.get(st), "calidad")));
    }

    /** Igual que {@link #de} pero lo que no tiene cuenta como 3. */
    public static int oTres(ItemStack st) {
        int c = de(st);
        return c <= 0 ? 3 : c;
    }

    public static ItemStack poner(ItemStack st, int c) {
        int v = Math.max(MIN, Math.min(MAX, c));
        ItemTag.edit(st, t -> t.putInt("calidad", v));
        return st;
    }

    public static int limitar(float c) {
        return Math.max(MIN, Math.min(MAX, Math.round(c)));
    }

    public static Component nombre(int c) {
        return Component.translatable("axelis_cocktails.calidad." + Math.max(MIN, Math.min(MAX, c)));
    }

    public static int color(int c) {
        return COLORES[Math.max(0, Math.min(MAX, c))];
    }

    /** "★★★☆☆" */
    public static String estrellas(int c) {
        StringBuilder b = new StringBuilder();
        for (int i = 1; i <= MAX; i++) {
            b.append(i <= c ? '★' : '☆');
        }
        return b.toString();
    }

    /** Línea para la ayuda del objeto: "★★★☆☆ Fina" con su color. */
    public static Component linea(int c) {
        return Component.literal(estrellas(c) + " ").append(nombre(c)).withStyle(s -> s.withColor(color(c) & 0xFFFFFF));
    }
}
