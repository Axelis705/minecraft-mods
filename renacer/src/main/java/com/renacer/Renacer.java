package com.renacer;

import net.minecraftforge.fml.common.Mod;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Renacer: muerte de alma, reliquia, misión de rescate y el Altar del Renacer (Minecraft 1.16.5). */
@Mod(Renacer.MODID)
public class Renacer {
    public static final String MODID = "renacer";
    public static final Logger LOGGER = LogManager.getLogger();

    public Renacer() {
        LOGGER.info("RENACER_OK cargado");
    }
}
