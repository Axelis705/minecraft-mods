package com.axeliscocktails.registry;

import com.axeliscocktails.Cocktails;
import com.axeliscocktails.bebida.Licor;
import com.axeliscocktails.bebida.Tragos;
import com.axeliscocktails.cultivo.Cultivo;
import com.axeliscore.plat.Reg;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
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
import java.util.function.Function;
import java.util.function.Supplier;

/** Registros del mod: objetos, bloques, bloques con datos, sonidos y la pestaña del modo creativo. */
public final class ModRegistry {
    private static final String M = Cocktails.MODID;
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, M);
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, M);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, M);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, M);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, M);

    /** Copas y vasos (vacíos). */
    public static final String[] VASOS = {"copa_vino", "copa_flauta", "copa_coctel", "copa_margarita", "vaso_corto", "vaso_alto", "caballito",
            "tarro", "copa_huracan", "copa_balon"};
    /** Frutas e ingredientes sueltos. */
    public static final String[] INGREDIENTES = {"uva_roja", "uva_blanca", "lupulo", "pina_agave", "agave_cocido", "agave_ahumado", "limon",
            "naranja", "pina", "menta", "granos_cafe", "chile", "malta", "levadura", "sal", "hielo"};

    public static final Map<String, RegistryObject<Item>> ITEM = new LinkedHashMap<>();
    public static final Map<String, RegistryObject<Block>> BLOCK = new LinkedHashMap<>();

    // ------------------------------------------------------------------ bloques
    public static final RegistryObject<Block> ESPALDERA = bloque("espaldera", p -> new com.axeliscocktails.cultivo.EspalderaBlock(
            p.strength(0.5F).sound(SoundType.BAMBOO_WOOD).noOcclusion()), true);
    public static final Map<Cultivo, RegistryObject<Block>> CULTIVOS = new java.util.EnumMap<>(Cultivo.class);
    public static final RegistryObject<Block> TINA = bloque("tina", p -> new com.axeliscocktails.proceso.TinaBlock(
            p.strength(1.5F).sound(SoundType.WOOD).noOcclusion().mapColor(MapColor.WOOD)), true);
    public static final RegistryObject<Block> BARRIL = bloque("barril", p -> new com.axeliscocktails.proceso.BarrilBlock(
            p.strength(2F).sound(SoundType.WOOD).noOcclusion().mapColor(MapColor.WOOD)), true);
    public static final RegistryObject<Block> ALAMBIQUE = bloque("alambique", p -> new com.axeliscocktails.proceso.AlambiqueBlock(
            p.strength(3F).sound(SoundType.COPPER).noOcclusion().mapColor(MapColor.COLOR_ORANGE).lightLevel(s -> 3)), true);
    public static final RegistryObject<Block> ESTACION = bloque("estacion_coctel", p -> new com.axeliscocktails.bar.EstacionBlock(
            p.strength(2F).sound(SoundType.WOOD).noOcclusion().mapColor(MapColor.WOOD)), true);
    public static final RegistryObject<Block> DISPENSADOR = bloque("dispensador_soda", p -> new com.axeliscocktails.bar.DispensadorBlock(
            p.strength(2F).sound(SoundType.METAL).noOcclusion().mapColor(MapColor.METAL)), true);
    public static final RegistryObject<Block> BARRA_ROBLE = bloque("barra_roble", p -> new com.axeliscocktails.bar.BarraBlock(
            p.strength(2F).sound(SoundType.WOOD).noOcclusion().mapColor(MapColor.WOOD)), true);
    public static final RegistryObject<Block> BARRA_OSCURA = bloque("barra_oscura", p -> new com.axeliscocktails.bar.BarraBlock(
            p.strength(2F).sound(SoundType.WOOD).noOcclusion().mapColor(MapColor.COLOR_BROWN)), true);
    public static final RegistryObject<Block> BARRA_MARMOL = bloque("barra_marmol", p -> new com.axeliscocktails.bar.BarraBlock(
            p.strength(2.5F).sound(SoundType.STONE).noOcclusion().mapColor(MapColor.QUARTZ)), true);
    public static final String[] TABURETES = {"taburete_rojo", "taburete_negro", "taburete_cafe", "taburete_verde"};
    public static final RegistryObject<Block> ESTANTE = bloque("estante_botellas", p -> new com.axeliscocktails.bar.EstanteBlock(
            p.strength(1.5F).sound(SoundType.WOOD).noOcclusion().mapColor(MapColor.WOOD)), true);
    public static final RegistryObject<Block> LETRERO = bloque("letrero_bar", p -> new com.axeliscocktails.bar.LetreroBlock(
            p.strength(1F).sound(SoundType.GLASS).noOcclusion().lightLevel(s -> 12)), true);
    /** Algo puesto encima de una mesa: una botella, una copa o una bebida servida. */
    public static final RegistryObject<Block> PUESTO = bloque("puesto", p -> new com.axeliscocktails.bar.PuestoBlock(
            p.strength(0.3F).sound(SoundType.GLASS).noOcclusion().noLootTable()), false);

    static {
        for (Cultivo c : Cultivo.values()) {
            Function<Block.Properties, Block> f = c.tipo == Cultivo.Tipo.ESPALDERA
                    ? p -> new com.axeliscocktails.cultivo.VidBlock(p.strength(0.4F).sound(SoundType.SWEET_BERRY_BUSH).noOcclusion().randomTicks(), c)
                    : p -> new com.axeliscocktails.cultivo.CultivoBlock(p.strength(0.2F).sound(SoundType.CROP).noOcclusion().noCollission()
                            .randomTicks(), c);
            CULTIVOS.put(c, bloque(c.bloque, f, false));
        }
        for (String t : TABURETES) {
            bloque(t, p -> new com.axeliscocktails.bar.TabureteBlock(p.strength(1.5F).sound(SoundType.WOOD).noOcclusion()), true);
        }
    }

    // ------------------------------------------------------------------ objetos
    static {
        for (String id : INGREDIENTES) {
            objeto(id, p -> new com.axeliscocktails.item.IngredienteItem(p.stacksTo(64)));
        }
        for (Cultivo c : Cultivo.values()) {
            objeto(c.semilla, p -> new com.axeliscocktails.item.SemillaItem(p, c));
        }
        for (Licor l : Licor.values()) {
            objeto(l.itemId(), p -> new com.axeliscocktails.item.BebidaItem(p.stacksTo(l.tipo == Licor.Tipo.LICOR ? 1 : 16), l));
        }
        for (String v : VASOS) {
            objeto(v, p -> new com.axeliscocktails.item.VasoItem(p.stacksTo(16), v));
        }
        for (Tragos.Trago t : Tragos.todos()) {
            objeto(t.id(), p -> new com.axeliscocktails.item.TragoItem(p.stacksTo(8), t.id()));
        }
        objeto("recetario", p -> new com.axeliscocktails.item.RecetarioItem(p.stacksTo(1)));
        objeto("coctelera", p -> new com.axeliscocktails.item.CocteleraItem(p.stacksTo(1)));
    }

    // ------------------------------------------------------------------ bloques con datos
    public static final RegistryObject<BlockEntityType<com.axeliscocktails.proceso.TinaBE>> TINA_BE = BLOCK_ENTITIES.register("tina",
            () -> Reg.blockEntity(com.axeliscocktails.proceso.TinaBE::new, TINA.get()));
    public static final RegistryObject<BlockEntityType<com.axeliscocktails.proceso.BarrilBE>> BARRIL_BE = BLOCK_ENTITIES.register("barril",
            () -> Reg.blockEntity(com.axeliscocktails.proceso.BarrilBE::new, BARRIL.get()));
    public static final RegistryObject<BlockEntityType<com.axeliscocktails.proceso.AlambiqueBE>> ALAMBIQUE_BE = BLOCK_ENTITIES.register("alambique",
            () -> Reg.blockEntity(com.axeliscocktails.proceso.AlambiqueBE::new, ALAMBIQUE.get()));
    public static final RegistryObject<BlockEntityType<com.axeliscocktails.bar.EstacionBE>> ESTACION_BE = BLOCK_ENTITIES.register("estacion_coctel",
            () -> Reg.blockEntity(com.axeliscocktails.bar.EstacionBE::new, ESTACION.get()));
    public static final RegistryObject<BlockEntityType<com.axeliscocktails.bar.EstanteBE>> ESTANTE_BE = BLOCK_ENTITIES.register("estante_botellas",
            () -> Reg.blockEntity(com.axeliscocktails.bar.EstanteBE::new, ESTANTE.get()));
    public static final RegistryObject<BlockEntityType<com.axeliscocktails.bar.PuestoBE>> PUESTO_BE = BLOCK_ENTITIES.register("puesto",
            () -> Reg.blockEntity(com.axeliscocktails.bar.PuestoBE::new, PUESTO.get()));

    // ------------------------------------------------------------------ pestaña
    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup." + M))
            .icon(() -> new ItemStack(item("coctel_axelis")))
            .displayItems((params, out) -> {
                for (RegistryObject<Item> it : ITEM.values()) {
                    out.accept(it.get());
                }
            }).build());

    private ModRegistry() {
    }

    private static RegistryObject<Block> bloque(String id, Function<Block.Properties, Block> f, boolean conObjeto) {
        RegistryObject<Block> b = BLOCKS.register(id, () -> f.apply(Reg.block(M, id)));
        BLOCK.put(id, b);
        if (conObjeto) {
            ITEM.put(id, ITEMS.register(id, () -> new BlockItem(b.get(), Reg.blockItem(M, id))));
        }
        return b;
    }

    private static RegistryObject<Item> objeto(String id, Function<Item.Properties, Item> f) {
        RegistryObject<Item> it = ITEMS.register(id, () -> f.apply(Reg.item(M, id)));
        ITEM.put(id, it);
        return it;
    }

    /** Un objeto del mod por su nombre (o el aire si no existe). */
    public static Item item(String id) {
        RegistryObject<Item> r = ITEM.get(id);
        return r == null ? net.minecraft.world.item.Items.AIR : r.get();
    }

    public static ItemStack stack(String id) {
        return new ItemStack(item(id));
    }

    public static Block block(String id) {
        RegistryObject<Block> r = BLOCK.get(id);
        return r == null ? net.minecraft.world.level.block.Blocks.AIR : r.get();
    }

    public static Supplier<Item> lazy(String id) {
        return () -> item(id);
    }

    //#if MC >= 26.1
    //$$ public static void register(BusGroup bus) {
    //#else
    public static void register(IEventBus bus) {
    //#endif
        ModSounds.init();
        ITEMS.register(bus);
        BLOCKS.register(bus);
        SOUNDS.register(bus);
        BLOCK_ENTITIES.register(bus);
        TABS.register(bus);
    }
}
