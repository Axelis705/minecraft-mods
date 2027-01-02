package com.campanero;

import com.axeliscore.AxelisCore;
import com.axeliscore.plat.Reg;
import com.mojang.logging.LogUtils;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.slf4j.Logger;

/** El Campanero de la Última Hora: un jefe cuyo cuerpo es el reloj de la pelea ({@link Campanero}). */
@Mod(CampaneroMod.MODID)
public class CampaneroMod {
    public static final String MODID = "campanero";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final DeferredRegister<EntityType<?>> ENTIDADES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);
    public static final DeferredRegister<Item> OBJETOS = DeferredRegister.create(ForgeRegistries.ITEMS, MODID);

    public static final RegistryObject<EntityType<Campanero>> CAMPANERO = ENTIDADES.register("campanero", () -> Reg.entity(MODID, "campanero",
            EntityType.Builder.<Campanero>of(Campanero::new, MobCategory.MONSTER).sized(3.2F, 6.4F).fireImmune().clientTrackingRange(12).updateInterval(1)));
    public static final RegistryObject<EntityType<Suceso>> SUCESO = ENTIDADES.register("suceso", () -> Reg.entity(MODID, "suceso",
            EntityType.Builder.<Suceso>of(Suceso::new, MobCategory.MISC).sized(0.5F, 0.5F).fireImmune().noSave().clientTrackingRange(12).updateInterval(2)));
    public static final RegistryObject<EntityType<Eco>> ECO = ENTIDADES.register("eco", () -> Reg.entity(MODID, "eco",
            EntityType.Builder.<Eco>of(Eco::new, MobCategory.MISC).sized(0.6F, 1.8F).fireImmune().noSave().clientTrackingRange(12).updateInterval(1)));
    public static final RegistryObject<Item> BADAJO = OBJETOS.register("badajo", () -> new BadajoItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

    public CampaneroMod(FMLJavaModLoadingContext context) {
        AxelisCore.use(MODID);
        AxelisCore.estiloAxelis(MODID);
        IEventBus bus = context.getModEventBus();
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(CAMPANERO.get(), Campanero.atributos().build()));
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
                e.accept(BADAJO);
            }
        });
        ENTIDADES.register(bus);
        OBJETOS.register(bus);
        MinecraftForge.EVENT_BUS.addListener(Comandos::registrar);
        Golpes.registrar();
    }
}
