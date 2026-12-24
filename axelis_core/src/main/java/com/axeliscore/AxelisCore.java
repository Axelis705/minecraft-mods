package com.axeliscore;

import com.mojang.logging.LogUtils;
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
 * Axelis Core: la base de los mods nuevos de Axelis (personajes con animaciones, interfaz, efectos y herramientas comunes).
 * <p>
 * No se instala aparte: cada mod que lo usa lo lleva dentro (Jar-in-Jar). Si dos mods traen versiones distintas, Forge carga la más
 * nueva, por eso todo lo público debe seguir funcionando igual al subir de versión (solo se agregan cosas, no se quitan).
 */
@Mod(AxelisCore.MODID)
public class AxelisCore {
    public static final String MODID = "axelis_core";
    /** Versión del Core (la misma que la del jar). */
    public static final String VERSION = "2.1.0";
    /**
     * Nivel de la API: sube cada vez que se agrega algo público. Un mod puede comprobar {@code AxelisCore.API >= n} si necesita algo
     * nuevo (Forge ya se encarga de cargar la versión más alta que haya).
     */
    public static final int API = 26;
    public static final Logger LOGGER = LogUtils.getLogger();

    public AxelisCore(FMLJavaModLoadingContext context) {
        //#if MC >= 26.1
        //$$ BusGroup bus = context.getModBusGroup();
        //$$ FMLCommonSetupEvent.getBus(bus).addListener(this::commonSetup);
        //#else
        IEventBus bus = context.getModEventBus();
        bus.addListener(this::commonSetup);
        // con todos los mods ya cargados: menos memoria para los estados de los bloques (desde 1.21.2 el juego ya lo hace)
        bus.addListener((net.minecraftforge.fml.event.lifecycle.FMLLoadCompleteEvent e) -> com.axeliscore.rendimiento.Memoria.alTerminarDeCargar());
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(CoreCommands::register);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(CoreEvents::onLogin);
        // al final de todos: si otro mod protege el bloque (cancela), ya no llega aquí
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.LOWEST, CoreEvents::onBreak);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(CoreEvents::onServerTick);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(CoreEvents::onHurt);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(CoreEvents::onDeath);
        //#endif
        com.axeliscore.combat.Estados.init();
        // mejoras de cofres (API 19): ordenar, guardar, sacar, cofres cercanos y espacios bloqueados
        com.axeliscore.cofre.Cofres.init();
        // calidad de vida (API 21-22): rellenar la mano, avisos, dónde moriste, brújula y reloj, puertas dobles y acercar con Z
        com.axeliscore.vida.Vida.init();
        com.axeliscore.vida.Vida.teclaAcercar = com.axeliscore.ui.Teclas.nueva(MODID, "acercar", 'Z', null);
        // rendimiento (API 26): lo tapado no se dibuja, orbes unidos, menos memoria... cada cosa con su interruptor en F8
        com.axeliscore.rendimiento.Rendimiento.init();
        com.axeliscore.combat.CoreProyectiles.init();
        com.axeliscore.npc.Misiones.init();
        com.axeliscore.npc.NpcAcciones.init();
        com.axeliscore.anim.mc.EstudioServidor.init();
        com.axeliscore.vestir.Vestuario.init();
        com.axeliscore.forma.Formas.init();
        if (Ejemplos.activos()) {
            com.axeliscore.npc.CoreNpcs.init();
        }
        com.axeliscore.ui.Teclas.nueva(MODID, "diario", 'N', () -> com.axeliscore.ui.ScreenRegistry.open(com.axeliscore.npc.NpcAcciones.DIARIO));
        com.axeliscore.luz.Luces.init();
        // armas (API 16): disparar, apuntar, recargar con R
        com.axeliscore.arma.Armas.init();
        // F8: los ajustes del Core para el jugador (barra de vida de las criaturas, números de daño, tamaño de la interfaz)
        com.axeliscore.ui.Teclas.nueva(MODID, "ajustes", 297, () -> com.axeliscore.ui.ScreenRegistry.open(MODID + ":ajustes"));
        com.axeliscore.ui.Teclas.nueva(MODID, "recargar", 'R', () -> com.axeliscore.arma.client.ArmasCliente.teclaRecargar());
        com.axeliscore.registry.CoreEntities.ENTITIES.register(bus);
        com.axeliscore.registry.CoreBlocks.BLOCKS.register(bus);
        com.axeliscore.registry.CoreItems.ITEMS.register(bus);
        com.axeliscore.registry.CoreBlocks.BLOCK_ENTITIES.register(bus);
        com.axeliscore.registry.CoreItems.TABS.register(bus);
        // los objetos con modelo de Blockbench (en 26.x hay que avisarle a Minecraft antes de cargar los modelos)
        com.axeliscore.plat.Net.onClient(com.axeliscore.item.client.ObjetoModelo::registrar);
        LOGGER.info("Axelis Core {} (API {})", VERSION, API);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            com.axeliscore.net.CoreNet.register();
            com.axeliscore.arma.Armas.red();
        });
    }

    /**
     * Cada mod que usa el Core lo llama en su constructor ({@code AxelisCore.use(MODID)}): así el Core sabe quién lo usa (para el
     * comando /axeliscore, la galería y los avisos de errores).
     */
    public static void use(String modid) {
        CoreUsers.add(modid);
        LOGGER.info("{} usa {}", modid, version());
    }

    private static final java.util.Set<String> ESTILO_AXELIS = java.util.concurrent.ConcurrentHashMap.newKeySet();

    static {
        // los ejemplos del Core (el Coloso, las criaturas...) enseñan el estilo de los mods nuevos
        ESTILO_AXELIS.add(MODID);
    }

    /**
     * Los mods NUEVOS lo llaman en su constructor, junto a {@link #use}: todo lo que el Core dibuja solo para las cosas de ese mod
     * (el cuadro de "lo que miras", la barra de vida y los números de daño de sus criaturas) sale con el estilo Axelis. Los mods que
     * no lo llaman se quedan con el estilo de siempre. (Las ventanas se eligen aparte, con {@code Theme.AXELIS}.)
     */
    public static void estiloAxelis(String modid) {
        ESTILO_AXELIS.add(modid);
    }

    /**
     * ¿Hay algún mod con el estilo Axelis instalado (o están prendidos los ejemplos del Core)? Lo usa lo que es del jugador y no de
     * un mod en particular, como los íconos de sus estados arriba de los corazones.
     */
    public static boolean hayEstiloAxelis() {
        return ESTILO_AXELIS.size() > 1 || Ejemplos.activos();
    }

    /** ¿Ese mod pidió el estilo Axelis? */
    public static boolean esAxelis(String modid) {
        return modid != null && ESTILO_AXELIS.contains(modid);
    }

    /**
     * Comandos de un mod: el Core los registra junto con los suyos (en todas las versiones, sin que cada mod tenga que preocuparse por
     * cómo se registran en cada una).
     */
    public static void commands(java.util.function.Consumer<com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.CommandSourceStack>> c) {
        CoreCommands.EXTRA.add(c);
    }

    /** Algo que hacer cada vez que un jugador entra al mundo (en el servidor), igual en todas las versiones. */
    public static void onLogin(java.util.function.Consumer<net.minecraft.server.level.ServerPlayer> c) {
        CoreEvents.LOGIN.add(c);
    }

    /** Lo que se hace cuando un jugador rompe un bloque (ver {@link #onBreak}). */
    @FunctionalInterface
    public interface BreakHandler {
        void broke(net.minecraft.server.level.ServerPlayer p, net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos pos,
                net.minecraft.world.level.block.state.BlockState state);
    }

    /**
     * Algo que hacer cuando un jugador rompe un bloque (en el servidor, justo antes de que se quite), igual en todas las versiones. Solo
     * se llama si de verdad se va a romper: si otro mod lo protege, no llega.
     */
    public static void onBreak(BreakHandler h) {
        CoreEvents.BREAK.add(h);
    }

    /** Algo que hacer al final de cada tick del servidor (20 veces por segundo), igual en todas las versiones. */
    public static void onServerTick(java.util.function.Consumer<net.minecraft.server.MinecraftServer> c) {
        CoreEvents.TICK.add(c);
    }

    /** Texto con la versión, para que los mods lo muestren o lo comprueben. */
    public static String version() {
        return "Axelis Core " + VERSION + " (API " + API + ")";
    }
}
