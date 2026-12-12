package com.animalesvivos;

import com.mojang.logging.LogUtils;
//#if MC >= 26.1
//$$ import net.minecraftforge.eventbus.api.bus.BusGroup;
//#else
import net.minecraftforge.eventbus.api.IEventBus;
//#endif
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/** Animales con vida: Pollitos que te siguen en fila, gallinas que te picotean si les quitas un huevo, ovejas que se mojan con la lluvia y se sacuden, y mascotas que te dan la bienvenida aunque estén sentadas. */
@Mod(AnimalesVivos.MODID)
public class AnimalesVivos {
    public static final String MODID = "animales_vivos";
    public static final Logger LOGGER = LogUtils.getLogger();

    public AnimalesVivos(FMLJavaModLoadingContext context) {
        //#if MC >= 26.1
        //$$ BusGroup bus = context.getModBusGroup();
        //#else
        IEventBus bus = context.getModEventBus();
        //#endif
        Config.cargar();
        Registro.SOUNDS.register(bus);
        Red.registrar();
        Eventos.init();
        com.animalesvivos.plat.Net.onClient(() -> com.animalesvivos.client.Cliente.init(bus));
        LOGGER.info("Animales con vida listo");
    }
}
