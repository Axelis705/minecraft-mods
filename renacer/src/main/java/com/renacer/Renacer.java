package com.renacer;

import com.renacer.red.Red;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Renacer (Minecraft 1.16.5): al morir en survival no reapareces; quedas como alma, tu cuerpo y tu reliquia se quedan donde caíste, a
 * los demás les sale la misión de rescatarte y, con tu reliquia en un Altar del Renacer, vuelves a la vida.
 */
@Mod(Renacer.MODID)
public class Renacer {
    public static final String MODID = "renacer";
    public static final Logger LOGGER = LogManager.getLogger();

    public Renacer() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        Registros.registrar(bus);
        bus.addListener(this::setup);
        Muerte.init();
        Apariciones.init();
        MinecraftForge.EVENT_BUS.addListener(Comandos::registrar);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.renacer.cliente.ClienteRenacer.init(bus));
        LOGGER.info("RENACER_OK cargado");
    }

    private void setup(FMLCommonSetupEvent e) {
        e.enqueueWork(Red::init);
    }
}
