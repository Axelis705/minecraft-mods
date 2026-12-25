package com.endupdate.objeto;

import com.axeliscore.item.CoreItem;
import com.axeliscore.plat.Ids;
import com.axeliscore.vestir.SeViste;
import com.endupdate.EndUpdate;
import com.endupdate.dragon.Variante;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

/**
 * Las Alas del Guardián: van en el lugar del peto, protegen como uno de netherita y vuelan como los élitros. Y aletean: en el aire, cada
 * salto da un aletazo que empuja hacia donde se mira ({@link Aletazo}), así que no hacen falta cohetes.
 */
public class AlasItem extends CoreItem implements SeViste
        //#if MC < 26.1
        , net.minecraft.world.item.Equipable
        //#endif
{
    public static final int AGUANTE = 1100, ARMADURA = 8, DUREZA = 3;
    public final Variante variante;

    public AlasItem(Properties p, Variante v) {
        //#if MC >= 26.1
        //$$ super(p.durability(AGUANTE).enchantable(15).repairable(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, Ids.rl(EndUpdate.MODID, "escamas")))
        //$$         .component(net.minecraft.core.component.DataComponents.GLIDER, net.minecraft.util.Unit.INSTANCE)
        //$$         .component(net.minecraft.core.component.DataComponents.EQUIPPABLE, net.minecraft.world.item.equipment.Equippable.builder(EquipmentSlot.CHEST)
        //$$                 .setEquipSound(net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_NETHERITE).build())
        //$$         .attributes(net.minecraft.world.item.component.ItemAttributeModifiers.builder()
        //$$                 .add(Attributes.ARMOR, new AttributeModifier(Ids.rl(EndUpdate.MODID, "alas"), ARMADURA, AttributeModifier.Operation.ADD_VALUE), net.minecraft.world.entity.EquipmentSlotGroup.CHEST)
        //$$                 .add(Attributes.ARMOR_TOUGHNESS, new AttributeModifier(Ids.rl(EndUpdate.MODID, "alas"), DUREZA, AttributeModifier.Operation.ADD_VALUE), net.minecraft.world.entity.EquipmentSlotGroup.CHEST)
        //$$                 .add(Attributes.KNOCKBACK_RESISTANCE, new AttributeModifier(Ids.rl(EndUpdate.MODID, "alas"), 0.1, AttributeModifier.Operation.ADD_VALUE), net.minecraft.world.entity.EquipmentSlotGroup.CHEST)
        //$$                 .build()));
        //#else
        super(p.durability(AGUANTE));
        //#endif
        this.variante = v;
    }

    @Override
    public ResourceLocation prenda(ItemStack st) {
        return Ids.rl(EndUpdate.MODID, "alas" + variante.sufijo());
    }

    /** ¿Todavía vuelan? (a punto de romperse, ya no) */
    public static boolean sirven(ItemStack st) {
        return st.getDamageValue() < st.getMaxDamage() - 1;
    }

    /** Las que trae puestas, o null. */
    public static AlasItem puestas(LivingEntity e) {
        return e.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof AlasItem a ? a : null;
    }

    //#if MC < 26.1
    private static final java.util.UUID ID = java.util.UUID.fromString("5b1f2a0c-6c4e-4d6a-9f1d-6a2f0e7b3c11");
    private static final com.google.common.collect.Multimap<net.minecraft.world.entity.ai.attributes.Attribute, AttributeModifier> PROTEGE = com.google.common.collect.ImmutableMultimap.of(
            Attributes.ARMOR, new AttributeModifier(ID, "Armor modifier", ARMADURA, AttributeModifier.Operation.ADDITION),
            Attributes.ARMOR_TOUGHNESS, new AttributeModifier(ID, "Armor toughness", DUREZA, AttributeModifier.Operation.ADDITION),
            Attributes.KNOCKBACK_RESISTANCE, new AttributeModifier(ID, "Armor knockback resistance", 0.1, AttributeModifier.Operation.ADDITION));

    @Override
    public com.google.common.collect.Multimap<net.minecraft.world.entity.ai.attributes.Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot s) {
        return s == EquipmentSlot.CHEST ? PROTEGE : super.getDefaultAttributeModifiers(s);
    }

    @Override
    public EquipmentSlot getEquipmentSlot() {
        return EquipmentSlot.CHEST;
    }

    @Override
    public net.minecraft.sounds.SoundEvent getEquipSound() {
        return net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_NETHERITE;
    }

    @Override
    public net.minecraft.world.InteractionResultHolder<ItemStack> use(net.minecraft.world.level.Level l, net.minecraft.world.entity.player.Player p, net.minecraft.world.InteractionHand h) {
        return swapWithEquipmentSlot(this, l, p, h);
    }

    @Override
    public boolean canElytraFly(ItemStack st, LivingEntity e) {
        return sirven(st);
    }

    @Override
    public boolean elytraFlightTick(ItemStack st, LivingEntity e, int ticks) {
        if (!e.level().isClientSide() && (ticks + 1) % 20 == 0) {
            st.hurtAndBreak(1, e, x -> x.broadcastBreakEvent(EquipmentSlot.CHEST));
        }
        return true;
    }

    @Override
    public boolean isValidRepairItem(ItemStack st, ItemStack con) {
        return con.is(Objetos.ESCAMA.get());
    }

    @Override
    public int getEnchantmentValue() {
        return 15;
    }

    @Override
    public boolean canApplyAtEnchantingTable(ItemStack st, net.minecraft.world.item.enchantment.Enchantment e) {
        return switch (e.category) {
            case ARMOR, ARMOR_CHEST, WEARABLE, BREAKABLE -> true;
            default -> false;
        };
    }
    //#endif

    @Override
    public com.axeliscore.ui.InfoCard card(ItemStack st, boolean detalle) {
        String f = variante == Variante.NORMAL ? "" : "." + variante.id;
        return new com.axeliscore.ui.InfoCard(st.getHoverName()).axelis().icon(st).color(0xFF000000 | variante.fuerte).subtitle(Component.translatable("end_update.alas.tipo"))
                .bar(Component.translatable("end_update.alas.armadura"), ARMADURA / 10F, com.axeliscore.ui.Axelis.ORO, String.valueOf(ARMADURA))
                .pair(Component.translatable("end_update.alas.saltar"), Component.translatable("end_update.alas.abren"))
                .pair(Component.translatable("end_update.alas.otro"), Component.translatable("end_update.alas.aletazo" + f))
                .hint(Component.translatable("end_update.alas.cuantos"));
    }
}
