package com.celular;

import com.celular.call.CallManager;
import com.celular.insta.Instacraft;
import com.celular.patreon.Patreon;
import com.celular.plat.Plat;
import com.celular.radio.Jams;
import com.celular.radio.Speakers;
import com.celular.radio.WorldMusic;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Eventos del servidor y los comandos (nivel de operador):
 * <ul>
 *   <li>/celular patreon agregar &lt;nombre&gt; · quitar &lt;nombre&gt; · lista</li>
 *   <li>/celular instacraft borrar &lt;jugador&gt; - borra todas sus publicaciones</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = Celular.MODID)
public final class CelularEvents {
    private CelularEvents() {
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            CallManager.logout(p);
            Instacraft.logout(p.getUUID());
            com.celular.tienda.Tiendas.logout(p.getUUID());
            com.celular.cartas.Mesas.leave(Plat.server(p), p.getUUID());
            com.celular.dibujo.Salas.leave(Plat.server(p), p.getUUID());
            com.celular.draft.Subastas.leave(Plat.server(p), p.getUUID());
            WorldMusic.logout(p.getUUID());
            Jams.leave(Plat.server(p), p.getUUID(), false);
            Speakers.logout(Plat.server(p), p.getUUID());
            com.celular.PhoneUse.logout(p);
            Bolsillo.salir(p);
            com.celular.map.Friends.logout(p.getUUID());
            com.celular.radio.PcShare.logout(p);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            Speakers.sendAll(p);
            com.celular.radio.PcShare.login(p);
            com.celular.PhoneUse.login(p);
            Bolsillo.entrar(p);
            com.celular.msg.Messages.login(p);
        }
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            Speakers.ownerGone(Plat.server(p), p.getUUID());
            Speakers.sendAll(p);
        }
    }

    /** Al revivir: el celular del bolsillo sigue ahí. */
    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            Bolsillo.entrar(p);
        }
    }

    @SubscribeEvent
    public static void onStopping(ServerStoppingEvent e) {
        CallManager.clear();
        Jams.clear();
        Speakers.clear(e.getServer());
        com.celular.radio.PcShare.clear();
        com.celular.PhoneUse.clear(e.getServer());
        com.celular.msg.Messages.stopping(e.getServer());
        com.celular.wallet.Wallet.stopping();
        com.celular.mascota.Mascotas.stopping(e.getServer());
        com.celular.cartas.Mesas.stopping();
        com.celular.dibujo.Salas.stopping();
        com.celular.draft.Subastas.stopping();
        com.celular.xcraft.Xcraft.stopping(e.getServer());
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent e) {
        CommandDispatcher<CommandSourceStack> d = e.getDispatcher();
        d.register(Commands.literal("celular").requires(s -> Plat.isOp(s))
                .then(Commands.literal("patreon")
                        .then(Commands.literal("agregar").then(Commands.argument("nombre", StringArgumentType.greedyString()).executes(c -> {
                            String n = StringArgumentType.getString(c, "nombre").trim();
                            boolean ok = !n.isEmpty() && n.length() <= 40 && Patreon.add(n);
                            Celular.LOGGER.info("Celular: Patreon agregar '{}' -> {}", n, ok);
                            c.getSource().sendSuccess(() -> Component.translatable(ok ? "celular.cmd.patreon_added" : "celular.cmd.patreon_exists", n), true);
                            return ok ? 1 : 0;
                        })))
                        .then(Commands.literal("quitar").then(Commands.argument("nombre", StringArgumentType.greedyString()).executes(c -> {
                            String n = StringArgumentType.getString(c, "nombre").trim();
                            boolean ok = Patreon.remove(n);
                            c.getSource().sendSuccess(() -> Component.translatable(ok ? "celular.cmd.patreon_removed" : "celular.cmd.patreon_missing", n), true);
                            return ok ? 1 : 0;
                        })))
                        .then(Commands.literal("lista").executes(c -> {
                            String all = String.join(", ", Patreon.list());
                            Celular.LOGGER.info("Celular: lista de Patreon: {}", all);
                            c.getSource().sendSuccess(() -> Component.translatable("celular.cmd.patreon_list", all), false);
                            return 1;
                        })))
                .then(Commands.literal("musica")
                        .then(Commands.literal("borrar").then(Commands.argument("jugador", StringArgumentType.word()).executes(c -> {
                            String n = StringArgumentType.getString(c, "jugador");
                            int k = WorldMusic.clearUploader(c.getSource().getServer(), n);
                            c.getSource().sendSuccess(() -> Component.translatable("celular.cmd.music_cleared", k, n), true);
                            return k;
                        })))
                        .then(Commands.literal("total").executes(c -> {
                            int k = WorldMusic.count(c.getSource().getServer());
                            long mb = WorldMusic.usedBytes(c.getSource().getServer()) / (1024 * 1024);
                            c.getSource().sendSuccess(() -> Component.translatable("celular.cmd.music_total", k, mb), false);
                            return k;
                        })))
                .then(Commands.literal("prueba").executes(c -> {
                    int bad = SelfTest.run(c.getSource().getServer(), t -> c.getSource().sendSuccess(() -> Component.literal(t), false));
                    return bad == 0 ? 1 : 0;
                }))
                .then(Commands.literal("tiendas")
                        .then(Commands.literal("ejemplo").executes(c -> {
                            var src = c.getSource();
                            var pos = src.getPosition();
                            String k = src.getLevel().dimension().toString();
                            int a = k.lastIndexOf(" / "), b = k.lastIndexOf(']');
                            String dim = a >= 0 && b > a ? k.substring(a + 3, b) : k;
                            int n = com.celular.tienda.Tiendas.examples(src.getServer(), pos.x, pos.y, pos.z, dim);
                            Celular.LOGGER.info("Celular: tiendas de ejemplo {}", n);
                            src.sendSuccess(() -> Component.translatable("celular.cmd.shop_examples", n), true);
                            return n;
                        }))
                        .then(Commands.literal("borrar").then(Commands.argument("jugador", StringArgumentType.word()).executes(c -> {
                            String n = StringArgumentType.getString(c, "jugador");
                            int k = com.celular.tienda.Tiendas.clearOwner(c.getSource().getServer(), n);
                            c.getSource().sendSuccess(() -> Component.translatable("celular.cmd.shop_cleared", k, n), true);
                            return k;
                        })))
                        .then(Commands.literal("total").executes(c -> {
                            int k = com.celular.tienda.Tiendas.count(c.getSource().getServer());
                            Celular.LOGGER.info("Celular: Shopcraft tiene {} tiendas", k);
                            c.getSource().sendSuccess(() -> Component.translatable("celular.cmd.shop_total", k), false);
                            return k;
                        })))
                .then(Commands.literal("mascota")
                        .then(Commands.literal("crecer").then(Commands.argument("etapa", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 3))
                                .executes(c -> com.celular.mascota.Mascotas.grow(c.getSource().getPlayerOrException(),
                                        com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "etapa")) ? 1 : 0)))
                        .then(Commands.literal("monedas").then(Commands.argument("n", com.mojang.brigadier.arguments.IntegerArgumentType.integer(-100000, 100000))
                                .executes(c -> com.celular.mascota.Mascotas.coins(c.getSource().getPlayerOrException(),
                                        com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "n")) ? 1 : 0)))
                        .then(Commands.literal("total").executes(c -> {
                            int k = com.celular.mascota.Mascotas.count(c.getSource().getServer());
                            Celular.LOGGER.info("Celular: Petcraft tiene {} equipos", k);
                            c.getSource().sendSuccess(() -> Component.translatable("celular.cmd.pet_total", k), false);
                            return k;
                        })))
                .then(Commands.literal("xcraft")
                        .then(Commands.literal("ejemplo").executes(c -> {
                            int k = com.celular.xcraft.Xcraft.examples(c.getSource().getServer(), c.getSource().getPlayerOrException());
                            Celular.LOGGER.info("Celular: posts de ejemplo de Xcraft {}", k);
                            return k;
                        }))
                        .then(Commands.literal("noticia").executes(c -> {
                            com.celular.xcraft.Xcraft.news(c.getSource().getServer(), "minecraft:bell", true, "celular.xcraft.n.test");
                            return 1;
                        }))
                        .then(Commands.literal("borrar").executes(c -> {
                            com.celular.xcraft.Xcraft.clear(c.getSource().getServer());
                            return 1;
                        }))
                        .then(Commands.literal("total").executes(c -> {
                            int k = com.celular.xcraft.Xcraft.total(c.getSource().getServer());
                            Celular.LOGGER.info("Celular: Xcraft tiene {} posts", k);
                            c.getSource().sendSuccess(() -> Component.literal("Xcraft: " + k), false);
                            return k;
                        })))
                .then(Commands.literal("instacraft")
                        .then(Commands.literal("borrar").then(Commands.argument("jugador", StringArgumentType.word()).executes(c -> {
                            String n = StringArgumentType.getString(c, "jugador");
                            int k = Instacraft.clearAuthor(c.getSource().getServer(), n);
                            c.getSource().sendSuccess(() -> Component.translatable("celular.cmd.insta_cleared", k, n), true);
                            return k;
                        })))
                        .then(Commands.literal("total").executes(c -> {
                            int k = Instacraft.count(c.getSource().getServer());
                            Celular.LOGGER.info("Celular: Instacraft tiene {} publicaciones", k);
                            c.getSource().sendSuccess(() -> Component.translatable("celular.cmd.insta_total", k), false);
                            return k;
                        }))));
    }
}
