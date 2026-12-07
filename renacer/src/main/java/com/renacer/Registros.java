package com.renacer;

import com.renacer.altar.AltarBlock;
import com.renacer.altar.AltarTile;
import com.renacer.cuerpo.CuerpoEntity;
import com.renacer.reliquia.ReliquiaItem;
import net.minecraft.block.Block;
import net.minecraft.entity.EntityClassification;
import net.minecraft.entity.EntityType;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.Rarity;
import net.minecraft.tileentity.TileEntityType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/** Lo que agrega el mod: el Altar del Renacer, la reliquia y el cuerpo que queda donde alguien murió. */
public final class Registros {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, Renacer.MODID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Renacer.MODID);
    public static final DeferredRegister<TileEntityType<?>> TILES = DeferredRegister.create(ForgeRegistries.TILE_ENTITIES, Renacer.MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITIES, Renacer.MODID);

    public static final RegistryObject<Block> ALTAR = BLOCKS.register("altar", AltarBlock::new);
    public static final RegistryObject<Item> ALTAR_ITEM = ITEMS.register("altar",
            () -> new BlockItem(ALTAR.get(), new Item.Properties().tab(ItemGroup.TAB_DECORATIONS).rarity(Rarity.RARE)));
    public static final RegistryObject<Item> RELIQUIA = ITEMS.register("reliquia", ReliquiaItem::new);

    @SuppressWarnings("ConstantConditions")
    public static final RegistryObject<TileEntityType<AltarTile>> ALTAR_TILE = TILES.register("altar",
            () -> TileEntityType.Builder.of(AltarTile::new, ALTAR.get()).build(null));

    public static final RegistryObject<EntityType<CuerpoEntity>> CUERPO = ENTITIES.register("cuerpo",
            () -> EntityType.Builder.<CuerpoEntity>of(CuerpoEntity::new, EntityClassification.MISC)
                    .sized(1.6F, 0.5F).fireImmune().clientTrackingRange(12).updateInterval(10).build(Renacer.MODID + ":cuerpo"));

    private Registros() {
    }

    public static void registrar(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        TILES.register(bus);
        ENTITIES.register(bus);
    }
}
