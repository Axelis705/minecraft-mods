package com.aldeanosvivos;

import com.aldeanosvivos.plat.Reg;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** El asiento invisible (para sentarse en las orillas) y la corona de flores que regalan los niños. */
public final class Registro {
    static final String M = AldeanosVivos.MODID;
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, M);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, M);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, M);

    /** (se guarda con el mundo: si no, el aldeano sentado se perdería al descargarse el chunk) */
    public static final RegistryObject<EntityType<Asiento>> ASIENTO = ENTITIES.register("asiento",
            () -> Reg.entity(M, "asiento", EntityType.Builder.<Asiento>of(Asiento::new, MobCategory.MISC).sized(0.2F, 0.2F)
                    .clientTrackingRange(10).updateInterval(2)));

    public static final RegistryObject<Item> CORONA = ITEMS.register("corona_flores",
            () -> new Corona(Corona.props(Reg.item(M, "corona_flores"))));

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup." + M))
            .icon(() -> new ItemStack(CORONA.get()))
            .displayItems((params, out) -> out.accept(CORONA.get())).build());

    private Registro() {
    }
}
