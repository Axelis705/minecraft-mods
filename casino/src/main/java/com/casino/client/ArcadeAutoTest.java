package com.casino.client;

import com.casino.Casino;
import com.casino.arcade.ArcadePacket;
import com.casino.arcade.ClawBE;
import com.casino.arcade.DuckRaceBE;
import com.casino.arcade.PachinkoBE;
import com.casino.arcade.PusherBE;
import com.casino.net.CasinoNet;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Prueba con el juego de verdad, solo para el CI (workflow "Prueba con el cliente", mod casino): se activa con
 * {@code -Dcasino.autotest=true}. Pone las máquinas de la sala recreativa en un mundo plano, juega un poco con cada una (garra,
 * empuja-monedas, pachinko y carrera de patos), toma fotos y cierra el juego. Sin esa opción no hace nada.
 */
public final class ArcadeAutoTest {
    public static final boolean ON = Boolean.getBoolean("casino.autotest");
    private static final BlockPos CLAW = new BlockPos(-3, -60, 0), PUSHER = new BlockPos(-1, -60, 0), PACH = new BlockPos(1, -60, 0),
            DUCKS = new BlockPos(3, -60, 0);

    private record Step(String name, long pause, Runnable run) {
    }

    private static final List<Step> STEPS = new ArrayList<>();
    private static int idx;
    private static long next;
    private static long joinedAt;
    private static int fails;
    private static boolean started;
    private static long waitUntil;

    private ArcadeAutoTest() {
    }

