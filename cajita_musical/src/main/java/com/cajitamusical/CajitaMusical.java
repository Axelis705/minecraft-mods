package com.cajitamusical;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TallGrassBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.slf4j.Logger;

import java.util.function.Supplier;

/**
 * "La cajita musical": se abre en un lugar nevado y una ola de flores lo transforma; al caminar aparecen los recuerdos de una pareja y al
 * final las linternas escriben sus nombres. <b>Todo lo que cambia es una ilusión que se dibuja en la computadora de cada jugador</b>: los
 * bloques del mundo de verdad (los del servidor, los que se guardan) nunca se tocan, así que al cerrar la cajita todo queda como estaba.
 */
@Mod(CajitaMusical.MODID)
public final class CajitaMusical {
    public static final String MODID = "cajita_musical";
    public static final Logger LOG = com.mojang.logging.LogUtils.getLogger();

    private static final DeferredRegister<Block> BLOQUES = DeferredRegister.create(ForgeRegistries.BLOCKS, MODID);
    private static final DeferredRegister<Item> OBJETOS = DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    private static final DeferredRegister<BlockEntityType<?>> TIPOS = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, MODID);
    private static final DeferredRegister<EntityType<?>> SERES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);
    private static final DeferredRegister<SoundEvent> SONIDOS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, MODID);
    private static final DeferredRegister<CreativeModeTab> PESTANAS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    public static final RegistryObject<Block> CAJITA = BLOQUES.register("cajita", () -> new CajitaBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_BROWN).strength(0.6F).sound(SoundType.WOOD).noOcclusion().lightLevel(s -> s.getValue(CajitaBlock.LUZ) * 3)
            .pushReaction(PushReaction.BLOCK)));
    // ---- los de la ilusión: nunca se ponen en el mundo de verdad (salvo el tronco seco, en el escenario)
    public static final RegistryObject<Block> TRONCO_SECO = BLOQUES.register("tronco_seco", () -> new RotatedPillarBlock(madera()));
    public static final RegistryObject<Block> PASTO = BLOQUES.register("pasto", () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.GRASS).strength(0.5F).sound(SoundType.GRASS)));
    public static final RegistryObject<Block> CAMINO = BLOQUES.register("camino", () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(0.5F).sound(SoundType.STONE)));
    public static final RegistryObject<Block> HIERBA = BLOQUES.register("hierba", CajitaMusical::planta);
    public static final RegistryObject<Block> ROSA = BLOQUES.register("rosa", CajitaMusical::planta);
    public static final RegistryObject<Block> CREMA = BLOQUES.register("flor_crema", CajitaMusical::planta);
    public static final RegistryObject<Block> DORADA = BLOQUES.register("flor_dorada", CajitaMusical::planta);
    public static final RegistryObject<Block> FAROL = BLOQUES.register("farol", () -> new FarolBlock(BlockBehaviour.Properties.of().strength(0.5F).sound(SoundType.LANTERN)
            .noOcclusion().noCollission().lightLevel(s -> s.getValue(FarolBlock.LUZ) * 2)));

    public static final RegistryObject<Item> CAJITA_OBJETO = OBJETOS.register("cajita", () -> new BlockItem(CAJITA.get(), new Item.Properties().stacksTo(1)));
    public static final RegistryObject<BlockEntityType<CajitaBE>> CAJITA_BE = TIPOS.register("cajita", () -> BlockEntityType.Builder.of(CajitaBE::new, CAJITA.get()).build(null));
    /** Lo que dibuja la ilusión con sombra (solo existe en el cliente). */
    public static final RegistryObject<EntityType<Ilusion>> ILUSION = SERES.register("ilusion", () -> EntityType.Builder.<Ilusion>of(Ilusion::new, MobCategory.MISC)
            .sized(1, 1).noSave().noSummon().build("ilusion"));

    public static final RegistryObject<SoundEvent> S_ABRIR = sonido("abrir"), S_CERRAR = sonido("cerrar"), S_OLA = sonido("ola"), S_BROTE = sonido("brote"), S_FAROL = sonido("farol"),
            S_PIEZA = sonido("pieza"), S_LINTERNA = sonido("linterna"), S_CARTA = sonido("carta"), S_MELODIA = sonido("melodia"), S_PERRO = sonido("perro"), S_JADEO = sonido("jadeo"),
            S_VIENTO = sonido("viento");

    static {
        PESTANAS.register("principal", () -> CreativeModeTab.builder().title(net.minecraft.network.chat.Component.translatable("itemGroup.cajita_musical"))
                .icon(() -> CAJITA_OBJETO.get().getDefaultInstance()).displayItems((p, o) -> o.accept(CAJITA_OBJETO.get())).build());
    }

    private static RegistryObject<SoundEvent> sonido(String n) {
        return SONIDOS.register(n, () -> SoundEvent.createVariableRangeEvent(rl(n)));
    }

    private static BlockBehaviour.Properties madera() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(1.5F).sound(SoundType.WOOD);
    }

    private static Block planta() {
        return new TallGrassBlock(BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission().instabreak().sound(SoundType.GRASS).offsetType(BlockBehaviour.OffsetType.XZ)) {
            @Override
            protected boolean mayPlaceOn(net.minecraft.world.level.block.state.BlockState s, net.minecraft.world.level.BlockGetter l, net.minecraft.core.BlockPos p) {
                return true;
            }
        };
    }

    public static ResourceLocation rl(String n) {
        return new ResourceLocation(MODID, n);
    }

    public CajitaMusical() {
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        for (DeferredRegister<?> r : new DeferredRegister<?>[]{BLOQUES, OBJETOS, TIPOS, SERES, SONIDOS, PESTANAS}) {
            r.register(bus);
        }
        Regalo.cargar();
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> Escenario.comandos(e.getDispatcher()));
    }

    static <T> Supplier<T> de(RegistryObject<T> r) {
        return r;
    }
}
