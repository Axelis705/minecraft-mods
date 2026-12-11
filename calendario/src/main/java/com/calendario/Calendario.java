package com.calendario;

import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;
//#if MC >= 26.1
//$$ import net.minecraftforge.eventbus.api.bus.BusGroup;
//#else
import net.minecraftforge.eventbus.api.IEventBus;
//#endif

/**
 * Calendario: un calendario de pared que marca la fecha real. Cada jugador pone su cumpleaños al entrar y aparece en el calendario de
 * todos, junto con las fechas importantes del mundo; en tu cumpleaños hay fiesta (fuegos artificiales, pastel y gorro de fiesta).
 */
@Mod(Calendario.MODID)
public class Calendario {
    public static final String MODID = "calendario";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Calendario(FMLJavaModLoadingContext context) {
        //#if MC >= 26.1
        //$$ BusGroup bus = context.getModBusGroup();
        //$$ FMLCommonSetupEvent.getBus(bus).addListener(this::comun);
        //#else
        IEventBus bus = context.getModEventBus();
        bus.addListener(this::comun);
        //#endif
        Registro.BLOCKS.register(bus);
        Registro.ITEMS.register(bus);
        Registro.SOUNDS.register(bus);
        Registro.TABS.register(bus);
        Eventos.init();
        com.calendario.plat.Net.onClient(() -> com.calendario.client.Cliente.init(bus));
        LOGGER.info("Calendario listo");
    }

    private void comun(FMLCommonSetupEvent e) {
        e.enqueueWork(Red::registrar);
    }
}
