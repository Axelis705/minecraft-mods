package com.spiritlings.registry;

import com.axeliscore.plat.Reg;
import com.spiritlings.Spiritlings;
import com.spiritlings.espiritu.Espiritin;
import com.spiritlings.objeto.GolosinaItem;
import com.spiritlings.objeto.SemillaItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
//#if MC >= 26.1
//$$ import net.minecraftforge.eventbus.api.bus.BusGroup;
//#else
import net.minecraftforge.eventbus.api.IEventBus;
//#endif
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Registros del mod: el espiritín (una sola criatura; su forma dice el elemento), la maceta, la semilla, la golosina, el farol, el nido, la montura y la pestaña. */
public final class ModRegistry {
    private static final String M = Spiritlings.MODID;
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, M);
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, M);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, M);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, M);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, M);

    public static final RegistryObject<EntityType<Espiritin>> ESPIRITIN = ENTITIES.register("espiritin", () -> Reg.entity(M, "espiritin",
            EntityType.Builder.<Espiritin>of(Espiritin::new, MobCategory.MISC).sized(0.45F, 0.5F).clientTrackingRange(10).updateInterval(1)));

    public static final RegistryObject<Item> SEMILLA = ITEMS.register("semilla", () -> new SemillaItem(Reg.item(M, "semilla").stacksTo(16)));
    public static final RegistryObject<Item> GOLOSINA = ITEMS.register("golosina", () -> new GolosinaItem(Reg.item(M, "golosina")));

    public static final RegistryObject<Block> FAROL = BLOCKS.register("farol", () -> new com.spiritlings.bloque.FarolBlock(
            Reg.block(M, "farol").strength(2F, 6F).sound(net.minecraft.world.level.block.SoundType.AMETHYST).lightLevel(st -> 14).noOcclusion()));
    public static final RegistryObject<Item> FAROL_ITEM = ITEMS.register("farol",
            () -> new net.minecraft.world.item.BlockItem(FAROL.get(), Reg.blockItem(M, "farol")));

    public static final RegistryObject<Block> NIDO = BLOCKS.register("nido", () -> new com.spiritlings.bloque.NidoBlock(
            Reg.block(M, "nido").strength(1.5F, 3F).sound(net.minecraft.world.level.block.SoundType.WOOL).lightLevel(st -> 9).noOcclusion()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
    public static final RegistryObject<Item> NIDO_ITEM = ITEMS.register("nido",
            () -> new net.minecraft.world.item.BlockItem(NIDO.get(), Reg.blockItem(M, "nido")));
    public static final RegistryObject<Block> CAMA = BLOCKS.register("cama", () -> new com.spiritlings.bloque.CamaBlock(
            Reg.block(M, "cama").strength(0.8F, 1F).sound(net.minecraft.world.level.block.SoundType.WOOL).noOcclusion()));
    public static final RegistryObject<Item> CAMA_ITEM = ITEMS.register("cama",
            () -> new net.minecraft.world.item.BlockItem(CAMA.get(), Reg.blockItem(M, "cama")));
    public static final RegistryObject<Item> FLAUTA = ITEMS.register("flauta", () -> new com.spiritlings.objeto.FlautaItem(Reg.item(M, "flauta").stacksTo(1)));
    public static final RegistryObject<Item> MONTURA = ITEMS.register("montura", () -> new com.spiritlings.objeto.MonturaItem(Reg.item(M, "montura").stacksTo(1)));

    public static final RegistryObject<Block> MACETA = BLOCKS.register("maceta", () -> new com.spiritlings.bloque.MacetaBlock(
            Reg.block(M, "maceta").strength(1.2F, 4F).sound(net.minecraft.world.level.block.SoundType.DECORATED_POT).noOcclusion().randomTicks()
                    .lightLevel(com.spiritlings.bloque.MacetaBlock::luz)));
    public static final RegistryObject<Item> MACETA_ITEM = ITEMS.register("maceta",
            () -> new net.minecraft.world.item.BlockItem(MACETA.get(), Reg.blockItem(M, "maceta")));

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup." + M))
            .icon(() -> new ItemStack(SEMILLA.get()))
            .displayItems((params, out) -> {
                out.accept(MACETA_ITEM.get());
                out.accept(SEMILLA.get());
                out.accept(GOLOSINA.get());
                out.accept(FLAUTA.get());
                out.accept(CAMA_ITEM.get());
                out.accept(MONTURA.get());
                out.accept(FAROL_ITEM.get());
            }).build());

    private ModRegistry() {
    }

    //#if MC >= 26.1
    //$$ public static void register(BusGroup bus) {
    //#else
    public static void register(IEventBus bus) {
    //#endif
        ITEMS.register(bus);
        BLOCKS.register(bus);
        ENTITIES.register(bus);
        SOUNDS.register(bus);
        TABS.register(bus);
    }
}
