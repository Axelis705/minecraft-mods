package com.endupdate;

import com.axeliscore.AxelisCore;
import com.axeliscore.data.Config;
import com.axeliscore.plat.Reg;
import com.endupdate.dragon.Cadena;
import com.endupdate.dragon.Guardian;
import com.endupdate.dragon.Pelea;
import com.mojang.logging.LogUtils;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
//#if MC >= 26.1
//$$ import net.minecraftforge.eventbus.api.bus.BusGroup;
//#else
import net.minecraftforge.eventbus.api.IEventBus;
//#endif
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
    public static final RegistryObject<EntityType<Guardian>> GUARDIAN = ENTIDADES.register("guardian", () -> Reg.entity(MODID, "guardian", EntityType.Builder
            .<Guardian>of(Guardian::new, MobCategory.MONSTER).sized(5F, 5F).fireImmune().clientTrackingRange(16).updateInterval(1)));
    public static final RegistryObject<EntityType<Cadena>> CADENA = ENTIDADES.register("cadena", () -> Reg.entity(MODID, "cadena", EntityType.Builder
            .<Cadena>of(Cadena::new, MobCategory.MISC).sized(2.2F, 2.2F).fireImmune().noSave().clientTrackingRange(16).updateInterval(1)));

    public static final RegistryObject<EntityType<com.endupdate.dragon.Efecto>> EFECTO = ENTIDADES.register("efecto", () -> Reg.entity(MODID, "efecto", EntityType.Builder
            .<com.endupdate.dragon.Efecto>of(com.endupdate.dragon.Efecto::new, MobCategory.MISC).sized(1F, 1F).fireImmune().noSave().clientTrackingRange(16).updateInterval(1)));
    public static final RegistryObject<EntityType<com.endupdate.dragon.Campana>> CAMPANA = ENTIDADES.register("campana", () -> Reg.entity(MODID, "campana", EntityType.Builder
            .<com.endupdate.dragon.Campana>of(com.endupdate.dragon.Campana::new, MobCategory.MISC).sized(3.4F, 4F).fireImmune().clientTrackingRange(12)));

    public EndUpdate(FMLJavaModLoadingContext context) {
        AxelisCore.use(MODID);
        AxelisCore.estiloAxelis(MODID);
        //#if MC >= 26.1
        //$$ BusGroup bus = context.getModBusGroup();
        //$$ net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent.getBus(bus).addListener(e -> e.enqueueWork(com.endupdate.objeto.Aletazo::red));
        //$$ EntityAttributeCreationEvent.BUS.addListener(e -> e.put(GUARDIAN.get(), Guardian.atributos().build()));
        //$$ net.minecraftforge.event.entity.EntityJoinLevelEvent.BUS.addListener(
        //$$         (java.util.function.Predicate<net.minecraftforge.event.entity.EntityJoinLevelEvent>) e -> Pelea.alEntrar(e.getEntity(), e.getLevel()));
        //$$ net.minecraftforge.event.RegisterCommandsEvent.BUS.addListener(Comandos::registrar);
        //#else
        IEventBus bus = context.getModEventBus();
        bus.addListener((net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent e) -> e.enqueueWork(com.endupdate.objeto.Aletazo::red));
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(GUARDIAN.get(), Guardian.atributos().build()));
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.entity.EntityJoinLevelEvent e) -> {
            if (Pelea.alEntrar(e.getEntity(), e.getLevel())) {
                e.setCanceled(true);
            }
        });
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(Comandos::registrar);
        //#endif
        com.axeliscore.AxelisCore.onServerTick(com.endupdate.dragon.Pelea::tick);
        com.axeliscore.AxelisCore.onServerTick(com.endupdate.dragon.Espectador::tick);
        com.axeliscore.AxelisCore.onServerTick(com.endupdate.objeto.Aletazo::tick);
        com.endupdate.faro.Faros.registrar(bus);
        ENTIDADES.register(bus);
        com.endupdate.dragon.Reglas.registrar();
        com.endupdate.dragon.Espectador.registrar();
        com.endupdate.objeto.Objetos.registrar(bus);
        dragonNuevo();
        entrada();
    }

    /** Le da uno de los logros del mod (data/end_update/advancements). */
    public static void logro(net.minecraft.server.level.ServerPlayer p, String id) {
        logro(p, id, "hecho");
    }

    public static void logro(net.minecraft.server.level.ServerPlayer p, String id, String criterio) {
        com.axeliscore.data.Logros.dar(p, com.axeliscore.plat.Ids.rl(MODID, id), criterio);
    }

    /** ¿El dragón hace su entrada con la cámara? */
    public static boolean entrada() {
        return Config.of(MODID).bool("entrada_de_cine", true, "La primera vez que entras, la cámara sigue al dragón mientras llega del cielo");
    }

    /** ¿El dragón de Minecraft se cambia por el nuevo? (config/end_update.json; se puede apagar y dejar el de siempre) */
    public static boolean dragonNuevo() {
        return Config.of(MODID).bool("dragon_nuevo", true, "El dragón del End es el nuevo, con su cadena (false: el de Minecraft)");
    }
}
