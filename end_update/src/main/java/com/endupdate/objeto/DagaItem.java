package com.endupdate.objeto;

import com.axeliscore.item.CoreItem;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Una daga normal: pega menos que una espada de hierro, pero más rápido. Fundida con el fragmento del dragón se vuelve el {@link ColmilloItem}. */
public class DagaItem extends CoreItem {
    public static final double DANO = 5, RAPIDEZ = 2.2;

    public DagaItem(Properties p) {
        //#if MC >= 26.1
        //$$ super(p.enchantable(14).repairable(Items.IRON_INGOT).component(net.minecraft.core.component.DataComponents.WEAPON, new net.minecraft.world.item.component.Weapon(1))
        //$$         .attributes(net.minecraft.world.item.component.ItemAttributeModifiers.builder()
        //$$         .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, DANO - 1, AttributeModifier.Operation.ADD_VALUE), net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND)
        //$$         .add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, RAPIDEZ - 4, AttributeModifier.Operation.ADD_VALUE), net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND)
        //$$         .build()));
        //#else
        super(p);
        //#endif
    }

    //#if MC < 26.1
    private static final com.google.common.collect.Multimap<net.minecraft.world.entity.ai.attributes.Attribute, AttributeModifier> GOLPE = com.google.common.collect.ImmutableMultimap.of(
            Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_UUID, "Weapon modifier", DANO - 1, AttributeModifier.Operation.ADDITION),
            Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_UUID, "Weapon modifier", RAPIDEZ - 4, AttributeModifier.Operation.ADDITION));

    @Override
    public com.google.common.collect.Multimap<net.minecraft.world.entity.ai.attributes.Attribute, AttributeModifier> getDefaultAttributeModifiers(net.minecraft.world.entity.EquipmentSlot s) {
        return s == net.minecraft.world.entity.EquipmentSlot.MAINHAND ? GOLPE : super.getDefaultAttributeModifiers(s);
    }

    @Override
    public boolean isEnchantable(ItemStack st) {
        return true;
    }

    @Override
    public int getEnchantmentValue() {
        return 14;
    }

    @Override
    public boolean canApplyAtEnchantingTable(ItemStack st, net.minecraft.world.item.enchantment.Enchantment e) {
        return e.category == net.minecraft.world.item.enchantment.EnchantmentCategory.WEAPON || e.category == net.minecraft.world.item.enchantment.EnchantmentCategory.BREAKABLE;
    }

    @Override
    public boolean isValidRepairItem(ItemStack st, ItemStack con) {
        return con.is(Items.IRON_INGOT);
    }

    @Override
    public boolean hurtEnemy(ItemStack st, LivingEntity a, LivingEntity de) {
        st.hurtAndBreak(1, de, e -> e.broadcastBreakEvent(net.minecraft.world.entity.EquipmentSlot.MAINHAND));
        return true;
    }
    //#endif

    @Override
    public com.axeliscore.ui.InfoCard card(ItemStack st, boolean detalle) {
        return new com.axeliscore.ui.InfoCard(st.getHoverName()).axelis().icon(st).subtitle(Component.translatable("end_update.daga.tipo"))
                .bar(Component.translatable("end_update.colmillo.dano"), (float) DANO / 16, com.axeliscore.ui.Axelis.ORO, String.valueOf((int) DANO))
                .bar(Component.translatable("end_update.colmillo.rapidez"), (float) RAPIDEZ / 4, com.axeliscore.ui.Axelis.BLANCO, String.valueOf(RAPIDEZ))
                .hint(Component.translatable("end_update.daga.uso"));
    }
}
