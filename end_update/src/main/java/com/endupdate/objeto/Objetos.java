package com.endupdate.objeto;

import com.axeliscore.item.CoreItem;
import com.axeliscore.plat.Ids;
import com.axeliscore.plat.Reg;
import com.endupdate.EndUpdate;
import com.endupdate.dragon.Variante;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
//#if MC >= 26.1
//$$ import net.minecraftforge.eventbus.api.bus.BusGroup;
//#else
import net.minecraftforge.eventbus.api.IEventBus;
//#endif
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.EnumMap;
import java.util.Map;

/** Lo que deja el dragón: el Colmillo del Guardián (y sus tres versiones), sus escamas (con las que se hacen sus alas) y el corazón de cada variante. */
public final class Objetos {
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, EndUpdate.MODID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, EndUpdate.MODID);
    public static final Map<Variante, RegistryObject<Item>> COLMILLO = new EnumMap<>(Variante.class), CORAZON = new EnumMap<>(Variante.class), ALAS = new EnumMap<>(Variante.class);
    /** Con una escama (mesa de herrería) unos élitros se vuelven las alas; también las reparan. */
    public static final RegistryObject<Item> ESCAMA = ITEMS.register("escama", () -> new EscamaItem(Reg.item(EndUpdate.MODID, "escama").rarity(Rarity.UNCOMMON).fireResistant())
            .modelo3d(geo("escama"), textura("escama")).brillo3d(geo("escama_brillo"), textura("escama_brillo")));

    static {
        for (Variante v : Variante.values()) {
            String n = "colmillo" + v.sufijo();
            COLMILLO.put(v, ITEMS.register(n, () -> new ColmilloItem(Reg.item(EndUpdate.MODID, n).stacksTo(1).rarity(Rarity.EPIC).fireResistant(), v)
                    .modelo3d(geo("colmillo"), textura(n)).brillo3d(geo("colmillo_brillo"), textura(n + "_brillo"))));
        }
        for (Variante v : Variante.values()) {
            if (v != Variante.NORMAL) {
                String n = "corazon" + v.sufijo();
                CORAZON.put(v, ITEMS.register(n, () -> new CorazonItem(Reg.item(EndUpdate.MODID, n).stacksTo(16).rarity(Rarity.RARE).fireResistant(), v)
                        .modelo3d(geo("corazon"), textura(n)).brillo3d(geo("corazon_brillo"), textura(n + "_brillo"))));
            }
        }
        for (Variante v : Variante.values()) {
            String n = "alas" + v.sufijo();
            ALAS.put(v, ITEMS.register(n, () -> new AlasItem(Reg.item(EndUpdate.MODID, n).stacksTo(1).rarity(Rarity.EPIC).fireResistant(), v)
                    .modelo3d(geo("alas_objeto"), textura(n)).brillo3d(geo("alas_objeto_brillo"), textura(n + "_brillo"))));
        }
        TABS.register("main", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.end_update")).icon(() -> new ItemStack(COLMILLO.get(Variante.NORMAL).get()))
                .displayItems((p, out) -> {
                    COLMILLO.values().forEach(i -> out.accept(i.get()));
                    ALAS.values().forEach(i -> out.accept(i.get()));
                    out.accept(ESCAMA.get());
                    CORAZON.values().forEach(i -> out.accept(i.get()));
                }).build());
    }

    private Objetos() {
    }

    private static net.minecraft.resources.ResourceLocation geo(String n) {
        return Ids.rl(EndUpdate.MODID, "geo/" + n + ".geo.json");
    }

    private static net.minecraft.resources.ResourceLocation textura(String n) {
        return Ids.rl(EndUpdate.MODID, "textures/objeto/" + n + ".png");
    }

    //#if MC >= 26.1
    //$$ public static void registrar(BusGroup bus) {
    //#else
    public static void registrar(IEventBus bus) {
    //#endif
        ITEMS.register(bus);
        TABS.register(bus);
    }

    /** Una escama del dragón. */
    public static final class EscamaItem extends CoreItem {
        EscamaItem(Properties p) {
            super(p);
        }

        @Override
        public com.axeliscore.ui.InfoCard card(ItemStack st, boolean detalle) {
            return new com.axeliscore.ui.InfoCard(st.getHoverName()).axelis().icon(st).color(0xFF000000 | Variante.NORMAL.fuerte).subtitle(Component.translatable("end_update.escama.tipo"))
                    .text(Component.translatable("end_update.escama.texto")).hint(Component.translatable("end_update.escama.uso"));
        }
    }

    /** El corazón de una variante: en la mesa de herrería le pasa su poder a un Colmillo. */
    public static final class CorazonItem extends CoreItem {
        private final Variante v;

        CorazonItem(Properties p, Variante v) {
            super(p);
            this.v = v;
        }

        @Override
        public com.axeliscore.ui.InfoCard card(ItemStack st, boolean detalle) {
            return new com.axeliscore.ui.InfoCard(st.getHoverName()).axelis().icon(st).color(0xFF000000 | v.fuerte).subtitle(Component.translatable("end_update.corazon.tipo"))
                    .text(Component.translatable("end_update.corazon." + v.id)).hint(Component.translatable("end_update.corazon.uso"));
        }
    }
}
