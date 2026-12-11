package com.axeliscore.registry;

import com.axeliscore.AxelisCore;
import com.axeliscore.plat.Ids;
import com.axeliscore.plat.Reg;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Objetos del Core: las placas de refuerzo de los cofres y los de muestra (estos solo con los ejemplos activos; si no, sus campos son null). */
public final class CoreItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, AxelisCore.MODID);

    /** Muestra de objeto con modelo de Blockbench: un sombrero de paja; con clic derecho te lo pones (o te lo quitas). */
    public static final RegistryObject<Item> SOMBRERO = com.axeliscore.Ejemplos.activos() ? ITEMS.register("sombrero",
            () -> new com.axeliscore.item.SombreroDemo(Reg.item(AxelisCore.MODID, "sombrero").stacksTo(1))
                    .modelo3d(Ids.core("geo/sombrero.geo.json"), Ids.core("textures/prenda/sombrero.png"))) : null;

    /** El arma de muestra (ver arma/CoreArmas): la ballesta de cristal, con su modelo para la mano y para el suelo. */
    public static final RegistryObject<Item> BALLESTA_CRISTAL = com.axeliscore.Ejemplos.activos() ? ITEMS.register("ballesta_cristal",
            () -> new com.axeliscore.arma.ArmaItem(Reg.item(AxelisCore.MODID, "ballesta_cristal"), com.axeliscore.arma.CoreArmas.BALLESTA_CRISTAL)
                    .modeloMano(Ids.core("geo/arma/ballesta_cristal_mano.geo.json"))
                    .modelo3d(Ids.core("geo/arma/ballesta_cristal.geo.json"), Ids.core("textures/arma/ballesta_cristal.png"))) : null;

    /** Las placas de refuerzo de los cofres (API 20), de peor a mejor: hierro, oro, diamante y netherita. */
    public static final String[] METALES = {"hierro", "oro", "diamante", "netherita"};
    @SuppressWarnings("unchecked")
    private static final RegistryObject<Item>[] PLACAS = new RegistryObject[METALES.length];

    static {
        for (int i = 0; i < METALES.length; i++) {
            final int nivel = i + 1;
            final String id = "placa_" + METALES[i];
            PLACAS[i] = ITEMS.register(id, () -> new com.axeliscore.cofre.PlacaItem(Reg.item(AxelisCore.MODID, id), nivel));
        }
    }

    /** La placa de un nivel (1 hierro … 4 netherita). */
    public static Item placa(int nivel) {
        return PLACAS[Math.max(1, Math.min(METALES.length, nivel)) - 1].get();
    }

    /** La pestaña del Core en el modo creativo: las cosas de calidad de vida. */
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, AxelisCore.MODID);
    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup." + AxelisCore.MODID))
            .icon(() -> new ItemStack(placa(1)))
            .displayItems((params, out) -> {
                for (int n = 1; n <= METALES.length; n++) {
                    out.accept(placa(n));
                }
            }).build());

    private CoreItems() {
    }
}
