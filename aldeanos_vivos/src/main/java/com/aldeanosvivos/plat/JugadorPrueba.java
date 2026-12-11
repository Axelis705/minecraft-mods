package com.aldeanosvivos.plat;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Un jugador de mentira para las pruebas del servidor (CI): abre puertas, rompe bloques y pega como uno de verdad, pero no está
 * conectado. En 1.20.1 es el de Forge; en 26.x Forge ya no lo trae, así que aquí va uno propio con una conexión que no envía nada.
 */
public final class JugadorPrueba {
    private JugadorPrueba() {
    }

    //#if MC >= 26.1
    //$$ private static final java.util.UUID ID = java.util.UUID.fromString("41c82c87-7afb-4024-ba57-13d2c99cae77");
    //$$ private static final java.util.Map<ServerLevel, ServerPlayer> YA = new java.util.WeakHashMap<>();
    //#endif

    public static ServerPlayer de(ServerLevel level) {
        //#if MC >= 26.1
        //$$ return YA.computeIfAbsent(level, Falso::new);
        //#else
        return net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
        //#endif
    }

    /**
     * ¿Es un jugador de mentira (de las pruebas o de otro mod, como los que rompen bloques solos)? Los de verdad están en la lista de
     * jugadores del servidor.
     */
    public static boolean falso(net.minecraft.world.entity.player.Player p) {
        //#if MC >= 26.1
        //$$ return !(p instanceof ServerPlayer sp) || sp instanceof Falso || sp.connection == null
        //$$         || !sp.level().getServer().getPlayerList().getPlayers().contains(sp);
        //#else
        return p instanceof net.minecraftforge.common.util.FakePlayer;
        //#endif
    }

    //#if MC >= 26.1
    //$$ private static final class Falso extends ServerPlayer {
    //$$     Falso(ServerLevel level) {
    //$$         super(level.getServer(), level, new com.mojang.authlib.GameProfile(ID, "Prueba"),
    //$$                 net.minecraft.server.level.ClientInformation.createDefault());
    //$$         this.connection = new Red(level.getServer(), this);
    //$$     }
    //$$
    //$$     @Override
    //$$     public void tick() {
    //$$     }
    //$$
    //$$     @Override
    //$$     public void awardStat(net.minecraft.stats.Stat<?> stat, int n) {
    //$$     }
    //$$ }
    //$$
    //$$ /** Una conexión que se traga todo lo que se le manda. */
    //$$ private static final class Red extends net.minecraft.server.network.ServerGamePacketListenerImpl {
    //$$     Red(net.minecraft.server.MinecraftServer server, ServerPlayer p) {
    //$$         super(server, new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND), p,
    //$$                 net.minecraft.server.network.CommonListenerCookie.createInitial(p.getGameProfile(), false));
    //$$     }
    //$$
    //$$     @Override
    //$$     public void send(net.minecraft.network.protocol.Packet<?> packet) {
    //$$     }
    //$$
    //$$     @Override
    //$$     public void send(net.minecraft.network.protocol.Packet<?> packet, io.netty.channel.ChannelFutureListener l) {
    //$$     }
    //$$
    //$$     @Override
    //$$     public void tick() {
    //$$     }
    //$$ }
    //#endif
}
