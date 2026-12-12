package com.diadeplaya;

import com.diadeplaya.bloque.ArenaDibujada;
import com.diadeplaya.bloque.ArenaMojada;
import com.diadeplaya.bloque.Banderita;
import com.diadeplaya.bloque.DibujoBE;
import com.diadeplaya.bloque.Porton;
import com.diadeplaya.bloque.Figura;
import com.diadeplaya.bloque.Muralla;
import com.diadeplaya.bloque.Surco;
import com.diadeplaya.bloque.Torre;
import com.diadeplaya.objeto.Cubeta;
import com.diadeplaya.objeto.Molde;
import com.diadeplaya.plat.Ids;
import com.diadeplaya.plat.Reg;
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
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.function.Function;

/**
 * Todo lo que agrega Día de playa: la arena con dibujos, las piezas de los castillos (torre, muralla, portón, figuras y banderitas), la
 * cubeta, la concha y los sonidos. La arena mojada y los moldes de antes siguen registrados (para los mundos viejos), pero ya no se usan.
 */
public final class Registro {
    static final String M = DiaDePlaya.MODID;
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, M);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, M);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, M);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, M);
    public static final DeferredRegister<BlockEntityType<?>> BES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, M);

    // ------------------------------------------------------------------ bloques
    /** Arena con un dibujo del palo (pixel por pixel en su cara de arriba). Al romperla da arena. */
    public static final RegistryObject<Block> ARENA_DIBUJADA = bloque("arena_dibujada", p -> new ArenaDibujada(p
            .mapColor(MapColor.SAND).strength(0.5F).sound(SoundType.SAND)));
    /** (De la versión anterior) Arena mojada: ahora se seca enseguida y vuelve a ser arena normal. */
    public static final RegistryObject<Block> ARENA_MOJADA = bloque("arena_mojada", p -> new ArenaMojada(p
            .mapColor(MapColor.SAND).strength(0.5F).sound(SoundType.SAND).randomTicks(), false));
    public static final RegistryObject<Block> ARENA_ROJA_MOJADA = bloque("arena_roja_mojada", p -> new ArenaMojada(p
            .mapColor(MapColor.COLOR_ORANGE).strength(0.5F).sound(SoundType.SAND).randomTicks(), true));
    /** Piezas de castillo: frágiles, el agua se las lleva, no dan nada al romperse. */
    public static final RegistryObject<Block> TORRE = bloque("torre_arena", p -> new Torre(castillo(p)));
    public static final RegistryObject<Block> MURALLA = bloque("muralla_arena", p -> new Muralla(castillo(p)));
    public static final RegistryObject<Block> FIGURA = bloque("figura_arena", p -> new Figura(castillo(p).noCollission()));
    public static final RegistryObject<Block> PORTON = bloque("porton_arena", p -> new Porton(castillo(p)));
    public static final RegistryObject<Block> BANDERITA = bloque("banderita", p -> new Banderita(p.mapColor(MapColor.COLOR_RED).noCollission()
            .instabreak().sound(SoundType.WOOL).noLootTable().pushReaction(PushReaction.DESTROY)));
    /** Solo para dibujar las rayas en la arena (se ven con entidades de bloque, nunca se coloca). */
    public static final RegistryObject<Block> SURCO = bloque("surco", p -> new Surco(p.mapColor(MapColor.SAND).noCollission()
            .noOcclusion().instabreak().noLootTable()));

    // ------------------------------------------------------------------ objetos
    public static final RegistryObject<Item> CUBETA = objeto("cubeta_playa", p -> new Cubeta(p.stacksTo(1), Cubeta.Estado.VACIA));
    public static final RegistryObject<Item> CUBETA_AGUA = objeto("cubeta_playa_agua", p -> new Cubeta(p.stacksTo(1), Cubeta.Estado.AGUA));
    public static final RegistryObject<Item> CUBETA_ARENA = objeto("cubeta_playa_arena", p -> new Cubeta(p.stacksTo(1), Cubeta.Estado.ARENA));
    public static final RegistryObject<Item> MOLDE_ESTRELLA = objeto("molde_estrella", p -> new Molde(p.stacksTo(1), Figura.Forma.ESTRELLA));
    public static final RegistryObject<Item> MOLDE_CONCHA = objeto("molde_concha", p -> new Molde(p.stacksTo(1), Figura.Forma.CONCHA));
    public static final RegistryObject<Item> MOLDE_TORTUGA = objeto("molde_tortuga", p -> new Molde(p.stacksTo(1), Figura.Forma.TORTUGA));
    public static final RegistryObject<Item> MOLDE_PEZ = objeto("molde_pez", p -> new Molde(p.stacksTo(1), Figura.Forma.PEZ));
    public static final RegistryObject<Item> MOLDE_CORAZON = objeto("molde_corazon", p -> new Molde(p.stacksTo(1), Figura.Forma.CORAZON));
    /** Se encuentra al escarbar la arena de la playa; adorna los castillos. */
    public static final RegistryObject<Item> CONCHA = objeto("concha", Item::new);
    public static final RegistryObject<Item> ARENA_MOJADA_ITEM = ITEMS.register("arena_mojada",
            () -> new BlockItem(ARENA_MOJADA.get(), Reg.blockItem(M, "arena_mojada")));
    public static final RegistryObject<Item> ARENA_ROJA_MOJADA_ITEM = ITEMS.register("arena_roja_mojada",
            () -> new BlockItem(ARENA_ROJA_MOJADA.get(), Reg.blockItem(M, "arena_roja_mojada")));

    // ------------------------------------------------------------------ entidades de bloque
    public static final RegistryObject<BlockEntityType<DibujoBE>> DIBUJO_BE = BES.register("arena_dibujada",
            () -> com.diadeplaya.plat.Reg.blockEntity(DibujoBE::new, ARENA_DIBUJADA.get()));

    // ------------------------------------------------------------------ sonidos
    public static final RegistryObject<SoundEvent> PLOP = sonido("plop");
    public static final RegistryObject<SoundEvent> DERRUMBE = sonido("derrumbe");
    public static final RegistryObject<SoundEvent> RASCAR = sonido("rascar");
    public static final RegistryObject<SoundEvent> ESCARBAR = sonido("escarbar");

    // ------------------------------------------------------------------ pestaña
    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup." + M))
            .icon(() -> new ItemStack(CUBETA_ARENA.get()))
            .displayItems((params, out) -> {
                out.accept(CUBETA.get());
                out.accept(CUBETA_AGUA.get());
                out.accept(CUBETA_ARENA.get());
                out.accept(CONCHA.get());
            }).build());

    private Registro() {
    }

    private static Block.Properties castillo(Block.Properties p) {
        return p.mapColor(MapColor.SAND).strength(0.2F).sound(SoundType.SAND).noLootTable().noOcclusion().forceSolidOff()
                .pushReaction(PushReaction.DESTROY);
    }

    private static RegistryObject<Block> bloque(String id, Function<Block.Properties, Block> f) {
        return BLOCKS.register(id, () -> f.apply(Reg.block(M, id)));
    }

    private static RegistryObject<Item> objeto(String id, Function<Item.Properties, Item> f) {
        return ITEMS.register(id, () -> f.apply(Reg.item(M, id)));
    }

    private static RegistryObject<SoundEvent> sonido(String n) {
        return SOUNDS.register(n, () -> SoundEvent.createVariableRangeEvent(Ids.rl(M, n)));
    }
}
