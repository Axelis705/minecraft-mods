package com.aldeanosvivos;

import com.mojang.logging.LogUtils;
//#if MC >= 26.1
//$$ import net.minecraftforge.eventbus.api.bus.BusGroup;
//#else
import net.minecraftforge.eventbus.api.IEventBus;
//#endif
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/**
 * Aldeanos con vida: los niños aldeanos juegan a las escondidas (y tú puedes buscarlos), los aldeanos se sientan en las orillas a mirar
 * el horizonte cuando se pone el sol, y el golem de hierro juega con los niños y regala flores.
 */
@Mod(AldeanosVivos.MODID)
public class AldeanosVivos {
    public static final String MODID = "aldeanos_vivos";
    public static final Logger LOGGER = LogUtils.getLogger();

    public AldeanosVivos(FMLJavaModLoadingContext context) {
        //#if MC >= 26.1
        //$$ BusGroup bus = context.getModBusGroup();
        //#else
        IEventBus bus = context.getModEventBus();
        //#endif
        Config.cargar();
        Registro.ENTITIES.register(bus);
        Registro.ITEMS.register(bus);
        Registro.TABS.register(bus);
        Eventos.init();
        com.aldeanosvivos.plat.Net.onClient(() -> com.aldeanosvivos.client.Cliente.init(bus));
        LOGGER.info("Aldeanos con vida listo");
    }
}
