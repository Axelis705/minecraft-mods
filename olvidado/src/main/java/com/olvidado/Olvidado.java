package com.olvidado;

import com.mojang.logging.LogUtils;
//#if MC >= 26.1
//$$ import net.minecraftforge.eventbus.api.bus.BusGroup;
//#else
import net.minecraftforge.eventbus.api.IEventBus;
//#endif
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/** Lo que Minecraft olvidó: Las cosas pequeñas que Minecraft debió traer desde siempre: puertas dobles, cosecha con clic, media losa, tumba, zoom y más. */
@Mod(Olvidado.MODID)
public class Olvidado {
    public static final String MODID = "olvidado";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Olvidado(FMLJavaModLoadingContext context) {
        //#if MC >= 26.1
        //$$ BusGroup bus = context.getModBusGroup();
        //#else
        IEventBus bus = context.getModEventBus();
        //#endif
        Registro.BLOCKS.register(bus);
        Registro.BES.register(bus);
        Registro.SOUNDS.register(bus);
        Eventos.init();
        com.olvidado.plat.Net.onClient(() -> com.olvidado.client.Cliente.init(bus));
        LOGGER.info("Lo que Minecraft olvidó listo");
    }
}
