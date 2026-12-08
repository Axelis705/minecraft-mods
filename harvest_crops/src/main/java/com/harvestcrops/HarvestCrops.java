package com.harvestcrops;

import com.axeliscore.AxelisCore;
import com.axeliscore.arma.ArmaDef;
import com.axeliscore.data.Actions;
import com.axeliscore.data.PlayerStore;
import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.Net;
import com.axeliscore.plat.Plat;
import com.harvestcrops.arma.ArmasGranja;
import com.harvestcrops.economia.Dinero;
import com.harvestcrops.economia.Mejoras;
import com.harvestcrops.granja.Granja;
import com.harvestcrops.granja.Granjas;
import com.harvestcrops.net.MsgGranja;
import com.harvestcrops.registry.ModRegistry;
import com.harvestcrops.registry.ModSounds;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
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
 * Harvest Crops Axelis: defiende tus cultivos de cuervos, plagas y jefes gigantes. Cada grupo pone su campana de la granja; un contador
 * avisa cuándo llega la siguiente oleada; con el dinero de cada quien se compran armas, mejoras y torretas. Usa Axelis Core.
 */
@Mod(HarvestCrops.MODID)
public class HarvestCrops {
    public static final String MODID = "harvest_crops";
    public static final Logger LOGGER = LogUtils.getLogger();
    /**
     * La versión de prueba (para probar rápido): los cuervos llegan cada minuto y empiezas con dinero. Es el mismo jar con el archivo
     * {@code com/harvestcrops/prueba.txt} adentro (lo agrega la herramienta que arma el jar de prueba).
     */
    public static final boolean PRUEBA = esPrueba();

    private static boolean esPrueba() {
        try {
            return HarvestCrops.class.getResource("prueba.txt") != null
                    || HarvestCrops.class.getClassLoader().getResource("com/harvestcrops/prueba.txt") != null;
        } catch (RuntimeException e) {
            return false;
        }
    }
    /** Canal de mensajes del mod: si cambias qué mensajes hay, sube el número. */
    public static final Net NET = new Net(MODID, "main", 2);
    /** Acciones de la pantalla de la campana (el servidor siempre comprueba). */
    public static final String EMPEZAR = MODID + ":empezar", PAUSAR = MODID + ":pausar", COMPRAR = MODID + ":comprar", SACAR = MODID + ":sacar",
            MEJORAR = MODID + ":mejorar", DEFENSA = MODID + ":defensa", INTERVALO = MODID + ":intervalo", AVISOS = MODID + ":avisos";

