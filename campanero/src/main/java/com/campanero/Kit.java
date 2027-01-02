package com.campanero;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.Enchantments;

/**
 * {@code /kit}: el equipo con el que está calculada la pelea, DIAMANTE. Con él cada golpe normal quita entre el 10 y el 15 % de la vida, el
 * más fuerte el 30 %, y romper la última campanada pide unos cinco segundos de golpes seguidos (de los nueve que hay). La netherita casi no cambia nada (el
 * daño es por porcentaje: protege 70 % en vez de 67 %); con hierro cada golpe duele casi el doble.
 */
public final class Kit {
    /** Lo del kit va marcado: al pedirlo otra vez se cambia por uno nuevo, sin tocar lo demás del inventario. */
    private static final String MARCA = "campanero_kit";

    private Kit() {
    }

    private static ItemStack de(Item i, int n) {
        ItemStack s = new ItemStack(i, n);
        s.getOrCreateTag().putBoolean(MARCA, true);
        return s;
    }

    private static ItemStack armadura(Item i) {
        ItemStack s = de(i, 1);
        s.enchant(Enchantments.ALL_DAMAGE_PROTECTION, 3);
        s.enchant(Enchantments.UNBREAKING, 3);
        return s;
    }

    private static boolean delKit(ItemStack s) {
        return !s.isEmpty() && s.hasTag() && s.getTag().getBoolean(MARCA);
    }

    public static void dar(ServerPlayer p) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (delKit(inv.getItem(i))) {
                inv.setItem(i, ItemStack.EMPTY);
            }
        }
        ItemStack botas = armadura(Items.DIAMOND_BOOTS);
        botas.enchant(Enchantments.FALL_PROTECTION, 4);
        poner(p, EquipmentSlot.HEAD, armadura(Items.DIAMOND_HELMET));
        poner(p, EquipmentSlot.CHEST, armadura(Items.DIAMOND_CHESTPLATE));
        poner(p, EquipmentSlot.LEGS, armadura(Items.DIAMOND_LEGGINGS));
        poner(p, EquipmentSlot.FEET, botas);
        ItemStack escudo = de(Items.SHIELD, 1);
        escudo.enchant(Enchantments.UNBREAKING, 3);
        poner(p, EquipmentSlot.OFFHAND, escudo);
        ItemStack espada = de(Items.DIAMOND_SWORD, 1), arco = de(Items.BOW, 1), vida = de(Items.POTION, 1);
        espada.enchant(Enchantments.SHARPNESS, 4);
        espada.enchant(Enchantments.UNBREAKING, 3);
        arco.enchant(Enchantments.POWER_ARROWS, 3);
        arco.enchant(Enchantments.INFINITY_ARROWS, 1);
        PotionUtils.setPotion(vida, Potions.STRONG_HEALING);
        ItemStack[] barra = {espada, arco, de(Items.ENCHANTED_GOLDEN_APPLE, 1), de(Items.GOLDEN_APPLE, 8), vida, vida.copy(), vida.copy(), vida.copy(), de(Items.COOKED_BEEF, 32), de(Items.ARROW, 1)};
        for (int i = 0; i < barra.length; i++) {
            ItemStack antes = inv.getItem(i);
            inv.setItem(i, barra[i]);
            guardar(p, antes);
        }
        inv.selected = 0;
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(0));
        p.inventoryMenu.broadcastChanges();
        p.displayClientMessage(Component.translatable("campanero.kit"), true);
    }

    /** Se lo pone; lo que traía puesto pasa al inventario (nada se pierde). */
    private static void poner(ServerPlayer p, EquipmentSlot d, ItemStack s) {
        ItemStack antes = p.getItemBySlot(d);
        p.setItemSlot(d, s);
        guardar(p, antes);
    }

    private static void guardar(ServerPlayer p, ItemStack s) {
        if (!s.isEmpty()) {
            p.getInventory().placeItemBackInInventory(s);
        }
    }
}
