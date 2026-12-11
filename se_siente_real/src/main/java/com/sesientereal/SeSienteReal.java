package com.sesientereal;

import com.mojang.logging.LogUtils;
//#if MC >= 26.1
//$$ import net.minecraftforge.eventbus.api.bus.BusGroup;
//#else
import net.minecraftforge.eventbus.api.IEventBus;
//#endif
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/** Se siente real: Vértigo al asomarte a un precipicio, la nieve que se te va juntando encima si te quedas quieto, tu aliento en el frío y el eco de tus palabras en las cuevas. */
@Mod(SeSienteReal.MODID)
public class SeSienteReal {
    public static final String MODID = "se_siente_real";
    public static final Logger LOGGER = LogUtils.getLogger();

    public SeSienteReal(FMLJavaModLoadingContext context) {
        //#if MC >= 26.1
        //$$ BusGroup bus = context.getModBusGroup();
        //#else
        IEventBus bus = context.getModEventBus();
        //#endif
        Config.cargar();
        Registro.SOUNDS.register(bus);
        Eventos.init();
        com.sesientereal.plat.Net.onClient(() -> com.sesientereal.client.Cliente.init(bus));
        LOGGER.info("Se siente real listo");
    }
}
