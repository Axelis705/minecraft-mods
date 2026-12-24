package com.celular;

import com.celular.plat.Plat;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Las fundas del celular. La funda y la pantalla van juntas en el "custom_model_data" del celular (100 × funda + pantalla), así todos los
 * jugadores la ven en 3D. Las personalizadas llevan además dos colores: el de la funda y el del dibujo.
 */
public final class Fundas {
    /** Claves en el mismo orden que FUNDAS en herramientas/fundas.py (la 0 es "sin funda"). */
    public static final String[] CLAVES = {"", "santa", "reno", "nieve", "baston", "pino", "foquitos", "transparente", "creeper", "zorrito", "atardecer",
            "flores", "galaxia", "p_lisa", "p_corazones", "p_estrellas", "p_rayas", "p_puntos", "p_copos", "p_cuadros", "p_huellas"};
    /** Color del borde de cada una (el de las personalizadas lo elige el jugador). */
    public static final int[] BORDE = {0, 0xFFC8202F, 0xFF7A4A2B, 0xFFEEF4FB, 0xFFE23B45, 0xFF1F6B45, 0xFF1B2547, 0xFFDFE3EA, 0xFF4AA84A, 0xFFE8823A,
            0xFFF2A07A, 0xFFF6EAD8, 0xFF3B2A78, 0, 0, 0, 0, 0, 0, 0, 0};
    /** De la 1 a la 6 son de Navidad; desde esta, las que se pueden colorear. */
    public static final int NAVIDAD = 6, PROPIAS = 13;
    public static final int COLOR_BASE = 0xFFFF9DB8, COLOR_DIBUJO = 0xFFFFFFFF;

    private Fundas() {
    }

    public static boolean propia(int f) {
        return f >= PROPIAS && f < CLAVES.length;
    }

    public static int get(ItemStack s) {
        int f = numero(s) / 100;
        return f >= 0 && f < CLAVES.length ? f : 0;
    }

    /** Los dos colores de una funda personalizada. */
    public static int[] colores(ItemStack s) {
        //#if MC >= 1.21.4
        //$$ net.minecraft.world.item.component.CustomModelData c = s.get(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA);
        //$$ return c == null || c.colors().size() < 2 ? new int[]{COLOR_BASE, COLOR_DIBUJO} : new int[]{c.colors().get(0) | 0xFF000000, c.colors().get(1) | 0xFF000000};
        //#else
        net.minecraft.nbt.CompoundTag t = tag(s);
        return t == null || !t.contains("FundaBase") ? new int[]{COLOR_BASE, COLOR_DIBUJO} : new int[]{t.getInt("FundaBase") | 0xFF000000, t.getInt("FundaDibujo") | 0xFF000000};
        //#endif
    }

    //#if MC >= 1.20.5 && MC < 1.21.4
    //$$ private static net.minecraft.nbt.CompoundTag tag(ItemStack s) {
    //$$     net.minecraft.world.item.component.CustomData d = s.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
    //$$     return d == null ? null : d.copyTag();
    //$$ }
    //#elif MC < 1.20.5
    private static net.minecraft.nbt.CompoundTag tag(ItemStack s) {
        return s.getTag();
    }
    //#endif

    /** El número entero que lleva el celular. */
    static int numero(ItemStack s) {
        //#if MC >= 1.21.4
        //$$ net.minecraft.world.item.component.CustomModelData c = s.get(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA);
        //$$ return c == null || c.floats().isEmpty() ? 0 : Math.round(c.floats().get(0));
        //#elif MC >= 1.20.5
        //$$ net.minecraft.world.item.component.CustomModelData c = s.get(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA);
        //$$ return c == null ? 0 : c.value();
        //#else
        net.minecraft.nbt.CompoundTag t = s.getTag();
        return t == null ? 0 : t.getInt("CustomModelData");
        //#endif
    }

    static void numero(ItemStack s, int n, int[] col) {
        boolean propia = propia(n / 100);
        //#if MC >= 1.21.4
        //$$ if (n == 0) {
        //$$     s.remove(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA);
        //$$ } else {
        //$$     s.set(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA, new net.minecraft.world.item.component.CustomModelData(
        //$$             java.util.List.of((float) n), java.util.List.of(), java.util.List.of(), propia ? java.util.List.of(col[0], col[1]) : java.util.List.of()));
        //$$ }
        //#elif MC >= 1.20.5
        //$$ if (n == 0) {
        //$$     s.remove(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA);
        //$$ } else {
        //$$     s.set(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA, new net.minecraft.world.item.component.CustomModelData(n));
        //$$ }
        //$$ net.minecraft.nbt.CompoundTag t = tag(s);
        //$$ if (propia || t != null && t.contains("FundaBase")) {
        //$$     if (t == null) {
        //$$         t = new net.minecraft.nbt.CompoundTag();
        //$$     }
        //$$     pintar(t, propia, col);
        //$$     if (t.isEmpty()) {
        //$$         s.remove(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        //$$     } else {
        //$$         s.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(t));
        //$$     }
        //$$ }
        //#else
        net.minecraft.nbt.CompoundTag t = s.getOrCreateTag();
        if (n == 0) {
            t.remove("CustomModelData");
        } else {
            t.putInt("CustomModelData", n);
        }
        pintar(t, propia, col);
        if (t.isEmpty()) {
            s.setTag(null);
        }
        //#endif
    }

    //#if MC < 1.21.4
    private static void pintar(net.minecraft.nbt.CompoundTag t, boolean propia, int[] col) {
        if (propia) {
            t.putInt("FundaBase", col[0]);
            t.putInt("FundaDibujo", col[1]);
        } else {
            t.remove("FundaBase");
            t.remove("FundaDibujo");
        }
    }
    //#endif

    /** Pone (o quita, con 0) la funda de este celular, sin cambiarle la pantalla. */
    public static void poner(ItemStack s, int funda, int base, int dibujo) {
        if (funda >= 0 && funda < CLAVES.length) {
            numero(s, funda * 100 + numero(s) % 100, new int[]{base | 0xFF000000, dibujo | 0xFF000000});
        }
    }

    /** Lo que pidió el celular del jugador: se le pone al que tiene en la mano o, si no, al primero que traiga. {@code col}: "base,dibujo". */
    public static void pedir(ServerPlayer p, long funda, String col) {
        if (funda < 0 || funda >= CLAVES.length) {
            return;
        }
        int a = COLOR_BASE, b = COLOR_DIBUJO;
        String[] q = col.split(",");
        try {
            if (q.length == 2) {
                a = Integer.parseInt(q[0]);
                b = Integer.parseInt(q[1]);
            }
        } catch (NumberFormatException ignored) {
            return;
        }
        ItemStack st = PhoneUse.inHand(p);
        if (st == null && !Bolsillo.de(p).isEmpty()) {
            poner(Bolsillo.de(p), (int) funda, a, b);
            Bolsillo.cambio(p);
            return;
        }
        if (st == null) {
            for (ItemStack x : Plat.mainAndOffhand(p.getInventory())) {
                if (x.getItem() instanceof PhoneItem) {
                    st = x;
                    break;
                }
            }
        }
        if (st != null) {
            poner(st, (int) funda, a, b);
        }
    }
}
