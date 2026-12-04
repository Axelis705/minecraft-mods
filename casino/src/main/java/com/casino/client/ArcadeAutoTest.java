package com.casino.client;

import com.casino.Casino;
import com.casino.arcade.ArcadePacket;
import com.casino.arcade.ClawBE;
import com.casino.arcade.DuckRaceBE;
import com.casino.arcade.HoopBE;
import com.casino.arcade.MoleBE;
import com.casino.arcade.SkeeBE;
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
 * empuja-monedas, carrera de patos, canasta y topo), toma fotos y cierra el juego. Sin esa opción no hace nada.
 */
public final class ArcadeAutoTest {
    public static final boolean ON = Boolean.getBoolean("casino.autotest");
    private static final BlockPos CLAW = new BlockPos(-4, -60, 0), PUSHER = new BlockPos(-2, -60, 0), DUCKS = new BlockPos(2, -60, 0),
            HOOP = new BlockPos(6, -60, 0), MOLE = new BlockPos(10, -60, 0),
            SKEE = new BlockPos(14, -60, 0);

    private record Step(String name, long pause, Runnable run) {
    }

    private static final List<Step> STEPS = new ArrayList<>();
    private static int idx;
    private static long next;
    private static long joinedAt;
    private static int fails;
    private static boolean started;
    private static long waitUntil;
    private static int hogFrom;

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
        if (mc.player == null && ClientScreens.current() != null) {
            skipWarning(ClientScreens.current());
        }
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

    private static long warnedAt;

