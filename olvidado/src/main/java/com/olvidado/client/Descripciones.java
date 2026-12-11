package com.olvidado.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Encantamientos explicados: debajo de cada encantamiento sale, en gris, qué hace. En los libros siempre; en lo demás, mientras
 * mantienes Shift (si no, una línea te lo recuerda). Las explicaciones están en los idiomas del mod con la clave
 * "enchantment.<mod>.<nombre>.desc" (la misma que usan otros mods, así otros mods pueden traer las suyas).
 */
public final class Descripciones {
    private Descripciones() {
    }

    private record Ench(String clave, Component nombre) {
    }

    static void tooltip(ItemTooltipEvent e) {
        if (com.olvidado.Olvidado.coreLoTrae()) {
            return;
        }
        ItemStack st = e.getItemStack();
        List<Component> lineas = e.getToolTip();
        VistaShulker.quitarTexto(st, lineas);
        List<Ench> lista = encantamientos(st);
        if (lista.isEmpty()) {
            return;
        }
        boolean libro = st.is(Items.ENCHANTED_BOOK);
        if (!libro && !shift()) {
            lineas.add(Component.translatable("olvidado.encantamientos.shift").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            return;
        }
        for (Ench en : lista) {
            if (!net.minecraft.locale.Language.getInstance().has(en.clave)) {
                continue;
            }
            String nombre = en.nombre.getString();
            int i = -1;
            for (int k = 0; k < lineas.size(); k++) {
                if (lineas.get(k).getString().equals(nombre)) {
                    i = k;
                    break;
                }
            }
            if (i < 0) {
                continue;
            }
            List<String> partes = partir(I18n.get(en.clave), 40);
            for (int j = partes.size() - 1; j >= 0; j--) {
                lineas.add(i + 1, Component.literal("  " + partes.get(j)).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            }
        }
    }

    private static boolean shift() {
        //#if MC >= 26.1
        //$$ return net.minecraft.client.Minecraft.getInstance().hasShiftDown();
        //#else
        return net.minecraft.client.gui.screens.Screen.hasShiftDown();
        //#endif
    }

    private static List<Ench> encantamientos(ItemStack st) {
        List<Ench> r = new ArrayList<>();
        //#if MC >= 26.1
        //$$ for (var comp : new net.minecraft.core.component.DataComponentType<?>[]{net.minecraft.core.component.DataComponents.ENCHANTMENTS,
        //$$         net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS}) {
        //$$     Object o = st.get(comp);
        //$$     if (o instanceof net.minecraft.world.item.enchantment.ItemEnchantments ie) {
        //$$         for (var en : ie.entrySet()) {
        //$$             var h = en.getKey();
        //$$             var id = h.unwrapKey().map(k -> k.identifier()).orElse(null);
        //$$             if (id != null) {
        //$$                 r.add(new Ench("enchantment." + id.getNamespace() + "." + id.getPath() + ".desc",
        //$$                         net.minecraft.world.item.enchantment.Enchantment.getFullname(h, en.getIntValue())));
        //$$             }
        //$$         }
        //$$     }
        //$$ }
        //#else
        for (var en : net.minecraft.world.item.enchantment.EnchantmentHelper.getEnchantments(st).entrySet()) {
            var id = net.minecraftforge.registries.ForgeRegistries.ENCHANTMENTS.getKey(en.getKey());
            if (id != null) {
                r.add(new Ench("enchantment." + id.getNamespace() + "." + id.getPath() + ".desc", en.getKey().getFullname(en.getValue())));
            }
        }
        //#endif
        return r;
    }

    /** Parte un texto en renglones de hasta {@code ancho} letras (sin cortar palabras). */
    static List<String> partir(String t, int ancho) {
        List<String> r = new ArrayList<>();
        StringBuilder b = new StringBuilder();
        for (String w : t.split(" ")) {
            if (b.length() > 0 && b.length() + 1 + w.length() > ancho) {
                r.add(b.toString());
                b.setLength(0);
            }
            if (b.length() > 0) {
                b.append(' ');
            }
            b.append(w);
        }
        if (b.length() > 0) {
            r.add(b.toString());
        }
        return r;
    }
}