    /** Arranca el reloj de la prueba (lo llama el cliente al registrar los renderizadores). */
    static synchronized void start() {
        if (!ON || started) {
            return;
        }
        started = true;
        var ex = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "Casino-Prueba");
            t.setDaemon(true);
            return t;
        });
        ex.scheduleAtFixedRate(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc != null) {
                mc.execute(ArcadeAutoTest::tick);
            }
        }, 3000, 50, TimeUnit.MILLISECONDS);
    }

    static void log(String s) {
        Casino.LOGGER.info("AUTOTEST " + s);
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (joinedAt == 0) {
            joinedAt = now;
            next = now + 8000;
            build();
            log("inicio pasos=" + STEPS.size());
            return;
        }
        if (idx >= STEPS.size() || now < next) {
            return;
        }
        Step s = STEPS.get(idx++);
        try {
            s.run.run();
        } catch (Throwable e) {
            fails++;
            log("FALLO en " + s.name + ": " + e);
            Casino.LOGGER.error("AUTOTEST", e);
        }
        next = System.currentTimeMillis() + s.pause;
    }

    private static void add(String name, long wait, Runnable r) {
        STEPS.add(new Step(name, wait, r));
    }

    private static void check(boolean ok, String what) {
        if (!ok) {
            throw new AssertionError(what);
        }
        log("ok: " + what);
    }

    static void cmd(String c) {
        IntegratedServer s = Minecraft.getInstance().getSingleplayerServer();
        s.execute(() -> s.getCommands().performPrefixedCommand(s.createCommandSourceStack(), c));
    }

    /** Algo en el hilo del servidor, con el jugador del servidor. */
    static void onServer(Consumer<ServerPlayer> r) {
        IntegratedServer s = Minecraft.getInstance().getSingleplayerServer();
        s.execute(() -> {
            ServerPlayer p = s.getPlayerList().getPlayers().isEmpty() ? null : s.getPlayerList().getPlayers().get(0);
            if (p != null) {
                r.accept(p);
            }
        });
    }

    static <T> T be(BlockPos pos, Class<T> c) {
        var l = Minecraft.getInstance().level;
        var b = l == null ? null : l.getBlockEntity(pos);
        return c.isInstance(b) ? c.cast(b) : null;
    }

    /** Pararse en (x, y, z) mirando hacia (tx, ty, tz). */
    static void look(double x, double y, double z, double tx, double ty, double tz) {
        double dx = tx - x, dy = ty - (y + 1.62), dz = tz - z;
        float yaw = (float) (Math.atan2(dz, dx) * 180 / Math.PI) - 90F;
        float pitch = (float) (-Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180 / Math.PI);
        cmd(String.format(java.util.Locale.ROOT, "tp @a %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
        var p = Minecraft.getInstance().player;
        p.setYRot(yaw);
        p.setXRot(pitch);
        p.setYHeadRot(yaw);
    }

    static void shot(String name) {
        Consumer<NativeImage> save = img -> {
            try (NativeImage n = img) {
                int w = n.getWidth(), h = n.getHeight();
                BufferedImage bi = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
                for (int y = 0; y < h; y++) {
                    for (int x = 0; x < w; x++) {
                        //#if MC >= 1.21.2
                        //$$ int c = n.getPixel(x, y);
                        //#else
                        int abgr = n.getPixelRGBA(x, y);
                        int c = (abgr & 0xFF00FF00) | (abgr & 0xFF) << 16 | (abgr >> 16 & 0xFF);
                        //#endif
                        bi.setRGB(x, y, c & 0xFFFFFF);
                    }
                }
                Path dir = net.minecraftforge.fml.loading.FMLPaths.GAMEDIR.get().resolve("screenshots");
                Files.createDirectories(dir);
                javax.imageio.ImageIO.write(bi, "png", dir.resolve("casino_" + name + ".png").toFile());
            } catch (Exception e) {
                fails++;
                log("FALLO foto " + name + ": " + e);
            }
        };
        //#if MC >= 26.3
        //$$ Screenshot.takeScreenshot(Minecraft.getInstance().gameRenderer.mainRenderTarget(), save);
        //#elif MC >= 26.2
        //$$ log("sin foto en 26.2: " + name); // (la prueba con cliente no corre en 26.2)
        //#elif MC >= 1.21.5
        //$$ Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget(), save);
        //#else
        save.accept(Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget()));
        //#endif
        log("foto " + name);
    }

    private static void photo(String name, long wait, Runnable setup) {
        add(name, wait, setup);
        add(name + " (foto)", 300, () -> shot(name));
    }

    private static void build() {
        add("poner máquinas", 3000, () -> {
            cmd("gamerule doDaylightCycle false");
            cmd("time set 6000");
            cmd("gamemode survival @a");
            for (BlockPos p : new BlockPos[]{CLAW, PUSHER, PACH, DUCKS}) {
                String id = p == CLAW ? "claw_machine" : p == PUSHER ? "coin_pusher" : p == PACH ? "pachinko" : "duck_race";
                cmd(String.format("setblock %d %d %d casino:%s[facing=south,half=lower]", p.getX(), p.getY(), p.getZ(), id));
                cmd(String.format("setblock %d %d %d casino:%s[facing=south,half=upper]", p.getX(), p.getY() + 1, p.getZ(), id));
            }
            cmd("give @a casino:arcade_coin 64");
            cmd("give @a casino:arcade_coin 64");
        });
        photo("fila", 1500, () -> look(0.5, -60, 5.5, 0.5, -59, 0.5));
        add("hay máquinas", 100, () -> {
            check(be(CLAW, ClawBE.class) != null && be(PUSHER, PusherBE.class) != null && be(PACH, PachinkoBE.class) != null
                    && be(DUCKS, DuckRaceBE.class) != null, "las cuatro máquinas tienen su bloque-entidad");
            check(be(CLAW, ClawBE.class).n > 0, "la garra tiene premios (" + be(CLAW, ClawBE.class).n + ")");
            check(be(PUSHER, PusherBE.class).sim.n > 10, "la mesa tiene monedas (" + be(PUSHER, PusherBE.class).sim.n + ")");
        });
        // ---- garra
        photo("garra_cerca", 1200, () -> look(-2.5, -60, 2.3, -2.5, -58.9, 0.5));
        add("garra: jugar", 1200, () -> ArcadeClient.openClaw(CLAW));
        add("garra: empezó", 100, () -> {
            ClawBE c = be(CLAW, ClawBE.class);
            check(c != null && c.phase() == ClawBE.MOVE, "la garra está esperando que la muevas (fase " + (c == null ? -1 : c.phase()) + ")");
        });
        add("garra: shot hud", 300, () -> shot("garra_pantalla"));
        add("garra: mover", 1400, () -> CasinoNet.sendToServer(new ArcadePacket(ArcadePacket.CLAW_INPUT, CLAW, ClawBE.IN_D | ClawBE.IN_W)));
        add("garra: parar", 300, () -> CasinoNet.sendToServer(new ArcadePacket(ArcadePacket.CLAW_INPUT, CLAW, 0)));
        add("garra: se movió", 300, () -> {
            ClawBE c = be(CLAW, ClawBE.class);
            check(c.x > -0.2F && c.z < 0.2F, String.format(java.util.Locale.ROOT, "la garra se movió a la derecha y al fondo (%.2f, %.2f)", c.x, c.z));
            shot("garra_movida");
        });
        add("garra: bajar", 700, () -> CasinoNet.sendToServer(new ArcadePacket(ArcadePacket.CLAW_DROP, CLAW, 0)));
        add("garra: bajando", 300, () -> shot("garra_bajando"));
        add("garra: espera", 1300, () -> {
        });
        add("garra: subiendo", 300, () -> shot("garra_subiendo"));
        add("garra: espera fin", 3500, () -> {
        });
        add("garra: terminó", 300, () -> {
            ClawBE c = be(CLAW, ClawBE.class);
            check(c.phase() == ClawBE.IDLE || c.phase() == ClawBE.RELEASE, "la garra terminó su vuelta (fase " + c.phase() + ")");
            shot("garra_fin");
            ClientHooks.open(null);
        });
        // ---- empuja-monedas
        photo("empuja_mesa", 1200, () -> look(-0.5, -60, 2.0, -0.5, -59.2, 0.4));
        add("empuja: echar monedas", 4000, () -> onServer(p -> {
            PusherBE b = (PusherBE) p.level().getBlockEntity(PUSHER);
            for (int i = 0; i < 12; i++) {
                b.insert(p);
            }
        }));
        add("empuja: foto", 300, () -> shot("empuja_monedas"));
        photo("empuja_frente", 300, () -> look(-0.5, -60, 3.2, -0.5, -58.6, 0.5));
        // ---- pachinko
        add("pachinko: comprar", 800, () -> CasinoNet.sendToServer(new ArcadePacket(ArcadePacket.PACHINKO_BUY, PACH, 3)));
        photo("pachinko_tablero", 800, () -> look(1.5, -60, 2.6, 1.5, -58.9, 0.5));
        for (int i = 0; i < 10; i++) {
            final int k = i;
            add("pachinko: lanzar " + i, 450, () -> CasinoNet.sendToServer(new ArcadePacket(ArcadePacket.PACHINKO_FIRE, PACH, 350 + k * 30)));
        }
        add("pachinko: bolitas", 300, () -> {
            PachinkoBE b = be(PACH, PachinkoBE.class);
            check(!b.balls.isEmpty(), "hay bolitas en el tablero (" + b.balls.size() + ")");
            shot("pachinko_bolitas");
        });
        add("pachinko: panel", 1200, () -> ArcadeClient.openPachinko(PACH));
        add("pachinko: foto panel", 300, () -> {
            shot("pachinko_panel");
            ClientHooks.open(null);
        });
        add("pachinko: fiebre", 1500, () -> onServer(p -> {
            PachinkoBE b = (PachinkoBE) p.level().getBlockEntity(PACH);
            b.debugFever();
        }));
        add("pachinko: foto fiebre", 300, () -> shot("pachinko_fiebre"));
        // ---- carrera de patos
        photo("patos_apuestas", 1200, () -> look(3.5, -60, 2.6, 3.5, -58.6, 0.5));
        add("patos: pantalla", 1200, () -> ArcadeClient.openDucks(DUCKS));
        add("patos: foto pantalla", 300, () -> shot("patos_pantalla_apuesta"));
        add("patos: apostar", 900, () -> {
            CasinoNet.sendToServer(new ArcadePacket(ArcadePacket.DUCK_BET, DUCKS, 2));
            ClientHooks.open(null);
        });
        add("patos: arrancar", 4000, () -> onServer(p -> ((DuckRaceBE) p.level().getBlockEntity(DUCKS)).debugStart()));
        add("patos: foto carrera", 300, () -> {
            DuckRaceBE d = be(DUCKS, DuckRaceBE.class);
            check(d.phase() == DuckRaceBE.RACE, "los patos están corriendo (fase " + d.phase() + ")");
            shot("patos_carrera");
        });
        add("patos: esperar", 100, () -> waitUntil = System.currentTimeMillis() + 30000);
        add("patos: hasta el resultado", 300, () -> {
            DuckRaceBE d = be(DUCKS, DuckRaceBE.class);
            if (d.phase() != DuckRaceBE.RESULT && System.currentTimeMillis() < waitUntil) {
                idx--;   // otra vez este paso
                return;
            }
            check(d.phase() == DuckRaceBE.RESULT, "la carrera terminó (fase " + d.phase() + ")");
            shot("patos_resultado");
        });
        photo("fila_final", 1500, () -> look(0.5, -60, 5.0, 0.5, -59, 0.5));
        add("fin", 3000, () -> log("AUTOTEST_FIN fallos=" + fails));
        add("cerrar", 1000, () -> Minecraft.getInstance().stop());
    }
}
