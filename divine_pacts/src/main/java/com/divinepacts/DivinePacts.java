package com.divinepacts;

import com.axeliscore.AxelisCore;
import com.axeliscore.plat.Net;
import com.mojang.logging.LogUtils;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
//#if MC >= 26.1
//$$ import net.minecraftforge.eventbus.api.bus.BusGroup;
//#else
import net.minecraftforge.eventbus.api.IEventBus;
//#endif
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/** Divine Pacts: Elige a tu dios: dones, cargas y una marca que crece con su favor */
@Mod(DivinePacts.MODID)
public class DivinePacts {
    /** La tecla del poder (para enseñar en pantalla la que el jugador tenga puesta). */
    public static com.axeliscore.ui.Teclas.Tecla TECLA_PODER;
    public static final String MODID = "divine_pacts";
    public static final Logger LOGGER = LogUtils.getLogger();
    /** Canal de mensajes del mod: si cambias qué mensajes hay, sube el número. */
    public static final Net NET = new Net(MODID, "main", 1);

    public DivinePacts(FMLJavaModLoadingContext context) {
        AxelisCore.use(MODID);
        // estilo Axelis: lo que el Core dibuja para las cosas de este mod sale con la interfaz propia (axelis_core/docs/RECETAS.md)
        AxelisCore.estiloAxelis(MODID);
        //#if MC >= 26.1
        //$$ BusGroup bus = context.getModBusGroup();
        //$$ FMLCommonSetupEvent.getBus(bus).addListener(this::commonSetup);
        //#else
        IEventBus bus = context.getModEventBus();
        bus.addListener(this::commonSetup);
        //#endif
        com.divinepacts.registry.ModRegistry.register(bus);
        com.divinepacts.pacto.Comandos.registrar();
        // el pacto: datos del jugador (se mandan solos al entrar), elegir dios, usar el poder y lo de cada segundo
        com.axeliscore.data.PlayerStore.syncOnLogin(MODID);
        AxelisCore.onLogin(com.divinepacts.pacto.Pactos::alEntrar);
        AxelisCore.onServerTick(com.divinepacts.pacto.Pactos::tick);
        AxelisCore.onBreak((jugador, mundo, pos, bloque) -> com.divinepacts.pacto.Dioses.alRomper(jugador, bloque));
        com.axeliscore.data.Actions.on(com.divinepacts.pacto.Pactos.PODER, (jugador, datos) -> com.divinepacts.pacto.Pactos.poder(jugador));
        com.axeliscore.data.Actions.on(com.divinepacts.pacto.Pactos.ELEGIR, (jugador, datos) -> {
            // solo se elige una vez desde la ventana; cambiar de dios será en el altar (con su costo)
            com.divinepacts.pacto.Dios d = com.divinepacts.pacto.Dioses.de(com.axeliscore.plat.Nbt.s(datos, "dios"));
            if (d != null && com.divinepacts.pacto.Pactos.dios(jugador) == null) {
                com.divinepacts.pacto.Pactos.elegir(jugador, d);
            }
        });
        com.axeliscore.data.Actions.on(com.divinepacts.pacto.Pactos.CAMBIAR, (jugador, datos) -> com.divinepacts.pacto.Pactos.cambiar(jugador,
                com.divinepacts.pacto.Dioses.de(com.axeliscore.plat.Nbt.s(datos, "dios"))));
        // G: la ventana del pacto; C: el poder del dios (se puede cambiar en los controles)
        com.axeliscore.ui.Teclas.nueva(MODID, "pacto", 'G', () -> com.axeliscore.ui.ScreenRegistry.open(com.divinepacts.pacto.Pactos.PANTALLA));
        TECLA_PODER = com.axeliscore.ui.Teclas.nueva(MODID, "invocar", 'C',
                () -> com.axeliscore.data.client.ClientData.send(com.divinepacts.pacto.Pactos.PODER));
        // los efectos de rayo, sol y fuego alumbran de verdad el lugar un instante
        for (String luz : new String[] {"thor_blanco", "zeus", "zeus_rayo", "ra", "ignar", "atenea", "lithara"}) {
            com.axeliscore.fx.Efectos.luz(MODID + ":" + luz, 14, 8);
        }
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            // aquí se registran los mensajes de red: NET.register(Mensaje.class, Mensaje::write, Mensaje::read, (m, jugador) -> ...);
            NET.done();
        });
    }
}
