package com.celular;

import com.celular.fab.Eventos;
import com.celular.fab.Guardado;
import com.celular.net.CelularNet;
import com.mojang.logging.LogUtils;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;

/** El celular en Fabric: el mismo mod que en Forge; aquí solo cambia el arranque. */
public class Celular implements ModInitializer {
    public static final String MODID = "celular";
    public static final Logger LOGGER = LogUtils.getLogger();

    @Override
    public void onInitialize() {
        CelularReg.ITEMS.register(null);          // al tocar la clase se registra todo
        Guardado.registrar();
        CelularNet.register();
        Eventos.registrar();
    }
}
