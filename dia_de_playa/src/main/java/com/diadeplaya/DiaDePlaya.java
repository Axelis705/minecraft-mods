package com.diadeplaya;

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
 * Día de playa: castillos de arena con cubeta, moldes, conchas y banderitas, y dibujos en la arena con un palo que se ven de verdad (el
 * agua, la lluvia y los pasos los borran).
 */
@Mod(DiaDePlaya.MODID)
public class DiaDePlaya {
    public static final String MODID = "dia_de_playa";
    public static final Logger LOGGER = LogUtils.getLogger();

    public DiaDePlaya(FMLJavaModLoadingContext context) {
        //#if MC >= 26.1
        //$$ BusGroup bus = context.getModBusGroup();
        //#else
        IEventBus bus = context.getModEventBus();
        //#endif
        Config.cargar();
        Registro.BLOCKS.register(bus);
        Registro.ITEMS.register(bus);
        Registro.SOUNDS.register(bus);
        Registro.TABS.register(bus);
        Registro.BES.register(bus);
        Red.registrar();
        Eventos.init();
        com.diadeplaya.plat.Net.onClient(() -> com.diadeplaya.client.Cliente.init(bus));
        LOGGER.info("Día de playa listo");
    }
}
