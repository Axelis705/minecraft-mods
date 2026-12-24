package com.celular.client;

import com.celular.Celular;
import com.celular.CelularReg;
import com.celular.PhoneUse;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Prueba con el juego de verdad, solo para el CI (workflow "Prueba con el cliente"): se activa con {@code -Dcelular.autotest=true}.
 * Sirve en las 4 versiones. Entra a un mundo plano, toma capturas del celular y sus apps (en 1.20.1 también en otros tamaños), del celular en la mano, de las poses
 * que ven los demás (con otro jugador de mentira, desde varios lados), de los audífonos, la bocina y la linterna de noche, y cierra
 * el juego. Así se ve cómo queda todo sin abrir el juego a mano. Sin esa opción no hace nada.
 */
public final class AutoTest {
    public static final boolean ON = Boolean.getBoolean("celular.autotest");
    /** Prueba de dos jugadores en un servidor: "A" o "B" (ver {@link AutoTestMulti}). */
    static final String ROLE = System.getProperty("celular.autotest.rol", "");

    private AutoTest() {
    }

    /** Lo llama {@link Ticker} cada 50 ms en el hilo del juego. */
    static void tick() {
        if (!ROLE.isEmpty()) {
            AutoTestMulti.tick();
        } else if (ON && AutoVideo.ON) {
            AutoVideo.tick();
        } else if (ON) {
            tickRun();
        }
    }

    private record Step(String name, long pause, Runnable run) {
    }

    private static final List<Step> STEPS = new ArrayList<>();
    private static int idx;
    /** Con shaders y sin tarjeta de video cada cuadro tarda segundos: las esperas se alargan. */
    private static final int LENTO = Integer.getInteger("celular.autotest.lento", 1);
    private static long next;
    private static long joinedAt;
    static int shots, fails;
    static RemotePlayer fake;

    /** El otro jugador está en (0.5, -60, 0.5) mirando al norte; desde aquí se le toman las fotos. */
    static final double FX = 0.5, FZ = 0.5, GROUND = -60;

    static void log(String s) {
        Celular.LOGGER.info("AUTOTEST " + s);
    }

