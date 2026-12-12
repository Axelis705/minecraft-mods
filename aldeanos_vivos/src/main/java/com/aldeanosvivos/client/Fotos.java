package com.aldeanosvivos.client;

import com.aldeanosvivos.AldeanosVivos;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;

/**
 * Prueba con el juego de verdad, solo para el CI (workflow "Prueba con el cliente"): se activa con {@code -Daldeanos_vivos.autotest=true}. Entra al
 * mundo plano, corre los pasos que define {@link AutoTest}, toma las fotos (screenshots/aldeanos_vivos_*.png), escribe "AUTOTEST ..." en el registro
 * y cierra el juego. Sin esa opción no hace nada.
 */
public final class Fotos {
    public static final boolean ON = Boolean.getBoolean("aldeanos_vivos.autotest");

    /** Un paso: hace {@code r} y espera {@code espera} ms. Con {@code hasta}, primero espera (hasta {@code max} ms) a que se cumpla. */
    private record Paso(String nombre, long espera, Runnable r, java.util.function.BooleanSupplier hasta, long max) {
        Paso(String nombre, long espera, Runnable r) {
            this(nombre, espera, r, null, 0);
        }
    }

    private static final List<Paso> PASOS = new ArrayList<>();
    private static int idx;
    private static long sig, entro;
    private static boolean listo, pendiente;
    static int fotos;
    static final AtomicInteger FALLOS = new AtomicInteger(), OKS = new AtomicInteger();

    private Fotos() {
    }

    public static void log(String s) {
        AldeanosVivos.LOGGER.info("AUTOTEST " + s);
    }

