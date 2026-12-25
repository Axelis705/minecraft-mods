package com.endupdate;

import com.axeliscore.AxelisCore;
import com.axeliscore.data.Config;
import com.endupdate.dragon.Cadena;
import com.endupdate.dragon.Guardian;
import com.endupdate.dragon.Pelea;
import com.mojang.logging.LogUtils;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.slf4j.Logger;

/**
 * La End Update (nombre provisional). Por ahora: el dragón nuevo. Ya no se pelea rompiendo cristales, sino con su cadena: te cuelgas de
 * ella, te balanceas hasta enredarla en una torre y el tirón lo baja del cielo ({@link Guardian}). El portal, el huevo y las pasarelas
 * siguen siendo los de Minecraft ({@link Pelea}).
 */
@Mod(EndUpdate.MODID)
public class EndUpdate {
    public static final String MODID = "end_update";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final DeferredRegister<EntityType<?>> ENTIDADES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);
    public static final RegistryObject<EntityType<Guardian>> GUARDIAN = ENTIDADES.register("guardian", () -> EntityType.Builder
            .<Guardian>of(Guardian::new, MobCategory.MONSTER).sized(5F, 5F).fireImmune().clientTrackingRange(16).updateInterval(1).build("guardian"));
    public static final RegistryObject<EntityType<Cadena>> CADENA = ENTIDADES.register("cadena", () -> EntityType.Builder
            .<Cadena>of(Cadena::new, MobCategory.MISC).sized(2.2F, 2.2F).fireImmune().noSave().clientTrackingRange(16).updateInterval(1).build("cadena"));

    public EndUpdate(FMLJavaModLoadingContext context) {
        AxelisCore.use(MODID);
        AxelisCore.estiloAxelis(MODID);
        IEventBus bus = context.getModEventBus();
        ENTIDADES.register(bus);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(GUARDIAN.get(), Guardian.atributos().build()));
        MinecraftForge.EVENT_BUS.addListener(Pelea::alEntrar);
        MinecraftForge.EVENT_BUS.addListener(Comandos::registrar);
        dragonNuevo();
        entrada();
    }

    /** ¿El dragón hace su entrada con la cámara? */
    public static boolean entrada() {
        return Config.of(MODID).bool("entrada_de_cine", true, "La primera vez que entras, la cámara sigue al dragón mientras sale del Vacío");
    }

    /** ¿El dragón de Minecraft se cambia por el nuevo? (config/end_update.json; se puede apagar y dejar el de siempre) */
    public static boolean dragonNuevo() {
        return Config.of(MODID).bool("dragon_nuevo", true, "El dragón del End es el nuevo, con su cadena (false: el de Minecraft)");
    }
}
