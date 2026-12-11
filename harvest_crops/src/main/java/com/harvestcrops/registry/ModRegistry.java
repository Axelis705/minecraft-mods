package com.harvestcrops.registry;

import com.axeliscore.arma.ArmaDef;
import com.axeliscore.arma.ArmaItem;
import com.axeliscore.plat.Ids;
import com.axeliscore.plat.Reg;
import com.harvestcrops.HarvestCrops;
import com.harvestcrops.arma.ArmasGranja;
import com.harvestcrops.enemigo.Cuervo;
import com.harvestcrops.granja.CampanaBE;
import com.harvestcrops.granja.CampanaBlock;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
//#if MC >= 26.1
//$$ import net.minecraftforge.eventbus.api.bus.BusGroup;
//#else
import net.minecraftforge.eventbus.api.IEventBus;
//#endif
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.LinkedHashMap;
import java.util.Map;

/** Registros del mod: la campana de la granja, las armas, los cuervos, los sonidos y la pestaña del modo creativo. */
public final class ModRegistry {
    private static final String M = HarvestCrops.MODID;
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, M);
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, M);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, M);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, M);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, M);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, M);

    public static final Map<String, RegistryObject<Item>> ITEM = new LinkedHashMap<>();

    // ------------------------------------------------------------------ la campana de la granja
    public static final RegistryObject<Block> CAMPANA = BLOCKS.register("campana_granja", () -> new CampanaBlock(Reg.block(M, "campana_granja")
            .strength(2.5F, 6F).sound(SoundType.WOOD).noOcclusion().mapColor(MapColor.WOOD)));
    public static final RegistryObject<Item> CAMPANA_ITEM = item("campana_granja", () -> new BlockItem(CAMPANA.get(), Reg.blockItem(M,
            "campana_granja")));
    public static final RegistryObject<BlockEntityType<CampanaBE>> CAMPANA_BE = BLOCK_ENTITIES.register("campana_granja",
            () -> Reg.blockEntity(CampanaBE::new, CAMPANA.get()));

    // ------------------------------------------------------------------ las defensas (torretas y espantapájaros)
    public static final Map<com.harvestcrops.defensa.Defensa, RegistryObject<Block>> DEFENSAS = new LinkedHashMap<>();

    static {
        for (com.harvestcrops.defensa.Defensa d : com.harvestcrops.defensa.Defensa.values()) {
            RegistryObject<Block> b = BLOCKS.register(d.id, () -> new com.harvestcrops.defensa.DefensaBlock(Reg.block(M, d.id).strength(2F, 6F)
                    .sound(d == com.harvestcrops.defensa.Defensa.ESPANTAPAJAROS ? SoundType.WOOL : SoundType.METAL).noOcclusion()
                    .mapColor(MapColor.WOOD), d));
            DEFENSAS.put(d, b);
            item(d.id, () -> new BlockItem(b.get(), Reg.blockItem(M, d.id)));
        }
    }

    public static final RegistryObject<BlockEntityType<com.harvestcrops.defensa.DefensaBE>> DEFENSA_BE = BLOCK_ENTITIES.register("defensa",
            () -> Reg.blockEntity(com.harvestcrops.defensa.DefensaBE::new, DEFENSAS.values().stream().map(RegistryObject::get).toArray(Block[]::new)));

    // ------------------------------------------------------------------ las armas (una por cada definición de ArmasGranja)
    static {
        for (ArmaDef d : ArmasGranja.TODAS) {
            String id = d.id.getPath();
            item(id, () -> new ArmaItem(Reg.item(M, id), d).modeloMano(Ids.rl(M, "geo/arma/" + id + "_mano.geo.json"))
                    .modelo3d(Ids.rl(M, "geo/arma/" + id + ".geo.json"), Ids.rl(M, "textures/arma/" + id + ".png")));
        }
    }

    // ------------------------------------------------------------------ los enemigos
    public static final RegistryObject<EntityType<Cuervo>> CUERVO = ENTITIES.register("cuervo", () -> Reg.entity(M, "cuervo",
            EntityType.Builder.<Cuervo>of((t, l) -> new Cuervo(t, l, Cuervo.Tipo.COMUN), MobCategory.MONSTER).sized(0.55F, 0.55F).clientTrackingRange(10)));
    public static final RegistryObject<EntityType<Cuervo>> CUERVO_LADRON = ENTITIES.register("cuervo_ladron", () -> Reg.entity(M, "cuervo_ladron",
            EntityType.Builder.<Cuervo>of((t, l) -> new Cuervo(t, l, Cuervo.Tipo.LADRON), MobCategory.MONSTER).sized(0.55F, 0.55F).clientTrackingRange(10)));
    public static final RegistryObject<EntityType<Cuervo>> CUERVO_BLINDADO = ENTITIES.register("cuervo_blindado", () -> Reg.entity(M,
            "cuervo_blindado", EntityType.Builder.<Cuervo>of((t, l) -> new Cuervo(t, l, Cuervo.Tipo.BLINDADO), MobCategory.MONSTER).sized(0.65F, 0.65F)
                    .clientTrackingRange(10)));
    public static final RegistryObject<EntityType<Cuervo>> CUERVITO = ENTITIES.register("cuervito", () -> Reg.entity(M, "cuervito",
            EntityType.Builder.<Cuervo>of((t, l) -> new Cuervo(t, l, Cuervo.Tipo.CUERVITO), MobCategory.MONSTER).sized(0.4F, 0.4F).clientTrackingRange(10)));

    // ------------------------------------------------------------------ jefes
    public static final RegistryObject<EntityType<com.harvestcrops.enemigo.ReyCuervo>> REY_CUERVO = ENTITIES.register("rey_cuervo",
            () -> Reg.entity(M, "rey_cuervo", EntityType.Builder.<com.harvestcrops.enemigo.ReyCuervo>of(com.harvestcrops.enemigo.ReyCuervo::new,
                    MobCategory.MONSTER).sized(2.2F, 1.8F).clientTrackingRange(16)));
    /** El Espantapájaros Maldito (jefe de la oleada 10) y sus señuelos. */
    public static final RegistryObject<EntityType<com.harvestcrops.enemigo.Espantajo>> ESPANTAJO = ENTITIES.register("espantajo",
            () -> Reg.entity(M, "espantajo", EntityType.Builder.<com.harvestcrops.enemigo.Espantajo>of(com.harvestcrops.enemigo.Espantajo::new,
                    MobCategory.MONSTER).sized(1.6F, 3.4F).clientTrackingRange(16)));
    public static final RegistryObject<EntityType<com.harvestcrops.enemigo.Senuelo>> SENUELO = ENTITIES.register("senuelo",
            () -> Reg.entity(M, "senuelo", EntityType.Builder.<com.harvestcrops.enemigo.Senuelo>of(com.harvestcrops.enemigo.Senuelo::new,
                    MobCategory.MONSTER).sized(0.9F, 2.5F).clientTrackingRange(12)));

    /** Odelín, la granjera joven y miedosa que guía la historia. */
    public static final RegistryObject<EntityType<com.harvestcrops.odelin.Odelin>> ODELIN = ENTITIES.register("odelin",
            () -> Reg.entity(M, "odelin", EntityType.Builder.<com.harvestcrops.odelin.Odelin>of(com.harvestcrops.odelin.Odelin::new,
                    MobCategory.CREATURE).sized(0.6F, 1.8F).clientTrackingRange(10)));

    /** La camioneta de la tienda y quien atiende ("???"). */
    public static final RegistryObject<EntityType<com.harvestcrops.tienda.Camioneta>> CAMIONETA = ENTITIES.register("camioneta",
            () -> Reg.entity(M, "camioneta", EntityType.Builder.<com.harvestcrops.tienda.Camioneta>of(com.harvestcrops.tienda.Camioneta::new,
                    MobCategory.MISC).sized(2.6F, 2.4F).clientTrackingRange(12)));
    public static final RegistryObject<EntityType<com.harvestcrops.tienda.Vendedor>> VENDEDOR = ENTITIES.register("vendedor",
            () -> Reg.entity(M, "vendedor", EntityType.Builder.<com.harvestcrops.tienda.Vendedor>of(com.harvestcrops.tienda.Vendedor::new,
                    MobCategory.MISC).sized(0.6F, 1.8F).clientTrackingRange(10)));

    // ------------------------------------------------------------------ pestaña
    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup." + M))
            .icon(() -> new ItemStack(CAMPANA_ITEM.get()))
            .displayItems((params, out) -> {
                for (RegistryObject<Item> it : ITEM.values()) {
                    out.accept(it.get());
                }
            }).build());

    private ModRegistry() {
    }

    private static RegistryObject<Item> item(String id, java.util.function.Supplier<Item> s) {
        RegistryObject<Item> r = ITEMS.register(id, s);
        ITEM.put(id, r);
        return r;
    }

    /** Un objeto del mod por su nombre (o aire si no existe). */
    public static Item get(String id) {
        RegistryObject<Item> r = ITEM.get(id);
        return r == null ? net.minecraft.world.item.Items.AIR : r.get();
    }

    //#if MC >= 26.1
    //$$ public static void register(BusGroup bus) {
    //#else
    public static void register(IEventBus bus) {
    //#endif
        ModSounds.init();
        ITEMS.register(bus);
        BLOCKS.register(bus);
        ENTITIES.register(bus);
        SOUNDS.register(bus);
        BLOCK_ENTITIES.register(bus);
        TABS.register(bus);
    }
}