    /** Arranca el reloj de la prueba (cada 50 ms en el hilo del juego). */
    public static void empezar() {
        if (!ON) {
            return;
        }
        ScheduledExecutorService ex = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "aldeanos_vivos-autotest");
            t.setDaemon(true);
            return t;
        });
        ex.scheduleAtFixedRate(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && !pendiente) {
                pendiente = true;
                mc.execute(() -> {
                    pendiente = false;
                    try {
                        tick();
                    } catch (Throwable e) {
                        FALLOS.incrementAndGet();
                        log("FALLO reloj: " + e);
                    }
                });
            }
        }, 3000, 50, TimeUnit.MILLISECONDS);
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (!listo) {
            listo = true;
            entro = now;
            sig = now + 9000; // que carguen los chunks
            AutoTest.pasos();
            log("inicio pasos=" + PASOS.size());
            return;
        }
        if (idx >= PASOS.size() || now < sig) {
            return;
        }
        Paso p = PASOS.get(idx);
        if (p.hasta != null) {
            if (desde == 0) {
                desde = now;
            }
            boolean ya;
            try {
                ya = p.hasta.getAsBoolean();
            } catch (Throwable e) {
                ya = false;
            }
            if (!ya && now - desde < p.max) {
                sig = now + 100;
                return;
            }
            log((ya ? "esperó " : "se cansó de esperar ") + p.nombre + " (" + (now - desde) + " ms)");
            desde = 0;
        }
        idx++;
        try {
            p.r.run();
        } catch (Throwable e) {
            FALLOS.incrementAndGet();
            log("FALLO en " + p.nombre + ": " + e);
            AldeanosVivos.LOGGER.error("AUTOTEST", e);
        }
        sig = System.currentTimeMillis() + p.espera;
    }

    private static long desde;

    /** Espera (hasta {@code max} ms) a que pase algo, por ejemplo algo del servidor; así la prueba no depende de lo rápido que vaya. */
    public static void hasta(String nombre, long max, java.util.function.BooleanSupplier cond) {
        PASOS.add(new Paso(nombre, 0, () -> {
        }, cond, max));
    }

    public static void paso(String nombre, long espera, Runnable r) {
        PASOS.add(new Paso(nombre, espera, r));
    }

    /** Prepara la escena, espera a que se dibuje y toma la foto (antes quita los anuncios de logros y recetas que estorben). */
    public static void foto(String nombre, long espera, Runnable preparar) {
        paso(nombre, espera, preparar);
        paso(nombre + " (limpiar)", 150, Fotos::limpiar);
        paso(nombre + " (foto)", 300, () -> shot(nombre));
    }

    /** Igual, pero sin la mano ni el HUD (como con F1): para las fotos donde lo que se enseña es el mundo. */
    public static void fotoSinHud(String nombre, long espera, Runnable preparar) {
        paso(nombre, espera, () -> {
            hud(false);
            preparar.run();
        });
        paso(nombre + " (limpiar)", 150, Fotos::limpiar);
        paso(nombre + " (foto)", 300, () -> shot(nombre));
        paso(nombre + " (hud)", 50, () -> hud(true));
    }

    /** Quita los anuncios (logros, recetas) de la esquina. */
    public static void limpiar() {
        //#if MC >= 26.3
        //$$ Minecraft.getInstance().gui.toastManager().clear();
        //#else
        Minecraft.getInstance().getToasts().clear();
        //#endif
    }

    /** Muestra u oculta el HUD y la mano (F1). */
    public static void hud(boolean ver) {
        //#if MC >= 26.3
        //$$ net.minecraft.client.gui.Hud h = Minecraft.getInstance().gui.hud;
        //$$ if (h.isHidden() == ver) {
        //$$     h.toggle();
        //$$ }
        //#else
        Minecraft.getInstance().options.hideGui = !ver;
        //#endif
    }

    /** Quita el aviso de arriba de la barra (por ejemplo, el de Minecraft al acostarse). */
    public static void limpiarAviso() {
        //#if MC >= 26.3
        //$$ Minecraft.getInstance().gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.empty(), false);
        //#else
        Minecraft.getInstance().gui.setOverlayMessage(net.minecraft.network.chat.Component.empty(), false);
        //#endif
    }

    /** Borra el chat (para que en una foto no queden renglones de pasos anteriores). */
    public static void limpiarChat() {
        //#if MC >= 26.3
        //$$ Minecraft.getInstance().gui.hud.getChat().clearMessages(false);
        //#else
        Minecraft.getInstance().gui.getChat().clearMessages(false);
        //#endif
    }

    /**
     * Reglas del mundo para las fotos: sin avisos de los comandos ni de logros en el chat, y quietos el día, el clima y los monstruos
     * (en 26.3 los comandos "gamerule doDaylightCycle" y compañía ya no existen: cambiaron de nombre).
     */
    public static void reglas() {
        reglas(false);
    }

    /**
     * Quita los slimes del mundo plano sin matarlos ({@code /kill} los parte en slimes más chicos que se quedan ahí y distraen al
     * golem o salen de fondo en las fotos).
     */
    public static void sinSlimes() {
        srv((l, p) -> {
            for (net.minecraft.world.entity.Entity e : l.getEntitiesOfClass(net.minecraft.world.entity.Entity.class,
                    new net.minecraft.world.phys.AABB(-256, -80, -256, 256, 320, 256), x -> x.getType().getDescriptionId().endsWith(".slime"))) {
                e.discard();
            }
        });
    }

    /** Igual, pero con {@code correDia} el día sigue avanzando (por ejemplo, para dormir y que amanezca). */
    public static void reglas(boolean correDia) {
        sinSlimes();
        srv((l, p) -> {
            net.minecraft.server.MinecraftServer s = l.getServer();
            //#if MC >= 26.3
            //$$ net.minecraft.world.level.gamerules.GameRules r = l.getGameRules();
            //$$ r.set(net.minecraft.world.level.gamerules.GameRules.SEND_COMMAND_FEEDBACK, false, s);
            //$$ r.set(net.minecraft.world.level.gamerules.GameRules.SHOW_ADVANCEMENT_MESSAGES, false, s);
            //$$ r.set(net.minecraft.world.level.gamerules.GameRules.ADVANCE_TIME, correDia, s);
            //$$ r.set(net.minecraft.world.level.gamerules.GameRules.ADVANCE_WEATHER, false, s);
            //$$ r.set(net.minecraft.world.level.gamerules.GameRules.SPAWN_MOBS, false, s);
            //$$ r.set(net.minecraft.world.level.gamerules.GameRules.SPAWN_MONSTERS, false, s);
            //#else
            net.minecraft.world.level.GameRules r = l.getGameRules();
            r.getRule(net.minecraft.world.level.GameRules.RULE_SENDCOMMANDFEEDBACK).set(false, s);
            r.getRule(net.minecraft.world.level.GameRules.RULE_ANNOUNCE_ADVANCEMENTS).set(false, s);
            r.getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(correDia, s);
            r.getRule(net.minecraft.world.level.GameRules.RULE_WEATHER_CYCLE).set(false, s);
            r.getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, s);
            //#endif
        });
    }

    public static void fin() {
        paso("fin", 2500, () -> log("AUTOTEST_FIN fotos=" + fotos + " ok=" + OKS.get() + " fallos=" + FALLOS.get()));
        paso("salir", 1000, () -> Minecraft.getInstance().stop());
    }

    /** Un comando como operador en el servidor del mundo (también sirve "/tp", "setblock", etc.). */
    public static void cmd(String c) {
        IntegratedServer s = Minecraft.getInstance().getSingleplayerServer();
        String cc = c.startsWith("/") ? c.substring(1) : c;
        s.execute(() -> s.getCommands().performPrefixedCommand(s.createCommandSourceStack(), cc));
    }

    /** Algo en el hilo del servidor, con su mundo y el jugador de la prueba. */
    public static void srv(BiConsumer<ServerLevel, ServerPlayer> r) {
        Minecraft mc = Minecraft.getInstance();
        IntegratedServer s = mc.getSingleplayerServer();
        java.util.UUID u = mc.player.getUUID();
        s.execute(() -> {
            ServerPlayer sp = s.getPlayerList().getPlayer(u);
            try {
                r.accept(sp == null ? s.overworld() : (ServerLevel) sp.level(), sp);
            } catch (Throwable e) {
                FALLOS.incrementAndGet();
                log("FALLO servidor: " + e);
                AldeanosVivos.LOGGER.error("AUTOTEST", e);
            }
        });
    }

    /** Una comprobación: cuenta como fallo si no se cumple (y queda en el registro). */
    public static void check(boolean ok, String que) {
        if (ok) {
            OKS.incrementAndGet();
            log("ok: " + que);
        } else {
            FALLOS.incrementAndGet();
            log("FALLO: " + que);
        }
    }

    public static void shot(String nombre) {
        screenshot(img -> {
            try (NativeImage n = img) {
                int w = n.getWidth(), h = n.getHeight();
                BufferedImage bi = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
                for (int y = 0; y < h; y++) {
                    for (int x = 0; x < w; x++) {
                        bi.setRGB(x, y, argb(n, x, y) & 0xFFFFFF);
                    }
                }
                Path dir = net.minecraftforge.fml.loading.FMLPaths.GAMEDIR.get().resolve("screenshots");
                Files.createDirectories(dir);
                javax.imageio.ImageIO.write(bi, "png", dir.resolve("aldeanos_vivos_" + nombre + ".png").toFile());
            } catch (Exception e) {
                FALLOS.incrementAndGet();
                log("FALLO foto " + nombre + ": " + e);
            }
        });
        fotos++;
        log("foto " + nombre);
    }

    private static void screenshot(java.util.function.Consumer<NativeImage> cb) {
        //#if MC >= 26.3
        //$$ Screenshot.takeScreenshot(Minecraft.getInstance().gameRenderer.mainRenderTarget(), cb);
        //#elif MC >= 1.21.5
        //$$ Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget(), cb);
        //#else
        cb.accept(Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget()));
        //#endif
    }

    private static int argb(NativeImage n, int x, int y) {
        //#if MC >= 1.21.2
        //$$ return n.getPixel(x, y);
        //#else
        int c = n.getPixelRGBA(x, y); // viene como ABGR
        return (c & 0xFF00FF00) | (c & 0xFF) << 16 | (c >> 16 & 0xFF);
        //#endif
    }

    /** Cuánto tiempo lleva la prueba (para el registro). */
    public static long ms() {
        return System.currentTimeMillis() - entro;
    }
}
