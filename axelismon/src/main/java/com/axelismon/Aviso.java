package com.axelismon;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Los avisos de Axelismon: tarjetas chicas en la orilla, nunca letras en medio de la pantalla. */
public final class Aviso {
    private Aviso() {
    }

    /** El orden es el del dibujo textures/gui/iconos.png. */
    public enum Icono {
        MONEDA, CORAZON, ESCUDO, BROTE, CANDADO, ESPADA, ESTRELLA, CALAVERA, PLUMA, RELOJ, PALOMITA, LOGO
    }

    public static final int ORO = 0xF2C14E;
    public static final int VERDE = 0x7BD66A;
    public static final int ROJO = 0xFF8B6B;
    public static final int AZUL = 0x6FC3E8;
    public static final int MORADO = 0xB58CF0;

    public static void mandar(Player quien, String clave, Icono icono, int color, String titulo, String texto, String sonido) {
        if (!(quien instanceof ServerPlayer p) || p.connection == null) {
            return;
        }
        if (ServerPlayNetworking.canSend(p, AvisoPayload.TYPE)) {
            ServerPlayNetworking.send(p, new AvisoPayload(clave, icono.ordinal(), color, titulo, texto, sonido));
        } else {
            // quien no tenga el mod en su juego lo lee en el chat
            p.sendSystemMessage(Component.literal(titulo + ": " + texto));
        }
    }

    /** Algo que no se puede hacer. */
    public static void no(Player p, String clave, String titulo, String texto) {
        mandar(p, clave, Icono.CANDADO, ROJO, titulo, texto, "aviso_no");
    }

    public static void todos(MinecraftServer s, String clave, Icono icono, int color, String titulo, String texto, String sonido) {
        s.getPlayerList().getPlayers().forEach(p -> mandar(p, clave, icono, color, titulo, texto, sonido));
    }
}
