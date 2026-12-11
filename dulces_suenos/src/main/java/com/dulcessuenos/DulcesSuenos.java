package com.dulcessuenos;

import com.mojang.logging.LogUtils;
//#if MC >= 26.1
//$$ import net.minecraftforge.eventbus.api.bus.BusGroup;
//#else
import net.minecraftforge.eventbus.api.IEventBus;
//#endif
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/** Dulces sueños: Ovejitas que saltan la cerca cuando te acuestas, la cama queda revuelta al despertar (tiéndela y te sientes descansado) y bostezos que se contagian. */
@Mod(DulcesSuenos.MODID)
public class DulcesSuenos {
    public static final String MODID = "dulces_suenos";
    public static final Logger LOGGER = LogUtils.getLogger();

    public DulcesSuenos(FMLJavaModLoadingContext context) {
        //#if MC >= 26.1
        //$$ BusGroup bus = context.getModBusGroup();
        //#else
        IEventBus bus = context.getModEventBus();
        //#endif
        Registro.ITEMS.register(bus);
        Registro.SOUNDS.register(bus);
        Eventos.init();
        com.dulcessuenos.plat.Net.onClient(() -> com.dulcessuenos.client.Cliente.init(bus));
        LOGGER.info("Dulces sueños listo");
    }
}
