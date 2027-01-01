package com.axelismon.client;

import com.axelismon.Axelismon;
import com.axelismon.Config;
import com.axelismon.SaldoPayload;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** La esquina de la pantalla con el saldo, y el comando /hudsaldo para moverla u ocultarla. */
public final class AxelismonClient implements ClientModInitializer {
    private static final List<String> POSICIONES = List.of("arriba_izquierda", "arriba_derecha", "abajo_izquierda", "abajo_derecha");
    private static final long DURA_CAMBIO = 2500;

    private static SaldoPayload ultimo;
    /** Si se pidió el menú clásico, se respeta hasta la próxima vez que se abra el juego. */
    static boolean clasicoUnaVez;

    /** El último saldo que mandó el servidor (null si el servidor no tiene Axelismon). */
    public static SaldoPayload saldo() {
        return ultimo;
    }
    private static long cambio;
    private static long cambioDesde;

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(SaldoPayload.TYPE, (payload, context) -> {
            SaldoPayload antes = ultimo;
            if (antes != null && antes.saldo() != payload.saldo()) {
                long ahora = Util.getMillis();
                // si llegan varios cambios seguidos, se van sumando en el mismo aviso
                cambio = (ahora - cambioDesde < DURA_CAMBIO ? cambio : 0) + (payload.saldo() - antes.saldo());
                cambioDesde = ahora;
                if (payload.saldo() > antes.saldo()) {
                    Sonidos.tocar("monedas", 1f, 0.5f);
                }
            }
            ultimo = payload;
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ultimo = null;
            cambio = 0;
            Avisos.limpiar();
        });
        RelojCliente.registrar();
        VueloCliente.registrar();
        HudRenderCallback.EVENT.register(AxelismonClient::dibujar);
        HudRenderCallback.EVENT.register((g, dt) -> Avisos.dibujar(g));
        // la pantalla de inicio de Axelis Studio en lugar de la de Minecraft (se puede apagar en la config: menuPropio)
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen instanceof TitleScreen && !(screen instanceof PantallaInicio) && Config.actual.menuPropio && !clasicoUnaVez) {
                client.execute(() -> {
                    if (client.screen == screen) {
                        client.setScreen(new PantallaInicio());
                    }
                });
            }
        });
        // las pestañas de CustomNPCs (inventario, misiones) con nuestro estilo: después de que él ponga las suyas
        ResourceLocation despues = ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "despues");
        ScreenEvents.AFTER_INIT.addPhaseOrdering(Event.DEFAULT_PHASE, despues);
        ScreenEvents.AFTER_INIT.register(despues, (client, screen, w, h) -> {
            boolean npc = PestanaVentana.deCnpc(screen);
            if (npc || screen instanceof InventoryScreen) {
                PestanaVentana.cambiar(screen);
            }
            if (!Config.actual.venderObjetos && screen.getClass().getName().equals("fr.harmex.cobbledollars.common.client.gui.screen.ShopScreen")) {
                // el dinero se gana jugando, no vendiendo: sin el botón Bank (el servidor tampoco lo acepta, ver VenderMixin)
                com.axelismon.client.mixin.PantallaAccesor q = (com.axelismon.client.mixin.PantallaAccesor) screen;
                java.util.function.Predicate<Object> bank = o -> o.getClass().getName().endsWith(".BankButton");
                q.axelismon$dibujables().removeIf(bank);
                q.axelismon$hijos().removeIf(bank);
                q.axelismon$narrables().removeIf(bank);
            }
            if (npc && !(screen instanceof AbstractContainerScreen<?>)) {
                // su libro de misiones también toma los colores del estilo elegido
                ScreenEvents.beforeRender(screen).register((s, g, mx, my, dt) -> {
                    PestanaVentana.cambiar(s); // CustomNPCs rearma su pantalla por su cuenta y vuelve a poner las grises
                    Temas.empieza();
                });
                ScreenEvents.afterRender(screen).register((s, g, mx, my, dt) -> Temas.termina());
            }
        });
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(ClientCommandManager.literal("ventanas")
                    .then(ClientCommandManager.argument("estilo", StringArgumentType.word())
                            .suggests((c, b) -> SharedSuggestionProvider.suggest(Temas.NOMBRES, b))
                            .executes(c -> {
                                String e = StringArgumentType.getString(c, "estilo");
                                if (!Temas.NOMBRES.contains(e)) {
                                    c.getSource().sendError(Component.literal("Usa: normal, morado o pokemon"));
                                    return 0;
                                }
                                Temas.poner(e);
                                c.getSource().sendFeedback(Component.literal("Estilo de las ventanas: " + Temas.bonito(e)).withStyle(ChatFormatting.GRAY));
                                return 1;
                            })));
            dispatcher.register(ClientCommandManager.literal("fondomenu")
                    .then(ClientCommandManager.literal("tomar").executes(c -> {
                        Fondo.tomar();
                        return 1;
                    }))
                    .then(ClientCommandManager.literal("cual").then(ClientCommandManager.argument("especie", StringArgumentType.word()).executes(c -> {
                        Config.actual.pokemonDelMenu = StringArgumentType.getString(c, "especie").toLowerCase(java.util.Locale.ROOT);
                        Config.guardar();
                        c.getSource().sendFeedback(Component.literal("El Pokémon del menú ahora es: " + Config.actual.pokemonDelMenu).withStyle(ChatFormatting.GRAY));
                        return 1;
                    })))
                    .then(ClientCommandManager.literal("pokemon").executes(c -> {
                        Fondo.elegir("pokemon");
                        c.getSource().sendFeedback(Component.literal("El menú vuelve a su fondo de siempre.").withStyle(ChatFormatting.GRAY));
                        return 1;
                    })));
        });
        ClientTickEvents.END_CLIENT_TICK.register(Fondo::tic);
        ManoCliente.registrar();
        CupulaCliente.registrar();
        Avisos.registrar();
        PantallaCharla.registrar();
        MapaCliente.registrar();
        Marcas.registrar();
        CofreRuina.registrar();
        NubesCliente.registrar();
        Teclas.registrar();
        CajaCliente.registrar();
        com.axelismon.Cosas.TROFEOS.values().forEach(b -> net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putBlock(b, net.minecraft.client.renderer.RenderType.cutout()));
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> dispatcher.register(
                ClientCommandManager.literal("hudsaldo")
                        .executes(c -> estado(c.getSource()))
                        .then(ClientCommandManager.literal("mostrar").executes(c -> mostrar(c.getSource(), true)))
                        .then(ClientCommandManager.literal("ocultar").executes(c -> mostrar(c.getSource(), false)))
                        .then(ClientCommandManager.literal("posicion")
                                .then(ClientCommandManager.argument("donde", StringArgumentType.word())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(POSICIONES, b))
                                        .executes(c -> posicion(c.getSource(), StringArgumentType.getString(c, "donde")))))
                        .then(ClientCommandManager.literal("recargar").executes(c -> {
                            Config.cargar();
                            c.getSource().sendFeedback(Component.literal("Se volvió a leer config/axelismon.json").withStyle(ChatFormatting.GRAY));
                            return 1;
                        }))));
    }

    private static int estado(FabricClientCommandSource s) {
        Config c = Config.actual;
        s.sendFeedback(Component.literal("Saldo en pantalla: " + (c.mostrarEnPantalla ? "visible" : "oculto") + ", en " + c.posicion.replace('_', ' '))
                .withStyle(ChatFormatting.GRAY));
        s.sendFeedback(Component.literal("/hudsaldo mostrar | ocultar | posicion <arriba_izquierda|arriba_derecha|abajo_izquierda|abajo_derecha>")
                .withStyle(ChatFormatting.DARK_GRAY));
        return 1;
    }

    private static int mostrar(FabricClientCommandSource s, boolean si) {
        Config.actual.mostrarEnPantalla = si;
        Config.guardar();
        s.sendFeedback(Component.literal(si ? "Ahora se ve tu saldo en la pantalla." : "Tu saldo ya no se ve en la pantalla.").withStyle(ChatFormatting.GRAY));
        return 1;
    }

    private static int posicion(FabricClientCommandSource s, String donde) {
        if (!POSICIONES.contains(donde)) {
            s.sendError(Component.literal("Usa: arriba_izquierda, arriba_derecha, abajo_izquierda o abajo_derecha"));
            return 0;
        }
        Config.actual.posicion = donde;
        Config.actual.mostrarEnPantalla = true;
        Config.guardar();
        s.sendFeedback(Component.literal("El saldo ahora va " + donde.replace('_', ' ') + ".").withStyle(ChatFormatting.GRAY));
        return 1;
    }

    private static void dibujar(GuiGraphics g, DeltaTracker delta) {
        SaldoPayload p = ultimo;
        Config c = Config.actual;
        Minecraft mc = Minecraft.getInstance();
        if (p == null || !c.mostrarEnPantalla || mc.options.hideGui || EnBatalla.si() || mc.getDebugOverlay().showDebugScreen()) {
            return;
        }
        Font font = mc.font;
        String texto = Config.formatear(p.saldo(), p.nombre(), p.simbolo(), p.formato(), p.miles());
        int ancho = Logo.CHICA + 4 + font.width(texto);
        int alto = Logo.CHICA;
        boolean derecha = c.posicion.endsWith("derecha");
        boolean abajo = c.posicion.startsWith("abajo");
        int x = derecha ? g.guiWidth() - c.margenX - ancho : c.margenX;
        int y = abajo ? g.guiHeight() - c.margenY - alto : c.margenY;
        if (derecha && !abajo) {
            y = Math.max(y, Mapa.debajo());
        }
        if (abajo && !derecha) {
            // abajo a la izquierda está el chat: se sube un poco para no taparlo cuando está cerrado
            y -= 40;
        }
        if (c.fondo) {
            g.fill(x - 3, y - 3, x + ancho + 3, y + alto + 2, 0x90000000);
        }
        Logo.chica(g, x, y);
        g.drawString(font, texto, x + Logo.CHICA + 4, y + 2, c.color(), true);

        long hace = Util.getMillis() - cambioDesde;
        if (cambio != 0 && hace < DURA_CAMBIO) {
            String d = (cambio > 0 ? "+" : "-") + Config.formatear(Math.abs(cambio), p.nombre(), p.simbolo(), p.formato(), p.miles());
            int alfa = (int) (255 * Math.min(1.0, (DURA_CAMBIO - hace) / 600.0));
            int color = (Math.max(8, alfa) << 24) | (cambio > 0 ? 0x6BE06B : 0xFF6B6B);
            int sube = (int) (hace / 160);
            int dx = derecha ? x + ancho - font.width(d) : x + Logo.CHICA + 4;
            int dy = abajo ? y - 12 - sube : y + alto + 5 + sube;
            g.drawString(font, d, dx, dy, color, true);
        }
    }
}