    private static void tickRun() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (joinedAt == 0) {
            joinedAt = now;
            next = now + 10000;           // que carguen los chunks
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
            Celular.LOGGER.error("AUTOTEST", e);
        }
        next = System.currentTimeMillis() + s.pause;
    }

    /** Una comprobación: si falla, cuenta como fallo de la prueba (y queda en el registro). */
    static void check(boolean ok, String what) {
        if (!ok) {
            throw new AssertionError(what);
        }
        log("ok: " + what);
    }

    private static void add(String name, long wait, Runnable r) {
        STEPS.add(new Step(name, wait >= 100 ? wait * LENTO : wait, r));
    }

    static void cmd(String c) {
        IntegratedServer s = Minecraft.getInstance().getSingleplayerServer();
        s.execute(() -> s.getCommands().performPrefixedCommand(s.createCommandSourceStack(), c));
    }

    /** Guarda lo que se ve en {@code screenshots/celular_<nombre>.png} (con Tex.screenshot, que sirve en todas las versiones). */
    static void shot(String name) {
        Tex.screenshot(img -> {
            try (NativeImage n = img) {
                int w = n.getWidth(), h = n.getHeight();
                BufferedImage bi = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
                for (int y = 0; y < h; y++) {
                    for (int x = 0; x < w; x++) {
                        bi.setRGB(x, y, Tex.argb(n, x, y) & 0xFFFFFF);
                    }
                }
                Path dir = net.minecraftforge.fml.loading.FMLPaths.GAMEDIR.get().resolve("screenshots");
                Files.createDirectories(dir);
                javax.imageio.ImageIO.write(bi, "png", dir.resolve("celular_" + name + ".png").toFile());
            } catch (Exception e) {
                fails++;
                log("FALLO foto " + name + ": " + e);
            }
        });
        shots++;
        log("foto " + name);
    }

    /** Una foto: primero prepara, espera a que se dibuje y luego la toma. */
    private static void photo(String name, long wait, Runnable setup) {
        add(name, wait, setup);
        add(name + " (foto)", 250, () -> shot(name));
    }

    /** Qué pantalla muestra mi celular (como si yo lo estuviera usando), puesto desde el servidor. */
    static void myScreen(int id) {
        Minecraft mc = Minecraft.getInstance();
        IntegratedServer s = mc.getSingleplayerServer();
        UUID u = mc.player.getUUID();
        s.execute(() -> {
            ServerPlayer sp = s.getPlayerList().getPlayer(u);
            if (sp != null) {
                PhoneUse.set(sp, id);
            }
        });
    }

    /** Me pongo en (x, z) mirando hacia el punto (tx, ty, tz). */
    static void lookFrom(double x, double z, double tx, double ty, double tz) {
        double ey = GROUND + 1.62;
        double dx = tx - x, dy = ty - ey, dz = tz - z;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) Math.toDegrees(-Math.atan2(dy, Math.hypot(dx, dz)));
        cmd(String.format(Locale.ROOT, "tp @a %.3f %.1f %.3f %.2f %.2f", x, GROUND, z, yaw, pitch));
    }

    static void ui(boolean hide) {
        //#if MC < 26.1
        Minecraft.getInstance().options.hideGui = hide;
        //#elif MC >= 26.3
        //$$ CameraScreen.hud(hide);
        //#endif
    }

    static void close() {
        ClientHooks.open(null);
    }

    //#if MC < 1.20.2
    private static void guiScale(int s) {
        Minecraft mc = Minecraft.getInstance();
        mc.options.guiScale().set(s);
        mc.resizeDisplay();
    }
    //#endif

    static void makeFake() {
        Minecraft mc = Minecraft.getInstance();
        fake = new RemotePlayer(mc.level, new GameProfile(UUID.fromString("3c1f5e2a-1111-4000-8000-00000000abcd"), "Odette"));
        //#if MC >= 1.21.5
        //$$ fake.snapTo(FX, GROUND, FZ, 180F, 15F);
        //#else
        fake.moveTo(FX, GROUND, FZ, 180F, 15F);
        //#endif
        fake.yRotO = 180F;
        fake.xRotO = 15F;
        fake.yBodyRot = fake.yBodyRotO = 180F;
        fake.yHeadRot = fake.yHeadRotO = 180F;
        fake.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CelularReg.PHONES.get(2).get()));
        fake.setId(1_999_999_001);       // en 26.x hay que darle un número antes de agregarlo (y no choca con los del servidor)
        //#if MC >= 1.20.2
        //$$ mc.level.addEntity(fake);
        //#else
        mc.level.addPlayer(fake.getId(), fake);
        //#endif
    }

    /** Pone en el celular del otro jugador lo que está usando (así lo vería cualquiera en un servidor). */
    static void fakeUses(int id, float pitch) {
        PhoneUse.put(fake.getMainHandItem(), id);
        fake.setXRot(pitch);
        fake.xRotO = pitch;
    }

    /** Las cámaras alrededor del otro jugador: {nombre, x, z}. */
    private static final Object[][] CAMS = {
            {"frente", FX, FZ - 2.2},
            {"derecha", FX + 2.2, FZ},
            {"34", FX + 1.56, FZ - 1.56},
            {"izquierda", FX - 2.2, FZ},
    };

    private static void poseShots(String pose, int id, float pitch, int cams) {
        for (int c = 0; c < cams; c++) {
            Object[] cam = CAMS[c];
            photo("4_pose_" + pose + "_" + cam[0], 1200, () -> {
                fakeUses(id, pitch);
                lookFrom((double) cam[1], (double) cam[2], FX, GROUND + 1.15, FZ);
            });
        }
    }

    /** La app Shopcraft del celular abierto. */
    static ShopApp shop() {
        if (ClientHooks.screen() instanceof PhoneScreen ps) {
            for (App a : ps.apps) {
                if (a instanceof ShopApp sa) {
                    return sa;
                }
            }
        }
        throw new IllegalStateException("el celular no está abierto en Shopcraft");
    }

    private static java.util.UUID cerdoPrueba;

    /** La app Xcraft del celular abierto. */
    static XcraftApp xcraft() {
        if (ClientHooks.screen() instanceof PhoneScreen ps) {
            for (App a : ps.apps) {
                if (a instanceof XcraftApp x) {
                    return x;
                }
            }
        }
        throw new IllegalStateException("el celular no está abierto en Xcraft");
    }

    /** La app Mobdex del celular abierto. */
    static MobdexApp mobdex() {
        if (ClientHooks.screen() instanceof PhoneScreen ps) {
            for (App a : ps.apps) {
                if (a instanceof MobdexApp m) {
                    return m;
                }
            }
        }
        throw new IllegalStateException("el celular no está abierto en la Mobdex");
    }

    private static int boomShots;

    /** Un turno mío en la prueba de Boom!: tira la primera carta que se pueda, grita BOOM si hace falta o roba. */
    static void boomMove() {
        com.google.gson.JsonObject m = Boom.mesa;
        if (m == null || Tiendas.bool(m, "over", false)) {
            // ya terminó: quita los turnos que sobran
            while (idx < STEPS.size() && STEPS.get(idx).name.equals("turno")) {
                STEPS.remove(idx);
            }
            return;
        }
        if (!Tiendas.bool(m, "myTurn", false)) {
            return;
        }
        com.google.gson.JsonArray hand = Tiendas.arr(m, "hand");
        if (boomShots < 2 && hand.size() >= 5) {
            shot("7_boom_mi_turno_" + (++boomShots));
        }
        if (hand.size() == 2) {
            Boom.send(com.celular.net.BoomNet.Pide.BOOM);
        }
        int top = Tiendas.num(m, "top", -1), color = Tiendas.num(m, "color", 0);
        boolean drew = Tiendas.bool(m, "drew", false);
        for (int i = 0; i < hand.size(); i++) {
            int c = hand.get(i).getAsInt();
            if (com.celular.cartas.Reglas.playable(c, top, color) && (!drew || i == hand.size() - 1)) {
                Boom.send(com.celular.net.BoomNet.Pide.PLAY, i, com.celular.cartas.Reglas.color(c) == 4 ? 2 : -1);
                return;
            }
        }
        Boom.send(drew ? com.celular.net.BoomNet.Pide.PASS : com.celular.net.BoomNet.Pide.DRAW);
    }

    /** Corre algo en el servidor integrado con mi jugador (sin comandos: "execute as" no sirve igual en todas las versiones). */
    static void onServer(java.util.function.Consumer<ServerPlayer> r) {
        Minecraft mc = Minecraft.getInstance();
        IntegratedServer srv = mc.getSingleplayerServer();
        UUID u = mc.player.getUUID();
        srv.execute(() -> {
            ServerPlayer sp = srv.getPlayerList().getPlayer(u);
            if (sp != null) {
                r.accept(sp);
            }
        });
    }

    /** La app Petcraft del celular abierto. */
    static PetApp pet() {
        if (ClientHooks.screen() instanceof PhoneScreen ps) {
            for (App a : ps.apps) {
                if (a instanceof PetApp pa) {
                    return pa;
                }
            }
        }
        throw new IllegalStateException("el celular no está abierto en Petcraft");
    }

    /** El dueño de una tienda de ejemplo (mismo cálculo que tienda/Ejemplos en el servidor). */
    static String demoOwner(String n) {
        return UUID.nameUUIDFromBytes(("shopcraft-demo-" + n).getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
    }

    static com.google.gson.JsonObject product(String item, int n, String price, int pn, String note) {
        com.google.gson.JsonObject p = new com.google.gson.JsonObject();
        p.addProperty("item", item);
        p.addProperty("n", n);
        p.addProperty("price", price);
        p.addProperty("pn", pn);
        p.addProperty("note", note);
        p.addProperty("out", false);
        return p;
    }

    private static final String[] APPS = {"insta", "gallery", "phone", "patreon", "settings", "music", "weather", "compass", "calc", "flash",
            "messages", "notes", "map", "wallet", "activity", "shop", "pet", "boom", "sleep", "mobdex", "xcraft", "cases"};

    /** Una funda puesta de verdad (el pedido va al servidor). */
    private static void funda(int f, int base, int dibujo) {
        FundasApp.poner(f, base, dibujo);
    }

    private static void enFundas(int tab) {
        if (ClientHooks.screen() instanceof PhoneScreen ps) {
            ((FundasApp) ps.apps[D.APP_FUNDAS]).prueba(tab);
        }
    }

    private static void diseno(Minecraft mc) {
        add("bosquecito nevado", 4000, () -> {
            cmd("fill 30 -61 -14 62 -61 14 minecraft:snow_block");
            for (int[] a : new int[][]{{50, -7}, {53, -3}, {55, 2}, {52, 6}, {57, -8}, {58, 6}, {48, 9}, {47, -10}}) {
                cmd("place feature minecraft:spruce " + a[0] + " -60 " + a[1]);
            }
            cmd("setblock 46 -60 -2 minecraft:campfire");
            cmd("setblock 47 -60 2 minecraft:jack_o_lantern[facing=west]");
            cmd("summon minecraft:snow_golem 46.5 -60 1.0 {NoAI:1b,Rotation:[90f,0f]}");
            cmd("summon minecraft:sheep 44.6 -60 -2.6 {NoAI:1b,Rotation:[70f,0f]}");
            cmd("summon minecraft:fox 43.8 -60 2.2 {NoAI:1b,Rotation:[110f,0f],Type:\"snow\"}");
            cmd("tp @a 39.5 -60 0.5 -90 4");
            Prefs.lockScreen = false;
        });
        photo("0_inicio_claro", 2500, () -> ClientHooks.open(new PhoneScreen(0, "home")));
        photo("0_fundas_navidad", 2200, () -> {
            funda(1, 0, 0);
            ClientHooks.open(new PhoneScreen(0, "cases"));
        });
        add("funda en el celular", 200, () -> check(com.celular.Fundas.get(mc.player.getMainHandItem()) == 1, "funda_puesta "
                + mc.player.getMainHandItem()));
        photo("0_fundas_disenos", 1800, () -> {
            funda(9, 0, 0);
            enFundas(1);
        });
        photo("0_fundas_mia", 1800, () -> {
            funda(com.celular.Fundas.PROPIAS + 1, FundasApp.COLORES[3], FundasApp.COLORES[2]);
            enFundas(2);
        });
        for (int f = 1; f <= com.celular.Fundas.NAVIDAD; f++) {
            int q = f;
            photo("0_marco_" + com.celular.Fundas.CLAVES[f], 2000, () -> {
                funda(q, 0, 0);
                ClientHooks.open(new PhoneScreen(0, "home"));
            });
        }
        photo("0_oscuro_ajustes", 1800, () -> {
            Prefs.dark = true;
            Prefs.wallpaper = 10;
            ClientHooks.open(new PhoneScreen(0, "settings"));
        });
        photo("0_oscuro_inicio", 1800, () -> ClientHooks.open(new PhoneScreen(0, "home")));
        add("claro otra vez", 300, () -> {
            Prefs.dark = false;
            Prefs.wallpaper = D.WALL_CALIDO;
            close();
        });
        String[] fs = {"normal", "calido", "atardecer", "frio", "rosa", "noche", "navidad", "nevada", "foquitos"};
        for (int i = 0; i < fs.length; i++) {
            int q = i;
            photo("0_camara_" + (i + 1) + "_" + fs[i], i == 0 ? 3000 : 700, () -> {
                if (q == 0) {
                    ClientHooks.open(new CameraScreen(0));
                }
                ((CameraScreen) ClientHooks.screen()).filtrar(q);
            });
        }
        photo("0_camara_zoom", 1800, () -> {
            CameraScreen c = (CameraScreen) ClientHooks.screen();
            c.filtrar(1);
            c.prueba(false, 2.4F);
        });
        photo("0_camara_selfie", 2500, () -> {
            cmd("tp @a 42.0 -60 0.5 90 2");
            CameraScreen c = (CameraScreen) ClientHooks.screen();
            c.filtrar(7);
            c.prueba(true, 1F);
        });
        add("foto con marco", 2500, () -> {
            CameraScreen c = (CameraScreen) ClientHooks.screen();
            c.filtrar(6);
            c.pruebaFoto();
        });
        photo("0_galeria_foto", 2500, () -> {
            CameraScreen.reiniciarFiltro();
            ClientHooks.open(new PhoneScreen(0, "gallery"));
            if (ClientHooks.screen() instanceof PhoneScreen ps) {
                ((GalleryApp) ps.apps[2]).pruebaAbrir();
            }
        });
        // en 3D: las fundas en la barra de objetos, en mi mano y en la de otro jugador
        photo("0_3d_barra", 2500, () -> {
            close();
            onServer(sp -> {
                for (int i = 0; i < 9; i++) {
                    ItemStack st = new ItemStack(CelularReg.PHONES.get(i == 6 ? 2 : 0).get());
                    com.celular.Fundas.poner(st, i < 6 ? i + 1 : i == 6 ? 0 : com.celular.Fundas.PROPIAS + i - 6, FundasApp.COLORES[i], FundasApp.COLORES[0]);
                    sp.getInventory().setItem(i, st);
                }
            });
            cmd("tp @a 39.5 -60 0.5 -90 4");
        });
        photo("0_3d_mano", 1800, () -> myScreen(PhoneUse.HOME));
        add("otro jugador", 1500, () -> {
            myScreen(PhoneUse.OFF);
            ui(true);
            makeFake();
        });
        int[][] v = {{1, 0, 0}, {2, 0, 0}, {3, 0, 0}, {4, 0, 0}, {5, 0, 0}, {6, 0, 0}, {9, 0, 0}, {com.celular.Fundas.PROPIAS + 1, FundasApp.COLORES[3], FundasApp.COLORES[2]}};
        for (int[] q : v) {
            photo("0_3d_" + com.celular.Fundas.CLAVES[q[0]], 1100, () -> {
                com.celular.Fundas.poner(fake.getMainHandItem(), q[0], q[1], q[2]);
                fakeUses(PhoneUse.CAMERA, 0F);
                lookFrom(FX + 0.5, FZ - 1.7, FX, GROUND + 1.5, FZ - 0.4);
            });
        }
        photo("0_3d_foquitos_atras", 1300, () -> {
            com.celular.Fundas.poner(fake.getMainHandItem(), 6, 0, 0);
            fakeUses(PhoneUse.INSTA, 25F);
            lookFrom(FX + 1.0, FZ - 1.5, FX - 0.15, GROUND + 1.0, FZ - 0.35);
        });
        add("terminar diseño", 1500, () -> {
            //#if MC >= 1.20.2
            //$$ mc.level.removeEntity(fake.getId(), net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            //#else
            mc.level.removeEntity(fake.getId(), net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            //#endif
            fake = null;
            ui(false);
            // fuera los animales de la escena (si el gólem muere con la lluvia, el Forge de desarrollo de 1.21 se cierra)
            onServer(sp -> {
                for (var e : sp.level().getEntities(sp, new net.minecraft.world.phys.AABB(30, -64, -20, 70, -40, 20))) {
                    e.discard();
                }
            });
            FundasApp.poner(0, 0, 0);
            Prefs.lockScreen = true;
            cmd("clear @a");
            cmd("item replace entity @a hotbar.0 with celular:phone");
            cmd("item replace entity @a hotbar.1 with celular:speaker");
            cmd("item replace entity @a hotbar.2 with celular:headphones");
            cmd("tp @a 0.5 -60 6.5 180 0");
        });
    }

    private static PhoneScreen cel() {
        return (PhoneScreen) ClientHooks.screen();
    }

    private static AppcraftApp tienda() {
        return (AppcraftApp) cel().apps[Apps.STORE];
    }

    private static double[] desde;

    /** La tienda de apps, caminar con el celular, el aviso de daño, seguir donde te quedaste y Doodle!. */
    private static void novedades(Minecraft mc) {
        add("celular nuevo", 500, () -> {
            close();
            Prefs.lockScreen = false;
            Prefs.wallpaper = D.WALL_CALIDO;
            Apps.deFabrica();
            check(Apps.instaladas().size() == Apps.DE_FABRICA.length, "apps_de_fabrica " + Apps.instaladas());
        });
        photo("a_inicio_nuevo", 1800, () -> ClientHooks.open(new PhoneScreen(0, "home")));
        photo("a_tienda", 1800, () -> ClientHooks.open(new PhoneScreen(0, "store")));
        photo("a_tienda_abajo", 1200, () -> tienda().prueba(0, 150));
        photo("a_tienda_ficha", 1200, () -> tienda().abrir("doodle"));
        photo("a_tienda_ficha_abajo", 1200, () -> tienda().bajaFicha(400));
        photo("a_tienda_bajando", 750, () -> {
            tienda().prueba(0, 60);
            Apps.bajar(24);
            Apps.bajar(17);
        });
        add("descargas", 1500, () -> { });
        add("descargadas", 200, () -> check(Apps.instalada(24) && Apps.instalada(17) && Apps.nueva(24) && Apps.avance(24) < 0, "apps_bajar"));
        photo("a_tienda_mias", 1200, () -> tienda().prueba(1, 0));
        photo("a_inicio_punto", 1800, () -> ClientHooks.open(new PhoneScreen(0, "home")));
        photo("a_hojita", 1600, () -> cel().openApp("doodle"));
        add("hojita", 200, () -> {
            check(!Apps.vista(24) && !Apps.nueva(24), "apps_hojita");
            Apps.quitar(17);
            check(!Apps.instalada(17), "apps_quitar");
            Apps.quitar(5);
            check(Apps.instalada(5), "apps_basica_no_se_quita");
            check(cel().switchTo("pet") == null, "apps_sin_instalar_va_a_la_tienda");
        });
        photo("a_sin_instalar", 1200, () -> { });
        add("todas las apps", 300, () -> {
            close();
            Apps.todas();
        });
        photo("a_inicio_todas", 1800, () -> ClientHooks.open(new PhoneScreen(0, "home")));
        photo("a_inicio_pagina2", 1000, () -> cel().onScroll(0, 0, -1));
        // mantener el clic: mover una app, quitarla en el bote de basura y volver a bajarla
        add("inicio para mover", 1800, () -> ClientHooks.open(new PhoneScreen(0, "home")));
        add("apretar", 700, () -> {
            check(cel().dock().contains(6), "mover_dock");
            int[] c = cel().centro(17);
            cel().onClick(c[0], c[1], 0);
            check(cel().llevando() < 0 && cel().app == null, "mover_aun_no");
        });
        photo("a_mover_levantada", 500, () -> {
            check(cel().llevando() == 17, "mover_mantener_clic " + cel().llevando());
            int[] c = cel().centro(5);
            cel().onDrag(c[0], c[1], 0, 1, 1);
        });
        add("mover soltar", 700, () -> {
            int[] c = cel().centro(17);
            int antes = Apps.instaladas().indexOf(17);
            cel().onRelease(c[0], c[1], 0);
            check(cel().llevando() < 0 && Apps.instalada(17) && cel().app == null && antes < Apps.instaladas().indexOf(20), "mover_acomodar " + Apps.instaladas());
        });
        add("a la basura", 600, () -> {
            int[] c = cel().centro(17);
            cel().onClick(c[0], c[1], 0);
        });
        photo("a_mover_basura", 400, () -> cel().onDrag(cel().basura()[0], cel().basura()[1], 0, 1, -30));
        photo("a_mover_quitada", 600, () -> {
            cel().onRelease(cel().basura()[0], cel().basura()[1], 0);
            check(!Apps.instalada(17) && cel().app == null, "mover_quitar");
        });
        add("basica", 600, () -> {
            int[] c = cel().centro(5);
            cel().onClick(c[0], c[1], 0);
        });
        photo("a_mover_basica", 400, () -> cel().onDrag(cel().basura()[0], cel().basura()[1], 0, 1, -30));
        photo("a_mover_avisito", 700, () -> {
            cel().onRelease(cel().basura()[0], cel().basura()[1], 0);
            check(Apps.instalada(5), "mover_basica_se_queda");
        });
        photo("a_mover_ficha", 900, () -> {
            cel().onClick(cel().basura()[0], cel().avisoRect()[1] + 8, 0);
            check(cel().app instanceof AppcraftApp, "mover_avisito_a_la_tienda");
        });
        add("bajarla otra vez", 1900, () -> Apps.bajar(17));
        add("volvio", 1200, () -> {
            check(Apps.instalada(17), "mover_volver_a_bajar");
            Apps.todas();
            ClientHooks.open(new PhoneScreen(0, "home"));
        });
        add("clic normal", 700, () -> {
            int[] c = cel().centro(9);
            cel().onClick(c[0], c[1], 0);
            cel().onRelease(c[0], c[1], 0);
        });
        add("clic abre", 100, () -> check(cel().app != null && cel().app.key.equals("calc"), "mover_clic_abre"));
        // caminar con el celular abierto
        photo("a_caminando", 1300, () -> {
            desde = new double[]{mc.player.getX(), mc.player.getZ()};
            Caminar.tecla(k -> k == mc.options.keyUp, true);
        });
        add("caminar", 600, () -> {
            double d = Math.hypot(mc.player.getX() - desde[0], mc.player.getZ() - desde[1]);
            Caminar.tecla(k -> k == mc.options.keyUp, false);
            check(d > 1.5 && ClientHooks.screen() instanceof PhoneScreen, "caminar_con_celular " + d);
            desde = new double[]{mc.player.getX(), mc.player.getZ()};
        });
        add("parar", 900, () -> desde = new double[]{mc.player.getX(), mc.player.getZ()});
        add("parado", 200, () -> {
            double d = Math.hypot(mc.player.getX() - desde[0], mc.player.getZ() - desde[1]);
            check(d < 0.2, "caminar_se_detiene " + d);
            cmd("tp @a 0.5 -60 6.5 180 0");
        });
        photo("a_peligro", 450, Peligro::prueba);
        add("en notas", 900, () -> ClientHooks.open(new PhoneScreen(0, "notes")));
        add("guardarlo", 500, () -> {
            close();
            PhoneScreen.recuerda = true;
            Prefs.lockScreen = true;
        });
        add("sacarlo otra vez", 900, () -> ClientHooks.openPhone(0));
        add("sigue donde estaba", 300, () -> {
            check(cel().app != null && cel().app.key.equals("notes"), "sigue_donde_estaba " + (cel().app == null ? "inicio" : cel().app.key));
            PhoneScreen.recuerda = false;
            Prefs.lockScreen = false;
        });

        // ---- Doodle!: la app, solo contra el robot, la sala, dibujar, adivinar, el podio y el dibujo libre
        add("texturas de Doodle", 200, () -> {
            for (int i = 0; i < com.celular.dibujo.Palabras.total(); i++) {
                String t = com.celular.dibujo.Palabras.textura(i), n = Doodle.nombre(i);
                if (n.equals(com.celular.dibujo.Palabras.clave(i))) {
                    fails++;
                    log("FALLO doodle_palabra_sin_nombre " + n);
                }
                if (t != null && mc.getResourceManager().getResource(com.celular.plat.Ids.rl("minecraft", "textures/" + t + ".png")).isEmpty()) {
                    fails++;
                    log("FALLO doodle_textura " + t);
                }
            }
        });
        photo("b_doodle_app", 1800, () -> ClientHooks.open(new PhoneScreen(0, "doodle")));
        add("doodle solo", 9000, () -> {
            Doodle.send(com.celular.net.DoodleNet.Pide.CREATE, 1, "");
            ClientHooks.open(new DoodleScreen(false));
        });
        photo("b_doodle_robot_poco", 12000, () -> check(Doodle.fase() == 2 && Doodle.palabra() >= 0, "doodle_solo_empieza"));
        photo("b_doodle_robot", 300, () -> { });
        photo("b_doodle_atino", 600, () -> {
            DoodleScreen d = (DoodleScreen) ClientHooks.screen();
            d.escribir(Doodle.nombre(Doodle.palabra()).toUpperCase(Locale.ROOT));
        });
        add("doodle puntos", 300, () -> check(Tiendas.bool(Doodle.sala, "guessed", false)
                && Tiendas.num(Tiendas.arr(Doodle.sala, "players").get(0).getAsJsonObject(), "score", 0) > 100, "doodle_adivinar"));
        add("doodle sala", 1500, () -> {
            Doodle.send(com.celular.net.DoodleNet.Pide.LEAVE);
            Doodle.send(com.celular.net.DoodleNet.Pide.CREATE, 0, "");
        });
        photo("b_doodle_sala_uno", 300, () -> check(Doodle.sala != null && Doodle.fase() == 0 && Tiendas.bool(Doodle.sala, "host", false), "doodle_crear_sala"));
        add("doodle salir", 1000, () -> Doodle.send(com.celular.net.DoodleNet.Pide.LEAVE));
        add("doodle fuera", 200, () -> check(Doodle.sala == null, "doodle_salir"));
        // con amigos (la lógica se prueba en el servidor; aquí se le da al celular lo que mandaría)
        photo("b_doodle_sala", 900, () -> doodleCon(0, true, false));
        photo("b_doodle_elegir", 900, () -> doodleCon(1, true, false));
        photo("b_doodle_dibujar", 900, () -> {
            doodleCon(2, true, false);
            creeper((DoodleScreen) ClientHooks.screen());
        });
        photo("b_doodle_adivinar", 900, () -> doodleCon(2, false, false));
        photo("b_doodle_casi", 500, () -> ((DoodleScreen) ClientHooks.screen()).escribir("creeqqr"));
        photo("b_doodle_muestra", 900, () -> doodleCon(3, false, true));
        photo("b_doodle_podio", 1100, () -> doodleCon(4, false, false));
        photo("b_doodle_libre", 1500, () -> {
            Doodle.reset();
            ClientHooks.open(new DoodleScreen(true));
            Doodle.LIBRE.vaciar();
            casita((DoodleScreen) ClientHooks.screen());
        });
        photo("b_doodle_libre_guardado", 500, () -> ((DoodleScreen) ClientHooks.screen()).pruebaGuardar());
        photo("b_doodle_en_galeria", 2000, () -> {
            ClientHooks.open(new PhoneScreen(0, "gallery"));
            ((GalleryApp) cel().apps[2]).pruebaAbrir();
        });
        add("cerrar doodle", 500, () -> {
            close();
            Prefs.lockScreen = true;
        });
    }

    /** Boom! alrededor de la mesa y Draft! (la subasta): fotos, y que abandonar funcione. */
    private static void juegos(Minecraft mc) {
        add("caras de los bots", 100, () -> check(Caras.faltan().isEmpty(), "caras_bots " + Caras.faltan()));
        add("boom con 5", 1200, () -> {
            Prefs.lockScreen = false;
            Boom.send(com.celular.net.BoomNet.Pide.CREATE, 5, -1);
            ClientHooks.open(new BoomScreen(false));
            Boom.send(com.celular.net.BoomNet.Pide.START);
        });
        photo("d_boom_repartiendo", 100, () -> { });
        photo("d_boom_mesa", 4500, () -> { });
        photo("d_boom_mesa2", 1500, () -> { });
        photo("d_boom_abandonar", 700, () -> ((BoomScreen) ClientHooks.screen()).testIrse());
        photo("d_boom_app", 1800, () -> ClientHooks.open(new PhoneScreen(0, "boom")));
        add("boom no se abre solo", 3500, () -> { });
        add("boom sigue cerrado", 100, () -> check(ClientHooks.screen() instanceof PhoneScreen && Boom.mesa != null, "boom_no_se_abre_solo"));
        add("boom abandonar", 900, () -> Boom.send(com.celular.net.BoomNet.Pide.LEAVE));
        add("boom abandonado", 100, () -> check(Boom.mesa == null, "boom_abandonar"));
        photo("d_boom_mesa_3", 6500, () -> {
            Boom.send(com.celular.net.BoomNet.Pide.CREATE, 2, -1);
            Boom.send(com.celular.net.BoomNet.Pide.START);
            ClientHooks.open(new BoomScreen(false));
        });
        photo("e_draft_app", 2200, () -> {
            Boom.send(com.celular.net.BoomNet.Pide.LEAVE);
            ClientHooks.open(new PhoneScreen(0, "draft"));
        });
        photo("e_draft_app_abajo", 1000, () -> ((DraftApp) cel().apps[D.APP_DRAFT]).prueba(150));
        photo("e_draft_sala", 1500, () -> {
            Draft.send(com.celular.net.DraftNet.Pide.CREATE, 3, "mobs");
            ClientHooks.open(new DraftScreen());
        });
        add("draft empieza", 900, () -> {
            check(Draft.fase() == 0, "draft_sala " + Draft.fase());
            Draft.send(com.celular.net.DraftNet.Pide.START);
        });
        add("draft jugar", 200, () -> {
            for (int i = 0; i < 900; i++) {
                STEPS.add(idx, new Step("draft turno", 400, AutoTest::draftMove));
            }
        });
        photo("e_draft_final", 1200, () -> check(Draft.fase() == 3, "draft_termina " + Draft.fase()));
        photo("e_draft_final_puntos", 5200, () -> { });
        add("draft otra", 1500, () -> {
            Draft.send(com.celular.net.DraftNet.Pide.THEME, 0, "food");
            Draft.send(com.celular.net.DraftNet.Pide.MODE, 1, "");
            Draft.send(com.celular.net.DraftNet.Pide.ADD_BOT);
            Draft.send(com.celular.net.DraftNet.Pide.ADD_BOT);
            Draft.send(com.celular.net.DraftNet.Pide.START);
        });
        photo("e_draft_clasico_pregunta", 2300, () -> check(Draft.fase() == 4, "draft_clasico " + Draft.fase()));
        photo("e_draft_seis", 5500, () -> { });
        photo("e_draft_abandonar", 600, () -> ((DraftScreen) ClientHooks.screen()).testIrse());
        add("draft abandonar", 900, () -> Draft.send(com.celular.net.DraftNet.Pide.LEAVE));
        add("draft abandonado", 300, () -> {
            check(Draft.sala == null, "draft_abandonar");
            close();
            Prefs.lockScreen = true;
        });
    }

    /** La K sin mover las cosas, y el lugar del celular en el inventario. */
    private static void bolsillo(Minecraft mc) {
        add("espada en la mano", 1200, () -> {
            close();
            Prefs.lockScreen = false;
            cmd("clear @a");
            cmd("item replace entity @a hotbar.0 with minecraft:diamond_sword");
            cmd("item replace entity @a inventory.4 with celular:phone_red");
            cmd("tp @a 0.5 -60 6.5 180 0");
            ClientHooks.select(mc.player.getInventory(), 0);
        });
        photo("f_k_con_espada", 1500, () -> ClientHooks.openPhone(com.celular.CelularReg.phoneColor(mc.player)));
        add("espada sigue ahí", 100, () -> check(mc.player.getMainHandItem().getItem() == net.minecraft.world.item.Items.DIAMOND_SWORD
                && com.celular.Bolsillo.celular(mc.player.getOffhandItem()) && ClientHooks.selected(mc.player.getInventory()) == 0, "k_no_quita_lo_de_la_mano"));
        photo("f_k_con_espada_afuera", 1300, () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
        add("cerrar celular", 700, () -> {
            close();
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        });
        add("todo en su lugar", 100, () -> check(mc.player.getOffhandItem().isEmpty() && mc.player.getMainHandItem().getItem() == net.minecraft.world.item.Items.DIAMOND_SWORD
                && com.celular.Bolsillo.celular(mc.player.getInventory().getItem(13)), "k_todo_en_su_lugar"));
        add("supervivencia", 900, () -> cmd("gamemode survival @a"));
        photo("f_bolsillo_vacio", 1200, () -> ClientHooks.open(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player)));
        add("celular en el cursor", 900, () -> onServer(sp -> {
            sp.containerMenu.setCarried(sp.getInventory().getItem(13).copy());
            sp.getInventory().setItem(13, ItemStack.EMPTY);
            sp.containerMenu.broadcastChanges();
        }));
        add("ponerlo", 900, () -> {
            check(com.celular.Bolsillo.celular(mc.player.containerMenu.getCarried()), "bolsillo_cursor");
            BolsilloSlot.ultimo.prueba();
        });
        photo("f_bolsillo_puesto", 300, () -> check(com.celular.Bolsillo.celular(com.celular.Bolsillo.mio) && mc.player.containerMenu.getCarried().isEmpty()
                && ClientHooks.hasPhone(), "bolsillo_puesto"));
        add("morir", 1500, () -> {
            close();
            cmd("gamerule doImmediateRespawn true");
            cmd("kill @a");
        });
        // en las versiones nuevas la regla se llama distinto: por si acaso, se toca "Reaparecer"
        add("reaparecer", 1200, () -> { if (mc.player.isDeadOrDying()) { mc.player.respawn(); ClientHooks.open(null); } });
        add("sigue en el bolsillo", 1500, () -> {
            check(com.celular.Bolsillo.celular(com.celular.Bolsillo.mio), "bolsillo_despues_de_morir");
            onServer(sp -> log("bolsillo en el servidor=" + com.celular.Bolsillo.texto(com.celular.Bolsillo.de(sp))));
            cmd("tp @a 0.5 -60 6.5 180 0");
        });
        photo("f_bolsillo_abierto", 1500, () -> ClientHooks.openPhone(com.celular.CelularReg.phoneColor(mc.player)));
        add("sacarlo", 1200, () -> {
            check(cel().color == 1 || com.celular.CelularReg.phoneColor(mc.player) >= 0, "bolsillo_k");
            ClientHooks.open(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
        });
        add("sacarlo (clic)", 900, () -> BolsilloSlot.ultimo.prueba());
        add("sacado", 900, () -> {
            check(com.celular.Bolsillo.mio.isEmpty() && com.celular.Bolsillo.celular(mc.player.containerMenu.getCarried()), "bolsillo_sacar");
            close();
            cmd("gamemode creative @a");
            cmd("clear @a");
            cmd("item replace entity @a hotbar.0 with celular:phone");
            cmd("item replace entity @a hotbar.1 with celular:speaker");
            cmd("item replace entity @a hotbar.2 with celular:headphones");
            Prefs.lockScreen = true;
        });
    }

    /** El Duelo: fotos de escoger (rondas 1 y 3) y de voltear (rondas 1 y 2); siempre pongo la primera que me queda. */
    private static void draftDuelo(com.google.gson.JsonObject m) {
        int ronda = Tiendas.num(m, "duel", 0);
        boolean ver = Draft.fase() == 6;
        if (draftRonda != ronda * 2 + (ver ? 1 : 0)) {
            draftRonda = ronda * 2 + (ver ? 1 : 0);
            check(Draft.pregunta().endsWith("?"), "draft_pregunta " + Draft.pregunta());
            if (ronda == 0 || !ver && ronda == 2 || ver && ronda == 1) {
                String n = "e_draft_duelo_" + (ver ? "voltea_" : "escoge_") + (ronda + 1);
                STEPS.add(idx, new Step("espera duelo", ver ? 3700 : 1900, () -> { }));
                STEPS.add(idx + 1, new Step("foto duelo", 100, () -> shot(n)));
            }
            return;
        }
        for (var e : Tiendas.arr(m, "players")) {
            var p = e.getAsJsonObject();
            if (!ver && Tiendas.bool(p, "me", false) && !Tiendas.bool(p, "ready", false)) {
                var cs = Tiendas.arr(p, "cards");
                for (int i = 0; i < cs.size(); i++) {
                    if (!cs.get(i).getAsJsonObject().has("used")) {
                        Draft.send(com.celular.net.DraftNet.Pide.CARD, i, "");
                        return;
                    }
                }
            }
        }
    }

    private static int draftRonda = -1;
    private static int draftFotos;
    private static boolean draftPregunta;

    /** Un turno mío en la prueba de Draft!: si me alcanza y no va muy cara, doy $1 más; si no, paso. */
    static void draftMove() {
        com.google.gson.JsonObject m = Draft.sala;
        if (m == null || Draft.fase() == 3) {
            while (idx < STEPS.size() && STEPS.get(idx).name.equals("draft turno")) {
                STEPS.remove(idx);
            }
            return;
        }
        if (Draft.fase() == 5 || Draft.fase() == 6) {
            draftDuelo(m);
            return;
        }
        if (Draft.fase() == 4) {
            if (!draftPregunta && ClientHooks.screen() instanceof DraftScreen) {
                draftPregunta = true;
                check(Draft.pregunta().startsWith("¿") || Draft.pregunta().endsWith("?"), "draft_pregunta " + Draft.pregunta());
                STEPS.add(idx, new Step("foto pregunta", 100, () -> shot("e_draft_pregunta")));
                STEPS.add(idx, new Step("espera pregunta", 1600, () -> { }));
            }
            return;
        }
        com.google.gson.JsonObject yo = null;
        for (var e : Tiendas.arr(m, "players")) {
            yo = Tiendas.bool(e.getAsJsonObject(), "me", false) ? e.getAsJsonObject() : yo;
        }
        int of = Tiendas.num(m, "bid", 0), num = Tiendas.num(m, "number", 0);
        if (Draft.fase() == 2 && draftFotos == 2 && num > 2) {
            draftFotos++;
            shot("e_draft_vendida");
        }
        if (yo == null || !Tiendas.bool(yo, "turn", false)) {
            return;
        }
        if (draftFotos < 2 && num > draftFotos * 5) {
            shot("e_draft_mi_turno_" + (++draftFotos));
        }
        if (of + 1 <= Math.min(5, Tiendas.num(yo, "max", 0))) {
            Draft.send(com.celular.net.DraftNet.Pide.BID, of + 1, "");
        } else {
            Draft.send(com.celular.net.DraftNet.Pide.PASS);
        }
    }

    /** Las letras por el mundo, la linterna de noche y yo mismo con el celular en tercera persona. */
    private static void terreno(String n, int estilo, double seg) {
        photo("c_letras_terreno_" + n, 900, () -> {
            LetrasMundo.reset();
            LetrasMundo.ultimo = -1;
            LetrasMundo.forzar = LetrasMundo.TERRENO;
            LetrasHud.debugSeg = seg;
        });
        add("terreno " + n, 100, () -> check(LetrasMundo.ultimo == LetrasMundo.TERRENO && LetrasMundo.ultimoEstilo == estilo, "letras_terreno_" + n + " " + LetrasMundo.ultimo + " "
                + LetrasMundo.ultimoEstilo));
    }

    private static void enElMundo(Minecraft mc) {
        add("cerro y animales", 5000, () -> {
            close();
            onServer(sp -> sp.getInventory().setItem(0, conFunda()));
            for (int i = 0; i < 11; i++) {
                cmd("fill " + (-17 + i) + " " + (-60 + i) + " " + (92 + i) + " " + (19 - i) + " " + (-60 + i) + " 118 minecraft:" + (i > 7 ? "snow_block" : i > 4 ? "stone" : "grass_block"));
            }
            for (int[] a : new int[][]{{-14, 84}, {15, 86}, {-19, 78}, {20, 77}, {-8, 90}}) {
                cmd("place feature minecraft:" + (a[0] % 2 == 0 ? "oak " : "birch ") + a[0] + " -60 " + a[1]);
            }
            cmd("summon minecraft:cow -2.6 -60 67.5 {NoAI:1b,Rotation:[150f,0f]}");
            cmd("summon minecraft:sheep 0.6 -60 69.0 {NoAI:1b,Rotation:[190f,0f]}");
            cmd("summon minecraft:pig 3.6 -60 67.2 {NoAI:1b,Rotation:[215f,0f]}");
            cmd("summon minecraft:cow 9.5 -60 74 {NoAI:1b,Rotation:[205f,0f]}");
            cmd("fill 40 -60 66 56 -53 66 minecraft:bricks");
            cmd("fill 40 -60 58 56 -60 65 minecraft:spruce_planks");
            cmd("tp @a 0.5 -60 60.5 0 -4");
            Prefs.lyricsNet = false;
            Prefs.lyricsMine = Prefs.lyricsOthers = Prefs.lyricsSubs = Prefs.lyricsWorld = true;
            com.celular.music.MusicPlayer.volume = 0F;
            com.celular.music.MusicPlayer.scan();
            if (!com.celular.music.MusicPlayer.library.isEmpty()) {
                com.celular.music.MusicPlayer.playList(new ArrayList<>(com.celular.music.MusicPlayer.library), 0);
            }
            LetrasHud.debugSeg = 4.8;
        });
        String[] n = {"contigo", "cielo", "criaturas", "cerro", "camino", "pared", "corona", "anillo"};
        for (int i : new int[]{0, 7, 1, 2, 3, 4, 5}) {
            photo("c_letras_" + n[i], 1500, () -> {
                if (i == 5) {
                    cmd("tp @a 48.5 -59 58.5 0 -6");
                }
                LetrasMundo.reset();
                LetrasMundo.ultimo = -1;
                LetrasMundo.forzar = i;
            });
            // con un animal en medio no se pinta el piso: esa línea va conmigo (la del piso libre se prueba más abajo)
            int queda = i == LetrasMundo.CAMINO ? LetrasMundo.CONTIGO : i;
            add("letras " + n[i], 100, () -> check(LetrasMundo.ultimo == queda && LetrasHud.palabras > 3, "letras_" + n[i] + " " + LetrasMundo.ultimo + " " + LetrasHud.palabras));
        }
        // el terreno: suelo, lava, agua, piedra pareja (talladas) y piedra dispareja
        add("terreno", 2500, () -> cmd("tp @a 97.5 -60 60.5 0 2"));
        terreno("suelo", LetrasMundo.SUELO, 3.9);
        terreno("suelo_abre", LetrasMundo.SUELO, 2.17);
        terreno("suelo_brota", LetrasMundo.SUELO, 2.42);
        add("lava", 900, () -> cmd("fill 84 -61 70 126 -61 98 minecraft:lava"));
        terreno("lava_sale", LetrasMundo.LAVA, 2.6);
        terreno("lava", LetrasMundo.LAVA, 3.9);
        add("agua", 900, () -> cmd("fill 84 -61 70 126 -61 98 minecraft:water"));
        terreno("agua_sale", LetrasMundo.AGUA, 2.6);
        terreno("agua", LetrasMundo.AGUA, 3.9);
        add("piedra", 900, () -> {
            cmd("fill 84 -61 70 126 -61 98 minecraft:grass_block");
            cmd("fill 84 -60 72 126 -46 74 minecraft:stone");
        });
        terreno("piedra_rompe", LetrasMundo.TALLADA, 2.36);
        terreno("piedra", LetrasMundo.TALLADA, 3.9);
        add("cueva", 900, () -> {
            for (int i = 0; i < 40; i++) {
                cmd("setblock " + (85 + i * 7 % 40) + " " + (-60 + i * 5 % 13) + " 71 minecraft:deepslate");
            }
        });
        terreno("cueva_rompe", LetrasMundo.PINTADA, 2.45);
        terreno("cueva", LetrasMundo.PINTADA, 3.9);
        add("quitar piedra", 900, () -> {
            cmd("fill 84 -60 70 126 -46 74 minecraft:air");
            cmd("fill 99 -54 71 105 -51 77 minecraft:oak_leaves[persistent=true]");
            cmd("fill 102 -60 74 102 -52 74 minecraft:oak_log");
        });
        terreno("arbol_abre", LetrasMundo.MADERA, 2.2);
        terreno("arbol_sale", LetrasMundo.MADERA, 2.5);
        terreno("arbol", LetrasMundo.MADERA, 3.9);
        add("quitar arbol", 700, () -> cmd("fill 96 -60 68 108 -46 80 minecraft:air"));
        add("cayendo", 700, () -> {
            cmd("tp @a 0.5 -60 60.5 0 -4");
            LetrasMundo.reset();
            LetrasMundo.forzar = 3;
            LetrasHud.debugSeg = 1;
        });
        photo("c_letras_cerro_brota", 700, () -> LetrasHud.debugSeg = 2.4);
        // pegado a un árbol: no las tapa
        photo("c_letras_arbol", 1500, () -> {
            cmd("tp @a -13.5 -60 79.5 0 -12");
            LetrasMundo.reset();
            LetrasMundo.forzar = LetrasMundo.CONTIGO;
            LetrasHud.debugSeg = 4.8;
        });
        // junto a las nubes: las nubes quedan detrás
        add("tarima", 2500, () -> {
            cmd("fill -4 183 56 4 183 64 minecraft:glass");
            cmd("tp @a 0.5 184 60.5 0 -8");
            mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.FANCY);
        });
        photo("c_letras_nubes_cielo", 1500, () -> {
            LetrasMundo.reset();
            LetrasMundo.forzar = LetrasMundo.CIELO;
        });
        photo("c_letras_nubes_contigo", 1500, () -> {
            cmd("tp @a 0.5 184 60.5 40 4");
            LetrasMundo.reset();
            LetrasMundo.forzar = LetrasMundo.CONTIGO;
        });
        // una línea en el piso: camino hasta pasarla y se queda donde salió
        add("piso", 1500, () -> {
            cmd("tp @a 0.5 -60 20.5 180 6");
            LetrasMundo.reset();
            LetrasMundo.forzar = LetrasMundo.CAMINO;
        });
        photo("c_letras_piso_antes", 600, () -> check(LetrasMundo.ultimo == LetrasMundo.CAMINO, "letras_piso"));
        photo("c_letras_piso_despues", 1700, () -> cmd("tp @a 4.5 -60 11.5 180 6"));
        // me doy la vuelta: ahí sigue, atrás de mí
        photo("c_letras_se_queda_atras", 900, () -> cmd("tp @a 4.5 -60 -2.5 20 4"));
        photo("c_letras_sin_neon", 900, () -> {
            cmd("tp @a 0.5 -60 60.5 0 -4");
            Prefs.lyricsNeon = false;
            LetrasMundo.reset();
            LetrasMundo.forzar = LetrasMundo.CONTIGO;
        });
        add("con neon", 100, () -> Prefs.lyricsNeon = true);
        // corriendo de verdad (y volteando), escogiendo el lugar como en el juego: la palabra que se canta siempre a la vista
        add("a correr", 1200, () -> {
            cmd("fill -30 -61 -90 30 -61 30 minecraft:grass_block");
            cmd("fill -30 -60 -90 30 -56 30 minecraft:air");
            cmd("tp @a 0.5 -60 26.5 180 -3");
            LetrasMundo.reset();
            LetrasMundo.forzar = -1;
            LetrasHud.debugMia = com.celular.music.Letra.lrc("""
                    [00:00.40]Voy corriendo con la música
                    [00:02.60]y las palabras vienen conmigo
                    [00:05.00]no se quedan atrás ni se esconden en los árboles
                    [00:08.20]doy la vuelta y siguen aquí
                    [00:10.60]hasta que se acabe la canción
                    [00:14.00]""");
        });
        add("corriendo", 50, () -> {
            LetrasMundo.cuadros = LetrasMundo.fuera = 0;
            LetrasHud.debugDesde = System.nanoTime();
            for (int i = 0; i < 250; i++) {
                double k = i * 0.05;
                int foto = i;
                STEPS.add(idx + i, new Step("corre", 50, () -> {
                    mc.options.keyUp.setDown(true);
                    mc.player.setSprinting(true);
                    mc.player.setYRot((float) (180 + 25 * Math.sin(k * 0.9)));
                    if (foto > 0 && foto % 48 == 0) {
                        shot("c_letras_corriendo_" + foto / 48);
                    }
                }));
            }
        });
        add("frena", 700, () -> {
            mc.options.keyUp.setDown(false);
            LetrasHud.debugDesde = 0;
            LetrasHud.debugMia = null;
            mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            check(LetrasMundo.cuadros > 5 && LetrasMundo.fuera * 2 <= LetrasMundo.cuadros, "letras_corriendo fuera=" + LetrasMundo.fuera + " de " + LetrasMundo.cuadros
                    + " velocidad=" + Math.round(LetrasMundo.rapidez * 10) / 10.0);
            cmd("tp @a 0.5 -60 60.5 0 -4");
        });
        photo("c_letras_yo_afuera", 1500, () -> {
            LetrasMundo.forzar = -1;
            Prefs.lyricsWorld = false;
            LetrasHud.debugSeg = 4.8;
            LetrasMundo.reset();
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
        });
        add("fin letras", 500, () -> {
            Prefs.lyricsWorld = true;
            LetrasHud.debugSeg = -1;
            com.celular.music.MusicPlayer.stop();
        });
        // yo con el celular, visto desde fuera (F5 con el celular abierto)
        photo("c_yo_escribiendo", 1600, () -> {
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
            ClientHooks.open(new PhoneScreen(0, "messages"));
        });
        photo("c_yo_escribiendo_atras", 1200, () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
        photo("c_yo_guardado", 1500, () -> {
            close();
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
        });
        // la linterna de noche
        add("noche", 1500, () -> {
            cmd("time set 18000");
            cmd("tp @a 0.5 -60 60.5 0 8");
            Flash.on = true;
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        });
        photo("c_linterna_suelo", 1200, () -> { });
        add("linterna luces", 100, () -> check(com.celular.PhoneUse.luces() >= 4 && Haz.ultimasCaras > 40, "linterna_cadena " + com.celular.PhoneUse.luces() + " caras=" + Haz.ultimasCaras));
        photo("c_linterna_lejos", 1500, () -> cmd("tp @a 0.5 -60 60.5 0 -8"));
        photo("c_linterna_pared", 1500, () -> cmd("tp @a 48.5 -59 58.5 0 6"));
        photo("c_linterna_afuera", 1500, () -> {
            cmd("tp @a 0.5 -60 60.5 25 4");
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
        });
        photo("c_linterna_de_frente", 1500, () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
        add("apagar linterna", 1500, () -> {
            Flash.on = false;
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        });
        add("linterna apagada", 200, () -> {
            check(com.celular.PhoneUse.luces() == 0, "linterna_apagada " + com.celular.PhoneUse.luces());
            cmd("time set 6000");
            onServer(sp -> {
                for (var e : sp.level().getEntities(sp, new net.minecraft.world.phys.AABB(-10, -64, 60, 10, -40, 75))) {
                    e.discard();
                }
            });
            cmd("item replace entity @a hotbar.0 with celular:phone");
            cmd("tp @a 0.5 -60 6.5 180 0");
        });
    }

    private static ItemStack conFunda() {
        ItemStack st = new ItemStack(CelularReg.PHONES.get(0).get());
        com.celular.Fundas.poner(st, 1, 0, 0);
        return st;
    }

    /** Una sala de Doodle! con amigos inventados, como la mandaría el servidor. */
    private static void doodleCon(int fase, boolean mio, boolean ya) {
        int w = 0;
        while (!com.celular.dibujo.Palabras.clave(w).equals("entity.minecraft.creeper")) {
            w++;
        }
        String[] n = {Minecraft.getInstance().player.getScoreboardName(), "Odette", "Alex", "Steve", "Luna"};
        int[] pts = {340, 415, 180, 260, 95};
        StringBuilder ps = new StringBuilder();
        for (int i = 0; i < n.length; i++) {
            boolean dib = fase > 0 && fase < 4 && (mio ? i == 0 : i == 1);
            ps.append(i == 0 ? "" : ",").append(String.format(Locale.ROOT, "{\"name\":\"%s\",\"id\":\"%s\",\"score\":%d,\"last\":%d,\"ok\":%b,\"draws\":%b,\"wins\":%d,\"me\":%b}",
                    n[i], i == 0 ? Minecraft.getInstance().player.getUUID() : new UUID(9, i), fase == 0 ? 0 : pts[i], fase == 3 && i != 0 ? 60 + i * 30 : 0,
                    fase == 2 && i == 2 || ya && i == 0, dib, i == 1 ? 1 : 0, i == 0));
        }
        String chat = fase == 0 ? "\"join|Odette\",\"join|Alex\",\"join|Steve\",\"join|Luna\"" : "\"draws|" + n[mio ? 0 : 1] + "\",\"msg|Steve|cactus?\",\"msg|Luna|slime\",\"ok|Alex|212\"";
        String js = "{\"id\":99,\"name\":\"Odette\",\"host\":true,\"solo\":false,\"phase\":" + fase + ",\"round\":1,\"rounds\":2,\"left\":52000,\"total\":80000,\"mine\":"
                + (mio && fase > 0) + ",\"seed\":5,\"guessed\":" + ya + (fase == 2 || fase == 3 ? ",\"w\":" + (w * 7 + 5) : "")
                + (fase == 1 ? ",\"options\":[" + w + "," + (w + 3) + "," + (w + 9) + "]" : "") + ",\"players\":[" + ps + "],\"chat\":[" + chat + "],\"chatN\":4}";
        Doodle.received(new com.celular.net.DoodleNet.Datos(js));
        if (!(ClientHooks.screen() instanceof DoodleScreen)) {
            ClientHooks.open(new DoodleScreen(false));
        }
    }

    private static void creeper(DoodleScreen d) {
        Doodle.LIENZO.vaciar();
        d.prueba(6, 1);
        d.linea(150, 50, 332, 47, 336, 236, 147, 239, 150, 50);
        d.rellena(240, 140);
        d.prueba(0, 1);
        for (int[] q : new int[][]{{182, 92, 218, 128}, {262, 92, 298, 128}, {219, 129, 261, 188}, {200, 158, 219, 208}, {261, 158, 280, 208}}) {
            d.linea(q[0], q[1], q[2], q[1], q[2], q[3], q[0], q[3], q[0], q[1]);
            d.rellena((q[0] + q[2]) / 2, (q[1] + q[3]) / 2);
        }
        d.prueba(7, 2);
        d.linea(40, 268, 120, 262, 240, 270, 360, 262, 440, 268);
    }

    private static void casita(DoodleScreen d) {
        d.prueba(9, 1);
        d.rellena(5, 5);
        d.prueba(7, 1);
        d.linea(-10, 232, 120, 222, 260, 230, 490, 218);
        d.rellena(240, 290);
        d.prueba(12, 1);
        d.linea(150, 232, 150, 130, 300, 130, 300, 232, 150, 232);
        d.prueba(13, 1);
        d.rellena(220, 180);
        d.prueba(3, 1);
        d.linea(132, 132, 225, 62, 318, 132, 132, 132);
        d.rellena(225, 105);
        d.prueba(12, 1);
        d.linea(205, 232, 205, 180, 240, 180, 240, 232);
        d.rellena(222, 210);
        d.prueba(5, 3);
        d.linea(410, 60, 411, 61);
        d.prueba(5, 1);
        d.linea(410, 22, 410, 32);
        d.linea(372, 60, 382, 60);
        d.linea(438, 60, 450, 60);
        d.linea(410, 88, 410, 100);
        d.prueba(4, 1);
    }

    private static void build() {
        Minecraft mc = Minecraft.getInstance();
        if ("laminas".equals(System.getProperty("celular.autotest.solo"))) {
            Laminas.build((nombre, prepara) -> photo(nombre, 350, prepara));
            add("fin", 1000, () -> {
                log("AUTOTEST_FIN fotos=" + shots + " fallos=" + fails);
                mc.stop();
            });
            return;
        }
        add("reglas", 600, () -> {
            cmd("gamerule sendCommandFeedback false");
            cmd("gamerule logAdminCommands false");
        });
        add("mundo", 3000, () -> {
            cmd("gamemode creative @a");
            cmd("time set 6000");
            cmd("gamerule doDaylightCycle false");
            cmd("weather clear 999999");
            cmd("gamerule doWeatherCycle false");
            cmd("gamerule randomTickSpeed 0");
            cmd("gamerule doMobSpawning false");
            // sin animales ni slimes del mundo plano (y sin que suelten botín: el Forge de desarrollo de 1.21 se cierra con eso)
            onServer(sp -> {
                if (sp.level() instanceof net.minecraft.server.level.ServerLevel sl) {
                    java.util.List<net.minecraft.world.entity.Entity> l = new java.util.ArrayList<>();
                    sl.getAllEntities().forEach(l::add);
                    l.stream().filter(e -> !(e instanceof net.minecraft.world.entity.player.Player)).forEach(net.minecraft.world.entity.Entity::discard);
                }
            });
            cmd("clear @a");
            cmd("item replace entity @a hotbar.0 with celular:phone");
            cmd("item replace entity @a hotbar.1 with celular:speaker");
            cmd("item replace entity @a hotbar.2 with celular:headphones");
            cmd("setblock 6 -60 -6 celular:speaker[facing=south,on=true]");
            cmd("setblock 8 -60 -6 celular:speaker[facing=south,on=false]");
            cmd("setblock 7 -60 -7 minecraft:oak_planks");
            cmd("tp @a 0.5 -60 6.5 180 0");
            ClientHooks.select(mc.player.getInventory(), 0);
            Prefs.load();
            Apps.todas();
            PhoneScreen.recuerda = false;
            Prefs.lockScreen = true;
            ui(false);
        });

        if ("letras".equals(System.getProperty("celular.autotest.solo"))) {
            enElMundo(mc);
            fin();
            return;
        }
        // ---- el diseño: fundas, cámara con filtros, claro y oscuro (con -Dcelular.autotest.solo=true, esto y una foto de cada app)
        diseno(mc);
        novedades(mc);
        juegos(mc);
        bolsillo(mc);
        enElMundo(mc);
        // ---- el celular abierto: bloqueo, inicio y cada app (pantalla de 240 de alto: la más chica que da el juego)
        photo("1_bloqueo", 1800, () -> ClientHooks.openPhone(0));
        photo("1_inicio", 1800, () -> {
            close();
            Prefs.lockScreen = false;
            ClientHooks.openPhone(0);
        });
        photo("1_inicio_cancion", 2500, () -> {
            close();
            com.celular.music.MusicPlayer.volume = 0F;
            com.celular.music.MusicPlayer.scan();
            if (com.celular.music.MusicPlayer.library.isEmpty()) {
                log("no hay canciones en la carpeta de música");
            } else {
                com.celular.music.MusicPlayer.playList(new ArrayList<>(com.celular.music.MusicPlayer.library), 0);
            }
            ClientHooks.openPhone(0);
        });
        for (String a : APPS) {
            photo("2_app_" + a, a.equals("map") ? 3500 : 1800, () -> ClientHooks.open(new PhoneScreen(0, a)));
        }
        add("publicar en Instacraft", 2500, () -> {
            ClientHooks.open(new PhoneScreen(0, "insta"));
            ((InstaApp) cel().apps[0]).prueba(Photos.gallery().get(Photos.gallery().size() - 1), 0, "");
        });
        photo("c_insta", 2500, () -> ClientHooks.open(new PhoneScreen(0, "insta")));
        photo("c_notas", 1500, () -> {
            for (String k : new String[]{"minecraft.diamond_pickaxe", "minecraft.cake", "minecraft.saddle"}) {
                Notes.Note q = new Notes.Note();
                q.text = net.minecraft.network.chat.Component.translatable("item." + k).getString();
                q.done = Notes.notes.isEmpty();
                Notes.notes.add(q);
            }
            Notes.notes.removeIf(q -> q.text.startsWith("item."));
            ClientHooks.open(new PhoneScreen(0, "notes"));
        });
        photo("2_app_camera", 2500, () -> ClientHooks.open(new CameraScreen(0)));
        photo("2_app_camera_zoom", 2500, () -> {
            CameraScreen c = new CameraScreen(0);
            ClientHooks.open(c);
            c.prueba(false, 2F);
        });
        add("zoom", 200, () -> check(CameraScreen.zoomActual > 1.8F, "camara_zoom " + CameraScreen.zoomActual));
        photo("2_app_camera_selfie", 2500, () -> {
            CameraScreen c = new CameraScreen(0);
            ClientHooks.open(c);
            c.prueba(true, 1F);
        });
        add("cerrar", 800, AutoTest::close);
        if (Boolean.getBoolean("celular.autotest.solo")) {
            fin();
            return;
        }

        // ---- Shopcraft: tiendas de ejemplo, una tienda por dentro y crear la mía (con fotos subidas de verdad)
        add("tiendas de ejemplo", 3000, () -> {
            close();
            onServer(sp -> com.celular.tienda.Tiendas.examples(com.celular.plat.Plat.server(sp), sp.getX(), sp.getY(), sp.getZ(),
                    CompassApp.currentDim()));
        });
        photo("5_shop_inicio", 2500, () -> {
            ClientHooks.open(new PhoneScreen(0, "shop"));
            shop().testGo("home");
        });
        add("lista de tiendas", 200, () -> check(Tiendas.listLoaded && Tiendas.list.size() >= 5, "tiendas_lista " + Tiendas.list.size()));
        photo("5_shop_inicio_abajo", 1200, () -> shop().testGo("scroll:150"));
        photo("5_shop_categoria", 1200, () -> {
            shop().testGo("home");
            shop().testGo("cat2");
        });
        photo("5_shop_buscar", 1200, () -> {
            shop().testGo("home");
            shop().testGo("q:sword");
        });
        photo("5_shop_tienda", 2500, () -> {
            shop().testGo("home");
            shop().openShop(demoOwner("herreria"));
        });
        add("tienda abierta", 200, () -> check(Tiendas.shop != null && Tiendas.arr(Tiendas.shop, "products").size() >= 5, "tienda_abierta"));
        photo("5_shop_tienda_productos", 1200, () -> shop().testGo("scroll:150"));
        photo("5_shop_tienda_info", 1200, () -> shop().testGo("tab1"));
        photo("5_shop_tienda_fotos", 2000, () -> shop().testGo("tab2"));
        photo("5_shop_tienda_resenas", 1200, () -> shop().testGo("tab3"));
        photo("5_shop_tienda_arriba_resenas", 1000, () -> shop().testGo("scroll:0"));
        photo("5_shop_resena", 1200, () -> shop().testGo("review"));
        photo("5_shop_otra_tienda", 2500, () -> {
            shop().testGo("home");
            shop().openShop(demoOwner("encantos"));
        });
        // mi tienda: primero vacía (la presentación), luego llena
        photo("5_shop_crear", 2000, () -> {
            shop().testGo("home");
            shop().testGo("edit");
        });
        add("crear mi tienda", 3000, () -> {
            com.google.gson.JsonObject d = new com.google.gson.JsonObject();
            d.addProperty("title", "Tienda de Axelis");
            d.addProperty("slogan", "Celulares, bocinas y todo lo moderno");
            d.addProperty("desc", "Vendo celulares de todos los colores y bocinas para tus fiestas. Si traes tus materiales te hago descuento.");
            d.addProperty("guide", "Junto al spawn, la casa con las bocinas en la puerta.");
            d.addProperty("cat", 9);
            d.addProperty("color", 0);
            d.addProperty("open", true);
            List<com.google.gson.JsonObject> prods = new ArrayList<>();
            prods.add(product("celular:phone", 1, "minecraft:emerald", 6, "El de siempre"));
            prods.add(product("celular:phone_gold", 1, "minecraft:diamond", 2, "Edición dorada"));
            prods.add(product("celular:speaker", 1, "minecraft:emerald", 4, ""));
            prods.add(product("celular:headphones", 1, "minecraft:iron_ingot", 12, ""));
            shop().testDraft(d, prods);
            shop().testSave();
        });
        add("mi tienda guardada", 200, () -> check(Tiendas.hasMine() && Tiendas.arr(Tiendas.mine, "products").size() == 4, "tienda_mia_guardada"));
        add("ubicación", 1500, () -> com.celular.plat.Net.toServer(new com.celular.net.TiendaNet.Pide(com.celular.net.TiendaNet.Pide.HERE)));
        add("ver el mundo", 1500, () -> {
            close();
            lookFrom(4.5, -3.0, 7, GROUND + 1, -6.5);
        });
        add("subir portada", 2500, () -> Tex.screenshot(img -> {
            try (NativeImage n = img) {
                int w = n.getWidth(), h = n.getHeight();
                ShopApp.uploadImage(Tex.cropSquare(n, (w - h) / 2, 0, h, Photos.SIZE), 1);
            }
        }));
        add("subir logo", 2500, () -> Tex.screenshot(img -> {
            try (NativeImage n = img) {
                int w = n.getWidth(), h = n.getHeight();
                ShopApp.uploadImage(Tex.cropSquare(n, w / 2 - h / 4, h / 4, h / 2, Photos.SIZE), 0);
            }
        }));
        add("subir galería", 2500, () -> Tex.screenshot(img -> {
            try (NativeImage n = img) {
                int w = n.getWidth(), h = n.getHeight();
                ShopApp.uploadImage(Tex.cropSquare(n, 0, 0, h, Photos.SIZE), 2);
            }
        }));
        add("fotos subidas", 200, () -> check(Tiendas.lng(Tiendas.mine, "cover") < 0 && Tiendas.lng(Tiendas.mine, "logo") < 0
                && Tiendas.arr(Tiendas.mine, "gallery").size() == 1 && Tiendas.obj(Tiendas.mine, "loc") != null, "tienda_fotos_y_lugar"));
        photo("5_shop_editar", 2500, () -> {
            ClientHooks.open(new PhoneScreen(0, "shop"));
            shop().testGo("home");
            shop().testGo("edit");
        });
        photo("5_shop_editar_abajo", 1200, () -> shop().testGo("scroll:260"));
        photo("5_shop_editar_productos", 1200, () -> shop().testGo("scroll:600"));
        photo("5_shop_producto", 1200, () -> shop().testGo("product"));
        photo("5_shop_elegir_objeto", 1500, () -> shop().testGo("pick"));
        photo("5_shop_mia", 2500, () -> {
            shop().testGo("home");
            shop().openShop(Tiendas.str(Tiendas.mine, "owner"));
        });
        photo("5_shop_inicio_con_la_mia", 2500, () -> {
            shop().testGo("home");
            Tiendas.askList();
        });
        add("cerrar tienda", 800, AutoTest::close);

        // ---- Petcraft: adoptar, el huevo, crecer, vestir, misiones y el equipo
        photo("6_pet_adoptar", 2500, () -> ClientHooks.open(new PhoneScreen(0, "pet")));
        add("adoptar", 2500, () -> Mascota.send(com.celular.net.MascotaNet.Pide.CREATE, "{\"name\":\"Bichi\",\"color\":4}", 4));
        add("tiene mascota", 200, () -> check(Mascota.has() && Tiendas.num(Mascota.pet(), "stage", -1) == 0, "mascota_adoptada"));
        photo("6_pet_huevo", 1500, () -> pet().testGo("home"));
        photo("6_pet_bebe", 2500, () -> onServer(sp -> com.celular.mascota.Mascotas.grow(sp, 1)));
        photo("6_pet_jugando", 900, () -> Mascota.send(com.celular.net.MascotaNet.Pide.PLAY, "", 0));
        photo("6_pet_refri", 1500, () -> pet().testGo("fridge"));
        add("comer", 1500, () -> Mascota.send(com.celular.net.MascotaNet.Pide.FEED, "manzana", 0));
        photo("6_pet_comiendo", 300, () -> pet().testGo("home"));
        add("monedas y misiones", 2000, () -> {
            onServer(sp -> {
                com.celular.mascota.Mascotas.coins(sp, 600);
                com.celular.mascota.Mascotas.grow(sp, 2);
                for (String t : new String[]{"talar", "minar", "pescar", "cazar", "sembrar", "caminar", "dormir", "criar", "comer", "cuidar"}) {
                    com.celular.mascota.Mascotas.count(sp, t, 2);
                }
            });
        });
        photo("6_pet_nino", 1500, () -> pet().testGo("home"));
        add("comprar", 2500, () -> {
            Mascota.send(com.celular.net.MascotaNet.Pide.BUY, "corona", 1);
            Mascota.send(com.celular.net.MascotaNet.Pide.BUY, "lentes_sol", 1);
            Mascota.send(com.celular.net.MascotaNet.Pide.BUY, "bufanda", 1);
            Mascota.send(com.celular.net.MascotaNet.Pide.BUY, "playa", 1);
            Mascota.send(com.celular.net.MascotaNet.Pide.BUY, "pastel", 3);
        });
        add("compras", 200, () -> check("corona".equals(Tiendas.str(Mascota.pet(), "hat")) && "playa".equals(Tiendas.str(Mascota.pet(), "bg")),
                "mascota_compras"));
        photo("6_pet_vestido", 1500, () -> pet().testGo("home"));
        photo("6_pet_tienda_comida", 1200, () -> pet().testGo("shop0"));
        photo("6_pet_tienda_ropa", 1200, () -> pet().testGo("shop2"));
        photo("6_pet_tienda_cuartos", 1200, () -> pet().testGo("shop3"));
        photo("6_pet_misiones", 1200, () -> pet().testGo("missions"));
        photo("6_pet_equipo", 1200, () -> pet().testGo("team"));
        add("adulto", 2500, () -> {
            onServer(sp -> com.celular.mascota.Mascotas.grow(sp, 3));
            Mascota.send(com.celular.net.MascotaNet.Pide.EQUIP, "lentes_sol", 0);
            Mascota.send(com.celular.net.MascotaNet.Pide.BUY, "capa", 1);
            Mascota.send(com.celular.net.MascotaNet.Pide.BUY, "vaquero", 1);
        });
        photo("6_pet_adulto", 1200, () -> pet().testGo("home"));
        photo("6_pet_durmiendo", 1800, () -> Mascota.send(com.celular.net.MascotaNet.Pide.SLEEP, "", 0));
        add("cerrar mascota", 800, () -> {
            Mascota.send(com.celular.net.MascotaNet.Pide.SLEEP, "", 0);
            close();
        });

        // ---- Boom!: la app, la sala de espera, una partida contra bots (de lado y en grande) y el final
        photo("7_boom_app", 2000, () -> ClientHooks.open(new PhoneScreen(0, "boom")));
        add("crear mesa", 2500, () -> {
            Boom.send(com.celular.net.BoomNet.Pide.CREATE, 3, -1);
            ClientHooks.open(new BoomScreen(true));
        });
        photo("7_boom_sala", 600, () -> check(Boom.mesa != null && Tiendas.arr(Boom.mesa, "players").size() == 4, "boom_mesa_con_bots"));
        add("repartir", 2500, () -> Boom.send(com.celular.net.BoomNet.Pide.START));
        photo("7_boom_partida", 300, () -> check(Boom.mesa != null && Tiendas.bool(Boom.mesa, "started", false)
                && Tiendas.arr(Boom.mesa, "hand").size() >= 7, "boom_reparto"));
        // juega solo: en su turno tira la primera carta que se pueda (o roba) hasta que alguien gane
        add("jugar", 500, () -> {
            for (int i = 0; i < 400; i++) {
                STEPS.add(idx, new Step("turno", 450, AutoTest::boomMove));
            }
        });
        add("fin", 200, () -> log("boom terminado=" + (Boom.mesa != null && Tiendas.bool(Boom.mesa, "over", false))));
        photo("7_boom_final", 1500, () -> {
        });
        add("salir de la mesa", 1500, () -> {
            Boom.send(com.celular.net.BoomNet.Pide.LEAVE);
            close();
        });

        // ---- Mobdex: un cerdo frente a la cámara (sale "#0xx Cerdo ¡NUEVA!"), la foto lo registra, la lista, su ficha y un regalo
        add("cerdo enfrente", 1500, () -> {
            close();
            var me = net.minecraft.client.Minecraft.getInstance().player;
            me.setXRot(0F);
            float yaw = me.getYRot();
            onServer(sp -> {
                net.minecraft.world.entity.EntityType<?> pt = net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES
                        .getValue(com.celular.plat.Ids.rl("minecraft", "pig"));
                net.minecraft.world.entity.Entity pig = com.celular.plat.Plat.create(pt, sp.level());
                double dx = -Math.sin(Math.toRadians(yaw)) * 4, dz = Math.cos(Math.toRadians(yaw)) * 4;
                pig.moveTo(sp.getX() + dx, sp.getY(), sp.getZ() + dz, yaw + 90F, 0F);
                if (pig instanceof net.minecraft.world.entity.Mob mob) {
                    mob.setNoAi(true);
                }
                //#if MC < 26.1
                pig.setInvulnerable(true);
                //#endif
                cerdoPrueba = pig.getUUID();
                sp.level().addFreshEntity(pig);
            });
        });
        photo("8_mobdex_camara", 2500, () -> {
            CameraScreen c = new CameraScreen(0);
            ClientHooks.open(c);
            c.prueba(false, 1F);
        });
        add("foto al cerdo", 2500, () -> {
            check(MobdexDex.target(1F) != null, "mobdex_apunta_al_cerdo");
            if (ClientHooks.screen() instanceof CameraScreen c) {
                c.pruebaFoto();
            }
        });
        add("cerdo en el servidor", 500, () -> onServer(sp -> {
            for (var e : sp.level().getEntities(sp, sp.getBoundingBox().inflate(40))) {
                log("cerca: " + e.getType() + " id=" + e.getId() + " dist=" + e.distanceTo(sp) + " vista="
                        + (!(e instanceof net.minecraft.world.entity.LivingEntity le) || sp.hasLineOfSight(le)));
            }
            log("mobdex: foto=" + Files.exists(MobdexDex.photo("minecraft:pig")) + " datos=" + MobdexDex.data);
        }));
        add("cerdo registrado", 300, () -> check(MobdexDex.caught("minecraft:pig"), "mobdex_foto_registra"));
        add("más criaturas", 1500, () -> {
            close();
            onServer(sp -> {
                java.util.List<String> d = com.celular.mobdex.Mobdex.dex();
                int n = com.celular.mobdex.Mobdex.threshold(2, d.size()) + 1;
                for (int i = 0; i < n && i < d.size(); i++) {
                    if (i % 3 != 1) {
                        com.celular.mobdex.Mobdex.forceCapture(sp, d.get(i));
                    }
                }
                if (cerdoPrueba != null && sp.level() instanceof net.minecraft.server.level.ServerLevel sl) {
                    var e = sl.getEntity(cerdoPrueba);
                    if (e != null) {
                        e.discard();
                    }
                }
            });
        });
        photo("8_mobdex_lista", 2000, () -> ClientHooks.open(new PhoneScreen(0, "mobdex")));
        photo("8_mobdex_ficha", 1500, () -> mobdex().testOpen("minecraft:pig"));
        photo("8_mobdex_falta", 1200, () -> mobdex().testOpen(com.celular.mobdex.Mobdex.dex().stream()
                .filter(t -> !MobdexDex.caught(t)).findFirst().orElse("minecraft:pig")));
        add("abrir regalo", 2500, () -> {
            mobdex().testOpen(null);
            mobdex().testGift(1);
            com.celular.plat.Net.toServer(new com.celular.net.MobdexNet.Pide(com.celular.net.MobdexNet.Pide.GIFT, "", 1));
        });
        photo("8_mobdex_regalo", 300, () -> check(MobdexDex.data != null && MobdexDex.data.has("gifts")
                && MobdexDex.data.getAsJsonArray("gifts").size() == 1, "mobdex_regalo " + MobdexDex.data));
        add("cerrar mobdex", 800, AutoTest::close);

        // ---- Xcraft: posts de ejemplo, el muro, un hilo, un perfil, las noticias y escribir un post
        add("xcraft ejemplos", 1200, () -> {
            close();
            onServer(sp -> {
                com.celular.xcraft.Xcraft.examples(com.celular.plat.Plat.server(sp), sp);
                com.celular.xcraft.Xcraft.news(com.celular.plat.Plat.server(sp), "minecraft:diamond", false, "celular.xcraft.n.diamond", "Steve");
                com.celular.xcraft.Xcraft.news(com.celular.plat.Plat.server(sp), "minecraft:nether_star", false, "celular.xcraft.n.boss", "Alex",
                        new com.celular.xcraft.Xcraft.Key("entity.minecraft.wither"));
            });
        });
        photo("9_xcraft_muro", 2200, () -> ClientHooks.open(new PhoneScreen(0, "xcraft")));
        add("xcraft muro listo", 300, () -> check(XcraftApp.feed != null && XcraftApp.firstPost() > 0, "xcraft_muro"));
        photo("9_xcraft_hilo", 1800, () -> xcraft().testGo(XcraftApp.THREAD, XcraftApp.firstPost()));
        photo("9_xcraft_perfil", 1800, () -> xcraft().testGo(XcraftApp.PROFILE, com.celular.xcraft.Xcraft.NEWS));
        photo("9_xcraft_noticias", 1800, () -> xcraft().testGo(XcraftApp.FEED, 2));
        photo("9_xcraft_escribir", 1200, () -> xcraft().testGo(XcraftApp.COMPOSE, "¡Hola a todos! Hoy abro mi tienda @Steve #trueque"));
        add("xcraft postear", 1500, () -> xcraft().testSend());
        photo("9_xcraft_mi_post", 1800, () -> xcraft().testGo(XcraftApp.FEED, 0));
        add("xcraft mi post arriba", 300, () -> check(XcraftApp.feed != null && XcraftApp.feed.toString().contains("abro mi tienda"), "xcraft_postear"));
        add("cerrar xcraft", 800, AutoTest::close);

        // ---- el celular en la mano (primera persona)
        photo("3_mano_bloqueo", 1500, () -> {
            close();
            myScreen(PhoneUse.OFF);
        });
        photo("3_mano_inicio", 1500, () -> myScreen(PhoneUse.HOME));
        photo("3_mano_musica", 1500, () -> myScreen(PhoneUse.MUSIC));
        add("apagar", 500, () -> myScreen(PhoneUse.OFF));

        // ---- lo que ven los demás: otro jugador usando el celular, desde varios lados
        add("otro jugador", 1500, () -> {
            ui(true);
            makeFake();
        });
        poseShots("texto", PhoneUse.HOME, 15F, 4);
        poseShots("oreja", PhoneUse.EAR, 0F, 4);
        photo("4_pose_oreja_mira_abajo", 1200, () -> {
            fakeUses(PhoneUse.EAR, 35F);
            lookFrom(FX + 1.56, FZ - 1.56, FX, GROUND + 1.15, FZ);
        });
        photo("4_pose_oreja_gira_cabeza", 1200, () -> {
            fakeUses(PhoneUse.EAR, 0F);
            fake.yHeadRot = fake.yHeadRotO = 180F + 45F;
            lookFrom(FX + 1.56, FZ - 1.56, FX, GROUND + 1.15, FZ);
        });
        add("cabeza derecha", 200, () -> fake.yHeadRot = fake.yHeadRotO = 180F);
        poseShots("foto", PhoneUse.CAMERA, 0F, 3);
        poseShots("linterna", PhoneUse.FLASH, 10F, 3);
        add("audifonos", 300, () -> fake.setItemSlot(EquipmentSlot.HEAD, new ItemStack(CelularReg.HEADPHONES.get())));
        poseShots("audifonos", PhoneUse.MUSIC, 15F, 3);
        add("sin audifonos", 300, () -> fake.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY));

        // ---- letras de la canción (tono.lrc está junto a tono.mp3): las mías alrededor y las de otro jugador
        add("letras (preparar)", 1500, () -> {
            ui(false);
            fakeUses(PhoneUse.OFF, 0F);
            Prefs.lyricsNet = false;
            Prefs.lyricsMine = Prefs.lyricsOthers = Prefs.lyricsSubs = true;
            if (com.celular.music.MusicPlayer.current == null && !com.celular.music.MusicPlayer.library.isEmpty()) {
                com.celular.music.MusicPlayer.playList(new ArrayList<>(com.celular.music.MusicPlayer.library), 0);
            }
            LetrasHud.debugSeg = 4.8;
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            cmd("tp @a 0.5 -60 6.5 180 0");
        });
        add("letras (comprobar)", 400, () -> {
            check(LetrasHud.estadoMia().equals("lista"), "la letra de tono.mp3 se lee del .lrc de al lado (" + LetrasHud.estadoMia() + ")");
            check(LetrasHud.palabras > 0 && LetrasHud.linea.equals("Letras que flotan a tu alrededor"),
                    "las letras flotan y el subtítulo va en la línea correcta (" + LetrasHud.palabras + ", " + LetrasHud.linea + ")");
            int sw = mc.getWindow().getGuiScaledWidth(), sh = mc.getWindow().getGuiScaledHeight();
            float[] c = LetrasHud.probarCentro(mc, sw, sh);
            check(c != null && Math.abs(c[0] - sw / 2F) < 2 && Math.abs(c[1] - sh / 2F) < 2 && Math.abs(c[2] - sw / 2F) < 3 && Math.abs(c[3] - sh / 2F) < 3,
                    "lo que está delante de la cámara cae en el centro de la pantalla (" + (c == null ? "null" : c[0] + "," + c[1] + " / " + c[2] + "," + c[3]) + ")");
        });
        photo("9_letras_primera_persona", 300, () -> { });
        photo("9_letras_tercera_persona", 1200, () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
        photo("9_letras_de_frente", 1200, () -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
        add("letras (de otro)", 1200, () -> {
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            Prefs.lyricsMine = false;
            LetrasHud.debugSeg = -1;
            LetrasHud.debugOtro = fake;
            LetrasHud.debugLetraOtro = com.celular.music.Letra.lrc("[00:00.30]Hola mundo de bloques\n[00:01.20]Suena el celular\n[00:02.10]Letras que flotan a tu alrededor\n");
            LetrasHud.debugSegOtro = 4.8;
            lookFrom(FX + 2.8, FZ - 2.8, FX, GROUND + 1.3, FZ);
        });
        add("letras (de otro, comprobar)", 300, () -> check(LetrasHud.palabras > 0, "letras alrededor del otro jugador (" + LetrasHud.palabras + ")"));
        photo("9_letras_de_otro", 200, () -> { });
        // lo que escucha otro jugador en su PC (Spotify): la canción arriba de su cabeza
        photo("9_pc_cancion_del_otro", 800, () -> PcMusica.otro(new com.celular.net.PcNet.State(fake.getUUID(), "Odette",
                new com.celular.net.PcNet.Now(true, "Canción de prueba", "Artista Inventado", "Spotify", 200_000, 30_000, true))));
        add("letras (fin)", 300, () -> {
            LetrasHud.debugOtro = null;
            LetrasHud.debugLetraOtro = null;
            LetrasHud.debugSeg = -1;
            Prefs.lyricsMine = true;
            Prefs.lyricsNet = true;
            ui(true);
        });
        // ---- la letra completa en la app de Música y "Buscar otra letra" (con resultados de prueba, sin internet)
        add("música (abrir)", 1500, () -> ClientHooks.open(new PhoneScreen(0, "music")));
        photo("9_musica_letra", 800, () -> {
            if (ClientHooks.screen() instanceof PhoneScreen ps && ps.app instanceof MusicApp m) {
                m.testLetra();
            }
        });
        add("letra (comprobar)", 200, () -> check(ClientHooks.screen() instanceof PhoneScreen ps && ps.app instanceof MusicApp m && m.testModo() == 1,
                "se abre la letra completa"));
        photo("9_musica_buscar_letra", 800, () -> {
            if (ClientHooks.screen() instanceof PhoneScreen ps && ps.app instanceof MusicApp m) {
                m.testBuscar();
            }
        });
        add("buscar (comprobar)", 200, () -> check(ClientHooks.screen() instanceof PhoneScreen ps && ps.app instanceof MusicApp m && m.testModo() == 2
                && ps.boxValue().length() > 0, "la caja de búsqueda trae el nombre de la canción (" + (ClientHooks.screen() instanceof PhoneScreen ps
                ? ps.boxValue() : "") + ")"));
        add("cerrar música", 600, AutoTest::close);
        // ---- la música de la PC (como si fuera Windows con Spotify sonando; en la nube no hay Spotify)
        add("pc (preparar)", 600, () -> {
            PcMusica.prueba = true;
            Prefs.pcMusic = true;
            PcMusica.Ahora a = new PcMusica.Ahora();
            a.has = true;
            a.app = "Spotify.exe";
            a.title = "Canción de prueba";
            a.artist = "Artista Inventado";
            a.status = 4;
            a.dur = 200_000;
            a.pos = 12_500;
            a.upd = System.currentTimeMillis();
            a.base = a.upd;
            PcMusica.ahora = a;
            com.celular.music.Letras.Pedido pp = PcMusica.pedido();
            check(pp != null, "la canción de la PC tiene pedido de letra");
            if (pp != null) {
                com.celular.music.Letras.elegir(pp, new com.celular.music.Letras.Opcion(a.title, a.artist, "", 200, "[00:05.00]Primera línea de prueba\n"
                        + "[00:10.00]Esta es la que suena ahora\n[00:20.00]Y esta viene después\n[00:30.00]La última línea", null));
            }
            MusicApp.tab = 3;
        });
        photo("9_pc_pestana", 1800, () -> ClientHooks.open(new PhoneScreen(0, "music")));
        photo("9_pc_letra", 900, () -> {
            if (ClientHooks.screen() instanceof PhoneScreen ps && ps.app instanceof MusicApp m) {
                m.testPc();
            }
        });
        add("pc (comprobar)", 200, () -> check(PcMusica.sonando() && PcMusica.segundos() > 12, "la canción de la PC avanza sola ("
                + PcMusica.segundos() + " s)"));
        add("pc (fin)", 600, () -> {
            close();
            PcMusica.prueba = false;
            PcMusica.ahora = null;
            PcMusica.OTROS.clear();
            Prefs.pcMusic = false;
            MusicApp.tab = 0;
        });
        // ---- Actividad: las estadísticas llegan del servidor y la app con datos de prueba (hoy, la semana y los logros)
        add("actividad (estadísticas)", 300, () -> check(Actividad.diario().listo(), "llegan las estadísticas del servidor a la app de Actividad"));
        add("actividad (datos de prueba)", 300, () -> {
            com.celular.fit.Diario d = Actividad.diario();
            java.time.LocalDate hoy = java.time.LocalDate.now();
            long[][] sem = {{3200, 40, 12}, {6100, 130, 35}, {5400, 110, 41}, {800, 20, 6}, {7300, 160, 52}, {2600, 95, 25}, {4100, 72, 22}};
            for (int i = 0; i < 7; i++) {
                com.celular.fit.Diario.Dia x = d.dia(hoy.minusDays(6 - i));
                x.v[com.celular.fit.Diario.PIE] = sem[i][0] * com.celular.fit.Diario.CM_PASO;
                x.v[com.celular.fit.Diario.CORRE] = sem[i][0] * 30L;
                x.v[com.celular.fit.Diario.BLOQUES] = sem[i][1];
                x.v[com.celular.fit.Diario.ACTIVO] = sem[i][2] * 1200L;
                x.v[com.celular.fit.Diario.SALTOS] = sem[i][0] / 9;
                x.v[com.celular.fit.Diario.MONSTRUOS] = i + 2;
                x.v[com.celular.fit.Diario.NADA] = 4500L * i;
                x.v[com.celular.fit.Diario.VUELA] = i == 6 ? 120_000L : 0;
            }
            d.logros.put("pasos_1k", hoy.minusDays(5).toString());
            d.logros.put("minero", hoy.minusDays(2).toString());
            d.logros.put("anillos", hoy.minusDays(2).toString());
            ActivityApp.tab = 0;
        });
        photo("9_actividad_hoy", 2500, () -> ClientHooks.open(new PhoneScreen(0, "activity")));
        photo("9_actividad_semana", 1500, () -> ActivityApp.tab = 1);
        photo("9_actividad_logros", 1200, () -> {
            ActivityApp.tab = 2;
            if (ClientHooks.screen() instanceof PhoneScreen ps && ps.app instanceof ActivityApp a) {
                a.selBadge = "pasos_10k";
            }
        });
        add("cerrar actividad", 600, () -> {
            ActivityApp.tab = 0;
            close();
        });

        // ---- la bocina (encendida y apagada)
        photo("5_bocinas", 2000, () -> lookFrom(7.5, -3.6, 7.5, GROUND + 0.5, -6.5));
        photo("5_bocina_cerca", 1500, () -> lookFrom(6.5, -4.4, 6.5, GROUND + 0.45, -6.5));

        // ---- de noche: la linterna (la mía en la mano y la del otro jugador). Una pared de piedra delante del otro jugador para ver el
        // círculo de luz sobre ella, el cono en el aire y el polvito.
        add("pared", 600, () -> {
            cmd("fill -5 -60 -7 6 -55 -7 minecraft:stone_bricks");
            cmd("fill -5 -60 -6 -5 -58 -4 minecraft:stone_bricks");
        });
        photo("6_noche_linterna_otro", 3000, () -> {
            cmd("time set 18000");
            fakeUses(PhoneUse.FLASH, 8F);
            lookFrom(FX + 4.5, FZ + 2.5, FX - 0.5, GROUND + 1.2, FZ - 4);
        });
        add("haz del otro", 300, () -> check(Haz.ultimosHaces >= 1 && Haz.ultimasCaras > 0, "haz_otro " + Haz.ultimosHaces + " " + Haz.ultimasCaras));
        photo("6_noche_linterna_lado", 2000, () -> lookFrom(FX + 6.5, FZ - 3.5, FX - 0.5, GROUND + 1.2, FZ - 3));
        // me apunta a la cara: encandila
        photo("6_noche_encandila", 2500, () -> {
            fakeUses(PhoneUse.FLASH, -2F);
            lookFrom(FX + 0.6, FZ - 5.5, FX, GROUND + 1.4, FZ);
        });
        photo("6_noche_lluvia", 3500, () -> {
            cmd("weather rain");
            fakeUses(PhoneUse.FLASH, 8F);
            lookFrom(FX + 4.5, FZ + 2.5, FX - 0.5, GROUND + 1.2, FZ - 4);
        });
        photo("6_noche_mi_linterna", 3000, () -> {
            cmd("weather clear");
            fakeUses(PhoneUse.OFF, 0F);
            ui(false);
            cmd("tp @a 0.5 -60 8.5 180 25");
            myScreen(PhoneUse.FLASH);
            Flash.on = true;
        });
        add("mi haz", 300, () -> check(Haz.ultimosHaces >= 1 && Haz.ultimasCaras > 0, "haz_mio " + Haz.ultimosHaces + " " + Haz.ultimasCaras));
        photo("6_noche_mi_linterna_pared", 3000, () -> cmd("tp @a 0.5 -60 1.5 180 4"));
        photo("6_noche_mi_linterna_3p", 3000, () -> {
            cmd("tp @a 2.5 -60 3.5 160 10");
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
        });
        add("de día", 1000, () -> {
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            Flash.on = false;
            myScreen(PhoneUse.OFF);
            cmd("time set 6000");
            cmd("fill -5 -60 -7 6 -55 -7 minecraft:air");
            cmd("fill -5 -60 -6 -5 -58 -4 minecraft:air");
        });

        // ---- otros tamaños de pantalla (solo en 1.20.1: el acomodo es el mismo código en todas las versiones)
        //#if MC < 1.20.2
        add("escala 2", 1500, () -> guiScale(2));
        photo("7_g360_inicio", 1800, () -> ClientHooks.openPhone(0));
        photo("7_g360_musica", 1800, () -> ClientHooks.open(new PhoneScreen(0, "music")));
        photo("7_g360_mensajes", 1800, () -> ClientHooks.open(new PhoneScreen(0, "messages")));
        add("1080p", 2500, () -> {
            close();
            mc.getWindow().setWindowed(1920, 1080);
        });
        add("escala 4", 1500, () -> guiScale(4));     // después de que la ventana ya cambió (si no, la escala 4 no se permite)
        photo("8_g270_inicio", 2000, () -> ClientHooks.openPhone(0));
        photo("8_g270_musica", 1800, () -> ClientHooks.open(new PhoneScreen(0, "music")));
        photo("8_g270_ajustes", 1800, () -> ClientHooks.open(new PhoneScreen(0, "settings")));

        //#endif

        fin();
    }

    private static void fin() {
        add("fin", 4000, () -> {
            close();
            com.celular.music.MusicPlayer.stop();
            log("AUTOTEST_FIN fotos=" + shots + " fallos=" + fails);
        });
        add("salir", 1000, () -> Minecraft.getInstance().stop());
    }
}
