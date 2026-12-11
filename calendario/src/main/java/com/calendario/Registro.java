package com.calendario;

import com.calendario.bloque.BloqueCalendario;
import com.calendario.objeto.GorroFiesta;
import com.calendario.plat.Ids;
import com.calendario.plat.Reg;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

/** El calendario de pared, los gorros de fiesta y los sonidos. */
public final class Registro {
    static final String M = Calendario.MODID;
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, M);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, M);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, M);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, M);

    public static final RegistryObject<Block> CALENDARIO = BLOCKS.register("calendario", () -> new BloqueCalendario(Reg.block(M, "calendario")
            .mapColor(MapColor.WOOL).strength(0.3F).sound(SoundType.WOOL).noCollission().noOcclusion().randomTicks()));
    public static final RegistryObject<Item> CALENDARIO_ITEM = ITEMS.register("calendario",
            () -> new BlockItem(CALENDARIO.get(), Reg.blockItem(M, "calendario")));
    public static final List<RegistryObject<Item>> GORROS = List.of(gorro("gorro_fiesta_rosa"), gorro("gorro_fiesta_azul"),
            gorro("gorro_fiesta_amarillo"));

    public static final RegistryObject<SoundEvent> CUMPLE = sonido("cumple");
    public static final RegistryObject<SoundEvent> PAGINA = sonido("pagina");

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup." + M))
            .icon(() -> new ItemStack(CALENDARIO_ITEM.get()))
            .displayItems((params, out) -> {
                out.accept(CALENDARIO_ITEM.get());
                GORROS.forEach(g -> out.accept(g.get()));
            }).build());

    private Registro() {
    }

    private static RegistryObject<Item> gorro(String id) {
        return ITEMS.register(id, () -> new GorroFiesta(GorroFiesta.props(Reg.item(M, id))));
    }

    private static RegistryObject<SoundEvent> sonido(String n) {
        return SOUNDS.register(n, () -> SoundEvent.createVariableRangeEvent(Ids.rl(M, n)));
    }
}
