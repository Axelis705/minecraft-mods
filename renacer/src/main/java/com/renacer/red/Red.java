package com.renacer.red;

import com.renacer.Renacer;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.network.NetworkDirection;
import net.minecraftforge.fml.network.NetworkRegistry;
import net.minecraftforge.fml.network.PacketDistributor;
import net.minecraftforge.fml.network.simple.SimpleChannel;

import java.util.Optional;

/** El canal del mod: lo que el servidor le cuenta a cada jugador (almas y misiones, cámara del ritual, destello al renacer). */
public final class Red {
    private static final String VERSION = "2";
    public static final SimpleChannel CANAL = NetworkRegistry.newSimpleChannel(new ResourceLocation(Renacer.MODID, "main"), () -> VERSION,
            VERSION::equals, VERSION::equals);

    private Red() {
    }

    public static void init() {
        int i = 0;
        CANAL.registerMessage(i++, MsgAlmas.class, MsgAlmas::escribir, MsgAlmas::leer, MsgAlmas::manejar,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CANAL.registerMessage(i++, MsgRitual.class, MsgRitual::escribir, MsgRitual::leer, MsgRitual::manejar,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CANAL.registerMessage(i++, MsgDestello.class, MsgDestello::escribir, MsgDestello::leer, MsgDestello::manejar,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CANAL.registerMessage(i++, MsgAccion.class, MsgAccion::escribir, MsgAccion::leer, MsgAccion::manejar,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    public static void a(ServerPlayerEntity p, Object msg) {
        if (p.connection != null && !(p instanceof net.minecraftforge.common.util.FakePlayer)) {
            CANAL.send(PacketDistributor.PLAYER.with(() -> p), msg);
        }
    }
}
