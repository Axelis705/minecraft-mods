package com.axeliscocktails;

import com.axeliscocktails.bar.EstacionBlock;
import com.axeliscocktails.borrachera.Borrachera;
import com.axeliscocktails.cultivo.VidBlock;
import com.axeliscocktails.flair.Flair;
import com.axeliscocktails.proceso.AlambiqueBlock;
import com.axeliscocktails.proceso.TinaBlock;
import com.axeliscocktails.registry.ModRegistry;
import com.axeliscore.AxelisCore;
import com.axeliscore.data.Actions;
import com.axeliscore.data.PlayerStore;
import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.Net;
import com.axeliscore.plat.Plat;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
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
 * Axelis Cocktails: el mod del bartender. Cultivos (vid y lúpulo en espaldera, agave, cítricos, piña, menta, café y chile), vendimia
 * con minijuego, tina de pisar, barril (vino, cerveza, licores y añejado), alambique (ron, tequila, mezcal, vodka, whisky, ginebra,
 * brandy, absenta), barra de coctelería con coctelera, show de flair, brindis y borrachera estilo GTA. Usa Axelis Core.
 */
@Mod(Cocktails.MODID)
public class Cocktails {
    public static final String MODID = "axelis_cocktails";
    public static final Logger LOGGER = LogUtils.getLogger();
    /** Canal de mensajes del mod: si cambias qué mensajes hay, sube el número. */
    public static final Net NET = new Net(MODID, "main", 1);

    public Cocktails(FMLJavaModLoadingContext context) {
        AxelisCore.use(MODID);
        //#if MC >= 26.1
        //$$ BusGroup bus = context.getModBusGroup();
        //$$ FMLCommonSetupEvent.getBus(bus).addListener(this::commonSetup);
        //#else
        IEventBus bus = context.getModEventBus();
        bus.addListener(this::commonSetup);
        //#endif
        ModRegistry.register(bus);
        Borrachera.init();
        Flair.init();
        PlayerStore.syncOnLogin(MODID);
        acciones();
        AxelisCore.onBreak(Semillas::alRomper);
        AxelisCore.onLogin(Cocktails::primeraVez);
        AxelisCore.commands(Comandos::registrar);
        // la tecla del show de flair (se registra aquí; solo hace algo en el cliente)
        com.axeliscore.ui.Teclas.nueva(MODID, "flair", 'V', () -> com.axeliscocktails.client.FlairCliente.empezar());
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(NET::done);
    }

    /** Lo que mandan los minijuegos del cliente al terminar (el servidor comprueba distancia y estado del bloque). */
    private static void acciones() {
        Actions.on(VidBlock.KEY_VENDIMIA, (p, d) -> {
            BlockPos pos = pos(d);
            if (Nbt.b(d, "cancelado") || p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 49) {
                return;
            }
            BlockState s = p.level().getBlockState(pos);
            VidBlock.cosechar(p, (ServerLevel) p.level(), pos, s, estrellas(d), true);
        });
        Actions.on(EstacionBlock.KEY_AGITAR, (p, d) -> {
            if (!Nbt.b(d, "cancelado")) {
                EstacionBlock.mezclar(p, pos(d), estrellas(d));
            }
        });
        Actions.on(TinaBlock.KEY_PISAR, (p, d) -> {
            if (Nbt.b(d, "golpe")) {
                TinaBlock.pisada(p, pos(d), Nbt.b(d, "bien"));
            } else if (!Nbt.b(d, "cancelado")) {
                TinaBlock.terminar(p, pos(d), estrellas(d));
            }
        });
        Actions.on(AlambiqueBlock.KEY_DESTILAR, (p, d) -> {
            if (Nbt.b(d, "corte")) {
                AlambiqueBlock.goteo(p, pos(d));
            } else if (Nbt.b(d, "cancelado")) {
                AlambiqueBlock.cancelar(p, pos(d));
            } else {
                AlambiqueBlock.terminar(p, pos(d), estrellas(d));
            }
        });
    }

    private static BlockPos pos(CompoundTag d) {
        return new BlockPos(Nbt.i(d, "x"), Nbt.i(d, "y"), Nbt.i(d, "z"));
    }

    private static int estrellas(CompoundTag d) {
        return Math.max(1, Math.min(5, Nbt.i(d, "estrellas")));
    }

    /** La primera vez que alguien entra le llega el recetario. */
    private static void primeraVez(ServerPlayer p) {
        CompoundTag d = PlayerStore.of(p, MODID);
        if (!Nbt.b(d, "recetario")) {
            d.putBoolean("recetario", true);
            PlayerStore.save(p, MODID);
            Plat.give(p, new ItemStack(ModRegistry.item("recetario")));
            Plat.msg(p, Component.translatable("axelis_cocktails.bienvenida"), false);
        }
    }

    /** Para las pruebas: un bloque en un lugar (con su estado por defecto). */
    public static void poner(ServerLevel l, BlockPos pos, Block b) {
        l.setBlock(pos, b.defaultBlockState(), 3);
    }
}
