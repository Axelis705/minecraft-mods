package com.spiritlings;

import com.axeliscore.AxelisCore;
import com.axeliscore.data.Actions;
import com.axeliscore.data.PlayerStore;
import com.axeliscore.data.client.ClientData;
import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.Net;
import com.axeliscore.ui.ScreenRegistry;
import com.axeliscore.ui.Teclas;
import com.mojang.logging.LogUtils;
import com.spiritlings.espiritu.Elemento;
import com.spiritlings.espiritu.Espiritus;
//#if MC >= 26.1
//$$ import net.minecraftforge.eventbus.api.bus.BusGroup;
//#else
import net.minecraftforge.eventbus.api.IEventBus;
//#endif
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/**
 * Spiritlings: compañeros elementales que nacen de una semilla. Te siguen flotando, te ayudan, hacen un truco con una tecla y
 * evolucionan al llegar al nivel 10. Todo lo del servidor está en {@link Espiritus}.
 */
@Mod(Spiritlings.MODID)
public class Spiritlings {
    public static final String MODID = "spiritlings";
    public static final Logger LOGGER = LogUtils.getLogger();
    /** Canal de mensajes del mod: si cambias qué mensajes hay, sube el número. */
    public static final Net NET = new Net(MODID, "main", 1);
    /** Las teclas (para enseñar en pantalla las que el jugador tenga puestas). */
    public static Teclas.Tecla TECLA_TRUCO, TECLA_VENTANA, TECLA_LLAMAR;

    public Spiritlings(FMLJavaModLoadingContext context) {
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
        com.spiritlings.registry.ModRegistry.register(bus);
        Comandos.registrar();
        Espiritus.opciones();
        com.spiritlings.espiritu.Habilidades.init();
        // los datos del jugador se mandan solos al entrar; lo de cada tick; y lo que pide el cliente
        PlayerStore.syncOnLogin(MODID);
        AxelisCore.onLogin(Espiritus::alEntrar);
        AxelisCore.onServerTick(Espiritus::tick);
        // con Soplo a tu lado, caer no te lastima
        //#if MC >= 26.1
        //$$ net.minecraftforge.event.entity.living.LivingAttackEvent.BUS.addListener(
        //$$         (java.util.function.Predicate<net.minecraftforge.event.entity.living.LivingAttackEvent>) e -> Espiritus.sinCaida(e.getEntity(), e.getSource()));
        //#else
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.entity.living.LivingAttackEvent e) -> {
            if (Espiritus.sinCaida(e.getEntity(), e.getSource())) {
                e.setCanceled(true);
            }
        });
        //#endif
        Actions.on(Espiritus.TRUCO, (jugador, datos) -> Espiritus.truco(jugador));
        Actions.on(Espiritus.LLAMAR, (jugador, datos) -> Espiritus.alternar(jugador));
        Actions.on(Espiritus.ELEGIR, (jugador, datos) -> Espiritus.elegir(jugador, Nbt.s(datos, "e")));
        Actions.on(Espiritus.NOMBRE, (jugador, datos) -> Espiritus.nombrar(jugador, Nbt.s(datos, "e"), Nbt.s(datos, "nombre")));
        // V: el truco; B: la ventana de tus espiritines; H: llamarlo o guardarlo (se pueden cambiar en los controles)
        TECLA_TRUCO = Teclas.nueva(MODID, "truco", 'V', () -> ClientData.send(Espiritus.TRUCO));
        TECLA_VENTANA = Teclas.nueva(MODID, "ventana", 'B', () -> ScreenRegistry.open(Espiritus.PANTALLA));
        TECLA_LLAMAR = Teclas.nueva(MODID, "llamar", 'H', () -> ClientData.send(Espiritus.LLAMAR));
        // los estallidos de nacer, evolucionar y los trucos alumbran de verdad un instante
        for (Elemento e : Elemento.values()) {
            com.axeliscore.fx.Efectos.luz(MODID + ":nacer_" + e.id, 14, 12);
            com.axeliscore.fx.Efectos.luz(MODID + ":evolucion_" + e.id, 15, 16);
            com.axeliscore.fx.Efectos.luz(MODID + ":truco_" + e.id, e == Elemento.FUEGO || e == Elemento.LUZ ? 15 : 10, 10);
        }
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            // aquí se registran los mensajes de red: NET.register(Mensaje.class, Mensaje::write, Mensaje::read, (m, jugador) -> ...);
            NET.done();
        });
    }
}
