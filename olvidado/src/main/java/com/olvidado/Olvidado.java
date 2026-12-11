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
    /**
     * Axelis Core 2.0.1 o más nuevo ya trae estas mismas comodidades (com.axeliscore.vida, se prenden y apagan con F8): si está
     * instalado, este mod no hace nada, para que nada pase dos veces (una puerta doble que se abre y se vuelve a cerrar, dos zoom...).
     * (La tumba de este mod sí sigue: guarda en un bloque distinto; pero si el Core también guarda las cosas, se apaga igual.)
     */
    private static Boolean coreLoTrae;

    public static boolean coreLoTrae() {
        if (coreLoTrae == null) {
            boolean si = false;
            if (net.minecraftforge.fml.ModList.get().isLoaded("axelis_core")) {
                try {
                    Class.forName("com.axeliscore.vida.Vida", false, Olvidado.class.getClassLoader());
                    si = true;
                } catch (ClassNotFoundException | LinkageError e) {
                    si = false;
                }
            }
            coreLoTrae = si;
        }
        return coreLoTrae;
    }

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
        if (coreLoTrae()) {
            LOGGER.info("Lo que Minecraft olvidó: Axelis Core ya trae estas comodidades (F8 → Comodidades); este mod se queda apagado");
        } else {
            LOGGER.info("Lo que Minecraft olvidó listo");
        }
    }
}