    public HarvestCrops(FMLJavaModLoadingContext context) {
        AxelisCore.use(MODID);
        if (PRUEBA) {
            LOGGER.info("HARVEST_MODO prueba: los cuervos llegan cada minuto y se empieza con dinero");
        }
        //#if MC >= 26.1
        //$$ BusGroup bus = context.getModBusGroup();
        //$$ FMLCommonSetupEvent.getBus(bus).addListener(this::commonSetup);
        //#else
        IEventBus bus = context.getModEventBus();
        bus.addListener(this::commonSetup);
        //#endif
        ArmasGranja.init();
        ModRegistry.register(bus);
        Mejoras.init();
        PlayerStore.syncOnLogin(MODID);
        AxelisCore.onServerTick(Granjas::tick);
        AxelisCore.onServerTick(com.harvestcrops.odelin.Historia::tick);
        AxelisCore.onServerTick(com.harvestcrops.tienda.Tiendas::tick);
        AxelisCore.onLogin(HarvestCrops::primeraVez);
        AxelisCore.commands(Comandos::registrar);
        // al sembrar (para que llegue Odelín)
        //#if MC >= 26.1
        //$$ net.minecraftforge.event.level.BlockEvent.EntityPlaceEvent.BUS.addListener(HarvestCrops::alPoner);
        //#else
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(HarvestCrops::alPoner);
        //#endif
        acciones();
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            NET.register(MsgGranja.class, MsgGranja::write, MsgGranja::read, (m, p) -> Net.onClient(() -> MsgGranja.recibir(m)));
            NET.register(com.harvestcrops.net.MsgGrito.class, com.harvestcrops.net.MsgGrito::write, com.harvestcrops.net.MsgGrito::read,
                    (m, p) -> Net.onClient(() -> com.harvestcrops.net.MsgGrito.recibir(m)));
            NET.done();
        });
    }

    /**
     * La primera vez: nada en las manos (todo empieza solo: al sembrar llega Odelín y da la campana y la resortera). Con
     * {@code regalo_al_entrar} en la configuración se dan al entrar, como antes.
     */
    private static void primeraVez(ServerPlayer p) {
        CompoundTag d = PlayerStore.of(p, MODID);
        if (!Nbt.b(d, "bienvenida")) {
            d.putBoolean("bienvenida", true);
            d.putBoolean("tiene_" + ArmasGranja.TIRACHINAS.id.getPath(), true);
            PlayerStore.save(p, MODID);
            if (Granjas.CFG.bool("regalo_al_entrar", false, "Dar la campana y la resortera al entrar (sin esperar a Odelín)")) {
                Plat.give(p, new ItemStack(ModRegistry.CAMPANA_ITEM.get()));
                Plat.give(p, new ItemStack(ModRegistry.get(ArmasGranja.TIRACHINAS.id.getPath())));
                Plat.msg(p, Component.translatable(MODID + ".bienvenida"), false);
            }
        }
        // versión de prueba: una vez, dinero para probar armas y torretas (también en un mundo donde ya jugabas)
        if (PRUEBA && !Nbt.b(d, "prueba_dinero")) {
            d.putBoolean("prueba_dinero", true);
            Dinero.sumar(p, 3000, "prueba");
            PlayerStore.save(p, MODID);
            Plat.msg(p, Component.translatable(MODID + ".prueba.bienvenida"), false);
        }
    }

    private static void alPoner(net.minecraftforge.event.level.BlockEvent.EntityPlaceEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getLevel() instanceof ServerLevel l && Granjas.esCultivo(e.getPlacedBlock())) {
            // la granja nace sola con los cultivos (y crece con ellos)
            Granjas.sembro(l, e.getPos(), p);
            com.harvestcrops.odelin.Historia.sembro(p, l, e.getPos(), e.getPlacedBlock());
        }
    }

    /** La granja del que usa la tienda (en la que está o la más cercana de las suyas). */
    private static Granja granjaDe(ServerPlayer p, CompoundTag d) {
        return com.harvestcrops.tienda.Tiendas.granjaDe(p);
    }

    /** ¿Puede ser dueño? El que puso la campana, o cualquiera si el dueño no está conectado. */
    private static boolean manda(ServerPlayer p, Granja g) {
        return g.dueno == null || g.dueno.equals(p.getUUID()) || Plat.server(p).getPlayerList().getPlayer(g.dueno) == null || Plat.isOp(p);
    }

    private static void acciones() {
        Actions.on(EMPEZAR, (p, d) -> {
            Granja g = granjaDe(p, d);
            if (g != null && manda(p, g)) {
                Granjas.empezarTemporada((ServerLevel) p.level(), g);
            }
        });
        Actions.on(PAUSAR, (p, d) -> {
            Granja g = granjaDe(p, d);
            if (g != null && manda(p, g)) {
                Granjas.pausar((ServerLevel) p.level(), g);
            }
        });
        Actions.on(COMPRAR, (p, d) -> comprar(p, Nbt.s(d, "arma")));
        Actions.on(SACAR, (p, d) -> sacar(p, Nbt.s(d, "arma")));
        Actions.on(MEJORAR, (p, d) -> mejorar(p, Nbt.s(d, "arma"), Nbt.s(d, "que")));
        Actions.on(DEFENSA, (p, d) -> comprarDefensa(p, Nbt.s(d, "defensa")));
        // cada cuánto llegan los cuervos (10, 20, 30 o 60 minutos): el que manda en la granja lo cambia
        Actions.on(INTERVALO, (p, d) -> {
            Granja g = granjaDe(p, d);
            if (g == null || !manda(p, g)) {
                return;
            }
            int actual = g.calmaMin > 0 ? g.calmaMin : Granjas.calma(g) / 1200;
            int sig = Granjas.INTERVALOS[0];
            for (int i = 0; i < Granjas.INTERVALOS.length; i++) {
                if (Granjas.INTERVALOS[i] == actual) {
                    sig = Granjas.INTERVALOS[(i + 1) % Granjas.INTERVALOS.length];
                }
            }
            g.calmaMin = sig;
            if (g.estado == Granja.Estado.CALMA) {
                g.falta = Math.min(g.falta, Granjas.calma(g));
            }
            Granjas.guardar(Plat.server(p));
            MsgGranja.mandar((ServerLevel) p.level(), g);
        });
        // los avisos cuando estás lejos de tu granja: prender o apagar
        Actions.on(AVISOS, (p, d) -> {
            CompoundTag datos = Dinero.datos(p);
            datos.putBoolean("sin_avisos", !Nbt.b(datos, "sin_avisos"));
            PlayerStore.save(p, MODID);
        });
    }

    public static boolean tiene(ServerPlayer p, ArmaDef a) {
        return a == ArmasGranja.TIRACHINAS || Nbt.b(Dinero.datos(p), "tiene_" + a.id.getPath());
    }

    /** Compra la siguiente arma (pide tener la anterior). */
    public static void comprar(ServerPlayer p, String nombre) {
        ArmaDef a = ArmasGranja.porNombre(nombre);
        if (a == null || tiene(p, a)) {
            return;
        }
        int i = ArmasGranja.indice(a);
        if (i > 0 && !tiene(p, ArmasGranja.TODAS.get(i - 1))) {
            Plat.msg(p, Component.translatable(MODID + ".tienda.antes"), true);
            return;
        }
        int precio = ArmasGranja.PRECIOS[i];
        if (!Dinero.pagar(p, precio)) {
            Plat.msg(p, Component.translatable(MODID + ".tienda.falta", precio - Dinero.de(p)), true);
            return;
        }
        Dinero.datos(p).putBoolean("tiene_" + a.id.getPath(), true);
        PlayerStore.save(p, MODID);
        Plat.give(p, new ItemStack(ModRegistry.get(a.id.getPath())));
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.COMPRA.get(), SoundSource.PLAYERS, 1F, 1F);
        LOGGER.info("HARVEST_COMPRA {} {} por {}", p.getGameProfile().getName(), a.id.getPath(), precio);
        com.harvestcrops.odelin.Historia.compro(p);
    }

    /** Compra una defensa (torreta o espantapájaros): llega al inventario para ponerla en la granja. */
    public static void comprarDefensa(ServerPlayer p, String id) {
        com.harvestcrops.defensa.Defensa d = com.harvestcrops.defensa.Defensa.porId(id);
        if (d == null) {
            return;
        }
        if (!Dinero.pagar(p, d.precio)) {
            Plat.msg(p, Component.translatable(MODID + ".tienda.falta", d.precio - Dinero.de(p)), true);
            return;
        }
        PlayerStore.save(p, MODID);
        Plat.give(p, new ItemStack(ModRegistry.get(d.id)));
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.COMPRA.get(), SoundSource.PLAYERS, 1F, 0.9F);
        LOGGER.info("HARVEST_COMPRA {} {} por {}", p.getGameProfile().getName(), d.id, d.precio);
    }

    /** Saca otra vez un arma que ya es suya (si la perdió). */
    public static void sacar(ServerPlayer p, String nombre) {
        ArmaDef a = ArmasGranja.porNombre(nombre);
        if (a == null || !tiene(p, a)) {
            return;
        }
        for (ItemStack st : Plat.mainAndOffhand(p.getInventory())) {
            if (st.getItem() == ModRegistry.get(a.id.getPath())) {
                return; // ya la trae
            }
        }
        Plat.give(p, new ItemStack(ModRegistry.get(a.id.getPath())));
    }

    /** Sube una mejora de un arma (daño, cargador o recarga). */
    public static void mejorar(ServerPlayer p, String nombre, String que) {
        ArmaDef a = ArmasGranja.porNombre(nombre);
        if (a == null || !tiene(p, a) || !java.util.List.of(Mejoras.DE_ARMA).contains(que)) {
            return;
        }
        int n = Mejoras.nivel(p, a, que);
        if (n >= Mejoras.MAX) {
            return;
        }
        int precio = Mejoras.precio(ArmasGranja.indice(a), n);
        if (!Dinero.pagar(p, precio)) {
            Plat.msg(p, Component.translatable(MODID + ".tienda.falta", precio - Dinero.de(p)), true);
            return;
        }
        Mejoras.subir(p, a, que);
        PlayerStore.save(p, MODID);
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.COMPRA.get(), SoundSource.PLAYERS, 1F, 1.2F);
        LOGGER.info("HARVEST_MEJORA {} {} {} -> {}", p.getGameProfile().getName(), a.id.getPath(), que, n + 1);
    }
}