    /**
     * Desde 1.21 el mundo de prueba (con las estructuras del casino) abre con el aviso de "ajustes experimentales" y se queda ahí:
     * se aprieta "Sé lo que hago" (se busca el botón por su texto traducible y se aprieta por reflexión: cambia entre versiones).
     */
    private static void skipWarning(net.minecraft.client.gui.screens.Screen screen) {
        long now = System.currentTimeMillis();
        if (now - warnedAt < 1000) {
            return;
        }
        warnedAt = now;
        for (Object o : screen.children()) {
            if (!(o instanceof net.minecraft.client.gui.components.AbstractWidget w)) {
                continue;
            }
            if (!(w.getMessage().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tc)
                    || !"selectWorld.backupJoinSkipButton".equals(tc.getKey())) {
                continue;
            }
            for (Class<?> c = w.getClass(); c != null; c = c.getSuperclass()) {
                for (java.lang.reflect.Method m : c.getDeclaredMethods()) {
                    if (m.getName().equals("onPress") && m.getParameterCount() <= 1) {
                        try {
                            m.setAccessible(true);
                            m.invoke(w, m.getParameterCount() == 0 ? new Object[0] : new Object[]{null});
                            log("aviso de ajustes experimentales: seguir");
                            return;
                        } catch (Exception e) {
                            log("no pude apretar el aviso: " + e);
                        }
                    }
                }
            }
        }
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
            cmd("difficulty peaceful");   // en el mundo plano salen slimes: no queremos que maten al jugador a media prueba
            for (BlockPos p : new BlockPos[]{CLAW, PUSHER}) {
                String id = p == CLAW ? "claw_machine" : "coin_pusher";
                cmd(String.format("setblock %d %d %d casino:%s[facing=south,half=lower]", p.getX(), p.getY(), p.getZ(), id));
                cmd(String.format("setblock %d %d %d casino:%s[facing=south,half=upper]", p.getX(), p.getY() + 1, p.getZ(), id));
            }
            // la carrera de patos ocupa 3 de ancho (mirando al sur, la izquierda del jugador queda al oeste)
            for (int part = 0; part < 3; part++) {
                int x = DUCKS.getX() - 1 + part;
                cmd(String.format("setblock %d %d %d casino:duck_race[facing=south,half=upper,part=%d]", x, DUCKS.getY() + 1, DUCKS.getZ(), part));
                if (part != 1) {
                    cmd(String.format("setblock %d %d %d casino:duck_race[facing=south,half=lower,part=%d]", x, DUCKS.getY(), DUCKS.getZ(), part));
                }
            }
            cmd(String.format("setblock %d %d %d casino:duck_race[facing=south,half=lower,part=1]", DUCKS.getX(), DUCKS.getY(), DUCKS.getZ()));
            // la canasta: dos de fondo (mirando al sur, el bloque de atrás queda al norte)
            for (int part = 1; part >= 0; part--) {
                int z = HOOP.getZ() - part;
                cmd(String.format("setblock %d %d %d casino:hoop_machine[facing=south,half=upper,part=%d]", HOOP.getX(), HOOP.getY() + 1, z, part));
                cmd(String.format("setblock %d %d %d casino:hoop_machine[facing=south,half=lower,part=%d]", HOOP.getX(), HOOP.getY(), z, part));
            }
            cmd(String.format("setblock %d %d %d casino:mole_machine[facing=south,half=lower]", MOLE.getX(), MOLE.getY(), MOLE.getZ()));
            cmd(String.format("setblock %d %d %d casino:mole_machine[facing=south,half=upper]", MOLE.getX(), MOLE.getY() + 1, MOLE.getZ()));
            for (int part = 1; part >= 0; part--) {
                int z = SKEE.getZ() - part;
                cmd(String.format("setblock %d %d %d casino:skee_ball[facing=south,half=upper,part=%d]", SKEE.getX(), SKEE.getY() + 1, z, part));
                cmd(String.format("setblock %d %d %d casino:skee_ball[facing=south,half=lower,part=%d]", SKEE.getX(), SKEE.getY(), z, part));
            }
            cmd("give @a casino:arcade_coin 64");
            cmd("give @a casino:arcade_coin 64");
        });
        photo("fila", 1500, () -> look(-0.5, -60, 5.5, -0.5, -59, 0.5));
        add("hay máquinas", 100, () -> {
            check(be(CLAW, ClawBE.class) != null && be(PUSHER, PusherBE.class) != null && be(DUCKS, DuckRaceBE.class) != null,
                    "las tres máquinas tienen su bloque-entidad");
            check(be(CLAW, ClawBE.class).n > 0, "la garra tiene premios (" + be(CLAW, ClawBE.class).n + ")");
            check(be(PUSHER, PusherBE.class).sim.n > 40, "la mesa tiene monedas (" + be(PUSHER, PusherBE.class).sim.n + ")");
        });
        // ---- garra: el personaje camina a la palanca y la cámara se pone detrás de su hombro
        photo("garra_cerca", 1200, () -> look(-3.0, -60, 3.0, -3.5, -58.9, 0.5));
        photo("garra_peluches", 300, () -> look(-3.5, -59.25, 1.25, -3.5, -59.05, 0.4));
        add("garra: jugar", 2500, () -> ArcadeClient.openClaw(CLAW));
        add("garra: empezó", 100, () -> {
            ClawBE c = be(CLAW, ClawBE.class);
            check(c != null && c.phase() == ClawBE.MOVE, "la garra está esperando que la muevas (fase " + (c == null ? -1 : c.phase()) + ")");
            var pl = Minecraft.getInstance().player;
            double d = Math.hypot(pl.getX() - (CLAW.getX() + 0.5), pl.getZ() - (CLAW.getZ() + 0.5 + ClawView.STAND_Z));
            check(d < 0.3, String.format(java.util.Locale.ROOT, "el personaje caminó hasta los controles (a %.2f)", d));
        });
        add("garra: foto cámara", 300, () -> shot("garra_camara"));
        add("garra: palanca", 1600, () -> ClawScreen.test(1F, -0.8F));
        add("garra: se movió", 300, () -> {
            ClawBE c = be(CLAW, ClawBE.class);
            check(c.x > -0.2F && c.z < 0.2F, String.format(java.util.Locale.ROOT, "la palanca movió la garra a la derecha y al fondo (%.2f, %.2f)", c.x, c.z));
            shot("garra_palanca");
        });
        add("garra: palanca izquierda", 800, () -> ClawScreen.test(-1F, 0F));
        add("garra: foto izquierda", 300, () -> {
            shot("garra_palanca_izq");
            ClawScreen.test(0F, 0F);
        });
        add("garra: botón", 250, () -> CasinoNet.sendToServer(new ArcadePacket(ArcadePacket.CLAW_DROP, CLAW, 0)));
        add("garra: foto botón", 500, () -> shot("garra_boton"));
        add("garra: bajando", 300, () -> shot("garra_bajando"));
        add("garra: espera", 1300, () -> {
        });
        add("garra: subiendo", 300, () -> shot("garra_subiendo"));
        add("garra: espera fin", 4500, () -> ClawScreen.test(Float.NaN, Float.NaN));
        add("garra: terminó", 300, () -> {
            ClawBE c = be(CLAW, ClawBE.class);
            check(c.phase() == ClawBE.IDLE || c.phase() == ClawBE.RELEASE, "la garra terminó su vuelta (fase " + c.phase() + ")");
            shot("garra_fin");
            ClientHooks.open(null);
        });
        add("garra: cámara de vuelta", 1500, () -> {
        });
        photo("garra_ventanita_antes", 600, () -> look(-3.5, -60, 2.2, -3.72, -59.55, 0.5));
        add("garra: gana", 700, () -> onServer(p -> ((ClawBE) p.level().getBlockEntity(CLAW)).debugWin(p)));
        add("garra: foto premio", 300, () -> {
            check(be(CLAW, ClawBE.class).winAt > 0, "la garra celebró el premio");
            shot("garra_premio");
        });
        photo("garra_otro_lado", 300, () -> look(-1.8, -60, 2.2, -3.5, -59.0, 1.2));
        // ---- empuja-monedas de dos pisos
        photo("empuja_mesa", 1200, () -> look(-1.5, -60, 2.0, -1.5, -59.2, 0.3));
        add("empuja: mirar la ranura", 900, () -> look(-1.2, -59.8, 1.6, -1.17, -59.2, 0.95));
        add("empuja: echar monedas", 120, () -> onServer(p -> {
            PusherBE b = (PusherBE) p.level().getBlockEntity(PUSHER);
            for (int i = 0; i < 10; i++) {
                b.insert(p);
            }
        }));
        add("empuja: foto ranura", 500, () -> {
            shot("empuja_ranura");
            look(-1.5, -60, 2.0, -1.5, -59.2, 0.3);
        });
        add("empuja: foto péndulo", 300, () -> {
            check(be(PUSHER, PusherBE.class).sim.fn > 0, "hay monedas bajando por el péndulo (" + be(PUSHER, PusherBE.class).sim.fn + ")");
            shot("empuja_pendulo");
        });
        add("empuja: espera", 3500, () -> {
        });
        add("empuja: foto", 300, () -> shot("empuja_monedas"));
        add("empuja: BONUS", 1200, () -> onServer(p -> ((PusherBE) p.level().getBlockEntity(PUSHER)).debugBonus(15)));
        add("empuja: foto pantalla", 300, () -> shot("empuja_bonus_girando"));
        add("empuja: espera premio", 2600, () -> {
        });
        add("empuja: foto lluvia", 300, () -> shot("empuja_bonus_lluvia"));
        photo("empuja_frente", 2500, () -> look(-1.5, -60, 3.0, -1.5, -59.3, 0.5));
        photo("empuja_arriba", 300, () -> look(-1.5, -59.2, 1.3, -1.5, -59.2, 0.1));
        // ---- carrera de patos (feria, 3 de ancho)
        photo("patos_apuestas", 1200, () -> look(2.5, -60, 3.8, 2.5, -59.0, 0.5));
        photo("patos_botones", 300, () -> look(1.6, -60, 1.9, 1.2, -59.4, 0.6));
        add("patos: pantalla", 1200, () -> ArcadeClient.openDucks(DUCKS));
        add("patos: foto pantalla", 300, () -> shot("patos_pantalla_apuesta"));
        add("patos: apostar", 900, () -> {
            ClientHooks.open(null);
            onServer(p -> {
                DuckRaceBE d = (DuckRaceBE) p.level().getBlockEntity(DUCKS);
                d.bet(p, 2, 3);
                d.bet(p, 4, 1);
            });
        });
        add("patos: apostó", 300, () -> {
            DuckRaceBE d = be(DUCKS, DuckRaceBE.class);
            check(d.totals()[2] == 3, "la apuesta al pato 3 quedó (" + d.totals()[2] + " monedas)");
            shot("patos_apostado");
        });
        add("patos: cuenta regresiva", 700, () -> {
            look(2.5, -60, 3.8, 2.5, -59.0, 0.5);
            onServer(p -> ((DuckRaceBE) p.level().getBlockEntity(DUCKS)).debugCountdown());
        });
        add("patos: foto cuenta", 300, () -> shot("patos_cuenta"));
        add("patos: espera salida", 3500, () -> {
        });
        add("patos: foto carrera", 300, () -> {
            DuckRaceBE d = be(DUCKS, DuckRaceBE.class);
            check(d.phase() == DuckRaceBE.RACE, "los patos están corriendo (fase " + d.phase() + ")");
            shot("patos_carrera");
        });
        photo("patos_carrera_cerca", 2500, () -> look(2.0, -60, 1.9, 2.8, -59.2, 0.4));
        add("patos: esperar", 100, () -> waitUntil = System.currentTimeMillis() + 30000);
        add("patos: hasta el resultado", 300, () -> {
            DuckRaceBE d = be(DUCKS, DuckRaceBE.class);
            if (d.phase() != DuckRaceBE.RESULT && System.currentTimeMillis() < waitUntil) {
                idx--;   // otra vez este paso
                return;
            }
            check(d.phase() == DuckRaceBE.RESULT, "la carrera terminó (fase " + d.phase() + ")");
            look(2.9, -60, 2.6, 3.0, -59.0, 0.3);
        });
        add("patos: foto ganador", 600, () -> shot("patos_ganador"));
        add("patos: de frente", 100, () -> look(2.5, -60, 3.8, 2.5, -59.0, 0.5));
        add("patos: foto resultado", 300, () -> shot("patos_resultado"));
        // ---- canasta: tiras en primera persona con tus manos y el balón
        photo("canasta_frente", 1500, () -> look(6.5, -60, 3.6, 6.5, -58.9, -0.4));
        photo("canasta_lado", 300, () -> look(8.6, -59.6, 1.4, 6.5, -58.7, -0.5));
        add("canasta: jugar", 2600, () -> {
            ArcadeClient.openHoop(HOOP);
            waitUntil = System.currentTimeMillis() + 12000;
        });
        add("canasta: empezó", 200, () -> {
            HoopBE h = be(HOOP, HoopBE.class);
            if ((h == null || h.phase() != HoopBE.PLAY || h.gameTick() < 0) && System.currentTimeMillis() < waitUntil) {
                idx--;
                return;
            }
            check(h != null && h.phase() == HoopBE.PLAY && h.gameTick() >= 0, "la canasta está jugando (fase " + (h == null ? -1 : h.phase()) + ")");
            var pl = Minecraft.getInstance().player;
            double d = Math.hypot(pl.getX() - (HOOP.getX() + 0.5), pl.getZ() - (HOOP.getZ() + 0.5 + ClawView.STAND_Z));
            check(d < 0.3, String.format(java.util.Locale.ROOT, "el personaje caminó hasta la canasta (a %.2f)", d));
        });
        add("canasta: foto manos", 300, () -> shot("canasta_manos"));
        add("canasta: apuntar", 500, () -> HoopScreen.test(0.5F));
        add("canasta: foto apuntando", 300, () -> {
            shot("canasta_apunta");
            HoopScreen.test(0F);
        });
        add("canasta: tiro perfecto", 330, () -> onServer(p -> ((HoopBE) p.level().getBlockEntity(HOOP)).debugShot(0F, 0.5F)));
        add("canasta: foto vuelo", 700, () -> shot("canasta_vuelo"));
        add("canasta: encestó", 300, () -> {
            HoopBE h = be(HOOP, HoopBE.class);
            check(h.score == 2 && h.made == 1, "el tiro perfecto entró (" + h.score + " puntos)");
            shot("canasta_encesto");
        });
        add("canasta: tiro fuerte", 330, () -> onServer(p -> ((HoopBE) p.level().getBlockEntity(HOOP)).debugShot(0F, 0.95F)));
        add("canasta: foto tablero", 1200, () -> shot("canasta_tablero"));
        add("canasta: tiro chueco", 900, () -> onServer(p -> ((HoopBE) p.level().getBlockEntity(HOOP)).debugShot(0.8F, 0.5F)));
        add("canasta: fallaron", 300, () -> {
            HoopBE h = be(HOOP, HoopBE.class);
            check(h.shots == 3 && h.made == 1, "los tiros malos no entraron (" + h.made + " de " + h.shots + ")");
        });
        for (int i = 0; i < 3; i++) {
            add("canasta: racha " + i, 900, () -> onServer(p -> ((HoopBE) p.level().getBlockEntity(HOOP)).debugShot(0F, 0.5F)));
        }
        add("canasta: en llamas", 300, () -> {
            HoopBE h = be(HOOP, HoopBE.class);
            check(h.streak >= 3, "racha de 3 (" + h.streak + ")");
            shot("canasta_llamas");
        });
        add("canasta: último tramo", 600, () -> onServer(p -> ((HoopBE) p.level().getBlockEntity(HOOP)).debugFinal()));
        add("canasta: foto final", 300, () -> {
            check(be(HOOP, HoopBE.class).finalStretch(), "último tramo: el aro se mueve");
            shot("canasta_ultimos");
        });
        add("canasta: tiro de 3", 330, () -> onServer(p -> ((HoopBE) p.level().getBlockEntity(HOOP)).debugShot(Float.NaN, 0.5F)));
        add("canasta: foto fuego", 300, () -> shot("canasta_fuego"));
        // cómo te ven los demás: la cámara a un lado (el personaje sigue jugando con el balón en las manos)
        add("canasta: cámara de lado", 700, () -> ClawView.testCamera(new net.minecraft.world.phys.Vec3(HOOP.getX() + 2.3, HOOP.getY() + 1.7, HOOP.getZ() + 1.9),
                new net.minecraft.world.phys.Vec3(HOOP.getX() + 0.5, HOOP.getY() + 1.2, HOOP.getZ() + 1.0)));
        add("canasta: foto brazos", 300, () -> shot("canasta_brazos_fuera"));
        add("canasta: tiro visto de lado", 250, () -> onServer(p -> ((HoopBE) p.level().getBlockEntity(HOOP)).debugShot(Float.NaN, 0.5F)));
        add("canasta: foto tiro de lado", 300, () -> {
            shot("canasta_tiro_lado");
            ClawView.testCamera(null, null);
        });
        add("canasta: salir", 1500, () -> ClientHooks.open(null));
        add("canasta: esperar", 100, () -> waitUntil = System.currentTimeMillis() + 45000);
        add("canasta: hasta el final", 300, () -> {
            HoopBE h = be(HOOP, HoopBE.class);
            if (h.phase() == HoopBE.PLAY && System.currentTimeMillis() < waitUntil) {
                idx--;
                return;
            }
            check(h.phase() == HoopBE.IDLE && h.lastScore >= 11 && h.record == h.lastScore, "terminó el juego (" + h.lastScore + " puntos, récord "
                    + h.record + ")");
            look(6.5, -60, 2.6, 6.5, -58.4, -0.6);
        });
        add("canasta: foto marcador", 600, () -> shot("canasta_marcador"));
        // ---- golpea al topo: el mazo en tu mano, en primera persona
        photo("topo_frente", 1500, () -> look(10.5, -60, 3.0, 10.5, -59.2, 0.3));
        photo("topo_demo", 300, () -> look(10.5, -59.3, 1.6, 10.5, -59.2, 0.2));
        add("topo: jugar", 2600, () -> {
            ArcadeClient.openMole(MOLE);
            waitUntil = System.currentTimeMillis() + 12000;
        });
        add("topo: empezó", 200, () -> {
            MoleBE m = be(MOLE, MoleBE.class);
            if ((m == null || m.phase() != MoleBE.PLAY || m.gameTick() < 0) && System.currentTimeMillis() < waitUntil) {
                idx--;   // la computadora del CI va lenta: esperar
                return;
            }
            check(m != null && m.phase() == MoleBE.PLAY && m.gameTick() >= 0, "el topo está jugando (fase " + (m == null ? -1 : m.phase()) + ")");
            var pl = Minecraft.getInstance().player;
            double d = Math.hypot(pl.getX() - (MOLE.getX() + 0.5), pl.getZ() - (MOLE.getZ() + 0.5 + MoleBE.STAND));
            check(d < 0.3, String.format(java.util.Locale.ROOT, "el personaje caminó hasta la mesa (a %.2f)", d));
        });
        add("topo: foto mazo", 300, () -> shot("topo_mazo"));
        add("topo: apuntar", 500, () -> MoleScreen.test(1F, -1F));
        add("topo: foto apunta", 300, () -> {
            shot("topo_apunta");
            MoleScreen.test(Float.NaN, Float.NaN);
        });
        add("topo: esperar topos", 100, () -> waitUntil = System.currentTimeMillis() + 6000);
        add("topo: golpe", 120, () -> {
            MoleBE m = be(MOLE, MoleBE.class);
            if (m.hits < 1 && System.currentTimeMillis() < waitUntil) {
                onServer(p -> ((MoleBE) p.level().getBlockEntity(MOLE)).debugWhack(false));
                idx--;
                return;
            }
            check(m.hits >= 1, "le pegó a un topo (" + m.hits + ", " + m.score + " puntos)");
            shot("topo_golpe");
        });
        add("topo: más golpes", 100, () -> waitUntil = System.currentTimeMillis() + 8000);
        add("topo: racha", 250, () -> {
            MoleBE m = be(MOLE, MoleBE.class);
            if (m.hits < 4 && System.currentTimeMillis() < waitUntil) {
                onServer(p -> ((MoleBE) p.level().getBlockEntity(MOLE)).debugWhack(false));
                idx--;
                return;
            }
            check(m.hits >= 4, "le pegó a varios topos (" + m.hits + ")");
        });
        add("topo: buscar erizo", 100, () -> {
            waitUntil = System.currentTimeMillis() + 14000;
            hogFrom = be(MOLE, MoleBE.class).gameTick();
        });
        add("topo: erizo", 150, () -> {
            MoleBE m = be(MOLE, MoleBE.class);
            boolean hitHog = false, appeared = false;
            var pl = m.plan();
            for (int i = 0; i < pl.length; i++) {
                if (pl[i].kind == com.casino.game.MolePlan.HEDGEHOG) {
                    hitHog |= m.wasHit(i);
                    appeared |= pl[i].start >= hogFrom && pl[i].start + pl[i].dur - 4 < m.gameTick();
                }
            }
            if (!hitHog && System.currentTimeMillis() < waitUntil) {
                onServer(p -> ((MoleBE) p.level().getBlockEntity(MOLE)).debugWhack(true));
                idx--;
                return;
            }
            if (!appeared && !hitHog) {
                log("no salió ningún erizo en este rato (pasa a veces): no se revisa");
                return;
            }
            check(hitHog, "le pegó al erizo (resta puntos)");
            shot("topo_erizo");
        });
        add("topo: frenesí", 500, () -> onServer(p -> ((MoleBE) p.level().getBlockEntity(MOLE)).debugFrenzy()));
        add("topo: foto frenesí", 300, () -> {
            check(be(MOLE, MoleBE.class).frenzy(), "FRENESÍ al final");
            shot("topo_frenesi");
        });
        add("topo: cámara de lado", 600, () -> ClawView.testCamera(new net.minecraft.world.phys.Vec3(MOLE.getX() + 2.0, MOLE.getY() + 1.6, MOLE.getZ() + 1.8),
                new net.minecraft.world.phys.Vec3(MOLE.getX() + 0.5, MOLE.getY() + 0.95, MOLE.getZ() + 0.7)));
        add("topo: foto brazos", 300, () -> shot("topo_brazos_fuera"));
        add("topo: golpe de lado", 60, () -> onServer(p -> ((MoleBE) p.level().getBlockEntity(MOLE)).debugWhack(false)));
        add("topo: foto golpe de lado", 300, () -> {
            shot("topo_golpe_lado");
            ClawView.testCamera(null, null);
        });
        add("topo: salir", 1500, () -> ClientHooks.open(null));
        add("topo: esperar fin", 100, () -> waitUntil = System.currentTimeMillis() + 45000);
        add("topo: hasta el final", 300, () -> {
            MoleBE m = be(MOLE, MoleBE.class);
            if (m.phase() == MoleBE.PLAY && System.currentTimeMillis() < waitUntil) {
                idx--;
                return;
            }
            check(m.phase() == MoleBE.IDLE && m.lastScore > 0 && m.record == m.lastScore, "terminó el juego del topo (" + m.lastScore + " puntos)");
            look(10.5, -60, 2.4, 10.5, -59.0, 0.0);
        });
        add("topo: foto marcador", 600, () -> shot("topo_marcador"));
        // ---- skee-ball: la bola en tu mano, la jalas y la ruedas
        photo("skee_frente", 1500, () -> look(14.5, -60, 3.6, 14.5, -59.1, -0.4));
        photo("skee_tablero", 300, () -> look(14.5, -59.3, 1.7, 14.5, -58.95, -0.9));
        add("skee: jugar", 1500, () -> {
            ArcadeClient.openSkee(SKEE);
            waitUntil = System.currentTimeMillis() + 12000;
        });
        add("skee: empezó", 200, () -> {
            SkeeBE k = be(SKEE, SkeeBE.class);
            if ((k == null || k.phase() != SkeeBE.PLAY) && System.currentTimeMillis() < waitUntil) {
                idx--;
                return;
            }
            check(k != null && k.phase() == SkeeBE.PLAY && k.ballsLeft() == 9, "el skee-ball está jugando con 9 bolas");
        });
        add("skee: caminar", 1500, () -> {
            var pl = Minecraft.getInstance().player;
            double d = Math.hypot(pl.getX() - (SKEE.getX() + 0.5), pl.getZ() - (SKEE.getZ() + 0.5 + be(SKEE, SkeeBE.class).standZ()));
            check(d < 0.3, String.format(java.util.Locale.ROOT, "el personaje caminó hasta la pista (a %.2f)", d));
        });
        add("skee: foto mano", 300, () -> shot("skee_mano"));
        add("skee: jalar", 500, () -> SkeeScreen.testPull(0.8F));   // como si jalara el ratón (el brazo va hacia atrás)
        add("skee: foto jalando", 300, () -> shot("skee_jala"));
        add("skee: rodar al 40", 280, () -> {
            SkeeScreen.testPull(Float.NaN);
            onServer(p -> ((SkeeBE) p.level().getBlockEntity(SKEE)).debugRoll(0F, 0.615F));
        });
        add("skee: foto rodando", 450, () -> shot("skee_rueda"));
        add("skee: foto volando", 900, () -> shot("skee_vuela"));
        add("skee: cayó", 300, () -> {
            SkeeBE k = be(SKEE, SkeeBE.class);
            check(k.score == 40, "la bola cayó en el 40 (" + k.score + " puntos)");
            shot("skee_cayo");
        });
        add("skee: sin fuerza", 1600, () -> onServer(p -> ((SkeeBE) p.level().getBlockEntity(SKEE)).debugRoll(0F, 0.1F)));
        add("skee: no llegó", 300, () -> check(be(SKEE, SkeeBE.class).score == 40, "sin fuerza no suma puntos"));
        add("skee: al 50", 1600, () -> onServer(p -> ((SkeeBE) p.level().getBlockEntity(SKEE)).debugRoll(-0.05F, 0.87F)));
        add("skee: al 100", 1600, () -> onServer(p -> ((SkeeBE) p.level().getBlockEntity(SKEE)).debugRoll(1F, 0.915F)));
        add("skee: cámara de lado", 500, () -> ClawView.testCamera(new net.minecraft.world.phys.Vec3(SKEE.getX() + 2.3, SKEE.getY() + 1.6, SKEE.getZ() + 1.4),
                new net.minecraft.world.phys.Vec3(SKEE.getX() + 0.5, SKEE.getY() + 1.0, SKEE.getZ() + 0.2)));
        add("skee: foto brazos", 300, () -> shot("skee_brazos_fuera"));
        add("skee: tiro de lado", 450, () -> onServer(p -> ((SkeeBE) p.level().getBlockEntity(SKEE)).debugRoll(0F, 0.62F)));
        add("skee: foto tiro de lado", 300, () -> {
            shot("skee_tiro_lado");
            ClawView.testCamera(null, null);
        });
        add("skee: puntos", 1500, () -> {
            SkeeBE k = be(SKEE, SkeeBE.class);
            check(k.score >= 120, "el 50 y el 100 suman (" + k.score + " puntos)");
        });
        add("skee: últimas bolas", 100, () -> waitUntil = System.currentTimeMillis() + 30000);
        add("skee: rodar las demás", 900, () -> {
            SkeeBE k = be(SKEE, SkeeBE.class);
            if (k.phase() == SkeeBE.PLAY && System.currentTimeMillis() < waitUntil) {
                if (k.ballsLeft() > 0) {
                    onServer(p -> ((SkeeBE) p.level().getBlockEntity(SKEE)).debugRoll(0F, 0.615F));
                }
                idx--;
                return;
            }
            check(k.phase() == SkeeBE.IDLE && k.lastScore >= 160 && k.record == k.lastScore, "terminó el skee-ball (" + k.lastScore + " puntos)");
            ClientHooks.open(null);
        });
        photo("skee_marcador", 1200, () -> look(14.5, -59.5, 1.6, 14.5, -58.6, -1.0));
        photo("fila_final", 1500, () -> look(5.5, -60, 8.0, 5.5, -59, 0.5));
        add("fin", 3000, () -> log("AUTOTEST_FIN fallos=" + fails));
        add("cerrar", 1000, () -> Minecraft.getInstance().stop());
    }
}
